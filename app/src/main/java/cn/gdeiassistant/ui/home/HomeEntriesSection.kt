package cn.gdeiassistant.ui.home

import androidx.annotation.StringRes
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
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
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import cn.gdeiassistant.R
import cn.gdeiassistant.ui.components.EmptyCategory
import cn.gdeiassistant.ui.components.EmptyState
import cn.gdeiassistant.ui.components.GhostButton
import cn.gdeiassistant.ui.components.HairlineListRow
import cn.gdeiassistant.ui.components.LingnanFieldShape
import cn.gdeiassistant.ui.components.LingnanPillShape
import cn.gdeiassistant.ui.components.LingnanSectionTitle
import cn.gdeiassistant.ui.components.lingnanTextFieldColors

private val EntryIconShape = RoundedCornerShape(10.dp)

/**
 * Searchable all-features directory in mobile design v4:
 * eyebrow + serif 17 heading, surface-filled search bar, category filter pills,
 * and three groups (学业, 生活服务, 校园社交) with hairline list rows keeping each entry's description.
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
    modifier: Modifier = Modifier,
    categories: List<HomeEntryCategory> = HomeEntryFilterCategories
) {
    val sections = groupHomeEntries(entries, category, query)
    val visibleCount = sections.sumOf { it.entries.size }
    val searchLabel = stringResource(R.string.home_search_label)
    val categoryLabels = categories.map { group ->
        stringResource(homeEntryCategoryLabelRes(group))
    }

    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(
                text = if (categories == HomeEntryFilterCategories) stringResource(R.string.home_entries_groups_eyebrow)
                else categoryLabels.drop(1).joinToString(" · "),
                style = MaterialTheme.typography.bodySmall.copy(fontSize = 13.sp, lineHeight = 18.sp),
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            LingnanSectionTitle(
                title = stringResource(R.string.home_entries_title),
                meta = stringResource(R.string.home_entries_count, visibleCount)
            )
        }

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
            shape = LingnanFieldShape,
            textStyle = MaterialTheme.typography.bodyMedium.copy(
                fontSize = 15.sp,
                color = MaterialTheme.colorScheme.onSurface
            ),
            colors = lingnanTextFieldColors()
        )

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState())
                .selectableGroup()
                .testTag("home.categories"),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            categoryLabels.forEachIndexed { index, label ->
                val selected = index == categoryIndex
                Surface(
                    modifier = Modifier
                        .heightIn(min = 34.dp)
                        .testTag("home.category.$index")
                        .selectable(
                            selected = selected,
                            role = Role.Tab,
                            onClick = { onCategoryChange(index) }
                        ),
                    shape = LingnanPillShape,
                    color = if (selected) MaterialTheme.colorScheme.primary else Color.Transparent,
                    border = if (selected) null else BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                    tonalElevation = 0.dp,
                    shadowElevation = 0.dp
                ) {
                    Box(
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 6.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = label,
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
        }

        if (sections.isEmpty()) {
            Column(
                modifier = Modifier.fillMaxWidth(),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(220.dp)
                ) {
                    EmptyState(
                        icon = Icons.Rounded.Search,
                        category = EmptyCategory.NoResults,
                        message = stringResource(R.string.home_entries_empty),
                        modifier = Modifier.fillMaxSize()
                    )
                }
                if (query.isNotBlank() || category != HomeEntryCategory.ALL) {
                    GhostButton(
                        text = stringResource(R.string.home_search_clear),
                        onClick = {
                            onQueryChange("")
                            onCategoryChange(0)
                        },
                        borderColor = MaterialTheme.colorScheme.primary,
                        contentColor = MaterialTheme.colorScheme.primary
                    )
                }
            }
            return@Column
        }

        BoxWithConstraints(modifier = Modifier.fillMaxWidth()) {
            val columns = if (maxWidth < 600.dp) 1 else 2
            Column(verticalArrangement = Arrangement.spacedBy(18.dp)) {
                sections.forEach { section ->
                    val groupTitle = stringResource(homeEntrySectionTitleRes(section.category))
                    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        LingnanSectionTitle(
                            title = groupTitle,
                            modifier = Modifier.testTag("home.group.${section.category.name.lowercase()}")
                        )
                        if (columns == 1) {
                            section.entries.forEach { entry ->
                                HomeEntryRow(
                                    entry = entry,
                                    icon = iconFor(entry.route),
                                    onNavigate = onNavigate
                                )
                            }
                        } else {
                            section.entries.chunked(columns).forEach { rowEntries ->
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

@StringRes
private fun homeEntryCategoryLabelRes(category: HomeEntryCategory): Int = when (category) {
    HomeEntryCategory.ALL -> R.string.home_category_all
    HomeEntryCategory.STUDY -> R.string.home_feature_group_study
    HomeEntryCategory.LIFE -> R.string.home_feature_group_life
    HomeEntryCategory.SOCIAL -> R.string.home_feature_group_social
}

/** Section headings: the tail section (category ALL) holds entries outside the three groups. */
@StringRes
private fun homeEntrySectionTitleRes(category: HomeEntryCategory): Int = when (category) {
    HomeEntryCategory.ALL -> R.string.home_feature_group_other
    else -> homeEntryCategoryLabelRes(category)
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
