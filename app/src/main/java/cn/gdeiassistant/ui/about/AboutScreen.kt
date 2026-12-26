package cn.gdeiassistant.ui.about

import android.content.Context
import android.content.Intent
import android.widget.Toast
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.core.net.toUri
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.NavHostController
import cn.gdeiassistant.R
import cn.gdeiassistant.ui.components.HairlineListRow
import cn.gdeiassistant.ui.components.LazyScreen
import cn.gdeiassistant.ui.components.LingnanInfoRow
import cn.gdeiassistant.ui.components.LingnanSectionTitle
import cn.gdeiassistant.ui.components.SurfaceCard
import cn.gdeiassistant.ui.components.scenery.LingnanPageHeader
import cn.gdeiassistant.ui.theme.LingnanTypography

@Composable
fun AboutScreen(navController: NavHostController) {
    val context = LocalContext.current
    val viewModel: AboutViewModel = hiltViewModel()
    val state by viewModel.state.collectAsStateWithLifecycle()
    val officialSiteUrl = stringResource(R.string.about_official_site_url)
    val supportEmail = stringResource(R.string.about_support_email)

    AboutContent(
        state = state,
        onBack = navController::popBackStack,
        onOpenSite = {
            launchExternal(context, officialSiteUrl)
        },
        onOpenFeedback = {
            launchExternal(context, "mailto:$supportEmail")
        }
    )
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun AboutContent(
    state: AboutUiState,
    onBack: () -> Unit,
    onOpenSite: () -> Unit,
    onOpenFeedback: () -> Unit
) {
    val versionName = state.currentVersionName.ifBlank { "—" }
    val sourceText = if (state.isMockModeEnabled) {
        stringResource(R.string.about_data_source_mock)
    } else {
        stringResource(R.string.about_data_source_live)
    }

    LazyScreen(
        title = "",
        onBack = onBack,
        contentPadding = PaddingValues(start = 20.dp, end = 20.dp, bottom = 32.dp),
        verticalArrangement = Arrangement.spacedBy(18.dp)
    ) {
        item {
            LingnanPageHeader(
                title = stringResource(R.string.about_title)
            )
        }
        item {
            AboutOverviewCard(
                versionName = versionName,
                versionCode = state.currentVersionCode,
                sourceText = sourceText
            )
        }
        item {
            SupportSection(
                onOpenSite = onOpenSite,
                onOpenFeedback = onOpenFeedback
            )
        }
    }
}

@Composable
private fun AboutOverviewCard(
    versionName: String,
    versionCode: Long,
    sourceText: String
) {
    SurfaceCard(modifier = Modifier.fillMaxWidth()) {
        Text(
            text = stringResource(R.string.app_name),
            style = LingnanTypography.cardTitle,
            color = MaterialTheme.colorScheme.onSurface
        )
        Spacer(modifier = Modifier.height(6.dp))
        Text(
            text = stringResource(R.string.about_subtitle),
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Spacer(modifier = Modifier.height(12.dp))
        LingnanInfoRow(
            label = stringResource(R.string.about_metric_version),
            value = versionName
        )
        LingnanInfoRow(
            label = stringResource(R.string.about_metric_source),
            value = sourceText
        )
        LingnanInfoRow(
            label = stringResource(R.string.about_metric_build),
            value = versionCode.toString(),
            showBottomDivider = false
        )
    }
}

@Composable
private fun SupportSection(
    onOpenSite: () -> Unit,
    onOpenFeedback: () -> Unit
) {
    Column(
        modifier = Modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        LingnanSectionTitle(title = stringResource(R.string.about_backend_title))
        HairlineListRow(
            title = stringResource(R.string.about_open_official_site).trimEnd('：'),
            subtitle = stringResource(R.string.about_official_site_url),
            onClick = onOpenSite
        )
        HairlineListRow(
            title = stringResource(R.string.about_feedback).trimEnd('：'),
            subtitle = stringResource(R.string.about_support_email),
            onClick = onOpenFeedback
        )
    }
}

private fun launchExternal(context: Context, target: String) {
    runCatching {
        val uri = target.toUri()
        val action = if (target.startsWith("mailto:")) Intent.ACTION_SENDTO else Intent.ACTION_VIEW
        context.startActivity(Intent(action, uri))
    }.onFailure {
        Toast.makeText(context, context.getString(R.string.about_open_failed), Toast.LENGTH_LONG).show()
    }
}
