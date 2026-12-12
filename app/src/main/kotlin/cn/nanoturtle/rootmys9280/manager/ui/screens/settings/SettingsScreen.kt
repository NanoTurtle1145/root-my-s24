package cn.nanoturtle.rootmys9280.manager.ui.screens.settings

import android.content.Context
import android.widget.Toast
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.toggleable
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Notes
import androidx.compose.material.icons.automirrored.rounded.OpenInNew
import androidx.compose.material.icons.rounded.Bedtime
import androidx.compose.material.icons.rounded.Block
import androidx.compose.material.icons.rounded.BugReport
import androidx.compose.material.icons.rounded.CloudUpload
import androidx.compose.material.icons.rounded.Security
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.Feedback
import androidx.compose.material.icons.rounded.Fingerprint
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.LockOpen
import androidx.compose.material.icons.rounded.MenuBook
import androidx.compose.material.icons.rounded.Code
import androidx.compose.material.icons.rounded.Save
import androidx.compose.material.icons.rounded.SettingsRemote
import androidx.compose.material.icons.rounded.Update
import androidx.compose.material.icons.rounded.WarningAmber
import androidx.compose.material3.Card
import androidx.compose.material3.ButtonGroupDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.ListItem
import androidx.compose.material3.ListItemDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.ToggleButton
import androidx.compose.material3.LoadingIndicator
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import cn.nanoturtle.rootmys9280.manager.rootmy.RootViewModel
import cn.nanoturtle.rootmys9280.manager.BuildConfig
import cn.nanoturtle.rootmys9280.manager.R
import cn.nanoturtle.rootmys9280.manager.di.ServiceLocator
import cn.nanoturtle.rootmys9280.manager.rootmy.LogSharing
import cn.nanoturtle.rootmys9280.manager.rootmy.LogUploader
import cn.nanoturtle.rootmys9280.manager.rootmy.UpdateChecker
import cn.nanoturtle.rootmys9280.manager.rootmy.OnboardingPrefs
import cn.nanoturtle.rootmys9280.manager.ui.theme.VectorMono
import kotlinx.coroutines.launch

private const val PREFS_SETTINGS = "settings"
private const val KEY_AUTO_SCREEN_OFF = "auto_screen_off"
private const val KEY_BRIEF_LOG = "brief_log"
private const val KEY_AUTO_SAVE_LOG = "auto_save_log"
private const val KEY_RAW_LOG = "raw_log"
private const val KEY_ADB_WIRELESS_ENABLED = "adb_wireless_enabled"
private const val KEY_UNTESTED_PAYLOADS_ENABLED = "untested_payloads_enabled"
private const val KEY_DF_ENGINE_ENABLED = "df_engine_enabled"
private const val KEY_DISABLE_KSU_MODULES = "disable_ksu_modules"
private const val KEY_HIDE_SU_COMPAT = "hide_su_compat"
private const val KEY_DEBUG_MODE = "debug_mode"

/** 点版本号多少下开启调试模式 */
private const val DEBUG_TAPS = 7

/** 分组卡片里的行用透明容器色，避免 ListItem 在 Card 内再叠一层色块。 */
private val cardRowColors
    @Composable get() = ListItemDefaults.colors(containerColor = Color.Transparent)

/**
 * 设置页：运行（自动熄屏 / 日志模式）+ 关于（检查更新 / 项目主页）+ 版本信息。
 * 纯静态 UI，偏好直接读写 SharedPreferences("settings")，无需 ViewModel。
 */
