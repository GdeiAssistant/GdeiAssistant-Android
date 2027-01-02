package cn.gdeiassistant.network

import cn.gdeiassistant.data.SettingsRepository
import cn.gdeiassistant.model.AppLocaleSupport
import okhttp3.Interceptor
import okhttp3.Request
import okhttp3.Response
import java.io.IOException
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class LocaleInterceptor @Inject constructor(
    private val settingsRepository: SettingsRepository,
    private val translationPages: TranslationPages
) : Interceptor {
    override fun intercept(chain: Interceptor.Chain): Response {
        val path = chain.request().url.encodedPath
        val page = translationPages.requesting(path)
        val view = page.view.value
        val locale = if (view.original && chain.request().readsContent()) {
            ORIGINAL_LANGUAGE
        } else {
            AppLocaleSupport.normalizeLocale(settingsRepository.currentLocaleSync())
        }
        val request = chain.request().newBuilder()
            .header("Accept-Language", locale)
            .build()
        val response = try {
            chain.proceed(request)
        } catch (failure: IOException) {
            // A newer load of the same page cancels the earlier one; that is not a failure.
            if (!chain.call().isCanceled()) page.noteAnswer(view.number, path, succeeded = false)
            throw failure
        }
        if (path in view.awaited) page.noteAnswer(view.number, path, !response.reportsFailure())
        if (response.header(MACHINE_TRANSLATED_HEADER) == "true") page.noteTranslated(view.number, path)
        return response
    }

    /** The server also answers some failures with HTTP 200; those answers are short. */
    private fun Response.reportsFailure() =
        !isSuccessful || peekBody(FAILURE_BODY_LIMIT).string().contains("\"success\":false")

    /** Writes keep the messages of their answer in the user's language. */
    private fun Request.readsContent() = method == "GET" || url.encodedPath.endsWith(CARD_QUERY_PATH)

    private companion object {
        /** The server sends texts untranslated to Simplified Chinese readers. */
        const val ORIGINAL_LANGUAGE = "zh-CN"
        const val MACHINE_TRANSLATED_HEADER = "X-Machine-Translated"
        const val FAILURE_BODY_LIMIT = 4096L

        /** A POST that only reads. */
        const val CARD_QUERY_PATH = "/api/card/query"
    }
}
