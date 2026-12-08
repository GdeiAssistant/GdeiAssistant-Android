package cn.gdeiassistant.ui.marketplace

import cn.gdeiassistant.ui.TrackedViewModels
import android.content.Context
import android.net.Uri
import androidx.lifecycle.SavedStateHandle
import cn.gdeiassistant.data.MarketplaceRepository
import cn.gdeiassistant.data.ProfileOptionsRepository
import cn.gdeiassistant.data.ProfileRepository
import cn.gdeiassistant.data.mapper.MarketplaceDisplayMapper
import cn.gdeiassistant.data.text.DisplayTextResolver
import cn.gdeiassistant.model.DataJsonResult
import cn.gdeiassistant.model.JsonResult
import cn.gdeiassistant.model.MarketplaceDraft
import cn.gdeiassistant.model.MarketplaceItemState
import cn.gdeiassistant.model.ProfileFormSupport
import cn.gdeiassistant.model.UserProfileSummary
import cn.gdeiassistant.network.api.MarketplaceApi
import cn.gdeiassistant.network.api.MarketplaceDetailDto
import cn.gdeiassistant.network.api.MarketplaceItemDto
import cn.gdeiassistant.network.api.MarketplacePersonalSummaryDto
import cn.gdeiassistant.network.api.ProfileApi
import cn.gdeiassistant.ui.components.mergeSelectedPhotos
import cn.gdeiassistant.ui.navigation.Routes
import cn.gdeiassistant.ui.awaitViewModelIdle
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
class MarketplaceViewModelTest {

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

    private fun sellingItem(id: Int, name: String, type: Int = 0) = MarketplaceItemDto(
        id = id,
        displayName = "seller$id",
        name = name,
        description = "desc $id",
        price = "35.00",
        location = "North Campus",
        type = type,
        state = MarketplaceItemState.SELLING.remoteValue,
        publishTime = "2026-12-07 10:0$id"
    )

    private fun fakeApi(
        onGetItems: suspend (start: Int) -> DataJsonResult<List<MarketplaceItemDto>> = {
            DataJsonResult(success = true, code = 200, data = emptyList())
        },
        onGetItemsByType: suspend (type: Int, start: Int) -> DataJsonResult<List<MarketplaceItemDto>> = { _, _ ->
            DataJsonResult(success = true, code = 200, data = emptyList())
        },
        onSearchItems: suspend (keyword: String, start: Int) -> DataJsonResult<List<MarketplaceItemDto>> = { _, _ ->
            DataJsonResult(success = true, code = 200, data = emptyList())
        },
        onGetProfileSummary: suspend (start: Int) -> DataJsonResult<MarketplacePersonalSummaryDto> = {
            DataJsonResult(
                success = true,
                code = 200,
                data = MarketplacePersonalSummaryDto(emptyList(), emptyList(), emptyList())
            )
        },
        onGetItemDetail: suspend (id: String) -> DataJsonResult<MarketplaceDetailDto> = {
            DataJsonResult(success = false, code = 404, message = "unused")
        },
        onUpdateItem: suspend (
            id: String,
            name: String,
            description: String,
            price: Double,
            location: String,
            type: Int,
            qq: String,
            phone: String?
        ) -> JsonResult = { _, _, _, _, _, _, _, _ ->
            JsonResult(success = true, code = 200)
        },
        onUpdateItemState: suspend (id: String, state: Int) -> JsonResult = { _, _ ->
            JsonResult(success = true, code = 200)
        }
    ): MarketplaceApi = object : MarketplaceApi {
        override suspend fun getItems(start: Int): DataJsonResult<List<MarketplaceItemDto>> =
            onGetItems(start)

        override suspend fun getItemsByType(type: Int, start: Int): DataJsonResult<List<MarketplaceItemDto>> =
            onGetItemsByType(type, start)

        override suspend fun searchItems(keyword: String, start: Int): DataJsonResult<List<MarketplaceItemDto>> =
            onSearchItems(keyword, start)

        override suspend fun getItemDetail(id: String): DataJsonResult<MarketplaceDetailDto> =
            onGetItemDetail(id)

        override suspend fun getItemPreview(id: String): DataJsonResult<String> =
            DataJsonResult(success = false, code = 404, message = "unused")

        override suspend fun getProfileSummary(start: Int): DataJsonResult<MarketplacePersonalSummaryDto> =
            onGetProfileSummary(start)

        override suspend fun publish(
            name: RequestBody,
            description: RequestBody,
            price: RequestBody,
            location: RequestBody,
            type: RequestBody,
            qq: RequestBody,
            phone: RequestBody?,
            images: List<MultipartBody.Part>
        ): JsonResult = JsonResult(success = true, code = 200)

        override suspend fun updateItem(
            id: String,
            name: String,
            description: String,
            price: Double,
            location: String,
            type: Int,
            qq: String,
            phone: String?
        ): JsonResult = onUpdateItem(id, name, description, price, location, type, qq, phone)

        override suspend fun updateItemState(id: String, state: Int): JsonResult =
            onUpdateItemState(id, state)
    }

