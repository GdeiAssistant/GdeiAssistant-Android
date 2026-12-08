package cn.gdeiassistant.ui.dating

import cn.gdeiassistant.ui.TrackedViewModels
import android.content.Context
import android.net.Uri
import androidx.lifecycle.SavedStateHandle
import cn.gdeiassistant.data.DatingRepository
import cn.gdeiassistant.data.ProfileOptionsRepository
import cn.gdeiassistant.data.SessionManager
import cn.gdeiassistant.data.mapper.DatingDisplayMapper
import cn.gdeiassistant.data.text.DisplayTextResolver
import cn.gdeiassistant.model.DataJsonResult
import cn.gdeiassistant.model.DatingArea
import cn.gdeiassistant.model.DatingPickStatus
import cn.gdeiassistant.model.DatingPublishDraft
import cn.gdeiassistant.model.JsonResult
import cn.gdeiassistant.model.ProfileFormSupport
import cn.gdeiassistant.network.api.DatingApi
import cn.gdeiassistant.network.api.DatingPickDto
import cn.gdeiassistant.network.api.DatingProfileDetailDto
import cn.gdeiassistant.network.api.DatingProfileDto
import cn.gdeiassistant.ui.awaitViewModelIdle
import cn.gdeiassistant.ui.navigation.Routes
import java.util.concurrent.atomic.AtomicBoolean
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
class DatingViewModelTest {

    private val viewModels = TrackedViewModels()

    private lateinit var context: Context
    private lateinit var sessionManager: SessionManager

    @Before
    fun setUp() {
        Dispatchers.setMain(UnconfinedTestDispatcher())
        context = mock()
        whenever(context.getString(any())).thenReturn("default")
        sessionManager = mock()
        whenever(sessionManager.currentUsername()).thenReturn("current_user")
    }

    @After
    fun tearDown() {
        viewModels.cancelAll()
        Dispatchers.resetMain()
    }

    private fun profileDto(
        id: Int,
        area: DatingArea = DatingArea.GIRL,
        username: String = "peer_$id"
    ) = DatingProfileDto(
        profileId = id,
        username = username,
        authorId = "author-$id",
        nickname = "室友$id",
        grade = 2,
        faculty = "计算机科学系",
        hometown = "广州",
        content = "喜欢运动和自习 $id",
        qq = "1000$id",
        wechat = "wx_$id",
        area = area.remoteValue,
        state = 1,
        pictureURL = "https://example.com/dating-$id.jpg"
    )

    private fun fakeApi(
        onGetProfiles: suspend (area: Int, start: Int) -> DataJsonResult<List<DatingProfileDto>> = { _, _ ->
            DataJsonResult(success = true, code = 200, data = emptyList())
        },
        onGetProfileDetail: suspend (id: String) -> DataJsonResult<DatingProfileDetailDto> = {
            DataJsonResult(success = false, code = 404, message = "unused")
        },
        onGetReceivedPicks: suspend () -> DataJsonResult<List<DatingPickDto>> = {
            DataJsonResult(success = true, code = 200, data = emptyList())
        },
        onGetSentPicks: suspend () -> DataJsonResult<List<DatingPickDto>> = {
            DataJsonResult(success = true, code = 200, data = emptyList())
        },
        onGetMyPosts: suspend () -> DataJsonResult<List<DatingProfileDto>> = {
            DataJsonResult(success = true, code = 200, data = emptyList())
        },
        onSubmitPick: suspend (profileId: String, content: String) -> JsonResult = { _, _ ->
            JsonResult(success = true, code = 200)
        },
        onUpdatePickState: suspend (id: String, state: Int) -> JsonResult = { _, _ ->
            JsonResult(success = true, code = 200)
        },
        onUpdateProfileState: suspend (id: String, state: Int) -> JsonResult = { _, _ ->
            JsonResult(success = true, code = 200)
        }
    ): DatingApi = object : DatingApi {
        override suspend fun getProfiles(area: Int, start: Int): DataJsonResult<List<DatingProfileDto>> =
            onGetProfiles(area, start)

        override suspend fun getProfileDetail(id: String): DataJsonResult<DatingProfileDetailDto> =
            onGetProfileDetail(id)

        override suspend fun getReceivedPicks(): DataJsonResult<List<DatingPickDto>> =
            onGetReceivedPicks()

        override suspend fun getSentPicks(): DataJsonResult<List<DatingPickDto>> =
            onGetSentPicks()

        override suspend fun getMyPosts(): DataJsonResult<List<DatingProfileDto>> =
            onGetMyPosts()

        override suspend fun publish(
            nickname: RequestBody,
            grade: RequestBody,
            faculty: RequestBody,
            hometown: RequestBody,
            content: RequestBody,
            area: RequestBody,
            qq: RequestBody?,
            wechat: RequestBody?,
            image: MultipartBody.Part?
        ): JsonResult = JsonResult(success = true, code = 200)

        override suspend fun submitPick(profileId: String, content: String): JsonResult =
            onSubmitPick(profileId, content)

        override suspend fun updatePickState(id: String, state: Int): JsonResult =
            onUpdatePickState(id, state)

        override suspend fun updateProfileState(id: String, state: Int): JsonResult =
            onUpdateProfileState(id, state)
    }

