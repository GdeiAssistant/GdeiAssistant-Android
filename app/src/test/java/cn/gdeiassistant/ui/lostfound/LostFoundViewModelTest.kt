package cn.gdeiassistant.ui.lostfound

import cn.gdeiassistant.ui.TrackedViewModels
import cn.gdeiassistant.ui.awaitViewModelIdle
import android.content.Context
import android.net.Uri
import androidx.lifecycle.SavedStateHandle
import cn.gdeiassistant.data.LostFoundRepository
import cn.gdeiassistant.data.ProfileOptionsRepository
import cn.gdeiassistant.data.ProfileRepository
import cn.gdeiassistant.data.mapper.LostFoundDisplayMapper
import cn.gdeiassistant.data.text.DisplayTextResolver
import cn.gdeiassistant.model.DataJsonResult
import cn.gdeiassistant.model.JsonResult
import cn.gdeiassistant.model.LostFoundDraft
import cn.gdeiassistant.model.LostFoundItemState
import cn.gdeiassistant.model.LostFoundType
import cn.gdeiassistant.model.ProfileFormSupport
import cn.gdeiassistant.model.UserProfileSummary
import cn.gdeiassistant.network.api.LostFoundApi
import cn.gdeiassistant.network.api.LostFoundDetailDto
import cn.gdeiassistant.network.api.LostFoundItemDto
import cn.gdeiassistant.network.api.LostFoundPersonalSummaryDto
import cn.gdeiassistant.network.api.ProfileApi
import cn.gdeiassistant.ui.navigation.Routes
import java.util.concurrent.atomic.AtomicInteger
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.NonCancellable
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
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.mockito.kotlin.any
import org.mockito.kotlin.mock
import org.mockito.kotlin.verify
import org.mockito.kotlin.whenever

@OptIn(ExperimentalCoroutinesApi::class)
class LostFoundViewModelTest {

    private val viewModels = TrackedViewModels()

    private lateinit var context: Context
    private lateinit var profileRepository: ProfileRepository
    private lateinit var profileApi: ProfileApi

    @Before
    fun setUp() {
        Dispatchers.setMain(UnconfinedTestDispatcher())
        context = mock()
        whenever(context.getString(any())).thenReturn("default")
        profileRepository = mock()
        profileApi = mock()
    }

    @After
    fun tearDown() {
        viewModels.cancelAll()
        Dispatchers.resetMain()
    }

    private fun activeItem(
        id: Int,
        name: String,
        lostType: LostFoundType,
        itemType: Int,
        location: String = "图书馆三楼自习区"
    ) = LostFoundItemDto(
        id = id,
        username = "student$id",
        name = name,
        description = "描述 $id",
        location = location,
        itemType = itemType,
        lostType = lostType.remoteValue,
        state = LostFoundItemState.ACTIVE.remoteValue,
        publishTime = "2026-12-07 10:0$id"
    )

    private fun fakeApi(
        onGetLostItems: suspend (start: Int) -> DataJsonResult<List<LostFoundItemDto>> = {
            DataJsonResult(success = true, code = 200, data = emptyList())
        },
        onGetFoundItems: suspend (start: Int) -> DataJsonResult<List<LostFoundItemDto>> = {
            DataJsonResult(success = true, code = 200, data = emptyList())
        },
        onGetProfileSummary: suspend (start: Int) -> DataJsonResult<LostFoundPersonalSummaryDto> = {
            DataJsonResult(
                success = true,
                code = 200,
                data = LostFoundPersonalSummaryDto(emptyList(), emptyList(), emptyList())
            )
        },
        onGetItemDetail: suspend (id: String) -> DataJsonResult<LostFoundDetailDto> = {
            DataJsonResult(success = false, code = 404, message = "unused")
        },
        onUpdateItem: suspend (
            id: String,
            name: String,
            description: String,
            location: String,
            itemType: Int,
            lostType: Int,
            qq: String?,
            wechat: String?,
            phone: String?
        ) -> JsonResult = { _, _, _, _, _, _, _, _, _ ->
            JsonResult(success = true, code = 200)
        },
        onMarkDidFound: suspend (id: String) -> JsonResult = {
            JsonResult(success = true, code = 200)
        }
    ): LostFoundApi = object : LostFoundApi {
        override suspend fun getLostItems(start: Int): DataJsonResult<List<LostFoundItemDto>> =
            onGetLostItems(start)

        override suspend fun getFoundItems(start: Int): DataJsonResult<List<LostFoundItemDto>> =
            onGetFoundItems(start)

        override suspend fun getItemDetail(id: String): DataJsonResult<LostFoundDetailDto> =
            onGetItemDetail(id)

        override suspend fun getItemPreview(id: String): DataJsonResult<String> =
            DataJsonResult(success = false, code = 404, message = "unused")

        override suspend fun getProfileSummary(start: Int): DataJsonResult<LostFoundPersonalSummaryDto> =
            onGetProfileSummary(start)

        override suspend fun publish(
            name: RequestBody,
            description: RequestBody,
            location: RequestBody,
            itemType: RequestBody,
            lostType: RequestBody,
            qq: RequestBody?,
            wechat: RequestBody?,
            phone: RequestBody?,
            images: List<MultipartBody.Part>
        ): JsonResult = JsonResult(success = true, code = 200)

        override suspend fun updateItem(
            id: String,
            name: String,
            description: String,
            location: String,
            itemType: Int,
            lostType: Int,
            qq: String?,
            wechat: String?,
            phone: String?
        ): JsonResult = onUpdateItem(id, name, description, location, itemType, lostType, qq, wechat, phone)

        override suspend fun markDidFound(id: String): JsonResult = onMarkDidFound(id)
    }

