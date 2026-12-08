package cn.gdeiassistant.ui.topic

import cn.gdeiassistant.ui.TrackedViewModels
import android.content.Context
import android.net.Uri
import androidx.lifecycle.SavedStateHandle
import cn.gdeiassistant.data.TopicRepository
import cn.gdeiassistant.data.mapper.TopicDisplayMapper
import cn.gdeiassistant.data.text.DisplayTextResolver
import cn.gdeiassistant.model.DataJsonResult
import cn.gdeiassistant.model.JsonResult
import cn.gdeiassistant.model.TopicDraft
import cn.gdeiassistant.network.api.TopicApi
import cn.gdeiassistant.network.api.TopicPostDto
import cn.gdeiassistant.ui.awaitViewModelIdle
import cn.gdeiassistant.ui.navigation.Routes
import java.util.concurrent.atomic.AtomicInteger
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeout
import okhttp3.MultipartBody
import okhttp3.RequestBody
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.mockito.kotlin.any
import org.mockito.kotlin.mock
import org.mockito.kotlin.verify
import org.mockito.kotlin.whenever

@OptIn(ExperimentalCoroutinesApi::class)
class TopicViewModelTest {

    private val viewModels = TrackedViewModels()

    private lateinit var context: Context

    @Before
    fun setUp() {
        Dispatchers.setMain(UnconfinedTestDispatcher())
        context = mock()
        whenever(context.getString(any())).thenReturn("default")
    }

    @After
    fun tearDown() {
        viewModels.cancelAll()
        Dispatchers.resetMain()
    }

    private fun topicDto(id: Int, topic: String = "校园生活$id", liked: Boolean = false) = TopicPostDto(
        id = id,
        username = "student$id",
        authorId = "author-$id",
        topic = topic,
        content = "话题内容 $id",
        count = 1,
        publishTime = "2026-12-07 10:%02d".format(id % 60),
        likeCount = id,
        liked = liked,
        firstImageUrl = "https://example.com/topic-$id.jpg",
        imageUrls = listOf("https://example.com/topic-$id.jpg")
    )

    private fun fakeApi(
        onGetPosts: suspend (start: Int, size: Int) -> DataJsonResult<List<TopicPostDto>> = { _, _ ->
            DataJsonResult(success = true, code = 200, data = emptyList())
        },
        onSearchPosts: suspend (keyword: String, start: Int, size: Int) -> DataJsonResult<List<TopicPostDto>> = { _, _, _ ->
            DataJsonResult(success = true, code = 200, data = emptyList())
        },
        onGetMyPosts: suspend (start: Int, size: Int) -> DataJsonResult<List<TopicPostDto>> = { _, _ ->
            DataJsonResult(success = true, code = 200, data = emptyList())
        },
        onGetDetail: suspend (id: String) -> DataJsonResult<TopicPostDto> = {
            DataJsonResult(success = false, code = 404, message = "unused")
        },
        onLike: suspend (id: String) -> JsonResult = { JsonResult(success = true, code = 200) }
    ): TopicApi = object : TopicApi {
        override suspend fun getPosts(start: Int, size: Int): DataJsonResult<List<TopicPostDto>> =
            onGetPosts(start, size)

        override suspend fun searchPosts(keyword: String, start: Int, size: Int): DataJsonResult<List<TopicPostDto>> =
            onSearchPosts(keyword, start, size)

        override suspend fun getMyPosts(start: Int, size: Int): DataJsonResult<List<TopicPostDto>> =
            onGetMyPosts(start, size)

        override suspend fun getDetail(id: String): DataJsonResult<TopicPostDto> =
            onGetDetail(id)

        override suspend fun like(id: String): JsonResult =
            onLike(id)

        override suspend fun publish(
            topic: RequestBody,
            content: RequestBody,
            images: List<MultipartBody.Part>
        ): JsonResult = JsonResult(success = true, code = 200)

        override suspend fun getImage(id: String, index: Int): DataJsonResult<String> =
            DataJsonResult(success = false, code = 404, message = "unused")
    }

    private fun createRepository(api: TopicApi) = TopicRepository(context = context, topicApi = api)

    private fun createMapper() = TopicDisplayMapper(DisplayTextResolver(context))

