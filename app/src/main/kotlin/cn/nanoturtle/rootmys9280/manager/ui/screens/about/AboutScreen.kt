package cn.nanoturtle.rootmys9280.manager.ui.screens.about

import android.os.Build
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.core.graphics.drawable.toBitmap
import cn.nanoturtle.rootmys9280.manager.BuildConfig
import cn.nanoturtle.rootmys9280.manager.R
import cn.nanoturtle.rootmys9280.manager.rootmy.Forum
import cn.nanoturtle.rootmys9280.manager.rootmy.LogUploader
import cn.nanoturtle.rootmys9280.manager.ui.theme.VectorMono
import kotlinx.collections.immutable.persistentListOf
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import ui.feice.mochi.basic.MochiDialog
import ui.feice.mochi.basic.MochiDialogAction
import ui.feice.mochi.basic.MochiDialogActionRole
import ui.feice.mochi.basic.MochiTextField
import ui.feice.mochi.basic.Text
import ui.feice.mochi.icons.MochiLucideIcon
import ui.feice.mochi.list.MochiListCard
import ui.feice.mochi.list.MochiListLeadingStyle
import ui.feice.mochi.list.MochiListRow
import ui.feice.mochi.list.MochiListSection
import ui.feice.mochi.navigation.MochiLargeTitleScaffold
import ui.feice.mochi.shape.MochiRoundedRectangle
import ui.feice.mochi.theme.MochiTheme

private data class Faq(val question: String, val answer: String)

@Composable
private fun faqList(): List<Faq> =
    listOf(
        Faq(stringResource(R.string.about_faq_knox_q), stringResource(R.string.about_faq_knox_a)),
        Faq(stringResource(R.string.about_faq_devices_q), stringResource(R.string.about_faq_devices_a)),
        Faq(stringResource(R.string.about_faq_manager_q), stringResource(R.string.about_faq_manager_a)),
        Faq(stringResource(R.string.about_faq_retry_q), stringResource(R.string.about_faq_retry_a)),
        Faq(stringResource(R.string.about_faq_restart_q), stringResource(R.string.about_faq_restart_a)),
        Faq(stringResource(R.string.about_faq_untested_q), stringResource(R.string.about_faq_untested_a)),
        Faq(stringResource(R.string.about_faq_adb_q), stringResource(R.string.about_faq_adb_a)),
        Faq(stringResource(R.string.about_faq_uninstall_q), stringResource(R.string.about_faq_uninstall_a)),
    )

/**
 * 关于页（MochiUI 版）：使用 [MochiLargeTitleScaffold] + [MochiListCard] + [MochiListSection] + [MochiDialog]。
 */
