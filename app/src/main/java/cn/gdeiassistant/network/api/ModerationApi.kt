package cn.gdeiassistant.network.api

import cn.gdeiassistant.model.JsonResult
import retrofit2.http.Body
import retrofit2.http.POST

interface ModerationApi {

    @POST("api/moderation/report")
    suspend fun report(@Body body: ReportRequest): JsonResult
}

data class ReportRequest(
    val module: String,
    val targetId: String,
    val reason: String,
    val detail: String
)
