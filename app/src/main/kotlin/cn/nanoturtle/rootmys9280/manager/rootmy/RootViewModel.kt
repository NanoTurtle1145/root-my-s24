package cn.nanoturtle.rootmys9280.manager.rootmy

import rikka.shizuku.Shizuku
import android.app.Application
import cn.nanoturtle.rootmys9280.manager.BuildConfig
import cn.nanoturtle.rootmys9280.manager.logI
import cn.nanoturtle.rootmys9280.manager.rootmy.dirtyfrag.DfDeviceCheck
import cn.nanoturtle.rootmys9280.manager.rootmy.dirtyfrag.DirtyFragEngine
import cn.nanoturtle.rootmys9280.manager.rootmy.dirtyfrag.Kmi
import android.content.ContentValues
import android.os.Build
import android.os.Environment
import android.os.SystemClock
import android.provider.MediaStore
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import cn.nanoturtle.rootmys9280.manager.R
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import android.util.Log
import java.io.File
import java.io.FileOutputStream
import java.io.OutputStreamWriter

/**
 * 根流程 ViewModel：
 * 1. 检查/申请 Shizuku 权限
 * 2. 把 assets 里的载荷推到 /data/local/tmp
 * 3. LD_PRELOAD 触发 CVE-2026-43499
 * 4. 等待 root 标记
 * 5. KernelSU late-load
 *
 * 目标：SM-S24 系列（S9210/S9260/S9280）+ 国行 Z Fold6
 *  - 国行：DZF2（覆盖 DZE2–DZG1，载荷 cve-2026-43499）/ BYH7（One UI 7，载荷 cve-2026-43499-byh7）
 *  - 国行 Z Fold6：与 S24 同 GKI 构建号，已验证共用 DZF2 载荷（cve-2026-43499）
 *  - 港版/台版：同构建号共用载荷——DZE2（范围 DZE2–DZG1，载荷 cve-2026-43499-dze2）/ CZA1（One UI 8.0）
 *  - 美版 S24+（S926U1）DZE2：字符串区偏移与港版不同，独立载荷 cve-2026-43499-dze2-xaa（issue #10）
 *  - DZG1 已禁用：DZG1 载荷真机早期无声崩溃，且与 DZF2 同构建号，直接走 DZF2 载荷
 */
    /**
     * 从内核 release 取构建号：`6.1.162-android14-11-34343818-abS928BXXU6EZJB` → `34343818`。
     * 取不到返回 null（调用方自行决定放过还是拦截）。
     */
    private fun kernelBuildNumberOf(kernelRelease: String): String? =
        Regex("-([0-9]{5,})-ab").find(kernelRelease)?.groupValues?.get(1)

    /**
     * 已知**暂不能**用现有 98260 载荷的内核构建日期（ISO）。
     *
     * 目前为空：EZK1（2026-11-09）此前被误判为"98260 已修复"，实际是重建内核导致
     * per-build 地址不匹配；在 EZK1 专用 target 定标完成前，用
     * [KNOWN_BAD_BUILD_CODES]（构建码 EZK1）拦截即可。
     */
    val KNOWN_BAD_KERNEL_BUILD_DATES: Set<String> = emptySet()


    /**
     * 已知**暂不能用 98260** 的构建码（构建串后 4 位）。
     *
     * EZK1 是重建内核（2026-11-09），旧 EZIF 载荷打上去 4 秒重启 —— 但 98260 **没有**被修复
     * （XDA 上 SamTimer 在 EZK1 上已确认可用），真正原因是 per-build 地址不匹配。
     * 在专用 target 定标完成前先按构建码拦截，避免用户用旧载荷触发重启。
     */
    val KNOWN_BAD_BUILD_CODES: Set<String> = emptySet()

    /** 从 `/proc/version` 取内核构建日期（ISO yyyy-MM-dd）；解析失败返回 null。 */
    fun kernelBuildDateOf(versionText: String): String? {
        if (versionText.isBlank()) return null
        val months = listOf("Jan","Feb","Mar","Apr","May","Jun","Jul","Aug","Sep","Oct","Nov","Dec")
        val m = Regex("([A-Z][a-z]{2})\\s+(\\d{1,2})\\s+\\d{2}:\\d{2}:\\d{2}\\s+\\w+\\s+(\\d{4})")
            .find(versionText) ?: return null
        val (mon, day, year) = m.destructured
        val month = months.indexOf(mon) + 1
        if (month <= 0) return null
        return String.format("%04d-%02d-%02d", year.toInt(), month, day.toInt())
    }

class RootViewModel(app: Application) : AndroidViewModel(app) {
    private val app: Application = app

    /**
     * 崩溃恢复日志：exploit 可能在内核层面触发 panic/重启（OneUI7 测试曾出现
     * "获得 root 后手机马上自动重启"），内存日志随之丢失。每条日志实时追加到
     * 本文件（fsync 落盘），App 重启后从文件恢复，导出/排查不再丢日志。
     */
    private val persistFile: File by lazy { File(app.filesDir, "rootflow.log") }

    /** 机型/固件标识（如 SM-S9280 或 S9280ZCS6DZF2），供导出文件名使用；持久化以便崩溃后仍可用。 */
    private var deviceBuildTag: String
        get() = app.getSharedPreferences(PREFS_SETTINGS, android.content.Context.MODE_PRIVATE)
            .getString(KEY_DEVICE_BUILD_TAG, null) ?: "unknown"
        set(value) {
            app.getSharedPreferences(PREFS_SETTINGS, android.content.Context.MODE_PRIVATE)
                .edit().putString(KEY_DEVICE_BUILD_TAG, value).apply()
        }

    /**
     * 提权引擎：GhostLock(43499) 与 posix-cputimers 98260 二选一。
     *
     * 98260 引擎的项目名是 **posix-cputimers 98260**（CVE-2026-98260，posix-cpu-timers UAF）；
     * 实现参考了 SamTimer，但引擎本身不叫 SamTimer。
     */
    enum class Engine(val displayName: String) {
        GHOSTLOCK_43499("GhostLock 43499"),
        POSIX_CPUTIMERS_98260("posix-cputimers 98260"),
        /** CVE-2026-99491：Wacom HID `touch_input` UAF，6.1.162（6.1.193 修复）；kallsyms 运行时解析。 */
        WACOM_HID_99491("Wacom HID 99491"),
    }

