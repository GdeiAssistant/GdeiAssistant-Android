package cn.gdeiassistant.network.api

import cn.gdeiassistant.model.DataJsonResult
import retrofit2.http.GET
import retrofit2.http.Path

interface AnnouncementApi {

    @GET("api/information/announcement/start/{start}/size/{size}")
    suspend fun queryAnnouncementPage(
        @Path("start") start: Int,
        @Path("size") size: Int
    ): DataJsonResult<List<AnnouncementDto>>

    @GET("api/information/announcement/{id}")
    suspend fun queryAnnouncementDetail(
        @Path("id") id: String
    ): DataJsonResult<AnnouncementDto>

    /** Number of announcements this account has not read yet. */
    @GET("api/information/announcement/unread")
    suspend fun getUnreadCount(): DataJsonResult<Int>

    @GET("api/information/overview")
    suspend fun getInformation(): DataJsonResult<InformationDto>
}

data class AnnouncementDto(
    val id: String? = null,
    val title: String? = null,
    val content: String? = null,
    val publishTime: String? = null
)

data class InformationDto(
    val notice: AnnouncementDto? = null,
    val notices: List<AnnouncementDto>? = null,
    val festival: FestivalDto? = null
)

data class FestivalDto(
    val name: String? = null,
    val description: List<String>? = null
)
