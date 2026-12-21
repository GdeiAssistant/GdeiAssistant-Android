package cn.gdeiassistant.ui.grade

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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.School
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontFamily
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
import cn.gdeiassistant.ui.components.EmptyCategory
import cn.gdeiassistant.ui.components.EmptyState
import cn.gdeiassistant.ui.components.HairlineListRow
import cn.gdeiassistant.ui.components.LazyScreen
import cn.gdeiassistant.ui.navigation.SchoolUnavailableScreen
import cn.gdeiassistant.ui.components.LingnanPageHeader
import cn.gdeiassistant.ui.components.LingnanPillChip
import cn.gdeiassistant.ui.components.LingnanSectionTitle
import cn.gdeiassistant.ui.components.StatusBanner
import cn.gdeiassistant.ui.components.SurfaceCard
import cn.gdeiassistant.ui.navigation.Routes
import cn.gdeiassistant.ui.theme.LingnanTypography
import cn.gdeiassistant.ui.theme.extendedColors
import cn.gdeiassistant.ui.theme.withTabularNumbers
import cn.gdeiassistant.ui.util.asString

@Composable
fun GradeScreen(navController: NavHostController) {
    val viewModel: GradeViewModel = hiltViewModel()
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
    val selectedYearLabelRes = yearOptions().firstOrNull { it.first == state.selectedYear }?.second
        ?: R.string.grade_year_one
    val firstGradeYear = state.selectedGrades.firstOrNull()?.gradeYear?.takeIf { it.isNotBlank() }
        ?: state.firstTermGrades.firstOrNull()?.gradeYear?.takeIf { it.isNotBlank() }
        ?: state.secondTermGrades.firstOrNull()?.gradeYear?.takeIf { it.isNotBlank() }
    val headerSubtitle = listOfNotNull(
        firstGradeYear,
        stringResource(selectedYearLabelRes)
    ).joinToString(" · ")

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
        contentPadding = PaddingValues(start = 20.dp, end = 20.dp, top = 4.dp, bottom = 32.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        item {
            LingnanPageHeader(
                subtitle = headerSubtitle,
                title = stringResource(R.string.grade_title)
            )
        }
        item {
            GradeFilterBar(
                selectedYear = state.selectedYear,
                selectedTerm = state.selectedTerm,
                totalCourseCount = state.totalCourseCount,
                onYearChange = onYearChange,
                onTermChange = onTermChange
            )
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
            AnimatedContent(targetState = state.selectedTerm, label = "grade_term_snapshot") { selectedTerm ->
                TermSnapshotCard(
                    yearLabelRes = selectedYearLabelRes,
                    term = selectedTerm,
                    gpa = fmtMetric(state.gpaFor(selectedTerm)),
                    igp = fmtMetric(state.igpFor(selectedTerm)),
                    grades = state.gradesFor(selectedTerm)
                )
            }
        }
        item {
            AnimatedContent(targetState = state.selectedTerm, label = "grade_term_list") { selectedTerm ->
                GradeListSection(
                    term = selectedTerm,
                    grades = state.gradesFor(selectedTerm),
                    onOpenDetail = { onOpenDetail(it, selectedTerm.labelResId()) }
                )
            }
        }
        if (state.totalCourseCount == 0 && state.error == null) {
            item {
                Box(modifier = Modifier.fillMaxWidth().height(260.dp)) {
                    EmptyState(
                        icon = Icons.Rounded.School,
                        category = EmptyCategory.Study,
                        message = stringResource(R.string.grade_empty_hint),
                        modifier = Modifier.fillMaxSize()
                    )
                }
            }
        }
    }
}

