package cn.gdeiassistant.data

import android.content.Context
import cn.gdeiassistant.R
import cn.gdeiassistant.model.Schedule
import cn.gdeiassistant.model.ScheduleQueryResult
import cn.gdeiassistant.network.api.ScheduleApi
import cn.gdeiassistant.network.safeApiCall
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import javax.inject.Inject
import javax.inject.Singleton

/** The courses that fall on today plus the server-confirmed current teaching week. */
data class TodayScheduleSnapshot(
    val courses: List<Schedule>,
    val week: Int
)

@Singleton
class ScheduleRepository @Inject constructor(
    @ApplicationContext private val context: Context,
    private val scheduleApi: ScheduleApi,
    private val sessionManager: SessionManager
) {

    suspend fun loadSchedule(week: Int? = null): Result<ScheduleQueryResult?> = withContext(Dispatchers.IO) {
        val token = sessionManager.currentToken()
        if (token.isNullOrBlank()) {
            return@withContext Result.failure(IllegalStateException(context.getString(R.string.common_login_required)))
        }
        safeApiCall { scheduleApi.querySchedule(token = token, week = week) }
    }

    /**
     * Today's courses and the week the server says is current. The week is needed by the home
     * teaching-week ruler and by the timetable's seven-day strip; an unknown week is a failure so
     * the UI never invents dates or a "today" highlight.
     */
    suspend fun loadTodayScheduleSnapshot(): Result<TodayScheduleSnapshot> = withContext(Dispatchers.IO) {
        loadSchedule(null).fold(
            onSuccess = { result ->
                val week = result?.week?.takeIf { it > 0 }
                val today = selectTodaySchedule(result)
                if (week == null || today == null) {
                    Result.failure(IllegalStateException(context.getString(R.string.service_unavailable)))
                } else {
                    Result.success(TodayScheduleSnapshot(courses = today, week = week))
                }
            },
            onFailure = { e -> Result.failure(e) }
        )
    }

    suspend fun loadTodaySchedule(): Result<List<Schedule>> =
        loadTodayScheduleSnapshot().map { it.courses }
}
