package cn.nanoturtle.rootmys9280.manager.demo.mochi

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.navigation3.runtime.entryProvider
import kotlinx.collections.immutable.persistentListOf
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import ui.feice.mochi.basic.MochiActivityIndicator
import ui.feice.mochi.basic.MochiBarButton
import ui.feice.mochi.basic.MochiBarIconButton
import ui.feice.mochi.basic.MochiButton
import ui.feice.mochi.basic.MochiButtonGroup
import ui.feice.mochi.basic.MochiButtonStyle
import ui.feice.mochi.basic.MochiDialog
import ui.feice.mochi.basic.MochiDialogAction
import ui.feice.mochi.basic.MochiDialogActionRole
import ui.feice.mochi.basic.MochiSegmentedControl
import ui.feice.mochi.basic.MochiSheet
import ui.feice.mochi.basic.MochiSheetContent
import ui.feice.mochi.basic.MochiSheetHeader
import ui.feice.mochi.basic.MochiSwitch
import ui.feice.mochi.basic.MochiTabItem
import ui.feice.mochi.basic.Text
import ui.feice.mochi.basic.mochiSheetBackdrop
import ui.feice.mochi.basic.rememberMochiSheetState
import ui.feice.mochi.icons.MochiLucideIcon
import ui.feice.mochi.list.MochiListCard
import ui.feice.mochi.list.MochiListLeadingStyle
import ui.feice.mochi.list.MochiListRow
import ui.feice.mochi.list.MochiListSection
import ui.feice.mochi.list.MochiListStatusChip
import ui.feice.mochi.list.MochiSwipeAction
import ui.feice.mochi.list.MochiSwipeRow
import ui.feice.mochi.navigation.MochiBackButton
import ui.feice.mochi.navigation.MochiCompactTitleScaffold
import ui.feice.mochi.navigation.MochiLargeTitleScaffold
import ui.feice.mochi.navigation.MochiTabScaffold
import ui.feice.mochi.navigation.rememberMochiTabScaffoldState
import ui.feice.mochi.navigation3.MochiNav3Display
import ui.feice.mochi.shape.MochiRoundedRectangle
import ui.feice.mochi.theme.MochiTheme

private sealed interface DemoRoute {
    data object Tabs : DemoRoute
    data object Firmware : DemoRoute
    data object Announcements : DemoRoute
    data object About : DemoRoute
}

private data class DemoLogItem(
    val id: String,
    val title: String,
    val time: String,
    val status: String,
    val detail: String,
    val pinned: Boolean = false,
)

private data class DemoFirmwareItem(
    val id: String,
    val label: String,
    val region: String,
    val range: String,
    val kernel: String,
    val tested: Boolean,
)

private val DemoFirmwares =
    listOf(
        DemoFirmwareItem("ezj1_hk", "SM-S9280 · One UI 9.0", "港版/台版", "EZJ1 / EZIF", "6.1.162", true),
        DemoFirmwareItem("dzj3_cn", "SM-S9280 · One UI 8.5", "国行", "DZJ3", "6.1.145", true),
        DemoFirmwareItem("dzh3_cn", "SM-S9280 · One UI 8.0", "国行", "DZF2 – DZH3", "6.1.145", true),
        DemoFirmwareItem("s9210_dzj3", "SM-S9210 · One UI 8.5", "国行", "DZJ3", "6.1.145", true),
        DemoFirmwareItem("ezk1_eu", "SM-S928B · One UI 9.0", "欧版", "EZK1", "6.1.162", false),
    )

