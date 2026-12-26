package cn.gdeiassistant.ui.navigation

import cn.gdeiassistant.ui.components.scenery.PageScene
import org.junit.Assert.assertEquals
import org.junit.Test

class PageScenesTest {

    @Test
    fun everyCommunityModuleStandsUnderItsOwnLandmark() {
        val modules = listOf(
            Routes.MARKETPLACE, Routes.DELIVERY, Routes.LOST_FOUND, Routes.SECRET,
            Routes.EXPRESS, Routes.TOPIC, Routes.PHOTOGRAPH, Routes.DATING
        )
        assertEquals(modules.size, modules.map { pageSceneFor(it).landmark }.toSet().size)
    }

    @Test
    fun innerPagesKeepTheSceneOfTheirModule() {
        listOf(Routes.LOST_FOUND, Routes.LOST_FOUND_PUBLISH, Routes.LOST_FOUND_DETAIL, Routes.LOST_FOUND_EDIT)
            .forEach { assertEquals(it, PageScene.LOST_FOUND, pageSceneFor(it)) }
        listOf(Routes.DATING, Routes.DATING_CENTER_ROUTE, Routes.DATING_DETAIL)
            .forEach { assertEquals(it, PageScene.DATING, pageSceneFor(it)) }
        assertEquals(PageScene.LIBRARY, pageSceneFor(Routes.LIBRARY_COLLECTION_DETAIL))
        // "lost" is the card page for reporting a lost card, not a lost-and-found page.
        assertEquals(PageScene.SERVICES, pageSceneFor(Routes.LOST))
    }
}