    private fun createRepository(api: LostFoundApi): LostFoundRepository = LostFoundRepository(
        context = context,
        lostFoundApi = api,
        profileRepository = profileRepository,
        profileOptionsRepository = ProfileOptionsRepository(context = context, profileApi = profileApi)
    )

    @Test
    fun itemTypesModesAndStatesMatchBackendRangesTwelveAndTwo() = runTest {
        val viewModel = viewModels.track(LostFoundViewModel(
            lostFoundRepository = createRepository(fakeApi()),
            displayMapper = LostFoundDisplayMapper(DisplayTextResolver(context))
        ))
        withContext(Dispatchers.Default) {
            withTimeout(5_000) { viewModel.state.first { !it.isLoading } }
        }

        val itemTypes = viewModel.state.value.itemTypeOptions
        val expectedTypes = ProfileFormSupport.defaultOptions.lostFoundItemTypes
        assertEquals(12, itemTypes.size)
        assertEquals((0..11).toList(), itemTypes.map { it.id })
        assertEquals(expectedTypes.map { it.code }, itemTypes.map { it.id })
        assertEquals(expectedTypes.map { it.label }, itemTypes.map { it.title })

        assertEquals(2, LostFoundType.entries.size)
        assertEquals(listOf(0, 1), LostFoundType.entries.map { it.remoteValue })
        assertEquals(LostFoundType.LOST, LostFoundType.fromRemote(0))
        assertEquals(LostFoundType.FOUND, LostFoundType.fromRemote(1))

        assertEquals(LostFoundItemState.ACTIVE, LostFoundItemState.fromRemote(0))
        assertEquals(LostFoundItemState.RESOLVED, LostFoundItemState.fromRemote(1))
        assertEquals(LostFoundItemState.SYSTEM_DELETED, LostFoundItemState.fromRemote(2))
    }

    @Test
    fun filtersByLostTypeItemTypeAndSearchQueryAndClearFiltersResets() = runTest {
        val api = fakeApi(
            onGetLostItems = {
                DataJsonResult(
                    success = true,
                    code = 200,
                    data = listOf(
                        activeItem(1, "校园卡一张", LostFoundType.LOST, itemType = 1, location = "图书馆三楼"),
                        activeItem(2, "宿舍钥匙一串", LostFoundType.LOST, itemType = 5, location = "体育馆看台")
                    )
                )
            },
            onGetFoundItems = {
                DataJsonResult(
                    success = true,
                    code = 200,
                    data = listOf(
                        activeItem(3, "黑色折叠伞", LostFoundType.FOUND, itemType = 7, location = "第二教学楼 A301")
                    )
                )
            }
        )
        val viewModel = viewModels.track(LostFoundViewModel(
            lostFoundRepository = createRepository(api),
            displayMapper = LostFoundDisplayMapper(DisplayTextResolver(context))
        ))
        withContext(Dispatchers.Default) {
            withTimeout(5_000) { viewModel.state.first { !it.isLoading && it.items.size == 3 } }
        }

        viewModel.selectFilter(LostFoundFilter.LOST)
        assertEquals(setOf("1", "2"), viewModel.state.value.visibleItems.map { it.id }.toSet())

        viewModel.selectItemType(5)
        assertEquals(listOf("2"), viewModel.state.value.visibleItems.map { it.id })

        viewModel.clearFilters()
        assertEquals(LostFoundFilter.ALL, viewModel.state.value.selectedFilter)
        assertNull(viewModel.state.value.selectedItemTypeId)
        assertEquals("", viewModel.state.value.query)
        assertEquals(3, viewModel.state.value.visibleItems.size)

        viewModel.updateQuery("A301")
        assertEquals(listOf("3"), viewModel.state.value.visibleItems.map { it.id })

        viewModel.updateQuery("完全不存在的关键词")
        assertTrue(viewModel.state.value.isNoResultsState)
        assertFalse(viewModel.state.value.isErrorState)
        assertFalse(viewModel.state.value.isEmptyState)
    }

