package cn.gdeiassistant.ui.delivery

import cn.gdeiassistant.model.DeliveryMineSummary
import cn.gdeiassistant.model.DeliveryOrder
import cn.gdeiassistant.model.DeliveryOrderState
import org.junit.Assert.assertEquals
import org.junit.Test

class DeliveryUiStateTest {

    private fun order(id: String, state: DeliveryOrderState) = DeliveryOrder(
        orderId = id,
        displayName = "同学",
        taskName = "代取快递",
        pickupCode = "1234",
        contactPhone = "13800000000",
        price = 4.5,
        company = "菜鸟驿站",
        address = "北区 5 栋",
        state = state,
        remarks = "",
        orderTime = "12:00"
    )

    private val hallPending = order("h1", DeliveryOrderState.PENDING)
    private val hallDelivering = order("h2", DeliveryOrderState.DELIVERING)
    private val pubPending = order("p1", DeliveryOrderState.PENDING)
    private val pubCompleted = order("p2", DeliveryOrderState.COMPLETED)
    private val accDelivering = order("a1", DeliveryOrderState.DELIVERING)

    private val baseState = DeliveryUiState(
        orders = listOf(hallPending, hallDelivering),
        mine = DeliveryMineSummary(
            published = listOf(pubPending, pubCompleted),
            accepted = listOf(accDelivering)
        ),
        isLoading = false
    )

    @Test
    fun switchesVisibleOrdersBetweenHallPublishedAndAcceptedTabs() {
        assertEquals(
            listOf("h1", "h2"),
            baseState.copy(selectedTab = DeliveryHallTab.HALL).visibleOrders.map { it.orderId }
        )
        assertEquals(
            listOf("p1", "p2"),
            baseState.copy(selectedTab = DeliveryHallTab.PUBLISHED).visibleOrders.map { it.orderId }
        )
        assertEquals(
            listOf("a1"),
            baseState.copy(selectedTab = DeliveryHallTab.ACCEPTED).visibleOrders.map { it.orderId }
        )
    }

    @Test
    fun filtersOrdersByStatusWithinActiveTab() {
        assertEquals(
            listOf("h1"),
            baseState.copy(
                selectedTab = DeliveryHallTab.HALL,
                selectedFilter = DeliveryFilter.PENDING
            ).visibleOrders.map { it.orderId }
        )
        assertEquals(
            listOf("p2"),
            baseState.copy(
                selectedTab = DeliveryHallTab.PUBLISHED,
                selectedFilter = DeliveryFilter.COMPLETED
            ).visibleOrders.map { it.orderId }
        )
        assertEquals(
            listOf("a1"),
            baseState.copy(
                selectedTab = DeliveryHallTab.ACCEPTED,
                selectedFilter = DeliveryFilter.DELIVERING
            ).visibleOrders.map { it.orderId }
        )
    }
}
