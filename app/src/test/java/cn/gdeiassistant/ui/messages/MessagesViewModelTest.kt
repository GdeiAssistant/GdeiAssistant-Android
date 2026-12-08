package cn.gdeiassistant.ui.messages

import cn.gdeiassistant.ui.TrackedViewModels
import android.content.Context
import cn.gdeiassistant.data.AnnouncementRepository
import cn.gdeiassistant.data.MessagesRepository
import cn.gdeiassistant.data.NewsRepository
import cn.gdeiassistant.data.SocialSessionCoordinator
import cn.gdeiassistant.model.DataJsonResult
import cn.gdeiassistant.model.JsonResult
import cn.gdeiassistant.network.api.AnnouncementApi
import cn.gdeiassistant.network.api.AnnouncementDto
import cn.gdeiassistant.network.api.InformationDto
import cn.gdeiassistant.network.api.InteractionMessageDto
import cn.gdeiassistant.network.api.MessageApi
import cn.gdeiassistant.network.api.MessageCategoryUnreadDto
import cn.gdeiassistant.network.api.NewsItemDto
import cn.gdeiassistant.network.api.NoticeApi
import cn.gdeiassistant.ui.awaitViewModelJobsExcept
import cn.gdeiassistant.ui.cancelViewModelScope
import cn.gdeiassistant.ui.snapshotViewModelJobs
import java.util.concurrent.atomic.AtomicInteger
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.async
import kotlinx.coroutines.flow.MutableStateFlow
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
class MessagesViewModelTest {

    private val viewModels = TrackedViewModels()

    private lateinit var context: Context
    private lateinit var unreadTotalFlow: MutableStateFlow<Int>
    private lateinit var sessionVersionFlow: MutableStateFlow<Long>
    private lateinit var socialSessionCoordinator: SocialSessionCoordinator

    @Before
    fun setUp() {
        Dispatchers.setMain(UnconfinedTestDispatcher())
        context = mock()
        whenever(context.getString(any())).thenReturn("fallback")
        unreadTotalFlow = MutableStateFlow(0)
        sessionVersionFlow = MutableStateFlow(0L)
        socialSessionCoordinator = mock()
        whenever(socialSessionCoordinator.unreadTotal).thenReturn(unreadTotalFlow)
        whenever(socialSessionCoordinator.sessionVersion).thenReturn(sessionVersionFlow)
    }

    @After
    fun tearDown() {
        viewModels.cancelAll()
        Dispatchers.resetMain()
    }

    private fun fakeNoticeApi(
        onList: suspend (type: Int, start: Int, size: Int) -> DataJsonResult<List<NewsItemDto>> = { type, _, _ ->
            if (type == 1) {
                DataJsonResult(
                    success = true,
                    code = 200,
                    data = listOf(NewsItemDto(id = "n1", type = 1, title = "校园新闻", publishDate = "2026-12-07", content = "正文"))
                )
            } else {
                DataJsonResult(success = true, code = 200, data = emptyList())
            }
        }
    ): NoticeApi = object : NoticeApi {
        override suspend fun queryNewsList(type: Int, start: Int, size: Int): DataJsonResult<List<NewsItemDto>> =
            onList(type, start, size)

        override suspend fun queryNewsDetail(id: String): DataJsonResult<NewsItemDto> =
            DataJsonResult(success = false, code = 404, message = "unused")
    }

    private fun fakeAnnouncementApi(
        onPage: suspend (start: Int, size: Int) -> DataJsonResult<List<AnnouncementDto>> = { _, _ ->
            DataJsonResult(
                success = true,
                code = 200,
                data = listOf(AnnouncementDto(id = "a1", title = "教学公告", content = "正文", publishTime = "2026-12-07 09:00"))
            )
        }
    ): AnnouncementApi = object : AnnouncementApi {
        override suspend fun queryAnnouncementPage(start: Int, size: Int): DataJsonResult<List<AnnouncementDto>> =
            onPage(start, size)

        override suspend fun queryAnnouncementDetail(id: String): DataJsonResult<AnnouncementDto> =
            DataJsonResult(success = false, code = 404, message = "unused")

        override suspend fun getUnreadCount(): DataJsonResult<Int> =
            DataJsonResult(success = true, code = 200, data = 0)

        override suspend fun getInformation(): DataJsonResult<InformationDto> =
            DataJsonResult(success = true, code = 200, data = InformationDto())
    }