    @Test
    fun failedSearchShowsErrorStateNeverNoResults() = runTest {
        val api = fakeApi(
            onGetPosts = { _, _ -> DataJsonResult(success = true, code = 200, data = listOf(topicDto(1))) },
            onSearchPosts = { _, _, _ -> DataJsonResult(success = false, code = 500, message = "网络异常") }
        )
        val viewModel = viewModels.track(TopicViewModel(createRepository(api), createMapper()))
        withContext(Dispatchers.Default) {
            withTimeout(5_000) { viewModel.state.first { !it.isLoading && it.posts.size == 1 } }
        }

        viewModel.updateQuery("图书馆")
        viewModel.submitSearch()
        withContext(Dispatchers.Default) {
            withTimeout(5_000) { viewModel.state.first { !it.isLoading && it.isErrorState } }
        }

        val state = viewModel.state.value
        assertTrue(state.isErrorState)
        assertFalse(state.isNoResultsState)
        assertFalse(state.isEmptyState)
        assertEquals("网络异常", state.error)
    }

    @Test
    fun emptySearchShowsNoResultsAndClearQueryRecovers() = runTest {
        val api = fakeApi(
            onGetPosts = { _, _ -> DataJsonResult(success = true, code = 200, data = listOf(topicDto(1))) },
            onSearchPosts = { _, _, _ -> DataJsonResult(success = true, code = 200, data = emptyList()) }
        )
        val viewModel = viewModels.track(TopicViewModel(createRepository(api), createMapper()))
        withContext(Dispatchers.Default) {
            withTimeout(5_000) { viewModel.state.first { !it.isLoading && it.posts.size == 1 } }
        }

        viewModel.updateQuery("不存在的话题")
        viewModel.submitSearch()
        withContext(Dispatchers.Default) {
            withTimeout(5_000) { viewModel.state.first { !it.isLoading && it.isNoResultsState } }
        }
        assertTrue(viewModel.state.value.isNoResultsState)
        assertFalse(viewModel.state.value.isErrorState)

        viewModel.clearQuery()
        withContext(Dispatchers.Default) {
            withTimeout(5_000) { viewModel.state.first { !it.isLoading && it.posts.size == 1 } }
        }
        assertEquals("", viewModel.state.value.query)
        assertFalse(viewModel.state.value.hasActiveFilter)
    }

    @Test
    fun latestRequestWinsOnStaleSuccessAndStaleFailure() = runTest {
        val firstStarted = CompletableDeferred<Unit>()
        val firstGate = CompletableDeferred<Unit>()
        val secondStarted = CompletableDeferred<Unit>()
        val secondGate = CompletableDeferred<Unit>()
        val api = fakeApi(
            onGetPosts = { _, _ -> DataJsonResult(success = true, code = 200, data = listOf(topicDto(1))) },
            onSearchPosts = { keyword, _, _ ->
                when (keyword) {
                    "stale-ok" -> {
                        firstStarted.complete(Unit)
                        firstGate.await()
                        DataJsonResult(success = true, code = 200, data = listOf(topicDto(99, "旧结果")))
                    }
                    "stale-fail" -> {
                        secondStarted.complete(Unit)
                        secondGate.await()
                        DataJsonResult(success = false, code = 500, message = "旧请求失败")
                    }
                    else -> DataJsonResult(success = true, code = 200, data = listOf(topicDto(2, "新结果")))
                }
            }
        )
        val viewModel = viewModels.track(TopicViewModel(createRepository(api), createMapper()))
        withContext(Dispatchers.Default) {
            withTimeout(5_000) { viewModel.state.first { !it.isLoading && it.posts.size == 1 } }
        }

        viewModel.updateQuery("stale-ok")
        viewModel.submitSearch()
        withContext(Dispatchers.Default) { withTimeout(5_000) { firstStarted.await() } }

        viewModel.updateQuery("stale-fail")
        viewModel.submitSearch()
        withContext(Dispatchers.Default) { withTimeout(5_000) { secondStarted.await() } }

        viewModel.updateQuery("fresh")
        viewModel.submitSearch()
        withContext(Dispatchers.Default) {
            withTimeout(5_000) { viewModel.state.first { !it.isLoading && it.posts.map { p -> p.id } == listOf("2") } }
        }

        firstGate.complete(Unit)
        secondGate.complete(Unit)
        viewModel.awaitViewModelIdle()

        val state = viewModel.state.value
        assertEquals(listOf("2"), state.posts.map { it.id })
        assertFalse(state.isErrorState)
    }

