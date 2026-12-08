package cn.gdeiassistant.ui.profile

import cn.gdeiassistant.ui.TrackedViewModels
import cn.gdeiassistant.data.ProfileOptionsRepository
import cn.gdeiassistant.data.ProfileRepository
import cn.gdeiassistant.data.mapper.ProfileDisplayMapper
import cn.gdeiassistant.model.ContactBindingStatus
import cn.gdeiassistant.model.DataJsonResult
import cn.gdeiassistant.model.JsonResult
import cn.gdeiassistant.network.api.PhoneAttributionDto
import cn.gdeiassistant.network.api.PhoneStatusDto
import cn.gdeiassistant.network.api.ProfileApi
import cn.gdeiassistant.ui.awaitViewModelJobsExcept
import cn.gdeiassistant.ui.cancelAndJoinViewModelScope
import java.util.concurrent.atomic.AtomicInteger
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
import org.junit.Before
import org.junit.Test
import org.mockito.kotlin.any
import org.mockito.kotlin.mock
import org.mockito.kotlin.whenever

@OptIn(ExperimentalCoroutinesApi::class)
class BindContactViewModelTest {

    private val viewModels = TrackedViewModels()

    private lateinit var context: android.content.Context
    private lateinit var displayMapper: ProfileDisplayMapper

    @Before
    fun setUp() {
        Dispatchers.setMain(UnconfinedTestDispatcher())
        context = mock()
        whenever(context.getString(any())).thenReturn("fallback")
        displayMapper = mock()
        whenever(displayMapper.applyBindingNote(any(), any())).thenAnswer { it.arguments[0] }
    }

    @After
    fun tearDown() {
        viewModels.cancelAll()
        Dispatchers.resetMain()
    }

    private fun repositoryFor(api: ProfileApi) = ProfileRepository(
        context = context,
        profileApi = api,
        profileOptionsRepository = ProfileOptionsRepository(context = context, profileApi = api)
    )

    @Test
    fun emailBindSuccessClearsLoadingLeftByInFlightRefresh() = runTest {
        val statusCalls = AtomicInteger(0)
        val refreshStarted = CompletableDeferred<Unit>()
        val refreshGate = CompletableDeferred<Unit>()
        val delegate: ProfileApi = mock()
        val api = object : ProfileApi by delegate {
            override suspend fun getEmailStatus(): DataJsonResult<String> =
                if (statusCalls.incrementAndGet() == 1) {
                    DataJsonResult(success = true, code = 200, data = "")
                } else {
                    refreshStarted.complete(Unit)
                    refreshGate.await()
                    DataJsonResult(success = true, code = 200, data = "")
                }

            override suspend fun bindEmail(email: String, randomCode: String): JsonResult =
                JsonResult(success = true, code = 200)
        }
        val viewModel = viewModels.track(BindEmailViewModel(context, repositoryFor(api), displayMapper))
        try {
            withContext(Dispatchers.Default) { withTimeout(5_000) { viewModel.state.first { !it.isLoading } } }

            viewModel.refresh()
            withContext(Dispatchers.Default) { withTimeout(5_000) { refreshStarted.await() } }
            assertEquals(true, viewModel.state.value.isLoading)

            viewModel.bind("new@example.com", "123456")
            withContext(Dispatchers.Default) {
                withTimeout(5_000) { viewModel.state.first { !it.isSubmitting && it.status.isBound } }
            }
            // The refresh is superseded by the bind; loading must not stay stuck (refresh button re-enabled).
            assertFalse(viewModel.state.value.isLoading)

            refreshGate.complete(Unit)
            withContext(Dispatchers.Default) { withTimeout(5_000) { viewModel.state.first { !it.isLoading } } }
            assertFalse(viewModel.state.value.isLoading)
            assertEquals(true, viewModel.state.value.status.isBound)
        } finally {
            viewModel.cancelAndJoinViewModelScope()
        }
    }

