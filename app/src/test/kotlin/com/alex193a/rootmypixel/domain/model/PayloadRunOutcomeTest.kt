package com.alex193a.rootmypixel.domain.model

import com.alex193a.rootmypixel.core.Result
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class PayloadRunOutcomeTest {
    @Test
    fun parseVersionedRouteDisabled_isTerminal() {
        val parsed = PayloadResultParser.parse(
            "RMP_PAYLOAD_RESULT:v1 run_id=42-1 success=0 retryable=0 " +
                "reason=ROUTE_DISABLED stage=gate attempts=0 cleanup=not_needed",
        )

        assertTrue(parsed is Result.Success)
        val outcome = (parsed as Result.Success).data
        assertFalse(outcome.success)
        assertFalse(outcome.retryable)
        assertEquals(PayloadReason.ROUTE_DISABLED, outcome.reason)
        assertEquals(0, outcome.attempts)
    }

    @Test
    fun parseRun3Fallback_isTerminalAndStripsBrokenAnsi() {
        val parsed = PayloadResultParser.parse(
            "�[32mRUN_END run_id=26075-9825 done=0 reason=ROUTE_DISABLED " +
                "stage=gate attempts=0 pages=0 worker_state=not_started " +
                "cleanup_state=not_needed\nRMP_EXEC_EXIT:0",
        )

        assertTrue(parsed is Result.Success)
        val outcome = (parsed as Result.Success).data
        assertEquals(PayloadReason.ROUTE_DISABLED, outcome.reason)
        assertFalse(outcome.retryable)
    }

    @Test
    fun loaderExitAlone_isNotPayloadSuccess() {
        val parsed = PayloadResultParser.parse("RMP_EXEC_EXIT:0")
        assertEquals(Result.Error(PayloadResultError.MISSING), parsed)
    }

    @Test
    fun legacyPositiveMarkers_remainAvailableToCaller() {
        val log = "pipe-physrw-summary done=1 root=1 kaslr=1"
        val parsed = PayloadResultParser.parse(log)

        assertEquals(Result.Error(PayloadResultError.MISSING), parsed)
        assertTrue(PayloadResultParser.hasLegacySuccessMarkers(log))
    }

    @Test
    fun unknownReason_cannotEnableRetry() {
        val parsed = PayloadResultParser.parse(
            "RMP_PAYLOAD_RESULT:v1 run_id=x success=0 retryable=1 " +
                "reason=FUTURE_REASON stage=gate attempts=0 cleanup=unknown",
        )

        assertTrue(parsed is Result.Success)
        val outcome = (parsed as Result.Success).data
        assertEquals(PayloadReason.UNKNOWN, outcome.reason)
        assertFalse(outcome.retryable)
    }

    @Test
    fun summaryFallback_reportsCfiStageAndAllowsRetry() {
        val log = """
            [32m[+] pipe-physrw-summary pid=9869 done=0 root=0 kaslr=1 base=ffffffd0ad200000 slide=00000010a5200000[0m
            [*] main tcp route done=0 calls=12 success=12 step=4 errno=0
            RMP_EXEC_EXIT:0
        """.trimIndent()

        val outcome = PayloadResultParser.parseSummaryFallback(log)

        assertNotNull(outcome)
        assertFalse(outcome!!.success)
        assertTrue(outcome.retryable)
        assertEquals(PayloadReason.CFI_STAGE_FAILED, outcome.reason)
        assertEquals("cfi-step4", outcome.stage)
        assertEquals(12, outcome.attempts)
        assertEquals("9869", outcome.runId)
        // The loader exit code alone is still not a payload verdict.
        assertEquals(
            Result.Error(PayloadResultError.MISSING),
            PayloadResultParser.parse(log),
        )
    }

    @Test
    fun summaryFallback_successNeedsStageAndRoot() {
        val partial = "pipe-physrw-summary pid=1 done=1 root=0 kaslr=1"
        val complete = "pipe-physrw-summary pid=1 done=1 root=1 kaslr=1"

        val failure = PayloadResultParser.parseSummaryFallback(partial)
        assertNotNull(failure)
        assertFalse(failure!!.success)
        assertEquals(PayloadReason.NO_OBSERVED_EFFECT, failure.reason)
        assertTrue(failure.retryable)

        val success = PayloadResultParser.parseSummaryFallback(complete)
        assertNotNull(success)
        assertTrue(success!!.success)
        assertEquals(PayloadReason.OK, success.reason)
        assertFalse(success.retryable)
        assertEquals("complete", success.cleanup)
    }

    @Test
    fun summaryFallback_missingSlideIsRetryable() {
        val outcome = PayloadResultParser.parseSummaryFallback(
            "pipe-physrw-summary pid=7 done=0 root=0 kaslr=0",
        )

        assertNotNull(outcome)
        assertEquals(PayloadReason.SLIDE_STAGE_FAILED, outcome!!.reason)
        assertEquals("slide", outcome.stage)
        assertTrue(outcome.retryable)
    }

    @Test
    fun summaryFallback_withoutSummaryReturnsNull() {
        assertNull(PayloadResultParser.parseSummaryFallback("RMP_EXEC_EXIT:0"))
        assertNull(PayloadResultParser.parseSummaryFallback(""))
    }

    @Test
    fun versionedCfiStageFailure_isRetryable() {
        val parsed = PayloadResultParser.parse(
            "RMP_PAYLOAD_RESULT:v1 run_id=98-1 success=0 retryable=1 " +
                "reason=CFI_STAGE_FAILED stage=cfi-step4 attempts=12 cleanup=not_needed",
        )

        assertTrue(parsed is Result.Success)
        val outcome = (parsed as Result.Success).data
        assertEquals(PayloadReason.CFI_STAGE_FAILED, outcome.reason)
        assertTrue(outcome.retryable)
    }

    @Test
    fun conflictingResults_failClosed() {
        val parsed = PayloadResultParser.parse(
            """
            RMP_PAYLOAD_RESULT:v1 run_id=a success=0 retryable=0 reason=ROUTE_DISABLED stage=gate attempts=0 cleanup=not_needed
            RMP_PAYLOAD_RESULT:v1 run_id=b success=1 retryable=0 reason=OK stage=done attempts=1 cleanup=complete
            """.trimIndent(),
        )
        assertEquals(Result.Error(PayloadResultError.CONFLICTING), parsed)
    }
}
