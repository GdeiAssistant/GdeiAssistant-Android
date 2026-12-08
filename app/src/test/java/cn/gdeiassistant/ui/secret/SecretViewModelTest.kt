package cn.gdeiassistant.ui.secret

import cn.gdeiassistant.ui.TrackedViewModels
import android.content.Context
import androidx.lifecycle.SavedStateHandle
import cn.gdeiassistant.data.SecretRepository
import cn.gdeiassistant.data.mapper.SecretDisplayMapper
import cn.gdeiassistant.data.text.DisplayTextResolver
import cn.gdeiassistant.model.DataJsonResult
import cn.gdeiassistant.model.JsonResult
import cn.gdeiassistant.model.SecretDraft
import cn.gdeiassistant.model.SecretDraftMode
import cn.gdeiassistant.network.api.SecretApi
import cn.gdeiassistant.network.api.SecretCommentDto
import cn.gdeiassistant.network.api.SecretPostDto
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
class SecretViewModelTest {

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

    private fun secretDto(id: Int, liked: Boolean = false, state: Int = 1) = SecretPostDto(
        id = id,
        username = "匿名同学",
        content = "树洞心事 $id",
        theme = 1,
        type = 0,
        timer = 0,
        state = state,
        publishTime = "2026-12-07 20:%02d".format(id % 60),
        likeCount = id,
        commentCount = 1,
        liked = if (liked) 1 else 0
    )

    private fun fakeApi(
        onGetPosts: suspend (start: Int, size: Int) -> DataJsonResult<List<SecretPostDto>> = { _, _ ->
            DataJsonResult(success = true, code = 200, data = emptyList())
        },
        onGetMyPosts: suspend (start: Int, size: Int) -> DataJsonResult<List<SecretPostDto>> = { _, _ ->
            DataJsonResult(success = true, code = 200, data = emptyList())
        },
        onGetDetail: suspend (id: String) -> DataJsonResult<SecretPostDto> = {
            DataJsonResult(success = false, code = 404, message = "unused")
        },
        onGetComments: suspend (id: String) -> DataJsonResult<List<SecretCommentDto>> = {
            DataJsonResult(success = true, code = 200, data = emptyList())
        },
        onSubmitComment: suspend (id: String, comment: String) -> JsonResult = { _, _ ->
            JsonResult(success = true, code = 200)
        },
        onSetLike: suspend (id: String, like: Int) -> JsonResult = { _, _ ->
            JsonResult(success = true, code = 200)
        }
    ): SecretApi = object : SecretApi {
        override suspend fun getPosts(start: Int, size: Int): DataJsonResult<List<SecretPostDto>> =
            onGetPosts(start, size)

        override suspend fun getMyPosts(start: Int, size: Int): DataJsonResult<List<SecretPostDto>> =
            onGetMyPosts(start, size)

        override suspend fun getDetail(id: String): DataJsonResult<SecretPostDto> =
            onGetDetail(id)

        override suspend fun getComments(id: String): DataJsonResult<List<SecretCommentDto>> =
            onGetComments(id)

        override suspend fun publish(
            theme: RequestBody,
            content: RequestBody?,
            type: RequestBody,
            timer: RequestBody,
            voice: MultipartBody.Part?
        ): JsonResult = JsonResult(success = true, code = 200)

        override suspend fun submitComment(id: String, comment: String): JsonResult =
            onSubmitComment(id, comment)

        override suspend fun setLike(id: String, like: Int): JsonResult =
            onSetLike(id, like)
    }

    private fun createMapper() = SecretDisplayMapper(DisplayTextResolver(context))

