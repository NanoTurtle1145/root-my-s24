package cn.nanoturtle.rootmys9280.manager.ui.screens.about

import android.os.Build
import androidx.compose.foundation.Image
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.OpenInNew
import androidx.compose.material.icons.rounded.Android
import androidx.compose.material.icons.rounded.Security
import androidx.compose.material.icons.rounded.Code
import androidx.compose.material.icons.rounded.ExpandLess
import androidx.compose.material.icons.rounded.ExpandMore
import androidx.compose.material.icons.rounded.Fingerprint
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.Forum
import androidx.compose.material.icons.rounded.MenuBook
import androidx.compose.material.icons.rounded.Smartphone
import androidx.compose.material.icons.rounded.VolunteerActivism
import androidx.compose.material3.Icon
import androidx.compose.material3.ListItem
import androidx.compose.material3.ListItemDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import kotlinx.coroutines.withContext
import kotlinx.coroutines.launch
import kotlinx.coroutines.Dispatchers
import cn.nanoturtle.rootmys9280.manager.rootmy.Forum
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.AlertDialog
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.unit.IntSize
import androidx.core.graphics.drawable.toBitmap
import cn.nanoturtle.rootmys9280.manager.BuildConfig
import cn.nanoturtle.rootmys9280.manager.R
import cn.nanoturtle.rootmys9280.manager.ui.theme.VectorMono
import cn.nanoturtle.rootmys9280.manager.ui.theme.VectorSectionTitle

/** 分组卡片里的行用透明容器色，避免 ListItem 在 Card 内再叠一层色块。 */
private val cardRowColors
    @Composable get() = ListItemDefaults.colors(containerColor = Color.Transparent)

/** 一条常见问题。 */
private data class Faq(val question: String, val answer: String)

/** 常见问题列表：文案来自字符串资源，随系统语言切换。 */
@Composable
private fun faqList(): List<Faq> =
    listOf(
        Faq(
            question = stringResource(R.string.about_faq_knox_q),
            answer = stringResource(R.string.about_faq_knox_a),
        ),
        Faq(
            question = stringResource(R.string.about_faq_devices_q),
            answer = stringResource(R.string.about_faq_devices_a),
        ),
        Faq(
            question = stringResource(R.string.about_faq_manager_q),
            answer = stringResource(R.string.about_faq_manager_a),
        ),
        Faq(
            question = stringResource(R.string.about_faq_retry_q),
            answer = stringResource(R.string.about_faq_retry_a),
        ),
        Faq(
            question = stringResource(R.string.about_faq_restart_q),
            answer = stringResource(R.string.about_faq_restart_a),
        ),
        Faq(
            question = stringResource(R.string.about_faq_untested_q),
            answer = stringResource(R.string.about_faq_untested_a),
        ),
        Faq(
            question = stringResource(R.string.about_faq_adb_q),
            answer = stringResource(R.string.about_faq_adb_a),
        ),
        Faq(
            question = stringResource(R.string.about_faq_uninstall_q),
            answer = stringResource(R.string.about_faq_uninstall_a),
        ),
    )

/**
 * 关于页：应用图标与版本、设备信息、源代码与许可、常见问题、免责声明。
 * 纯静态 UI，无需 ViewModel。
 */
