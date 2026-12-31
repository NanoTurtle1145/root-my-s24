package cn.nanoturtle.rootmys9280.manager.ui.screens.about

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import cn.nanoturtle.rootmys9280.manager.R
import cn.nanoturtle.rootmys9280.manager.ui.theme.VectorMono
import kotlinx.collections.immutable.persistentListOf
import ui.feice.mochi.basic.MochiDialog
import ui.feice.mochi.basic.MochiDialogAction
import ui.feice.mochi.basic.MochiDialogActionRole
import ui.feice.mochi.basic.Text
import ui.feice.mochi.icons.MochiLucideIcon
import ui.feice.mochi.list.MochiListRow
import ui.feice.mochi.list.MochiListSection
import ui.feice.mochi.navigation.MochiBackButton
import ui.feice.mochi.navigation.MochiCompactTitleScaffold
import ui.feice.mochi.theme.MochiTheme

private enum class LicenseKind(val spdx: String) {
    APACHE_2("Apache-2.0"),
    GPL_3("GPL-3.0"),
    MIT("MIT"),
    ISC("ISC"),
}

private data class OpenSourceLibrary(
    val name: String,
    val author: String,
    val descRes: Int,
    val license: LicenseKind,
    val url: String,
)

private val UiLibraries =
    listOf(
        OpenSourceLibrary(
            name = "MochiUI (mochi-compose)",
            author = "feice11",
            descRes = R.string.about_oss_desc_mochi,
            license = LicenseKind.APACHE_2,
            url = "https://github.com/feice11/mochi-compose",
        ),
        OpenSourceLibrary(
            name = "Lucide Icons",
            author = "Lucide Contributors",
            descRes = R.string.about_oss_desc_lucide,
            license = LicenseKind.ISC,
            url = "https://lucide.dev",
        ),
        OpenSourceLibrary(
            name = "LSPosed / Vector UI",
            author = "LSPosed / JingMatrix",
            descRes = R.string.about_oss_desc_lsposed,
            license = LicenseKind.GPL_3,
            url = "https://github.com/JingMatrix/LSPosed",
        ),
    )

private val SystemLibraries =
    listOf(
        OpenSourceLibrary(
            name = "KernelSU",
            author = "tiann / KernelSU Contributors",
            descRes = R.string.about_oss_desc_ksu,
            license = LicenseKind.GPL_3,
            url = "https://github.com/tiann/KernelSU",
        ),
        OpenSourceLibrary(
            name = "Shizuku",
            author = "RikkaApps",
            descRes = R.string.about_oss_desc_shizuku,
            license = LicenseKind.APACHE_2,
            url = "https://github.com/RikkaApps/Shizuku",
        ),
        OpenSourceLibrary(
            name = "AndroidHiddenApiBypass",
            author = "LSPosed",
            descRes = R.string.about_oss_desc_hiddenapi,
            license = LicenseKind.APACHE_2,
            url = "https://github.com/LSPosed/AndroidHiddenApiBypass",
        ),
    )

private val CoreLibraries =
    listOf(
        OpenSourceLibrary(
            name = "AndroidX & Jetpack Compose",
            author = "Google",
            descRes = R.string.about_oss_desc_androidx,
            license = LicenseKind.APACHE_2,
            url = "https://developer.android.com/jetpack/compose",
        ),
        OpenSourceLibrary(
            name = "Kotlin & kotlinx",
            author = "JetBrains",
            descRes = R.string.about_oss_desc_kotlin,
            license = LicenseKind.APACHE_2,
            url = "https://github.com/JetBrains/kotlin",
        ),
        OpenSourceLibrary(
            name = "OkHttp & OkHttp DoH",
            author = "Square",
            descRes = R.string.about_oss_desc_okhttp,
            license = LicenseKind.APACHE_2,
            url = "https://square.github.io/okhttp/",
        ),
        OpenSourceLibrary(
            name = "Coil 3",
            author = "Coil Contributors",
            descRes = R.string.about_oss_desc_coil,
            license = LicenseKind.APACHE_2,
            url = "https://coil-kt.github.io/coil/",
        ),
        OpenSourceLibrary(
            name = "Gson",
            author = "Google",
            descRes = R.string.about_oss_desc_gson,
            license = LicenseKind.APACHE_2,
            url = "https://github.com/google/gson",
        ),
        OpenSourceLibrary(
            name = "Bouncy Castle",
            author = "Legion of the Bouncy Castle",
            descRes = R.string.about_oss_desc_bc,
            license = LicenseKind.MIT,
            url = "https://www.bouncycastle.org/",
        ),
    )

private const val MIT_LICENSE_TEXT = """MIT License

Copyright (c) The Legion of the Bouncy Castle Inc. (https://www.bouncycastle.org)

Permission is hereby granted, free of charge, to any person obtaining a copy of this software and associated documentation files (the "Software"), to deal in the Software without restriction, including without limitation the rights to use, copy, modify, merge, publish, distribute, sublicense, and/or sell copies of the Software, and to permit persons to whom the Software is furnished to do so, subject to the following conditions:

The above copyright notice and this permission notice shall be included in all copies or substantial portions of the Software.

THE SOFTWARE IS PROVIDED "AS IS", WITHOUT WARRANTY OF ANY KIND, EXPRESS OR IMPLIED, INCLUDING BUT NOT LIMITED TO THE WARRANTIES OF MERCHANTABILITY, FITNESS FOR A PARTICULAR PURPOSE AND NONINFRINGEMENT. IN NO EVENT SHALL THE AUTHORS OR COPYRIGHT HOLDERS BE LIABLE FOR ANY CLAIM, DAMAGES OR OTHER LIABILITY, WHETHER IN AN ACTION OF CONTRACT, TORT OR OTHERWISE, ARISING FROM, OUT OF OR IN CONNECTION WITH THE SOFTWARE OR THE USE OR OTHER DEALINGS IN THE SOFTWARE."""

