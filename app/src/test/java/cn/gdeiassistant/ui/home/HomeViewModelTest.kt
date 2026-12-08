package cn.gdeiassistant.ui.home

import cn.gdeiassistant.ui.TrackedViewModels
import android.content.Context
import cn.gdeiassistant.data.AnnouncementRepository
import cn.gdeiassistant.data.CardRepository
import cn.gdeiassistant.data.DeliveryRepository
import cn.gdeiassistant.data.MessagesRepository
import cn.gdeiassistant.data.ProfileRepository
import cn.gdeiassistant.data.ScheduleRepository
import cn.gdeiassistant.data.SessionManager
import cn.gdeiassistant.data.TodayScheduleSnapshot
import cn.gdeiassistant.model.AnnouncementItem
import cn.gdeiassistant.model.CardInfo
import cn.gdeiassistant.model.DataJsonResult
import cn.gdeiassistant.model.DeliveryMineSummary
import cn.gdeiassistant.model.DeliveryOrder
import cn.gdeiassistant.model.DeliveryOrderState
import cn.gdeiassistant.model.JsonResult
import cn.gdeiassistant.model.MessageUnreadCounts
import cn.gdeiassistant.model.Schedule
import cn.gdeiassistant.model.ScheduleQueryResult
import cn.gdeiassistant.model.SectionPeriodTime
import cn.gdeiassistant.model.SectionTimesCampus
import cn.gdeiassistant.model.SectionTimesResult
import cn.gdeiassistant.model.UserProfileSummary
import cn.gdeiassistant.network.api.DeliveryApi
import cn.gdeiassistant.network.api.DeliveryDetailDto
import cn.gdeiassistant.network.api.DeliveryMineDto
import cn.gdeiassistant.network.api.DeliveryOrderDto
import cn.gdeiassistant.network.api.DeliveryPublishDto
import cn.gdeiassistant.network.api.ScheduleApi
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeout
import java.time.LocalDate
import java.util.concurrent.atomic.AtomicInteger
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.mockito.kotlin.mock
import org.mockito.kotlin.times
import org.mockito.kotlin.verify
import org.mockito.kotlin.whenever

@OptIn(ExperimentalCoroutinesApi::class)
class HomeViewModelTest {

    private val viewModels = TrackedViewModels()

    private val defaultTestDate = LocalDate.of(2026, 10, 12)
    private val testDispatcher = StandardTestDispatcher()
    private lateinit var scheduleRepository: ScheduleRepository
    private lateinit var cardRepository: CardRepository
    private lateinit var announcementRepository: AnnouncementRepository
    private lateinit var messagesRepository: MessagesRepository
    private lateinit var deliveryRepository: DeliveryRepository
    private lateinit var profileRepository: ProfileRepository
    private lateinit var sessionManager: SessionManager

    @Before
    fun setUp() {
        Dispatchers.setMain(testDispatcher)
        scheduleRepository = mock()
        cardRepository = mock()
        announcementRepository = mock()
        messagesRepository = mock()
        deliveryRepository = mock()
        profileRepository = mock()
        sessionManager = mock()
        runBlocking {
            whenever(scheduleRepository.loadSectionTimes()).thenReturn(Result.success(null))
        }
    }

    @After
    fun tearDown() {
        viewModels.cancelAll()
        Dispatchers.resetMain()
    }

    private fun viewModel(todayProvider: () -> LocalDate = { defaultTestDate }) = viewModels.track(HomeViewModel(
        scheduleRepository,
        cardRepository,
        announcementRepository,
        messagesRepository,
        deliveryRepository,
        profileRepository,
        sessionManager,
        todayProvider
    ))

    private suspend fun stubChecklistSources() {
        whenever(messagesRepository.getCategoryUnreadCounts()).thenReturn(
            Result.success(MessageUnreadCounts(interaction = 3, service = 1))
        )
        whenever(messagesRepository.getUnreadCount()).thenReturn(Result.success(3))
        whenever(announcementRepository.getUnreadCount()).thenReturn(Result.success(2))
        whenever(deliveryRepository.getMine()).thenReturn(
            Result.success(DeliveryMineSummary(emptyList(), emptyList()))
        )
    }

    @Test
    fun refreshUsesProfileNicknameAndSortsTodayCourses() = runTest(testDispatcher) {
        whenever(sessionManager.currentUsername()).thenReturn("  alice  ")
        whenever(scheduleRepository.loadTodayScheduleSnapshot(defaultTestDate)).thenReturn(
            Result.success(
                TodayScheduleSnapshot(
                    courses = listOf(
                        Schedule(id = "b", position = 3),
                        Schedule(id = "a", position = 1),
                        Schedule(id = "c", position = null)
                    ),
                    week = 8,
                    weekMonday = defaultTestDate,
                    date = defaultTestDate
                )
            )
        )
        whenever(cardRepository.getCardInfo()).thenReturn(Result.success(CardInfo(cardNumber = "20230001")))
        whenever(announcementRepository.getAnnouncements(limit = 5)).thenReturn(
            Result.success(listOf(AnnouncementItem(id = "1", title = "通知", content = "内容", publishTime = "2026-04-03")))
        )
        whenever(profileRepository.getProfile()).thenReturn(
            Result.success(UserProfileSummary(username = "alice", nickname = "校园助手"))
        )
        stubChecklistSources()

        val viewModel = viewModel()
        advanceUntilIdle()

        val state = viewModel.state.value
        assertFalse(state.isLoading)
        assertEquals("校园助手", state.displayName)
        assertEquals(listOf("a", "b", "c"), state.todayCourses.map { it.id })
        assertEquals(8, state.currentWeek)
        assertEquals(defaultTestDate, state.weekMonday)
        assertEquals(defaultTestDate, state.scheduleDate)
        assertEquals("20230001", state.cardInfo?.cardNumber)
        assertEquals(1, state.notices.size)
        assertEquals(3, state.interactionUnread)
        assertEquals(1, state.serviceUnread)
        assertEquals(2, state.announcementUnread)
        assertEquals(0, state.deliveryPending)
        verify(announcementRepository).getAnnouncements(limit = 5)
    }

    @Test
    fun checklistSourcesStayNullWhenTheirRequestsFail() = runTest(testDispatcher) {
        whenever(sessionManager.currentUsername()).thenReturn("alice")
        whenever(scheduleRepository.loadTodayScheduleSnapshot(defaultTestDate)).thenReturn(
            Result.success(TodayScheduleSnapshot(courses = emptyList(), week = 8))
        )
        whenever(cardRepository.getCardInfo()).thenReturn(Result.success(null))
        whenever(announcementRepository.getAnnouncements(limit = 5)).thenReturn(Result.success(emptyList()))
        whenever(profileRepository.getProfile()).thenReturn(Result.success(UserProfileSummary(username = "alice")))
        whenever(messagesRepository.getCategoryUnreadCounts()).thenReturn(Result.failure(IllegalStateException("消息分类加载失败")))
        whenever(messagesRepository.getUnreadCount()).thenReturn(Result.failure(IllegalStateException("消息未读加载失败")))
        whenever(announcementRepository.getUnreadCount()).thenReturn(Result.failure(IllegalStateException("公告未读加载失败")))
        whenever(deliveryRepository.getMine()).thenReturn(Result.failure(IllegalStateException("快递加载失败")))

        val viewModel = viewModel()
        advanceUntilIdle()

        val state = viewModel.state.value
        assertNull(state.interactionUnread)
        assertNull(state.serviceUnread)
        assertNull(state.announcementUnread)
        assertNull(state.deliveryPending)
    }

