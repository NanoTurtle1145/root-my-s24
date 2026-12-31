package cn.nanoturtle.rootmys9280.manager.ui.theme

import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import android.os.Build
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.shape.RoundedCornerShape
import cn.nanoturtle.rootmys9280.ui.theme.SeedScheme
import cn.nanoturtle.rootmys9280.ui.theme.ThemeMode
import cn.nanoturtle.rootmys9280.ui.theme.toAmoled
import androidx.compose.material3.MaterialExpressiveTheme
import androidx.compose.material3.MotionScheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.dynamicDarkColorScheme
import androidx.compose.material3.dynamicLightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.core.view.WindowCompat
import androidx.compose.ui.unit.dp
import cn.nanoturtle.rootmys9280.manager.di.ServiceLocator
import ui.feice.mochi.basic.MochiSegmentedColors
import ui.feice.mochi.basic.MochiSegmentedDefaults
import ui.feice.mochi.icons.MochiLucide
import ui.feice.mochi.ios.IosPalette
import ui.feice.mochi.ios.LocalIosPalette
import ui.feice.mochi.ios.iosColorScheme
import ui.feice.mochi.ios.iosControlPalette
import ui.feice.mochi.ios.iosMaterials
import ui.feice.mochi.material3.toMochiColorScheme
import ui.feice.mochi.theme.LocalMochiControlPalette
import ui.feice.mochi.theme.MochiTheme
import ui.feice.mochi.theme.ProvideMochiIcons
import ui.feice.mochi.theme.animateMochiColorScheme

/** Pixel Material You 风格圆角：大圆角、圆润饱满。 */
private val PixelShapes = Shapes(
    extraSmall = RoundedCornerShape(8.dp),
    small = RoundedCornerShape(12.dp),
    medium = RoundedCornerShape(20.dp),
    large = RoundedCornerShape(28.dp),
    // The three tokens the expressive components (large buttons, split buttons, toolbars) read.
    // Left at Material's defaults they disagreed with every card around them.
    largeIncreased = RoundedCornerShape(24.dp),
    extraLarge = RoundedCornerShape(32.dp),
    extraLargeIncreased = RoundedCornerShape(36.dp),
    extraExtraLarge = RoundedCornerShape(48.dp),
)

@Composable
fun VectorTheme(content: @Composable () -> Unit) {
    val settings = ServiceLocator.settings
    val modeKey by settings.themeMode.collectAsState()
    val dynamicRequested by settings.dynamicColor.collectAsState()
    val amoled by settings.amoledBlack.collectAsState()
    val seed by settings.seedColor.collectAsState()
    val paletteMode by settings.mochiPaletteMode.collectAsState()
    val glassEnabled by settings.mochiGlass.collectAsState()
    val blurEnabled by settings.mochiBlur.collectAsState()
    val useIosPalette = paletteMode == "ios"

    val dark =
        when (ThemeMode.from(modeKey)) {
            ThemeMode.System -> isSystemInDarkTheme()
            ThemeMode.Light -> false
            ThemeMode.Dark -> true
        }

    val context = LocalContext.current
    // Dynamic colour is this app's default; the seed below applies before Android 12, or whenever
    // the user would rather choose the colour themselves than inherit their wallpaper's.
    val dynamic = dynamicRequested && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S

    val baseScheme =
        when {
            useIosPalette -> remember(dark) { SeedScheme.of(0xFF0088FF.toInt(), dark) }
            // Remembered for the same reason the seed branch is: ColorScheme has no equals(), and
            // MaterialTheme's CompositionLocal is static, so a fresh instance on every recomposition
            // invalidates the whole tree below it.
            dynamic && dark -> remember(dark) { dynamicDarkColorScheme(context) }
            dynamic -> remember(dark) { dynamicLightColorScheme(context) }
            else -> remember(seed, dark) { SeedScheme.of(seed, dark) }
        }
    val materialScheme = if (dark && amoled) baseScheme.toAmoled() else baseScheme

    // System bar icons follow this app's resolved brightness, not the system's: the Activity calls
    // enableEdgeToEdge() once, and its no-argument form re-reads the system night mode only when the
    // configuration changes — a ThemeMode switch is pure Compose state and never does.
    val view = LocalView.current
    SideEffect {
        val window = view.context.findActivity()?.window ?: return@SideEffect
        WindowCompat.getInsetsController(window, view).apply {
            isAppearanceLightStatusBars = !dark
            isAppearanceLightNavigationBars = !dark
        }
    }

    MaterialExpressiveTheme(
        colorScheme = materialScheme,
        shapes = PixelShapes,
        // The expressive motion scheme is what makes a state change feel caused rather than
        // scheduled. It drives the status indicator's shape morph and the nav transitions.
        motionScheme = MotionScheme.expressive(),
    ) {
        val targetMochiColors =
            if (useIosPalette) {
                iosColorScheme(isDark = dark, pureBlackDark = dark && amoled)
            } else {
                remember(baseScheme, dark, amoled) {
                    baseScheme.toMochiColorScheme(dark).withPureBlackDark(dark && amoled)
                }
            }
        val mochiColors = animateMochiColorScheme(targetMochiColors)
        val controlPalette = if (useIosPalette) iosControlPalette(dark) else null
        val iosPalette = IosPalette.of(dark, pureBlackDark = dark && amoled)
        val mochiMaterials = iosMaterials(glass = glassEnabled, blur = blurEnabled)

        ProvideMochiIcons(MochiLucide.Provider) {
            CompositionLocalProvider(
                LocalMochiControlPalette provides controlPalette,
                LocalIosPalette provides iosPalette,
            ) {
                MochiTheme(
                    colors = mochiColors,
                    systemBarAppearance = false,
                    pureBlackDark = false,
                    materials = mochiMaterials,
                    content = content,
                )
            }
        }
    }
}

/**
 * Ensures [MochiSegmentedControl] keeps clear track-vs-thumb contrast in dark / AMOLED modes
 * instead of inverting when elevated surfaces blend with `MochiDefaults.solidFill()`.
 */
@Composable
fun appSegmentedColors(): MochiSegmentedColors {
    val cs = MochiTheme.colorScheme
    return if (cs.isDark) {
        MochiSegmentedDefaults.colors(
            track = Color(0xFF141416),
            thumb = Color(0xFF4C4C52),
            selectedContent = Color.White,
            content = cs.onSurfaceVariant,
        )
    } else {
        MochiSegmentedDefaults.colors()
    }
}

/** The Activity behind a composition's context — a parasitic host wraps its base context. */
private tailrec fun Context.findActivity(): Activity? =
    when (this) {
        is Activity -> this
        is ContextWrapper -> baseContext.findActivity()
        else -> null
    }
