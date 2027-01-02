package cn.gdeiassistant.network

import java.util.concurrent.ConcurrentHashMap
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.getAndUpdate
import kotlinx.coroutines.flow.update

/** What one page shows: machine translated text, or the original the reader asked for. */
class PageTranslation {

    /**
     * [number] rises with every switch, so an answer to an earlier request is recognised.
     * [paths] answered with translated texts; after a switch they are [awaited] in the other language.
     */
    data class View(
        val translated: Boolean = false,
        val original: Boolean = false,
        val number: Int = 0,
        val outdated: Boolean = false,
        val paths: Set<String> = emptySet(),
        val awaited: Set<String> = emptySet()
    )

    private val _view = MutableStateFlow(View())
    val view: StateFlow<View> = _view.asStateFlow()

    fun toggleOriginal() = _view.update {
        it.copy(original = !it.original, number = it.number + 1, awaited = it.paths)
    }

    fun noteTranslated(number: Int, path: String) = _view.update {
        if (it.number == number) it.copy(translated = true, paths = it.paths + path) else it
    }

    /** The first answer decides a switch: after a failure the page still shows its earlier texts. */
    fun noteAnswer(number: Int, path: String, succeeded: Boolean) = _view.update {
        when {
            it.number != number || path !in it.awaited -> it
            succeeded -> it.copy(awaited = emptySet())
            else -> it.copy(original = !it.original, awaited = emptySet())
        }
    }

    /** The content on this page is still in the previous language. */
    internal fun languageChanged() = _view.update { View(number = it.number + 1, outdated = true) }

    /** True once after the language changed. */
    fun takeOutdated(): Boolean = _view.getAndUpdate { it.copy(outdated = false) }.outdated
}

/**
 * The open pages by navigation entry. Requests carry no page of their own, so the network layer
 * counts them towards the page that is open when they start, or that waits for them after a switch.
 */
@Singleton
class TranslationPages @Inject constructor() {

    private val pages = ConcurrentHashMap<String, PageTranslation>()
    private var language: String? = null

    @Volatile
    var current: PageTranslation = PageTranslation()
        private set

    fun requesting(path: String): PageTranslation {
        val open = current
        if (path in open.view.value.paths) return open
        return pages.values.find { path in it.view.value.awaited } ?: open
    }

    fun of(entryId: String): PageTranslation = pages.getOrPut(entryId) { PageTranslation() }

    fun open(entryId: String) {
        current = of(entryId)
    }

    fun forget(entryId: String) {
        pages.remove(entryId)
    }

    fun useLanguage(value: String) {
        val changed = language != null && language != value
        language = value
        if (changed) pages.values.forEach(PageTranslation::languageChanged)
    }
}
