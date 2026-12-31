package cn.nanoturtle.rootmys9280.manager.ui.screens.rootflow

import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.core.app.NotificationManagerCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import cn.nanoturtle.rootmys9280.manager.R
import cn.nanoturtle.rootmys9280.manager.di.ServiceLocator
import cn.nanoturtle.rootmys9280.manager.rootmy.AdbPairingFlow
import cn.nanoturtle.rootmys9280.manager.rootmy.AdbWirelessController
import cn.nanoturtle.rootmys9280.manager.rootmy.Announcer
import cn.nanoturtle.rootmys9280.manager.rootmy.RootViewModel
import cn.nanoturtle.rootmys9280.manager.ui.components.AnnouncerCard
import cn.nanoturtle.rootmys9280.manager.ui.components.VectorAmbienceSettings
import cn.nanoturtle.rootmys9280.manager.ui.navigation.LocalNavigator
import cn.nanoturtle.rootmys9280.manager.ui.navigation.TopLevelRoute
import cn.nanoturtle.rootmys9280.ui.StatusHeader
import cn.nanoturtle.rootmys9280.ui.StatusTone
import cn.nanoturtle.rootmys9280.ui.ambience.AmbienceKind
import kotlinx.collections.immutable.persistentListOf
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import ui.feice.mochi.basic.MochiActivityIndicator
import ui.feice.mochi.basic.MochiButton
import ui.feice.mochi.basic.MochiButtonGroup
import ui.feice.mochi.basic.MochiButtonStyle
import ui.feice.mochi.basic.MochiDialog
import ui.feice.mochi.basic.MochiDialogAction
import ui.feice.mochi.basic.MochiDialogActionRole
import ui.feice.mochi.basic.MochiSwitch
import ui.feice.mochi.basic.MochiTextField
import ui.feice.mochi.basic.Text
import ui.feice.mochi.icons.MochiLucideIcon
import ui.feice.mochi.list.MochiListCard
import ui.feice.mochi.list.MochiListLeadingStyle
import ui.feice.mochi.list.MochiListRow
import ui.feice.mochi.list.MochiListSection
import ui.feice.mochi.list.MochiListStatusChip
import ui.feice.mochi.navigation.MochiTabScaffoldDefaults
import ui.feice.mochi.shape.MochiRoundedRectangle
import ui.feice.mochi.theme.MochiDefaults
import ui.feice.mochi.theme.MochiTheme

/**
 * 免解锁 Root 主页（MochiUI 版，保留 Vector 同款全出血品牌 [StatusHeader] banner）。
 */
@Composable
fun RootFlowScreen(
    vm: RootViewModel = ServiceLocator.rootViewModel,
    onGoAbout: (() -> Unit)? = null,
    onOpenFirmwareSelect: (() -> Unit)? = null,
    onOpenAnnouncements: (() -> Unit)? = null,
    onOpenAppearance: (() -> Unit)? = null,
) {
    val state by vm.state.collectAsStateWithLifecycle()
    RootFlowContent(
        vm = vm,
        state = state,
        firmwareVersion = vm.firmwareVersionState.collectAsStateWithLifecycle().value,
        onGoAbout = onGoAbout,
        onOpenFirmwareSelect = onOpenFirmwareSelect,
        onOpenAnnouncements = onOpenAnnouncements,
        onOpenAppearance = onOpenAppearance,
    )
}

