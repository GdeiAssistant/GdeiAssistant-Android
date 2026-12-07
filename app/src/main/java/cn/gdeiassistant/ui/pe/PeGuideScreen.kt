package cn.gdeiassistant.ui.pe

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.widget.Toast
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.navigation.NavHostController
import cn.gdeiassistant.R
import cn.gdeiassistant.ui.components.GhostButton
import cn.gdeiassistant.ui.components.LazyScreen
import cn.gdeiassistant.ui.components.LingnanPageHeader
import cn.gdeiassistant.ui.components.SurfaceCard
import cn.gdeiassistant.ui.components.TintButton

@Composable
fun PeGuideScreen(navController: NavHostController) {
    val context = LocalContext.current
    val clipLabel = stringResource(R.string.pe_page_title)
    val copiedMessage = stringResource(R.string.pe_copy_success)
    val shareChooserTitle = stringResource(R.string.pe_share_chooser_title)
    val shareSubject = stringResource(R.string.pe_page_title)
    var copied by rememberSaveable { mutableStateOf(false) }

    PeGuideContent(
        copied = copied,
        onBack = navController::popBackStack,
        onCopyLink = {
            val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager
            clipboard?.setPrimaryClip(ClipData.newPlainText(clipLabel, PeGuideConfig.EXTERNAL_URL))
            copied = true
            Toast.makeText(context, copiedMessage, Toast.LENGTH_SHORT).show()
        },
        onShareLink = {
            val shareIntent = Intent(Intent.ACTION_SEND).apply {
                type = "text/plain"
                putExtra(Intent.EXTRA_TEXT, PeGuideConfig.EXTERNAL_URL)
                putExtra(Intent.EXTRA_SUBJECT, shareSubject)
            }
            runCatching {
                context.startActivity(Intent.createChooser(shareIntent, shareChooserTitle))
            }
        }
    )
}

@Composable
internal fun PeGuideContent(
    copied: Boolean,
    onBack: () -> Unit,
    onCopyLink: () -> Unit,
    onShareLink: () -> Unit
) {
    LazyScreen(
        title = "",
        onBack = onBack,
        contentPadding = PaddingValues(start = 20.dp, end = 20.dp, top = 4.dp, bottom = 32.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        item {
            LingnanPageHeader(
                subtitle = stringResource(R.string.pe_subtitle),
                title = stringResource(R.string.pe_page_title)
            )
        }
        item {
            SurfaceCard(
                modifier = Modifier.testTag("pe.guideCard"),
                contentPadding = PaddingValues(horizontal = 18.dp, vertical = 18.dp)
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text(
                        text = stringResource(R.string.pe_guide_lead),
                        style = MaterialTheme.typography.titleMedium.copy(
                            fontSize = 16.sp,
                            lineHeight = 24.sp,
                            fontWeight = FontWeight.SemiBold
                        ),
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Text(
                        text = stringResource(R.string.pe_guide_body),
                        style = MaterialTheme.typography.bodyMedium.copy(
                            fontSize = 14.sp,
                            lineHeight = 21.sp
                        ),
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Spacer(modifier = Modifier.height(6.dp))
                    TintButton(
                        text = stringResource(R.string.pe_copy_link_action),
                        onClick = onCopyLink,
                        icon = Icons.Rounded.ContentCopy,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("pe.copyLink")
                    )
                    GhostButton(
                        text = stringResource(R.string.pe_share_action),
                        onClick = onShareLink,
                        icon = Icons.Rounded.Share,
                        borderColor = MaterialTheme.colorScheme.primary,
                        contentColor = MaterialTheme.colorScheme.primary,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("pe.shareLink")
                    )
                    if (copied) {
                        Text(
                            text = stringResource(R.string.pe_copy_success),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.testTag("pe.copiedNotice")
                        )
                    }
                }
            }
        }
        item {
            Text(
                text = stringResource(R.string.pe_third_party_notice),
                style = MaterialTheme.typography.bodySmall.copy(fontSize = 12.5.sp, lineHeight = 19.sp),
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}