    @Test
    fun loadMoreAppendsWithDedupeAndFailedRefreshRestoresPagingStateWithRetryBanner() = runTest {
        val page1 = (1..TopicRepository.PAGE_SIZE).map { topicDto(it) }
        val page2 = listOf(topicDto(TopicRepository.PAGE_SIZE), topicDto(21), topicDto(22))
        val refreshCalls = AtomicInteger(0)
        val api = fakeApi(
            onGetPosts = { start, _ ->
                if (start == 0) {
                    if (refreshCalls.incrementAndGet() == 1) {
                        DataJsonResult(success = true, code = 200, data = page1)
                    } else {
                        DataJsonResult(success = false, code = 500, message = "刷新失败")
                    }
                } else {
                    DataJsonResult(success = true, code = 200, data = page2)
                }
            }
        )
        val viewModel = viewModels.track(TopicViewModel(createRepository(api), createMapper()))
        withContext(Dispatchers.Default) {
            withTimeout(5_000) { viewModel.state.first { !it.isLoading && it.posts.size == TopicRepository.PAGE_SIZE } }
        }
        assertTrue(viewModel.state.value.hasMore)
        assertEquals(TopicRepository.PAGE_SIZE, viewModel.state.value.nextStart)

        viewModel.loadMore()
        withContext(Dispatchers.Default) {
            withTimeout(5_000) { viewModel.state.first { !it.isLoadingMore && it.posts.size == 22 } }
        }
        assertEquals(22, viewModel.state.value.posts.size)
        assertEquals(22, viewModel.state.value.posts.map { it.id }.distinct().size)
        assertEquals(TopicRepository.PAGE_SIZE + page2.size, viewModel.state.value.nextStart)
        assertFalse(viewModel.state.value.hasMore)

        // Failed refresh keeps loaded posts and previous paging state, and exposes error for retry banner.
        viewModel.refresh()
        withContext(Dispatchers.Default) {
            withTimeout(5_000) { viewModel.state.first { !it.isLoading && it.isErrorState } }
        }
        val afterFail = viewModel.state.value
        assertTrue(afterFail.isErrorState)
        assertEquals("刷新失败", afterFail.error)
        assertEquals(22, afterFail.posts.size)
        assertEquals(TopicRepository.PAGE_SIZE + page2.size, afterFail.nextStart)
        assertFalse(afterFail.hasMore)
    }

    @Test
    fun detailLikeAndFailedRefreshKeepDetailAndShowRetryBanner() = runTest {
        val likedCalls = AtomicInteger(0)
        val detailCalls = AtomicInteger(0)
        val api = fakeApi(
            onGetDetail = {
                when (detailCalls.incrementAndGet()) {
                    1 -> DataJsonResult(success = true, code = 200, data = topicDto(10, liked = false))
                    2 -> DataJsonResult(success = true, code = 200, data = topicDto(10, liked = true))
                    else -> DataJsonResult(success = false, code = 500, message = "详情刷新失败")
                }
            },
            onLike = {
                likedCalls.incrementAndGet()
                JsonResult(success = true, code = 200)
            }
        )
        val viewModel = viewModels.track(TopicDetailViewModel(
            savedStateHandle = SavedStateHandle(mapOf(Routes.TOPIC_POST_ID to "10")),
            context = context,
            topicRepository = createRepository(api),
            displayMapper = createMapper()
        ))
        withContext(Dispatchers.Default) {
            withTimeout(5_000) { viewModel.state.first { !it.isLoading && it.detail != null } }
        }
        assertFalse(requireNotNull(viewModel.state.value.detail).post.isLiked)

        viewModel.like()
        withContext(Dispatchers.Default) {
            withTimeout(5_000) { viewModel.state.first { !it.isLoading && it.detail?.post?.isLiked == true } }
        }
        assertEquals(1, likedCalls.get())

        viewModel.refresh()
        withContext(Dispatchers.Default) {
            withTimeout(5_000) { viewModel.state.first { !it.isLoading && it.isErrorState } }
        }
        assertNotNull(viewModel.state.value.detail)
        assertEquals("详情刷新失败", viewModel.state.value.error)
    }

