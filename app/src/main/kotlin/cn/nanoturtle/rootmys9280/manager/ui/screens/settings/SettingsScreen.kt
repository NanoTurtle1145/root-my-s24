package cn.nanoturtle.rootmys9280.manager.ui.screens.settings

import android.app.DownloadManager
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.util.Log
import android.widget.Toast
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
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
import androidx.compose.ui.platform.LocalResources
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import cn.nanoturtle.rootmys9280.manager.ui.theme.appSegmentedColors
import androidx.core.content.ContextCompat
import cn.nanoturtle.rootmys9280.manager.BuildConfig
import cn.nanoturtle.rootmys9280.manager.R
import cn.nanoturtle.rootmys9280.manager.di.ServiceLocator
import cn.nanoturtle.rootmys9280.manager.rootmy.LogSharing
import cn.nanoturtle.rootmys9280.manager.rootmy.LogUploader
import cn.nanoturtle.rootmys9280.manager.rootmy.OnboardingPrefs
import cn.nanoturtle.rootmys9280.manager.rootmy.RootViewModel
import cn.nanoturtle.rootmys9280.manager.rootmy.UpdateChecker
import cn.nanoturtle.rootmys9280.manager.rootmy.dirtyfrag.NativeDirtyFrag
import cn.nanoturtle.rootmys9280.manager.ui.screens.onboarding.logSharingDescription
import cn.nanoturtle.rootmys9280.manager.ui.screens.onboarding.logSharingLabel
import cn.nanoturtle.rootmys9280.manager.ui.theme.VectorMono
import kotlinx.collections.immutable.persistentListOf
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import ui.feice.mochi.basic.MochiActivityIndicator
import ui.feice.mochi.basic.MochiDialog
import ui.feice.mochi.basic.MochiDialogAction
import ui.feice.mochi.basic.MochiDialogActionRole
import ui.feice.mochi.basic.MochiSegmentedControl
import ui.feice.mochi.basic.MochiSwitch
import ui.feice.mochi.basic.Text
import ui.feice.mochi.icons.MochiLucideIcon
import ui.feice.mochi.list.MochiListLeadingStyle
import ui.feice.mochi.list.MochiListRow
import ui.feice.mochi.list.MochiListSection
import ui.feice.mochi.navigation.MochiLargeTitleScaffold
import ui.feice.mochi.shape.MochiRoundedRectangle
import ui.feice.mochi.theme.MochiTheme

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

private const val DEBUG_TAPS = 7

/**
 * 设置页（MochiUI 版）：使用 [MochiLargeTitleScaffold] + [MochiSegmentedControl] + [MochiListSection]。
 * 完整保留全部偏好键、更新检查、日志共享与七击调试模式逻辑。
 */
