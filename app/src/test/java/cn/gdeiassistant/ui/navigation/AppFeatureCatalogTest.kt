package cn.gdeiassistant.ui.navigation

import cn.gdeiassistant.ui.home.HomeEntry
import cn.gdeiassistant.ui.home.HomeEntryCategory
import cn.gdeiassistant.ui.home.HomeEntryDisplayGroups
import cn.gdeiassistant.ui.home.HomeEntryFilterCategories
import cn.gdeiassistant.ui.home.HomeFeatureIcons
import cn.gdeiassistant.ui.home.groupHomeEntries
import cn.gdeiassistant.ui.home.toHomeEntryCategory
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Test

class AppFeatureCatalogTest {

    private val renderedCatalogEntries: List<HomeEntry> = AppFeatureCatalog.features.map { feature ->
        HomeEntry(
            route = feature.route,
            title = feature.route,
            description = "desc-${feature.route}",
            category = feature.group.toHomeEntryCategory()
        )
    }

    @Test
    fun groupsFollowExactV4Order() {
        assertEquals(
            listOf(AppFeatureGroup.STUDY, AppFeatureGroup.LIFE, AppFeatureGroup.SOCIAL),
            AppFeatureGroup.entries
        )
        assertEquals(
            listOf(HomeEntryCategory.STUDY, HomeEntryCategory.LIFE, HomeEntryCategory.SOCIAL),
            HomeEntryDisplayGroups
        )
        assertEquals(
            listOf(
                HomeEntryCategory.ALL,
                HomeEntryCategory.STUDY,
                HomeEntryCategory.LIFE,
                HomeEntryCategory.SOCIAL
            ),
            HomeEntryFilterCategories
        )

        val renderedSections = groupHomeEntries(
            entries = renderedCatalogEntries,
            category = HomeEntryCategory.ALL,
            query = ""
        )
        assertEquals(
            listOf(HomeEntryCategory.STUDY, HomeEntryCategory.LIFE, HomeEntryCategory.SOCIAL),
            renderedSections.map { it.category }
        )
        assertEquals(
            AppFeatureCatalog.features.map { it.route },
            renderedSections.flatMap { section -> section.entries.map { it.route } }
        )

        // Even if the input entries are supplied in reverse order, the page renders 学业 / 生活服务 / 校园社交.
        val reversedRenderedSections = groupHomeEntries(
            entries = renderedCatalogEntries.reversed(),
            category = HomeEntryCategory.ALL,
            query = ""
        )
        assertEquals(
            listOf(HomeEntryCategory.STUDY, HomeEntryCategory.LIFE, HomeEntryCategory.SOCIAL),
            reversedRenderedSections.map { it.category }
        )
    }

    @Test
    fun studyGroupContainsExactV4EntriesInOrder() {
        val expected = listOf(
            Routes.SCHEDULE,
            Routes.GRADE,
            Routes.CET,
            Routes.GRADUATE_EXAM,
            Routes.PE,
            Routes.EVALUATE,
            Routes.SPARE,
            Routes.LIBRARY
        )
        assertEquals(expected, AppFeatureCatalog.featuresFor(AppFeatureGroup.STUDY).map { it.route })
        val rendered = groupHomeEntries(renderedCatalogEntries, HomeEntryCategory.ALL, "")
            .first { it.category == HomeEntryCategory.STUDY }
        assertEquals(expected, rendered.entries.map { it.route })
    }

    @Test
    fun lifeGroupContainsExactV4EntriesInOrder() {
        val expected = listOf(
            Routes.CARD,
            Routes.DATA_CENTER,
            Routes.YELLOW_PAGE,
            Routes.DELIVERY,
            Routes.MARKETPLACE,
            Routes.LOST_FOUND
        )
        assertEquals(expected, AppFeatureCatalog.featuresFor(AppFeatureGroup.LIFE).map { it.route })
        val rendered = groupHomeEntries(renderedCatalogEntries, HomeEntryCategory.ALL, "")
            .first { it.category == HomeEntryCategory.LIFE }
        assertEquals(expected, rendered.entries.map { it.route })
    }

    @Test
    fun socialGroupContainsExactV4EntriesInOrder() {
        val expected = listOf(
            Routes.TOPIC,
            Routes.EXPRESS,
            Routes.SECRET,
            Routes.DATING,
            Routes.PHOTOGRAPH
        )
        assertEquals(expected, AppFeatureCatalog.featuresFor(AppFeatureGroup.SOCIAL).map { it.route })
        val rendered = groupHomeEntries(renderedCatalogEntries, HomeEntryCategory.ALL, "")
            .first { it.category == HomeEntryCategory.SOCIAL }
        assertEquals(expected, rendered.entries.map { it.route })
    }

    @Test
    fun catalogOrderMatchesConcatenationOfThreeGroupsWithUniqueRoutesAndIcons() {
        val combined = AppFeatureGroup.entries.flatMap { AppFeatureCatalog.featuresFor(it) }
        assertEquals(combined, AppFeatureCatalog.features)
        assertEquals(
            AppFeatureCatalog.features.size,
            AppFeatureCatalog.features.map { it.route }.toSet().size
        )
        AppFeatureCatalog.features.forEach { feature ->
            assertNotNull("Missing HomeFeatureIcons entry for ${feature.route}", HomeFeatureIcons.forRoute(feature.route))
        }
    }
}
