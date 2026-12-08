package cn.gdeiassistant.ui.photograph

import cn.gdeiassistant.ui.TrackedViewModels
import android.content.Context
import android.net.Uri
import androidx.lifecycle.SavedStateHandle
import cn.gdeiassistant.data.PhotographRepository
import cn.gdeiassistant.model.DataJsonResult
import cn.gdeiassistant.model.JsonResult
import cn.gdeiassistant.model.PhotographCategory
import cn.gdeiassistant.model.PhotographStats
import cn.gdeiassistant.model.SelectedLocalImage
import cn.gdeiassistant.network.api.PhotographApi
import cn.gdeiassistant.network.api.PhotographCommentDto
import cn.gdeiassistant.network.api.PhotographPostDto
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
class PhotographViewModelTest {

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

    private fun photoDto(
        id: Int,
        category: PhotographCategory = PhotographCategory.CAMPUS,
        liked: Boolean = false
    ) = PhotographPostDto(
        id = id,
        title = "校园光影 $id",
        content = "雨后北门 $id",
        count = 1,
        type = category.rawValue,
        username = "林同学",
        authorId = "author-$id",
        createTime = "2026-12-07 16:%02d".format(id % 60),
        likeCount = 10 + id,
        commentCount = 2,
        liked = if (liked) 1 else 0,
        firstImageUrl = "https://example.com/photo-$id.jpg",
        imageUrls = listOf("https://example.com/photo-$id.jpg")
    )

    private fun fakeApi(
        onGetPosts: suspend (type: Int, start: Int, size: Int) -> DataJsonResult<List<PhotographPostDto>> = { _, _, _ ->
            DataJsonResult(success = true, code = 200, data = emptyList())
        },
        onGetMyPosts: suspend (start: Int, size: Int) -> DataJsonResult<List<PhotographPostDto>> = { _, _ ->
            DataJsonResult(success = true, code = 200, data = emptyList())
        },
        onGetDetail: suspend (id: String) -> DataJsonResult<PhotographPostDto> = {
            DataJsonResult(success = false, code = 404, message = "unused")
        },
        onGetComments: suspend (id: String) -> DataJsonResult<List<PhotographCommentDto>> = {
            DataJsonResult(success = true, code = 200, data = emptyList())
        },
        onSubmitComment: suspend (id: String, comment: String) -> JsonResult = { _, _ ->
            JsonResult(success = true, code = 200)
        },
        onLike: suspend (id: String) -> JsonResult = { JsonResult(success = true, code = 200) },
        onGetLikeCount: suspend () -> DataJsonResult<Int> = { DataJsonResult(success = true, code = 200, data = 56) }
    ): PhotographApi = object : PhotographApi {
        override suspend fun getPhotoCount(): DataJsonResult<Int> =
            DataJsonResult(success = true, code = 200, data = 12)

        override suspend fun getCommentCount(): DataJsonResult<Int> =
            DataJsonResult(success = true, code = 200, data = 34)

        override suspend fun getLikeCount(): DataJsonResult<Int> =
            onGetLikeCount()

        override suspend fun getPosts(type: Int, start: Int, size: Int): DataJsonResult<List<PhotographPostDto>> =
            onGetPosts(type, start, size)

        override suspend fun getMyPosts(start: Int, size: Int): DataJsonResult<List<PhotographPostDto>> =
            onGetMyPosts(start, size)

        override suspend fun getDetail(id: String): DataJsonResult<PhotographPostDto> =
            onGetDetail(id)

        override suspend fun getImage(id: String, index: Int): DataJsonResult<String> =
            DataJsonResult(success = false, code = 404, message = "unused")

        override suspend fun getComments(id: String): DataJsonResult<List<PhotographCommentDto>> =
            onGetComments(id)

        override suspend fun submitComment(id: String, comment: String): JsonResult =
            onSubmitComment(id, comment)

        override suspend fun like(id: String): JsonResult =
            onLike(id)

        override suspend fun publish(
            title: RequestBody,
            content: RequestBody,
            type: RequestBody,
            images: List<MultipartBody.Part>
        ): JsonResult = JsonResult(success = true, code = 200)
    }

