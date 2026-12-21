package cn.gdeiassistant.network.api

import cn.gdeiassistant.model.DataJsonResult
import cn.gdeiassistant.model.LoginRequest
import cn.gdeiassistant.model.SchoolDto
import cn.gdeiassistant.model.UserLoginResult
import retrofit2.http.Body
import retrofit2.http.GET
import retrofit2.http.POST

/**
 * 公开的学校目录和登录接口。
 */
interface AuthApi {

    @GET("api/schools")
    suspend fun schools(): DataJsonResult<List<SchoolDto?>>

    @POST("api/auth/login")
    suspend fun login(
        @Body body: LoginRequest
    ): DataJsonResult<UserLoginResult>
}
