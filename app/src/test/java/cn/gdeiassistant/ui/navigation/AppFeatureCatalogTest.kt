package cn.gdeiassistant.ui.navigation

import cn.gdeiassistant.ui.home.HomeFeatureIcons
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Test

class AppFeatureCatalogTest {

    @Test
    fun groupsListTheirFeaturesInOrder() {
        val expected = mapOf(
            AppFeatureGroup.STUDY to listOf(
                Routes.SCHEDULE, Routes.GRADE, Routes.CET, Routes.GRADUATE_EXAM,
                Routes.PE, Routes.EVALUATE, Routes.SPARE, Routes.LIBRARY
            ),
            AppFeatureGroup.LIFE to listOf(
                Routes.CARD, Routes.ELECTRICITY_FEES, Routes.YELLOW_PAGE,
                Routes.DELIVERY, Routes.MARKETPLACE, Routes.LOST_FOUND
            ),
            AppFeatureGroup.SOCIAL to listOf(
                Routes.TOPIC, Routes.EXPRESS, Routes.SECRET, Routes.DATING, Routes.PHOTOGRAPH
            )
        )
        assertEquals(expected, AppFeatureCatalog.features.groupBy({ it.group }, { it.route }))
    }

    @Test
    fun everyFeatureHasOneEntryAndAnIcon() {
        val routes = AppFeatureCatalog.features.map { it.route }
        assertEquals(routes.distinct(), routes)
        routes.forEach { assertNotNull("Missing icon for $it", HomeFeatureIcons.forRoute(it)) }
    }
}
