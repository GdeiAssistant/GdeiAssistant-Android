package cn.gdeiassistant.network.mock

import cn.gdeiassistant.network.mock.MockUtils.getString
import cn.gdeiassistant.network.mock.MockUtils.jsonObjectBody
import okhttp3.Request

object MockAuthProvider {

    fun mockLogin(request: Request): String {
        MockCampusCredentialProvider.resetForLogin(request)
        val token = MockAllWeeksSchedule.tokenFor(request.jsonObjectBody()?.getString("username"))
            ?: "mock_jwt_${System.currentTimeMillis()}"
        return """
            {"success":true,"code":200,"message":"success","data":{
                "token":"$token"
            }}
        """.trimIndent()
    }
}
