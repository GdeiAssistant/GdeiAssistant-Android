package cn.gdeiassistant.ui.express

import cn.gdeiassistant.ui.TrackedViewModels
import android.content.Context
import androidx.lifecycle.SavedStateHandle
import cn.gdeiassistant.data.ExpressRepository
import cn.gdeiassistant.data.mapper.ExpressDisplayMapper
import cn.gdeiassistant.data.text.DisplayTextResolver
import cn.gdeiassistant.model.DataJsonResult
import cn.gdeiassistant.model.ExpressDraft
import cn.gdeiassistant.model.ExpressGender
import cn.gdeiassistant.model.JsonResult
import cn.gdeiassistant.network.api.ExpressApi
import cn.gdeiassistant.network.api.ExpressCommentDto
import cn.gdeiassistant.network.api.ExpressPostDto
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
class ExpressViewModelTest {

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

    private fun expressDto(id: Int, target: String = "小周$id", liked: Boolean = false, canGuess: Boolean = true) =
        ExpressPostDto(
            id = id,
            username = "user$id",
            nickname = "匿名$id",
            selfGender = ExpressGender.MALE.remoteValue,
            name = target,
            content = "表白内容 $id",
            personGender = ExpressGender.FEMALE.remoteValue,
            publishTime = "2026-12-07 11:%02d".format(id % 60),
            likeCount = id,
            liked = liked,
            commentCount = 1,
            guessCount = 1,
            guessSum = 3,
            canGuess = canGuess
        )

    private fun fakeApi(
        onGetPosts: suspend (start: Int, size: Int) -> DataJsonResult<List<ExpressPostDto>> = { _, _ ->
            DataJsonResult(success = true, code = 200, data = emptyList())
        },
        onSearchPosts: suspend (keyword: String, start: Int, size: Int) -> DataJsonResult<List<ExpressPostDto>> = { _, _, _ ->
            DataJsonResult(success = true, code = 200, data = emptyList())
        },
        onGetMyPosts: suspend (start: Int, size: Int) -> DataJsonResult<List<ExpressPostDto>> = { _, _ ->
            DataJsonResult(success = true, code = 200, data = emptyList())
        },
        onGetDetail: suspend (id: String) -> DataJsonResult<ExpressPostDto> = {
            DataJsonResult(success = false, code = 404, message = "unused")
        },
        onGetComments: suspend (id: String) -> DataJsonResult<List<ExpressCommentDto>> = {
            DataJsonResult(success = true, code = 200, data = emptyList())
        },
        onSubmitComment: suspend (id: String, comment: String) -> JsonResult = { _, _ ->
            JsonResult(success = true, code = 200)
        },
        onLike: suspend (id: String) -> JsonResult = { JsonResult(success = true, code = 200) },
        onGuess: suspend (id: String, name: String) -> DataJsonResult<Boolean> = { _, _ ->
            DataJsonResult(success = true, code = 200, data = true)
        }
    ): ExpressApi = object : ExpressApi {
        override suspend fun getPosts(start: Int, size: Int): DataJsonResult<List<ExpressPostDto>> =
            onGetPosts(start, size)

        override suspend fun searchPosts(keyword: String, start: Int, size: Int): DataJsonResult<List<ExpressPostDto>> =
            onSearchPosts(keyword, start, size)

        override suspend fun getMyPosts(start: Int, size: Int): DataJsonResult<List<ExpressPostDto>> =
            onGetMyPosts(start, size)

        override suspend fun getDetail(id: String): DataJsonResult<ExpressPostDto> =
            onGetDetail(id)

        override suspend fun getComments(id: String): DataJsonResult<List<ExpressCommentDto>> =
            onGetComments(id)

        override suspend fun submitComment(id: String, comment: String): JsonResult =
            onSubmitComment(id, comment)

        override suspend fun like(id: String): JsonResult =
            onLike(id)

        override suspend fun guess(id: String, name: String): DataJsonResult<Boolean> =
            onGuess(id, name)

        override suspend fun publish(
            nickname: String,
            realName: String?,
            selfGender: Int,
            targetName: String,
            content: String,
            personGender: Int
        ): JsonResult = JsonResult(success = true, code = 200)
    }

