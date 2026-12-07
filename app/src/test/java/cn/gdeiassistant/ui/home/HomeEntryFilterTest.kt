package cn.gdeiassistant.ui.home

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class HomeEntryFilterTest {

    private val entries = listOf(
        HomeEntry("grade", "成绩查询", "查看学期成绩", HomeEntryCategory.SERVICE),
        HomeEntry("schedule", "课表", "查看本周课程", HomeEntryCategory.SERVICE),
        HomeEntry("delivery", "快递代取", "发布与接单", HomeEntryCategory.LIFE),
        HomeEntry("topic", "话题", "校园讨论", HomeEntryCategory.LIFE)
    )

    @Test
    fun allKeepsBothGroupsInCatalogOrder() {
        assertEquals(entries, filterHomeEntries(entries, HomeEntryCategory.ALL, ""))
    }

    @Test
    fun categoryTabsKeepOnlyTheirGroup() {
        assertEquals(
            listOf("grade", "schedule"),
            filterHomeEntries(entries, HomeEntryCategory.SERVICE, "").map { it.route }
        )
        assertEquals(
            listOf("delivery", "topic"),
            filterHomeEntries(entries, HomeEntryCategory.LIFE, "").map { it.route }
        )
    }

    @Test
    fun searchMatchesTitleAndDescriptionIgnoringCaseAndSurroundingSpace() {
        assertEquals(
            listOf("grade"),
            filterHomeEntries(entries, HomeEntryCategory.ALL, "  成绩 ").map { it.route }
        )
        assertEquals(
            listOf("grade", "schedule"),
            filterHomeEntries(entries, HomeEntryCategory.ALL, "看").map { it.route }
        )
        assertTrue(filterHomeEntries(entries, HomeEntryCategory.ALL, "不存在").isEmpty())
    }

    @Test
    fun searchAndCategoryCombine() {
        assertEquals(
            listOf("topic"),
            filterHomeEntries(entries, HomeEntryCategory.LIFE, "讨论").map { it.route }
        )
        assertTrue(filterHomeEntries(entries, HomeEntryCategory.SERVICE, "快递").isEmpty())
    }
}