    private fun fakeMessageApi(
        onInteractions: suspend (start: Int, size: Int) -> DataJsonResult<List<InteractionMessageDto>> = { _, _ ->
            DataJsonResult(
                success = true,
                code = 200,
                data = listOf(
                    InteractionMessageDto(
                        id = "m1",
                        title = "新评论",
                        content = "有人回复了你",
                        createdAt = "2026-12-07 10:00",
                        isRead = false
                    )
                )
            )
        },
        onUnreadCount: suspend () -> DataJsonResult<Int> = {
            DataJsonResult(success = true, code = 200, data = 1)
        },
        onMarkRead: suspend (id: String) -> JsonResult = { JsonResult(success = true, code = 200) },
        onMarkAllRead: suspend () -> JsonResult = { JsonResult(success = true, code = 200) }
    ): MessageApi = object : MessageApi {
        override suspend fun getInteractionMessages(start: Int, size: Int): DataJsonResult<List<InteractionMessageDto>> =
            onInteractions(start, size)

        override suspend fun getUnreadCount(): DataJsonResult<Int> = onUnreadCount()

        override suspend fun getCategoryUnreadCounts(): DataJsonResult<MessageCategoryUnreadDto> =
            DataJsonResult(success = true, code = 200, data = MessageCategoryUnreadDto(0, 0))

        override suspend fun markMessageRead(id: String): JsonResult = onMarkRead(id)

        override suspend fun markAllRead(): JsonResult = onMarkAllRead()
    }

    @Test
    fun tabSelectionUnreadCountsAndErrorVsRetryBannerBehaveCorrectly() = runTest {
        val calls = AtomicInteger(0)
        val viewModel = viewModels.track(MessagesViewModel(
            context = context,
            newsRepository = NewsRepository(context, fakeNoticeApi()),
            announcementRepository = AnnouncementRepository(
                context,
                fakeAnnouncementApi(
                    onPage = { _, _ ->
                        when (calls.incrementAndGet()) {
                            1 -> DataJsonResult(success = false, code = 500, message = "公告首次失败")
                            2 -> DataJsonResult(
                                success = true,
                                code = 200,
                                data = listOf(AnnouncementDto(id = "a1", title = "教务通知", content = "内容", publishTime = "2026-12-07"))
                            )
                            else -> DataJsonResult(success = false, code = 500, message = "公告刷新失败")
                        }
                    }
                )
            ),
            messagesRepository = MessagesRepository(context, fakeMessageApi()),
            socialSessionCoordinator = socialSessionCoordinator
        ))
        try {
            withContext(Dispatchers.Default) {
                withTimeout(5_000) { viewModel.state.first { !it.isLoading } }
            }
            // Initial announcement load failed: shows error, never silent empty state.
            assertTrue(viewModel.state.value.announcementItems.isEmpty())
            assertEquals("公告首次失败", viewModel.state.value.announcementError)
            assertEquals(1, viewModel.state.value.unreadCount)

            unreadTotalFlow.value = 3
            assertEquals(3, viewModel.state.value.dmUnreadCount)

            viewModel.selectTab(MessagesFilterTab.NOTICES)
            assertEquals(MessagesFilterTab.NOTICES, viewModel.state.value.selectedTab)
            viewModel.selectTab(MessagesFilterTab.PRIVATE_CHATS)
            assertEquals(MessagesFilterTab.PRIVATE_CHATS, viewModel.state.value.selectedTab)

            // Retry succeeds and populates announcements.
            viewModel.refresh()
            withContext(Dispatchers.Default) {
                withTimeout(5_000) { viewModel.state.first { !it.isLoading && it.announcementItems.size == 1 } }
            }
            assertNull(viewModel.state.value.announcementError)

            // Subsequent failed refresh keeps existing items and sets error for retry banner.
            viewModel.refresh()
            withContext(Dispatchers.Default) {
                withTimeout(5_000) { viewModel.state.first { !it.isLoading && it.announcementError != null } }
            }
            assertEquals(1, viewModel.state.value.announcementItems.size)
            assertEquals("公告刷新失败", viewModel.state.value.announcementError)
        } finally {
            viewModel.cancelViewModelScope()
        }
    }

