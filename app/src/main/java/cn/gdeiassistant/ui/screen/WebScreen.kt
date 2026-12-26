package cn.gdeiassistant.ui.screen

import android.annotation.SuppressLint
import android.content.Context
import android.content.Intent
import android.webkit.CookieManager
import android.webkit.RenderProcessGoneDetail
import android.webkit.WebChromeClient
import android.webkit.WebResourceRequest
import android.webkit.WebView
import android.webkit.WebViewClient
import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.OpenInNew
import androidx.compose.material.icons.outlined.Refresh
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.net.toUri
import androidx.navigation.NavHostController
import cn.gdeiassistant.R
import cn.gdeiassistant.ui.components.AppTopBar
import cn.gdeiassistant.ui.components.EmptyState
import cn.gdeiassistant.ui.components.TintButton

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun WebScreen(
    title: String,
    url: String,
    navController: NavHostController,
    allowJavaScript: Boolean = false
) {
    val context = LocalContext.current
    val defaultTitle = stringResource(R.string.web_title_default)
    val unknownHostLabel = stringResource(R.string.web_host_unknown)
    val browserFailedText = stringResource(R.string.web_browser_failed)
    val loadFailedText by rememberUpdatedState(stringResource(R.string.web_load_failed))
    val rendererCrashedText by rememberUpdatedState(stringResource(R.string.web_renderer_crashed))
    var pageTitle by remember(title) { mutableStateOf(title.ifBlank { defaultTitle }) }
    var currentUrl by remember(url) { mutableStateOf(url) }
    var isLoading by remember { mutableStateOf(false) }
    var progress by remember { mutableIntStateOf(0) }
    var errorMessage by remember { mutableStateOf<String?>(null) }
    var canGoBack by remember { mutableStateOf(false) }
    var webView by remember { mutableStateOf<WebView?>(null) }
    var reloadTick by remember { mutableIntStateOf(0) }

    val isValidUrl = currentUrl.startsWith("http://") || currentUrl.startsWith("https://")
    val isTrustedUrl = isTrustedWebUrl(currentUrl)
    val canReloadInApp = isValidUrl && isTrustedUrl
    val hostLabel = hostLabelFromUrl(currentUrl).ifBlank { unknownHostLabel }
    val inAppJavaScript = allowJavaScript && isTrustedUrl

    val openInBrowser = {
        if (isValidUrl) {
            openExternalUrl(
                context = context,
                url = currentUrl,
                onFailure = {
                    Toast.makeText(
                        context,
                        browserFailedText,
                        Toast.LENGTH_LONG
                    ).show()
                }
            )
        }
    }

    val reloadInApp = {
        if (canReloadInApp) {
            val recreateWebView = errorMessage != null || webView == null
            errorMessage = null
            if (recreateWebView) {
                progress = 0
                isLoading = true
                reloadTick++
            } else {
                webView?.reload()
            }
        }
    }

    BackHandler(enabled = canGoBack) {
        webView?.goBack()
    }

    DisposableEffect(Unit) {
        onDispose {
            webView?.stopLoading()
            webView?.destroy()
            webView = null
        }
    }

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        topBar = {
            AppTopBar(
                title = pageTitle,
                onBackClick = {
                    val target = webView
                    if (target?.canGoBack() == true) target.goBack() else navController.popBackStack()
                },
                titleContent = { WebPageTitle(title = pageTitle, host = hostLabel) },
                actions = {
                    IconButton(onClick = reloadInApp, enabled = canReloadInApp) {
                        Icon(Icons.Outlined.Refresh, contentDescription = stringResource(R.string.web_reload))
                    }
                    IconButton(onClick = openInBrowser, enabled = isValidUrl) {
                        Icon(
                            Icons.AutoMirrored.Outlined.OpenInNew,
                            contentDescription = stringResource(R.string.web_open_browser)
                        )
                    }
                }
            )
        }
    ) { paddingValues ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(paddingValues)
        ) {
            when {
                !isValidUrl -> WebMessage(
                    title = stringResource(R.string.web_empty_hint),
                    message = stringResource(R.string.web_invalid_url)
                )
                !isTrustedUrl -> WebMessage(
                    title = stringResource(R.string.web_untrusted_title),
                    message = stringResource(R.string.web_untrusted_message),
                    actionLabel = stringResource(R.string.web_open_browser),
                    onAction = openInBrowser
                )
                errorMessage != null -> WebMessage(
                    title = stringResource(R.string.web_load_failed),
                    message = errorMessage.orEmpty(),
                    actionLabel = stringResource(R.string.web_reload),
                    onAction = reloadInApp
                )
                else -> {
                    key(reloadTick) {
                        AndroidView(
                            modifier = Modifier.fillMaxSize(),
                            factory = { ctx ->
                                WebView(ctx).apply {
                                    webView = this
                                    CookieManager.getInstance().setAcceptCookie(true)
                                    configureWebSettings(
                                        allowJavaScript = inAppJavaScript,
                                        url = currentUrl
                                    )
                                    settings.domStorageEnabled = true
                                    settings.loadsImagesAutomatically = true
                                    settings.useWideViewPort = true
                                    settings.loadWithOverviewMode = true
                                    settings.setSupportZoom(true)
                                    settings.builtInZoomControls = false
                                    settings.displayZoomControls = false
                                    webChromeClient = object : WebChromeClient() {
                                        override fun onProgressChanged(view: WebView?, newProgress: Int) {
                                            progress = newProgress
                                            isLoading = newProgress in 0..99
                                        }

                                        override fun onReceivedTitle(view: WebView?, title: String?) {
                                            if (!title.isNullOrBlank()) {
                                                pageTitle = title
                                            }
                                        }
                                    }
                                    webViewClient = object : WebViewClient() {
                                        override fun onPageStarted(view: WebView?, targetUrl: String?, favicon: android.graphics.Bitmap?) {
                                            currentUrl = targetUrl ?: currentUrl
                                            canGoBack = view?.canGoBack() == true
                                            isLoading = true
                                            errorMessage = null
                                        }

                                        override fun shouldOverrideUrlLoading(
                                            view: WebView?,
                                            request: WebResourceRequest?
                                        ): Boolean {
                                            val targetUrl = request?.url?.toString().orEmpty()
                                            return handleWebNavigation(
                                                context = context,
                                                targetUrl = targetUrl,
                                                browserFailedText = browserFailedText
                                            )
                                        }

                                        @Suppress("DEPRECATION", "OVERRIDE_DEPRECATION")
                                        override fun shouldOverrideUrlLoading(view: WebView?, url: String?): Boolean {
                                            return handleWebNavigation(
                                                context = context,
                                                targetUrl = url.orEmpty(),
                                                browserFailedText = browserFailedText
                                            )
                                        }

                                        override fun onPageFinished(view: WebView?, finishedUrl: String?) {
                                            currentUrl = finishedUrl ?: currentUrl
                                            canGoBack = view?.canGoBack() == true
                                            isLoading = false
                                            errorMessage = null
                                        }

                                        override fun onReceivedError(
                                            view: WebView?,
                                            request: WebResourceRequest?,
                                            error: android.webkit.WebResourceError?
                                        ) {
                                            if (request?.isForMainFrame == true) {
                                                errorMessage = error?.description?.toString()
                                                    ?: loadFailedText
                                                isLoading = false
                                            }
                                        }

                                        override fun onRenderProcessGone(
                                            view: WebView?,
                                            detail: RenderProcessGoneDetail?
                                        ): Boolean {
                                            view?.stopLoading()
                                            view?.destroy()
                                            if (webView === view) {
                                                webView = null
                                            }
                                            canGoBack = false
                                            isLoading = false
                                            progress = 0
                                            errorMessage = rendererCrashedText
                                            return true
                                        }
                                    }
                                    loadUrl(currentUrl)
                                }
                            },
                            update = { view ->
                                webView = view
                                canGoBack = view.canGoBack()
                                view.configureWebSettings(
                                    allowJavaScript = inAppJavaScript,
                                    url = currentUrl
                                )
                            }
                        )
                    }
                    if (isLoading) {
                        LinearProgressIndicator(
                            progress = { progress.coerceIn(0, 100) / 100f },
                            modifier = Modifier.fillMaxWidth()
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun WebPageTitle(title: String, host: String) {
    Column {
        Text(
            text = title,
            style = MaterialTheme.typography.titleMedium,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
        Text(
            text = host,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

@Composable
private fun WebMessage(
    title: String,
    message: String,
    actionLabel: String? = null,
    onAction: () -> Unit = {}
) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(20.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        EmptyState(message = title, supporting = message)
        if (actionLabel != null) TintButton(text = actionLabel, onClick = onAction)
    }
}

@SuppressLint("SetJavaScriptEnabled")
private fun WebView.configureWebSettings(
    allowJavaScript: Boolean,
    url: String
) {
    settings.javaScriptEnabled = allowJavaScript && isTrustedWebUrl(url)
    settings.allowFileAccess = false
    settings.allowContentAccess = false
}

private fun handleWebNavigation(
    context: Context,
    targetUrl: String,
    browserFailedText: String
): Boolean {
    if (targetUrl.isBlank()) return false
    return when {
        targetUrl.startsWith("http://") || targetUrl.startsWith("https://") -> {
            if (isTrustedWebUrl(targetUrl)) {
                false
            } else {
                openExternalUrl(
                    context = context,
                    url = targetUrl,
                    onFailure = {
                        Toast.makeText(
                            context,
                            browserFailedText,
                            Toast.LENGTH_LONG
                        ).show()
                    }
                )
                true
            }
        }

        else -> {
            Toast.makeText(context, browserFailedText, Toast.LENGTH_LONG).show()
            true
        }
    }
}

private fun openExternalUrl(
    context: Context,
    url: String,
    onFailure: () -> Unit
) {
    runCatching {
        context.startActivity(Intent(Intent.ACTION_VIEW, url.toUri()))
    }.onFailure {
        onFailure()
    }
}

private fun hostLabelFromUrl(url: String): String {
    return runCatching {
        url.toUri().host.orEmpty().removePrefix("www.")
    }.getOrDefault("")
}

private fun isTrustedWebUrl(url: String): Boolean {
    val host = runCatching { url.toUri().host.orEmpty().lowercase() }.getOrDefault("")
    if (host.isBlank()) return false
    return host == "gdeiassistant.cn" ||
        host.endsWith(".gdeiassistant.cn") ||
        host == "gdeiassistant.azurewebsites.net"
}
