package com.alex193a.rootmypixel.feature.install

import android.app.Application
import android.content.pm.PackageManager
import android.os.SystemClock
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.alex193a.rootmypixel.R
import com.alex193a.rootmypixel.core.Result
import com.alex193a.rootmypixel.domain.model.InstallPhase
import com.alex193a.rootmypixel.domain.model.InstallUiState
import com.alex193a.rootmypixel.domain.model.MissingVerdictCause
import com.alex193a.rootmypixel.domain.model.MissingVerdictClassifier
import com.alex193a.rootmypixel.domain.model.PayloadExecutionError
import com.alex193a.rootmypixel.domain.model.PayloadReason
import com.alex193a.rootmypixel.domain.model.PayloadResultError
import com.alex193a.rootmypixel.domain.model.PayloadResultParser
import com.alex193a.rootmypixel.domain.model.PayloadRunOutcome
import com.alex193a.rootmypixel.domain.model.TargetProfile
import com.alex193a.rootmypixel.domain.model.UnrootWarningUi
import com.alex193a.rootmypixel.domain.model.VerifiedPayloads
import com.alex193a.rootmypixel.domain.usecase.DownloadPayloadsUseCase
import com.alex193a.rootmypixel.domain.usecase.ResolveTargetUseCase
import com.alex193a.rootmypixel.utils.KernelSuInstallChecks
import com.alex193a.rootmypixel.utils.NativeProbe
import com.alex193a.rootmypixel.utils.RootShellManager
import com.alex193a.rootmypixel.utils.UnrootCommandOutcome
import com.alex193a.rootmypixel.utils.UnrootIssue
import com.alex193a.rootmypixel.utils.toSnapshot
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import org.koin.java.KoinJavaComponent.get
import java.io.File
import kotlin.time.Duration.Companion.milliseconds

data class TargetCatalogUiState(
    val loading: Boolean = false,
    val profiles: List<TargetProfile> = emptyList(),
    val error: String? = null,
)

class InstallViewModel(application: Application) : AndroidViewModel(application) {
    private val app = application
    private val resolveTargetUseCase: ResolveTargetUseCase by lazy {
        get(ResolveTargetUseCase::class.java)
    }
    private val downloadPayloadsUseCase: DownloadPayloadsUseCase by lazy {
        get(DownloadPayloadsUseCase::class.java)
    }
    private val rootShell by lazy { RootShellManager(app) }

    private val mutableState = MutableStateFlow(InstallUiState())
    private val mutableTargetCatalog = MutableStateFlow(TargetCatalogUiState())
    private var discoveryJob: Job? = null
    private var installJob: Job? = null
    private var unrootCapabilityJob: Job? = null

    val state: StateFlow<InstallUiState> = mutableState.asStateFlow()
    val targetCatalog: StateFlow<TargetCatalogUiState> = mutableTargetCatalog.asStateFlow()

    init {
        refresh()
    }

