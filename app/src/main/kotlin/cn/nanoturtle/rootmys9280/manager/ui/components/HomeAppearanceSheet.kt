package cn.nanoturtle.rootmys9280.manager.ui.components

import android.os.Build
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.RectangleShape
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import cn.nanoturtle.rootmys9280.manager.R
import cn.nanoturtle.rootmys9280.manager.di.ServiceLocator
import cn.nanoturtle.rootmys9280.manager.ui.navigation.LocalNavigator
import cn.nanoturtle.rootmys9280.manager.ui.theme.appSegmentedColors
import cn.nanoturtle.rootmys9280.ui.ColorWheel
import cn.nanoturtle.rootmys9280.ui.LocalDialogLocalizer
import cn.nanoturtle.rootmys9280.ui.R as UiR
import cn.nanoturtle.rootmys9280.ui.ambience.AmbienceKind
import cn.nanoturtle.rootmys9280.ui.theme.SeedScheme
import cn.nanoturtle.rootmys9280.ui.theme.ThemeMode
import kotlinx.collections.immutable.persistentListOf
import kotlinx.collections.immutable.toImmutableList
import ui.feice.mochi.basic.MochiBarIconButton
import ui.feice.mochi.basic.MochiChip
import ui.feice.mochi.basic.MochiChipGroup
import ui.feice.mochi.basic.MochiSegmentedControl
import ui.feice.mochi.basic.MochiSheet
import ui.feice.mochi.basic.MochiSheetHeader
import ui.feice.mochi.basic.MochiSheetScaffold
import ui.feice.mochi.basic.MochiSheetState
import ui.feice.mochi.basic.MochiSwitch
import ui.feice.mochi.basic.Text
import ui.feice.mochi.icons.MochiLucideIcon
import ui.feice.mochi.list.MochiListLeadingStyle
import ui.feice.mochi.list.MochiListRow
import ui.feice.mochi.list.MochiListSection
import ui.feice.mochi.shape.MochiRoundedRectangle
import ui.feice.mochi.theme.MochiTheme

/**
 * 外观与导航设置面板（MochiUI 原生 [MochiSheet]）：
 * - 主题亮度（跟随系统 / 浅色 / 深色）与配色体系（Monet / iOS 26）
 * - Monet 动态取色 / 预设种子色 / CIE LCh 色轮 / 色阶预览
 * - 材质与表面（AMOLED 纯黑、AGSL 液态玻璃、顶栏滚动模糊）
 * - 页头动效（[AmbienceKind]）
 * - 导航栏设置（滚动收起、面板顺序与显示/隐藏）
 */
