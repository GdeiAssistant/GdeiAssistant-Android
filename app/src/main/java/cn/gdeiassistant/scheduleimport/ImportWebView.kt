package cn.gdeiassistant.scheduleimport

import android.annotation.SuppressLint
import android.content.Context
import android.graphics.Bitmap
import android.net.Uri
import android.webkit.CookieManager
import android.webkit.JavascriptInterface
import android.webkit.WebMessage
import android.webkit.WebMessagePort
import android.webkit.WebResourceError
import android.webkit.WebResourceRequest
import android.webkit.WebResourceResponse
import android.webkit.WebSettings
import android.webkit.WebView
import android.webkit.WebViewClient
import com.google.gson.JsonArray
import com.google.gson.JsonPrimitive
import java.util.UUID

/** Create on a worker thread, then use the same instance to open schools and run adapters. */
fun warehouseImportCatalog(context: Context): ImportCatalog = warehouseSnapshot(context).catalog

internal fun warehouseSnapshot(context: Context): CatalogSnapshot {
    val json = context.assets.open("schedule-import/pin.json").bufferedReader().use { it.readText() }
    val cache = context.noBackupFilesDir.canonicalFile.resolve("schedule-import")
    val pin = WarehousePin.parse(json)
    return CatalogSnapshot(WarehouseCatalog(VerifiedDirectorySource(pin, cache, PublicWarehouseHttp())), pin.commit)
}

// Never register this object with addJavascriptInterface: that API would expose it to every frame.
// Only messages on the origin-targeted, main-frame port reach the annotated entry point.
internal class ImportJavascriptInterface(
    private val core: ImportBridge,
    private val events: ImportEvents? = null,
    private val send: (String) -> Unit,
) {
    @JavascriptInterface
    fun postMessage(message: String) {
        fun invalid() { events?.failed(ImportProblem.VALIDATION) }
        if (message.length > MAX_JSON + 80) return invalid()
        val parts = message.split('\n', limit = 3)
        if (parts.size != 3) return invalid()
        val id = parts[0].toIntOrNull() ?: return invalid()
        core.call(parts[1], parts[2], id) { reply ->
            if (id != 0) {
                val data = JsonArray()
                data.add(id)
                data.add(reply.error?.name)
                data.add(reply.value)
                send(data.toString())
            }
            if (reply.error != null && reply.error != ImportError.COMPLETED) invalid()
        }
    }
}

/** Bind on the main thread only after the user has seen any cleartext warning. */
fun webImportController(view: WebView) = ImportControllerFactory { catalog, adapter, events ->
    val controller = ImportWebView(view, catalog, adapter, events, events::completed)
    try {
        if (!catalog.offline) view.loadUrl(adapter.importUrl)
        controller
    } catch (error: Exception) {
        controller.close()
        throw error
    }
}

