package cn.gdeiassistant.ui.lost

import android.widget.Toast
import androidx.compose.animation.AnimatedContent
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Lock
import androidx.compose.material.icons.rounded.GppMaybe
import androidx.compose.material.icons.rounded.Report
import androidx.compose.material.icons.rounded.TaskAlt
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.NavHostController
import cn.gdeiassistant.R
import cn.gdeiassistant.ui.components.LazyScreen
import cn.gdeiassistant.ui.components.LingnanFieldShape
import cn.gdeiassistant.ui.components.LingnanPageHeader
import cn.gdeiassistant.ui.components.LingnanSectionTitle
import cn.gdeiassistant.ui.components.LingnanStatusTag
import cn.gdeiassistant.ui.components.LingnanTagTone
import cn.gdeiassistant.ui.components.StatusBanner
import cn.gdeiassistant.ui.components.SurfaceCard
import cn.gdeiassistant.ui.components.TintButton
import cn.gdeiassistant.ui.components.lingnanTextFieldColors
import cn.gdeiassistant.ui.theme.extendedColors
import cn.gdeiassistant.ui.util.asString
import kotlinx.coroutines.flow.collectLatest

private val StepIconShape = RoundedCornerShape(10.dp)

@Composable
fun LostScreen(navController: NavHostController) {
    val context = LocalContext.current
    val viewModel: LostViewModel = hiltViewModel()
    val state by viewModel.state.collectAsStateWithLifecycle()

    LaunchedEffect(viewModel) {
        viewModel.events.collectLatest { event ->
            when (event) {
                is LostEvent.ShowMessage -> Toast.makeText(context, event.message, Toast.LENGTH_LONG).show()
            }
        }
    }

    LostContent(
        state = state,
        onBack = navController::popBackStack,
        onPasswordChange = viewModel::updatePassword,
        onSubmit = viewModel::submit
    )
}

@Composable
private fun LostContent(
    state: LostUiState,
    onBack: () -> Unit,
    onPasswordChange: (String) -> Unit,
    onSubmit: () -> Unit
) {
    val errorText = state.error?.asString()

    LazyScreen(
        title = "",
        onBack = onBack,
        contentPadding = PaddingValues(start = 20.dp, end = 20.dp, top = 4.dp, bottom = 32.dp),
        verticalArrangement = Arrangement.spacedBy(18.dp)
    ) {
        item {
            LingnanPageHeader(
                subtitle = stringResource(R.string.lost_warning_title),
                title = stringResource(R.string.lost_title)
            )
        }
        item {
            LostOverviewCard()
        }
        item {
            LostProcessSection()
        }
        item {
            LostNoticeCard()
        }
        item {
            AnimatedContent(
                targetState = when {
                    !errorText.isNullOrBlank() -> "error"
                    state.hasSucceeded -> "success"
                    else -> "none"
                },
                label = "lost-feedback"
            ) { status ->
                when (status) {
                    "error" -> StatusBanner(
                        title = stringResource(R.string.load_failed),
                        body = errorText.orEmpty(),
                        icon = Icons.Rounded.Report
                    )
                    "success" -> StatusBanner(
                        title = stringResource(R.string.lost_success),
                        body = stringResource(R.string.lost_success_hint),
                        icon = Icons.Rounded.TaskAlt,
                        surface = MaterialTheme.colorScheme.primaryContainer,
                        border = MaterialTheme.colorScheme.primary.copy(alpha = 0.28f),
                        tint = MaterialTheme.colorScheme.primary
                    )
                    else -> Spacer(modifier = Modifier.height(0.dp))
                }
            }
        }
        item {
            PasswordFormSection(
                state = state,
                onPasswordChange = onPasswordChange,
                onSubmit = onSubmit
            )
        }
    }
}

