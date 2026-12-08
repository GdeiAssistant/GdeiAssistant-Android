package cn.gdeiassistant.ui.delivery

import cn.gdeiassistant.ui.TrackedViewModels
import cn.gdeiassistant.ui.awaitViewModelIdle
import android.content.Context
import cn.gdeiassistant.data.DeliveryRepository
import cn.gdeiassistant.data.mapper.DeliveryDisplayMapper
import cn.gdeiassistant.data.text.DisplayTextResolver
import cn.gdeiassistant.model.DataJsonResult
import cn.gdeiassistant.model.DeliveryOrderState
import cn.gdeiassistant.model.JsonResult
import cn.gdeiassistant.network.api.DeliveryApi
import cn.gdeiassistant.network.api.DeliveryDetailDto
import cn.gdeiassistant.network.api.DeliveryMineDto
import cn.gdeiassistant.network.api.DeliveryOrderDto
import cn.gdeiassistant.network.api.DeliveryPublishDto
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
import org.junit.Before
import org.junit.Test
import org.mockito.kotlin.any
import org.mockito.kotlin.mock
import org.mockito.kotlin.whenever

@OptIn(ExperimentalCoroutinesApi::class)
class DeliveryViewModelRefreshTest {

    private val viewModels = TrackedViewModels()

    @Before
    fun setUp() {
        Dispatchers.setMain(UnconfinedTestDispatcher())
    }

    @After
    fun tearDown() {
        viewModels.cancelAll()
        Dispatchers.resetMain()
    }

    private fun publishedOrder(id: Int) = DeliveryOrderDto(
        orderId = id,
        displayName = "Alice",
        orderTime = "2026-12-08 10:00",
        taskName = "Parcel $id",
        state = DeliveryOrderState.PENDING.remoteValue
    )

    private fun fakeApi(
        onGetOrders: (call: Int) -> List<DeliveryOrderDto> = { emptyList() },
        onGetMine: suspend (call: Int) -> DataJsonResult<DeliveryMineDto>
    ): DeliveryApi {
        val calls = AtomicInteger(0)
        val orderCalls = AtomicInteger(0)
        return object : DeliveryApi {
            override suspend fun getOrders(start: Int, size: Int): DataJsonResult<List<DeliveryOrderDto>> =
                DataJsonResult(success = true, code = 200, data = onGetOrders(orderCalls.incrementAndGet()))

            override suspend fun getMine(): DataJsonResult<DeliveryMineDto> = onGetMine(calls.incrementAndGet())

            override suspend fun getDetail(id: String): DataJsonResult<DeliveryDetailDto> =
                DataJsonResult(success = false, code = 404, message = "unused")

            override suspend fun acceptOrder(orderId: String): JsonResult = JsonResult(success = true, code = 200)

            override suspend fun finishTrade(tradeId: String): JsonResult = JsonResult(success = true, code = 200)

            override suspend fun deleteOrder(orderId: String): JsonResult = JsonResult(success = true, code = 200)

            override suspend fun publish(body: DeliveryPublishDto): JsonResult = JsonResult(success = true, code = 200)
        }
    }