/** Owns a fresh, dedicated WebView's client. Run explicitly after login, never on every redirect. */
class ImportWebView(
    private val view: WebView,
    catalog: ImportCatalog,
    private val adapter: ScheduleAdapter,
    private val ui: ImportUi,
    private val onComplete: (ImportSession) -> Unit,
) : ImportController {
    private val events = ui as? ImportEvents
    private val offline = catalog.offline
    private val script = catalog.script(adapter)
    private val shim = view.context.assets.open("schedule-import-bridge.js").bufferedReader().use { it.readText() }
    private var active: WebMessagePort? = null
    private var closed = false

    /** Read on the UI thread. Before the initial navigation use ScheduleAdapter.isUnencrypted. */
    val isUnencrypted: Boolean get() = view.url.orEmpty().startsWith("http://", ignoreCase = true)

    init {
        configure()
        view.webViewClient = object : WebViewClient() {
            override fun onPageStarted(view: WebView?, url: String?, favicon: Bitmap?) {
                disconnect()
                if (!closed) events?.pageChanged(url.orEmpty().startsWith("http://", ignoreCase = true))
                if (url != null && blockedHttp(url)) view?.stopLoading()
            }

            override fun onReceivedError(view: WebView, request: WebResourceRequest, error: WebResourceError) {
                if (!closed && request.isForMainFrame) events?.failed(ImportProblem.NO_NETWORK)
            }

            override fun shouldOverrideUrlLoading(view: WebView?, request: WebResourceRequest?): Boolean {
                val url = request?.url ?: return true
                return offline || when (url.scheme?.lowercase()) {
                    "https" -> false // External HTTPS login pages can load without a bridge.
                    "http" -> blockedHttp(url.toString())
                    else -> true
                }
            }

            override fun shouldInterceptRequest(view: WebView?, request: WebResourceRequest): WebResourceResponse? {
                if (blockedHttp(request.url.toString())) {
                    return WebResourceResponse("text/plain", "UTF-8", 403, "Forbidden", emptyMap(), null)
                }
                return null
            }
        }
        if (offline) {
            view.loadDataWithBaseURL(adapter.importUrl, "<!doctype html>", "text/html", "UTF-8", adapter.importUrl)
        }
    }

    private fun blockedHttp(url: String): Boolean =
        url.startsWith("http:", ignoreCase = true) && (offline || adapter.allowedOrigin(url) == null)

    @SuppressLint("SetJavaScriptEnabled")
    private fun configure() {
        view.settings.apply {
            allowFileAccess = false
            allowContentAccess = false
            // File-URL cross-origin access stays at its platform default (off since API 16);
            // file and content loading are disabled above, so no file origin can exist here.
            mixedContentMode = WebSettings.MIXED_CONTENT_NEVER_ALLOW
            blockNetworkLoads = offline
            domStorageEnabled = !offline
            javaScriptCanOpenWindowsAutomatically = false
            javaScriptEnabled = true
        }
        CookieManager.getInstance().setAcceptThirdPartyCookies(view, false)
    }

    /** Returns whether the current page qualified for an asynchronous injection attempt. */
    override fun runAdapter(): Boolean {
        if (closed || active != null) return false
        val origin = adapter.allowedOrigin(view.url ?: return false) ?: return false
        val tag = UUID.randomUUID().toString()
        val channel = view.createWebMessageChannel()
        val local = channel[0]
        active = local
        fun current() = active === local && adapter.allowedOrigin(view.url.orEmpty()) == origin
        val bridge = ImportJavascriptInterface(ImportBridge(ui, onComplete), events) {
            if (current()) local.postMessage(WebMessage(it))
        }
        val quotedOrigin = JsonPrimitive(origin).toString()
        val quotedTag = JsonPrimitive(tag).toString()
        local.setWebMessageCallback(object : WebMessagePort.WebMessageCallback() {
            private var started = false

            override fun onMessage(port: WebMessagePort, message: WebMessage) {
                if (!current()) return
                val data = message.data ?: return
                if (started) {
                    bridge.postMessage(data)
                } else if (data == "ready") {
                    started = true
                    // Check again inside the document in case navigation raced evaluateJavascript.
                    val guard = "window === window.top && location.origin === $quotedOrigin && " +
                        "window.shiguangBridge && window.shiguangBridge.documentTag === $quotedTag"
                    view.evaluateJavascript("if ($guard) {\n$script\n}", null)
                }
            }
        })
        view.evaluateJavascript("$shim($quotedOrigin, $quotedTag)") { installed ->
            if (installed == "true" && current()) {
                view.postWebMessage(WebMessage(tag, arrayOf(channel[1])), Uri.parse(origin))
            } else {
                channel[1].close()
                if (active === local) {
                    disconnect()
                    events?.failed(ImportProblem.PAGE_REFUSED)
                }
            }
        }
        return true
    }

    private fun disconnect() {
        active?.close()
        active = null
    }

    override fun close() {
        closed = true
        disconnect()
        view.settings.javaScriptEnabled = false
    }
}
