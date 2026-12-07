package cn.gdeiassistant.ui.lostfound

import android.widget.Toast
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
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
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.EditNote
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.NavHostController
import cn.gdeiassistant.R
import cn.gdeiassistant.model.LostFoundItemTypeOption
import cn.gdeiassistant.model.LostFoundType
import cn.gdeiassistant.ui.components.EmptyCategory
import cn.gdeiassistant.ui.components.EmptyState
import cn.gdeiassistant.ui.components.GhostButton
import cn.gdeiassistant.ui.components.LazyScreen
import cn.gdeiassistant.ui.components.LingnanFieldShape
import cn.gdeiassistant.ui.components.LingnanPageHeader
import cn.gdeiassistant.ui.components.LingnanPillChip
import cn.gdeiassistant.ui.components.NativeImageGallery
import cn.gdeiassistant.ui.components.TintButton
import cn.gdeiassistant.ui.components.TradeErrorState
import cn.gdeiassistant.ui.components.TradeLoadingPane
import cn.gdeiassistant.ui.components.lingnanTextFieldColors
import cn.gdeiassistant.ui.navigation.Routes
import kotlinx.coroutines.flow.collectLatest

@Composable
fun LostFoundEditScreen(navController: NavHostController) {
    val context = LocalContext.current
    val viewModel: LostFoundEditViewModel = hiltViewModel()
    val state by viewModel.state.collectAsStateWithLifecycle()
    var title by rememberSaveable { mutableStateOf("") }
    var description by rememberSaveable { mutableStateOf("") }
    var location by rememberSaveable { mutableStateOf("") }
    var qq by rememberSaveable { mutableStateOf("") }
    var wechat by rememberSaveable { mutableStateOf("") }
    var phone by rememberSaveable { mutableStateOf("") }
    var selectedType by rememberSaveable { mutableStateOf(LostFoundType.LOST) }
    var selectedItemTypeId by rememberSaveable { mutableIntStateOf(0) }
    var initializedForItemId by remember { mutableStateOf<String?>(null) }

    LaunchedEffect(viewModel) {
        viewModel.events.collectLatest { event ->
            when (event) {
                is LostFoundEditEvent.ShowMessage -> {
                    Toast.makeText(context, event.message, Toast.LENGTH_LONG).show()
                }
                LostFoundEditEvent.Submitted -> {
                    runCatching { navController.getBackStackEntry(Routes.LOST_FOUND) }
                        .getOrNull()
                        ?.savedStateHandle
                        ?.set(Routes.LOST_FOUND_REFRESH_FLAG, true)
                    navController.previousBackStackEntry
                        ?.savedStateHandle
                        ?.set(Routes.LOST_FOUND_PROFILE_REFRESH_FLAG, true)
                    navController.popBackStack()
                }
            }
        }
    }

    LaunchedEffect(state.item?.id) {
        val item = state.item ?: return@LaunchedEffect
        if (initializedForItemId == item.id) return@LaunchedEffect
        title = item.title
        description = item.description
        location = item.location
        qq = item.qq.orEmpty()
        wechat = item.wechat.orEmpty()
        phone = item.phone.orEmpty()
        selectedType = item.type
        selectedItemTypeId = item.itemTypeId
        initializedForItemId = item.id
    }

    LazyScreen(
        title = "",
        onBack = navController::popBackStack,
        actions = {
            IconButton(onClick = viewModel::refresh, enabled = !state.isSubmitting) {
                Icon(
                    imageVector = Icons.Rounded.Refresh,
                    contentDescription = stringResource(R.string.lost_found_refresh),
                    tint = MaterialTheme.colorScheme.primary
                )
            }
        },
        contentPadding = PaddingValues(start = 20.dp, end = 20.dp, top = 4.dp, bottom = 32.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        item {
            LingnanPageHeader(
                subtitle = stringResource(R.string.lost_found_title),
                title = stringResource(R.string.lost_found_edit_title)
            )
        }
        item {
            AnimatedContent(
                targetState = Triple(state.isLoading, state.item != null, state.isErrorState),
                transitionSpec = { fadeIn() togetherWith fadeOut() },
                label = "lost_found_edit_content"
            ) { (isLoading, hasItem, isError) ->
                when {
                    isLoading -> TradeLoadingPane()
                    isError -> TradeErrorState(
                        message = state.error,
                        retryLabel = stringResource(R.string.lost_found_retry),
                        onRetry = viewModel::refresh,
                        icon = Icons.Rounded.EditNote
                    )
                    !hasItem -> Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(240.dp)
                    ) {
                        EmptyState(
                            icon = Icons.Rounded.EditNote,
                            category = EmptyCategory.LoadError,
                            message = stringResource(R.string.lost_found_edit_missing),
                            modifier = Modifier.fillMaxSize()
                        )
                    }
                    else -> LostFoundEditContent(
                        title = title,
                        description = description,
                        location = location,
                        qq = qq,
                        wechat = wechat,
                        phone = phone,
                        selectedType = selectedType,
                        selectedItemTypeId = selectedItemTypeId,
                        itemTypeOptions = state.itemTypeOptions,
                        imageUrls = state.item?.imageUrls.orEmpty(),
                        isSubmitting = state.isSubmitting,
                        submitError = state.submitError,
                        onTitleChange = { title = it },
                        onDescriptionChange = { description = it },
                        onLocationChange = { location = it },
                        onQqChange = { qq = it },
                        onWechatChange = { wechat = it },
                        onPhoneChange = { phone = it },
                        onTypeSelected = { selectedType = it },
                        onItemTypeSelected = { selectedItemTypeId = it },
                        onSubmit = {
                            viewModel.submit(
                                title = title,
                                type = selectedType,
                                itemTypeId = selectedItemTypeId,
                                description = description,
                                location = location,
                                qq = qq,
                                wechat = wechat,
                                phone = phone
                            )
                        }
                    )
                }
            }
        }
    }
}

