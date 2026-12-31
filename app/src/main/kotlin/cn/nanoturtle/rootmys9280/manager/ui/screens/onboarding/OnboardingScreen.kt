package cn.nanoturtle.rootmys9280.manager.ui.screens.onboarding

import android.Manifest
import android.content.pm.PackageManager
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import cn.nanoturtle.rootmys9280.manager.R
import cn.nanoturtle.rootmys9280.manager.rootmy.LogSharing
import cn.nanoturtle.rootmys9280.manager.rootmy.OnboardingPrefs
import cn.nanoturtle.rootmys9280.manager.ui.screens.wiki.WikiContent
import ui.feice.mochi.basic.MochiButton
import ui.feice.mochi.basic.MochiButtonStyle
import ui.feice.mochi.basic.Text
import ui.feice.mochi.icons.MochiLucideIcon
import ui.feice.mochi.list.MochiListRow
import ui.feice.mochi.list.MochiListSection
import ui.feice.mochi.shape.MochiRoundedRectangle
import ui.feice.mochi.theme.MochiDefaults
import ui.feice.mochi.theme.MochiTheme

/**
 * 首次启动引导（MochiUI 版）：必读指南 → 通知权限 → 运行日志共享方式。
 */
@Composable
fun OnboardingScreen(onFinished: () -> Unit) {
    val context = LocalContext.current
    var step by remember { mutableIntStateOf(0) }
    var logSharing by remember { mutableStateOf(OnboardingPrefs.logSharing(context)) }

    val needsNotification =
        Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
            ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) !=
                PackageManager.PERMISSION_GRANTED

    val notificationLauncher =
        rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { _ ->
            OnboardingPrefs.markNotificationAsked(context)
            step = 2
        }

    Box(
        modifier =
            Modifier.fillMaxSize()
                .background(MochiDefaults.groupedBackground())
                .windowInsetsPadding(WindowInsets.safeDrawing),
    ) {
        val effects = MaterialTheme.motionScheme.defaultEffectsSpec<Float>()
        val spatial = MaterialTheme.motionScheme.defaultSpatialSpec<IntOffset>()
        AnimatedContent(
            targetState = step,
            transitionSpec = {
                (fadeIn(effects) + slideInHorizontally(spatial) { it / 12 })
                    .togetherWith(fadeOut(effects))
            },
            label = "onboarding-step",
        ) { currentStep ->
            when (currentStep) {
                0 -> {
                    Column(Modifier.fillMaxSize()) {
                        Column(
                            modifier =
                                Modifier.weight(1f)
                                    .verticalScroll(rememberScrollState())
                                    .padding(horizontal = 16.dp),
                        ) {
                            WikiContent()
                            Spacer(Modifier.height(16.dp))
                        }
                        OnboardingFooter(
                            primary = stringResource(R.string.onboarding_wiki_agree),
                            onPrimary = {
                                OnboardingPrefs.markWikiAccepted(context)
                                step = if (needsNotification) 1 else 2
                            },
                        )
                    }
                }
                1 -> {
                    OnboardingPage(
                        iconName = "bell",
                        title = stringResource(R.string.onboarding_notif_title),
                        body = stringResource(R.string.onboarding_notif_body),
                        footer = {
                            Column(
                                modifier = Modifier.fillMaxWidth(),
                                verticalArrangement = Arrangement.spacedBy(8.dp),
                            ) {
                                MochiButton(
                                    onClick = {
                                        OnboardingPrefs.markNotificationAsked(context)
                                        notificationLauncher.launch(
                                            Manifest.permission.POST_NOTIFICATIONS
                                        )
                                    },
                                    style = MochiButtonStyle.Filled,
                                    modifier = Modifier.fillMaxWidth(),
                                ) {
                                    Text(stringResource(R.string.onboarding_notif_grant))
                                }
                                MochiButton(
                                    onClick = {
                                        OnboardingPrefs.markNotificationAsked(context)
                                        step = 2
                                    },
                                    style = MochiButtonStyle.Text,
                                    modifier = Modifier.fillMaxWidth(),
                                ) {
                                    Text(stringResource(R.string.onboarding_notif_skip))
                                }
                            }
                        },
                    )
                }
                else -> {
                    OnboardingPage(
                        iconName = "cloud-upload",
                        title = stringResource(R.string.onboarding_log_title),
                        body = stringResource(R.string.onboarding_log_body),
                        footer = {
                            MochiButton(
                                onClick = {
                                    OnboardingPrefs.setLogSharing(context, logSharing)
                                    OnboardingPrefs.markDone(context)
                                    onFinished()
                                },
                                style = MochiButtonStyle.Filled,
                                modifier = Modifier.fillMaxWidth(),
                            ) {
                                Text(stringResource(R.string.onboarding_finish))
                            }
                        },
                    ) {
                        MochiListSection {
                            LogSharing.entries.forEach { mode ->
                                MochiListRow(
                                    title = stringResource(logSharingLabel(mode)),
                                    subtitle = stringResource(logSharingDescription(mode)),
                                    checked = logSharing == mode,
                                    onClick = { logSharing = mode },
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun OnboardingPage(
    iconName: String,
    title: String,
    body: String,
    footer: @Composable () -> Unit,
    content: (@Composable () -> Unit)? = null,
) {
    Column(Modifier.fillMaxSize()) {
        Column(
            modifier =
                Modifier.weight(1f)
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 20.dp, vertical = 32.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Box(
                modifier =
                    Modifier.size(64.dp)
                        .background(
                            MochiTheme.colorScheme.primaryContainer,
                            MochiRoundedRectangle(20.dp),
                        ),
                contentAlignment = Alignment.Center,
            ) {
                MochiLucideIcon(
                    name = iconName,
                    size = 28.dp,
                    tint = MochiTheme.colorScheme.onPrimaryContainer,
                )
            }
            Text(
                text = title,
                style = MochiTheme.textStyles.headlineSmall.copy(fontWeight = FontWeight.SemiBold),
                color = MochiTheme.colorScheme.onSurface,
            )
            Text(
                text = body,
                style = MochiTheme.textStyles.subhead,
                color = MochiTheme.colorScheme.onSurfaceVariant,
            )
            if (content != null) {
                Spacer(Modifier.height(4.dp))
                content()
            }
        }
        OnboardingFooter { footer() }
    }
}

@Composable
private fun OnboardingFooter(
    primary: String? = null,
    onPrimary: (() -> Unit)? = null,
    content: (@Composable () -> Unit)? = null,
) {
    Box(
        modifier = Modifier.fillMaxWidth().background(MochiTheme.colorScheme.surfaceContainer),
    ) {
        Column(Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 16.dp)) {
            if (content != null) {
                content()
            } else if (primary != null && onPrimary != null) {
                MochiButton(
                    onClick = onPrimary,
                    style = MochiButtonStyle.Filled,
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Text(primary)
                }
            }
        }
    }
}

fun logSharingLabel(mode: LogSharing): Int =
    when (mode) {
        LogSharing.ALWAYS -> R.string.log_sharing_always
        LogSharing.MANUAL -> R.string.log_sharing_manual
        LogSharing.NEVER -> R.string.log_sharing_never
    }

fun logSharingDescription(mode: LogSharing): Int =
    when (mode) {
        LogSharing.ALWAYS -> R.string.log_sharing_always_desc
        LogSharing.MANUAL -> R.string.log_sharing_manual_desc
        LogSharing.NEVER -> R.string.log_sharing_never_desc
    }
