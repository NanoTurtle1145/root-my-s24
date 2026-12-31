package cn.nanoturtle.rootmys9280.manager.ui.screens.wiki

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import cn.nanoturtle.rootmys9280.manager.R
import ui.feice.mochi.basic.Text
import ui.feice.mochi.icons.MochiLucideIcon
import ui.feice.mochi.list.MochiListCard
import ui.feice.mochi.list.MochiListDefaults
import ui.feice.mochi.navigation.MochiBackButton
import ui.feice.mochi.navigation.MochiCompactTitleScaffold
import ui.feice.mochi.theme.MochiTheme

/**
 * 必读指南（MochiUI 版）：临时 Root 的原理、重启即恢复、以及会导致变砖的误操作。
 */
@Composable
fun WikiScreen(onNavigateBack: () -> Unit) {
    MochiCompactTitleScaffold(
        title = stringResource(R.string.wiki_screen_title),
        navigationIcon = { MochiBackButton(onClick = onNavigateBack) },
    ) {
        WikiContent(showHeader = false)
    }
}

/** 指南正文本体（不含页面壳），供引导页与独立页面共用。 */
@Composable
fun WikiContent(modifier: Modifier = Modifier, showHeader: Boolean = true) {
    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        if (showHeader) {
            Column(modifier = Modifier.padding(horizontal = 4.dp, vertical = 8.dp)) {
                Text(
                    text = stringResource(R.string.wiki_screen_title),
                    style = MochiTheme.textStyles.largeTitle,
                    color = MochiTheme.colorScheme.onSurface,
                )
                Spacer(Modifier.height(4.dp))
                Text(
                    text = stringResource(R.string.wiki_subtitle),
                    style = MochiTheme.textStyles.subhead,
                    color = MochiTheme.colorScheme.onSurfaceVariant,
                )
            }
        }

        WikiCard(
            iconName = "lock-open",
            title = stringResource(R.string.wiki_temp_title),
            body = stringResource(R.string.wiki_temp_body),
            container = MochiTheme.colorScheme.primaryContainer,
            onContainer = MochiTheme.colorScheme.onPrimaryContainer,
        )

        WikiCard(
            iconName = "rotate-ccw",
            title = stringResource(R.string.wiki_reboot_title),
            body = stringResource(R.string.wiki_reboot_body),
            container = MochiTheme.colorScheme.surfaceContainer,
            onContainer = MochiTheme.colorScheme.onSurface,
        )

        WikiCard(
            iconName = "zap",
            title = stringResource(R.string.wiki_warn_title),
            body = stringResource(R.string.wiki_warn_body),
            container = MochiTheme.colorScheme.errorContainer,
            onContainer = MochiTheme.colorScheme.onErrorContainer,
        )

        WikiCard(
            iconName = "check",
            title = stringResource(R.string.wiki_steps_title),
            body = stringResource(R.string.wiki_steps_body),
            container = MochiTheme.colorScheme.surfaceContainer,
            onContainer = MochiTheme.colorScheme.onSurface,
        )

        Text(
            text = stringResource(R.string.wiki_footer),
            style = MochiTheme.textStyles.footnote,
            color = MochiTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(horizontal = 4.dp, vertical = 4.dp),
        )
    }
}

@Composable
private fun WikiCard(
    iconName: String,
    title: String,
    body: String,
    container: Color,
    onContainer: Color,
) {
    val cardColors =
        MochiListDefaults.colors(
            container = container,
            content = onContainer,
            secondary = onContainer,
        )
    MochiListCard(colors = cardColors, showDividers = false, modifier = Modifier.fillMaxWidth()) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                MochiLucideIcon(name = iconName, size = 20.dp, tint = onContainer)
                Spacer(Modifier.width(8.dp))
                Text(
                    text = title,
                    style = MochiTheme.textStyles.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                    color = onContainer,
                )
            }
            Text(
                text = body,
                style = MochiTheme.textStyles.subhead,
                color = onContainer,
            )
        }
    }
}