@Composable
fun AboutScreen(
    onOpenUrl: (String) -> Unit,
    onOpenDonate: () -> Unit = {},
    onOpenWiki: () -> Unit = {},
    onOpenPrivacy: () -> Unit = {},
    onOpenForumUrl: (String) -> Unit = {},
) {
    val context = LocalContext.current
    var showLicense by remember { mutableStateOf(false) }
    val licenseFallback = stringResource(R.string.about_license_load_failed)
    val licenseText = remember(context) {
        runCatching {
            context.resources.openRawResource(R.raw.gpl_v3_license).bufferedReader().readText()
        }.getOrDefault(licenseFallback)
    }
    // 运行时读取已安装的应用图标，避免依赖具体 mipmap 资源名。
    val appIcon =
        remember(context) {
            runCatching {
                val info = context.packageManager.getApplicationInfo(context.packageName, 0)
                info.loadIcon(context.packageManager).toBitmap().asImageBitmap()
            }.getOrNull()
        }

    if (showLicense) {
        LicenseDialog(
            title = stringResource(R.string.about_license_title),
            text = licenseText,
            onDismiss = { showLicense = false },
        )
    }

    // 讨论区：口令换票据（客户端不留任何秘密，见 Forum 注释）
    val forumContext = LocalContext.current
    val forumScope = rememberCoroutineScope()
    var showForumDialog by remember { mutableStateOf(false) }
    // 关于页收敛（提案 phase 4）：FAQ 默认折叠，避免首屏被 8 条问答占满
    var faqExpanded by remember { mutableStateOf(false) }
    var forumToken by remember { mutableStateOf("") }
    var forumBusy by remember { mutableStateOf(false) }
    var forumError by remember { mutableStateOf<String?>(null) }

    if (showForumDialog) {
        AlertDialog(
            modifier = Modifier.widthIn(max = 320.dp),
            onDismissRequest = { if (!forumBusy) showForumDialog = false },
            title = { Text(stringResource(R.string.about_forum_dialog_title)) },
            text = {
                Column {
                    Text(stringResource(R.string.about_forum_dialog_body))
                    Spacer(Modifier.height(8.dp))
                    OutlinedTextField(
                        value = forumToken,
                        onValueChange = { forumToken = it },
                        singleLine = true,
                        label = { Text(stringResource(R.string.about_forum_token_label)) },
                        modifier = Modifier.fillMaxWidth(),
                    )
                    forumError?.let {
                        Spacer(Modifier.height(6.dp))
                        Text(it, color = MaterialTheme.colorScheme.error)
                    }
                }
            },
            confirmButton = {
                TextButton(
                    enabled = !forumBusy && forumToken.isNotBlank(),
                    onClick = {
                        forumBusy = true
                        forumError = null
                        forumScope.launch {
                            runCatching {
                                withContext(Dispatchers.IO) {
                                    Forum.requestTicket(
                                        forumContext, forumToken,
                                        cn.nanoturtle.rootmys9280.manager.rootmy.LogUploader
                                            .installId(forumContext),
                                    )
                                }
                            }.onSuccess { url ->
                                Forum.saveToken(forumContext, forumToken)
                                forumBusy = false
                                showForumDialog = false
                                forumToken = ""
                                onOpenForumUrl(url)
                            }.onFailure {
                                forumBusy = false
                                forumError = Forum.describe(it.message.orEmpty())
                            }
                        }
                    },
                ) { Text(stringResource(R.string.about_forum_confirm)) }
            },
            dismissButton = {
                TextButton(onClick = { showForumDialog = false }) {
                    Text(stringResource(R.string.about_forum_cancel))
                }
            },
        )
    }

    LazyColumn(
        modifier =
            Modifier
                .fillMaxSize()
                .padding(horizontal = 16.dp),
    ) {
        item {
            cn.nanoturtle.rootmys9280.manager.ui.components.BannerHeader(
                title = stringResource(R.string.about_screen_title),
                subtitle = stringResource(R.string.about_screen_subtitle),
                modifier = Modifier.padding(top = 24.dp),
            )
        }

        item {
            Column(
                modifier =
                    Modifier
                        .fillMaxWidth()
                        .padding(vertical = 20.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                if (appIcon != null) {
                    Image(
                        bitmap = appIcon,
                        contentDescription = null,
                        modifier =
                            Modifier
                                .size(72.dp)
                                .clip(RoundedCornerShape(16.dp)),
                    )
                } else {
                    Icon(
                        Icons.Rounded.Info,
                        contentDescription = null,
                        modifier = Modifier.size(72.dp),
                        tint = MaterialTheme.colorScheme.primary,
                    )
                }
                Spacer(Modifier.height(12.dp))
                Text("RootMyS24", style = VectorSectionTitle)
                Spacer(Modifier.height(4.dp))
                Text(
                    text = "v${BuildConfig.VERSION_NAME} (${BuildConfig.VERSION_CODE})",
                    style = VectorMono,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Spacer(Modifier.height(8.dp))
                Text(
                    text = stringResource(R.string.about_tagline),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.fillMaxWidth(),
                    textAlign = TextAlign.Center,
                )
            }
        }

        item {
            SectionLabel(stringResource(R.string.about_section_device))
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                GroupedRow(index = 0, count = 3) {
                    ListItem(
                        leadingContent = {
                            Icon(Icons.Rounded.Smartphone, contentDescription = null)
                        },
                        supportingContent = { Text(Build.MODEL, style = VectorMono) },
                        colors = cardRowColors,
                    ) { Text(stringResource(R.string.about_device_model)) }
                }
                GroupedRow(index = 1, count = 3) {
                    ListItem(
                        leadingContent = { Icon(Icons.Rounded.Android, contentDescription = null) },
                        supportingContent = {
                            Text("Android ${Build.VERSION.RELEASE}", style = VectorMono)
                        },
                        colors = cardRowColors,
                    ) { Text(stringResource(R.string.about_system_version)) }
                }
                GroupedRow(index = 2, count = 3) {
                    ListItem(
                        leadingContent = { Icon(Icons.Rounded.Fingerprint, contentDescription = null) },
                        supportingContent = { Text(Build.FINGERPRINT, style = VectorMono) },
                        colors = cardRowColors,
                    ) { Text(stringResource(R.string.about_build_fingerprint)) }
                }
            }
        }

        item {
            SectionLabel(stringResource(R.string.about_section_source))
            GroupedRow(index = 0, count = 1) {
                ListItem(
                    modifier = Modifier.fillMaxWidth().clickable { showLicense = true },
                    leadingContent = { Icon(Icons.Rounded.Code, contentDescription = null) },
                    headlineContent = { Text(stringResource(R.string.about_open_source_title)) },
                    supportingContent = { Text(stringResource(R.string.about_open_source_summary)) },
                    trailingContent = { Icon(Icons.AutoMirrored.Rounded.OpenInNew, contentDescription = null) },
                    colors = cardRowColors,
                )
            }
        }

        item {
            SectionLabel(stringResource(R.string.about_section_forum))
            GroupedRow(index = 0, count = 1) {
                ListItem(
                    modifier = Modifier.fillMaxWidth().clickable {
                        // 有存过的口令就直接换票据；没有才弹输入框
                        val saved = Forum.savedToken(forumContext)
                        if (saved.isNotBlank()) {
                            forumBusy = true
                            forumError = null
                            forumScope.launch {
                                runCatching {
                                    withContext(Dispatchers.IO) {
                                        Forum.requestTicket(
                                            forumContext, saved,
                                            cn.nanoturtle.rootmys9280.manager.rootmy.LogUploader
                                                .installId(forumContext),
                                        )
                                    }
                                }.onSuccess { url ->
                                    forumBusy = false
                                    onOpenForumUrl(url)
                                }.onFailure {
                                    forumBusy = false
                                    // 口令失效/被轮换是常态，直接让用户重输
                                    showForumDialog = true
                                    forumError = Forum.describe(it.message.orEmpty())
                                }
                            }
                        } else {
                            showForumDialog = true
                        }
                    },
                    leadingContent = {
                        Icon(
                            Icons.Rounded.Forum,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                        )
                    },
                    headlineContent = { Text(stringResource(R.string.about_forum)) },
                    supportingContent = {
                        Text(
                            if (forumBusy) stringResource(R.string.about_forum_opening)
                            else stringResource(R.string.about_forum_summary)
                        )
                    },
                    trailingContent = {
                        Icon(Icons.AutoMirrored.Rounded.OpenInNew, contentDescription = null)
                    },
                    colors = cardRowColors,
                )
            }
        }

        item {
            SectionLabel(stringResource(R.string.about_section_guide))
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
            GroupedRow(index = 0, count = 2) {
                ListItem(
                    modifier = Modifier.fillMaxWidth().clickable { onOpenWiki() },
                    leadingContent = {
                        Icon(
                            Icons.Rounded.MenuBook,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                        )
                    },
                    headlineContent = { Text(stringResource(R.string.about_view_wiki)) },
                    supportingContent = { Text(stringResource(R.string.about_view_wiki_summary)) },

                    trailingContent = {
                        Icon(Icons.AutoMirrored.Rounded.OpenInNew, contentDescription = null)
                    },
                    colors = cardRowColors,
                )
            }
            GroupedRow(index = 1, count = 2) {
                ListItem(
                    modifier = Modifier.fillMaxWidth().clickable { onOpenPrivacy() },
                    leadingContent = {
                        Icon(
                            Icons.Rounded.Security,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                        )
                    },
                    headlineContent = { Text(stringResource(R.string.settings_privacy_policy)) },
                    supportingContent = { Text(stringResource(R.string.settings_privacy_policy_summary)) },
                    trailingContent = {
                        Icon(Icons.AutoMirrored.Rounded.OpenInNew, contentDescription = null)
                    },
                    colors = cardRowColors,
                )
            }
            }
        }

        item {
            SectionLabel(stringResource(R.string.about_section_faq))
            val faqs = faqList()
            if (!faqExpanded) {
                GroupedRow(index = 0, count = 1) {
                    ListItem(
                        modifier = Modifier.fillMaxWidth().clickable { faqExpanded = true },
                        leadingContent = { Icon(Icons.Rounded.Info, contentDescription = null) },
                        headlineContent = { Text(stringResource(R.string.about_faq_expand, faqs.size)) },
                        trailingContent = { Icon(Icons.Rounded.ExpandMore, contentDescription = null) },
                        colors = cardRowColors,
                    )
                }
            } else {
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    faqs.forEachIndexed { index, faq ->
                        GroupedRow(index = index, count = faqs.size) {
                            FaqRow(faq = faq)
                        }
                    }
                }
                androidx.compose.material3.TextButton(onClick = { faqExpanded = false }) {
                    Text(stringResource(R.string.about_faq_collapse))
                }
            }
        }

        item {
            SectionLabel(stringResource(R.string.about_section_support))
            GroupedRow(index = 0, count = 1) {
                ListItem(
                    modifier =
                        Modifier
                            .fillMaxWidth()
                            .clickable { onOpenDonate() },
                    leadingContent = {
                        Icon(
                            Icons.Rounded.VolunteerActivism,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                        )
                    },
                    headlineContent = { Text(stringResource(R.string.about_support_title)) },
                    supportingContent = { Text(stringResource(R.string.about_support_body)) },
                    trailingContent = {
                        Icon(Icons.AutoMirrored.Rounded.OpenInNew, contentDescription = null)
                    },
                    colors = cardRowColors,
                )
            }
        }

        item {
            Text(
                text = stringResource(R.string.about_disclaimer),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(top = 16.dp, bottom = 24.dp),
            )
        }
    }
}

