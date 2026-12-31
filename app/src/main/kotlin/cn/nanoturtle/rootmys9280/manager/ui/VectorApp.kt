package cn.nanoturtle.rootmys9280.manager.ui

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.navigation3.rememberViewModelStoreNavEntryDecorator
import androidx.navigation3.runtime.EntryProviderScope
import androidx.navigation3.runtime.NavKey
import androidx.navigation3.runtime.entryProvider
import androidx.navigation3.runtime.rememberSaveableStateHolderNavEntryDecorator
import cn.nanoturtle.rootmys9280.manager.di.ServiceLocator
import cn.nanoturtle.rootmys9280.manager.rootmy.OnboardingPrefs
import cn.nanoturtle.rootmys9280.manager.ui.components.HomeAppearanceSheet
import cn.nanoturtle.rootmys9280.manager.ui.navigation.LocalNavigator
import cn.nanoturtle.rootmys9280.manager.ui.navigation.Navigator
import cn.nanoturtle.rootmys9280.manager.ui.navigation.TopLevelDestination
import cn.nanoturtle.rootmys9280.manager.ui.navigation.TopLevelRoute
import cn.nanoturtle.rootmys9280.manager.ui.navigation.rememberNavigator
import cn.nanoturtle.rootmys9280.manager.ui.screens.about.AboutScreen
import cn.nanoturtle.rootmys9280.manager.ui.screens.logs.LogsScreen
import cn.nanoturtle.rootmys9280.manager.ui.screens.onboarding.OnboardingScreen
import cn.nanoturtle.rootmys9280.manager.ui.screens.rootflow.RootFlowScreen
import cn.nanoturtle.rootmys9280.manager.ui.screens.settings.SettingsScreen
import kotlinx.collections.immutable.toImmutableList
import ui.feice.mochi.basic.MochiTabItem
import ui.feice.mochi.basic.mochiSheetBackdrop
import ui.feice.mochi.basic.rememberMochiSheetState
import ui.feice.mochi.icons.MochiLucideIcon
import ui.feice.mochi.navigation.MochiTabScaffold
import ui.feice.mochi.navigation.rememberMochiTabScaffoldState
import ui.feice.mochi.navigation3.MochiNav3Display

/** Sentinel root key for [MochiTabScaffold]; never persisted inside [Navigator.backStack]. */
private data object TabsShellKey : NavKey

private fun lucideIconForPanel(key: String): String =
    when (key) {
        "rootflow" -> "shield-check"
        "logs" -> "scroll-text"
        "settings" -> "settings"
        "about" -> "info"
        else -> "shield"
    }

/**
 * The unified MochiUI app shell ([MochiTabScaffold] + [MochiNav3Display]).
 *
 * Uses a single navigation system everywhere: floating AGSL Liquid Glass bottom bar / adaptive
 * rail for top-level panels, paired with iOS-style push & edge-swipe-back transitions for details.
 * Panel ordering and visibility are managed inside [HomeAppearanceSheet].
 */
@Composable
fun VectorApp() {
    val navigator = rememberNavigator()

    // 首次启动先走引导（必读指南 / 通知权限 / 日志共享），做完写标记就不再出现。
    // 放在最外层整体替换，而不是塞进导航栈：引导期间不该有底部栏，也不该能被返回键绕过。
    val context = androidx.compose.ui.platform.LocalContext.current
    var onboardingDone by remember { mutableStateOf(OnboardingPrefs.isDone(context)) }
    if (!onboardingDone) {
        OnboardingScreen(onFinished = { onboardingDone = true })
        return
    }

    CompositionLocalProvider(
        LocalNavigator provides navigator,
        // Sheets and dialogs are their own windows, which reset the language override; this
        // re-applies it inside them, exactly as VectorAlertDialog does.
        cn.nanoturtle.rootmys9280.ui.LocalDialogLocalizer provides { content ->
            cn.nanoturtle.rootmys9280.manager.ui.theme.LocalizedOverlay { content() }
        },
    ) {
        val settings = ServiceLocator.settings
        val collapseTabBar by settings.mochiCollapseTabBar.collectAsStateWithLifecycle()
        val appearanceSheetState = rememberMochiSheetState()

        val visiblePanels = navigator.panels.visible
        val initialIndex =
            visiblePanels
                .indexOfFirst { it.route == navigator.currentTopLevel }
                .coerceAtLeast(0)
        val tabState = rememberMochiTabScaffoldState(initialIndex = initialIndex)

        // Keep MochiTabScaffold aligned when code navigates programmatically (e.g.
        // switching to Logs automatically when a root run starts) or panels are reordered/hidden.
        LaunchedEffect(navigator.currentTopLevel, visiblePanels) {
            val idx = visiblePanels.indexOfFirst { it.route == navigator.currentTopLevel }
            if (idx >= 0 && tabState.selectedIndex != idx) {
                tabState.select(idx)
            }
        }

        val labels = visiblePanels.map { stringResource(it.labelRes) }
        val tabItems =
            remember(visiblePanels, labels) {
                visiblePanels
                    .mapIndexed { idx, dest ->
                        val iconName = lucideIconForPanel(dest.key)
                        MochiTabItem(label = labels[idx]) { tint ->
                            MochiLucideIcon(name = iconName, tint = tint)
                        }
                    }
                    .toImmutableList()
            }

        val displayStack =
            remember(navigator.backStack.toList()) {
                listOf<NavKey>(TabsShellKey) + navigator.backStack.drop(1)
            }

        Box(Modifier.fillMaxSize()) {
            MochiNav3Display(
                backStack = displayStack,
                onBack = { navigator.back() },
                modifier = Modifier.fillMaxSize().mochiSheetBackdrop(appearanceSheetState),
                entryDecorators =
                    listOf(
                        rememberSaveableStateHolderNavEntryDecorator(),
                        rememberViewModelStoreNavEntryDecorator(),
                    ),
                entryProvider =
                    entryProvider {
                        entry<TabsShellKey> {
                            MochiTabScaffold(
                                items = tabItems,
                                state = tabState,
                                collapseOnScroll = collapseTabBar,
                                onSelect = { idx ->
                                    visiblePanels.getOrNull(idx)?.let { dest ->
                                        navigator.switchTo(dest.route)
                                    }
                                },
                            ) { idx ->
                                val dest: TopLevelDestination =
                                    visiblePanels.getOrNull(idx) ?: visiblePanels.first()
                                TopLevelPanelContent(
                                    route = dest.route,
                                    navigator = navigator,
                                    onOpenAppearance = { appearanceSheetState.show() },
                                )
                            }
                        }
                        registerDetailRoutes(navigator)
                    },
            )

            HomeAppearanceSheet(state = appearanceSheetState)
        }
    }
}

