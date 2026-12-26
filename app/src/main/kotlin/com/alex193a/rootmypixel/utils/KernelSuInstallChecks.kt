package com.alex193a.rootmypixel.utils

internal object KernelSuInstallChecks {
    private val versionLine = Regex("(?m)^version:\\s*([1-9][0-9]*)\\s*$")
    private val kernelModuleLine = Regex("(?m)^kernelsu\\s+.+$")
    fun debugInfoShowsActiveKernelSu(output: String): Boolean =
        versionLine.containsMatchIn(output)

    fun procModulesShowsActiveKernelSu(output: String): Boolean =
        kernelModuleLine.containsMatchIn(output)

}
