package cn.gdeiassistant.ui.scheduleimport

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.ErrorOutline
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import cn.gdeiassistant.R
import cn.gdeiassistant.scheduleimport.ImportProblem
import cn.gdeiassistant.scheduleimport.ScheduleAdapter
import cn.gdeiassistant.scheduleimport.School
import cn.gdeiassistant.ui.components.HairlineListRow
import cn.gdeiassistant.ui.components.LazyScreen
import cn.gdeiassistant.ui.components.LingnanPageHeader
import cn.gdeiassistant.ui.components.LingnanSectionTitle
import cn.gdeiassistant.ui.components.LingnanStatusTag
import cn.gdeiassistant.ui.components.LingnanTagTone
import cn.gdeiassistant.ui.components.StatusBanner
import cn.gdeiassistant.ui.components.SurfaceCard

/** School detail: eligible import methods, calmly explained hidden ones, and the trust note. */
@Composable
fun ImportSchoolContent(
    school: School,
    problem: ImportProblem?,
    interrupted: Boolean,
    onChoose: (ScheduleAdapter) -> Unit,
    onShowTrust: () -> Unit,
    onBack: () -> Unit,
) {
    var pendingHttp by remember { mutableStateOf<ScheduleAdapter?>(null) }
    val groups = remember(school) { hiddenGroups(school.hidden) }

    LazyScreen(
        title = "",
        onBack = onBack,
        contentPadding = PaddingValues(start = 20.dp, end = 20.dp, top = 4.dp, bottom = 32.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        item {
            LingnanPageHeader(
                subtitle = stringResource(R.string.schedule_import_title),
                title = school.name
            )
        }
        if (problem != null) {
            item {
                StatusBanner(
                    title = stringResource(R.string.schedule_import_failed_title),
                    body = attemptProblemText(problem),
                    icon = Icons.Rounded.ErrorOutline
                )
            }
        }
        if (interrupted) {
            item {
                StatusBanner(
                    title = stringResource(R.string.schedule_import_interrupted),
                    body = "",
                    icon = Icons.Rounded.Info,
                    modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite },
                    surface = MaterialTheme.colorScheme.primaryContainer,
                    tint = MaterialTheme.colorScheme.primary
                )
            }
        }
        item { TrustNoteCard(onLearnMore = onShowTrust) }
        item {
            LingnanSectionTitle(
                title = stringResource(R.string.schedule_import_methods_title),
                meta = school.adapters.size.takeIf { it > 0 }
                    ?.let { stringResource(R.string.schedule_import_methods_meta, it) }
            )
        }
        if (school.adapters.isEmpty()) {
            item {
                SurfaceCard {
                    Text(
                        text = stringResource(R.string.schedule_import_methods_empty),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        } else {
            items(school.adapters, key = { it.id }) { adapter ->
                AdapterRow(
                    adapter = adapter,
                    onClick = { if (adapter.isUnencrypted) pendingHttp = adapter else onChoose(adapter) }
                )
            }
        }
        if (groups.isNotEmpty()) {
            item { HiddenNote(groups) }
        }
    }

    pendingHttp?.let { adapter ->
        HttpConfirmDialog(
            onContinue = {
                pendingHttp = null
                onChoose(adapter)
            },
            onDismiss = { pendingHttp = null }
        )
    }
}

@Composable
private fun AdapterRow(adapter: ScheduleAdapter, onClick: () -> Unit) {
    val maintainer = adapter.maintainer.takeIf { it.isNotBlank() }
        ?.let { stringResource(R.string.schedule_import_maintainer, it) }
    val subtitle = listOfNotNull(
        adapter.description.takeIf { it.isNotBlank() } ?: adapter.category.takeIf { it.isNotBlank() },
        maintainer
    ).joinToString(" · ")
    HairlineListRow(
        title = adapter.name.ifBlank { adapter.id },
        subtitle = subtitle,
        trailing = if (adapter.isUnencrypted) {
            {
                LingnanStatusTag(
                    text = stringResource(R.string.schedule_import_http_tag),
                    tone = LingnanTagTone.NEUTRAL
                )
            }
        } else {
            null
        },
        onClick = onClick
    )
}

@Composable
private fun HiddenNote(groups: List<HiddenGroup>) {
    SurfaceCard {
        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Text(
                text = stringResource(R.string.schedule_import_hidden_title),
                style = MaterialTheme.typography.titleSmall,
                color = MaterialTheme.colorScheme.onSurface
            )
            groups.forEach { group ->
                Text(
                    text = stringResource(
                        when (group) {
                            HiddenGroup.UNVERIFIED_ADDRESS -> R.string.schedule_import_hidden_unverified
                            HiddenGroup.MISSING_ADDRESS -> R.string.schedule_import_hidden_missing
                        }
                    ),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.fillMaxWidth()
                )
            }
        }
    }
}