    private fun createRepository(api: MarketplaceApi): MarketplaceRepository = MarketplaceRepository(
        context = context,
        marketplaceApi = api,
        profileRepository = profileRepository,
        profileOptionsRepository = ProfileOptionsRepository(context = context, profileApi = profileApi)
    )

    @Test
    fun typeOptionsMatchBackendTwelveCategoriesInExactOrder() = runTest {
        val viewModel = viewModels.track(MarketplaceViewModel(
            marketplaceRepository = createRepository(fakeApi()),
            displayMapper = MarketplaceDisplayMapper(DisplayTextResolver(context))
        ))
        withContext(Dispatchers.Default) {
            withTimeout(5_000) { viewModel.state.first { !it.isLoading } }
        }

        val options = viewModel.state.value.typeOptions
        val expected = ProfileFormSupport.defaultOptions.marketplaceItemTypes
        assertEquals(12, options.size)
        assertEquals((0..11).toList(), options.map { it.id })
        assertEquals(expected.map { it.code }, options.map { it.id })
        assertEquals(expected.map { it.label }, options.map { it.title })
        assertTrue(options.all { it.displayTitle().isNotBlank() })
    }

    @Test
    fun failedRequestShowsErrorStateAndNeverNoResults() = runTest {
        val api = fakeApi(
            onGetItems = { DataJsonResult(success = false, code = 500, message = "服务暂时不可用") },
            onSearchItems = { _, _ -> throw IllegalStateException() }
        )
        val viewModel = viewModels.track(MarketplaceViewModel(
            marketplaceRepository = createRepository(api),
            displayMapper = MarketplaceDisplayMapper(DisplayTextResolver(context))
        ))
        withContext(Dispatchers.Default) {
            withTimeout(5_000) { viewModel.state.first { !it.isLoading } }
        }

        val initialFailure = viewModel.state.value
        assertTrue(initialFailure.isErrorState)
        assertFalse(initialFailure.isNoResultsState)
        assertFalse(initialFailure.isEmptyState)

        // Through the real safeApiCall path, an exception with a null message produces error == null;
        // hasError must still keep the UI in error state rather than "no results".
        viewModel.updateQuery("台灯")
        viewModel.submitSearch()
        withContext(Dispatchers.Default) {
            withTimeout(5_000) { viewModel.state.first { !it.isLoading && it.query == "台灯" } }
        }

        val searchFailure = viewModel.state.value
        assertNull(searchFailure.error)
        assertTrue(searchFailure.hasError)
        assertTrue(searchFailure.isErrorState)
        assertFalse(searchFailure.isNoResultsState)
        assertFalse(searchFailure.isEmptyState)
    }

    @Test
    fun emptySearchResultShowsNoResultsStateAndClearFiltersResets() = runTest {
        val api = fakeApi(
            onGetItems = { DataJsonResult(success = true, code = 200, data = listOf(sellingItem(1, "九成新台灯"))) },
            onSearchItems = { _, _ -> DataJsonResult(success = true, code = 200, data = emptyList()) }
        )
        val viewModel = viewModels.track(MarketplaceViewModel(
            marketplaceRepository = createRepository(api),
            displayMapper = MarketplaceDisplayMapper(DisplayTextResolver(context))
        ))
        withContext(Dispatchers.Default) {
            withTimeout(5_000) { viewModel.state.first { !it.isLoading && it.items.size == 1 } }
        }

        viewModel.updateQuery("不存在的商品")
        viewModel.refresh()
        withContext(Dispatchers.Default) {
            withTimeout(5_000) { viewModel.state.first { !it.isLoading && it.items.isEmpty() } }
        }

        val noResults = viewModel.state.value
        assertFalse(noResults.isErrorState)
        assertTrue(noResults.isNoResultsState)
        assertFalse(noResults.isEmptyState)

        viewModel.clearFilters()
        withContext(Dispatchers.Default) {
            withTimeout(5_000) { viewModel.state.first { !it.isLoading && it.items.size == 1 } }
        }

        val restored = viewModel.state.value
        assertEquals("", restored.query)
        assertNull(restored.selectedTypeId)
        assertEquals(listOf("1"), restored.items.map { it.id })
    }

