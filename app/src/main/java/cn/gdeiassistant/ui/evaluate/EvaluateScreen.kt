package cn.gdeiassistant.ui.evaluate

import android.widget.Toast
import androidx.compose.animation.AnimatedContent
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.FactCheck
import androidx.compose.material.icons.automirrored.rounded.Send
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.TaskAlt
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.NavHostController
import cn.gdeiassistant.R
import cn.gdeiassistant.ui.components.GhostButton
import cn.gdeiassistant.ui.components.HairlineListRow
import cn.gdeiassistant.ui.components.LazyScreen
import cn.gdeiassistant.ui.components.LingnanPageHeader
import cn.gdeiassistant.ui.components.LingnanSectionTitle
import cn.gdeiassistant.ui.components.LingnanStatusTag
import cn.gdeiassistant.ui.components.LingnanTagTone
import cn.gdeiassistant.ui.components.StatusBanner
import cn.gdeiassistant.ui.components.SurfaceCard
import cn.gdeiassistant.ui.components.TintButton
import cn.gdeiassistant.ui.theme.LingnanTypography
import cn.gdeiassistant.ui.util.asString
import kotlinx.coroutines.flow.collectLatest

@Composable
fun EvaluateScreen(navController: NavHostController) {
    val context = LocalContext.current
    val viewModel: EvaluateViewModel = hiltViewModel()
    val state by viewModel.state.collectAsStateWithLifecycle()

    LaunchedEffect(viewModel) {
        viewModel.events.collectLatest { event ->
            when (event) {
                is EvaluateEvent.ShowMessage -> Toast.makeText(context, event.message, Toast.LENGTH_LONG).show()
            }
        }
    }

    EvaluateContent(
        state = state,
        onBack = navController::popBackStack,
        onDirectSubmitChange = viewModel::setDirectSubmit,
        onSubmit = viewModel::submit
    )
}

@Composable
private fun EvaluateContent(
    state: EvaluateUiState,
    onBack: () -> Unit,
    onDirectSubmitChange: (Boolean) -> Unit,
    onSubmit: () -> Unit
) {
    val errorText = state.error?.asString()
    val successText = state.status?.asString()
    val showConfirmDialog = remember { mutableStateOf(false) }

    LazyScreen(
        title = "",
        onBack = onBack,
        contentPadding = PaddingValues(start = 20.dp, end = 20.dp, top = 4.dp, bottom = 32.dp),
        verticalArrangement = Arrangement.spacedBy(18.dp)
    ) {
        item {
            LingnanPageHeader(
                subtitle = stringResource(R.string.evaluate_form_subtitle),
                title = stringResource(R.string.evaluate_title)
            )
        }
        if (!errorText.isNullOrBlank()) {
            item {
                StatusBanner(
                    title = stringResource(R.string.evaluate_submit_failed_title),
                    body = errorText,
                    icon = Icons.AutoMirrored.Rounded.FactCheck
                )
            }
        }
        if (!successText.isNullOrBlank()) {
            item {
                StatusBanner(
                    title = stringResource(R.string.evaluate_submit_success_title),
                    body = successText,
                    icon = Icons.Rounded.CheckCircle,
                    surface = MaterialTheme.colorScheme.primaryContainer,
                    tint = MaterialTheme.colorScheme.primary
                )
            }
        }
        item {
            EvaluateModeSummaryCard(state = state)
        }
        item {
            EvaluateControlsSection(
                state = state,
                onDirectSubmitChange = onDirectSubmitChange,
                onRequestSubmit = { showConfirmDialog.value = true }
            )
        }
        item {
            EvaluateNoticeSection()
        }
    }

    if (showConfirmDialog.value) {
        AlertDialog(
            onDismissRequest = { showConfirmDialog.value = false },
            title = { Text(text = stringResource(R.string.evaluate_confirm_title)) },
            text = {
                Text(
                    text = if (state.directSubmit) {
                        stringResource(R.string.evaluate_confirm_direct_message)
                    } else {
                        stringResource(R.string.evaluate_confirm_saved_message)
                    }
                )
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        showConfirmDialog.value = false
                        onSubmit()
                    }
                ) {
                    Text(text = stringResource(R.string.evaluate_confirm_action))
                }
            },
            dismissButton = {
                TextButton(onClick = { showConfirmDialog.value = false }) {
                    Text(text = stringResource(R.string.back))
                }
            }
        )
    }
}

