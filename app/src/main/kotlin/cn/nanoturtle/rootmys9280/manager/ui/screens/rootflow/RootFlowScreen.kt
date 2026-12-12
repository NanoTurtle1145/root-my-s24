package cn.nanoturtle.rootmys9280.manager.ui.screens.rootflow

import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.core.Animatable
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.LoadingIndicator
import androidx.compose.material3.MaterialShapes
import androidx.graphics.shapes.Morph
import androidx.compose.runtime.Composable
import cn.nanoturtle.rootmys9280.manager.ui.navigation.LocalNavigator
import cn.nanoturtle.rootmys9280.manager.ui.navigation.TopLevelRoute
import cn.nanoturtle.rootmys9280.manager.rootmy.Announcer
import cn.nanoturtle.rootmys9280.manager.ui.components.AnnouncerCard
import cn.nanoturtle.rootmys9280.manager.ui.components.MorphShape
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.app.NotificationManagerCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import cn.nanoturtle.rootmys9280.manager.R
import cn.nanoturtle.rootmys9280.manager.di.ServiceLocator
import cn.nanoturtle.rootmys9280.manager.rootmy.AdbPairingFlow
import cn.nanoturtle.rootmys9280.manager.rootmy.AdbWirelessController
import cn.nanoturtle.rootmys9280.manager.rootmy.RootViewModel
import cn.nanoturtle.rootmys9280.manager.ui.components.VectorAmbienceSettings
import cn.nanoturtle.rootmys9280.ui.StatusHeader
import cn.nanoturtle.rootmys9280.ui.StatusTone
import cn.nanoturtle.rootmys9280.ui.ambience.AmbienceKind
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

/**
 * 免解锁 Root tab 页（Material3 版）：
 * 开始按钮 + 设置卡（自动熄屏/KNOX/导出日志）+ 运行日志（详细/粗略）。
 */
@Composable
fun RootFlowScreen(
    vm: RootViewModel = ServiceLocator.rootViewModel,
    onGoAbout: (() -> Unit)? = null,
    onOpenFirmwareSelect: (() -> Unit)? = null,
    onOpenAnnouncements: (() -> Unit)? = null,
) {
    val state by vm.state.collectAsStateWithLifecycle()
    RootFlowContent(
        vm = vm,
        state = state,
        firmwareVersion = vm.firmwareVersionState.collectAsStateWithLifecycle().value,
        onGoAbout = onGoAbout,
        onOpenFirmwareSelect = onOpenFirmwareSelect,
        onOpenAnnouncements = onOpenAnnouncements,
    )
}

