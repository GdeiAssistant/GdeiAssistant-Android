package cn.gdeiassistant.network

import cn.gdeiassistant.network.mock.MockAcademicProvider
import cn.gdeiassistant.network.mock.MockAllWeeksSchedule
import cn.gdeiassistant.network.mock.MockAuthProvider
import com.google.gson.Gson
import com.google.gson.JsonObject
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class MockAllWeeksScheduleTest {

    private val gson = Gson()

    private fun login(username: String): String {
        val body = """{"username":"$username","password":"synthetic"}""".toRequestBody("application/json".toMediaType())
        val json = MockAuthProvider.mockLogin(Request.Builder().url("https://mock/api/auth/login").post(body).build())
        return gson.fromJson(json, JsonObject::class.java).getAsJsonObject("data").get("token").asString
    }

    private fun schedule(token: String, query: String = ""): JsonObject {
        val request = Request.Builder().url("https://mock/api/schedule$query").header("token", token).get().build()
        return gson.fromJson(MockAcademicProvider.mockSchedule(request), JsonObject::class.java).getAsJsonObject("data")
    }

    private fun JsonObject.courseIds(): List<String> =
        getAsJsonArray("scheduleList").map { it.asJsonObject.get("id").asString }

    @Test
    fun syntheticAccountGetsEveryCourseWithWeekZero() {
        val data = schedule(login(MockAllWeeksSchedule.USERNAME))
        assertEquals(0, data.get("week").asInt)
        assertEquals(listOf("w1", "w2", "w3", "w4", "w5"), data.courseIds())
    }

    @Test
    fun syntheticAccountExplicitWeekReturnsThatWeekOnly() {
        val data = schedule(login(MockAllWeeksSchedule.USERNAME), "?week=3")
        assertEquals(3, data.get("week").asInt)
        assertEquals(listOf("w1", "w2", "w4"), data.courseIds())
    }

    @Test
    fun defaultAccountKeepsAConcreteWeek() {
        val token = login("gdeiassistant")
        assertFalse(token.contains(MockAllWeeksSchedule.USERNAME))
        val data = schedule(token)
        assertEquals(1, data.get("week").asInt)
        assertTrue(data.courseIds().isNotEmpty())
    }
}
