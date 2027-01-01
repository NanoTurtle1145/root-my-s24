package cn.nanoturtle.rootmys9280.manager.ui.screens.logs

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.widget.Toast
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import cn.nanoturtle.rootmys9280.manager.R
import cn.nanoturtle.rootmys9280.manager.di.ServiceLocator
import cn.nanoturtle.rootmys9280.manager.rootmy.RootViewModel
import kotlinx.collections.immutable.persistentListOf
import kotlinx.coroutines.launch
import ui.feice.mochi.basic.MochiActivityIndicator
import ui.feice.mochi.basic.MochiButton
import ui.feice.mochi.basic.MochiButtonStyle
import ui.feice.mochi.basic.MochiDialog
import ui.feice.mochi.basic.MochiDialogAction
import ui.feice.mochi.basic.MochiDialogActionRole
import ui.feice.mochi.basic.Text
import ui.feice.mochi.icons.MochiLucideIcon
import ui.feice.mochi.list.MochiListCard
import ui.feice.mochi.navigation.MochiTabReselectHandler
import ui.feice.mochi.navigation.MochiTabScaffoldDefaults
import ui.feice.mochi.shape.MochiRoundedRectangle
import ui.feice.mochi.theme.MochiDefaults
import ui.feice.mochi.theme.MochiTheme