    @Test
    fun latestRequestWinsOnStaleSuccessAndStaleFailure() = runTest {
        val callIndex = AtomicInteger(0)
        val staleOkStarted = CompletableDeferred<Unit>()
        val staleOkGate = CompletableDeferred<Unit>()
        val staleFailStarted = CompletableDeferred<Unit>()
        val staleFailGate = CompletableDeferred<Unit>()

        val viewModel = viewModels.track(MessagesViewModel(
            context = context,
            newsRepository = NewsRepository(context, fakeNoticeApi()),
            announcementRepository = AnnouncementRepository(
                context,
                fakeAnnouncementApi(
                    onPage = { _, _ ->
                        when (callIndex.incrementAndGet()) {
                            1 -> DataJsonResult(
                                success = true,
                                code = 200,
                                data = listOf(AnnouncementDto(id = "init", title = "初始公告", content = "c", publishTime = "t"))
                            )
                            2 -> {
                                staleOkStarted.complete(Unit)
                                staleOkGate.await()
                                DataJsonResult(
                                    success = true,
                                    code = 200,
                                    data = listOf(AnnouncementDto(id = "stale", title = "旧公告", content = "c", publishTime = "t"))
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
            ),
            messagesRepository = MessagesRepository(context, fakeMessageApi()),
            socialSessionCoordinator = socialSessionCoordinator
        ))
        try {
            withContext(Dispatchers.Default) {
                withTimeout(5_000) { viewModel.state.first { !it.isLoading && it.announcementItems.firstOrNull()?.id == "init" } }
            }
            val persistentJobs = viewModel.snapshotViewModelJobs()

            viewModel.refresh()
            withContext(Dispatchers.Default) { withTimeout(5_000) { staleOkStarted.await() } }

            viewModel.refresh()
            withContext(Dispatchers.Default) { withTimeout(5_000) { staleFailStarted.await() } }

            viewModel.refresh()
            withContext(Dispatchers.Default) {
                withTimeout(5_000) { viewModel.state.first { !it.isLoading && it.announcementItems.firstOrNull()?.id == "fresh" } }
            }

            staleOkGate.complete(Unit)
            staleFailGate.complete(Unit)
            viewModel.awaitViewModelJobsExcept(persistentJobs)

            assertEquals(listOf("fresh"), viewModel.state.value.announcementItems.map { it.id })
            assertNull(viewModel.state.value.announcementError)
        } finally {
            viewModel.cancelViewModelScope()
        }
    }

    @Test
    fun markAllReadBlocksInFlightRefreshFromRestoringUnreadStateAndSessionSwitchClearsState() = runTest {
        val interactionCalls = AtomicInteger(0)
        val inFlightStarted = CompletableDeferred<Unit>()
        val inFlightGate = CompletableDeferred<Unit>()

        val viewModel = viewModels.track(MessagesViewModel(
            context = context,
            newsRepository = NewsRepository(context, fakeNoticeApi()),
            announcementRepository = AnnouncementRepository(context, fakeAnnouncementApi()),
            messagesRepository = MessagesRepository(
                context,
                fakeMessageApi(
                    onInteractions = { _, _ ->
                        when (interactionCalls.incrementAndGet()) {
                            1 -> DataJsonResult(
                                success = true,
                                code = 200,
                                data = listOf(
                                    InteractionMessageDto(id = "m1", title = "评论1", content = "内容", createdAt = "10:00", isRead = false),
                                    InteractionMessageDto(id = "m2", title = "评论2", content = "内容", createdAt = "10:01", isRead = false)
                                )
                            )
                            else -> {
                                inFlightStarted.complete(Unit)
                                inFlightGate.await()
                                DataJsonResult(
                                    success = true,
                                    code = 200,
                                    data = listOf(
                                        InteractionMessageDto(id = "m1", title = "评论1", content = "内容", createdAt = "10:00", isRead = false),
                                        InteractionMessageDto(id = "m2", title = "评论2", content = "内容", createdAt = "10:01", isRead = false)
                                    )
                                )
                            }
                        }
                    },
                    onUnreadCount = { DataJsonResult(success = true, code = 200, data = 2) }
                )
            ),
            socialSessionCoordinator = socialSessionCoordinator
        ))
        try {
            withContext(Dispatchers.Default) {
                withTimeout(5_000) { viewModel.state.first { !it.isLoading && it.unreadCount == 2 } }
            }
            val persistentJobs = viewModel.snapshotViewModelJobs()

            // Start an in-flight refresh that will resolve with stale unread items.
            viewModel.refresh()
            withContext(Dispatchers.Default) { withTimeout(5_000) { inFlightStarted.await() } }

            // Mark all read while the refresh is still in flight.
            viewModel.markAllRead()
            withContext(Dispatchers.Default) {
                withTimeout(5_000) { viewModel.state.first { it.unreadCount == 0 && it.interactionItems.all { item -> item.isRead } } }
            }

            // Release the in-flight refresh: it must NOT bring unread state back.
            inFlightGate.complete(Unit)
            viewModel.awaitViewModelJobsExcept(persistentJobs)
            assertEquals(0, viewModel.state.value.unreadCount)
            assertTrue(viewModel.state.value.interactionItems.all { it.isRead })

            // Session change (logout / account switch) clears session-scoped messages and counts.
            sessionVersionFlow.value = 1L
            withContext(Dispatchers.Default) {
                withTimeout(5_000) { viewModel.state.first { it.interactionItems.isEmpty() && it.announcementItems.isEmpty() } }
            }
            assertEquals(0, viewModel.state.value.unreadCount)
            assertEquals(0, viewModel.state.value.dmUnreadCount)
            assertTrue(viewModel.state.value.newsItems.isEmpty())
        } finally {
            viewModel.cancelViewModelScope()
        }
    }

    @Test
    fun interactionListLatestRequestWinsPreservesItemsAndBlocksInFlightAfterMarkAllRead() = runTest {
        val calls = AtomicInteger(0)
        val staleStarted = CompletableDeferred<Unit>()
        val staleGate = CompletableDeferred<Unit>()

        val viewModel = viewModels.track(InteractionListViewModel(
            context = context,
            messagesRepository = MessagesRepository(
                context,
                fakeMessageApi(
                    onInteractions = { _, _ ->
                        when (calls.incrementAndGet()) {
                            1 -> DataJsonResult(
                                success = true,
                                code = 200,
                                data = listOf(
                                    InteractionMessageDto(id = "m1", title = "互动1", content = "内容", createdAt = "10:00", isRead = false)
                                )
                            )
                            2 -> DataJsonResult(success = false, code = 500, message = "刷新失败")
                            else -> {
                                staleStarted.complete(Unit)
                                staleGate.await()
                                DataJsonResult(
                                    success = true,
                                    code = 200,
                                    data = listOf(
                                        InteractionMessageDto(id = "m1", title = "互动1", content = "内容", createdAt = "10:00", isRead = false)
                                    )
                                )
                            }
                        }
                    },
                    onUnreadCount = { DataJsonResult(success = true, code = 200, data = 1) }
                )
            )
        ))
        try {
        // The view model keeps a long-lived collector of the shared unread state: join only requests.
        withContext(Dispatchers.Default) { withTimeout(5_000) { viewModel.state.first { !it.isLoading } } }
        val persistentJobs = viewModel.snapshotViewModelJobs()
        assertEquals(1, viewModel.state.value.items.size)
        assertEquals(1, viewModel.state.value.unreadCount)

        // Failed refresh keeps items and exposes error for retry banner.
        viewModel.refresh()
        viewModel.awaitViewModelJobsExcept(persistentJobs)
        assertEquals(1, viewModel.state.value.items.size)
        assertEquals("刷新失败", viewModel.state.value.error)

        // Start in-flight refresh, then mark all read; releasing refresh must not restore unread count.
        viewModel.refresh()
        withContext(Dispatchers.Default) { withTimeout(5_000) { staleStarted.await() } }
        viewModel.markAllRead()
        withContext(Dispatchers.Default) {
            withTimeout(5_000) { viewModel.state.first { it.unreadCount == 0 && it.items.all { item -> item.isRead } } }
        }
        staleGate.complete(Unit)
        viewModel.awaitViewModelJobsExcept(persistentJobs)

        assertEquals(0, viewModel.state.value.unreadCount)
        assertTrue(viewModel.state.value.items.all { it.isRead })
        assertFalse(viewModel.state.value.isRefreshing)
        } finally {
            viewModel.cancelViewModelScope()
        }
    }

    @Test
    fun messagesRepositoryCachedUnreadIgnoresStaleFetchAfterMarkAllReadAndClearSessionState() = runTest {
        val unreadStarted = CompletableDeferred<Unit>()
        val unreadGate = CompletableDeferred<Unit>()
        val repository = MessagesRepository(
            context = context,
            messageApi = fakeMessageApi(
                onUnreadCount = {
                    unreadStarted.complete(Unit)
                    unreadGate.await()
                    DataJsonResult(success = true, code = 200, data = 5)
                }
            )
        )

        val staleFetch = async(Dispatchers.IO) { repository.getUnreadCount() }
        withContext(Dispatchers.Default) { withTimeout(5_000) { unreadStarted.await() } }

        repository.markAllRead()
        assertEquals(0, repository.unreadState.value.count)

        unreadGate.complete(Unit)
        staleFetch.await()
        assertEquals(0, repository.unreadState.value.count)

        // Clearing session state resets cached unread count.
        val repository2 = MessagesRepository(
            context = context,
            messageApi = fakeMessageApi(onUnreadCount = { DataJsonResult(success = true, code = 200, data = 4) })
        )
        repository2.getUnreadCount()
        assertEquals(4, repository2.unreadState.value.count)
        repository2.clearSessionState()
        assertEquals(0, repository2.unreadState.value.count)
        assertNotNull(repository2.unreadState)
    }

    @Test
    fun messagesPageFollowsSharedUnreadCacheAfterMarkAllReadElsewhere() = runTest {
        val repository = MessagesRepository(context, fakeMessageApi())
        val viewModel = viewModels.track(MessagesViewModel(
            context = context,
            newsRepository = NewsRepository(context, fakeNoticeApi()),
            announcementRepository = AnnouncementRepository(context, fakeAnnouncementApi()),
            messagesRepository = repository,
            socialSessionCoordinator = socialSessionCoordinator
        ))
        try {
            withContext(Dispatchers.Default) {
                withTimeout(5_000) { viewModel.state.first { !it.isLoading && it.unreadCount == 1 } }
            }
            assertFalse(viewModel.state.value.interactionItems.single().isRead)

            // The interaction list screen marks everything read through the shared repository.
            repository.markAllRead()

            assertEquals(0, viewModel.state.value.unreadCount)
            assertTrue(viewModel.state.value.interactionItems.all { it.isRead })
        } finally {
            viewModel.cancelViewModelScope()
        }
    }

    @Test
    fun olderUnreadCountResponseDoesNotOverwriteNewerOne() = runTest {
        val calls = AtomicInteger(0)
        val olderStarted = CompletableDeferred<Unit>()
        val olderGate = CompletableDeferred<Unit>()
        val repository = MessagesRepository(
            context = context,
            messageApi = fakeMessageApi(
                onUnreadCount = {
                    if (calls.incrementAndGet() == 1) {
                        olderStarted.complete(Unit)
                        olderGate.await()
                        DataJsonResult(success = true, code = 200, data = 3)
                    } else {
                        DataJsonResult(success = true, code = 200, data = 4)
                    }
                }
            )
        )
        val older = async(Dispatchers.IO) { repository.getUnreadCount() }
        withContext(Dispatchers.Default) { withTimeout(5_000) { olderStarted.await() } }

        repository.getUnreadCount()
        assertEquals(4, repository.unreadState.value.count)

        olderGate.complete(Unit)
        older.await()
        assertEquals(4, repository.unreadState.value.count)
    }

    private fun interactionDto(id: String, isRead: Boolean = false) =
        InteractionMessageDto(id = id, title = "互动$id", content = "内容", createdAt = "10:00", isRead = isRead)

    // Review sequence 1: a refresh whose list/count came back before "mark all read" (done on the
    // interaction list) but which is still waiting for news must not write the unread items back.
    // Without the read-version tagging the refresh completion restores the old unread markers.
    @Test
    fun refreshStartedBeforeMarkAllReadElsewhereDoesNotRestoreUnreadMarkers() = runTest {
        val newsStarted = CompletableDeferred<Unit>()
        val newsGate = CompletableDeferred<Unit>()
        val newsCalls = AtomicInteger(0)
        val repository = MessagesRepository(
            context,
            fakeMessageApi(
                onInteractions = { _, _ -> DataJsonResult(success = true, code = 200, data = listOf(interactionDto("m1"), interactionDto("m2"))) },
                onUnreadCount = { DataJsonResult(success = true, code = 200, data = 2) }
            )
        )
        val viewModel = viewModels.track(MessagesViewModel(
            context = context,
            newsRepository = NewsRepository(
                context,
                fakeNoticeApi(
                    onList = { type, _, _ ->
                        // One call per category; block the news of the second refresh only.
                        if (type == 1 && newsCalls.incrementAndGet() > 1) {
                            newsStarted.complete(Unit)
                            newsGate.await()
                        }
                        DataJsonResult(success = true, code = 200, data = emptyList())
                    }
                )
            ),
            announcementRepository = AnnouncementRepository(context, fakeAnnouncementApi()),
            messagesRepository = repository,
            socialSessionCoordinator = socialSessionCoordinator
        ))
        try {
            withContext(Dispatchers.Default) {
                withTimeout(5_000) { viewModel.state.first { !it.isLoading && it.unreadCount == 2 } }
            }
            val persistentJobs = viewModel.snapshotViewModelJobs()

            viewModel.refresh()
            withContext(Dispatchers.Default) { withTimeout(5_000) { newsStarted.await() } }
            // Interaction list and count are back; only news is pending.
            repository.markAllRead()
            assertEquals(0, viewModel.state.value.unreadCount)

            newsGate.complete(Unit)
            viewModel.awaitViewModelJobsExcept(persistentJobs)

            assertEquals(0, viewModel.state.value.unreadCount)
            assertEquals(2, viewModel.state.value.interactionItems.size)
            assertTrue(viewModel.state.value.interactionItems.all { it.isRead })
            assertEquals(0, repository.unreadState.value.count)
        } finally {
            viewModel.cancelViewModelScope()
        }
    }

    // Review sequence 2: reading one message must lower the count exactly once (the repository does
    // it; the page used to subtract again). Without the fix the page shows 0 while one stays unread.
    @Test
    fun markingOneMessageReadLowersTheCountOnce() = runTest {
        val repository = MessagesRepository(
            context,
            fakeMessageApi(
                onInteractions = { _, _ -> DataJsonResult(success = true, code = 200, data = listOf(interactionDto("m1"), interactionDto("m2"))) },
                onUnreadCount = { DataJsonResult(success = true, code = 200, data = 2) }
            )
        )
        val viewModel = viewModels.track(MessagesViewModel(
            context = context,
            newsRepository = NewsRepository(context, fakeNoticeApi()),
            announcementRepository = AnnouncementRepository(context, fakeAnnouncementApi()),
            messagesRepository = repository,
            socialSessionCoordinator = socialSessionCoordinator
        ))
        try {
            withContext(Dispatchers.Default) {
                withTimeout(5_000) { viewModel.state.first { !it.isLoading && it.unreadCount == 2 } }
            }
            val persistentJobs = viewModel.snapshotViewModelJobs()

            viewModel.markMessageRead("m1")
            viewModel.awaitViewModelJobsExcept(persistentJobs)

            assertEquals(1, repository.unreadState.value.count)
            assertEquals(1, viewModel.state.value.unreadCount)
            assertEquals(listOf(true, false), viewModel.state.value.interactionItems.map { it.isRead })
        } finally {
            viewModel.cancelViewModelScope()
        }
    }

    // Review sequence 3: the count request fails on both pages, so the cache stays 0. "Mark all read"
    // writes 0 again (no value change) yet the Messages page must still clear its unread markers.
    // Without the read version in the shared state nothing is emitted and the page keeps them.
    // The failed count is surfaced for retry instead of being filled from the list.
    @Test
    fun markAllReadReachesMessagesPageEvenWhenSharedCountDoesNotChange() = runTest {
        val repository = MessagesRepository(
            context,
            fakeMessageApi(
                onInteractions = { _, _ -> DataJsonResult(success = true, code = 200, data = listOf(interactionDto("m1"))) },
                onUnreadCount = { DataJsonResult(success = false, code = 500, message = "数量失败") }
            )
        )
        val messages = viewModels.track(MessagesViewModel(
            context = context,
            newsRepository = NewsRepository(context, fakeNoticeApi()),
            announcementRepository = AnnouncementRepository(context, fakeAnnouncementApi()),
            messagesRepository = repository,
            socialSessionCoordinator = socialSessionCoordinator
        ))
        val list = viewModels.track(InteractionListViewModel(context, repository))
        try {
            withContext(Dispatchers.Default) {
                withTimeout(5_000) { messages.state.first { !it.isLoading && it.interactionItems.size == 1 } }
            }
            withContext(Dispatchers.Default) { withTimeout(5_000) { list.state.first { !it.isLoading } } }
            val listJobs = list.snapshotViewModelJobs()
            // Count failed: last known count (0) is kept and the error is surfaced on both pages.
            assertEquals(0, messages.state.value.unreadCount)
            assertEquals(0, list.state.value.unreadCount)
            assertEquals("数量失败", messages.state.value.interactionError)
            assertEquals("数量失败", list.state.value.error)
            assertFalse(messages.state.value.interactionItems.single().isRead)
            val messagesJobs = messages.snapshotViewModelJobs()

            list.markAllRead()
            list.awaitViewModelJobsExcept(listJobs)
            messages.awaitViewModelJobsExcept(messagesJobs)

            assertTrue(list.state.value.items.all { it.isRead })
            assertTrue(messages.state.value.interactionItems.all { it.isRead })
            assertEquals(0, messages.state.value.unreadCount)
        } finally {
            messages.cancelViewModelScope()
            list.cancelViewModelScope()
        }
    }
}
