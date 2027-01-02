package cn.gdeiassistant.ui.grade

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.School
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.LastBaseline
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.NavHostController
import cn.gdeiassistant.R
import cn.gdeiassistant.model.Grade
import cn.gdeiassistant.ui.components.EmptyState
import cn.gdeiassistant.ui.components.HairlineListRow
import cn.gdeiassistant.ui.components.LazyScreen
import cn.gdeiassistant.ui.components.LingnanSectionTitle
import cn.gdeiassistant.ui.components.LingnanTextChoices
import cn.gdeiassistant.ui.components.LingnanUnderlineTabs
import cn.gdeiassistant.ui.components.ReloadForTranslation
import cn.gdeiassistant.ui.components.StatusBanner
import cn.gdeiassistant.ui.components.scenery.LingnanPageHeader
import cn.gdeiassistant.ui.navigation.Routes
import cn.gdeiassistant.ui.navigation.SchoolUnavailableScreen
import cn.gdeiassistant.ui.theme.DisplayFont
import cn.gdeiassistant.ui.theme.LingnanTypography
import cn.gdeiassistant.ui.theme.extendedColors
import cn.gdeiassistant.ui.theme.withTabularNumbers
import cn.gdeiassistant.ui.util.asString

@Composable
fun GradeScreen(navController: NavHostController) {
    val viewModel: GradeViewModel = hiltViewModel()
    ReloadForTranslation(viewModel::refresh)
    val state by viewModel.state.collectAsStateWithLifecycle()
    state.unavailableMessage?.let { return SchoolUnavailableScreen(navController, it.asString()) }

    GradeContent(
        state = state,
        onBack = navController::popBackStack,
        onRefresh = viewModel::refresh,
        onYearChange = viewModel::setYear,
        onTermChange = viewModel::setTerm,
        onOpenDetail = { grade, termLabelResId ->
            navController.currentBackStackEntry?.savedStateHandle?.set(Routes.GRADE_DETAIL_GRADE, grade)
            navController.currentBackStackEntry?.savedStateHandle?.set(Routes.GRADE_DETAIL_TERM_LABEL, termLabelResId)
            navController.navigate(Routes.GRADE_DETAIL)
        }
    )
}

private fun yearOptions() = listOf(
    0 to R.string.grade_year_one,
    1 to R.string.grade_year_two,
    2 to R.string.grade_year_three,
    3 to R.string.grade_year_four
)

@Composable
private fun GradeContent(
    state: GradeUiState,
    onBack: () -> Unit,
    onRefresh: () -> Unit,
    onYearChange: (Int) -> Unit,
    onTermChange: (GradeTerm) -> Unit,
    onOpenDetail: (Grade, Int) -> Unit
) {
    LazyScreen(
        title = "",
        onBack = onBack,
        actions = {
            IconButton(onClick = onRefresh, enabled = !state.isLoading) {
                Icon(
                    imageVector = Icons.Rounded.Refresh,
                    contentDescription = stringResource(R.string.grade_retry),
                    tint = MaterialTheme.colorScheme.primary
                )
            }
        },
        showLoadingPlaceholder = state.isLoading && state.rawResult == null,
        contentPadding = PaddingValues(start = 20.dp, end = 20.dp, bottom = 32.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        item {
            LingnanPageHeader(
                title = stringResource(R.string.grade_title)
            )
        }
        item {
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                LingnanUnderlineTabs(
                    labels = yearOptions().map { (_, label) -> stringResource(label) },
                    selectedIndex = yearOptions().indexOfFirst { it.first == state.selectedYear },
                    onSelect = { onYearChange(yearOptions()[it].first) }
                )
                LingnanTextChoices(
                    labels = GradeTerm.entries.map { stringResource(it.labelResId()) },
                    selectedIndex = state.selectedTerm.ordinal,
                    onSelect = { onTermChange(GradeTerm.entries[it]) }
                )
            }
        }
        if (state.error != null) {
            item {
                StatusBanner(
                    title = stringResource(R.string.load_failed),
                    body = state.error.asString(),
                    icon = Icons.Rounded.School
                )
            }
        }
        item {
            TermSummary(
                gpa = state.gpaFor(state.selectedTerm),
                igp = state.igpFor(state.selectedTerm),
                grades = state.selectedGrades
            )
        }
        item {
            Column {
                if (state.selectedGrades.isNotEmpty()) {
                    LingnanSectionTitle(title = stringResource(R.string.grade_summary_title, state.selectedGrades.size))
                } else if (state.error == null) {
                    EmptyState(
                        message = stringResource(
                            if (state.totalCourseCount == 0) R.string.grade_empty_hint else R.string.grade_term_empty
                        ),
                        modifier = Modifier.fillMaxWidth().height(220.dp)
                    )
                }
                state.selectedGrades.forEach { grade ->
                    GradeRow(grade = grade, onClick = { onOpenDetail(grade, state.selectedTerm.labelResId()) })
                }
            }
        }
    }
}

