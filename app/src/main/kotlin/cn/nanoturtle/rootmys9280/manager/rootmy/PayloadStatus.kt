package cn.nanoturtle.rootmys9280.manager.rootmy

import android.content.Context
import java.util.concurrent.TimeUnit
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import okhttp3.OkHttpClient
import okhttp3.Request
import org.json.JSONObject

/**
 * 载荷的在线 **KSU 驱动清单 / 远程资产**（`rms24_api/payloads.php`）。
 *
 * 注意：**载荷的「已实测」状态只写在本地代码里**（`FirmwareVersion.tested`）；
 * 服务端返回的 `tested` / `note` / 成功率字段一律忽略，App 也不会把测试状态
 * 上传或回填到服务端。
 *
 * 与公告（[Announcer]）同一条设计红线：服务端只能"建议"。这里下发的一切都只用于
 * 显示与选择，`asset` 必须命中 APK 内真实存在的资产名（[validate] 校验），
 * 否则丢弃——服务端被注入也不能让 App 去加载一个不存在/外来的驱动。
 */
object PayloadStatus {

    private const val TAG = "PayloadStatus"
    private const val ENDPOINT = "https://blog.nanoturtle.cn/rms24_api/payloads.php"
    private const val PREFS = "payload_status"
    private const val KEY_JSON = "json"
    private const val KEY_AT = "fetched_at"
    private const val KEY_SCHEMA = "schema"

    /**
     * 缓存契约版本。**改服务端字段时把它 +1**：否则已装 App 会继续用旧缓存，
     * 新字段（例如 `version` / `devices`）要等 TTL 到期才生效——上线当天就是这种坑。
     */
    private const val SCHEMA = 3

    /** 缓存有效期：6 小时。过期只影响"是否重新拉取"，不影响可用性。 */
    const val TTL_MS = 6 * 60 * 60 * 1000L

    /** KSU 驱动的一个可选版本。 */
    data class KsuOption(
        /** APK assets 里的资产名（如 `ksud-dzh3-32601`）。 */
        val asset: String,
        /** 展示名（如 `3.3.0`）；选项行会拼成 `KSU: 3.3.0`。 */
        val label: String,
        /** `stable` / `candidate` / `legacy`，仅用于展示与排序。 */
        val state: String,
        /**
         * 版本号（`3.2.5` / `3.3.0`）。选择是**按版本**记的，不是按资产名——
         * 同一个版本在不同固件上对应不同资产（国行是 ksud-selected，CZB2 是另一个）。
         */
        val version: String = "",
        /**
         * 该版本适用的设备构建码（如 `["*DZH3"]`）；空 = 不限。
         *
         * 内核模块的 vermagic 必须与设备内核逐字节一致，3.3.0 目前只有 DZH3 一份，
         * 所以这个限制由服务端下发而不是写死在 App 里。
         */
        val devices: List<String> = emptyList(),
        /**
         * 在线下载地址。非空表示该资产**不在 APK 里**，需按需从远端下载（如未测试资产
         * 放在 GitHub Release）；为空表示沿用 APK 内置 assets。
         */
        val url: String = "",
        /** 下载后的 sha256 校验值（十六进制，小写，无前缀）。空 = 不校验。 */
        val sha256: String = "",
    ) {
        val isStable: Boolean get() = state.equals("stable", ignoreCase = true)

        /** 本机是否适用。构建码未知时一律视为适用（判据不足就不打扰用户）。 */
        fun appliesTo(deviceBuildTag: String): Boolean {
            if (devices.isEmpty()) return true
            val tag = deviceBuildTag.trim().uppercase()
            if (tag.isEmpty() || tag == "UNKNOWN") return true
            return devices.any { raw ->
                val pat = raw.trim().uppercase()
                if (pat.isEmpty()) return@any false
                if (pat.startsWith("*")) {
                    tag.takeLast(pat.removePrefix("*").length) == pat.removePrefix("*")
                } else {
                    tag == pat
                }
            }
        }
    }

