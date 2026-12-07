package cn.gdeiassistant.ui.grade

import androidx.annotation.StringRes
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.navigation.NavHostController
import cn.gdeiassistant.R
import cn.gdeiassistant.model.Grade
import cn.gdeiassistant.ui.components.KeyValueRow
import cn.gdeiassistant.ui.components.LazyScreen
import cn.gdeiassistant.ui.components.LingnanPageHeader
import cn.gdeiassistant.ui.components.LingnanSectionTitle
import cn.gdeiassistant.ui.components.LingnanStatusTag
import cn.gdeiassistant.ui.components.LingnanTagTone
import cn.gdeiassistant.ui.components.SurfaceCard
import cn.gdeiassistant.ui.theme.LingnanTypography
import cn.gdeiassistant.ui.theme.extendedColors
import cn.gdeiassistant.ui.theme.withTabularNumbers

data class GradeDetailArgs(val grade: Grade, @StringRes val termLabelResId: Int)

@Composable
fun GradeDetailScreen(navController: NavHostController, args: GradeDetailArgs?) {
    GradeDetailContent(args = args, onBack = navController::popBackStack)
}

@Composable
private fun GradeDetailContent(args: GradeDetailArgs?, onBack: () -> Unit) {
    val grade = args?.grade
    val termLabelResId = args?.termLabelResId
    val scoreText = grade?.gradeScore?.takeIf { it.isNotBlank() } ?: "\u2014"
    val gpaText = grade?.gradeGpa?.takeIf { it.isNotBlank() } ?: "\u2014"
    val creditText = grade?.gradeCredit?.takeIf { it.isNotBlank() } ?: "\u2014"
    val numericScore = grade?.gradeScore?.toDoubleOrNull()
    val scoreColor = when {
        numericScore != null && numericScore < 60.0 -> MaterialTheme.extendedColors.warmAccent
        else -> MaterialTheme.colorScheme.onSurface
    }
    val termText = grade?.gradeTerm?.takeIf { it.isNotBlank() }
        ?: termLabelResId?.let { stringResource(it) }
        ?: stringResource(R.string.grade_term_first)
    val yearText = grade?.gradeYear?.takeIf { it.isNotBlank() }
        ?: stringResource(R.string.grade_detail_year_placeholder)

    LazyScreen(
        title = "",
        onBack = onBack,
        contentPadding = PaddingValues(start = 20.dp, end = 20.dp, top = 4.dp, bottom = 32.dp),
        verticalArrangement = Arrangement.spacedBy(18.dp)
    ) {
        item {
            LingnanPageHeader(
                subtitle = "$yearText · $termText",
                title = grade?.gradeName?.takeIf { it.isNotBlank() } ?: stringResource(R.string.grade_detail_title)
            )
        }
        item {
            SurfaceCard(
                modifier = Modifier.fillMaxWidth(),
                contentPadding = PaddingValues(horizontal = 18.dp, vertical = 16.dp)
            ) {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    LingnanStatusTag(text = termText, tone = LingnanTagTone.PRIMARY)
                    LingnanStatusTag(
                        text = grade?.gradeType?.takeIf { it.isNotBlank() }
                            ?: stringResource(R.string.grade_row_meta_fallback),
                        tone = LingnanTagTone.NEUTRAL
                    )
                }
                Spacer(modifier = Modifier.height(12.dp))
                Text(
                    text = stringResource(R.string.grade_detail_score_label),
                    style = MaterialTheme.typography.bodySmall.copy(fontSize = 13.sp),
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Text(
                    text = scoreText,
                    style = LingnanTypography.keyNumber,
                    color = scoreColor
                )
                Spacer(modifier = Modifier.height(6.dp))
                Text(
                    text = "${stringResource(R.string.grade_credit)} $creditText · ${stringResource(R.string.grade_gpa)} $gpaText",
                    style = MaterialTheme.typography.bodyMedium.withTabularNumbers(),
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
        item {
            Column(
                modifier = Modifier.fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                LingnanSectionTitle(title = stringResource(R.string.grade_detail_course_info))
                Spacer(modifier = Modifier.height(4.dp))
                DetailHairlineRow(stringResource(R.string.grade_course_id), grade?.gradeId ?: "\u2014")
                DetailHairlineRow(stringResource(R.string.grade_course_type), grade?.gradeType ?: "\u2014")
                DetailHairlineRow(stringResource(R.string.grade_credit), creditText)
                DetailHairlineRow(stringResource(R.string.grade_gpa), gpaText)
                DetailHairlineRow(stringResource(R.string.grade_detail_year), grade?.gradeYear ?: "\u2014")
                DetailHairlineRow(stringResource(R.string.grade_detail_term), termText)
            }
        }
    }
}

@Composable
private fun DetailHairlineRow(label: String, value: String) {
    Column(modifier = Modifier.fillMaxWidth()) {
        KeyValueRow(label = label, value = value)
        HorizontalDivider(thickness = 1.dp, color = MaterialTheme.colorScheme.outlineVariant)
    }
}
