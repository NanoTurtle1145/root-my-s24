package cn.nanoturtle.rootmys9280.manager.rootmy

import android.content.Context
import android.os.Build
import android.os.Process
import java.io.File
import java.util.concurrent.atomic.AtomicBoolean

/**
 * Shizuku UserService：在 shell 进程里跑 CVE-2026-99491（Wacom HID `touch_input` UAF）链路。
 *
 * 整合自 `com.roottimer.app` 3.7.2-EZL2-99491-ksu332（原包 debug 签名，仅 EZL2 门禁）：
 * - 载荷 `cve-2026-99491`（原 `libezl2_99491.so`，493464 B，静态 ELF EXEC）**无任何硬编码内核地址**，
 *   运行时从 `/proc/kallsyms` 解析 `kcmp` / `prepare_creds` 等符号；
 * - 自带 MTE downgrade timer / UHID reclaim / DEFEX / SELinux 绕过 / KernelSU 3.3.2 late-load；
 * - 自带 `ksud-332-99491` 与 `kernelsu-332.bin`，不依赖 SamTimer 的 umh_action.sh / uhexec。
 *
 * 与原 App 的差别：门禁放宽到 `e3q` + S9280（不写死 EZL2），因为载荷靠 kallsyms 通用；
 * 但只作为「未经测试的载荷」在 exp/all 包提供，真机可用性需逐固件验证（会触发 UAF，可能 panic）。
 *
 * 流程（照搬源 APK RootService.runChain）：
 *  1. 暂存 `cve-2026-99491` / `ksud-332-99491` → `/data/local/tmp/ksud` / `kernelsu-332.bin`
 *  2. 等 boot settle，最多 10 次尝试；每次 `ProcessBuilder` 直接执行载荷（cwd `/data/local/tmp/w`，`VDBG=1`）
 *  3. 检测 `/proc/modules` 出现 `kernelsu ` 或输出 `ROOT DONE` 判成功
 *  4. 成功后载荷保持 parked（持有内核页），不杀进程；重启是唯一清理方式
 */
class WacomHid99491UserService(private val context: Context) : IRootService.Stub() {

    private val running = AtomicBoolean(false)
    @Volatile private var uiCallback: IRootCallback? = null

    companion object {
        private const val WORK_DIR = "/data/local/tmp/w"
        private const val KSUD_PATH = "/data/local/tmp/ksud"
        private const val KERNELSU_RAW_PATH = "/data/local/tmp/kernelsu.bin"
        private const val ASSET_PAYLOAD = "cve-2026-99491"
        private const val ASSET_KSUD = "ksud-332-99491"
        private const val ASSET_KERNELSU = "kernelsu-332.bin"
        private const val MAX_ATTEMPTS = 10
        private const val WAIT_MS = 600_000L
    }

    override fun isReady(): Boolean {
        val uid = Process.myUid()
        return uid == 2000 || uid == 0
    }

    override fun isRooted(): Boolean = moduleLive()

    override fun destroy() {}

    // 以下 setter 为兼容 IRootService 接口；99491 载荷自带 KSU 3.3.2 与 SELinux hide，
    // 不复用 SamTimer 的 ksud 选择 / umhpipe mode / target tag。
    override fun setKsudAsset(name: String) {}
    override fun setTargetTag(tag: String) {}
    override fun setPayloadMode(mode: String) {}
    override fun setDisableModules(disable: Boolean) {}
    override fun setHideSuCompat(hide: Boolean) {}

    private fun moduleLive(): Boolean = try {
        File("/proc/modules").useLines { lines ->
            lines.any { it.startsWith("kernelsu ") }
        }
    } catch (_: Exception) {
        false
    }

    override fun softReboot() {
        Thread({
            val cb = uiCallback
            fun say(msg: String) {
                cb?.let { runCatching { it.onLog(msg) } }
            }
            say("◆ 软重启（ksud soft-reboot）：重跑 module stage + 重启 zygote ……")
            val ok = runCatching {
                val p = ProcessBuilder("/system/bin/sh", "-c", "su -c '/data/adb/ksud soft-reboot'")
                    .redirectErrorStream(true)
                    .start()
                p.inputStream.bufferedReader().forEachLine { line -> say("  $line") }
                p.waitFor() == 0
            }.getOrDefault(false)
            say(if (ok) "✔ 软重启命令已返回" else "✗ 软重启命令失败")
        }, "rms24-99491-softreboot").start()
    }

    override fun runExploit(callback: IRootCallback?) {
        if (callback == null) return
        uiCallback = callback
        if (!running.compareAndSet(false, true)) {
            callback.onLog("error: another run is already in progress")
            callback.onComplete(1, false)
            return
        }
        Thread({
            var rc = 1
            var ok = false
            try {
                rc = runChain(callback)
                ok = rc == 0
            } catch (e: Exception) {
                runCatching { callback.onLog("error: ${e.message}") }
            } finally {
                runCatching { callback.onComplete(rc, ok) }
                running.set(false)
            }
        }, "rms24-99491-runner").start()
    }

