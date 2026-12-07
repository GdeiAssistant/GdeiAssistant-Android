package cn.gdeiassistant.ui.home

import java.util.Locale

/** The three category filters above the campus entry list. */
enum class HomeEntryCategory { ALL, SERVICE, LIFE }

/**
 * One campus entry after its resources have been resolved, so filtering stays a pure string
 * operation that can be unit-tested without Android resources.
 */
data class HomeEntry(
    val route: String,
    val title: String,
    val description: String,
    val category: HomeEntryCategory
)

/**
 * Filters the campus entries by tab and search term. The search matches the entry name and its
 * one-line description, case-insensitively; [HomeEntryCategory.ALL] keeps both campus groups.
 */
fun filterHomeEntries(
    entries: List<HomeEntry>,
    category: HomeEntryCategory,
    query: String
): List<HomeEntry> {
    val term = query.trim().lowercase(Locale.ROOT)
    return entries.filter { entry ->
        val inCategory = category == HomeEntryCategory.ALL || entry.category == category
        if (!inCategory) return@filter false
        if (term.isEmpty()) return@filter true
        "${entry.title} ${entry.description}".lowercase(Locale.ROOT).contains(term)
    }
}
