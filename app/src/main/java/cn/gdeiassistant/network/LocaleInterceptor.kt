package cn.gdeiassistant.network

import cn.gdeiassistant.data.SettingsRepository
import cn.gdeiassistant.model.AppLocaleSupport
import okhttp3.Interceptor
import okhttp3.Request
import okhttp3.Response
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class LocaleInterceptor @Inject constructor(
    private val settingsRepository: SettingsRepository,
    private val translationPages: TranslationPages
) : Interceptor {
    override fun intercept(chain: Interceptor.Chain): Response {
        val page = translationPages.current
        val view = page.view.value
        val locale = if (view.original && chain.request().readsContent()) {
            ORIGINAL_LANGUAGE
        } else {
            AppLocaleSupport.normalizeLocale(settingsRepository.currentLocaleSync())
        }
        val request = chain.request().newBuilder()
            .header("Accept-Language", locale)
            .build()
        val response = chain.proceed(request)
        if (response.header(MACHINE_TRANSLATED_HEADER) == "true") page.noteTranslated(view.number)
        return response
    }

    /** Writes keep the messages of their answer in the user's language. */
    private fun Request.readsContent() = method == "GET" || url.encodedPath.endsWith(CARD_QUERY_PATH)

    private companion object {
        /** The server sends texts untranslated to Simplified Chinese readers. */
        const val ORIGINAL_LANGUAGE = "zh-CN"
        const val MACHINE_TRANSLATED_HEADER = "X-Machine-Translated"

        /** A POST that only reads. */
        const val CARD_QUERY_PATH = "/api/card/query"
    }
}
