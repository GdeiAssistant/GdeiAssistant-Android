package cn.gdeiassistant.ui.datacenter

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.widget.Toast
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
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.Language
import androidx.compose.material.icons.rounded.Mail
import androidx.compose.material.icons.rounded.PhoneAndroid
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Sms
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
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.net.toUri
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.NavHostController
import cn.gdeiassistant.R
import cn.gdeiassistant.model.YellowPageEntry
import cn.gdeiassistant.ui.components.EmptyCategory
import cn.gdeiassistant.ui.components.EmptyState
import cn.gdeiassistant.ui.components.GhostButton
import cn.gdeiassistant.ui.components.HairlineListRow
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
import cn.gdeiassistant.ui.navigation.Routes
import cn.gdeiassistant.ui.theme.LingnanTypography
import cn.gdeiassistant.ui.theme.withTabularNumbers

@Composable
fun YellowPageScreen(navController: NavHostController) {
    val viewModel: YellowPageViewModel = hiltViewModel()
    val state by viewModel.state.collectAsStateWithLifecycle()
    val selectedCategory = state.categories.firstOrNull { it.id == state.selectedCategoryId }
        ?: state.categories.firstOrNull()
    val hasSearchQuery = state.searchQuery.isNotBlank()
    val entries = filterYellowPageEntries(
        categories = state.categories,
        selectedCategoryId = state.selectedCategoryId,
        query = state.searchQuery
    )

    LazyScreen(
        title = "",
        onBack = navController::popBackStack,
        actions = {
            IconButton(onClick = viewModel::refresh, enabled = !state.isLoading) {
                Icon(
                    imageVector = Icons.Rounded.Refresh,
                    contentDescription = stringResource(R.string.yellow_page_refresh),
                    tint = MaterialTheme.colorScheme.primary
                )
            }
        },
        contentPadding = PaddingValues(start = 20.dp, end = 20.dp, top = 4.dp, bottom = 32.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        item {
            LingnanPageHeader(
                subtitle = stringResource(R.string.yellow_page_subtitle_short),
                title = stringResource(R.string.yellow_page_title)
            )
        }
        item {
            OutlinedTextField(
                value = state.searchQuery,
                onValueChange = viewModel::updateSearchQuery,
                modifier = Modifier.fillMaxWidth(),
                placeholder = {
                    Text(
                        text = stringResource(R.string.yellow_page_search_placeholder),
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
                    if (hasSearchQuery) {
                        IconButton(onClick = { viewModel.updateSearchQuery("") }) {
                            Icon(
                                imageVector = Icons.Rounded.Close,
                                contentDescription = stringResource(R.string.yellow_page_search_clear),
                                tint = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                },
                singleLine = true,
                shape = LingnanFieldShape,
                colors = lingnanTextFieldColors()
            )
        }
        if (state.categories.isNotEmpty()) {
            item {
                CategoryRow(
                    names = state.categories.map { it.name },
                    selectedName = if (hasSearchQuery) null else selectedCategory?.name,
                    onSelect = { label ->
                        state.categories.firstOrNull { it.name == label }?.let { category ->
                            viewModel.selectCategory(category.id)
                        }
                    }
                )
            }
        }
        item {
            Text(
                text = "${stringResource(R.string.yellow_page_metric_categories)} ${state.categories.size} · ${stringResource(R.string.yellow_page_metric_entries)} ${entries.size}",
                style = MaterialTheme.typography.bodySmall.withTabularNumbers(),
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
        if (!state.error.isNullOrBlank()) {
            item {
                StatusBanner(
                    title = stringResource(R.string.load_failed),
                    body = state.error.orEmpty(),
                    icon = Icons.Rounded.PhoneAndroid
                )
            }
        }
        item {
            AnimatedContent(
                targetState = Triple(state.isLoading, entries.isEmpty(), state.categories.isEmpty()),
                label = "yellow-page-state"
            ) { (isLoading, isEmpty, noCategory) ->
                when {
                    isLoading && noCategory -> {
                        SurfaceCard(modifier = Modifier.fillMaxWidth()) {
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(180.dp),
                                contentAlignment = Alignment.Center
                            ) {
                                CircularProgressIndicator()
                            }
                        }
                    }
                    isEmpty -> {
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
                                    icon = Icons.Rounded.PhoneAndroid,
                                    category = if (hasSearchQuery) EmptyCategory.NoResults else EmptyCategory.Life,
                                    message = stringResource(
                                        if (hasSearchQuery) R.string.yellow_page_search_empty else R.string.yellow_page_empty
                                    ),
                                    modifier = Modifier.fillMaxSize()
                                )
                            }
                            if (hasSearchQuery) {
                                GhostButton(
                                    text = stringResource(R.string.yellow_page_search_clear),
                                    onClick = { viewModel.updateSearchQuery("") },
                                    borderColor = MaterialTheme.colorScheme.primary,
                                    contentColor = MaterialTheme.colorScheme.primary
                                )
                            }
                        }
                    }
                    else -> {
                        Column(modifier = Modifier.fillMaxWidth()) {
                            entries.forEach { entry ->
                                YellowPageEntryRow(
                                    entry = entry,
                                    onClick = {
                                        navController.currentBackStackEntry
                                            ?.savedStateHandle
                                            ?.set(Routes.YELLOW_PAGE_ENTRY, entry)
                                        navController.navigate(Routes.YELLOW_PAGE_DETAIL)
                                    }
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun CategoryRow(
    names: List<String>,
    selectedName: String?,
    onSelect: (String) -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .horizontalScroll(rememberScrollState()),
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        names.forEach { name ->
            LingnanPillChip(
                text = name,
                selected = name == selectedName,
                onClick = { onSelect(name) },
                surfaceUnselected = true
            )
        }
    }
}

@Composable
private fun YellowPageEntryRow(
    entry: YellowPageEntry,
    onClick: () -> Unit
) {
    val campusText = entry.campus.ifBlank { stringResource(R.string.yellow_page_unknown_campus) }
    val phoneText = listOf(entry.majorPhone, entry.minorPhone)
        .filter { it.isNotBlank() }
        .joinToString(" / ")
        .ifBlank { "—" }

    HairlineListRow(
        title = entry.section,
        subtitle = "$campusText · $phoneText",
        showChevron = true,
        showBottomDivider = true,
        onClick = onClick
    )
}

@Composable
fun YellowPageDetailScreen(navController: NavHostController) {
    val context = LocalContext.current
    val entry = navController.previousBackStackEntry
        ?.savedStateHandle
        ?.get<YellowPageEntry>(Routes.YELLOW_PAGE_ENTRY)
    val unknownCampus = stringResource(R.string.yellow_page_unknown_campus)

    LazyScreen(
        title = "",
        onBack = navController::popBackStack,
        contentPadding = PaddingValues(start = 20.dp, end = 20.dp, top = 4.dp, bottom = 32.dp),
        verticalArrangement = Arrangement.spacedBy(18.dp)
    ) {
        if (entry == null) {
            item {
                LingnanPageHeader(title = stringResource(R.string.yellow_page_detail_title))
            }
            item {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(240.dp)
                ) {
                    EmptyState(
                        icon = Icons.Rounded.PhoneAndroid,
                        category = EmptyCategory.LoadError,
                        message = stringResource(R.string.yellow_page_detail_missing),
                        modifier = Modifier.fillMaxSize()
                    )
                }
            }
            return@LazyScreen
        }

        val campusLabel = entry.campus.ifBlank { unknownCampus }

        item {
            LingnanPageHeader(
                subtitle = campusLabel,
                title = entry.section
            )
        }
        item {
            SurfaceCard(
                modifier = Modifier.fillMaxWidth(),
                contentPadding = PaddingValues(horizontal = 18.dp, vertical = 16.dp)
            ) {
                Text(
                    text = stringResource(R.string.yellow_page_major_phone_label),
                    style = MaterialTheme.typography.bodySmall.copy(fontSize = 13.sp),
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Spacer(modifier = Modifier.height(2.dp))
                Text(
                    text = entry.majorPhone.ifBlank { "—" },
                    style = LingnanTypography.cardTitle,
                    color = MaterialTheme.colorScheme.onSurface
                )
                Spacer(modifier = Modifier.height(8.dp))
                Text(
                    text = "${stringResource(R.string.yellow_page_minor_phone_label)} · ${entry.minorPhone.ifBlank { "—" }}",
                    style = MaterialTheme.typography.bodySmall.withTabularNumbers(),
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
        item {
            YellowPageActionSection(
                entry = entry,
                context = context
            )
        }
        item {
            Column(modifier = Modifier.fillMaxWidth()) {
                LingnanSectionTitle(title = stringResource(R.string.yellow_page_detail_info_title))
                Spacer(modifier = Modifier.height(4.dp))
                LingnanInfoRow(stringResource(R.string.yellow_page_section_label), entry.section)
                LingnanInfoRow(stringResource(R.string.yellow_page_campus_label), campusLabel)
                LingnanInfoRow(
                    stringResource(R.string.yellow_page_address_label),
                    entry.address.ifBlank { stringResource(R.string.yellow_page_unknown_address) }
                )
                LingnanInfoRow(stringResource(R.string.yellow_page_email_label), entry.email.ifBlank { "—" })
                LingnanInfoRow(stringResource(R.string.yellow_page_website_label), entry.website.ifBlank { "—" })
            }
        }
    }
}

@Composable
private fun YellowPageActionSection(
    entry: YellowPageEntry,
    context: Context
) {
    val primaryPhone = entry.majorPhone.ifBlank { entry.minorPhone }
    val copySuccessMessage = stringResource(R.string.yellow_page_copy_success)

    Column(
        modifier = Modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        LingnanSectionTitle(title = stringResource(R.string.yellow_page_action_title))
        if (primaryPhone.isNotBlank()) {
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                TintButton(
                    text = stringResource(R.string.yellow_page_call_action),
                    icon = Icons.Rounded.PhoneAndroid,
                    onClick = {
                        launchIntent(
                            context = context,
                            intent = Intent(Intent.ACTION_DIAL, "tel:${sanitizePhone(primaryPhone)}".toUri())
                        )
                    },
                    modifier = Modifier.weight(1f)
                )
                GhostButton(
                    text = stringResource(R.string.yellow_page_copy_action),
                    icon = Icons.Rounded.ContentCopy,
                    onClick = {
                        copyPhoneToClipboard(
                            context = context,
                            label = entry.section,
                            phone = primaryPhone,
                            successMessage = copySuccessMessage
                        )
                    },
                    borderColor = MaterialTheme.colorScheme.primary,
                    contentColor = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.weight(1f)
                )
            }
            if (entry.majorPhone.isNotBlank()) {
                GhostButton(
                    text = stringResource(R.string.yellow_page_sms_action),
                    icon = Icons.Rounded.Sms,
                    onClick = {
                        launchIntent(
                            context = context,
                            intent = Intent(Intent.ACTION_SENDTO, "smsto:${sanitizePhone(entry.majorPhone)}".toUri())
                        )
                    },
                    borderColor = MaterialTheme.colorScheme.outlineVariant,
                    contentColor = MaterialTheme.colorScheme.onSurface,
                    modifier = Modifier.fillMaxWidth()
                )
            }
        }
        if (entry.email.isNotBlank() || entry.website.isNotBlank()) {
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                if (entry.email.isNotBlank()) {
                    GhostButton(
                        text = stringResource(R.string.yellow_page_email_action),
                        icon = Icons.Rounded.Mail,
                        onClick = {
                            launchIntent(
                                context = context,
                                intent = Intent(Intent.ACTION_SENDTO, "mailto:${entry.email}".toUri())
                            )
                        },
                        borderColor = MaterialTheme.colorScheme.outlineVariant,
                        contentColor = MaterialTheme.colorScheme.onSurface,
                        modifier = Modifier.weight(1f)
                    )
                }
                if (entry.website.isNotBlank()) {
                    GhostButton(
                        text = stringResource(R.string.yellow_page_website_action),
                        icon = Icons.Rounded.Language,
                        onClick = {
                            launchIntent(
                                context = context,
                                intent = Intent(Intent.ACTION_VIEW, normalizeWebsite(entry.website).toUri())
                            )
                        },
                        borderColor = MaterialTheme.colorScheme.outlineVariant,
                        contentColor = MaterialTheme.colorScheme.onSurface,
                        modifier = Modifier.weight(1f)
                    )
                }
            }
        }
    }
}

private fun sanitizePhone(value: String): String {
    return value.filter { it.isDigit() || it == '+' }
}

private fun normalizeWebsite(value: String): String {
    val trimmed = value.trim()
    return if (trimmed.startsWith("http://") || trimmed.startsWith("https://")) {
        trimmed
    } else {
        "https://$trimmed"
    }
}

private fun copyPhoneToClipboard(
    context: Context,
    label: String,
    phone: String,
    successMessage: String
) {
    val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager
    if (clipboard != null) {
        clipboard.setPrimaryClip(ClipData.newPlainText(label, phone))
        Toast.makeText(context, successMessage, Toast.LENGTH_SHORT).show()
    }
}

private fun launchIntent(context: Context, intent: Intent) {
    runCatching {
        context.startActivity(intent)
    }.onFailure {
        Toast.makeText(context, context.getString(R.string.about_open_failed), Toast.LENGTH_LONG).show()
    }
}