    private fun createRepository(api: PhotographApi) = PhotographRepository(
        context = context,
        photographApi = api
    )

    @Test
    fun categorySwitchLatestRequestWinsOnStaleSuccessAndStaleFailure() = runTest {
        val campusStarted = CompletableDeferred<Unit>()
        val campusGate = CompletableDeferred<Unit>()
        val lifeCalls = AtomicInteger(0)
        val lifeFailStarted = CompletableDeferred<Unit>()
        val lifeFailGate = CompletableDeferred<Unit>()
        val api = fakeApi(
            onGetPosts = { type, _, _ ->
                if (type == PhotographCategory.CAMPUS.rawValue) {
                    campusStarted.complete(Unit)
                    campusGate.await()
                    DataJsonResult(success = true, code = 200, data = listOf(photoDto(88, PhotographCategory.CAMPUS)))
                } else if (lifeCalls.incrementAndGet() == 1) {
                    lifeFailStarted.complete(Unit)
                    lifeFailGate.await()
                    DataJsonResult(success = false, code = 500, message = "旧分类失败")
                } else {
                    DataJsonResult(success = true, code = 200, data = listOf(photoDto(3, PhotographCategory.LIFE)))
                }
            }
        )
        val viewModel = viewModels.track(PhotographViewModel(createRepository(api)))
        withContext(Dispatchers.Default) { withTimeout(5_000) { campusStarted.await() } }

        viewModel.selectCategory(PhotographCategory.LIFE)
        withContext(Dispatchers.Default) { withTimeout(5_000) { lifeFailStarted.await() } }

        viewModel.refresh()
        withContext(Dispatchers.Default) {
            withTimeout(5_000) { viewModel.state.first { !it.isLoading && it.posts.map { p -> p.id } == listOf("3") } }
        }

        campusGate.complete(Unit)
        lifeFailGate.complete(Unit)
        viewModel.awaitViewModelIdle()

        val state = viewModel.state.value
        assertEquals(PhotographCategory.LIFE, state.selectedCategory)
        assertEquals(listOf("3"), state.posts.map { it.id })
        assertFalse(state.isErrorState)
    }

    @Test
    fun loadMoreDedupesAndFailedRefreshRestoresPagingState() = runTest {
        val page1 = (1..PhotographRepository.PAGE_SIZE).map { photoDto(it) }
        val page2 = listOf(photoDto(PhotographRepository.PAGE_SIZE), photoDto(21), photoDto(22))
        val refreshCalls = AtomicInteger(0)
        val api = fakeApi(
            onGetPosts = { _, start, _ ->
                if (start == 0) {
                    if (refreshCalls.incrementAndGet() == 1) {
                        DataJsonResult(success = true, code = 200, data = page1)
                    } else {
                        DataJsonResult(success = false, code = 500, message = "作品列表刷新失败")
                    }
                } else {
                    DataJsonResult(success = true, code = 200, data = page2)
                }
            }
        )
        val viewModel = viewModels.track(PhotographViewModel(createRepository(api)))
        withContext(Dispatchers.Default) {
            withTimeout(5_000) { viewModel.state.first { !it.isLoading && it.posts.size == PhotographRepository.PAGE_SIZE } }
        }
        assertTrue(viewModel.state.value.hasMore)

        viewModel.loadMore()
        withContext(Dispatchers.Default) {
            withTimeout(5_000) { viewModel.state.first { !it.isLoadingMore && it.posts.size == 22 } }
        }
        assertEquals(22, viewModel.state.value.posts.size)
        assertEquals(PhotographRepository.PAGE_SIZE + page2.size, viewModel.state.value.nextStart)
        assertFalse(viewModel.state.value.hasMore)

        viewModel.refresh()
        withContext(Dispatchers.Default) {
            withTimeout(5_000) { viewModel.state.first { !it.isLoading && it.isErrorState } }
        }
        assertEquals(22, viewModel.state.value.posts.size)
        assertEquals(PhotographRepository.PAGE_SIZE + page2.size, viewModel.state.value.nextStart)
        assertFalse(viewModel.state.value.hasMore)
        assertEquals("作品列表刷新失败", viewModel.state.value.error)
    }

