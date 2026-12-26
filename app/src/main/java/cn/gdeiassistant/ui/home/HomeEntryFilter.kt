package cn.gdeiassistant.ui.home

import cn.gdeiassistant.ui.navigation.AppFeatureGroup
import java.util.Locale

/**
 * One campus entry after its resources have been resolved, so searching stays a pure string
 * operation that can be unit-tested without Android resources.
 */
data class HomeEntry(
    val route: String,
    val title: String,
    val description: String,
    val group: AppFeatureGroup
)

/** One non-empty group of the directory. */
data class HomeEntrySection(
    val group: AppFeatureGroup,
    val entries: List<HomeEntry>
)

/** Keeps the entries whose name or description contains [query], grouped in catalog order. */
fun groupHomeEntries(entries: List<HomeEntry>, query: String): List<HomeEntrySection> {
    val term = query.trim().lowercase(Locale.ROOT)
    val matches = entries.filter { entry ->
        term.isEmpty() || "${entry.title} ${entry.description}".lowercase(Locale.ROOT).contains(term)
    }
    return AppFeatureGroup.entries.mapNotNull { group ->
        matches.filter { it.group == group }
            .takeIf { it.isNotEmpty() }
            ?.let { HomeEntrySection(group, it) }
    }
}
