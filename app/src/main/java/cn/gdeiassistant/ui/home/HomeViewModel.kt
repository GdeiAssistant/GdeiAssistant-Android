package cn.gdeiassistant.ui.home

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import cn.gdeiassistant.data.AnnouncementRepository
import cn.gdeiassistant.data.CardRepository
import cn.gdeiassistant.data.DeliveryRepository
import cn.gdeiassistant.data.MessagesRepository
import cn.gdeiassistant.data.ProfileRepository
import cn.gdeiassistant.data.ScheduleRepository
import cn.gdeiassistant.data.SessionManager
import cn.gdeiassistant.data.TodayScheduleSnapshot
import cn.gdeiassistant.data.selectScheduleForDate
import cn.gdeiassistant.model.AnnouncementItem
import cn.gdeiassistant.model.CardInfo
import cn.gdeiassistant.model.Schedule
import cn.gdeiassistant.model.ScheduleQueryResult
import cn.gdeiassistant.ui.schedule.presentation.campusToday
import cn.gdeiassistant.ui.schedule.presentation.isDateInWeek
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.Job
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.time.LocalDate
import javax.inject.Inject

data class HomeUiState(
    val displayName: String? = null,
    val isLoading: Boolean = false,
    val todayCourses: List<Schedule> = emptyList(),
    /** Server-confirmed current teaching week; null hides the ruler and all week dates. */
    val currentWeek: Int? = null,
    /** Beijing Monday recorded when [currentWeek] was fetched; gates stale week display. */
    val weekMonday: LocalDate? = null,
    val maxWeeks: Int = HomeWeekRulerSlots,
    val scheduleError: String? = null,
    val cardInfo: CardInfo? = null,
    val cardError: String? = null,
    val notices: List<AnnouncementItem> = emptyList(),
    val noticeError: String? = null,
    /** Checklist sources; null means unavailable, so the row is hidden instead of shown as zero. */
    val deliverySummary: HomeDeliverySummary? = null,
    val deliveryPending: Int? = null,
    val interactionUnread: Int? = null,
    val serviceUnread: Int? = null,
    val announcementUnread: Int? = null
)

