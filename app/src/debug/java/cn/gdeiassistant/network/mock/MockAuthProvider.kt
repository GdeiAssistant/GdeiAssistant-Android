package cn.gdeiassistant.network.mock

import cn.gdeiassistant.model.SchoolDto
import cn.gdeiassistant.model.SessionSchool
import cn.gdeiassistant.network.mock.MockUtils.getString
import cn.gdeiassistant.network.mock.MockUtils.jsonObjectBody
import cn.gdeiassistant.network.mock.MockUtils.localizedText
import cn.gdeiassistant.network.mock.MockUtils.requestLocale
import okhttp3.Request

object MockAuthProvider {
    const val SCHOOL_ID = "example"
    const val SCHOOL_USERNAME = "examplelearner"

    @Volatile
    var includeExperimentalSchool = true

    fun mockSchools(request: Request): String {
        val locale = request.requestLocale()
        val schools = buildList {
            add(
                SchoolDto(
                    SessionSchool.DEFAULT_ID,
                    localizedText(locale, "广东第二师范学院", "GDEI", "廣東第二師範學院", "広東第二師範学院", "광둥 제2사범대학"),
                    listOf("academic", "card"), isDefault = true
                )
            )
            if (includeExperimentalSchool) {
                add(
                    SchoolDto(
                        SCHOOL_ID,
                        localizedText(locale, "示例学院", "Example College", "示例學院", "サンプル大学", "예시 대학교"),
                        listOf("academic"), experimental = true
                    )
                )
            }
        }
        return MockUtils.successDataJson(schools)
    }

    fun mockLogin(request: Request): String = loginResult(request).body

    fun loginResult(request: Request): MockSocialRouteResult {
        val body = request.jsonObjectBody()
        val username = body?.getString("username")
        val school = body?.getString("schoolId")
        if (school != null && (school != SCHOOL_ID || !includeExperimentalSchool)) {
            return MockSocialRouteResult(400, """{"success":false,"code":400,"errorCode":"SCHOOL_NOT_AVAILABLE"}""")
        }
        if ((school == SCHOOL_ID) != (username == SCHOOL_USERNAME)) {
            val message = localizedText(
                request.requestLocale(), "请检查学校和账号", "Check the school and account",
                "請檢查學校和帳號", "学校とアカウントを確認してください", "학교와 계정을 확인해 주세요"
            )
            return MockSocialRouteResult(401, """{"success":false,"code":40017,"message":"$message"}""")
        }
        MockCampusCredentialProvider.resetForLogin(request)
        val token = MockAllWeeksSchedule.tokenFor(if (school == SCHOOL_ID) MockAllWeeksSchedule.USERNAME else username)
            ?: "mock_jwt_${System.currentTimeMillis()}"
        return MockSocialRouteResult(200, MockUtils.successDataJson(mapOf("token" to token), "success"))
    }
}
