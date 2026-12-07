package cn.gdeiassistant.ui.library

import android.widget.Toast
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoStories
import androidx.compose.material.icons.rounded.BookmarkAdded
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material.icons.rounded.Sync
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.NavHostController
import cn.gdeiassistant.R
import cn.gdeiassistant.model.CollectionBorrowItem
import cn.gdeiassistant.ui.components.EmptyCategory
import cn.gdeiassistant.ui.components.EmptyState
import cn.gdeiassistant.ui.components.HairlineListRow
import cn.gdeiassistant.ui.components.LazyScreen
import cn.gdeiassistant.ui.components.LingnanFieldShape
import cn.gdeiassistant.ui.components.LingnanPageHeader
import cn.gdeiassistant.ui.components.LingnanSectionTitle
import cn.gdeiassistant.ui.components.LingnanStatusTag
import cn.gdeiassistant.ui.components.LingnanTagTone
import cn.gdeiassistant.ui.components.StatusBanner
import cn.gdeiassistant.ui.components.SurfaceCard
import cn.gdeiassistant.ui.components.TintButton
import cn.gdeiassistant.ui.navigation.Routes
import cn.gdeiassistant.ui.theme.LingnanTypography
import cn.gdeiassistant.ui.theme.extendedColors
import cn.gdeiassistant.ui.theme.withTabularNumbers
import kotlinx.coroutines.flow.collectLatest

