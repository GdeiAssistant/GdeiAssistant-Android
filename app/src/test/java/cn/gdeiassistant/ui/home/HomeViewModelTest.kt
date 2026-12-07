package cn.gdeiassistant.ui.home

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
import cn.gdeiassistant.model.UserProfileSummary
import cn.gdeiassistant.network.api.DeliveryApi
import cn.gdeiassistant.network.api.DeliveryDetailDto
import cn.gdeiassistant.network.api.DeliveryMineDto
import cn.gdeiassistant.network.api.DeliveryOrderDto
import cn.gdeiassistant.network.api.DeliveryPublishDto
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.first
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
import org.junit.Before
import org.junit.Test
import org.mockito.kotlin.mock
import org.mockito.kotlin.times
import org.mockito.kotlin.verify
import org.mockito.kotlin.whenever

@OptIn(ExperimentalCoroutinesApi::class)
class HomeViewModelTest {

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
    }

    @After
    fun tearDown() {
        Dispatchers.resetMain()
    }

    private fun viewModel() = HomeViewModel(
        scheduleRepository,
        cardRepository,
        announcementRepository,
        messagesRepository,
        deliveryRepository,
        profileRepository,
        sessionManager
    )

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
        whenever(scheduleRepository.loadTodayScheduleSnapshot()).thenReturn(
            Result.success(
                TodayScheduleSnapshot(
                    courses = listOf(
                        Schedule(id = "b", position = 3),
                        Schedule(id = "a", position = 1),
                        Schedule(id = "c", position = null)
                    ),
                    week = 8,
                    weekMonday = LocalDate.of(2026, 10, 12)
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
        assertEquals(LocalDate.of(2026, 10, 12), state.weekMonday)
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
        whenever(scheduleRepository.loadTodayScheduleSnapshot()).thenReturn(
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
        whenever(scheduleRepository.loadTodayScheduleSnapshot()).thenReturn(Result.failure(IllegalStateException()))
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
        whenever(scheduleRepository.loadTodayScheduleSnapshot()).thenReturn(Result.failure(IllegalStateException("课表加载失败")))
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

    @Test
    fun refreshChecklistUpdatesCountsWithoutReloadingSchedule() = runTest(testDispatcher) {
        whenever(sessionManager.currentUsername()).thenReturn("alice")
        whenever(scheduleRepository.loadTodayScheduleSnapshot()).thenReturn(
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
        verify(scheduleRepository, times(1)).loadTodayScheduleSnapshot()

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
        verify(scheduleRepository, times(1)).loadTodayScheduleSnapshot()
    }

    @Test
    fun overlappingChecklistRefreshCancelsStaleLoadSoLatestServerStateWins() = runTest {
        Dispatchers.setMain(UnconfinedTestDispatcher())
        whenever(sessionManager.currentUsername()).thenReturn("alice")
        whenever(scheduleRepository.loadTodayScheduleSnapshot()).thenReturn(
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
        whenever(scheduleRepository.loadTodayScheduleSnapshot()).thenReturn(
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
        whenever(scheduleRepository.loadTodayScheduleSnapshot()).thenReturn(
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

        val viewModel = viewModel()
        // Initial ON_RESUME on cold start does not duplicate the initial load.
        viewModel.onHomeResumed(monday)
        advanceUntilIdle()

        assertEquals(listOf("s1"), viewModel.state.value.todayCourses.map { it.id })
        verify(scheduleRepository, times(1)).loadTodayScheduleSnapshot()

        // Resuming the next morning (Tuesday, same week) clears Monday's course without a network fetch.
        viewModel.onHomeResumed(tuesday)
        advanceUntilIdle()

        assertEquals(emptyList<Schedule>(), viewModel.state.value.todayCourses)
        assertEquals(1, viewModel.state.value.currentWeek)
        verify(scheduleRepository, times(1)).loadTodayScheduleSnapshot()

        // Resuming on Wednesday (same week) picks Wednesday's course from the cached weekly timetable.
        viewModel.onHomeResumed(wednesday)
        advanceUntilIdle()

        assertEquals(listOf("s2"), viewModel.state.value.todayCourses.map { it.id })
        verify(scheduleRepository, times(1)).loadTodayScheduleSnapshot()

        // Resuming in the next teaching week refreshes the timetable from the repository.
        whenever(scheduleRepository.loadTodayScheduleSnapshot()).thenReturn(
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
        verify(scheduleRepository, times(2)).loadTodayScheduleSnapshot()
    }
}