@Composable
private fun RootFlowContent(
    vm: RootViewModel,
    state: RootViewModel.UiState,
    firmwareVersion: RootViewModel.FirmwareVersion,
    modifier: Modifier = Modifier,
    onGoAbout: (() -> Unit)? = null,
    onOpenFirmwareSelect: (() -> Unit)? = null,
    onOpenAnnouncements: (() -> Unit)? = null,
) {
    // 公告（announcer）：服务端下发文案，客户端只渲染白名单动作 —— 见 Announcer 顶部约束。
    // 拉取失败/无公告都当成"没有"，绝不阻塞主页。
    val announcerContext = LocalContext.current
    var announcements by remember { mutableStateOf<List<Announcer.Item>>(emptyList()) }
    // 入口按"服务端还有没有公告"显示，卡片按"未关闭"显示 → 全关掉也不丢入口
    var hasAnyAnnouncement by remember { mutableStateOf(false) }
    LaunchedEffect(Unit) {
        val feed = withContext(Dispatchers.IO) { Announcer.feed(announcerContext) }
        announcements = feed.fresh
        hasAnyAnnouncement = feed.all.isNotEmpty()
    }

    // 一开始跑就直接跳到日志页：主页不再放日志，进度统一在日志页看
    val navigator = LocalNavigator.current
    LaunchedEffect(state.busy) {
        if (state.busy) navigator.switchTo(TopLevelRoute.Logs)
    }

    var exportResult by remember { mutableStateOf<String?>(null) }
    var showAppearance by remember { mutableStateOf(false) }
    var showLanguage by remember { mutableStateOf(false) }
    // 点状态徽章 → 查看 KernelSU 状态详情（驱动/late-load/ksud/proc/sys/su 探针结果）
    var showKsuDetail by remember { mutableStateOf(false) }
    var donationMilestone by remember { mutableIntStateOf(0) }
    // 「每次询问」模式下运行结束后是否弹上传提示
    val uploadPrompt by vm.uploadPrompt.collectAsStateWithLifecycle()
    // 载荷与固件构建不匹配的确认提示（非 null 即弹窗）
    val buildMismatch by vm.buildMismatch.collectAsStateWithLifecycle()
    // Root 过程中 Shizuku 消失：引导改用无线调试直连
    val shizukuLost by vm.shizukuLost.collectAsStateWithLifecycle()
    val scope = rememberCoroutineScope()
    val context = androidx.compose.ui.platform.LocalContext.current
    val listState = rememberLazyListState()

    // 捐赠里程碑事件：达到 10/25/50/75/100… 次 root 成功时弹出一次
    LaunchedEffect(Unit) {
        vm.donationEvent.collect { count -> donationMilestone = count }
    }

    // 轮询检测 KSU 驱动状态：root 流程可能在页面打开后完成，
    // 单次检测会漏掉。每 2 秒刷新一次，驱动一加载就显示"已激活"。
    LaunchedEffect(Unit) {
        // 自动申请 Shizuku 权限（未授权时弹系统授权框，幂等）
        vm.ensureShizukuPermission()
        vm.refreshKsuStatus()
        vm.refreshKnox()
        while (true) {
            delay(2_000)
            vm.refreshKsuStatus()
        }
    }


    if (showAppearance) {
        cn.nanoturtle.rootmys9280.manager.ui.components.HomeAppearanceSheet(
            onDismiss = { showAppearance = false },
        )
    }
    if (showLanguage) {
        cn.nanoturtle.rootmys9280.ui.locale.LanguageSheet(
            controller = cn.nanoturtle.rootmys9280.manager.di.VectorLocaleController,
            onDismiss = { showLanguage = false },
        )
    }
    if (showKsuDetail) {
        AlertDialog(
            modifier = Modifier.widthIn(max = 320.dp),
            onDismissRequest = { showKsuDetail = false },
            title = { Text(stringResource(R.string.ksu_detail_title)) },
            text = {
                Text(
                    state.ksuDetail.ifBlank { stringResource(R.string.ksu_detail_unknown) },
                    style = MaterialTheme.typography.bodySmall,
                )
            },
            confirmButton = {
                TextButton(onClick = { showKsuDetail = false }) {
                    Text(stringResource(R.string.ksu_detail_close))
                }
            },
        )
    }

    if (donationMilestone > 0) {
        AlertDialog(
            modifier = Modifier.widthIn(max = 320.dp),
            onDismissRequest = { donationMilestone = 0 },
            title = {
                Text(stringResource(R.string.donation_title))
            },
            text = {
                Text(
                    stringResource(
                        R.string.donation_body,
                        donationMilestone,
                    ),
                )
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        donationMilestone = 0
                        onGoAbout?.invoke()
                    },
                ) {
                    Text(stringResource(R.string.donation_go_about))
                }
            },
            dismissButton = {
                TextButton(onClick = { donationMilestone = 0 }) {
                    Text(stringResource(R.string.donation_later))
                }
            },
        )
    }

    // 构建不匹配：先问一句再跑，避免拿另一个构建的载荷白跑几十轮
    buildMismatch?.let { message ->
        AlertDialog(
            modifier = Modifier.widthIn(max = 320.dp),
            onDismissRequest = { vm.dismissBuildMismatch() },
            title = { Text(stringResource(R.string.rootflow_build_mismatch_title)) },
            text = { Text(message) },
            confirmButton = {
                TextButton(onClick = { vm.confirmStartAnyway() }) {
                    Text(stringResource(R.string.rootflow_build_mismatch_continue))
                }
            },
            dismissButton = {
                TextButton(onClick = { vm.dismissBuildMismatch() }) {
                    Text(stringResource(R.string.rootflow_build_mismatch_cancel))
                }
            },
        )
    }

    // Shizuku 被系统回收：给出可执行的出路，而不是让用户反复点开始
    if (shizukuLost) {
        AlertDialog(
            modifier = Modifier.widthIn(max = 320.dp),
            onDismissRequest = { vm.dismissShizukuLost() },
            title = { Text(stringResource(R.string.rootflow_shizuku_lost_title)) },
            text = { Text(stringResource(R.string.rootflow_shizuku_lost_body)) },
            confirmButton = {
                TextButton(onClick = { vm.switchToAdbWireless() }) {
                    Text(stringResource(R.string.rootflow_shizuku_lost_switch))
                }
            },
            dismissButton = {
                TextButton(onClick = { vm.dismissShizukuLost() }) {
                    Text(stringResource(R.string.rootflow_shizuku_lost_later))
                }
            },
        )
    }

    // 「每次询问」模式：一轮运行结束后弹一次提示，用户决定这次传不传。
    // 上传在后台协程里做，结果用 Toast 告诉用户，不阻塞界面。
    if (uploadPrompt) {
        AlertDialog(
            modifier = Modifier.widthIn(max = 320.dp),
            onDismissRequest = { vm.dismissUploadPrompt() },
            title = { Text(stringResource(R.string.log_upload_prompt_title)) },
            text = { Text(stringResource(R.string.log_upload_prompt_body)) },
            confirmButton = {
                TextButton(
                    onClick = {
                        vm.dismissUploadPrompt()
                        scope.launch {
                            val result = vm.uploadLog(RootViewModel.SOURCE_PROMPT)
                            android.widget.Toast.makeText(
                                    context,
                                    result,
                                    android.widget.Toast.LENGTH_LONG,
                                )
                                .show()
                        }
                    },
                ) {
                    Text(stringResource(R.string.logs_upload))
                }
            },
            dismissButton = {
                TextButton(onClick = { vm.dismissUploadPrompt() }) {
                    Text(stringResource(R.string.log_upload_skip))
                }
            },
        )
    }

    LazyColumn(
        state = listState,
        modifier = modifier
            .fillMaxSize(),
    ) {
        item {
            // Vector 同款完整状态 banner：动态背景 + 品牌 + 状态徽章（呼吸动画）+ 详情行。
            // 全出血：延伸到屏幕两端，无水平内边距。
            val ambienceKey by ServiceLocator.settings.headerAmbience.collectAsStateWithLifecycle()
            // 状态分四档（2026-10 口径）：
            //   rooted      —— 驱动可用：late-load（越狱）模式下驱动 live 即视为可用，
            //                  root 由 KernelSU 管理器按 App 授权，不要求 shell su；
            //                  常规 LKM 下仍要求 su 能拿到 uid=0
            //   ksuZombie   —— /proc/modules 有 kernelsu 残留但驱动实际不工作（late-load 失败）
            //   ksuLoaded   —— 驱动在内核里但不满足 rooted 条件（常规 LKM 且 su 不可用）
            //   都不是      —— 未激活
            // 各值都在 refreshKsuStatus() 里实测得出；点徽章可看详情。
            val tone: StatusTone =
                when {
                    state.busy -> StatusTone.Neutral
                    state.ksuZombie -> StatusTone.Error
                    state.rooted -> StatusTone.Active
                    state.ksuLoaded -> StatusTone.Neutral
                    else -> StatusTone.Error
                }
            val statusWord =
                when {
                    state.busy -> stringResource(R.string.status_checking)
                    state.ksuZombie -> stringResource(R.string.status_driver_stale)
                    state.rooted && state.ksuLateLoad ->
                        stringResource(R.string.status_active_lateload)
                    state.rooted -> stringResource(R.string.status_active)
                    state.ksuLoaded -> stringResource(R.string.status_driver_only)
                    else -> stringResource(R.string.status_inactive)
                }
            StatusHeader(
                brand = "RootMyS24",
                statusWord = statusWord,
                tone = tone,
                ambience = AmbienceKind.from(ambienceKey),
                ambienceSettings = VectorAmbienceSettings,
                onOpenStatus = { showKsuDetail = true },
                detail = { contentColor ->
                    Text(
                        text = state.knoxState.ifBlank { stringResource(R.string.rootflow_detail_fallback) },
                        style = MaterialTheme.typography.bodyMedium,
                        color = contentColor,
                    )
                },
                appearanceLabel = stringResource(R.string.appearance_title),
                onOpenAppearance = { showAppearance = true },
                languageLabel = stringResource(R.string.language_title),
                onOpenLanguage = { showLanguage = true },
            )
        }

        if (hasAnyAnnouncement || announcements.isNotEmpty()) {
            item {
                AnnouncerCard(
                    items = announcements,
                    onOpenAll = onOpenAnnouncements,
                    // 主页持久显示；点任意一条 → 进公告详情页看全文
                    onOpenItem = { onOpenAnnouncements?.invoke() },
                    // 叉叉：关掉这一条（本地记住 id）。区块入口不随之为空而消失
                    onDismiss = { item ->
                        announcements = announcements.filterNot { it.id == item.id }
                        Announcer.dismiss(announcerContext, item.id)
                    },
                    onOpenLink = { url ->
                        // url 已在 Announcer.safeLink 里过了一遍 http/https 白名单，
                        // 这里再包 runCatching：设备上没有浏览器也不该崩。
                        runCatching {
                            announcerContext.startActivity(
                                android.content.Intent(
                                    android.content.Intent.ACTION_VIEW,
                                    android.net.Uri.parse(url),
                                )
                            )
                        }
                    },
                    onAction = { item ->
                        when (item.action) {
                            // 白名单动作：只认这里列出的，未知动作什么都不做
                            Announcer.Action.OPEN_ABOUT -> onGoAbout?.invoke()
                            Announcer.Action.DISMISS -> {
                                announcements = announcements.filterNot { it.id == item.id }
                                Announcer.dismiss(announcerContext, item.id)
                            }
                            else -> Unit
                        }
                    },
                )
            }
        }

        item {
            // 固件卡：卡片序列第一张 —— 上方大圆角，下方有授权卡 → 下圆角收小
            Card(
                modifier = Modifier
                    .padding(start = 16.dp, end = 16.dp, top = 16.dp)
                    .fillMaxWidth(),
                shape = RoundedCornerShape(topStart = 20.dp, topEnd = 20.dp, bottomStart = 4.dp, bottomEnd = 4.dp),
            ) {
                Column(Modifier.padding(16.dp)) {
                    // 目标系统版本选择（入口卡片 → 独立选择 Activity）
                    Text(
                        text = stringResource(R.string.rootflow_firmware_label),
                        style = MaterialTheme.typography.labelLarge,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    Spacer(Modifier.height(4.dp))
                    // 当前选择的版本摘要，点击进入独立选择页
                    val selectedVersion = firmwareVersion
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable(enabled = !state.busy) { onOpenFirmwareSelect?.invoke() }
                            .padding(vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        androidx.compose.material3.RadioButton(
                            selected = true,
                            onClick = { onOpenFirmwareSelect?.invoke() },
                            enabled = !state.busy,
                        )
                        Column(Modifier.weight(1f)) {
                            Text(
                                text = "${selectedVersion.region.label} · ${selectedVersion.label}",
                                style = MaterialTheme.typography.bodyLarge,
                            )
                            Text(
                                text = stringResource(
                                    R.string.rootflow_firmware_device,
                                    selectedVersion.device,
                                ),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                            Text(
                                text = stringResource(
                                    R.string.rootflow_firmware_range,
                                    selectedVersion.range,
                                ),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                        Spacer(Modifier.width(8.dp))
                        Text(
                            text = stringResource(R.string.rootflow_firmware_change),
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.primary,
                        )
                    }
                    Spacer(Modifier.height(8.dp))
                    Text(
                        text = stringResource(R.string.rootflow_firmware_hint, vm.payloadLabelFor(selectedVersion)),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    Spacer(Modifier.height(8.dp))
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        androidx.compose.material3.Button(
                            onClick = { vm.start() },
                            enabled = !state.busy,
                            colors = ButtonDefaults.buttonColors(
                                containerColor = MaterialTheme.colorScheme.primary,
                            ),
                        ) {
                            if (!state.busy) {
                                Icon(
                                    Icons.Rounded.PlayArrow,
                                    contentDescription = null,
                                    modifier = Modifier.width(18.dp).height(18.dp),
                                )
                                Spacer(Modifier.width(6.dp))
                            }
                            Text(
                                if (state.busy) {
                                    stringResource(R.string.rootflow_running)
                                } else {
                                    stringResource(R.string.rootflow_start)
                                },
                            )
                        }
                        Spacer(Modifier.width(12.dp))
                        if (state.busy) {
                            LoadingIndicator(modifier = Modifier.size(20.dp))
                        }
                        if (state.rooted) {
                            // MD3E: morph is applied to a SQUARE icon chip only — Morph polygons are
                            // normalised to a unit square, so stretching one across a wide text
                            // pill distorts the cookie into a wavy strip. The chip keeps its aspect
                            // ratio; the pill around it uses the expressive shape token.
                            val morph =
                                remember {
                                    Morph(MaterialShapes.Circle, MaterialShapes.Cookie9Sided)
                                }
                            val progress = remember { Animatable(0f) }
                            val spatial = MaterialTheme.motionScheme.defaultSpatialSpec<Float>()
                            LaunchedEffect(state.rooted) {
                                progress.animateTo(1f, spatial)
                            }
                            val chipShape =
                                remember(morph) { MorphShape(morph) { progress.value } }
                            Surface(
                                shape = MaterialTheme.shapes.extraLarge,
                                color = MaterialTheme.colorScheme.primaryContainer,
                                contentColor = MaterialTheme.colorScheme.onPrimaryContainer,
                            ) {
                                Row(
                                    modifier =
                                        Modifier.padding(
                                            horizontal = 12.dp,
                                            vertical = 6.dp,
                                        ),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                ) {
                                    Surface(
                                        shape = chipShape,
                                        color = MaterialTheme.colorScheme.primary,
                                        contentColor = MaterialTheme.colorScheme.onPrimary,
                                        modifier = Modifier.size(22.dp),
                                    ) {
                                        Box(contentAlignment = Alignment.Center) {
                                            Icon(
                                                Icons.Rounded.Check,
                                                contentDescription = null,
                                                modifier = Modifier.size(14.dp),
                                            )
                                        }
                                    }
                                    Text(
                                        stringResource(R.string.rootflow_done),
                                        style = MaterialTheme.typography.labelMedium,
                                    )
                                }
                            }
                        }
                    }
                    Spacer(Modifier.height(8.dp))
                    Text(
                        text = stringResource(R.string.rootflow_screen_off_hint),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
        }

        item {
            // 授权卡：序列中间 —— 上下圆角都收小（上方固件卡、下方设置卡）
            AuthCard(
                vm = vm,
                state = state,
                modifier = Modifier.padding(start = 16.dp, end = 16.dp),
            )
        }

        item {
            // 设置卡：序列倒数第二 —— 上圆角收小，下方日志标题 → 下圆角也收小
            SettingsCard(
                vm = vm,
                state = state,
                exportResult = exportResult,
                onExport = {
                    scope.launch { exportResult = vm.dumpLog() }
                },
                onExportResultShown = { exportResult = null },
                modifier = Modifier.padding(start = 16.dp, end = 16.dp),
            )
        }

        item {
            Spacer(Modifier.height(24.dp))
        }
    }
}

@Composable
private fun AuthCard(
    vm: RootViewModel,
    state: RootViewModel.UiState,
    modifier: Modifier = Modifier,
) {
    val scope = rememberCoroutineScope()
    val context = LocalContext.current
    // 预先读取静态资源字符串（在 composable 内可随配置变化自动更新）
    val noNotificationPermissionText = stringResource(R.string.notification_adb_pairing_no_permission)
    val method = vm.authMethod
    // 无线调试授权是否启用（设置页开关，默认关闭）：关闭时主页不显示任何无线调试控件
    val adbEnabled by vm.adbWirelessEnabled.collectAsStateWithLifecycle()
    val effectiveMethod = if (adbEnabled) method else RootViewModel.AuthMethod.SHIZUKU
    var host by remember { mutableStateOf("") }
    var port by remember { mutableStateOf("") }
    var pairPort by remember { mutableStateOf("") }
    var pairCode by remember { mutableStateOf("") }
    var connecting by remember { mutableStateOf(false) }
    var pairing by remember { mutableStateOf(false) }
    var paired by remember { mutableStateOf(false) }
    var pairError by remember { mutableStateOf<String?>(null) }
    // Android 13+ 通知权限：拒绝后再次点击会直接进系统设置
    val requestNotificationPermissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (granted) {
            val err = vm.startAdbPairingNotification(context)
            if (err != null) pairError = err
        } else {
            pairError = noNotificationPermissionText
        }
    }

    Card(
        modifier = modifier.padding(top = 8.dp).fillMaxWidth(),
        shape = RoundedCornerShape(4.dp),
    ) {
        Column(Modifier.padding(horizontal = 16.dp)) {
            Text(
                text = stringResource(R.string.rootflow_auth_label),
                style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(top = 10.dp),
            )

            // 授权方式选择：Shizuku / 无线调试（无线调试仅在设置页开启后显示）
            Row(
                modifier = Modifier.fillMaxWidth().padding(vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = stringResource(R.string.rootflow_auth_shizuku),
                    style = MaterialTheme.typography.bodyLarge,
                    modifier = Modifier
                        .weight(1f)
                        .clickable(enabled = !state.busy) {
                            vm.setAuthMethod(RootViewModel.AuthMethod.SHIZUKU)
                            pairError = null
                        },
                )
                androidx.compose.material3.RadioButton(
                    selected = effectiveMethod == RootViewModel.AuthMethod.SHIZUKU,
                    onClick = {
                        vm.setAuthMethod(RootViewModel.AuthMethod.SHIZUKU)
                        pairError = null
                    },
                    enabled = !state.busy,
                )
            }
            if (adbEnabled) {
                Row(
                    modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = stringResource(R.string.rootflow_auth_adb),
                        style = MaterialTheme.typography.bodyLarge,
                        modifier = Modifier
                            .weight(1f)
                            .clickable(enabled = !state.busy) {
                                vm.setAuthMethod(RootViewModel.AuthMethod.ADB_WIRELESS)
                                pairError = null
                            },
                    )
                    androidx.compose.material3.RadioButton(
                        selected = effectiveMethod == RootViewModel.AuthMethod.ADB_WIRELESS,
                        onClick = {
                            vm.setAuthMethod(RootViewModel.AuthMethod.ADB_WIRELESS)
                            pairError = null
                        },
                        enabled = !state.busy,
                    )
                }
            }

            // 无线调试模式下：配对 + 连接（仅在设置页开启后显示）
            if (adbEnabled && effectiveMethod == RootViewModel.AuthMethod.ADB_WIRELESS) {
                HorizontalDivider(Modifier.padding(vertical = 6.dp))
                val connected = AdbWirelessController.isConnected()
                Text(
                    text = if (connected) {
                        stringResource(R.string.rootflow_auth_adb_connected)
                    } else if (paired) {
                        stringResource(R.string.rootflow_auth_adb_paired)
                    } else {
                        stringResource(R.string.rootflow_auth_adb_hint)
                    },
                    style = MaterialTheme.typography.bodySmall,
                    color = if (connected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                )

                // ---- 配对区（未连接时显示）----
                if (!connected) {
                    // 通知配对：mDNS 自动发现 + 通知输入配对码（Android 11+）
                    if (AdbPairingFlow.isAvailable()) {
                        Row(
                            modifier = Modifier.fillMaxWidth().padding(top = 4.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Text(
                                text = stringResource(R.string.rootflow_auth_adb_pair_notify_hint),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.weight(1f).padding(end = 8.dp),
                            )
                            androidx.compose.material3.Button(
                                onClick = {
                                    pairError = null
                                    // Android 13+ 先请求通知权限，授权后再启动配对
                                    val granted = Build.VERSION.SDK_INT < 33 ||
                                        NotificationManagerCompat.from(context).areNotificationsEnabled()
                                    if (granted) {
                                        val err = vm.startAdbPairingNotification(context)
                                        if (err != null) pairError = err
                                    } else {
                                        requestNotificationPermissionLauncher.launch(
                                            android.Manifest.permission.POST_NOTIFICATIONS
                                        )
                                    }
                                },
                                enabled = !connecting && !pairing && !AdbPairingFlow.isSearching(),
                            ) {
                                Text(stringResource(R.string.rootflow_auth_adb_pair_notify))
                            }
                        }
                        if (AdbPairingFlow.isSearching()) {
                            Text(
                                text = stringResource(R.string.rootflow_auth_adb_pairing),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.padding(top = 2.dp),
                            )
                        }
                        HorizontalDivider(Modifier.padding(vertical = 6.dp))
                    }

                    // 手动配对：配对码输入
                    Row(
                        modifier = Modifier.fillMaxWidth().padding(top = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        androidx.compose.material3.OutlinedTextField(
                            value = host,
                            onValueChange = { host = it },
                            label = { Text(stringResource(R.string.rootflow_auth_adb_host)) },
                            singleLine = true,
                            enabled = !connecting && !pairing,
                            modifier = Modifier.weight(1.4f),
                        )
                        Spacer(Modifier.width(8.dp))
                        androidx.compose.material3.OutlinedTextField(
                            value = pairPort,
                            onValueChange = { pairPort = it },
                            label = { Text(stringResource(R.string.rootflow_auth_adb_pair_port)) },
                            singleLine = true,
                            enabled = !connecting && !pairing,
                            modifier = Modifier.weight(1f),
                        )
                        Spacer(Modifier.width(8.dp))
                        androidx.compose.material3.OutlinedTextField(
                            value = pairCode,
                            onValueChange = { pairCode = it },
                            label = { Text(stringResource(R.string.rootflow_auth_adb_pair_code)) },
                            singleLine = true,
                            enabled = !connecting && !pairing,
                            modifier = Modifier.weight(1f),
                        )
                        Spacer(Modifier.width(8.dp))
                        androidx.compose.material3.Button(
                            onClick = {
                                scope.launch {
                                    pairing = true
                                    pairError = null
                                    val result = vm.pairAdbWireless(host, pairPort, pairCode)
                                    if (result == null) {
                                        paired = true
                                    } else {
                                        pairError = result
                                    }
                                    pairing = false
                                }
                            },
                            enabled = !connecting && !pairing,
                        ) {
                            if (pairing) {
                                LoadingIndicator(modifier = Modifier.size(16.dp))
                            } else {
                                Text(stringResource(R.string.rootflow_auth_adb_pair))
                            }
                        }
                    }

                    // 连接区（IP 已在上方 + 连接端口 + 连接按钮）
                    Row(
                        modifier = Modifier.fillMaxWidth().padding(top = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            text = stringResource(R.string.rootflow_auth_adb_host),
                            style = MaterialTheme.typography.bodyMedium,
                            modifier = Modifier.weight(0.6f),
                        )
                        Spacer(Modifier.width(8.dp))
                        androidx.compose.material3.OutlinedTextField(
                            value = port,
                            onValueChange = { port = it },
                            label = { Text(stringResource(R.string.rootflow_auth_adb_port)) },
                            singleLine = true,
                            enabled = !connecting && !pairing,
                            modifier = Modifier.weight(1f),
                        )
                        Spacer(Modifier.width(8.dp))
                        androidx.compose.material3.Button(
                            onClick = {
                                scope.launch {
                                    connecting = true
                                    pairError = null
                                    pairError = vm.connectAdbWireless(host, port)
                                    connecting = false
                                }
                            },
                            enabled = !connecting && !pairing,
                        ) {
                            if (connecting) {
                                LoadingIndicator(modifier = Modifier.size(16.dp))
                            } else {
                                Text(stringResource(R.string.rootflow_auth_adb_connect))
                            }
                        }
                    }
                } else {
                    TextButton(
                        onClick = {
                            vm.disconnectAdbWireless()
                            pairError = null
                        },
                        enabled = !state.busy,
                    ) {
                        Text(stringResource(R.string.rootflow_auth_adb_disconnect))
                    }
                }
                if (pairError != null) {
                    Text(
                        text = pairError.orEmpty(),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.error,
                        modifier = Modifier.padding(top = 4.dp),
                    )
                }
            }
            Spacer(Modifier.height(8.dp))
        }
    }
}

@Composable
private fun SettingsCard(
    vm: RootViewModel,
    state: RootViewModel.UiState,
    exportResult: String?,
    onExport: () -> Unit,
    onExportResultShown: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val bakasuEnabled by vm.bakasuKernelEnabledFlow.collectAsStateWithLifecycle()
    LaunchedEffect(exportResult) {
        if (exportResult != null) {
            delay(6_000)
            onExportResultShown()
        }
    }
    Card(
        modifier = modifier
            .padding(top = 8.dp)
            .fillMaxWidth(),
        // 日志区从主页移走后，设置卡成为卡片序列的最后一张 → 下角恢复大圆角
        shape = RoundedCornerShape(
            topStart = 4.dp,
            topEnd = 4.dp,
            bottomStart = 20.dp,
            bottomEnd = 20.dp,
        ),
    ) {
        Column(Modifier.padding(horizontal = 16.dp)) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column(Modifier.weight(1f)) {
                    Text(stringResource(R.string.rootflow_auto_screen_off), style = MaterialTheme.typography.bodyLarge)
                    Text(
                        stringResource(R.string.rootflow_auto_screen_off_summary),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                Switch(
                    checked = vm.autoScreenOff,
                    onCheckedChange = { vm.setAutoScreenOff(it) },
                )
            }
            HorizontalDivider()
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column(Modifier.weight(1f)) {
                    Text(stringResource(R.string.rootflow_bakasu_kernel), style = MaterialTheme.typography.bodyLarge)
                    Text(
                        stringResource(R.string.rootflow_bakasu_kernel_summary),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                Switch(
                    checked = bakasuEnabled,
                    onCheckedChange = { vm.setBakasuKernelEnabled(it) },
                )
            }
            HorizontalDivider()
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column(Modifier.weight(1f)) {
                    Text(stringResource(R.string.rootflow_knox_status), style = MaterialTheme.typography.bodyLarge)
                    Text(
                        state.knoxState.ifBlank { stringResource(R.string.rootflow_knox_loading) },
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
            HorizontalDivider()
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column(Modifier.weight(1f)) {
                    Text(stringResource(R.string.rootflow_export_log), style = MaterialTheme.typography.bodyLarge)
                    Text(
                        exportResult ?: stringResource(R.string.rootflow_export_log_placeholder),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                TextButton(
                    onClick = onExport,
                ) {
                    Text(stringResource(R.string.rootflow_export))
                }
            }
        }
    }
}
