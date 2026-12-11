package com.alex193a.rootmypixel.domain.model

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class MissingVerdictClassifierTest {

    @Test
    fun blankLog_isNoOutput() {
        assertEquals(MissingVerdictCause.NO_OUTPUT, MissingVerdictClassifier.classify(""))
        assertEquals(MissingVerdictCause.NO_OUTPUT, MissingVerdictClassifier.classify("   \n  "))
    }

    @Test
    fun onlyAppExitMarker_isNoOutput_notPayloadEvidence() {
        // RMP_EXEC_EXIT is the app's own log-tail marker, not payload output.
        assertEquals(
            MissingVerdictCause.NO_OUTPUT,
            MissingVerdictClassifier.classify("RMP_EXEC_EXIT:0"),
        )
    }

    @Test
    fun payloadOutputWithoutVerdict_isInterrupted() {
        // Mirrors the shiba field log: payload ran, KASLR ok, then cut off
        // mid-sweep at page 9 with no done=/summary line (panic / reboot).
        val log = """
            [+] slide-kaslr-ok pid=6966 base=ffffffe1c2600000 slide=00000021ba600000
            [] main tcp route enter page=ffffff88224d0000 fake_lock=ffffff88224d1350
            [] consumer sched_setattr seq=16 ret=0 errno=0 tid=21626
            [*] main tcp route page=9 cfi misses=1 refresh
            RMP_EXEC_EXIT:0
        """.trimIndent()

        assertEquals(MissingVerdictCause.INTERRUPTED, MissingVerdictClassifier.classify(log))
    }

    @Test
    fun structuredResultLine_isVerdict_returnsNull() {
        val log = "RMP_PAYLOAD_RESULT:v1 run_id=1 success=0 retryable=1 " +
            "reason=CFI_STAGE_FAILED stage=cfi-step4 attempts=12 cleanup=not_needed"
        assertNull(MissingVerdictClassifier.classify(log))
    }

    @Test
    fun summaryLine_isVerdict_returnsNull() {
        val log = "pipe-physrw-summary pid=1 done=0 root=0 kaslr=1\n" +
            "main tcp route done=0 calls=12 success=12 step=4 errno=0"
        assertNull(MissingVerdictClassifier.classify(log))
    }

    @Test
    fun legacyRunEnd_isVerdict_returnsNull() {
        val log = "RUN_END run_id=1 done=0 reason=ROUTE_DISABLED stage=gate " +
            "attempts=0 cleanup_state=not_needed"
        assertNull(MissingVerdictClassifier.classify(log))
    }

    @Test
    fun interruptedDetection_stripsAnsiBeforeCheckingMarkers() {
        // Summary wrapped in ANSI colour codes must still count as a verdict.
        val log = "[32m[+] pipe-physrw-summary pid=1 done=0 root=0 kaslr=1[0m"
        assertNull(MissingVerdictClassifier.classify(log))
    }
}
