package com.alex193a.rootmypixel.feature.main

import android.app.Application
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Handler
import android.os.Looper
import android.os.SystemClock
import androidx.core.content.FileProvider
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.alex193a.rootmypixel.R
import com.alex193a.rootmypixel.core.Result
import com.alex193a.rootmypixel.domain.model.InstallPhase
import com.alex193a.rootmypixel.domain.model.InstallUiState
import com.alex193a.rootmypixel.domain.model.TargetProfile
import com.alex193a.rootmypixel.domain.model.UnrootWarningUi
import com.alex193a.rootmypixel.domain.usecase.ResolveTargetUseCase
import com.alex193a.rootmypixel.feature.install.InstallActivity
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
import rikka.shizuku.Shizuku
import java.io.File
import kotlin.time.Duration.Companion.milliseconds

class MainViewModel(application: Application) : AndroidViewModel(application) {
    private val app = application
    private val resolveTargetUseCase: ResolveTargetUseCase by lazy {
        get(ResolveTargetUseCase::class.java)
    }
    private val rootShell by lazy { RootShellManager(app) }

    private val mutableState = MutableStateFlow(InstallUiState())
    private val mutableShizukuAvailable = MutableStateFlow(false)
    private val mutableReSukiSuInstalled = MutableStateFlow(false)
    private val mutableUptimeExceeded = MutableStateFlow(false)
    private val mutableCandidates = MutableStateFlow<List<TargetProfile>>(emptyList())
    private val mutableSelectedProfileId = MutableStateFlow<String?>(null)
    private var refreshJob: Job? = null

    val state: StateFlow<InstallUiState> = mutableState.asStateFlow()
    val shizukuAvailable: StateFlow<Boolean> = mutableShizukuAvailable.asStateFlow()
    val reSukiSuInstalled: StateFlow<Boolean> = mutableReSukiSuInstalled.asStateFlow()
    val uptimeExceeded: StateFlow<Boolean> = mutableUptimeExceeded.asStateFlow()
    val candidates: StateFlow<List<TargetProfile>> = mutableCandidates.asStateFlow()
    val selectedProfileId: StateFlow<String?> = mutableSelectedProfileId.asStateFlow()


    private val shizukuPermissionHandler = Handler(Looper.getMainLooper())
    private val shizukuListener = Shizuku.OnBinderReceivedListener {
        shizukuPermissionHandler.post { checkShizuku() }
    }
    private val shizukuDeadListener = Shizuku.OnBinderDeadListener {
        shizukuPermissionHandler.post { mutableShizukuAvailable.value = false }
    }
    private val shizukuPermissionListener = Shizuku.OnRequestPermissionResultListener { code, result ->
        if (code == SHIZUKU_PERMISSION_CODE) {
            shizukuPermissionHandler.post { checkShizuku() }
        }
    }

    init {
        refresh()
    }

    fun initShizuku() {
        Shizuku.addBinderReceivedListener(shizukuListener)
        Shizuku.addBinderDeadListener(shizukuDeadListener)
        Shizuku.addRequestPermissionResultListener(shizukuPermissionListener)

        if (Shizuku.pingBinder()) {
            checkShizuku()
        }
    }

    private fun checkShizuku() {
        val available = rootShell.hasShizukuShell()

        if (!available) {
            val binderAlive = try {
                Shizuku.pingBinder() && Shizuku.isPreV11().not()
            } catch (_: Exception) {
                false
            }
            if (binderAlive) {
                try {
                    if (Shizuku.checkSelfPermission() != PackageManager.PERMISSION_GRANTED) {
                        Shizuku.requestPermission(SHIZUKU_PERMISSION_CODE)
                    }
                } catch (_: Exception) {
                }
            }
        }

        mutableShizukuAvailable.value = available
    }

    override fun onCleared() {
        super.onCleared()
        Shizuku.removeBinderReceivedListener(shizukuListener)
        Shizuku.removeBinderDeadListener(shizukuDeadListener)
        Shizuku.removeRequestPermissionResultListener(shizukuPermissionListener)
    }