    @Test
    fun failedScheduleWithoutExceptionMessageRetainsUnavailableState() = runTest(testDispatcher) {
        whenever(sessionManager.currentUsername()).thenReturn("alice")
        whenever(scheduleRepository.loadTodayScheduleSnapshot(defaultTestDate)).thenReturn(
            Result.failure(IllegalStateException())
        )
        whenever(cardRepository.getCardInfo()).thenReturn(Result.success(null))
        whenever(announcementRepository.getAnnouncements(limit = 5)).thenReturn(Result.success(emptyList()))
        whenever(profileRepository.getProfile()).thenReturn(Result.success(UserProfileSummary(username = "alice")))
        stubChecklistSources()

        val viewModel = viewModel()
        advanceUntilIdle()

        assertFalse(viewModel.state.value.isLoading)
        assertNotNull(viewModel.state.value.scheduleError)
        assertEquals(emptyList<Schedule>(), viewModel.state.value.todayCourses)
    }

    @Test
    fun refreshFallsBackToSessionUsernameAndExposesRepositoryErrors() = runTest(testDispatcher) {
        whenever(sessionManager.currentUsername()).thenReturn("  alice  ")
        whenever(scheduleRepository.loadTodayScheduleSnapshot(defaultTestDate)).thenReturn(
            Result.failure(IllegalStateException("课表加载失败"))
        )
        whenever(cardRepository.getCardInfo()).thenReturn(Result.failure(IllegalStateException("校园卡加载失败")))
        whenever(announcementRepository.getAnnouncements(limit = 5)).thenReturn(Result.failure(IllegalStateException("公告加载失败")))
        whenever(profileRepository.getProfile()).thenReturn(Result.failure(IllegalStateException("资料加载失败")))
        stubChecklistSources()

        val viewModel = viewModel()
        advanceUntilIdle()

        val state = viewModel.state.value
        assertFalse(state.isLoading)
        assertEquals("alice", state.displayName)
        assertEquals("课表加载失败", state.scheduleError)
        assertEquals("校园卡加载失败", state.cardError)
        assertEquals("公告加载失败", state.noticeError)
        assertEquals(0, state.todayCourses.size)
        assertEquals(0, state.notices.size)
    }

    private fun stubFakeDeliveryApi(
        onGetMine: suspend () -> DataJsonResult<DeliveryMineDto>
    ): DeliveryApi = object : DeliveryApi {
        override suspend fun getOrders(start: Int, size: Int): DataJsonResult<List<DeliveryOrderDto>> =
            DataJsonResult(success = true, code = 200, data = emptyList())

        override suspend fun getMine(): DataJsonResult<DeliveryMineDto> = onGetMine()

        override suspend fun getDetail(id: String): DataJsonResult<DeliveryDetailDto> =
            DataJsonResult(success = false, code = 404, message = "unused")

        override suspend fun acceptOrder(orderId: String): JsonResult =
            JsonResult(success = true, code = 200)

        override suspend fun finishTrade(tradeId: String): JsonResult =
            JsonResult(success = true, code = 200)

        override suspend fun deleteOrder(orderId: String): JsonResult =
            JsonResult(success = true, code = 200)

        override suspend fun publish(body: DeliveryPublishDto): JsonResult =
            JsonResult(success = true, code = 200)
    }

    private fun stubFakeScheduleApi(
        onQuerySectionTimes: suspend (token: String) -> DataJsonResult<SectionTimesResult> = {
            DataJsonResult(success = false, code = 500, message = "unused")
        },
        onQuerySchedule: suspend (token: String, week: Int?) -> DataJsonResult<ScheduleQueryResult>
    ): ScheduleApi = object : ScheduleApi {
        override suspend fun querySchedule(token: String, week: Int?): DataJsonResult<ScheduleQueryResult> =
            onQuerySchedule(token, week)

        override suspend fun querySectionTimes(token: String): DataJsonResult<SectionTimesResult> =
            onQuerySectionTimes(token)
    }

    @Test
    fun refreshChecklistUpdatesCountsWithoutReloadingSchedule() = runTest(testDispatcher) {
        whenever(sessionManager.currentUsername()).thenReturn("alice")
        whenever(scheduleRepository.loadTodayScheduleSnapshot(defaultTestDate)).thenReturn(
            Result.success(TodayScheduleSnapshot(courses = emptyList(), week = 8))
        )
        whenever(cardRepository.getCardInfo()).thenReturn(Result.success(null))
        whenever(announcementRepository.getAnnouncements(limit = 5)).thenReturn(Result.success(emptyList()))
        whenever(profileRepository.getProfile()).thenReturn(Result.success(UserProfileSummary(username = "alice")))
        stubChecklistSources()

        val viewModel = viewModel()
        // Concurrent refresh() calls while init refresh() is active are deduplicated.
        viewModel.refresh()
        advanceUntilIdle()

        assertEquals(3, viewModel.state.value.interactionUnread)
        assertEquals(HomeDeliverySummary(awaitingAcceptance = 0, delivering = 0), viewModel.state.value.deliverySummary)
        verify(messagesRepository, times(1)).getCategoryUnreadCounts()
        verify(scheduleRepository, times(1)).loadTodayScheduleSnapshot(defaultTestDate)

        // Simulate returning to foreground after marking messages read and having one in-transit delivery.
        val deliveringOrder = DeliveryOrder(
            orderId = "d1",
            displayName = "同学",
            taskName = "取快递",
            pickupCode = "1-2-3",
            contactPhone = "000",
            price = 2.0,
            company = "菜鸟驿站",
            address = "宿舍",
            state = DeliveryOrderState.DELIVERING,
            remarks = "",
            orderTime = "2026-03-10 10:00"
        )
        whenever(messagesRepository.getCategoryUnreadCounts()).thenReturn(
            Result.success(MessageUnreadCounts(interaction = 0, service = 0))
        )
        whenever(messagesRepository.getUnreadCount()).thenReturn(Result.success(0))
        whenever(announcementRepository.getUnreadCount()).thenReturn(Result.success(0))
        whenever(deliveryRepository.getMine()).thenReturn(
            Result.success(DeliveryMineSummary(published = emptyList(), accepted = listOf(deliveringOrder)))
        )

        viewModel.refreshChecklist()
        assertFalse(viewModel.state.value.isLoading)
        advanceUntilIdle()

        val updated = viewModel.state.value
        assertFalse(updated.isLoading)
        assertEquals(0, updated.interactionUnread)
        assertEquals(0, updated.serviceUnread)
        assertEquals(0, updated.announcementUnread)
        assertEquals(HomeDeliverySummary(awaitingAcceptance = 0, delivering = 1), updated.deliverySummary)
        assertEquals(1, updated.deliveryPending)
        verify(messagesRepository, times(2)).getCategoryUnreadCounts()
        verify(scheduleRepository, times(1)).loadTodayScheduleSnapshot(defaultTestDate)
    }