@Composable
private fun RootFlowContent(
    vm: RootViewModel,
    state: RootViewModel.UiState,
    firmwareVersion: RootViewModel.FirmwareVersion,
    modifier: Modifier = Modifier,
    onGoAbout: (() -> Unit)? = null,
    onOpenFirmwareSelect: (() -> Unit)? = null,
    onOpenAnnouncements: (() -> Unit)? = null,
    onOpenAppearance: (() -> Unit)? = null,
) {
    val announcerContext = LocalContext.current
    var announcements by remember { mutableStateOf<List<Announcer.Item>>(emptyList()) }
    var hasAnyAnnouncement by remember { mutableStateOf(false) }
    LaunchedEffect(Unit) {
        val feed = withContext(Dispatchers.IO) { Announcer.feed(announcerContext) }
        announcements = feed.fresh
        hasAnyAnnouncement = feed.all.isNotEmpty()
    }

    val navigator = LocalNavigator.current
    LaunchedEffect(state.busy) {
        if (state.busy) navigator.switchTo(TopLevelRoute.Logs)
    }

    var exportResult by remember { mutableStateOf<String?>(null) }
    var showLanguage by remember { mutableStateOf(false) }
    var showKsuDetail by remember { mutableStateOf(false) }
    var donationMilestone by remember { mutableIntStateOf(0) }
    val uploadPrompt by vm.uploadPrompt.collectAsStateWithLifecycle()
    val buildMismatch by vm.buildMismatch.collectAsStateWithLifecycle()
    val shizukuLost by vm.shizukuLost.collectAsStateWithLifecycle()
    val scope = rememberCoroutineScope()
    val context = LocalContext.current
    val listState = rememberLazyListState()

    LaunchedEffect(Unit) {
        vm.donationEvent.collect { count -> donationMilestone = count }
    }

    LaunchedEffect(Unit) {
        vm.ensureShizukuPermission()
        vm.refreshKsuStatus()
        vm.refreshKnox()
        while (true) {
            delay(2_000)
            vm.refreshKsuStatus()
        }
    }

    if (showLanguage) {
        cn.nanoturtle.rootmys9280.ui.locale.LanguageSheet(
            controller = cn.nanoturtle.rootmys9280.manager.di.VectorLocaleController,
            onDismiss = { showLanguage = false },
        )
    }

    MochiDialog(
        visible = showKsuDetail,
        onDismissRequest = { showKsuDetail = false },
        title = stringResource(R.string.ksu_detail_title),
        message = state.ksuDetail.ifBlank { stringResource(R.string.ksu_detail_unknown) },
        icon = {
            MochiLucideIcon("shield-check", size = 28.dp, tint = MochiTheme.colorScheme.primary)
        },
        actions =
            persistentListOf(
                MochiDialogAction(
                    label = stringResource(R.string.ksu_detail_close),
                    role = MochiDialogActionRole.Primary,
                    onClick = { showKsuDetail = false },
                ),
            ),
    )

    MochiDialog(
        visible = donationMilestone > 0,
        onDismissRequest = { donationMilestone = 0 },
        title = stringResource(R.string.donation_title),
        message =
            if (donationMilestone > 0) stringResource(R.string.donation_body, donationMilestone)
            else null,
        icon = {
            MochiLucideIcon("heart", size = 28.dp, tint = MochiTheme.colorScheme.primary)
        },
        actions =
            persistentListOf(
                MochiDialogAction(
                    label = stringResource(R.string.donation_later),
                    role = MochiDialogActionRole.Cancel,
                    onClick = { donationMilestone = 0 },
                ),
                MochiDialogAction(
                    label = stringResource(R.string.donation_go_about),
                    role = MochiDialogActionRole.Primary,
                    onClick = {
                        donationMilestone = 0
                        onGoAbout?.invoke()
                    },
                ),
            ),
    )

    MochiDialog(
        visible = buildMismatch != null,
        onDismissRequest = { vm.dismissBuildMismatch() },
        title = stringResource(R.string.rootflow_build_mismatch_title),
        message = buildMismatch,
        icon = {
            MochiLucideIcon("zap", size = 28.dp, tint = MochiTheme.colorScheme.error)
        },
        actions =
            persistentListOf(
                MochiDialogAction(
                    label = stringResource(R.string.rootflow_build_mismatch_cancel),
                    role = MochiDialogActionRole.Cancel,
                    onClick = { vm.dismissBuildMismatch() },
                ),
                MochiDialogAction(
                    label = stringResource(R.string.rootflow_build_mismatch_continue),
                    role = MochiDialogActionRole.Destructive,
                    onClick = { vm.confirmStartAnyway() },
                ),
            ),
    )

    MochiDialog(
        visible = shizukuLost,
        onDismissRequest = { vm.dismissShizukuLost() },
        title = stringResource(R.string.rootflow_shizuku_lost_title),
        message = stringResource(R.string.rootflow_shizuku_lost_body),
        icon = {
            MochiLucideIcon("terminal", size = 28.dp, tint = MochiTheme.colorScheme.primary)
        },
        actions =
            persistentListOf(
                MochiDialogAction(
                    label = stringResource(R.string.rootflow_shizuku_lost_later),
                    role = MochiDialogActionRole.Cancel,
                    onClick = { vm.dismissShizukuLost() },
                ),
                MochiDialogAction(
                    label = stringResource(R.string.rootflow_shizuku_lost_switch),
                    role = MochiDialogActionRole.Primary,
                    onClick = { vm.switchToAdbWireless() },
                ),
            ),
    )

    MochiDialog(
        visible = uploadPrompt,
        onDismissRequest = { vm.dismissUploadPrompt() },
        title = stringResource(R.string.log_upload_prompt_title),
        message = stringResource(R.string.log_upload_prompt_body),
        icon = {
            MochiLucideIcon("info", size = 28.dp, tint = MochiTheme.colorScheme.primary)
        },
        actions =
            persistentListOf(
                MochiDialogAction(
                    label = stringResource(R.string.log_upload_skip),
                    role = MochiDialogActionRole.Cancel,
                    onClick = { vm.dismissUploadPrompt() },
                ),
                MochiDialogAction(
                    label = stringResource(R.string.logs_upload),
                    role = MochiDialogActionRole.Primary,
                    onClick = {
                        vm.dismissUploadPrompt()
                        scope.launch {
                            val result = vm.uploadLog(RootViewModel.SOURCE_PROMPT)
                            android.widget.Toast.makeText(
                                    context,
                                    result,
                                    android.widget.Toast.LENGTH_LONG,
                                )
                                .show()
                        }
                    },
                ),
            ),
    )

    Box(modifier = modifier.fillMaxSize().background(MochiDefaults.groupedBackground())) {
        LazyColumn(
            state = listState,
            modifier = Modifier.fillMaxSize(),
        ) {
            item {
                // 品牌标识：完整保留 Vector 同款全出血 StatusHeader banner
                val ambienceKey by
                    ServiceLocator.settings.headerAmbience.collectAsStateWithLifecycle()
                val tone: StatusTone =
                    when {
                        state.busy -> StatusTone.Neutral
                        state.ksuZombie -> StatusTone.Error
                        state.rooted -> StatusTone.Active
                        state.ksuLoaded -> StatusTone.Neutral
                        else -> StatusTone.Error
                    }
                val statusWord =
                    when {
                        state.busy -> stringResource(R.string.status_checking)
                        state.ksuZombie -> stringResource(R.string.status_driver_stale)
                        state.rooted && state.ksuLateLoad ->
                            stringResource(R.string.status_active_lateload)
                        state.rooted -> stringResource(R.string.status_active)
                        state.ksuLoaded -> stringResource(R.string.status_driver_only)
                        else -> stringResource(R.string.status_inactive)
                    }
                StatusHeader(
                    brand = "RootMyS24",
                    statusWord = statusWord,
                    tone = tone,
                    ambience = AmbienceKind.from(ambienceKey),
                    ambienceSettings = VectorAmbienceSettings,
                    onOpenStatus = { showKsuDetail = true },
                    detail = { contentColor ->
                        androidx.compose.material3.Text(
                            text =
                                state.knoxState.ifBlank {
                                    stringResource(R.string.rootflow_detail_fallback)
                                },
                            style = MaterialTheme.typography.bodyMedium,
                            color = contentColor,
                        )
                    },
                    appearanceLabel = stringResource(R.string.appearance_title),
                    onOpenAppearance = onOpenAppearance,
                    languageLabel = stringResource(R.string.language_title),
                    onOpenLanguage = { showLanguage = true },
                )
            }

            if (hasAnyAnnouncement || announcements.isNotEmpty()) {
                item {
                    AnnouncerCard(
                        items = announcements,
                        onOpenAll = onOpenAnnouncements,
                        onOpenItem = { onOpenAnnouncements?.invoke() },
                        onDismiss = { item ->
                            announcements = announcements.filterNot { it.id == item.id }
                            Announcer.dismiss(announcerContext, item.id)
                        },
                        onOpenLink = { url ->
                            runCatching {
                                announcerContext.startActivity(
                                    android.content.Intent(
                                        android.content.Intent.ACTION_VIEW,
                                        android.net.Uri.parse(url),
                                    )
                                )
                            }
                        },
                        onAction = { item ->
                            when (item.action) {
                                Announcer.Action.OPEN_ABOUT -> onGoAbout?.invoke()
                                Announcer.Action.DISMISS -> {
                                    announcements = announcements.filterNot { it.id == item.id }
                                    Announcer.dismiss(announcerContext, item.id)
                                }
                                else -> Unit
                            }
                        },
                    )
                }
            }

            item {
                val selectedVersion = firmwareVersion
                MochiListSection(
                    header = stringResource(R.string.rootflow_firmware_label),
                    footer = stringResource(R.string.rootflow_screen_off_hint),
                    modifier = Modifier.padding(start = 16.dp, end = 16.dp, top = 16.dp),
                ) {
                    MochiListRow(
                        title = "${selectedVersion.region.label} · ${selectedVersion.label}",
                        subtitle =
                            stringResource(R.string.rootflow_firmware_device, selectedVersion.device) +
                                "\n" +
                                stringResource(
                                    R.string.rootflow_firmware_range,
                                    selectedVersion.range,
                                ),
                        leading = {
                            HomeTileIcon(
                                "cpu",
                                MochiTheme.colorScheme.primary,
                                MochiTheme.colorScheme.onPrimary,
                            )
                        },
                        leadingStyle = MochiListLeadingStyle.Tile,
                        chevron = true,
                        enabled = !state.busy,
                        onClick = { onOpenFirmwareSelect?.invoke() },
                    )
                    Column(
                        modifier = Modifier.fillMaxWidth().padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        Text(
                            text =
                                stringResource(
                                    R.string.rootflow_firmware_hint,
                                    vm.payloadLabelFor(selectedVersion),
                                ),
                            style = MochiTheme.textStyles.footnote,
                            color = MochiTheme.colorScheme.onSurfaceVariant,
                        )
                        val actionEffects = MaterialTheme.motionScheme.fastEffectsSpec<Float>()
                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(12.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp),
                            itemVerticalAlignment = Alignment.CenterVertically,
                        ) {
                            MochiButtonGroup {
                                MochiButton(
                                    onClick = { vm.start() },
                                    enabled = !state.busy,
                                    style = MochiButtonStyle.Filled,
                                ) {
                                    AnimatedContent(
                                        targetState = state.busy,
                                        transitionSpec = {
                                            fadeIn(actionEffects) togetherWith fadeOut(actionEffects)
                                        },
                                        label = "rootActionButton",
                                    ) { busy ->
                                        Row(verticalAlignment = Alignment.CenterVertically) {
                                            if (!busy) {
                                                MochiLucideIcon(
                                                    name = "play",
                                                    size = 16.dp,
                                                    tint = MochiTheme.colorScheme.onPrimary,
                                                )
                                                Spacer(Modifier.width(6.dp))
                                            }
                                            Text(
                                                if (busy) stringResource(R.string.rootflow_running)
                                                else stringResource(R.string.rootflow_start),
                                            )
                                        }
                                    }
                                }
                            }
                            AnimatedContent(
                                targetState =
                                    when {
                                        state.busy -> 1
                                        state.rooted -> 2
                                        else -> 0
                                    },
                                transitionSpec = {
                                    (fadeIn(actionEffects) +
                                            scaleIn(actionEffects, initialScale = 0.88f))
                                        .togetherWith(fadeOut(actionEffects))
                                },
                                label = "rootActionBadge",
                            ) { badgeState ->
                                when (badgeState) {
                                    1 -> MochiActivityIndicator(size = 22.dp)
                                    2 ->
                                        MochiListStatusChip(
                                            text = stringResource(R.string.rootflow_done),
                                            icon = { tint ->
                                                MochiLucideIcon(
                                                    name = "check",
                                                    size = 14.dp,
                                                    tint = tint,
                                                )
                                            },
                                            containerColor =
                                                MochiTheme.colorScheme.primaryContainer,
                                            contentColor =
                                                MochiTheme.colorScheme.onPrimaryContainer,
                                        )
                                    else -> Unit
                                }
                            }
                        }
                    }
                }
            }

            item {
                AuthCard(
                    vm = vm,
                    state = state,
                    modifier = Modifier.padding(start = 16.dp, end = 16.dp, top = 16.dp),
                )
            }

            item {
                SettingsCard(
                    vm = vm,
                    state = state,
                    exportResult = exportResult,
                    onExport = { scope.launch { exportResult = vm.dumpLog() } },
                    onExportResultShown = { exportResult = null },
                    modifier = Modifier.padding(start = 16.dp, end = 16.dp, top = 16.dp),
                )
            }

            item {
                Spacer(Modifier.height(MochiTabScaffoldDefaults.contentBottomPadding()))
            }
        }
    }
}