    fun refresh() {
        if (refreshJob?.isActive == true) return
        refreshJob = viewModelScope.launch(Dispatchers.IO) {
            mutableState.value = InstallUiState(phase = InstallPhase.Checking)
            mutableUptimeExceeded.value = SystemClock.elapsedRealtime() > UPTIME_THRESHOLD_MS

            try {
                mutableReSukiSuInstalled.value = app.packageManager
                    .getLaunchIntentForPackage(KERNELSU_NEXT_PACKAGE) != null
                val kernelSuStatus = NativeProbe.kernelSuStatus()
                val probe = NativeProbe.run()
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
                val deviceInfo = NativeProbe.readDeviceSnapshot()

                when (val result = resolveTargetUseCase.candidates(deviceInfo.toSnapshot())) {
                    is Result.Success -> {
                        val options = result.data
                        val previous = mutableSelectedProfileId.value
                        val selected = options.firstOrNull { it.profileId == previous }
                            ?: options.first()
                        mutableCandidates.value = options
                        mutableSelectedProfileId.value = selected.profileId
                        mutableState.value = InstallUiState(
                            phase = InstallPhase.Ready,
                            message = app.getString(R.string.status_not_installed),
                            probeOutput = probe,
                            log = buildString {
                                appendLine(probe)
                                appendLine("Matched profile: ${selected.profileId}")
                                appendLine("CVE: ${selected.cve} (${selected.payloadKind})")
                                appendLine("Device: ${deviceInfo.model} (${deviceInfo.device})")
                                appendLine("Kernel: ${deviceInfo.kernelRelease}")
                                appendLine("Build: ${deviceInfo.buildDisplay}")
                                appendLine("SDK: ${deviceInfo.sdkVersion}  ABI: ${deviceInfo.abi}")
                            },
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

    fun selectCve(cve: String) {
        val selected = mutableCandidates.value.firstOrNull { it.cve == cve } ?: return
        mutableSelectedProfileId.value = selected.profileId
        mutableState.update { current ->
            current.copy(log = current.log.lineSequence()
                .filterNot { it.startsWith("Selected profile:") || it.startsWith("Matched profile:") || it.startsWith("CVE:") }
                .joinToString("\n") + "\nMatched profile: ${selected.profileId}\nCVE: ${selected.cve} (${selected.payloadKind})")
        }
    }

    fun install() {
        val intent = Intent(app, InstallActivity::class.java).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            mutableSelectedProfileId.value?.let { putExtra(InstallActivity.EXTRA_PROFILE_ID, it) }
        }
        app.startActivity(intent)
    }

    fun softReboot() {
        viewModelScope.launch(Dispatchers.IO) {
            val helper = rootShell.cveHelper
            if (!helper.exists()) return@launch

            try {
                val result = rootShell.runCommand(
                    listOf(helper.absolutePath, "-c", "killall -9 system_server 2>/dev/null; true"),
                )
                android.util.Log.i("RootMyPixel", "[softReboot] ${result.output}")
            } catch (_: Exception) {
            }
        }
    }

    fun exportLog() {
        val logFile = File(app.filesDir, "exploit.log")

        // The exploit writes its own log under /data/local/tmp; the app-side
        // log lives only in memory, so persist it here to make the share sheet
        // meaningful instead of a silent no-op.
        val current = state.value
        val content = current.log.ifBlank { current.probeOutput }.trim()
        if (content.isBlank()) return

        try {
            logFile.writeText(content)
        } catch (_: Exception) {
            return
        }

        val uri = FileProvider.getUriForFile(app, "${app.packageName}.provider", logFile)
        val shareIntent = Intent(Intent.ACTION_SEND).apply {
            type = "text/plain"
            putExtra(Intent.EXTRA_STREAM, uri)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        val chooserIntent = Intent.createChooser(shareIntent, "Export exploit.log").apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        app.startActivity(chooserIntent)
    }

    fun unrootAndReboot() {
        if (mutableState.value.busy ||
            mutableState.value.phase != InstallPhase.Installed ||
            !mutableState.value.canUnrootCurrentSession
        ) return

        viewModelScope.launch(Dispatchers.IO) {
            mutableState.update {
                it.copy(
                    phase = InstallPhase.Checking,
                    message = app.getString(R.string.status_unrooting),
                    unrootWarning = null,
                )
            }
            appendUnrootLog("[*] Starting verified unroot cleanup...")

            val script = runCatching {
                app.assets.open("unroot.sh").bufferedReader().use { it.readText() }
            }.getOrElse {
                showUnrootWarning(listOf(UnrootIssue.Unknown))
                return@launch
            }

            val outcome = rootShell.executeUnrootScript(script, ::appendUnrootLog)
            if (outcome.cleanupComplete && outcome.rebootRequested) {
                appendUnrootLog("[+] Cleanup complete; reboot requested")
                delay(3000.milliseconds)
                refresh()
            } else {
                val issues = outcome.issues.toMutableList()
                if (outcome.cleanupComplete && !outcome.rebootRequested) {
                    issues += UnrootIssue.Reboot
                }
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
            appendUnrootLog("[*] User requested reboot despite incomplete cleanup")
            if (!rootShell.requestReboot(::appendUnrootLog)) {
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
        appendUnrootLog("[*] Reboot cancelled by user")
    }

    private fun showUnrootWarning(issues: List<UnrootIssue>) {
        val outcome = UnrootCommandOutcome(
            cleanupComplete = false,
            rebootRequested = false,
            transportUnavailable = UnrootIssue.RootTransport in issues,
            issues = issues.distinct(),
            hasStructuredOutput = true,
        )
        val transportAvailable = rootShell.findAvailableRootTransport() != null
        mutableState.update {
            it.copy(
                phase = InstallPhase.Installed,
                message = app.getString(R.string.status_unroot_incomplete),
                canUnrootCurrentSession = transportAvailable,
                unrootWarning = UnrootWarningUi(outcome.failedItemsText(app)),
            )
        }
        appendUnrootLog("[!] Cleanup incomplete:\n${outcome.failedItemsText(app)}")
    }

    private fun appendUnrootLog(message: String) {
        android.util.Log.i("RootMyPixel", "[unroot] $message")
        mutableState.update { current ->
            current.copy(log = (current.log + "\n" + message).trim())
        }
    }

    companion object {
        private const val SHIZUKU_PERMISSION_CODE = 101
        private const val UPTIME_THRESHOLD_MS = 5 * 60 * 1000L // 5 minutes
        private const val KERNELSU_NEXT_PACKAGE = "com.rifsxd.ksunext"
    }
}