    @Test
    fun profileLoadMoreDedupesAndRestoresPagingOnFailedRefresh() = runTest {
        val page1 = (1..SecretRepository.PAGE_SIZE).map { secretDto(it) }
        val page2 = listOf(secretDto(SecretRepository.PAGE_SIZE), secretDto(21))
        val myRefreshCalls = AtomicInteger(0)
        val api = fakeApi(
            onGetMyPosts = { start, _ ->
                if (start == 0) {
                    if (myRefreshCalls.incrementAndGet() == 1) {
                        DataJsonResult(success = true, code = 200, data = page1)
                    } else {
                        DataJsonResult(success = false, code = 500, message = "我的树洞刷新失败")
                    }
                } else {
                    DataJsonResult(success = true, code = 200, data = page2)
                }
            }
        )
        val profileVm = viewModels.track(SecretProfileViewModel(SecretRepository(api), createMapper()))
        withContext(Dispatchers.Default) {
            withTimeout(5_000) { profileVm.state.first { !it.isLoading && it.items.size == SecretRepository.PAGE_SIZE } }
        }
        assertTrue(profileVm.state.value.hasMore)

        profileVm.loadMore()
        withContext(Dispatchers.Default) {
            withTimeout(5_000) { profileVm.state.first { !it.isLoadingMore && it.items.size == 21 } }
        }
        assertEquals(21, profileVm.state.value.items.size)
        assertEquals(21, profileVm.state.value.items.map { it.id }.distinct().size)
        assertEquals(SecretRepository.PAGE_SIZE + page2.size, profileVm.state.value.nextStart)
        assertFalse(profileVm.state.value.hasMore)

        profileVm.refresh()
        withContext(Dispatchers.Default) {
            withTimeout(5_000) { profileVm.state.first { !it.isLoading && it.isErrorState } }
        }
        assertEquals(21, profileVm.state.value.items.size)
        assertEquals(SecretRepository.PAGE_SIZE + page2.size, profileVm.state.value.nextStart)
        assertFalse(profileVm.state.value.hasMore)
        assertEquals("我的树洞刷新失败", profileVm.state.value.error)
    }