    @Test
    fun detailLikeCommentAndProfileFilterNoResultsAndPublishImagesWork() = runTest {
        val likeCalls = AtomicInteger(0)
        val commentsSent = java.util.Collections.synchronizedList(mutableListOf<String>())
        val detailCalls = AtomicInteger(0)
        val api = fakeApi(
            onGetDetail = {
                if (detailCalls.incrementAndGet() <= 3) {
                    DataJsonResult(success = true, code = 200, data = photoDto(8, liked = likeCalls.get() > 0))
                } else {
                    DataJsonResult(success = false, code = 500, message = "作品详情刷新失败")
                }
            },
            onLike = {
                likeCalls.incrementAndGet()
                JsonResult(success = true, code = 200)
            },
            onSubmitComment = { _, comment ->
                commentsSent.add(comment)
                JsonResult(success = true, code = 200)
            },
            onGetMyPosts = { _, _ ->
                DataJsonResult(success = true, code = 200, data = listOf(photoDto(1, PhotographCategory.CAMPUS)))
            }
        )
        val detailVm = viewModels.track(PhotographDetailViewModel(
            savedStateHandle = SavedStateHandle(mapOf(Routes.PHOTOGRAPH_POST_ID to "8")),
            context = context,
            photographRepository = createRepository(api)
        ))
        withContext(Dispatchers.Default) {
            withTimeout(5_000) { detailVm.state.first { !it.isLoading && it.detail != null } }
        }
        detailVm.like()
        withContext(Dispatchers.Default) {
            withTimeout(5_000) { detailVm.state.first { !it.isSubmitting && it.detail?.post?.isLiked == true } }
        }
        detailVm.submitComment(" 构图很棒 ")
        withContext(Dispatchers.Default) {
            withTimeout(5_000) { detailVm.state.first { !it.isSubmitting && commentsSent.isNotEmpty() } }
        }
        assertEquals(listOf("构图很棒"), commentsSent)

        detailVm.refresh()
        withContext(Dispatchers.Default) {
            withTimeout(5_000) { detailVm.state.first { !it.isLoading && it.isErrorState } }
        }
        assertNotNull(detailVm.state.value.detail)

        val profileVm = viewModels.track(PhotographProfileViewModel(createRepository(api)))
        withContext(Dispatchers.Default) {
            withTimeout(5_000) { profileVm.state.first { !it.isLoading && it.items.size == 1 } }
        }
        profileVm.selectCategory(PhotographCategory.LIFE)
        assertTrue(profileVm.state.value.isNoResultsState)
        assertFalse(profileVm.state.value.isErrorState)
        profileVm.clearFilter()
        assertEquals(listOf("1"), profileVm.state.value.visibleItems.map { it.id })

        val mockRepo: PhotographRepository = mock()
        whenever(mockRepo.publish(any(), any(), any(), any())).thenReturn(Result.success(Unit))
        val uriA: Uri = mock()
        val uriB: Uri = mock()
        val publishVm = viewModels.track(PhotographPublishViewModel(context, mockRepo))
        publishVm.addImages(listOf(SelectedLocalImage("a", uriA, "a.jpg")))
        publishVm.addImages(listOf(SelectedLocalImage("a", uriA, "a.jpg"), SelectedLocalImage("b", uriB, "b.jpg")))
        assertEquals(listOf(uriA, uriB), publishVm.state.value.images.map { it.uri })
        publishVm.removeImage(uriA)
        assertEquals(listOf(uriB), publishVm.state.value.images.map { it.uri })

        val events = java.util.Collections.synchronizedList(mutableListOf<PhotographEvent>())
        val collectJob = launch(UnconfinedTestDispatcher(testScheduler)) {
            publishVm.events.collect { events.add(it) }
        }
        publishVm.publish(" 雨后的北门 ", " 木棉开了 ", PhotographCategory.CAMPUS)
        verify(mockRepo).publish(
            title = "雨后的北门",
            content = "木棉开了",
            category = PhotographCategory.CAMPUS,
            images = listOf(uriB)
        )
        assertTrue(events.contains(PhotographEvent.Published))
        collectJob.cancel()
    }

