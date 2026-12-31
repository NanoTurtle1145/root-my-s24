package cn.nanoturtle.rootmys9280.manager.ui.screens.feedback

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import cn.nanoturtle.rootmys9280.manager.R
import cn.nanoturtle.rootmys9280.manager.di.ServiceLocator
import cn.nanoturtle.rootmys9280.manager.rootmy.LogSharing
import cn.nanoturtle.rootmys9280.manager.rootmy.LogUploader
import cn.nanoturtle.rootmys9280.manager.rootmy.OnboardingPrefs
import cn.nanoturtle.rootmys9280.manager.rootmy.RootViewModel
import cn.nanoturtle.rootmys9280.manager.ui.theme.VectorMono
import kotlinx.coroutines.launch
import ui.feice.mochi.basic.MochiActivityIndicator
import ui.feice.mochi.basic.MochiButton
import ui.feice.mochi.basic.MochiButtonStyle
import ui.feice.mochi.basic.MochiSwitch
import ui.feice.mochi.basic.MochiTextField
import ui.feice.mochi.basic.Text
import ui.feice.mochi.list.MochiListCard
import ui.feice.mochi.list.MochiListRow
import ui.feice.mochi.list.MochiListSection
import ui.feice.mochi.list.MochiListStatusChip
import ui.feice.mochi.navigation.MochiBackButton
import ui.feice.mochi.navigation.MochiCompactTitleScaffold
import ui.feice.mochi.theme.MochiTheme

/**
 * 问题反馈（MochiUI 版）。
 */
@Composable
fun FeedbackScreen(onNavigateBack: () -> Unit) {
    val context = LocalContext.current
    val vm = ServiceLocator.rootViewModel
    val state by vm.state.collectAsStateWithLifecycle()
    val scope = rememberCoroutineScope()

    var kind by remember { mutableStateOf<RootViewModel.FeedbackKind?>(null) }
    var note by remember { mutableStateOf("") }
    var attachLog by remember {
        mutableStateOf(OnboardingPrefs.logSharing(context) != LogSharing.NEVER)
    }
    var result by remember { mutableStateOf<String?>(null) }
    var sending by remember { mutableStateOf(false) }
    var lastToken by remember { mutableStateOf<String?>(null) }
    val savedTokens = remember { vm.savedFeedbackTokens }

    val info = remember(state.logLines.size) { vm.feedbackInfo() }
    val kinds = RootViewModel.FeedbackKind.entries

    MochiCompactTitleScaffold(
        title = stringResource(R.string.feedback_title),
        subtitle = stringResource(R.string.feedback_subtitle),
        navigationIcon = { MochiBackButton(onClick = onNavigateBack) },
    ) {
        MochiListSection(header = stringResource(R.string.feedback_kind_label)) {
            kinds.forEach { k ->
                MochiListRow(
                    title = stringResource(kindLabel(k)),
                    checked = kind == k,
                    onClick = { kind = k },
                )
            }
        }

        MochiListSection(header = stringResource(R.string.feedback_note_label)) {
            MochiTextField(
                value = note,
                onValueChange = { note = it.take(500) },
                placeholder = stringResource(R.string.feedback_note_hint),
                singleLine = false,
                maxLines = 6,
                modifier = Modifier.fillMaxWidth().padding(12.dp),
            )
        }

        MochiListSection(header = stringResource(R.string.feedback_info_label)) {
            Column(
                modifier = Modifier.fillMaxWidth().padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                info.forEach { (k, v) ->
                    Row(Modifier.fillMaxWidth()) {
                        Text(
                            text = k,
                            style = VectorMono,
                            color = MochiTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.width(96.dp),
                        )
                        Text(text = v, style = VectorMono, color = MochiTheme.colorScheme.onSurface)
                    }
                }
            }
        }

        MochiListSection {
            MochiListRow(
                title = stringResource(R.string.feedback_attach_log),
                subtitle = stringResource(R.string.feedback_attach_log_summary),
                trailing = {
                    MochiSwitch(checked = attachLog, onCheckedChange = { attachLog = it })
                },
                onClick = { attachLog = !attachLog },
            )
        }

        MochiButton(
            onClick = {
                val selected = kind ?: return@MochiButton
                sending = true
                result = null
                scope.launch {
                    val r = vm.submitFeedback(selected, note, attachLog)
                    result = r.message
                    lastToken = r.token
                    sending = false
                }
            },
            enabled = kind != null && !sending,
            style = MochiButtonStyle.Filled,
            modifier = Modifier.fillMaxWidth(),
        ) {
            if (sending) {
                MochiActivityIndicator(size = 18.dp, color = MochiTheme.colorScheme.onPrimary)
            } else {
                Text(stringResource(R.string.feedback_submit))
            }
        }

        result?.let { msg ->
            Text(
                text = msg,
                style = MochiTheme.textStyles.subhead.copy(fontWeight = FontWeight.Medium),
                color = MochiTheme.colorScheme.primary,
                modifier = Modifier.padding(horizontal = 4.dp),
            )
        }
        if (lastToken != null) {
            Text(
                text = stringResource(R.string.feedback_token_saved_hint),
                style = MochiTheme.textStyles.footnote,
                color = MochiTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(horizontal = 4.dp),
            )
        }

        if (savedTokens.isNotEmpty()) {
            MochiListSection(header = stringResource(R.string.feedback_mine_label)) {
                savedTokens.forEach { token ->
                    FeedbackReplyCard(token = token, vm = vm)
                }
            }
        }
    }
}