@Composable
private fun AuthCard(
    vm: RootViewModel,
    state: RootViewModel.UiState,
    modifier: Modifier = Modifier,
) {
    val scope = rememberCoroutineScope()
    val context = LocalContext.current
    val noNotificationPermissionText =
        stringResource(R.string.notification_adb_pairing_no_permission)
    val method = vm.authMethod
    val adbEnabled by vm.adbWirelessEnabled.collectAsStateWithLifecycle()
    val effectiveMethod = if (adbEnabled) method else RootViewModel.AuthMethod.SHIZUKU
    var host by remember { mutableStateOf("") }
    var port by remember { mutableStateOf("") }
    var pairPort by remember { mutableStateOf("") }
    var pairCode by remember { mutableStateOf("") }
    var connecting by remember { mutableStateOf(false) }
    var pairing by remember { mutableStateOf(false) }
    var paired by remember { mutableStateOf(false) }
    var pairError by remember { mutableStateOf<String?>(null) }

    val requestNotificationPermissionLauncher =
        rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
            if (granted) {
                val err = vm.startAdbPairingNotification(context)
                if (err != null) pairError = err
            } else {
                pairError = noNotificationPermissionText
            }
        }

    MochiListSection(
        header = stringResource(R.string.rootflow_auth_label),
        modifier = modifier,
    ) {
        MochiListRow(
            title = stringResource(R.string.rootflow_auth_shizuku),
            leading = {
                HomeTileIcon(
                    "shield-check",
                    MochiTheme.colorScheme.secondary,
                    MochiTheme.colorScheme.onSecondary,
                )
            },
            leadingStyle = MochiListLeadingStyle.Tile,
            checked = effectiveMethod == RootViewModel.AuthMethod.SHIZUKU,
            enabled = !state.busy,
            onClick = {
                vm.setAuthMethod(RootViewModel.AuthMethod.SHIZUKU)
                pairError = null
            },
        )
        if (adbEnabled) {
            MochiListRow(
                title = stringResource(R.string.rootflow_auth_adb),
                leading = {
                    HomeTileIcon(
                        "terminal",
                        MochiTheme.colorScheme.tertiary,
                        MochiTheme.colorScheme.onTertiary,
                    )
                },
                leadingStyle = MochiListLeadingStyle.Tile,
                checked = effectiveMethod == RootViewModel.AuthMethod.ADB_WIRELESS,
                enabled = !state.busy,
                onClick = {
                    vm.setAuthMethod(RootViewModel.AuthMethod.ADB_WIRELESS)
                    pairError = null
                },
            )
        }

        if (adbEnabled && effectiveMethod == RootViewModel.AuthMethod.ADB_WIRELESS) {
            val connected = AdbWirelessController.isConnected()
            Column(
                modifier = Modifier.fillMaxWidth().padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Text(
                    text =
                        when {
                            connected -> stringResource(R.string.rootflow_auth_adb_connected)
                            paired -> stringResource(R.string.rootflow_auth_adb_paired)
                            else -> stringResource(R.string.rootflow_auth_adb_hint)
                        },
                    style = MochiTheme.textStyles.footnote,
                    color =
                        if (connected) MochiTheme.colorScheme.primary
                        else MochiTheme.colorScheme.onSurfaceVariant,
                )

                if (!connected) {
                    if (AdbPairingFlow.isAvailable()) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Text(
                                text = stringResource(R.string.rootflow_auth_adb_pair_notify_hint),
                                style = MochiTheme.textStyles.footnote,
                                color = MochiTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.weight(1f).padding(end = 8.dp),
                            )
                            MochiButton(
                                onClick = {
                                    pairError = null
                                    val granted =
                                        Build.VERSION.SDK_INT < 33 ||
                                            NotificationManagerCompat.from(context)
                                                .areNotificationsEnabled()
                                    if (granted) {
                                        val err = vm.startAdbPairingNotification(context)
                                        if (err != null) pairError = err
                                    } else {
                                        requestNotificationPermissionLauncher.launch(
                                            android.Manifest.permission.POST_NOTIFICATIONS
                                        )
                                    }
                                },
                                enabled = !connecting && !pairing && !AdbPairingFlow.isSearching(),
                                style = MochiButtonStyle.Tonal,
                                minHeight = 40.dp,
                                contentPadding = PaddingValues(horizontal = 14.dp, vertical = 8.dp),
                            ) {
                                Text(stringResource(R.string.rootflow_auth_adb_pair_notify))
                            }
                        }
                        if (AdbPairingFlow.isSearching()) {
                            Text(
                                text = stringResource(R.string.rootflow_auth_adb_pairing),
                                style = MochiTheme.textStyles.footnote,
                                color = MochiTheme.colorScheme.primary,
                            )
                        }
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        MochiTextField(
                            value = host,
                            onValueChange = { host = it },
                            placeholder = stringResource(R.string.rootflow_auth_adb_host),
                            enabled = !connecting && !pairing,
                            modifier = Modifier.weight(1.4f),
                        )
                        MochiTextField(
                            value = pairPort,
                            onValueChange = { pairPort = it },
                            placeholder = stringResource(R.string.rootflow_auth_adb_pair_port),
                            enabled = !connecting && !pairing,
                            modifier = Modifier.weight(1f),
                        )
                        MochiTextField(
                            value = pairCode,
                            onValueChange = { pairCode = it },
                            placeholder = stringResource(R.string.rootflow_auth_adb_pair_code),
                            enabled = !connecting && !pairing,
                            modifier = Modifier.weight(1f),
                        )
                    }
                    MochiButton(
                        onClick = {
                            scope.launch {
                                pairing = true
                                pairError = null
                                val result = vm.pairAdbWireless(host, pairPort, pairCode)
                                if (result == null) paired = true else pairError = result
                                pairing = false
                            }
                        },
                        enabled = !connecting && !pairing,
                        style = MochiButtonStyle.Filled,
                        minHeight = 42.dp,
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        if (pairing) {
                            MochiActivityIndicator(size = 16.dp, color = MochiTheme.colorScheme.onPrimary)
                        } else {
                            Text(stringResource(R.string.rootflow_auth_adb_pair))
                        }
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        MochiTextField(
                            value = port,
                            onValueChange = { port = it },
                            placeholder = stringResource(R.string.rootflow_auth_adb_port),
                            enabled = !connecting && !pairing,
                            modifier = Modifier.weight(1f),
                        )
                        MochiButton(
                            onClick = {
                                scope.launch {
                                    connecting = true
                                    pairError = null
                                    pairError = vm.connectAdbWireless(host, port)
                                    connecting = false
                                }
                            },
                            enabled = !connecting && !pairing,
                            style = MochiButtonStyle.Tonal,
                            minHeight = 42.dp,
                            contentPadding = PaddingValues(horizontal = 18.dp, vertical = 8.dp),
                        ) {
                            if (connecting) {
                                MochiActivityIndicator(size = 16.dp)
                            } else {
                                Text(stringResource(R.string.rootflow_auth_adb_connect))
                            }
                        }
                    }
                } else {
                    MochiButton(
                        onClick = {
                            vm.disconnectAdbWireless()
                            pairError = null
                        },
                        enabled = !state.busy,
                        style = MochiButtonStyle.Tonal,
                        minHeight = 40.dp,
                    ) {
                        Text(stringResource(R.string.rootflow_auth_adb_disconnect))
                    }
                }
                if (pairError != null) {
                    Text(
                        text = pairError.orEmpty(),
                        style = MochiTheme.textStyles.footnote,
                        color = MochiTheme.colorScheme.error,
                    )
                }
            }
        }
    }
}