/** 单条 FAQ：默认折叠，点标题展开答案。 */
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
            Modifier
                .fillMaxWidth()
                .clickable { expanded = !expanded }
                .animateContentSize(
                    MaterialTheme.motionScheme.defaultSpatialSpec<IntSize>()
                )
                .padding(16.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(
                text = "Q: ${faq.question}",
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.SemiBold,
                modifier = Modifier.weight(1f),
            )
            Icon(
                imageVector = Icons.Rounded.ExpandMore,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.rotate(chevron),
            )
        }
        if (expanded) {
            Spacer(Modifier.height(4.dp))
            Text(
                text = "A: ${faq.answer}",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

/** 一行可点击的开源许可条目：点击弹内嵌许可证全文；也可点击链接图标打开源码页。 */
@Composable
private fun LicenseRow(
    title: String,
    url: String,
    onOpenUrl: (String) -> Unit,
    onOpenLicense: () -> Unit,
) {
    ListItem(
        modifier = Modifier.clickable(onClick = onOpenLicense),
        leadingContent = { Icon(Icons.Rounded.Code, contentDescription = null) },
        trailingContent = {
            Icon(
                Icons.AutoMirrored.Rounded.OpenInNew,
                contentDescription = null,
                modifier = Modifier.clickable { onOpenUrl(url) },
            )
        },
        colors = cardRowColors,
    ) { Text(title) }
}

/** 内嵌许可证全文对话框（滚动查看，离线可用）。 */
@Composable
private fun LicenseDialog(
    title: String,
    text: String,
    onDismiss: () -> Unit,
) {
    AlertDialog(
        modifier = Modifier.widthIn(max = 320.dp),
        onDismissRequest = onDismiss,
        title = { Text(title) },
        text = {
            Text(
                text = text,
                style = VectorMono,
                modifier = Modifier.verticalScroll(rememberScrollState()),
            )
        },
        confirmButton = {
            TextButton(onClick = onDismiss) {
                Text(stringResource(R.string.about_license_close))
            }
        },
    )
}

/** 分组标题：与 Vector 各页的 section 标题一致的样式。 */
@Composable
private fun SectionLabel(title: String) {
    Text(
        text = title,
        style = MaterialTheme.typography.titleSmall,
        color = MaterialTheme.colorScheme.primary,
        modifier = Modifier.padding(top = 16.dp, bottom = 4.dp),
    )
}

/**
 * 大小圆角分组的行容器：组内首行上大圆角、末行下大圆角、中间行上下收小。
 * 每行独立 Surface（surfaceContainer 底色），行间由调用方 spacing 分隔。
 */
@Composable
private fun GroupedRow(
    index: Int,
    count: Int,
    content: @Composable () -> Unit,
) {
    val shape =
        RoundedCornerShape(
            topStart = if (index == 0) 20.dp else 4.dp,
            topEnd = if (index == 0) 20.dp else 4.dp,
            bottomStart = if (index == count - 1) 20.dp else 4.dp,
            bottomEnd = if (index == count - 1) 20.dp else 4.dp,
        )
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = shape,
        color = MaterialTheme.colorScheme.surfaceContainer,
    ) {
        content()
    }
}