private val InitialLogs =
    listOf(
        DemoLogItem(
            id = "RM-9A41F2",
            title = "98260 UAF · 运行成功",
            time = "10:28",
            status = "已激活",
            detail =
                "id: RM-9A41F2\nmodel: SM-S9280 (e3qzhx)\nbuild: S9280ZHS6EZJ1\nkernel: 6.1.162-android14-11-34343818\nengine: posix-cputimers 98260\nksud: 3.2.5 (32525) --ephemeral\nstage: uhexec -> mount ns -> late-load OK\nresult: root granted (warranty_bit=0)",
            pinned = true,
        ),
        DemoLogItem(
            id = "RM-7C12B0",
            title = "预检通过 · Shizuku 已连接",
            time = "10:27",
            status = "就绪",
            detail =
                "id: RM-7C12B0\nauth: Shizuku UserService (uid=2000)\ntarget: S9280ZHS6EZJ1\ncheck: boot_clean=true, attempts=0\ninfo: ready to run",
        ),
        DemoLogItem(
            id = "RM-5B09E4",
            title = "GhostLock · 已跳过",
            time = "昨天 23:14",
            status = "提示",
            detail =
                "id: RM-5B09E4\nreason: 6.1.162 已修复 CVE-2026-43499\naction: 自动切换至 posix-cputimers 98260",
        ),
        DemoLogItem(
            id = "RM-2E88C1",
            title = "内核安全闸门 · 校验完成",
            time = "昨天 23:12",
            status = "正常",
            detail =
                "id: RM-2E88C1\nuname: 6.1.162-android14-11-34343818\nmatch: exact build-id match\nstatus: allowed",
        ),
    )