    @Test
    fun failedRequestShowsErrorStateAndNeverNoResults() = runTest {
        val api = fakeApi(
            onGetLostItems = { throw IllegalStateException() },
            onGetFoundItems = { DataJsonResult(success = true, code = 200, data = emptyList()) }
        )
        val viewModel = viewModels.track(LostFoundViewModel(
            lostFoundRepository = createRepository(api),
            displayMapper = LostFoundDisplayMapper(DisplayTextResolver(context))
        ))
        withContext(Dispatchers.Default) {
            withTimeout(5_000) { viewModel.state.first { !it.isLoading } }
        }

        viewModel.updateQuery("钥匙")
        viewModel.selectItemType(5)
        val state = viewModel.state.value
        assertNull(state.error)
        assertTrue(state.hasError)
        assertTrue(state.isErrorState)
        assertFalse(state.isNoResultsState)
        assertFalse(state.isEmptyState)
    }

    @Test
    fun earlierRefreshFinishingLateDoesNotOverwriteNewerRefresh() = runTest {
        val calls = AtomicInteger(0)
        val staleStarted = CompletableDeferred<Unit>()
        val staleGate = CompletableDeferred<DataJsonResult<List<LostFoundItemDto>>>()
        val api = fakeApi(
            onGetLostItems = {
                when (calls.incrementAndGet()) {
                    1 -> DataJsonResult(success = true, code = 200, data = emptyList())
                    2 -> {
                        staleStarted.complete(Unit)
                        withContext(NonCancellable) { staleGate.await() }
                    }
                    else -> DataJsonResult(
                        success = true,
                        code = 200,
                        data = listOf(activeItem(202, "最新校园卡", LostFoundType.LOST, itemType = 1))
                    )
                }
            }
        )
        val viewModel = viewModels.track(LostFoundViewModel(
            lostFoundRepository = createRepository(api),
            displayMapper = LostFoundDisplayMapper(DisplayTextResolver(context))
        ))
        withContext(Dispatchers.Default) {
            withTimeout(5_000) { viewModel.state.first { !it.isLoading } }
        }

        viewModel.refresh()
        withContext(Dispatchers.Default) {
            withTimeout(5_000) { staleStarted.await() }
        }

        viewModel.refresh()
        withContext(Dispatchers.Default) {
            withTimeout(5_000) { viewModel.state.first { !it.isLoading && it.items.map { item -> item.id } == listOf("202") } }
        }

        staleGate.complete(
            DataJsonResult(
                success = true,
                code = 200,
                data = listOf(activeItem(101, "旧校园卡", LostFoundType.LOST, itemType = 1))
            )
        )
        viewModel.awaitViewModelIdle()

        assertEquals(listOf("202"), viewModel.state.value.items.map { it.id })
        assertFalse(viewModel.state.value.isLoading)
    }

