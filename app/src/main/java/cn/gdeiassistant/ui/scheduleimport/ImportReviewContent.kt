package cn.gdeiassistant.ui.scheduleimport

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.ErrorOutline
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import cn.gdeiassistant.R
import cn.gdeiassistant.scheduleimport.ImportProblem
import cn.gdeiassistant.scheduleimport.ImportReview
import cn.gdeiassistant.scheduleimport.ImportWarning
import cn.gdeiassistant.ui.components.GhostButton
import cn.gdeiassistant.ui.components.LazyScreen
import cn.gdeiassistant.ui.components.LingnanPageHeader
import cn.gdeiassistant.ui.components.LingnanSectionTitle
import cn.gdeiassistant.ui.components.MetricChip
import cn.gdeiassistant.ui.components.StatusBanner
import cn.gdeiassistant.ui.components.SurfaceCard
import cn.gdeiassistant.ui.components.TintButton

/** Summary of an import held in memory, with Save and Discard. */
@Composable
fun ImportReviewContent(
    source: String,
    review: ImportReview,
    saving: Boolean,
    problem: ImportProblem?,
    onSave: () -> Unit,
    onDiscard: () -> Unit,
) {
    val warnings = orderedWarnings(review.warnings)
    LazyScreen(
        title = "",
        onBack = if (saving) null else onDiscard,
        contentPadding = PaddingValues(start = 20.dp, end = 20.dp, top = 4.dp, bottom = 32.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        item {
            LingnanPageHeader(subtitle = source, title = stringResource(R.string.schedule_import_review_title))
        }
        if (problem != null) {
            item {
                StatusBanner(
                    title = stringResource(R.string.schedule_import_save_failed_title),
                    body = stringResource(
                        if (problem == ImportProblem.VALIDATION) R.string.schedule_import_save_invalid
                        else R.string.schedule_import_save_failed
                    ),
                    icon = Icons.Rounded.ErrorOutline
                )
            }
        }
        item { ReviewFigures(review) }
        if (ImportWarning.UNENCRYPTED in review.warnings) {
            item { HttpWarningBanner() }
        }
        val notes = warnings - ImportWarning.UNENCRYPTED
        if (notes.isNotEmpty()) {
            item {
                SurfaceCard {
                    LingnanSectionTitle(title = stringResource(R.string.schedule_import_review_notes))
                    Column(
                        modifier = Modifier.padding(top = 8.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        notes.forEach { ReviewNote(warningText(it)) }
                    }
                }
            }
        }
        item {
            Text(
                text = stringResource(R.string.schedule_import_review_replace_note),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
        item {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                TintButton(
                    text = stringResource(if (saving) R.string.schedule_import_saving else R.string.schedule_import_save),
                    onClick = onSave,
                    enabled = !saving,
                    modifier = Modifier.fillMaxWidth()
                )
                GhostButton(
                    text = stringResource(R.string.schedule_import_discard),
                    onClick = onDiscard,
                    enabled = !saving,
                    modifier = Modifier.fillMaxWidth()
                )
            }
        }
    }
}

@Composable
private fun ReviewFigures(review: ImportReview) {
    SurfaceCard {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            MetricChip(
                label = stringResource(R.string.schedule_import_review_courses),
                value = review.courses.toString(),
                modifier = Modifier.weight(1f)
            )
            MetricChip(
                label = stringResource(R.string.schedule_import_review_weeks),
                value = weekSpan(review.weeks),
                modifier = Modifier.weight(1f)
            )
            MetricChip(
                label = stringResource(R.string.schedule_import_review_slots),
                value = review.slots.toString(),
                modifier = Modifier.weight(1f)
            )
        }
        if (review.templates > 0) {
            Text(
                text = stringResource(R.string.schedule_import_review_templates, review.templates),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(top = 8.dp)
            )
        }
    }
}

@Composable
private fun ReviewNote(text: String) {
    Row(horizontalArrangement = Arrangement.spacedBy(10.dp), verticalAlignment = Alignment.Top) {
        Icon(
            imageVector = Icons.Rounded.Info,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.primary,
            modifier = Modifier
                .padding(top = 2.dp)
                .size(16.dp)
        )
        Text(
            text = text,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurface,
            modifier = Modifier.weight(1f)
        )
    }
}

/** Compact numeric range; the label carries the unit in every language. */
fun weekSpan(weeks: IntRange): String =
    if (weeks.first == weeks.last) weeks.first.toString() else "${weeks.first}\u2013${weeks.last}"

@Composable
fun warningText(warning: ImportWarning): String = stringResource(
    when (warning) {
        ImportWarning.UNENCRYPTED -> R.string.schedule_import_http_warning
        ImportWarning.CUSTOM_TIMES -> R.string.schedule_import_warning_custom_times
        ImportWarning.COMBO -> R.string.schedule_import_warning_combo
        ImportWarning.NO_SLOTS -> R.string.schedule_import_warning_no_slots
        ImportWarning.OUTSIDE_GRID -> R.string.schedule_import_warning_outside_grid
        ImportWarning.BEYOND_TERM -> R.string.schedule_import_warning_beyond_term
    }
)

@Composable
fun DiscardDialog(onConfirm: () -> Unit, onDismiss: () -> Unit) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.schedule_import_discard_title)) },
        text = { Text(stringResource(R.string.schedule_import_discard_body)) },
        confirmButton = {
            TextButton(onClick = onConfirm) { Text(stringResource(R.string.schedule_import_discard)) }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text(stringResource(R.string.schedule_import_keep)) }
        }
    )
}