@Composable
private fun TopLevelPanelContent(
    route: TopLevelRoute,
    navigator: Navigator,
    onOpenAppearance: () -> Unit,
) {
    val ctx = androidx.compose.ui.platform.LocalContext.current
    when (route) {
        TopLevelRoute.RootFlow ->
            RootFlowScreen(
                onGoAbout = { navigator.switchTo(TopLevelRoute.About) },
                onOpenAnnouncements = {
                    navigator.go(cn.nanoturtle.rootmys9280.manager.ui.navigation.Announcements)
                },
                onOpenAppearance = onOpenAppearance,
                onOpenFirmwareSelect = {
                    ctx.startActivity(
                        android.content.Intent(
                            ctx,
                            cn.nanoturtle.rootmys9280.manager.ui.firmware.FirmwareSelectActivity::class.java,
                        ),
                    )
                },
            )
        TopLevelRoute.Logs -> LogsScreen()
        TopLevelRoute.Settings ->
            SettingsScreen(
                onOpenUrl = { url ->
                    navigator.go(cn.nanoturtle.rootmys9280.manager.ui.navigation.Web(url))
                },
                onOpenFeedback = {
                    navigator.go(cn.nanoturtle.rootmys9280.manager.ui.navigation.Feedback)
                },
                onOpenPrivacy = {
                    navigator.go(cn.nanoturtle.rootmys9280.manager.ui.navigation.Privacy)
                },
            )
        TopLevelRoute.About ->
            AboutScreen(
                onOpenPrivacy = {
                    navigator.go(cn.nanoturtle.rootmys9280.manager.ui.navigation.Privacy)
                },
                onOpenUrl = { url ->
                    navigator.go(cn.nanoturtle.rootmys9280.manager.ui.navigation.Web(url))
                },
                onOpenForumUrl = { url ->
                    navigator.go(cn.nanoturtle.rootmys9280.manager.ui.navigation.Web(url))
                },
                onOpenDonate = {
                    navigator.go(cn.nanoturtle.rootmys9280.manager.ui.navigation.Donate)
                },
                onOpenWiki = {
                    navigator.go(cn.nanoturtle.rootmys9280.manager.ui.navigation.Wiki)
                },
                onOpenOpenSource = {
                    navigator.go(cn.nanoturtle.rootmys9280.manager.ui.navigation.OpenSourceLicenses)
                },
            )
    }
}

private fun EntryProviderScope<NavKey>.registerDetailRoutes(navigator: Navigator) {
    entry<cn.nanoturtle.rootmys9280.manager.ui.navigation.Announcements> {
        cn.nanoturtle.rootmys9280.manager.ui.screens.announce.AnnouncementsScreen(
            onNavigateBack = { navigator.back() },
        )
    }
    entry<cn.nanoturtle.rootmys9280.manager.ui.navigation.Privacy> {
        cn.nanoturtle.rootmys9280.manager.ui.screens.privacy.PrivacyScreen(
            onNavigateBack = { navigator.back() },
            onOpenUrl = { url ->
                navigator.go(cn.nanoturtle.rootmys9280.manager.ui.navigation.Web(url))
            },
        )
    }
    entry<cn.nanoturtle.rootmys9280.manager.ui.navigation.Feedback> {
        cn.nanoturtle.rootmys9280.manager.ui.screens.feedback.FeedbackScreen(
            onNavigateBack = { navigator.back() },
        )
    }
    entry<cn.nanoturtle.rootmys9280.manager.ui.navigation.Wiki> {
        cn.nanoturtle.rootmys9280.manager.ui.screens.wiki.WikiScreen(
            onNavigateBack = { navigator.back() },
        )
    }
    entry<cn.nanoturtle.rootmys9280.manager.ui.navigation.Donate> {
        cn.nanoturtle.rootmys9280.manager.ui.screens.donate.DonateScreen(
            onNavigateBack = { navigator.back() },
        )
    }
    entry<cn.nanoturtle.rootmys9280.manager.ui.navigation.Web> { route ->
        cn.nanoturtle.rootmys9280.manager.ui.screens.web.WebScreen(
            url = route.url,
            onNavigateBack = { navigator.back() },
        )
    }
    entry<cn.nanoturtle.rootmys9280.manager.ui.navigation.OpenSourceLicenses> {
        cn.nanoturtle.rootmys9280.manager.ui.screens.about.OpenSourceScreen(
            onNavigateBack = { navigator.back() },
            onOpenUrl = { url ->
                navigator.go(cn.nanoturtle.rootmys9280.manager.ui.navigation.Web(url))
            },
        )
    }
}
