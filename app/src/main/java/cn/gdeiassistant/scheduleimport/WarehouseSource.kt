package cn.gdeiassistant.scheduleimport

import okhttp3.OkHttpClient
import okhttp3.Request
import java.io.File
import java.io.IOException
import java.io.InputStream
import java.nio.file.Files
import java.nio.file.LinkOption.NOFOLLOW_LINKS
import java.nio.file.StandardCopyOption.ATOMIC_MOVE
import java.security.MessageDigest
import java.util.concurrent.TimeUnit

internal const val WAREHOUSE_INDEX = "index/root_index.yaml"
private const val REPOSITORY = "ShiGuangSchedule/shiguang_warehouse"
internal const val COMPONENT = "[A-Za-z0-9][A-Za-z0-9_.-]*"
private val resourcePath = Regex("resources/$COMPONENT/(?:adapters\\.yaml|$COMPONENT\\.js)")

internal class PinnedFile(private val sha256: String, val size: Int) {
    init {
        validate(sha256.matches(Regex("[0-9a-f]{64}")) && size in 0..4_194_304)
    }

    fun matches(bytes: ByteArray): Boolean = bytes.size == size &&
        MessageDigest.getInstance("SHA-256").digest(bytes).toHexString() == sha256
}

internal class WarehousePin private constructor(val commit: String, private val files: Map<String, PinnedFile>) {
    fun file(path: String): PinnedFile = requireNotNull(files[path]) { "Unpinned warehouse path" }

    val mirrors = listOf(
        "https://cdn.jsdelivr.net/gh/$REPOSITORY@$commit/",
        "https://raw.githubusercontent.com/$REPOSITORY/$commit/",
    )

    companion object {
        fun parse(json: String): WarehousePin {
            val pin = parseJson(json).obj()
            validate(pin["repository"].text() == REPOSITORY && pin["license"].text() == "MIT")
            val commit = pin["commit"].text()
            validate(commit.matches(Regex("[0-9a-f]{40}")))
            val files = pin["files"].obj().entrySet().associate { (path, item) ->
                validate(path == WAREHOUSE_INDEX || resourcePath.matches(path))
                val record = item.obj()
                path to PinnedFile(record["sha256"].text(), record["size"].integer())
            }
            validate(WAREHOUSE_INDEX in files)
            return WarehousePin(commit, files)
        }
    }
}

internal class WarehouseVerificationFailure : IOException("Warehouse integrity check failed")

internal fun interface WarehouseHttp {
    @Throws(IOException::class)
    fun get(url: String, size: Int): ByteArray
}

// Read at most the pinned allocation. Probe EOF even for chunked or transparently decoded bodies.
internal fun InputStream.readExact(size: Int): ByteArray {
    val bytes = ByteArray(size)
    var offset = 0
    while (offset < size) {
        val count = read(bytes, offset, size - offset)
        if (count <= 0) throw WarehouseVerificationFailure()
        offset += count
    }
    if (read() != -1) throw WarehouseVerificationFailure()
    return bytes
}

internal class PublicWarehouseHttp : WarehouseHttp {
    // Never inherit the API client's interceptors, authenticators or cookie store.
    private val client = OkHttpClient.Builder()
        .followRedirects(false)
        .followSslRedirects(false)
        .connectTimeout(8, TimeUnit.SECONDS)
        .readTimeout(12, TimeUnit.SECONDS)
        .callTimeout(25, TimeUnit.SECONDS)
        .build()

    override fun get(url: String, size: Int): ByteArray {
        val request = Request.Builder().url(url).build()
        return client.newCall(request).execute().use { response ->
            if (response.code != 200) throw IOException("Warehouse HTTP ${response.code}")
            val length = response.body.contentLength()
            if (length != -1L && length != size.toLong()) throw WarehouseVerificationFailure()
            response.body.byteStream().readExact(size)
        }
    }
}

/** Synchronous, for a worker thread. Only verified in-memory bytes cross the source boundary. */
internal class VerifiedDirectorySource(
    private val pin: WarehousePin,
    directory: File,
    private val http: WarehouseHttp,
) : ImportCatalogSource {
    private val root = directory.absoluteFile.resolve(pin.commit)

    override fun open(path: String): InputStream {
        val entry = pin.file(path)
        val target = root.resolve(path)
        val parent = requireNotNull(target.parentFile)
        if (target.canonicalFile != target || Files.isSymbolicLink(target.toPath())) {
            throw IOException("Indirect cache path")
        }
        if (Files.isRegularFile(target.toPath(), NOFOLLOW_LINKS)) {
            val cached = try {
                Files.newInputStream(target.toPath(), NOFOLLOW_LINKS).use { it.readExact(entry.size) }
            } catch (_: IOException) {
                null
            }
            if (cached != null && entry.matches(cached)) return cached.inputStream()
            Files.deleteIfExists(target.toPath())
        }
        val bytes = download(path, entry)
        Files.createDirectories(parent.toPath())
        val temp = Files.createTempFile(parent.toPath(), "warehouse-", ".tmp")
        try {
            Files.write(temp, bytes)
            Files.move(temp, target.toPath(), ATOMIC_MOVE)
        } finally {
            Files.deleteIfExists(temp)
        }
        return bytes.inputStream()
    }

    private fun download(path: String, entry: PinnedFile): ByteArray {
        var failure: IOException? = null
        for (base in pin.mirrors) {
            if (Thread.currentThread().isInterrupted) throw java.io.InterruptedIOException()
            try {
                val bytes = http.get(base + path, entry.size)
                if (!entry.matches(bytes)) throw WarehouseVerificationFailure()
                return bytes
            } catch (error: IOException) {
                if (failure !is WarehouseVerificationFailure) failure = error
            }
        }
        if (failure is WarehouseVerificationFailure) throw failure
        throw IOException("Warehouse file unavailable", failure)
    }
}