    @Test
    fun emailBindFailureIsNotHiddenByARefreshThatFinishesLater() = runTest {
        val statusCalls = AtomicInteger(0)
        val refreshStarted = CompletableDeferred<Unit>()
        val refreshGate = CompletableDeferred<Unit>()
        val delegate: ProfileApi = mock()
        val api = object : ProfileApi by delegate {
            override suspend fun getEmailStatus(): DataJsonResult<String> =
                if (statusCalls.incrementAndGet() == 1) {
                    DataJsonResult(success = true, code = 200, data = "")
                } else {
                    refreshStarted.complete(Unit)
                    refreshGate.await()
                    DataJsonResult(success = true, code = 200, data = "")
                }

            override suspend fun bindEmail(email: String, randomCode: String): JsonResult =
                JsonResult(success = false, code = 400, message = "验证码错误")
        }
        val viewModel = viewModels.track(BindEmailViewModel(context, repositoryFor(api), displayMapper))
        try {
            withContext(Dispatchers.Default) { withTimeout(5_000) { viewModel.state.first { !it.isLoading } } }

            viewModel.refresh()
            withContext(Dispatchers.Default) { withTimeout(5_000) { refreshStarted.await() } }

            viewModel.bind("new@example.com", "123456")
            withContext(Dispatchers.Default) {
                withTimeout(5_000) { viewModel.state.first { !it.isSubmitting && it.error != null } }
            }
            val failure = viewModel.state.value.error

            // The older refresh finishes after the failed bind; it must not clear the bind error.
            refreshGate.complete(Unit)
            viewModel.awaitViewModelJobsExcept(emptySet())
            assertEquals(failure, viewModel.state.value.error)
            assertFalse(viewModel.state.value.isLoading)
        } finally {
            viewModel.cancelAndJoinViewModelScope()
        }
    }

    @Test
    fun phoneBindSuccessClearsLoadingLeftByInFlightRefresh() = runTest {
        val statusCalls = AtomicInteger(0)
        val refreshStarted = CompletableDeferred<Unit>()
        val refreshGate = CompletableDeferred<Unit>()
        val delegate: ProfileApi = mock()
        val api = object : ProfileApi by delegate {
            override suspend fun getPhoneAttributions(): DataJsonResult<List<PhoneAttributionDto>> =
                DataJsonResult(success = true, code = 200, data = emptyList())

            override suspend fun getPhoneStatus(): DataJsonResult<PhoneStatusDto> =
                if (statusCalls.incrementAndGet() == 1) {
                    DataJsonResult(success = true, code = 200, data = PhoneStatusDto())
                } else {
                    refreshStarted.complete(Unit)
                    refreshGate.await()
                    DataJsonResult(success = true, code = 200, data = PhoneStatusDto())
                }

            override suspend fun bindPhone(code: Int, phone: String, randomCode: String): JsonResult =
                JsonResult(success = true, code = 200)
        }
        val viewModel = viewModels.track(BindPhoneViewModel(context, repositoryFor(api), displayMapper))
        try {
            withContext(Dispatchers.Default) { withTimeout(5_000) { viewModel.state.first { !it.isLoading } } }

            viewModel.refresh()
            withContext(Dispatchers.Default) { withTimeout(5_000) { refreshStarted.await() } }
            assertEquals(true, viewModel.state.value.isLoading)

            viewModel.bind("13800138000", "123456")
            withContext(Dispatchers.Default) {
                withTimeout(5_000) { viewModel.state.first { !it.isSubmitting && it.status.isBound } }
            }
            assertFalse(viewModel.state.value.isLoading)

            refreshGate.complete(Unit)
            withContext(Dispatchers.Default) { withTimeout(5_000) { viewModel.state.first { !it.isLoading } } }
            assertFalse(viewModel.state.value.isLoading)
            assertEquals(true, viewModel.state.value.status.isBound)
        } finally {
            viewModel.cancelAndJoinViewModelScope()
        }
    }
}
