package cn.gdeiassistant.ui.home

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import cn.gdeiassistant.R
import cn.gdeiassistant.ui.theme.LingnanTypography
import cn.gdeiassistant.ui.theme.extendedColors

/** What is waiting right now, then the card balance. A failed or empty source has no number here. */
@Composable
internal fun HomeCounts(
    checklist: List<HomeChecklistItem>,
    cardBalance: String?,
    onOpen: (HomeChecklistKind) -> Unit,
    onOpenCard: () -> Unit,
    modifier: Modifier = Modifier
) {
    val counts: List<@Composable (Modifier) -> Unit> = buildList {
        checklist.forEach { item ->
            add { cell ->
                HomeCount(
                    value = item.count.toString(),
                    label = stringResource(checklistLabel(item.kind)),
                    waiting = true,
                    onClick = { onOpen(item.kind) },
                    modifier = cell
                )
            }
        }
        if (cardBalance != null) {
            add { cell ->
                HomeCount(
                    value = cardBalance,
                    label = stringResource(R.string.home_card_balance),
                    waiting = false,
                    onClick = onOpenCard,
                    modifier = cell
                )
            }
        }
    }
    // Two by two reads better than three and a leftover.
    val columns = if (counts.size == 4) 2 else 3
    Column(modifier = modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(16.dp)) {
        counts.chunked(columns).forEach { row ->
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                row.forEach { it(Modifier.weight(1f)) }
                repeat(columns - row.size) { Spacer(Modifier.weight(1f)) }
            }
        }
    }
}

@Composable
private fun HomeCount(
    value: String,
    label: String,
    waiting: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier
            .clickable(role = Role.Button, onClick = onClick)
            .semantics(mergeDescendants = true) { }
    ) {
        Text(
            text = value,
            style = LingnanTypography.figure,
            color = if (waiting) MaterialTheme.extendedColors.warmAccent else MaterialTheme.colorScheme.onBackground,
            maxLines = 1
        )
        Text(
            text = label,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}

private fun checklistLabel(kind: HomeChecklistKind): Int = when (kind) {
    HomeChecklistKind.DELIVERY -> R.string.home_todo_delivery
    HomeChecklistKind.INTERACTION -> R.string.home_todo_interaction
    HomeChecklistKind.SERVICE -> R.string.home_todo_service
    HomeChecklistKind.ANNOUNCEMENT -> R.string.home_todo_announcements
}