@Composable
private fun GradeFilterBar(
    selectedYear: Int,
    selectedTerm: GradeTerm,
    totalCourseCount: Int,
    onYearChange: (Int) -> Unit,
    onTermChange: (GradeTerm) -> Unit
) {
    Column(
        modifier = Modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = stringResource(R.string.grade_selector_year),
                style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            LazyRow(
                modifier = Modifier.weight(1f),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                items(yearOptions()) { (year, labelRes) ->
                    LingnanPillChip(
                        text = stringResource(labelRes),
                        selected = year == selectedYear,
                        onClick = { onYearChange(year) }
                    )
                }
            }
        }
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = stringResource(R.string.grade_selector_term),
                style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                LingnanPillChip(
                    text = stringResource(R.string.grade_term_first),
                    selected = selectedTerm == GradeTerm.FIRST,
                    onClick = { onTermChange(GradeTerm.FIRST) }
                )
                LingnanPillChip(
                    text = stringResource(R.string.grade_term_second),
                    selected = selectedTerm == GradeTerm.SECOND,
                    onClick = { onTermChange(GradeTerm.SECOND) }
                )
            }
        }
        Text(
            text = stringResource(R.string.grade_filter_hint, totalCourseCount),
            style = MaterialTheme.typography.bodySmall.withTabularNumbers(),
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}

@Composable
private fun TermSnapshotCard(
    yearLabelRes: Int,
    term: GradeTerm,
    gpa: String,
    igp: String,
    grades: List<Grade>
) {
    val totalCredits = grades.mapNotNull { it.gradeCredit?.toDoubleOrNull() }.sum()
    val creditSummary = if (grades.isNotEmpty() && totalCredits > 0.0) {
        "${stringResource(R.string.grade_credit)} ${fmtMetric(totalCredits)}"
    } else {
        null
    }
    val metaLine = listOfNotNull(
        creditSummary,
        "${stringResource(R.string.grade_metric_igp)} $igp",
        stringResource(R.string.grade_summary_title, grades.size)
    ).joinToString(" · ")

    SurfaceCard(
        modifier = Modifier.fillMaxWidth(),
        contentPadding = PaddingValues(horizontal = 18.dp, vertical = 16.dp)
    ) {
        Text(
            text = "${stringResource(yearLabelRes)} · ${stringResource(term.labelResId())} · ${stringResource(R.string.grade_gpa)}",
            style = MaterialTheme.typography.bodySmall.copy(fontSize = 13.sp),
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Spacer(modifier = Modifier.height(4.dp))
        Text(
            text = gpa,
            style = LingnanTypography.keyNumber,
            color = MaterialTheme.colorScheme.onSurface
        )
        Spacer(modifier = Modifier.height(4.dp))
        Text(
            text = metaLine,
            style = MaterialTheme.typography.bodyMedium.copy(fontSize = 13.5.sp).withTabularNumbers(),
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Spacer(modifier = Modifier.height(4.dp))
        Text(
            text = if (grades.isEmpty()) {
                stringResource(R.string.grade_term_empty)
            } else {
                stringResource(R.string.grade_summary_subtitle)
            },
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}

@Composable
private fun GradeListSection(
    term: GradeTerm,
    grades: List<Grade>,
    onOpenDetail: (Grade) -> Unit
) {
    Column(
        modifier = Modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        LingnanSectionTitle(
            title = stringResource(R.string.grade_list_title, stringResource(term.labelResId())),
            meta = stringResource(R.string.grade_summary_title, grades.size)
        )
        Text(
            text = stringResource(R.string.grade_list_subtitle),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Spacer(modifier = Modifier.height(4.dp))
        if (grades.isEmpty()) {
            Text(
                text = stringResource(R.string.grade_term_empty),
                modifier = Modifier.padding(vertical = 12.dp),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        } else {
            grades.forEach { grade ->
                GradeRow(
                    grade = grade,
                    onClick = { onOpenDetail(grade) }
                )
            }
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
                    fontFamily = FontFamily.Serif,
                    fontSize = 17.sp,
                    fontWeight = FontWeight.SemiBold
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

private fun GradeUiState.gradesFor(term: GradeTerm): List<Grade> = when (term) {
    GradeTerm.FIRST -> firstTermGrades
    GradeTerm.SECOND -> secondTermGrades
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