@Composable
private fun SettingsCard(
    vm: RootViewModel,
    state: RootViewModel.UiState,
    exportResult: String?,
    onExport: () -> Unit,
    onExportResultShown: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val bakasuEnabled by vm.bakasuKernelEnabledFlow.collectAsStateWithLifecycle()
    LaunchedEffect(exportResult) {
        if (exportResult != null) {
            delay(6_000)
            onExportResultShown()
        }
    }
    MochiListSection(
        header = stringResource(R.string.nav_settings),
        modifier = modifier,
    ) {
        MochiListRow(
            title = stringResource(R.string.rootflow_auto_screen_off),
            subtitle = stringResource(R.string.rootflow_auto_screen_off_summary),
            leading = {
                HomeTileIcon(
                    "moon",
                    MochiTheme.colorScheme.secondary,
                    MochiTheme.colorScheme.onSecondary,
                )
            },
            leadingStyle = MochiListLeadingStyle.Tile,
            trailing = {
                MochiSwitch(
                    checked = vm.autoScreenOff,
                    onCheckedChange = { vm.setAutoScreenOff(it) },
                )
            },
            onClick = { vm.setAutoScreenOff(!vm.autoScreenOff) },
        )
        MochiListRow(
            title = stringResource(R.string.rootflow_bakasu_kernel),
            subtitle = stringResource(R.string.rootflow_bakasu_kernel_summary),
            leading = {
                HomeTileIcon(
                    "layers",
                    MochiTheme.colorScheme.tertiary,
                    MochiTheme.colorScheme.onTertiary,
                )
            },
            leadingStyle = MochiListLeadingStyle.Tile,
            trailing = {
                MochiSwitch(
                    checked = bakasuEnabled,
                    onCheckedChange = { vm.setBakasuKernelEnabled(it) },
                )
            },
            onClick = { vm.setBakasuKernelEnabled(!bakasuEnabled) },
        )
        MochiListRow(
            title = stringResource(R.string.rootflow_knox_status),
            subtitle = state.knoxState.ifBlank { stringResource(R.string.rootflow_knox_loading) },
            leading = {
                HomeTileIcon(
                    "shield",
                    MochiTheme.colorScheme.primary,
                    MochiTheme.colorScheme.onPrimary,
                )
            },
            leadingStyle = MochiListLeadingStyle.Tile,
        )
        MochiListRow(
            title = stringResource(R.string.rootflow_export_log),
            subtitle = exportResult ?: stringResource(R.string.rootflow_export_log_placeholder),
            leading = {
                HomeTileIcon(
                    "download",
                    MochiTheme.colorScheme.primaryContainer,
                    MochiTheme.colorScheme.onPrimaryContainer,
                )
            },
            leadingStyle = MochiListLeadingStyle.Tile,
            trailing = {
                MochiButton(
                    onClick = onExport,
                    style = MochiButtonStyle.Tonal,
                    minHeight = 36.dp,
                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                ) {
                    Text(stringResource(R.string.rootflow_export))
                }
            },
            onClick = onExport,
        )
    }
}

@Composable
private fun HomeTileIcon(name: String, container: Color, tint: Color) {
    Box(
        modifier = Modifier.size(28.dp).background(container, MochiRoundedRectangle(8.dp)),
        contentAlignment = Alignment.Center,
    ) {
        MochiLucideIcon(name = name, size = 16.dp, tint = tint)
    }
}
