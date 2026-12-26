package com.alex193a.rootmypixel.utils

import android.app.Application
import android.content.ComponentName
import android.content.ServiceConnection
import android.content.pm.PackageManager
import android.os.IBinder
import com.alex193a.rootmypixel.shizuku.ExploitService
import com.alex193a.rootmypixel.shizuku.IExploitService
import rikka.shizuku.Shizuku
import java.io.File
import java.io.IOException
import java.util.concurrent.CountDownLatch
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicReference
import kotlin.concurrent.thread

/**
 * Shared root-shell plumbing for both ViewModels: Shizuku UserService binding,
 * process execution with concurrent stream draining (a child that fills the
 * 64 KiB pipe buffer would otherwise block forever while we wait for its exit),
 * root transport discovery, unroot script execution and reboot requests.
 *
 * Every method is blocking and must be called from a worker dispatcher.
 */
class RootShellManager(private val app: Application) {

    enum class RootTransport(val label: String) {
        AppSu("KernelSU Next app su"),
        AppCveHelper("current-install CVE helper"),
        ShizukuCveSu("current-install CVE su via Shizuku"),
    }

    data class CommandResult(val code: Int, val output: String)

    data class ShizukuServiceHandle(
        val service: IExploitService,
        val conn: ServiceConnection,
    )

    /** Root helper shipped as a native library of this APK. */
    val cveHelper: File
        get() = File(app.applicationInfo.nativeLibraryDir, "libcve43499root.so")

    // --- Shizuku ---

    fun hasShizukuShell(): Boolean = try {
        Shizuku.pingBinder() &&
            Shizuku.isPreV11().not() &&
            Shizuku.checkSelfPermission() == PackageManager.PERMISSION_GRANTED &&
            Shizuku.getUid() == 2000
    } catch (_: Exception) {
        false
    }

    fun bindExploitService(): ShizukuServiceHandle? {
        val args = userServiceArgs()

        // AtomicReference keeps the connected binder visible to this thread,
        // while the latch closes the missed-notification window.
        val serviceRef = AtomicReference<IExploitService?>(null)
        val connected = CountDownLatch(1)
        val conn = object : ServiceConnection {
            override fun onServiceConnected(name: ComponentName?, binder: IBinder?) {
                serviceRef.set(IExploitService.Stub.asInterface(binder))
                connected.countDown()
            }

            override fun onServiceDisconnected(name: ComponentName?) {
                serviceRef.set(null)
            }
        }

        Shizuku.bindUserService(args, conn)

        try {
            if (serviceRef.get() == null) {
                connected.await(BIND_TIMEOUT_MILLIS, TimeUnit.MILLISECONDS)
            }
        } catch (_: InterruptedException) {
            Thread.currentThread().interrupt()
            Shizuku.unbindUserService(args, conn, true)
            return null
        }

        val service = serviceRef.get()
        if (service == null) {
            Shizuku.unbindUserService(args, conn, true)
            return null
        }
        return ShizukuServiceHandle(service, conn)
    }

    fun unbindExploitService(handle: ShizukuServiceHandle) {
        Shizuku.unbindUserService(userServiceArgs(), handle.conn, true)
    }

    private fun userServiceArgs() = Shizuku.UserServiceArgs(
        ComponentName(app.packageName, ExploitService::class.java.name),
    )
        .daemon(false)
        .processNameSuffix("exploit_service")
        .version(2)

    // --- Process execution ---

    fun runCommand(
        command: List<String>,
        timeoutSeconds: Long = COMMAND_TIMEOUT_SECONDS,
    ): CommandResult {
        val process = ProcessBuilder(command).redirectErrorStream(true).start()
        return collectProcessOutput(process, timeoutSeconds)
    }

    fun runHelper(helper: File, vararg arguments: String): CommandResult {
        for (attempt in 1..HELPER_ATTEMPTS) {
            val result = runCommand(listOf(helper.absolutePath) + arguments)
            val transient = result.output.contains("No such file or directory") ||
                result.output.contains("Connection refused") ||
                result.code == 127
            if (!transient || attempt == HELPER_ATTEMPTS) {
                return result
            }
            Thread.sleep(HELPER_RETRY_DELAY_MILLIS)
        }
        return CommandResult(1, "runHelper: exhausted retries")
    }

