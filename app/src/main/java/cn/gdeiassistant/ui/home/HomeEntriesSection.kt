package cn.gdeiassistant.ui.home

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import cn.gdeiassistant.R
import cn.gdeiassistant.ui.components.HairlineListRow
import cn.gdeiassistant.ui.components.LingnanSectionTitle

private val SearchFieldShape = RoundedCornerShape(12.dp)
private val CategoryPillShape = RoundedCornerShape(16.dp)
private val EntryIconShape = RoundedCornerShape(10.dp)

/**
 * Searchable campus entry directory adapted to mobile design v4:
 * serif 17 section heading, surface-filled search bar, v4 pill filters and hairline list rows.
 */
@Composable
fun HomeEntriesSection(
    entries: List<HomeEntry>,
    category: HomeEntryCategory,
    categoryIndex: Int,
    query: String,
    onQueryChange: (String) -> Unit,
    onCategoryChange: (Int) -> Unit,
    iconFor: (String) -> ImageVector,
    onNavigate: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    val filtered = filterHomeEntries(entries, category, query)
    val searchLabel = stringResource(R.string.home_search_label)
    val categoryLabels = listOf(
        stringResource(R.string.home_category_all),
        stringResource(R.string.home_feature_group_service),
        stringResource(R.string.home_feature_group_life)
    )

    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        LingnanSectionTitle(
            title = stringResource(R.string.home_entries_title),
            meta = stringResource(R.string.home_entries_count, filtered.size)
        )

        OutlinedTextField(
            value = query,
            onValueChange = onQueryChange,
            modifier = Modifier
                .fillMaxWidth()
                .testTag("home.search")
                .semantics { contentDescription = searchLabel },
            placeholder = {
                Text(
                    text = stringResource(R.string.home_search_placeholder),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            },
            leadingIcon = {
                Icon(
                    imageVector = Icons.Rounded.Search,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.size(20.dp)
                )
            },
            trailingIcon = {
                if (query.isNotEmpty()) {
                    IconButton(onClick = { onQueryChange("") }) {
                        Icon(
                            imageVector = Icons.Rounded.Close,
                            contentDescription = stringResource(R.string.home_search_clear),
                            tint = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            },
            singleLine = true,
            shape = SearchFieldShape,
            textStyle = MaterialTheme.typography.bodyMedium.copy(
                fontSize = 15.sp,
                color = MaterialTheme.colorScheme.onSurface
            ),
            colors = OutlinedTextFieldDefaults.colors(
                focusedBorderColor = MaterialTheme.colorScheme.primary,
                unfocusedBorderColor = MaterialTheme.colorScheme.outlineVariant,
                focusedContainerColor = MaterialTheme.colorScheme.surface,
                unfocusedContainerColor = MaterialTheme.colorScheme.surface
            )
        )

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .selectableGroup()
                .testTag("home.categories"),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            categoryLabels.forEachIndexed { index, label ->
                val selected = index == categoryIndex
                Surface(
                    modifier = Modifier
                        .testTag("home.category.$index")
                        .selectable(
                            selected = selected,
                            role = Role.Tab,
                            onClick = { onCategoryChange(index) }
                        ),
                    shape = CategoryPillShape,
                    color = if (selected) MaterialTheme.colorScheme.primary else Color.Transparent,
                    border = if (selected) null else BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                    tonalElevation = 0.dp,
                    shadowElevation = 0.dp
                ) {
                    Text(
                        text = label,
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 6.dp),
                        style = MaterialTheme.typography.labelLarge.copy(
                            fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal
                        ),
                        color = if (selected) {
                            MaterialTheme.colorScheme.onPrimary
                        } else {
                            MaterialTheme.colorScheme.onSurfaceVariant
                        },
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
        }

        if (filtered.isEmpty()) {
            Text(
                text = stringResource(R.string.home_entries_empty),
                modifier = Modifier.padding(vertical = 12.dp),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            return@Column
        }

        BoxWithConstraints(modifier = Modifier.fillMaxWidth()) {
            val columns = if (maxWidth < 600.dp) 1 else 2
            Column(verticalArrangement = Arrangement.spacedBy(16.dp)) {
                listOf(HomeEntryCategory.SERVICE, HomeEntryCategory.LIFE).forEach { group ->
                    val groupEntries = filtered.filter { it.category == group }
                    if (groupEntries.isEmpty()) return@forEach
                    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Text(
                            text = stringResource(
                                if (group == HomeEntryCategory.SERVICE) {
                                    R.string.home_feature_group_service
                                } else {
                                    R.string.home_feature_group_life
                                }
                            ),
                            modifier = Modifier.semantics { heading() },
                            style = MaterialTheme.typography.labelLarge,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        if (columns == 1) {
                            groupEntries.forEach { entry ->
                                HomeEntryRow(
                                    entry = entry,
                                    icon = iconFor(entry.route),
                                    onNavigate = onNavigate
                                )
                            }
                        } else {
                            groupEntries.chunked(columns).forEach { rowEntries ->
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(16.dp)
                                ) {
                                    rowEntries.forEach { entry ->
                                        HomeEntryRow(
                                            entry = entry,
                                            icon = iconFor(entry.route),
                                            onNavigate = onNavigate,
                                            modifier = Modifier.weight(1f)
                                        )
                                    }
                                    repeat(columns - rowEntries.size) {
                                        Spacer(modifier = Modifier.weight(1f))
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun HomeEntryRow(
    entry: HomeEntry,
    icon: ImageVector,
    onNavigate: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    HairlineListRow(
        title = entry.title,
        subtitle = entry.description,
        leading = {
            Surface(
                modifier = Modifier.size(36.dp),
                shape = EntryIconShape,
                color = MaterialTheme.colorScheme.primaryContainer,
                tonalElevation = 0.dp,
                shadowElevation = 0.dp
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(
                        imageVector = icon,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onPrimaryContainer,
                        modifier = Modifier.size(18.dp)
                    )
                }
            }
        },
        showChevron = true,
        showBottomDivider = true,
        onClick = { onNavigate(entry.route) },
        modifier = modifier.testTag("home.entry.${entry.route}")
    )
}