    private fun createMapper() = ExpressDisplayMapper(DisplayTextResolver(context))

    @Test
    fun errorVsNoResultsAndLatestRequestWins() = runTest {
        val staleOkStarted = CompletableDeferred<Unit>()
        val staleOkGate = CompletableDeferred<Unit>()
        val staleFailStarted = CompletableDeferred<Unit>()
        val staleFailGate = CompletableDeferred<Unit>()
        val api = fakeApi(
            onGetPosts = { _, _ -> DataJsonResult(success = true, code = 200, data = listOf(expressDto(1))) },
            onSearchPosts = { keyword, _, _ ->
                when (keyword) {
                    "fail" -> DataJsonResult(success = false, code = 500, message = "搜索失败")
                    "none" -> DataJsonResult(success = true, code = 200, data = emptyList())
                    "stale-ok" -> {
                        staleOkStarted.complete(Unit)
                        staleOkGate.await()
                        DataJsonResult(success = true, code = 200, data = listOf(expressDto(88)))
                    }
                    "stale-fail" -> {
                        staleFailStarted.complete(Unit)
                        staleFailGate.await()
                        DataJsonResult(success = false, code = 500, message = "旧失败")
                    }
                    else -> DataJsonResult(success = true, code = 200, data = listOf(expressDto(2)))
                }
            }
        )
        val viewModel = viewModels.track(ExpressViewModel(ExpressRepository(api), createMapper()))
        withContext(Dispatchers.Default) {
            withTimeout(5_000) { viewModel.state.first { !it.isLoading && it.posts.size == 1 } }
        }

        viewModel.updateQuery("fail")
        viewModel.submitSearch()
        withContext(Dispatchers.Default) {
            withTimeout(5_000) { viewModel.state.first { !it.isLoading && it.isErrorState } }
        }
        assertTrue(viewModel.state.value.isErrorState)
        assertFalse(viewModel.state.value.isNoResultsState)

        viewModel.updateQuery("none")
        viewModel.submitSearch()
        withContext(Dispatchers.Default) {
            withTimeout(5_000) { viewModel.state.first { !it.isLoading && it.isNoResultsState } }
        }
        assertTrue(viewModel.state.value.isNoResultsState)

        viewModel.updateQuery("stale-ok")
        viewModel.submitSearch()
        withContext(Dispatchers.Default) { withTimeout(5_000) { staleOkStarted.await() } }

        viewModel.updateQuery("stale-fail")
        viewModel.submitSearch()
        withContext(Dispatchers.Default) { withTimeout(5_000) { staleFailStarted.await() } }

        viewModel.updateQuery("latest")
        viewModel.submitSearch()
        withContext(Dispatchers.Default) {
            withTimeout(5_000) { viewModel.state.first { !it.isLoading && it.posts.map { p -> p.id } == listOf("2") } }
        }

        staleOkGate.complete(Unit)
        staleFailGate.complete(Unit)
        viewModel.awaitViewModelIdle()

        assertEquals(listOf("2"), viewModel.state.value.posts.map { it.id })
        assertFalse(viewModel.state.value.isErrorState)
    }

