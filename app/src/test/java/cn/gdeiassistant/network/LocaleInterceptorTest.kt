package cn.gdeiassistant.network

import cn.gdeiassistant.data.SettingsRepository
import okhttp3.Call
import okhttp3.Interceptor
import okhttp3.Protocol
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import okhttp3.Response
import okhttp3.ResponseBody
import okhttp3.ResponseBody.Companion.asResponseBody
import okhttp3.ResponseBody.Companion.toResponseBody
import okio.Buffer
import okio.ForwardingSource
import okio.buffer
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.mockito.kotlin.any
import org.mockito.kotlin.mock
import org.mockito.kotlin.never
import org.mockito.kotlin.verify
import org.mockito.kotlin.whenever
import java.io.IOException

class LocaleInterceptorTest {

    private val settingsRepository: SettingsRepository = mock {
        whenever(it.currentLocaleSync()).thenReturn("en_US")
    }
    private val pages = TranslationPages().apply { open("news") }
    private val interceptor = LocaleInterceptor(settingsRepository, pages)

    /** Sends a request and returns the language it asked for. */
    private fun send(
        path: String = "/api/information/news/1",
        post: Boolean = false,
        translated: Boolean = false,
        body: ResponseBody = "{}".toResponseBody(),
        canceled: Boolean = false,
        whileWaiting: () -> Unit = {}
    ): String? {
        val original = Request.Builder().url("https://example.test$path")
            .apply { if (post) post("".toRequestBody()) }
            .build()
        var language: String? = null
        val chain: Interceptor.Chain = mock()
        val call: Call = mock()
        whenever(call.isCanceled()).thenReturn(canceled)
        whenever(chain.call()).thenReturn(call)
        whenever(chain.request()).thenReturn(original)
        whenever(chain.proceed(any())).thenAnswer { invocation ->
            val forwarded = invocation.getArgument<Request>(0)
            language = forwarded.header("Accept-Language")
            whileWaiting()
            Response.Builder()
                .request(forwarded)
                .protocol(Protocol.HTTP_1_1)
                .code(200)
                .message("OK")
                .apply { if (translated) header("X-Machine-Translated", "true") }
                .body(body)
                .build()
        }
        interceptor.intercept(chain).close()
        return language
    }

    @Test
    fun injectsNormalizedAcceptLanguageFromSyncCacheWithoutBlockingFlow() {
        assertEquals("en", send())

        verify(settingsRepository).currentLocaleSync()
        verify(settingsRepository, never()).locale
    }

    @Test
    fun marksThePageThatAskedEvenWhenAnotherOneIsOpenByThen() {
        send(translated = true, whileWaiting = { pages.open("settings") })

        assertTrue(pages.of("news").view.value.translated)
        assertFalse(pages.of("settings").view.value.translated)
    }

    @Test
    fun originalIsRequestedForReadsOfThatPageOnly() {
        send(translated = true)
        pages.of("news").toggleOriginal()

        assertEquals("zh-CN", send())
        assertEquals("zh-CN", send(path = "/api/card/query", post = true))
        assertEquals("en", send(path = "/api/topic/1/like", post = true))

        pages.open("grade")
        assertEquals("en", send())

        pages.open("news")
        pages.of("news").toggleOriginal()
        assertEquals("en", send())
    }

    @Test
    fun aFailedSwitchGoesBackToWhatThePageStillShows() {
        val news = pages.of("news")
        send(translated = true)

        news.toggleOriginal()
        runCatching { send(whileWaiting = { throw IOException("offline") }) }
        assertFalse(news.view.value.original)

        news.toggleOriginal()
        send(body = """{"code": 500, "success": false}""".toResponseBody())
        assertFalse(news.view.value.original)

        // Neither a cancelled load nor an unrelated request decides the switch.
        news.toggleOriginal()
        runCatching { send(canceled = true, whileWaiting = { throw IOException("Canceled") }) }
        runCatching { send(path = "/api/other", whileWaiting = { throw IOException("offline") }) }
        assertTrue(news.view.value.original)

        // After the original arrived, a later failure leaves it on the page.
        send()
        runCatching { send(whileWaiting = { throw IOException("offline") }) }
        assertTrue(news.view.value.original)
    }

    @Test
    fun aSwitchWhoseAnswerBreaksOffHalfwayGoesBack() {
        val news = pages.of("news")
        send(translated = true)
        news.toggleOriginal()

        var closed = false
        val start = Buffer().writeUtf8("{\"success\":true,\"data\":\"" + "x".repeat(10_000))
        val broken = object : ForwardingSource(start) {
            override fun read(sink: Buffer, byteCount: Long): Long =
                super.read(sink, byteCount).also { if (it == -1L) throw IOException("reset") }

            override fun close() {
                closed = true
            }
        }
        val result = runCatching { send(body = broken.buffer().asResponseBody()) }

        assertTrue(result.exceptionOrNull() is IOException)
        assertTrue(closed)
        assertFalse(news.view.value.original)
    }

    @Test
    fun aSwitchedPageKeepsItsLanguageWhenTheReaderLeavesBeforeTheRequest() {
        send(translated = true)
        pages.of("news").toggleOriginal()
        pages.open("settings")

        assertEquals("zh-CN", send())
        assertEquals("en", send(path = "/api/other"))
    }

    @Test
    fun anotherLanguageStartsEveryPageAfreshAndReloadsItOnce() {
        pages.useLanguage("en")
        pages.useLanguage("en")
        assertFalse(pages.of("news").takeOutdated())
        send(translated = true)
        pages.of("news").toggleOriginal()

        // The answer to a request in the old language must not mark the page.
        send(translated = true, whileWaiting = { pages.useLanguage("zh-TW") })

        val view = pages.of("news").view.value
        assertFalse(view.translated)
        assertFalse(view.original)
        assertTrue(pages.of("news").takeOutdated())
        assertFalse(pages.of("news").takeOutdated())
    }
}