@Composable
private fun FeedbackReplyCard(token: String, vm: RootViewModel) {
    val scope = rememberCoroutineScope()
    var data by remember { mutableStateOf<LogUploader.FeedbackReply?>(null) }
    var loading by remember { mutableStateOf(false) }
    var opened by remember { mutableStateOf(false) }

    fun load() {
        scope.launch {
            loading = true
            data = vm.fetchFeedbackReply(token)
            loading = false
        }
    }

    LaunchedEffect(token) {
        if (data == null) load()
    }

    val detail = data
    val statusText =
        when (detail?.status) {
            LogUploader.FeedbackReply.Status.REPLIED -> stringResource(R.string.feedback_mine_replied)
            LogUploader.FeedbackReply.Status.PENDING -> stringResource(R.string.feedback_mine_no_reply)
            LogUploader.FeedbackReply.Status.NOT_FOUND -> stringResource(R.string.feedback_mine_gone)
            LogUploader.FeedbackReply.Status.ERROR -> stringResource(R.string.feedback_mine_failed)
            null -> stringResource(R.string.feedback_mine_loading)
        }
    val (chipBg, chipFg) =
        when (detail?.status) {
            LogUploader.FeedbackReply.Status.REPLIED ->
                MochiTheme.colorScheme.primaryContainer to MochiTheme.colorScheme.onPrimaryContainer
            LogUploader.FeedbackReply.Status.ERROR ->
                MochiTheme.colorScheme.errorContainer to MochiTheme.colorScheme.onErrorContainer
            else ->
                MochiTheme.colorScheme.surfaceContainerHighest to
                    MochiTheme.colorScheme.onSurfaceVariant
        }

    Column(
        modifier = Modifier.fillMaxWidth().padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Text(
                text = stringResource(R.string.feedback_mine_item, token.take(8)),
                style = MochiTheme.textStyles.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                color = MochiTheme.colorScheme.onSurface,
                modifier = Modifier.weight(1f),
            )
            MochiListStatusChip(text = statusText, containerColor = chipBg, contentColor = chipFg)
            MochiButton(
                onClick = { load() },
                enabled = !loading,
                style = MochiButtonStyle.Text,
                minHeight = 32.dp,
                contentPadding = PaddingValues(horizontal = 8.dp, vertical = 4.dp),
            ) {
                Text(stringResource(R.string.feedback_mine_refresh))
            }
        }
        if (detail != null && detail.status != LogUploader.FeedbackReply.Status.NOT_FOUND) {
            val meta =
                listOf(detail.kind.let { feedbackKindLabel(it) }, detail.receivedAt)
                    .filter { it.isNotBlank() }
                    .joinToString(" · ")
            if (meta.isNotBlank()) {
                Text(
                    text = meta,
                    style = MochiTheme.textStyles.footnote,
                    color = MochiTheme.colorScheme.onSurfaceVariant,
                )
            }
            if (detail.note.isNotBlank()) {
                val long = detail.note.length > 80
                Text(
                    text = if (opened || !long) detail.note else detail.note.take(80) + "…",
                    style = MochiTheme.textStyles.subhead,
                    color = MochiTheme.colorScheme.onSurface,
                )
                if (!opened && long) {
                    MochiButton(
                        onClick = { opened = true },
                        style = MochiButtonStyle.Text,
                        minHeight = 32.dp,
                        contentPadding = PaddingValues(horizontal = 4.dp, vertical = 2.dp),
                    ) {
                        Text(stringResource(R.string.feedback_mine_expand))
                    }
                }
            }
            when (detail.status) {
                LogUploader.FeedbackReply.Status.REPLIED -> {
                    Text(
                        text =
                            if (detail.repliedAt.isNotBlank())
                                stringResource(R.string.feedback_mine_replied_at, detail.repliedAt)
                            else stringResource(R.string.feedback_mine_replied),
                        style = MochiTheme.textStyles.footnote.copy(fontWeight = FontWeight.SemiBold),
                        color = MochiTheme.colorScheme.primary,
                    )
                    Text(
                        text = detail.reply,
                        style = MochiTheme.textStyles.subhead,
                        color = MochiTheme.colorScheme.onSurface,
                    )
                }
                LogUploader.FeedbackReply.Status.ERROR -> {
                    Text(
                        text = stringResource(R.string.feedback_mine_error, detail.error),
                        style = MochiTheme.textStyles.footnote,
                        color = MochiTheme.colorScheme.error,
                    )
                }
                else -> Unit
            }
        }
    }
}

@Composable
private fun feedbackKindLabel(kind: String): String {
    val id =
        when (kind.uppercase()) {
            "NEVER_ROOT" -> R.string.feedback_kind_never_root
            "STUCK" -> R.string.feedback_kind_stuck
            "AFTER_ROOT" -> R.string.feedback_kind_after_root
            "UI" -> R.string.feedback_kind_ui
            "OTHER" -> R.string.feedback_kind_other
            else -> 0
        }
    return if (id != 0) stringResource(id) else kind
}

private fun kindLabel(kind: RootViewModel.FeedbackKind): Int =
    when (kind) {
        RootViewModel.FeedbackKind.NEVER_ROOT -> R.string.feedback_kind_never_root
        RootViewModel.FeedbackKind.STUCK -> R.string.feedback_kind_stuck
        RootViewModel.FeedbackKind.AFTER_ROOT -> R.string.feedback_kind_after_root
        RootViewModel.FeedbackKind.UI -> R.string.feedback_kind_ui
        RootViewModel.FeedbackKind.OTHER -> R.string.feedback_kind_other
    }
