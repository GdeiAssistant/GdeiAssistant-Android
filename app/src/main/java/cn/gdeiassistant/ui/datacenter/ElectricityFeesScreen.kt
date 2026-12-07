package cn.gdeiassistant.ui.datacenter

import androidx.compose.animation.AnimatedContent
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Bolt
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.NavHostController
import cn.gdeiassistant.R
import cn.gdeiassistant.model.ElectricityBill
import cn.gdeiassistant.ui.components.EmptyCategory
import cn.gdeiassistant.ui.components.EmptyState
import cn.gdeiassistant.ui.components.LazyScreen
import cn.gdeiassistant.ui.components.LingnanFieldShape
import cn.gdeiassistant.ui.components.LingnanInfoRow
import cn.gdeiassistant.ui.components.LingnanPageHeader
import cn.gdeiassistant.ui.components.LingnanPillChip
import cn.gdeiassistant.ui.components.LingnanSectionTitle
import cn.gdeiassistant.ui.components.StatusBanner
import cn.gdeiassistant.ui.components.SurfaceCard
import cn.gdeiassistant.ui.components.TintButton
import cn.gdeiassistant.ui.components.lingnanTextFieldColors
import cn.gdeiassistant.ui.theme.LingnanTypography
import cn.gdeiassistant.ui.theme.withTabularNumbers

@Composable
fun ElectricityFeesScreen(navController: NavHostController) {
    val viewModel: ElectricityFeesViewModel = hiltViewModel()
    val state by viewModel.state.collectAsStateWithLifecycle()

    LazyScreen(
        title = "",
        onBack = navController::popBackStack,
        actions = {
            IconButton(onClick = viewModel::submit, enabled = !state.isLoading) {
                Icon(
                    imageVector = Icons.Rounded.Refresh,
                    contentDescription = stringResource(R.string.electricity_query_action),
                    tint = MaterialTheme.colorScheme.primary
                )
            }
        },
        contentPadding = PaddingValues(start = 20.dp, end = 20.dp, top = 4.dp, bottom = 32.dp),
        verticalArrangement = Arrangement.spacedBy(18.dp)
    ) {
        item {
            LingnanPageHeader(
                subtitle = stringResource(R.string.electricity_subtitle_short),
                title = stringResource(R.string.electricity_title)
            )
        }
        item {
            QueryFormSection(
                state = state,
                onYearSelect = viewModel::updateYear,
                onNameChange = viewModel::updateName,
                onStudentNumberChange = viewModel::updateStudentNumber,
                onSubmit = viewModel::submit
            )
        }
        if (!state.error.isNullOrBlank()) {
            item {
                StatusBanner(
                    title = stringResource(R.string.load_failed),
                    body = state.error.orEmpty(),
                    icon = Icons.Rounded.Bolt
                )
            }
        }
        item {
            AnimatedContent(
                targetState = Pair(state.isLoading, state.bill != null),
                label = "electricity-result"
            ) { (isLoading, hasBill) ->
                when {
                    isLoading -> ElectricityLoadingCard()
                    hasBill -> {
                        val bill = requireNotNull(state.bill)
                        Column(verticalArrangement = Arrangement.spacedBy(18.dp)) {
                            ElectricitySummaryCard(bill = bill)
                            ElectricityDetailSection(bill = bill)
                        }
                    }
                    else -> ElectricityEmptyBlock()
                }
            }
        }
    }
}

