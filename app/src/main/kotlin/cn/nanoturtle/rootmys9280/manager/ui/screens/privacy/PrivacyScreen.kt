package cn.nanoturtle.rootmys9280.manager.ui.screens.privacy

import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import cn.nanoturtle.rootmys9280.manager.R
import cn.nanoturtle.rootmys9280.manager.ui.components.MarkdownBlockView
import cn.nanoturtle.rootmys9280.manager.ui.components.parseMarkdown
import ui.feice.mochi.navigation.MochiBackButton
import ui.feice.mochi.navigation.MochiLazyCompactTitleScaffold

/**
 * 隐私政策页（MochiUI 版）：渲染打包进 assets 的 `privacy.md`。
 */
@Composable
fun PrivacyScreen(onNavigateBack: () -> Unit, onOpenUrl: (String) -> Unit) {
    val context = LocalContext.current
    val markdown = remember {
        runCatching {
                context.assets.open("privacy.md").bufferedReader(Charsets.UTF_8).use { it.readText() }
            }
            .getOrDefault("")
    }
    val blocks = remember(markdown) { parseMarkdown(markdown) }

    MochiLazyCompactTitleScaffold(
        title = stringResource(R.string.privacy_screen_title),
        navigationIcon = { MochiBackButton(onClick = onNavigateBack) },
    ) {
        itemsIndexed(blocks, key = { index, _ -> index }) { _, block ->
            MarkdownBlockView(
                block = block,
                onLink = onOpenUrl,
                modifier = Modifier.fillMaxWidth(),
            )
        }
    }
}