    @Test
    fun paginationDedupesAndFailedRefreshPreservesPagingState() = runTest {
        val page1 = (1..ExpressRepository.PAGE_SIZE).map { expressDto(it) }
        val page2 = listOf(expressDto(ExpressRepository.PAGE_SIZE), expressDto(21))
        val refreshCalls = AtomicInteger(0)
        val api = fakeApi(
            onGetPosts = { start, _ ->
                if (start == 0) {
                    if (refreshCalls.incrementAndGet() == 1) {
                        DataJsonResult(success = true, code = 200, data = page1)
                    } else {
                        DataJsonResult(success = false, code = 500, message = "列表刷新失败")
                    }
                } else {
                    DataJsonResult(success = true, code = 200, data = page2)
                }
            }
        )
        val viewModel = viewModels.track(ExpressViewModel(ExpressRepository(api), createMapper()))
        withContext(Dispatchers.Default) {
            withTimeout(5_000) { viewModel.state.first { !it.isLoading && it.posts.size == ExpressRepository.PAGE_SIZE } }
        }

        viewModel.loadMore()
        withContext(Dispatchers.Default) {
            withTimeout(5_000) { viewModel.state.first { !it.isLoadingMore && it.posts.size == 21 } }
        }
        assertEquals(21, viewModel.state.value.posts.size)
        assertEquals(ExpressRepository.PAGE_SIZE + page2.size, viewModel.state.value.nextStart)
        assertFalse(viewModel.state.value.hasMore)

        viewModel.refresh()
        withContext(Dispatchers.Default) {
            withTimeout(5_000) { viewModel.state.first { !it.isLoading && it.isErrorState } }
        }
        assertEquals(21, viewModel.state.value.posts.size)
        assertEquals(ExpressRepository.PAGE_SIZE + page2.size, viewModel.state.value.nextStart)
        assertFalse(viewModel.state.value.hasMore)
        assertEquals("列表刷新失败", viewModel.state.value.error)
    }

    @Test
    fun detailLikeCommentGuessAndRetryBannerAreWired() = runTest {
        val liked = AtomicInteger(0)
        val commented = java.util.Collections.synchronizedList(mutableListOf<String>())
        val guessed = java.util.Collections.synchronizedList(mutableListOf<String>())
        val detailCalls = AtomicInteger(0)
        val api = fakeApi(
            onGetDetail = {
                if (detailCalls.incrementAndGet() <= 4) {
                    DataJsonResult(success = true, code = 200, data = expressDto(7, liked = liked.get() > 0))
                } else {
                    DataJsonResult(success = false, code = 500, message = "刷新表白失败")
                }
            },
            onGetComments = {
                DataJsonResult(
                    success = true,
                    code = 200,
                    data = listOf(ExpressCommentDto(id = 1, nickname = "同学", comment = "祝福", publishTime = "刚刚"))
                )
            },
            onLike = {
                liked.incrementAndGet()
                JsonResult(success = true, code = 200)
            },
            onSubmitComment = { _, comment ->
                commented.add(comment)
                JsonResult(success = true, code = 200)
            },
            onGuess = { _, name ->
                guessed.add(name)
                DataJsonResult(success = true, code = 200, data = true)
            }
        )
        val viewModel = viewModels.track(ExpressDetailViewModel(
            savedStateHandle = SavedStateHandle(mapOf(Routes.EXPRESS_POST_ID to "7")),
            context = context,
            expressRepository = ExpressRepository(api),
            displayMapper = createMapper()
        ))
        withContext(Dispatchers.Default) {
            withTimeout(5_000) { viewModel.state.first { !it.isLoading && it.detail != null } }
        }

        viewModel.like()
        withContext(Dispatchers.Default) {
            withTimeout(5_000) { viewModel.state.first { !it.isSubmittingLike && it.detail?.post?.isLiked == true } }
        }
        viewModel.submitComment(" 祝福你们 ")
        withContext(Dispatchers.Default) {
            withTimeout(5_000) { viewModel.state.first { !it.isSubmittingComment && commented.isNotEmpty() } }
        }
        viewModel.guess(" 林同学 ")
        withContext(Dispatchers.Default) {
            withTimeout(5_000) { viewModel.state.first { !it.isSubmittingGuess && guessed.isNotEmpty() } }
        }
        assertEquals(listOf("祝福你们"), commented)
        assertEquals(listOf("林同学"), guessed)

        viewModel.refresh()
        withContext(Dispatchers.Default) {
            withTimeout(5_000) { viewModel.state.first { !it.isLoading && it.isErrorState } }
        }
        assertNotNull(viewModel.state.value.detail)
        assertEquals("刷新表白失败", viewModel.state.value.error)
    }

