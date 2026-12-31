package cn.nanoturtle.rootmys9280.manager.ui.screens.logs

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.os.Bundle
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import cn.nanoturtle.rootmys9280.manager.R
import cn.nanoturtle.rootmys9280.manager.rootmy.RunLogStore
import cn.nanoturtle.rootmys9280.manager.ui.navigation.applyHorizontalCloseTransitionLegacy
import cn.nanoturtle.rootmys9280.manager.ui.navigation.applyHorizontalSlideTransitions
import cn.nanoturtle.rootmys9280.manager.ui.theme.LocalizedContent
import cn.nanoturtle.rootmys9280.manager.ui.theme.VectorTheme
import ui.feice.mochi.basic.MochiBarIconButton
import ui.feice.mochi.basic.MochiSheet
import ui.feice.mochi.basic.MochiSheetContent
import ui.feice.mochi.basic.MochiSheetHeader
import ui.feice.mochi.basic.Text
import ui.feice.mochi.basic.mochiSheetBackdrop
import ui.feice.mochi.basic.rememberMochiSheetState
import ui.feice.mochi.icons.MochiLucideIcon
import ui.feice.mochi.list.MochiListCard
import ui.feice.mochi.list.MochiListRow
import ui.feice.mochi.list.MochiListSection
import ui.feice.mochi.navigation.MochiBackButton
import ui.feice.mochi.navigation.MochiCompactTitleScaffold
import ui.feice.mochi.theme.MochiTheme

/**
 * 本机历史运行日志页（MochiUI 版）：使用 [MochiCompactTitleScaffold] + 可拖拽玻璃→实色 [MochiSheet]。
 */
class RunLogHistoryActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        enableEdgeToEdge()
        super.onCreate(savedInstanceState)
        applyHorizontalSlideTransitions()
        setContent {
            LocalizedContent {
                VectorTheme {
                    RunLogHistoryContent(onBack = { finish() })
                }
            }
        }
    }

    override fun finish() {
        super.finish()
        applyHorizontalCloseTransitionLegacy()
    }
}

@Composable
private fun RunLogHistoryContent(onBack: () -> Unit) {
    val context = LocalContext.current
    val entries = remember { RunLogStore.list(context) }
    var viewing by remember { mutableStateOf<Pair<String, String>?>(null) }
    val sheetState = rememberMochiSheetState()

    Box(modifier = Modifier.fillMaxSize()) {
        MochiCompactTitleScaffold(
            title = stringResource(R.string.logs_history_title, entries.size),
            navigationIcon = { MochiBackButton(onClick = onBack) },
            modifier = Modifier.fillMaxSize().mochiSheetBackdrop(sheetState),
        ) {
            if (entries.isEmpty()) {
                MochiListCard(showDividers = false) {
                    Box(
                        modifier = Modifier.fillMaxWidth().padding(vertical = 48.dp, horizontal = 16.dp),
                        contentAlignment = Alignment.Center,
                    ) {
                        Text(
                            text = stringResource(R.string.logs_history_empty),
                            style = MochiTheme.textStyles.subhead,
                            color = MochiTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
            } else {
                MochiListSection {
                    entries.forEach { entry ->
                        MochiListRow(
                            title = entry.code,
                            subtitle = "${entry.timeLabel()}  ${entry.outcome}",
                            value = stringResource(R.string.logs_history_view),
                            leading = {
                                MochiLucideIcon("file-text", tint = MochiTheme.colorScheme.primary)
                            },
                            chevron = true,
                            onClick = {
                                viewing =
                                    entry.code to (RunLogStore.read(context, entry.code) ?: "")
                                sheetState.show()
                            },
                        )
                    }
                }
            }
        }

        MochiSheet(state = sheetState) {
            val current = viewing
            MochiSheetHeader(
                title =
                    if (current != null) stringResource(R.string.logs_history_detail, current.first)
                    else stringResource(R.string.logs_history_title, entries.size),
                actions = {
                    if (current != null) {
                        MochiBarIconButton(
                            onClick = {
                                val cm =
                                    context.getSystemService(Context.CLIPBOARD_SERVICE)
                                        as ClipboardManager
                                cm.setPrimaryClip(ClipData.newPlainText("run-log-code", current.first))
                                Toast.makeText(
                                        context,
                                        context.getString(R.string.logs_code_copied, current.first),
                                        Toast.LENGTH_SHORT,
                                    )
                                    .show()
                            },
                        ) {
                            MochiLucideIcon("copy", tint = MochiTheme.colorScheme.onSurface)
                        }
                    }
                    MochiBarIconButton(onClick = { sheetState.hide() }) {
                        MochiLucideIcon("x", tint = MochiTheme.colorScheme.onSurface)
                    }
                },
            )
            MochiSheetContent {
                if (current != null) {
                    MochiListCard(showDividers = false) {
                        Text(
                            text = current.second,
                            style =
                                MochiTheme.textStyles.footnote.copy(
                                    fontFamily = FontFamily.Monospace,
                                    fontSize = 11.5.sp,
                                    lineHeight = 16.sp,
                                ),
                            color = MochiTheme.colorScheme.onSurface,
                            modifier = Modifier.fillMaxWidth().padding(14.dp),
                        )
                    }
                }
            }
        }
    }
}