    @Test
    fun fastCategorySwitchLatestResponseWinsOverStaleCategory() = runTest {
        val cat1Started = CompletableDeferred<Unit>()
        val cat1Gate = CompletableDeferred<DataJsonResult<List<MarketplaceItemDto>>>()
        val api = fakeApi(
            onGetItemsByType = { type, _ ->
                if (type == 1) {
                    cat1Started.complete(Unit)
                    withContext(NonCancellable) { cat1Gate.await() }
                } else {
                    DataJsonResult(success = true, code = 200, data = listOf(sellingItem(22, "高数教材", type = type)))
                }
            }
        )
        val viewModel = viewModels.track(MarketplaceViewModel(
            marketplaceRepository = createRepository(api),
            displayMapper = MarketplaceDisplayMapper(DisplayTextResolver(context))
        ))
        withContext(Dispatchers.Default) {
            withTimeout(5_000) { viewModel.state.first { !it.isLoading } }
        }

        viewModel.selectType(1)
        withContext(Dispatchers.Default) {
            withTimeout(5_000) { cat1Started.await() }
        }

        // User switches quickly to category 8 before category 1 returns.
        viewModel.selectType(8)
        withContext(Dispatchers.Default) {
            withTimeout(5_000) { viewModel.state.first { !it.isLoading && it.items.map { item -> item.id } == listOf("22") } }
        }

        // Stale category 1 response arrives late and must not overwrite category 8.
        cat1Gate.complete(
            DataJsonResult(success = true, code = 200, data = listOf(sellingItem(11, "旧手机", type = 1)))
        )
        viewModel.awaitViewModelIdle()

        val state = viewModel.state.value
        assertEquals(8, state.selectedTypeId)
        assertEquals(listOf("22"), state.items.map { it.id })
        assertFalse(state.isLoading)
    }

    @Test
    fun staleSearchResponseDoesNotOverwriteNewerSearch() = runTest {
        val searchAStarted = CompletableDeferred<Unit>()
        val searchAGate = CompletableDeferred<DataJsonResult<List<MarketplaceItemDto>>>()
        val api = fakeApi(
            onSearchItems = { keyword, _ ->
                if (keyword == "台灯") {
                    searchAStarted.complete(Unit)
                    withContext(NonCancellable) { searchAGate.await() }
                } else {
                    DataJsonResult(success = true, code = 200, data = listOf(sellingItem(9, "羽毛球拍")))
                }
            }
        )
        val viewModel = viewModels.track(MarketplaceViewModel(
            marketplaceRepository = createRepository(api),
            displayMapper = MarketplaceDisplayMapper(DisplayTextResolver(context))
        ))
        withContext(Dispatchers.Default) {
            withTimeout(5_000) { viewModel.state.first { !it.isLoading } }
        }

        viewModel.updateQuery("台灯")
        viewModel.submitSearch()
        withContext(Dispatchers.Default) {
            withTimeout(5_000) { searchAStarted.await() }
        }
        assertTrue(viewModel.state.value.isLoading)

        viewModel.updateQuery("球拍")
        viewModel.submitSearch()
        withContext(Dispatchers.Default) {
            withTimeout(5_000) { viewModel.state.first { !it.isLoading && it.items.map { item -> item.id } == listOf("9") } }
        }

        searchAGate.complete(
            DataJsonResult(success = true, code = 200, data = listOf(sellingItem(3, "旧台灯")))
        )
        // Wait for the stale search to finish instead of a fixed delay, so nothing runs after resetMain().
        viewModel.awaitViewModelIdle()

        val state = viewModel.state.value
        assertEquals("球拍", state.query)
        assertEquals(listOf("9"), state.items.map { it.id })
    }

    @Test
    fun profileRefreshFailureKeepsLoadedItemsAndReportsTheError() = runTest {
        whenever(profileRepository.getProfile()).thenReturn(
            Result.success(UserProfileSummary(username = "alice", nickname = "陈同学"))
        )
        val calls = java.util.concurrent.atomic.AtomicInteger(0)
        val api = fakeApi(
            onGetProfileSummary = {
                if (calls.incrementAndGet() == 1) {
                    DataJsonResult(
                        success = true,
                        code = 200,
                        data = MarketplacePersonalSummaryDto(
                            doing = listOf(sellingItem(10, "在售台灯")),
                            sold = emptyList(),
                            off = emptyList()
                        )
                    )
                } else {
                    DataJsonResult(success = false, code = 500, message = "服务暂时不可用")
                }
            }
        )
        val viewModel = viewModels.track(MarketplaceProfileViewModel(
            context = context,
            marketplaceRepository = createRepository(api),
            displayMapper = MarketplaceDisplayMapper(DisplayTextResolver(context))
        ))
        withContext(Dispatchers.Default) {
            withTimeout(5_000) { viewModel.state.first { !it.isLoading && it.summary != null } }
        }

        viewModel.refresh()
        val state = withContext(Dispatchers.Default) {
            withTimeout(5_000) { viewModel.state.first { !it.isLoading && it.isErrorState } }
        }
        // The screen shows these items with a retry banner instead of dropping them.
        assertEquals(listOf("10"), state.visibleItems.map { it.id })
    }

