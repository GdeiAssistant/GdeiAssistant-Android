package cn.gdeiassistant.ui.report

import android.widget.Toast
import androidx.annotation.StringRes
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Flag
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import cn.gdeiassistant.R
import cn.gdeiassistant.data.ReportModule
import cn.gdeiassistant.data.ReportReason
import cn.gdeiassistant.ui.components.LingnanFieldShape
import cn.gdeiassistant.ui.components.lingnanTextFieldColors
import cn.gdeiassistant.ui.theme.AppShapes

private const val DetailLimit = 300

@get:StringRes
private val ReportReason.label: Int
    get() = when (this) {
        ReportReason.SPAM -> R.string.report_reason_spam
        ReportReason.ABUSE -> R.string.report_reason_abuse
        ReportReason.SEXUAL -> R.string.report_reason_sexual
        ReportReason.FRAUD -> R.string.report_reason_fraud
        ReportReason.PRIVACY -> R.string.report_reason_privacy
        ReportReason.OTHER -> R.string.report_reason_other
    }

/** Top bar of a community detail page. [targetId] is null until the content has loaded. */
@Composable
fun CommunityDetailActions(
    module: ReportModule,
    targetId: String?,
    @StringRes refreshLabel: Int,
    canRefresh: Boolean,
    onRefresh: () -> Unit
) {
    if (targetId != null) ReportAction(module, targetId)
    IconButton(onClick = onRefresh, enabled = canRefresh) {
        Icon(
            imageVector = Icons.Rounded.Refresh,
            contentDescription = stringResource(refreshLabel),
            tint = MaterialTheme.colorScheme.primary
        )
    }
}

@Composable
fun ReportAction(module: ReportModule, targetId: String) {
    var isOpen by rememberSaveable { mutableStateOf(false) }
    IconButton(onClick = { isOpen = true }, modifier = Modifier.testTag("report.open")) {
        Icon(
            imageVector = Icons.Outlined.Flag,
            contentDescription = stringResource(R.string.report_action),
            tint = MaterialTheme.colorScheme.primary
        )
    }
    val viewModel: ReportViewModel = hiltViewModel()
    val state by viewModel.state.collectAsStateWithLifecycle()
    val context = LocalContext.current
    val success = stringResource(R.string.report_success)
    val failure = stringResource(R.string.report_failed)
    // Outside the dialog: a report can finish after the reader has closed it.
    LaunchedEffect(state) {
        when (val current = state) {
            ReportState.Sent -> {
                Toast.makeText(context, success, Toast.LENGTH_LONG).show()
                viewModel.reset()
                isOpen = false
            }
            is ReportState.Failed -> {
                Toast.makeText(context, current.message ?: failure, Toast.LENGTH_LONG).show()
                viewModel.reset()
            }
            ReportState.Idle, ReportState.Sending -> Unit
        }
    }
    if (isOpen) {
        ReportDialog(
            isUser = module == ReportModule.SOCIAL,
            isSending = state == ReportState.Sending,
            onDismiss = { isOpen = false },
            onSend = { reason, detail -> viewModel.send(module, targetId, reason, detail) }
        )
    }
}

@Composable
private fun ReportDialog(
    isUser: Boolean,
    isSending: Boolean,
    onDismiss: () -> Unit,
    onSend: (ReportReason, String) -> Unit
) {
    var reason by rememberSaveable { mutableStateOf(ReportReason.SPAM) }
    var detail by rememberSaveable { mutableStateOf("") }
    AlertDialog(
        onDismissRequest = onDismiss,
        shape = AppShapes.card,
        containerColor = MaterialTheme.colorScheme.surface,
        title = { Text(stringResource(if (isUser) R.string.report_title_user else R.string.report_title)) },
        text = {
            Column(modifier = Modifier.verticalScroll(rememberScrollState())) {
                Column(modifier = Modifier.selectableGroup()) {
                    ReportReason.entries.forEach { option ->
                        ReasonRow(stringResource(option.label), option == reason) { reason = option }
                    }
                }
                OutlinedTextField(
                    value = detail,
                    onValueChange = { detail = it.take(DetailLimit) },
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = 8.dp),
                    label = { Text(stringResource(R.string.report_detail)) },
                    minLines = 2,
                    shape = LingnanFieldShape,
                    colors = lingnanTextFieldColors()
                )
            }
        },
        confirmButton = {
            TextButton(onClick = { onSend(reason, detail) }, enabled = !isSending) {
                Text(stringResource(R.string.report_submit))
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text(stringResource(R.string.profile_info_cancel)) }
        }
    )
}

@Composable
private fun ReasonRow(label: String, selected: Boolean, onSelect: () -> Unit) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 44.dp)
            .selectable(selected = selected, role = Role.RadioButton, onClick = onSelect),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        RadioButton(selected = selected, onClick = null)
        Text(text = label, style = MaterialTheme.typography.bodyLarge, color = MaterialTheme.colorScheme.onSurface)
    }
}