    @Test
    fun overlappingChecklistRefreshCancelsStaleLoadSoLatestServerStateWins() = runTest {
        Dispatchers.setMain(UnconfinedTestDispatcher())
        whenever(sessionManager.currentUsername()).thenReturn("alice")
        whenever(scheduleRepository.loadTodayScheduleSnapshot(defaultTestDate)).thenReturn(
            Result.success(TodayScheduleSnapshot(courses = emptyList(), week = 8))
        )
        whenever(cardRepository.getCardInfo()).thenReturn(Result.success(null))
        whenever(announcementRepository.getAnnouncements(limit = 5)).thenReturn(Result.success(emptyList()))
        whenever(profileRepository.getProfile()).thenReturn(Result.success(UserProfileSummary(username = "alice")))
        whenever(messagesRepository.getCategoryUnreadCounts()).thenReturn(
            Result.success(MessageUnreadCounts(interaction = 3, service = 1))
        )
        whenever(messagesRepository.getUnreadCount()).thenReturn(Result.success(3))
        whenever(announcementRepository.getUnreadCount()).thenReturn(Result.success(2))

        val firstRefreshStarted = CompletableDeferred<Unit>()
        val firstRefreshGate = CompletableDeferred<DataJsonResult<DeliveryMineDto>>()
        val firstRefreshCancelled = CompletableDeferred<Unit>()
        val deliveryCalls = AtomicInteger(0)
        deliveryRepository = DeliveryRepository(
            stubFakeDeliveryApi {
                when (deliveryCalls.incrementAndGet()) {
                    1 -> DataJsonResult(success = true, code = 200, data = DeliveryMineDto(emptyList(), emptyList()))
                    2 -> {
                        firstRefreshStarted.complete(Unit)
                        try {
                            firstRefreshGate.await()
                        } catch (cancelled: CancellationException) {
                            firstRefreshCancelled.complete(Unit)
                            throw cancelled
                        }
                    }
                    else -> DataJsonResult(
                        success = true,
                        code = 200,
                        data = DeliveryMineDto(
                            published = emptyList(),
                            accepted = listOf(DeliveryOrderDto(orderId = 1, state = DeliveryOrderState.DELIVERING.remoteValue))
                        )
                    )
                }
            }
        )

        val viewModel = viewModel()
        withContext(Dispatchers.Default) {
            withTimeout(5_000) {
                viewModel.state.first { !it.isLoading }
            }
        }
        assertEquals(3, viewModel.state.value.interactionUnread)

        // Start a checklist refresh that reads 3 unread, then blocks waiting on deliveryRepository.getMine().
        viewModel.refreshChecklist()
        withContext(Dispatchers.Default) {
            withTimeout(5_000) {
                firstRefreshStarted.await()
            }
        }

        // User marks everything read while the earlier checklist load is still in flight and returns home.
        whenever(messagesRepository.getCategoryUnreadCounts()).thenReturn(
            Result.success(MessageUnreadCounts(interaction = 0, service = 0))
        )
        whenever(messagesRepository.getUnreadCount()).thenReturn(Result.success(0))
        whenever(announcementRepository.getUnreadCount()).thenReturn(Result.success(0))

        viewModel.refreshChecklist()
        withContext(Dispatchers.Default) {
            withTimeout(5_000) {
                firstRefreshCancelled.await()
                firstRefreshGate.complete(DataJsonResult(success = true, code = 200, data = DeliveryMineDto(emptyList(), emptyList())))
                viewModel.state.first { it.interactionUnread == 0 && it.deliveryPending == 1 }
            }
        }

        val updated = viewModel.state.value
        assertEquals(0, updated.interactionUnread)
        assertEquals(0, updated.serviceUnread)
        assertEquals(0, updated.announcementUnread)
        assertEquals(1, updated.deliveryPending)
    }

    @Test
    fun checklistRefreshRequestedDuringFullRefreshRerunsAfterFullRefreshCompletes() = runTest {
        Dispatchers.setMain(UnconfinedTestDispatcher())
        whenever(sessionManager.currentUsername()).thenReturn("alice")
        whenever(scheduleRepository.loadTodayScheduleSnapshot(defaultTestDate)).thenReturn(
            Result.success(TodayScheduleSnapshot(courses = emptyList(), week = 8))
        )
        whenever(cardRepository.getCardInfo()).thenReturn(Result.success(null))
        whenever(announcementRepository.getAnnouncements(limit = 5)).thenReturn(Result.success(emptyList()))
        whenever(profileRepository.getProfile()).thenReturn(Result.success(UserProfileSummary(username = "alice")))
        whenever(messagesRepository.getCategoryUnreadCounts()).thenReturn(
            Result.success(MessageUnreadCounts(interaction = 3, service = 1))
        )
        whenever(messagesRepository.getUnreadCount()).thenReturn(Result.success(3))
        whenever(announcementRepository.getUnreadCount()).thenReturn(Result.success(2))

        val initialDeliveryStarted = CompletableDeferred<Unit>()
        val initialDeliveryGate = CompletableDeferred<DataJsonResult<DeliveryMineDto>>()
        val deliveryCalls = AtomicInteger(0)
        deliveryRepository = DeliveryRepository(
            stubFakeDeliveryApi {
                if (deliveryCalls.incrementAndGet() == 1) {
                    initialDeliveryStarted.complete(Unit)
                    initialDeliveryGate.await()
                } else {
                    DataJsonResult(success = true, code = 200, data = DeliveryMineDto(emptyList(), emptyList()))
                }
            }
        )

        val viewModel = viewModel()
        withContext(Dispatchers.Default) {
            withTimeout(5_000) {
                initialDeliveryStarted.await()
            }
        }

        // Server state changes and refreshChecklist() arrives while initial full refresh is still running.
        whenever(messagesRepository.getCategoryUnreadCounts()).thenReturn(
            Result.success(MessageUnreadCounts(interaction = 0, service = 0))
        )
        whenever(messagesRepository.getUnreadCount()).thenReturn(Result.success(0))
        whenever(announcementRepository.getUnreadCount()).thenReturn(Result.success(0))
        viewModel.refreshChecklist()

        initialDeliveryGate.complete(DataJsonResult(success = true, code = 200, data = DeliveryMineDto(emptyList(), emptyList())))
        withContext(Dispatchers.Default) {
            withTimeout(5_000) {
                viewModel.state.first { !it.isLoading && it.interactionUnread == 0 && it.announcementUnread == 0 }
            }
        }

        assertEquals(0, viewModel.state.value.interactionUnread)
        assertEquals(0, viewModel.state.value.serviceUnread)
        assertEquals(0, viewModel.state.value.announcementUnread)
    }

