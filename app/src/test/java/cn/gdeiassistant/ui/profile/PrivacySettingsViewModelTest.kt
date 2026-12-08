package cn.gdeiassistant.ui.profile

import cn.gdeiassistant.ui.TrackedViewModels
import cn.gdeiassistant.data.ProfileOptionsRepository
import cn.gdeiassistant.data.ProfileRepository
import cn.gdeiassistant.model.DataJsonResult
import cn.gdeiassistant.model.JsonResult
import cn.gdeiassistant.model.PrivacySettings
import cn.gdeiassistant.network.api.PrivacySettingsDto
import cn.gdeiassistant.network.api.ProfileApi
import cn.gdeiassistant.ui.awaitViewModelIdle
import cn.gdeiassistant.ui.cancelAndJoinViewModelScope
import java.util.concurrent.atomic.AtomicInteger
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.launch
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.advanceUntilIdle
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
import org.mockito.kotlin.any
import org.mockito.kotlin.mock
import org.mockito.kotlin.never
import org.mockito.kotlin.verify
import org.mockito.kotlin.whenever

@OptIn(ExperimentalCoroutinesApi::class)
class PrivacySettingsViewModelTest {

    private val viewModels = TrackedViewModels()

    private val testDispatcher = StandardTestDispatcher()
    private lateinit var repository: ProfileRepository

    @Before
    fun setUp() {
        Dispatchers.setMain(testDispatcher)
        repository = mock()
    }

    @After
    fun tearDown() {
        viewModels.cancelAll()
        Dispatchers.resetMain()
    }

    @Test
    fun defaultsAreNeverSavedAfterAFailedLoad() = runTest(testDispatcher) {
        whenever(repository.getPrivacySettings()).thenReturn(Result.failure(IllegalStateException("synthetic outage")))
        val viewModel = viewModels.track(PrivacySettingsViewModel(mock(), repository))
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

    @Test
    fun saveInvalidatesInFlightRefreshAndFailedRefreshPreservesSettings() = runTest {
        Dispatchers.setMain(UnconfinedTestDispatcher())
        val context: android.content.Context = mock()
        whenever(context.getString(any())).thenReturn("fallback")
        val calls = AtomicInteger(0)
        val staleRefreshStarted = CompletableDeferred<Unit>()
        val staleRefreshGate = CompletableDeferred<Unit>()

        val delegate: ProfileApi = mock()
        val fakeProfileApi = object : ProfileApi by delegate {
            override suspend fun getPrivacySettings(): DataJsonResult<PrivacySettingsDto> =
                when (calls.incrementAndGet()) {
                    1 -> DataJsonResult(
                        success = true,
                        code = 200,
                        data = PrivacySettingsDto(facultyOpen = false, majorOpen = false)
                    )
                    2 -> {
                        staleRefreshStarted.complete(Unit)
                        staleRefreshGate.await()
                        DataJsonResult(
                            success = true,
                            code = 200,
                            data = PrivacySettingsDto(facultyOpen = false, majorOpen = true)
                        )
                    }
                    else -> DataJsonResult(success = false, code = 500, message = "隐私刷新失败")
                }

            override suspend fun updatePrivacySettings(body: PrivacySettingsDto): JsonResult =
                JsonResult(success = true, code = 200)
        }
        val realRepo = ProfileRepository(
            context = context,
            profileApi = fakeProfileApi,
            profileOptionsRepository = ProfileOptionsRepository(context = context, profileApi = fakeProfileApi)
        )

        val viewModel = viewModels.track(PrivacySettingsViewModel(context, realRepo))
        viewModel.awaitViewModelIdle()
        assertTrue(viewModel.state.value.isLoaded)
        assertFalse(viewModel.state.value.settings.facultyOpen)

        // Start in-flight refresh that would overwrite with facultyOpen=false, majorOpen=true.
        viewModel.refresh()
        withContext(Dispatchers.Default) { withTimeout(5_000) { staleRefreshStarted.await() } }

        // Save facultyOpen=true while refresh is still in flight.
        viewModel.updateSettings { it.copy(facultyOpen = true) }
        viewModel.save()
        withContext(Dispatchers.Default) {
            withTimeout(5_000) { viewModel.state.first { !it.isSaving && it.settings.facultyOpen } }
        }

        // Release stale refresh: save() invalidated it, so saved state remains intact.
        staleRefreshGate.complete(Unit)
        viewModel.awaitViewModelIdle()
        assertTrue(viewModel.state.value.settings.facultyOpen)
        assertFalse(viewModel.state.value.settings.majorOpen)

        // Subsequent failed refresh keeps loaded settings and exposes error for retry banner.
        viewModel.refresh()
        viewModel.awaitViewModelIdle()
        assertTrue(viewModel.state.value.settings.facultyOpen)
        assertEquals("隐私刷新失败", viewModel.state.value.error)
    }

    @Test
    fun refreshIsIgnoredWhileSavingAndSavedValuesAreKept() = runTest {
        Dispatchers.setMain(UnconfinedTestDispatcher())
        val context: android.content.Context = mock()
        whenever(context.getString(any())).thenReturn("saved-message")
        val loadCalls = AtomicInteger(0)
        val saveStarted = CompletableDeferred<Unit>()
        val saveGate = CompletableDeferred<Unit>()

        val delegate: ProfileApi = mock()
        val fakeProfileApi = object : ProfileApi by delegate {
            override suspend fun getPrivacySettings(): DataJsonResult<PrivacySettingsDto> {
                loadCalls.incrementAndGet()
                // Any load after the first would show the pre-save server values.
                return DataJsonResult(
                    success = true,
                    code = 200,
                    data = PrivacySettingsDto(facultyOpen = false, majorOpen = false)
                )
            }

            override suspend fun updatePrivacySettings(body: PrivacySettingsDto): JsonResult {
                saveStarted.complete(Unit)
                saveGate.await()
                return JsonResult(success = true, code = 200)
            }
        }
        val realRepo = ProfileRepository(
            context = context,
            profileApi = fakeProfileApi,
            profileOptionsRepository = ProfileOptionsRepository(context = context, profileApi = fakeProfileApi)
        )

        val viewModel = viewModels.track(PrivacySettingsViewModel(context, realRepo))
        try {
            viewModel.awaitViewModelIdle()
            assertTrue(viewModel.state.value.isLoaded)
            assertEquals(1, loadCalls.get())

            val messages = mutableListOf<PrivacySettingsEvent>()
            val collector = launch(Dispatchers.Unconfined, start = CoroutineStart.UNDISPATCHED) {
                viewModel.events.collect { messages.add(it) }
            }

            viewModel.updateSettings { it.copy(facultyOpen = true) }
            viewModel.save()
            withContext(Dispatchers.Default) { withTimeout(5_000) { saveStarted.await() } }
            assertTrue(viewModel.state.value.isSaving)

            // A refresh during the save must be ignored (it would invalidate the save).
            viewModel.refresh()
            assertEquals(1, loadCalls.get())

            saveGate.complete(Unit)
            withContext(Dispatchers.Default) {
                withTimeout(5_000) { viewModel.state.first { !it.isSaving } }
            }
            viewModel.awaitViewModelIdle()
            assertTrue(viewModel.state.value.settings.facultyOpen)
            assertEquals(1, loadCalls.get())
            assertEquals(listOf<PrivacySettingsEvent>(PrivacySettingsEvent.ShowMessage("saved-message")), messages)
            collector.cancel()
        } finally {
            viewModel.cancelAndJoinViewModelScope()
        }
    }
}
