package cn.gdeiassistant.ui.notice

import cn.gdeiassistant.MainDispatcherRule
import cn.gdeiassistant.ui.TrackedViewModels
import android.app.Application
import androidx.lifecycle.SavedStateHandle
import cn.gdeiassistant.data.AnnouncementRepository
import cn.gdeiassistant.model.DataJsonResult
import cn.gdeiassistant.model.JsonResult
import cn.gdeiassistant.network.api.AnnouncementApi
import cn.gdeiassistant.network.api.AnnouncementDto
import cn.gdeiassistant.network.api.InformationDto
import cn.gdeiassistant.ui.awaitViewModelIdle
import java.util.concurrent.atomic.AtomicInteger
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.mockito.kotlin.any
import org.mockito.kotlin.mock
import org.mockito.kotlin.whenever

@OptIn(ExperimentalCoroutinesApi::class)
class NoticeViewModelTest {

    @get:Rule val mainDispatcher = MainDispatcherRule()

    private val viewModels = TrackedViewModels()

    private lateinit var application: Application

    @Before
    fun setUp() {
        application = mock()
        whenever(application.getString(any())).thenReturn("fallback")
    }

    @After
    fun tearDown() {
        viewModels.cancelAll()
    }

    private fun fakeApi(
        onPage: suspend (start: Int, size: Int) -> DataJsonResult<List<AnnouncementDto>> = { _, _ ->
            DataJsonResult(success = true, code = 200, data = emptyList())
        },
        onDetail: suspend (id: String) -> DataJsonResult<AnnouncementDto> = {
            DataJsonResult(success = false, code = 404, message = "not found")
        },
        onRead: suspend (id: String) -> JsonResult = { JsonResult(success = true) },
        onReadAll: suspend () -> JsonResult = { JsonResult(success = true) },
        onUnread: suspend () -> Int? = { 0 }
    ): AnnouncementApi = object : AnnouncementApi {
        override suspend fun queryAnnouncementPage(start: Int, size: Int): DataJsonResult<List<AnnouncementDto>> =
            onPage(start, size)

        override suspend fun queryAnnouncementDetail(id: String): DataJsonResult<AnnouncementDto> =
            onDetail(id)

        override suspend fun markAnnouncementRead(id: String): JsonResult = onRead(id)

        override suspend fun getUnreadCount(): DataJsonResult<Int> =
            onUnread().let { DataJsonResult(success = it != null, code = if (it != null) 200 else 500, data = it) }

        override suspend fun markAllAnnouncementsRead(): JsonResult = onReadAll()

        override suspend fun getInformation(): DataJsonResult<InformationDto> =
            DataJsonResult(success = true, code = 200, data = InformationDto())
    }

    @Test
    fun openingANoticeMarksItReadAndAFailedReceiptStaysSilent() = runTest {
        val receipts = mutableListOf<String>()
        fun open(id: String): NoticeDetailViewModel = viewModels.track(NoticeDetailViewModel(
            savedStateHandle = SavedStateHandle(mapOf("noticeId" to id)),
            announcementRepository = AnnouncementRepository(
                context = application,
                announcementApi = fakeApi(
                    onDetail = {
                        if (it == "a1") DataJsonResult(success = true, code = 200, data = AnnouncementDto(id = it, title = "通知"))
                        else DataJsonResult(success = false, code = 404, message = "not found")
                    },
                    onRead = {
                        receipts += it
                        JsonResult(success = false, code = 500, message = "receipt failed")
                    }
                )
            ),
            application = application
        ))

        val shown = open("a1")
        shown.awaitViewModelIdle()
        val missing = open("gone")
        missing.awaitViewModelIdle()

        assertEquals("通知", shown.state.value.detail?.title)
        assertNull(shown.state.value.error)
        assertEquals("not found", missing.state.value.error)
        assertEquals(listOf("a1"), receipts)
    }

    @Test
    fun markingAllNoticesReadClearsTheCountOnlyOnceItSucceeds() = runTest {
        var unread = 3
        var offline = false
        val viewModel = viewModels.track(NoticeListViewModel(AnnouncementRepository(
            context = application,
            announcementApi = fakeApi(
                onUnread = { unread.takeUnless { offline } },
                onReadAll = {
                    if (!offline) unread = 0
                    JsonResult(success = !offline, code = if (offline) 500 else 200)
                }
            )
        )))
        viewModel.refreshUnreadCount()
        viewModel.awaitViewModelIdle()
        assertEquals(3, viewModel.state.value.unreadCount)

        offline = true
        viewModel.markAllRead()
        viewModel.awaitViewModelIdle()
        assertEquals(3, viewModel.state.value.unreadCount)

        offline = false
        viewModel.markAllRead()
        viewModel.awaitViewModelIdle()
        assertEquals(0, viewModel.state.value.unreadCount)
        assertEquals(0, unread)
    }