@Composable
private fun EvaluateModeSummaryCard(state: EvaluateUiState) {
    SurfaceCard(
        modifier = Modifier.fillMaxWidth(),
        contentPadding = PaddingValues(horizontal = 18.dp, vertical = 16.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = stringResource(R.string.evaluate_form_title),
                style = MaterialTheme.typography.bodySmall.copy(fontSize = 13.sp),
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            LingnanStatusTag(
                text = stringResource(
                    if (state.directSubmit) R.string.evaluate_mode_direct_badge else R.string.evaluate_mode_saved_badge
                ),
                tone = if (state.directSubmit) LingnanTagTone.KAPOK else LingnanTagTone.PRIMARY
            )
        }
        Spacer(modifier = Modifier.height(6.dp))
        Text(
            text = stringResource(
                if (state.directSubmit) R.string.evaluate_mode_direct_badge else R.string.evaluate_mode_saved_badge
            ),
            style = LingnanTypography.cardTitle,
            color = MaterialTheme.colorScheme.onSurface
        )
        Spacer(modifier = Modifier.height(6.dp))
        AnimatedContent(targetState = state.directSubmit, label = "evaluate_mode_description") { direct ->
            Text(
                text = if (direct) {
                    stringResource(R.string.evaluate_mode_direct_hint)
                } else {
                    stringResource(R.string.evaluate_mode_saved_hint)
                },
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

@Composable
private fun EvaluateControlsSection(
    state: EvaluateUiState,
    onDirectSubmitChange: (Boolean) -> Unit,
    onRequestSubmit: () -> Unit
) {
    Column(
        modifier = Modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        HairlineListRow(
            title = stringResource(R.string.evaluate_direct_submit_title),
            subtitle = stringResource(
                if (state.directSubmit) R.string.evaluate_mode_direct_hint else R.string.evaluate_mode_saved_hint
            ),
            trailing = {
                Switch(
                    checked = state.directSubmit,
                    onCheckedChange = onDirectSubmitChange,
                    enabled = !state.isSubmitting
                )
            },
            showChevron = false,
            enabled = !state.isSubmitting,
            onClick = { onDirectSubmitChange(!state.directSubmit) }
        )

        if (state.isSubmitting) {
            SurfaceCard(modifier = Modifier.fillMaxWidth()) {
                Row(
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    CircularProgressIndicator(
                        modifier = Modifier.size(18.dp),
                        strokeWidth = 2.dp,
                        color = MaterialTheme.colorScheme.primary
                    )
                    Text(
                        text = stringResource(R.string.evaluate_submitting),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }

        TintButton(
            text = stringResource(R.string.evaluate_submit),
            onClick = onRequestSubmit,
            modifier = Modifier.fillMaxWidth(),
            enabled = !state.isSubmitting,
            icon = Icons.AutoMirrored.Rounded.Send
        )
        GhostButton(
            text = stringResource(R.string.evaluate_toggle_action),
            onClick = { onDirectSubmitChange(!state.directSubmit) },
            modifier = Modifier.fillMaxWidth(),
            enabled = !state.isSubmitting,
            icon = Icons.Rounded.TaskAlt,
            borderColor = MaterialTheme.colorScheme.outlineVariant,
            contentColor = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}

@Composable
private fun EvaluateNoticeSection() {
    Column(
        modifier = Modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        LingnanSectionTitle(title = stringResource(R.string.evaluate_notice_title))
        Text(
            text = stringResource(R.string.evaluate_notice_body),
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        SurfaceCard(modifier = Modifier.fillMaxWidth()) {
            Text(
                text = stringResource(R.string.evaluate_notice_tip),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurface
            )
        }
    }
}