private const val ISC_LICENSE_TEXT = """ISC License

Copyright (c) for portions of Lucide are held by Cole Bemis 2013-2022 as part of Feather (MIT). All other copyright (c) for Lucide are held by Lucide Contributors.

Permission to use, copy, modify, and/or distribute this software for any purpose with or without fee is hereby granted, provided that the above copyright notice and this permission notice appear in all copies.

THE SOFTWARE IS PROVIDED "AS IS" AND THE AUTHOR DISCLAIMS ALL WARRANTIES WITH REGARD TO THIS SOFTWARE INCLUDING ALL IMPLIED WARRANTIES OF MERCHANTABILITY AND FITNESS. IN NO EVENT SHALL THE AUTHOR BE LIABLE FOR ANY SPECIAL, DIRECT, INDIRECT, OR CONSEQUENTIAL DAMAGES OR ANY DAMAGES WHATSOEVER RESULTING FROM LOSS OF USE, DATA OR PROFITS, WHETHER IN AN ACTION OF CONTRACT, NEGLIGENCE OR OTHER TORTIOUS ACTION, ARISING OUT OF OR IN CONNECTION WITH THE USE OR PERFORMANCE OF THIS SOFTWARE."""

/**
 * 使用到的开源项目与许可证列表页（MochiUI 版）。
 */
@Composable
fun OpenSourceScreen(
    onNavigateBack: () -> Unit,
    onOpenUrl: (String) -> Unit,
) {
    val context = LocalContext.current
    val loadFailed = stringResource(R.string.about_license_load_failed)
    var selected by remember { mutableStateOf<OpenSourceLibrary?>(null) }

    val apacheText =
        remember(context) {
            runCatching {
                    context.assets
                        .open("licenses/SHIZUKU-APACHE-2.0.txt")
                        .bufferedReader()
                        .readText()
                }
                .getOrDefault(loadFailed)
        }
    val gplText =
        remember(context) {
            runCatching {
                    context.resources
                        .openRawResource(R.raw.gpl_v3_license)
                        .bufferedReader()
                        .readText()
                }
                .getOrDefault(loadFailed)
        }

    val current = selected
    MochiDialog(
        visible = current != null,
        onDismissRequest = { selected = null },
        title = current?.name.orEmpty(),
        icon = {
            MochiLucideIcon("scale", size = 26.dp, tint = MochiTheme.colorScheme.primary)
        },
        actions =
            persistentListOf(
                MochiDialogAction(
                    label = stringResource(R.string.about_oss_open_homepage),
                    role = MochiDialogActionRole.Default,
                    onClick = {
                        val url = current?.url
                        selected = null
                        if (url != null) onOpenUrl(url)
                    },
                ),
                MochiDialogAction(
                    label = stringResource(R.string.about_license_close),
                    role = MochiDialogActionRole.Primary,
                    onClick = { selected = null },
                ),
            ),
    ) {
        if (current != null) {
            val text =
                when (current.license) {
                    LicenseKind.APACHE_2 -> apacheText
                    LicenseKind.GPL_3 -> gplText
                    LicenseKind.MIT -> MIT_LICENSE_TEXT
                    LicenseKind.ISC -> ISC_LICENSE_TEXT
                }
            Column {
                Text(
                    text = "${current.author} · ${current.license.spdx}",
                    style = MochiTheme.textStyles.footnote.copy(fontWeight = FontWeight.SemiBold),
                    color = MochiTheme.colorScheme.primary,
                )
                Spacer(Modifier.height(8.dp))
                Text(
                    text = text,
                    style = VectorMono,
                    color = MochiTheme.colorScheme.onSurfaceVariant,
                    modifier =
                        Modifier.heightIn(max = 320.dp).verticalScroll(rememberScrollState()),
                )
            }
        }
    }

    MochiCompactTitleScaffold(
        title = stringResource(R.string.about_oss_libraries_title),
        navigationIcon = { MochiBackButton(onClick = onNavigateBack) },
    ) {
        LibrarySection(
            header = stringResource(R.string.about_oss_group_ui),
            libraries = UiLibraries,
            onSelect = { selected = it },
        )
        LibrarySection(
            header = stringResource(R.string.about_oss_group_system),
            libraries = SystemLibraries,
            onSelect = { selected = it },
        )
        LibrarySection(
            header = stringResource(R.string.about_oss_group_core),
            footer = stringResource(R.string.about_oss_footer),
            libraries = CoreLibraries,
            onSelect = { selected = it },
        )
    }
}

@Composable
private fun LibrarySection(
    header: String,
    libraries: List<OpenSourceLibrary>,
    onSelect: (OpenSourceLibrary) -> Unit,
    footer: String? = null,
) {
    MochiListSection(header = header, footer = footer) {
        libraries.forEach { lib ->
            MochiListRow(
                title = lib.name,
                subtitle = "${lib.author} · ${stringResource(lib.descRes)}",
                value = lib.license.spdx,
                chevron = true,
                onClick = { onSelect(lib) },
            )
        }
    }
}
