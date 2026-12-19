package cn.gdeiassistant.ui.scheduleimport

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.unit.dp
import cn.gdeiassistant.R
import cn.gdeiassistant.scheduleimport.ImportDialog

/**
 * Renders a request from the school-page script. Every path ends in exactly one reply:
 * dismissing an alert answers false, dismissing a prompt or selection answers null.
 * The texts come from the page and are shown as plain text. [previousPrompt] holds the title and
 * base tip of the last prompt so that a re-asked prompt can show the validator's message as an error.
 */
@Composable
fun ImportBridgeDialog(
    dialog: ImportDialog,
    previousPrompt: Pair<String, String>?,
    onPromptShown: (Pair<String, String>) -> Unit,
) {
    when (dialog) {
        is ImportDialog.Alert -> BridgeAlert(dialog)
        is ImportDialog.Prompt -> {
            val sameTitle = previousPrompt?.takeIf { it.first == dialog.title }?.second
            val (tip, error) = remember(dialog) { promptFeedback(sameTitle, dialog.tip) }
            LaunchedEffect(dialog) { onPromptShown(dialog.title to tip) }
            BridgePrompt(dialog, tip, error)
        }
        is ImportDialog.Selection -> BridgeSelection(dialog)
    }
}

@Composable
private fun DialogTitle(text: String) {
    if (text.isNotBlank()) Text(text)
}

@Composable
private fun BridgeAlert(dialog: ImportDialog.Alert) {
    AlertDialog(
        onDismissRequest = { dialog.reply(false) },
        title = { DialogTitle(dialog.title) },
        text = {
            Text(
                text = dialog.content,
                modifier = Modifier
                    .heightIn(max = 360.dp)
                    .verticalScroll(rememberScrollState())
            )
        },
        confirmButton = {
            TextButton(onClick = { dialog.reply(true) }) {
                Text(dialog.confirmText?.takeIf { it.isNotBlank() } ?: stringResource(R.string.schedule_import_dialog_ok))
            }
        },
        dismissButton = dialog.cancelText?.takeIf { it.isNotBlank() }?.let { label ->
            { TextButton(onClick = { dialog.reply(false) }) { Text(label) } }
        }
    )
}

@Composable
private fun BridgePrompt(dialog: ImportDialog.Prompt, tip: String, error: String?) {
    var text by remember(dialog) { mutableStateOf(dialog.defaultText) }
    val focus = remember { FocusRequester() }
    LaunchedEffect(dialog) { runCatching { focus.requestFocus() } }
    AlertDialog(
        onDismissRequest = { dialog.reply(null) },
        title = { DialogTitle(dialog.title) },
        text = {
            Column(
                modifier = Modifier
                    .heightIn(max = 420.dp)
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                if (tip.isNotBlank()) {
                    Text(text = tip, style = MaterialTheme.typography.bodyMedium)
                }
                OutlinedTextField(
                    value = text,
                    onValueChange = { text = it },
                    modifier = Modifier
                        .fillMaxWidth()
                        .focusRequester(focus),
                    isError = error != null,
                    supportingText = error?.let { message ->
                        {
                            Text(
                                text = message,
                                modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite }
                            )
                        }
                    },
                    keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
                    keyboardActions = KeyboardActions(onDone = { dialog.reply(text) })
                )
            }
        },
        confirmButton = {
            TextButton(onClick = { dialog.reply(text) }) {
                Text(stringResource(R.string.schedule_import_dialog_ok))
            }
        },
        dismissButton = {
            TextButton(onClick = { dialog.reply(null) }) {
                Text(stringResource(R.string.schedule_import_cancel))
            }
        }
    )
}

@Composable
private fun BridgeSelection(dialog: ImportDialog.Selection) {
    val listState = rememberLazyListState(
        initialFirstVisibleItemIndex = dialog.selected.coerceIn(0, (dialog.items.size - 1).coerceAtLeast(0))
    )
    AlertDialog(
        onDismissRequest = { dialog.reply(null) },
        title = { DialogTitle(dialog.title) },
        text = {
            LazyColumn(
                state = listState,
                modifier = Modifier
                    .heightIn(max = 360.dp)
                    .selectableGroup()
            ) {
                itemsIndexed(dialog.items) { index, item ->
                    val selected = index == dialog.selected
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 48.dp)
                            .selectable(
                                selected = selected,
                                role = Role.RadioButton,
                                onClick = { dialog.reply(index) }
                            )
                            .padding(vertical = 4.dp),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        RadioButton(selected = selected, onClick = null)
                        Text(
                            text = item,
                            style = MaterialTheme.typography.bodyLarge,
                            modifier = Modifier.weight(1f)
                        )
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = { dialog.reply(null) }) {
                Text(stringResource(R.string.schedule_import_cancel))
            }
        }
    )
}