    /** 目标系统版本（决定使用哪份 exploit 载荷）。按地区分组：国行 / 港版台版 / 韩版。 */
    enum class FirmwareVersion(
        val assetName: String,
        /** 系统版本（如 One UI 8.5） */
        val label: String,
        /** 适配机型（如 SM-S9280 国行） */
        val device: String,
        /** 适配系统范围（如 DZE2–DZG1） */
        val range: String,
        val region: Region,
        /** KernelSU 驱动资产名（按内核系列选择） */
        val ksud: String,
        /** 是否经实测验证（false=需在设置里启用「未经测试的载荷」才显示） */
        val tested: Boolean = true,
        val enabled: Boolean = true,
        /** 使用哪条提权引擎；默认 GhostLock(43499)，SamTimer 走 98260 的 UMH pipe 链路。 */
        val engine: Engine = Engine.GHOSTLOCK_43499,
        /**
         * 该载荷适用的**内核构建号**（如 `34343818`，即 `uname -r` 里的 `-<build>-ab...`）。
         *
         * 98260 的公共载荷只按内核构建定标：EZIF / EZJ1 / EZJB / EZJD … 这些 userspace
         * 更新共用同一份内核，用内核构建号判定覆盖范围，就不用每次更新再加条目。
         * 为 null 时退回构建码比较（GhostLock 的逐载荷定标仍用构建码）。
         */
        val kernelBuildNumber: String? = null,
        /**
         * 该载荷定标时的内核**构建日期**（`yyyy-MM-dd`，来自 /proc/version）。
         *
         * 与 [kernelBuildNumber] 一起才能唯一确定内核：同一个构建号可能被三星重编
         * （EZIF Sep 19 → EZK1 Nov 9），载荷不能互用。为 null 表示不校验日期。
         */
        /**
         * 98260 载荷模式：`umhpipe`（默认，UMH 注入 uhexec）或 `fake`（伪造 full-capability
         * cred 后由 worker 直接 late-load ksud）。Samsung 新内核（EZK1/DZK2 等）会静默丢弃
         * UMH 的 exec，必须走 fake。
         */
        val samtimerMode: String = "umhpipe",
    ) {
        // —— 国行（实测稳定）——
        // 覆盖范围按实测放宽到 DZH3：云端日志里 S9280/S9210 国行 DZH3 用本载荷均成功
        // （#44、#71），原先写 DZE2–DZG1 会让这些用户被误判为「构建不符」
        DZF2("cve-2026-43499", "One UI 8.5", "S24 全系 · 国行", "DZE2–DZH3", Region.CHINA, "ksud-selected"),
        BYH7("cve-2026-43499-byh7", "One UI 7", "SM-S9210 国行", "BYH7", Region.CHINA, "ksud-selected", tested = false),
        // —— 国行 Z Fold6 —— 与 S24 同 GKI 构建号，已验证共用 DZF2 载荷成功
        ZFOLD6("cve-2026-43499", "One UI 8.5", "SM-F9580 国行 Z Fold6", "Z Fold6（共用 DZF2 载荷）", Region.CHINA, "ksud-selected", tested = true),
        // —— 国行 S25 系列 —— Android 15 / kernel 6.6.98（与 S24 的 6.1.145 不同内核系列）
        //    CZG1 载荷独立定标（struct page slab_cache 偏移 0x08，KSU 用 android15-6.6）
        CZG1("cve-2026-43499-czg1", "One UI 8.5", "SM-S9310/S9360/S9380 国行 S25", "CZG1（kernel 6.6）", Region.CHINA, "ksud-android15-6.6", tested = false),
        // —— 国行 S24 Ultra One UI 8.0（kernel 6.1.128，构建号 2755301）——
        // 与港版 CZA1 同内核版本但不同构建号，代码段符号相同，数据段偏移 +0x10000
        CZA1_CHC("cve-2026-43499-cza1-chc", "One UI 8.0", "S24 全系 · 国行", "CHC CZA1", Region.CHINA, "ksud-selected", tested = false),
        // 注：原先这里有一条重复的「DZH3 · KSU 3.3.0」条目，与 DZF2 用同一份载荷、只换 ksud。
        // KSU 驱动版本已改为机型页的**独立选项卡**（服务端可远端改推荐版本），
        // 同一个固件再出现两张卡片只会让人分不清，故删除。
        // CHC CZB2：独立定标载荷（kernel 6.1.128，构建号 2755301）+ 32525 ksud
        CZB2_CHC("cve-2026-43499-czb2", "One UI 8.0", "S24 全系 · 国行", "CHC CZB2", Region.CHINA, "ksud-czb2-32525", tested = false),
        // —— 港版/台版（实测稳定）—— 港台同构建号可共用载荷，台版直接选用港版条目
        // （港版 DZE2 kmalloc_caches=0x176c6f8 与国行 0x176cbb8 不同，不能用 DZF2 载荷）
        CZA1("cve-2026-43499-cza1", "One UI 8.0", "S24 全系 · 外版（港版/台版）", "CZA1", Region.HONGKONG_TAIWAN, "ksud-selected", tested = false),
        DZE2("cve-2026-43499-dze2", "One UI 8.5", "S24 全系 · 外版（港版/台版）", "DZE2–DZG1", Region.HONGKONG_TAIWAN, "ksud-selected", tested = false),
        // 台湾 S24+（SM-S9260, e2q）DZG1：实测使用港版 DZE2 载荷成功（单设备记录，issue #3）
        S9260TW_DZE2("cve-2026-43499-dze2", "One UI 8.5", "S24 全系 · 外版（台版 S24+）", "DZE2–DZG1", Region.HONGKONG_TAIWAN, "ksud-selected", tested = false),
        // 美版 S24+（SM-S926U1, e2q）DZE2：与港版同构建号 33419968，但 .rodata 字符串区
        // 偏移不同（nfnetlink_log 0x16a61b8 vs 港版 0x16a61e6），p0 指纹按美版内核重生成
        // （32 行中 1 个 qword 不同），定标报告 docs/dze2-xaa-target-complete.md。
        //
        // ⚠ v3.5.1 暂不发布：该载荷尚未经 S926U1 真机实测（只有定标与静态审计）。
        //   等有真机反馈后取消注释即可恢复；载荷资产暂存于 app/unreleased-payloads/（见其中 README）。
        // S926U1DZE2("cve-2026-43499-dze2-xaa", "One UI 8.5", "SM-S926U1 美版 S24+", "DZE2", Region.HONGKONG_TAIWAN, "ksud-selected", tested = false),

        // —— 以下为 RootMyGalaxy 移植的载荷（运行时 KASLR 定标，未经本 App 实测）——
        // 需在设置里启用「启用未经测试的载荷」后才在固件选择页显示。
        // 内核系列 → ksud：5.15=android13-5.15，6.1=ksud-selected，6.6=android15-6.6，6.12=android16-6.12
        // —— S23 系列（Android 13/14，kernel 5.15）——
        S9110FZE3("cve-2026-43499-S9110ZCS8FZE3", "One UI 7", "SM-S9110 国行 S23", "FZE3", Region.CHINA, "ksud-android13-5.15", tested = false),
        S9110FZG1("cve-2026-43499-S9110ZCS8FZG1", "One UI 7", "SM-S9110 国行 S23", "FZG1", Region.CHINA, "ksud-android13-5.15", tested = false),
        S9160FZE3("cve-2026-43499-S9160ZCS8FZE3", "One UI 7", "SM-S9160 国行 S23+", "FZE3", Region.CHINA, "ksud-android13-5.15", tested = false),
        S9160FZG1("cve-2026-43499-S9160ZCS8FZG1", "One UI 7", "SM-S9160 国行 S23+", "FZG1", Region.CHINA, "ksud-android13-5.15", tested = false),
        S9160HFZE3("cve-2026-43499-S9160ZHS8FZE3", "One UI 7", "SM-S9160 港版 S23+", "FZE3", Region.HONGKONG_TAIWAN, "ksud-android13-5.15", tested = false),
        S9180FZE3("cve-2026-43499-S9180ZCS8FZE3", "One UI 7", "SM-S9180 国行 S23 Ultra", "FZE3", Region.CHINA, "ksud-android13-5.15", tested = false),
        S9180FZG1("cve-2026-43499-S9180ZCS8FZG1", "One UI 7", "SM-S9180 国行 S23 Ultra", "FZG1", Region.CHINA, "ksud-android13-5.15", tested = false),
        // —— S24 系列（Android 14，kernel 6.1）——
        S9210DZE2("cve-2026-43499-S9210ZCS6DZE2", "One UI 8.5", "S24 全系 · 国行", "DZE2", Region.CHINA, "ksud-selected", tested = false),
        S9210DZF2("cve-2026-43499-S9210ZCS6DZF2", "One UI 8.5", "S24 全系 · 国行", "DZF2", Region.CHINA, "ksud-selected", tested = false),
        S9210DZG1("cve-2026-43499-S9210ZCS6DZG1", "One UI 8.5", "S24 全系 · 国行", "DZG1", Region.CHINA, "ksud-selected", tested = false),
        S9210DZI1("cve-2026-43499-S9210ZCS6DZI1", "One UI 8.5", "S24 全系 · 国行", "DZI1", Region.CHINA, "ksud-selected", tested = true),
        S9210HDZG1("cve-2026-43499-S9210ZHS6DZG1", "One UI 8.5", "S24 全系 · 外版", "DZG1", Region.HONGKONG_TAIWAN, "ksud-selected", tested = false),
        S9260DZE2("cve-2026-43499-S9260ZCS6DZE2", "One UI 8.5", "S24 全系 · 国行", "DZE2", Region.CHINA, "ksud-selected", tested = false),
        S9260DZF2("cve-2026-43499-S9260ZCS6DZF2", "One UI 8.5", "S24 全系 · 国行", "DZF2", Region.CHINA, "ksud-selected", tested = false),
        S9260DZG1("cve-2026-43499-S9260ZCS6DZG1", "One UI 8.5", "S24 全系 · 国行", "DZG1", Region.CHINA, "ksud-selected", tested = false),
        S9280DZE2("cve-2026-43499-S9280ZCS6DZE2", "One UI 8.5", "S24 全系 · 国行", "DZE2", Region.CHINA, "ksud-selected", tested = false),
        S9280DZF2("cve-2026-43499-S9280ZCS6DZF2", "One UI 8.5", "S24 全系 · 国行", "DZF2", Region.CHINA, "ksud-selected", tested = false),
        S9280DZG1("cve-2026-43499-S9280ZCS6DZG1", "One UI 8.5", "S24 全系 · 国行", "DZG1", Region.CHINA, "ksud-selected", tested = false),
          // S9260ZCS6DZI1（国行 S24+，e2q，6.1.145 / 3254743，2026-09-22 构建）——98260
          S9260DZI1(
              "cve-2026-43499",
              "One UI 8.5",
              "SM-S9260 国行 S24+",
              "DZI1",
              Region.CHINA,
              "ksud-32525",
              tested = false,
              engine = Engine.POSIX_CPUTIMERS_98260,
              kernelBuildNumber = "3254743",
          ),
        S9280DZK2(
            "cve-2026-43499",
            "One UI 8.5",
              "SM-S9280 国行 S24 Ultra DZK2",
            "DZK2",
            Region.CHINA,
            "ksud-selected",
            tested = false,
            engine = Engine.POSIX_CPUTIMERS_98260,
            kernelBuildNumber = "3254743",
              samtimerMode = "fake",
        ),
        // e1q/e3q 的 DZK2 内核仅 7 个 rodata 符号地址差 0x3b，复用 e3q 载荷
        S9210DZK2(
            "cve-2026-43499",
            "One UI 8.5",
              "SM-S9210 国行 S24 DZK2",
            "DZK2",
            Region.CHINA,
            "ksud-selected",
            tested = false,
            engine = Engine.POSIX_CPUTIMERS_98260,
            kernelBuildNumber = "3254743",
              samtimerMode = "fake",
        ),
        S9280HDZG1("cve-2026-43499-S9280ZHS6DZG1", "One UI 8.5", "S24 全系 · 外版", "DZG1", Region.HONGKONG_TAIWAN, "ksud-selected", tested = false),
        // S9210 港版 One UI 8.0（Android 16 / kernel 6.1.128 / 构建号 31999054）——issue #20 适配。
        // 与 e3q 的 CZA1 同内核构建号，但 e1q 是 Exynos 2400、e3q 是骁龙 8 Gen 3，
        // 90 个同名偏移里 25 个不同，**不可与 CZA1 载荷互换**，必须独立定标。
        S9210CZD2("cve-2026-43499-S9210ZHS5CZD2", "One UI 8.0", "SM-S9210 港版 Galaxy S24", "CZD2", Region.HONGKONG_TAIWAN, "ksud-selected", tested = false),
        // SM-S9260 港版 S24+ One UI 8.0（Android 16 / kernel 6.1.128 / **构建号 31999054**）——issue #6 适配。
        // 与 S9210 港版 CZD2 内核 **100,754 个符号 100% 同址**（模板取 CZD2），唯一镜像差是 .rodata 串位移
        // （nfnetlink_log 0x0161b7e3 → 0x0161b835，按本机 Image 重测）；remove_waiter 逐字节相同。
        // 注意：同为 31999054 的港版 CZA1 与本镜像**不同址**，此前套 CZA1 只会 180/180 卡在 P0 泄漏。
        // 首发走 gamma 一对一验证；PI 窗口取 125ms（EZIF 实测 300ms 会 panic）。
        S9260CZC1("cve-2026-43499-S9260ZHS5CZC1", "One UI 8.0", "SM-S9260 港版 Galaxy S24+", "CZC1", Region.HONGKONG_TAIWAN, "ksud-selected", tested = false),
        // SM-S9260 港版 S24+ CZC1（kernel 6.1.128-31999054）的 98260 定标：
        // 由当前版 timer_samtimer.c（含 RMS_PHYS_SCAN / safe_unlink_held）移植 17 个 CZC1
        // 定标常量编出 targets/S9260ZHS5CZC1/libtimer；6.1.128 在 6.1.191 修复前受影响。
        // 未实测（首次在 6.1.128/e2q 上跑 98260），且随附 ksud 的 vermagic 未必匹配 31999054。
        S9260CZC1_98260(
            "cve-2026-43499",
            "One UI 8.0",
            "SM-S9260 港版 Galaxy S24+ CZC1",
            "CZC1",
            Region.HONGKONG_TAIWAN,
            "ksud-32525",
            tested = false,
            engine = Engine.POSIX_CPUTIMERS_98260,
            kernelBuildNumber = "31999054",
        ),
        // SM-S9280 国行 S24 Ultra One UI 9.0（S9280ZCU6EZK5，内核 6.1.162-3610365，
        // 2026-11-30 构建）——issue #80 / PR #86。定标与 EZK1 同套（三处调用点 +0x1c），
        // 载荷用 mrlihx EZK5 std 版 umhpipe（不写 kdp_enable，该内核写即 panic）。
        // 2026-12-28 真机验证成功：umhpipe + 3.2.5，su -c id = uid=0 context=u:r:ksu:s0。
        S9280EZK5(
            "cve-2026-43499",
            "One UI 9.0",
            "SM-S9280 国行 S24 Ultra",
            "EZK5",
            Region.CHINA,
            "ksud-32525",
            tested = true,
            engine = Engine.POSIX_CPUTIMERS_98260,
            kernelBuildNumber = "3610365",
            samtimerMode = "umhpipe",
        ),
        // SM-S9280 国行 S24 Ultra One UI 9.0 EZL2（S9280ZCS6EZL2，3610365 的 12-21
        // 重建）——PR #86。与 S9280EZK5 同一套常量、同一份载荷（target libtimer 字节相同），
        // 单独成条目供 UI 精确显示/选择；同构建号按构建码优先推荐。
        // 2026-12-29 真机验证成功：umhpipe + 3.2.5。
        S9280EZL2(
            "cve-2026-43499",
            "One UI 9.0",
            "SM-S9280 国行 S24 Ultra",
            "EZL2",
            Region.CHINA,
            "ksud-32525",
            tested = true,
            engine = Engine.POSIX_CPUTIMERS_98260,
            kernelBuildNumber = "3610365",
            samtimerMode = "umhpipe",
        ),
        // —— S25 系列（Android 15，kernel 6.6）——
        S9310CZG1("cve-2026-43499-S9310ZCSCCZG1", "One UI 8.5", "SM-S9310 国行 S25", "CZG1", Region.CHINA, "ksud-android15-6.6", tested = false),
        S9360CZG1("cve-2026-43499-S9360ZCSCCZG1", "One UI 8.5", "SM-S9360 国行 S25+", "CZG1", Region.CHINA, "ksud-android15-6.6", tested = false),
        S9370CZG1("cve-2026-43499-S9370ZCS9CZG1", "One UI 8.5", "SM-S9370 国行 S25 系列", "CZG1", Region.CHINA, "ksud-android15-6.6", tested = false),
        S9370CZF1("cve-2026-43499-S9370ZCU8CZF1", "One UI 8.5", "SM-S9370 国行 S25 系列", "CZF1", Region.CHINA, "ksud-android15-6.6", tested = false),
        S9370HCZG1("cve-2026-43499-S9370ZHS9CZG1", "One UI 8.5", "SM-S9370 港版 S25 系列", "CZG1", Region.HONGKONG_TAIWAN, "ksud-android15-6.6", tested = false),
        S9380BZA1("cve-2026-43499-S9380ZCS8BZA1", "One UI 8.5", "SM-S9380 国行 S25 Ultra", "BZA1", Region.CHINA, "ksud-android15-6.6", tested = false),
        S9380BZC1("cve-2026-43499-S9380ZCS9BZC1", "One UI 8.5", "SM-S9380 国行 S25 Ultra", "BZC1", Region.CHINA, "ksud-android15-6.6", tested = false),
        S9380CZG1("cve-2026-43499-S9380ZCSCCZG1", "One UI 8.5", "SM-S9380 国行 S25 Ultra", "CZG1", Region.CHINA, "ksud-android15-6.6", tested = false),
        S9380CZF1("cve-2026-43499-S9380ZCUBCZF1", "One UI 8.5", "SM-S9380 国行 S25 Ultra", "CZF1", Region.CHINA, "ksud-android15-6.6", tested = false),
        // —— S26 系列（Android 16，kernel 6.12）——
        S9420AZG1("cve-2026-43499-S9420ZCS4AZG1", "One UI 9", "SM-S9420 国行 S26", "AZG1", Region.CHINA, "ksud-android16-6.12", tested = false),
        S9470AZG1("cve-2026-43499-S9470ZCS4AZG1", "One UI 9", "SM-S9470 国行 S26+", "AZG1", Region.CHINA, "ksud-android16-6.12", tested = false),
        S9480AZG1("cve-2026-43499-S9480ZCS4AZG1", "One UI 9", "SM-S9480 国行 S26 Ultra", "AZG1", Region.CHINA, "ksud-android16-6.12", tested = false),
        // —— 折叠屏 ——
        F7310GZF1("cve-2026-43499-F7310TBS9GZF1", "One UI 7", "SM-F7310 国行 Z Flip5", "GZF1", Region.CHINA, "ksud-android13-5.15", tested = false),
        F7410DZF2("cve-2026-43499-F7410ZCS4DZF2", "One UI 8.5", "SM-F7410 国行 Z Flip6", "DZF2（同 S24 固件）", Region.CHINA, "ksud-selected", tested = false),
        F7410DZG3("cve-2026-43499-F7410ZCS4DZG3", "One UI 8.5", "SM-F7410 国行 Z Flip6", "DZG3", Region.CHINA, "ksud-selected", tested = false),
        // —— 韩版（b6q 独立定标载荷 + 专属 32601 驱动）——
        // 2026-10-18 beta.191 真机反馈通过（issue #16），v3.5.1 起按已实测发布
        F741NDZE1("cve-2026-43499-F741NKSS4DZE1", "One UI 8.5", "SM-F741N 韩版 Z Flip6", "DZE1", Region.KOREA, "ksud-f741n-32601", tested = true),
        // —— 欧版（e3q 独立定标载荷 + 专属 32601 驱动）——
        // SM-S928B（EZIF）One UI 9.0 / kernel 6.1.162（构建号 34343818）：6.1.145 → 6.1.162
        // 代际跃升，以港版 DZE2 为模板做全量符号迁移（25 项）+ P0 指纹重生成。
        // 2026-10-23 真机实测通过 → 本版起按「已实测」发布（无需再开「未经测试的载荷」）
        S928BEZIF("cve-2026-43499-S928BXXU6EZIF", "One UI 9.0", "SM-S928B 欧版 S24 Ultra", "EZIF", Region.HONGKONG_TAIWAN, "ksud-ezif-32601", tested = true),
        // SM-S9280（港版 TGY S24 Ultra）One UI 9.0 / kernel 6.1.162（构建号 34343818）：
        // 与 S928B EZIF 同内核构建，但本载荷**按本机 Image 重新生成 p0 指纹**
        // （256 qword 中 6 个与 S928B 不同）并重推全部符号偏移（23 项与 S928B 一致）。
        // 目标设备 S9280ZHU6EZIF 真机确认运行同内核，KASLR/tracefs 已验证；
        // root 链路（fops）待本机实测确认，因此暂标记为未测试。
        // 标定来源：Root-My-Galaxy-Payloads src/targets/e3q-S9280ZHU6EZIF（2026-10-25）。
        // SM-S721B（Galaxy S24 FE，r12s / Exynos 2400e）One UI 9.0 / kernel 6.1.162-android14-11：
        // 无 -<build>-ab 后缀。按 issue #51 的 FEZJ6 boot.img 做标准定标：
        //  - kallsyms 115,697 符号；关键符号/3 处 alloc site 与 S721BXXUEEZIF offsets.h 一致
        //  - BTF 对比 k_itimer/cred/task_struct/pipe/workqueue 与 EZIF 相同
        //  - 载荷：timer_samtimer.c + FE 常量 + RMS_PHYS_SCAN=1（修正扫描步长/偏移）
        //  - untested，仅 all/exp（issue #49 / #51）
        S721BEZIF(
            "cve-2026-43499",
            "One UI 9.0",
            "SM-S721B 欧版 S24 FE",
            "EZIF",
            Region.HONGKONG_TAIWAN,
            "ksud-32525",
            tested = false,
            engine = Engine.POSIX_CPUTIMERS_98260,
        ),
        // S721BXXUFEZJ6（FE 欧版，2026-10-19 构建）：与 UEEZIF 同一份 r12s 内核（符号/site/BTF 全同），
        // 共用同一份 FE target（targets/S721BXXUEEZIF 与 S721BXXUFEZJ6 的 libtimer 相同）。
        S721BEZJ6(
            "cve-2026-43499",
            "One UI 9.0",
            "SM-S721B 欧版 S24 FE",
            "EZJ6",
            Region.HONGKONG_TAIWAN,
            "ksud-32525",
            tested = false,
            engine = Engine.POSIX_CPUTIMERS_98260,
        ),

        S9280EZIF(
              "cve-2026-43499-S9280ZHU6EZIF",
              "One UI 9.0",
              "SM-S9280 港版 S24 Ultra",
              "EZIF",
              Region.HONGKONG_TAIWAN,
              // 默认 3.2.5：EZIF 上实测可用（3.3.0 的几种 KDP ksud 在 EZIF 上
              // 要么 late-load rc=0 但模块不加载，要么直接 panic，暂不作为默认）。
              "ksud-32525",
              tested = true,
              engine = Engine.POSIX_CPUTIMERS_98260,
              kernelBuildNumber = "34343818",
          ),
        // SM-S921E（国际版 S24，e1q / Exynos 2400）One UI 9.0 / kernel 6.1.162（构建号 34343818）：
        // 与 EZIF 同内核构建；issue #33 实测（v3.6.0 build 263）posix-cputimers 98260 引擎 + 3.2.5 驱动
        // 直接可用（日志里 engine=POSIX_CPUTIMERS_98260、ksud-32525），KNOX 完好。
        // S24 全系国行 DZJ3（One UI 8.5 / kernel 6.1.145 / 构建号 3254743）：
        // S9280ZCS6DZJ3（e3q）与 S9210ZCS6DZJ3（e1q）共用同一份内核镜像
        // （changelist 3254743、构建时间相同），offsets 无需区分；
        // per-target 载荷目录按设备构建号取：targets/S9280ZCS6DZJ3、targets/S9210ZCS6DZJ3。
        // 社区定标 PR #44 / issue #40；e1q 真机验证见 mrlihx/galaxy-s24-e1q-dzj3-temp-root。
        S9280DZJ3(
            "cve-2026-43499",
            "One UI 8.5",
            "S24 全系 · 国行（S9280 / S9210）DZJ3",
            "DZJ3",
            Region.CHINA,
            "ksud-32525",
            tested = true,
            engine = Engine.POSIX_CPUTIMERS_98260,
        ),
        S921EDZIF(
            "cve-2026-43499-S9280ZHU6EZIF",
            "One UI 9.0",
            "SM-S921E 国际版 S24",
            "DZIF",
            Region.HONGKONG_TAIWAN,
            "ksud-32525",
            tested = true,
            engine = Engine.POSIX_CPUTIMERS_98260,
            kernelBuildNumber = "34343818",
        ),

        // —— EZJ1（One UI 9.0 / kernel 6.1.162 / 构建号 34343818）——
        // 和 EZIF 同一份内核，只是构建串不同；43499 已修复，必须用 98260 引擎。
        // 云端日志（近 45 天）：S928BXXS6EZJ1 22 个独立 install 用 98260 成功、S9280ZHS6EZJ1 4 个，
        // 因此单独建条目，避免 EZJ1 用户误选 GHOSTLOCK 的 EZIF 条目（3.6% 成功率）。
        // EZK1（2026-11-09 重编内核，34343818）：符号与 EZIF 基本一致，仅三处调用点 +0x1c。
        // 已按 S928U1UES6EZK1 boot.img 定标出 targets/<buildTag>/libtimer；
        // 未定标的 EZK1 变体由 hasPerTargetLibtimer 守卫拦下（避免回退到 e3q 公共载荷）。
        S928BEZK1(
            "cve-2026-43499",
            "One UI 9.0",
            "SM-S928B/W/U1/U EZK1",
            "EZK1",
            Region.HONGKONG_TAIWAN,
            "ksud-32525",
            tested = false,
            engine = Engine.POSIX_CPUTIMERS_98260,
            kernelBuildNumber = "34343818",
              samtimerMode = "fake",
        ),
        // SM-S9280 港版 S24 Ultra（e3q，AYB3：6.1.75，One UI 6.1）——issue #77，新机型只用 98260。
        S9280AYB3(
            "cve-2026-43499",
            "One UI 6.1",
            "SM-S9280 港版 S24 Ultra",
            "AYB3",
            Region.HONGKONG_TAIWAN,
            "ksud-32525",
            tested = false,
            engine = Engine.POSIX_CPUTIMERS_98260,
            kernelBuildNumber = "29543898",
        ),
        // SM-S921E 国际版 S24（e1q，DZK1 2026-11-18 构建）——issue #66，常量与 EZK1 完全相同。
        S921EDZK1(
            "cve-2026-43499",
            "One UI 9.0",
            "SM-S921E 国际版 S24",
            "DZK1",
            Region.HONGKONG_TAIWAN,
            "ksud-32525",
            tested = false,
            engine = Engine.POSIX_CPUTIMERS_98260,
            kernelBuildNumber = "34343818",
            samtimerMode = "fake",
        ),
        // SM-S926B 欧版 S24+（e2s，EZK1 2026-11-10 构建）——issue #72
        S926BEZK1(
            "cve-2026-43499",
            "One UI 9.0",
            "SM-S926B 欧版 S24+",
            "EZK1",
            Region.EUROPE,
            "ksud-32525",
            tested = false,
            engine = Engine.POSIX_CPUTIMERS_98260,
            samtimerMode = "fake",
        ),
        // SM-S926N 韩版 S24+（e2s，EZK1 2026-11-09 构建）
        S926NEZK1(
            "cve-2026-43499",
            "One UI 9.0",
            "SM-S926N 韩版 S24+",
            "EZK1",
            Region.KOREA,
            "ksud-32525",
            tested = false,
            engine = Engine.POSIX_CPUTIMERS_98260,
            samtimerMode = "fake",
        ),
        // SM-S926N 韩版 S24+（e2s，EZJB 2026-10-19 构建）：10 月内核，走 UMH
        S926NEZJB(
            "cve-2026-43499",
            "One UI 9.0",
            "SM-S926N 韩版 S24+",
            "EZJB",
            Region.KOREA,
            "ksud-32525",
            tested = false,
            engine = Engine.POSIX_CPUTIMERS_98260,
        ),
        // SM-S921B 欧版 S24（e1s / Exynos 2400，EZK1 2026-11-10 构建）——PR #75，
        // 真机验证 fake 通道可 KSU_LOADED；UMH 路径在该内核上会被静默丢弃。
        // 仅 EUX 定标；其他地区同一构建号可能不同内核，不要混用。
        S921BEZK1(
            "cve-2026-43499",
            "One UI 9.0",
            "SM-S921B 欧版 S24 (EUX)",
            "EZK1",
            Region.EUROPE,
            "ksud-32525",
            tested = false,
            engine = Engine.POSIX_CPUTIMERS_98260,
            samtimerMode = "fake",
        ),

        S928BEZJ1(
            "cve-2026-43499",
            "One UI 9.0",
            "SM-S928B 欧版 S24 Ultra",
            "EZJ1",
            Region.HONGKONG_TAIWAN,
            "ksud-32525",
            tested = true,
            engine = Engine.POSIX_CPUTIMERS_98260,
            kernelBuildNumber = "34343818",
        ),
        S9280EZJ1(
            "cve-2026-43499",
            "One UI 9.0",
            "SM-S9280 港版 S24 Ultra",
            "EZJ1",
            Region.HONGKONG_TAIWAN,
            "ksud-32525",
            tested = true,
            engine = Engine.POSIX_CPUTIMERS_98260,
            kernelBuildNumber = "34343818",
        ),
        // EZJB（2026-10 的第二次更新）：内核串仍是 6.1.162-android14-11-34343818-abS928BXXU6EZJB，
        // 与 EZIF/EZJ1 **同一份内核**，只是 userspace 更新（修电池耗电），所以 98260 仍可打。
        // 云日志已有 2 个独立 install 在 EZJB 上成功；kernel build 相同 → 沿用 EZJ1 的结论即可。
        S928BEZJB(
            "cve-2026-43499",
            "One UI 9.0",
            "SM-S928B 欧版 S24 Ultra",
            "EZJB",
            Region.HONGKONG_TAIWAN,
            "ksud-32525",
            tested = true,
            engine = Engine.POSIX_CPUTIMERS_98260,
            kernelBuildNumber = "34343818",
        ),
        // —— 折叠屏 / 心系天下 / 韩版：共用最近载荷（日志实测）——
        // F9560ZCS4DZH5：14 个独立 install 用 DZF2 载荷成功（issue #36 也两次手动成功）
        F9560DZH5("cve-2026-43499", "One UI 8.5", "SM-F9560 港版 Z Fold6", "DZH5", Region.HONGKONG_TAIWAN, "ksud-selected", tested = true),
        // F9560ZCS4DZJ1（国行 Z Fold6 DZJ1，内核 6.1.145-3254009 / 2026-10-15）：
        // issue #61 实测该内核与 W9025ZCS4DZJ1 是同一份内核二进制，复用其 98260 载荷
        // 手动 staging 成功（KSU_LOADED / uid=0）。43499 在该内核已修复，只走 98260。
        F9560DZJ1("cve-2026-43499", "One UI 8.5", "SM-F9560 国行 Z Fold6", "DZJ1", Region.CHINA, "ksud-32525", tested = true, engine = Engine.POSIX_CPUTIMERS_98260),
        // F956NKSU4EZIH（韩版 Fold6）：6 个独立 install 用 S928B EZIF 载荷成功
        F956NEZIH("cve-2026-43499-S928BXXU6EZIF", "One UI 9.0", "SM-F956N 韩版 Z Fold6", "EZIH", Region.KOREA, "ksud-ezif-32601", tested = true),
          // F956NKSS4EZK1（韩版 Fold6，2026-11-05 构建）：98260，常量与 S928B EZK1 相同
          F956NEZK1(
              "cve-2026-43499",
              "One UI 9.0",
              "SM-F956N 韩版 Z Fold6",
              "EZK1",
              Region.KOREA,
              "ksud-32525",
              tested = false,
              engine = Engine.POSIX_CPUTIMERS_98260,
              kernelBuildNumber = "34343818",
              samtimerMode = "fake",
          ),
        // W9025ZCS4DZH5（W25 国行）：3 个独立 install 用 DZF2 载荷成功
        W9025DZH5("cve-2026-43499", "One UI 8.5", "W9025 国行 心系天下 W25", "DZH5", Region.CHINA, "ksud-selected", tested = true),
        // W9025ZCS4DZJ1（W25 国行 DZJ1，One UI 8.5）：issue #58 实测该内核与 S9280ZCS6DZJ3
        // 是**同一份内核二进制**（107,299 个符号、BTF 大小与关键符号偏移全部一致），
        // 可直接复用 DZJ3 的 98260 载荷（targets/W9025ZCS4DZJ1/libtimer）；43499 在该内核已修复。
        W9025DZJ1("cve-2026-43499", "One UI 8.5", "W9025 国行 心系天下 W25", "DZJ1", Region.CHINA, "ksud-32525", tested = true, engine = Engine.POSIX_CPUTIMERS_98260),

        // SM-S928B（EUR）One UI 8.0 / kernel 6.1.128（构建号 31999054）：与港版 CZA1 同构建号但
        // **非同一机型**（欧版 S928B vs 港版 S9280），.rodata 差 8 字节（nfnetlink_log 0x0160b70d vs
        // 港版 0x0160b705），故独立定标、不可与港版 CZA1 载荷互换。
        // 驱动沿用通用 6.1 系列（ksud-selected，运行时按内核 vermagic 替换），未构建专属驱动。
        S928BCZA1("cve-2026-43499-S928BXXS4CZA1", "One UI 8.0", "SM-S928B 欧版 S24 Ultra", "CZA1（欧版）", Region.HONGKONG_TAIWAN, "ksud-selected", tested = false),
        // SM-S928B（EUR）One UI 7.0 / kernel 6.1.99（构建号 30958380）：同上，独立定标。
        S928BBYD9("cve-2026-43499-S928BXXU4BYD9", "One UI 7.0", "SM-S928B 欧版 S24 Ultra", "BYD9（欧版）", Region.HONGKONG_TAIWAN, "ksud-selected", tested = false),
        // SM-S928B（EUR）One UI 6.1 / kernel 6.1.75（构建号 29543898）：同上，独立定标。
        // 6.1.75 为本 App 支持的最早 6.1 代际，若真机失败优先怀疑 CALL_USERMODEHELPER/pipe 相关
        // 上游行为变化（该内核早于多个 GKI 补丁），而非偏移。
        S928BAXK5("cve-2026-43499-S928BXXU4AXK5", "One UI 6.1", "SM-S928B 欧版 S24 Ultra", "AXK5（欧版）", Region.HONGKONG_TAIWAN, "ksud-selected", tested = false),
        F7660BZG3("cve-2026-43499-F7660ZCSBBZG3", "One UI 8.5", "SM-F7660 国行 Z Flip7", "BZG3", Region.CHINA, "ksud-android15-6.6", tested = false),
        F9460GZF1("cve-2026-43499-F9460ZCS9GZF1", "One UI 7", "SM-F9460 国行 Z Fold5", "GZF1", Region.CHINA, "ksud-android13-5.15", tested = false),
        F9560DZG3("cve-2026-43499-F9560ZCS4DZG3", "One UI 8.5", "SM-F9560 国行 Z Fold6", "DZG3", Region.CHINA, "ksud-selected", tested = false),
        F956UDZG3("cve-2026-43499-F956USQS4DZG3", "One UI 8.5", "SM-F956U 美版 Z Fold6", "DZG3", Region.HONGKONG_TAIWAN, "ksud-selected", tested = false),
        F9660BZG3("cve-2026-43499-F9660ZCSBBZG3", "One UI 8.5", "SM-F9660 国行 Z Fold7", "BZG3", Region.CHINA, "ksud-android15-6.6", tested = false),
        F9660BZDP("cve-2026-43499-F9660ZCU9BZDP", "One UI 8.5", "SM-F9660 国行 Z Fold7", "BZDP", Region.CHINA, "ksud-android15-6.6", tested = false),
        F966BBZG3("cve-2026-43499-F966BXXSBBZG3", "One UI 8.5", "SM-F966B 欧版 Z Fold7", "BZG3", Region.HONGKONG_TAIWAN, "ksud-android15-6.6", tested = false),
        // —— 心系天下 ——
        // W23（SM-W9023N，Fold4 国行 W 系）：cape/SM8450，Android 12，内核 5.10.236。
        // 与 S24 是完全不同的平台与内核世代，独立定标；KSU 用 android12-5.10 线。
        W9023AIZF1("cve-2026-43499-W9023ZCSAIZF1", "Android 12", "W9023N 国行 心系天下 W23", "AIZF1", Region.CHINA, "ksud-android12-5.10", tested = false),
        W9025DZF2("cve-2026-43499-W9025ZCS4DZF2", "One UI 8.5", "W9025 国行 心系天下 W25", "DZF2", Region.CHINA, "ksud-selected", tested = false),
        W9025DZG3("cve-2026-43499-W9025ZCS4DZG3", "One UI 8.5", "W9025 国行 心系天下 W25", "DZG3", Region.CHINA, "ksud-selected", tested = true),
        W9026BZG3("cve-2026-43499-W9026ZCS8BZG3", "One UI 8.5", "W9026 国行 心系天下 W26", "BZG3", Region.CHINA, "ksud-android15-6.6", tested = false),
        W9026BZF1("cve-2026-43499-W9026ZCU7BZF1", "One UI 8.5", "W9026 国行 心系天下 W26", "BZF1", Region.CHINA, "ksud-android15-6.6", tested = false),

        // —— CVE-2026-99491（Wacom HID `touch_input` UAF，6.1.162，6.1.193 修复）——
        // 整合自 com.roottimer.app 3.7.2-EZL2-99491-ksu332（原包 debug 签名）。
        // 载荷无硬编码内核地址、靠 /proc/kallsyms 运行时解析，自带 KSU 3.3.2 三星适配；
        // 原包门禁写死 EZL2，这里按同款固件先接入，未实测（仅 exp/all 包分发）。
        // 注意：触发 UAF 可能 panic；真机验证前不要作为默认引擎推荐。
        // 99491 引擎的 EZL2 实验条目（与上面的 98260 S9280EZL2 共存，未实测、仅 exp/all 包）。
        // 98260 已实测且优先推荐；99491 作为 Wacom HID UAF 备选引擎，需启用「未经测试的载荷」才显示。
        S9280EZL2_99491("cve-2026-99491", "One UI 9.0", "SM-S9280 Galaxy S24U EZL2", "EZL2", Region.CHINA, "ksud-332-99491", tested = false, engine = Engine.WACOM_HID_99491),
        ;

        /**
         * 条目覆盖的构建码（4 位，如 DZE2 / DZG1 / CZA1）。
         *
         * 载荷是按**内核构建**定标的：同一构建号的 S24 全系（S9210/S9260/S9280，
         * 含港台与欧美外版）通用——外版之间可以互串；跨构建号则不成立。
         * 因此这里从资产名里的 PDA 或适配范围里抽出构建码，用于启动前判断
         * 「用户选的载荷是否覆盖当前固件」，避免拿另一个构建的载荷空跑几百次。
         *
         * 正则要求构建码前后都不是字母数字，避免把 "Z Fold6" 里的 OLD6 之类当构建码。
         */
        private val coveredBuildCodes: List<String>
            get() {
                val source = (assetName + " " + range).uppercase()
                return Regex("(?<![A-Z0-9])[A-Z]{3}\\d(?![0-9A-Z])")
                    .findAll(source)
                    .map { it.value }
                    .toList()
            }

        /**
         * 当前固件的构建码是否落在该条目覆盖范围内。
         *
         * 解析不出构建码时返回 true（宁可放过也不误报）——判据不足就不打扰用户。
         * 范围内的两个端点按字典序比较即可：DZE2 < DZF1 < DZF2 < DZG1。
         */
        /**
         * 入口 device 字符串里写明的机型（如 `SM-S921E`、`SM-S928B/W/U1/U`）是否与
         * 当前设备的 Build.MODEL 匹配。机型是"同一内核构建号被多个机型共用"时区分
         * 条目（例如 S921Q 的 EZK6 内核同为 34343818，但绝不能拿 S921E 的 S921DZIF
         * 条目去打，issue #76）。device 里没有 SM- 机型（宽范围条目）时不做限制。
         */
        private fun modelMatches(deviceModel: String): Boolean {
            val dm = deviceModel.uppercase()
            if (dm.isBlank()) return true
            val token = Regex("[A-Z0-9/]*SM-[A-Z0-9/]+").find(device.uppercase())?.value ?: return true
            val parts = token.split('/')
            val first = parts[0]
            if (!Regex("SM-[A-Z]\\d{3}[A-Z0-9]").matches(first)) return true
            val base = first.dropLast(1)
            val models = mutableSetOf(first)
            for (p in parts.drop(1)) {
                models += if (p.length <= 2) base + p else "SM-" + p
            }
            return dm in models
        }

        fun coversBuild(
              deviceBuildTag: String,
              deviceKernelRelease: String = "",
              deviceKernelBuildDate: String? = null,
              deviceModel: String = "",
          ): Boolean {
              if (!modelMatches(deviceModel)) return false
              // 已知会坏的内核构建（同一构建号被重编后 98260 已修/行为变化），
              // 不能再给 98260 载荷：EZK1（2026-11-09 构建）实测 4 秒后重启。
              // 注意不能要求日期完全相等：EZIF 是 09-19、EZJ1/EZJB 是 10-21，
              // 同一份载荷都实测可用，所以只拦黑名单。
              if (engine == Engine.POSIX_CPUTIMERS_98260) {
                  if (deviceKernelBuildDate != null &&
                      deviceKernelBuildDate in KNOWN_BAD_KERNEL_BUILD_DATES
                  ) return false
                  if (deviceBuildTag.takeLast(4).uppercase() in KNOWN_BAD_BUILD_CODES)
                      return false
              }
            // 98260 这类"按内核构建定标"的载荷：只看内核构建号，不看构建串。
            // EZIF/EZJ1/EZJB/EZJD… 都共用同一份内核，这样 userspace 更新无需每次加条目。
            kernelBuildNumber?.let { want ->
                val have = kernelBuildNumberOf(deviceKernelRelease)
                if (have != null) return have == want
                // 内核串读不到就退回构建码判断（宁可放过也不误报）
            }
            val dev = deviceBuildTag.takeLast(4).uppercase()
            if (dev.length < 4 || !dev.matches(Regex("[A-Z]{3}\\d"))) return true
            val codes = coveredBuildCodes
            return when (codes.size) {
                0 -> true
                1 -> codes[0] == dev
                else -> dev in minOf(codes.first(), codes.last())..maxOf(codes.first(), codes.last())
            }
        }

        /**
         * 设备构建码（构建串末 4 位，如 `EZL2`）是否在本条目声明的构建码里
         * （从 range/assetName 抽出）。同一 [kernelBuildNumber] 可以是多个独立条目
         * （EZK5 与 EZL2 同为 3610365），自动检测用它做精确优先，免得重编内核都显示成旧条目。
         */
        fun matchesBuildCode(deviceBuildTag: String): Boolean =
            deviceBuildTag.takeLast(4).uppercase() in coveredBuildCodes

        /** 供不匹配提示展示：这个条目实际覆盖的构建描述。 */
        val coveredLabel: String
            get() = kernelBuildNumber?.let { "kernel $it" }
                ?: coveredBuildCodes.joinToString(" / ").ifEmpty { range }

        /** 机型系列（固件选择页筛选用）：从机型字符串识别 S23/S24/S25/S26/折叠屏/心系天下 */
        val series: Series
            get() =
                when {
                    "Z Flip" in device || "Z Fold" in device || device.startsWith("SM-F") -> Series.FOLD
                    "心系天下" in device || device.startsWith("W9") -> Series.W
                    "S91" in device -> Series.S23
                    "S92" in device -> Series.S24
                    "S93" in device -> Series.S25
                    "S94" in device -> Series.S26
                    else -> Series.S24
                }
    }