    @Test
    fun profileViewModelPreservesTabsAndMarkDidFoundAction() = runTest {
        whenever(profileRepository.getProfile()).thenReturn(
            Result.success(UserProfileSummary(username = "alice", nickname = "陈同学"))
        )
        val markedId = CompletableDeferred<String>()
        val api = fakeApi(
            onGetProfileSummary = {
                DataJsonResult(
                    success = true,
                    code = 200,
                    data = LostFoundPersonalSummaryDto(
                        lost = listOf(activeItem(5101, "丢失耳机", LostFoundType.LOST, itemType = 10)),
                        found = listOf(activeItem(5102, "拾获雨伞", LostFoundType.FOUND, itemType = 7)),
                        didfound = listOf(
                            activeItem(5103, "已找回校园卡", LostFoundType.LOST, itemType = 1)
                                .copy(state = LostFoundItemState.RESOLVED.remoteValue)
                        )
                    )
                )
            },
            onMarkDidFound = { id ->
                markedId.complete(id)
                JsonResult(success = true, code = 200)
            }
        )
        val viewModel = viewModels.track(LostFoundProfileViewModel(
            context = context,
            lostFoundRepository = createRepository(api),
            displayMapper = LostFoundDisplayMapper(DisplayTextResolver(context))
        ))
        withContext(Dispatchers.Default) {
            withTimeout(5_000) { viewModel.state.first { !it.isLoading && it.summary != null } }
        }

        assertEquals(listOf("5101"), viewModel.state.value.visibleItems.map { it.id })
        viewModel.selectTab(LostFoundProfileTab.FOUND)
        assertEquals(listOf("5102"), viewModel.state.value.visibleItems.map { it.id })
        viewModel.selectTab(LostFoundProfileTab.DID_FOUND)
        assertEquals(listOf("5103"), viewModel.state.value.visibleItems.map { it.id })

        viewModel.markDidFound("5101")
        val recorded = withContext(Dispatchers.Default) {
            withTimeout(5_000) { markedId.await() }
        }

        assertEquals("5101", recorded)
    }

    @Test
    fun loadMoreReachesMatchesOnLaterPagesAndDoesNotClaimNoResultsWhileMorePagesExist() = runTest {
        val requestedLostStarts = java.util.Collections.synchronizedList(mutableListOf<Int>())
        val firstPage = (1..LostFoundRepository.PAGE_SIZE).map { index ->
            activeItem(
                id = index,
                name = "校园卡 #$index",
                lostType = LostFoundType.LOST,
                itemType = 1,
                location = "教学楼"
            )
        }
        val secondPage = listOf(
            activeItem(
                id = 99,
                name = "宿舍钥匙一串",
                lostType = LostFoundType.LOST,
                itemType = 5,
                location = "体育馆"
            )
        )
        val api = fakeApi(
            onGetLostItems = { start ->
                requestedLostStarts.add(start)
                when (start) {
                    0 -> DataJsonResult(success = true, code = 200, data = firstPage)
                    LostFoundRepository.PAGE_SIZE -> DataJsonResult(success = true, code = 200, data = secondPage)
                    else -> DataJsonResult(success = true, code = 200, data = emptyList())
                }
            },
            onGetFoundItems = {
                DataJsonResult(success = true, code = 200, data = emptyList())
            }
        )
        val viewModel = viewModels.track(LostFoundViewModel(
            lostFoundRepository = createRepository(api),
            displayMapper = LostFoundDisplayMapper(DisplayTextResolver(context))
        ))
        withContext(Dispatchers.Default) {
            withTimeout(5_000) { viewModel.state.first { !it.isLoading && it.items.size == LostFoundRepository.PAGE_SIZE } }
        }

        viewModel.selectItemType(5)
        viewModel.updateQuery("钥匙")

        val beforeLoadMore = viewModel.state.value
        assertTrue(beforeLoadMore.hasMore)
        assertTrue(beforeLoadMore.visibleItems.isEmpty())
        assertFalse(beforeLoadMore.isNoResultsState)
        assertTrue(beforeLoadMore.hasUnloadedMatchesCandidate)

        viewModel.loadMore()
        withContext(Dispatchers.Default) {
            withTimeout(5_000) { viewModel.state.first { !it.isLoadingMore && it.items.size == LostFoundRepository.PAGE_SIZE + 1 } }
        }

        val afterLoadMore = viewModel.state.value
        assertEquals(listOf(0, LostFoundRepository.PAGE_SIZE), requestedLostStarts)
        assertFalse(afterLoadMore.hasMore)
        assertEquals(listOf("99"), afterLoadMore.visibleItems.map { it.id })

        viewModel.updateQuery("彻底不存在的物品")
        assertTrue(viewModel.state.value.isNoResultsState)
    }