    @Test
    fun profileViewModelPreservesAllTabsAndItemStateActions() = runTest {
        whenever(profileRepository.getProfile()).thenReturn(
            Result.success(UserProfileSummary(username = "alice", nickname = "陈同学"))
        )
        val stateTransitions = java.util.Collections.synchronizedList(mutableListOf<Pair<String, Int>>())
        val allTransitionsRecorded = CompletableDeferred<Unit>()
        val api = fakeApi(
            onGetProfileSummary = {
                DataJsonResult(
                    success = true,
                    code = 200,
                    data = MarketplacePersonalSummaryDto(
                        doing = listOf(sellingItem(10, "在售台灯")),
                        sold = listOf(sellingItem(11, "已售教材").copy(state = MarketplaceItemState.SOLD.remoteValue)),
                        off = listOf(sellingItem(12, "下架收纳架").copy(state = MarketplaceItemState.OFF_SHELF.remoteValue))
                    )
                )
            },
            onUpdateItemState = { id, state ->
                stateTransitions.add(id to state)
                if (stateTransitions.size == 3) {
                    allTransitionsRecorded.complete(Unit)
                }
                JsonResult(success = true, code = 200)
            }
        )
        val viewModel = viewModels.track(MarketplaceProfileViewModel(
            context = context,
            marketplaceRepository = createRepository(api),
            displayMapper = MarketplaceDisplayMapper(DisplayTextResolver(context))
        ))
        withContext(Dispatchers.Default) {
            withTimeout(5_000) { viewModel.state.first { !it.isLoading && it.summary != null } }
        }

        assertEquals(listOf("10"), viewModel.state.value.visibleItems.map { it.id })
        viewModel.selectTab(MarketplaceProfileTab.SOLD)
        assertEquals(listOf("11"), viewModel.state.value.visibleItems.map { it.id })
        viewModel.selectTab(MarketplaceProfileTab.OFF)
        assertEquals(listOf("12"), viewModel.state.value.visibleItems.map { it.id })

        viewModel.updateItemState("10", MarketplaceItemState.SOLD)
        viewModel.updateItemState("10", MarketplaceItemState.OFF_SHELF)
        viewModel.updateItemState("12", MarketplaceItemState.SELLING)
        withContext(Dispatchers.Default) {
            withTimeout(5_000) { allTransitionsRecorded.await() }
        }

        assertEquals(
            setOf(
                "10" to MarketplaceItemState.SOLD.remoteValue,
                "10" to MarketplaceItemState.OFF_SHELF.remoteValue,
                "12" to MarketplaceItemState.SELLING.remoteValue
            ),
            stateTransitions.toSet()
        )
    }