    /** 地区分组：国行 / 港版台版 / 韩版（同构建号共用载荷） */
    
    enum class Region(val label: String) {
        CHINA("国行"),
        HONGKONG_TAIWAN("港版/台版"),
        KOREA("韩版"),
        EUROPE("欧版"),
    }

    /** 机型系列（固件选择页筛选用） */
    enum class Series(val label: String) {
        S23("S23"),
        S24("S24"),
        S25("S25"),
        S26("S26"),
        FOLD("折叠屏"),
        W("心系天下"),
        ;

        companion object {
            /** 由 Build.MODEL / 构建标签推断系列（分系列包用来提示“装错包了”）。 */
            fun fromModel(model: String): Series? {
                val m = model.uppercase()
                return when {
                    m.startsWith("SM-F") -> FOLD
                    m.startsWith("SM-W9") -> W
                    m.contains("S91") -> S23
                    m.contains("S92") -> S24
                    m.contains("S93") -> S25
                    m.contains("S94") -> S26
                    else -> null
                }
            }
        }
    }

    /**
     * 本安装包覆盖的机型系列；`null` 表示全量包（`all` flavor，不限系列）。
     *
     * 分系列拆包后每个 APK 只带该系列的载荷与 KSU 驱动（见 `tools/split_assets.py`），
     * 所以固件列表必须只列本系列，否则用户会选到一个包里根本不存在的载荷。
     */
    val packagedSeries: Series? =
        when (BuildConfig.SERIES) {
            "S23" -> Series.S23
            "S24" -> Series.S24
            "S25" -> Series.S25
            "S26" -> Series.S26
            "FOLD" -> Series.FOLD
            "W" -> Series.W
            else -> null
        }

    /**
     * 本安装包实际打包了哪些固件条目（由 tools/split_assets.py 写进 BuildConfig）。
     * 空集合表示清单缺失（旧构建/未跑脚本），此时不过滤，退回全部条目。
     */
    private val packagedEntryNames: Set<String> =
        BuildConfig.PACKAGED_ENTRIES.takeIf { it.isNotBlank() }?.split(',')?.toSet().orEmpty()

    /**
     * 本包内可选的固件条目。
     *
     * 以 [packagedEntryNames] 为准（"列表里有的，包里一定有载荷"）：
     * 官方系列包只列该系列**已实测**条目；`all` / `exp` 列全部。
     */
    val availableFirmwareVersions: List<FirmwareVersion>
        get() = if (packagedEntryNames.isEmpty()) {
            FirmwareVersion.entries
        } else {
            FirmwareVersion.entries.filter { it.name in packagedEntryNames }
        }


    /** 授权方式：Shizuku（需装 Shizuku App）或无线调试（Android 11+ 直连） */
    enum class AuthMethod { SHIZUKU, ADB_WIRELESS }

    /** 一条日志（stage=所属阶段 0=阶段外, summary=是否为总结性标题行） */
    data class LogLine(val stage: Int, val text: String, val summary: Boolean = false)

    data class UiState(
        /** 完整日志（每行一条，跨 stage 累积，不再被新输出覆盖） */
        val logLines: List<LogLine> = emptyList(),
        /** 当前执行到的阶段（1..5，0=未开始） */
        val currentStage: Int = 0,
        val busy: Boolean = false,
        val rooted: Boolean = false,
        /** KSU 驱动是否已加载（由 refreshKsuStatus 检测，重启后仍准确；僵尸条目不算） */
        val ksuLoaded: Boolean = false,
        /** 驱动是否为 late-load/越狱模式加载（来自 ksud debug info 的 late_load 字段） */
        val ksuLateLoad: Boolean = false,
        /** /proc/modules 有 kernelsu 残留但驱动实际不可用（late-load/insmod 失败留下的僵尸条目） */
        val ksuZombie: Boolean = false,
        /** KSU 状态详情（点击状态徽章弹出；refreshKsuStatus 填充） */
        val ksuDetail: String = "",
        /** KNOX 状态展示文案（由 refreshKnox 填充） */
        val knoxState: String = "",
    )

    private val _state = MutableStateFlow(UiState())
    val state: StateFlow<UiState> = _state

    /** 一次性事件：达到捐赠里程碑时发射（携带当前成功次数）。 */
    private val _donationEvent = MutableSharedFlow<Int>(extraBufferCapacity = 1)
    val donationEvent: SharedFlow<Int> = _donationEvent

    private val donationManager = DonationManager(app)

    /** exploit 进程的原始输出累积缓冲（跨轮询保留，用于计算增量） */
    private val captured = StringBuilder()

    /** 本轮运行在 logLines 里的起始下标（-1 表示未开始过，此时上报退化为整段）。 */
    private var runStartIndex = -1

    /**
     * 本轮运行编号，形如 `<机器标识前 8 位>-<起始毫秒>`。
     *
     * 每次运行写进日志一行（`RUN-ID: …`），服务端拿它做精确去重：
     * 同一轮无论被自动发送还是被手动重复上传，编号都一样，直接判重即可；
     * 也就不必再靠"抹掉数字再哈希"这种启发式（那种做法理论上能被构造碰撞）。
     * 前缀带机器标识，便于人肉定位；毫秒后缀保证同一台机器多次运行互不相同。
     */
    private var currentRunId = ""
    /** 未以换行结尾的半行（下次追加时续上） */
    private var pendingPartial = ""
    /** 当前阶段（由 [n/5] 标题行驱动） */
    private var currentStage = 0

    /**
     * 实际推送的 GhostLock 载荷。
     *
     * 宽范围条目（如「S24 全系 国行 DZE2–DZH3」）的 assetName 是通用版
     * `cve-2026-43499`（按 EZIF 布局编译），但 APK 里同时带了按构建号命名的
     * per-firmware 载荷；设备构建号恰好有专属载荷时必须优先用它，否则会把
     * EZIF 布局的 p0 profile 打到别的内核上（issue #65：p0 write status=256）。
     */
    private val payloadName: String
        get() {
            val entryAsset = firmwareVersion.assetName
            if (entryAsset == "cve-2026-43499") {
                val tag = effectiveBuildTag
                if (tag.isNotBlank() && tag != "unknown") {
                    val perBuild = "cve-2026-43499-$tag"
                    val exists = runCatching {
                        app.assets.open(perBuild).close()
                        true
                    }.getOrDefault(false)
                    if (exists) return perBuild
                }
            }
            return entryAsset
        }
    /** root 守护进程资产：BakaSU 模式用带 KSU_NO_DAEMON / 包名适配的变体 */
    private val rootHelperName: String
        get() = if (bakasuKernelEnabled) "cve-2026-43499-root-bakasu" else "cve-2026-43499-root"
    /** KernelSU 内核驱动：按所选固件的内核系列选择（5.15/6.1/6.6/6.12 各对应一个资产） */
    private val ksudName: String
        get() = if (bakasuKernelEnabled) "ksud-bakasu-dzh3" else ksuAssetFor(firmwareVersion)
    private val PREFS_SETTINGS = "settings"
    private val PREFS_FIRMWARE = "firmware_version"
    private val KEY_AUTH_METHOD = "auth_method"

    /** 实验性功能：无线调试授权（默认关闭；设置页开启后主页才显示相关控件） */
    private val KEY_ADB_WIRELESS_ENABLED = "adb_wireless_enabled"

    /** 未经测试的载荷（RootMyGalaxy 移植，未实测）：默认关闭，需设置页手动启用 */
    private val KEY_UNTESTED_PAYLOADS_ENABLED = "untested_payloads_enabled"

    /**
     * DirtyFrag 引擎（alpha 实验）。默认关闭。
     *
     * 与 GhostLock（现有链路）是互补关系而非替代：DirtyFrag 是确定性漏洞、
     * 不需要 Shizuku/ADB 配对、支持开机自动恢复，但会加载 permissive LKM 并
     * 污染页缓存。开关打开后：先做设备自检并输出报告，自检不过就拒绝动手。
     */
    private val KEY_DF_ENGINE_ENABLED = "df_engine_enabled"

    /** BakaSU 实验内核（三星 KDP/RKP/DEFEX 适配版）。默认关闭。 */
    private val KEY_BAKASU_KERNEL = "bakasu_kernel"

    /**
     * late-load 前禁用已安装的 KernelSU 模块。默认关闭。
     *
     * 移植自 fawyrad/Root-My-Galaxy 的「Disable KSU Modules」：冲突模块
     * （如 Mountify、bromitewebview）会在 late-load 加载驱动后立刻执行
     * post-fs-data/uninstall 脚本，把设备直接重启，导致临时 root 永远拿不到。
     * 开启后先把 /data/adb/modules 与 /data/adb/modules_update 移走，
     * 让 ksud 加载时看到空模块树。
     */
    private val KEY_DISABLE_KSU_MODULES = "disable_ksu_modules"

    /** 环境隐藏：跑完后关闭 su_compat（隐藏 /system/bin/su），重启后驱动默认值恢复 */
    private val KEY_HIDE_SU_COMPAT = "hide_su_compat"

    /** 当前 shell 执行器（Shizuku 或无线调试 adb），全部命令经由此执行。 */
    var shellExecutor: ShellExecutor = ShizukuController
        private set

    private val _dfEngineEnabled = MutableStateFlow(false)
    /** DirtyFrag 引擎开关状态流（供 UI 观察；读取当前值请用 dfEngineEnabled） */
    val dfEngineEnabledFlow: StateFlow<Boolean> = _dfEngineEnabled

    private val _bakasuKernelEnabled = MutableStateFlow(false)
    /** BakaSU 实验内核开关状态流（供 UI 观察；读取当前值请用 bakasuKernelEnabled） */
    val bakasuKernelEnabledFlow: StateFlow<Boolean> = _bakasuKernelEnabled

    private val _adbWirelessEnabled = MutableStateFlow(false)
    /** 无线调试授权是否启用（设置页开关；主页订阅此状态决定是否显示无线调试控件） */
    val adbWirelessEnabled: StateFlow<Boolean> = _adbWirelessEnabled

    private val _untestedPayloadsEnabled = MutableStateFlow(false)
    /** 未经测试的载荷是否启用（设置页开关；固件选择页据此显示 untested 条目） */
    val untestedPayloadsEnabled: StateFlow<Boolean> = _untestedPayloadsEnabled

    /**
     * 所选载荷与当前固件构建不符时的确认提示（非 null 即应弹窗）。
     *
     * 载荷按内核构建定标，跨构建号套用会在漏洞链第一步就失败；与其让用户空跑，
     * 不如先问一句——但仍允许继续（用户可能已知情，或我们解析不出构建码）。
     */
    private val _buildMismatch = MutableStateFlow<String?>(null)
    val buildMismatch: StateFlow<String?> = _buildMismatch

    /** Root 过程中检测到 Shizuku 消失（例如熄屏后被系统回收）。 */
    private val _shizukuLost = MutableStateFlow(false)
    val shizukuLost: StateFlow<Boolean> = _shizukuLost

    /** 用户看过构建不匹配提示，取消本次启动。 */
    fun dismissBuildMismatch() {
        _buildMismatch.value = null
    }

    /** 用户选择「仍然继续」：记下这次选择后照常启动。 */
    fun confirmStartAnyway() {
        _buildMismatch.value = null
        startInternal(force = true)
    }

    fun dismissShizukuLost() {
        _shizukuLost.value = false
    }

    /**
     * 用户选择改用无线调试直连：打开实验开关、切授权方式。
     * 这条通道由本 App 自己维持 ADB 连接，不依赖 Shizuku 进程是否存活。
     */
    fun switchToAdbWireless() {
        _shizukuLost.value = false
        setAdbWirelessEnabled(true)
        setAuthMethod(AuthMethod.ADB_WIRELESS)
    }

    init {
        // 无线调试授权：注入 RSA 密钥存储目录（App 私有目录），恢复上次连接状态
        AdbWirelessController.init(File(app.filesDir, "adb"))
        // 通知配对流程的诊断日志出口：配对发生在 Service/后台线程，必须切回主线程
        // 再写 StateFlow，否则违反 appendLog 的单线程前提。
        val mainHandler = android.os.Handler(android.os.Looper.getMainLooper())
        AdbPairingFlow.setLogger { line ->
            mainHandler.post { appendLog("◆ " + line) }
        }
        // 恢复上次选择的授权方式（Shizuku 或无线调试）
        val prefs = app.getSharedPreferences(PREFS_SETTINGS, android.content.Context.MODE_PRIVATE)
        val saved = prefs.getString(KEY_AUTH_METHOD, AuthMethod.SHIZUKU.name)
        val adbEnabled = prefs.getBoolean(KEY_ADB_WIRELESS_ENABLED, false)
        _adbWirelessEnabled.value = adbEnabled
        _untestedPayloadsEnabled.value = prefs.getBoolean(KEY_UNTESTED_PAYLOADS_ENABLED, untestedPayloadsDefault)
        _dfEngineEnabled.value = prefs.getBoolean(KEY_DF_ENGINE_ENABLED, false)
        _bakasuKernelEnabled.value = prefs.getBoolean(KEY_BAKASU_KERNEL, false)
        if (adbEnabled && saved == AuthMethod.ADB_WIRELESS.name) {
            shellExecutor = AdbWirelessController
        } else if (!adbEnabled && saved == AuthMethod.ADB_WIRELESS.name) {
            // 无线调试被禁用但上次选了它：强制回退 Shizuku，避免流程引用未启用的后端
            prefs.edit().putString(KEY_AUTH_METHOD, AuthMethod.SHIZUKU.name).apply()
        }
        restorePersistedLog()
        // 载荷在线状态：先发布本地缓存，超过 TTL 就在后台刷新。
        // 失败只是没有在线结论，机型页照常用内置默认值。
        viewModelScope.launch(Dispatchers.IO) {
            PayloadStatus.load(app)
            // 一行自检日志：当前条目能用哪些 KSU 版本、最终用哪个。
            // 排查"版本选择行是空的"这类问题时，看这一行就够了。
            logI(
                "ksu: ${firmwareVersion.name} versions=${ksuVersionsFor(firmwareVersion)}" +
                    " → ${ksuVersionEffective(firmwareVersion)} (${ksuAssetFor(firmwareVersion)})"
            )
        }
    }

    /** 设置页开关：启用/禁用无线调试授权。禁用时若当前是无线调试则回退 Shizuku 并断开。 */
    fun setAdbWirelessEnabled(enabled: Boolean) {
        val prefs = app.getSharedPreferences(PREFS_SETTINGS, android.content.Context.MODE_PRIVATE)
        prefs.edit().putBoolean(KEY_ADB_WIRELESS_ENABLED, enabled).apply()
        _adbWirelessEnabled.value = enabled
        if (!enabled && authMethod == AuthMethod.ADB_WIRELESS) {
            setAuthMethod(AuthMethod.SHIZUKU)
            AdbWirelessController.disconnect()
        }
    }

    /** 设置页开关：启用/禁用未经测试的载荷。禁用时若当前选中了 untested 条目则回退 DZF2。 */
    /**
     * 切换 SELinux enforce 模式，返回 (exitCode, 输出)，供界面提示。
     *
     * 顺序：
     *  1. App 进程内直接调 su（KernelSU / Magisk，见 RootShell），需已给本 App 授权 root；
     *  2. 失败则回退到 43499 的 helper，经 ShellExecutor（Shizuku / ADB，uid 2000）执行。
     *
     * 回退通道在两种情况下会失败：43499 的 root daemon 已退出；或 KSU late-load 之后
     * helper 转调 KSU 的 su 而 ksud daemon 未运行（su: connect daemon）—— 这正是设置页
     * 开关以前「点了没反应」的原因。
     */
    suspend fun setSelinuxPermissive(permissive: Boolean): Pair<Int, String> {
        val helper = stagingBase() + "/" + rootHelperName
        val direct = withContext(Dispatchers.IO) { RootShell.setSelinux(permissive, helper) }
        if (direct.first == 0) return direct
        return runCatching {
            val value = if (permissive) 0 else 1
            shellExecutor.shell(
                helper + " -c 'echo " + value + " > /sys/fs/selinux/enforce; getenforce' 2>&1")
        }.getOrElse { t: Throwable -> -1 to (t.message ?: t.toString()) }
    }

    fun setUntestedPayloadsEnabled(enabled: Boolean) {
        val prefs = app.getSharedPreferences(PREFS_SETTINGS, android.content.Context.MODE_PRIVATE)
        prefs.edit().putBoolean(KEY_UNTESTED_PAYLOADS_ENABLED, enabled).apply()
        _untestedPayloadsEnabled.value = enabled
        if (!enabled && !isTested(firmwareVersion)) {
            firmwareVersion = FirmwareVersion.DZF2
        }
    }

    /** 当前授权方式（持久化；Compose 可观察） */
    val authMethod: AuthMethod
        get() = app.getSharedPreferences(PREFS_SETTINGS, android.content.Context.MODE_PRIVATE)
            .getString(KEY_AUTH_METHOD, AuthMethod.SHIZUKU.name)
            .let { runCatching { AuthMethod.valueOf(it ?: AuthMethod.SHIZUKU.name) }.getOrDefault(AuthMethod.SHIZUKU) }

    /** 切换授权方式（立即生效，下次运行使用）。 */
    fun setAuthMethod(method: AuthMethod) {
        app.getSharedPreferences(PREFS_SETTINGS, android.content.Context.MODE_PRIVATE)
            .edit().putString(KEY_AUTH_METHOD, method.name).apply()
        shellExecutor = when (method) {
            AuthMethod.SHIZUKU -> ShizukuController
            AuthMethod.ADB_WIRELESS -> AdbWirelessController
        }
    }

    /** 调试选项：自动保存日志到磁盘 */
    private val KEY_AUTO_SAVE_LOG = "auto_save_log"

    /** 调试选项：上传完整 raw 日志（不截断 late-load 中间输出） */
    private val KEY_RAW_LOG = "raw_log"

    /** 机型/固件标识（供导出文件名使用） */
    private val KEY_DEVICE_BUILD_TAG = "device_build_tag"

    /** 反馈查询凭据（token）列表，逗号分隔；用于「我的反馈」查开发者回复 */
    private val KEY_FEEDBACK_TOKENS = "feedback_tokens"

    /** 目标固件版本（持久化；切换后立即生效并触发 Compose 重组） */
    var firmwareVersion: FirmwareVersion
        get() = _firmwareVersion.value
        set(value) {
            if (_firmwareVersion.value == value) return
            _firmwareVersion.value = value
            app.getSharedPreferences(PREFS_SETTINGS, android.content.Context.MODE_PRIVATE)
                .edit().putString(PREFS_FIRMWARE, value.name).apply()
        }

    /** Compose 可观察的固件版本状态（普通属性读写 SharedPreferences 不会触发重组） */
    private val _firmwareVersion: MutableStateFlow<FirmwareVersion> = MutableStateFlow(
        run {
            val prefs = app.getSharedPreferences(PREFS_SETTINGS, android.content.Context.MODE_PRIVATE)
            val name = prefs.getString(PREFS_FIRMWARE, FirmwareVersion.DZF2.name)
            val restored = FirmwareVersion.entries.firstOrNull { it.name == name } ?: FirmwareVersion.DZF2
            // 实测状态只认 APK 内置的 FirmwareVersion.tested（不读服务端）。
            // 未经测试的载荷开关已关且上次选中了 untested 条目：回退到已实测的 DZF2
            if (!prefs.getBoolean(KEY_UNTESTED_PAYLOADS_ENABLED, untestedPayloadsDefault) &&
                !restored.tested
            ) {
                prefs.edit().putString(PREFS_FIRMWARE, FirmwareVersion.DZF2.name).apply()
                FirmwareVersion.DZF2
            } else {
                restored
            }
        },
    )

    /** 供独立选择页收集的版本状态流（进程级单例 VM，跨 Activity 同步） */
    val firmwareVersionState: StateFlow<FirmwareVersion> = _firmwareVersion

    /**
     * 自动检测：按当前设备的构建串 + 内核构建号，挑一条最合适的固件条目。
     *
     * 排序优先级：98260 引擎 > 已实测 > 当前选中；全部条件都来自条目自身的
     * `coversBuild(构建串, 内核 release)`，所以 userspace 更新（EZJB/EZJD…）自动命中。
     * 没有候选时返回 null（页面展示"未匹配，请手动选择"）。
     */
    fun detectRecommendedTarget(): FirmwareVersion? {
        val kernel = System.getProperty("os.version").orEmpty()
        val candidates = availableFirmwareVersions.filter { v ->
            v.coversBuild(effectiveBuildTag, kernel, deviceKernelBuildDate, android.os.Build.MODEL) && (v.tested || untestedPayloadsEnabled.value)
        }
        if (candidates.isEmpty()) return null
        return candidates.sortedWith(
            compareByDescending<FirmwareVersion> { it.engine == Engine.POSIX_CPUTIMERS_98260 }
                .thenByDescending { it.tested }
                .thenByDescending { it.matchesBuildCode(effectiveBuildTag) }
                .thenByDescending { it.name == firmwareVersion.name }
        ).first()
    }