@Composable
fun LibraryDetailScreen(
    navController: NavHostController,
    book: CollectionBorrowItem?
) {
    val context = LocalContext.current
    val viewModel: LibraryDetailViewModel = hiltViewModel()
    val state by viewModel.state.collectAsStateWithLifecycle()
    var showPasswordDialog by rememberSaveable { mutableStateOf(false) }
    var renewPassword by rememberSaveable { mutableStateOf("") }

    LaunchedEffect(book) {
        viewModel.bindItem(book)
    }

    LaunchedEffect(viewModel) {
        viewModel.events.collectLatest { event ->
            when (event) {
                is LibraryDetailEvent.ShowMessage -> Toast.makeText(context, event.message, Toast.LENGTH_LONG).show()
                LibraryDetailEvent.RenewSucceeded -> {
                    showPasswordDialog = false
                    renewPassword = ""
                    navController.previousBackStackEntry?.savedStateHandle?.set(Routes.LIBRARY_REFRESH_FLAG, true)
                }
            }
        }
    }

    val item = state.item
    if (showPasswordDialog && item != null) {
        AlertDialog(
            onDismissRequest = {
                if (!state.isRenewing) {
                    showPasswordDialog = false
                    renewPassword = ""
                }
            },
            title = {
                Text(text = stringResource(R.string.library_renew_dialog_title))
            },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Text(
                        text = stringResource(R.string.library_renew_dialog_message),
                        style = MaterialTheme.typography.bodyMedium
                    )
                    OutlinedTextField(
                        value = renewPassword,
                        onValueChange = { renewPassword = it },
                        label = { Text(text = stringResource(R.string.library_borrow_password_label)) },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password),
                        singleLine = true,
                        shape = LingnanFieldShape,
                        modifier = Modifier.fillMaxWidth()
                    )
                    if (!state.error.isNullOrBlank()) {
                        Text(
                            text = state.error.orEmpty(),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.error
                        )
                    }
                }
            },
            confirmButton = {
                TextButton(
                    onClick = { viewModel.renewBook(renewPassword) },
                    enabled = !state.isRenewing
                ) {
                    Text(text = if (state.isRenewing) stringResource(R.string.library_renew_loading) else stringResource(R.string.library_detail_renew_action))
                }
            },
            dismissButton = {
                TextButton(
                    onClick = {
                        showPasswordDialog = false
                        renewPassword = ""
                    },
                    enabled = !state.isRenewing
                ) {
                    Text(text = stringResource(android.R.string.cancel))
                }
            }
        )
    }

    LazyScreen(
        title = "",
        onBack = navController::popBackStack,
        contentPadding = PaddingValues(start = 20.dp, end = 20.dp, top = 4.dp, bottom = 32.dp),
        verticalArrangement = Arrangement.spacedBy(18.dp)
    ) {
        item {
            LingnanPageHeader(
                subtitle = stringResource(R.string.library_title),
                title = stringResource(R.string.library_detail_title)
            )
        }
        if (item == null) {
            item {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(240.dp)
                ) {
                    EmptyState(
                        icon = Icons.Rounded.AutoStories,
                        category = EmptyCategory.Life,
                        message = stringResource(R.string.library_detail_unknown),
                        modifier = Modifier.fillMaxSize()
                    )
                }
            }
        } else {
            item {
                SurfaceCard(
                    modifier = Modifier.fillMaxWidth(),
                    contentPadding = PaddingValues(horizontal = 18.dp, vertical = 16.dp)
                ) {
                    LingnanStatusTag(
                        text = stringResource(R.string.library_detail_status_borrowed),
                        tone = LingnanTagTone.PRIMARY
                    )
                    Spacer(modifier = Modifier.height(10.dp))
                    Text(
                        text = item.title,
                        style = LingnanTypography.cardTitle,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    if (item.author.isNotBlank()) {
                        Spacer(modifier = Modifier.height(4.dp))
                        Text(
                            text = item.author,
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    Spacer(modifier = Modifier.height(12.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(16.dp)) {
                        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                            Text(
                                text = stringResource(R.string.library_detail_due_label),
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Text(
                                text = item.returnDate,
                                style = MaterialTheme.typography.titleMedium.copy(fontSize = 16.sp).withTabularNumbers(),
                                color = MaterialTheme.extendedColors.warmAccent
                            )
                        }
                        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                            Text(
                                text = stringResource(R.string.library_detail_renew_label),
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Text(
                                text = item.renewCount.toString(),
                                style = MaterialTheme.typography.titleMedium.copy(fontSize = 16.sp).withTabularNumbers(),
                                color = MaterialTheme.colorScheme.onSurface
                            )
                        }
                    }
                }
            }
            if (!state.error.isNullOrBlank()) {
                item {
                    StatusBanner(
                        title = stringResource(R.string.load_failed),
                        body = state.error.orEmpty(),
                        icon = Icons.Rounded.Sync
                    )
                }
            }
            item {
                Column(modifier = Modifier.fillMaxWidth()) {
                    HairlineListRow(
                        title = stringResource(R.string.library_borrow_label, item.borrowDate),
                        leading = {
                            Icon(
                                imageVector = Icons.Rounded.Schedule,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        },
                        showChevron = false
                    )
                    HairlineListRow(
                        title = stringResource(R.string.library_return_label, item.returnDate),
                        leading = {
                            Icon(
                                imageVector = Icons.Rounded.Schedule,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        },
                        showChevron = false
                    )
                    HairlineListRow(
                        title = stringResource(R.string.library_renew_times, item.renewCount),
                        leading = {
                            Icon(
                                imageVector = Icons.Rounded.BookmarkAdded,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        },
                        showChevron = false
                    )
                    HairlineListRow(
                        title = stringResource(R.string.library_collection_code_line, item.sn, item.code),
                        leading = {
                            Icon(
                                imageVector = Icons.Rounded.AutoStories,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary
                            )
                        },
                        showChevron = false
                    )
                }
            }
            item {
                Column(
                    modifier = Modifier.fillMaxWidth(),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    LingnanSectionTitle(title = stringResource(R.string.library_detail_action_title))
                    Text(
                        text = stringResource(R.string.library_detail_action_hint),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    TintButton(
                        text = if (state.isRenewing) {
                            stringResource(R.string.library_renew_loading)
                        } else {
                            stringResource(R.string.library_detail_renew_action)
                        },
                        icon = Icons.Rounded.Sync,
                        onClick = { showPasswordDialog = true },
                        enabled = !state.isRenewing,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            }
        }
    }
}
