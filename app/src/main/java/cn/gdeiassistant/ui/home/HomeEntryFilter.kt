package cn.gdeiassistant.ui.home

import cn.gdeiassistant.ui.navigation.AppFeatureGroup
import java.util.Locale

/** The four category filters above the campus entry directory: All + the three v4 groups. */
enum class HomeEntryCategory { ALL, STUDY, LIFE, SOCIAL }

/** Rendered group order on the all-features directory: 学业, 生活服务, 校园社交. */
val HomeEntryDisplayGroups: List<HomeEntryCategory> = listOf(
    HomeEntryCategory.STUDY,
    HomeEntryCategory.LIFE,
    HomeEntryCategory.SOCIAL
)

/** Filter pill order shown above the all-features directory: All + the three rendered groups. */
val HomeEntryFilterCategories: List<HomeEntryCategory> =
    listOf(HomeEntryCategory.ALL) + HomeEntryDisplayGroups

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

/** One non-empty section rendered by [HomeEntriesSection], in display order. */
data class HomeEntrySection(
    val category: HomeEntryCategory,
    val entries: List<HomeEntry>
)

fun AppFeatureGroup.toHomeEntryCategory(): HomeEntryCategory = when (this) {
    AppFeatureGroup.STUDY -> HomeEntryCategory.STUDY
    AppFeatureGroup.LIFE -> HomeEntryCategory.LIFE
    AppFeatureGroup.SOCIAL -> HomeEntryCategory.SOCIAL
}

/**
 * Filters the campus entries by tab and search term. The search matches the entry name and its
 * one-line description, case-insensitively; [HomeEntryCategory.ALL] keeps all three campus groups.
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

/**
 * Filters and groups campus entries in the exact section order rendered by [HomeEntriesSection]:
 * [HomeEntryCategory.STUDY], [HomeEntryCategory.LIFE], [HomeEntryCategory.SOCIAL], then a tail
 * section (category [HomeEntryCategory.ALL]) with any filtered entry outside those three groups,
 * so no entry disappears from the directory or from search. Empty sections are omitted.
 */
fun groupHomeEntries(
    entries: List<HomeEntry>,
    category: HomeEntryCategory,
    query: String
): List<HomeEntrySection> {
    val filtered = filterHomeEntries(entries, category, query)
    val grouped = HomeEntryDisplayGroups.mapNotNull { group ->
        val groupEntries = filtered.filter { it.category == group }
        if (groupEntries.isEmpty()) null else HomeEntrySection(group, groupEntries)
    }
    val ungrouped = filtered.filter { it.category !in HomeEntryDisplayGroups }
    return if (ungrouped.isEmpty()) grouped else grouped + HomeEntrySection(HomeEntryCategory.ALL, ungrouped)
}