    // ── 载荷在线状态与 KSU 版本选择 ────────────────────────────────
    //
    // KSU 驱动清单/远程资产仍可从服务端 payloads.php 下发（见 [PayloadStatus]）；
    // 但**载荷实测状态（tested）只写在本地代码里**（FirmwareVersion.tested），
    // 不从服务端读取，也不随运行日志上传回填。

    private val KEY_KSU_VERSION = "ksu_version"

    /** 提权引擎偏好；null = 跟随固件条目默认（EZIF 默认 SamTimer，其余 GhostLock）。 */
    private val KEY_ENGINE = "engine_pref"

    /**
     * 全局 KSU 版本偏好（`3.2.5` / `3.3.0`）；null = 跟随条目默认。
     *
     * 做成**全局一个开关**而不是逐条目选资产：逐条目的芯片嵌在"点一下即返回"的机型卡片里，
     * 既难按（父级点击会抢事件，真机上是"点不动"），选完也看不出到底生效没有。
     * 版本清单仍按条目过滤——没有对应内核模块的固件不会出现那个版本。
     */
    private val _ksuVersion: MutableStateFlow<String?> = MutableStateFlow(
        app.getSharedPreferences(PREFS_SETTINGS, android.content.Context.MODE_PRIVATE)
            .getString(KEY_KSU_VERSION, null)
            ?.trim()
            ?.takeIf { it.isNotEmpty() }
    )
    val ksuVersionState: StateFlow<String?> = _ksuVersion

    /** 提权引擎偏好（null=跟随固件默认）；Compose 订阅它触发重组。 */
    private val _enginePref: MutableStateFlow<Engine?> = MutableStateFlow(
        app.getSharedPreferences(PREFS_SETTINGS, android.content.Context.MODE_PRIVATE)
            .getString(KEY_ENGINE, null)
            ?.let { name -> Engine.entries.firstOrNull { it.name == name } }
    )
    val engineState: StateFlow<Engine?> = _enginePref

    /** 该固件条目可选的引擎：98260 与 99491 各自锁定自身引擎，其余只有 GhostLock。 */
    fun engineOptionsFor(v: FirmwareVersion): List<Engine> = when (v.engine) {
        Engine.POSIX_CPUTIMERS_98260 -> listOf(Engine.POSIX_CPUTIMERS_98260)
        Engine.WACOM_HID_99491 -> listOf(Engine.WACOM_HID_99491)
        else -> listOf(Engine.GHOSTLOCK_43499)
    }

    /** 实际生效的引擎：偏好可用就用它，否则退回固件条目默认。 */
    fun engineEffective(v: FirmwareVersion, pref: Engine? = _enginePref.value): Engine {
        val options = engineOptionsFor(v)
          // 98260 / 99491 定标固件：锁定自身引擎，避免旧偏好把引擎拉回 GhostLock。
          if (v.engine == Engine.POSIX_CPUTIMERS_98260 || v.engine == Engine.WACOM_HID_99491) return v.engine
        return pref?.takeIf { it in options } ?: if (v.engine in options) v.engine else options.first()
    }

    /** 主页/日志展示用的载荷标签：98260 / 99491 显示引擎名，不再显示 43499 载荷名。 */
    fun payloadLabelFor(v: FirmwareVersion): String = when (engineEffective(v)) {
        Engine.POSIX_CPUTIMERS_98260 -> Engine.POSIX_CPUTIMERS_98260.displayName
        Engine.WACOM_HID_99491 -> Engine.WACOM_HID_99491.displayName
        else -> v.assetName
    }

    fun setEngine(engine: Engine?) {
        _enginePref.value = engine
        logI("engine: preference → ${engine?.name ?: "默认"}")
        app.getSharedPreferences(PREFS_SETTINGS, android.content.Context.MODE_PRIVATE)
            .edit()
            .apply {
                if (engine == null) remove(KEY_ENGINE) else putString(KEY_ENGINE, engine.name)
            }
            .apply()
    }

    /** 服务端下发的载荷状态；拉取失败时为空 map（此时一切按内置默认工作）。 */
    val payloadStatus: StateFlow<PayloadStatus.Snapshot> = PayloadStatus.snapshot

    fun payloadEntry(v: FirmwareVersion): PayloadStatus.Entry? = payloadStatus.value.entries[v.name]

    /** 「已实测」判定：只认 APK 内置的 [FirmwareVersion.tested]。 */
    fun isTested(v: FirmwareVersion): Boolean = v.tested

    /**
     * 载荷的实测状态（三态）。
     *
     * 实测状态只来自本地代码（FirmwareVersion.tested）：
     *   * 内置条目   → TESTED / UNTESTED
     *   * 非官方构建 → UNKNOWN（fork 自己改的载荷，官方代码里的 tested 不适用）
     */
    enum class PayloadTestState { TESTED, UNTESTED, UNKNOWN }

    /**
     * 本 APK 是否官方构建（结果进程内缓存）。
     *
     * 固件列表每行渲染都会问一次实测状态，而 [BuildOrigin.isOfficial] 每次都要
     * 通过 PackageManager 读一遍签名证书 —— 没必要重复算，签名也不会变。
     */
    private val officialBuild: Boolean by lazy { BuildOrigin.isOfficial(app) }

    fun testStateOf(v: FirmwareVersion): PayloadTestState {
        return if (officialBuild) {
            if (v.tested) PayloadTestState.TESTED else PayloadTestState.UNTESTED
        } else {
            PayloadTestState.UNKNOWN
        }
    }

    /** 该设备构建是否有自己的 per-target 98260 载荷（targets/<buildTag>/libtimer）。 */
    fun hasPerTargetLibtimer(buildTag: String = effectiveBuildTag): Boolean {
        if (buildTag.isBlank() || buildTag == "unknown") return false
        return runCatching {
            app.assets.open("samtimer/targets/$buildTag/libtimer").close()
            true
        }.getOrDefault(false)
    }

    /** 该设备构建是否内置了某个 per-target ksud（如 `ksud-331-kdp`）。 */
    fun hasTargetKsud(base: String): Boolean {
        // 先看 per-target 覆盖（vermagic 专属），再看共享资产（同 KMI 共用一份）
        val tag = effectiveBuildTag
        val candidates = buildList {
            if (tag.isNotEmpty()) add("samtimer/targets/$tag/$base")
            add("samtimer/$base")
        }
        return candidates.any { path ->
            runCatching {
                app.assets.open(path).close()
                true
            }.getOrDefault(false)
        }
    }

    /**
     * 该条目可用、且与本机匹配的 KSU 版本；服务端清单在前，内置默认兜底。
     *
     * 兜底项拿不到版本号时（6.6/5.15/6.12 那几份没核对过版本常量）保持空白，
     * 这样它不会冒充 3.2.5/3.3.0 混进版本选择行。
     */
    fun ksuOptions(v: FirmwareVersion): List<PayloadStatus.KsuOption> {
        val online = payloadEntry(v)?.ksu.orEmpty().filter { it.appliesTo(deviceBuildTag) }
        val fallback =
            PayloadStatus.KsuOption(
                asset = v.ksud,
                label = defaultKsuLabel(v.ksud),
                state = "stable",
                version = defaultKsuVersion(v.ksud),
            )
        val base = (online + fallback).distinctBy { it.version.ifBlank { it.asset } }
        // SamTimer 引擎额外内置 3.2.5 / 3.3.0 / 3.3.1 KDP；服务端清单里没有也能选。
        // 3.3.1 只在目标构建（或共享资产）里真的内置了对应 ksud 时出现。
        if (v.engine == Engine.POSIX_CPUTIMERS_98260) {
            val extras = buildList {
                add(
                    PayloadStatus.KsuOption(
                        asset = "ksud-32601",
                        label = "3.3.0",
                        state = "experimental",
                        version = "3.3.0",
                    ),
                )
                add(
                    PayloadStatus.KsuOption(
                        asset = "ksud-32525",
                        label = "3.2.5",
                        state = "stable",
                        version = "3.2.5",
                    ),
                )
                if (hasTargetKsud("ksud-331-kdp")) {
                    add(
                        PayloadStatus.KsuOption(
                            asset = "ksud-331-kdp",
                            label = "3.3.1 KDP",
                            state = "experimental",
                            version = "3.3.1",
                        ),
                    )
                }
            }
            return (base + extras)
                .distinctBy { it.version.ifBlank { it.asset }}
                .sortedBy { it.version }
        }
        return base
    }

    /** 该条目能选的版本号（给顶部选择行用）。 */
    fun ksuVersionsFor(v: FirmwareVersion): List<String> =
        ksuOptions(v).map { it.version }.filter { it.isNotEmpty() }.distinct()

    /**
     * 实际生效的版本号：偏好可用就用它，否则退回条目默认。
     *
     * [pref] 由调用方传入**它自己订阅到的那份状态**（Compose 里就是 `collectAsState` 的结果）。
     * 直接读 `_ksuVersion.value` 在 Compose 里是**不会触发重组**的 ——
     * 真机症状就是"点了 3.3.0 没反应，随便再点一下别的才突然变过去"。
     */
    fun ksuVersionEffective(v: FirmwareVersion, pref: String? = _ksuVersion.value): String {
        if (pref != null && ksuOptions(v).any { it.version == pref }) return pref
        return ksuOptions(v).firstOrNull()?.version.orEmpty()
    }

    /** 偏好存在但当前固件不支持：顶部给一行提示，避免"选了却没生效"。 */
    fun ksuPreferenceUnavailable(v: FirmwareVersion, pref: String? = _ksuVersion.value): Boolean {
        if (pref == null) return false
        return ksuOptions(v).none { it.version == pref }
    }

    /** 实际使用的 KSU 资产。 */
    fun ksuAssetFor(v: FirmwareVersion): String {
        val version = ksuVersionEffective(v)
        return ksuOptions(v).firstOrNull { it.version == version }?.asset ?: v.ksud
    }

    fun ksuLabelFor(v: FirmwareVersion): String {
        val version = ksuVersionEffective(v)
        val option = ksuOptions(v).firstOrNull { it.version == version }
        return option?.label?.takeIf { it.isNotBlank() } ?: defaultKsuLabel(ksuAssetFor(v))
    }

    fun setKsuVersion(version: String?) {
        _ksuVersion.value = version?.trim()?.takeIf { it.isNotEmpty() }
        // 一行日志：点击有没有生效，看这里最直接（界面不刷新时也能量出状态确实变了）
        logI("ksu: preference → ${_ksuVersion.value ?: "默认"}")
        app.getSharedPreferences(PREFS_SETTINGS, android.content.Context.MODE_PRIVATE)
            .edit()
            .apply {
                val v = _ksuVersion.value
                if (v == null) remove(KEY_KSU_VERSION) else putString(KEY_KSU_VERSION, v)
            }
            .apply()
    }

    /**
     * 内置资产名 → 展示名（服务端没给清单时的兜底文案）。
     *
     * 只写版本号、不重复 "KSU" 前缀：调用处文案本身是 `KSU: %1$s`，
     * 写成 "KSU 3.2.5" 会渲染成 "KSU: KSU 3.2.5"（真机 dump 里踩到过）。
     */
    private fun defaultKsuLabel(asset: String): String = when {
        asset.contains("331") -> "3.3.1"
        asset.endsWith("-32601") -> "3.3.0"
        isKsu325(asset) -> "3.2.5"
        else -> asset.removePrefix("ksud-")
    }

    /**
     * 内置资产名 → 版本号（决定它是否出现在版本选择行里）。
     *
     * 只对**核对过二进制版本常量**的资产给号：ksud-selected 与 ksud-czb2-32525 内嵌
     * `32525 + 3.2.5`，ksud-dzh3-32601 内嵌 `32601 + 3.3.0`。其余留空，不进选择行。
     */
    private fun defaultKsuVersion(asset: String): String = when {
        asset.contains("331") -> "3.3.1"
        asset.endsWith("-32601") -> "3.3.0"
        isKsu325(asset) -> "3.2.5"
        else -> ""
    }

    /**
     * 是否属于 KSU 3.2.5 那一档的驱动。
     *
     * 判断依据是**二进制里的版本常量**（`build.rs` 会把 versionCode/versionName 编进去），
     * 不是文件名：
     *   ksud-selected        → 32525 + 3.2.5
     *   ksud-czb2-32525      → 32525 + 3.2.5
     *   ksud-android13-5.15  → 32525 + 3.2.5
     *   ksud-android15-6.6   → 30001 + 3.2.5（版本号来自深度 1 的浅克隆，名称是对的）
     *   ksud-android16-6.12  → 32527（= 3.2.5 之后 2 个提交，未嵌版本名串）
     */
    private fun isKsu325(asset: String): Boolean = when {
        asset.endsWith("-32601") -> false
        asset == "ksud-selected" -> true
        asset.contains("czb2-32525") -> true
        asset.contains("android13-5.15") -> true
        asset.contains("android15-6.6") -> true
        asset.contains("android16-6.12") -> true
        else -> false
    }

    /** 主动刷新载荷状态（固件选择页下拉/进入时调用）。 */
    fun refreshPayloadStatus(force: Boolean = true) {
        viewModelScope.launch(Dispatchers.IO) { PayloadStatus.load(app, force) }
    }

    /** 「每次询问」模式下运行结束后的上传提示（true=应弹窗）。 */
    private val _uploadPrompt = MutableStateFlow(false)
    val uploadPrompt: StateFlow<Boolean> = _uploadPrompt

    /** 用户已经处理过本次提示（上传或跳过），关掉弹窗。 */
    fun dismissUploadPrompt() {
        _uploadPrompt.value = false
    }

    /**
     * 载荷暂存目录（本次运行一个新建子目录）。
     *
     * 为什么不直接用 `/data/local/tmp` 顶层：成功 root 过一次之后，落在顶层的那几个
     * 载荷文件会被 root 侧重写成 `root:root 0644`；而部分机型上 `/data/local/tmp`
     * 带 sticky 位、文件标签也变了，shell 既覆写不了也 unlink 不掉 —— 于是每次运行
     * 都卡在 `[2/5] 推送载荷` 并报
     *   `sh: can't create /data/local/tmp/cve-2026-43499: Permission denied`
     * 线上 809 个 run 里 50 个死在这里，且同一个 install 会连续失败、无法自愈
     * （2026-09-27 排查）。新建一个属主为 shell 的子目录即可完全绕开这些残留。
     *
     * 探测顺序：每 run 子目录 → 顶层目录 → 兜底顶层（让 writeFile 带现场诊断报错）。
     */
    /** 本次运行已推送的 (资产名, 设备路径, 期望字节数)，供两处校验复用。 */
    private var stagedFiles: List<Triple<String, String, Long>> = emptyList()

    /** `\x7fELF` 在 `od -An -tx1` 下的拼写，见 [ensureStaged]。 */
    private val ELF_MAGIC = "7f454c46"

    /** 设备上某个文件的实际大小；取不到返回 null。 */
    private fun remoteSizeOf(path: String): Long? =
        shellExecutor.shell("wc -c < '$path' 2>/dev/null").second.trim().toLongOrNull()

    /** 设备上某个文件的前 4 字节（`od` 的十六进制拼写）；取不到返回 null。 */
    private fun remoteMagicOf(path: String): String? =
        shellExecutor.shell("head -c 4 '$path' 2>/dev/null | od -An -tx1 2>/dev/null | tr -d ' \\n'")
            .second.trim().lowercase().takeIf { it.length == 8 }

    /**
     * 确认设备上的载荷 / root helper / ksud 既**大小正确**、又**确实是 ELF**，不对就自动重推一次。
     *
     * 之前只比大小，而线上有一类失败直到 LD_PRELOAD 才暴露：
     *     CANNOT LINK EXECUTABLE "/system/bin/sh":
     *     ".../cve-2026-43499-xxx" has bad ELF magic: 00000000
     * —— 设备上那份**字节数是对的，内容却是全零**（2026-10 线上 S9260ZHU6EZIF 124 次运行全部撞上此招）。
     * 只查 `wc -c` 会把它当成推送成功，所以这里连文件头一起验；仍不对就同时报出大小与文件头两项证据。
     */
    private fun ensureStaged(files: List<Triple<String, String, Long>>) {
        repeat(2) { attempt ->
            val bad = files.filter { (_, path, want) ->
                remoteSizeOf(path) != want || remoteMagicOf(path) != ELF_MAGIC
            }
            if (bad.isEmpty()) return
            if (attempt == 0) {
                appendLog(
                    "⚠ 载荷在设备上校验不通过（大小或文件头），自动重推一次：" +
                        bad.joinToString(",") { it.second.substringAfterLast('/') }
                )
                bad.forEach { (name, path, _) -> copyToTmp(name, path, "755") }
            } else {
                val detail = bad.joinToString("; ") { (_, path, want) ->
                    "${path.substringAfterLast('/')}=size ${remoteSizeOf(path) ?: -1}/$want" +
                        " magic ${remoteMagicOf(path) ?: "?"}"
                }
                appendLog("✗ 载荷推送校验失败：$detail")
                throw IllegalStateException("payload staging verification failed: $detail")
            }
        }
    }

    private var stagingBaseCache: String? = null

    private fun stagingBase(): String = stagingBaseCache ?: run {
        val scoped = "/data/local/tmp/rootmys24-" + System.currentTimeMillis().toString(36)
        val resolved = if (writableDir("mkdir -p '$scoped'", scoped)) {
            scoped
        } else {
            "/data/local/tmp"
        }
        stagingBaseCache = resolved
        resolved
    }

    /** 在 dir 里做一次「建-写-删」往返，全部成功才算可写。 */
    private fun writableDir(prepare: String, dir: String): Boolean = try {
        val probe = "$dir/.rms24-write-probe"
        val (code, out) = shellExecutor.shell(
            "$prepare 2>&1; rm -f '$probe' 2>/dev/null; " +
                "echo x > '$probe' && rm -f '$probe' && echo RMS24_WRITABLE"
        )
        code == 0 && out.contains("RMS24_WRITABLE")
    } catch (_: Throwable) {
        false
    }

    private val tmpPayload: String get() = "${stagingBase()}/$payloadName"
    private val tmpRootHelper: String get() = "${stagingBase()}/$rootHelperName"
    private val tmpKsud: String get() = "${stagingBase()}/$ksudName"

    fun start() = startInternal(force = false)

