package cn.gdeiassistant.ui.library

import cn.gdeiassistant.ui.TrackedViewModels
import android.content.Context
import cn.gdeiassistant.R
import cn.gdeiassistant.data.LibraryRepository
import cn.gdeiassistant.model.DataJsonResult
import cn.gdeiassistant.model.JsonResult
import cn.gdeiassistant.network.api.CollectionBorrowDto
import cn.gdeiassistant.network.api.CollectionDetailDto
import cn.gdeiassistant.network.api.CollectionItemDto
import cn.gdeiassistant.network.api.CollectionSearchResponseDto
import cn.gdeiassistant.network.api.LibraryApi
import cn.gdeiassistant.network.api.LibraryRenewDto
import cn.gdeiassistant.network.api.PasswordDto
import kotlinx.coroutines.CancellationException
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
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.mockito.kotlin.mock
import org.mockito.kotlin.whenever

@OptIn(ExperimentalCoroutinesApi::class)
class LibraryViewModelTest {

    private val viewModels = TrackedViewModels()

    private lateinit var context: Context

    @Before
    fun setUp() {
        Dispatchers.setMain(UnconfinedTestDispatcher())
        context = mock()
        whenever(context.getString(R.string.library_collection_default_title)).thenReturn("默认书名")
        whenever(context.getString(R.string.library_collection_default_author)).thenReturn("佚名")
        whenever(context.getString(R.string.library_collection_default_publisher)).thenReturn("未知出版社")
    }

    @After
    fun tearDown() {
        viewModels.cancelAll()
        Dispatchers.resetMain()
    }

    private fun fakeLibraryApi(
        onSearch: suspend (keyword: String, page: Int) -> DataJsonResult<CollectionSearchResponseDto>
    ): LibraryApi = object : LibraryApi {
        override suspend fun searchCollections(
            keyword: String,
            page: Int
        ): DataJsonResult<CollectionSearchResponseDto> = onSearch(keyword, page)

        override suspend fun getCollectionDetail(detailUrl: String): DataJsonResult<CollectionDetailDto> =
            DataJsonResult(success = false, code = 404, message = "unused")

        override suspend fun getBorrowedBooks(body: PasswordDto): DataJsonResult<List<CollectionBorrowDto>> =
            DataJsonResult(success = true, code = 200, data = emptyList())

        override suspend fun renew(body: LibraryRenewDto): JsonResult =
            JsonResult(success = true, code = 200)
    }

    @Test
    fun staleSearchResponseDoesNotOverwriteNewerSearchResults() = runTest {
        val searchAStarted = CompletableDeferred<Unit>()
        val searchAGate = CompletableDeferred<DataJsonResult<CollectionSearchResponseDto>>()
        val searchACancelled = CompletableDeferred<Unit>()
        val searchBStarted = CompletableDeferred<Unit>()
        val searchBGate = CompletableDeferred<DataJsonResult<CollectionSearchResponseDto>>()

        val repository = LibraryRepository(
            context = context,
            libraryApi = fakeLibraryApi { keyword, _ ->
                if (keyword == "A") {
                    searchAStarted.complete(Unit)
                    try {
                        searchAGate.await()
                    } catch (cancelled: CancellationException) {
                        searchACancelled.complete(Unit)
                        throw cancelled
                    }
                } else {
                    searchBStarted.complete(Unit)
                    searchBGate.await()
                }
            }
        )
        val viewModel = viewModels.track(LibraryViewModel(repository, context))

        viewModel.updateSearchKeyword("A")
        viewModel.search()
        withContext(Dispatchers.Default) {
            withTimeout(5_000) { searchAStarted.await() }
        }

        // User edits keyword to "B" and submits before "A" completes.
        viewModel.updateSearchKeyword("B")
        viewModel.search()
        withContext(Dispatchers.Default) {
            withTimeout(5_000) {
                searchACancelled.await()
                searchBStarted.await()
            }
        }

        searchBGate.complete(
            DataJsonResult(
                success = true,
                code = 200,
                data = CollectionSearchResponseDto(
                    sumPage = 2,
                    collectionList = listOf(
                        CollectionItemDto(
                            bookname = "Book B",
                            author = "Author B",
                            publishingHouse = "Press B",
                            detailURL = "https://lib.example.edu/b"
                        )
                    )
                )
            )
        )
        withContext(Dispatchers.Default) {
            withTimeout(5_000) {
                viewModel.state.first { !it.isSearching && it.searchResults.isNotEmpty() }
            }
        }

        // Complete the stale "A" gate afterward; its result must never overwrite "B".
        searchAGate.complete(
            DataJsonResult(
                success = true,
                code = 200,
                data = CollectionSearchResponseDto(
                    sumPage = 5,
                    collectionList = listOf(
                        CollectionItemDto(
                            bookname = "Book A",
                            author = "Author A",
                            publishingHouse = "Press A",
                            detailURL = "https://lib.example.edu/a"
                        )
                    )
                )
            )
        )

        val state = viewModel.state.value
        assertFalse(state.isSearching)
        assertEquals("B", state.searchKeyword)
        assertEquals(listOf("Book B"), state.searchResults.map { it.title })
        assertEquals(2, state.totalPages)
    }