@Composable
private fun QueryFormSection(
    state: ElectricityFeesUiState,
    onYearSelect: (Int) -> Unit,
    onNameChange: (String) -> Unit,
    onStudentNumberChange: (String) -> Unit,
    onSubmit: () -> Unit
) {
    val fieldColors = lingnanTextFieldColors()

    Column(
        modifier = Modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        LingnanSectionTitle(
            title = stringResource(R.string.electricity_form_title),
            meta = "${stringResource(R.string.electricity_metric_year)} ${state.query.year}"
        )
        Text(
            text = stringResource(R.string.electricity_subtitle),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Text(
            text = stringResource(R.string.electricity_form_hint),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        YearRow(
            years = state.availableYears,
            selectedYear = state.query.year,
            onSelect = onYearSelect
        )
        OutlinedTextField(
            value = state.query.name,
            onValueChange = onNameChange,
            label = { Text(stringResource(R.string.electricity_name_hint)) },
            singleLine = true,
            shape = LingnanFieldShape,
            colors = fieldColors,
            keyboardOptions = KeyboardOptions(imeAction = ImeAction.Next),
            modifier = Modifier.fillMaxWidth()
        )
        OutlinedTextField(
            value = state.query.studentNumber,
            onValueChange = onStudentNumberChange,
            label = { Text(stringResource(R.string.electricity_student_number_hint)) },
            singleLine = true,
            shape = LingnanFieldShape,
            colors = fieldColors,
            keyboardOptions = KeyboardOptions(
                keyboardType = KeyboardType.Number,
                imeAction = ImeAction.Done
            ),
            keyboardActions = KeyboardActions(
                onDone = {
                    if (!state.isLoading) {
                        onSubmit()
                    }
                }
            ),
            modifier = Modifier.fillMaxWidth()
        )
        TintButton(
            text = stringResource(R.string.electricity_query_action),
            onClick = onSubmit,
            enabled = !state.isLoading,
            modifier = Modifier.fillMaxWidth()
        )
    }
}

@Composable
private fun YearRow(
    years: List<Int>,
    selectedYear: Int,
    onSelect: (Int) -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .horizontalScroll(rememberScrollState()),
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        years.forEach { year ->
            LingnanPillChip(
                text = year.toString(),
                selected = selectedYear == year,
                onClick = { onSelect(year) },
                surfaceUnselected = true
            )
        }
    }
}

@Composable
private fun ElectricitySummaryCard(bill: ElectricityBill) {
    val dormLabel = listOf(bill.buildingNumber, bill.roomNumber)
        .filter { it.isNotBlank() }
        .joinToString(" ")
    val eyebrow = listOfNotNull(
        dormLabel.takeIf { it.isNotBlank() },
        stringResource(R.string.electricity_total_bill_label)
    ).joinToString(" · ")

    Column(
        modifier = Modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        LingnanSectionTitle(title = stringResource(R.string.electricity_result_title))
        SurfaceCard(
            modifier = Modifier.fillMaxWidth(),
            contentPadding = PaddingValues(horizontal = 18.dp, vertical = 16.dp)
        ) {
            Text(
                text = eyebrow,
                style = MaterialTheme.typography.bodySmall.copy(fontSize = 13.sp),
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Spacer(modifier = Modifier.height(2.dp))
            Text(
                text = bill.totalElectricBill,
                style = LingnanTypography.keyNumber,
                color = MaterialTheme.colorScheme.onSurface
            )
            Spacer(modifier = Modifier.height(4.dp))
            Text(
                text = "${stringResource(R.string.electricity_average_bill_label)} ${bill.averageElectricBill} · ${stringResource(R.string.electricity_metric_year)} ${bill.year}",
                style = MaterialTheme.typography.bodyMedium.copy(fontSize = 13.5.sp).withTabularNumbers(),
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

@Composable
private fun ElectricityDetailSection(bill: ElectricityBill) {
    Column(modifier = Modifier.fillMaxWidth()) {
        LingnanSectionTitle(title = stringResource(R.string.electricity_detail_title))
        Spacer(modifier = Modifier.height(4.dp))
        LingnanInfoRow(stringResource(R.string.electricity_year_label), bill.year.toString())
        LingnanInfoRow(stringResource(R.string.electricity_dorm_label), "${bill.buildingNumber} ${bill.roomNumber}".trim())
        LingnanInfoRow(stringResource(R.string.electricity_people_label), bill.peopleNumber)
        LingnanInfoRow(stringResource(R.string.electricity_department_label), bill.department)
        LingnanInfoRow(stringResource(R.string.electricity_used_label), bill.usedElectricAmount)
        LingnanInfoRow(stringResource(R.string.electricity_free_label), bill.freeElectricAmount)
        LingnanInfoRow(stringResource(R.string.electricity_fee_based_label), bill.feeBasedElectricAmount)
        LingnanInfoRow(stringResource(R.string.electricity_price_label), bill.electricPrice)
    }
}

@Composable
private fun ElectricityLoadingCard() {
    SurfaceCard(modifier = Modifier.fillMaxWidth()) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(160.dp),
            contentAlignment = Alignment.Center
        ) {
            CircularProgressIndicator()
        }
    }
}

@Composable
private fun ElectricityEmptyBlock() {
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .height(240.dp)
    ) {
        EmptyState(
            icon = Icons.Rounded.Bolt,
            category = EmptyCategory.Life,
            message = stringResource(R.string.electricity_empty),
            modifier = Modifier.fillMaxSize()
        )
    }
}
