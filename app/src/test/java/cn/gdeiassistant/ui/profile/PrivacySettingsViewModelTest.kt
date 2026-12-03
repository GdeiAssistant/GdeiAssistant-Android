package cn.gdeiassistant.ui.profile

import cn.gdeiassistant.data.ProfileRepository
import cn.gdeiassistant.model.PrivacySettings
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.mockito.kotlin.any
import org.mockito.kotlin.mock
import org.mockito.kotlin.never
import org.mockito.kotlin.verify
import org.mockito.kotlin.whenever

@OptIn(ExperimentalCoroutinesApi::class)
class PrivacySettingsViewModelTest {

    private val testDispatcher = StandardTestDispatcher()
    private lateinit var repository: ProfileRepository

    @Before
    fun setUp() {
        Dispatchers.setMain(testDispatcher)
        repository = mock()
    }

    @After
    fun tearDown() {
        Dispatchers.resetMain()
    }

    @Test
    fun defaultsAreNeverSavedAfterAFailedLoad() = runTest(testDispatcher) {
        whenever(repository.getPrivacySettings()).thenReturn(Result.failure(IllegalStateException("synthetic outage")))
        val viewModel = PrivacySettingsViewModel(mock(), repository)
        advanceUntilIdle()
        assertFalse(viewModel.state.value.isLoaded)

        viewModel.updateSettings { it.copy(facultyOpen = true) }
        viewModel.save()
        advanceUntilIdle()
        assertEquals(PrivacySettings(), viewModel.state.value.settings)
        verify(repository, never()).updatePrivacySettings(any())

        val real = PrivacySettings(majorOpen = true, introductionOpen = false)
        whenever(repository.getPrivacySettings()).thenReturn(Result.success(real))
        viewModel.refresh()
        advanceUntilIdle()
        assertTrue(viewModel.state.value.isLoaded)
        assertEquals(real, viewModel.state.value.settings)
    }
}
