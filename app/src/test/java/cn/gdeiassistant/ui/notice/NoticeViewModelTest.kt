package cn.gdeiassistant.ui.notice

import cn.gdeiassistant.ui.TrackedViewModels
import android.app.Application
import androidx.lifecycle.SavedStateHandle
import cn.gdeiassistant.data.AnnouncementRepository
import cn.gdeiassistant.model.DataJsonResult
import cn.gdeiassistant.network.api.AnnouncementApi
import cn.gdeiassistant.network.api.AnnouncementDto
import cn.gdeiassistant.network.api.InformationDto
import cn.gdeiassistant.ui.awaitViewModelIdle
import java.util.concurrent.atomic.AtomicInteger
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeout
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.mockito.kotlin.any
import org.mockito.kotlin.mock
import org.mockito.kotlin.whenever

@OptIn(ExperimentalCoroutinesApi::class)
class NoticeViewModelTest {

    private val viewModels = TrackedViewModels()

    private lateinit var application: Application

    @Before
    fun setUp() {
        Dispatchers.setMain(UnconfinedTestDispatcher())
        application = mock()
        whenever(application.getString(any())).thenReturn("fallback")
    }

    @After
    fun tearDown() {
        viewModels.cancelAll()
        Dispatchers.resetMain()
    }

    private fun fakeApi(
        onPage: suspend (start: Int, size: Int) -> DataJsonResult<List<AnnouncementDto>> = { _, _ ->
            DataJsonResult(success = true, code = 200, data = emptyList())
        },
        onDetail: suspend (id: String) -> DataJsonResult<AnnouncementDto> = {
            DataJsonResult(success = false, code = 404, message = "not found")
        }
    ): AnnouncementApi = object : AnnouncementApi {
        override suspend fun queryAnnouncementPage(start: Int, size: Int): DataJsonResult<List<AnnouncementDto>> =
            onPage(start, size)

        override suspend fun queryAnnouncementDetail(id: String): DataJsonResult<AnnouncementDto> =
            onDetail(id)

        override suspend fun getUnreadCount(): DataJsonResult<Int> =
            DataJsonResult(success = true, code = 200, data = 0)

        override suspend fun getInformation(): DataJsonResult<InformationDto> =
            DataJsonResult(success = true, code = 200, data = InformationDto())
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
        withContext(Dispatchers.Default) { withTimeout(5_000) { staleOkStarted.await() } }

        viewModel.load()
        withContext(Dispatchers.Default) { withTimeout(5_000) { staleFailStarted.await() } }

        viewModel.load()
        withContext(Dispatchers.Default) {
            withTimeout(5_000) { viewModel.state.first { !it.isLoading && it.notices.firstOrNull()?.id == "fresh" } }
        }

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
        withContext(Dispatchers.Default) { withTimeout(5_000) { staleStarted.await() } }
        viewModel.refresh()
        withContext(Dispatchers.Default) {
            withTimeout(5_000) { viewModel.state.first { !it.isLoading && it.detail?.title == "新版通知" } }
        }
        staleGate.complete(Unit)
        viewModel.awaitViewModelIdle()

        assertEquals("新版通知", viewModel.state.value.detail?.title)
        assertNull(viewModel.state.value.error)
    }
}
