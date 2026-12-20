package cn.gdeiassistant.ui.home

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import cn.gdeiassistant.data.AnnouncementRepository
import cn.gdeiassistant.data.CardRepository
import cn.gdeiassistant.data.CurrentWeekUnknownException
import cn.gdeiassistant.data.DeliveryRepository
import cn.gdeiassistant.data.MessagesRepository
import cn.gdeiassistant.data.ProfileRepository
import cn.gdeiassistant.data.ScheduleRepository
import cn.gdeiassistant.data.SessionManager
import cn.gdeiassistant.data.selectScheduleForDate
import cn.gdeiassistant.model.AnnouncementItem
import cn.gdeiassistant.model.CardInfo
import cn.gdeiassistant.model.Schedule
import cn.gdeiassistant.model.ScheduleQueryResult
import cn.gdeiassistant.model.SectionTimesResult
import cn.gdeiassistant.model.SessionSchool
import cn.gdeiassistant.network.isSchoolFeatureDisabled
import cn.gdeiassistant.ui.schedule.presentation.campusToday
import cn.gdeiassistant.ui.schedule.presentation.campusWeekMonday
import cn.gdeiassistant.ui.schedule.presentation.isDateInWeek
import dagger.hilt.android.lifecycle.HiltViewModel
import java.time.LocalDate
import javax.inject.Inject
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch

data class HomeUiState(
    val displayName: String? = null,
    val isLoading: Boolean = false,
    val isScheduleLoading: Boolean = false,
    val todayCourses: List<Schedule> = emptyList(),
    /** Beijing calendar date for which [todayCourses] were selected; null while loading or unavailable. */
    val scheduleDate: LocalDate? = null,
    /** Server-confirmed current teaching week; null hides the ruler and all week dates. */
    val currentWeek: Int? = null,
    /** Beijing Monday recorded when [currentWeek] was fetched; gates stale week display. */
    val weekMonday: LocalDate? = null,
    val maxWeeks: Int = HomeWeekRulerSlots,
    /** Genuine load failure for today's schedule; shown with Retry. */
    val scheduleError: String? = null,
    /**
     * The school has no current teaching week ([CurrentWeekUnknownException]), so today's classes
     * cannot be selected. Not an error: [scheduleError] stays null and retrying will not help.
     */
    val scheduleWeekUnknown: Boolean = false,
    val scheduleUnavailable: Boolean = false,
    val sectionTimes: SectionTimesResult? = null,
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
) {
    /** True only when [todayCourses] and [currentWeek] match [today]'s Beijing date and week. */
    fun isScheduleCurrentFor(today: LocalDate): Boolean =
        !isLoading &&
            !isScheduleLoading &&
            scheduleError == null &&
            !scheduleUnavailable && !scheduleWeekUnknown &&
            isDateInWeek(today, weekMonday) &&
            scheduleDate == today

    /** True while today's schedule is refreshing or has not yet caught up to [today]. */
    fun isScheduleLoadingFor(today: LocalDate): Boolean =
        isLoading || isScheduleLoading ||
            (scheduleError == null && !scheduleUnavailable && !scheduleWeekUnknown && !isScheduleCurrentFor(today))

    /** Course count for the greeting line, or null while loading, stale, or unavailable. */
    fun greetingCourseCountFor(today: LocalDate): Int? =
        if (isScheduleCurrentFor(today)) todayCourses.size else null
}

private fun Result<*>.isWeekUnknown(): Boolean = exceptionOrNull() is CurrentWeekUnknownException

/** Message for a genuine failure; null on success and when the week is merely unknown. */
private fun Result<*>.scheduleErrorMessage(): String? =
    exceptionOrNull()
        ?.takeUnless { it is CurrentWeekUnknownException || it.isSchoolFeatureDisabled() }
        ?.let { it.message.orEmpty() }