    @Test
    fun onHomeResumedReselectsSameWeekDayAndRefreshesWhenWeekChanges() = runTest(testDispatcher) {
        val monday = LocalDate.of(2026, 10, 12)
        val tuesday = LocalDate.of(2026, 10, 13)
        val wednesday = LocalDate.of(2026, 10, 14)
        val nextMonday = LocalDate.of(2026, 10, 19)

        val mondayCourse = Schedule(
            id = "s1",
            row = 0,
            column = 0,
            scheduleLength = 2,
            scheduleName = "移动应用开发",
            minScheduleWeek = 1,
            maxScheduleWeek = 16,
            position = 0
        )
        val wednesdayCourse = Schedule(
            id = "s2",
            row = 2,
            column = 2,
            scheduleLength = 2,
            scheduleName = "计算机网络",
            minScheduleWeek = 1,
            maxScheduleWeek = 16,
            position = 16
        )
        val week2MondayCourse = Schedule(
            id = "s3",
            row = 0,
            column = 0,
            scheduleLength = 2,
            scheduleName = "数据库原理",
            minScheduleWeek = 2,
            maxScheduleWeek = 16,
            position = 0
        )
        val week1Raw = ScheduleQueryResult(
            scheduleList = listOf(mondayCourse, wednesdayCourse),
            week = 1
        )
        val week2Raw = ScheduleQueryResult(
            scheduleList = listOf(week2MondayCourse),
            week = 2
        )

        whenever(sessionManager.currentUsername()).thenReturn("alice")
        whenever(scheduleRepository.loadTodayScheduleSnapshot(monday)).thenReturn(
            Result.success(
                TodayScheduleSnapshot(
                    courses = listOf(mondayCourse),
                    week = 1,
                    weekMonday = monday,
                    date = monday,
                    rawSchedule = week1Raw
                )
            )
        )
        whenever(cardRepository.getCardInfo()).thenReturn(Result.success(null))
        whenever(announcementRepository.getAnnouncements(limit = 5)).thenReturn(Result.success(emptyList()))
        whenever(profileRepository.getProfile()).thenReturn(Result.success(UserProfileSummary(username = "alice")))
        stubChecklistSources()

        val viewModel = viewModel(todayProvider = { monday })
        // Initial ON_RESUME on cold start does not duplicate the initial load.
        viewModel.onHomeResumed(monday)
        advanceUntilIdle()

        assertEquals(listOf("s1"), viewModel.state.value.todayCourses.map { it.id })
        verify(scheduleRepository, times(1)).loadTodayScheduleSnapshot(monday)

        // Resuming the next morning (Tuesday, same week) clears Monday's course without a network fetch.
        viewModel.onHomeResumed(tuesday)
        advanceUntilIdle()

        assertEquals(emptyList<Schedule>(), viewModel.state.value.todayCourses)
        assertEquals(1, viewModel.state.value.currentWeek)
        assertEquals(tuesday, viewModel.state.value.scheduleDate)
        verify(scheduleRepository, times(1)).loadTodayScheduleSnapshot(monday)

        // Resuming on Wednesday (same week) picks Wednesday's course from the cached weekly timetable.
        viewModel.onHomeResumed(wednesday)
        advanceUntilIdle()

        assertEquals(listOf("s2"), viewModel.state.value.todayCourses.map { it.id })
        assertEquals(wednesday, viewModel.state.value.scheduleDate)
        verify(scheduleRepository, times(1)).loadTodayScheduleSnapshot(monday)

        // Resuming in the next teaching week refreshes the timetable from the repository.
        whenever(scheduleRepository.loadTodayScheduleSnapshot(nextMonday)).thenReturn(
            Result.success(
                TodayScheduleSnapshot(
                    courses = listOf(week2MondayCourse),
                    week = 2,
                    weekMonday = nextMonday,
                    date = nextMonday,
                    rawSchedule = week2Raw
                )
            )
        )
        viewModel.onHomeResumed(nextMonday)
        advanceUntilIdle()

        assertEquals(listOf("s3"), viewModel.state.value.todayCourses.map { it.id })
        assertEquals(2, viewModel.state.value.currentWeek)
        assertEquals(nextMonday, viewModel.state.value.weekMonday)
        assertEquals(nextMonday, viewModel.state.value.scheduleDate)
        verify(scheduleRepository, times(1)).loadTodayScheduleSnapshot(nextMonday)
    }

    @Test
    fun onHomeResumedOnSameDayRefreshesChecklistWithoutReloadingSchedule() = runTest(testDispatcher) {
        val monday = LocalDate.of(2026, 10, 12)
        val mondayCourse = Schedule(
            id = "s1",
            row = 0,
            column = 0,
            scheduleLength = 2,
            scheduleName = "移动应用开发",
            minScheduleWeek = 1,
            maxScheduleWeek = 16,
            position = 0
        )

        whenever(sessionManager.currentUsername()).thenReturn("alice")
        whenever(scheduleRepository.loadTodayScheduleSnapshot(monday)).thenReturn(
            Result.success(
                TodayScheduleSnapshot(
                    courses = listOf(mondayCourse),
                    week = 1,
                    weekMonday = monday,
                    date = monday,
                    rawSchedule = ScheduleQueryResult(listOf(mondayCourse), week = 1)
                )
            )
        )
        whenever(cardRepository.getCardInfo()).thenReturn(Result.success(null))
        whenever(announcementRepository.getAnnouncements(limit = 5)).thenReturn(Result.success(emptyList()))
        whenever(profileRepository.getProfile()).thenReturn(Result.success(UserProfileSummary(username = "alice")))
        stubChecklistSources()

        val viewModel = viewModel(todayProvider = { monday })
        // Initial cold-start resume on the same day does not duplicate schedule or checklist loads.
        viewModel.onHomeResumed(monday)
        advanceUntilIdle()

        assertEquals(listOf("s1"), viewModel.state.value.todayCourses.map { it.id })
        assertEquals(3, viewModel.state.value.interactionUnread)
        verify(scheduleRepository, times(1)).loadTodayScheduleSnapshot(monday)
        verify(messagesRepository, times(1)).getCategoryUnreadCounts()

        // Subsequent resume on the same day refreshes checklist without reloading the schedule.
        val deliveringOrder = DeliveryOrder(
            orderId = "d1",
            displayName = "同学",
            taskName = "取快递",
            pickupCode = "1-2-3",
            contactPhone = "000",
            price = 2.0,
            company = "菜鸟驿站",
            address = "宿舍",
            state = DeliveryOrderState.DELIVERING,
            remarks = "",
            orderTime = "2026-10-12 10:00"
        )
        whenever(messagesRepository.getCategoryUnreadCounts()).thenReturn(
            Result.success(MessageUnreadCounts(interaction = 0, service = 0))
        )
        whenever(messagesRepository.getUnreadCount()).thenReturn(Result.success(0))
        whenever(announcementRepository.getUnreadCount()).thenReturn(Result.success(0))
        whenever(deliveryRepository.getMine()).thenReturn(
            Result.success(DeliveryMineSummary(published = emptyList(), accepted = listOf(deliveringOrder)))
        )

        viewModel.onHomeResumed(monday)
        advanceUntilIdle()

        val updated = viewModel.state.value
        assertEquals(listOf("s1"), updated.todayCourses.map { it.id })
        assertEquals(monday, updated.scheduleDate)
        assertTrue(updated.isScheduleCurrentFor(monday))
        assertEquals(0, updated.interactionUnread)
        assertEquals(0, updated.serviceUnread)
        assertEquals(0, updated.announcementUnread)
        assertEquals(1, updated.deliveryPending)
        verify(scheduleRepository, times(1)).loadTodayScheduleSnapshot(monday)
        verify(messagesRepository, times(2)).getCategoryUnreadCounts()
    }

