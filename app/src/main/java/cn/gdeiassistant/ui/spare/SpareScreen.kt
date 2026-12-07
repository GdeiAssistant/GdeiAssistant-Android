package cn.gdeiassistant.ui.spare

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.animateContentSize
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.KeyboardArrowDown
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Workspaces
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.NavHostController
import cn.gdeiassistant.R
import cn.gdeiassistant.model.AppLocaleSupport
import cn.gdeiassistant.model.SpareOption
import cn.gdeiassistant.model.SpareRoomItem
import cn.gdeiassistant.model.spareClassNumberOptions
import cn.gdeiassistant.model.spareTypeOptions
import cn.gdeiassistant.model.spareWeekTypeOptions
import cn.gdeiassistant.model.spareWeekdayOptions
import cn.gdeiassistant.model.spareZoneOptions
import cn.gdeiassistant.ui.components.EmptyCategory
import cn.gdeiassistant.ui.components.EmptyState
import cn.gdeiassistant.ui.components.LazyScreen
import cn.gdeiassistant.ui.components.LingnanFieldShape
import cn.gdeiassistant.ui.components.LingnanPageHeader
import cn.gdeiassistant.ui.components.LingnanPillShape
import cn.gdeiassistant.ui.components.LingnanSectionTitle
import cn.gdeiassistant.ui.components.RoomSeal
import cn.gdeiassistant.ui.components.StatusBanner
import cn.gdeiassistant.ui.components.TintButton
import cn.gdeiassistant.ui.components.lingnanTextFieldColors
import cn.gdeiassistant.ui.theme.withTabularNumbers

private enum class SpareResultState {
    Loading,
    Empty,
    Ready
}