/**
 * A week-unknown answer is still settled for [requestDate], so resuming on the same day does not
 * refetch it; a date change or a full refresh asks the server again.
 */
private fun Result<*>.scheduleDateFor(requestDate: LocalDate): LocalDate? =
    if (isSuccess || isWeekUnknown()) requestDate else null

@HiltViewModel
class HomeViewModel internal constructor(
    private val scheduleRepository: ScheduleRepository,
    private val cardRepository: CardRepository,
    private val announcementRepository: AnnouncementRepository,
    private val messagesRepository: MessagesRepository,
    private val deliveryRepository: DeliveryRepository,
    private val profileRepository: ProfileRepository,
    sessionManager: SessionManager,
    private val todayProvider: () -> LocalDate
) : ViewModel() {

    @Inject
    constructor(
        scheduleRepository: ScheduleRepository,
        cardRepository: CardRepository,
        announcementRepository: AnnouncementRepository,
        messagesRepository: MessagesRepository,
        deliveryRepository: DeliveryRepository,
        profileRepository: ProfileRepository,
        sessionManager: SessionManager
    ) : this(
        scheduleRepository = scheduleRepository,
        cardRepository = cardRepository,
        announcementRepository = announcementRepository,
        messagesRepository = messagesRepository,
        deliveryRepository = deliveryRepository,
        profileRepository = profileRepository,
        sessionManager = sessionManager,
        todayProvider = ::campusToday
    )

    val school = sessionManager.currentSchool() ?: SessionSchool()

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
    private var sectionTimesJob: Job? = null
    private var fullRefreshGeneration: Long = 0L
    private var checklistGeneration: Long = 0L
    private var scheduleGeneration: Long = 0L
    private var pendingChecklistRefresh: Boolean = false
    private var initialResumeConsumed: Boolean = false
    private var loadingScheduleDate: LocalDate? = null
    private var cachedScheduleResult: ScheduleQueryResult? = null
    private var cachedWeek: Int? = null
    private var cachedWeekMonday: LocalDate? = null

    init {
        refresh()
    }

    fun refresh() {
        if (fullRefreshJob?.isActive == true) return
        startFullRefresh(requestDate = todayProvider())
    }

    private fun startFullRefresh(requestDate: LocalDate) {
        val refreshGen = ++fullRefreshGeneration
        val scheduleGen = ++scheduleGeneration
        val checklistGen = ++checklistGeneration
        fullRefreshJob?.cancel()
        checklistRefreshJob?.cancel()
        scheduleRefreshJob?.cancel()
        pendingChecklistRefresh = false
        loadingScheduleDate = requestDate
        cachedScheduleResult = null
        cachedWeek = null
        cachedWeekMonday = null
        _state.update {
            it.copy(
                isLoading = true,
                isScheduleLoading = false,
                todayCourses = emptyList(),
                scheduleDate = null,
                currentWeek = null,
                weekMonday = null,
                scheduleError = null,
                scheduleWeekUnknown = false
            )
        }
        fullRefreshJob = viewModelScope.launch {
            try {
                val todayScheduleDeferred = async {
                    if (school.hasAcademic) scheduleRepository.loadTodayScheduleSnapshot(requestDate)
                    else Result.success(null)
                }
                val sectionTimesDeferred = async { loadSectionTimesOrNull() }
                val cardDeferred = async {
                    if (school.isDefault) cardRepository.getCardInfo() else Result.success(null)
                }
                val noticeDeferred = async { announcementRepository.getAnnouncements(limit = 5) }
                val profileDeferred = async { profileRepository.getProfile() }
                val checklistDeferred = async { loadChecklistSnapshot() }

                val todayResult = todayScheduleDeferred.await()
                val sectionTimes = sectionTimesDeferred.await()
                val cardResult = cardDeferred.await()
                val noticeResult = noticeDeferred.await()
                val profileResult = profileDeferred.await()
                val checklist = checklistDeferred.await()

                if (refreshGen != fullRefreshGeneration || scheduleGen != scheduleGeneration || !isActive) {
                    return@launch
                }

                val todaySnapshot = todayResult.getOrNull()
                val weekMonday = todaySnapshot?.let { campusWeekMonday(requestDate) }
                if (todaySnapshot != null) {
                    cachedScheduleResult = todaySnapshot.rawSchedule
                    cachedWeek = todaySnapshot.week
                    cachedWeekMonday = weekMonday
                } else {
                    cachedScheduleResult = null
                    cachedWeek = null
                    cachedWeekMonday = null
                }

                val nickname = profileResult.getOrNull()?.nickname?.takeIf { it.isNotBlank() }
                    ?: _state.value.displayName

                val shouldRefreshChecklistAfter = pendingChecklistRefresh
                pendingChecklistRefresh = false
                loadingScheduleDate = null
                _state.update { current ->
                    val applyChecklist = checklistGen == checklistGeneration && !shouldRefreshChecklistAfter
                    current.copy(
                        isLoading = false,
                        isScheduleLoading = false,
                        displayName = nickname,
                        todayCourses = todaySnapshot?.courses.orEmpty().sortedBy { it.position ?: Int.MAX_VALUE },
                        scheduleDate = todayResult.scheduleDateFor(requestDate),
                        currentWeek = todaySnapshot?.week,
                        weekMonday = weekMonday,
                        scheduleError = todayResult.scheduleErrorMessage(),
                        scheduleUnavailable = todayResult.exceptionOrNull().isSchoolFeatureDisabled(),
                        scheduleWeekUnknown = todayResult.isWeekUnknown(),
                        sectionTimes = sectionTimes ?: current.sectionTimes,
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
                if (refreshGen == fullRefreshGeneration) {
                    fullRefreshJob = null
                }
                if (shouldRefreshChecklistAfter) {
                    startChecklistRefresh()
                }
            } finally {
                if (refreshGen == fullRefreshGeneration) {
                    fullRefreshJob = null
                }
                if (scheduleGen == scheduleGeneration) {
                    loadingScheduleDate = null
                }
            }
        }
    }

    /**
     * Called when the home screen resumes: if [today] matches the currently loaded or loading
     * schedule date, only refreshes the checklist. Otherwise cancels any in-flight refresh and
     * either re-selects from the cached same-week timetable or reloads for [today].
     */
    fun onHomeResumed(today: LocalDate = todayProvider()) {
        val isInitialResume = !initialResumeConsumed
        initialResumeConsumed = true

        if (!school.hasAcademic || _state.value.scheduleUnavailable) {
            if (!isInitialResume) refreshChecklist()
            return
        }
        val currentScheduleDate = loadingScheduleDate ?: _state.value.scheduleDate
        if (school.isDefault && _state.value.sectionTimes == null && fullRefreshJob?.isActive != true) {
            ensureSectionTimesLoaded()
        }
        if (today == currentScheduleDate) {
            if (!isInitialResume) {
                refreshChecklist()
            }
            return
        }

        if (fullRefreshJob?.isActive == true) {
            startFullRefresh(requestDate = today)
            return
        }

        syncScheduleForDate(today)
        if (!isInitialResume) {
            refreshChecklist()
        }
    }

    /**
     * Called when the foreground course-end timer fires. On the same campus day no network
     * requests are needed because the UI re-evaluates next class from the updated clock; if
     * the campus date rolled over while waiting, synchronizes today's schedule without
     * triggering unrelated checklist refreshes.
     */
    fun onCourseEndTimerFired(today: LocalDate = todayProvider()) {
        val currentScheduleDate = loadingScheduleDate ?: _state.value.scheduleDate
        if (!school.hasAcademic || _state.value.scheduleUnavailable || today == currentScheduleDate) return

        if (fullRefreshJob?.isActive == true) {
            startFullRefresh(requestDate = today)
            return
        }

        syncScheduleForDate(today)
    }

    private fun syncScheduleForDate(today: LocalDate) {
        val cached = cachedScheduleResult
        val cachedMonday = cachedWeekMonday
        val week = cachedWeek
        if (cached != null && week != null && isDateInWeek(today, cachedMonday)) {
            val reselected = selectScheduleForDate(cached, today)
            if (reselected != null) {
                scheduleGeneration++
                scheduleRefreshJob?.cancel()
                loadingScheduleDate = null
                _state.update {
                    it.copy(
                        isScheduleLoading = false,
                        todayCourses = reselected.sortedBy { course -> course.position ?: Int.MAX_VALUE },
                        scheduleDate = today,
                        currentWeek = week,
                        weekMonday = cachedMonday,
                        scheduleError = null,
                        scheduleWeekUnknown = false
                    )
                }
                return
            }
        }

        refreshTodaySchedule(today)
    }

    private fun refreshTodaySchedule(requestDate: LocalDate) {
        val gen = ++scheduleGeneration
        scheduleRefreshJob?.cancel()
        loadingScheduleDate = requestDate
        cachedScheduleResult = null
        cachedWeek = null
        cachedWeekMonday = null
        _state.update {
            it.copy(
                isScheduleLoading = true,
                todayCourses = emptyList(),
                scheduleDate = null,
                currentWeek = null,
                weekMonday = null,
                scheduleError = null,
                scheduleWeekUnknown = false
            )
        }
        scheduleRefreshJob = viewModelScope.launch {
            try {
                val todayResult = scheduleRepository.loadTodayScheduleSnapshot(requestDate)
                if (gen != scheduleGeneration || !isActive) return@launch
                val todaySnapshot = todayResult.getOrNull()
                val weekMonday = todaySnapshot?.let { campusWeekMonday(requestDate) }
                if (todaySnapshot != null) {
                    cachedScheduleResult = todaySnapshot.rawSchedule
                    cachedWeek = todaySnapshot.week
                    cachedWeekMonday = weekMonday
                } else {
                    cachedScheduleResult = null
                    cachedWeek = null
                    cachedWeekMonday = null
                }
                loadingScheduleDate = null
                _state.update {
                    it.copy(
                        isScheduleLoading = false,
                        todayCourses = todaySnapshot?.courses.orEmpty().sortedBy { course -> course.position ?: Int.MAX_VALUE },
                        scheduleDate = todayResult.scheduleDateFor(requestDate),
                        currentWeek = todaySnapshot?.week,
                        weekMonday = weekMonday,
                        scheduleError = todayResult.scheduleErrorMessage(),
                        scheduleUnavailable = todayResult.exceptionOrNull().isSchoolFeatureDisabled(),
                        scheduleWeekUnknown = todayResult.isWeekUnknown()
                    )
                }
            } finally {
                if (gen == scheduleGeneration) {
                    loadingScheduleDate = null
                    scheduleRefreshJob = null
                }
            }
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
        val gen = ++checklistGeneration
        checklistRefreshJob?.cancel()
        checklistRefreshJob = viewModelScope.launch {
            val checklist = loadChecklistSnapshot()
            if (gen != checklistGeneration || !isActive) return@launch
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

    private fun ensureSectionTimesLoaded() {
        if (sectionTimesJob?.isActive == true) return
        sectionTimesJob = viewModelScope.launch {
            try {
                val loaded = loadSectionTimesOrNull()
                if (loaded != null && isActive) {
                    _state.update { it.copy(sectionTimes = loaded) }
                }
            } finally {
                sectionTimesJob = null
            }
        }
    }

    private suspend fun loadSectionTimesOrNull(): SectionTimesResult? {
        if (!school.isDefault) return null
        return try {
            scheduleRepository.loadSectionTimes().getOrNull()
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (_: Throwable) {
            null
        }
    }
}