    /**
     * 启动 Root 流程。
     *
     * @param force true 表示用户已在「载荷与固件不匹配」提示里选择继续。
     */
    private fun startInternal(force: Boolean) {
        if (_state.value.busy) return
        // 载荷按内核构建定标：构建不符时先提醒，避免拿另一个构建的载荷空跑几十轮
        if (!force && !firmwareVersion.coversBuild(deviceBuildTag, System.getProperty("os.version").orEmpty(), deviceKernelBuildDate, android.os.Build.MODEL)) {
            _buildMismatch.value =
                app.getString(
                    R.string.rootflow_build_mismatch_body,
                    firmwareVersion.coveredLabel,
                    deviceBuildTag,
                )
            return
        }
        // 新一轮运行：重置增量缓冲（日志历史保留，可手动清空）
        captured.clear()
        pendingPartial = ""
        currentStage = 0
        // 记下本轮在日志缓冲里的起点：日志是会话累计的，上报时必须只带本轮，
        // 否则一条日志里混着好几轮，判成败只能靠猜（曾出现「日志里明明成功了却记成失败」）
        runStartIndex = _state.value.logLines.size
        // 每轮开头写一行运行编号，供服务端精确去重（见 currentRunId 注释）
        currentRunId = newRunId()
        // 日志编号在**开跑时**就生成并对外暴露：用户跑一半就能复制编号反馈，
        // 不用等这轮结束（结束时用同一个编号落盘）
        _lastLogCode.value = RunLogStore.codeOf(currentRunId)
        appendLog("◆ 日志编号: " + (_lastLogCode.value ?: "?"))
        appendLog("◆ 内核构建日期: " + (deviceKernelBuildDate ?: "未知"))
        appendLog("RUN-ID: $currentRunId")
        // 记下本轮用的载荷与 KSU 驱动版本：服务端据此把成功率按 KSU 版本拆开统计
        appendLog(
            "引擎: ${engineEffective(firmwareVersion).displayName} · 载荷: ${payloadLabelFor(firmwareVersion)} · KSU: " +
                if (bakasuKernelEnabled) "BakaSU 35171 (三星适配) (ksud-bakasu-dzh3)"
                else "${ksuLabelFor(firmwareVersion)} (${ksuAssetFor(firmwareVersion)})"
        )
        _state.value = _state.value.copy(busy = true, rooted = false, currentStage = 0)
        viewModelScope.launch {
            acquireRunWakeLock()
            try {
                runRootFlow()
            } catch (t: Throwable) {
                appendLog("✗ " + app.getString(R.string.log_failed, friendlyError(t)))
            } finally {
                releaseRunWakeLock()
                // 唤醒屏幕（如果运行期间自动熄屏了）。shell 通道可能中途断开，
                // 这里必须兜底：finally 里的异常会覆盖上面的 catch，导致 app 崩溃。
                if (autoScreenOff) {
                    runCatching {
                        kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) {
                            shellExecutor.shell("input keyevent 26")
                        }
                    }
                    appendLog("◆ " + app.getString(R.string.log_woken))
                }
                _state.value = _state.value.copy(busy = false)

                // 跑完立刻复检 Shizuku：运行期间的熄屏（压内核竞态的必要手段）会让
                // adb 拉起的 Shizuku 作为后台进程被 Doze 回收，GhostLock 跑完的脆弱态
                // 也可能顺手带走它。以前要等用户下次运行时才发现，现在当场告知，
                // 并弹出已有的「一键改用无线调试直连」对话框。
                if (authMethod == AuthMethod.SHIZUKU) {
                    runCatching {
                        kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) {
                            if (!ShizukuController.isRunning()) {
                                appendLog(
                                    "⚠ Shizuku 已被系统回收（运行期熄屏 / 跑完的脆弱态所致，属预期现象）。" +
                                        "下次运行前请重新启动 Shizuku，或在首页授权卡改用「无线调试直连」" +
                                        "——那条通道不依赖 Shizuku，熄屏也不会掉。"
                                )
                                _shizukuLost.value = true
                            }
                        }
                    }
                }
                // 一次运行结束后的日志处理：始终提供则直接上报；每次询问则弹一次提示；
                // 不提供什么都不做。上传失败不影响运行结果，也不会打断 UI。
                when (OnboardingPrefs.logSharing(app)) {
                    LogSharing.ALWAYS -> appendLog("◆ " + uploadLog(SOURCE_AUTO))
                    LogSharing.MANUAL -> {
                        if (LogUploader.isConfigured(app)) _uploadPrompt.value = true
                    }
                    LogSharing.NEVER -> Unit
                }
                // 本机存档：每轮都落盘，并给日志分配短编号（反馈时用户只需贴编号）。
                runCatching {
                    val outcome =
                        when {
                            _state.value.rooted -> "success"
                            currentStage < 3 -> "not-started@stage$currentStage"
                            else -> "failed@stage$currentStage"
                        }
                    val code = RunLogStore.codeOf(currentRunId)
                    appendLog("◆ 本地日志编号: $code（运行日志页可复制，反馈时填这个编号）")
                    RunLogStore.save(app, currentRunId, buildLogText(onlyCurrentRun = true), outcome)
                    _lastLogCode.value = code
                }
            }
        }
    }

    /** 最近一轮运行的本地日志编号（反馈时给用户复制）。 */
    private val _lastLogCode = MutableStateFlow<String?>(null)
    val lastLogCode: StateFlow<String?> = _lastLogCode.asStateFlow()

    /** 设置页的"运行期间自动熄屏"开关（Shizuku 运行，读 prefs 实时生效） */
    fun setAutoScreenOff(enabled: Boolean) {
        app.getSharedPreferences(PREFS_SETTINGS, android.content.Context.MODE_PRIVATE)
            .edit().putBoolean("auto_screen_off", enabled).apply()
    }

    val autoScreenOff: Boolean
        get() = app.getSharedPreferences(PREFS_SETTINGS, android.content.Context.MODE_PRIVATE)
            .getBoolean("auto_screen_off", true)

    /**
     * 运行期持有的 partial wakelock。
     *
     * 为什么需要：运行期间会自动熄屏（压内核竞态），而一次失败运行可能带着熄屏状态跑满
     * 最多 15 分钟（30 次尝试 × 45~120 秒超时）。这段时间里系统很容易进 Doze，把
     * **adb 拉起的 Shizuku 这类后台进程**收走 —— 用户反馈的"跑一次 Shizuku 就没了"就是这个。
     * 拿一个 partial wakelock 可以既保持显示关闭（竞态友好的那一半），又不让系统进 Doze。
     */
    private var runWakeLock: android.os.PowerManager.WakeLock? = null

    private fun acquireRunWakeLock() {
        runCatching {
            val pm = app.getSystemService(android.content.Context.POWER_SERVICE)
                as android.os.PowerManager
            runWakeLock = pm.newWakeLock(
                android.os.PowerManager.PARTIAL_WAKE_LOCK, "RootMyS24:run"
            ).apply {
                setReferenceCounted(false)
                acquire(20 * 60_000L) // 上限 20 分钟，与 app 侧 15 分钟运行超时对齐
            }
        }
    }

    private fun releaseRunWakeLock() {
        runCatching { runWakeLock?.let { if (it.isHeld) it.release() } }
        runWakeLock = null
    }

    /** 设置页的"DirtyFrag 引擎（alpha）"开关；读 prefs 实时生效。 */
    fun setDfEngineEnabled(enabled: Boolean) {
        app.getSharedPreferences(PREFS_SETTINGS, android.content.Context.MODE_PRIVATE)
            .edit().putBoolean(KEY_DF_ENGINE_ENABLED, enabled).apply()
        _dfEngineEnabled.value = enabled
    }

    val dfEngineEnabled: Boolean
        get() = app.getSharedPreferences(PREFS_SETTINGS, android.content.Context.MODE_PRIVATE)
            .getBoolean(KEY_DF_ENGINE_ENABLED, false)

    /** 设置页的「BakaSU 内核（实验）」开关；读 prefs 实时生效。 */
    fun setBakasuKernelEnabled(enabled: Boolean) {
        app.getSharedPreferences(PREFS_SETTINGS, android.content.Context.MODE_PRIVATE)
            .edit().putBoolean(KEY_BAKASU_KERNEL, enabled).apply()
        _bakasuKernelEnabled.value = enabled
    }

    val bakasuKernelEnabled: Boolean
        get() = app.getSharedPreferences(PREFS_SETTINGS, android.content.Context.MODE_PRIVATE)
            .getBoolean(KEY_BAKASU_KERNEL, false)

    /** 设置页开关：late-load 后关闭 su 兼容模式（隐藏 /system/bin/su）。读 prefs 实时生效。 */
    val hideSuCompat: Boolean
        get() = app.getSharedPreferences(PREFS_SETTINGS, android.content.Context.MODE_PRIVATE)
            .getBoolean(KEY_HIDE_SU_COMPAT, false)

    fun setHideSuCompat(hide: Boolean) {
        app.getSharedPreferences(PREFS_SETTINGS, android.content.Context.MODE_PRIVATE)
            .edit().putBoolean(KEY_HIDE_SU_COMPAT, hide).apply()
        logI("hide-su-compat: preference → $hide")
    }

    /** 设置页开关：late-load 前给已安装的 KernelSU 模块写 disable 标记。读 prefs 实时生效。 */
    val disableKsuModules: Boolean
        get() = app.getSharedPreferences(PREFS_SETTINGS, android.content.Context.MODE_PRIVATE)
            .getBoolean(KEY_DISABLE_KSU_MODULES, false)

    fun setDisableKsuModules(enabled: Boolean) {
        app.getSharedPreferences(PREFS_SETTINGS, android.content.Context.MODE_PRIVATE)
            .edit().putBoolean(KEY_DISABLE_KSU_MODULES, enabled).apply()
    }

    /** 调试选项：自动保存日志到磁盘（崩溃/重启后自动恢复）。默认开启。 */
    fun setAutoSaveLog(enabled: Boolean) {
        app.getSharedPreferences(PREFS_SETTINGS, android.content.Context.MODE_PRIVATE)
            .edit().putBoolean(KEY_AUTO_SAVE_LOG, enabled).apply()
    }

    val autoSaveLog: Boolean
        get() = app.getSharedPreferences(PREFS_SETTINGS, android.content.Context.MODE_PRIVATE)
            .getBoolean(KEY_AUTO_SAVE_LOG, true)

    /** 调试选项：上传完整 raw 日志（不截断 late-load 等中间输出）。默认关闭。 */
    fun setRawLog(enabled: Boolean) {
        app.getSharedPreferences(PREFS_SETTINGS, android.content.Context.MODE_PRIVATE)
            .edit().putBoolean(KEY_RAW_LOG, enabled).apply()
    }

    val rawLog: Boolean
        get() = app.getSharedPreferences(PREFS_SETTINGS, android.content.Context.MODE_PRIVATE)
            .getBoolean(KEY_RAW_LOG, false)

    fun clearLog() {
        captured.clear()
        pendingPartial = ""
        currentStage = 0
        _state.value = _state.value.copy(logLines = emptyList(), currentStage = 0)
        runCatching { persistFile.delete() }
    }

    /** 供 UI 追加提示行（如导出结果），不改变阶段 */
    fun notify(msg: String) {
        appendLog(msg)
    }

    /**
     * 自动申请 shell 权限（按当前授权方式）：
     * - Shizuku：已授权返回 true；Shizuku 在运行则弹系统授权框；未运行返回 false
     * - 无线调试：已连接返回 true；未连接返回 false（需先走 connectAdbWireless）
     * 幂等，可安全地在页面加载时调用。
     */
    suspend fun ensureShizukuPermission(): Boolean = when (authMethod) {
        AuthMethod.SHIZUKU -> {
            if (ShizukuController.isGranted()) true
            else if (ShizukuController.pingUntilRunning(timeoutMillis = 2_000)) ShizukuController.requestPermission()
            else false
        }
        AuthMethod.ADB_WIRELESS -> AdbWirelessController.isConnected()
    }

    /**
     * 无线调试直连：连接「开发者选项 → 无线调试」显示的 IP:端口（连接端口 39xxx）。
     * 首次连接设备会弹 RSA 指纹确认框，用户点「允许」后完成认证。
     * @return null=成功；非 null=失败原因（含需用户点允许等提示）
     */
    suspend fun connectAdbWireless(host: String, portText: String): String? {
        val port = portText.trim().toIntOrNull()
            ?: return app.getString(R.string.adb_wireless_bad_port)
        val hostTrimmed = host.trim()
        if (hostTrimmed.isEmpty()) return app.getString(R.string.adb_wireless_bad_host)
        val (ok, message) = withContext(Dispatchers.IO) {
            AdbWirelessController.connect(hostTrimmed, port)
        }
        if (!ok) {
            // 常见失败：连接拒绝（端口不对）、认证超时（忘了点允许）
            return message
        }
        appendLog("✔ " + app.getString(R.string.adb_wireless_connected, hostTrimmed, port))
        return null
    }

    /** 断开无线调试连接。 */
    fun disconnectAdbWireless() {
        AdbWirelessController.disconnect()
    }

    /**
     * 无线调试配对（adb pair）：输入系统「使用配对码配对设备」显示的
     * IP:配对端口（37xxx）+ 6 位配对码，预授权本机 RSA 公钥。
     * 配对成功后 connect 39xxx 连接端口免 RSA 指纹弹窗。
     * @return null=成功；非 null=失败原因
     */
    suspend fun pairAdbWireless(host: String, pairPortText: String, pairCode: String): String? {
        val port = pairPortText.trim().toIntOrNull()
            ?: return app.getString(R.string.adb_wireless_bad_port)
        val hostTrimmed = host.trim()
        if (hostTrimmed.isEmpty()) return app.getString(R.string.adb_wireless_bad_host)
        val code = pairCode.trim()
        if (code.isEmpty()) return app.getString(R.string.adb_wireless_bad_pair_code)
        return withContext(Dispatchers.IO) {
            AdbWirelessController.pair(hostTrimmed, port, code)
        }?.also { err ->
            if (err.contains("pairing code", ignoreCase = true)) {
                appendLog("✘ " + app.getString(R.string.log_adb_pair_code_wrong))
            } else {
                appendLog("✘ " + app.getString(R.string.log_adb_pair_failed, err))
            }
        }
    }

    /**
     * 通知配对：通过 mDNS 自动发现本机无线调试配对端口，
     * 弹出通知让用户输入 6 位配对码（RemoteInput），
     * 配对成功后自动连接。无需手动输入 IP/端口。
     * 由 AuthCard 的「通知配对」按钮调用。
     * @return null=已开始；非 null=失败原因（如通知权限未开启）
     */
    fun startAdbPairingNotification(context: android.content.Context): String? {
        if (AdbPairingFlow.isSearching()) return null
        if (AdbWirelessController.getAdbKey() == null) {
            return app.getString(R.string.log_adb_key_not_ready)
        }
        val err = AdbPairingFlow.startSearch(context)
        if (err == null) {
            appendLog("ℹ " + app.getString(R.string.log_adb_pair_notify_started))
        }
        return err
    }

    /**
     * 读取 KNOX 状态（经 Shizuku 读只读属性，不影响熔断判断）。
     * 注意：本流程不熔断 KNOX；warranty_bit=0 为完好。
     */
    suspend fun refreshKnox() {
        val bit = runCatching {
            shellExecutor.capture(
                arrayOf("/system/bin/sh", "-c", "getprop ro.boot.warranty_bit 2>&1")
            ).trim()
        }.getOrDefault("")
        val vbs = runCatching {
            shellExecutor.capture(
                arrayOf("/system/bin/sh", "-c", "getprop ro.boot.verifiedbootstate 2>&1")
            ).trim()
        }.getOrDefault("")
        val text = when {
            bit == "1" -> app.getString(R.string.log_knox_tripped)
            bit == "0" && vbs == "green" -> app.getString(R.string.log_knox_green)
            bit == "0" -> app.getString(R.string.log_knox_ok, vbs.ifBlank { "?" })
            vbs.isNotBlank() -> app.getString(R.string.log_knox_unknown, vbs)
            else -> app.getString(R.string.log_knox_needs)
        }
        _state.value = _state.value.copy(knoxState = text)
    }

    /**
     * 检测 KernelSU 状态（无需 root），分三件事：
     *   driverLive —— 内核里真有 KSU 驱动在跑（权威来源：`ksud debug info` 的 version/lkm）
     *   lateLoad   —— 该驱动是 late-load/越狱模式加载的（debug info 的 late_load 字段）
     *   suUsable   —— root 真的能用（su 能拿到 uid=0）
     * 另外单独标记 zombie：/proc/modules 里有 kernelsu 残留、但驱动实际不工作
     * （late-load 失败/insmod 被拒后会留下这种记录，旧实现会误报「已加载」）。
     *
     * 旧实现只看 /proc/modules 或 /sys/module/kernelsu，两个来源各有坑：
     *  - /proc/modules 会留僵尸条目 → 误报已加载；
     *  - /sys/module/kernelsu 在 Samsung KDP/late-load 场景常不可见（隐藏/命名空间），
     *    且 app 直接读会被 SELinux 拒 → 误报未加载。
     * 所以驱动判定优先用 `ksud debug info`（shell 权限即可执行，输出 version/lkm/late_load），
     * 只有 ksud 不可用时才回退到 /proc/modules + /sys/module 的旧判据。
     *
     * 必须经 Shizuku/无线调试（shell 权限）检测：app 进程直接读 /proc/modules 会被
     * SELinux / KSU 隐藏机制拒绝（Permission denied），而 shell 视角能看到 kernelsu。
     */
    suspend fun refreshKsuStatus() = withContext(Dispatchers.IO) {
        val channel = if (shellExecutor.isReady()) ProbeChannel.SHELL else ProbeChannel.IN_PROCESS
        val probe = runCatching {
            if (channel == ProbeChannel.SHELL) probeKsuViaShell() else probeKsuInProcess()
        }.getOrDefault(KsuProbe())

        // 口径（2026-10 调整）：late-load（越狱）模式下 shell 的 su 天然不可用
        // （加载时 allow_shell=false，且不把 su 安装进系统），root 由 KernelSU 管理器
        // 按 App 逐个授权。因此「驱动 live 且为 late-load」即视为 root 可用，
        // 不再要求 shell su —— 否则授予权限后仍会永远显示未就绪。
        val rootAvailable = probe.driverLive && (probe.suUsable || probe.lateLoad)

        _state.value = _state.value.copy(
            ksuLoaded = probe.driverLive,
            ksuLateLoad = probe.lateLoad,
            ksuZombie = probe.zombie,
            rooted = rootAvailable,
            ksuDetail = buildKsuDetail(probe, channel),
        )
    }

    /** 探测通道：真正能下结论的只有 shell（Shizuku / 无线调试）。 */
    private enum class ProbeChannel {
        SHELL,
        IN_PROCESS,
    }

    /** KSU 探测结果。[driverLive] 与 [zombie] 互斥：僵尸条目不算已加载。 */
    private data class KsuProbe(
        val driverLive: Boolean = false,
        val lateLoad: Boolean = false,
        val zombie: Boolean = false,
        val suUsable: Boolean = false,
        val ksudFound: Boolean = false,
        val ksudVersion: Int = 0,
        val procEntry: Boolean = false,
        val sysEntry: Boolean = false,
    )

    /** `ksud debug info` 解析结果。[known]=false 表示没拿到可用输出，不能下结论。 */
    private data class KsudInfo(
        val known: Boolean = false,
        val driverLive: Boolean = false,
        val lateLoad: Boolean = false,
        val version: Int = 0,
    )

    /** 经 shell（Shizuku/无线调试）探测；唯一能拿到准确结论的路径。 */
    private suspend fun probeKsuViaShell(): KsuProbe {
        val ksud = shellExecutor.shell(
            "for k in /data/local/tmp/ksud-s25u-kdp /data/local/tmp/ksud; do " +
                "if [ -x \"\$k\" ]; then \"\$k\" debug info 2>/dev/null; exit 0; fi; done; " +
                "echo __KSUD_MISSING__"
        ).second
        val info = parseKsudDebugInfo(ksud)

        val modEntry = shellExecutor.shell(
            "grep -q '^kernelsu ' /proc/modules 2>/dev/null"
        ).first == 0
        val sysEntry = shellExecutor.shell("[ -d /sys/module/kernelsu ]").first == 0
        // 有残留记录但驱动不工作 → 僵尸条目（只有 ksud 能下结论时才敢这么判）
        val zombie = info.known && !info.driverLive && (modEntry || sysEntry)

        val driverLive = if (info.known) info.driverLive else (sysEntry || modEntry)
        val suUsable = if (driverLive) {
            runCatching {
                shellExecutor.shell("su -c id 2>/dev/null").second.contains("uid=0")
            }.getOrDefault(false)
        } else {
            false
        }
        return KsuProbe(
            driverLive = driverLive,
            lateLoad = if (info.known) info.lateLoad else false,
            zombie = zombie,
            suUsable = suUsable,
            ksudFound = info.known,
            ksudVersion = info.version,
            procEntry = modEntry,
            sysEntry = sysEntry,
        )
    }

    /** 执行器不可用时的兜底：app 进程直接读（可能被 SELinux 拒，只能给粗结论）。 */
    private fun probeKsuInProcess(): KsuProbe = runCatching {
        fun run(cmd: String): Boolean =
            runCatching {
                ProcessBuilder("/system/bin/sh", "-c", cmd).start().waitFor() == 0
            }.getOrDefault(false)
        val procEntry = run("grep -q '^kernelsu ' /proc/modules 2>/dev/null")
        val sysEntry = run("[ -d /sys/module/kernelsu ]")
        KsuProbe(
            driverLive = procEntry || sysEntry,
            procEntry = procEntry,
            sysEntry = sysEntry,
        )
    }.getOrDefault(KsuProbe())

    /** 解析 `ksud debug info` 输出：version / lkm / late_load 三个字段。 */
    private fun parseKsudDebugInfo(out: String): KsudInfo {
        if (out.isBlank() || out.contains("__KSUD_MISSING__")) return KsudInfo()
        val version = Regex("""(?m)^version:\s*(\d+)""")
            .find(out)?.groupValues?.getOrNull(1)?.toIntOrNull()
            ?: return KsudInfo()
        val lkm = Regex("""(?m)^lkm:\s*(true|false)""")
            .find(out)?.groupValues?.getOrNull(1)?.toBooleanStrictOrNull() ?: false
        val lateLoad = Regex("""(?m)^late_load:\s*(true|false)""")
            .find(out)?.groupValues?.getOrNull(1)?.toBooleanStrictOrNull() ?: false
        return KsudInfo(
            known = true,
            driverLive = version > 0 && lkm,
            lateLoad = lateLoad,
            version = version,
        )
    }

    /** 生成「KSU 状态详情」文案（点击状态徽章弹出；全部走 string resource 以支持多语言）。 */
    private fun buildKsuDetail(probe: KsuProbe, channel: ProbeChannel): String {
        val sb = StringBuilder()
        val driverState =
            when {
                probe.zombie -> app.getString(R.string.ksu_detail_driver_stale)
                probe.driverLive && probe.lateLoad -> app.getString(R.string.ksu_detail_driver_lateload)
                probe.driverLive -> app.getString(R.string.ksu_detail_driver_normal)
                else -> app.getString(R.string.ksu_detail_driver_none)
            }
        sb.appendLine(app.getString(R.string.ksu_detail_driver, driverState))
        sb.appendLine(
            if (probe.ksudFound) {
                app.getString(R.string.ksu_detail_ksud_found, probe.ksudVersion)
            } else {
                app.getString(R.string.ksu_detail_ksud_missing)
            }
        )
        sb.appendLine(
            app.getString(
                if (probe.procEntry) R.string.ksu_detail_proc_has else R.string.ksu_detail_proc_none
            )
        )
        sb.appendLine(
            app.getString(
                if (probe.sysEntry) R.string.ksu_detail_sys_present else R.string.ksu_detail_sys_absent
            )
        )
        sb.appendLine(
            app.getString(
                if (probe.suUsable) R.string.ksu_detail_su_usable else R.string.ksu_detail_su_unusable
            )
        )
        sb.appendLine(
            app.getString(
                if (channel == ProbeChannel.SHELL) {
                    R.string.ksu_detail_channel_shell
                } else {
                    R.string.ksu_detail_channel_inprocess
                }
            )
        )
        if (probe.driverLive && probe.lateLoad) {
            sb.appendLine()
            sb.appendLine(app.getString(R.string.ksu_detail_lateload_note))
        }
        if (probe.zombie) {
            sb.appendLine()
            sb.appendLine(app.getString(R.string.ksu_detail_zombie_note))
        }
        return sb.toString().trimEnd()
    }

    /**
     * Shizuku 不在运行时尝试把本次运行救回来。
     *
     * 云端 809 条 run 里有 240 条（30%）死在 stage1「Shizuku 未就绪」，根本没进 exploit；
     * 而熄屏后 Shizuku 被系统回收是常态。两条恢复路径：
     *
     *  1. 老版本 Shizuku（11.x/12.x）自带 start.sh —— 顺着试着拉一下。
     *  2. **本 App 自带、且此刻已连接的无线调试通道** —— 直接改用它继续本次运行。
     *     两条通道都是 uid 2000 的 shell，流程早已被 `ShellExecutor` 抽象掉差异，
     *     所以这一步是纯切换、零副作用，能把本该失败的一次运行救回来。
     *
     * 注：Shizuku 13.x 已移除 start.sh，且实测用 `app_process` 直启会被系统 Killed
     * （它依赖自己的 native starter + 应用内配对流程），所以外部无法替用户拉起 Shizuku 服务 ——
     * 不要在这里做无用功，走第 2 条路。
     *
     * @return true 表示已恢复（调用方可继续跑）。
     */
    private suspend fun recoverMissingShizuku(): Boolean {
        // 1) 老版本 Shizuku 的启动脚本（新版没有，只是一次很便宜的尝试）
        try {
            val script = "/storage/emulated/0/Android/data/moe.shizuku.privileged.api/start.sh"
            if (AdbWirelessController.isConnected()) {
                AdbWirelessController.shell(
                    "if [ -f $script ]; then sh $script >/dev/null 2>&1 && echo RMS24_TRIED; fi"
                )
                if (ShizukuController.pingUntilRunning(3_000)) {
                    appendLog("✔ Shizuku 已由本 App 自动拉起")
                    return true
                }
            }
        } catch (_: Throwable) {
            // 锦上添花的步骤，失败不影响下面的主路径
        }

        // 2) 主路径：本 App 的无线调试通道已经连着，就改用它继续
        if (AdbWirelessController.isConnected()) {
            appendLog("ℹ Shizuku 未在运行，改用已连接的无线调试通道继续本次运行")
            switchToAdbWireless()
            return true
        }
        return false
    }

    /**
     * SamTimer 引擎：CVE-2026-98260（posix-cpu-timers UAF）→ pipe 读写原语 → 伪造 workqueue
     * → call_usermodehelper → uhexec → KSU 32601（3.3.0 KDP）late-load。
     *
     * 与 GhostLock(43499) 的区别：这条链路不写 cred、不走 KDP 凭据路径，内核态只做一次
     * 控制流劫持把 uhexec 拉起来；root 由内核模块提供，所以对内核的保护机制更宽容。
     * 载荷全部内置在 assets/samtimer/，成功后 exploit 进程要**保持 parked**（它拿着页），
     * 不能强杀。
     */
    private var samtimerBinder: IRootService? = null
    private var samtimerConn: android.content.ServiceConnection? = null
    private var samtimerArgs: Shizuku.UserServiceArgs? = null
    private val samtimerParked = java.util.concurrent.atomic.AtomicBoolean(false)

    /**
     * SamTimer 引擎（照搬原版 SamTimer 的架构）：
     * exploit 放在 **Shizuku UserService 常驻进程**里跑，而不是从 App 进程 exec。
     *
     * 为什么必须这样：libtimer 成功后保持 parked，拿着内核页；如果它挂在 App/Shizuku
     * 会话上，App 切后台/跳管理器时会被回收，页提前释放 → 过一会卡死/重启。
     * UserService 是独立常驻进程，App 切走不影响它（原版就是这么稳的）。
     */
    /** 当前开机会话标识（/proc/sys/kernel/random/boot_id）；读不到就返回空串（守卫自动失效）。 */
    private fun currentBootId(): String = runCatching {
        java.io.File("/proc/sys/kernel/random/boot_id").readText().trim()
    }.getOrDefault("")

    private suspend fun runSamTimer98260() = withContext(Dispatchers.IO) {
        appendLog("◆ 引擎: posix-cputimers 98260（CVE-2026-98260 / posix-cpu-timers UAF；实现参考 SamTimer v1.3，Shizuku UserService 常驻进程模式）")
        if (!Shizuku.pingBinder()) {
            throw IllegalStateException("Shizuku 未运行")
        }
        if (Shizuku.checkSelfPermission() != android.content.pm.PackageManager.PERMISSION_GRANTED) {
            throw IllegalStateException("未授予 Shizuku 权限")
        }

        // 98260 铁律：stale timer 节点只能靠重启清掉。之前没有强制，实测同一开机连跑多次后
        // 内核状态变脏，exploit 会在 plant 中途直接 panic（run.log 断在 plant1，连 parking 都没到）。
        val guardPrefs =
            app.getSharedPreferences("samtimer_guard", android.content.Context.MODE_PRIVATE)
        val bootId = currentBootId()
        val lastAttemptBoot = guardPrefs.getString("attempt_boot", null)
        val lastAttemptOk = guardPrefs.getBoolean("last_ok", false)
        if (bootId.isNotEmpty() && lastAttemptBoot == bootId && !lastAttemptOk) {
            throw IllegalStateException(
                "本开机已经跑过 98260 且没有成功：残留的 timer 节点只有重启才能清掉。" +
                    "同一开机反复尝试会让内核状态变脏、exploit 中途直接 panic —— 请先重启手机再跑。"
            )
        }
        guardPrefs.edit().putString("attempt_boot", bootId).putBoolean("last_ok", false).apply()

        val callback = object : IRootCallback.Stub() {
            override fun onLog(line: String) {
                if (line.contains("parking without reap") || line.contains("zombie held")) {
                    samtimerParked.set(true)
                }
                publishLog(line + "\n")
            }

            override fun onComplete(exitCode: Int, ksuLoaded: Boolean) {
                appendLog("◆ UserService 结束：exit=$exitCode ksu=$ksuLoaded")
            }
        }

        val args = Shizuku.UserServiceArgs(
            android.content.ComponentName(app, SamTimerUserService::class.java)
        ).daemon(false).processNameSuffix("samtimer").version(1).tag("samtimer")
        samtimerArgs = args
        samtimerParked.set(false)

        val conn = object : android.content.ServiceConnection {
            override fun onServiceConnected(name: android.content.ComponentName?, service: android.os.IBinder?) {
                samtimerBinder = IRootService.Stub.asInterface(service)
            }

            override fun onServiceDisconnected(name: android.content.ComponentName?) {
                samtimerBinder = null
            }
        }
        samtimerConn = conn
        Shizuku.bindUserService(args, conn)

        val t0 = SystemClock.elapsedRealtime()
        while (samtimerBinder == null && SystemClock.elapsedRealtime() - t0 < 15_000) delay(200)
        val svc = samtimerBinder ?: run {
            appendLog("✗ 连接 Shizuku UserService 失败（Shizuku 是否在运行？）")
            throw IllegalStateException("UserService 连接失败")
        }
        appendLog("✔ UserService 已连接（shell 就绪=${svc.isReady()}）")

        if (svc.isRooted()) {
            appendLog("✔ KSU 模块已是 live，跳过 exploit")
            _state.value = _state.value.copy(rooted = true)
            runCatching { refreshKsuStatus() }
            return@withContext
        }

        // KSU 版本选项卡决定用哪份 ksud 做 late-load：
        //   3.3.0（32601 多 KMI）→ ksud 会自己重启管理器（上次"自动打开 KSU"就是它）
        //   3.2.5（原版 fork）→ 行为最稳，43499 那条链用的也是 3.2.5 档
        val ksuVer = ksuVersionEffective(firmwareVersion)
        val payloadMode = firmwareVersion.samtimerMode
        when {
            payloadMode == "fake" ->
                appendLog("◆ 98260 fake 通道：伪造 full-capability cred 后由 worker 直接 late-load ksud（该内核会丢弃 UMH exec）")
            ksuVer == "3.3.1" ->
                appendLog("◆ late-load 驱动 3.3.1 KDP：stock 路径会跑 module stage（配官方 KernelSU v3.3.1 管理器）")
            ksuVer == "3.3.0" ->
                appendLog("◆ late-load 驱动 3.3.0：stock ksud 不支持 --ephemeral，会照常跑 module stage")
            else ->
                appendLog("◆ late-load 用 --ephemeral（同 43499）：不装 /data/adb、不跑 module stage、不重启管理器")
        }
        val ksudAsset = when (ksuVer) {
            "3.3.1" -> "samtimer/ksud-331-kdp"
            "3.3.0" -> "samtimer/ksud-32601"
            else -> "samtimer/ksud-32525"
        }
        appendLog("◆ late-load 驱动: $ksuVer ($ksudAsset)")
        svc.setTargetTag(effectiveBuildTag)
        svc.setPayloadMode(payloadMode)
        svc.setKsudAsset(ksudAsset)
        svc.setDisableModules(disableKsuModules)
        svc.setHideSuCompat(hideSuCompat)
        if (disableKsuModules) appendLog("◆ 已开启「禁用 KSU 模块」：late-load 前会由 root 上下文移走 /data/adb/modules")
        if (hideSuCompat) appendLog("◆ 已开启「隐藏 su 兼容模式」：late-load 后关闭 su_compat（/system/bin/su 消失）")

        appendLog("◆ 启动 exploit（$payloadMode，最多等 7 分钟）……")
        svc.runExploit(callback)

        var live = false
        val deadline = SystemClock.elapsedRealtime() + 7 * 60_000L
        while (SystemClock.elapsedRealtime() < deadline) {
            if (svc.isRooted()) { live = true; break }
            if (samtimerParked.get()) break
            delay(1000)
        }
        if (!live) live = svc.isRooted()

        if (live) {
            // 成功后**不解绑**：libtimer 还拿着页，解绑会让 Shizuku 杀掉整个 UserService。
            appendLog("✔ KernelSU 模块已加载（98260 驱动）；UserService 常驻保持，exploit 留在 parked")
            guardPrefs.edit().putBoolean("last_ok", true).apply()
            appendLog("◆ 先别清后台/别关 App：parked 进程还在 UserService 里拿着页")
            appendLog("◆ Zygisk / LSPosed 等模块：到日志页底部点「软重启（加载模块）」重跑 module stage + 重启 zygote（3.2.5 也支持，不真重启）")
            appendLog("◆ 若随后出现软重启（黑屏/锁屏闪一下后回到桌面）：属正常，内核 uptime 不重置、KSU 模块仍在，root 有效")
            _state.value = _state.value.copy(rooted = true)
            runCatching { refreshKsuStatus() }
        } else if (samtimerParked.get()) {
            appendLog("◆ parking without reap (zombie held) —— 预期状态，不是失败")
            appendLog("◆ 按原版流程：把本 App 从最近任务划掉，重新打开再跑一次")
            releaseSamTimerService()
            throw IllegalStateException("posix-cputimers 98260 已 parked：请划掉后台重开再跑一次")
        } else {
            appendLog("✗ 7 分钟内 KSU 模块未出现（exploit 留在 parked），建议重启后重试")
            throw IllegalStateException("posix-cputimers 98260 等待超时")
        }
    }

    /**
     * CVE-2026-99491（Wacom HID `touch_input` UAF）引擎：走独立的
     * [WacomHid99491UserService]（Shizuku UserService 常驻进程），
     * 载荷自带 KSU 3.3.2 late-load 与 SELinux hide，不复用 98260 的 umh_action/uhexec。
     */
    private suspend fun runWacomHid99491() = withContext(Dispatchers.IO) {
        appendLog("◆ 引擎: Wacom HID 99491（CVE-2026-99491 / Wacom HID touch_input UAF，kallsyms 运行时解析，Shizuku UserService 常驻进程模式）")
        appendLog("◆ 注意：该引擎未实测，触发 UAF 可能导致内核 panic / 重启；载荷成功后保持 parked，重启是唯一清理方式")
        if (!Shizuku.pingBinder()) {
            throw IllegalStateException("Shizuku 未运行")
        }
        if (Shizuku.checkSelfPermission() != android.content.pm.PackageManager.PERMISSION_GRANTED) {
            throw IllegalStateException("未授予 Shizuku 权限")
        }
        val callback = object : IRootCallback.Stub() {
            override fun onLog(line: String) {
                publishLog(line + "\n")
            }
            override fun onComplete(exitCode: Int, ksuLoaded: Boolean) {
                appendLog("◆ UserService 结束：exit=$exitCode ksu=$ksuLoaded")
            }
        }
        val args = Shizuku.UserServiceArgs(
            android.content.ComponentName(app, WacomHid99491UserService::class.java)
        ).daemon(false).processNameSuffix("rms24-99491").version(1).tag("rms24-99491")
        val conn = object : android.content.ServiceConnection {
            override fun onServiceConnected(name: android.content.ComponentName?, service: android.os.IBinder?) {
                samtimerBinder = IRootService.Stub.asInterface(service)
            }
            override fun onServiceDisconnected(name: android.content.ComponentName?) {
                samtimerBinder = null
            }
        }
        samtimerArgs = args
        samtimerConn = conn
        Shizuku.bindUserService(args, conn)
        val t0 = SystemClock.elapsedRealtime()
        while (samtimerBinder == null && SystemClock.elapsedRealtime() - t0 < 15_000) delay(200)
        val svc = samtimerBinder ?: run {
            appendLog("✗ 连接 Shizuku UserService 失败")
            throw IllegalStateException("99491 UserService 连接失败")
        }
        appendLog("✔ UserService 已连接（shell 就绪=${svc.isReady()}）")
        if (svc.isRooted()) {
            appendLog("✔ KSU 模块已是 live，跳过 exploit")
            _state.value = _state.value.copy(rooted = true)
            runCatching { refreshKsuStatus() }
            return@withContext
        }
        appendLog("◆ 启动 exploit（CVE-2026-99491，最多 10 次尝试 / 10 分钟）……")
        svc.runExploit(callback)
        var live = false
        val deadline = SystemClock.elapsedRealtime() + 11 * 60_000L
        while (SystemClock.elapsedRealtime() < deadline) {
            if (svc.isRooted()) { live = true; break }
            delay(1000)
        }
        if (!live) live = svc.isRooted()
        if (live) {
            appendLog("✔ KernelSU 模块已加载（99491 驱动）；UserService 常驻保持，exploit 留在 parked")
            _state.value = _state.value.copy(rooted = true)
            runCatching { refreshKsuStatus() }
        } else {
            appendLog("✗ 10 分钟内 KSU 模块未出现，建议重启后重试")
            throw IllegalStateException("Wacom HID 99491 等待超时")
        }
    }

    /**
     * 软重启（加载模块）：调用 UserService 里的补丁版 `ksud soft-reboot`。
     *
     * 只在 KSU 已加载时可用；会重跑 module stage + 重启 zygote，正常不真重启。
     * 98260 的 parked 进程会被框架重启杀掉，有概率硬重启（调用方要先确认）。
     *
     * App 被框架重启/被系统回收后 `samtimerBinder` 是空的，但 KSU 驱动还在——
     * 这时现场重新绑一个 UserService 即可（soft-reboot 只需要 shell 权限执行 ksud）。
     */
    suspend fun softRebootForModules(): Boolean = withContext(Dispatchers.IO) {
        val svc = ensureSamTimerService()
        if (svc == null) {
            appendLog("✗ 软重启失败：Shizuku 未运行或 UserService 连不上")
            return@withContext false
        }
        appendLog("◆ 请求软重启（加载模块）……")
        runCatching {
            svc.softReboot()
            true
        }.getOrElse {
            appendLog("✗ 软重启请求失败：${it.message}")
            false
        }
    }

    /** 确保 UserService 已连接（已连接直接复用；否则现场绑定，最多等 10s）。 */
    private suspend fun ensureSamTimerService(): IRootService? {
        samtimerBinder?.let { return it }
        return runCatching {
            if (!Shizuku.pingBinder()) {
                appendLog("✗ Shizuku 未运行（软重启需要它来提供 shell 权限）")
                return@runCatching null
            }
            val args = Shizuku.UserServiceArgs(
                android.content.ComponentName(app, SamTimerUserService::class.java)
            ).daemon(false).processNameSuffix("samtimer").version(1).tag("samtimer")
            samtimerArgs = args
            val conn = object : android.content.ServiceConnection {
                override fun onServiceConnected(name: android.content.ComponentName?, service: android.os.IBinder?) {
                    samtimerBinder = IRootService.Stub.asInterface(service)
                }

                override fun onServiceDisconnected(name: android.content.ComponentName?) {
                    samtimerBinder = null
                }
            }
            samtimerConn = conn
            Shizuku.bindUserService(args, conn)
            val t0 = SystemClock.elapsedRealtime()
            while (samtimerBinder == null && SystemClock.elapsedRealtime() - t0 < 10_000) delay(200)
            samtimerBinder
        }.getOrElse {
            appendLog("✗ 连接 UserService 失败：${it.message}")
            null
        }
    }

    /** 解绑并销毁 UserService（parked 重来 / 用户主动清理时用）。 */
    private fun releaseSamTimerService() {
        val args = samtimerArgs ?: return
        val conn = samtimerConn ?: return
        runCatching { Shizuku.unbindUserService(args, conn, true) }
        samtimerBinder = null
        samtimerConn = null
    }

    /** 内核模块是否已加载（shell 通道即可读 /proc/modules）。 */
    private fun ksuModuleLive(): Boolean =
        try {
            shellExecutor.shell("grep kernelsu /proc/modules 2>/dev/null").first == 0
        } catch (_: Throwable) {
            false
        }

    private suspend fun runRootFlow() = withContext(Dispatchers.IO) {
        appendLog("◆ " + app.getString(R.string.log_starting))
        appendLog("◆ " + app.getString(R.string.log_payload, payloadName))

        // 1. 授权检查（按当前授权方式：Shizuku 或无线调试）
        appendLog(app.getString(R.string.log_check_shizuku))
        when (authMethod) {
            AuthMethod.SHIZUKU -> {
                if (!ShizukuController.pingUntilRunning()) {
                    // 熄屏后 Shizuku 常被系统回收。云端 809 条 run 里 240 条（30%）死在
                    // stage1 这一步、根本没进 exploit。先尝试自动恢复（详见 recoverMissingShizuku）。
                    appendLog("ℹ Shizuku 未在运行，尝试自动恢复…")
                    if (recoverMissingShizuku()) {
                        // 已恢复：要么 Shizuku 起来了，要么改用无线调试通道继续
                    } else {
                        // 两条路都不通，才给出引导（对话框里可一键切到无线调试）
                        appendLog("ℹ " + app.getString(R.string.log_shizuku_lost_hint))
                        _shizukuLost.value = true
                        throw IllegalStateException(app.getString(R.string.log_shizuku_not_running))
                    }
                }
                if (authMethod == AuthMethod.SHIZUKU) {
                    if (!ShizukuController.requestPermission()) {
                        throw IllegalStateException(app.getString(R.string.log_shizuku_denied))
                    }
                    appendLog("✔ " + app.getString(R.string.log_shizuku_ready))
                } else {
                    appendLog("✔ " + app.getString(R.string.log_adb_ready))
                }
            }
            AuthMethod.ADB_WIRELESS -> {
                if (!AdbWirelessController.isConnected()) {
                    throw IllegalStateException(app.getString(R.string.log_adb_not_connected))
                }
                appendLog("✔ " + app.getString(R.string.log_adb_ready))
            }
        }

        // 1.5 机型报告：完整设备/固件/内核信息，写入日志头部（便于崩溃后从日志识别设备）
        collectDeviceInfo()
        if (bakasuKernelEnabled) {
            appendLog("◆ BakaSU 模式：模块仅对 DZH3（6.1.145）实测通过；其他构建内核差异可能导致加载失败或重启")
        }

        // 1.53 EZK1 变体守卫：EZK1 已按 S928U1UES6EZK1 定标，但只对已放 target 的构建串生效；
        // 未放 target 的 EZK1 变体会回退到 e3q 公共载荷（旧地址 → 4 秒重启），直接拦下。
        if (engineEffective(firmwareVersion) == Engine.POSIX_CPUTIMERS_98260 &&
            deviceBuildTag.takeLast(4).uppercase() == "EZK1" &&
            !hasPerTargetLibtimer(deviceBuildTag)
        ) {
            appendLog("✗ 该 EZK1 构建（$deviceBuildTag）还没有专用 98260 载荷 —— 不会回退到旧载荷")
            throw IllegalStateException(
                "该 EZK1 构建（$deviceBuildTag）暂无专用 98260 载荷，正在定标。请留意后续版本"
            )
        }

        // 1.55 S24 FE 守卫：只有带专用 98260 target 的 FE 构建才放行，避免回退到 e3q 公共载荷
        if (android.os.Build.MODEL.uppercase().startsWith("SM-S721") ||
            deviceBuildTag.uppercase().startsWith("S721")
        ) {
            if (!hasPerTargetLibtimer(deviceBuildTag)) {
                appendLog("✗ S24 FE 构建（$deviceBuildTag）没有专用 98260 载荷 —— 不回退到旧载荷")
                throw IllegalStateException("S24 FE 构建（$deviceBuildTag）暂无专用 98260 载荷")
            }
        }

        // 1.6 引擎分流：SamTimer(98260) 走独立的 UMH pipe 链路，不经过 GhostLock 的载荷/helper
        when (engineEffective(firmwareVersion)) {
            Engine.POSIX_CPUTIMERS_98260 -> {
                runSamTimer98260()
                return@withContext
            }
            Engine.WACOM_HID_99491 -> {
                runWacomHid99491()
                return@withContext
            }
            else -> Unit
        }

        // 2. 推送载荷
        appendLog(app.getString(R.string.log_push_payload))
        extractAsset(payloadName)
        extractAsset(rootHelperName)
        extractAsset(ksudName)
        val stagedPayload = copyToTmp(payloadName, tmpPayload, "755")
        val stagedHelper = copyToTmp(rootHelperName, tmpRootHelper, "755")
        val stagedKsud = copyToTmp(ksudName, tmpKsud, "755")
        // 记录「资产名 / 设备路径 / 期望字节数」，后面两次校验都用它
        stagedFiles = listOf(
            Triple(payloadName, tmpPayload, stagedPayload.length()),
            Triple(rootHelperName, tmpRootHelper, stagedHelper.length()),
            Triple(ksudName, tmpKsud, stagedKsud.length()),
        )
        ensureStaged(stagedFiles)
        appendLog(
            "✔ " + app.getString(
                R.string.log_push_done,
                payloadName, stagedPayload.length(), rootHelperName, stagedHelper.length(),
            ) + "（设备侧已校验）"
        )

        // 2.5 诊断：管道限制（F_SETPIPE_SZ EPERM 的根因排查）
        val pipeMax = shellExecutor.capture(
            arrayOf("/system/bin/sh", "-c", "cat /proc/sys/fs/pipe-max-size 2>&1")
        ).trim()
        val pipeUser = shellExecutor.capture(
            arrayOf("/system/bin/sh", "-c", "cat /proc/sys/fs/pipe-user-pages-soft 2>&1 || cat /proc/sys/fs/pipe-user-pages-hard 2>&1 || echo n/a")
        ).trim()
        val uname = shellExecutor.capture(
            arrayOf("/system/bin/sh", "-c", "cat /proc/version 2>&1 | head -c 200")
        ).trim()
        appendLog("◆ " + app.getString(R.string.log_diag, pipeMax.ifBlank { "?" }, pipeUser.ifBlank { "?" }))
        appendLog("◆ " + app.getString(R.string.log_diag_version, uname.ifBlank { "?" }))

        // 运行环境画像：GhostLock 打的是内核竞态，成功率和「内核有多闲」强相关
        // （app 自己就靠运行期自动熄屏来降负载）。云端日志此前只记了管道限制和
        // /proc/version，没法回答「什么样的状态该跑、什么状态该劝用户重启」。
        // 这里把负载/D 状态任务数/可用内存一起采下来上云，后续用真实数据定阈值。
        val loadAvg = shellExecutor.capture(
            arrayOf("/system/bin/sh", "-c", "cat /proc/loadavg 2>&1")
        ).trim()
        val dStateCount = shellExecutor.capture(
            arrayOf("/system/bin/sh", "-c", "ps -A -o STAT 2>/dev/null | grep -c '^D'")
        ).trim()
        val memInfo = shellExecutor.capture(
            arrayOf(
                "/system/bin/sh", "-c",
                "grep -E 'MemAvailable|SwapTotal|SwapFree' /proc/meminfo 2>&1 | tr '\\n' ' '"
            )
        ).trim()
        appendLog("◆ 环境: load=[$loadAvg] D态任务=[$dStateCount] $memInfo")
        val load1 = loadAvg.substringBefore(' ').toDoubleOrNull() ?: 0.0
        val dCount = dStateCount.toIntOrNull() ?: 0
        val cores = Runtime.getRuntime().availableProcessors()
        if (load1 > cores * 1.5 || dCount > 50) {
            appendLog("⚠ 当前内核负载偏高（load1=$load1, 核数=$cores, D态任务=$dCount）：" +
                "竞态成功率会明显下降。建议重启后再跑，或稍等片刻重试。")
        }
        if (pipeMax.isNotBlank()) {
            val maxKb = pipeMax.toLongOrNull() ?: 0
            if (maxKb > 0 && maxKb < 131072) {
                appendLog("⚠ " + app.getString(R.string.log_pipe_warn, maxKb))
            }
        }

        // 2.5.1 省电模式检测：省电模式会热插拔关闭部分核心（在线核数 < possible 核数），
        //     用户空间 futex_hashsize = 在线核数×256 与内核 roundup_pow2(possible×256)
        //     错位（如 7 核 → 1792 ≠ 2048），KernelSnitch mm 泄漏必失败。
        //     （v2.5.4 载荷无 roundup 修复，此检测对未修复载荷尤其重要）
        val powerSave = shellExecutor.capture(
            arrayOf("/system/bin/sh", "-c",
                "dumpsys power 2>/dev/null | grep -oE 'mPowerSaveMode=[a-z]+' | head -1 | cut -d= -f2")
        ).trim().lowercase()
        if (powerSave == "true") {
            appendLog("⚠ " + app.getString(R.string.log_power_save_on))
        }

        // 2.6 清理残留：上次失败的 exploit 子进程/守护进程会残留并污染 uid 2000 的
        //     pipe_bufs 配额，导致 F_SETPIPE_SZ EPERM（16/16 失败根因之一）
        appendLog(app.getString(R.string.log_cleanup))
        // 顺带清掉 /data/local/tmp 顶层的旧载荷：它们正是「成功 root 过一次」留下的
        // root 属主残留（也是卡 [2/5] 的根源）。shell 有权删就顺手自愈；若本 run 已
        // 退化到顶层目录，则不能删自己刚推上去的载荷。
        val legacyResidue = if (stagingBase() == "/data/local/tmp") {
            ""
        } else {
            "rm -f /data/local/tmp/$payloadName /data/local/tmp/$rootHelperName 2>/dev/null; "
        }
        val cleanup = shellExecutor.shell(
            "pkill -9 -f 'cve-2026-43499' 2>/dev/null; " +
                "pkill -9 -f 'cve43499' 2>/dev/null; " +
                legacyResidue +
                "rm -f /data/local/tmp/temp_su.sock /data/local/tmp/ksud-s25u-kdp /data/local/tmp/.ksud-stage; echo ok"
        )
        appendLog("✔ " + app.getString(R.string.log_cleanup_done, cleanup.first))

        // 2.7 引擎分流：按内核 KMI 选择利用链。
        //     同一个漏洞在不同内核线上"是否可达"是二值的（判据见 Kmi 的注释与
        //     FEASIBILITY_VERDICT.md 的可达性矩阵），所以这里先定引擎再决定后续步骤。
        //     在不可达的内核上硬跑不只是浪费：即使写不进页缓存，探针仍会发出真实 ESP
        //     报文，把 /apex、/vendor 的页缓存搞脏。
        val kernelRelease = System.getProperty("os.version").orEmpty()
        val kmi = Kmi.fromKernelRelease(kernelRelease)
        val dfReachable = Kmi.dirtyFragReachable(kmi)
        appendLog(
            "◆ 内核 $kernelRelease\n" +
                "◆ KMI ${kmi ?: "未识别"} · DirtyFrag " +
                (if (dfReachable) "可达 ✓" else "不可达 ✗") +
                " · 引擎 " + Kmi.engineFor(kmi)
        )

        if (dfEngineEnabled) {
            // 实现阶梯第 1 步（ESP 自收自发）：这一步与内核版本无关，纯 app 权限内完成，
            // 失败也不伤系统，所以只要能跑就跑一次 —— 它验证的是 SA 参数、ESP 布局与
            // ICV 覆盖范围是否正确。第 1 步不过，后面接 splice 没有任何意义。
            val esp =
                runCatching { DirtyFragEngine.verifyEspLoopback(app) }
                    .getOrElse {
                        DirtyFragEngine.Step1Result(
                            false,
                            "${it.javaClass.simpleName}: ${it.message}",
                            listOf("✗ 异常：${it.javaClass.simpleName}: ${it.message}"),
                        )
                    }
            esp.log.forEach { appendLog("  $it") }
            appendLog(
                (if (esp.ok) "✔ " else "✗ ") +
                    "DirtyFrag 步骤1（ESP 回环）：${esp.detail}"
            )
        }

        if (dfEngineEnabled && dfReachable && kmi != null) {
            val lkmAsset = Kmi.dirtyFragLkmAsset(kmi)
            val lkmReady =
                runCatching {
                    app.assets.open(lkmAsset).use { }
                    true
                }.getOrDefault(false)
            appendLog(
                "◆ DirtyFrag 引擎（alpha）：LKM $lkmAsset " +
                    (if (lkmReady) "已就绪 ✓" else "缺失 ✗（该 KMI 尚未适配）")
            )
            appendLog(
                DfDeviceCheck.collect(android.os.Build.MODEL, kernelRelease).render().trimEnd()
            )
            appendLog("ℹ alpha 阶段已完成 KMI 判定、载荷就绪、设备自检与 ESP 回环；注入阶段（splice 挂页起）尚未实现，本次仍走 GhostLock 链路。")
        } else if (dfEngineEnabled && !dfReachable) {
            appendLog("ℹ DirtyFrag 在该内核上原语不可达（6.1 系缺 MSG_SPLICE_PAGES），保持 GhostLock 链路；ESP 回环结果仅作引擎自检参考。")
        }

        // 3. 触发 exploit
        appendLog(app.getString(R.string.log_trigger))
        // 运行期间自动熄屏：显示驱动停止 → 消除最大崩溃源（worklist 竞态）
        if (autoScreenOff) {
            shellExecutor.shell("input keyevent 26")
            appendLog("◆ " + app.getString(R.string.log_screen_off))
            // 提前把副作用讲清楚：熄屏是压竞态的必要手段，但 Shizuku 是 adb 拉起的
            // 后台进程，熄屏后常被系统回收 —— 很多用户会以为"工具把 Shizuku 弄坏了"。
            if (authMethod == AuthMethod.SHIZUKU) {
                appendLog("ℹ 本次运行会熄屏，Shizuku 可能因此在跑完后被系统回收；" +
                    "若不想受影响，可在首页授权卡改用「无线调试直连」。")
            }
        }
        // 触发前再校验一次：线上有日志显示推送时报了 104128B，但 LD_PRELOAD 时
        // 设备上那份已经是 0 字节（CANNOT LINK ... >= file size: 0 >= 0）。
        ensureStaged(stagedFiles)
        val env = arrayOf(
            // ⚠ 线上数据（rms24 统计，2026-10）：attempts=30 的构建在 EZIF 上成功率
            // 76–100%；2026-10-31 起误改成 1 的 232/233 掉到 0–20%。13499 的真实
            // 成功率高度依赖内部重试（payload 常在 attempt 3–7 才命中），因此恢复 30。
            // 安全兜底：App 侧总超时 15 分钟 + payload 自带 P0 会话保护；用户可随时取消。
            "EXPLOIT_ATTEMPTS=30",
            "P0_ATTEMPT_TIMEOUT_SEC=45",
            "EXPLOIT_ATTEMPT_TIMEOUT_SEC=120",
            "CVE43499_ROOT_HELPER=$tmpRootHelper",
            "LD_PRELOAD=$tmpPayload",
        )
        val process = shellExecutor.exec(
            arrayOf("/system/bin/sh", "-c", "true"),
            env,
        )
        val startedAt = SystemClock.elapsedRealtime()
        var exploitCompleted = false
        var rootObtained = false
        while (process.isAlive) {
            val delta = drainProcessOutput(process)
            if (delta.isNotEmpty()) {
                publishLog(delta)
                if (delta.contains("exploit completed")) exploitCompleted = true
                if (delta.contains("retval=0 socket=1") || delta.contains("done=1 root=1")) {
                    rootObtained = true
                }
            }
            if (SystemClock.elapsedRealtime() - startedAt > 15 * 60_000L) {
                process.destroy()
                throw IllegalStateException(app.getString(R.string.log_exploit_timeout))
            }
            delay(500)
        }
        val finalLog = drainProcessOutput(process)
        publishLog(finalLog)
        if (finalLog.contains("exploit completed")) exploitCompleted = true
        if (finalLog.contains("retval=0 socket=1") || finalLog.contains("done=1 root=1")) {
            rootObtained = true
        }
        val exitCode = try { process.exitValue() } catch (_: Throwable) { -1 }
        if (!exploitCompleted) {
            // 静默死亡（线上 27/809 条）：payload 一次结论都没留下就结束了，
            // 日志停在 "fresh physrw pipe page=..." 之后（P0 oracle 已经跑过）。
            // 以前只报一句「未知错误」：既定位不了，也没给出路。
            // 这里把退出码/疑似信号写进日志（会随日志上云，后续可定量统计），
            // 并说明为什么建议重启 —— payload 自己的保护逻辑就是「P0 会话被消耗后必须重启」，
            // 我们不能替它赌一把盲重试（内核状态未知时盲重跑反而更危险）。
            val killedBy = if (exitCode >= 128) exitCode - 128 else 0
            appendLog(
                if (killedBy > 0) "⚠ 载荷未给出结论就被终止：exit=$exitCode（疑似信号 $killedBy）"
                else "⚠ 载荷未给出结论就结束：exit=$exitCode"
            )
            appendLog("◆ 这次没拿到 exploit 结论，内核侧状态可能已脏（P0 oracle / 管道页）。" +
                "建议重启后再试：重启能一并清掉页缓存污染与残留状态，成功率也最高。")
            throw IllegalStateException(app.getString(R.string.log_exploit_incomplete))
        }
        if (!rootObtained) {
            throw IllegalStateException(app.getString(R.string.log_no_root))
        }
        appendLog("✔ " + app.getString(R.string.log_temp_root))

        // [S9280 本地调试] 临时 root 窗口刚建立：立刻用 root daemon 执行 info 脚本。
        // 关键：此时 SELinux 通常仍处于 exploit 设置的 Permissive，晚一步就会被恢复成
        // Enforcing，shell 域的 helper 客户端就再也连不上 temp_su.sock。
        // 脚本会：置 Permissive、采集 kallsyms/slabinfo/trace id，并尝试停用 Knox Guard。
        runCatching {
            val info = shellExecutor.shell(
                "$tmpRootHelper -c '/system/bin/sh /data/local/tmp/rootinfo.sh' 2>&1")
            appendLog("◆ rootinfo(early): exit=${info.first}\n${info.second.trim().takeLast(300)}")
        }.onFailure { appendLog("⚠ rootinfo(early) 异常: ${it.message}") }

        // BakaSU 模式：趁 root 通道还活着先装管理器（模块加载后 root 守护进程可能被 SELinux 收走）
        if (bakasuKernelEnabled) {
            runCatching {
                extractAsset("bakasu-manager.apk")
                val apk = copyToTmp("bakasu-manager.apk", "/data/local/tmp/bakasu-manager.apk", "644")
                appendLog("◆ 安装 BakaSU 管理器（${apk.length() / 1024 / 1024} MB）…")
                val r = shellExecutor.shell(
                    "$tmpRootHelper -c 'pm install -r /data/local/tmp/bakasu-manager.apk' 2>&1"
                )
                appendLog(
                    if (r.first == 0) "✔ BakaSU 管理器已安装"
                    else "⚠ BakaSU 管理器安装失败: ${r.second.trim().takeLast(200)}"
                )
            }.onFailure { appendLog("⚠ BakaSU 管理器安装异常: ${friendlyError(it)}") }
        }

        // 竞态阶段已经结束 —— 后面（ksud late-load / 验证）不再需要熄屏来压内核 work，
        // 所以这里立刻唤屏：一次失败运行可能熄屏跑满 15 分钟，那正是 Shizuku 被
        // 系统回收的高发窗口。早点亮屏能显著缩短这个窗口。
        if (autoScreenOff) {
            runCatching { shellExecutor.shell("input keyevent 26") }
            appendLog("◆ 已唤醒屏幕（竞态阶段结束，不再需要熄屏）")
        }

        // 3.5 按需禁用 KernelSU 模块（可选，必须在 late-load 之前完成）。
        //    冲突模块的 post-fs-data / uninstall 脚本会在驱动加载后立刻执行，
        //    最坏情况直接把设备重启（issue #407），所以这一步只能抢在 late-load 前。
        if (disableKsuModules) {
            disableKsuModulesBeforeLateLoad()
        }

        // 4. KernelSU late-load（经 root 守护进程 temp_su.sock 以 root 执行）
        appendLog(app.getString(R.string.log_lateload))
        appendLog("◆ " + app.getString(R.string.log_screen_off_hint))
        // ksud 必须放在守护进程硬编码的加载路径 (su_daemon 的 KSU_LOADER_PATH)
        val stageCmd = "cp $tmpKsud /data/local/tmp/ksud-s25u-kdp && " +
            "cp $tmpKsud /data/local/tmp/.ksud-stage && " +
            "chmod 755 /data/local/tmp/ksud-s25u-kdp /data/local/tmp/.ksud-stage"
        val stageResult = shellExecutor.shell(stageCmd)
        if (stageResult.first != 0) {
            throw IllegalStateException(app.getString(R.string.log_stage_fail, stageResult.first, stageResult.second.trim().takeLast(200)))
        }
        appendLog("✔ " + app.getString(R.string.log_ksud_staged))
        // 以 su 客户端模式连接 root 守护进程，守护进程 fork root 子进程执行:
        //   ksud late-load --ephemeral --package-name me.weishu.kernelsu
        val ksu = shellExecutor.shell("$tmpRootHelper --late-load 2>&1")
        // raw 开关打开时保留完整输出：`loaded successfully` / `already loaded, skip` 这句
        // 分叉点通常落在输出中间，takeLast(300) 会把它裁掉，服务端根本看不到。
        val lateLoadOut = if (rawLog) ksu.second.trim() else ksu.second.trim().takeLast(300)
        appendLog("ksud late-load: exit=${ksu.first}\n$lateLoadOut")
        if (ksu.first != 0) {
            throw IllegalStateException(app.getString(R.string.log_lateload_fail, ksu.first))
        }
        appendLog("✔ " + app.getString(R.string.log_driver_loaded))

        // 4.5 诊断：趁 root 窗口还在，抓内核侧 insmod/late-load 的判定日志。
        // 真机现象是「exit=0 但 /proc/modules 有僵尸记录、/sys/module/kernelsu 不存在、
        // Manager 不认」——只有内核 dmesg 能说出第一次 finit_module 到底是被
        // vermagic / 签名 / KDP 哪一道拦下。root 通道是同一个 $tmpRootHelper。
        val diag = shellExecutor.shell(
            "$tmpRootHelper -c 'dmesg 2>/dev/null | grep -iE " +
            "\"kernelsu|finit_module|insmod|vermagic|module|cfi|defex|kdp|rkp|denied|unauthorized|signature\" | tail -60' 2>&1"
        )
        appendLog("◆ dmesg(内核判定): exit=${diag.first}\n${diag.second.trim().takeLast(2500)}")

        // [S9280 本地调试] root 窗口内执行 /data/local/tmp/rootinfo.sh：
        //   1) 把 SELinux 置 Permissive —— root daemon 的 socket 在 Permissive 下
        //      才允许 shell 域连接，之后普通 adb shell 可复用它执行 root 命令；
        //   2) 采集 kallsyms / slabinfo / trace event id / perf 等研究信息。
        runCatching {
            val info = shellExecutor.shell(
                "$tmpRootHelper -c '/system/bin/sh /data/local/tmp/rootinfo.sh' 2>&1")
            appendLog("◆ rootinfo: exit=${info.first}\n${info.second.trim().takeLast(400)}")
        }.onFailure { appendLog("⚠ rootinfo 执行异常: ${it.message}") }

        // 5. 验证（late-load 内部已做 KSU 驱动 ioctl 校验；root 由 KernelSU 管理器提供）
        appendLog(app.getString(R.string.log_verify))
        val daemonCheck = shellExecutor.capture(
            arrayOf("/system/bin/sh", "-c", "ls -la /data/local/tmp/temp_su.sock 2>&1")
        )
        appendLog(app.getString(R.string.log_daemon_check, daemonCheck.trim()))
        // 管理器状态：报**实际装了什么**，不再写死 "v3.2.5 / versionCode 32525"。
        // （写死的那句会让人以为必须装 32525，而我们自己的 32601 管理器同样可用。）
        val managerPkg = if (bakasuKernelEnabled) "com.resukisu.resukisu" else "me.weishu.kernelsu"
        val managerName = if (bakasuKernelEnabled) "BakaSU 管理器" else "KernelSU 管理器"
        runCatching {
            val pm = app.packageManager
            val info = pm.getPackageInfo(managerPkg, 0)
            @Suppress("DEPRECATION")
            val code = info.versionCode
            appendLog(
                "✔ $managerName 已就绪：" + info.versionName + " (" + code + ")" +
                    if (!bakasuKernelEnabled && code < 32601) "；建议更新到 32601（3.3.0）以匹配 3.3.0 驱动"
                    else ""
            )
        }.onFailure {
            appendLog("⚠ 未检测到 $managerName（$managerPkg）：装它才能管理 root / 模块")
        }

        _state.value = _state.value.copy(rooted = true)
        appendLog("🎉 " + app.getString(R.string.log_flow_done))
        notifyRootSuccess()

        // 捐赠里程碑：root 成功累计到 10/25/50/75/100… 时提示一次
        if (donationManager.recordSuccess()) {
            _donationEvent.tryEmit(donationManager.successCount)
        }
    }

    /**
     * late-load 前把 KernelSU 模块目录移走（移植自 fawyrad 的 Disable KSU Modules）。
     *
     * 只改名、不删除：`/data/adb/modules` → `/data/adb/modules_bak`，若备份名已存在
     * 就追加序号。`modules_update` 同理，避免待更新模块的脚本也被执行。
     * 这样 ksud 加载驱动时看到的是空模块树，冲突模块不会在 root 刚拿到时把设备重启。
     *
     * 用临时 root 守护进程执行（/data/adb 属 root，shell 无权改名）；失败时直接
     * 中止本次运行，而不是继续 late-load —— 继续的代价是设备重启、日志全丢。
     */
    private fun disableKsuModulesBeforeLateLoad() {
        val script = """
            set -e
            moved=""
            for dir in /data/adb/modules /data/adb/modules_update; do
                if [ -d "${'$'}dir" ]; then
                    bak="${'$'}{dir}_bak"
                    if [ -e "${'$'}bak" ]; then
                        n=1
                        while [ -e "${'$'}{bak}_${'$'}n" ]; do n=${'$'}((n + 1)); done
                        bak="${'$'}{bak}_${'$'}n"
                    fi
                    /system/bin/mv "${'$'}dir" "${'$'}bak"
                    /system/bin/chmod 755 "${'$'}bak"
                    moved="${'$'}moved ${'$'}bak"
                fi
            done
            echo "RMS24_MODULES_DISABLED:${'$'}moved"
        """.trimIndent()
        val (code, output) = shellExecutor.shell("$tmpRootHelper -c '$script' 2>&1")
        require(code == 0 && output.contains("RMS24_MODULES_DISABLED:")) {
            app.getString(
                R.string.log_disable_ksu_modules_fail,
                code,
                output.trim().takeLast(200),
            )
        }
        val moved = output.lineSequence()
            .firstOrNull { it.startsWith("RMS24_MODULES_DISABLED:") }
            ?.substringAfter(':')
            ?.trim()
            .orEmpty()
        appendLog(
            "✔ " + if (moved.isEmpty()) {
                app.getString(R.string.log_disable_ksu_modules_empty)
            } else {
                app.getString(R.string.log_disable_ksu_modules_done, moved)
            }
        )
    }

    /** 发送 Root 成功通知（熄屏/后台时告知用户；亮屏提示可能被系统省略）。 */
    @android.annotation.SuppressLint("MissingPermission")  // 运行时已检查 areNotificationsEnabled
    private fun notifyRootSuccess() {
        try {
            if (Build.VERSION.SDK_INT >= 33 &&
                !NotificationManagerCompat.from(app).areNotificationsEnabled()
            ) {
                // Android 13+ 未授权通知：notify() 会被静默丢弃，跳过并在日志提示
                appendLog("⚠ " + app.getString(R.string.log_notification_no_permission))
                return
            }
            val channelId = "root_success"
            val manager = app.getSystemService(NotificationManager::class.java)
            manager.createNotificationChannel(
                NotificationChannel(
                    channelId,
                    app.getString(R.string.notification_channel_root_success),
                    NotificationManager.IMPORTANCE_HIGH,
                ).apply {
                    setSound(null, null)
                    setShowBadge(true)
                }
            )
            val contentIntent = PendingIntent.getActivity(
                app, 0,
                Intent(app, cn.nanoturtle.rootmys9280.manager.ui.MainActivity::class.java),
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S)
                    PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
                else PendingIntent.FLAG_UPDATE_CURRENT
            )
            val notification: Notification =
                NotificationCompat.Builder(app, channelId)
                    .setSmallIcon(android.R.drawable.stat_sys_warning)
                    .setContentTitle(app.getString(R.string.notification_root_success_title))
                    .setContentText(app.getString(R.string.notification_root_success_text))
                    .setContentIntent(contentIntent)
                    .setAutoCancel(true)
                    .setCategory(NotificationCompat.CATEGORY_SERVICE)
                    .build()
            NotificationManagerCompat.from(app).notify(1001, notification)
        } catch (t: Throwable) {
            Log.w("RootViewModel", "notifyRootSuccess failed", t)
        }
    }

    /**
     * 把资产落到 filesDir，必要时从远端下载并做 sha256 校验。
     *
     * 顺序：本地 filesDir 已有且 sha256 匹配 → 直接用；否则看该资产是否带在线下载地址
     * （url）→ 下载到临时文件 → 校验 sha256（有值才校验）→ 原子改名到目标位置。
     * APK 内置 assets 里的资产（无 url）仍走 extractAsset 直接解包。
     */
    private fun extractAsset(name: String): File {
        val out = File(app.filesDir, name)
        val remote = remoteAsset(name)

        // 1) 本地已有且（若有 sha256）校验通过、且确实是 ELF → 直接复用
        //    线上出现过「本地缓存被写成全零但长度正确」：只查长度会一直复用它，
        //    推给设备后表现为 `bad ELF magic: 00000000`。所以文件头也算复用条件之一。
        if (out.exists() && out.length() > 0 && looksElf(out)) {
            if (remote == null || remote.sha256.isBlank() || sha256Hex(out) == remote.sha256) {
                return out
            }
            // 校验不过就删掉重下
            out.delete()
        }

        // 1b) 长度够但不是 ELF（被写成全零/被截断后又补齐）→ 删掉重取
        if (out.exists() && !looksElf(out)) {
            appendLog("⚠ 本地载荷缓存校验不通过，重新解包：${out.name}")
            out.delete()
        }

        // 2) 有在线地址 → 下载 + 校验
        if (remote != null && remote.url.isNotBlank()) {
            downloadAsset(remote.url, out, remote.sha256)
            check(looksElf(out)) { "下载的载荷不是 ELF（${out.name}, ${out.length()} B）" }
            return out
        }

        // 3) 内置 assets 兜底
        app.assets.open(name).use { input ->
            out.outputStream().use { output -> input.copyTo(output) }
        }
        check(looksElf(out)) { "解包出来的载荷不是 ELF（${out.name}, ${out.length()} B）" }
        return out
    }

    /** 本地文件是不是 ELF（前 4 字节 `7f 45 4c 46`）。用来拒绝被写成全零的缓存副本。 */
    private fun looksElf(file: File): Boolean = runCatching {
        file.length() >= 64 && file.inputStream().use { input ->
            val head = ByteArray(4)
            input.read(head) == 4 &&
                head[0] == 0x7f.toByte() &&
                head[1] == 'E'.code.toByte() &&
                head[2] == 'L'.code.toByte() &&
                head[3] == 'F'.code.toByte()
        }
    }.getOrDefault(false)

    /** 该资产名是否带在线下载信息（url/sha256）。来自服务端 KSU 清单。 */
    private fun remoteAsset(name: String): PayloadStatus.KsuOption? =
        payloadStatus.value.entries.values
            .flatMap { it.ksu }
            .firstOrNull { it.asset == name && it.url.isNotBlank() }

    private fun sha256Hex(f: File): String {
        val md = java.security.MessageDigest.getInstance("SHA-256")
        f.inputStream().use { input ->
            val buf = ByteArray(1 shl 16)
            while (true) {
                val n = input.read(buf)
                if (n <= 0) break
                md.update(buf, 0, n)
            }
        }
        return md.digest().joinToString("") { "%02x".format(it) }
    }

    private fun downloadAsset(url: String, out: File, expectedSha: String) {
        val tmp = File(app.filesDir, out.name + ".dl")
        val client = okhttp3.OkHttpClient.Builder()
            .connectTimeout(20, java.util.concurrent.TimeUnit.SECONDS)
            .readTimeout(120, java.util.concurrent.TimeUnit.SECONDS)
            .build()
        val req = okhttp3.Request.Builder().url(url).build()
        appendLog("◆ 在线下载载荷: ${out.name} …")
        client.newCall(req).execute().use { resp ->
            if (!resp.isSuccessful) {
                throw IllegalStateException(app.getString(R.string.log_asset_download_fail, resp.code))
            }
            val body = resp.body ?: throw IllegalStateException("empty body")
            tmp.outputStream().use { os -> body.byteStream().use { it.copyTo(os) } }
        }
        if (expectedSha.isNotBlank()) {
            val got = sha256Hex(tmp)
            if (!got.equals(expectedSha, ignoreCase = true)) {
                tmp.delete()
                throw IllegalStateException(
                    app.getString(R.string.log_asset_sha_mismatch, expectedSha.take(16), got.take(16))
                )
            }
        }
        if (!tmp.renameTo(out)) {
            tmp.copyTo(out, overwrite = true)
            tmp.delete()
        }
        appendLog("✔ 载荷就绪: ${out.name} (${out.length()} B)")
    }

    /**
     * 收集设备/固件/内核完整信息，写入日志头部（机型报告）。
     * 崩溃/重启后日志仍可据此识别设备，便于按机型归档与排查。
     */
    private suspend fun collectDeviceInfo() {
        // 采集失败（例如 Shizuku 恰好被回收）不应中断 Root 流程：设备信息是诊断信息，
        // 不是流程前提。失败时记一行，让日志仍能看出「设备信息缺失」这个事实。
        try {
        val props = listOf(
            "ro.product.model",       // SM-S9280
            "ro.product.board",       // e3q
            "ro.build.version.release", // 15
            "ro.build.version.sdk",   // 35
            "ro.build.version.security_patch", // 2026-06-01
            "ro.build.version.incremental", // S9280ZCS6DZF2
            "ro.build.fingerprint",   // 完整指纹
            "ro.bootloader",          // S9280ZCS6DZF2
            "ro.boot.warranty_bit",   // KNOX 熔断状态
            "ro.boot.verifiedbootstate", // green
        )
        val values = mutableMapOf<String, String>()
        props.forEach { name ->
            // Shizuku 的 binder 调用可能返回 null（超时/对端回收），Kotlin 的 .trim() 会在这里
            // 抛 “null object reference”。设备信息只是诊断用，取不到就留空，绝不能让整轮失败。
            values[name] = runCatching {
                    shellExecutor.capture(arrayOf("/system/bin/sh", "-c", "getprop $name 2>&1"))
                }
                .getOrNull()
                ?.trim()
                .orEmpty()
        }
        val model = values["ro.product.model"].orEmpty()
        val board = values["ro.product.board"].orEmpty()
        val buildInc = values["ro.build.version.incremental"].orEmpty()
        val release = values["ro.build.version.release"].orEmpty()
        val patch = values["ro.build.version.security_patch"].orEmpty()
        val fingerprint = values["ro.build.fingerprint"].orEmpty()
        val bootloader = values["ro.bootloader"].orEmpty()
        val warranty = values["ro.boot.warranty_bit"].orEmpty()
        val vbs = values["ro.boot.verifiedbootstate"].orEmpty()

        appendLog("◆ 设备: ${model.ifBlank { "?" }} (${board.ifBlank { "?" }})")
        val sysLine = "Android " + release.ifBlank { "?" } +
            if (patch.isBlank()) "" else " / 安全补丁 $patch"
        appendLog("◆ 系统: $sysLine")
        val fwLine = buildInc.ifBlank { "?" } +
            if (bootloader.isBlank()) "" else " (bootloader $bootloader)"
        appendLog("◆ 固件: $fwLine")
        if (fingerprint.isNotBlank()) appendLog("◆ 指纹: $fingerprint")
        val knox = when {
            warranty == "1" -> "已熔断 (warranty_bit=1)"
            warranty == "0" && vbs == "green" -> "完好 (warranty_bit=0, verifiedbootstate=green)"
            else -> "warranty_bit=${warranty.ifBlank { "?" }}, verifiedbootstate=${vbs.ifBlank { "?" }}"
        }
        appendLog("◆ KNOX: $knox")

        // 版本号：便于从导出的日志直接辨认 build
        val verName = try {
            app.packageManager.getPackageInfo(app.packageName, 0).versionName.orEmpty()
        } catch (_: Exception) { "?" }
        val verCode = try {
            val pi = app.packageManager.getPackageInfo(app.packageName, 0)
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) pi.longVersionCode else pi.versionCode.toLong()
        } catch (_: Exception) { 0L }
        appendLog("◆ 版本: RootMyS24 v${verName} (build ${verCode})")

        // 记录机型标识，供导出文件名（rootmys9280-S9280ZCS6DZF2.txt）与日志上报使用。
        // 必须优先取固件串而不是型号：分析日志时要按「构建」聚合，型号说明不了兼容性
        // （S24 全系同构建通用），先前取 model 让云端 build_tag 全是 SM-S9280 这类值。
        val buildTag = listOf(buildInc, bootloader, model)
            .firstOrNull { it.isNotBlank() && !it.contains("?") }
        val normalized = buildTag
            ?.replace(Regex("[^A-Za-z0-9._-]"), "_")
            ?.take(40)
            ?: "unknown"
        deviceBuildTag = normalized
        } catch (t: Throwable) {
            appendLog("⚠ " + app.getString(R.string.log_device_info_failed, friendlyError(t)))
        }
    }

    private fun copyToTmp(sourceName: String, target: String, mode: String): File {
        val src = File(app.filesDir, sourceName)
        shellExecutor.writeFile(target, mode, src.inputStream())
        return src
    }

    /** 只返回自上次调用以来新增的输出（累积缓冲在成员里） */
    private fun drainProcessOutput(process: Process): String {
        val before = captured.length
        try {
            val data = ByteArray(4096)
            while (process.inputStream.available() > 0) {
                val n = process.inputStream.read(data)
                if (n <= 0) break
                captured.append(String(data, 0, n, Charsets.UTF_8))
            }
            while (process.errorStream.available() > 0) {
                val n = process.errorStream.read(data)
                if (n <= 0) break
                captured.append(String(data, 0, n, Charsets.UTF_8))
            }
        } catch (_: Throwable) {
        }
        return if (captured.length > before) captured.substring(before) else ""
    }

    private fun publishLog(delta: String) {
        if (delta.isEmpty()) return
        appendRawStream(stripAnsi(delta))
    }

    /** App 自己输出的一整行，立即入列（不做半行缓冲）；[n/5] 标题行驱动阶段切换 */
    private fun appendLog(line: String) {
        val clean = stripAnsi(line).trimEnd()
        if (clean.isEmpty()) return
        val stage = stageOf(clean)
        if (stage > 0) currentStage = stage
        addLines(listOf(LogLine(currentStage, clean, summary = isSummary(clean))))
        if (stage > 0) {
            _state.value = _state.value.copy(currentStage = stage)
        }
    }

    /** exploit 原始输出流：拆行并合并半行，行属于当前阶段 */
    private fun appendRawStream(text: String) {
        if (text.isEmpty()) return
        val combined = pendingPartial + text
        val pieces = combined.split("\n")
        val complete: List<String>
        if (combined.endsWith("\n")) {
            complete = pieces.dropLast(1) // 末尾 "" 是拆分产物
            pendingPartial = ""
        } else {
            complete = pieces.dropLast(1)
            pendingPartial = pieces.last()
        }
        if (complete.isEmpty()) return
        val cleaned = complete.map { stripAnsi(it).trimEnd() }
        addLines(cleaned.map { LogLine(currentStage, it, summary = isSummary(it)) })
    }

    private fun addLines(lines: List<LogLine>) {
        if (lines.isEmpty()) return
        val newLines = (_state.value.logLines + lines).takeLast(MAX_LOG_LINES)
        _state.value = _state.value.copy(logLines = newLines)
        persistLines(lines)
    }

    /** 解析 "[n/5] 标题" 中的阶段号，非阶段行返回 0 */
    private fun stageOf(line: String): Int {
        val m = STAGE_PATTERN.find(line) ?: return 0
        return m.groupValues[1].toInt()
    }

    /** 是否总结性标题行（粗略模式只显示这些） */
    private fun isSummary(line: String): Boolean {
        val t = line.trim()
        if (t.isEmpty()) return false
        if (t.startsWith("✔") || t.startsWith("✗") || t.startsWith("🎉") ||
            t.startsWith("⚠") || t.startsWith("◆")
        ) return true
        if (STAGE_PATTERN.containsMatchIn(t)) return true
        if (t.startsWith("[+]") || t.startsWith("[-]")) {
            return SUMMARY_RAW_ANY.any { t.contains(it) }
        }
        return SUMMARY_KEYWORDS.any { t.contains(it) }
    }

    /** 最近一次持久化写入失败原因（null=正常；供恢复/导出时诊断展示） */
    @Volatile
    private var persistFailure: String? = null

    /**
     * 追加日志到持久化文件（App 私有目录，逐条追加 + fsync 落盘）。
     * 崩溃/重启后由 [restorePersistedLog] 恢复，确保 exploit 触发内核 panic
     * 时日志不丢（OneUI7 测试曾出现 root 成功后立即重启导致日志丢失）。
     * 文件超限时保留尾部 [MAX_LOG_LINES] 行（与内存上限一致）。
     * 写入失败不再静默吞掉：记录 [persistFailure]，恢复/导出时展示诊断。
     */
    private fun persistLines(lines: List<LogLine>) {
        if (lines.isEmpty()) return
        if (!autoSaveLog) return // 调试选项关闭时不落盘
        try {
            persistFile.parentFile?.mkdirs()
            FileOutputStream(persistFile, true).use { fos ->
                val writer = OutputStreamWriter(fos, Charsets.UTF_8)
                lines.forEach { line -> writer.write(line.text); writer.write('\n'.code) }
                writer.flush()
                fos.fd.sync() // 落盘，防断电/panic 丢数据
            }
            persistFailure = null
        } catch (t: Throwable) {
            persistFailure = t.message ?: t.javaClass.simpleName
        }
        runCatching { trimPersistFile() }
    }

    /** 持久化文件只保留尾部 [MAX_LOG_LINES] 行（避免无限增长）。 */
    private fun trimPersistFile() {
        if (!persistFile.exists() || persistFile.length() < MAX_PERSIST_BYTES) return
        val all = persistFile.readLines()
        if (all.size <= MAX_LOG_LINES) return
        persistFile.writeText(all.takeLast(MAX_LOG_LINES).joinToString("\n") + "\n")
    }

    /** App 重启后从持久化文件恢复上次运行的日志（stage 按 [n/5] 重新推导）。 */
    private fun restorePersistedLog() {
        runCatching {
            if (!persistFile.exists()) return
            val lines = persistFile.readLines().filter { it.isNotBlank() }
            if (lines.isEmpty()) return
            var stage = 0
            val restored = lines.map { text ->
                val s = stageOf(text)
                if (s > 0) stage = s
                LogLine(stage, text, summary = isSummary(text))
            }
            // 恢复可见提示：让测试者明确看到"上次日志已自动恢复"（含行数），
            // 避免误以为 App 重启后日志丢失而只能手动导出。
            val notes = buildList {
                val failure = persistFailure
                if (failure != null) {
                    add(LogLine(0, "⚠ " + app.getString(R.string.log_persist_failed, failure), summary = true))
                }
                add(LogLine(0, "↻ " + app.getString(R.string.log_restored, lines.size), summary = true))
            }
            _state.value = _state.value.copy(
                logLines = (notes + restored).takeLast(MAX_LOG_LINES),
                currentStage = stage,
            )
        }
    }

    /**
     * 导出完整日志到系统下载目录（MediaStore，无需权限）。
     * 文件名按机型/固件命名（如 rootmys9280-S9280ZCS6DZF2.txt），
     * 便于多设备混测时按机型归档。
     * @return 结果提示文案
     */
    suspend fun dumpLog(): String = withContext(Dispatchers.IO) {
        runCatching {
            val content = buildLogText()
            val displayName = "rootmys9280-$deviceBuildTag.txt"
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                val values = ContentValues().apply {
                    put(MediaStore.Downloads.DISPLAY_NAME, displayName)
                    put(MediaStore.Downloads.MIME_TYPE, "text/plain")
                    put(MediaStore.Downloads.RELATIVE_PATH, Environment.DIRECTORY_DOWNLOADS)
                }
                val uri = app.contentResolver
                    .insert(MediaStore.Downloads.EXTERNAL_CONTENT_URI, values)
                    ?: error(app.getString(R.string.log_export_entry_fail))
                app.contentResolver.openOutputStream(uri)?.use { out ->
                    out.write(content.toByteArray())
                    out.flush()
                    // MediaStore 流底层是 ParcelFileDescriptor，尽量 fsync，
                    // 避免导出后立刻发生内核 panic/重启时留下空/零填充文件。
                    runCatching {
                        (out as? java.io.FileOutputStream)?.fd?.sync()
                    }
                } ?: error(app.getString(R.string.log_export_write_fail))
                app.getString(R.string.log_export_ok_name, displayName, content.length)
            } else {
                @Suppress("DEPRECATION")
                val dir = Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_DOWNLOADS)
                dir.mkdirs()
                val f = File(dir, displayName)
                f.writeText(content)
                app.getString(R.string.log_export_ok_path, f.absolutePath)
            }
        }.getOrElse { app.getString(R.string.log_export_fail, it.message) }
    }

    /** 生成本轮运行编号：机器标识前 8 位 + 起始毫秒（纯 ASCII，服务端好解析）。 */
    private fun newRunId(): String {
        val prefix = LogUploader.installId(app).take(8).ifBlank { "unknown" }
        return "$prefix-${System.currentTimeMillis()}"
    }

    /**
     * 给用户看的错误文案。
     *
     * 直接把异常 message 抛给用户时，Java 侧空指针会长成
     * “Attempt to invoke virtual method … on a null object reference” 这种没人看得懂的东西。
     * 这类内部异常统一换成可读提示（细节仍在日志里），其余照原样显示。
     */
    private fun friendlyError(t: Throwable): String {
        val raw = t.message?.trim().orEmpty()
        if (raw.isEmpty()) return app.getString(R.string.log_error_unknown)
        val internal =
            raw.contains("null object reference", ignoreCase = true) ||
                raw.contains("Attempt to invoke", ignoreCase = true) ||
                raw.startsWith("java.") ||
                raw.startsWith("kotlin.")
        return if (internal) app.getString(R.string.log_error_internal) else raw
    }

    private fun stripAnsi(s: String): String =
        s.replace(ANSI_ESCAPE, "").replace("\r", "")

    /**
     * 当前这份日志的完整文本（含版本头部）。
     *
     * 优先用内存日志；内存为空（刚重启、恢复失败等）时兜底读持久化文件，
     * 保证"导出/上传"任何时候都能拿到内容。导出与上报共用这一份，
     * 避免两条路径各拼一次导致内容不一致。
     */
    private fun buildLogText(onlyCurrentRun: Boolean = true): String = buildString {
        val verName = try {
            app.packageManager.getPackageInfo(app.packageName, 0).versionName.orEmpty()
        } catch (_: Exception) { "?" }
        val verCode = try {
            val pi = app.packageManager.getPackageInfo(app.packageName, 0)
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) pi.longVersionCode else pi.versionCode.toLong()
        } catch (_: Exception) { 0L }
        appendLine("RootMyS24 v${verName} (build ${verCode})")
        val all = _state.value.logLines
        // 只取本轮：从 runStartIndex 切到末尾。起点无效（重启后、清空日志）时退回整段，
        // 保证任何情况下都有东西可上报。
        val memLines =
            if (onlyCurrentRun && runStartIndex in 0 until all.size) {
                all.subList(runStartIndex, all.size)
            } else {
                all
            }
        if (memLines.isNotEmpty()) {
            memLines.forEach { appendLine(it.text) }
        } else if (persistFile.exists()) {
            persistFile.readLines().forEach { appendLine(it) }
        } else {
            val failure = persistFailure
            if (failure != null) {
                appendLine("⚠ " + app.getString(R.string.log_persist_failed, failure))
            }
        }
    }

    /**
     * 上报当前日志到收集端。
     *
     * @return 可直接展示的结果文案（成功/失败/未配置/已关闭）。
     */
    /**
     * 上报日志。
     *
     * @param source 上传来源：`auto`=运行结束自动发送、`prompt`=「每次询问」弹窗发送、
     *   `manual`=日志页手动上传。服务端据此区分「一次运行尝试」与「用户手动提交的诊断」，
     *   手动提交不计入成功率——否则同一份日志反复点上传就能把成功率刷上去。
     */
    suspend fun uploadLog(source: String = SOURCE_AUTO): String = withContext(Dispatchers.IO) {
        if (OnboardingPrefs.logSharing(app) == LogSharing.NEVER && source != SOURCE_MANUAL) {
            return@withContext app.getString(R.string.log_upload_off)
        }
        if (!LogUploader.isConfigured(app)) {
            return@withContext app.getString(R.string.log_upload_not_configured)
        }
        val manual = source == SOURCE_MANUAL
        // 手动上传是「把我看到的日志发出去」，所以带整段缓冲；自动/弹窗带本轮，
        // 这样 outcome 与日志内容说的是同一件事。
        val log = buildLogText(onlyCurrentRun = !manual)
        val outcome =
            if (manual) {
                "manual"
            } else {
                // stage<3 还没进 exploit（授权未就绪、内部错误等），不是漏洞利用失败；
                // 单独标记后统计与面板都能把它降权处理，不必去日志正文里猜。
                when {
                    _state.value.rooted -> "success"
                    currentStage < 3 -> "not-started@stage${currentStage}"
                    else -> "failed@stage${currentStage}"
                }
            }
        val error = LogUploader.upload(app, log, effectiveBuildTag, outcome, source)
        if (error == null) app.getString(R.string.log_upload_ok)
        else app.getString(R.string.log_upload_fail, error)
    }

    /**
     * 无需任何权限的构建串来源（兜底）。
     *
     * 正常路径是 collectDeviceInfo() 用 getprop 读 ro.build.version.incremental，
     * 但那条路要等授权可用才走得到——而用户往往正是「授权不可用」或 stage1 就失败的时候
     * 才来反馈，于是 buildTag 常年是 unknown（云端 43% 的日志就是这样丢掉了固件信息）。
     * Build.FINGERPRINT 与 os.version 不需要权限，且里面就带着同一个构建串。
     */
    private fun detectedBuildTag(): String {
        // samsung/e3qzcx/e3q:16/BP4A.251205.006/S9280ZCS6DZH3:user/release-keys
        val fromFingerprint =
            Build.FINGERPRINT.split("/").getOrNull(4)?.substringBefore(":")?.trim().orEmpty()
        if (fromFingerprint.isNotEmpty()) return fromFingerprint
        // 6.1.145-android14-11-3254743-abS9280ZCS6DZH3
        val kernel = System.getProperty("os.version").orEmpty()
        return Regex("ab([A-Z0-9]{8,})").find(kernel)?.groupValues?.get(1).orEmpty()
    }

    /** 对外（上报/反馈/展示）用的构建串：优先用已采集到的，缺失则即时推断。 */
    val effectiveBuildTag: String
        get() =
            deviceBuildTag.takeIf { it.isNotBlank() && it != "unknown" }
                ?: detectedBuildTag().ifEmpty { "unknown" }

    /**
     * 本机内核的**构建日期**（`/proc/version` 里的 `Mon Nov  9 ...` → `2026-11-09`）。
     *
     * 用来拦下「版本串/构建号相同但被重编过」的内核（EZIF Sep 19 vs EZK1 Nov 9）：
     * `/proc/version` 在 app 域读不到时返回 null，此时不做日期校验（保持旧行为）。
     */
    /** 该内核构建是否已知不能用 98260（如 EZK1 的 2026-11-09 构建）。 */

    fun isKernelBuildDateBlocked(date: String?): Boolean =
        date != null && date in KNOWN_BAD_KERNEL_BUILD_DATES

    /** 当前构建码（如 EZK1）是否已知不能用 98260。 */
    fun isBuildCodeBlocked(buildTag: String): Boolean =
        buildTag.takeLast(4).uppercase() in KNOWN_BAD_BUILD_CODES

    /** 本机内核构建日期（yyyy-MM-dd，来自 shell 侧 /proc/version；读不到为 null）。 */
    private val _deviceKernelBuildDate = MutableStateFlow<String?>(null)
    val deviceKernelBuildDateState: StateFlow<String?> = _deviceKernelBuildDate.asStateFlow()
    val deviceKernelBuildDate: String? get() = _deviceKernelBuildDate.value

    /** 用 shellExecutor（Shizuku/adb 侧）读一次 /proc/version 并解析构建日期；失败静默。 */
    suspend fun refreshKernelBuildDate() {
        if (_deviceKernelBuildDate.value != null) return
        runCatching {
            val text = withContext(Dispatchers.IO) {
                shellExecutor.capture(
                    arrayOf("/system/bin/sh", "-c", "cat /proc/version 2>/dev/null | head -c 400")
                )
            }
            kernelBuildDateOf(text)?.let { _deviceKernelBuildDate.value = it }
        }
    }

    /** 反馈里的「问题类型」。这几项覆盖了实际收到的问题，选项化后用户不用组织语言。 */
    enum class FeedbackKind {
        NEVER_ROOT,
        STUCK,
        AFTER_ROOT,
        UI,
        OTHER,
    }

    /**
     * 反馈要带的运行环境信息。
     *
     * 都用本进程可直接读到的来源（Build / System 属性 / PowerManager），不依赖 shell：
     * 用户往往正是在授权不可用时来反馈，这时候再去 getprop 只会让反馈本身失败。
     */
    fun feedbackInfo(): Map<String, String> {
        val power =
            runCatching {
                    val pm = app.getSystemService(android.content.Context.POWER_SERVICE)
                        as android.os.PowerManager
                    if (pm.isPowerSaveMode) "on" else "off"
                }
                .getOrDefault("?")
        return linkedMapOf(
            "model" to Build.MODEL,
            "device" to Build.DEVICE,
            "android" to Build.VERSION.RELEASE,
            "sdk" to Build.VERSION.SDK_INT.toString(),
            "firmware" to effectiveBuildTag,
            "kernel" to (System.getProperty("os.version") ?: "?"),
            "payload" to firmwareVersion.assetName,
            "payloadScope" to "${firmwareVersion.device} / ${firmwareVersion.range}",
            "authMethod" to authMethod.name,
            "powerSave" to power,
            "ksu" to if (_state.value.rooted) "loaded" else "not-loaded",
        )
    }

    /**
     * 提交反馈。
     *
     * @param includeLog 是否附带当前运行日志（由用户在界面上显式勾选）。
     * @return 可直接展示的结果文案。
     */
    /** 反馈提交结果：成功时带查询凭据 token，失败时带原因。 */
    data class FeedbackSubmitResult(val message: String, val token: String?)

    suspend fun submitFeedback(
        kind: FeedbackKind,
        note: String,
        includeLog: Boolean,
    ): FeedbackSubmitResult = withContext(Dispatchers.IO) {
        if (!LogUploader.isConfigured(app)) {
            return@withContext FeedbackSubmitResult(app.getString(R.string.log_upload_not_configured), null)
        }
        val r =
            LogUploader.sendFeedback(
                context = app,
                kind = kind.name,
                note = note.trim(),
                info = feedbackInfo(),
                log = if (includeLog) buildLogText() else null,
            )
        if (r.error != null) {
            FeedbackSubmitResult(app.getString(R.string.feedback_fail, r.error), null)
        } else {
            // 本地保存凭据，用户日后能查这条反馈的开发者回复
            r.token?.let { saveFeedbackToken(it) }
            FeedbackSubmitResult(app.getString(R.string.feedback_ok), r.token)
        }
    }

    /** 已保存的反馈凭据（token）。用于「我的反馈」查看回复。 */
    val savedFeedbackTokens: List<String>
        get() =
            app.getSharedPreferences(PREFS_SETTINGS, android.content.Context.MODE_PRIVATE)
                .getString(KEY_FEEDBACK_TOKENS, null)
                ?.split(',')
                ?.filter { it.isNotBlank() }
                ?: emptyList()

    private fun saveFeedbackToken(token: String) {
        val prefs = app.getSharedPreferences(PREFS_SETTINGS, android.content.Context.MODE_PRIVATE)
        val cur = savedFeedbackTokens.toMutableSet()
        cur.add(token.trim())
        prefs.edit().putString(KEY_FEEDBACK_TOKENS, cur.joinToString(",")).apply()
    }

    /**
     * 凭本地凭据查反馈详情与开发者回复。
     *
     * 返回带状态的结果（已回复 / 待回复 / 记录不存在 / 查询失败），
     * 界面据此区分展示，不再把「查询失败」误报成「暂无回复」。
     * 网络调用在 [LogUploader.fetchFeedbackReply] 内部已切到 IO 线程。
     */
    suspend fun fetchFeedbackReply(token: String): LogUploader.FeedbackReply =
        LogUploader.fetchFeedbackReply(app, token)

    /**
     * 调试项：测试日志收集端是否可达。服务端只做数据库连通性自检、不写入日志，
     * 所以可以反复点。
     *
     * @return 可直接展示的结果文案。
     */
    suspend fun testLogEndpoint(): String = withContext(Dispatchers.IO) {
        if (!LogUploader.isConfigured(app)) {
            return@withContext app.getString(R.string.log_upload_not_configured)
        }
        val error = LogUploader.ping(app)
        if (error == null) app.getString(R.string.log_test_ok)
        else app.getString(R.string.log_upload_fail, error)
    }

    companion object {

        /**
         * 「未经测试的载荷」开关的默认值：测试包（exp flavor）默认打开，
         * 其余包默认关闭（用户要在设置里自己开）。
         */
        val untestedPayloadsDefault: Boolean =
            BuildConfig.SERIES == "EXP" || BuildConfig.SERIES == "GAMMA"
        /** 上传来源标记，与统计口径对应（manual 不计入成功率）。 */
        const val SOURCE_AUTO = "auto"
        const val SOURCE_PROMPT = "prompt"
        const val SOURCE_MANUAL = "manual"

        const val MAX_LOG_LINES = 4000

        /** 持久化文件大小阈值（超过后裁剪到尾部 MAX_LOG_LINES 行） */
        private const val MAX_PERSIST_BYTES = 1L shl 20 // 1 MiB

        private val ANSI_ESCAPE = Regex("\u001B\\[[0-9;]*[a-zA-Z]")
        private val STAGE_PATTERN = Regex("^\\[([1-5])/5]")

        /** [+] / [-] 前缀行里视为总结性的内容 */
        private val SUMMARY_RAW_ANY = listOf(
            "attempt=", "preload supervisor", "slide-kaslr-ok",
            "umh result", "completed", "physrw-summary", "root=1", "root=0",
        )

        /** 其余行里的总结性关键词 */
        private val SUMMARY_KEYWORDS = listOf(
            "slide-kaslr-ok", "root umh result", "exploit completed",
            "retval=0 socket=1", "done=1 root=1", "uid=2000->0",
            "late-load", "exit=", "Permission denied", "失败", "成功", "错误",
        )
    }
}
