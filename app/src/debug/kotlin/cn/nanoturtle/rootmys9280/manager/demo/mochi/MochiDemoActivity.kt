package cn.nanoturtle.rootmys9280.manager.demo.mochi

import android.app.Activity
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalView
import androidx.core.view.WindowCompat
import ui.feice.mochi.icons.MochiLucide
import ui.feice.mochi.ios.MochiIosTheme
import ui.feice.mochi.ios.iosMaterials
import ui.feice.mochi.theme.MochiTheme
import ui.feice.mochi.theme.ProvideMochiIcons
import ui.feice.mochi.theme.animateMochiColorScheme
import ui.feice.mochi.theme.dynamicMochiColorScheme

/**
 * Debug-only MochiUI (feice11/mochi-compose) evaluation demo.
 *
 * Lets the user compare Monet dynamic colors vs iOS appearance, AGSL liquid glass, G2 continuous
 * corners, spring-physics controls, draggable glass-to-opaque sheets, and Navigation 3 swipe-back
 * transitions on-device before deciding on a full migration.
 */
class MochiDemoActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            // 0 = 跟随系统, 1 = 浅色, 2 = 深色
            var themeMode by remember { mutableIntStateOf(0) }
            // 0 = Monet 动态色, 1 = iOS 26 外观
            var paletteMode by remember { mutableIntStateOf(1) }
            var glassEnabled by remember { mutableStateOf(true) }
            var blurEnabled by remember { mutableStateOf(true) }
            var pureBlackDark by remember { mutableStateOf(true) }

            val dark =
                when (themeMode) {
                    1 -> false
                    2 -> true
                    else -> isSystemInDarkTheme()
                }

            val view = LocalView.current
            SideEffect {
                val window = (view.context as? Activity)?.window ?: return@SideEffect
                WindowCompat.getInsetsController(window, view).apply {
                    isAppearanceLightStatusBars = !dark
                    isAppearanceLightNavigationBars = !dark
                }
            }

            MochiDemoTheme(
                dark = dark,
                useIosPalette = paletteMode == 1,
                glassEnabled = glassEnabled,
                blurEnabled = blurEnabled,
                pureBlackDark = pureBlackDark,
            ) {
                MochiDemoScreen(
                    themeMode = themeMode,
                    onThemeModeChange = { themeMode = it },
                    paletteMode = paletteMode,
                    onPaletteModeChange = { paletteMode = it },
                    glassEnabled = glassEnabled,
                    onGlassEnabledChange = { glassEnabled = it },
                    blurEnabled = blurEnabled,
                    onBlurEnabledChange = { blurEnabled = it },
                    pureBlackDark = pureBlackDark,
                    onPureBlackDarkChange = { pureBlackDark = it },
                )
            }
        }
    }
}

@Composable
private fun MochiDemoTheme(
    dark: Boolean,
    useIosPalette: Boolean,
    glassEnabled: Boolean,
    blurEnabled: Boolean,
    pureBlackDark: Boolean,
    content: @Composable () -> Unit,
) {
    val materials = iosMaterials(glass = glassEnabled, blur = blurEnabled)
    ProvideMochiIcons(MochiLucide.Provider) {
        if (useIosPalette) {
            MochiIosTheme(
                isDark = dark,
                pureBlackDark = pureBlackDark,
                glass = glassEnabled,
                blur = blurEnabled,
                materials = materials,
                content = content,
            )
        } else {
            val colors =
                animateMochiColorScheme(
                    dynamicMochiColorScheme(dark = dark, pureBlackDark = pureBlackDark)
                )
            MochiTheme(
                colors = colors,
                systemBarAppearance = false,
                materials = materials,
                content = content,
            )
        }
    }
}
