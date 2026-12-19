package cn.gdeiassistant.scheduleimport

import android.annotation.SuppressLint
import android.content.Context
import android.graphics.Bitmap
import android.net.Uri
import android.webkit.CookieManager
import android.webkit.JavascriptInterface
import android.webkit.WebMessage
import android.webkit.WebMessagePort
import android.webkit.WebResourceRequest
import android.webkit.WebResourceResponse
import android.webkit.WebSettings
import android.webkit.WebView
import android.webkit.WebViewClient
import com.google.gson.JsonArray
import com.google.gson.JsonPrimitive
import java.util.UUID

/** Create on a worker thread, then use the same instance to open schools and run adapters. */
fun warehouseImportCatalog(context: Context): ImportCatalog {
    val json = context.assets.open("schedule-import/pin.json").bufferedReader().use { it.readText() }
    val cache = context.noBackupFilesDir.canonicalFile.resolve("schedule-import")
    return WarehouseCatalog(VerifiedDirectorySource(WarehousePin.parse(json), cache, PublicWarehouseHttp()))
}

// Never register this object with addJavascriptInterface: that API would expose it to every frame.
// Only messages on the origin-targeted, main-frame port reach the annotated entry point.
internal class ImportJavascriptInterface(private val core: ImportBridge, private val send: (String) -> Unit) {
    @JavascriptInterface
    fun postMessage(message: String) {
        if (message.length > MAX_JSON + 80) return
        val parts = message.split('\n', limit = 3)
        if (parts.size != 3) return
        val id = parts[0].toIntOrNull() ?: return
        core.call(parts[1], parts[2], id) { reply ->
            if (id != 0) {
                val data = JsonArray()
                data.add(id)
                data.add(reply.error?.name)
                data.add(reply.value)
                send(data.toString())
            }
        }
    }
}

/** Owns a fresh, dedicated WebView's client. Run explicitly after login, never on every redirect. */
class ImportWebView(
    private val view: WebView,
    catalog: ImportCatalog,
    private val adapter: ScheduleAdapter,
    private val ui: ImportUi,
    private val onComplete: (ImportSession) -> Unit,
) : AutoCloseable {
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
                if (url != null && blockedHttp(url)) view?.stopLoading()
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
    fun runAdapter(): Boolean {
        if (closed || active != null) return false
        val origin = adapter.allowedOrigin(view.url ?: return false) ?: return false
        val tag = UUID.randomUUID().toString()
        val channel = view.createWebMessageChannel()
        val local = channel[0]
        active = local
        fun current() = active === local && adapter.allowedOrigin(view.url.orEmpty()) == origin
        val bridge = ImportJavascriptInterface(ImportBridge(ui, onComplete)) {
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
                if (active === local) disconnect()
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
