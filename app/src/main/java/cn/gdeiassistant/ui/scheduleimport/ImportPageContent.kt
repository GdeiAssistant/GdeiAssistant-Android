package cn.gdeiassistant.ui.scheduleimport

import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import android.content.pm.ActivityInfo
import android.view.ViewGroup
import android.webkit.WebView
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.isImeVisible
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.TravelExplore
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import cn.gdeiassistant.R
import cn.gdeiassistant.ui.components.StatusBanner
import cn.gdeiassistant.ui.components.TintButton

/**
 * Hosts a fresh, dedicated WebView for one attempt. [onAttach] runs once the view exists and starts the
 * attempt; [onDetach] runs before the view is destroyed and reports whether a configuration change
 * (for example a rotation the window did not let us lock) caused it.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun ImportPageContent(
    schoolName: String,
    adapterName: String,
    isUnencrypted: Boolean,
    isRunning: Boolean,
    pageRefused: Boolean,
    snackbar: SnackbarHostState,
    onAttach: (WebView) -> Unit,
    onDetach: (byConfigurationChange: Boolean) -> Unit,
    onRun: () -> Unit,
    onClose: () -> Unit,
    onShowTrust: () -> Unit,
) {
    val context = LocalContext.current
    val webView = remember { WebView(context) }
    val activity = remember(context) { context.findActivity() }
    val attach by rememberUpdatedState(onAttach)
    val detach by rememberUpdatedState(onDetach)
    // Keep the current orientation while the school page is open: recreating the activity would
    // destroy the WebView and with it the attempt. Some windows ignore the request.
    DisposableEffect(activity) {
        val previous = activity?.requestedOrientation
        activity?.requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_LOCKED
        onDispose {
            if (activity != null && previous != null) activity.requestedOrientation = previous
        }
    }
    DisposableEffect(webView) {
        attach(webView)
        onDispose {
            detach(activity?.isChangingConfigurations == true)
            (webView.parent as? ViewGroup)?.removeView(webView)
            webView.stopLoading()
            webView.destroy()
        }
    }

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        contentWindowInsets = WindowInsets(0),
        topBar = {
            ImportPageTopBar(schoolName, adapterName, onClose, onShowTrust)
        }
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .navigationBarsPadding()
                .imePadding()
        ) {
            if (isUnencrypted) {
                HttpWarningBanner(modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp))
            }
            if (pageRefused) {
                StatusBanner(
                    title = stringResource(R.string.schedule_import_refused_title),
                    body = stringResource(R.string.schedule_import_refused_body),
                    icon = Icons.Rounded.TravelExplore,
                    modifier = Modifier
                        .padding(horizontal = 12.dp, vertical = 6.dp)
                        .semantics { liveRegion = LiveRegionMode.Polite },
                    surface = MaterialTheme.colorScheme.primaryContainer,
                    tint = MaterialTheme.colorScheme.primary
                )
            }
            if (isRunning) {
                LinearProgressIndicator(modifier = Modifier.fillMaxWidth())
            }
            Box(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
            ) {
                AndroidView(factory = { webView }, modifier = Modifier.fillMaxSize())
                SnackbarHost(hostState = snackbar, modifier = Modifier.align(Alignment.BottomCenter))
            }
            // Leave the full height to the school's login form while the keyboard is up.
            if (!WindowInsets.isImeVisible) {
                ImportActionBar(isRunning = isRunning, onRun = onRun)
            }
        }
    }
}

private tailrec fun Context.findActivity(): Activity? = when (this) {
    is Activity -> this
    is ContextWrapper -> baseContext.findActivity()
    else -> null
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun ImportPageTopBar(
    schoolName: String,
    adapterName: String,
    onClose: () -> Unit,
    onShowTrust: () -> Unit,
) {
    TopAppBar(
        title = {
            Column {
                Text(
                    text = schoolName,
                    style = MaterialTheme.typography.titleMedium,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                if (adapterName.isNotBlank()) {
                    Text(
                        text = adapterName,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
        },
        navigationIcon = {
            IconButton(onClick = onClose) {
                Icon(Icons.Rounded.Close, contentDescription = stringResource(R.string.schedule_import_page_close))
            }
        },
        actions = {
            IconButton(onClick = onShowTrust) {
                Icon(Icons.Rounded.Info, contentDescription = stringResource(R.string.schedule_import_trust_title))
            }
        },
        colors = TopAppBarDefaults.topAppBarColors(
            containerColor = MaterialTheme.colorScheme.background,
            titleContentColor = MaterialTheme.colorScheme.onSurface
        )
    )
}

@Composable
private fun ImportActionBar(isRunning: Boolean, onRun: () -> Unit) {
    Surface(color = MaterialTheme.colorScheme.surface) {
        Column {
            HorizontalDivider(thickness = 1.dp, color = MaterialTheme.colorScheme.outlineVariant)
            Column(
                modifier = Modifier.padding(horizontal = 16.dp, vertical = 10.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Text(
                    text = stringResource(R.string.schedule_import_page_hint),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                TintButton(
                    text = stringResource(if (isRunning) R.string.schedule_import_running else R.string.schedule_import_run),
                    onClick = onRun,
                    enabled = !isRunning,
                    modifier = Modifier.fillMaxWidth()
                )
            }
        }
    }
}