    @Test
    fun crossWeekResumeClearsStaleScheduleAndShowsLoadingUntilMatchingWeekArrives() = runTest(testDispatcher) {
        val monday = LocalDate.of(2026, 10, 12)
        val nextMonday = LocalDate.of(2026, 10, 19)
        val mondayCourse = Schedule(
            id = "s1",
            row = 0,
            column = 0,
            scheduleLength = 2,
            scheduleName = "移动应用开发",
            minScheduleWeek = 1,
            maxScheduleWeek = 16,
            position = 0
        )
        val week2MondayCourse = Schedule(
            id = "s3",
            row = 0,
            column = 0,
            scheduleLength = 2,
            scheduleName = "数据库原理",
            minScheduleWeek = 2,
            maxScheduleWeek = 16,
            position = 0
        )

        whenever(sessionManager.currentUsername()).thenReturn("alice")
        whenever(scheduleRepository.loadTodayScheduleSnapshot(monday)).thenReturn(
            Result.success(
                TodayScheduleSnapshot(
                    courses = listOf(mondayCourse),
                    week = 1,
                    weekMonday = monday,
                    date = monday,
                    rawSchedule = ScheduleQueryResult(listOf(mondayCourse), week = 1)
                )
            )
        )
        whenever(cardRepository.getCardInfo()).thenReturn(Result.success(null))
        whenever(announcementRepository.getAnnouncements(limit = 5)).thenReturn(Result.success(emptyList()))
        whenever(profileRepository.getProfile()).thenReturn(Result.success(UserProfileSummary(username = "alice")))
        stubChecklistSources()

        val viewModel = viewModel(todayProvider = { monday })
        viewModel.onHomeResumed(monday)
        advanceUntilIdle()

        val loaded = viewModel.state.value
        assertEquals(listOf("s1"), loaded.todayCourses.map { it.id })
        assertEquals(1, loaded.greetingCourseCountFor(monday))
        assertFalse(loaded.isScheduleLoadingFor(monday))
        // Even before the ViewModel emits for nextMonday, stale week-1 state is gated as loading.
        assertFalse(loaded.isScheduleCurrentFor(nextMonday))
        assertTrue(loaded.isScheduleLoadingFor(nextMonday))
        assertNull(loaded.greetingCourseCountFor(nextMonday))

        whenever(scheduleRepository.loadTodayScheduleSnapshot(nextMonday)).thenReturn(
            Result.success(
                TodayScheduleSnapshot(
                    courses = listOf(week2MondayCourse),
                    week = 2,
                    weekMonday = nextMonday,
                    date = nextMonday,
                    rawSchedule = ScheduleQueryResult(listOf(week2MondayCourse), week = 2)
                )
            )
        )

        viewModel.onHomeResumed(nextMonday)

        // Intermediate state while the new week's schedule refresh is queued/in-flight.
        val intermediate = viewModel.state.value
        assertFalse(intermediate.isLoading)
        assertTrue(intermediate.isScheduleLoading)
        assertEquals(emptyList<Schedule>(), intermediate.todayCourses)
        assertNull(intermediate.currentWeek)
        assertNull(intermediate.weekMonday)
        assertNull(intermediate.scheduleDate)
        assertNull(intermediate.scheduleError)
        assertTrue(intermediate.isScheduleLoadingFor(nextMonday))
        assertNull(intermediate.greetingCourseCountFor(nextMonday))

        advanceUntilIdle()

        val finalState = viewModel.state.value
        assertFalse(finalState.isLoading)
        assertFalse(finalState.isScheduleLoading)
        assertEquals(listOf("s3"), finalState.todayCourses.map { it.id })
        assertEquals(2, finalState.currentWeek)
        assertEquals(nextMonday, finalState.weekMonday)
        assertEquals(nextMonday, finalState.scheduleDate)
        assertFalse(finalState.isScheduleLoadingFor(nextMonday))
        assertEquals(1, finalState.greetingCourseCountFor(nextMonday))
        verify(scheduleRepository, times(1)).loadTodayScheduleSnapshot(monday)
        verify(scheduleRepository, times(1)).loadTodayScheduleSnapshot(nextMonday)
    }

    @Test
    fun resumeOnNewDayWhileFullRefreshRunningCancelsOldJobAndLoadsNewDay() = runTest {
        Dispatchers.setMain(UnconfinedTestDispatcher())
        val sunday = LocalDate.of(2026, 10, 18)
        val monday = LocalDate.of(2026, 10, 19)
        val sundayCourse = Schedule(
            id = "sun1",
            row = 0,
            column = 6,
            scheduleLength = 2,
            scheduleName = "形势与政策",
            minScheduleWeek = 1,
            maxScheduleWeek = 16,
            position = 6
        )
        val mondayCourse = Schedule(
            id = "mon2",
            row = 0,
            column = 0,
            scheduleLength = 2,
            scheduleName = "数据库原理",
            minScheduleWeek = 2,
            maxScheduleWeek = 16,
            position = 0
        )
        val week1Raw = ScheduleQueryResult(listOf(sundayCourse), week = 1)
        val week2Raw = ScheduleQueryResult(listOf(mondayCourse), week = 2)

        whenever(sessionManager.currentUsername()).thenReturn("alice")
        whenever(sessionManager.currentToken()).thenReturn("test-token")
        whenever(cardRepository.getCardInfo()).thenReturn(Result.success(null))
        whenever(announcementRepository.getAnnouncements(limit = 5)).thenReturn(Result.success(emptyList()))
        whenever(profileRepository.getProfile()).thenReturn(Result.success(UserProfileSummary(username = "alice")))
        stubChecklistSources()

        val firstRequestStarted = CompletableDeferred<Unit>()
        val firstRequestGate = CompletableDeferred<DataJsonResult<ScheduleQueryResult>>()
        val firstRequestCancelled = CompletableDeferred<Unit>()
        val secondRequestStarted = CompletableDeferred<Unit>()
        val secondRequestGate = CompletableDeferred<DataJsonResult<ScheduleQueryResult>>()
        val scheduleCalls = AtomicInteger(0)
        scheduleRepository = ScheduleRepository(
            context = mock<Context>(),
            scheduleApi = stubFakeScheduleApi { _, _ ->
                when (scheduleCalls.incrementAndGet()) {
                    1 -> {
                        firstRequestStarted.complete(Unit)
                        try {
                            firstRequestGate.await()
                        } catch (cancelled: CancellationException) {
                            firstRequestCancelled.complete(Unit)
                            throw cancelled
                        }
                    }
                    else -> {
                        secondRequestStarted.complete(Unit)
                        secondRequestGate.await()
                    }
                }
            },
            sessionManager = sessionManager
        )

        val viewModel = viewModel(todayProvider = { sunday })
        withContext(Dispatchers.Default) {
            withTimeout(5_000) {
                firstRequestStarted.await()
            }
        }

        // Resume on Monday while Sunday's initial full refresh is still running.
        viewModel.onHomeResumed(monday)
        withContext(Dispatchers.Default) {
            withTimeout(5_000) {
                firstRequestCancelled.await()
                secondRequestStarted.await()
            }
        }

        // Complete the old request gate after cancellation; its result must never be applied.
        firstRequestGate.complete(DataJsonResult(success = true, code = 200, data = week1Raw))

        val loadingState = viewModel.state.value
        assertTrue(loadingState.isLoading)
        assertEquals(emptyList<Schedule>(), loadingState.todayCourses)
        assertNull(loadingState.scheduleDate)
        assertNull(loadingState.currentWeek)
        assertNull(loadingState.weekMonday)
        assertTrue(loadingState.isScheduleLoadingFor(monday))
        assertNull(loadingState.greetingCourseCountFor(monday))

        secondRequestGate.complete(DataJsonResult(success = true, code = 200, data = week2Raw))
        withContext(Dispatchers.Default) {
            withTimeout(5_000) {
                viewModel.state.first { !it.isLoading }
            }
        }

        val finalState = viewModel.state.value
        assertFalse(finalState.isLoading)
        assertFalse(finalState.isScheduleLoading)
        assertEquals(listOf("mon2"), finalState.todayCourses.map { it.id })
        assertEquals(2, finalState.currentWeek)
        assertEquals(monday, finalState.weekMonday)
        assertEquals(monday, finalState.scheduleDate)
        assertNull(finalState.scheduleError)
        assertTrue(finalState.isScheduleCurrentFor(monday))
        assertFalse(finalState.isScheduleLoadingFor(monday))
        assertEquals(1, finalState.greetingCourseCountFor(monday))
        assertEquals(2, scheduleCalls.get())
    }

