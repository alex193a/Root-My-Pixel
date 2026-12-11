package com.alex193a.rootmypixel.domain.model

import com.alex193a.rootmypixel.core.Error
import com.alex193a.rootmypixel.core.Result

enum class PayloadReason {
    OK,
    ROUTE_DISABLED,
    NO_VERIFIED_ROUTE,
    RESULT_INVALID,
    CLEANUP_INCOMPLETE,
    UNSAFE_STATE,
    SLIDE_VALUE_INVALID,
    SLIDE_STAGE_FAILED,
    CFI_STAGE_FAILED,
    RECLAIM_SYSCALL_FAILED,
    NO_OBSERVED_EFFECT,
    UNKNOWN;

    /**
     * Reasons a fresh run may clear. Missing the slide, the reclaim or the CFI
     * stage are races, so the user must be able to retry; saturated state and
     * deterministic gates are not.
     */
    val transient: Boolean
        get() = when (this) {
            SLIDE_STAGE_FAILED,
            CFI_STAGE_FAILED,
            RECLAIM_SYSCALL_FAILED,
            NO_OBSERVED_EFFECT,
            -> true
            else -> false
        }

    companion object {
        fun fromWire(value: String): PayloadReason =
            entries.firstOrNull { it.name == value } ?: UNKNOWN
    }
}

data class PayloadRunOutcome(
    val runId: String,
    val success: Boolean,
    val retryable: Boolean,
    val reason: PayloadReason,
    val stage: String,
    val attempts: Int,
    val cleanup: String,
)

enum class PayloadResultError(override val message: String) : Error {
    MISSING("Payload result is missing"),
    MALFORMED("Payload result is malformed"),
    CONFLICTING("Payload emitted conflicting results"),
}

data class PayloadExecutionError(
    override val message: String,
    val retryable: Boolean,
    val reason: PayloadReason? = null,
) : Error

/**
 * What the end of an exploit log tells us when the payload never emitted a
 * verdict (no structured result line and no `pipe-physrw-summary`). The app
 * polls the payload log over binder, so a device that panics/reboots mid-run
 * or a payload process that dies abruptly leaves the log cut off at the last
 * line printed before the failure — indistinguishable, by content alone, from
 * a still-running exploit. Distinguishing these cases matters because the
 * retry affordance and the message shown to the user differ.
 */
enum class MissingVerdictCause {
    /** Log is blank: the payload produced no output at all. Not enough
     * evidence to claim a crash; keep fail-closed behaviour. */
    NO_OUTPUT,

    /** Log has payload output but ends before any verdict line: the run was
     * cut short (kernel panic / spontaneous reboot, or the payload process
     * died). A fresh run may win the race, so retry is worthwhile. */
    INTERRUPTED,
}

object MissingVerdictClassifier {
    /** A verdict is any structured result line or the plain summary every
     * payload build prints at the end of a run (success or clean failure). */
    private val VERDICT_MARKERS = listOf(
        "RMP_PAYLOAD_RESULT:v1",
        "RUN_END",
        "pipe-physrw-summary",
    )

    /**
     * @param rawLog the final payload log (already tail-bounded by the caller).
     * @return [MissingVerdictCause.NO_OUTPUT] when the log carries no payload
     * output, [MissingVerdictCause.INTERRUPTED] when it has output but no
     * verdict line, or null when a verdict is present (nothing to classify).
     */
    fun classify(rawLog: String): MissingVerdictCause? {
        val clean = PayloadResultParser.sanitizeForDisplay(rawLog)
        val hasVerdict = VERDICT_MARKERS.any { clean.contains(it) }
        if (hasVerdict) return null
        // `RMP_EXEC_EXIT:` is appended by the app's own log-tail command, not
        // by the payload, so it must not count as payload output.
        val payloadLines = clean.lineSequence()
            .map(String::trim)
            .filter { it.isNotEmpty() && !it.startsWith("RMP_EXEC_EXIT:") }
            .toList()
        return if (payloadLines.isEmpty()) {
            MissingVerdictCause.NO_OUTPUT
        } else {
            MissingVerdictCause.INTERRUPTED
        }
    }
}

object PayloadResultParser {
    private const val RESULT_PREFIX = "RMP_PAYLOAD_RESULT:v1"
    private const val LEGACY_PREFIX = "RUN_END"
    private const val SUMMARY_MARKER = "pipe-physrw-summary"
    private const val ROUTE_MARKER = "main tcp route done="
    private val ansiPattern = Regex("(?:\\u001B|\\uFFFD)?\\[[0-9;]*m")
    private val fieldPattern = Regex("([A-Za-z_]+)=([^\\s]+)")
    private val stepPattern = Regex("\\bstep=(-?\\d+)")
    private val attemptPattern = Regex("\\bcalls=(\\d+)")

    fun sanitizeForDisplay(raw: String): String = raw.replace(ansiPattern, "")

    fun hasLegacySuccessMarkers(raw: String): Boolean {
        val clean = sanitizeForDisplay(raw)
        return clean.contains("done=1") && clean.contains("root=1")
    }