@HiltViewModel
class HomeViewModel @Inject constructor(
    private val scheduleRepository: ScheduleRepository,
    private val cardRepository: CardRepository,
    private val announcementRepository: AnnouncementRepository,
    private val messagesRepository: MessagesRepository,
    private val deliveryRepository: DeliveryRepository,
    private val profileRepository: ProfileRepository,
    sessionManager: SessionManager
) : ViewModel() {

    private val _state = MutableStateFlow(
        HomeUiState(
            displayName = sessionManager.currentUsername()?.trim()?.takeIf(String::isNotBlank),
            isLoading = true
        )
    )
    val state: StateFlow<HomeUiState> = _state.asStateFlow()

    private data class ChecklistSnapshot(
        val deliverySummary: HomeDeliverySummary?,
        val interactionUnread: Int?,
        val serviceUnread: Int?,
        val announcementUnread: Int?
    )

    private var fullRefreshJob: Job? = null
    private var checklistRefreshJob: Job? = null
    private var scheduleRefreshJob: Job? = null
    private var checklistGeneration: Long = 0L
    private var pendingChecklistRefresh: Boolean = false
    private var initialResumeConsumed: Boolean = false
    private var scheduleSnapshotDate: LocalDate? = null
    private var lastScheduleLoadDate: LocalDate? = null
    private var cachedScheduleResult: ScheduleQueryResult? = null

    init {
        refresh()
    }

    fun refresh() {
        if (fullRefreshJob?.isActive == true) return
        checklistRefreshJob?.cancel()
        scheduleRefreshJob?.cancel()
        pendingChecklistRefresh = false
        val checklistGen = ++checklistGeneration
        fullRefreshJob = viewModelScope.launch {
            _state.update { it.copy(isLoading = true) }

            val todayScheduleDeferred = async { scheduleRepository.loadTodayScheduleSnapshot() }
            val cardDeferred = async { loadCardInfo() }
            val noticeDeferred = async { announcementRepository.getAnnouncements(limit = 5) }
            val profileDeferred = async { profileRepository.getProfile() }
            val checklistDeferred = async { loadChecklistSnapshot() }

            val todayResult = todayScheduleDeferred.await()
            val cardResult = cardDeferred.await()
            val noticeResult = noticeDeferred.await()
            val profileResult = profileDeferred.await()
            val checklist = checklistDeferred.await()

            val todaySnapshot = todayResult.getOrNull()
            val todayList = todaySnapshot?.courses.orEmpty().sortedBy { it.position ?: Int.MAX_VALUE }
            recordScheduleSnapshot(todaySnapshot)

            val nickname = profileResult.getOrNull()?.nickname?.takeIf { it.isNotBlank() }
                ?: _state.value.displayName

            val shouldRefreshChecklistAfter = pendingChecklistRefresh
            _state.update { current ->
                val applyChecklist = checklistGen == checklistGeneration && !shouldRefreshChecklistAfter
                current.copy(
                    isLoading = false,
                    displayName = nickname,
                    todayCourses = todayList,
                    currentWeek = todaySnapshot?.week,
                    weekMonday = todaySnapshot?.weekMonday,
                    scheduleError = todayResult.exceptionOrNull()?.let { error -> error.message.orEmpty() },
                    cardInfo = cardResult.getOrNull(),
                    cardError = cardResult.exceptionOrNull()?.message,
                    notices = noticeResult.getOrNull().orEmpty(),
                    noticeError = noticeResult.exceptionOrNull()?.message,
                    deliverySummary = if (applyChecklist) checklist.deliverySummary else current.deliverySummary,
                    deliveryPending = if (applyChecklist) checklist.deliverySummary?.total else current.deliveryPending,
                    interactionUnread = if (applyChecklist) checklist.interactionUnread else current.interactionUnread,
                    serviceUnread = if (applyChecklist) checklist.serviceUnread else current.serviceUnread,
                    announcementUnread = if (applyChecklist) checklist.announcementUnread else current.announcementUnread
                )
            }
            if (shouldRefreshChecklistAfter) {
                pendingChecklistRefresh = false
                startChecklistRefresh()
            }
        }
    }

    /**
     * Called when the home screen resumes: re-selects or reloads today's schedule if the Beijing
     * date changed while the process stayed alive, and refreshes the checklist sources.
     */
    fun onHomeResumed(today: LocalDate = campusToday()) {
        if (!initialResumeConsumed) {
            initialResumeConsumed = true
            syncScheduleForDate(today)
            return
        }
        syncScheduleForDate(today)
        refreshChecklist()
    }

    /**
     * Keeps today's courses aligned with [today] (Beijing date) across midnight. Within the same
     * teaching week, re-selects locally from the cached timetable; when the week changed (or no
     * cached weekly timetable is available), fetches a fresh snapshot from the server.
     */
    fun syncScheduleForDate(today: LocalDate = campusToday()) {
        if (fullRefreshJob?.isActive == true) return
        if (scheduleSnapshotDate == today) return
        if (scheduleSnapshotDate == null && lastScheduleLoadDate == today) return

        val cached = cachedScheduleResult
        if (isDateInWeek(today, _state.value.weekMonday) && cached != null) {
            val reselected = selectScheduleForDate(cached, today)
            if (reselected != null) {
                scheduleRefreshJob?.cancel()
                scheduleSnapshotDate = today
                lastScheduleLoadDate = today
                _state.update {
                    it.copy(
                        todayCourses = reselected.sortedBy { course -> course.position ?: Int.MAX_VALUE },
                        scheduleError = null
                    )
                }
                return
            }
        }
        refreshTodaySchedule(today)
    }

    private fun refreshTodaySchedule(today: LocalDate) {
        scheduleRefreshJob?.cancel()
        scheduleRefreshJob = viewModelScope.launch {
            val todayResult = scheduleRepository.loadTodayScheduleSnapshot()
            val todaySnapshot = todayResult.getOrNull()
            val todayList = todaySnapshot?.courses.orEmpty().sortedBy { it.position ?: Int.MAX_VALUE }
            recordScheduleSnapshot(todaySnapshot, fallbackDate = today)
            _state.update {
                it.copy(
                    todayCourses = todayList,
                    currentWeek = todaySnapshot?.week,
                    weekMonday = todaySnapshot?.weekMonday,
                    scheduleError = todayResult.exceptionOrNull()?.let { error -> error.message.orEmpty() }
                )
            }
        }
    }

    private fun recordScheduleSnapshot(
        snapshot: TodayScheduleSnapshot?,
        fallbackDate: LocalDate = campusToday()
    ) {
        if (snapshot != null) {
            val recordedDate = snapshot.date ?: fallbackDate
            scheduleSnapshotDate = recordedDate
            lastScheduleLoadDate = recordedDate
            cachedScheduleResult = snapshot.rawSchedule
        } else {
            scheduleSnapshotDate = null
            lastScheduleLoadDate = fallbackDate
            cachedScheduleResult = null
        }
    }

    /**
     * Refreshes the home checklist sources without showing the full-screen loading shimmer.
     * Cancels any stale in-flight checklist load so the latest server state wins; if a full
     * refresh is currently running, queues a follow-up checklist load immediately after it finishes.
     */
    fun refreshChecklist() {
        if (fullRefreshJob?.isActive == true) {
            pendingChecklistRefresh = true
            return
        }
        startChecklistRefresh()
    }

    private fun startChecklistRefresh() {
        checklistRefreshJob?.cancel()
        val gen = ++checklistGeneration
        checklistRefreshJob = viewModelScope.launch {
            val checklist = loadChecklistSnapshot()
            if (gen != checklistGeneration) return@launch
            _state.update {
                it.copy(
                    deliverySummary = checklist.deliverySummary,
                    deliveryPending = checklist.deliverySummary?.total,
                    interactionUnread = checklist.interactionUnread,
                    serviceUnread = checklist.serviceUnread,
                    announcementUnread = checklist.announcementUnread
                )
            }
        }
    }

    private suspend fun loadChecklistSnapshot(): ChecklistSnapshot = coroutineScope {
        val messageCategoriesDeferred = async { messagesRepository.getCategoryUnreadCounts() }
        val interactionUnreadDeferred = async { messagesRepository.getUnreadCount() }
        val announcementUnreadDeferred = async { announcementRepository.getUnreadCount() }
        val deliveryDeferred = async { deliveryRepository.getMine() }

        val messageCategories = messageCategoriesDeferred.await().getOrNull()
        val interactionUnread = messageCategories?.interaction
            ?: interactionUnreadDeferred.await().getOrNull()
        val serviceUnread = messageCategories?.service
        val announcementUnread = announcementUnreadDeferred.await().getOrNull()
        val deliverySummary = deliveryDeferred.await().getOrNull()?.let(::summarizePendingDelivery)

        ChecklistSnapshot(
            deliverySummary = deliverySummary,
            interactionUnread = interactionUnread,
            serviceUnread = serviceUnread,
            announcementUnread = announcementUnread
        )
    }

    private suspend fun loadCardInfo(): Result<CardInfo?> {
        return cardRepository.getCardInfo()
    }
}