@Composable
fun SpareScreen(navController: NavHostController) {
    val viewModel: SpareViewModel = hiltViewModel()
    val state by viewModel.state.collectAsStateWithLifecycle()
    val query = state.query
    val locale = AppLocaleSupport.normalizeLocale(
        LocalConfiguration.current.locales.get(0)?.toLanguageTag()
    )
    val zoneOptions = remember(locale) { spareZoneOptions(locale) }
    val weekdayOptions = remember(locale) { spareWeekdayOptions(locale) }
    val typeOptions = remember(locale) { spareTypeOptions(locale) }
    val weekTypeOptions = remember(locale) { spareWeekTypeOptions(locale) }
    val classNumberOptions = remember(locale) { spareClassNumberOptions(locale) }
    val fieldColors = lingnanTextFieldColors()

    LazyScreen(
        title = "",
        onBack = navController::popBackStack,
        contentPadding = PaddingValues(start = 20.dp, end = 20.dp, top = 4.dp, bottom = 32.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        item {
            LingnanPageHeader(
                subtitle = stringResource(R.string.spare_subtitle),
                title = stringResource(R.string.spare_title)
            )
        }
        item {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .animateContentSize(),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    SpareFilterChip(
                        title = stringResource(R.string.spare_zone_label),
                        value = zoneOptions.labelFor(query.zone),
                        options = zoneOptions,
                        onSelect = viewModel::updateZone,
                        modifier = Modifier.weight(1f)
                    )
                    SpareFilterChip(
                        title = stringResource(R.string.spare_weekday_label),
                        value = weekdayOptions.labelFor(state.selectedWeekday),
                        options = weekdayOptions,
                        onSelect = viewModel::updateWeekday,
                        modifier = Modifier.weight(1f)
                    )
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    SpareFilterChip(
                        title = stringResource(R.string.spare_class_number_label),
                        value = classNumberOptions.labelFor(query.classNumber),
                        options = classNumberOptions,
                        onSelect = viewModel::updateClassNumber,
                        modifier = Modifier.weight(1f)
                    )
                    SpareFilterChip(
                        title = stringResource(R.string.spare_week_type_label),
                        value = weekTypeOptions.labelFor(query.weekType),
                        options = weekTypeOptions,
                        onSelect = viewModel::updateWeekType,
                        modifier = Modifier.weight(1f)
                    )
                }

                SpareFilterChip(
                    title = stringResource(R.string.spare_type_label),
                    value = typeOptions.labelFor(query.type),
                    options = typeOptions,
                    onSelect = viewModel::updateType,
                    modifier = Modifier.fillMaxWidth()
                )

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    OutlinedTextField(
                        value = query.minSeating?.toString().orEmpty(),
                        onValueChange = viewModel::updateMinSeating,
                        modifier = Modifier.weight(1f),
                        shape = LingnanFieldShape,
                        colors = fieldColors,
                        label = { Text(text = stringResource(R.string.spare_min_seating_label)) },
                        placeholder = { Text(text = stringResource(R.string.spare_optional_hint)) },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number)
                    )
                    OutlinedTextField(
                        value = query.maxSeating?.toString().orEmpty(),
                        onValueChange = viewModel::updateMaxSeating,
                        modifier = Modifier.weight(1f),
                        shape = LingnanFieldShape,
                        colors = fieldColors,
                        label = { Text(text = stringResource(R.string.spare_max_seating_label)) },
                        placeholder = { Text(text = stringResource(R.string.spare_optional_hint)) },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number)
                    )
                }

                Text(
                    text = listOf(
                        "${stringResource(R.string.spare_metric_zone)} ${zoneOptions.labelFor(query.zone)}",
                        "${stringResource(R.string.spare_metric_time)} ${classNumberOptions.labelFor(query.classNumber)}",
                        "${stringResource(R.string.spare_metric_results)} ${state.items.size}"
                    ).joinToString(" · "),
                    style = MaterialTheme.typography.bodySmall.withTabularNumbers(),
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )

                Spacer(modifier = Modifier.height(2.dp))

                TintButton(
                    text = stringResource(R.string.spare_query_action),
                    onClick = viewModel::submitQuery,
                    enabled = !state.isLoading,
                    icon = Icons.Rounded.Search,
                    modifier = Modifier.fillMaxWidth()
                )
            }
        }

        if (!state.error.isNullOrBlank()) {
            item {
                StatusBanner(
                    title = stringResource(R.string.load_failed),
                    body = state.error.orEmpty(),
                    icon = Icons.Rounded.Workspaces,
                    tint = MaterialTheme.colorScheme.error
                )
            }
        }

        item {
            AnimatedContent(
                targetState = when {
                    state.isLoading -> SpareResultState.Loading
                    state.items.isEmpty() -> SpareResultState.Empty
                    else -> SpareResultState.Ready
                },
                label = "spareResultState"
            ) { resultState ->
                when (resultState) {
                    SpareResultState.Loading -> {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(200.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            CircularProgressIndicator()
                        }
                    }

                    SpareResultState.Empty -> {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(260.dp)
                        ) {
                            EmptyState(
                                icon = Icons.Rounded.Workspaces,
                                category = EmptyCategory.Study,
                                message = stringResource(R.string.spare_empty),
                                modifier = Modifier.fillMaxSize()
                            )
                        }
                    }

                    SpareResultState.Ready -> {
                        Column(
                            modifier = Modifier.fillMaxWidth(),
                            verticalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            LingnanSectionTitle(
                                title = stringResource(R.string.spare_result_count_badge, state.items.size),
                                meta = "${zoneOptions.labelFor(query.zone)} · ${typeOptions.labelFor(query.type)}"
                            )
                            Text(
                                text = stringResource(R.string.spare_result_subtitle),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Spacer(modifier = Modifier.height(4.dp))
                            state.items.forEach { item ->
                                SpareRoomRow(item = item)
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun SpareFilterChip(
    title: String,
    value: String,
    options: List<SpareOption>,
    onSelect: (Int) -> Unit,
    modifier: Modifier = Modifier
) {
    var expanded by remember { mutableStateOf(false) }

    Box(modifier = modifier) {
        Surface(
            onClick = { expanded = true },
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 40.dp),
            shape = LingnanPillShape,
            color = MaterialTheme.colorScheme.surface,
            tonalElevation = 0.dp,
            shadowElevation = 0.dp
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 12.dp, vertical = 8.dp),
                horizontalArrangement = Arrangement.spacedBy(4.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "$title · $value",
                    style = MaterialTheme.typography.bodySmall.copy(fontSize = 13.sp),
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f)
                )
                Icon(
                    imageVector = Icons.Rounded.KeyboardArrowDown,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.size(16.dp)
                )
            }
        }

        DropdownMenu(
            expanded = expanded,
            onDismissRequest = { expanded = false }
        ) {
            options.forEach { option ->
                DropdownMenuItem(
                    text = { Text(text = option.label) },
                    onClick = {
                        onSelect(option.value)
                        expanded = false
                    }
                )
            }
        }
    }
}

@Composable
private fun SpareRoomRow(item: SpareRoomItem) {
    val metaLine = listOf(item.zoneName, item.roomType)
        .map(String::trim)
        .filter(String::isNotEmpty)
        .joinToString(" · ")
    val sectionSummary = "${stringResource(R.string.spare_room_section_label)} ${item.sectionText}"
    val seatingSummary = listOf(
        "${stringResource(R.string.spare_room_seating_label)} ${item.classSeating}",
        stringResource(R.string.spare_room_exam_seating, item.examSeating)
    ).joinToString(" · ")

    Column(modifier = Modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 52.dp)
                .padding(vertical = 11.dp),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            verticalAlignment = Alignment.Top
        ) {
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(3.dp)
            ) {
                Text(
                    text = item.roomName,
                    style = MaterialTheme.typography.bodyMedium.copy(
                        fontSize = 15.sp,
                        lineHeight = 21.sp,
                        fontWeight = FontWeight.Medium
                    ),
                    color = MaterialTheme.colorScheme.onSurface
                )
                if (metaLine.isNotEmpty()) {
                    Text(
                        text = metaLine,
                        style = MaterialTheme.typography.bodySmall.copy(
                            fontSize = 13.sp,
                            lineHeight = 18.sp
                        ),
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                Text(
                    text = sectionSummary,
                    style = MaterialTheme.typography.bodySmall.copy(
                        fontSize = 13.sp,
                        lineHeight = 18.sp
                    ).withTabularNumbers(),
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Text(
                    text = seatingSummary,
                    style = MaterialTheme.typography.bodySmall.copy(
                        fontSize = 13.sp,
                        lineHeight = 18.sp
                    ).withTabularNumbers(),
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            Column(
                horizontalAlignment = Alignment.End,
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                Text(
                    text = stringResource(R.string.spare_room_status_free),
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.primary
                )
                if (item.roomNumber.isNotBlank()) {
                    RoomSeal(code = item.roomNumber)
                }
            }
        }
        HorizontalDivider(
            thickness = 1.dp,
            color = MaterialTheme.colorScheme.outlineVariant
        )
    }
}

private fun List<SpareOption>.labelFor(value: Int): String {
    return firstOrNull { it.value == value }?.label ?: firstOrNull()?.label.orEmpty()
}
