package cn.gdeiassistant.ui.home

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class HomeEntryFilterTest {

    private val entries = listOf(
        HomeEntry("schedule", "课表", "查看本周课程", HomeEntryCategory.STUDY),
        HomeEntry("grade", "成绩查询", "查看学期成绩", HomeEntryCategory.STUDY),
        HomeEntry("delivery", "快递代取", "发布与接单", HomeEntryCategory.LIFE),
        HomeEntry("yellow_page", "校园黄页", "查询校园部门联系方式", HomeEntryCategory.LIFE),
        HomeEntry("topic", "话题", "校园讨论", HomeEntryCategory.SOCIAL)
    )

    @Test
    fun allKeepsAllThreeGroupsInCatalogOrder() {
        assertEquals(entries, filterHomeEntries(entries, HomeEntryCategory.ALL, ""))
    }

    @Test
    fun categoryTabsKeepOnlyTheirGroup() {
        assertEquals(
            listOf("schedule", "grade"),
            filterHomeEntries(entries, HomeEntryCategory.STUDY, "").map { it.route }
        )
        assertEquals(
            listOf("delivery", "yellow_page"),
            filterHomeEntries(entries, HomeEntryCategory.LIFE, "").map { it.route }
        )
        assertEquals(
            listOf("topic"),
            filterHomeEntries(entries, HomeEntryCategory.SOCIAL, "").map { it.route }
        )
    }

    @Test
    fun searchMatchesTitleAndDescriptionIgnoringCaseAndSurroundingSpace() {
        assertEquals(
            listOf("grade"),
            filterHomeEntries(entries, HomeEntryCategory.ALL, "  成绩 ").map { it.route }
        )
        assertEquals(
            listOf("schedule", "grade"),
            filterHomeEntries(entries, HomeEntryCategory.ALL, "看").map { it.route }
        )
        assertTrue(filterHomeEntries(entries, HomeEntryCategory.ALL, "不存在").isEmpty())
    }

    @Test
    fun searchAndCategoryCombine() {
        assertEquals(
            listOf("topic"),
            filterHomeEntries(entries, HomeEntryCategory.SOCIAL, "讨论").map { it.route }
        )
        assertTrue(filterHomeEntries(entries, HomeEntryCategory.STUDY, "快递").isEmpty())
        assertTrue(filterHomeEntries(entries, HomeEntryCategory.LIFE, "讨论").isEmpty())
    }

    @Test
    fun groupHomeEntriesPreservesRenderedV4OrderAndOmitsEmptySections() {
        val shuffled = listOf(
            entries[4], // SOCIAL
            entries[2], // LIFE
            entries[0], // STUDY
            entries[3], // LIFE
            entries[1]  // STUDY
        )
        val sections = groupHomeEntries(shuffled, HomeEntryCategory.ALL, "")
        assertEquals(
            listOf(HomeEntryCategory.STUDY, HomeEntryCategory.LIFE, HomeEntryCategory.SOCIAL),
            sections.map { it.category }
        )
        assertEquals(listOf("schedule", "grade"), sections[0].entries.map { it.route })
        assertEquals(listOf("delivery", "yellow_page"), sections[1].entries.map { it.route })
        assertEquals(listOf("topic"), sections[2].entries.map { it.route })

        val lifeOnly = groupHomeEntries(shuffled, HomeEntryCategory.LIFE, "联系")
        assertEquals(listOf(HomeEntryCategory.LIFE), lifeOnly.map { it.category })
        assertEquals(listOf("yellow_page"), lifeOnly[0].entries.map { it.route })
    }

    @Test
    fun entriesOutsideTheThreeGroupsFormATailSectionInBrowseAndSearch() {
        val other = HomeEntry("misc", "杂项工具", "其他入口", HomeEntryCategory.ALL)
        val withOther = entries + other

        val sections = groupHomeEntries(withOther, HomeEntryCategory.ALL, "")
        assertEquals(
            listOf(
                HomeEntryCategory.STUDY,
                HomeEntryCategory.LIFE,
                HomeEntryCategory.SOCIAL,
                HomeEntryCategory.ALL
            ),
            sections.map { it.category }
        )
        assertEquals(listOf("misc"), sections.last().entries.map { it.route })

        val searched = groupHomeEntries(withOther, HomeEntryCategory.ALL, "杂项")
        assertEquals(listOf(HomeEntryCategory.ALL), searched.map { it.category })
        assertEquals(listOf("misc"), searched[0].entries.map { it.route })

        // A group tab never shows the tail section.
        assertEquals(
            listOf(HomeEntryCategory.STUDY),
            groupHomeEntries(withOther, HomeEntryCategory.STUDY, "").map { it.category }
        )
    }
}