/**
 * 运行日志 tab（MochiUI 版）：
 * 顶部标题、状态行与 6 个操作按钮常驻固定（不会随自动滚底被卷走），
 * 下方日志区域采用紧凑分组终端行距。
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun LogsScreen(
    vm: RootViewModel = ServiceLocator.rootViewModel,
) {
    val state by vm.state.collectAsStateWithLifecycle()
    val context = LocalContext.current
    var brief by remember { mutableStateOf(false) }
    val listState = rememberLazyListState()
    val scope = rememberCoroutineScope()
    val lastLogCode by vm.lastLogCode.collectAsStateWithLifecycle()
    var showSoftReboot by remember { mutableStateOf(false) }

    val shown = if (brief) state.logLines.filter { it.summary } else state.logLines
    // 98260 late-load 之后要重跑 module stage 再重启 zygote，Zygisk/LSPosed 才注入。
    // 3.3.x 走补丁版 `ksud soft-reboot`；3.2.5 的 ksud 没有该补丁，由
    // SamTimerUserService.softReboot 改跑 `ksud post-fs-data` + `ksud services`
    // + `setprop ctl.restart zygote`（官方 soft-reboot 的 stop/start 在 KDP 上可能变真重启）。
    val ksuVer = vm.ksuVersionEffective(vm.firmwareVersion)
    val canSoftReboot =
        state.rooted &&
            vm.firmwareVersion.engine == RootViewModel.Engine.POSIX_CPUTIMERS_98260 &&
            (ksuVer.startsWith("3.3") || ksuVer == "3.2.5")

    MochiTabReselectHandler {
        if (shown.isNotEmpty()) listState.animateScrollToItem(0)
    }

    LaunchedEffect(shown.size, brief) {
        if (shown.isNotEmpty()) listState.scrollToItem(shown.lastIndex)
    }

    fun copyCode() {
        val code = lastLogCode
        if (code == null) {
            Toast.makeText(
                    context,
                    context.getString(R.string.logs_code_none),
                    Toast.LENGTH_SHORT,
                )
                .show()
        } else {
            val cm =
                context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
            cm.setPrimaryClip(ClipData.newPlainText("run-log-code", code))
            Toast.makeText(
                    context,
                    context.getString(R.string.logs_code_copied, code),
                    Toast.LENGTH_SHORT,
                )
                .show()
        }
    }

    Box(modifier = Modifier.fillMaxSize().background(MochiDefaults.groupedBackground())) {
        Column(modifier = Modifier.fillMaxSize().statusBarsPadding()) {
            // 固定顶栏：标题 + 副标题 + 运行状态 / 行数 / 日志编号
            Column(
                modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 10.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                Text(
                    text = stringResource(R.string.logs_title),
                    style = MochiTheme.textStyles.largeTitle,
                    color = MochiTheme.colorScheme.onSurface,
                )
                Text(
                    text = stringResource(R.string.logs_subtitle),
                    style = MochiTheme.textStyles.footnote,
                    color = MochiTheme.colorScheme.onSurfaceVariant,
                )
                if (shown.isNotEmpty() || state.busy || lastLogCode != null) {
                    Row(
                        modifier = Modifier.fillMaxWidth().padding(top = 2.dp),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        if (state.busy) {
                            MochiActivityIndicator(size = 14.dp)
                        }
                        if (shown.isNotEmpty()) {
                            Text(
                                text = stringResource(R.string.logs_line_count, shown.size),
                                style =
                                    MochiTheme.textStyles.footnote.copy(
                                        fontFamily = FontFamily.Monospace,
                                    ),
                                color = MochiTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                        val code = lastLogCode
                        if (code != null) {
                            Text(
                                text = stringResource(R.string.logs_code_badge, code),
                                style =
                                    MochiTheme.textStyles.footnote.copy(
                                        fontFamily = FontFamily.Monospace,
                                        fontWeight = FontWeight.Medium,
                                    ),
                                color = MochiTheme.colorScheme.primary,
                                modifier =
                                    Modifier.clip(MochiRoundedRectangle(6.dp))
                                        .background(
                                            MochiTheme.colorScheme.primaryContainer.copy(alpha = 0.6f)
                                        )
                                        .clickable { copyCode() }
                                        .padding(horizontal = 8.dp, vertical = 2.dp),
                            )
                        }
                    }
                }
            }

            // 固定 6 键操作栏
            FlowRow(
                modifier = Modifier.fillMaxWidth().padding(start = 16.dp, end = 16.dp, bottom = 10.dp),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                CompactActionButton(
                    icon = if (brief) "scroll-text" else "eye",
                    text =
                        if (brief) stringResource(R.string.logs_detail)
                        else stringResource(R.string.logs_brief),
                    onClick = { brief = !brief },
                )
                CompactActionButton(
                    icon = "download",
                    text = stringResource(R.string.logs_export),
                    onClick = {
                        scope.launch {
                            val result = vm.dumpLog()
                            Toast.makeText(context, result, Toast.LENGTH_LONG).show()
                        }
                    },
                )
                CompactActionButton(
                    icon = "cloud-upload",
                    text = stringResource(R.string.logs_upload),
                    onClick = {
                        scope.launch {
                            val result = vm.uploadLog(RootViewModel.SOURCE_MANUAL)
                            Toast.makeText(context, result, Toast.LENGTH_LONG).show()
                        }
                    },
                )
                CompactActionButton(
                    icon = "copy",
                    text = stringResource(R.string.logs_copy_code),
                    onClick = { copyCode() },
                )
                CompactActionButton(
                    icon = "clock",
                    text = stringResource(R.string.logs_history_button),
                    onClick = {
                        context.startActivity(
                            Intent(context, RunLogHistoryActivity::class.java),
                        )
                    },
                )
                CompactActionButton(
                    icon = "trash",
                    text = stringResource(R.string.logs_clear),
                    onClick = { vm.clearLog() },
                )
            }

            // 紧凑终端日志列表
            Box(
                modifier = Modifier.weight(1f).fillMaxWidth().padding(horizontal = 16.dp),
            ) {
                if (shown.isEmpty()) {
                    MochiListCard(showDividers = false, modifier = Modifier.fillMaxWidth()) {
                        Box(
                            modifier = Modifier.fillMaxWidth().padding(vertical = 48.dp, horizontal = 16.dp),
                            contentAlignment = Alignment.Center,
                        ) {
                            Text(
                                text =
                                    if (brief) stringResource(R.string.logs_empty_brief)
                                    else stringResource(R.string.logs_empty),
                                style = MochiTheme.textStyles.subhead,
                                color = MochiTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }
                } else {
                    LazyColumn(
                        state = listState,
                        modifier = Modifier.fillMaxSize(),
                        verticalArrangement = Arrangement.spacedBy(2.dp),
                        contentPadding =
                            PaddingValues(
                                top = 2.dp,
                                bottom =
                                    MochiTabScaffoldDefaults.contentBottomPadding() +
                                        if (canSoftReboot) 64.dp else 0.dp,
                            ),
                    ) {
                        itemsIndexed(
                            shown,
                            key = { index, line -> "$index-${line.text.hashCode()}" },
                        ) { index, line ->
                            val isFirst = index == 0
                            val isLast = index == shown.lastIndex
                            val shape =
                                RoundedCornerShape(
                                    topStart = if (isFirst) 18.dp else 2.dp,
                                    topEnd = if (isFirst) 18.dp else 2.dp,
                                    bottomStart = if (isLast) 18.dp else 2.dp,
                                    bottomEnd = if (isLast) 18.dp else 2.dp,
                                )
                            val bg =
                                if (line.summary) {
                                    MochiTheme.colorScheme.primaryContainer.copy(alpha = 0.42f)
                                } else {
                                    MochiDefaults.groupedContainer()
                                }
                            Box(
                                modifier =
                                    Modifier.fillMaxWidth()
                                        .clip(shape)
                                        .background(bg)
                                        .animateItem(),
                            ) {
                                Text(
                                    text = line.text,
                                    style =
                                        MochiTheme.textStyles.footnote.copy(
                                            fontSize = 12.sp,
                                            lineHeight = 15.5.sp,
                                            fontFamily = FontFamily.Monospace,
                                            fontWeight =
                                                if (line.summary) FontWeight.Bold
                                                else FontWeight.Normal,
                                        ),
                                    color =
                                        if (line.summary) MochiTheme.colorScheme.primary
                                        else MochiTheme.colorScheme.onSurfaceVariant,
                                    modifier =
                                        Modifier.fillMaxWidth()
                                            .padding(horizontal = 10.dp, vertical = 3.dp),
                                )
                            }
                        }
                    }
                }
            }
        }

        AnimatedVisibility(
            visible = canSoftReboot,
            enter =
                slideInVertically(MaterialTheme.motionScheme.defaultSpatialSpec<IntOffset>()) { it } +
                    fadeIn(MaterialTheme.motionScheme.defaultEffectsSpec()),
            exit =
                slideOutVertically(MaterialTheme.motionScheme.defaultSpatialSpec<IntOffset>()) { it } +
                    fadeOut(MaterialTheme.motionScheme.defaultEffectsSpec()),
            modifier =
                Modifier.align(Alignment.BottomCenter)
                    .padding(bottom = MochiTabScaffoldDefaults.contentBottomPadding() + 4.dp),
        ) {
            MochiButton(
                onClick = { showSoftReboot = true },
                style = MochiButtonStyle.ProminentGlass,
                minHeight = 44.dp,
            ) {
                MochiLucideIcon("power", size = 16.dp, tint = MochiTheme.colorScheme.onPrimary)
                Spacer(Modifier.width(6.dp))
                Text(stringResource(R.string.logs_soft_reboot))
            }
        }

        MochiDialog(
            visible = showSoftReboot,
            onDismissRequest = { showSoftReboot = false },
            title = stringResource(R.string.logs_soft_reboot_title),
            message = stringResource(R.string.logs_soft_reboot_body),
            icon = {
                MochiLucideIcon("power", size = 28.dp, tint = MochiTheme.colorScheme.error)
            },
            actions =
                persistentListOf(
                    MochiDialogAction(
                        label = stringResource(R.string.logs_soft_reboot_cancel),
                        role = MochiDialogActionRole.Cancel,
                        onClick = { showSoftReboot = false },
                    ),
                    MochiDialogAction(
                        label = stringResource(R.string.logs_soft_reboot_confirm),
                        role = MochiDialogActionRole.Destructive,
                        onClick = {
                            showSoftReboot = false
                            scope.launch { vm.softRebootForModules() }
                        },
                    ),
                ),
        )
    }
}

@Composable
private fun CompactActionButton(icon: String, text: String, onClick: () -> Unit) {
    MochiButton(
        onClick = onClick,
        style = MochiButtonStyle.Tonal,
        minHeight = 32.dp,
        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp),
    ) {
        MochiLucideIcon(
            name = icon,
            size = 14.dp,
            tint = MochiTheme.colorScheme.onSurface,
        )
        Spacer(Modifier.width(4.dp))
        Text(
            text = text,
            style = MochiTheme.textStyles.footnote.copy(fontWeight = FontWeight.Medium),
        )
    }
}