    @Test
    fun publishSubmitCallsRepositoryWithNormalizedFormValuesAndImages() = runTest {
        val repository: MarketplaceRepository = mock()
        val defaultOptions = ProfileFormSupport.defaultOptions.marketplaceTypeOptions()
        whenever(repository.currentTypeOptions()).thenReturn(defaultOptions)
        whenever(repository.getTypeOptions(false)).thenReturn(Result.success(defaultOptions))
        whenever(repository.publish(any(), any())).thenReturn(Result.success(Unit))

        val imageA: Uri = mock()
        val imageB: Uri = mock()
        val viewModel = viewModels.track(MarketplacePublishViewModel(
            context = context,
            marketplaceRepository = repository
        ))
        val events = java.util.Collections.synchronizedList(mutableListOf<MarketplacePublishEvent>())
        val collectJob = launch(UnconfinedTestDispatcher(testScheduler)) {
            viewModel.events.collect { events.add(it) }
        }

        viewModel.submit(
            title = " 高数下册教材 ",
            priceText = " 25.50 ",
            description = " 几乎全新，无笔记 ",
            location = " 海珠校区 ",
            typeId = 8,
            qq = " 12345678 ",
            phone = " 13800138000 ",
            images = listOf(imageA, imageB)
        )

        verify(repository).publish(
            draft = MarketplaceDraft(
                title = "高数下册教材",
                price = 25.5,
                description = "几乎全新，无笔记",
                location = "海珠校区",
                typeId = 8,
                qq = "12345678",
                phone = "13800138000"
            ),
            images = listOf(imageA, imageB)
        )
        assertTrue(events.contains(MarketplacePublishEvent.Submitted))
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
                    data = MarketplaceDetailDto(
                        item = sellingItem(42, "旧台灯", type = 2).copy(
                            qq = "10001",
                            phone = "13900000000"
                        )
                    )
                )
            },
            onUpdateItem = { id, name, description, price, location, type, qq, phone ->
                recordedCalls.add(listOf(id, name, description, price, location, type, qq, phone))
                if (updateCalls.incrementAndGet() == 1) {
                    JsonResult(success = false, code = 500, message = "服务器暂时不可用")
                } else {
                    JsonResult(success = true, code = 200)
                }
            }
        )
        val viewModel = viewModels.track(MarketplaceEditViewModel(
            savedStateHandle = SavedStateHandle(mapOf(Routes.MARKETPLACE_EDIT_ITEM_ID to "42")),
            context = context,
            marketplaceRepository = createRepository(api)
        ))
        withContext(Dispatchers.Default) {
            withTimeout(5_000) { viewModel.state.first { !it.isLoading && it.item != null } }
        }

        val failedToast = CompletableDeferred<String>()
        val submitted = CompletableDeferred<Unit>()
        val collectJob = launch(UnconfinedTestDispatcher(testScheduler)) {
            viewModel.events.collect { event ->
                when (event) {
                    is MarketplaceEditEvent.ShowMessage -> {
                        if (!failedToast.isCompleted && event.message == "服务器暂时不可用") {
                            failedToast.complete(event.message)
                        }
                    }
                    MarketplaceEditEvent.Submitted -> submitted.complete(Unit)
                }
            }
        }

        // First save fails: form item stays loaded, inline submitError is populated, toast is emitted.
        viewModel.submit(
            title = " 护眼台灯 ",
            priceText = " 68.50 ",
            description = " 带充电线 ",
            location = " 花都校区 ",
            typeId = 3,
            qq = " 88886666 ",
            phone = " 13700137000 "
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
        assertEquals("服务器暂时不可用", failedState.submitError)

        // A validation failure replaces the stale server error with the validation message inline and never calls the API.
        viewModel.submit(
            title = "   ",
            priceText = " 68.50 ",
            description = " 带充电线 ",
            location = " 花都校区 ",
            typeId = 3,
            qq = " 88886666 ",
            phone = " 13700137000 "
        )
        assertEquals("default", viewModel.state.value.submitError)
        assertEquals(1, recordedCalls.size)

        // Pressing save again retries with the same entered form values and succeeds.
        viewModel.submit(
            title = " 护眼台灯 ",
            priceText = " 68.50 ",
            description = " 带充电线 ",
            location = " 花都校区 ",
            typeId = 3,
            qq = " 88886666 ",
            phone = " 13700137000 "
        )
        withContext(Dispatchers.Default) {
            withTimeout(5_000) { submitted.await() }
        }

        assertNull(viewModel.state.value.submitError)
        assertEquals(2, recordedCalls.size)
        assertEquals(
            listOf("42", "护眼台灯", "带充电线", 68.5, "花都校区", 3, "88886666", "13700137000"),
            recordedCalls.last()
        )
        collectJob.cancel()
    }

    @Test
    fun mergeSelectedPhotosAppendsWithoutClearingAndRespectsMaxCount() {
        val a: Uri = mock()
        val b: Uri = mock()
        val c: Uri = mock()
        val d: Uri = mock()
        val e: Uri = mock()

        val first = mergeSelectedPhotos(existing = emptyList(), added = listOf(a), maxCount = 4)
        assertEquals(listOf(a), first)

        val appended = mergeSelectedPhotos(existing = first, added = listOf(b, a, c), maxCount = 4)
        assertEquals(listOf(a, b, c), appended)

        val capped = mergeSelectedPhotos(existing = appended, added = listOf(d, e), maxCount = 4)
        assertEquals(listOf(a, b, c, d), capped)

        val afterRemove = capped - b
        val refilled = mergeSelectedPhotos(existing = afterRemove, added = listOf(e), maxCount = 4)
        assertEquals(listOf(a, c, d, e), refilled)
    }
}
