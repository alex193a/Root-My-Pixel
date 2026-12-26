package com.alex193a.rootmypixel.utils

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class KernelSuInstallChecksTest {

    @Test
    fun `debug info requires a positive KernelSU version`() {
        assertTrue(
            KernelSuInstallChecks.debugInfoShowsActiveKernelSu(
                """
                version: 35040
                full_version: v4.1.0-88dbc786@KernelSU-Next
                runtime_mode: late-load
                """.trimIndent(),
            ),
        )
        assertFalse(KernelSuInstallChecks.debugInfoShowsActiveKernelSu("version: 0"))
        assertFalse(KernelSuInstallChecks.debugInfoShowsActiveKernelSu("connection refused"))
    }

    @Test
    fun `proc modules fallback requires the exact kernelsu module`() {
        assertTrue(
            KernelSuInstallChecks.procModulesShowsActiveKernelSu(
                "kernelsu 114688 1 - Live 0x0000000000000000",
            ),
        )
        assertFalse(
            KernelSuInstallChecks.procModulesShowsActiveKernelSu(
                "not_kernelsu 114688 1 - Live 0x0000000000000000",
            ),
        )
    }


}