@Composable
fun AboutScreen(
    onOpenUrl: (String) -> Unit,
    onOpenDonate: () -> Unit = {},
    onOpenWiki: () -> Unit = {},
    onOpenPrivacy: () -> Unit = {},
    onOpenForumUrl: (String) -> Unit = {},
    onOpenOpenSource: () -> Unit = {},
) {
    val context = LocalContext.current
    var showLicense by remember { mutableStateOf(false) }
    val licenseFallback = stringResource(R.string.about_license_load_failed)
    val licenseText =
        remember(context) {
            runCatching {
                    context.resources.openRawResource(R.raw.gpl_v3_license).bufferedReader().readText()
                }
                .getOrDefault(licenseFallback)
        }
    val appIcon =
        remember(context) {
            runCatching {
                    val info = context.packageManager.getApplicationInfo(context.packageName, 0)
                    info.loadIcon(context.packageManager).toBitmap().asImageBitmap()
                }
                .getOrNull()
        }

    MochiDialog(
        visible = showLicense,
        onDismissRequest = { showLicense = false },
        title = stringResource(R.string.about_license_title),
        icon = {
            MochiLucideIcon("code", size = 26.dp, tint = MochiTheme.colorScheme.primary)
        },
        actions =
            persistentListOf(
                MochiDialogAction(
                    label = stringResource(R.string.about_license_close),
                    role = MochiDialogActionRole.Primary,
                    onClick = { showLicense = false },
                ),
            ),
    ) {
        Text(
            text = licenseText,
            style = VectorMono,
            color = MochiTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.heightIn(max = 320.dp).verticalScroll(rememberScrollState()),
        )
    }

    val forumScope = rememberCoroutineScope()
    var showForumDialog by remember { mutableStateOf(false) }
    var faqExpanded by remember { mutableStateOf(false) }
    var forumToken by remember { mutableStateOf("") }
    var forumBusy by remember { mutableStateOf(false) }
    var forumError by remember { mutableStateOf<String?>(null) }

    MochiDialog(
        visible = showForumDialog,
        onDismissRequest = { if (!forumBusy) showForumDialog = false },
        title = stringResource(R.string.about_forum_dialog_title),
        message = stringResource(R.string.about_forum_dialog_body),
        icon = {
            MochiLucideIcon("message-square", size = 26.dp, tint = MochiTheme.colorScheme.primary)
        },
        actions =
            persistentListOf(
                MochiDialogAction(
                    label = stringResource(R.string.about_forum_cancel),
                    role = MochiDialogActionRole.Cancel,
                    enabled = !forumBusy,
                    onClick = { showForumDialog = false },
                ),
                MochiDialogAction(
                    label = stringResource(R.string.about_forum_confirm),
                    role = MochiDialogActionRole.Primary,
                    enabled = !forumBusy && forumToken.isNotBlank(),
                    onClick = {
                        forumBusy = true
                        forumError = null
                        forumScope.launch {
                            runCatching {
                                    withContext(Dispatchers.IO) {
                                        Forum.requestTicket(
                                            context,
                                            forumToken,
                                            LogUploader.installId(context),
                                        )
                                    }
                                }
                                .onSuccess { url ->
                                    Forum.saveToken(context, forumToken)
                                    forumBusy = false
                                    showForumDialog = false
                                    forumToken = ""
                                    onOpenForumUrl(url)
                                }
                                .onFailure {
                                    forumBusy = false
                                    forumError = Forum.describe(it.message.orEmpty())
                                }
                        }
                    },
                ),
            ),
    ) {
        MochiTextField(
            value = forumToken,
            onValueChange = { forumToken = it },
            placeholder = stringResource(R.string.about_forum_token_label),
            error = forumError,
            modifier = Modifier.fillMaxWidth(),
        )
    }

    MochiLargeTitleScaffold(
        title = stringResource(R.string.about_screen_title),
        subtitle = stringResource(R.string.about_screen_subtitle),
    ) {
        MochiListCard(showDividers = false, modifier = Modifier.fillMaxWidth()) {
            Column(
                modifier = Modifier.fillMaxWidth().padding(vertical = 24.dp, horizontal = 16.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                if (appIcon != null) {
                    Image(
                        bitmap = appIcon,
                        contentDescription = null,
                        modifier = Modifier.size(72.dp).clip(MochiRoundedRectangle(18.dp)),
                    )
                } else {
                    MochiLucideIcon(
                        name = "shield-check",
                        size = 64.dp,
                        tint = MochiTheme.colorScheme.primary,
                    )
                }
                Spacer(Modifier.height(12.dp))
                Text(
                    text = "RootMyS24",
                    style = MochiTheme.textStyles.titleLarge.copy(fontWeight = FontWeight.Bold),
                    color = MochiTheme.colorScheme.onSurface,
                )
                Spacer(Modifier.height(4.dp))
                Text(
                    text = "v${BuildConfig.VERSION_NAME} (${BuildConfig.VERSION_CODE})",
                    style = VectorMono,
                    color = MochiTheme.colorScheme.onSurfaceVariant,
                )
                Spacer(Modifier.height(8.dp))
                Text(
                    text = stringResource(R.string.about_tagline),
                    style = MochiTheme.textStyles.footnote,
                    color = MochiTheme.colorScheme.onSurfaceVariant,
                )
            }
        }

        MochiListSection(header = stringResource(R.string.about_section_device)) {
            MochiListRow(
                title = stringResource(R.string.about_device_model),
                value = Build.MODEL,
                leading = {
                    AboutTileIcon("smartphone", MochiTheme.colorScheme.primary, MochiTheme.colorScheme.onPrimary)
                },
                leadingStyle = MochiListLeadingStyle.Tile,
            )
            MochiListRow(
                title = stringResource(R.string.about_system_version),
                value = "Android ${Build.VERSION.RELEASE}",
                leading = {
                    AboutTileIcon("cpu", MochiTheme.colorScheme.secondary, MochiTheme.colorScheme.onSecondary)
                },
                leadingStyle = MochiListLeadingStyle.Tile,
            )
            MochiListRow(
                title = stringResource(R.string.about_build_fingerprint),
                subtitle = Build.FINGERPRINT,
                leading = {
                    AboutTileIcon("shield", MochiTheme.colorScheme.tertiary, MochiTheme.colorScheme.onTertiary)
                },
                leadingStyle = MochiListLeadingStyle.Tile,
            )
        }

        MochiListSection(header = stringResource(R.string.about_section_source)) {
            MochiListRow(
                title = stringResource(R.string.about_open_source_title),
                subtitle = stringResource(R.string.about_open_source_summary),
                leading = {
                    AboutTileIcon("code", MochiTheme.colorScheme.primary, MochiTheme.colorScheme.onPrimary)
                },
                leadingStyle = MochiListLeadingStyle.Tile,
                chevron = true,
                onClick = { showLicense = true },
            )
            MochiListRow(
                title = stringResource(R.string.about_oss_libraries_title),
                subtitle = stringResource(R.string.about_oss_libraries_summary),
                value = "12",
                leading = {
                    AboutTileIcon("library", MochiTheme.colorScheme.secondary, MochiTheme.colorScheme.onSecondary)
                },
                leadingStyle = MochiListLeadingStyle.Tile,
                chevron = true,
                onClick = onOpenOpenSource,
            )
        }

        MochiListSection(header = stringResource(R.string.about_section_forum)) {
            MochiListRow(
                title = stringResource(R.string.about_forum),
                subtitle =
                    if (forumBusy) stringResource(R.string.about_forum_opening)
                    else stringResource(R.string.about_forum_summary),
                leading = {
                    AboutTileIcon("message-square", MochiTheme.colorScheme.secondary, MochiTheme.colorScheme.onSecondary)
                },
                leadingStyle = MochiListLeadingStyle.Tile,
                loading = forumBusy,
                chevron = !forumBusy,
                onClick = {
                    val saved = Forum.savedToken(context)
                    if (saved.isNotBlank()) {
                        forumBusy = true
                        forumError = null
                        forumScope.launch {
                            runCatching {
                                    withContext(Dispatchers.IO) {
                                        Forum.requestTicket(
                                            context,
                                            saved,
                                            LogUploader.installId(context),
                                        )
                                    }
                                }
                                .onSuccess { url ->
                                    forumBusy = false
                                    onOpenForumUrl(url)
                                }
                                .onFailure {
                                    forumBusy = false
                                    showForumDialog = true
                                    forumError = Forum.describe(it.message.orEmpty())
                                }
                        }
                    } else {
                        showForumDialog = true
                    }
                },
            )
        }

        MochiListSection(header = stringResource(R.string.about_section_guide)) {
            MochiListRow(
                title = stringResource(R.string.about_view_wiki),
                subtitle = stringResource(R.string.about_view_wiki_summary),
                leading = {
                    AboutTileIcon("book-open", MochiTheme.colorScheme.primary, MochiTheme.colorScheme.onPrimary)
                },
                leadingStyle = MochiListLeadingStyle.Tile,
                chevron = true,
                onClick = onOpenWiki,
            )
            MochiListRow(
                title = stringResource(R.string.settings_privacy_policy),
                subtitle = stringResource(R.string.settings_privacy_policy_summary),
                leading = {
                    AboutTileIcon("shield-check", MochiTheme.colorScheme.tertiary, MochiTheme.colorScheme.onTertiary)
                },
                leadingStyle = MochiListLeadingStyle.Tile,
                chevron = true,
                onClick = onOpenPrivacy,
            )
        }

        val faqs = faqList()
        MochiListSection(header = stringResource(R.string.about_section_faq)) {
            if (!faqExpanded) {
                MochiListRow(
                    title = stringResource(R.string.about_faq_expand, faqs.size),
                    leading = {
                        AboutTileIcon("info", MochiTheme.colorScheme.secondary, MochiTheme.colorScheme.onSecondary)
                    },
                    leadingStyle = MochiListLeadingStyle.Tile,
                    trailing = {
                        MochiLucideIcon("chevron-down", size = 18.dp, tint = MochiTheme.colorScheme.onSurfaceVariant)
                    },
                    onClick = { faqExpanded = true },
                )
            } else {
                faqs.forEach { faq -> FaqRow(faq = faq) }
                MochiListRow(
                    title = stringResource(R.string.about_faq_collapse),
                    onClick = { faqExpanded = false },
                )
            }
        }

        MochiListSection(
            header = stringResource(R.string.about_section_support),
            footer = stringResource(R.string.about_disclaimer),
        ) {
            MochiListRow(
                title = stringResource(R.string.about_support_title),
                subtitle = stringResource(R.string.about_support_body),
                leading = {
                    AboutTileIcon("heart", MochiTheme.colorScheme.error, MochiTheme.colorScheme.onError)
                },
                leadingStyle = MochiListLeadingStyle.Tile,
                chevron = true,
                onClick = onOpenDonate,
            )
        }
    }
}

@Composable
private fun FaqRow(faq: Faq) {
    var expanded by remember { mutableStateOf(false) }
    val chevron by
        animateFloatAsState(
            targetValue = if (expanded) 180f else 0f,
            animationSpec = MaterialTheme.motionScheme.fastSpatialSpec(),
            label = "faqChevron",
        )
    Column(
        modifier =
            Modifier.fillMaxWidth()
                .clickable { expanded = !expanded }
                .animateContentSize(MaterialTheme.motionScheme.defaultSpatialSpec<IntSize>())
                .padding(horizontal = 16.dp, vertical = 14.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(
                text = "Q: ${faq.question}",
                style = MochiTheme.textStyles.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                color = MochiTheme.colorScheme.onSurface,
                modifier = Modifier.weight(1f),
            )
            MochiLucideIcon(
                name = "chevron-down",
                size = 18.dp,
                tint = MochiTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.rotate(chevron),
            )
        }
        if (expanded) {
            Spacer(Modifier.height(6.dp))
            Text(
                text = "A: ${faq.answer}",
                style = MochiTheme.textStyles.subhead,
                color = MochiTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

@Composable
private fun AboutTileIcon(name: String, container: Color, tint: Color) {
    Box(
        modifier = Modifier.size(28.dp).background(container, MochiRoundedRectangle(8.dp)),
        contentAlignment = Alignment.Center,
    ) {
        MochiLucideIcon(name = name, size = 16.dp, tint = tint)
    }
}
