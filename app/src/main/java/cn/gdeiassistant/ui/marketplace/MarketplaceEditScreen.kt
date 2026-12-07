package cn.gdeiassistant.ui.marketplace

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
import cn.gdeiassistant.model.MarketplaceTypeOption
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
import java.util.Locale

@Composable
fun MarketplaceEditScreen(navController: NavHostController) {
    val context = LocalContext.current
    val viewModel: MarketplaceEditViewModel = hiltViewModel()
    val state by viewModel.state.collectAsStateWithLifecycle()
    var title by rememberSaveable { mutableStateOf("") }
    var price by rememberSaveable { mutableStateOf("") }
    var description by rememberSaveable { mutableStateOf("") }
    var location by rememberSaveable { mutableStateOf("") }
    var qq by rememberSaveable { mutableStateOf("") }
    var phone by rememberSaveable { mutableStateOf("") }
    var selectedTypeId by rememberSaveable { mutableIntStateOf(0) }
    var initializedForItemId by remember { mutableStateOf<String?>(null) }

    LaunchedEffect(viewModel) {
        viewModel.events.collectLatest { event ->
            when (event) {
                is MarketplaceEditEvent.ShowMessage -> {
                    Toast.makeText(context, event.message, Toast.LENGTH_LONG).show()
                }
                MarketplaceEditEvent.Submitted -> {
                    runCatching { navController.getBackStackEntry(Routes.MARKETPLACE) }
                        .getOrNull()
                        ?.savedStateHandle
                        ?.set(Routes.MARKETPLACE_REFRESH_FLAG, true)
                    navController.previousBackStackEntry
                        ?.savedStateHandle
                        ?.set(Routes.MARKETPLACE_PROFILE_REFRESH_FLAG, true)
                    navController.popBackStack()
                }
            }
        }
    }

    LaunchedEffect(state.item?.id) {
        val item = state.item ?: return@LaunchedEffect
        if (initializedForItemId == item.id) return@LaunchedEffect
        title = item.title
        price = String.format(Locale.ROOT, "%.2f", item.price)
        description = item.description
        location = item.location
        qq = item.qq
        phone = item.phone.orEmpty()
        selectedTypeId = item.typeId
        initializedForItemId = item.id
    }

    LazyScreen(
        title = "",
        onBack = navController::popBackStack,
        actions = {
            IconButton(onClick = viewModel::refresh, enabled = !state.isSubmitting) {
                Icon(
                    imageVector = Icons.Rounded.Refresh,
                    contentDescription = stringResource(R.string.marketplace_refresh),
                    tint = MaterialTheme.colorScheme.primary
                )
            }
        },
        contentPadding = PaddingValues(start = 20.dp, end = 20.dp, top = 4.dp, bottom = 32.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        item {
            LingnanPageHeader(
                subtitle = stringResource(R.string.marketplace_title),
                title = stringResource(R.string.marketplace_edit_title)
            )
        }
        item {
            AnimatedContent(
                targetState = Triple(state.isLoading, state.item != null, state.isErrorState),
                transitionSpec = { fadeIn() togetherWith fadeOut() },
                label = "marketplace_edit_content"
            ) { (isLoading, hasItem, isError) ->
                when {
                    isLoading -> TradeLoadingPane()
                    isError -> TradeErrorState(
                        message = state.error,
                        retryLabel = stringResource(R.string.marketplace_retry),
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
                            message = stringResource(R.string.marketplace_edit_missing),
                            modifier = Modifier.fillMaxSize()
                        )
                    }
                    else -> MarketplaceEditContent(
                        title = title,
                        price = price,
                        description = description,
                        location = location,
                        qq = qq,
                        phone = phone,
                        selectedTypeId = selectedTypeId,
                        typeOptions = state.typeOptions,
                        imageUrls = state.item?.imageUrls.orEmpty(),
                        isSubmitting = state.isSubmitting,
                        submitError = state.submitError,
                        onTitleChange = { title = it },
                        onPriceChange = { price = it },
                        onDescriptionChange = { description = it },
                        onLocationChange = { location = it },
                        onQqChange = { qq = it },
                        onPhoneChange = { phone = it },
                        onTypeSelected = { selectedTypeId = it },
                        onSubmit = {
                            viewModel.submit(
                                title = title,
                                priceText = price,
                                description = description,
                                location = location,
                                typeId = selectedTypeId,
                                qq = qq,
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
private fun MarketplaceEditContent(
    title: String,
    price: String,
    description: String,
    location: String,
    qq: String,
    phone: String,
    selectedTypeId: Int,
    typeOptions: List<MarketplaceTypeOption>,
    imageUrls: List<String>,
    isSubmitting: Boolean,
    submitError: String?,
    onTitleChange: (String) -> Unit,
    onPriceChange: (String) -> Unit,
    onDescriptionChange: (String) -> Unit,
    onLocationChange: (String) -> Unit,
    onQqChange: (String) -> Unit,
    onPhoneChange: (String) -> Unit,
    onTypeSelected: (Int) -> Unit,
    onSubmit: () -> Unit
) {
    val fieldColors = lingnanTextFieldColors()
    Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
        Text(
            text = stringResource(R.string.marketplace_edit_subtitle),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        if (imageUrls.isNotEmpty()) {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    text = stringResource(R.string.marketplace_edit_images_readonly),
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
                text = stringResource(R.string.marketplace_publish_type_label),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                typeOptions.forEach { option ->
                    LingnanPillChip(
                        text = option.displayTitle(),
                        selected = selectedTypeId == option.id,
                        onClick = { onTypeSelected(option.id) },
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
                label = { Text(text = stringResource(R.string.marketplace_publish_title_label)) },
                singleLine = true,
                shape = LingnanFieldShape,
                colors = fieldColors,
                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Next)
            )
            OutlinedTextField(
                value = price,
                onValueChange = onPriceChange,
                modifier = Modifier.fillMaxWidth(),
                label = { Text(text = stringResource(R.string.marketplace_publish_price_label)) },
                singleLine = true,
                shape = LingnanFieldShape,
                colors = fieldColors,
                keyboardOptions = KeyboardOptions(
                    keyboardType = KeyboardType.Decimal,
                    imeAction = ImeAction.Next
                )
            )
            OutlinedTextField(
                value = location,
                onValueChange = onLocationChange,
                modifier = Modifier.fillMaxWidth(),
                label = { Text(text = stringResource(R.string.marketplace_publish_location_label)) },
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
                label = { Text(text = stringResource(R.string.marketplace_publish_description_label)) },
                shape = LingnanFieldShape,
                colors = fieldColors
            )
            OutlinedTextField(
                value = qq,
                onValueChange = onQqChange,
                modifier = Modifier.fillMaxWidth(),
                label = { Text(text = stringResource(R.string.marketplace_publish_qq_label)) },
                singleLine = true,
                shape = LingnanFieldShape,
                colors = fieldColors,
                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Next)
            )
            OutlinedTextField(
                value = phone,
                onValueChange = onPhoneChange,
                modifier = Modifier.fillMaxWidth(),
                label = { Text(text = stringResource(R.string.marketplace_publish_phone_label)) },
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
            text = stringResource(R.string.marketplace_edit_images_locked),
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
                stringResource(R.string.marketplace_edit_submitting)
            } else {
                stringResource(R.string.marketplace_edit_submit)
            },
            onClick = onSubmit,
            enabled = !isSubmitting,
            modifier = Modifier.fillMaxWidth()
        )
    }
}