    @Test
    fun failedStatsRequestKeepsPreviousNumbersAndSurfacesRetryUntilStatsSucceed() = runTest {
        val likeCountCalls = AtomicInteger(0)
        val api = fakeApi(
            onGetPosts = { _, _, _ -> DataJsonResult(success = true, code = 200, data = listOf(photoDto(1))) },
            onGetLikeCount = {
                if (likeCountCalls.incrementAndGet() == 2) {
                    DataJsonResult(success = false, code = 500, message = "统计失败")
                } else {
                    DataJsonResult(success = true, code = 200, data = 56)
                }
            }
        )
        val viewModel = viewModels.track(PhotographViewModel(createRepository(api)))
        withContext(Dispatchers.Default) {
            withTimeout(5_000) { viewModel.state.first { !it.isLoading && it.posts.size == 1 } }
        }
        assertEquals(PhotographStats(photoCount = 12, commentCount = 34, likeCount = 56), viewModel.state.value.stats)
        assertFalse(viewModel.state.value.isStatsErrorState)

        // Only the like-count request fails; the posts request succeeds.
        viewModel.refresh()
        withContext(Dispatchers.Default) {
            withTimeout(5_000) { viewModel.state.first { !it.isLoading } }
        }
        val afterFailure = viewModel.state.value
        assertEquals(PhotographStats(photoCount = 12, commentCount = 34, likeCount = 56), afterFailure.stats)
        assertTrue(afterFailure.isStatsErrorState)
        assertEquals("统计失败", afterFailure.statsError)
        assertFalse(afterFailure.isErrorState)

        // Stats recover on the next refresh and the stats error clears.
        viewModel.refresh()
        withContext(Dispatchers.Default) {
            withTimeout(5_000) { viewModel.state.first { !it.isLoading } }
        }
        assertFalse(viewModel.state.value.isStatsErrorState)
    }

    @Test
    fun repeatedStatsRetryWhileInFlightIssuesOnlyOneSetOfRequests() = runTest {
        val postCalls = AtomicInteger(0)
        val likeCalls = AtomicInteger(0)
        val retryStarted = CompletableDeferred<Unit>()
        val retryGate = CompletableDeferred<Unit>()
        val api = fakeApi(
            onGetPosts = { _, _, _ ->
                if (postCalls.incrementAndGet() == 3) {
                    retryStarted.complete(Unit)
                    retryGate.await()
                }
                DataJsonResult(success = true, code = 200, data = listOf(photoDto(1)))
            },
            onGetLikeCount = {
                if (likeCalls.incrementAndGet() == 2) {
                    DataJsonResult(success = false, code = 500, message = "统计失败")
                } else {
                    DataJsonResult(success = true, code = 200, data = 56)
                }
            }
        )
        val viewModel = viewModels.track(PhotographViewModel(createRepository(api)))
        viewModel.awaitViewModelIdle()
        viewModel.refresh()
        viewModel.awaitViewModelIdle()
        assertTrue(viewModel.state.value.isStatsErrorState)
        assertEquals(2, postCalls.get())
        assertEquals(2, likeCalls.get())

        viewModel.retryStats()
        withContext(Dispatchers.Default) { withTimeout(5_000) { retryStarted.await() } }
        viewModel.retryStats()
        viewModel.retryStats()
        retryGate.complete(Unit)
        viewModel.awaitViewModelIdle()

        assertEquals(3, postCalls.get())
        assertEquals(3, likeCalls.get())
        assertFalse(viewModel.state.value.isStatsErrorState)
    }
}
