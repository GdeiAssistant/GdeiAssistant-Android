package cn.gdeiassistant.ui.home

import cn.gdeiassistant.ui.navigation.AppFeatureGroup
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class HomeEntryFilterTest {

    private val entries = listOf(
        HomeEntry("topic", "话题", "校园讨论", AppFeatureGroup.SOCIAL),
        HomeEntry("delivery", "快递代取", "发布与接单", AppFeatureGroup.LIFE),
        HomeEntry("schedule", "课表", "查看本周课程", AppFeatureGroup.STUDY),
        HomeEntry("yellow_page", "校园黄页", "查询校园部门联系方式", AppFeatureGroup.LIFE),
        HomeEntry("grade", "成绩查询 Grades", "查看学期成绩", AppFeatureGroup.STUDY)
    )

    private fun routes(query: String) =
        groupHomeEntries(entries, query).flatMap { section -> section.entries.map { it.route } }

    @Test
    fun emptyQueryKeepsEveryEntryInGroupOrder() {
        val sections = groupHomeEntries(entries, "")
        assertEquals(AppFeatureGroup.entries.toList(), sections.map { it.group })
        assertEquals(listOf("schedule", "grade", "delivery", "yellow_page", "topic"), routes(" "))
    }

    @Test
    fun searchMatchesTitleAndDescriptionIgnoringCaseAndSurroundingSpace() {
        assertEquals(listOf("grade"), routes("  gRADES "))
        assertEquals(listOf("schedule", "grade"), routes("看"))
        assertTrue(routes("不存在").isEmpty())
    }

    @Test
    fun groupsWithoutAMatchAreOmitted() {
        assertEquals(listOf(AppFeatureGroup.LIFE), groupHomeEntries(entries, "联系").map { it.group })
    }
}