    @Test
    fun profileKeepsPostsOnFailedRefreshAndPublishSubmitsNormalizedDraft() = runTest {
        val calls = AtomicInteger(0)
        val api = fakeApi(
            onGetMyPosts = { _, _ ->
                if (calls.incrementAndGet() == 1) {
                    DataJsonResult(success = true, code = 200, data = listOf(topicDto(5)))
                } else {
                    DataJsonResult(success = false, code = 500, message = "个人列表失败")
                }
            }
        )
        val profileVm = viewModels.track(TopicProfileViewModel(createRepository(api), createMapper()))
        withContext(Dispatchers.Default) {
            withTimeout(5_000) { profileVm.state.first { !it.isLoading && it.items.size == 1 } }
        }
        profileVm.refresh()
        withContext(Dispatchers.Default) {
            withTimeout(5_000) { profileVm.state.first { !it.isLoading && it.isErrorState } }
        }
        assertEquals(listOf("5"), profileVm.state.value.items.map { it.id })

        val repository: TopicRepository = mock()
        whenever(repository.publish(any(), any())).thenReturn(Result.success(Unit))
        val imageUri: Uri = mock()
        val publishVm = viewModels.track(TopicPublishViewModel(context, repository))
        val events = java.util.Collections.synchronizedList(mutableListOf<TopicPublishEvent>())
        val collectJob = launch(UnconfinedTestDispatcher(testScheduler)) {
            publishVm.events.collect { events.add(it) }
        }

        publishVm.submit(" 期末周 ", " 图书馆一起自习吗 ", listOf(imageUri))
        verify(repository).publish(
            draft = TopicDraft(topic = "期末周", content = "图书馆一起自习吗"),
            images = listOf(imageUri)
        )
        assertTrue(events.contains(TopicPublishEvent.Submitted))
        collectJob.cancel()
    }

    @Test
    fun pullToRefreshReloadsSubmittedQueryNotTypedTextAndKeepsResultsOnFailure() = runTest {
        val requested = java.util.Collections.synchronizedList(mutableListOf<String>())
        val failSearch = java.util.concurrent.atomic.AtomicBoolean(false)
        val page1 = (1..TopicRepository.PAGE_SIZE).map { topicDto(it) }
        val page2 = listOf(topicDto(21))
        val api = fakeApi(
            onSearchPosts = { keyword, start, _ ->
                requested.add("$keyword@$start")
                when {
                    failSearch.get() -> DataJsonResult(success = false, code = 500, message = "刷新失败")
                    start == 0 -> DataJsonResult(success = true, code = 200, data = page1)
                    else -> DataJsonResult(success = true, code = 200, data = page2)
                }
            }
        )
        val viewModel = viewModels.track(TopicViewModel(createRepository(api), createMapper()))
        withContext(Dispatchers.Default) {
            withTimeout(5_000) { viewModel.state.first { !it.isLoading } }
        }
        viewModel.updateQuery("A")
        viewModel.submitSearch()
        withContext(Dispatchers.Default) {
            withTimeout(5_000) { viewModel.state.first { !it.isLoading && it.posts.size == TopicRepository.PAGE_SIZE } }
        }
        viewModel.loadMore()
        withContext(Dispatchers.Default) {
            withTimeout(5_000) { viewModel.state.first { !it.isLoadingMore && it.posts.size == 21 } }
        }

        // Typed but never submitted: pull-to-refresh must still reload "A".
        viewModel.updateQuery("B")
        failSearch.set(true)
        viewModel.refresh()
        withContext(Dispatchers.Default) {
            withTimeout(5_000) { viewModel.state.first { !it.isLoading && it.isErrorState } }
        }
        val failed = viewModel.state.value
        assertEquals("B", failed.query)
        assertEquals("A", failed.activeQuery)
        assertEquals(21, failed.posts.size)
        assertEquals(21, failed.nextStart)
        assertEquals("刷新失败", failed.error)

        failSearch.set(false)
        viewModel.refresh()
        withContext(Dispatchers.Default) {
            withTimeout(5_000) { viewModel.state.first { !it.isLoading && !it.isErrorState } }
        }
        assertEquals("A", viewModel.state.value.activeQuery)
        assertEquals(TopicRepository.PAGE_SIZE, viewModel.state.value.posts.size)
        assertTrue(requested.all { it.startsWith("A@") })
    }

    @Test
    fun loadMoreStopsPagingWhenServerIgnoresStartAndAddsNoNewIds() = runTest {
        val samePage = (1..TopicRepository.PAGE_SIZE).map { topicDto(it) }
        val api = fakeApi(
            onGetPosts = { _, _ -> DataJsonResult(success = true, code = 200, data = samePage) }
        )
        val viewModel = viewModels.track(TopicViewModel(createRepository(api), createMapper()))
        withContext(Dispatchers.Default) {
            withTimeout(5_000) { viewModel.state.first { !it.isLoading && it.posts.size == TopicRepository.PAGE_SIZE } }
        }
        assertTrue(viewModel.state.value.hasMore)

        viewModel.loadMore()
        withContext(Dispatchers.Default) {
            withTimeout(5_000) { viewModel.state.first { !it.isLoadingMore } }
        }
        assertEquals(TopicRepository.PAGE_SIZE, viewModel.state.value.posts.size)
        assertFalse(viewModel.state.value.hasMore)
    }
}