@Composable
fun MochiDemoScreen(
    themeMode: Int,
    onThemeModeChange: (Int) -> Unit,
    paletteMode: Int,
    onPaletteModeChange: (Int) -> Unit,
    glassEnabled: Boolean,
    onGlassEnabledChange: (Boolean) -> Unit,
    blurEnabled: Boolean,
    onBlurEnabledChange: (Boolean) -> Unit,
    pureBlackDark: Boolean,
    onPureBlackDarkChange: (Boolean) -> Unit,
) {
    val backStack = remember { mutableStateListOf<DemoRoute>(DemoRoute.Tabs) }
    val tabState = rememberMochiTabScaffoldState(initialIndex = 0)
    val sheetState = rememberMochiSheetState()
    val scope = rememberCoroutineScope()

    var rooted by remember { mutableStateOf(true) }
    var running by remember { mutableStateOf(false) }
    var selectedFirmwareId by remember { mutableStateOf(DemoFirmwares.first().id) }
    var engineIndex by remember { mutableIntStateOf(0) }
    var ksuIndex by remember { mutableIntStateOf(0) }
    var autoScreenOff by remember { mutableStateOf(true) }
    var bakasuMode by remember { mutableStateOf(false) }
    var showRebootDialog by remember { mutableStateOf(false) }
    var activeLog by remember { mutableStateOf<DemoLogItem?>(null) }
    val logs = remember { mutableStateListOf<DemoLogItem>().apply { addAll(InitialLogs) } }

    val selectedFirmware =
        DemoFirmwares.firstOrNull { it.id == selectedFirmwareId } ?: DemoFirmwares.first()

    val tabs =
        remember {
            persistentListOf(
                MochiTabItem(label = "Root") { tint ->
                    MochiLucideIcon("shield-check", tint = tint)
                },
                MochiTabItem(label = "日志") { tint ->
                    MochiLucideIcon("scroll-text", tint = tint)
                },
                MochiTabItem(label = "设置") { tint ->
                    MochiLucideIcon("settings", tint = tint)
                },
            )
        }

    Box(modifier = Modifier.fillMaxSize()) {
        MochiNav3Display(
            backStack = backStack,
            onBack = { if (backStack.size > 1) backStack.removeLastOrNull() },
            modifier = Modifier.fillMaxSize().mochiSheetBackdrop(sheetState),
            entryProvider =
                entryProvider {
                    entry<DemoRoute.Tabs> {
                        MochiTabScaffold(
                            items = tabs,
                            state = tabState,
                        ) { index ->
                            when (index) {
                                0 ->
                                    RootTabPage(
                                        rooted = rooted,
                                        running = running,
                                        firmware = selectedFirmware,
                                        engineName = if (engineIndex == 0) "98260 UAF" else "GhostLock",
                                        autoScreenOff = autoScreenOff,
                                        onAutoScreenOffChange = { autoScreenOff = it },
                                        bakasuMode = bakasuMode,
                                        onBakasuModeChange = { bakasuMode = it },
                                        glassEnabled = glassEnabled,
                                        onGlassEnabledChange = onGlassEnabledChange,
                                        onToggleStatus = { if (!running) rooted = !rooted },
                                        onStart = {
                                            if (!running) {
                                                running = true
                                                scope.launch {
                                                    delay(1500)
                                                    running = false
                                                    rooted = true
                                                }
                                            }
                                        },
                                        onReset = {
                                            if (!running) rooted = false
                                        },
                                        onOpenFirmware = { backStack.add(DemoRoute.Firmware) },
                                        onOpenAnnouncements = {
                                            backStack.add(DemoRoute.Announcements)
                                        },
                                    )
                                1 ->
                                    LogsTabPage(
                                        logs = logs,
                                        onOpenLog = { item ->
                                            activeLog = item
                                            sheetState.show()
                                        },
                                        onTogglePin = { item ->
                                            val i = logs.indexOfFirst { it.id == item.id }
                                            if (i >= 0) logs[i] = logs[i].copy(pinned = !logs[i].pinned)
                                        },
                                        onDelete = { item -> logs.removeAll { it.id == item.id } },
                                        onRestore = {
                                            logs.clear()
                                            logs.addAll(InitialLogs)
                                        },
                                    )
                                else ->
                                    SettingsTabPage(
                                        themeMode = themeMode,
                                        onThemeModeChange = onThemeModeChange,
                                        paletteMode = paletteMode,
                                        onPaletteModeChange = onPaletteModeChange,
                                        glassEnabled = glassEnabled,
                                        onGlassEnabledChange = onGlassEnabledChange,
                                        blurEnabled = blurEnabled,
                                        onBlurEnabledChange = onBlurEnabledChange,
                                        pureBlackDark = pureBlackDark,
                                        onPureBlackDarkChange = onPureBlackDarkChange,
                                        onOpenFirmware = { backStack.add(DemoRoute.Firmware) },
                                        onOpenAnnouncements = {
                                            backStack.add(DemoRoute.Announcements)
                                        },
                                        onOpenAbout = { backStack.add(DemoRoute.About) },
                                        onOpenRebootDialog = { showRebootDialog = true },
                                    )
                            }
                        }
                    }
                    entry<DemoRoute.Firmware> {
                        FirmwareSubPage(
                            selectedId = selectedFirmwareId,
                            onSelect = { selectedFirmwareId = it },
                            engineIndex = engineIndex,
                            onEngineIndexChange = { engineIndex = it },
                            ksuIndex = ksuIndex,
                            onKsuIndexChange = { ksuIndex = it },
                            onBack = { backStack.removeLastOrNull() },
                        )
                    }
                    entry<DemoRoute.Announcements> {
                        AnnouncementsSubPage(onBack = { backStack.removeLastOrNull() })
                    }
                    entry<DemoRoute.About> {
                        AboutSubPage(onBack = { backStack.removeLastOrNull() })
                    }
                },
        )

        // 可拖拽日志详情面板：Medium 档位液态玻璃 → Large 全屏实色平滑过渡
        MochiSheet(state = sheetState) {
            val log = activeLog
            MochiSheetHeader(
                title = log?.title ?: "日志详情",
                actions = {
                    MochiBarIconButton(onClick = { sheetState.hide() }) {
                        MochiLucideIcon("x", tint = MochiTheme.colorScheme.onSurface)
                    }
                },
            )
            MochiSheetContent {
                if (log != null) {
                    MochiListSection(header = "摘要") {
                        MochiListRow(title = "日志编号", value = log.id)
                        MochiListRow(title = "时间", value = log.time)
                        MochiListRow(
                            title = "状态",
                            trailing = {
                                MochiListStatusChip(
                                    text = log.status,
                                    containerColor = MochiTheme.colorScheme.primaryContainer,
                                    contentColor = MochiTheme.colorScheme.onPrimaryContainer,
                                )
                            },
                        )
                    }
                    MochiListSection(
                        header = "完整输出",
                        footer = "向上拖到全屏可查看实色渐变过渡；向下拖或点右上角关闭。",
                    ) {
                        Text(
                            text = log.detail,
                            style =
                                MochiTheme.textStyles.footnote.copy(
                                    fontFamily = FontFamily.Monospace
                                ),
                            color = MochiTheme.colorScheme.onSurface,
                            modifier = Modifier.padding(16.dp),
                        )
                    }
                }
            }
        }

        // 弹窗演示：软重启确认 + Lucide 描边描绘出场动画
        MochiDialog(
            visible = showRebootDialog,
            onDismissRequest = { showRebootDialog = false },
            title = "软重启设备",
            message = "这是 MochiUI 的液态玻璃弹窗演示，不会真的重启你的设备。点击确认只会关闭弹窗。",
            icon = {
                MochiLucideIcon(
                    "power",
                    size = 28.dp,
                    tint = MochiTheme.colorScheme.error,
                )
            },
            actions =
                persistentListOf(
                    MochiDialogAction(
                        label = "取消",
                        role = MochiDialogActionRole.Cancel,
                        onClick = { showRebootDialog = false },
                    ),
                    MochiDialogAction(
                        label = "模拟软重启",
                        role = MochiDialogActionRole.Destructive,
                        onClick = { showRebootDialog = false },
                    ),
                ),
        )
    }
}