    /**
     * Derives an outcome from the plain `pipe-physrw-summary` line that every
     * payload build prints ("... done=<0|1> root=<0|1> kaslr=<0|1> ...").
     *
     * Payload builds that predate [RESULT_PREFIX] report nothing structured, so
     * without this fallback every genuine failure surfaces as
     * [PayloadResultError.MISSING] and the user loses the retry affordance even
     * though the exploit merely lost a race.
     *
     * Returns null when the summary line is absent, so callers keep their
     * fail-closed behaviour for logs that carry no verdict at all.
     */
    fun parseSummaryFallback(raw: String): PayloadRunOutcome? {
        val clean = sanitizeForDisplay(raw)
        val lines = clean.lineSequence().map(String::trim).toList()
        val summaryLine = lines.lastOrNull { it.contains(SUMMARY_MARKER) } ?: return null
        val fields = fieldPattern.findAll(summaryLine).associate { match ->
            match.groupValues[1] to match.groupValues[2]
        }
        val stageDone = parseBoolean(fields["done"]) ?: return null
        val rootDone = parseBoolean(fields["root"]) ?: return null
        val kaslrDone = parseBoolean(fields["kaslr"])
        val success = stageDone && rootDone
        val routeLine = lines.lastOrNull { it.contains(ROUTE_MARKER) }
        val step = routeLine?.let { stepPattern.find(it)?.groupValues?.get(1) }
        val attempts = routeLine
            ?.let { attemptPattern.find(it)?.groupValues?.get(1)?.toIntOrNull() }
            ?: 0

        val reason = when {
            success -> PayloadReason.OK
            kaslrDone == false -> PayloadReason.SLIDE_STAGE_FAILED
            !stageDone -> PayloadReason.CFI_STAGE_FAILED
            !rootDone -> PayloadReason.NO_OBSERVED_EFFECT
            else -> PayloadReason.UNKNOWN
        }
        val stage = when {
            success -> "done"
            kaslrDone == false -> "slide"
            !stageDone && step != null -> "cfi-step$step"
            !stageDone -> "cfi"
            else -> "root"
        }
        return PayloadRunOutcome(
            runId = fields["pid"] ?: "unknown",
            success = success,
            retryable = reason.transient,
            reason = reason,
            stage = stage,
            attempts = attempts,
            cleanup = if (success) "complete" else "not_needed",
        )
    }

    fun parse(raw: String): Result<PayloadRunOutcome, PayloadResultError> {
        val clean = sanitizeForDisplay(raw)
        val versioned = clean.lineSequence()
            .map(String::trim)
            .filter { it.startsWith(RESULT_PREFIX) }
            .toList()
        if (versioned.isNotEmpty()) {
            if (versioned.distinct().size != 1) {
                return Result.Error(PayloadResultError.CONFLICTING)
            }
            return parseLine(versioned.last(), legacy = false)
        }

        val legacy = clean.lineSequence()
            .map(String::trim)
            .filter { it.startsWith(LEGACY_PREFIX) }
            .toList()
        if (legacy.isEmpty()) return Result.Error(PayloadResultError.MISSING)
        if (legacy.distinct().size != 1) {
            return Result.Error(PayloadResultError.CONFLICTING)
        }
        return parseLine(legacy.last(), legacy = true)
    }

    private fun parseLine(
        line: String,
        legacy: Boolean,
    ): Result<PayloadRunOutcome, PayloadResultError> {
        val fields = fieldPattern.findAll(line).associate { match ->
            match.groupValues[1] to match.groupValues[2]
        }
        val runId = fields["run_id"]
            ?: return Result.Error(PayloadResultError.MALFORMED)
        val success = parseBoolean(fields[if (legacy) "done" else "success"])
            ?: return Result.Error(PayloadResultError.MALFORMED)
        val reasonValue = fields["reason"]
            ?: return Result.Error(PayloadResultError.MALFORMED)
        val attempts = fields["attempts"]?.toIntOrNull()
            ?: return Result.Error(PayloadResultError.MALFORMED)
        if (attempts < 0) return Result.Error(PayloadResultError.MALFORMED)

        val wireRetryable = if (legacy) false else {
            parseBoolean(fields["retryable"])
                ?: return Result.Error(PayloadResultError.MALFORMED)
        }
        val reason = PayloadReason.fromWire(reasonValue)
        if (success != (reason == PayloadReason.OK)) {
            return Result.Error(PayloadResultError.MALFORMED)
        }
        val stage = fields["stage"]
            ?: return Result.Error(PayloadResultError.MALFORMED)
        val cleanup = fields[if (legacy) "cleanup_state" else "cleanup"]
            ?: return Result.Error(PayloadResultError.MALFORMED)
        val retryable = wireRetryable && reason.transient
        return Result.Success(
            PayloadRunOutcome(
                runId = runId,
                success = success,
                retryable = retryable,
                reason = reason,
                stage = stage,
                attempts = attempts,
                cleanup = cleanup,
            ),
        )
    }

    private fun parseBoolean(value: String?): Boolean? = when (value) {
        "1" -> true
        "0" -> false
        else -> null
    }
}