    private fun createRepository(api: DatingApi) = DatingRepository(
        context = context,
        datingApi = api,
        sessionManager = sessionManager
    )

    private fun createMapper() = DatingDisplayMapper(DisplayTextResolver(context))

    @Test
    fun areaSwitchLatestRequestWinsOnStaleSuccessAndStaleFailure() = runTest {
        val girlStarted = CompletableDeferred<Unit>()
        val girlGate = CompletableDeferred<Unit>()
        val boyCalls = AtomicInteger(0)
        val boyFailStarted = CompletableDeferred<Unit>()
        val boyFailGate = CompletableDeferred<Unit>()
        val api = fakeApi(
            onGetProfiles = { area, _ ->
                if (area == DatingArea.GIRL.remoteValue) {
                    girlStarted.complete(Unit)
                    girlGate.await()
                    DataJsonResult(success = true, code = 200, data = listOf(profileDto(99, DatingArea.GIRL)))
                } else if (boyCalls.incrementAndGet() == 1) {
                    boyFailStarted.complete(Unit)
                    boyFailGate.await()
                    DataJsonResult(success = false, code = 500, message = "旧分区失败")
                } else {
                    DataJsonResult(success = true, code = 200, data = listOf(profileDto(2, DatingArea.BOY)))
                }
            }
        )
        val viewModel = viewModels.track(DatingFeedViewModel(createRepository(api), createMapper()))
        withContext(Dispatchers.Default) { withTimeout(5_000) { girlStarted.await() } }

        viewModel.selectArea(DatingArea.BOY)
        withContext(Dispatchers.Default) { withTimeout(5_000) { boyFailStarted.await() } }

        viewModel.refresh()
        withContext(Dispatchers.Default) {
            withTimeout(5_000) { viewModel.state.first { !it.isLoading && it.profiles.map { p -> p.id } == listOf("2") } }
        }

        girlGate.complete(Unit)
        boyFailGate.complete(Unit)
        viewModel.awaitViewModelIdle()

        val state = viewModel.state.value
        assertEquals(DatingArea.BOY, state.selectedArea)
        assertEquals(listOf("2"), state.profiles.map { it.id })
        assertFalse(state.isErrorState)
    }