    @Test
    fun loadMoreFailureStaysOnItsOwnTabAndRetryRequestsThatTabsPage() = runTest {
        val requestedLostStarts = java.util.Collections.synchronizedList(mutableListOf<Int>())
        val requestedFoundStarts = java.util.Collections.synchronizedList(mutableListOf<Int>())
        val lostSecondStarted = CompletableDeferred<Unit>()
        val lostSecondGate = CompletableDeferred<Unit>()
        val lostSecondCalls = AtomicInteger(0)
        val lostFirst = (1..LostFoundRepository.PAGE_SIZE).map {
            activeItem(it, "丢失物品 $it", LostFoundType.LOST, itemType = 1)
        }
        val foundFirst = (1001..1000 + LostFoundRepository.PAGE_SIZE).map {
            activeItem(it, "拾获物品 $it", LostFoundType.FOUND, itemType = 2)
        }
        val api = fakeApi(
            onGetLostItems = { start ->
                requestedLostStarts.add(start)
                if (start == 0) {
                    DataJsonResult(success = true, code = 200, data = lostFirst)
                } else if (lostSecondCalls.incrementAndGet() == 1) {
                    lostSecondStarted.complete(Unit)
                    withContext(NonCancellable) { lostSecondGate.await() }
                    DataJsonResult(success = false, code = 500, message = "寻物加载失败")
                } else {
                    DataJsonResult(success = true, code = 200, data = emptyList())
                }
            },
            onGetFoundItems = { start ->
                requestedFoundStarts.add(start)
                DataJsonResult(success = true, code = 200, data = if (start == 0) foundFirst else emptyList())
            }
        )
        val viewModel = viewModels.track(LostFoundViewModel(
            lostFoundRepository = createRepository(api),
            displayMapper = LostFoundDisplayMapper(DisplayTextResolver(context))
        ))
        withContext(Dispatchers.Default) {
            withTimeout(5_000) { viewModel.state.first { !it.isLoading && it.items.size == LostFoundRepository.PAGE_SIZE * 2 } }
        }

        // Load more on the lost tab, then switch to found while that request is still in flight.
        viewModel.selectFilter(LostFoundFilter.LOST)
        viewModel.loadMore()
        withContext(Dispatchers.Default) { withTimeout(5_000) { lostSecondStarted.await() } }
        viewModel.selectFilter(LostFoundFilter.FOUND)
        assertFalse(viewModel.state.value.isLoadingMore)

        // The lost request fails: only the lost tab records the error.
        lostSecondGate.complete(Unit)
        withContext(Dispatchers.Default) {
            withTimeout(5_000) { viewModel.state.first { it.lostMore.hasError } }
        }
        val foundState = viewModel.state.value
        assertFalse(foundState.hasLoadMoreError)
        assertFalse(foundState.isLoadMoreErrorState)
        assertNull(foundState.loadMoreError)
        assertFalse(foundState.isLoadingMore)

        viewModel.selectFilter(LostFoundFilter.LOST)
        val lostState = viewModel.state.value
        assertTrue(lostState.isLoadMoreErrorState)
        assertEquals("寻物加载失败", lostState.loadMoreError)

        // Retry on the lost tab requests the lost page again, not the found page.
        viewModel.loadMore()
        withContext(Dispatchers.Default) {
            withTimeout(5_000) { viewModel.state.first { !it.lostMore.isLoading && !it.lostMore.hasError } }
        }
        assertEquals(listOf(0, LostFoundRepository.PAGE_SIZE, LostFoundRepository.PAGE_SIZE), requestedLostStarts)
        assertEquals(listOf(0), requestedFoundStarts)
        assertFalse(viewModel.state.value.hasLoadMoreError)
    }

    @Test
    fun publishSubmitCallsRepositoryWithNormalizedFormValuesAndImages() = runTest {
        val repository: LostFoundRepository = mock()
        val defaultOptions = ProfileFormSupport.defaultOptions.lostFoundItemTypeOptions()
        whenever(repository.currentItemTypeOptions()).thenReturn(defaultOptions)
        whenever(repository.getItemTypeOptions(false)).thenReturn(Result.success(defaultOptions))
        whenever(repository.publish(any(), any())).thenReturn(Result.success(Unit))

        val imageA: Uri = mock()
        val imageB: Uri = mock()
        val viewModel = viewModels.track(LostFoundPublishViewModel(
            context = context,
            lostFoundRepository = repository
        ))
        val events = java.util.Collections.synchronizedList(mutableListOf<LostFoundPublishEvent>())
        val collectJob = launch(UnconfinedTestDispatcher(testScheduler)) {
            viewModel.events.collect { events.add(it) }
        }

        viewModel.submit(
            title = " 白色蓝牙耳机 ",
            type = LostFoundType.FOUND,
            itemTypeId = 10,
            description = " 在一饭堂二楼拾获 ",
            location = " 第一饭堂 ",
            qq = " 123456 ",
            wechat = " wx_student ",
            phone = " 13800138000 ",
            images = listOf(imageA, imageB)
        )

        verify(repository).publish(
            draft = LostFoundDraft(
                title = "白色蓝牙耳机",
                type = LostFoundType.FOUND,
                itemTypeId = 10,
                description = "在一饭堂二楼拾获",
                location = "第一饭堂",
                qq = "123456",
                wechat = "wx_student",
                phone = "13800138000"
            ),
            images = listOf(imageA, imageB)
        )
        assertTrue(events.contains(LostFoundPublishEvent.Submitted))
        assertFalse(viewModel.state.value.isSubmitting)
        collectJob.cancel()
    }

