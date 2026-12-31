package cn.nanoturtle.rootmys9280.manager.ui.screens.donate

import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import cn.nanoturtle.rootmys9280.manager.R
import ui.feice.mochi.basic.Text
import ui.feice.mochi.list.MochiListCard
import ui.feice.mochi.navigation.MochiBackButton
import ui.feice.mochi.navigation.MochiCompactTitleScaffold
import ui.feice.mochi.shape.MochiRoundedRectangle
import ui.feice.mochi.theme.MochiTheme

/**
 * 捐赠页（MochiUI 版）：展示微信 + 支付宝收款二维码。
 */
@Composable
fun DonateScreen(onNavigateBack: () -> Unit) {
    val qrId = R.drawable.donate_qr

    MochiCompactTitleScaffold(
        title = stringResource(R.string.donate_screen_title),
        navigationIcon = { MochiBackButton(onClick = onNavigateBack) },
    ) {
        MochiListCard(showDividers = false, modifier = Modifier.fillMaxWidth()) {
            Column(
                modifier = Modifier.fillMaxWidth().padding(20.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                Text(
                    text = stringResource(R.string.donate_body_long),
                    style = MochiTheme.textStyles.subhead,
                    color = MochiTheme.colorScheme.onSurfaceVariant,
                )
                Spacer(Modifier.height(20.dp))
                if (qrId != 0) {
                    Image(
                        painter = painterResource(qrId),
                        contentDescription = stringResource(R.string.about_support_qr_hint),
                        modifier =
                            Modifier.fillMaxWidth(0.85f)
                                .aspectRatio(600f / 1737f)
                                .clip(MochiRoundedRectangle(18.dp)),
                        contentScale = ContentScale.Fit,
                    )
                    Spacer(Modifier.height(16.dp))
                    Text(
                        text = stringResource(R.string.about_support_qr_hint),
                        style = MochiTheme.textStyles.footnote,
                        color = MochiTheme.colorScheme.onSurfaceVariant,
                    )
                }
                Spacer(Modifier.height(8.dp))
                Text(
                    text = stringResource(R.string.donate_thanks),
                    style =
                        MochiTheme.textStyles.titleMedium.copy(fontWeight = FontWeight.SemiBold),
                    color = MochiTheme.colorScheme.primary,
                )
            }
        }
    }
}