@Composable
fun SettingsScreen(
    onOpenUrl: (String) -> Unit,
    onOpenFeedback: () -> Unit = {},
    onOpenPrivacy: () -> Unit = {},
) {
    val context = LocalContext.current
    val prefs =
        remember(context) {
            context.getSharedPreferences(PREFS_SETTINGS, Context.MODE_PRIVATE)
        }
    var autoScreenOff by remember {
        mutableStateOf(prefs.getBoolean(KEY_AUTO_SCREEN_OFF, true))
    }
    var briefLog by remember {
        mutableStateOf(prefs.getBoolean(KEY_BRIEF_LOG, false))
    }
    var autoSaveLog by remember {
        mutableStateOf(prefs.getBoolean(KEY_AUTO_SAVE_LOG, true))
    }
    var rawLog by remember {
        mutableStateOf(prefs.getBoolean(KEY_RAW_LOG, false))
    }
    var adbWirelessEnabled by remember {
        mutableStateOf(prefs.getBoolean(KEY_ADB_WIRELESS_ENABLED, false))
    }
    var untestedPayloadsEnabled by remember {
        mutableStateOf(prefs.getBoolean(
                    KEY_UNTESTED_PAYLOADS_ENABLED,
                    RootViewModel.untestedPayloadsDefault,
                ))
    }
    // DirtyFrag 引擎（alpha）：默认关闭，开启后跑 root 前会先做设备自检
    var dfEngineEnabled by remember {
        mutableStateOf(prefs.getBoolean(KEY_DF_ENGINE_ENABLED, false))
    }
    // late-load 前禁用已安装的 KernelSU 模块：默认关闭，用于规避冲突模块导致的自动重启
    // 设置分两页：常用 / 高级与诊断（提案：主页不超过一屏）
    var settingsTab by rememberSaveable { mutableStateOf(0) }

    var hideSuCompat by remember {
        mutableStateOf(prefs.getBoolean(KEY_HIDE_SU_COMPAT, false))
    }
    var disableKsuModules by remember {
        mutableStateOf(prefs.getBoolean(KEY_DISABLE_KSU_MODULES, false))
    }
    // 日志共享方式：引导页写过一次，这里读出来并在改动时回写。
    var logSharing by remember {
        mutableStateOf(OnboardingPrefs.logSharing(context))
    }
    // 更新检查：查云端清单 → 有新版本则弹窗 → 交给系统下载器 → 完成后拉起安装器
    var checkingUpdate by remember { mutableStateOf(false) }
    var updateError by remember { mutableStateOf<String?>(null) }
    var pendingRelease by remember { mutableStateOf<UpdateChecker.Release?>(null) }
    var downloadId by remember { mutableStateOf<Long?>(null) }
    val downloadingMsg = stringResource(R.string.update_downloading)
    // 点击回调里要拼文案，用配置感知的 Resources，避免 lint 的 LocalContextGetResourceValueCall
    val resources = androidx.compose.ui.platform.LocalResources.current
    val scope = rememberCoroutineScope()

    // 结算上一次下载：查真实状态 → 校验 sha256 → 通过才拉起安装器。
    // IO 放后台线程，安装回主线程（startActivity 必须在主线程）。
    suspend fun settleDownload(ctx: android.content.Context): String? {
        val done = kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) {
            UpdateChecker.consumeIfFinished(ctx)
        }
        return when (done) {
            is UpdateChecker.Completion.None -> null
            is UpdateChecker.Completion.Ready -> {
                UpdateChecker.install(ctx, done.id)
                ctx.getString(R.string.update_install_ready)
            }
            is UpdateChecker.Completion.ShaMismatch -> ctx.getString(R.string.update_sha_mismatch)
            is UpdateChecker.Completion.Failed ->
                ctx.getString(R.string.update_download_failed, done.code, done.hint)
        }
    }

    // 下载完成回调：系统下载器发 ACTION_DOWNLOAD_COMPLETE，拿到完成的那条就拉起安装
    DisposableEffect(downloadId) {
        val id = downloadId
        if (id == null) {
            onDispose {}
        } else {
            val receiver =
                object : android.content.BroadcastReceiver() {
                    override fun onReceive(ctx: android.content.Context, intent: android.content.Intent) {
                        val done = intent.getLongExtra(android.app.DownloadManager.EXTRA_DOWNLOAD_ID, -1L)
                        if (done == id) {
                            // 不再"收到广播就直接安装"：统一走结算（查真实状态 → 校验 sha256 → 再决定）
                            scope.launch { updateError = settleDownload(context) }
                        }
                    }
                }
            androidx.core.content.ContextCompat.registerReceiver(
                context,
                receiver,
                android.content.IntentFilter(android.app.DownloadManager.ACTION_DOWNLOAD_COMPLETE),
                androidx.core.content.ContextCompat.RECEIVER_EXPORTED,
            )
            onDispose { runCatching { context.unregisterReceiver(receiver) } }
        }
    }

    // 回到设置页先结算一次：完成广播只在页面存活时收得到（离开页面/挂后台就丢），
    // 而下载其实早就结束了 —— 这里补上"回来就查状态"的路径。
    LaunchedEffect(Unit) {
        val msg = settleDownload(context)
        if (msg != null) updateError = msg
        if (!UpdateChecker.hasPending(context)) downloadId = null
    }

    // 调试模式：点版本号七下开启（与 Android 开发者选项同一套习惯）
    var debugMode by remember { mutableStateOf(prefs.getBoolean(KEY_DEBUG_MODE, false)) }
    var versionTaps by remember { mutableIntStateOf(0) }
    val vm = ServiceLocator.rootViewModel
    // 文案在组合作用域取好，避免在点击回调里用 context.getString（配置变更时会拿到旧值）
    val rerunGuideMsg = stringResource(R.string.settings_debug_rerun_onboarding)
    val debugOnMsg = stringResource(R.string.settings_debug_on)
    val testingMsg = stringResource(R.string.settings_debug_testing)
    // 连点会快过重组，versionTaps 可能超过 DEBUG_TAPS；这里夹紧，提示不会出现负数
    val tapsRemaining = (DEBUG_TAPS - versionTaps).coerceAtLeast(0)
    val tapsLeftMsg = stringResource(R.string.settings_debug_taps_left, tapsRemaining)
    // 调试项的测试结果就地显示（不弹 Toast），所以放在状态里而不是 Toast 里
    var debugResult by remember { mutableStateOf<String?>(null) }
    var testing by remember { mutableStateOf(false) }
    // DirtyFrag 步骤 1（ESP 自收自发）的就地测试状态
    var dfResult by remember { mutableStateOf<String?>(null) }
    var dfTesting by remember { mutableStateOf(false) }

    pendingRelease?.let { latest ->
        androidx.compose.material3.AlertDialog(
            modifier = Modifier.widthIn(max = 320.dp),
            onDismissRequest = { pendingRelease = null },
            title = { Text(stringResource(R.string.update_new_title, latest.versionName)) },
            text = {
                Column {
                    Text(
                        stringResource(
                            R.string.update_new_body,
                            UpdateChecker.currentVersionName(context),
                            UpdateChecker.currentVersionCode(context),
                            latest.versionName,
                            latest.versionCode,
                        )
                    )
                    if (latest.notes.isNotBlank()) {
                        Spacer(Modifier.height(8.dp))
                        Text(latest.notes, style = MaterialTheme.typography.bodySmall)
                    }
                    Spacer(Modifier.height(8.dp))
                    Text(
                        stringResource(R.string.update_new_source, latest.url),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        // 优先自建服务器，失败再退 GitHub 镜像
                        val url = latest.url.ifBlank { latest.mirror }
                        val fileName = "RootMyS24-v${latest.versionName}-build${latest.versionCode}.apk"
                        runCatching {
                                // 目标文件名唯一化在 startDownload 内部做（固定名会撞
                                // ERROR_FILE_ALREADY_EXISTS，这是第二个 bug 的根因）
                                UpdateChecker.startDownload(context, url, fileName, latest.sha256)
                            }
                            .onSuccess {
                                downloadId = it
                                pendingRelease = null
                                updateError = downloadingMsg
                            }
                            .onFailure {
                                // 以前这里是 getOrElse { -1L }：入队失败被静默吞掉，
                                // 界面永远停在"下载中"，用户只能看到"点了没反应"
                                pendingRelease = null
                                updateError = resources.getString(
                                    R.string.update_download_failed_start,
                                    friendlyMessage(it),
                                )
                            }
                    },
                ) {
                    Text(stringResource(R.string.update_download_install))
                }
            },
            dismissButton = {
                TextButton(onClick = { pendingRelease = null }) {
                    Text(stringResource(R.string.update_later))
                }
            },
        )
    }

    LazyColumn(
        modifier =
            Modifier
                .fillMaxSize()
                .padding(horizontal = 16.dp),
    ) {
        item {
            cn.nanoturtle.rootmys9280.manager.ui.components.BannerHeader(
                title = stringResource(R.string.settings_screen_title),
                subtitle = stringResource(R.string.settings_screen_subtitle),
                modifier = Modifier.padding(top = 24.dp),
            )
        }

        item {
            // MD3E connected toggle: the checked tab morphs into a pill, and the pair shares one
            // container edge instead of reading as two unrelated chips.
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 6.dp),
                horizontalArrangement = Arrangement.spacedBy(2.dp),
            ) {
                ToggleButton(
                    checked = settingsTab == 0,
                    onCheckedChange = { checked -> if (checked) settingsTab = 0 },
                    shapes = ButtonGroupDefaults.connectedLeadingButtonShapes(),
                    contentPadding = PaddingValues(horizontal = 16.dp, vertical = 10.dp),
                ) {
                    Text(stringResource(R.string.settings_tab_common))
                }
                ToggleButton(
                    checked = settingsTab == 1,
                    onCheckedChange = { checked -> if (checked) settingsTab = 1 },
                    shapes = ButtonGroupDefaults.connectedTrailingButtonShapes(),
                    contentPadding = PaddingValues(horizontal = 16.dp, vertical = 10.dp),
                ) {
                    Text(stringResource(R.string.settings_tab_advanced))
                }
            }
        }

        if (settingsTab == 0) {
        item {
            SectionLabel(stringResource(R.string.settings_section_run))
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                GroupedRow(index = 0, count = 2) {
                    ListItem(
                        modifier =
                            Modifier.toggleable(
                                value = autoScreenOff,
                                role = Role.Switch,
                                onValueChange = { enabled ->
                                    autoScreenOff = enabled
                                    prefs.edit().putBoolean(KEY_AUTO_SCREEN_OFF, enabled).apply()
                                },
                            ),
                        leadingContent = { Icon(Icons.Rounded.Bedtime, contentDescription = null) },
                        supportingContent = { Text(stringResource(R.string.settings_auto_screen_off_summary)) },
                        trailingContent = { Switch(checked = autoScreenOff, onCheckedChange = null) },
                        colors = cardRowColors,
                    ) { Text(stringResource(R.string.settings_auto_screen_off)) }
                }
                GroupedRow(index = 1, count = 2) {
                    ListItem(
                        modifier =
                            Modifier.toggleable(
                                value = adbWirelessEnabled,
                                role = Role.Switch,
                                onValueChange = { enabled ->
                                    adbWirelessEnabled = enabled
                                    prefs.edit().putBoolean(KEY_ADB_WIRELESS_ENABLED, enabled).apply()
                                    runCatching {
                                        ServiceLocator.rootViewModel.setAdbWirelessEnabled(enabled)
                                    }
                                },
                            ),
                        leadingContent = { Icon(Icons.Rounded.SettingsRemote, contentDescription = null) },
                        supportingContent = { Text(stringResource(R.string.settings_adb_wireless_summary)) },
                        trailingContent = { Switch(checked = adbWirelessEnabled, onCheckedChange = null) },
                        colors = cardRowColors,
                    ) { Text(stringResource(R.string.settings_adb_wireless)) }
                }
            }
        }
        }

        if (settingsTab == 0) {
        item {
            SectionLabel(stringResource(R.string.settings_section_root_channel))
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                GroupedRow(index = 0, count = 2) {
                    ListItem(
                        modifier =
                            Modifier.clickable {
                                scope.launch {
                                    val (code, out) =
                                        ServiceLocator.rootViewModel.setSelinuxPermissive(true)
                                    val msg =
                                        if (code == 0) out.trim().ifEmpty { "Permissive" }
                                        else "失败($code): " + out.trim().takeLast(120)
                                    Toast.makeText(context, msg, Toast.LENGTH_LONG).show()
                                }
                            },
                        leadingContent = { Icon(Icons.Rounded.LockOpen, contentDescription = null) },
                        supportingContent = {
                            Text(stringResource(R.string.settings_selinux_permissive_summary))
                        },
                        colors = cardRowColors,
                    ) { Text(stringResource(R.string.settings_selinux_permissive)) }
                }
                GroupedRow(index = 1, count = 2) {
                    ListItem(
                        modifier =
                            Modifier.clickable {
                                scope.launch {
                                    val (code, out) =
                                        ServiceLocator.rootViewModel.setSelinuxPermissive(false)
                                    val msg =
                                        if (code == 0) out.trim().ifEmpty { "Enforcing" }
                                        else "失败($code): " + out.trim().takeLast(120)
                                    Toast.makeText(context, msg, Toast.LENGTH_LONG).show()
                                }
                            },
                        leadingContent = { Icon(Icons.Rounded.Lock, contentDescription = null) },
                        supportingContent = {
                            Text(stringResource(R.string.settings_selinux_enforcing_summary))
                        },
                        colors = cardRowColors,
                    ) { Text(stringResource(R.string.settings_selinux_enforcing)) }
                }
            }
        }
        }

        if (settingsTab == 1) {
        item {
            SectionLabel(stringResource(R.string.settings_section_log))
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                GroupedRow(index = 0, count = 3) {
                    ListItem(
                        modifier =
                            Modifier.toggleable(
                                value = briefLog,
                                role = Role.Switch,
                                onValueChange = { enabled ->
                                    briefLog = enabled
                                    prefs.edit().putBoolean(KEY_BRIEF_LOG, enabled).apply()
                                },
                            ),
                        leadingContent = { Icon(Icons.AutoMirrored.Rounded.Notes, contentDescription = null) },
                        supportingContent = { Text(stringResource(R.string.settings_brief_log_summary)) },
                        trailingContent = { Switch(checked = briefLog, onCheckedChange = null) },
                        colors = cardRowColors,
                    ) { Text(stringResource(R.string.settings_brief_log)) }
                }
                GroupedRow(index = 1, count = 3) {
                    ListItem(
                        modifier =
                            Modifier.toggleable(
                                value = autoSaveLog,
                                role = Role.Switch,
                                onValueChange = { enabled ->
                                    autoSaveLog = enabled
                                    prefs.edit().putBoolean(KEY_AUTO_SAVE_LOG, enabled).apply()
                                },
                            ),
                        leadingContent = { Icon(Icons.Rounded.Save, contentDescription = null) },
                        supportingContent = { Text(stringResource(R.string.settings_auto_save_log_summary)) },
                        trailingContent = { Switch(checked = autoSaveLog, onCheckedChange = null) },
                        colors = cardRowColors,
                    ) { Text(stringResource(R.string.settings_auto_save_log)) }
                }
                GroupedRow(index = 2, count = 3) {
                    ListItem(
                        modifier =
                            Modifier.toggleable(
                                value = rawLog,
                                role = Role.Switch,
                                onValueChange = { enabled ->
                                    rawLog = enabled
                                    prefs.edit().putBoolean(KEY_RAW_LOG, enabled).apply()
                                },
                            ),
                        leadingContent = { Icon(Icons.AutoMirrored.Rounded.Notes, contentDescription = null) },
                        supportingContent = { Text(stringResource(R.string.settings_raw_log_summary)) },
                        trailingContent = { Switch(checked = rawLog, onCheckedChange = null) },
                        colors = cardRowColors,
                    ) { Text(stringResource(R.string.settings_raw_log)) }
                }
            }
        }
        }

        if (settingsTab == 1) {
        item {
            SectionLabel(stringResource(R.string.settings_section_experimental))
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                GroupedRow(index = 0, count = 3) {
                    ListItem(
                        modifier =
                            Modifier.toggleable(
                                value = untestedPayloadsEnabled,
                                role = Role.Switch,
                                onValueChange = { enabled ->
                                    untestedPayloadsEnabled = enabled
                                    prefs.edit().putBoolean(KEY_UNTESTED_PAYLOADS_ENABLED, enabled).apply()
                                    runCatching {
                                        ServiceLocator.rootViewModel.setUntestedPayloadsEnabled(enabled)
                                    }
                                },
                            ),
                        leadingContent = { Icon(Icons.Rounded.WarningAmber, contentDescription = null) },
                        supportingContent = { Text(stringResource(R.string.settings_untested_payloads_summary)) },
                        trailingContent = { Switch(checked = untestedPayloadsEnabled, onCheckedChange = null) },
                        colors = cardRowColors,
                    ) { Text(stringResource(R.string.settings_untested_payloads)) }
                }
                GroupedRow(index = 1, count = 3) {
                    ListItem(
                        modifier =
                            Modifier.toggleable(
                                value = dfEngineEnabled,
                                role = Role.Switch,
                                onValueChange = { enabled ->
                                    dfEngineEnabled = enabled
                                    prefs.edit().putBoolean(KEY_DF_ENGINE_ENABLED, enabled).apply()
                                    runCatching {
                                        ServiceLocator.rootViewModel.setDfEngineEnabled(enabled)
                                    }
                                },
                            ),
                        leadingContent = { Icon(Icons.Rounded.Code, contentDescription = null) },
                        supportingContent = { Text(stringResource(R.string.settings_df_engine_summary)) },
                        trailingContent = { Switch(checked = dfEngineEnabled, onCheckedChange = null) },
                        colors = cardRowColors,
                    ) { Text(stringResource(R.string.settings_df_engine)) }
                }
                GroupedRow(index = 2, count = 3) {
                    ListItem(
                        modifier =
                            Modifier.toggleable(
                                value = disableKsuModules,
                                role = Role.Switch,
                                onValueChange = { enabled ->
                                    disableKsuModules = enabled
                                    prefs.edit().putBoolean(KEY_DISABLE_KSU_MODULES, enabled).apply()
                                    runCatching {
                                        ServiceLocator.rootViewModel.setDisableKsuModules(enabled)
                                    }
                                },
                            ),
                        leadingContent = { Icon(Icons.Rounded.Block, contentDescription = null) },
                        supportingContent = { Text(stringResource(R.string.settings_disable_ksu_modules_summary)) },
                        trailingContent = { Switch(checked = disableKsuModules, onCheckedChange = null) },
                        colors = cardRowColors,
                    ) { Text(stringResource(R.string.settings_disable_ksu_modules)) }
                }
                GroupedRow(index = 0, count = 1) {
                    ListItem(
                        modifier =
                            Modifier.toggleable(
                                value = hideSuCompat,
                                role = Role.Switch,
                                onValueChange = { enabled ->
                                    hideSuCompat = enabled
                                    prefs.edit().putBoolean(KEY_HIDE_SU_COMPAT, enabled).apply()
                                    runCatching {
                                        ServiceLocator.rootViewModel.setHideSuCompat(enabled)
                                    }
                                },
                            ),
                        leadingContent = { Icon(Icons.Rounded.Lock, contentDescription = null) },
                        supportingContent = { Text(stringResource(R.string.settings_hide_su_compat_summary)) },
                        trailingContent = { Switch(checked = hideSuCompat, onCheckedChange = null) },
                        colors = cardRowColors,
                    ) { Text(stringResource(R.string.settings_hide_su_compat)) }
                }
            }
        }
        }

        if (settingsTab == 1) {
        item {
            SectionLabel(stringResource(R.string.settings_section_about))
            // 大小圆角分组：2 行 —— 第一行上大圆角，最后一行下大圆角
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                GroupedRow(
                    index = 0,
                    count = 2,
                ) {
                    ListItem(
                        modifier =
                            Modifier.clickable {
                                // 查自建服务器的版本清单（比 GitHub 稳），有新版本就地下载安装
                                if (checkingUpdate) return@clickable
                                checkingUpdate = true
                                updateError = null
                                scope.launch {
                                    // rememberCoroutineScope 默认是主线程调度器，而 fetchLatest()
                                    // 是阻塞式 OkHttp —— 不切 IO 就会抛 NetworkOnMainThreadException
                                    // （这正是「检查更新」一直失败的根因）。
                                    runCatching {
                                        kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) {
                                            UpdateChecker.fetchLatest()
                                        }
                                    }
                                        .onSuccess { latest ->
                                            if (latest.versionCode >
                                                UpdateChecker.currentVersionCode(context)
                                            ) {
                                                pendingRelease = latest
                                            } else {
                                                updateError = resources.getString(
                                                    R.string.update_latest,
                                                    UpdateChecker.currentVersionName(context),
                                                )
                                            }
                                        }
                                        .onFailure {
                                            updateError = resources.getString(
                                                R.string.update_check_failed,
                                                friendlyMessage(it),
                                            )
                                        }
                                    checkingUpdate = false
                                }
                            },
                        leadingContent = { Icon(Icons.Rounded.Update, contentDescription = null) },
                        supportingContent = {
                            Text(
                                updateError
                                    ?: stringResource(R.string.settings_check_update_summary)
                            )
                        },
                        trailingContent = {
                            if (checkingUpdate) {
                                LoadingIndicator(modifier = Modifier.size(18.dp))
                            } else {
                                Icon(Icons.Rounded.Download, contentDescription = null)
                            }
                        },
                        colors = cardRowColors,
                    ) { Text(stringResource(R.string.settings_check_update)) }
                }
                GroupedRow(
                    index = 1,
                    count = 2,
                ) {
                    ListItem(
                        modifier =
                            Modifier.clickable {
                                onOpenUrl("https://github.com/NanoTurtle1145/root-my-s24")
                            },
                        leadingContent = { Icon(Icons.Rounded.Code, contentDescription = null) },
                        supportingContent = { Text(stringResource(R.string.settings_project_home_summary)) },
                        trailingContent = {
                            Icon(Icons.AutoMirrored.Rounded.OpenInNew, contentDescription = null)
                        },
                        colors = cardRowColors,
                    ) { Text(stringResource(R.string.settings_project_home)) }
                }
            }
        }
        }

        if (settingsTab == 1) {
        item {
            SectionLabel(stringResource(R.string.settings_section_feedback))
            GroupedRow(index = 0, count = 1) {
                ListItem(
                    modifier = Modifier.fillMaxWidth().clickable { onOpenFeedback() },
                    leadingContent = {
                        Icon(Icons.Rounded.Feedback, contentDescription = null)
                    },
                    supportingContent = { Text(stringResource(R.string.settings_feedback_summary)) },
                    colors = cardRowColors,
                ) { Text(stringResource(R.string.settings_feedback)) }
            }
        }
        }

        if (settingsTab == 0) {
        item {
            SectionLabel(stringResource(R.string.settings_section_privacy))
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                // 首次启动问过一次的选择，之后在这里随时能改。
                GroupedRow(index = 0, count = 3) {
                    Column(Modifier.padding(vertical = 12.dp)) {
                        ListItem(
                            leadingContent = {
                                Icon(Icons.Rounded.CloudUpload, contentDescription = null)
                            },
                            supportingContent = {
                                Text(stringResource(R.string.settings_log_sharing_summary))
                            },
                            colors = cardRowColors,
                        ) { Text(stringResource(R.string.settings_log_sharing)) }
                        LogSharing.entries.forEach { mode ->
                            LogSharingOption(
                                mode = mode,
                                selected = logSharing == mode,
                                onSelect = {
                                    logSharing = mode
                                    OnboardingPrefs.setLogSharing(context, mode)
                                },
                            )
                        }
                    }
                }
                // 隐私政策：渲染 assets 里的 privacy.md（与仓库 docs/PRIVACY.md 同一份）。
                GroupedRow(index = 1, count = 3) {
                    ListItem(
                        modifier = Modifier.clickable { onOpenPrivacy() },
                        leadingContent = {
                            Icon(Icons.Rounded.Security, contentDescription = null)
                        },
                        supportingContent = {
                            Text(stringResource(R.string.settings_privacy_policy_summary))
                        },
                        colors = cardRowColors,
                    ) { Text(stringResource(R.string.settings_privacy_policy)) }
                }

                // 安装标识：隐私政策里说「设置 → 隐私 能看到」，那它就得在这里，
                // 不能只藏在点版本号七下才出现的调试分区。
                GroupedRow(index = 2, count = 3) {
                    Column {
                        ListItem(
                            leadingContent = {
                                Icon(Icons.Rounded.Fingerprint, contentDescription = null)
                            },
                            supportingContent = {
                                Text(stringResource(R.string.settings_privacy_install_id_summary))
                            },
                            colors = cardRowColors,
                        ) { Text(stringResource(R.string.settings_privacy_install_id)) }
                        Text(
                            text = LogUploader.installId(context),
                            style = VectorMono,
                            modifier = Modifier.padding(start = 16.dp, end = 16.dp, bottom = 12.dp),
                        )
                    }
                }

            }
        }
        }

        // 隐私政策：渲染 assets 里的 privacy.md（与仓库 docs/PRIVACY.md 同一份）。

        // 调试分区只在「点版本号七下」之后出现，普通用户看不到这些危险/诊断入口。
        if (debugMode) {
            if (settingsTab == 1) {
            item {
                SectionLabel(stringResource(R.string.settings_section_debug))
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    GroupedRow(index = 0, count = 5) {
                        Column {
                            ListItem(
                                modifier =
                                    Modifier.clickable {
                                        if (testing) return@clickable
                                        // 结果就地显示，不弹 Toast：诊断信息要能停在那儿慢慢看，
                                        // Toast 一闪而过还得再点一次才能复现。
                                        testing = true
                                        debugResult = testingMsg
                                        scope.launch {
                                            debugResult = vm.testLogEndpoint()
                                            testing = false
                                        }
                                    },
                                leadingContent = {
                                    Icon(Icons.Rounded.CloudUpload, contentDescription = null)
                                },
                                supportingContent = {
                                    Text(LogUploader.endpoint(context), style = VectorMono)
                                },
                                colors = cardRowColors,
                            ) { Text(stringResource(R.string.settings_debug_test_db)) }
                            debugResult?.let { result ->
                                Text(
                                    text = result,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.padding(start = 16.dp, end = 16.dp, bottom = 12.dp),
                                )
                            }
                        }
                    }
                    GroupedRow(index = 1, count = 5) {
                        ListItem(
                            leadingContent = {
                                Icon(Icons.Rounded.Fingerprint, contentDescription = null)
                            },
                            supportingContent = {
                                Text(LogUploader.installId(context), style = VectorMono)
                            },
                            colors = cardRowColors,
                        ) { Text(stringResource(R.string.settings_debug_install_id)) }
                    }
                    GroupedRow(index = 2, count = 5) {
                        ListItem(
                            modifier =
                                Modifier.clickable {
                                    OnboardingPrefs.resetOnboarding(context)
                                    debugResult = rerunGuideMsg
                                },
                            leadingContent = {
                                Icon(Icons.Rounded.MenuBook, contentDescription = null)
                            },
                            colors = cardRowColors,
                        ) { Text(stringResource(R.string.settings_debug_rerun_onboarding)) }
                    }
                    GroupedRow(index = 3, count = 5) {
                        ListItem(
                            modifier =
                                Modifier.clickable {
                                    prefs.edit().putBoolean(KEY_DEBUG_MODE, false).apply()
                                    debugMode = false
                                },
                            leadingContent = {
                                Icon(Icons.Rounded.WarningAmber, contentDescription = null)
                            },
                            colors = cardRowColors,
                        ) { Text(stringResource(R.string.settings_debug_off)) }
                    }

                    GroupedRow(index = 4, count = 5) {
                        Column {
                            ListItem(
                                modifier =
                                    Modifier.clickable {
                                        if (dfTesting) return@clickable
                                        dfTesting = true
                                        dfResult = testingMsg
                                        scope.launch {
                                            val r =
                                                kotlinx.coroutines.withContext(
                                                    kotlinx.coroutines.Dispatchers.IO
                                                ) {
                                                    cn.nanoturtle.rootmys9280.manager.rootmy
                                                        .dirtyfrag.NativeDirtyFrag
                                                        .verifyPrimitive(context)
                                                }
                                            r.log.forEach { android.util.Log.i("NativeDirtyFrag", it) }
                                            dfResult =
                                                (if (r.ok) "\u2714 " else "\u2717 ") +
                                                    r.detail +
                                                    if (r.icvLen >= 0) " · ICV=${r.icvLen}B" else ""
                                            dfTesting = false
                                        }
                                    },
                                leadingContent = {
                                    Icon(Icons.Rounded.BugReport, contentDescription = null)
                                },
                                supportingContent = {
                                    Text(stringResource(R.string.settings_debug_df_esp_summary))
                                },
                                colors = cardRowColors,
                            ) { Text(stringResource(R.string.settings_debug_df_esp)) }
                            dfResult?.let { result ->
                                Text(
                                    text = result,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.padding(start = 16.dp, end = 16.dp, bottom = 12.dp),
                                )
                            }
                        }
                    }
                }
            }
            }
        }

        item {
            Column {
                Text(
                    text =
                        stringResource(
                            R.string.settings_version,
                            BuildConfig.VERSION_NAME,
                            BuildConfig.VERSION_CODE,
                        ),
                    style = VectorMono,
                    color =
                        if (debugMode) MaterialTheme.colorScheme.primary
                        else MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier =
                        Modifier.padding(top = 16.dp).clickable {
                            // 点七下开启调试模式；已开启后再点不再有作用（避免误关）
                            if (debugMode) return@clickable
                            versionTaps++
                            if (!debugMode && versionTaps >= DEBUG_TAPS) {
                                // commit() 而不是 apply()：这是用户刚做的选择，
                                // 紧接着进程被系统杀掉也不能丢
                                prefs.edit().putBoolean(KEY_DEBUG_MODE, true).commit()
                                debugMode = true
                                // 计数用完即归零：既不会残留成负数，再点也不会重复触发
                                versionTaps = 0
                            }
                        },
                )
                // 进度就地提示，同样不弹 Toast
                if (debugMode) {
                    Text(
                        text = debugOnMsg,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.padding(top = 4.dp),
                    )
                } else if (versionTaps > 0) {
                    Text(
                        text = tapsLeftMsg,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.padding(top = 4.dp),
                    )
                }
                Spacer(Modifier.height(24.dp))
            }
        }
    }
}

