package cn.gdeiassistant.ui.graduateExam

import android.content.Intent
import androidx.compose.animation.AnimatedContent
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.OpenInBrowser
import androidx.compose.material.icons.rounded.School
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.net.toUri
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.NavHostController
import cn.gdeiassistant.R
import cn.gdeiassistant.model.GraduateExamScore
import cn.gdeiassistant.ui.components.EmptyCategory
import cn.gdeiassistant.ui.components.EmptyState
import cn.gdeiassistant.ui.components.GhostButton
import cn.gdeiassistant.ui.components.KeyValueRow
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
import cn.gdeiassistant.ui.theme.LingnanTypography
import cn.gdeiassistant.ui.theme.withTabularNumbers

private enum class GraduateResultState {
    Loading,
    Empty,
    Ready
}

@Composable
fun GraduateExamScreen(navController: NavHostController) {
    val context = LocalContext.current
    val backupUrl = stringResource(R.string.graduate_exam_backup_url)
    val viewModel: GraduateExamViewModel = hiltViewModel()
    val state by viewModel.state.collectAsStateWithLifecycle()

    LazyScreen(
        title = "",
        onBack = navController::popBackStack,
        contentPadding = PaddingValues(start = 20.dp, end = 20.dp, top = 4.dp, bottom = 32.dp),
        verticalArrangement = Arrangement.spacedBy(18.dp)
    ) {
        item {
            LingnanPageHeader(
                subtitle = stringResource(R.string.graduate_exam_form_title),
                title = stringResource(R.string.graduate_exam_title)
            )
        }
        if (!state.error.isNullOrBlank()) {
            item {
                StatusBanner(
                    title = stringResource(R.string.load_failed),
                    body = state.error.orEmpty(),
                    icon = Icons.Rounded.School
                )
            }
        }
        item {
            GraduateQuerySection(
                state = state,
                onNameChange = viewModel::updateName,
                onExamNumberChange = viewModel::updateExamNumber,
                onIdNumberChange = viewModel::updateIdNumber,
                onSubmit = viewModel::submit,
                onOpenBackup = {
                    context.startActivity(Intent(Intent.ACTION_VIEW, backupUrl.toUri()))
                }
            )
        }
        item {
            AnimatedContent(
                targetState = when {
                    state.isLoading -> GraduateResultState.Loading
                    state.score == null -> GraduateResultState.Empty
                    else -> GraduateResultState.Ready
                },
                label = "graduate_exam_result_state"
            ) { resultState ->
                when (resultState) {
                    GraduateResultState.Loading -> LoadingBlock()
                    GraduateResultState.Empty -> EmptyBlock()
                    GraduateResultState.Ready -> Column(verticalArrangement = Arrangement.spacedBy(18.dp)) {
                        state.score?.let { score ->
                            ScoreSummaryCard(score = score)
                            ScoreDetailSection(score = score)
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun GraduateQuerySection(
    state: GraduateExamUiState,
    onNameChange: (String) -> Unit,
    onExamNumberChange: (String) -> Unit,
    onIdNumberChange: (String) -> Unit,
    onSubmit: () -> Unit,
    onOpenBackup: () -> Unit
) {
    val fieldColors = lingnanTextFieldColors()
    Column(
        modifier = Modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        LingnanStatusTag(
            text = stringResource(
                if (state.score == null) R.string.graduate_exam_mode_idle else R.string.graduate_exam_mode_ready
            ),
            tone = if (state.score == null) LingnanTagTone.NEUTRAL else LingnanTagTone.PRIMARY
        )

        OutlinedTextField(
            value = state.query.name,
            onValueChange = onNameChange,
            label = { Text(text = stringResource(R.string.graduate_exam_name_hint)) },
            singleLine = true,
            modifier = Modifier.fillMaxWidth(),
            shape = LingnanFieldShape,
            colors = fieldColors
        )
        OutlinedTextField(
            value = state.query.examNumber,
            onValueChange = onExamNumberChange,
            label = { Text(text = stringResource(R.string.graduate_exam_exam_number_hint)) },
            singleLine = true,
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Text),
            modifier = Modifier.fillMaxWidth(),
            shape = LingnanFieldShape,
            colors = fieldColors
        )
        OutlinedTextField(
            value = state.query.idNumber,
            onValueChange = onIdNumberChange,
            label = { Text(text = stringResource(R.string.graduate_exam_id_number_hint)) },
            singleLine = true,
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Text),
            modifier = Modifier.fillMaxWidth(),
            shape = LingnanFieldShape,
            colors = fieldColors
        )
        Spacer(modifier = Modifier.height(2.dp))
        TintButton(
            text = if (state.isLoading) {
                stringResource(R.string.graduate_exam_loading_title)
            } else {
                stringResource(R.string.graduate_exam_query_action)
            },
            onClick = onSubmit,
            enabled = !state.isLoading,
            modifier = Modifier.fillMaxWidth(),
            icon = Icons.Rounded.Search
        )
        GhostButton(
            text = stringResource(R.string.graduate_exam_backup_action),
            onClick = onOpenBackup,
            icon = Icons.Rounded.OpenInBrowser,
            borderColor = MaterialTheme.colorScheme.outlineVariant,
            contentColor = MaterialTheme.colorScheme.primary,
            modifier = Modifier.fillMaxWidth()
        )
    }
}

@Composable
private fun LoadingBlock() {
    SurfaceCard(modifier = Modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            CircularProgressIndicator(modifier = Modifier.size(22.dp), strokeWidth = 2.dp)
            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(
                    text = stringResource(R.string.graduate_exam_loading_title),
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.SemiBold
                )
                Text(
                    text = stringResource(R.string.graduate_exam_loading_subtitle),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }
}

@Composable
private fun EmptyBlock() {
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .height(260.dp)
    ) {
        EmptyState(
            icon = Icons.Rounded.School,
            category = EmptyCategory.Study,
            message = stringResource(R.string.graduate_exam_empty),
            modifier = Modifier.fillMaxSize()
        )
    }
}

@Composable
private fun ScoreSummaryCard(score: GraduateExamScore) {
    Column(
        modifier = Modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        LingnanSectionTitle(title = stringResource(R.string.graduate_exam_result_title))
        SurfaceCard(
            modifier = Modifier.fillMaxWidth(),
            contentPadding = PaddingValues(horizontal = 18.dp, vertical = 16.dp)
        ) {
            Text(
                text = "${score.name} · ${stringResource(R.string.graduate_exam_exam_number_label)} ${score.examNumber}",
                style = MaterialTheme.typography.bodySmall.copy(fontSize = 13.sp).withTabularNumbers(),
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Spacer(modifier = Modifier.height(2.dp))
            Text(
                text = score.totalScore,
                style = LingnanTypography.keyNumber,
                color = MaterialTheme.colorScheme.onSurface
            )
            Spacer(modifier = Modifier.height(2.dp))
            Text(
                text = stringResource(R.string.graduate_exam_total_score_label),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

@Composable
private fun ScoreDetailSection(score: GraduateExamScore) {
    Column(
        modifier = Modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        LingnanSectionTitle(title = stringResource(R.string.graduate_exam_detail_title))
        Spacer(modifier = Modifier.height(4.dp))
        ScoreInfoRow(stringResource(R.string.graduate_exam_name_label), score.name)
        ScoreInfoRow(stringResource(R.string.graduate_exam_signup_number_label), score.signupNumber)
        ScoreInfoRow(stringResource(R.string.graduate_exam_exam_number_label), score.examNumber)
        ScoreInfoRow(stringResource(R.string.graduate_exam_politics_label), score.politicsScore)
        ScoreInfoRow(stringResource(R.string.graduate_exam_foreign_label), score.foreignLanguageScore)
        ScoreInfoRow(stringResource(R.string.graduate_exam_business_one_label), score.businessOneScore)
        ScoreInfoRow(stringResource(R.string.graduate_exam_business_two_label), score.businessTwoScore)
    }
}

@Composable
private fun ScoreInfoRow(label: String, value: String) {
    Column(modifier = Modifier.fillMaxWidth()) {
        KeyValueRow(label = label, value = value)
        HorizontalDivider(thickness = 1.dp, color = MaterialTheme.colorScheme.outlineVariant)
    }
}