    /** 单个固化条目（固件载荷）的在线状态。 */
    data class Entry(
        /** 与 [RootViewModel.FirmwareVersion.name] 对应。 */
        val key: String,
        /** 服务端的「已实测」结论；null = 服务端没表态，沿用 APK 内置值。 */
        val tested: Boolean?,
        /** 补充说明（例如"静态审计通过、真机验证中"）。 */
        val note: String,
        /** 最近窗口内的成功次数（来自 run_logs）。 */
        val ok: Int,
        /** 最近窗口内的失败次数。 */
        val fail: Int,
        /** 最近一次成功时间（`yyyy-MM-dd`），空串表示没有。 */
        val lastOk: String,
        /** 该固件可用的 KSU 驱动版本，**首个为推荐**。 */
        val ksu: List<KsuOption>,
    ) {
        val reports: Int get() = ok + fail
        val rateText: String
            get() = if (reports <= 0) "" else "$ok/$reports"
    }

    data class Snapshot(
        val entries: Map<String, Entry> = emptyMap(),
        val fetchedAt: Long = 0L,
        /** true = 当前是本地缓存的结论（可能已过期或根本没拉到过）。 */
        val fromCache: Boolean = true,
    )

    private val client: OkHttpClient by lazy {
        OkHttpClient.Builder()
            .connectTimeout(8, TimeUnit.SECONDS)
            .readTimeout(10, TimeUnit.SECONDS)
            .build()
    }

    private val _snapshot = MutableStateFlow(Snapshot())

    /** 当前状态；UI 直接 collect 这个（entries 为空 = 没有在线结论，走内置默认）。 */
    val snapshot: StateFlow<Snapshot> = _snapshot.asStateFlow()