    /**
     * Waits for [process] while a reader thread drains its output, so a child
     * producing more than the pipe buffer can hold never blocks in write().
     */
    private fun collectProcessOutput(process: Process, timeoutSeconds: Long): CommandResult {
        val output = StringBuilder()
        val reader = thread(name = "cmd-output-reader") {
            try {
                process.inputStream.bufferedReader().useLines { lines ->
                    synchronized(output) {
                        lines.forEach { output.appendLine(it) }
                    }
                }
            } catch (_: IOException) {
            }
        }

        val finished = process.waitFor(timeoutSeconds, TimeUnit.SECONDS)
        if (!finished) {
            process.destroyForcibly()
            process.waitFor()
        }
        // EOF (or pipe close after destroy) unblocks the reader; a bounded join
        // keeps us safe even if a broken stream never reaches EOF.
        reader.join(READER_JOIN_MILLIS)

        val text = synchronized(output) { output.toString() }.trim()
        return CommandResult(
            code = if (finished) process.exitValue() else COMMAND_TIMEOUT_CODE,
            output = text,
        )
    }

    fun shellQuote(value: String): String =
        "'${value.replace("'", "'\"'\"'")}'"

    // --- Root transports ---

    /**
     * Runs [command] as root over the best transport that answers: KernelSU
     * Next's `su` first, then the current-install CVE helper (which reaches the
     * temporary root daemon over /data/local/tmp/temp_su.sock).
     */
    fun runRootCommand(command: String): CommandResult? {
        val suResult = runCatching { runCommand(listOf("su", "-c", command)) }.getOrNull()
        if (suResult != null && suResult.code == 0) return suResult

        val helper = cveHelper
        val helperResult = if (helper.exists()) {
            runCatching { runCommand(listOf(helper.absolutePath, "-c", command)) }.getOrNull()
        } else {
            null
        }
        return if (helperResult != null && helperResult.code == 0) helperResult else helperResult ?: suResult
    }

    /**
     * Restarts the system server to apply a soft reboot. KernelSU Next's `su`
     * handles the post-install case; the CVE helper still works on installs
     * that have not (or not yet) granted this app root.
     */
    fun softReboot(): CommandResult? = runRootCommand(SOFT_REBOOT_COMMAND)

    /**
     * Tears down the temporary root transport left by the exploit: the daemon
     * socket, the embedded su client and the daemon log are deleted and the
     * daemon process (`su --umh <uid>`) is stopped. KernelSU Next serves root
     * through its own `su`, so the transport is only needed during install.
     */
    fun cleanupTempRoot(onLog: (String) -> Unit): Boolean {
        val command = "rm -f $SHIZUKU_CVE_SOCKET $SHIZUKU_CVE_SU $TEMP_SU_DAEMON_LOG; " +
            "pkill -f ${shellQuote(TEMP_SU_DAEMON_PATTERN)} >/dev/null 2>&1; true"
        val result = runRootCommand(command)
        val ok = result?.code == 0
        onLog(
            if (ok) "[+] Temporary root transport removed"
            else "[!] Temporary root transport cleanup failed (exit ${result?.code ?: -1})",
        )
        return ok
    }

    fun findAvailableRootTransport(): RootTransport? {
        val suResult = runCatching {
            runCommand(listOf("su", "-c", ROOT_ID_COMMAND), ROOT_PROBE_TIMEOUT_SECONDS)
        }.getOrNull()
        if (suResult != null && RootShellProbe.isRoot(suResult.code, suResult.output)) {
            return RootTransport.AppSu
        }

        val helper = cveHelper
        if (helper.exists()) {
            val helperResult = runCatching {
                runCommand(
                    listOf(helper.absolutePath, "-c", ROOT_ID_COMMAND),
                    ROOT_PROBE_TIMEOUT_SECONDS,
                )
            }.getOrNull()
            if (helperResult != null &&
                RootShellProbe.isRoot(helperResult.code, helperResult.output)
            ) {
                return RootTransport.AppCveHelper
            }
        }

        if (!File(SHIZUKU_CVE_SU).exists() ||
            !File(SHIZUKU_CVE_SOCKET).exists() ||
            !hasShizukuShell()
        ) return null

        val handle = runCatching { bindExploitService() }.getOrNull() ?: return null
        return try {
            val output = handle.service.exec("$SHIZUKU_CVE_SU -c '$ROOT_ID_COMMAND'")
            if (RootShellProbe.isRoot(0, output)) RootTransport.ShizukuCveSu else null
        } catch (_: Exception) {
            null
        } finally {
            unbindExploitService(handle)
        }
    }

    // --- Unroot ---

    fun executeUnrootScript(script: String, onLog: (String) -> Unit): UnrootCommandOutcome {
        fun parseAttempt(transport: String, result: CommandResult): UnrootCommandOutcome? {
            val outcome = UnrootCommandOutcome.parse(result.output)
            onLog(
                "[*] $transport output (exit=${result.code}):\n" +
                    result.output.ifBlank { "no output" },
            )
            return if (outcome.cleanupComplete ||
                (outcome.hasStructuredOutput && !outcome.transportUnavailable)
            ) outcome else null
        }

        runCatching { runCommand(listOf("su", "-c", script)) }
            .getOrNull()
            ?.let { parseAttempt("KernelSU Next app su", it) }
            ?.let { return it }

        val helper = cveHelper
        if (helper.exists()) {
            runCatching { runCommand(listOf(helper.absolutePath, "-c", script)) }
                .getOrNull()
                ?.let { parseAttempt("current-install CVE helper", it) }
                ?.let { return it }
        }

        if (hasShizukuShell() &&
            File(SHIZUKU_CVE_SU).exists() &&
            File(SHIZUKU_CVE_SOCKET).exists()
        ) {
            val handle = runCatching { bindExploitService() }.getOrNull()
            if (handle != null) {
                try {
                    val output = handle.service.exec(
                        "$SHIZUKU_CVE_SU -c ${shellQuote(script)}",
                    )
                    parseAttempt(
                        "current-install CVE su via Shizuku",
                        CommandResult(0, output),
                    )?.let { return it }
                } catch (error: Exception) {
                    onLog("[-] Shizuku CVE unroot error: ${error.message}")
                } finally {
                    unbindExploitService(handle)
                }
            }
        }

        return UnrootCommandOutcome(
            cleanupComplete = false,
            rebootRequested = false,
            transportUnavailable = true,
            issues = UnrootIssue.affectedByMissingTransport,
            hasStructuredOutput = true,
        )
    }

    fun requestReboot(onLog: (String) -> Unit): Boolean {
        val helper = cveHelper
        val commands = buildList {
            add(listOf("su", "-c", REBOOT_COMMAND))
            if (helper.exists()) add(listOf(helper.absolutePath, "-c", REBOOT_COMMAND))
        }
        commands.forEach { command ->
            val result = runCatching { runCommand(command) }.getOrNull() ?: return@forEach
            onLog("[*] Reboot attempt: ${result.output.ifBlank { "no output" }}")
            if (isRebootRequested(result.code, result.output)) return true
        }

        if (!hasShizukuShell() ||
            !File(SHIZUKU_CVE_SU).exists() ||
            !File(SHIZUKU_CVE_SOCKET).exists()
        ) return false

        val handle = runCatching { bindExploitService() }.getOrNull() ?: return false
        return try {
            val output = handle.service.exec(
                "$SHIZUKU_CVE_SU -c ${shellQuote(REBOOT_COMMAND)}",
            )
            onLog("[*] Shizuku CVE reboot attempt: $output")
            val remoteExit = output.lineSequence()
                .lastOrNull { it.startsWith(REMOTE_EXIT_PREFIX) }
                ?.removePrefix(REMOTE_EXIT_PREFIX)
                ?.toIntOrNull()
                ?: 0
            isRebootRequested(remoteExit, output)
        } catch (error: Exception) {
            onLog("[-] Shizuku CVE reboot error: ${error.message}")
            false
        } finally {
            unbindExploitService(handle)
        }
    }

    /**
     * `svc power reboot` can kill the calling shell before the success marker
     * is ever printed; a silent zero exit therefore still means the request
     * was submitted. The failure path always prints UNROOT_FAIL, so an empty
     * output can never hide a genuine failure.
     */
    private fun isRebootRequested(exitCode: Int, output: String): Boolean =
        output.contains(REBOOT_REQUESTED_MARKER) ||
            (output.isBlank() && exitCode == 0)

    companion object {
        const val COMMAND_TIMEOUT_SECONDS = 90L
        const val COMMAND_TIMEOUT_CODE = 124
        const val ROOT_ID_COMMAND = "id -u"
        const val SHIZUKU_CVE_SU = "/data/local/tmp/su"
        const val SHIZUKU_CVE_SOCKET = "/data/local/tmp/temp_su.sock"
        const val TEMP_SU_DAEMON_LOG = "/data/local/tmp/su_daemon.log"
        const val SOFT_REBOOT_COMMAND = "killall -9 system_server 2>/dev/null; true"
        private const val TEMP_SU_DAEMON_PATTERN = "su --umh"
        const val REBOOT_COMMAND =
            "sync; if svc power reboot || reboot; then " +
                "echo UNROOT_REBOOT_REQUESTED; else echo UNROOT_FAIL:reboot:${'$'}?; fi"

        private const val BIND_TIMEOUT_MILLIS = 5_000L
        private const val HELPER_ATTEMPTS = 5
        private const val HELPER_RETRY_DELAY_MILLIS = 1_500L
        private const val READER_JOIN_MILLIS = 2_000L
        private const val ROOT_PROBE_TIMEOUT_SECONDS = 10L
        private const val REBOOT_REQUESTED_MARKER = "UNROOT_REBOOT_REQUESTED"
        private const val REMOTE_EXIT_PREFIX = "RMP_EXEC_EXIT:"
    }
}
