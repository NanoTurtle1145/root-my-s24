package cn.nanoturtle.rootmys9280.manager.ui.firmware

import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.animation.animateContentSize
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import cn.nanoturtle.rootmys9280.manager.R
import cn.nanoturtle.rootmys9280.manager.di.ServiceLocator
import cn.nanoturtle.rootmys9280.manager.ui.theme.appSegmentedColors
import cn.nanoturtle.rootmys9280.manager.rootmy.RootViewModel
import cn.nanoturtle.rootmys9280.manager.ui.navigation.applyHorizontalCloseTransitionLegacy
import cn.nanoturtle.rootmys9280.manager.ui.navigation.applyHorizontalSlideTransitions
import cn.nanoturtle.rootmys9280.manager.ui.theme.LocalizedContent
import cn.nanoturtle.rootmys9280.manager.ui.theme.VectorTheme
import kotlinx.collections.immutable.toImmutableList
import ui.feice.mochi.basic.MochiButton
import ui.feice.mochi.basic.MochiButtonStyle
import ui.feice.mochi.basic.MochiChip
import ui.feice.mochi.basic.MochiSearchBar
import ui.feice.mochi.basic.MochiSegmentedControl
import ui.feice.mochi.basic.Text
import ui.feice.mochi.list.MochiListCard
import ui.feice.mochi.list.MochiListDefaults
import ui.feice.mochi.list.MochiListRow
import ui.feice.mochi.list.MochiListSection
import ui.feice.mochi.list.MochiListStatusChip
import ui.feice.mochi.navigation.MochiBackButton
import ui.feice.mochi.navigation.MochiLazyCompactTitleScaffold
import ui.feice.mochi.theme.MochiTheme

/**
 * 系统版本选择 Activity（MochiUI 版）：使用 [MochiLazyCompactTitleScaffold] + [MochiSearchBar] +
 * [MochiChip] + [MochiSegmentedControl] + [MochiListSection]。
 */
class FirmwareSelectActivity : ComponentActivity() {