@Composable
fun SettingsScreen(
    onOpenUrl: (String) -> Unit,
    onOpenFeedback: () -> Unit = {},
    onOpenPrivacy: () -> Unit = {},
) {
    val context = LocalContext.current
    val prefs = remember(context) { context.getSharedPreferences(PREFS_SETTINGS, Context.MODE_PRIVATE) }
    var autoScreenOff by remember { mutableStateOf(prefs.getBoolean(KEY_AUTO_SCREEN_OFF, true)) }
    var briefLog by remember { mutableStateOf(prefs.getBoolean(KEY_BRIEF_LOG, false)) }
    var autoSaveLog by remember { mutableStateOf(prefs.getBoolean(KEY_AUTO_SAVE_LOG, true)) }
    var rawLog by remember { mutableStateOf(prefs.getBoolean(KEY_RAW_LOG, false)) }
    var adbWirelessEnabled by remember {
        mutableStateOf(prefs.getBoolean(KEY_ADB_WIRELESS_ENABLED, false))
    }
    var untestedPayloadsEnabled by remember {
        mutableStateOf(
            prefs.getBoolean(KEY_UNTESTED_PAYLOADS_ENABLED, RootViewModel.untestedPayloadsDefault)
        )
    }
    var dfEngineEnabled by remember { mutableStateOf(prefs.getBoolean(KEY_DF_ENGINE_ENABLED, false)) }
    var settingsTab by rememberSaveable { mutableIntStateOf(0) }
    var hideSuCompat by remember { mutableStateOf(prefs.getBoolean(KEY_HIDE_SU_COMPAT, false)) }
    var disableKsuModules by remember {
        mutableStateOf(prefs.getBoolean(KEY_DISABLE_KSU_MODULES, false))
    }
    var logSharing by remember { mutableStateOf(OnboardingPrefs.logSharing(context)) }
    var checkingUpdate by remember { mutableStateOf(false) }
    var updateError by remember { mutableStateOf<String?>(null) }
    var pendingRelease by remember { mutableStateOf<UpdateChecker.Release?>(null) }
    var downloadId by remember { mutableStateOf<Long?>(null) }
    val downloadingMsg = stringResource(R.string.update_downloading)
    val resources = LocalResources.current
    val scope = rememberCoroutineScope()

    suspend fun settleDownload(ctx: Context): String? {
        val done = withContext(Dispatchers.IO) { UpdateChecker.consumeIfFinished(ctx) }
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

    DisposableEffect(downloadId) {
        val id = downloadId
        if (id == null) {
            onDispose {}
        } else {
            val receiver =
                object : BroadcastReceiver() {
                    override fun onReceive(ctx: Context, intent: Intent) {
                        val done = intent.getLongExtra(DownloadManager.EXTRA_DOWNLOAD_ID, -1L)
                        if (done == id) {
                            scope.launch { updateError = settleDownload(context) }
                        }
                    }
                }
            ContextCompat.registerReceiver(
                context,
                receiver,
                IntentFilter(DownloadManager.ACTION_DOWNLOAD_COMPLETE),
                ContextCompat.RECEIVER_EXPORTED,
            )
            onDispose { runCatching { context.unregisterReceiver(receiver) } }
        }
    }

    LaunchedEffect(Unit) {
        val msg = settleDownload(context)
        if (msg != null) updateError = msg
        if (!UpdateChecker.hasPending(context)) downloadId = null
    }

    var debugMode by remember { mutableStateOf(prefs.getBoolean(KEY_DEBUG_MODE, false)) }
    var versionTaps by remember { mutableIntStateOf(0) }
    val vm = ServiceLocator.rootViewModel
    val rerunGuideMsg = stringResource(R.string.settings_debug_rerun_onboarding)
    val debugOnMsg = stringResource(R.string.settings_debug_on)
    val testingMsg = stringResource(R.string.settings_debug_testing)
    val tapsRemaining = (DEBUG_TAPS - versionTaps).coerceAtLeast(0)
    val tapsLeftMsg = stringResource(R.string.settings_debug_taps_left, tapsRemaining)
    var debugResult by remember { mutableStateOf<String?>(null) }
    var testing by remember { mutableStateOf(false) }
    var dfResult by remember { mutableStateOf<String?>(null) }
    var dfTesting by remember { mutableStateOf(false) }

    pendingRelease?.let { latest ->
        val bodyText = buildString {
            append(
                stringResource(
                    R.string.update_new_body,
                    UpdateChecker.currentVersionName(context),
                    UpdateChecker.currentVersionCode(context),
                    latest.versionName,
                    latest.versionCode,
                )
            )
            if (latest.notes.isNotBlank()) {
                append("\n\n")
                append(latest.notes)
            }
            append("\n\n")
            append(stringResource(R.string.update_new_source, latest.url))
        }
        MochiDialog(
            visible = true,
            onDismissRequest = { pendingRelease = null },
            title = stringResource(R.string.update_new_title, latest.versionName),
            message = bodyText,
            icon = {
                MochiLucideIcon("download", size = 28.dp, tint = MochiTheme.colorScheme.primary)
            },
            actions =
                persistentListOf(
                    MochiDialogAction(
                        label = stringResource(R.string.update_later),
                        role = MochiDialogActionRole.Cancel,
                        onClick = { pendingRelease = null },
                    ),
                    MochiDialogAction(
                        label = stringResource(R.string.update_download_install),
                        role = MochiDialogActionRole.Primary,
                        onClick = {
                            val url = latest.url.ifBlank { latest.mirror }
                            val fileName =
                                "RootMyS24-v${latest.versionName}-build${latest.versionCode}.apk"
                            runCatching {
                                    UpdateChecker.startDownload(context, url, fileName, latest.sha256)
                                }
                                .onSuccess {
                                    downloadId = it
                                    pendingRelease = null
                                    updateError = downloadingMsg
                                }
                                .onFailure {
                                    pendingRelease = null
                                    updateError =
                                        resources.getString(
                                            R.string.update_download_failed_start,
                                            friendlyMessage(it),
                                        )
                                }
                        },
                    ),
                ),
        )
    }

    MochiLargeTitleScaffold(
        title = stringResource(R.string.settings_screen_title),
        subtitle = stringResource(R.string.settings_screen_subtitle),
    ) {
        MochiSegmentedControl(
            selectedIndex = settingsTab,
            onSelect = { settingsTab = it },
            items =
                persistentListOf(
                    stringResource(R.string.settings_tab_common),
                    stringResource(R.string.settings_tab_advanced),
                ),
            colors = appSegmentedColors(),
            modifier = Modifier.fillMaxWidth(),
        )

        if (settingsTab == 0) {
            MochiListSection(header = stringResource(R.string.settings_section_run)) {
                MochiListRow(
                    title = stringResource(R.string.settings_auto_screen_off),
                    subtitle = stringResource(R.string.settings_auto_screen_off_summary),
                    leading = {
                        SettingsTileIcon("moon", MochiTheme.colorScheme.secondary, MochiTheme.colorScheme.onSecondary)
                    },
                    leadingStyle = MochiListLeadingStyle.Tile,
                    trailing = {
                        MochiSwitch(
                            checked = autoScreenOff,
                            onCheckedChange = { enabled ->
                                autoScreenOff = enabled
                                prefs.edit().putBoolean(KEY_AUTO_SCREEN_OFF, enabled).apply()
                            },
                        )
                    },
                    onClick = {
                        val next = !autoScreenOff
                        autoScreenOff = next
                        prefs.edit().putBoolean(KEY_AUTO_SCREEN_OFF, next).apply()
                    },
                )
                MochiListRow(
                    title = stringResource(R.string.settings_adb_wireless),
                    subtitle = stringResource(R.string.settings_adb_wireless_summary),
                    leading = {
                        SettingsTileIcon("wifi", MochiTheme.colorScheme.primary, MochiTheme.colorScheme.onPrimary)
                    },
                    leadingStyle = MochiListLeadingStyle.Tile,
                    trailing = {
                        MochiSwitch(
                            checked = adbWirelessEnabled,
                            onCheckedChange = { enabled ->
                                adbWirelessEnabled = enabled
                                prefs.edit().putBoolean(KEY_ADB_WIRELESS_ENABLED, enabled).apply()
                                runCatching { vm.setAdbWirelessEnabled(enabled) }
                            },
                        )
                    },
                    onClick = {
                        val next = !adbWirelessEnabled
                        adbWirelessEnabled = next
                        prefs.edit().putBoolean(KEY_ADB_WIRELESS_ENABLED, next).apply()
                        runCatching { vm.setAdbWirelessEnabled(next) }
                    },
                )
            }

            MochiListSection(header = stringResource(R.string.settings_section_root_channel)) {
                MochiListRow(
                    title = stringResource(R.string.settings_selinux_permissive),
                    subtitle = stringResource(R.string.settings_selinux_permissive_summary),
                    leading = {
                        SettingsTileIcon("lock-open", MochiTheme.colorScheme.tertiary, MochiTheme.colorScheme.onTertiary)
                    },
                    leadingStyle = MochiListLeadingStyle.Tile,
                    chevron = true,
                    onClick = {
                        scope.launch {
                            val (code, out) = vm.setSelinuxPermissive(true)
                            val msg =
                                if (code == 0) out.trim().ifEmpty { "Permissive" }
                                else "失败($code): " + out.trim().takeLast(120)
                            Toast.makeText(context, msg, Toast.LENGTH_LONG).show()
                        }
                    },
                )
                MochiListRow(
                    title = stringResource(R.string.settings_selinux_enforcing),
                    subtitle = stringResource(R.string.settings_selinux_enforcing_summary),
                    leading = {
                        SettingsTileIcon("lock", MochiTheme.colorScheme.primary, MochiTheme.colorScheme.onPrimary)
                    },
                    leadingStyle = MochiListLeadingStyle.Tile,
                    chevron = true,
                    onClick = {
                        scope.launch {
                            val (code, out) = vm.setSelinuxPermissive(false)
                            val msg =
                                if (code == 0) out.trim().ifEmpty { "Enforcing" }
                                else "失败($code): " + out.trim().takeLast(120)
                            Toast.makeText(context, msg, Toast.LENGTH_LONG).show()
                        }
                    },
                )
            }

            MochiListSection(
                header = stringResource(R.string.settings_section_privacy),
                footer = stringResource(R.string.settings_privacy_install_id_summary),
            ) {
                MochiListRow(
                    title = stringResource(R.string.settings_log_sharing),
                    subtitle = stringResource(R.string.settings_log_sharing_summary),
                    leading = {
                        SettingsTileIcon("cloud-upload", MochiTheme.colorScheme.primary, MochiTheme.colorScheme.onPrimary)
                    },
                    leadingStyle = MochiListLeadingStyle.Tile,
                )
                LogSharing.entries.forEach { mode ->
                    MochiListRow(
                        title = stringResource(logSharingLabel(mode)),
                        subtitle = stringResource(logSharingDescription(mode)),
                        checked = logSharing == mode,
                        onClick = {
                            logSharing = mode
                            OnboardingPrefs.setLogSharing(context, mode)
                        },
                    )
                }
                MochiListRow(
                    title = stringResource(R.string.settings_privacy_policy),
                    subtitle = stringResource(R.string.settings_privacy_policy_summary),
                    leading = {
                        SettingsTileIcon("shield-check", MochiTheme.colorScheme.secondary, MochiTheme.colorScheme.onSecondary)
                    },
                    leadingStyle = MochiListLeadingStyle.Tile,
                    chevron = true,
                    onClick = onOpenPrivacy,
                )
                MochiListRow(
                    title = stringResource(R.string.settings_privacy_install_id),
                    subtitle = LogUploader.installId(context),
                    leading = {
                        SettingsTileIcon("shield", MochiTheme.colorScheme.surfaceContainerHighest, MochiTheme.colorScheme.onSurfaceVariant)
                    },
                    leadingStyle = MochiListLeadingStyle.Tile,
                )
            }
        } else {
            MochiListSection(header = stringResource(R.string.settings_section_log)) {
                MochiListRow(
                    title = stringResource(R.string.settings_brief_log),
                    subtitle = stringResource(R.string.settings_brief_log_summary),
                    leading = {
                        SettingsTileIcon("file-text", MochiTheme.colorScheme.primary, MochiTheme.colorScheme.onPrimary)
                    },
                    leadingStyle = MochiListLeadingStyle.Tile,
                    trailing = {
                        MochiSwitch(
                            checked = briefLog,
                            onCheckedChange = { enabled ->
                                briefLog = enabled
                                prefs.edit().putBoolean(KEY_BRIEF_LOG, enabled).apply()
                            },
                        )
                    },
                    onClick = {
                        val next = !briefLog
                        briefLog = next
                        prefs.edit().putBoolean(KEY_BRIEF_LOG, next).apply()
                    },
                )
                MochiListRow(
                    title = stringResource(R.string.settings_auto_save_log),
                    subtitle = stringResource(R.string.settings_auto_save_log_summary),
                    leading = {
                        SettingsTileIcon("save", MochiTheme.colorScheme.secondary, MochiTheme.colorScheme.onSecondary)
                    },
                    leadingStyle = MochiListLeadingStyle.Tile,
                    trailing = {
                        MochiSwitch(
                            checked = autoSaveLog,
                            onCheckedChange = { enabled ->
                                autoSaveLog = enabled
                                prefs.edit().putBoolean(KEY_AUTO_SAVE_LOG, enabled).apply()
                            },
                        )
                    },
                    onClick = {
                        val next = !autoSaveLog
                        autoSaveLog = next
                        prefs.edit().putBoolean(KEY_AUTO_SAVE_LOG, next).apply()
                    },
                )
                MochiListRow(
                    title = stringResource(R.string.settings_raw_log),
                    subtitle = stringResource(R.string.settings_raw_log_summary),
                    leading = {
                        SettingsTileIcon("scroll-text", MochiTheme.colorScheme.tertiary, MochiTheme.colorScheme.onTertiary)
                    },
                    leadingStyle = MochiListLeadingStyle.Tile,
                    trailing = {
                        MochiSwitch(
                            checked = rawLog,
                            onCheckedChange = { enabled ->
                                rawLog = enabled
                                prefs.edit().putBoolean(KEY_RAW_LOG, enabled).apply()
                            },
                        )
                    },
                    onClick = {
                        val next = !rawLog
                        rawLog = next
                        prefs.edit().putBoolean(KEY_RAW_LOG, next).apply()
                    },
                )
            }

            MochiListSection(header = stringResource(R.string.settings_section_experimental)) {
                MochiListRow(
                    title = stringResource(R.string.settings_untested_payloads),
                    subtitle = stringResource(R.string.settings_untested_payloads_summary),
                    leading = {
                        SettingsTileIcon("zap", MochiTheme.colorScheme.tertiary, MochiTheme.colorScheme.onTertiary)
                    },
                    leadingStyle = MochiListLeadingStyle.Tile,
                    trailing = {
                        MochiSwitch(
                            checked = untestedPayloadsEnabled,
                            onCheckedChange = { enabled ->
                                untestedPayloadsEnabled = enabled
                                prefs.edit().putBoolean(KEY_UNTESTED_PAYLOADS_ENABLED, enabled).apply()
                                runCatching { vm.setUntestedPayloadsEnabled(enabled) }
                            },
                        )
                    },
                    onClick = {
                        val next = !untestedPayloadsEnabled
                        untestedPayloadsEnabled = next
                        prefs.edit().putBoolean(KEY_UNTESTED_PAYLOADS_ENABLED, next).apply()
                        runCatching { vm.setUntestedPayloadsEnabled(next) }
                    },
                )
                MochiListRow(
                    title = stringResource(R.string.settings_df_engine),
                    subtitle = stringResource(R.string.settings_df_engine_summary),
                    leading = {
                        SettingsTileIcon("code", MochiTheme.colorScheme.secondary, MochiTheme.colorScheme.onSecondary)
                    },
                    leadingStyle = MochiListLeadingStyle.Tile,
                    trailing = {
                        MochiSwitch(
                            checked = dfEngineEnabled,
                            onCheckedChange = { enabled ->
                                dfEngineEnabled = enabled
                                prefs.edit().putBoolean(KEY_DF_ENGINE_ENABLED, enabled).apply()
                                runCatching { vm.setDfEngineEnabled(enabled) }
                            },
                        )
                    },
                    onClick = {
                        val next = !dfEngineEnabled
                        dfEngineEnabled = next
                        prefs.edit().putBoolean(KEY_DF_ENGINE_ENABLED, next).apply()
                        runCatching { vm.setDfEngineEnabled(next) }
                    },
                )
                MochiListRow(
                    title = stringResource(R.string.settings_disable_ksu_modules),
                    subtitle = stringResource(R.string.settings_disable_ksu_modules_summary),
                    leading = {
                        SettingsTileIcon("circle-x", MochiTheme.colorScheme.error, MochiTheme.colorScheme.onError)
                    },
                    leadingStyle = MochiListLeadingStyle.Tile,
                    trailing = {
                        MochiSwitch(
                            checked = disableKsuModules,
                            onCheckedChange = { enabled ->
                                disableKsuModules = enabled
                                prefs.edit().putBoolean(KEY_DISABLE_KSU_MODULES, enabled).apply()
                                runCatching { vm.setDisableKsuModules(enabled) }
                            },
                        )
                    },
                    onClick = {
                        val next = !disableKsuModules
                        disableKsuModules = next
                        prefs.edit().putBoolean(KEY_DISABLE_KSU_MODULES, next).apply()
                        runCatching { vm.setDisableKsuModules(next) }
                    },
                )
                MochiListRow(
                    title = stringResource(R.string.settings_hide_su_compat),
                    subtitle = stringResource(R.string.settings_hide_su_compat_summary),
                    leading = {
                        SettingsTileIcon("lock", MochiTheme.colorScheme.primary, MochiTheme.colorScheme.onPrimary)
                    },
                    leadingStyle = MochiListLeadingStyle.Tile,
                    trailing = {
                        MochiSwitch(
                            checked = hideSuCompat,
                            onCheckedChange = { enabled ->
                                hideSuCompat = enabled
                                prefs.edit().putBoolean(KEY_HIDE_SU_COMPAT, enabled).apply()
                                runCatching { vm.setHideSuCompat(enabled) }
                            },
                        )
                    },
                    onClick = {
                        val next = !hideSuCompat
                        hideSuCompat = next
                        prefs.edit().putBoolean(KEY_HIDE_SU_COMPAT, next).apply()
                        runCatching { vm.setHideSuCompat(next) }
                    },
                )
            }

            MochiListSection(header = stringResource(R.string.settings_section_about)) {
                MochiListRow(
                    title = stringResource(R.string.settings_check_update),
                    subtitle = updateError ?: stringResource(R.string.settings_check_update_summary),
                    leading = {
                        SettingsTileIcon("refresh-cw", MochiTheme.colorScheme.primary, MochiTheme.colorScheme.onPrimary)
                    },
                    leadingStyle = MochiListLeadingStyle.Tile,
                    trailing = {
                        if (checkingUpdate) {
                            MochiActivityIndicator(size = 18.dp)
                        } else {
                            MochiLucideIcon("download", size = 18.dp, tint = MochiTheme.colorScheme.onSurfaceVariant)
                        }
                    },
                    onClick = {
                        if (checkingUpdate) return@MochiListRow
                        checkingUpdate = true
                        updateError = null
                        scope.launch {
                            runCatching {
                                    withContext(Dispatchers.IO) { UpdateChecker.fetchLatest() }
                                }
                                .onSuccess { latest ->
                                    if (latest.versionCode > UpdateChecker.currentVersionCode(context)) {
                                        pendingRelease = latest
                                    } else {
                                        updateError =
                                            resources.getString(
                                                R.string.update_latest,
                                                UpdateChecker.currentVersionName(context),
                                            )
                                    }
                                }
                                .onFailure {
                                    updateError =
                                        resources.getString(
                                            R.string.update_check_failed,
                                            friendlyMessage(it),
                                        )
                                }
                            checkingUpdate = false
                        }
                    },
                )
                MochiListRow(
                    title = stringResource(R.string.settings_project_home),
                    subtitle = stringResource(R.string.settings_project_home_summary),
                    leading = {
                        SettingsTileIcon("globe", MochiTheme.colorScheme.secondary, MochiTheme.colorScheme.onSecondary)
                    },
                    leadingStyle = MochiListLeadingStyle.Tile,
                    chevron = true,
                    onClick = { onOpenUrl("https://github.com/NanoTurtle1145/root-my-s24") },
                )
            }

            MochiListSection(header = stringResource(R.string.settings_section_feedback)) {
                MochiListRow(
                    title = stringResource(R.string.settings_feedback),
                    subtitle = stringResource(R.string.settings_feedback_summary),
                    leading = {
                        SettingsTileIcon("message-square", MochiTheme.colorScheme.tertiary, MochiTheme.colorScheme.onTertiary)
                    },
                    leadingStyle = MochiListLeadingStyle.Tile,
                    chevron = true,
                    onClick = onOpenFeedback,
                )
            }

            if (debugMode) {
                MochiListSection(header = stringResource(R.string.settings_section_debug)) {
                    MochiListRow(
                        title = stringResource(R.string.settings_debug_test_db),
                        subtitle = debugResult ?: LogUploader.endpoint(context),
                        leading = {
                            SettingsTileIcon("cloud-upload", MochiTheme.colorScheme.primary, MochiTheme.colorScheme.onPrimary)
                        },
                        leadingStyle = MochiListLeadingStyle.Tile,
                        loading = testing,
                        onClick = {
                            if (testing) return@MochiListRow
                            testing = true
                            debugResult = testingMsg
                            scope.launch {
                                debugResult = vm.testLogEndpoint()
                                testing = false
                            }
                        },
                    )
                    MochiListRow(
                        title = stringResource(R.string.settings_debug_install_id),
                        subtitle = LogUploader.installId(context),
                        leading = {
                            SettingsTileIcon("info", MochiTheme.colorScheme.surfaceContainerHighest, MochiTheme.colorScheme.onSurfaceVariant)
                        },
                        leadingStyle = MochiListLeadingStyle.Tile,
                    )
                    MochiListRow(
                        title = stringResource(R.string.settings_debug_rerun_onboarding),
                        leading = {
                            SettingsTileIcon("book-open", MochiTheme.colorScheme.secondary, MochiTheme.colorScheme.onSecondary)
                        },
                        leadingStyle = MochiListLeadingStyle.Tile,
                        onClick = {
                            OnboardingPrefs.resetOnboarding(context)
                            debugResult = rerunGuideMsg
                        },
                    )
                    MochiListRow(
                        title = stringResource(R.string.settings_debug_off),
                        destructive = true,
                        leading = {
                            SettingsTileIcon("circle-x", MochiTheme.colorScheme.error, MochiTheme.colorScheme.onError)
                        },
                        leadingStyle = MochiListLeadingStyle.Tile,
                        onClick = {
                            prefs.edit().putBoolean(KEY_DEBUG_MODE, false).apply()
                            debugMode = false
                        },
                    )
                    MochiListRow(
                        title = stringResource(R.string.settings_debug_df_esp),
                        subtitle = dfResult ?: stringResource(R.string.settings_debug_df_esp_summary),
                        leading = {
                            SettingsTileIcon("bug", MochiTheme.colorScheme.tertiary, MochiTheme.colorScheme.onTertiary)
                        },
                        leadingStyle = MochiListLeadingStyle.Tile,
                        loading = dfTesting,
                        onClick = {
                            if (dfTesting) return@MochiListRow
                            dfTesting = true
                            dfResult = testingMsg
                            scope.launch {
                                val r =
                                    withContext(Dispatchers.IO) {
                                        NativeDirtyFrag.verifyPrimitive(context)
                                    }
                                r.log.forEach { Log.i("NativeDirtyFrag", it) }
                                dfResult =
                                    (if (r.ok) "\u2714 " else "\u2717 ") +
                                        r.detail +
                                        if (r.icvLen >= 0) " · ICV=${r.icvLen}B" else ""
                                dfTesting = false
                            }
                        },
                    )
                }
            }
        }

        Column(modifier = Modifier.fillMaxWidth().padding(horizontal = 4.dp)) {
            Text(
                text =
                    stringResource(
                        R.string.settings_version,
                        BuildConfig.VERSION_NAME,
                        BuildConfig.VERSION_CODE,
                    ),
                style = VectorMono,
                color =
                    if (debugMode) MochiTheme.colorScheme.primary
                    else MochiTheme.colorScheme.onSurfaceVariant,
                modifier =
                    Modifier.clickable {
                        if (debugMode) return@clickable
                        versionTaps++
                        if (!debugMode && versionTaps >= DEBUG_TAPS) {
                            prefs.edit().putBoolean(KEY_DEBUG_MODE, true).commit()
                            debugMode = true
                            versionTaps = 0
                        }
                    },
            )
            if (debugMode) {
                Spacer(Modifier.height(4.dp))
                Text(
                    text = debugOnMsg,
                    style = MochiTheme.textStyles.footnote,
                    color = MochiTheme.colorScheme.primary,
                )
            } else if (versionTaps > 0) {
                Spacer(Modifier.height(4.dp))
                Text(
                    text = tapsLeftMsg,
                    style = MochiTheme.textStyles.footnote,
                    color = MochiTheme.colorScheme.primary,
                )
            }
        }
    }
}

@Composable
private fun SettingsTileIcon(name: String, container: Color, tint: Color) {
    Box(
        modifier = Modifier.size(28.dp).background(container, MochiRoundedRectangle(8.dp)),
        contentAlignment = Alignment.Center,
    ) {
        MochiLucideIcon(name = name, size = 16.dp, tint = tint)
    }
}

private fun friendlyMessage(t: Throwable): String =
    t.message?.takeIf { it.isNotBlank() } ?: t.javaClass.simpleName
