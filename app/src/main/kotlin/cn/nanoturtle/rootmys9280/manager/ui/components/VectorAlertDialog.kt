package cn.nanoturtle.rootmys9280.manager.ui.components

import androidx.compose.foundation.layout.widthIn
import androidx.compose.material3.AlertDialog
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import cn.nanoturtle.rootmys9280.manager.ui.theme.LocalizedOverlay

/**
 * material3 1.5.x 的 AlertDialog 底层是全屏 edge-to-edge 背板，内容 maxWidth 默认放宽到 560.dp
 * ——在高 density 设备上会几乎撑满屏宽。统一收紧到常规对话框宽度。
 */
private val DialogWidth = Modifier.widthIn(max = 320.dp)

/**
 * Material's dialog, in the language the user chose.
 *
 * A dialog is its own window, and Compose gives every window a fresh set of Android composition
 * locals taken from that window's context — which undoes the app's in-composition language
 * override on the way in. A plain `AlertDialog` therefore speaks the *phone's* language while the
 * screen behind it speaks the reader's.
 *
 * The override cannot be re-applied around the call, because the crossing happens inside it. It has
 * to happen in each slot, which is exactly what this wrapper exists to not forget: every dialog in
 * the app goes through here, so the fix cannot be omitted by writing a new one.
 */
@Composable
fun VectorAlertDialog(
    onDismissRequest: () -> Unit,
    confirmButton: @Composable () -> Unit,
    modifier: Modifier = Modifier,
    dismissButton: (@Composable () -> Unit)? = null,
    icon: (@Composable () -> Unit)? = null,
    title: (@Composable () -> Unit)? = null,
    text: (@Composable () -> Unit)? = null,
) {
    AlertDialog(
        onDismissRequest = onDismissRequest,
        confirmButton = { LocalizedOverlay(confirmButton) },
        modifier = modifier.then(DialogWidth),
        dismissButton = dismissButton?.let { { LocalizedOverlay(it) } },
        icon = icon?.let { { LocalizedOverlay(it) } },
        title = title?.let { { LocalizedOverlay(it) } },
        text = text?.let { { LocalizedOverlay(it) } },
    )
}