    @Test
    fun feedLoadMoreDedupesAndFailedRefreshRestoresPagingState() = runTest {
        val page1 = (1..DatingRepository.PAGE_SIZE).map { profileDto(it) }
        val page2 = listOf(profileDto(DatingRepository.PAGE_SIZE), profileDto(11))
        val refreshCalls = AtomicInteger(0)
        val api = fakeApi(
            onGetProfiles = { _, start ->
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
        val viewModel = viewModels.track(DatingFeedViewModel(createRepository(api), createMapper()))
        withContext(Dispatchers.Default) {
            withTimeout(5_000) { viewModel.state.first { !it.isLoading && it.profiles.size == DatingRepository.PAGE_SIZE } }
        }
        assertTrue(viewModel.state.value.hasMore)

        viewModel.loadMore()
        withContext(Dispatchers.Default) {
            withTimeout(5_000) { viewModel.state.first { !it.isLoadingMore && it.profiles.size == 11 } }
        }
        assertEquals(11, viewModel.state.value.profiles.size)
        assertEquals(DatingRepository.PAGE_SIZE + page2.size, viewModel.state.value.nextStart)
        assertFalse(viewModel.state.value.hasMore)

        viewModel.refresh()
        withContext(Dispatchers.Default) {
            withTimeout(5_000) { viewModel.state.first { !it.isLoading && it.isErrorState } }
        }
        assertEquals(11, viewModel.state.value.profiles.size)
        assertEquals(DatingRepository.PAGE_SIZE + page2.size, viewModel.state.value.nextStart)
        assertFalse(viewModel.state.value.hasMore)
        assertEquals("刷新失败", viewModel.state.value.error)
    }

    @Test
    fun detailSubmitPickAndCenterActionsAreWiredAndKeepContentOnFailedRefresh() = runTest {
        val submittedPicks = java.util.Collections.synchronizedList(mutableListOf<Pair<String, String>>())
        val detailCalls = AtomicInteger(0)
        val pickStateUpdates = java.util.Collections.synchronizedList(mutableListOf<Pair<String, Int>>())
        val hiddenIds = java.util.Collections.synchronizedList(mutableListOf<String>())
        val pickUpdated = CompletableDeferred<Unit>()
        val profileHidden = CompletableDeferred<Unit>()
        val failCenterRefresh = AtomicBoolean(false)

        val api = fakeApi(
            onGetProfileDetail = {
                if (detailCalls.incrementAndGet() <= 2) {
                    DataJsonResult(
                        success = true,
                        code = 200,
                        data = DatingProfileDetailDto(
                            profile = profileDto(5),
                            isContactVisible = false,
                            isPickNotAvailable = submittedPicks.isNotEmpty()
                        )
                    )
                } else {
                    DataJsonResult(success = false, code = 500, message = "资料刷新失败")
                }
            },
            onSubmitPick = { id, content ->
                submittedPicks.add(id to content)
                JsonResult(success = true, code = 200)
            },
            onGetReceivedPicks = {
                if (!failCenterRefresh.get()) {
                    DataJsonResult(
                        success = true,
                        code = 200,
                        data = listOf(DatingPickDto(pickId = 20, roommateProfile = profileDto(5), content = "你好", state = 0))
                    )
                } else {
                    DataJsonResult(success = false, code = 500, message = "互动中心刷新失败")
                }
            },
            onGetMyPosts = {
                DataJsonResult(success = true, code = 200, data = listOf(profileDto(30, username = "current_user")))
            },
            onUpdatePickState = { id, state ->
                pickStateUpdates.add(id to state)
                pickUpdated.complete(Unit)
                JsonResult(success = true, code = 200)
            },
            onUpdateProfileState = { id, state ->
                if (state == 0) hiddenIds.add(id)
                profileHidden.complete(Unit)
                JsonResult(success = true, code = 200)
            }
        )

        val detailVm = viewModels.track(DatingDetailViewModel(
            savedStateHandle = SavedStateHandle(mapOf(Routes.DATING_PROFILE_ID to "5")),
            context = context,
            datingRepository = createRepository(api),
            datingDisplayMapper = createMapper()
        ))
        withContext(Dispatchers.Default) {
            withTimeout(5_000) { detailVm.state.first { !it.isLoading && it.detail != null } }
        }
        detailVm.submitPick(" 想认识一下 ")
        withContext(Dispatchers.Default) {
            withTimeout(5_000) { detailVm.state.first { !it.isSubmitting && it.detail?.isPickNotAvailable == true } }
        }
        assertEquals(listOf("5" to "想认识一下"), submittedPicks)

        detailVm.refresh()
        withContext(Dispatchers.Default) {
            withTimeout(5_000) { detailVm.state.first { !it.isLoading && it.isErrorState } }
        }
        assertNotNull(detailVm.state.value.detail)

        val centerVm = viewModels.track(DatingViewModel(
            context = context,
            datingRepository = createRepository(api),
            datingDisplayMapper = createMapper(),
            savedStateHandle = SavedStateHandle(mapOf(Routes.DATING_CENTER_TAB to "posts"))
        ))
        assertEquals(DatingCenterTab.POSTS, centerVm.state.value.selectedTab)
        withContext(Dispatchers.Default) {
            withTimeout(5_000) { centerVm.state.first { !it.isLoading && centerVm.state.value.hasLoadedOnce } }
        }
        centerVm.updatePickState("20", DatingPickStatus.ACCEPTED)
        withContext(Dispatchers.Default) { withTimeout(5_000) { pickUpdated.await() } }
        centerVm.hideProfile("30")
        withContext(Dispatchers.Default) { withTimeout(5_000) { profileHidden.await() } }
        withContext(Dispatchers.Default) {
            withTimeout(5_000) { centerVm.state.first { !it.isLoading } }
        }
        assertEquals(listOf("20" to DatingPickStatus.ACCEPTED.remoteValue), pickStateUpdates)
        assertEquals(listOf("30"), hiddenIds)

        failCenterRefresh.set(true)
        centerVm.refresh()
        withContext(Dispatchers.Default) {
            withTimeout(5_000) { centerVm.state.first { !it.isLoading && it.isErrorState } }
        }
        assertTrue(centerVm.state.value.hasAnyContent)
        assertEquals(listOf("20"), centerVm.state.value.receivedItems.map { it.id })
    }

    @Test
    fun publishSubmitsNormalizedDraft() = runTest {
        val repository: DatingRepository = mock()
        val optionsRepository: ProfileOptionsRepository = mock()
        whenever(optionsRepository.currentOptions()).thenReturn(ProfileFormSupport.defaultOptions)
        whenever(optionsRepository.getOptions(false)).thenReturn(Result.success(ProfileFormSupport.defaultOptions))
        whenever(repository.publish(any(), any())).thenReturn(Result.success(Unit))
        val imageUri: Uri = mock()

        val viewModel = viewModels.track(DatingPublishViewModel(context, repository, optionsRepository))
        val events = java.util.Collections.synchronizedList(mutableListOf<DatingModuleEvent>())
        val collectJob = launch(UnconfinedTestDispatcher(testScheduler)) {
            viewModel.events.collect { events.add(it) }
        }

        val faculty = ProfileFormSupport.defaultOptions.facultyOptions.first { it != ProfileFormSupport.UnselectedOption }
        viewModel.submit(
            nickname = " 小林 ",
            grade = 2,
            area = DatingArea.BOY,
            faculty = faculty,
            hometown = " 广州 ",
            qq = " 123456 ",
            wechat = " wx_lin ",
            content = " 喜欢夜跑和羽毛球 ",
            image = imageUri
        )

        verify(repository).publish(
            draft = DatingPublishDraft(
                nickname = "小林",
                grade = 2,
                area = DatingArea.BOY,
                faculty = faculty,
                hometown = "广州",
                qq = "123456",
                wechat = "wx_lin",
                content = "喜欢夜跑和羽毛球"
            ),
            image = imageUri
        )
        assertTrue(events.contains(DatingModuleEvent.Submitted))
        collectJob.cancel()
    }

    @Test
    fun feedKeepsLoadingPastPagesWhereOnlyOwnProfilesRemain() = runTest {
        val ownPage = (1..DatingRepository.PAGE_SIZE).map { profileDto(it, username = "current_user") }
        val api = fakeApi(
            onGetProfiles = { _, start ->
                DataJsonResult(
                    success = true,
                    code = 200,
                    data = if (start == 0) ownPage else listOf(profileDto(50))
                )
            }
        )
        val viewModel = viewModels.track(DatingFeedViewModel(createRepository(api), createMapper()))
        withContext(Dispatchers.Default) {
            withTimeout(5_000) { viewModel.state.first { !it.isLoading } }
        }
        assertEquals(listOf("50"), viewModel.state.value.profiles.map { it.id })
        assertFalse(viewModel.state.value.hasMore)
    }

    @Test
    fun feedStillOffersLoadMoreWhenScanLimitIsReachedWithNothingVisible() = runTest {
        val ownPage = (1..DatingRepository.PAGE_SIZE).map { profileDto(it, username = "current_user") }
        val scanLimitRows = DatingRepository.MAX_FILTERED_PAGE_SCANS * DatingRepository.PAGE_SIZE
        val api = fakeApi(
            onGetProfiles = { _, start ->
                DataJsonResult(
                    success = true,
                    code = 200,
                    data = if (start < scanLimitRows) ownPage else listOf(profileDto(60))
                )
            }
        )
        val viewModel = viewModels.track(DatingFeedViewModel(createRepository(api), createMapper()))
        withContext(Dispatchers.Default) {
            withTimeout(5_000) { viewModel.state.first { !it.isLoading } }
        }
        assertTrue(viewModel.state.value.profiles.isEmpty())
        assertTrue(viewModel.state.value.hasMore)
        assertEquals(scanLimitRows, viewModel.state.value.nextStart)

        viewModel.loadMore()
        withContext(Dispatchers.Default) {
            withTimeout(5_000) { viewModel.state.first { !it.isLoadingMore && it.profiles.isNotEmpty() } }
        }
        assertEquals(listOf("60"), viewModel.state.value.profiles.map { it.id })
    }
}
