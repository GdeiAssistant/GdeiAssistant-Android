package cn.gdeiassistant.ui.scheduleimport

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.LockOpen
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import cn.gdeiassistant.R
import cn.gdeiassistant.scheduleimport.ImportProblem
import cn.gdeiassistant.ui.components.LingnanSectionTitle
import cn.gdeiassistant.ui.components.StatusBanner
import cn.gdeiassistant.ui.components.SurfaceCard
import cn.gdeiassistant.ui.theme.extendedColors

/** Persistent, factual notice for pages served over plain HTTP. Uses the warning tone, not the error tone. */
@Composable
fun HttpWarningBanner(modifier: Modifier = Modifier) {
    StatusBanner(
        title = stringResource(R.string.schedule_import_http_title),
        body = stringResource(R.string.schedule_import_http_warning),
        icon = Icons.Rounded.LockOpen,
        modifier = modifier,
        surface = MaterialTheme.extendedColors.warningContainer,
        tint = MaterialTheme.extendedColors.warning
    )
}

/** Two-sentence explanation shown before the student signs in on the school site. */
@Composable
fun TrustNoteCard(onLearnMore: () -> Unit, modifier: Modifier = Modifier) {
    SurfaceCard(modifier = modifier.fillMaxWidth()) {
        LingnanSectionTitle(title = stringResource(R.string.schedule_import_trust_title))
        Text(
            text = stringResource(R.string.schedule_import_trust_body),
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.fillMaxWidth()
        )
        TextButton(onClick = onLearnMore) {
            Text(stringResource(R.string.schedule_import_trust_more))
        }
    }
}

@Composable
fun TrustDialog(onDismiss: () -> Unit) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.schedule_import_trust_title)) },
        text = {
            Column(
                modifier = Modifier
                    .heightIn(max = 420.dp)
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Text(stringResource(R.string.schedule_import_trust_detail_source))
                Text(stringResource(R.string.schedule_import_trust_detail_page))
                Text(stringResource(R.string.schedule_import_trust_detail_storage))
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) { Text(stringResource(R.string.schedule_import_dialog_ok)) }
        }
    )
}

/** Asked before loading an unencrypted entry page, as the engine requires. */
@Composable
fun HttpConfirmDialog(onContinue: () -> Unit, onDismiss: () -> Unit) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.schedule_import_http_title)) },
        text = { Text(stringResource(R.string.schedule_import_http_warning)) },
        confirmButton = {
            TextButton(onClick = onContinue) { Text(stringResource(R.string.schedule_import_http_continue)) }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text(stringResource(R.string.schedule_import_cancel)) }
        }
    )
}

/** Message for a problem after an import attempt, shown on the school step. */
@Composable
fun attemptProblemText(problem: ImportProblem): String = stringResource(
    when (problem) {
        ImportProblem.NO_NETWORK -> R.string.schedule_import_failed_network
        ImportProblem.VALIDATION -> R.string.schedule_import_failed_validation
        ImportProblem.VERIFICATION -> R.string.schedule_import_error_verification_body
        ImportProblem.STORAGE -> R.string.schedule_import_save_failed
        ImportProblem.PAGE_REFUSED, ImportProblem.CANCELLED -> R.string.schedule_import_failed_refused
    }
)