    @Test
    fun editSubmitCallsRepositoryWithFormValuesAndPreservesInlineErrorWithRetry() = runTest {
        val updateCalls = AtomicInteger(0)
        val recordedCalls = java.util.Collections.synchronizedList(mutableListOf<List<Any?>>())
        val api = fakeApi(
            onGetItemDetail = {
                DataJsonResult(
                    success = true,
                    code = 200,
                    data = LostFoundDetailDto(
                        item = activeItem(77, "黑色雨伞", LostFoundType.LOST, itemType = 7).copy(
                            qq = "20002",
                            wechat = "old_wx",
                            phone = "13900000001"
                        )
                    )
                )
            },
            onUpdateItem = { id, name, description, location, itemType, lostType, qq, wechat, phone ->
                recordedCalls.add(listOf(id, name, description, location, itemType, lostType, qq, wechat, phone))
                if (updateCalls.incrementAndGet() == 1) {
                    JsonResult(success = false, code = 500, message = "保存服务异常")
                } else {
                    JsonResult(success = true, code = 200)
                }
            }
        )
        val viewModel = viewModels.track(LostFoundEditViewModel(
            savedStateHandle = SavedStateHandle(mapOf(Routes.LOST_FOUND_EDIT_ITEM_ID to "77")),
            context = context,
            lostFoundRepository = createRepository(api)
        ))
        withContext(Dispatchers.Default) {
            withTimeout(5_000) { viewModel.state.first { !it.isLoading && it.item != null } }
        }

        val failedToast = CompletableDeferred<String>()
        val submitted = CompletableDeferred<Unit>()
        val collectJob = launch(UnconfinedTestDispatcher(testScheduler)) {
            viewModel.events.collect { event ->
                when (event) {
                    is LostFoundEditEvent.ShowMessage -> {
                        if (!failedToast.isCompleted && event.message == "保存服务异常") {
                            failedToast.complete(event.message)
                        }
                    }
                    LostFoundEditEvent.Submitted -> submitted.complete(Unit)
                }
            }
        }

        // First save fails: form stays loaded, inline submitError is set, toast is emitted.
        viewModel.submit(
            title = " 蓝色折叠伞 ",
            type = LostFoundType.FOUND,
            itemTypeId = 3,
            description = " 伞柄有挂绳 ",
            location = " 图书馆门口 ",
            qq = " 66668888 ",
            wechat = " new_wx ",
            phone = " 13700137001 "
        )
        withContext(Dispatchers.Default) {
            withTimeout(5_000) {
                viewModel.state.first { !it.isSubmitting && it.submitError != null }
                failedToast.await()
            }
        }
        val failedState = viewModel.state.value
        assertNotNull(failedState.item)
        assertFalse(failedState.isErrorState)
        assertEquals("保存服务异常", failedState.submitError)

        // A validation failure replaces the stale server error with the validation message inline and never calls the API.
        viewModel.submit(
            title = "   ",
            type = LostFoundType.FOUND,
            itemTypeId = 3,
            description = " 伞柄有挂绳 ",
            location = " 图书馆门口 ",
            qq = " 66668888 ",
            wechat = " new_wx ",
            phone = " 13700137001 "
        )
        assertEquals("default", viewModel.state.value.submitError)
        assertEquals(1, recordedCalls.size)

        // Pressing save again retries with the same form values and succeeds.
        viewModel.submit(
            title = " 蓝色折叠伞 ",
            type = LostFoundType.FOUND,
            itemTypeId = 3,
            description = " 伞柄有挂绳 ",
            location = " 图书馆门口 ",
            qq = " 66668888 ",
            wechat = " new_wx ",
            phone = " 13700137001 "
        )
        withContext(Dispatchers.Default) {
            withTimeout(5_000) { submitted.await() }
        }

        assertNull(viewModel.state.value.submitError)
        assertEquals(2, recordedCalls.size)
        assertEquals(
            listOf("77", "蓝色折叠伞", "伞柄有挂绳", "图书馆门口", 3, LostFoundType.FOUND.remoteValue, "66668888", "new_wx", "13700137001"),
            recordedCalls.last()
        )
        collectJob.cancel()
    }
}
