package cn.gdeiassistant.data

import android.content.Context
import cn.gdeiassistant.R
import cn.gdeiassistant.model.Schedule
import cn.gdeiassistant.model.ScheduleQueryResult
import cn.gdeiassistant.model.SectionTimesResult
import cn.gdeiassistant.network.api.ScheduleApi
import cn.gdeiassistant.network.safeApiCall
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.time.Clock
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.temporal.TemporalAdjusters
import javax.inject.Inject
import javax.inject.Singleton

/** The courses that fall on today plus the server-confirmed current teaching week. */
data class TodayScheduleSnapshot(
    val courses: List<Schedule>,
    val week: Int,
    /** Beijing Monday of the week that was current when this snapshot was fetched. */
    val weekMonday: LocalDate? = null,
    /** Beijing calendar date for which [courses] were selected. */
    val date: LocalDate? = null,
    /** Full timetable response from the server, used to re-select courses on a same-week date change. */
    val rawSchedule: ScheduleQueryResult? = null
)

@Singleton
class ScheduleRepository @Inject constructor(
    @ApplicationContext private val context: Context,
    private val scheduleApi: ScheduleApi,
    private val sessionManager: SessionManager
) {

    private val sectionTimesLock = Any()
    private var cachedSectionTimesToken: String? = null
    private var cachedSectionTimes: SectionTimesResult? = null

    suspend fun loadSchedule(week: Int? = null): Result<ScheduleQueryResult?> = withContext(Dispatchers.IO) {
        val token = sessionManager.currentToken()
        if (token.isNullOrBlank()) {
            return@withContext Result.failure(IllegalStateException(context.getString(R.string.common_login_required)))
        }
        safeApiCall { scheduleApi.querySchedule(token = token, week = week) }
    }

    /**
     * Loads class period wall-clock times (`GET /api/schedule/section-times`) and caches a
     * successful response for the current session token.
     */
    suspend fun loadSectionTimes(): Result<SectionTimesResult?> = withContext(Dispatchers.IO) {
        val token = sessionManager.currentToken()
        if (token.isNullOrBlank()) {
            return@withContext Result.failure(IllegalStateException(context.getString(R.string.common_login_required)))
        }
        synchronized(sectionTimesLock) {
            if (cachedSectionTimesToken == token && cachedSectionTimes != null) {
                return@withContext Result.success(cachedSectionTimes)
            }
        }
        val result = safeApiCall { scheduleApi.querySectionTimes(token = token) }
        result.getOrNull()?.let { times ->
            synchronized(sectionTimesLock) {
                if (sessionManager.currentToken() == token) {
                    cachedSectionTimesToken = token
                    cachedSectionTimes = times
                }
            }
        }
        result
    }

    /**
     * Courses for [requestDate] (captured before the network call starts) and the week the server
     * says is current. The week is needed by the home teaching-week ruler and by the timetable's
     * seven-day strip; an unknown week is a failure so the UI never invents dates or a "today"
     * highlight.
     */
    suspend fun loadTodayScheduleSnapshot(
        requestDate: LocalDate = LocalDate.now(Clock.system(CampusZone))
    ): Result<TodayScheduleSnapshot> = withContext(Dispatchers.IO) {
        loadSchedule(null).fold(
            onSuccess = { result ->
                val week = result?.week?.takeIf { it > 0 }
                val today = selectScheduleForDate(result, requestDate)
                if (week == null || today == null) {
                    Result.failure(IllegalStateException(context.getString(R.string.service_unavailable)))
                } else {
                    val weekMonday = requestDate
                        .with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY))
                    Result.success(
                        TodayScheduleSnapshot(
                            courses = today,
                            week = week,
                            weekMonday = weekMonday,
                            date = requestDate,
                            rawSchedule = result
                        )
                    )
                }
            },
            onFailure = { e -> Result.failure(e) }
        )
    }
}
