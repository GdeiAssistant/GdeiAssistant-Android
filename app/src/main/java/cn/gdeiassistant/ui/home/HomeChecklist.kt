package cn.gdeiassistant.ui.home

import cn.gdeiassistant.model.DeliveryMineSummary
import cn.gdeiassistant.model.DeliveryOrderState

/**
 * The home to-do checklist ("待办事项").
 *
 * Only real pending work is listed: open parcel errands, unread interaction messages, unread
 * service messages and unread notices. A null count means the request failed or the client has no
 * source for that category, so the row is omitted instead of showing a zero or a placeholder.
 */
enum class HomeChecklistKind { DELIVERY, INTERACTION, SERVICE, ANNOUNCEMENT }

/** Urgency/state of a checklist item; drives the status dot colour. */
enum class HomeChecklistUrgency { URGENT, IN_PROGRESS, NORMAL }

/** Open parcel errands separated by state so waiting-for-pickup vs in-transit drives urgency. */
data class HomeDeliverySummary(
    val awaitingAcceptance: Int = 0,
    val delivering: Int = 0
) {
    val total: Int
        get() = awaitingAcceptance.coerceAtLeast(0) + delivering.coerceAtLeast(0)
}

data class HomeChecklistItem(
    val kind: HomeChecklistKind,
    val count: Int,
    val urgency: HomeChecklistUrgency
)

private const val ChecklistMaxRows = 4

/**
 * Builds the checklist in the design's order (errands first), drops every missing or zero source,
 * attaches urgency from each item's state, and keeps at most four rows. Negative counts from a
 * malformed payload are treated as zero.
 */
fun selectChecklistItems(
    deliverySummary: HomeDeliverySummary?,
    interactionUnread: Int?,
    serviceUnread: Int?,
    announcementUnread: Int?
): List<HomeChecklistItem> {
    val items = buildList {
        if (deliverySummary != null && deliverySummary.total > 0) {
            val urgency = if (deliverySummary.awaitingAcceptance > 0) {
                HomeChecklistUrgency.URGENT
            } else {
                HomeChecklistUrgency.IN_PROGRESS
            }
            add(HomeChecklistItem(HomeChecklistKind.DELIVERY, deliverySummary.total, urgency))
        }
        if (interactionUnread != null && interactionUnread > 0) {
            add(HomeChecklistItem(HomeChecklistKind.INTERACTION, interactionUnread, HomeChecklistUrgency.NORMAL))
        }
        if (serviceUnread != null && serviceUnread > 0) {
            add(HomeChecklistItem(HomeChecklistKind.SERVICE, serviceUnread, HomeChecklistUrgency.IN_PROGRESS))
        }
        if (announcementUnread != null && announcementUnread > 0) {
            add(HomeChecklistItem(HomeChecklistKind.ANNOUNCEMENT, announcementUnread, HomeChecklistUrgency.IN_PROGRESS))
        }
    }
    return items.take(ChecklistMaxRows)
}

/**
 * Splits pending parcel errands into awaiting acceptance/pickup (state 0) vs in transit (state 1),
 * across both "published" and "accepted" lists.
 */
fun summarizePendingDelivery(summary: DeliveryMineSummary?): HomeDeliverySummary {
    if (summary == null) return HomeDeliverySummary()
    val allOrders = summary.published + summary.accepted
    return HomeDeliverySummary(
        awaitingAcceptance = allOrders.count { it.state == DeliveryOrderState.PENDING },
        delivering = allOrders.count { it.state == DeliveryOrderState.DELIVERING }
    )
}

/**
 * Pending parcel errands: orders waiting for an acceptor (state 0) or already accepted and still
 * in progress (state 1), across both "published" and "accepted" lists.
 */
fun countPendingDelivery(summary: DeliveryMineSummary?): Int =
    summarizePendingDelivery(summary).total