    override fun onCreate(savedInstanceState: Bundle?) {
        enableEdgeToEdge()
        super.onCreate(savedInstanceState)
        applyHorizontalSlideTransitions()
        setContent {
            LocalizedContent {
                VectorTheme {
                    FirmwareSelectContent(
                        vm = ServiceLocator.rootViewModel,
                        onBack = { finish() },
                    )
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
private fun FirmwareSelectContent(
    vm: RootViewModel,
    onBack: () -> Unit,
) {
    val firmwareVersion by vm.firmwareVersionState.collectAsStateWithLifecycle()
    val untestedEnabled by vm.untestedPayloadsEnabled.collectAsStateWithLifecycle()
    val payload by vm.payloadStatus.collectAsStateWithLifecycle()
    val kernelBuildDate by vm.deviceKernelBuildDateState.collectAsStateWithLifecycle()
    LaunchedEffect(Unit) {
        vm.refreshPayloadStatus(force = false)
        vm.refreshKernelBuildDate()
    }

    var query by rememberSaveable { mutableStateOf("") }
    var filterRegion by remember { mutableStateOf<RootViewModel.Region?>(null) }
    var filterSeries by remember { mutableStateOf<RootViewModel.Series?>(null) }

    val normalizedQuery = query.trim().lowercase()
    val allVersions =
        vm.availableFirmwareVersions
            .filter { untestedEnabled || (payload.entries[it.name]?.tested ?: it.tested) }
            .filter { filterRegion == null || it.region == filterRegion }
            .filter { filterSeries == null || it.series == filterSeries }
            .filter { version ->
                normalizedQuery.isEmpty() ||
                    version.label.lowercase().contains(normalizedQuery) ||
                    version.device.lowercase().contains(normalizedQuery) ||
                    version.range.lowercase().contains(normalizedQuery)
            }

    val blockedByCode = vm.isBuildCodeBlocked(vm.effectiveBuildTag)
    val blockedByDate = vm.isKernelBuildDateBlocked(kernelBuildDate)
    val recommended =
        remember(payload, untestedEnabled, firmwareVersion, kernelBuildDate) {
            vm.detectRecommendedTarget()
        }
    val packagedSeries = vm.packagedSeries

    MochiLazyCompactTitleScaffold(
        title = stringResource(R.string.rootflow_firmware_label),
        navigationIcon = { MochiBackButton(onClick = onBack) },
        searchBar = {
            MochiSearchBar(
                query = query,
                onQueryChange = { query = it },
                placeholder = stringResource(R.string.rootflow_firmware_search_hint),
                cancelText = stringResource(R.string.logs_clear),
                onCancel = { query = "" },
            )
        },
    ) {
        if (blockedByCode || blockedByDate || kernelBuildDate != null) {
            item(key = "kernel-build-banner") {
                Text(
                    text =
                        stringResource(
                            if (blockedByCode || blockedByDate) R.string.firmware_kernel_unsupported
                            else R.string.firmware_kernel_build,
                            kernelBuildDate ?: vm.effectiveBuildTag,
                        ),
                    style = MochiTheme.textStyles.footnote,
                    color =
                        if (blockedByCode || blockedByDate) MochiTheme.colorScheme.error
                        else MochiTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(horizontal = 4.dp),
                )
            }
        }

        if (recommended != null) {
            item(key = "recommended-card") {
                val kernelRelease = System.getProperty("os.version").orEmpty()
                val currentApplied = recommended.name == firmwareVersion.name
                val cardColors =
                    MochiListDefaults.colors(
                        container = MochiTheme.colorScheme.primaryContainer,
                        content = MochiTheme.colorScheme.onPrimaryContainer,
                        secondary = MochiTheme.colorScheme.onPrimaryContainer,
                    )
                MochiListCard(colors = cardColors, showDividers = false) {
                    Column(
                        modifier = Modifier.fillMaxWidth().padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        Text(
                            text = stringResource(R.string.firmware_auto_title),
                            style = MochiTheme.textStyles.footnote,
                            color = MochiTheme.colorScheme.onPrimaryContainer,
                        )
                        Text(
                            text = "${Build.MODEL} · ${vm.effectiveBuildTag}",
                            style = MochiTheme.textStyles.titleMedium,
                            color = MochiTheme.colorScheme.onPrimaryContainer,
                        )
                        Text(
                            text = kernelRelease,
                            style = MochiTheme.textStyles.footnote,
                            color = MochiTheme.colorScheme.onPrimaryContainer,
                        )
                        Text(
                            text =
                                stringResource(
                                    R.string.firmware_auto_recommend,
                                    vm.payloadLabelFor(recommended),
                                    vm.ksuLabelFor(recommended),
                                    stringResource(
                                        if (recommended.tested) R.string.firmware_auto_tested
                                        else R.string.firmware_auto_untested
                                    ),
                                ),
                            style = MochiTheme.textStyles.footnote,
                            color = MochiTheme.colorScheme.onPrimaryContainer,
                        )
                        if (!currentApplied) {
                            Spacer(Modifier.height(4.dp))
                            MochiButton(
                                onClick = { vm.firmwareVersion = recommended },
                                style = MochiButtonStyle.Tonal,
                                minHeight = 38.dp,
                                contentPadding = PaddingValues(horizontal = 16.dp, vertical = 6.dp),
                            ) {
                                Text(stringResource(R.string.firmware_auto_apply))
                            }
                        } else {
                            Text(
                                text = stringResource(R.string.firmware_auto_applied),
                                style = MochiTheme.textStyles.footnote,
                                color = MochiTheme.colorScheme.onPrimaryContainer,
                            )
                        }
                    }
                }
            }
        }

        item(key = "region-chips") {
            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                item {
                    MochiChip(
                        label = stringResource(R.string.rootflow_firmware_filter_all),
                        selected = filterRegion == null,
                        onClick = { filterRegion = null },
                    )
                }
                items(RootViewModel.Region.entries.toList()) { region ->
                    MochiChip(
                        label = region.label,
                        selected = filterRegion == region,
                        onClick = { filterRegion = if (filterRegion == region) null else region },
                    )
                }
            }
        }

        if (packagedSeries != null) {
            val deviceSeries = RootViewModel.Series.fromModel(Build.MODEL)
            if (deviceSeries != null && deviceSeries != packagedSeries) {
                item(key = "wrong-series-banner") {
                    val errColors =
                        MochiListDefaults.colors(
                            container = MochiTheme.colorScheme.errorContainer,
                            content = MochiTheme.colorScheme.onErrorContainer,
                            secondary = MochiTheme.colorScheme.onErrorContainer,
                        )
                    MochiListCard(colors = errColors, showDividers = false) {
                        Text(
                            text =
                                stringResource(
                                    R.string.firmware_wrong_series_pack,
                                    deviceSeries.label,
                                    packagedSeries.label,
                                ),
                            style = MochiTheme.textStyles.footnote,
                            color = MochiTheme.colorScheme.onErrorContainer,
                            modifier = Modifier.padding(14.dp),
                        )
                    }
                }
            }
        } else {
            item(key = "series-chips") {
                LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    item {
                        MochiChip(
                            label = stringResource(R.string.rootflow_firmware_filter_all),
                            selected = filterSeries == null,
                            onClick = { filterSeries = null },
                        )
                    }
                    items(RootViewModel.Series.entries.toList()) { series ->
                        MochiChip(
                            label = series.label,
                            selected = filterSeries == series,
                            onClick = {
                                filterSeries = if (filterSeries == series) null else series
                            },
                        )
                    }
                }
            }
        }

        item(key = "status-source") {
            Text(
                text =
                    stringResource(
                        if (payload.entries.isEmpty()) R.string.rootflow_status_bundled
                        else R.string.rootflow_status_online,
                    ),
                style = MochiTheme.textStyles.footnote,
                color = MochiTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(horizontal = 4.dp),
            )
        }

        item(key = "selection-tabs") {
            SelectionTabs(vm = vm, firmwareVersion = firmwareVersion)
        }

        if (allVersions.isEmpty()) {
            item(key = "no-match") {
                MochiListCard(showDividers = false) {
                    Box(
                        modifier = Modifier.fillMaxWidth().padding(vertical = 36.dp, horizontal = 16.dp),
                        contentAlignment = Alignment.Center,
                    ) {
                        Text(
                            text = stringResource(R.string.rootflow_firmware_no_match),
                            style = MochiTheme.textStyles.subhead,
                            color = MochiTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
            }
        } else if (normalizedQuery.isEmpty() && filterRegion == null && filterSeries == null) {
            item(key = "series-hint") {
                MochiListCard(showDividers = false) {
                    Text(
                        text = stringResource(R.string.rootflow_series_hint),
                        style = MochiTheme.textStyles.footnote,
                        color = MochiTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(14.dp),
                    )
                }
            }
            RootViewModel.Region.entries.forEach { region ->
                val versions = allVersions.filter { it.region == region }
                if (versions.isEmpty()) return@forEach
                val groups =
                    versions
                        .groupBy { it.engine.name + "|" + it.assetName }
                        .values
                        .sortedWith(
                            compareByDescending<List<RootViewModel.FirmwareVersion>> { g ->
                                g.any { it.tested }
                            }
                                .thenByDescending { g ->
                                    g.first().engine == RootViewModel.Engine.POSIX_CPUTIMERS_98260
                                }
                                .thenByDescending { g -> g.size },
                        )
                item(key = "region-header-${region.name}") {
                    Text(
                        text = region.label,
                        style = MochiTheme.textStyles.navTitle,
                        color = MochiTheme.colorScheme.primary,
                        modifier = Modifier.padding(horizontal = 4.dp, vertical = 2.dp),
                    )
                }
                groups.forEach { group ->
                    item(key = "target-${group.first().name}") {
                        TargetGroupCard(
                            vm = vm,
                            versions = group,
                            selected = firmwareVersion,
                            onSelect = { vm.firmwareVersion = it },
                            modifier = Modifier.animateItem(),
                        )
                    }
                }
            }
        } else {
            item(key = "flat-results") {
                FirmwareVersionCard(
                    vm = vm,
                    versions = allVersions,
                    selected = firmwareVersion,
                    onSelect = { vm.firmwareVersion = it },
                )
            }
        }
    }
}

@Composable
private fun TargetGroupCard(
    vm: RootViewModel,
    versions: List<RootViewModel.FirmwareVersion>,
    selected: RootViewModel.FirmwareVersion,
    onSelect: (RootViewModel.FirmwareVersion) -> Unit,
    modifier: Modifier = Modifier,
) {
    var expanded by rememberSaveable { mutableStateOf(false) }
    val anyTested = versions.any { it.tested }
    val containsSelected = versions.any { it.name == selected.name }
    val engineLabel =
        when (versions.first().engine) {
            RootViewModel.Engine.POSIX_CPUTIMERS_98260 -> RootViewModel.Engine.POSIX_CPUTIMERS_98260.displayName
            RootViewModel.Engine.WACOM_HID_99491 -> RootViewModel.Engine.WACOM_HID_99491.displayName
            else -> "GhostLock 43499"
        }
    val title = versions.first().kernelBuildNumber?.let { "kernel $it" } ?: versions.first().range
    val aliases = versions.map { it.device }.distinct()
    val defaultEntry =
        versions.firstOrNull { it.name == selected.name }
            ?: versions.firstOrNull { it.tested }
            ?: versions.first()

    Column(
        modifier =
            modifier
                .fillMaxWidth()
                .animateContentSize(MaterialTheme.motionScheme.defaultSpatialSpec<IntSize>()),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        MochiListCard(showDividers = versions.size > 1) {
            MochiListRow(
                title = "$engineLabel · $title",
                subtitle =
                    aliases.take(3).joinToString(" / ") +
                        if (aliases.size > 3) " 等 ${aliases.size} 个机型" else "",
                checked = containsSelected,
                status = {
                    MochiListStatusChip(
                        text =
                            stringResource(
                                if (anyTested) R.string.firmware_auto_tested
                                else R.string.firmware_auto_untested
                            ),
                        containerColor =
                            if (anyTested) MochiTheme.colorScheme.primaryContainer
                            else MochiTheme.colorScheme.surfaceContainerHighest,
                        contentColor =
                            if (anyTested) MochiTheme.colorScheme.onPrimaryContainer
                            else MochiTheme.colorScheme.onSurfaceVariant,
                    )
                },
                onClick = { onSelect(defaultEntry) },
            )
            if (versions.size > 1) {
                MochiListRow(
                    title = "${versions.size} 个构建",
                    value =
                        stringResource(
                            if (expanded) R.string.firmware_target_collapse
                            else R.string.firmware_target_expand
                        ),
                    chevron = true,
                    onClick = { expanded = !expanded },
                )
            }
        }
        if (expanded) {
            FirmwareVersionCard(
                vm = vm,
                versions = versions,
                selected = selected,
                onSelect = onSelect,
            )
        }
    }
}

@Composable
private fun FirmwareVersionCard(
    vm: RootViewModel,
    versions: List<RootViewModel.FirmwareVersion>,
    selected: RootViewModel.FirmwareVersion,
    onSelect: (RootViewModel.FirmwareVersion) -> Unit,
) {
    val payloadInCard by vm.payloadStatus.collectAsStateWithLifecycle()
    MochiListSection {
        versions.forEach { version ->
            val entry = payloadInCard.entries[version.name]
            val subtitleLines = buildList {
                add(stringResource(R.string.rootflow_firmware_device, version.device))
                add(stringResource(R.string.rootflow_firmware_range, version.range))
                entry?.note?.takeIf { it.isNotEmpty() }?.let { add(it) }
                entry?.rateText?.takeIf { it.isNotEmpty() }?.let {
                    add(stringResource(R.string.rootflow_firmware_stats, it))
                }
            }
            val testState = vm.testStateOf(version)
            MochiListRow(
                title = version.label,
                subtitle = subtitleLines.joinToString(" · "),
                checked = selected == version,
                enabled = version.enabled,
                status =
                    when (testState) {
                        RootViewModel.PayloadTestState.TESTED -> {
                            {
                                MochiListStatusChip(
                                    text = stringResource(R.string.rootflow_firmware_tested),
                                    containerColor = MochiTheme.colorScheme.primaryContainer,
                                    contentColor = MochiTheme.colorScheme.onPrimaryContainer,
                                )
                            }
                        }
                        RootViewModel.PayloadTestState.UNKNOWN -> {
                            {
                                MochiListStatusChip(
                                    text = stringResource(R.string.rootflow_firmware_unknown),
                                    containerColor = MochiTheme.colorScheme.surfaceContainerHighest,
                                    contentColor = MochiTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                        }
                        RootViewModel.PayloadTestState.UNTESTED -> null
                    },
                onClick = { if (version.enabled) onSelect(version) },
            )
        }
    }
}

@Composable
private fun SelectionTabs(
    vm: RootViewModel,
    firmwareVersion: RootViewModel.FirmwareVersion,
) {
    val ksuVersions =
        vm.availableFirmwareVersions
            .flatMap { vm.ksuVersionsFor(it) }
            .distinct()
            .sortedDescending()
    val ksuPref by vm.ksuVersionState.collectAsStateWithLifecycle()
    val ksuEffective = vm.ksuVersionEffective(firmwareVersion, ksuPref)

    val engineOptions = vm.engineOptionsFor(firmwareVersion)
    val enginePref by vm.engineState.collectAsStateWithLifecycle()
    val engineEffective = vm.engineEffective(firmwareVersion, enginePref)

    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        if (ksuVersions.size > 1) {
            MochiListSection(
                header = stringResource(R.string.rootflow_ksu_tab_title),
                footer =
                    stringResource(R.string.rootflow_ksu_tab_hint, ksuEffective.ifEmpty { "—" }),
            ) {
                Box(modifier = Modifier.padding(12.dp)) {
                    MochiSegmentedControl(
                        selectedIndex = ksuVersions.indexOf(ksuEffective).coerceAtLeast(0),
                        onSelect = { idx -> ksuVersions.getOrNull(idx)?.let { vm.setKsuVersion(it) } },
                        items = ksuVersions.toImmutableList(),
                        colors = appSegmentedColors(),
                        modifier = Modifier.fillMaxWidth(),
                    )
                }
            }
        }
        if (engineOptions.size > 1) {
            val engineLabels =
                engineOptions.map { engine ->
                    stringResource(
                        if (engine == RootViewModel.Engine.POSIX_CPUTIMERS_98260)
                            R.string.rootflow_engine_samtimer
                        else R.string.rootflow_engine_ghostlock
                    )
                }
            val selectedLabel =
                stringResource(
                    if (engineEffective == RootViewModel.Engine.POSIX_CPUTIMERS_98260)
                        R.string.rootflow_engine_samtimer
                    else R.string.rootflow_engine_ghostlock
                )
            MochiListSection(
                header = stringResource(R.string.rootflow_engine_tab_title),
                footer = stringResource(R.string.rootflow_engine_tab_hint, selectedLabel),
            ) {
                Box(modifier = Modifier.padding(12.dp)) {
                    MochiSegmentedControl(
                        selectedIndex = engineOptions.indexOf(engineEffective).coerceAtLeast(0),
                        onSelect = { idx ->
                            engineOptions.getOrNull(idx)?.let { vm.setEngine(it) }
                        },
                        items = engineLabels.toImmutableList(),
                        colors = appSegmentedColors(),
                        modifier = Modifier.fillMaxWidth(),
                    )
                }
            }
        }
    }
}