    @Test
    fun clearSearchCancelsInFlightSearchAndIgnoresLateResponse() = runTest {
        val searchStarted = CompletableDeferred<Unit>()
        val searchGate = CompletableDeferred<DataJsonResult<CollectionSearchResponseDto>>()
        val searchCancelled = CompletableDeferred<Unit>()

        val repository = LibraryRepository(
            context = context,
            libraryApi = fakeLibraryApi { _, _ ->
                searchStarted.complete(Unit)
                try {
                    searchGate.await()
                } catch (cancelled: CancellationException) {
                    searchCancelled.complete(Unit)
                    throw cancelled
                }
            }
        )
        val viewModel = viewModels.track(LibraryViewModel(repository, context))

        viewModel.updateSearchKeyword("A")
        viewModel.search()
        withContext(Dispatchers.Default) {
            withTimeout(5_000) { searchStarted.await() }
        }

        viewModel.clearSearch()
        withContext(Dispatchers.Default) {
            withTimeout(5_000) { searchCancelled.await() }
        }
        searchGate.complete(
            DataJsonResult(
                success = true,
                code = 200,
                data = CollectionSearchResponseDto(
                    sumPage = 1,
                    collectionList = listOf(
                        CollectionItemDto(
                            bookname = "Book A",
                            author = "Author A",
                            publishingHouse = "Press A",
                            detailURL = "https://lib.example.edu/a"
                        )
                    )
                )
            )
        )

        val state = viewModel.state.value
        assertFalse(state.isSearching)
        assertEquals("", state.searchKeyword)
        assertEquals(emptyList<String>(), state.searchResults.map { it.title })
        assertEquals(0, state.totalPages)
    }

    @Test
    fun refreshWithEmptyKeywordClearsPreviousSearchError() = runTest {
        val repository = LibraryRepository(
            context = context,
            libraryApi = fakeLibraryApi { _, _ ->
                DataJsonResult(success = false, code = 500, message = "加载失败")
            }
        )
        val viewModel = viewModels.track(LibraryViewModel(repository, context))

        viewModel.updateSearchKeyword("A")
        viewModel.search()
        withContext(Dispatchers.Default) {
            withTimeout(5_000) { viewModel.state.first { it.searchError != null && !it.isSearching } }
        }

        viewModel.updateSearchKeyword("")
        viewModel.refresh()
        val state = withContext(Dispatchers.Default) {
            withTimeout(5_000) { viewModel.state.first { !it.isRefreshing && it.searchError == null } }
        }
        assertEquals(null, state.searchError)
    }

    private fun searchResponse(title: String, sumPage: Int) = DataJsonResult(
        success = true,
        code = 200,
        data = CollectionSearchResponseDto(
            sumPage = sumPage,
            collectionList = listOf(
                CollectionItemDto(
                    bookname = title,
                    author = "Author",
                    publishingHouse = "Press",
                    detailURL = "https://lib.example.edu/item"
                )
            )
        )
    )

    @Test
    fun lateRefreshResponseDoesNotOverwriteNewerSearch() = runTest {
        val refreshAStarted = CompletableDeferred<Unit>()
        val refreshAGate = CompletableDeferred<DataJsonResult<CollectionSearchResponseDto>>()
        val repository = LibraryRepository(
            context = context,
            libraryApi = fakeLibraryApi { keyword, _ ->
                if (keyword == "A") {
                    refreshAStarted.complete(Unit)
                    // The refresh request is not cancelled by a later search, so its
                    // response really arrives after the newer one.
                    refreshAGate.await()
                } else {
                    searchResponse("Book B", sumPage = 2)
                }
            }
        )
        val viewModel = viewModels.track(LibraryViewModel(repository, context))

        viewModel.updateSearchKeyword("A")
        viewModel.refresh()
        withContext(Dispatchers.Default) {
            withTimeout(5_000) { refreshAStarted.await() }
        }

        viewModel.updateSearchKeyword("B")
        viewModel.search()
        withContext(Dispatchers.Default) {
            withTimeout(5_000) { viewModel.state.first { !it.isSearching && it.searchResults.isNotEmpty() } }
        }

        // The refresh for "A" must still be waiting, so its response really arrives late.
        assertTrue(viewModel.state.value.isRefreshing)
        refreshAGate.complete(searchResponse("Book A", sumPage = 5))
        val state = withContext(Dispatchers.Default) {
            withTimeout(5_000) { viewModel.state.first { !it.isRefreshing } }
        }
        assertFalse(state.isSearching)
        assertEquals(listOf("Book B"), state.searchResults.map { it.title })
        assertEquals(2, state.totalPages)
    }
}