@Composable
fun HomeAppearanceSheet(state: MochiSheetState) {
    val settings = ServiceLocator.settings
    val navigator = LocalNavigator.current

    val themeModeKey by settings.themeMode.collectAsStateWithLifecycle()
    val paletteMode by settings.mochiPaletteMode.collectAsStateWithLifecycle()
    val dynamicColor by settings.dynamicColor.collectAsStateWithLifecycle()
    val amoled by settings.amoledBlack.collectAsStateWithLifecycle()
    val seed by settings.seedColor.collectAsStateWithLifecycle()
    val glassEnabled by settings.mochiGlass.collectAsStateWithLifecycle()
    val blurEnabled by settings.mochiBlur.collectAsStateWithLifecycle()
    val collapseTabBar by settings.mochiCollapseTabBar.collectAsStateWithLifecycle()
    val ambienceKey by settings.headerAmbience.collectAsStateWithLifecycle()

    val currentThemeMode = ThemeMode.from(themeModeKey)
    val useIosPalette = paletteMode == "ios"
    val resolvedDark =
        when (currentThemeMode) {
            ThemeMode.System -> isSystemInDarkTheme()
            ThemeMode.Light -> false
            ThemeMode.Dark -> true
        }

    MochiSheet(state = state) {
        LocalDialogLocalizer.current {
            MochiSheetScaffold(
                header = {
                    MochiSheetHeader(
                        title = stringResource(R.string.appearance_title),
                        actions = {
                            MochiBarIconButton(onClick = { state.hide() }) {
                                MochiLucideIcon(
                                    name = "x",
                                    size = 18.dp,
                                    tint = MochiTheme.colorScheme.onSurface,
                                )
                            }
                        },
                    )
                },
            ) {
                // 1. 主题亮度 & 配色体系
                val themeLabels =
                    ThemeMode.entries.map { stringResource(it.labelRes()) }.toImmutableList()
                val paletteLabels =
                    persistentListOf(
                        stringResource(R.string.appearance_palette_monet),
                        stringResource(R.string.appearance_palette_ios),
                    )
                MochiListSection(header = stringResource(UiR.string.appearance_theme)) {
                    Column(
                        modifier = Modifier.fillMaxWidth().padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        val segmentedColors = appSegmentedColors()
                        MochiSegmentedControl(
                            selectedIndex = ThemeMode.entries.indexOf(currentThemeMode),
                            onSelect = { idx ->
                                ThemeMode.entries.getOrNull(idx)?.let { settings.setThemeMode(it.key) }
                            },
                            items = themeLabels,
                            colors = segmentedColors,
                            modifier = Modifier.fillMaxWidth(),
                        )
                        MochiSegmentedControl(
                            selectedIndex = if (useIosPalette) 1 else 0,
                            onSelect = { idx ->
                                settings.setMochiPaletteMode(if (idx == 1) "ios" else "monet")
                            },
                            items = paletteLabels,
                            colors = segmentedColors,
                            modifier = Modifier.fillMaxWidth(),
                        )
                    }
                }

                // 2. Monet 动态取色与种子色（仅在 Monet 配色体系下显示）
                AnimatedVisibility(visible = !useIosPalette) {
                    MochiListSection(header = stringResource(UiR.string.appearance_color)) {
                        Column(modifier = Modifier.fillMaxWidth()) {
                            ColorSourceContent(
                                dynamicColor = dynamicColor,
                                seed = seed,
                                dark = resolvedDark,
                                onDynamic = settings::setDynamicColor,
                                onSeed = settings::setSeedColor,
                            )
                        }
                    }
                }

                // 3. 材质与表面
                MochiListSection(header = stringResource(R.string.appearance_materials)) {
                    MochiListRow(
                        title = stringResource(UiR.string.appearance_amoled),
                        subtitle = stringResource(UiR.string.appearance_amoled_summary),
                        leading = {
                            SheetTileIcon(
                                name = "moon",
                                container = MochiTheme.colorScheme.secondary,
                                tint = MochiTheme.colorScheme.onSecondary,
                            )
                        },
                        leadingStyle = MochiListLeadingStyle.Tile,
                        trailing = {
                            MochiSwitch(
                                checked = amoled,
                                onCheckedChange = settings::setAmoledBlack,
                            )
                        },
                        onClick = { settings.setAmoledBlack(!amoled) },
                    )
                    MochiListRow(
                        title = stringResource(R.string.appearance_mochi_glass),
                        subtitle = stringResource(R.string.appearance_mochi_glass_summary),
                        leading = {
                            SheetTileIcon(
                                name = "droplets",
                                container = MochiTheme.colorScheme.primary,
                                tint = MochiTheme.colorScheme.onPrimary,
                            )
                        },
                        leadingStyle = MochiListLeadingStyle.Tile,
                        trailing = {
                            MochiSwitch(
                                checked = glassEnabled,
                                onCheckedChange = settings::setMochiGlass,
                            )
                        },
                        onClick = { settings.setMochiGlass(!glassEnabled) },
                    )
                    MochiListRow(
                        title = stringResource(R.string.appearance_mochi_blur),
                        subtitle = stringResource(R.string.appearance_mochi_blur_summary),
                        leading = {
                            SheetTileIcon(
                                name = "layers",
                                container = MochiTheme.colorScheme.tertiary,
                                tint = MochiTheme.colorScheme.onTertiary,
                            )
                        },
                        leadingStyle = MochiListLeadingStyle.Tile,
                        trailing = {
                            MochiSwitch(
                                checked = blurEnabled,
                                onCheckedChange = settings::setMochiBlur,
                            )
                        },
                        onClick = { settings.setMochiBlur(!blurEnabled) },
                    )
                }

                // 4. 页头动效
                MochiListSection(header = stringResource(UiR.string.settings_ambience)) {
                    val selectedAmbience = AmbienceKind.from(ambienceKey)
                    MochiChipGroup(
                        wrap = true,
                        contentPadding = PaddingValues(16.dp),
                    ) {
                        AmbienceKind.entries.forEach { kind ->
                            MochiChip(
                                label = stringResource(kind.labelRes()),
                                selected = selectedAmbience == kind,
                                onClick = { settings.setHeaderAmbience(kind.key) },
                            )
                        }
                    }
                }

                // 5. 导航设置与面板管理
                val panels = navigator.panels
                val moveUpLabel = stringResource(R.string.appearance_panel_move_up)
                val moveDownLabel = stringResource(R.string.appearance_panel_move_down)
                MochiListSection(
                    header = stringResource(R.string.settings_navigation),
                    footer = stringResource(R.string.settings_rearrange_panels_summary),
                ) {
                    MochiListRow(
                        title = stringResource(R.string.appearance_collapse_tab_bar),
                        subtitle = stringResource(R.string.appearance_collapse_tab_bar_summary),
                        leading = {
                            SheetTileIcon(
                                name = "panel-bottom",
                                container = MochiTheme.colorScheme.primaryContainer,
                                tint = MochiTheme.colorScheme.onPrimaryContainer,
                            )
                        },
                        leadingStyle = MochiListLeadingStyle.Tile,
                        trailing = {
                            MochiSwitch(
                                checked = collapseTabBar,
                                onCheckedChange = settings::setMochiCollapseTabBar,
                            )
                        },
                        onClick = { settings.setMochiCollapseTabBar(!collapseTabBar) },
                    )

                    panels.all.forEachIndexed { index, dest ->
                        val hidden = panels.isHidden(dest)
                        val canToggle = hidden || panels.canHide(dest)
                        val canMoveUp = index > 0
                        val canMoveDown = index < panels.all.lastIndex
                        MochiListRow(
                            title = stringResource(dest.labelRes),
                            leading = {
                                SheetTileIcon(
                                    name = lucideIconForPanelKey(dest.key),
                                    container =
                                        if (hidden) MochiTheme.colorScheme.surfaceContainerHighest
                                        else MochiTheme.colorScheme.secondaryContainer,
                                    tint =
                                        if (hidden) MochiTheme.colorScheme.onSurfaceVariant
                                        else MochiTheme.colorScheme.onSecondaryContainer,
                                )
                            },
                            leadingStyle = MochiListLeadingStyle.Tile,
                            trailing = {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(2.dp),
                                ) {
                                    OrderIconButton(
                                        iconName = "chevron-up",
                                        description = moveUpLabel,
                                        enabled = canMoveUp,
                                        onClick = { navigator.movePanel(index, index - 1) },
                                    )
                                    OrderIconButton(
                                        iconName = "chevron-down",
                                        description = moveDownLabel,
                                        enabled = canMoveDown,
                                        onClick = { navigator.movePanel(index, index + 1) },
                                    )
                                    Spacer(Modifier.width(4.dp))
                                    MochiSwitch(
                                        checked = !hidden,
                                        enabled = canToggle,
                                        onCheckedChange = { visible ->
                                            navigator.setPanelHidden(dest.key, !visible)
                                        },
                                    )
                                }
                            },
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun ColorSourceContent(
    dynamicColor: Boolean,
    seed: Int,
    dark: Boolean,
    onDynamic: (Boolean) -> Unit,
    onSeed: (Int) -> Unit,
) {
    val supportsDynamic = Build.VERSION.SDK_INT >= Build.VERSION_CODES.S
    var wheelOpen by remember { mutableStateOf(false) }
    val custom = !dynamicColor && seed !in SeedScheme.PRESETS

    Row(
        modifier =
            Modifier.fillMaxWidth()
                .horizontalScroll(rememberScrollState())
                .padding(start = 16.dp, end = 16.dp, top = 16.dp, bottom = 8.dp),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (supportsDynamic) {
            SourceSwatch(
                selected = dynamicColor,
                onClick = {
                    onDynamic(true)
                    wheelOpen = false
                },
            ) {
                if (!dynamicColor) {
                    MochiLucideIcon(
                        name = "sparkles",
                        size = 18.dp,
                        tint = MochiTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
        }

        SeedScheme.PRESETS.forEach { preset ->
            val presetScheme = remember(preset, dark) { SeedScheme.of(preset, dark) }
            SourceSwatch(
                selected = !dynamicColor && seed == preset,
                fill = presetScheme.primary,
                onClick = {
                    onDynamic(false)
                    onSeed(preset)
                    wheelOpen = false
                },
            ) {}
        }

        SourceSwatch(
            selected = custom,
            fill = if (custom) MochiTheme.colorScheme.primary else null,
            onClick = {
                onDynamic(false)
                wheelOpen = !wheelOpen
            },
        ) {
            if (!custom) {
                MochiLucideIcon(
                    name = "pipette",
                    size = 18.dp,
                    tint = MochiTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
    }

    AnimatedVisibility(visible = wheelOpen && !dynamicColor) {
        Column(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            val (chroma, hue) = remember(seed) { with(SeedScheme) { Color(seed).toWheel() } }
            ColorWheel(
                hue = hue,
                chroma = chroma,
                dark = dark,
                onChange = { h, c -> onSeed(SeedScheme.wheelColor(h, c).toArgb()) },
                modifier = Modifier.padding(vertical = 8.dp).fillMaxWidth(0.72f),
            )
            Text(
                text = with(SeedScheme) { Color(seed).toHex() },
                style = MochiTheme.textStyles.footnote.copy(fontFamily = FontFamily.Monospace),
                color = MochiTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(bottom = 8.dp),
            )
        }
    }

    TonalPreview(dynamicColor = dynamicColor, seed = seed, dark = dark)
}

@Composable
private fun SourceSwatch(
    selected: Boolean,
    onClick: () -> Unit,
    fill: Color? = null,
    content: @Composable () -> Unit,
) {
    val ring by
        animateColorAsState(
            if (selected) MochiTheme.colorScheme.primary else Color.Transparent,
            label = "mochiSwatchRing",
        )
    Box(
        modifier =
            Modifier.size(44.dp)
                .border(width = 2.dp, color = ring, shape = CircleShape)
                .padding(4.dp)
                .clip(CircleShape)
                .background(fill ?: MochiTheme.colorScheme.surfaceContainerHighest)
                .clickable(onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        content()
        if (selected) {
            MochiLucideIcon(
                name = "check",
                size = 18.dp,
                tint =
                    if (fill != null) MochiTheme.colorScheme.onPrimary
                    else MochiTheme.colorScheme.onPrimaryContainer,
            )
        }
    }
}

@Composable
private fun TonalPreview(dynamicColor: Boolean, seed: Int, dark: Boolean) {
    val scheme = MochiTheme.colorScheme
    val swatches =
        if (dynamicColor) {
            listOf(
                scheme.primary,
                scheme.onPrimaryContainer,
                scheme.primaryContainer,
                scheme.secondary,
                scheme.secondaryContainer,
                scheme.tertiary,
                scheme.tertiaryContainer,
                scheme.surfaceContainerHighest,
                scheme.surfaceContainer,
                scheme.surface,
            )
        } else {
            remember(seed, dark) {
                val ramp = SeedScheme.Ramp(with(SeedScheme) { Color(seed).toWheel().second }, 48f)
                SeedScheme.PREVIEW_TONES.map { ramp[it] }
            }
        }

    Row(
        modifier =
            Modifier.fillMaxWidth()
                .padding(start = 16.dp, end = 16.dp, top = 6.dp, bottom = 16.dp)
                .clip(MochiRoundedRectangle(12.dp)),
        horizontalArrangement = Arrangement.spacedBy(2.dp),
    ) {
        swatches.forEach { colour ->
            Box(
                modifier =
                    Modifier.weight(1f)
                        .height(26.dp)
                        .clip(RectangleShape)
                        .background(colour)
            )
        }
    }
}

@Composable
private fun OrderIconButton(
    iconName: String,
    description: String,
    enabled: Boolean,
    onClick: () -> Unit,
) {
    Box(
        modifier =
            Modifier.size(32.dp)
                .clip(CircleShape)
                .clickable(enabled = enabled, onClick = onClick)
                .semantics { contentDescription = description },
        contentAlignment = Alignment.Center,
    ) {
        MochiLucideIcon(
            name = iconName,
            size = 16.dp,
            tint =
                MochiTheme.colorScheme.onSurfaceVariant.copy(
                    alpha = if (enabled) 1f else 0.3f
                ),
        )
    }
}

@Composable
private fun SheetTileIcon(name: String, container: Color, tint: Color) {
    Box(
        modifier = Modifier.size(28.dp).background(container, MochiRoundedRectangle(8.dp)),
        contentAlignment = Alignment.Center,
    ) {
        MochiLucideIcon(name = name, size = 16.dp, tint = tint)
    }
}

private fun lucideIconForPanelKey(key: String): String =
    when (key) {
        "rootflow" -> "shield-check"
        "logs" -> "scroll-text"
        "settings" -> "settings"
        "about" -> "info"
        else -> "shield"
    }

private fun ThemeMode.labelRes(): Int =
    when (this) {
        ThemeMode.System -> UiR.string.appearance_theme_system
        ThemeMode.Light -> UiR.string.appearance_theme_light
        ThemeMode.Dark -> UiR.string.appearance_theme_dark
    }

private fun AmbienceKind.labelRes(): Int =
    when (this) {
        AmbienceKind.Snow -> UiR.string.ambience_snow
        AmbienceKind.Maze -> UiR.string.ambience_maze
        AmbienceKind.Circuit -> UiR.string.ambience_circuit
        AmbienceKind.Matrix -> UiR.string.ambience_matrix
        AmbienceKind.None -> UiR.string.ambience_none
    }