    @Test
    fun latestRequestWinsOnStaleSuccessAndStaleFailure() = runTest {
        val calls = AtomicInteger(0)
        val staleOkStarted = CompletableDeferred<Unit>()
        val staleOkGate = CompletableDeferred<Unit>()
        val staleFailStarted = CompletableDeferred<Unit>()
        val staleFailGate = CompletableDeferred<Unit>()
        val api = fakeApi(
            onGetPosts = { _, _ ->
                when (calls.incrementAndGet()) {
                    1 -> {
                        staleOkStarted.complete(Unit)
                        staleOkGate.await()
                        DataJsonResult(success = true, code = 200, data = listOf(secretDto(100)))
                    }
                    2 -> {
                        staleFailStarted.complete(Unit)
                        staleFailGate.await()
                        DataJsonResult(success = false, code = 500, message = "旧树洞失败")
                    }
                    else -> DataJsonResult(success = true, code = 200, data = listOf(secretDto(2)))
                }
            }
        )
        val viewModel = viewModels.track(SecretViewModel(SecretRepository(api), createMapper()))
        withContext(Dispatchers.Default) { withTimeout(5_000) { staleOkStarted.await() } }

        viewModel.refresh()
        withContext(Dispatchers.Default) { withTimeout(5_000) { staleFailStarted.await() } }

        viewModel.refresh()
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
    fun detailToggleLikeCommentBindPostAndRetryBannerWork() = runTest {
        val likeCalls = java.util.Collections.synchronizedList(mutableListOf<Int>())
        val commentCalls = java.util.Collections.synchronizedList(mutableListOf<String>())
        val detailCalls = AtomicInteger(0)
        val api = fakeApi(
            onGetDetail = { id ->
                val count = detailCalls.incrementAndGet()
                if (id == "99") {
                    DataJsonResult(success = true, code = 200, data = secretDto(99, liked = false))
                } else if (count <= 3) {
                    DataJsonResult(success = true, code = 200, data = secretDto(1, liked = likeCalls.lastOrNull() == 1))
                } else {
                    DataJsonResult(success = false, code = 500, message = "树洞详情刷新失败")
                }
            },
            onSetLike = { _, like ->
                likeCalls.add(like)
                JsonResult(success = true, code = 200)
            },
            onSubmitComment = { _, comment ->
                commentCalls.add(comment)
                JsonResult(success = true, code = 200)
            }
        )
        val viewModel = viewModels.track(SecretDetailViewModel(
            savedStateHandle = SavedStateHandle(mapOf(Routes.SECRET_POST_ID to "1")),
            context = context,
            secretRepository = SecretRepository(api),
            displayMapper = createMapper()
        ))
        withContext(Dispatchers.Default) {
            withTimeout(5_000) { viewModel.state.first { !it.isLoading && it.detail != null } }
        }

        viewModel.toggleLike()
        withContext(Dispatchers.Default) {
            withTimeout(5_000) { viewModel.state.first { !it.isSubmittingLike && it.detail?.post?.isLiked == true } }
        }
        assertEquals(listOf(1), likeCalls)

        viewModel.submitComment(" 辛苦啦 ")
        withContext(Dispatchers.Default) {
            withTimeout(5_000) { viewModel.state.first { !it.isSubmittingComment && commentCalls.isNotEmpty() } }
        }
        assertEquals(listOf("辛苦啦"), commentCalls)

        viewModel.refresh()
        withContext(Dispatchers.Default) {
            withTimeout(5_000) { viewModel.state.first { !it.isLoading && it.isErrorState } }
        }
        assertNotNull(viewModel.state.value.detail)
        assertEquals("树洞详情刷新失败", viewModel.state.value.error)

        // Two-pane bindPost switches cleanly to another post.
        viewModel.bindPost("99")
        withContext(Dispatchers.Default) {
            withTimeout(5_000) { viewModel.state.first { !it.isLoading && it.detail?.post?.id == "99" } }
        }
        assertFalse(viewModel.state.value.isErrorState)
    }

    @Test
    fun publishTextSecretCallsRepositoryWithThemeAndTimer() = runTest {
        val repository: SecretRepository = mock()
        whenever(repository.publish(any())).thenReturn(Result.success(Unit))
        val viewModel = viewModels.track(SecretPublishViewModel(context, repository))
        val events = java.util.Collections.synchronizedList(mutableListOf<SecretPublishEvent>())
        val collectJob = launch(UnconfinedTestDispatcher(testScheduler)) {
            viewModel.events.collect { events.add(it) }
        }

        viewModel.submit(
            content = " 今晚的晚霞很好看 ",
            themeId = 3,
            timerEnabled = true,
            mode = SecretDraftMode.TEXT,
            voiceUri = null
        )

        verify(repository).publish(
            SecretDraft(
                title = "今晚的晚霞很好看",
                content = "今晚的晚霞很好看",
                themeId = 3,
                timerEnabled = true,
                mode = SecretDraftMode.TEXT,
                voice = null
            )
        )
        assertTrue(events.contains(SecretPublishEvent.Submitted))
        collectJob.cancel()
    }

    @Test
    fun feedLoadMoreDedupesAndRestoresPagingOnFailedRefresh() = runTest {
        val page1 = (1..SecretRepository.PAGE_SIZE).map { secretDto(it) }
        val page2 = listOf(secretDto(SecretRepository.PAGE_SIZE), secretDto(21))
        val refreshCalls = AtomicInteger(0)
        val api = fakeApi(
            onGetPosts = { start, _ ->
                if (start == 0) {
                    if (refreshCalls.incrementAndGet() == 1) {
                        DataJsonResult(success = true, code = 200, data = page1)
                    } else {
                        DataJsonResult(success = false, code = 500, message = "树洞刷新失败")
                    }
                } else {
                    DataJsonResult(success = true, code = 200, data = page2)
                }
            }
        )
        val viewModel = viewModels.track(SecretViewModel(SecretRepository(api), createMapper()))
        withContext(Dispatchers.Default) {
            withTimeout(5_000) { viewModel.state.first { !it.isLoading && it.posts.size == SecretRepository.PAGE_SIZE } }
        }
        assertTrue(viewModel.state.value.hasMore)

        viewModel.loadMore()
        withContext(Dispatchers.Default) {
            withTimeout(5_000) { viewModel.state.first { !it.isLoadingMore && it.posts.size == 21 } }
        }
        assertEquals(21, viewModel.state.value.posts.map { it.id }.distinct().size)
        assertEquals(SecretRepository.PAGE_SIZE + page2.size, viewModel.state.value.nextStart)
        assertFalse(viewModel.state.value.hasMore)

        viewModel.refresh()
        withContext(Dispatchers.Default) {
            withTimeout(5_000) { viewModel.state.first { !it.isLoading && it.isErrorState } }
        }
        assertEquals(21, viewModel.state.value.posts.size)
        assertEquals(SecretRepository.PAGE_SIZE + page2.size, viewModel.state.value.nextStart)
        assertFalse(viewModel.state.value.hasMore)
        assertEquals("树洞刷新失败", viewModel.state.value.error)
    }

    @Test
    fun feedKeepsLoadingPastPagesWhoseItemsAreAllFilteredOut() = runTest {
        val hiddenPage = (1..SecretRepository.PAGE_SIZE).map { secretDto(it, state = 2) }
        val visiblePage = listOf(secretDto(100))
        val api = fakeApi(
            onGetPosts = { start, _ ->
                DataJsonResult(success = true, code = 200, data = if (start == 0) hiddenPage else visiblePage)
            }
        )
        val viewModel = viewModels.track(SecretViewModel(SecretRepository(api), createMapper()))
        withContext(Dispatchers.Default) {
            withTimeout(5_000) { viewModel.state.first { !it.isLoading } }
        }
        assertEquals(listOf("100"), viewModel.state.value.posts.map { it.id })
        assertFalse(viewModel.state.value.hasMore)
    }

    @Test
    fun feedStillOffersLoadMoreWhenScanLimitIsReachedWithNothingVisible() = runTest {
        val hiddenPage = (1..SecretRepository.PAGE_SIZE).map { secretDto(it, state = 2) }
        val scanLimitRows = SecretRepository.MAX_FILTERED_PAGE_SCANS * SecretRepository.PAGE_SIZE
        val api = fakeApi(
            onGetPosts = { start, _ ->
                DataJsonResult(
                    success = true,
                    code = 200,
                    data = if (start < scanLimitRows) hiddenPage else listOf(secretDto(200))
                )
            }
        )
        val viewModel = viewModels.track(SecretViewModel(SecretRepository(api), createMapper()))
        withContext(Dispatchers.Default) {
            withTimeout(5_000) { viewModel.state.first { !it.isLoading } }
        }
        // Nothing visible yet, but more pages exist: the screen must show load-more, not "empty".
        assertTrue(viewModel.state.value.posts.isEmpty())
        assertTrue(viewModel.state.value.hasMore)
        assertEquals(scanLimitRows, viewModel.state.value.nextStart)

        viewModel.loadMore()
        withContext(Dispatchers.Default) {
            withTimeout(5_000) { viewModel.state.first { !it.isLoadingMore && it.posts.isNotEmpty() } }
        }
        assertEquals(listOf("200"), viewModel.state.value.posts.map { it.id })
        assertFalse(viewModel.state.value.hasMore)
    }

    @Test
    fun profileKeepsLoadingPastPagesWhoseItemsAreAllFilteredOut() = runTest {
        val hiddenPage = (1..SecretRepository.PAGE_SIZE).map { secretDto(it, state = 2) }
        val api = fakeApi(
            onGetMyPosts = { start, _ ->
                DataJsonResult(success = true, code = 200, data = if (start == 0) hiddenPage else listOf(secretDto(100)))
            }
        )
        val profileVm = viewModels.track(SecretProfileViewModel(SecretRepository(api), createMapper()))
        withContext(Dispatchers.Default) {
            withTimeout(5_000) { profileVm.state.first { !it.isLoading } }
        }
        assertEquals(listOf("100"), profileVm.state.value.items.map { it.id })
        assertFalse(profileVm.state.value.hasMore)
    }

    @Test
    fun failedCommentsRequestKeepsPreviousCommentsAndShowsRetryNotEmpty() = runTest {
        val commentCalls = AtomicInteger(0)
        val api = fakeApi(
            onGetDetail = { DataJsonResult(success = true, code = 200, data = secretDto(1)) },
            onGetComments = {
                if (commentCalls.incrementAndGet() == 1) {
                    DataJsonResult(
                        success = true,
                        code = 200,
                        data = listOf(SecretCommentDto(id = 5, username = "同学", comment = "加油", publishTime = "刚刚"))
                    )
                } else {
                    DataJsonResult(success = false, code = 500, message = "评论加载失败")
                }
            }
        )
        val viewModel = viewModels.track(SecretDetailViewModel(
            savedStateHandle = SavedStateHandle(mapOf(Routes.SECRET_POST_ID to "1")),
            context = context,
            secretRepository = SecretRepository(api),
            displayMapper = createMapper()
        ))
        withContext(Dispatchers.Default) {
            withTimeout(5_000) { viewModel.state.first { !it.isLoading && it.detail != null } }
        }
        assertEquals(listOf("5"), viewModel.state.value.detail?.comments?.map { it.id })
        assertFalse(viewModel.state.value.isErrorState)

        viewModel.refresh()
        withContext(Dispatchers.Default) {
            withTimeout(5_000) { viewModel.state.first { !it.isLoading && it.isErrorState } }
        }
        // The previous comments stay and the error is exposed for the retry banner.
        assertEquals(listOf("5"), viewModel.state.value.detail?.comments?.map { it.id })
        assertEquals("评论加载失败", viewModel.state.value.error)
    }

    @Test
    fun failedCommentsRequestOnFirstLoadIsAnErrorNotAnEmptyList() = runTest {
        val api = fakeApi(
            onGetDetail = { DataJsonResult(success = true, code = 200, data = secretDto(1)) },
            onGetComments = { DataJsonResult(success = false, code = 500, message = "评论加载失败") }
        )
        val viewModel = viewModels.track(SecretDetailViewModel(
            savedStateHandle = SavedStateHandle(mapOf(Routes.SECRET_POST_ID to "1")),
            context = context,
            secretRepository = SecretRepository(api),
            displayMapper = createMapper()
        ))
        withContext(Dispatchers.Default) {
            withTimeout(5_000) { viewModel.state.first { !it.isLoading && it.detail != null } }
        }
        assertTrue(viewModel.state.value.isErrorState)
        assertEquals("评论加载失败", viewModel.state.value.error)
        assertTrue(viewModel.state.value.detail?.comments.orEmpty().isEmpty())
    }

    private fun detailViewModel(api: SecretApi) = viewModels.track(SecretDetailViewModel(
        savedStateHandle = SavedStateHandle(mapOf(Routes.SECRET_POST_ID to "1")),
        context = context,
        secretRepository = SecretRepository(api),
        displayMapper = createMapper()
    ))

    @Test
    fun postWithInvalidIdFailsThePageInsteadOfEscapingTheLoadingCoroutine() = runTest {
        val api = fakeApi(
            onGetPosts = { _, _ ->
                DataJsonResult(success = true, code = 200, data = listOf(secretDto(0), secretDto(2)))
            }
        )
        val result = SecretRepository(api).getPostsPage()
        assertTrue(result.isFailure)
        val viewModel = viewModels.track(SecretViewModel(SecretRepository(api), createMapper()))
        withContext(Dispatchers.Default) {
            withTimeout(5_000) { viewModel.state.first { !it.isLoading } }
        }
        assertTrue(viewModel.state.value.isErrorState)
        assertTrue(viewModel.state.value.posts.isEmpty())
    }

    @Test
    fun failedCommentsRequestWithEmptyEmbeddedListKeepsPreviousComments() = runTest {
        val commentCalls = AtomicInteger(0)
        val api = fakeApi(
            onGetDetail = {
                DataJsonResult(
                    success = true,
                    code = 200,
                    data = secretDto(1).copy(secretCommentList = emptyList())
                )
            },
            onGetComments = {
                if (commentCalls.incrementAndGet() == 1) {
                    DataJsonResult(
                        success = true,
                        code = 200,
                        data = listOf(SecretCommentDto(id = 5, username = "同学", comment = "加油", publishTime = "刚刚"))
                    )
                } else {
                    DataJsonResult(success = false, code = 500, message = "评论加载失败")
                }
            }
        )
        val viewModel = detailViewModel(api)
        withContext(Dispatchers.Default) {
            withTimeout(5_000) { viewModel.state.first { !it.isLoading && it.detail != null } }
        }
        viewModel.refresh()
        withContext(Dispatchers.Default) {
            withTimeout(5_000) { viewModel.state.first { !it.isLoading && it.isErrorState } }
        }
        assertEquals(listOf("5"), viewModel.state.value.detail?.comments?.map { it.id })
        assertEquals("评论加载失败", viewModel.state.value.error)
        assertFalse(viewModel.state.value.showCommentsEmptyHint)
    }

    @Test
    fun retryingFailedCommentsNeverShowsNoCommentsAndKeepsCountConsistent() = runTest {
        val commentCalls = AtomicInteger(0)
        val retryStarted = CompletableDeferred<Unit>()
        val retryGate = CompletableDeferred<Unit>()
        val api = fakeApi(
            onGetDetail = { DataJsonResult(success = true, code = 200, data = secretDto(1)) },
            onGetComments = {
                if (commentCalls.incrementAndGet() == 1) {
                    DataJsonResult(success = false, code = 500, message = "评论加载失败")
                } else {
                    retryStarted.complete(Unit)
                    retryGate.await()
                    DataJsonResult(
                        success = true,
                        code = 200,
                        data = listOf(SecretCommentDto(id = 5, username = "同学", comment = "加油", publishTime = "刚刚"))
                    )
                }
            }
        )
        val viewModel = detailViewModel(api)
        withContext(Dispatchers.Default) {
            withTimeout(5_000) { viewModel.state.first { !it.isLoading && it.detail != null } }
        }
        assertFalse(viewModel.state.value.showCommentsEmptyHint)
        assertEquals(1, viewModel.state.value.commentsCount)

        viewModel.refresh()
        withContext(Dispatchers.Default) { withTimeout(5_000) { retryStarted.await() } }
        assertTrue(viewModel.state.value.isLoading)
        assertFalse(viewModel.state.value.showCommentsEmptyHint)
        assertEquals(1, viewModel.state.value.commentsCount)

        retryGate.complete(Unit)
        viewModel.awaitViewModelIdle()
        assertEquals(listOf("5"), viewModel.state.value.detail?.comments?.map { it.id })
        assertEquals(1, viewModel.state.value.commentsCount)
    }

    @Test
    fun failedCommentsRequestWithEmbeddedListStillReportsErrorAndKeepsNewerComments() = runTest {
        val commentCalls = AtomicInteger(0)
        val embedded = listOf(SecretCommentDto(id = 1, username = "同学", comment = "旧评论", publishTime = "昨天"))
        val api = fakeApi(
            onGetDetail = {
                DataJsonResult(success = true, code = 200, data = secretDto(1).copy(secretCommentList = embedded))
            },
            onGetComments = {
                if (commentCalls.incrementAndGet() == 1) {
                    DataJsonResult(
                        success = true,
                        code = 200,
                        data = listOf(SecretCommentDto(id = 5, username = "同学", comment = "新评论", publishTime = "刚刚"))
                    )
                } else {
                    DataJsonResult(success = false, code = 500, message = "评论加载失败")
                }
            }
        )
        val viewModel = detailViewModel(api)
        withContext(Dispatchers.Default) {
            withTimeout(5_000) { viewModel.state.first { !it.isLoading && it.detail != null } }
        }
        assertEquals(listOf("5"), viewModel.state.value.detail?.comments?.map { it.id })

        viewModel.refresh()
        withContext(Dispatchers.Default) {
            withTimeout(5_000) { viewModel.state.first { !it.isLoading && it.isErrorState } }
        }
        // The embedded (older) list must not overwrite the newer comments already shown.
        assertEquals(listOf("5"), viewModel.state.value.detail?.comments?.map { it.id })
        assertEquals("评论加载失败", viewModel.state.value.error)
        // Let every view-model coroutine finish before Dispatchers.resetMain().
        viewModel.awaitViewModelIdle()
    }

    @Test
    fun failedCommentsRequestOnFirstLoadShowsEmbeddedFallbackAndOffersRetry() = runTest {
        val embedded = listOf(SecretCommentDto(id = 1, username = "同学", comment = "内嵌评论", publishTime = "昨天"))
        val api = fakeApi(
            onGetDetail = {
                DataJsonResult(success = true, code = 200, data = secretDto(1).copy(secretCommentList = embedded))
            },
            onGetComments = { DataJsonResult(success = false, code = 500, message = "评论加载失败") }
        )
        val viewModel = detailViewModel(api)
        withContext(Dispatchers.Default) {
            withTimeout(5_000) { viewModel.state.first { !it.isLoading && it.detail != null } }
        }
        assertEquals(listOf("1"), viewModel.state.value.detail?.comments?.map { it.id })
        assertTrue(viewModel.state.value.isErrorState)
        assertEquals("评论加载失败", viewModel.state.value.error)
        // Let every view-model coroutine finish before Dispatchers.resetMain().
        viewModel.awaitViewModelIdle()
    }
}