@Composable
private fun RootTabPage(
    rooted: Boolean,
    running: Boolean,
    firmware: DemoFirmwareItem,
    engineName: String,
    autoScreenOff: Boolean,
    onAutoScreenOffChange: (Boolean) -> Unit,
    bakasuMode: Boolean,
    onBakasuModeChange: (Boolean) -> Unit,
    glassEnabled: Boolean,
    onGlassEnabledChange: (Boolean) -> Unit,
    onToggleStatus: () -> Unit,
    onStart: () -> Unit,
    onReset: () -> Unit,
    onOpenFirmware: () -> Unit,
    onOpenAnnouncements: () -> Unit,
) {
    MochiLargeTitleScaffold(
        title = "RootMyS24",
        subtitle = "MochiUI 0.7.0 评估原型（不触发实际提权）",
        actions = {
            MochiBarIconButton(onClick = onOpenAnnouncements) {
                MochiLucideIcon("megaphone", tint = MochiTheme.colorScheme.onSurface)
            }
        },
    ) {
        // 状态卡片（G2 连续曲率圆角）
        MochiListCard(modifier = Modifier.fillMaxWidth()) {
            Column(modifier = Modifier.padding(18.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Box(
                        modifier =
                            Modifier.size(44.dp)
                                .background(
                                    color =
                                        if (rooted) MochiTheme.colorScheme.primaryContainer
                                        else MochiTheme.colorScheme.surfaceContainerHighest,
                                    shape = MochiRoundedRectangle(14.dp),
                                ),
                        contentAlignment = Alignment.Center,
                    ) {
                        if (running) {
                            MochiActivityIndicator(size = 22.dp)
                        } else {
                            MochiLucideIcon(
                                name = if (rooted) "shield-check" else "shield",
                                size = 24.dp,
                                tint =
                                    if (rooted) MochiTheme.colorScheme.onPrimaryContainer
                                    else MochiTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }
                    Spacer(Modifier.width(14.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text =
                                when {
                                    running -> "正在运行…"
                                    rooted -> "已激活（late-load）"
                                    else -> "待机中"
                                },
                            style = MochiTheme.textStyles.titleMedium.copy(fontWeight = FontWeight.SemiBold),
                            color = MochiTheme.colorScheme.onSurface,
                        )
                        Spacer(Modifier.height(2.dp))
                        Text(
                            text = "KNOX 完好 · warranty_bit=0 · 临时 Root",
                            style = MochiTheme.textStyles.footnote,
                            color = MochiTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    MochiListStatusChip(
                        text = if (running) "执行中" else if (rooted) "Active" else "Idle",
                        containerColor =
                            if (rooted) MochiTheme.colorScheme.primary
                            else MochiTheme.colorScheme.surfaceContainerHighest,
                        contentColor =
                            if (rooted) MochiTheme.colorScheme.onPrimary
                            else MochiTheme.colorScheme.onSurfaceVariant,
                    )
                }

                Spacer(Modifier.height(16.dp))

                // 融球按钮组（按下带液态颈吸附与高光跟手）
                MochiButtonGroup(modifier = Modifier.fillMaxWidth()) {
                    MochiButton(
                        onClick = onStart,
                        enabled = !running,
                        style = MochiButtonStyle.Filled,
                        modifier = Modifier.weight(1f),
                    ) {
                        if (running) {
                            MochiActivityIndicator(size = 16.dp, color = MochiTheme.colorScheme.onPrimary)
                            Spacer(Modifier.width(8.dp))
                            Text("模拟运行中")
                        } else {
                            MochiLucideIcon("play", size = 16.dp, tint = MochiTheme.colorScheme.onPrimary)
                            Spacer(Modifier.width(8.dp))
                            Text(if (rooted) "重新模拟" else "开始模拟")
                        }
                    }
                    MochiButton(
                        onClick = if (rooted) onReset else onToggleStatus,
                        enabled = !running,
                        style = MochiButtonStyle.Tonal,
                    ) {
                        Text(if (rooted) "复位" else "切已激活")
                    }
                }
            }
        }

        MochiListSection(
            header = "目标与引擎",
            footer = "点进去体验 mochi-navigation3 的连续横滑推进与全屏边缘跟手返回。",
        ) {
            MochiListRow(
                title = "${firmware.region} · ${firmware.range}",
                subtitle = "${firmware.label} · 内核 ${firmware.kernel}",
                leading = {
                    TileIcon("cpu", MochiTheme.colorScheme.primary, MochiTheme.colorScheme.onPrimary)
                },
                leadingStyle = MochiListLeadingStyle.Tile,
                chevron = true,
                onClick = onOpenFirmware,
            )
            MochiListRow(
                title = "当前引擎",
                value = engineName,
                leading = {
                    TileIcon("zap", MochiTheme.colorScheme.tertiary, MochiTheme.colorScheme.onTertiary)
                },
                leadingStyle = MochiListLeadingStyle.Tile,
                chevron = true,
                onClick = onOpenFirmware,
            )
        }

        MochiListSection(
            header = "快捷开关",
            footer = "尝试拖动开关滑块：带橡皮筋阻力、果冻拉伸回弹与触感反馈。",
        ) {
            MochiListRow(
                title = "自动熄屏",
                subtitle = "运行期间降低内核竞态",
                leading = {
                    TileIcon("moon", MochiTheme.colorScheme.secondary, MochiTheme.colorScheme.onSecondary)
                },
                leadingStyle = MochiListLeadingStyle.Tile,
                trailing = {
                    MochiSwitch(checked = autoScreenOff, onCheckedChange = onAutoScreenOffChange)
                },
                onClick = { onAutoScreenOffChange(!autoScreenOff) },
            )
            MochiListRow(
                title = "BakaSU 内核（实验）",
                subtitle = "DZH3+ 替代默认 KernelSU",
                leading = {
                    TileIcon("layers", MochiTheme.colorScheme.error, MochiTheme.colorScheme.onError)
                },
                leadingStyle = MochiListLeadingStyle.Tile,
                trailing = {
                    MochiSwitch(checked = bakasuMode, onCheckedChange = onBakasuModeChange)
                },
                onClick = { onBakasuModeChange(!bakasuMode) },
            )
            MochiListRow(
                title = "液态玻璃（AGSL）",
                subtitle = "顶栏 / 底栏 / 面板 / 弹窗实时折射",
                leading = {
                    TileIcon("sparkles", MochiTheme.colorScheme.primary, MochiTheme.colorScheme.onPrimary)
                },
                leadingStyle = MochiListLeadingStyle.Tile,
                trailing = {
                    MochiSwitch(checked = glassEnabled, onCheckedChange = onGlassEnabledChange)
                },
                onClick = { onGlassEnabledChange(!glassEnabled) },
            )
        }

        MochiListSection(header = "更多") {
            MochiListRow(
                title = "公告中心",
                subtitle = "查看版本公告与已知限制",
                leading = {
                    TileIcon("megaphone", MochiTheme.colorScheme.tertiary, MochiTheme.colorScheme.onTertiary)
                },
                leadingStyle = MochiListLeadingStyle.Tile,
                chevron = true,
                onClick = onOpenAnnouncements,
            )
        }
    }
}

@Composable
private fun LogsTabPage(
    logs: List<DemoLogItem>,
    onOpenLog: (DemoLogItem) -> Unit,
    onTogglePin: (DemoLogItem) -> Unit,
    onDelete: (DemoLogItem) -> Unit,
    onRestore: () -> Unit,
) {
    val clipboard = LocalClipboardManager.current
    MochiLargeTitleScaffold(
        title = "运行日志",
        subtitle = "左右滑动条目体验胶囊操作；点击弹出玻璃 Sheet",
        actions = {
            if (logs.size < InitialLogs.size) {
                MochiBarButton(text = "恢复", onClick = onRestore)
            }
        },
    ) {
        MochiListSection(
            header = "本机存档",
            footer = "左滑复制编号或删除条目；右滑切换置顶。打开详情面板后可从半屏液态玻璃拖至全屏实色。",
        ) {
            logs.forEach { item ->
                MochiSwipeRow(
                    actions =
                        listOf(
                            MochiSwipeAction(
                                label = "删除",
                                color = MochiTheme.colorScheme.error,
                                removesRow = true,
                                onClick = { onDelete(item) },
                                icon = { tint -> MochiLucideIcon("x", tint = tint, size = 18.dp) },
                            ),
                            MochiSwipeAction(
                                label = "复制",
                                color = MochiTheme.colorScheme.primary,
                                onClick = { clipboard.setText(AnnotatedString(item.id)) },
                                icon = { tint -> MochiLucideIcon("copy", tint = tint, size = 18.dp) },
                            ),
                        ),
                    leadingActions =
                        listOf(
                            MochiSwipeAction(
                                label = if (item.pinned) "取消" else "置顶",
                                color = MochiTheme.colorScheme.tertiary,
                                onClick = { onTogglePin(item) },
                                icon = { tint ->
                                    MochiLucideIcon("sparkles", tint = tint, size = 18.dp)
                                },
                            ),
                        ),
                ) {
                    MochiListRow(
                        title = item.title,
                        subtitle = "${item.id}${if (item.pinned) " · 已置顶" else ""}",
                        value = item.time,
                        leading = {
                            MochiLucideIcon(
                                name = "file-text",
                                tint = MochiTheme.colorScheme.primary,
                            )
                        },
                        chevron = true,
                        onClick = { onOpenLog(item) },
                    )
                }
            }
        }
    }
}

@Composable
private fun SettingsTabPage(
    themeMode: Int,
    onThemeModeChange: (Int) -> Unit,
    paletteMode: Int,
    onPaletteModeChange: (Int) -> Unit,
    glassEnabled: Boolean,
    onGlassEnabledChange: (Boolean) -> Unit,
    blurEnabled: Boolean,
    onBlurEnabledChange: (Boolean) -> Unit,
    pureBlackDark: Boolean,
    onPureBlackDarkChange: (Boolean) -> Unit,
    onOpenFirmware: () -> Unit,
    onOpenAnnouncements: () -> Unit,
    onOpenAbout: () -> Unit,
    onOpenRebootDialog: () -> Unit,
) {
    MochiLargeTitleScaffold(
        title = "设置与组件",
        subtitle = "实时切换主题、配色体系与材质效果",
    ) {
        MochiListSection(header = "外观模式") {
            Box(modifier = Modifier.padding(12.dp)) {
                MochiSegmentedControl(
                    selectedIndex = themeMode,
                    onSelect = onThemeModeChange,
                    items = persistentListOf("跟随系统", "浅色", "深色"),
                    modifier = Modifier.fillMaxWidth(),
                )
            }
        }

        MochiListSection(
            header = "配色体系",
            footer = "对比 Android Monet 壁纸动态取色与 iOS 26 系统语义色。",
        ) {
            Box(modifier = Modifier.padding(12.dp)) {
                MochiSegmentedControl(
                    selectedIndex = paletteMode,
                    onSelect = onPaletteModeChange,
                    items = persistentListOf("Monet 动态色", "iOS 26 外观"),
                    modifier = Modifier.fillMaxWidth(),
                )
            }
        }

        MochiListSection(header = "材质与表面") {
            MochiListRow(
                title = "液态玻璃（AGSL）",
                subtitle = "浮层栏、面板与弹窗实时玻璃折射",
                trailing = { MochiSwitch(checked = glassEnabled, onCheckedChange = onGlassEnabledChange) },
                onClick = { onGlassEnabledChange(!glassEnabled) },
            )
            MochiListRow(
                title = "顶栏滚动边缘模糊",
                subtitle = "内容滚入顶栏下方时柔和模糊",
                trailing = { MochiSwitch(checked = blurEnabled, onCheckedChange = onBlurEnabledChange) },
                onClick = { onBlurEnabledChange(!blurEnabled) },
            )
            MochiListRow(
                title = "纯黑深色（AMOLED）",
                subtitle = "深色模式下画布使用纯黑，卡片保持层级",
                trailing = {
                    MochiSwitch(checked = pureBlackDark, onCheckedChange = onPureBlackDarkChange)
                },
                onClick = { onPureBlackDarkChange(!pureBlackDark) },
            )
        }

        MochiListSection(header = "交互与子页演示") {
            MochiListRow(
                title = "模拟软重启弹窗",
                subtitle = "带描边描绘图标与 Destructive 按钮",
                destructive = true,
                leading = { MochiLucideIcon("power", tint = MochiTheme.colorScheme.error) },
                chevron = true,
                onClick = onOpenRebootDialog,
            )
            MochiListRow(
                title = "固件与引擎选择页",
                leading = { MochiLucideIcon("cpu", tint = MochiTheme.colorScheme.primary) },
                chevron = true,
                onClick = onOpenFirmware,
            )
            MochiListRow(
                title = "公告中心",
                leading = { MochiLucideIcon("megaphone", tint = MochiTheme.colorScheme.primary) },
                chevron = true,
                onClick = onOpenAnnouncements,
            )
            MochiListRow(
                title = "关于与按钮样式总览",
                leading = { MochiLucideIcon("info", tint = MochiTheme.colorScheme.primary) },
                chevron = true,
                onClick = onOpenAbout,
            )
        }
    }
}

@Composable
private fun FirmwareSubPage(
    selectedId: String,
    onSelect: (String) -> Unit,
    engineIndex: Int,
    onEngineIndexChange: (Int) -> Unit,
    ksuIndex: Int,
    onKsuIndexChange: (Int) -> Unit,
    onBack: () -> Unit,
) {
    MochiCompactTitleScaffold(
        title = "固件与引擎",
        navigationIcon = { MochiBackButton(onClick = onBack) },
    ) {
        MochiListSection(header = "提权引擎") {
            Box(modifier = Modifier.padding(12.dp)) {
                MochiSegmentedControl(
                    selectedIndex = engineIndex,
                    onSelect = onEngineIndexChange,
                    items = persistentListOf("98260 UAF", "GhostLock 43499"),
                    modifier = Modifier.fillMaxWidth(),
                )
            }
        }

        MochiListSection(header = "KernelSU 驱动") {
            Box(modifier = Modifier.padding(12.dp)) {
                MochiSegmentedControl(
                    selectedIndex = ksuIndex,
                    onSelect = onKsuIndexChange,
                    items = persistentListOf("3.2.5 (推荐)", "3.3.1 (实验)"),
                    modifier = Modifier.fillMaxWidth(),
                )
            }
        }

        MochiListSection(
            header = "目标固件",
            footer = "从屏幕左侧边缘向右滑动即可跟手返回上一页。",
        ) {
            DemoFirmwares.forEach { item ->
                MochiListRow(
                    title = "${item.region} · ${item.range}",
                    subtitle = "${item.label} · 内核 ${item.kernel}",
                    checked = item.id == selectedId,
                    status = {
                        MochiListStatusChip(
                            text = if (item.tested) "已实测" else "未测试",
                            containerColor =
                                if (item.tested) MochiTheme.colorScheme.primaryContainer
                                else MochiTheme.colorScheme.surfaceContainerHighest,
                            contentColor =
                                if (item.tested) MochiTheme.colorScheme.onPrimaryContainer
                                else MochiTheme.colorScheme.onSurfaceVariant,
                        )
                    },
                    onClick = { onSelect(item.id) },
                )
            }
        }
    }
}

@Composable
private fun AnnouncementsSubPage(onBack: () -> Unit) {
    MochiCompactTitleScaffold(
        title = "公告中心",
        navigationIcon = { MochiBackButton(onClick = onBack) },
    ) {
        MochiListSection(header = "最新公告") {
            MochiListRow(
                title = "v3.8.0-beta.359 发布",
                subtitle = "核心屏 Expressive 重构与 S24 FE 98260 适配更新。",
                status = {
                    MochiListStatusChip(
                        text = "更新",
                        containerColor = MochiTheme.colorScheme.primaryContainer,
                        contentColor = MochiTheme.colorScheme.onPrimaryContainer,
                    )
                },
            )
            MochiListRow(
                title = "98260 引擎使用提示",
                subtitle = "一次开机仅运行一次；失败后请先重启再试。",
                status = {
                    MochiListStatusChip(
                        text = "提示",
                        containerColor = MochiTheme.colorScheme.tertiaryContainer,
                        contentColor = MochiTheme.colorScheme.onTertiaryContainer,
                    )
                },
            )
            MochiListRow(
                title = "S24 系列内核 6.1.162 说明",
                subtitle = "默认推荐搭配官方签名 KernelSU 3.2.5 驱动。",
                status = {
                    MochiListStatusChip(
                        text = "信息",
                        containerColor = MochiTheme.colorScheme.surfaceContainerHighest,
                        contentColor = MochiTheme.colorScheme.onSurfaceVariant,
                    )
                },
            )
        }
    }
}

@Composable
private fun AboutSubPage(onBack: () -> Unit) {
    MochiCompactTitleScaffold(
        title = "关于与按钮总览",
        navigationIcon = { MochiBackButton(onClick = onBack) },
    ) {
        MochiListSection(header = "版本与评估") {
            MochiListRow(title = "UI 库", value = "mochi-compose 0.7.0")
            MochiListRow(title = "导航", value = "mochi-navigation3")
            MochiListRow(title = "图标", value = "mochi-icons (Lucide)")
            MochiListRow(title = "外观扩展", value = "mochi-ios + Monet")
        }

        MochiListSection(
            header = "按钮材质对比",
            footer = "按下相邻按钮体验融球吸附与阻尼高光。",
        ) {
            Column(
                modifier = Modifier.padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                MochiButtonGroup(modifier = Modifier.fillMaxWidth()) {
                    MochiButton(
                        onClick = {},
                        style = MochiButtonStyle.Filled,
                        modifier = Modifier.weight(1f),
                    ) {
                        Text("Filled")
                    }
                    MochiButton(
                        onClick = {},
                        style = MochiButtonStyle.Tonal,
                        modifier = Modifier.weight(1f),
                    ) {
                        Text("Tonal")
                    }
                }
                MochiButtonGroup(modifier = Modifier.fillMaxWidth()) {
                    MochiButton(
                        onClick = {},
                        style = MochiButtonStyle.Outlined,
                        modifier = Modifier.weight(1f),
                    ) {
                        Text("Outlined")
                    }
                    MochiButton(
                        onClick = {},
                        style = MochiButtonStyle.Text,
                        modifier = Modifier.weight(1f),
                    ) {
                        Text("Text")
                    }
                }
                MochiButtonGroup(modifier = Modifier.fillMaxWidth()) {
                    MochiButton(
                        onClick = {},
                        style = MochiButtonStyle.ProminentGlass,
                        modifier = Modifier.weight(1f),
                    ) {
                        Text("ProminentGlass")
                    }
                    MochiButton(
                        onClick = {},
                        style = MochiButtonStyle.Glass,
                        modifier = Modifier.weight(1f),
                    ) {
                        Text("Glass")
                    }
                }
            }
        }
    }
}

@Composable
private fun TileIcon(name: String, container: Color, tint: Color) {
    Box(
        modifier = Modifier.size(28.dp).background(container, MochiRoundedRectangle(8.dp)),
        contentAlignment = Alignment.Center,
    ) {
        MochiLucideIcon(name = name, size = 16.dp, tint = tint)
    }
}