@Composable
private fun LostOverviewCard() {
    SurfaceCard(
        modifier = Modifier.fillMaxWidth(),
        contentPadding = PaddingValues(horizontal = 18.dp, vertical = 16.dp)
    ) {
        LingnanStatusTag(
            text = stringResource(R.string.lost_warning_title),
            tone = LingnanTagTone.KAPOK
        )
        Spacer(modifier = Modifier.height(10.dp))
        Text(
            text = stringResource(R.string.lost_subtitle),
            style = MaterialTheme.typography.bodyLarge,
            color = MaterialTheme.colorScheme.onSurface
        )
    }
}

@Composable
private fun LostProcessSection() {
    Column(
        modifier = Modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        LingnanSectionTitle(title = stringResource(R.string.lost_process_title))
        Text(
            text = stringResource(R.string.lost_action_hint),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            ProcessStep(
                icon = Icons.Outlined.Lock,
                title = stringResource(R.string.lost_step_verify),
                modifier = Modifier.weight(1f)
            )
            ProcessStep(
                icon = Icons.Rounded.GppMaybe,
                title = stringResource(R.string.lost_step_report),
                modifier = Modifier.weight(1f)
            )
            ProcessStep(
                icon = Icons.Rounded.TaskAlt,
                title = stringResource(R.string.lost_step_followup),
                modifier = Modifier.weight(1f)
            )
        }
    }
}

@Composable
private fun ProcessStep(
    icon: ImageVector,
    title: String,
    modifier: Modifier = Modifier
) {
    SurfaceCard(
        modifier = modifier,
        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 14.dp)
    ) {
        Column(
            modifier = Modifier.fillMaxWidth(),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Surface(
                modifier = Modifier.size(34.dp),
                shape = StepIconShape,
                color = MaterialTheme.colorScheme.errorContainer,
                tonalElevation = 0.dp,
                shadowElevation = 0.dp
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(
                        imageVector = icon,
                        contentDescription = null,
                        tint = MaterialTheme.extendedColors.warmAccent,
                        modifier = Modifier.size(18.dp)
                    )
                }
            }
            Text(
                text = title,
                style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Medium),
                color = MaterialTheme.colorScheme.onSurface,
                textAlign = TextAlign.Center,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
private fun LostNoticeCard() {
    SurfaceCard(modifier = Modifier.fillMaxWidth()) {
        Text(
            text = stringResource(R.string.lost_notice_title),
            style = MaterialTheme.typography.titleSmall,
            color = MaterialTheme.colorScheme.onSurface
        )
        Spacer(modifier = Modifier.height(4.dp))
        Text(
            text = stringResource(R.string.lost_warning_desc),
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}

@Composable
private fun PasswordFormSection(
    state: LostUiState,
    onPasswordChange: (String) -> Unit,
    onSubmit: () -> Unit
) {
    Column(
        modifier = Modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        LingnanSectionTitle(title = stringResource(R.string.lost_form_title))
        Text(
            text = stringResource(R.string.lost_form_hint),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        OutlinedTextField(
            value = state.password,
            onValueChange = { value ->
                onPasswordChange(value.filter(Char::isDigit).take(6))
            },
            modifier = Modifier.fillMaxWidth(),
            label = { Text(stringResource(R.string.lost_password_hint)) },
            singleLine = true,
            shape = LingnanFieldShape,
            colors = lingnanTextFieldColors(),
            visualTransformation = PasswordVisualTransformation(),
            leadingIcon = {
                Icon(Icons.Outlined.Lock, contentDescription = null)
            },
            keyboardOptions = KeyboardOptions(
                keyboardType = KeyboardType.NumberPassword,
                imeAction = ImeAction.Done
            ),
            keyboardActions = KeyboardActions(onDone = { onSubmit() })
        )
        TintButton(
            text = if (state.isLoading) {
                stringResource(R.string.lost_processing)
            } else {
                stringResource(R.string.lost_submit)
            },
            onClick = onSubmit,
            enabled = state.canSubmit,
            icon = if (state.isLoading) null else Icons.Rounded.Report,
            modifier = Modifier.fillMaxWidth(),
            tint = MaterialTheme.colorScheme.error
        )
    }
}