    @Test
    fun publishSubmitsNormalizedExpressDraft() = runTest {
        val repository: ExpressRepository = mock()
        whenever(repository.publish(any())).thenReturn(Result.success(Unit))
        val viewModel = viewModels.track(ExpressPublishViewModel(context, repository))
        val events = java.util.Collections.synchronizedList(mutableListOf<ExpressPublishEvent>())
        val collectJob = launch(UnconfinedTestDispatcher(testScheduler)) {
            viewModel.events.collect { events.add(it) }
        }

        viewModel.submit(
            nickname = " 晚风 ",
            realName = " 林知远 ",
            selfGender = ExpressGender.MALE,
            targetName = " 陈同学 ",
            content = " 操场晚风很温柔 ",
            targetGender = ExpressGender.FEMALE
        )

        verify(repository).publish(
            ExpressDraft(
                nickname = "晚风",
                realName = "林知远",
                selfGender = ExpressGender.MALE,
                targetName = "陈同学",
                content = "操场晚风很温柔",
                targetGender = ExpressGender.FEMALE
            )
        )
        assertTrue(events.contains(ExpressPublishEvent.Submitted))
        collectJob.cancel()
    }

    @Test
    fun pullToRefreshReloadsSubmittedQueryNotTypedTextAndKeepsResultsOnFailure() = runTest {
        val requested = java.util.Collections.synchronizedList(mutableListOf<String>())
        val failSearch = java.util.concurrent.atomic.AtomicBoolean(false)
        val page1 = (1..ExpressRepository.PAGE_SIZE).map { expressDto(it) }
        val page2 = listOf(expressDto(21))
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
        val viewModel = viewModels.track(ExpressViewModel(ExpressRepository(api), createMapper()))
        withContext(Dispatchers.Default) {
            withTimeout(5_000) { viewModel.state.first { !it.isLoading } }
        }
        viewModel.updateQuery("A")
        viewModel.submitSearch()
        withContext(Dispatchers.Default) {
            withTimeout(5_000) { viewModel.state.first { !it.isLoading && it.posts.size == ExpressRepository.PAGE_SIZE } }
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
        assertEquals(ExpressRepository.PAGE_SIZE, viewModel.state.value.posts.size)
        assertTrue(requested.all { it.startsWith("A@") })
    }

    @Test
    fun postsSucceedingWhileMyPostsFailsKeepsBothListsAndSurfacesTheError() = runTest {
        val postsCalls = AtomicInteger(0)
        val myCalls = AtomicInteger(0)
        val api = fakeApi(
            onGetPosts = { _, _ ->
                val n = postsCalls.incrementAndGet()
                DataJsonResult(success = true, code = 200, data = listOf(expressDto(if (n == 1) 1 else 2)))
            },
            onGetMyPosts = { _, _ ->
                if (myCalls.incrementAndGet() == 1) {
                    DataJsonResult(success = true, code = 200, data = listOf(expressDto(10)))
                } else {
                    DataJsonResult(success = false, code = 500, message = "我的表白加载失败")
                }
            }
        )
        val viewModel = viewModels.track(ExpressViewModel(ExpressRepository(api), createMapper()))
        withContext(Dispatchers.Default) {
            withTimeout(5_000) { viewModel.state.first { !it.isLoading && it.posts.isNotEmpty() } }
        }
        assertEquals(listOf("10"), viewModel.state.value.myPosts.map { it.id })
        assertFalse(viewModel.state.value.isErrorState)

        viewModel.refresh()
        withContext(Dispatchers.Default) {
            withTimeout(5_000) { viewModel.state.first { !it.isLoading && it.isErrorState } }
        }
        // New posts are kept, the previous myPosts stay, and the failure is not hidden.
        assertEquals(listOf("2"), viewModel.state.value.posts.map { it.id })
        assertEquals(listOf("10"), viewModel.state.value.myPosts.map { it.id })
        assertEquals("我的表白加载失败", viewModel.state.value.error)
        // Let every view-model coroutine finish before Dispatchers.resetMain().
        viewModel.awaitViewModelIdle()
    }
}