    @Test
    fun resumeOnNewDayWhileScheduleRefreshRunningCancelsOldJobAndLoadsNewDay() = runTest {
        Dispatchers.setMain(UnconfinedTestDispatcher())
        val week1Monday = LocalDate.of(2026, 10, 12)
        val week2Monday = LocalDate.of(2026, 10, 19)
        val week2Tuesday = LocalDate.of(2026, 10, 20)
        val week1Course = Schedule(
            id = "mon1",
            row = 0,
            column = 0,
            scheduleLength = 2,
            scheduleName = "移动应用开发",
            minScheduleWeek = 1,
            maxScheduleWeek = 16,
            position = 0
        )
        val week2MondayCourse = Schedule(
            id = "mon2",
            row = 0,
            column = 0,
            scheduleLength = 2,
            scheduleName = "数据库原理",
            minScheduleWeek = 2,
            maxScheduleWeek = 16,
            position = 0
        )
        val week2TuesdayCourse = Schedule(
            id = "tue2",
            row = 2,
            column = 1,
            scheduleLength = 2,
            scheduleName = "操作系统",
            minScheduleWeek = 2,
            maxScheduleWeek = 16,
            position = 8
        )
        val week1Raw = ScheduleQueryResult(listOf(week1Course), week = 1)
        val week2MondayOnlyRaw = ScheduleQueryResult(listOf(week2MondayCourse), week = 2)
        val week2TuesdayRaw = ScheduleQueryResult(listOf(week2MondayCourse, week2TuesdayCourse), week = 2)

        whenever(sessionManager.currentUsername()).thenReturn("alice")
        whenever(sessionManager.currentToken()).thenReturn("test-token")
        whenever(cardRepository.getCardInfo()).thenReturn(Result.success(null))
        whenever(announcementRepository.getAnnouncements(limit = 5)).thenReturn(Result.success(emptyList()))
        whenever(profileRepository.getProfile()).thenReturn(Result.success(UserProfileSummary(username = "alice")))
        stubChecklistSources()

        val week2MondayStarted = CompletableDeferred<Unit>()
        val week2MondayGate = CompletableDeferred<DataJsonResult<ScheduleQueryResult>>()
        val week2MondayCancelled = CompletableDeferred<Unit>()
        val week2TuesdayStarted = CompletableDeferred<Unit>()
        val week2TuesdayGate = CompletableDeferred<DataJsonResult<ScheduleQueryResult>>()
        val scheduleCalls = AtomicInteger(0)
        scheduleRepository = ScheduleRepository(
            context = mock<Context>(),
            scheduleApi = stubFakeScheduleApi { _, _ ->
                when (scheduleCalls.incrementAndGet()) {
                    1 -> DataJsonResult(success = true, code = 200, data = week1Raw)
                    2 -> {
                        week2MondayStarted.complete(Unit)
                        try {
                            week2MondayGate.await()
                        } catch (cancelled: CancellationException) {
                            week2MondayCancelled.complete(Unit)
                            throw cancelled
                        }
                    }
                    else -> {
                        week2TuesdayStarted.complete(Unit)
                        week2TuesdayGate.await()
                    }
                }
            },
            sessionManager = sessionManager
        )

        val viewModel = viewModel(todayProvider = { week1Monday })
        viewModel.onHomeResumed(week1Monday)
        withContext(Dispatchers.Default) {
            withTimeout(5_000) {
                viewModel.state.first { !it.isLoading }
            }
        }
        assertEquals(listOf("mon1"), viewModel.state.value.todayCourses.map { it.id })

        // Cross-week resume starts a schedule-only refresh for week2Monday.
        viewModel.onHomeResumed(week2Monday)
        withContext(Dispatchers.Default) {
            withTimeout(5_000) {
                week2MondayStarted.await()
            }
        }

        // Resume on week2Tuesday while week2Monday's schedule refresh is still running.
        viewModel.onHomeResumed(week2Tuesday)
        withContext(Dispatchers.Default) {
            withTimeout(5_000) {
                week2MondayCancelled.await()
                week2TuesdayStarted.await()
            }
        }

        week2MondayGate.complete(DataJsonResult(success = true, code = 200, data = week2MondayOnlyRaw))

        val loadingState = viewModel.state.value
        assertFalse(loadingState.isLoading)
        assertTrue(loadingState.isScheduleLoading)
        assertEquals(emptyList<Schedule>(), loadingState.todayCourses)
        assertNull(loadingState.scheduleDate)
        assertNull(loadingState.currentWeek)
        assertNull(loadingState.weekMonday)
        assertTrue(loadingState.isScheduleLoadingFor(week2Tuesday))
        assertNull(loadingState.greetingCourseCountFor(week2Tuesday))

        week2TuesdayGate.complete(DataJsonResult(success = true, code = 200, data = week2TuesdayRaw))
        withContext(Dispatchers.Default) {
            withTimeout(5_000) {
                viewModel.state.first { !it.isScheduleLoading }
            }
        }

        val finalState = viewModel.state.value
        assertFalse(finalState.isLoading)
        assertFalse(finalState.isScheduleLoading)
        assertEquals(listOf("tue2"), finalState.todayCourses.map { it.id })
        assertEquals(2, finalState.currentWeek)
        assertEquals(week2Monday, finalState.weekMonday)
        assertEquals(week2Tuesday, finalState.scheduleDate)
        assertNull(finalState.scheduleError)
        assertTrue(finalState.isScheduleCurrentFor(week2Tuesday))
        assertFalse(finalState.isScheduleLoadingFor(week2Tuesday))
        assertEquals(1, finalState.greetingCourseCountFor(week2Tuesday))
        assertEquals(3, scheduleCalls.get())
    }

