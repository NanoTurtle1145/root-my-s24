package cn.nanoturtle.rootmys9280.manager.ui.screens.announce

import android.content.Intent
import android.net.Uri
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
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
import androidx.compose.ui.unit.dp
import cn.nanoturtle.rootmys9280.manager.R
import cn.nanoturtle.rootmys9280.manager.rootmy.Announcer
import cn.nanoturtle.rootmys9280.manager.ui.components.AnnouncerCard
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import ui.feice.mochi.basic.MochiActivityIndicator
import ui.feice.mochi.basic.MochiBarButton
import ui.feice.mochi.basic.Text
import ui.feice.mochi.list.MochiListCard
import ui.feice.mochi.navigation.MochiBackButton
import ui.feice.mochi.navigation.MochiCompactTitleScaffold
import ui.feice.mochi.theme.MochiTheme

/**
 * 公告列表页（MochiUI 版）。
 */
@Composable
fun AnnouncementsScreen(onNavigateBack: () -> Unit) {
    val context = LocalContext.current
    var items by remember { mutableStateOf<List<Announcer.Item>>(emptyList()) }
    var loading by remember { mutableStateOf(true) }
    val scope = rememberCoroutineScope()

    LaunchedEffect(Unit) {
        items = withContext(Dispatchers.IO) { Announcer.feed(context).all }
        loading = false
    }

    MochiCompactTitleScaffold(
        title = stringResource(R.string.announce_screen_title),
        navigationIcon = { MochiBackButton(onClick = onNavigateBack) },
        actions = {
            MochiBarButton(
                text = stringResource(R.string.announce_restore),
                onClick = {
                    Announcer.clearDismissed(context)
                    loading = true
                    scope.launch {
                        items = withContext(Dispatchers.IO) { Announcer.feed(context).all }
                        loading = false
                    }
                },
            )
        },
    ) {
        when {
            loading -> {
                Box(
                    modifier = Modifier.fillMaxWidth().padding(vertical = 48.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    MochiActivityIndicator(size = 24.dp)
                }
            }

            items.isEmpty() -> {
                MochiListCard(showDividers = false) {
                    Box(
                        modifier = Modifier.fillMaxWidth().padding(vertical = 40.dp, horizontal = 16.dp),
                        contentAlignment = Alignment.Center,
                    ) {
                        Text(
                            text = stringResource(R.string.announce_empty),
                            style = MochiTheme.textStyles.subhead,
                            color = MochiTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
            }

            else -> {
                AnnouncerCard(
                    items = items,
                    maxVisible = items.size,
                    onOpenItem = {},
                    onDismiss = null,
                    onOpenLink = { url ->
                        runCatching {
                            context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url)))
                        }
                    },
                    onAction = {},
                    modifier = Modifier.padding(horizontal = 0.dp),
                )
            }
        }
    }
}