/** 设置页里的一个日志共享单选项（与首次引导页同一组文案）。 */
@Composable
private fun LogSharingOption(
    mode: LogSharing,
    selected: Boolean,
    onSelect: () -> Unit,
) {
    Row(
        modifier =
            Modifier
                .fillMaxWidth()
                .selectable(selected = selected, role = Role.RadioButton, onClick = onSelect)
                .padding(horizontal = 16.dp, vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        RadioButton(selected = selected, onClick = null)
        Spacer(Modifier.width(8.dp))
        Column(Modifier.weight(1f)) {
            Text(
                text =
                    stringResource(
                        cn.nanoturtle.rootmys9280.manager.ui.screens.onboarding.logSharingLabel(mode)
                    ),
                style = MaterialTheme.typography.bodyLarge,
            )
            Text(
                text =
                    stringResource(
                        cn.nanoturtle.rootmys9280.manager.ui.screens.onboarding
                            .logSharingDescription(mode)
                    ),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

/** 更新检查失败的提示文案：异常消息为空时给个兜底。 */
private fun friendlyMessage(t: Throwable): String =
    t.message?.takeIf { it.isNotBlank() } ?: t.javaClass.simpleName

/** 分组标题：与 Vector 各页的 section 标题一致的样式。 */
@Composable
private fun SectionLabel(title: String) {
    Text(
        text = title,
        style = MaterialTheme.typography.titleSmall,
        color = MaterialTheme.colorScheme.primary,
        modifier = Modifier.padding(top = 16.dp, bottom = 4.dp),
    )
}

/**
 * 大小圆角分组的行容器：组内第一行上大圆角、最后一行下大圆角、中间行上下收小。
 * 每行独立 Surface（surfaceContainer 底色），行间由调用方 spacing 分隔，不粘连。
 */
@Composable
private fun GroupedRow(
    index: Int,
    count: Int,
    content: @Composable () -> Unit,
) {
    val shape =
        RoundedCornerShape(
            topStart = if (index == 0) 20.dp else 4.dp,
            topEnd = if (index == 0) 20.dp else 4.dp,
            bottomStart = if (index == count - 1) 20.dp else 4.dp,
            bottomEnd = if (index == count - 1) 20.dp else 4.dp,
        )
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = shape,
        color = MaterialTheme.colorScheme.surfaceContainer,
    ) {
        content()
    }
}