    @Test
    fun delayedSundayResponseAcrossMidnightIsLabelledWithRequestDateAndMondayLoadsNewWeek() = runTest {
        Dispatchers.setMain(UnconfinedTestDispatcher())
        val week1Monday = LocalDate.of(2026, 10, 12)
        val sunday = LocalDate.of(2026, 10, 18)
        val nextMonday = LocalDate.of(2026, 10, 19)
        val sundayCourse = Schedule(
            id = "sun1",
            row = 0,
            column = 6,
            scheduleLength = 2,
            scheduleName = "形势与政策",
            minScheduleWeek = 1,
            maxScheduleWeek = 16,
            position = 6
        )
        val week2MondayCourse = Schedule(
            id = "mon2",
            row = 0,
            column = 0,
            scheduleLength = 2,
            scheduleName = "数据库原理",
            minScheduleWeek = 2,
            maxScheduleWeek = 16,
            position = 0
        )
        val week1Raw = ScheduleQueryResult(listOf(sundayCourse), week = 1)
        val week2Raw = ScheduleQueryResult(listOf(week2MondayCourse), week = 2)

        whenever(sessionManager.currentUsername()).thenReturn("alice")
        whenever(sessionManager.currentToken()).thenReturn("test-token")
        whenever(cardRepository.getCardInfo()).thenReturn(Result.success(null))
        whenever(announcementRepository.getAnnouncements(limit = 5)).thenReturn(Result.success(emptyList()))
        whenever(profileRepository.getProfile()).thenReturn(Result.success(UserProfileSummary(username = "alice")))
        stubChecklistSources()

        val sundayRequestStarted = CompletableDeferred<Unit>()
        val sundayRequestGate = CompletableDeferred<DataJsonResult<ScheduleQueryResult>>()
        val mondayRequestStarted = CompletableDeferred<Unit>()
        val mondayRequestGate = CompletableDeferred<DataJsonResult<ScheduleQueryResult>>()
        val scheduleCalls = AtomicInteger(0)
        scheduleRepository = ScheduleRepository(
            context = mock<Context>(),
            scheduleApi = stubFakeScheduleApi { _, _ ->
                when (scheduleCalls.incrementAndGet()) {
                    1 -> {
                        sundayRequestStarted.complete(Unit)
                        sundayRequestGate.await()
                    }
                    else -> {
                        mondayRequestStarted.complete(Unit)
                        mondayRequestGate.await()
                    }
                }
            },
            sessionManager = sessionManager
        )

        var currentCampusDate = sunday
        val viewModel = viewModel(todayProvider = { currentCampusDate })
        viewModel.onHomeResumed(sunday)
        withContext(Dispatchers.Default) {
            withTimeout(5_000) {
                sundayRequestStarted.await()
            }
        }

        // Midnight passes to Monday before Sunday's week-1 response arrives.
        currentCampusDate = nextMonday
        sundayRequestGate.complete(DataJsonResult(success = true, code = 200, data = week1Raw))
        withContext(Dispatchers.Default) {
            withTimeout(5_000) {
                viewModel.state.first { !it.isLoading }
            }
        }

        // Delayed response stays labelled with its request date (Sunday / week 1), never Monday.
        val afterDelayedSunday = viewModel.state.value
        assertEquals(listOf("sun1"), afterDelayedSunday.todayCourses.map { it.id })
        assertEquals(1, afterDelayedSunday.currentWeek)
        assertEquals(week1Monday, afterDelayedSunday.weekMonday)
        assertEquals(sunday, afterDelayedSunday.scheduleDate)
        assertTrue(afterDelayedSunday.isScheduleCurrentFor(sunday))
        assertFalse(afterDelayedSunday.isScheduleCurrentFor(nextMonday))
        assertTrue(afterDelayedSunday.isScheduleLoadingFor(nextMonday))
        assertNull(afterDelayedSunday.greetingCourseCountFor(nextMonday))

        // Resuming on Monday sees the week-1 label does not match Monday's week and loads week 2.
        viewModel.onHomeResumed(nextMonday)
        withContext(Dispatchers.Default) {
            withTimeout(5_000) {
                mondayRequestStarted.await()
            }
        }

        val loadingMonday = viewModel.state.value
        assertFalse(loadingMonday.isLoading)
        assertTrue(loadingMonday.isScheduleLoading)
        assertEquals(emptyList<Schedule>(), loadingMonday.todayCourses)
        assertNull(loadingMonday.currentWeek)
        assertNull(loadingMonday.weekMonday)
        assertNull(loadingMonday.scheduleDate)
        assertTrue(loadingMonday.isScheduleLoadingFor(nextMonday))
        assertNull(loadingMonday.greetingCourseCountFor(nextMonday))

        mondayRequestGate.complete(DataJsonResult(success = true, code = 200, data = week2Raw))
        withContext(Dispatchers.Default) {
            withTimeout(5_000) {
                viewModel.state.first { !it.isScheduleLoading }
            }
        }

        val mondayState = viewModel.state.value
        assertFalse(mondayState.isLoading)
        assertFalse(mondayState.isScheduleLoading)
        assertEquals(listOf("mon2"), mondayState.todayCourses.map { it.id })
        assertEquals(2, mondayState.currentWeek)
        assertEquals(nextMonday, mondayState.weekMonday)
        assertEquals(nextMonday, mondayState.scheduleDate)
        assertNull(mondayState.scheduleError)
        assertTrue(mondayState.isScheduleCurrentFor(nextMonday))
        assertFalse(mondayState.isScheduleLoadingFor(nextMonday))
        assertEquals(1, mondayState.greetingCourseCountFor(nextMonday))
        assertEquals(2, scheduleCalls.get())
    }

