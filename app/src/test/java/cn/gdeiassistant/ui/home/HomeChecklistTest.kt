package cn.gdeiassistant.ui.home

import cn.gdeiassistant.model.DeliveryMineSummary
import cn.gdeiassistant.model.DeliveryOrder
import cn.gdeiassistant.model.DeliveryOrderState
import cn.gdeiassistant.ui.components.StatusDotTone
import org.junit.Assert.assertEquals
import org.junit.Test

class HomeChecklistTest {

    private fun order(id: String, state: DeliveryOrderState) = DeliveryOrder(
        orderId = id,
        displayName = "同学",
        taskName = "取快递",
        pickupCode = "1-2-3",
        contactPhone = "000",
        price = 1.0,
        company = "菜鸟驿站",
        address = "宿舍",
        state = state,
        remarks = "",
        orderTime = "2026-03-10 10:00"
    )

    @Test
    fun rowsFollowTheDesignOrderAndSkipMissingOrZeroSources() {
        assertEquals(
            listOf(
                HomeChecklistItem(HomeChecklistKind.DELIVERY, 2, HomeChecklistUrgency.URGENT),
                HomeChecklistItem(HomeChecklistKind.INTERACTION, 3, HomeChecklistUrgency.NORMAL),
                HomeChecklistItem(HomeChecklistKind.SERVICE, 1, HomeChecklistUrgency.IN_PROGRESS),
                HomeChecklistItem(HomeChecklistKind.ANNOUNCEMENT, 5, HomeChecklistUrgency.IN_PROGRESS)
            ),
            selectChecklistItems(
                deliverySummary = HomeDeliverySummary(awaitingAcceptance = 1, delivering = 1),
                interactionUnread = 3,
                serviceUnread = 1,
                announcementUnread = 5
            )
        )
    }

    @Test
    fun unavailableAndNonPositiveCountsNeverBecomeRows() {
        assertEquals(
            emptyList<HomeChecklistItem>(),
            selectChecklistItems(
                deliverySummary = null,
                interactionUnread = 0,
                serviceUnread = -1,
                announcementUnread = null
            )
        )
        assertEquals(
            listOf(HomeChecklistItem(HomeChecklistKind.ANNOUNCEMENT, 1, HomeChecklistUrgency.IN_PROGRESS)),
            selectChecklistItems(
                deliverySummary = HomeDeliverySummary(awaitingAcceptance = 0, delivering = 0),
                interactionUnread = null,
                serviceUnread = 0,
                announcementUnread = 1
            )
        )
    }

    @Test
    fun atMostFourRowsAreReturned() {
        val rows = selectChecklistItems(HomeDeliverySummary(awaitingAcceptance = 1), 2, 3, 4)
        assertEquals(4, rows.size)
        assertEquals(
            HomeChecklistKind.entries.toList(),
            rows.map { it.kind }
        )
    }

    @Test
    fun pendingDeliveryCountsPendingAndInProgressOrdersFromBothLists() {
        val summary = DeliveryMineSummary(
            published = listOf(
                order("1", DeliveryOrderState.PENDING),
                order("2", DeliveryOrderState.COMPLETED)
            ),
            accepted = listOf(
                order("3", DeliveryOrderState.DELIVERING),
                order("4", DeliveryOrderState.UNKNOWN)
            )
        )
        assertEquals(
            HomeDeliverySummary(awaitingAcceptance = 1, delivering = 1),
            summarizePendingDelivery(summary)
        )
        assertEquals(2, countPendingDelivery(summary))
        assertEquals(0, countPendingDelivery(null))
        assertEquals(0, countPendingDelivery(DeliveryMineSummary(emptyList(), emptyList())))
    }

    @Test
    fun statusDotToneMatchesChecklistUrgencyAndDeliveryState() {
        val waitingForPickup = summarizePendingDelivery(
            DeliveryMineSummary(
                published = listOf(order("1", DeliveryOrderState.PENDING)),
                accepted = emptyList()
            )
        )
        val inTransitOnly = summarizePendingDelivery(
            DeliveryMineSummary(
                published = emptyList(),
                accepted = listOf(order("2", DeliveryOrderState.DELIVERING))
            )
        )
        val mixedOrders = summarizePendingDelivery(
            DeliveryMineSummary(
                published = listOf(order("1", DeliveryOrderState.PENDING)),
                accepted = listOf(order("2", DeliveryOrderState.DELIVERING))
            )
        )

        val waitingItem = selectChecklistItems(waitingForPickup, null, null, null).single()
        val inTransitItem = selectChecklistItems(inTransitOnly, null, null, null).single()
        val mixedItem = selectChecklistItems(mixedOrders, null, null, null).single()
        val interactionItem = selectChecklistItems(null, 2, null, null).single()
        val serviceItem = selectChecklistItems(null, null, 1, null).single()
        val announcementItem = selectChecklistItems(null, null, null, 1).single()

        assertEquals(StatusDotTone.KAPOK, checklistDotTone(waitingItem))
        assertEquals(StatusDotTone.AMBER, checklistDotTone(inTransitItem))
        assertEquals(StatusDotTone.KAPOK, checklistDotTone(mixedItem))
        assertEquals(StatusDotTone.AMBER, checklistDotTone(announcementItem))
        assertEquals(StatusDotTone.AMBER, checklistDotTone(serviceItem))
        assertEquals(StatusDotTone.PRIMARY, checklistDotTone(interactionItem))
    }
}
