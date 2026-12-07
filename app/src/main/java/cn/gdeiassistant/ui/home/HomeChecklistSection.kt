package cn.gdeiassistant.ui.home

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import cn.gdeiassistant.R
import cn.gdeiassistant.ui.components.HairlineListRow
import cn.gdeiassistant.ui.components.LingnanSectionTitle
import cn.gdeiassistant.ui.components.StatusDot
import cn.gdeiassistant.ui.components.StatusDotTone

/**
 * Home "待办事项" section styled for mobile design v4: serif 17 section heading with inline
 * item count, followed by hairline-separated rows with status-coloured dots.
 *
 * Only composed when at least one real count is positive.
 */
@Composable
fun HomeChecklistSection(
    items: List<HomeChecklistItem>,
    onOpen: (HomeChecklistKind) -> Unit,
    modifier: Modifier = Modifier
) {
    if (items.isEmpty()) return
    Column(modifier = modifier.fillMaxWidth()) {
        LingnanSectionTitle(
            title = stringResource(R.string.home_todo_title),
            meta = stringResource(R.string.home_todo_count, items.size)
        )
        Spacer(modifier = Modifier.height(6.dp))
        items.forEach { item ->
            val copy = checklistCopy(item)
            HairlineListRow(
                title = copy.title,
                subtitle = "${copy.tag} \u00B7 ${copy.meta}",
                leading = { StatusDot(tone = checklistDotTone(item)) },
                showChevron = true,
                showBottomDivider = true,
                onClick = { onOpen(item.kind) }
            )
        }
    }
}

/** Maps a checklist item's urgency/state to its v4 status dot tone (kapok, amber, or primary jade). */
internal fun checklistDotTone(item: HomeChecklistItem): StatusDotTone =
    checklistDotTone(item.urgency)

internal fun checklistDotTone(urgency: HomeChecklistUrgency): StatusDotTone = when (urgency) {
    HomeChecklistUrgency.URGENT -> StatusDotTone.KAPOK
    HomeChecklistUrgency.IN_PROGRESS -> StatusDotTone.AMBER
    HomeChecklistUrgency.NORMAL -> StatusDotTone.PRIMARY
}

private data class ChecklistCopy(val title: String, val tag: String, val meta: String)

@Composable
private fun checklistCopy(item: HomeChecklistItem): ChecklistCopy {
    return when (item.kind) {
        HomeChecklistKind.DELIVERY -> ChecklistCopy(
            title = stringResource(R.string.home_todo_delivery),
            tag = stringResource(R.string.home_todo_tag_delivery),
            meta = stringResource(R.string.home_todo_delivery_meta, item.count)
        )
        HomeChecklistKind.INTERACTION -> ChecklistCopy(
            title = stringResource(R.string.home_todo_interaction),
            tag = stringResource(R.string.home_todo_tag_message),
            meta = stringResource(R.string.home_todo_unread, item.count)
        )
        HomeChecklistKind.SERVICE -> ChecklistCopy(
            title = stringResource(R.string.home_todo_service),
            tag = stringResource(R.string.home_todo_tag_message),
            meta = stringResource(R.string.home_todo_unread, item.count)
        )
        HomeChecklistKind.ANNOUNCEMENT -> ChecklistCopy(
            title = stringResource(R.string.home_todo_announcements),
            tag = stringResource(R.string.home_todo_tag_notice),
            meta = stringResource(R.string.home_todo_unread, item.count)
        )
    }
}