    @Test
    fun sectionTimesAreCachedPerSessionAndReloadedOnNewToken() = runTest(testDispatcher) {
        val calls = AtomicInteger(0)
        val seedTimes = SectionTimesResult(
            version = "2026.12.07",
            effectiveFrom = "2026-09-01",
            reference = true,
            timeZone = "Asia/Shanghai",
            defaultCampus = "haizhu",
            campuses = listOf(
                SectionTimesCampus(
                    id = "haizhu",
                    name = "海珠校区",
                    periods = listOf(SectionPeriodTime(1, "08:30", "09:10"))
                )
            )
        )
        val fakeApi = stubFakeScheduleApi(
            onQuerySectionTimes = {
                calls.incrementAndGet()
                DataJsonResult(success = true, code = 200, data = seedTimes)
            },
            onQuerySchedule = { _, _ ->
                DataJsonResult(success = true, code = 200, data = ScheduleQueryResult(emptyList(), 1))
            }
        )
        val context: Context = mock()
        whenever(sessionManager.currentToken()).thenReturn("token-session-1")
        val repository = ScheduleRepository(context, fakeApi, sessionManager)

        val first = repository.loadSectionTimes()
        val second = repository.loadSectionTimes()
        assertEquals(seedTimes, first.getOrNull())
        assertEquals(seedTimes, second.getOrNull())
        assertEquals(1, calls.get())

        whenever(sessionManager.currentToken()).thenReturn("token-session-2")
        val afterRelogin = repository.loadSectionTimes()
        assertEquals(seedTimes, afterRelogin.getOrNull())
        assertEquals(2, calls.get())
    }

    @Test
    fun homeViewModelLoadsSectionTimesAndFallsBackGracefullyOnFailure() = runTest(testDispatcher) {
        val seedTimes = SectionTimesResult(
            version = "2026.12.07",
            defaultCampus = "haizhu",
            campuses = listOf(
                SectionTimesCampus(
                    id = "haizhu",
                    name = "海珠校区",
                    periods = listOf(SectionPeriodTime(1, "08:30", "09:10"))
                )
            )
        )
        whenever(sessionManager.currentUsername()).thenReturn("alice")
        whenever(scheduleRepository.loadTodayScheduleSnapshot(defaultTestDate)).thenReturn(
            Result.success(
                TodayScheduleSnapshot(
                    courses = listOf(Schedule(id = "c1", row = 0, scheduleLength = 2)),
                    week = 8,
                    weekMonday = defaultTestDate,
                    date = defaultTestDate
                )
            )
        )
        whenever(scheduleRepository.loadSectionTimes()).thenReturn(
            Result.failure(IllegalStateException("offline"))
        )
        whenever(cardRepository.getCardInfo()).thenReturn(Result.success(null))
        whenever(announcementRepository.getAnnouncements(limit = 5)).thenReturn(Result.success(emptyList()))
        whenever(profileRepository.getProfile()).thenReturn(Result.success(UserProfileSummary(username = "alice")))
        stubChecklistSources()

        val vm = viewModel()
        advanceUntilIdle()
        assertNull(vm.state.value.sectionTimes)
        assertNull(vm.state.value.scheduleError)

        whenever(scheduleRepository.loadSectionTimes()).thenReturn(Result.success(seedTimes))
        vm.onHomeResumed(defaultTestDate)
        advanceUntilIdle()
        assertEquals(seedTimes, vm.state.value.sectionTimes)
    }

    @Test
    fun onCourseEndTimerFiredOnSameDayDoesNotRefreshChecklistOrSchedule() = runTest(testDispatcher) {
        val monday = LocalDate.of(2026, 10, 12)
        val mondayCourse = Schedule(
            id = "s1",
            row = 0,
            column = 0,
            scheduleLength = 2,
            scheduleName = "移动应用开发",
            minScheduleWeek = 1,
            maxScheduleWeek = 16,
            position = 0
        )

        whenever(sessionManager.currentUsername()).thenReturn("alice")
        whenever(scheduleRepository.loadTodayScheduleSnapshot(monday)).thenReturn(
            Result.success(
                TodayScheduleSnapshot(
                    courses = listOf(mondayCourse),
                    week = 1,
                    weekMonday = monday,
                    date = monday,
                    rawSchedule = ScheduleQueryResult(listOf(mondayCourse), week = 1)
                )
            )
        )
        whenever(cardRepository.getCardInfo()).thenReturn(Result.success(null))
        whenever(announcementRepository.getAnnouncements(limit = 5)).thenReturn(Result.success(emptyList()))
        whenever(profileRepository.getProfile()).thenReturn(Result.success(UserProfileSummary(username = "alice")))
        stubChecklistSources()

        val vm = viewModel(todayProvider = { monday })
        vm.onHomeResumed(monday)
        advanceUntilIdle()

        verify(scheduleRepository, times(1)).loadTodayScheduleSnapshot(monday)
        verify(messagesRepository, times(1)).getCategoryUnreadCounts()
        verify(announcementRepository, times(1)).getUnreadCount()
        verify(deliveryRepository, times(1)).getMine()

        vm.onCourseEndTimerFired(monday)
        advanceUntilIdle()

        verify(scheduleRepository, times(1)).loadTodayScheduleSnapshot(monday)
        verify(messagesRepository, times(1)).getCategoryUnreadCounts()
        verify(announcementRepository, times(1)).getUnreadCount()
        verify(deliveryRepository, times(1)).getMine()
    }

    @Test
    fun onCourseEndTimerFiredOnNextDaySameWeekReselectsWithoutRefreshingChecklist() = runTest(testDispatcher) {
        val monday = LocalDate.of(2026, 10, 12)
        val wednesday = LocalDate.of(2026, 10, 14)
        val mondayCourse = Schedule(
            id = "s1",
            row = 0,
            column = 0,
            scheduleLength = 2,
            scheduleName = "移动应用开发",
            minScheduleWeek = 1,
            maxScheduleWeek = 16,
            position = 0
        )
        val wednesdayCourse = Schedule(
            id = "s2",
            row = 2,
            column = 2,
            scheduleLength = 2,
            scheduleName = "计算机网络",
            minScheduleWeek = 1,
            maxScheduleWeek = 16,
            position = 16
        )
        val week1Raw = ScheduleQueryResult(listOf(mondayCourse, wednesdayCourse), week = 1)

        whenever(sessionManager.currentUsername()).thenReturn("alice")
        whenever(scheduleRepository.loadTodayScheduleSnapshot(monday)).thenReturn(
            Result.success(
                TodayScheduleSnapshot(
                    courses = listOf(mondayCourse),
                    week = 1,
                    weekMonday = monday,
                    date = monday,
                    rawSchedule = week1Raw
                )
            )
        )
        whenever(cardRepository.getCardInfo()).thenReturn(Result.success(null))
        whenever(announcementRepository.getAnnouncements(limit = 5)).thenReturn(Result.success(emptyList()))
        whenever(profileRepository.getProfile()).thenReturn(Result.success(UserProfileSummary(username = "alice")))
        stubChecklistSources()

        val vm = viewModel(todayProvider = { monday })
        vm.onHomeResumed(monday)
        advanceUntilIdle()

        vm.onCourseEndTimerFired(wednesday)
        advanceUntilIdle()

        assertEquals(listOf("s2"), vm.state.value.todayCourses.map { it.id })
        assertEquals(wednesday, vm.state.value.scheduleDate)
        verify(messagesRepository, times(1)).getCategoryUnreadCounts()
        verify(announcementRepository, times(1)).getUnreadCount()
        verify(deliveryRepository, times(1)).getMine()
    }
}
