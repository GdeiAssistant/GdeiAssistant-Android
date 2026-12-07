package cn.gdeiassistant.ui.datacenter

import cn.gdeiassistant.model.YellowPageCategory
import cn.gdeiassistant.model.YellowPageEntry
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class YellowPageFilterTest {

    private val registryOffice = YellowPageEntry(
        id = "yp-1",
        section = "教务处",
        campus = "海珠校区",
        majorPhone = "020-34113200",
        minorPhone = "3201",
        address = "行政楼 201",
        email = "jwc@gdei.edu.cn",
        website = "jwc.gdei.edu.cn"
    )
    private val clinic = YellowPageEntry(
        id = "yp-2",
        section = "校医院",
        campus = "花都校区",
        majorPhone = "020-36967120",
        minorPhone = "",
        address = "学生生活区 1 楼",
        email = "clinic@gdei.edu.cn",
        website = ""
    )
    private val categories = listOf(
        YellowPageCategory(id = "cat-study", name = "教务部门", items = listOf(registryOffice)),
        YellowPageCategory(id = "cat-life", name = "生活保障", items = listOf(clinic))
    )

    @Test
    fun blankQueryReturnsSelectedCategoryOrFirstFallback() {
        assertEquals(
            listOf(clinic),
            filterYellowPageEntries(categories, selectedCategoryId = "cat-life", query = "   ")
        )
        assertEquals(
            listOf(registryOffice),
            filterYellowPageEntries(categories, selectedCategoryId = "unknown", query = "")
        )
    }

    @Test
    fun nonBlankQueryMatchesAcrossAllCategoriesBySectionCampusPhoneAndEmail() {
        assertEquals(
            listOf(clinic),
            filterYellowPageEntries(categories, selectedCategoryId = "cat-study", query = "医院")
        )
        assertEquals(
            listOf(clinic),
            filterYellowPageEntries(categories, selectedCategoryId = "cat-study", query = "花都")
        )
        assertEquals(
            listOf(registryOffice),
            filterYellowPageEntries(categories, selectedCategoryId = "cat-life", query = "海珠校区")
        )
        assertEquals(
            listOf(clinic),
            filterYellowPageEntries(categories, selectedCategoryId = "cat-study", query = "36967120")
        )
        assertEquals(
            listOf(registryOffice),
            filterYellowPageEntries(categories, selectedCategoryId = "cat-life", query = "JWC@GDEI")
        )
        assertTrue(
            filterYellowPageEntries(categories, selectedCategoryId = "cat-study", query = "不存在").isEmpty()
        )
    }

    @Test
    fun duplicateIdsAcrossCategoriesAreDeduplicatedDuringSearch() {
        val duplicated = listOf(
            YellowPageCategory(id = "c1", name = "A", items = listOf(registryOffice)),
            YellowPageCategory(id = "c2", name = "B", items = listOf(registryOffice, clinic))
        )
        assertEquals(
            listOf(registryOffice),
            filterYellowPageEntries(duplicated, selectedCategoryId = "c1", query = "教务")
        )
    }
}