    @Test
    fun earlierRefreshFinishingLateDoesNotHideANewlyPublishedOrder() = runTest {
        val context: Context = mock()
        whenever(context.getString(any())).thenReturn("default")
        val staleStarted = CompletableDeferred<Unit>()
        val staleGate = CompletableDeferred<DataJsonResult<DeliveryMineDto>>()
        // The hall list follows the same calls: only the newest refresh sees order 7.
        val api = fakeApi(onGetOrders = { call -> if (call >= 3) listOf(publishedOrder(7)) else emptyList() }) { call ->
            when (call) {
                1 -> DataJsonResult(success = true, code = 200, data = DeliveryMineDto(emptyList(), emptyList()))
                // Manual refresh started before publishing: it read the list without the new order.
                2 -> {
                    staleStarted.complete(Unit)
                    staleGate.await()
                }
                else -> DataJsonResult(
                    success = true,
                    code = 200,
                    data = DeliveryMineDto(published = listOf(publishedOrder(7)), accepted = emptyList())
                )
            }
        }
        val viewModel = viewModels.track(DeliveryViewModel(
            DeliveryRepository(api),
            DeliveryDisplayMapper(DisplayTextResolver(context))
        ))
        withContext(Dispatchers.Default) {
            withTimeout(5_000) { viewModel.state.first { !it.isLoading } }
        }

        viewModel.refresh()
        withContext(Dispatchers.Default) {
            withTimeout(5_000) { staleStarted.await() }
        }

        // Back from publishing: the automatic refresh sees the new order.
        viewModel.refresh()
        withContext(Dispatchers.Default) {
            withTimeout(5_000) { viewModel.state.first { it.mine.published.isNotEmpty() && !it.isLoading } }
        }

        // The earlier response arrives last; it must not replace the newer list.
        staleGate.complete(
            DataJsonResult(success = true, code = 200, data = DeliveryMineDto(emptyList(), emptyList()))
        )
        viewModel.awaitViewModelIdle()
        assertEquals(listOf("7"), viewModel.state.value.mine.published.map { it.orderId })
        assertEquals(listOf("7"), viewModel.state.value.orders.map { it.orderId })
    }

    @Test
    fun slowInitialLoadFinishingLateDoesNotOverwriteANewerRefresh() = runTest {
        val context: Context = mock()
        whenever(context.getString(any())).thenReturn("default")
        val initialStarted = CompletableDeferred<Unit>()
        val initialGate = CompletableDeferred<DataJsonResult<DeliveryMineDto>>()
        val api = fakeApi { call ->
            when (call) {
                // The automatic load from init is the slow one.
                1 -> {
                    initialStarted.complete(Unit)
                    initialGate.await()
                }
                else -> DataJsonResult(
                    success = true,
                    code = 200,
                    data = DeliveryMineDto(published = listOf(publishedOrder(7)), accepted = emptyList())
                )
            }
        }
        val viewModel = viewModels.track(DeliveryViewModel(
            DeliveryRepository(api),
            DeliveryDisplayMapper(DisplayTextResolver(context))
        ))
        withContext(Dispatchers.Default) {
            withTimeout(5_000) { initialStarted.await() }
        }

        viewModel.refresh()
        withContext(Dispatchers.Default) {
            withTimeout(5_000) { viewModel.state.first { it.mine.published.isNotEmpty() && !it.isLoading } }
        }

        initialGate.complete(
            DataJsonResult(success = true, code = 200, data = DeliveryMineDto(emptyList(), emptyList()))
        )
        viewModel.awaitViewModelIdle()
        assertEquals(listOf("7"), viewModel.state.value.mine.published.map { it.orderId })
    }

    @Test
    fun mineViewModelEarlierRefreshFinishingLateDoesNotOverwriteANewerRefresh() = runTest {
        val context: Context = mock()
        whenever(context.getString(any())).thenReturn("default")
        val initialStarted = CompletableDeferred<Unit>()
        val initialGate = CompletableDeferred<DataJsonResult<DeliveryMineDto>>()
        val api = fakeApi { call ->
            when (call) {
                1 -> {
                    initialStarted.complete(Unit)
                    initialGate.await()
                }
                else -> DataJsonResult(
                    success = true,
                    code = 200,
                    data = DeliveryMineDto(published = listOf(publishedOrder(7)), accepted = emptyList())
                )
            }
        }
        val viewModel = viewModels.track(DeliveryMineViewModel(
            DeliveryRepository(api),
            DeliveryDisplayMapper(DisplayTextResolver(context))
        ))
        withContext(Dispatchers.Default) {
            withTimeout(5_000) { initialStarted.await() }
        }

        viewModel.refresh()
        withContext(Dispatchers.Default) {
            withTimeout(5_000) { viewModel.state.first { it.summary.published.isNotEmpty() && !it.isLoading } }
        }

        initialGate.complete(
            DataJsonResult(success = true, code = 200, data = DeliveryMineDto(emptyList(), emptyList()))
        )
        viewModel.awaitViewModelIdle()
        assertEquals(listOf("7"), viewModel.state.value.summary.published.map { it.orderId })
    }
}
