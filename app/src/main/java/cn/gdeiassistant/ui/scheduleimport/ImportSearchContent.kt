package cn.gdeiassistant.ui.scheduleimport

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.School
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.unit.dp
import cn.gdeiassistant.R
import cn.gdeiassistant.scheduleimport.ImportProblem
import cn.gdeiassistant.scheduleimport.School
import cn.gdeiassistant.ui.components.EmptyCategory
import cn.gdeiassistant.ui.components.EmptyState
import cn.gdeiassistant.ui.components.HairlineListRow
import cn.gdeiassistant.ui.components.LazyScreen
import cn.gdeiassistant.ui.components.LingnanPageHeader
import cn.gdeiassistant.ui.components.TradeErrorState
import cn.gdeiassistant.ui.components.TradeRetryBanner
import cn.gdeiassistant.ui.components.lingnanTextFieldColors

/** School search. [openingId] marks the row being opened; [openFailed] shows a retry for it. */
@Composable
fun ImportSearchContent(
    step: ImportStep,
    query: String,
    results: List<School>,
    problem: ImportProblem?,
    openingId: String?,
    onQueryChange: (String) -> Unit,
    onOpen: (School) -> Unit,
    onRetryIndex: () -> Unit,
    onRetryOpen: () -> Unit,
    onBack: () -> Unit,
) {
    val sections = remember(results) { groupSchools(results) }
    val opening = step == ImportStep.OPENING
    LazyScreen(
        title = "",
        onBack = onBack,
        contentPadding = PaddingValues(start = 20.dp, end = 20.dp, top = 4.dp, bottom = 32.dp),
        verticalArrangement = Arrangement.spacedBy(0.dp)
    ) {
        item {
            LingnanPageHeader(
                subtitle = stringResource(R.string.schedule_import_search_subtitle),
                title = stringResource(R.string.schedule_import_title)
            )
        }
        item {
            SchoolSearchField(
                query = query,
                enabled = !opening,
                onQueryChange = onQueryChange,
                modifier = Modifier.padding(top = 12.dp, bottom = 8.dp)
            )
        }
        if (opening) {
            item { LinearProgressIndicator(modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp)) }
        }
        when {
            step == ImportStep.LOADING -> item { IndexLoadingRow() }
            step == ImportStep.INDEX_ERROR -> item {
                TradeErrorState(
                    message = stringResource(
                        if (problem == ImportProblem.VERIFICATION) R.string.schedule_import_error_verification_body
                        else R.string.schedule_import_error_network_body
                    ),
                    retryLabel = stringResource(R.string.schedule_import_retry),
                    onRetry = onRetryIndex,
                    icon = Icons.Rounded.School,
                    modifier = Modifier.padding(top = 24.dp)
                )
            }
            results.isEmpty() -> item {
                Box(modifier = Modifier.fillMaxWidth().height(300.dp)) {
                    EmptyState(
                        icon = Icons.Rounded.Search,
                        category = EmptyCategory.NoResults,
                        message = stringResource(R.string.schedule_import_empty_title),
                        supporting = stringResource(R.string.schedule_import_empty_body)
                    )
                }
            }
            else -> {
                if (problem != null) {
                    item {
                        TradeRetryBanner(
                            message = stringResource(
                                if (problem == ImportProblem.VERIFICATION) R.string.schedule_import_error_verification_body
                                else R.string.schedule_import_open_failed
                            ),
                            retryLabel = stringResource(R.string.schedule_import_retry),
                            onRetry = onRetryOpen,
                            modifier = Modifier.padding(vertical = 8.dp)
                        )
                    }
                }
                item {
                    Text(
                        text = stringResource(R.string.schedule_import_school_count, results.size),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(vertical = 4.dp)
                    )
                }
                sections.forEach { section ->
                    item(key = "letter:${section.letter}") {
                        Text(
                            text = section.letter,
                            style = MaterialTheme.typography.labelLarge,
                            color = MaterialTheme.colorScheme.primary,
                            modifier = Modifier
                                .padding(top = 16.dp, bottom = 2.dp)
                                .semantics { heading() }
                        )
                    }
                    items(section.schools, key = { "school:${it.id}" }) { school ->
                        HairlineListRow(
                            title = school.name,
                            enabled = !opening,
                            trailing = if (opening && school.id == openingId) {
                                { CircularProgressIndicator(modifier = Modifier.size(18.dp), strokeWidth = 2.dp) }
                            } else {
                                null
                            },
                            onClick = { onOpen(school) }
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun SchoolSearchField(
    query: String,
    enabled: Boolean,
    onQueryChange: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    val focusManager = LocalFocusManager.current
    OutlinedTextField(
        value = query,
        onValueChange = onQueryChange,
        modifier = modifier.fillMaxWidth(),
        enabled = enabled,
        singleLine = true,
        placeholder = { Text(stringResource(R.string.schedule_import_search_hint)) },
        leadingIcon = { Icon(Icons.Rounded.Search, contentDescription = null) },
        trailingIcon = if (query.isNotEmpty()) {
            {
                IconButton(onClick = { onQueryChange("") }, enabled = enabled) {
                    Icon(Icons.Rounded.Close, contentDescription = stringResource(R.string.schedule_import_search_clear))
                }
            }
        } else {
            null
        },
        shape = MaterialTheme.shapes.medium,
        colors = lingnanTextFieldColors(),
        keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
        keyboardActions = KeyboardActions(onSearch = { focusManager.clearFocus() })
    )
}

@Composable
private fun IndexLoadingRow() {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 32.dp),
        horizontalArrangement = Arrangement.spacedBy(12.dp, Alignment.CenterHorizontally),
        verticalAlignment = Alignment.CenterVertically
    ) {
        CircularProgressIndicator(modifier = Modifier.size(20.dp), strokeWidth = 2.dp)
        Text(
            text = stringResource(R.string.schedule_import_loading),
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}