    fun refresh() {
        if (installJob?.isActive == true) return
        discoveryJob?.cancel()
        discoveryJob = viewModelScope.launch(Dispatchers.IO) {
            try {
                val probe = NativeProbe.run()
                val kernelSuStatus = NativeProbe.kernelSuStatus()
                if (kernelSuStatus.isActive) {
                    val rootTransport = rootShell.findAvailableRootTransport()
                    mutableState.value = InstallUiState(
                        phase = InstallPhase.Installed,
                        message = app.getString(R.string.status_ksu_active),
                        probeOutput = probe,
                        log = buildString {
                            appendLine(probe)
                            appendLine(
                                "KernelSU UAPI root-profile grant for this app: " +
                                        kernelSuStatus.appRootGranted,
                            )
                            append(
                                rootTransport?.let {
                                    "[+] Unroot root transport verified: ${it.label}"
                                } ?: "[!] No usable root transport for Unroot",
                            )
                        },
                        canUnrootCurrentSession = rootTransport != null,
                    )
                    return@launch
                }
                val snapshot = NativeProbe.readDeviceSnapshot().toSnapshot()

                when (val result = resolveTargetUseCase(snapshot)) {
                    is Result.Success -> {
                        val profile = result.data
                        mutableState.value = InstallUiState(
                            phase = InstallPhase.Ready,
                            message = app.getString(R.string.status_not_installed),
                            probeOutput = probe,
                            log = "$probe\n${app.getString(
                                R.string.log_profile, profile.profileId)}",
                        )
                    }
                    is Result.Error -> {
                        mutableState.value = InstallUiState(
                            phase = InstallPhase.Failed,
                            message = app.getString(R.string.status_support_failed),
                            probeOutput = probe,
                            log = "$probe\n[-] ${result.error.message}",
                        )
                    }
                }
            } catch (error: Throwable) {
                if (error is CancellationException) throw error
                mutableState.value = InstallUiState(
                    phase = InstallPhase.Failed,
                    message = app.getString(R.string.status_support_failed),
                    log = "[-] ${error.message ?: error.javaClass.simpleName}",
                )
            }
        }
    }

    fun install(profileId: String? = null, permissiveOnly: Boolean = false) {
        if (installJob?.isActive == true ||
            mutableState.value.phase == InstallPhase.Installed) return
        discoveryJob?.cancel()

        installJob = viewModelScope.launch(Dispatchers.IO) {
            mutableState.value = InstallUiState(
                phase = InstallPhase.Checking,
                probeOutput = mutableState.value.probeOutput,
            )
            try {
                setPhase(InstallPhase.Checking, app.getString(R.string.status_checking))
                val snapshot = NativeProbe.readDeviceSnapshot().toSnapshot()

                val profile = when {
                    profileId != null -> {
                        when (val r = resolveTargetUseCase(profileId)) {
                            is Result.Success -> r.data
                            is Result.Error ->
                                throw IllegalStateException(r.error.message)
                        }
                    }
                    else -> {
                        when (val r = resolveTargetUseCase(snapshot)) {
                            is Result.Success -> r.data
                            is Result.Error ->
                                throw IllegalStateException(r.error.message)
                        }
                    }
                }
                appendLog(app.getString(R.string.log_profile, profile.profileId))

                setPhase(InstallPhase.Downloading, "Preparing payloads…")
                val payloads = when (
                    val r = downloadPayloadsUseCase(profile) { appendLog("[*] $it") }
                ) {
                    is Result.Success -> r.data
                    is Result.Error ->
                        throw IllegalStateException(r.error.message)
                }
                appendLog("Payloads extracted from APK")

                val useShizuku = rootShell.hasShizukuShell()
                require(useShizuku) {
                    app.getString(R.string.error_shizuku_required)
                }
                appendLog("[*] Using Shizuku shell access: $useShizuku")

                setPhase(InstallPhase.Exploiting, app.getString(R.string.status_exploit))
                when (val exploitResult = executeExploit(payloads)) {
                    is Result.Success -> Unit
                    is Result.Error -> {
                        val error = exploitResult.error
                        appendLog("[-] ${error.message}")
                        mutableState.update {
                            it.copy(
                                phase = InstallPhase.Failed,
                                message = error.message,
                                retryAllowed = error.retryable,
                            )
                        }
                        return@launch
                    }
                }

                if (permissiveOnly) {
                    setPhase(InstallPhase.Installed, "SELinux permissive + root shell ready")
                    appendLog("Install complete — permissive mode, KernelSU skipped")
                    val rootTransport = rootShell.findAvailableRootTransport()
                    mutableState.update {
                        it.copy(canUnrootCurrentSession = rootTransport != null)
                    }
                    appendLog(
                        rootTransport?.let {
                            "[+] Unroot root transport verified: ${it.label}"
                        } ?: "[!] Current-install root shell is unavailable",
                    )
                } else {
                    setPhase(InstallPhase.LoadingKernelSu, app.getString(R.string.status_loading_ksu))
                    installKernelSu(payloads)

                    setPhase(InstallPhase.Installed, app.getString(R.string.status_ksu_active))
                    appendLog(app.getString(R.string.log_install_complete))
                    val rootTransport = rootShell.findAvailableRootTransport()
                    mutableState.update {
                        it.copy(canUnrootCurrentSession = rootTransport != null)
                    }
                    appendLog(
                        if (rootTransport != null) {
                            "[+] Unroot root transport verified: ${rootTransport.label}"
                        } else {
                            "[!] No usable root transport for Unroot; grant this app root in ReSukiSU Manager"
                        },
                    )
                }
            } catch (error: Throwable) {
                if (error is CancellationException) throw error
                appendLog("[-] ${error.message ?: error.javaClass.simpleName}")
                setPhase(
                    InstallPhase.Failed,
                    error.message ?: app.getString(R.string.status_install_failed),
                )
            }
        }
    }

    // --- Exploit execution ---

    private suspend fun executeExploit(
        payloads: VerifiedPayloads,
    ): Result<Unit, PayloadExecutionError> {
        return when (val result = executeExploitViaShizuku(payloads)) {
            is Result.Success -> {
                appendLog(app.getString(R.string.log_bootstrap_root))
                Result.Success(Unit)
            }
            is Result.Error -> result
        }
    }

    private suspend fun executeExploitViaShizuku(
        payloads: VerifiedPayloads,
    ): Result<Unit, PayloadExecutionError> {
        val helper = rootShell.cveHelper
        require(helper.exists()) { app.getString(R.string.error_helper_unavailable) }

        val handle = rootShell.bindExploitService()
            ?: throw IllegalStateException("Failed to bind Shizuku UserService")

        try {
            val logPrefix = mutableState.value.log
            handle.service.startExploit(
                payloads.exploit.readBytes(),
                helper.readBytes(),
                "/data/local/tmp/exploit.log",
                payloads.payloadKind == com.alex193a.rootmypixel.domain.model.PayloadKind.STANDALONE,
            )

            val startedAt = SystemClock.elapsedRealtime()
            var lastProgressAt = startedAt
            var lastRawLog = ""

            while (handle.service.isRunning) {
                val remoteLog = handle.service.getLog()
                // Bound the file log: a full `cat` would exceed the ~1 MB binder
                // transaction limit and could block on a full pipe.
                val fileLog = handle.service.exec(
                    "tail -c $REMOTE_FILE_LOG_LIMIT /data/local/tmp/exploit.log 2>/dev/null || true",
                )
                val currentLog = if (fileLog.length > remoteLog.length) fileLog else remoteLog

                if (currentLog != lastRawLog) {
                    publishLog(logPrefix, currentLog)
                    lastRawLog = currentLog
                    lastProgressAt = SystemClock.elapsedRealtime()
                }
                val now = SystemClock.elapsedRealtime()
                require(now - lastProgressAt < EXPLOIT_STALL_MILLIS) {
                    app.getString(R.string.error_exploit_stalled)
                }
                require(now - startedAt < EXPLOIT_TOTAL_MILLIS) {
                    app.getString(R.string.error_exploit_timeout)
                }
                delay(LOG_POLL_INTERVAL)
            }

            val exitCode = handle.service.waitFor()
            val remoteLog = handle.service.getLog()
            val fileLog = handle.service.exec(
                "tail -c $REMOTE_FILE_LOG_LIMIT /data/local/tmp/exploit.log 2>/dev/null || true",
            )
            val finalLog = listOf(remoteLog, fileLog)
                .filter(String::isNotBlank)
                .distinct()
                .joinToString("\n")
            if (finalLog.isNotBlank()) {
                publishLog(logPrefix, finalLog)
            }

            var reported: PayloadRunOutcome? = null
            var parseError: String? = null
            when (val parsed = PayloadResultParser.parse(finalLog)) {
                is Result.Success -> reported = parsed.data
                is Result.Error -> parseError = parsed.error.message
            }
            val outcome = reported ?: PayloadResultParser.parseSummaryFallback(finalLog)

            // The payload's own verdict wins over the loader exit code: a failing
            // exploit names the stage it died at, which is what the user and the
            // retry policy need. A contradiction (success reported but the loader
            // failed) fails closed on the exit code, as does a log with no verdict.
            if (outcome == null || (outcome.success && exitCode != 0)) {
                if (exitCode != 0) {
                    return Result.Error(
                        PayloadExecutionError(
                            message = app.getString(R.string.error_payload_exit, exitCode, ""),
                            retryable = true,
                        ),
                    )
                }
                if (PayloadResultParser.hasLegacySuccessMarkers(finalLog)) {
                    return Result.Success(Unit)
                }
                // No verdict line. If the log was cut short mid-run (payload
                // output present, no verdict), the device most likely panicked
                // and rebooted or the payload process died — a race that a
                // fresh run can win, so surface a retryable crash message
                // instead of a terminal "result is missing".
                return when (MissingVerdictClassifier.classify(finalLog)) {
                    MissingVerdictCause.INTERRUPTED -> Result.Error(
                        PayloadExecutionError(
                            message = app.getString(R.string.error_exploit_interrupted),
                            retryable = true,
                            reason = PayloadReason.UNKNOWN,
                        ),
                    )
                    else -> Result.Error(
                        PayloadExecutionError(
                            message = parseError ?: PayloadResultError.MISSING.message,
                            retryable = false,
                        ),
                    )
                }
            }
            if (!outcome.success) {
                appendLog(
                    "[-] payload reason=${outcome.reason.name} stage=${outcome.stage} " +
                        "attempts=${outcome.attempts} retryable=${outcome.retryable}",
                )
                val message = when (outcome.reason) {
                    PayloadReason.ROUTE_DISABLED ->
                        app.getString(R.string.error_route_disabled)
                    PayloadReason.CFI_STAGE_FAILED ->
                        app.getString(R.string.error_cfi_stage, outcome.stage)
                    else ->
                        app.getString(R.string.error_payload_failed, outcome.reason.name)
                }
                return Result.Error(
                    PayloadExecutionError(
                        message = message,
                        retryable = outcome.retryable,
                        reason = outcome.reason,
                    ),
                )
            }
            if (reported == null && !PayloadResultParser.hasLegacySuccessMarkers(finalLog)) {
                return Result.Error(
                    PayloadExecutionError(
                        message = app.getString(R.string.error_success_marker),
                        retryable = false,
                        reason = outcome.reason,
                    ),
                )
            }
            return Result.Success(Unit)
        } finally {
            persistLogNow()
            rootShell.unbindExploitService(handle)
        }
    }

    // --- KernelSU ---

    private fun installKernelSu(payloads: VerifiedPayloads) {
        val ksudSource = payloads.kernelSu.absolutePath
        val ksudDest = "/data/local/tmp/ksud-pixel"
        val helper = rootShell.cveHelper

        // 1. Wait for daemon to be ready. A missing socket is not conclusive:
        // the bounded helper retries below still allow a slow daemon to start.
        if (!awaitDaemonSocket()) {
            appendLog(
                "[!] Root daemon socket not available after " +
                    "${DAEMON_SOCKET_TIMEOUT_MILLIS / 1000}s; probing root helper...",
            )
        }
        diagnoseDaemon()

        // 2. Stage ksud via daemon root (cp + chmod + chown)
        appendLog("[*] Staging ReSukiSU binary...")
        val stageCmd = "cp '$ksudSource' $ksudDest && chmod 755 $ksudDest && " +
            "chown root:root $ksudDest"
        var stageSuccess = false
        for (attempt in 1..STAGE_ATTEMPTS) {
            val result = rootShell.runHelper(helper, "-c", stageCmd)
            if (result.code == 0) {
                val verify = rootShell.runHelper(helper, "-c", "ls -la $ksudDest")
                if (verify.output.contains("rwxr-xr-x") ||
                    verify.output.contains("-rwxr-xr-x")) {
                    appendLog("ReSukiSU staged: ${verify.output.trim()}")
                    stageSuccess = true
                    break
                }
            }
            appendLog("[!] Stage attempt $attempt: code=${result.code} ${result.output.take(120)}")
            Thread.sleep(1000)
        }
        require(stageSuccess) {
            app.getString(R.string.error_ksu_stage, "stage failed after $STAGE_ATTEMPTS attempts")
        }

        // 3. Execute late-load via daemon root
        appendLog("[*] Triggering KernelSU late-load (kmi=${payloads.kmi})...")
        val lateResult = rootShell.runHelper(helper, "-c",
            "$ksudDest late-load --kmi ${payloads.kmi}")
        if (lateResult.output.isNotBlank()) {
            appendLog(lateResult.output.take(2000))
        }

        // 4. Verify the driver itself. ReSukiSU LKM mode does not create the
        // legacy filesystem paths that were previously probed here.
        verifyKernelSuLoaded(helper, ksudDest, lateResult)

        // 5. Register only a known ReSukiSU production manager signature.
        // Package name alone is not a sufficient trust boundary for a root manager.
        registerManager(helper, ksudDest)

        appendLog(app.getString(R.string.log_ksu_control_verified))
    }

    private fun verifyKernelSuLoaded(
        helper: File,
        ksudDest: String,
        lateResult: RootShellManager.CommandResult,
    ) {
        var nativeStatus = NativeProbe.KernelSuStatus()
        var debugResult = RootShellManager.CommandResult(-1, "not attempted")
        var moduleResult = RootShellManager.CommandResult(-1, "not attempted")

        for (attempt in 1..VERIFY_ATTEMPTS) {
            nativeStatus = NativeProbe.kernelSuStatus()
            if (nativeStatus.isActive) {
                appendLog(
                    "[+] KernelSU verified through UAPI (attempt $attempt): " +
                        "version=${nativeStatus.version} flags=0x${nativeStatus.flags.toString(16)} " +
                        "uapi=${nativeStatus.uapiVersion}",
                )
                return
            }

            debugResult = rootShell.runHelper(helper, "-c", "$ksudDest debug info")
            if (debugResult.code == 0 &&
                KernelSuInstallChecks.debugInfoShowsActiveKernelSu(debugResult.output)
            ) {
                appendLog(
                    "[+] KernelSU verified through ksud (attempt $attempt):\n" +
                        debugResult.output.take(500),
                )
                return
            }

            moduleResult = rootShell.runHelper(helper, "-c", "grep '^kernelsu ' /proc/modules")
            if (moduleResult.code == 0 &&
                KernelSuInstallChecks.procModulesShowsActiveKernelSu(moduleResult.output)
            ) {
                appendLog(
                    "[+] KernelSU verified through /proc/modules (attempt $attempt): " +
                        moduleResult.output.take(200),
                )
                return
            }

            Thread.sleep(VERIFY_RETRY_DELAY_MILLIS)
        }

        val diagnostics = buildString {
            append("late-load output: ")
            append(lateResult.output.ifBlank { "<empty>" }.take(300))
            append("; native probe: present=${nativeStatus.driverPresent}, ")
            append("responsive=${nativeStatus.driverResponsive}, version=${nativeStatus.version}")
            append("; ksud debug (${debugResult.code}): ")
            append(debugResult.output.ifBlank { "<empty>" }.take(300))
            append("; /proc/modules (${moduleResult.code}): ")
            append(moduleResult.output.ifBlank { "<empty>" }.take(200))
        }
        throw IllegalStateException(
            app.getString(R.string.error_ksu_verify, lateResult.code, diagnostics),
        )
    }

    private fun registerManager(helper: File, ksudDest: String) {
        val apkPath = runCatching {
            app.packageManager.getApplicationInfo(
                RESUKISU_PACKAGE,
                PackageManager.ApplicationInfoFlags.of(0),
            ).sourceDir
        }.getOrNull()

        if (apkPath.isNullOrBlank()) {
            appendLog("[!] ReSukiSU manager not installed — skipping registration")
            return
        }

        appendLog("[*] Verifying the installed ReSukiSU manager signature...")
        val signatureResult = rootShell.runHelper(
            helper,
            "-c",
            "$ksudDest debug get-sign ${rootShell.shellQuote(apkPath)}",
        )
        if (signatureResult.code != 0) {
            appendLog(
                "[!] Manager signature verification failed (${signatureResult.code}): " +
                    signatureResult.output.ifBlank { "no output" }.take(200),
            )
            return
        }

        val signature = KernelSuInstallChecks.parseManagerSignature(signatureResult.output)
        if (signature == null || !KernelSuInstallChecks.isTrustedManagerSignature(signature)) {
            appendLog(
                "[!] Installed manager signature is not trusted; registration skipped: " +
                    signatureResult.output.ifBlank { "unrecognised output" }.take(200),
            )
            return
        }

        appendLog("[*] Registering the ReSukiSU manager with the module...")
        val setResult = rootShell.runHelper(
            helper,
            "-c",
            "$ksudDest kernel dynamic-manager set ${signature.size} ${signature.hash}",
        )
        if (setResult.code != 0) {
            appendLog(
                "[!] Manager registration failed (${setResult.code}): " +
                    setResult.output.ifBlank { "no output" }.take(200),
            )
            return
        }

        val getResult = rootShell.runHelper(helper, "-c", "$ksudDest kernel dynamic-manager get")
        val registeredSignature = if (getResult.code == 0) {
            KernelSuInstallChecks.parseManagerSignature(getResult.output)
        } else {
            null
        }
        if (registeredSignature != signature) {
            appendLog(
                "[!] Manager registration could not be confirmed (${getResult.code}): " +
                    getResult.output.ifBlank { "no output" }.take(200),
            )
            return
        }

        appendLog("[+] ReSukiSU manager registered and verified")
    }

    fun refreshUnrootAvailability() {
        if (installJob?.isActive == true ||
            mutableState.value.phase != InstallPhase.Installed ||
            unrootCapabilityJob?.isActive == true
        ) return

        unrootCapabilityJob = viewModelScope.launch(Dispatchers.IO) {
            val rootTransport = rootShell.findAvailableRootTransport()
            mutableState.update {
                it.copy(canUnrootCurrentSession = rootTransport != null)
            }
            appendLog(
                rootTransport?.let {
                    "[+] Unroot root transport verified: ${it.label}"
                }
                    ?: "[!] No usable root transport for Unroot; grant this app root in ReSukiSU Manager",
            )
        }
    }

    fun unrootCurrentSession() {
        if (mutableState.value.phase != InstallPhase.Installed ||
            !mutableState.value.canUnrootCurrentSession
        ) return

        viewModelScope.launch(Dispatchers.IO) {
            mutableState.update {
                it.copy(
                    phase = InstallPhase.Checking,
                    message = app.getString(R.string.status_unrooting),
                    canUnrootCurrentSession = false,
                )
            }
            appendLog("[*] Verifying an Unroot root transport...")

            val rootTransport = rootShell.findAvailableRootTransport()
            if (rootTransport == null) {
                appendLog("[-] Neither the app su grant nor the current CVE root shell is available")
                showUnrootWarning(UnrootIssue.affectedByMissingTransport, canRetry = false)
                return@launch
            }
            appendLog("[+] Using ${rootTransport.label}")

            val command = runCatching {
                app.assets.open("unroot.sh").bufferedReader().use { it.readText() }
            }.getOrElse {
                showUnrootWarning(listOf(UnrootIssue.Unknown))
                return@launch
            }
            appendLog("[*] Removing privileged root state...")
            val outcome = rootShell.executeUnrootScript(command, ::appendLog)
            if (outcome.cleanupComplete && outcome.rebootRequested) {
                appendLog("[+] Cleanup complete; reboot requested")
            } else {
                val issues = outcome.issues.toMutableList()
                if (outcome.cleanupComplete && !outcome.rebootRequested) {
                    issues += UnrootIssue.Reboot
                }
                if (!outcome.hasStructuredOutput) issues += UnrootIssue.Unknown
                showUnrootWarning(issues)
            }
        }
    }

    fun continueUnrootReboot() {
        if (mutableState.value.unrootWarning == null) return
        viewModelScope.launch(Dispatchers.IO) {
            mutableState.update {
                it.copy(
                    phase = InstallPhase.Checking,
                    message = app.getString(R.string.status_unrooting),
                    unrootWarning = null,
                )
            }
            appendLog("[*] User requested reboot despite incomplete cleanup")

            if (!rootShell.requestReboot(::appendLog)) {
                showUnrootWarning(listOf(UnrootIssue.Reboot))
            }
        }
    }

    fun cancelUnrootReboot() {
        mutableState.update {
            it.copy(
                phase = InstallPhase.Installed,
                message = app.getString(R.string.status_unroot_incomplete),
                unrootWarning = null,
            )
        }
        appendLog("[*] Reboot cancelled by user")
    }

    private fun showUnrootWarning(
        issues: List<UnrootIssue>,
        canRetry: Boolean? = null,
    ) {
        val outcome = UnrootCommandOutcome(
            cleanupComplete = false,
            rebootRequested = false,
            transportUnavailable = UnrootIssue.RootTransport in issues,
            issues = issues.distinct(),
            hasStructuredOutput = true,
        )
        val canRetryNow = canRetry ?: (rootShell.findAvailableRootTransport() != null)
        mutableState.update {
            it.copy(
                phase = InstallPhase.Installed,
                message = app.getString(R.string.status_unroot_incomplete),
                canUnrootCurrentSession = canRetryNow,
                unrootWarning = UnrootWarningUi(outcome.failedItemsText(app)),
            )
        }
    }

    private fun awaitDaemonSocket(): Boolean {
        val sock = File("/data/local/tmp/temp_su.sock")
        val deadline = SystemClock.elapsedRealtime() + DAEMON_SOCKET_TIMEOUT_MILLIS
        while (SystemClock.elapsedRealtime() < deadline) {
            if (sock.exists()) return true
            Thread.sleep(500)
        }
        return sock.exists()
    }

    private fun diagnoseDaemon() {
        try {
            val helper = rootShell.cveHelper
            if (!helper.exists()) {
                appendLog("[diag] helper binary missing")
                return
            }
            val suCheck = rootShell.runHelper(helper, "-c",
                "ls -la /apex/com.android.virt/bin/su /data/local/tmp/su 2>/dev/null || echo 'not found'")
            appendLog("[diag] su binaries: ${suCheck.output.take(200)}")

            val sockCheck = File("/data/local/tmp/temp_su.sock")
            appendLog("[diag] socket file: ${if (sockCheck.exists()) "present" else "NOT FOUND"}")

            val logCheck = rootShell.runHelper(helper, "-c",
                "cat /data/local/tmp/su_daemon.log 2>/dev/null || echo 'empty'")
            appendLog("[diag] daemon log: ${logCheck.output.take(300)}")
        } catch (e: Exception) {
            appendLog("[diag] error: ${e.message}")
        }
    }

    fun softReboot() {
        viewModelScope.launch(Dispatchers.IO) {
            val helper = rootShell.cveHelper
            if (!helper.exists()) return@launch
            val result = rootShell.runHelper(helper, "-c",
                "killall -9 system_server 2>/dev/null; true")
            appendLog("[*] Soft reboot triggered (exit ${result.code})")
        }
    }

    // --- UI helpers ---

    private fun setPhase(phase: InstallPhase, message: String) {
        mutableState.update { it.copy(phase = phase, message = message) }
        appendLog("[*] $message")
    }

    private fun publishLog(prefix: String, rawLog: String) {
        val sanitizedLog = PayloadResultParser.sanitizeForDisplay(rawLog)
        mutableState.update {
            it.copy(
                log = listOf(prefix, sanitizedLog)
                    .filter(String::isNotBlank)
                    .joinToString("\n")
                    .takeLast(MAX_LOG_CHARS),
            )
        }
        scheduleLogPersist()
    }

    private fun appendLog(line: String) {
        val cleanLine = line.trim()
        if (cleanLine.isBlank()) return
        mutableState.update { current ->
            current.copy(
                log = (current.log + "\n" + cleanLine)
                    .trim()
                    .takeLast(MAX_LOG_CHARS),
            )
        }
        scheduleLogPersist()
    }

    // --- Log persistence (survives an app death / device reboot) ---

    private val logFile: File by lazy { File(app.filesDir, "last-exploit.log") }
    private var logPersistJob: Job? = null
    @Volatile private var lastPersistedLog: String = ""

    /**
     * Coalesce log writes: the binder poll fires every 250 ms, so persisting on
     * every update would thrash flash. A short trailing debounce writes the
     * latest buffer once updates settle; [persistLogNow] forces a final write.
     */
    private fun scheduleLogPersist() {
        if (logPersistJob?.isActive == true) return
        logPersistJob = viewModelScope.launch(Dispatchers.IO) {
            delay(LOG_PERSIST_DEBOUNCE_MILLIS)
            persistLogNow()
        }
    }

    private fun persistLogNow() {
        val snapshot = mutableState.value.log
        if (snapshot == lastPersistedLog) return
        runCatching {
            logFile.writeText(snapshot)
            lastPersistedLog = snapshot
        }
    }

    /** Absolute path of the persisted log, surfaced so a tester can pull it
     * after a reboot (the in-memory log is lost if the app process dies). */
    fun persistedLogPath(): String = logFile.absolutePath

    companion object {
        private const val EXPLOIT_STALL_MILLIS = 600_000L
        private const val EXPLOIT_TOTAL_MILLIS = 1_800_000L

        // 256 KiB is plenty for on-screen debugging and export, while staying
        // an order of magnitude below the binder limit and cheap to recompose.
        private const val MAX_LOG_CHARS = 256 * 1024
        private const val LOG_PERSIST_DEBOUNCE_MILLIS = 400L

        // Matches ExploitService.MAX_LOG so one file-log read never exceeds
        // a single binder transaction.
        private const val REMOTE_FILE_LOG_LIMIT = 256_000

        private const val STAGE_ATTEMPTS = 5
        private const val VERIFY_ATTEMPTS = 10
        private const val VERIFY_RETRY_DELAY_MILLIS = 500L
        private const val DAEMON_SOCKET_TIMEOUT_MILLIS = 15_000L
        private val LOG_POLL_INTERVAL = 250.milliseconds
        private const val RESUKISU_PACKAGE = "com.resukisu.resukisu"
    }
}