    @Test
    fun noticeListSeparatesErrorFromEmptyAndPreservesItemsOnFailedRefresh() = runTest {
        val calls = AtomicInteger(0)
        val repository = AnnouncementRepository(
            context = application,
            announcementApi = fakeApi(
                onPage = { _, _ ->
                    when (calls.incrementAndGet()) {
                        1 -> DataJsonResult(success = false, code = 500, message = "公告加载失败")
                        2 -> DataJsonResult(
                            success = true,
                            code = 200,
                            data = listOf(AnnouncementDto(id = "n1", title = "期末考试安排", content = "正文", publishTime = "2026-12-07"))
                        )
                        else -> DataJsonResult(success = false, code = 500, message = "公告刷新失败")
                    }
                }
            )
        )
        val viewModel = viewModels.track(NoticeListViewModel(repository))
        viewModel.awaitViewModelIdle()

        assertTrue(viewModel.state.value.hasError)
        assertTrue(viewModel.state.value.notices.isEmpty())
        assertEquals("公告加载失败", viewModel.state.value.error)

        viewModel.load()
        viewModel.awaitViewModelIdle()
        assertFalse(viewModel.state.value.hasError)
        assertEquals(listOf("n1"), viewModel.state.value.notices.map { it.id })

        // Failed refresh keeps existing notices and exposes error for retry banner.
        viewModel.load()
        viewModel.awaitViewModelIdle()
        assertTrue(viewModel.state.value.hasError)
        assertEquals(listOf("n1"), viewModel.state.value.notices.map { it.id })
        assertEquals("公告刷新失败", viewModel.state.value.error)
    }

    @Test
    fun noticeListLatestRequestWinsOnStaleSuccessAndStaleFailure() = runTest {
        val calls = AtomicInteger(0)
        val staleOkStarted = CompletableDeferred<Unit>()
        val staleOkGate = CompletableDeferred<Unit>()
        val staleFailStarted = CompletableDeferred<Unit>()
        val staleFailGate = CompletableDeferred<Unit>()

        val repository = AnnouncementRepository(
            context = application,
            announcementApi = fakeApi(
                onPage = { _, _ ->
                    when (calls.incrementAndGet()) {
                        1 -> DataJsonResult(
                            success = true,
                            code = 200,
                            data = listOf(AnnouncementDto(id = "init", title = "初始", content = "c", publishTime = "t"))
                        )
                        2 -> {
                            staleOkStarted.complete(Unit)
                            staleOkGate.await()
                            DataJsonResult(
                                success = true,
                                code = 200,
                                data = listOf(AnnouncementDto(id = "stale", title = "旧数据", content = "c", publishTime = "t"))
                            )
                        }
                        3 -> {
                            staleFailStarted.complete(Unit)
                            staleFailGate.await()
                            DataJsonResult(success = false, code = 500, message = "旧请求失败")
                        }
                        else -> DataJsonResult(
                            success = true,
                            code = 200,
                            data = listOf(AnnouncementDto(id = "fresh", title = "最新公告", content = "c", publishTime = "t"))
                        )
                    }
                }
            )
        )
        val viewModel = viewModels.track(NoticeListViewModel(repository))
        viewModel.awaitViewModelIdle()

        viewModel.load()
        staleOkStarted.await()

        viewModel.load()
        staleFailStarted.await()

        viewModel.load()
        viewModel.state.first { !it.isLoading && it.notices.firstOrNull()?.id == "fresh" }

        staleOkGate.complete(Unit)
        staleFailGate.complete(Unit)
        viewModel.awaitViewModelIdle()

        assertEquals(listOf("fresh"), viewModel.state.value.notices.map { it.id })
        assertFalse(viewModel.state.value.hasError)
        assertNull(viewModel.state.value.error)
    }

    @Test
    fun noticeDetailPreservesContentOnFailedRefreshAndLatestRequestWins() = runTest {
        val calls = AtomicInteger(0)
        val staleStarted = CompletableDeferred<Unit>()
        val staleGate = CompletableDeferred<Unit>()

        val repository = AnnouncementRepository(
            context = application,
            announcementApi = fakeApi(
                onDetail = {
                    when (calls.incrementAndGet()) {
                        1 -> DataJsonResult(
                            success = true,
                            code = 200,
                            data = AnnouncementDto(id = "a1", title = "初版通知", content = "初版正文", publishTime = "2026-12-07")
                        )
                        2 -> DataJsonResult(success = false, code = 500, message = "详情刷新失败")
                        3 -> {
                            staleStarted.complete(Unit)
                            staleGate.await()
                            DataJsonResult(
                                success = true,
                                code = 200,
                                data = AnnouncementDto(id = "a1", title = "旧版通知", content = "旧正文", publishTime = "2026-12-07")
                            )
                        }
                        else -> DataJsonResult(
                            success = true,
                            code = 200,
                            data = AnnouncementDto(id = "a1", title = "新版通知", content = "新正文", publishTime = "2026-12-07")
                        )
                    }
                }
            )
        )
        val viewModel = viewModels.track(NoticeDetailViewModel(
            savedStateHandle = SavedStateHandle(mapOf("noticeId" to "a1")),
            announcementRepository = repository,
            application = application
        ))
        viewModel.awaitViewModelIdle()
        assertEquals("初版通知", viewModel.state.value.detail?.title)

        // Failed refresh keeps loaded detail and sets error for retry banner.
        viewModel.refresh()
        viewModel.awaitViewModelIdle()
        assertNotNull(viewModel.state.value.detail)
        assertEquals("初版通知", viewModel.state.value.detail?.title)
        assertEquals("详情刷新失败", viewModel.state.value.error)

        // Latest request wins over stale in-flight refresh.
        viewModel.refresh()
        staleStarted.await()
        viewModel.refresh()
        viewModel.state.first { !it.isLoading && it.detail?.title == "新版通知" }
        staleGate.complete(Unit)
        viewModel.awaitViewModelIdle()

        assertEquals("新版通知", viewModel.state.value.detail?.title)
        assertNull(viewModel.state.value.error)
    }
}