@Composable
private fun LostFoundEditContent(
    title: String,
    description: String,
    location: String,
    qq: String,
    wechat: String,
    phone: String,
    selectedType: LostFoundType,
    selectedItemTypeId: Int,
    itemTypeOptions: List<LostFoundItemTypeOption>,
    imageUrls: List<String>,
    isSubmitting: Boolean,
    submitError: String?,
    onTitleChange: (String) -> Unit,
    onDescriptionChange: (String) -> Unit,
    onLocationChange: (String) -> Unit,
    onQqChange: (String) -> Unit,
    onWechatChange: (String) -> Unit,
    onPhoneChange: (String) -> Unit,
    onTypeSelected: (LostFoundType) -> Unit,
    onItemTypeSelected: (Int) -> Unit,
    onSubmit: () -> Unit
) {
    val fieldColors = lingnanTextFieldColors()
    Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
        Text(
            text = stringResource(R.string.lost_found_edit_subtitle),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        if (imageUrls.isNotEmpty()) {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    text = stringResource(R.string.lost_found_edit_images_readonly),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                NativeImageGallery(
                    imageUrls = imageUrls,
                    modifier = Modifier.fillMaxWidth()
                )
            }
        }
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text(
                text = stringResource(R.string.lost_found_publish_mode_label),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                LostFoundType.entries.forEach { type ->
                    LingnanPillChip(
                        text = when (type) {
                            LostFoundType.LOST -> stringResource(R.string.lost_found_filter_lost)
                            LostFoundType.FOUND -> stringResource(R.string.lost_found_filter_found)
                        },
                        selected = selectedType == type,
                        onClick = { onTypeSelected(type) }
                    )
                }
            }
        }
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text(
                text = stringResource(R.string.lost_found_publish_item_type_label),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                itemTypeOptions.forEach { option ->
                    LingnanPillChip(
                        text = option.displayTitle(),
                        selected = selectedItemTypeId == option.id,
                        onClick = { onItemTypeSelected(option.id) },
                        surfaceUnselected = true
                    )
                }
            }
        }
        Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
            OutlinedTextField(
                value = title,
                onValueChange = onTitleChange,
                modifier = Modifier.fillMaxWidth(),
                label = { Text(text = stringResource(R.string.lost_found_publish_title_label)) },
                singleLine = true,
                shape = LingnanFieldShape,
                colors = fieldColors,
                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Next)
            )
            OutlinedTextField(
                value = location,
                onValueChange = onLocationChange,
                modifier = Modifier.fillMaxWidth(),
                label = { Text(text = stringResource(R.string.lost_found_publish_location_label)) },
                singleLine = true,
                shape = LingnanFieldShape,
                colors = fieldColors,
                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Next)
            )
            OutlinedTextField(
                value = description,
                onValueChange = onDescriptionChange,
                modifier = Modifier.fillMaxWidth(),
                minLines = 4,
                label = { Text(text = stringResource(R.string.lost_found_publish_description_label)) },
                shape = LingnanFieldShape,
                colors = fieldColors
            )
            OutlinedTextField(
                value = qq,
                onValueChange = onQqChange,
                modifier = Modifier.fillMaxWidth(),
                label = { Text(text = stringResource(R.string.lost_found_publish_qq_label)) },
                singleLine = true,
                shape = LingnanFieldShape,
                colors = fieldColors,
                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Next)
            )
            OutlinedTextField(
                value = wechat,
                onValueChange = onWechatChange,
                modifier = Modifier.fillMaxWidth(),
                label = { Text(text = stringResource(R.string.lost_found_publish_wechat_label)) },
                singleLine = true,
                shape = LingnanFieldShape,
                colors = fieldColors,
                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Next)
            )
            OutlinedTextField(
                value = phone,
                onValueChange = onPhoneChange,
                modifier = Modifier.fillMaxWidth(),
                label = { Text(text = stringResource(R.string.lost_found_publish_phone_label)) },
                singleLine = true,
                shape = LingnanFieldShape,
                colors = fieldColors,
                keyboardOptions = KeyboardOptions(
                    keyboardType = KeyboardType.Phone,
                    imeAction = ImeAction.Done
                )
            )
        }
        GhostButton(
            text = stringResource(R.string.lost_found_edit_images_locked),
            onClick = {},
            enabled = false,
            modifier = Modifier.fillMaxWidth()
        )
        Spacer(modifier = Modifier.height(2.dp))
        if (!submitError.isNullOrBlank()) {
            Text(
                text = submitError,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.error,
                modifier = Modifier.fillMaxWidth()
            )
        }
        TintButton(
            text = if (isSubmitting) {
                stringResource(R.string.lost_found_edit_submitting)
            } else {
                stringResource(R.string.lost_found_edit_submit)
            },
            onClick = onSubmit,
            enabled = !isSubmitting,
            modifier = Modifier.fillMaxWidth()
        )
    }
}