    private fun log(callback: IRootCallback, line: String) {
        runCatching { File(WORK_DIR, "service-99491.log").appendText(line + "\n") }
        runCatching { callback.onLog(line) }
    }

    private fun stageAsset(name: String, dest: File): Boolean = try {
        dest.parentFile?.mkdirs()
        if (dest.exists()) dest.delete()
        context.assets.open(name).use { input ->
            dest.outputStream().use { output -> input.copyTo(output) }
        }
        dest.setReadable(true, false)
        dest.setExecutable(true, false)
        true
    } catch (_: Exception) {
        false
    }

    private fun runChain(callback: IRootCallback): Int {
        val uid = Process.myUid()
        if (uid != 2000 && uid != 0) {
            log(callback, "error: not running as shell/root (uid=$uid)")
            return 1
        }
        log(callback, "shell context ok (uid=$uid)")

        // 设备门禁：e3q / SM-S9280（与原 App 一致；INCREMENTAL 含 EZL2 为已验证固件）
        val incremental = Build.VERSION.INCREMENTAL.orEmpty()
        val target = if ("EZL2" in incremental.uppercase()) "EZL2" else null
        if (Build.DEVICE != "e3q" || "S9280" !in Build.MODEL.uppercase()) {
            log(callback, "error: 仅支持 SM-S9280（e3q）；当前 ${Build.MODEL}/${Build.DEVICE}")
            return 1
        }
        log(callback, "target=${target ?: "unverified-build"} model=${Build.MODEL} device=${Build.DEVICE}")
        log(callback, "incremental=$incremental kernel=${System.getProperty("os.version")}")
        if (target == null) {
            log(callback, "warn: 非 EZL2 构建，载荷靠 /proc/kallsyms 通用但未实测，可能 panic")
        }
        if (moduleLive()) {
            log(callback, "KernelSU module already live")
            return 0
        }

        val workDir = File(WORK_DIR)
        if (!(workDir.isDirectory || workDir.mkdirs())) {
            log(callback, "error: cannot create $WORK_DIR")
            return 1
        }
        // 源 App 把载荷打包成 lib/arm64-v8a/<name>.so 从 nativeLibraryDir 取；
        // 本项目放在 assets/，因此先暂存到 workDir 再执行。
        val stagedPayload = File(workDir, ASSET_PAYLOAD)
        val ksud = File(KSUD_PATH)
        val kernelSu = File(KERNELSU_RAW_PATH)
        if (!stageAsset(ASSET_PAYLOAD, stagedPayload) ||
            !stageAsset(ASSET_KSUD, ksud) ||
            !stageAsset(ASSET_KERNELSU, kernelSu)
        ) {
            log(callback, "error: failed to stage embedded files")
            return 1
        }
        log(callback, "staged payload=${stagedPayload.length()} ksud=${ksud.length()} kernelsu=${kernelSu.length()}")
        log(callback, "preparing for exploit: waiting for boot load to settle…")
        Thread.sleep(5000)

        val deadline = System.currentTimeMillis() + WAIT_MS
        for (attempt in 1..MAX_ATTEMPTS) {
            if (System.currentTimeMillis() >= deadline) break
            if (moduleLive()) {
                onRootReady(callback)
                return 0
            }
            if (attempt > 1) {
                val backoffMs = minOf(15_000L, ((attempt - 2) * 2000 + 4000).toLong())
                log(callback, "retrying exploit (attempt $attempt/$MAX_ATTEMPTS) after ${backoffMs}ms…")
                Thread.sleep(backoffMs)
            }
            log(callback, "starting exploit (CVE-2026-99491), attempt $attempt/$MAX_ATTEMPTS…")
            try {
                val pb = ProcessBuilder(stagedPayload.absolutePath)
                    .directory(workDir)
                    .redirectErrorStream(true)
                pb.environment()["VDBG"] = "1"
                val p = pb.start()
                var sawRootDone = false
                p.inputStream.bufferedReader().forEachLine { line ->
                    log(callback, line)
                    if ("ROOT DONE" in line) sawRootDone = true
                }
                val exit = p.waitFor()
                log(callback, "exploit process exit=$exit rootDone=$sawRootDone")
            } catch (e: Exception) {
                log(callback, "exploit start failed: ${e.message}")
            }
            if (moduleLive()) {
                onRootReady(callback)
                return 0
            }
        }
        log(callback, "error: KernelSU did not become live within ${MAX_ATTEMPTS} attempts")
        return 4
    }

    private fun onRootReady(callback: IRootCallback) {
        log(callback, "ROOT DONE (CVE-2026-99491 / KernelSU 3.3.2)")
        log(callback, "success; exploit left parked (do not force-stop)")
        runCatching {
            val p = ProcessBuilder("su", "-c", "/data/adb/ksud feature load")
                .redirectErrorStream(true).start()
            p.inputStream.bufferedReader().forEachLine { line -> log(callback, "  $line") }
            p.waitFor()
        }
    }
}
