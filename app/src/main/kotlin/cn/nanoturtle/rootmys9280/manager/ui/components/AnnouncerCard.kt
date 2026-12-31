package cn.nanoturtle.rootmys9280.manager.ui.components

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import cn.nanoturtle.rootmys9280.manager.R
import cn.nanoturtle.rootmys9280.manager.rootmy.Announcer
import ui.feice.mochi.basic.MochiButton
import ui.feice.mochi.basic.MochiButtonDefaults
import ui.feice.mochi.basic.MochiButtonStyle
import ui.feice.mochi.basic.Text
import ui.feice.mochi.icons.MochiLucideIcon
import ui.feice.mochi.list.MochiListCard
import ui.feice.mochi.list.MochiListDefaults
import ui.feice.mochi.theme.MochiTheme

/**
 * 公告卡片（MochiUI 版）：使用 G2 连续曲率 [MochiListCard] + [MochiLucideIcon]。
 *
 * 只做三件事：显示文案、打开 http/https 链接、执行白名单动作。
 * **不接受服务端下发的任意行为** —— 见 [Announcer] 顶部的约束说明。
 */
@Composable
fun AnnouncerCard(
    items: List<Announcer.Item>,
    onOpenItem: (Announcer.Item) -> Unit,
    /** 传 null 表示这张卡不给关闭按钮（例如详情页里所有公告都要能看到）。 */
    onDismiss: ((Announcer.Item) -> Unit)? = null,
    onOpenLink: (String) -> Unit,
    onAction: (Announcer.Item) -> Unit,
    modifier: Modifier = Modifier,
    maxVisible: Int = 2,
    onOpenAll: (() -> Unit)? = null,
) {
    if (items.isEmpty() && onOpenAll == null) return

    Column(
        modifier = modifier.fillMaxWidth().padding(start = 16.dp, end = 16.dp, top = 16.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        if (onOpenAll != null) {
            Row(
                modifier = Modifier.fillMaxWidth().padding(horizontal = 4.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = stringResource(R.string.announce_section_title),
                    style = MochiTheme.textStyles.navTitle,
                    color = MochiTheme.colorScheme.onSurfaceVariant,
                )
                Spacer(Modifier.weight(1f))
                MochiButton(
                    onClick = onOpenAll,
                    style = MochiButtonStyle.Text,
                    minHeight = 32.dp,
                    contentPadding = PaddingValues(horizontal = 8.dp, vertical = 4.dp),
                ) {
                    Text(
                        text = stringResource(R.string.announce_view_all),
                        style = MochiTheme.textStyles.subhead.copy(fontWeight = FontWeight.Medium),
                        color = MochiTheme.colorScheme.primary,
                    )
                }
            }
        }
        items.take(maxVisible).forEach { item ->
            val (iconName, container, content) = styleOf(item.level)
            val defaults = MochiListDefaults.colors()
            val cardColors =
                MochiListDefaults.colors(
                    container = container,
                    content = content,
                    secondary = content,
                    divider = defaults.divider,
                )
            MochiListCard(
                colors = cardColors,
                showDividers = false,
                modifier = Modifier.fillMaxWidth(),
            ) {
                Row(
                    modifier =
                        Modifier.fillMaxWidth()
                            .clickable { onOpenItem(item) }
                            .padding(start = 16.dp, top = 14.dp, end = 8.dp, bottom = 10.dp),
                    verticalAlignment = Alignment.Top,
                ) {
                    MochiLucideIcon(
                        name = iconName,
                        size = 20.dp,
                        tint = content,
                        modifier = Modifier.padding(top = 1.dp),
                    )
                    Spacer(Modifier.width(12.dp))
                    Column(Modifier.weight(1f)) {
                        Text(
                            text = item.title,
                            style =
                                MochiTheme.textStyles.titleSmall.copy(
                                    fontWeight = FontWeight.SemiBold
                                ),
                            color = content,
                        )
                        if (item.body.isNotBlank()) {
                            Spacer(Modifier.height(4.dp))
                            Text(
                                text = item.body,
                                style = MochiTheme.textStyles.footnote,
                                color = content,
                                maxLines = 6,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                        val hasLink = item.link != null
                        val hasAction =
                            item.action != Announcer.Action.NONE &&
                                item.action != Announcer.Action.DISMISS
                        if (hasLink || hasAction) {
                            Spacer(Modifier.height(6.dp))
                            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                if (hasLink) {
                                    MochiButton(
                                        onClick = { onOpenLink(item.link) },
                                        style = MochiButtonStyle.Text,
                                        colors =
                                            MochiButtonDefaults.colors(MochiButtonStyle.Text)
                                                .copy(content = content),
                                        minHeight = 32.dp,
                                        contentPadding =
                                            PaddingValues(horizontal = 8.dp, vertical = 4.dp),
                                    ) {
                                        Text(
                                            text = item.linkText,
                                            style =
                                                MochiTheme.textStyles.footnote.copy(
                                                    fontWeight = FontWeight.SemiBold
                                                ),
                                            color = content,
                                        )
                                    }
                                }
                                if (hasAction) {
                                    MochiButton(
                                        onClick = { onAction(item) },
                                        style = MochiButtonStyle.Text,
                                        colors =
                                            MochiButtonDefaults.colors(MochiButtonStyle.Text)
                                                .copy(content = content),
                                        minHeight = 32.dp,
                                        contentPadding =
                                            PaddingValues(horizontal = 8.dp, vertical = 4.dp),
                                    ) {
                                        Text(
                                            text = item.actionText,
                                            style =
                                                MochiTheme.textStyles.footnote.copy(
                                                    fontWeight = FontWeight.SemiBold
                                                ),
                                            color = content,
                                        )
                                    }
                                }
                            }
                        }
                    }
                    if (onDismiss != null) {
                        MochiButton(
                            onClick = { onDismiss(item) },
                            style = MochiButtonStyle.Text,
                            minHeight = 32.dp,
                            contentPadding = PaddingValues(6.dp),
                        ) {
                            MochiLucideIcon(name = "x", size = 18.dp, tint = content)
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun styleOf(level: Announcer.Level): Triple<String, Color, Color> {
    val colors = MochiTheme.colorScheme
    return when (level) {
        Announcer.Level.WARN ->
            Triple("zap", colors.tertiaryContainer, colors.onTertiaryContainer)
        Announcer.Level.CRITICAL ->
            Triple("bell", colors.errorContainer, colors.onErrorContainer)
        Announcer.Level.UPDATE ->
            Triple("download", colors.primaryContainer, colors.onPrimaryContainer)
        Announcer.Level.INFO ->
            Triple("info", colors.surfaceContainerHigh, colors.onSurfaceVariant)
    }
}
