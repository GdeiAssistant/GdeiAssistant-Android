package cn.gdeiassistant.ui.components

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ShowEmptyStateTest {
    @Test
    fun emptyWithNothingMoreToLoadShowsEmptyState() {
        assertTrue(showEmptyState(emptyList<String>(), hasMore = false, isLoading = false, hasError = false))
    }

    @Test
    fun emptyButMorePagesExistOffersLoadMoreInstead() {
        assertFalse(showEmptyState(emptyList<String>(), hasMore = true, isLoading = false, hasError = false))
    }

    @Test
    fun loadingOrErrorOrNonEmptyNeverShowsEmptyState() {
        assertFalse(showEmptyState(emptyList<String>(), hasMore = false, isLoading = true, hasError = false))
        assertFalse(showEmptyState(emptyList<String>(), hasMore = false, isLoading = false, hasError = true))
        assertFalse(showEmptyState(listOf("a"), hasMore = false, isLoading = false, hasError = false))
    }
}
