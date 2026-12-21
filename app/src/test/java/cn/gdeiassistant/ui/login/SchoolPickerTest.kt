package cn.gdeiassistant.ui.login

import cn.gdeiassistant.model.SchoolDto
import cn.gdeiassistant.model.normalizeSchools
import cn.gdeiassistant.network.AppException
import java.net.SocketTimeoutException
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class SchoolPickerTest {
    private val default = SchoolDto("gdei", "Default", isDefault = true)
    private val other = SchoolDto("other", " Other ", listOf("academic", null), experimental = true)

    @Test
    fun missingDefaultDemoDuplicatesAndBlanksCannotEnablePicker() {
        val state = LoginUiState()
        assertFalse(state.withCatalogue(emptyList()).showSchoolPicker)
        assertFalse(state.withCatalogue(normalizeSchools(listOf(other))).showSchoolPicker)
        val rows = listOf(null, default, default, SchoolDto("demo"), SchoolDto(" "), SchoolDto())
        assertFalse(state.withCatalogue(normalizeSchools(rows)).showSchoolPicker)
    }

    @Test
    fun defaultWinsRegardlessOfOrderAndRefreshNeverSilentlyChoosesAnotherSchool() {
        val list = normalizeSchools(listOf(other, default, other))
        assertEquals(2, list.size)
        assertEquals("Other", list.first().name)
        assertEquals(setOf("academic"), list.first().school.capabilities)
        assertTrue(list.first().experimental)
        val state = LoginUiState().withCatalogue(list)
        assertTrue(state.showSchoolPicker)
        assertEquals("gdei", state.selectedId)
        val rejected = state.copy(selectedId = null, schoolRejected = true)
        assertEquals(rejected, rejected.withCatalogue(emptyList()))
        assertEquals(null, rejected.withCatalogue(list).selectedId)
        assertFalse(rejected.withCatalogue(list.takeLast(1)).showSchoolPicker)
    }

    @Test
    fun loginServiceFailuresFollowTheWebClassification() {
        listOf(408, 500, 503, 599, 50001, 50301).forEach { assertTrue(AppException("busy", it).isLoginServiceFailure()) }
        listOf(400, 401, 429, 40017).forEach { assertFalse(AppException("invalid", it).isLoginServiceFailure()) }
        assertFalse(AppException("limit", 500, "LOGIN_THROTTLED").isLoginServiceFailure())
        assertTrue(SocketTimeoutException().isLoginServiceFailure())
    }
}