    private fun prefs(context: Context) =
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)

    /**
     * 解析服务端 JSON。
     *
     * 只接受 `entries.<key>.ksu[].asset` 里形如 `assets/ksud-*` 的资产名，
     * 其余字段缺失一律用中性默认值——服务端少给字段不等于客户端要崩。
     */
    fun parse(body: String): Map<String, Entry> {
        val json = JSONObject(body)
        if (!json.optBoolean("ok", true)) return emptyMap()
        val obj = json.optJSONObject("entries") ?: return emptyMap()
        val out = LinkedHashMap<String, Entry>()
        val keys = obj.keys()
        while (keys.hasNext()) {
            val key = keys.next()
            val o = obj.optJSONObject(key) ?: continue
            if (key.isBlank()) continue
            val ksu = ArrayList<KsuOption>()
            o.optJSONArray("ksu")?.let { arr ->
                for (i in 0 until arr.length()) {
                    val item = arr.optJSONObject(i) ?: continue
                    val asset = item.optString("asset").trim()
                    // 资产名白名单形状校验：必须是本 App 的 ksud 资产，避免服务端被注入后
                    // 让客户端去加载任意名字的东西
                    if (!asset.matches(Regex("^ksud-[A-Za-z0-9._-]{1,60}$"))) continue
                    val devices = ArrayList<String>()
                    item.optJSONArray("devices")?.let { arr ->
                        for (j in 0 until arr.length()) {
                            arr.optString(j).trim().takeIf { it.isNotEmpty() }?.let { devices += it }
                        }
                    }
                    ksu += KsuOption(
                        asset = asset,
                        label = item.optString("label").trim().ifBlank { asset },
                        state = item.optString("state").trim().ifBlank { "candidate" },
                        version = item.optString("version").trim(),
                        devices = devices,
                        url = item.optString("url").trim(),
                        sha256 = item.optString("sha256").trim().lowercase(),
                    )
                }
            }
            // 服务端的 tested / note / ok / fail / lastOk 不再采信：实测状态只认本地
            // 代码（FirmwareVersion.tested）。
            out[key] = Entry(
                key = key,
                tested = null,
                note = "",
                ok = 0,
                fail = 0,
                lastOk = "",
                ksu = ksu.distinctBy { it.asset },
            )
        }
        return out
    }

    /** 读本地缓存（不联网）。 */
    fun cached(context: Context): Snapshot {
        val p = prefs(context)
        if (p.getInt(KEY_SCHEMA, 0) != SCHEMA) {
            // 契约已变：旧缓存里的字段不可信，直接当没有缓存
            android.util.Log.i(TAG, "cache schema outdated, will refetch")
            return Snapshot()
        }
        val body = p.getString(KEY_JSON, null) ?: return Snapshot()
        val at = p.getLong(KEY_AT, 0L)
        return runCatching { Snapshot(parse(body), at, fromCache = true) }
            .getOrElse {
                android.util.Log.w(TAG, "cached parse failed: $it")
                Snapshot()
            }
    }

    /** 阻塞拉取并写入缓存；失败抛异常，由 [load] 兜住。 */
    private fun fetchAndStore(context: Context): Snapshot {
        // 双保险：load() 已挡了一层，这里再挡一次，避免将来被别处直接调用。
        if (!BuildOrigin.isOfficial(context)) error("third_party_build")
        // 带上本机 versionCode：服务端据此过滤「本 App 还没有的资产」。
        // 没有这个参数时服务端无法分辨客户端新旧，曾因此把 ksud-dzf2-32601
        // 这类新资产下发给旧版 App，旧版 assets 里没有它 → 推送失败。
        val vc = runCatching {
            val info = context.packageManager.getPackageInfo(context.packageName, 0)
            if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.P)
                info.longVersionCode
            else @Suppress("DEPRECATION") info.versionCode.toLong()
        }.getOrDefault(0L)

        val request =
            Request.Builder()
                .url("$ENDPOINT?vc=$vc")
                .header("User-Agent", "RootMyS24-payloads")
                .build()
        client.newCall(request).execute().use { response ->
            if (!response.isSuccessful) error("HTTP ${response.code}")
            val body = response.body?.string().orEmpty()
            val parsed = parse(body)
            if (parsed.isEmpty()) error("empty_payloads")
            val now = System.currentTimeMillis()
            prefs(context)
                .edit()
                .putString(KEY_JSON, body)
                .putLong(KEY_AT, now)
                .putInt(KEY_SCHEMA, SCHEMA)
                .apply()
            android.util.Log.i(TAG, "refreshed: ${parsed.size} entries")
            return Snapshot(parsed, now, fromCache = false)
        }
    }

    /**
     * 先给缓存的结论，再按需刷新。
     *
     * 调用方负责放在 IO 线程；任何异常都吞掉——机型页照常用内置默认值工作。
     */
    fun load(context: Context, force: Boolean = false): Snapshot {
        // 非官方构建：完全不使用在线载荷清单，一律走 App 内置值。
        //
        // 原因有两层：
        //  1. 这份清单是按官方内置资产（ksud-*）写的。fork 若自带自制载荷，
        //     服务端下发的资产名在它包里根本不存在，只会互相打架。
        //  2. 在线清单里的 tested / KSU 分配是官方机型的实测结论，套到别人
        //     改过的构建上没有意义。
        //
        // 顺带也避免 fork 版本继续对官方服务器产生请求。
        if (!BuildOrigin.isOfficial(context)) return Snapshot()

        val cache = cached(context)
        // 先发布缓存，UI 立刻有内容可显示
        if (cache.entries.isNotEmpty()) _snapshot.value = cache
        val stale = System.currentTimeMillis() - cache.fetchedAt > TTL_MS
        if (!force && cache.entries.isNotEmpty() && !stale) return cache
        return runCatching { fetchAndStore(context) }
            .onSuccess { _snapshot.value = it }
            .getOrElse {
                android.util.Log.w(TAG, "refresh failed: $it")
                cache
            }
    }

    /** 测试用：清掉缓存。 */
    fun clear(context: Context) {
        prefs(context).edit().clear().apply()
        _snapshot.value = Snapshot()
    }
}