/** The term's GPA in large figures, with credits and the weighted score next to it. */
@Composable
private fun TermSummary(gpa: Double?, igp: Double?, grades: List<Grade>) {
    if (gpa == null && grades.isEmpty()) return
    val credits = grades.mapNotNull { it.gradeCredit?.toDoubleOrNull() }.sum()
    Row(horizontalArrangement = Arrangement.spacedBy(14.dp)) {
        Text(
            text = fmtMetric(gpa),
            modifier = Modifier.alignByBaseline(),
            style = LingnanTypography.keyNumber,
            color = MaterialTheme.colorScheme.onBackground
        )
        Column(modifier = Modifier.alignBy(LastBaseline)) {
            Text(
                text = stringResource(R.string.grade_gpa),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Text(
                text = listOfNotNull(
                    if (credits > 0.0) "${stringResource(R.string.grade_credit)} ${fmtMetric(credits)}" else null,
                    igp?.let { "${stringResource(R.string.grade_metric_igp)} ${fmtMetric(it)}" }
                ).joinToString(" \u00B7 "),
                style = MaterialTheme.typography.bodyMedium.withTabularNumbers(),
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

@Composable
private fun GradeRow(
    grade: Grade,
    onClick: () -> Unit
) {
    val metaParts = listOfNotNull(
        grade.gradeType?.takeIf { it.isNotBlank() },
        grade.gradeId?.takeIf { it.isNotBlank() },
        stringResource(
            R.string.grade_row_metric,
            grade.gradeCredit ?: "\u2014",
            grade.gradeGpa ?: "\u2014"
        )
    )
    val subtitle = metaParts.joinToString(" · ").ifBlank {
        stringResource(R.string.grade_row_meta_fallback)
    }
    val numericScore = grade.gradeScore?.toDoubleOrNull()
    val scoreColor = when {
        numericScore != null && numericScore < 60.0 -> MaterialTheme.extendedColors.warmAccent
        else -> MaterialTheme.colorScheme.onBackground
    }

    HairlineListRow(
        title = grade.gradeName ?: stringResource(R.string.grade_no_data),
        subtitle = subtitle,
        trailing = {
            Text(
                text = grade.gradeScore ?: "\u2014",
                style = MaterialTheme.typography.titleMedium.copy(
                    fontFamily = DisplayFont,
                    fontSize = 17.sp,
                    fontWeight = FontWeight.Black
                ).withTabularNumbers(),
                color = scoreColor,
                textAlign = TextAlign.End,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        },
        showChevron = false,
        showBottomDivider = true,
        onClick = onClick
    )
}

private fun fmtMetric(value: Double?): String {
    if (value == null) return "\u2014"
    return if (value % 1.0 == 0.0) value.toInt().toString()
    else String.format(java.util.Locale.US, "%.2f", value)
}

private fun GradeUiState.gpaFor(term: GradeTerm): Double? = when (term) {
    GradeTerm.FIRST -> rawResult?.firstTermGPA
    GradeTerm.SECOND -> rawResult?.secondTermGPA
}

private fun GradeUiState.igpFor(term: GradeTerm): Double? = when (term) {
    GradeTerm.FIRST -> rawResult?.firstTermIGP
    GradeTerm.SECOND -> rawResult?.secondTermIGP
}

private fun GradeTerm.labelResId(): Int = when (this) {
    GradeTerm.FIRST -> R.string.grade_term_first
    GradeTerm.SECOND -> R.string.grade_term_second
}
