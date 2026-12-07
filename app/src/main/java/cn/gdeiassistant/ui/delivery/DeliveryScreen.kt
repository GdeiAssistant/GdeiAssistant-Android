package cn.gdeiassistant.ui.delivery

import android.widget.Toast
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.LocalShipping
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.FloatingActionButtonDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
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
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.NavHostController
import cn.gdeiassistant.R
import cn.gdeiassistant.model.DeliveryOrder
import cn.gdeiassistant.model.DeliveryOrderDetail
import cn.gdeiassistant.model.DeliveryOrderState
import cn.gdeiassistant.ui.components.EmptyCategory
import cn.gdeiassistant.ui.components.EmptyState
import cn.gdeiassistant.ui.components.GhostButton
import cn.gdeiassistant.ui.components.LazyScreen
import cn.gdeiassistant.ui.components.LingnanFieldShape
import cn.gdeiassistant.ui.components.LingnanInfoRow
import cn.gdeiassistant.ui.components.LingnanPageHeader
import cn.gdeiassistant.ui.components.LingnanPillChip
import cn.gdeiassistant.ui.components.LingnanSectionTitle
import cn.gdeiassistant.ui.components.LingnanStatusTag
import cn.gdeiassistant.ui.components.LingnanTagTone
import cn.gdeiassistant.ui.components.LingnanUnderlineTabs
import cn.gdeiassistant.ui.components.ShimmerBox
import cn.gdeiassistant.ui.components.StatusBanner
import cn.gdeiassistant.ui.components.SurfaceCard
import cn.gdeiassistant.ui.components.TintButton
import cn.gdeiassistant.ui.components.lingnanTextFieldColors
import cn.gdeiassistant.ui.navigation.Routes
import cn.gdeiassistant.ui.theme.LingnanTypography
import cn.gdeiassistant.ui.theme.extendedColors
import cn.gdeiassistant.ui.theme.withTabularNumbers
import kotlinx.coroutines.flow.collectLatest

@Composable
fun DeliveryScreen(navController: NavHostController) {
    val viewModel: DeliveryViewModel = hiltViewModel()
    val state by viewModel.state.collectAsStateWithLifecycle()
    val savedStateHandle = navController.currentBackStackEntry?.savedStateHandle
    val hallTabs = DeliveryHallTab.entries
    val hallTabLabels = listOf(
        stringResource(R.string.delivery_tab_hall),
        stringResource(R.string.delivery_mine_tab_published),
        stringResource(R.string.delivery_mine_tab_accepted)
    )

    LaunchedEffect(savedStateHandle) {
        savedStateHandle?.getStateFlow(Routes.DELIVERY_REFRESH_FLAG, false)?.collectLatest { needsRefresh ->
            if (needsRefresh) {
                viewModel.refresh()
                savedStateHandle[Routes.DELIVERY_REFRESH_FLAG] = false
            }
        }
    }

    LazyScreen(
        title = "",
        onBack = navController::popBackStack,
        actions = {
            TextButton(onClick = { navController.navigate(Routes.DELIVERY_MINE) }) {
                Text(
                    text = stringResource(R.string.delivery_action_mine_short),
                    color = MaterialTheme.colorScheme.primary
                )
            }
            IconButton(onClick = viewModel::refresh, enabled = !state.isLoading) {
                Icon(
                    imageVector = Icons.Rounded.Refresh,
                    contentDescription = stringResource(R.string.delivery_refresh),
                    tint = MaterialTheme.colorScheme.primary
                )
            }
        },
        floatingActionButton = {
            FloatingActionButton(
                onClick = { navController.navigate(Routes.DELIVERY_PUBLISH) },
                shape = CircleShape,
                containerColor = MaterialTheme.colorScheme.primary,
                contentColor = MaterialTheme.colorScheme.onPrimary,
                elevation = FloatingActionButtonDefaults.elevation(
                    defaultElevation = 4.dp,
                    pressedElevation = 6.dp
                )
            ) {
                Icon(
                    imageVector = Icons.Rounded.Add,
                    contentDescription = stringResource(R.string.delivery_action_publish_title)
                )
            }
        },
        contentPadding = PaddingValues(start = 20.dp, end = 20.dp, top = 4.dp, bottom = 96.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        item {
            LingnanPageHeader(
                subtitle = stringResource(R.string.delivery_v4_eyebrow),
                title = stringResource(R.string.delivery_title)
            )
        }
        item {
            LingnanUnderlineTabs(
                labels = hallTabLabels,
                selectedIndex = hallTabs.indexOf(state.selectedTab).coerceAtLeast(0),
                onSelect = { index -> viewModel.selectTab(hallTabs[index]) }
            )
        }
        item {
            DeliveryFilterRow(
                selectedFilter = state.selectedFilter,
                onSelect = viewModel::selectFilter
            )
        }
        if (!state.error.isNullOrBlank()) {
            item {
                StatusBanner(
                    title = stringResource(R.string.load_failed),
                    body = state.error.orEmpty(),
                    icon = Icons.Rounded.LocalShipping
                )
            }
        }
        when {
            state.isLoading && state.orders.isEmpty() && state.mine.published.isEmpty() && state.mine.accepted.isEmpty() -> {
                item { DeliveryLoadingPane() }
            }
            state.visibleOrders.isEmpty() -> item {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(240.dp)
                ) {
                    EmptyState(
                        icon = Icons.Rounded.LocalShipping,
                        category = EmptyCategory.Life,
                        message = stringResource(
                            if (state.selectedTab == DeliveryHallTab.HALL) {
                                R.string.delivery_empty
                            } else {
                                R.string.delivery_mine_empty
                            }
                        ),
                        modifier = Modifier.fillMaxSize()
                    )
                }
            }
            else -> {
                items(state.visibleOrders, key = { "${state.selectedTab.name}_${it.orderId}" }) { order ->
                    DeliveryOrderRow(
                        order = order,
                        onClick = { navController.navigate(Routes.deliveryDetail(order.orderId)) }
                    )
                }
            }
        }
    }
}

@Composable
fun DeliveryDetailScreen(navController: NavHostController) {
    val context = LocalContext.current
    val viewModel: DeliveryDetailViewModel = hiltViewModel()
    val state by viewModel.state.collectAsStateWithLifecycle()
    var showCompleteConfirmation by rememberSaveable { mutableStateOf(false) }

    LaunchedEffect(viewModel) {
        viewModel.events.collectLatest { event ->
            when (event) {
                is DeliveryEvent.ShowMessage -> {
                    Toast.makeText(context, event.message, Toast.LENGTH_LONG).show()
                }
                DeliveryEvent.Published -> Unit
                DeliveryEvent.OrderUpdated -> {
                    navController.previousBackStackEntry
                        ?.savedStateHandle
                        ?.set(Routes.DELIVERY_REFRESH_FLAG, true)
                }
            }
        }
    }

    LazyScreen(
        title = "",
        onBack = navController::popBackStack,
        actions = {
            IconButton(onClick = viewModel::refresh, enabled = !state.isLoading) {
                Icon(
                    imageVector = Icons.Rounded.Refresh,
                    contentDescription = stringResource(R.string.delivery_refresh),
                    tint = MaterialTheme.colorScheme.primary
                )
            }
        },
        contentPadding = PaddingValues(start = 20.dp, end = 20.dp, top = 4.dp, bottom = 32.dp),
        verticalArrangement = Arrangement.spacedBy(18.dp)
    ) {
        when {
            state.isLoading -> {
                item {
                    LingnanPageHeader(title = stringResource(R.string.delivery_detail_title))
                }
                item { DeliveryLoadingPane() }
            }
            !state.error.isNullOrBlank() && state.detail == null -> {
                item {
                    LingnanPageHeader(title = stringResource(R.string.delivery_detail_title))
                }
                item {
                    StatusBanner(
                        title = stringResource(R.string.load_failed),
                        body = state.error.orEmpty(),
                        icon = Icons.Rounded.LocalShipping
                    )
                }
            }
            state.detail == null -> {
                item {
                    LingnanPageHeader(title = stringResource(R.string.delivery_detail_title))
                }
                item {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(240.dp)
                    ) {
                        EmptyState(
                            icon = Icons.Rounded.LocalShipping,
                            category = EmptyCategory.LoadError,
                            message = stringResource(R.string.delivery_detail_missing),
                            modifier = Modifier.fillMaxSize()
                        )
                    }
                }
            }
            else -> {
                val detail = requireNotNull(state.detail)
                item {
                    LingnanPageHeader(
                        subtitle = deliveryRoleTitle(detail.detailType),
                        title = detail.order.taskName
                    )
                }
                item { DeliveryDetailHero(detail = detail) }
                item {
                    Column(modifier = Modifier.fillMaxWidth()) {
                        LingnanSectionTitle(title = stringResource(R.string.delivery_section_order))
                        Spacer(modifier = Modifier.height(4.dp))
                        LingnanInfoRow(
                            label = stringResource(R.string.delivery_info_role),
                            value = deliveryRoleTitle(detail.detailType)
                        )
                        LingnanInfoRow(
                            label = stringResource(R.string.delivery_info_publisher),
                            value = detail.order.displayName
                        )
                        LingnanInfoRow(
                            label = stringResource(R.string.delivery_info_pickup_place),
                            value = detail.order.company
                        )
                        LingnanInfoRow(
                            label = stringResource(R.string.delivery_info_address),
                            value = detail.order.address
                        )
                        LingnanInfoRow(
                            label = stringResource(R.string.delivery_info_phone),
                            value = if (detail.canViewSensitiveInfo) {
                                detail.order.contactPhone
                            } else {
                                maskSensitive(detail.order.contactPhone)
                            }
                        )
                        LingnanInfoRow(
                            label = stringResource(R.string.delivery_info_pickup_code),
                            value = if (detail.canViewSensitiveInfo) {
                                detail.order.pickupCode
                            } else {
                                maskSensitive(detail.order.pickupCode)
                            }
                        )
                        LingnanInfoRow(
                            label = stringResource(R.string.delivery_info_reward),
                            value = "¥%.2f".format(detail.order.price),
                            valueColor = MaterialTheme.extendedColors.warmAccent
                        )
                        LingnanInfoRow(
                            label = stringResource(R.string.delivery_info_time),
                            value = detail.order.orderTime
                        )
                        if (detail.order.remarks.isNotBlank()) {
                            LingnanInfoRow(
                                label = stringResource(R.string.delivery_info_remarks),
                                value = detail.order.remarks
                            )
                        }
                    }
                }
                detail.trade?.let { trade ->
                    item {
                        Column(modifier = Modifier.fillMaxWidth()) {
                            LingnanSectionTitle(title = stringResource(R.string.delivery_section_trade))
                            Spacer(modifier = Modifier.height(4.dp))
                            LingnanInfoRow(
                                label = stringResource(R.string.delivery_info_runner),
                                value = trade.displayName
                            )
                            LingnanInfoRow(
                                label = stringResource(R.string.delivery_info_accept_time),
                                value = trade.createTime
                            )
                        }
                    }
                }
                item {
                    Column(
                        modifier = Modifier.fillMaxWidth(),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        LingnanSectionTitle(title = stringResource(R.string.delivery_section_action))
                        if (!detail.canViewSensitiveInfo) {
                            Text(
                                text = stringResource(R.string.delivery_sensitive_hint),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        if (detail.canAccept) {
                            TintButton(
                                text = stringResource(R.string.delivery_accept_action),
                                onClick = viewModel::acceptOrder,
                                enabled = !state.isSubmitting,
                                modifier = Modifier.fillMaxWidth()
                            )
                        }
                        if (detail.canComplete && detail.trade != null) {
                            GhostButton(
                                text = stringResource(R.string.delivery_complete_action),
                                onClick = { showCompleteConfirmation = true },
                                enabled = !state.isSubmitting,
                                modifier = Modifier.fillMaxWidth(),
                                borderColor = MaterialTheme.colorScheme.primary,
                                contentColor = MaterialTheme.colorScheme.primary
                            )
                            Text(
                                text = stringResource(R.string.delivery_complete_hint),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
            }
        }
    }

    if (showCompleteConfirmation) {
        AlertDialog(
            onDismissRequest = { showCompleteConfirmation = false },
            title = { Text(text = stringResource(R.string.delivery_complete_action)) },
            text = { Text(text = stringResource(R.string.delivery_complete_hint)) },
            confirmButton = {
                TextButton(
                    onClick = {
                        showCompleteConfirmation = false
                        state.detail?.trade?.let { trade ->
                            viewModel.finishTrade(trade.tradeId)
                        }
                    }
                ) {
                    Text(text = stringResource(R.string.delivery_complete_action))
                }
            },
            dismissButton = {
                TextButton(onClick = { showCompleteConfirmation = false }) {
                    Text(text = stringResource(android.R.string.cancel))
                }
            }
        )
    }
}

@Composable
fun DeliveryMineScreen(navController: NavHostController) {
    val viewModel: DeliveryMineViewModel = hiltViewModel()
    val state by viewModel.state.collectAsStateWithLifecycle()
    val savedStateHandle = navController.currentBackStackEntry?.savedStateHandle
    val mineTabs = DeliveryMineTab.entries
    val mineTabLabels = listOf(
        "${stringResource(R.string.delivery_mine_tab_published)} (${state.summary.published.size})",
        "${stringResource(R.string.delivery_mine_tab_accepted)} (${state.summary.accepted.size})"
    )

    LaunchedEffect(savedStateHandle) {
        savedStateHandle?.getStateFlow(Routes.DELIVERY_REFRESH_FLAG, false)?.collectLatest { needsRefresh ->
            if (needsRefresh) {
                viewModel.refresh()
                savedStateHandle[Routes.DELIVERY_REFRESH_FLAG] = false
            }
        }
    }

    LazyScreen(
        title = "",
        onBack = navController::popBackStack,
        actions = {
            IconButton(onClick = viewModel::refresh, enabled = !state.isLoading) {
                Icon(
                    imageVector = Icons.Rounded.Refresh,
                    contentDescription = stringResource(R.string.delivery_refresh),
                    tint = MaterialTheme.colorScheme.primary
                )
            }
        },
        contentPadding = PaddingValues(start = 20.dp, end = 20.dp, top = 4.dp, bottom = 32.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        item {
            LingnanPageHeader(
                subtitle = stringResource(R.string.delivery_mine_subtitle),
                title = stringResource(R.string.delivery_mine_title)
            )
        }
        item {
            LingnanUnderlineTabs(
                labels = mineTabLabels,
                selectedIndex = mineTabs.indexOf(state.selectedTab).coerceAtLeast(0),
                onSelect = { index -> viewModel.selectTab(mineTabs[index]) }
            )
        }
        item {
            DeliveryFilterRow(
                selectedFilter = state.selectedFilter,
                onSelect = viewModel::selectFilter
            )
        }
        if (!state.error.isNullOrBlank()) {
            item {
                StatusBanner(
                    title = stringResource(R.string.load_failed),
                    body = state.error.orEmpty(),
                    icon = Icons.Rounded.LocalShipping
                )
            }
        }
        when {
            state.isLoading && state.summary.published.isEmpty() && state.summary.accepted.isEmpty() -> {
                item { DeliveryLoadingPane() }
            }
            state.visibleOrders.isEmpty() -> item {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(240.dp)
                ) {
                    EmptyState(
                        icon = Icons.Rounded.LocalShipping,
                        category = EmptyCategory.Life,
                        message = stringResource(R.string.delivery_mine_empty),
                        modifier = Modifier.fillMaxSize()
                    )
                }
            }
            else -> {
                items(state.visibleOrders, key = { it.orderId }) { order ->
                    DeliveryOrderRow(
                        order = order,
                        onClick = { navController.navigate(Routes.deliveryDetail(order.orderId)) }
                    )
                }
            }
        }
    }
}

@Composable
fun DeliveryPublishScreen(navController: NavHostController) {
    val context = LocalContext.current
    val viewModel: DeliveryPublishViewModel = hiltViewModel()
    val state by viewModel.state.collectAsStateWithLifecycle()
    val fieldColors = lingnanTextFieldColors()
    var pickupPlace by rememberSaveable { mutableStateOf("") }
    var pickupNumber by rememberSaveable { mutableStateOf("") }
    var phone by rememberSaveable { mutableStateOf("") }
    var rewardText by rememberSaveable { mutableStateOf("") }
    var address by rememberSaveable { mutableStateOf("") }
    var remarks by rememberSaveable { mutableStateOf("") }

    LaunchedEffect(viewModel) {
        viewModel.events.collectLatest { event ->
            when (event) {
                is DeliveryEvent.ShowMessage -> {
                    Toast.makeText(context, event.message, Toast.LENGTH_LONG).show()
                }
                DeliveryEvent.Published -> {
                    navController.previousBackStackEntry
                        ?.savedStateHandle
                        ?.set(Routes.DELIVERY_REFRESH_FLAG, true)
                    navController.popBackStack()
                }
                DeliveryEvent.OrderUpdated -> Unit
            }
        }
    }

    LazyScreen(
        title = "",
        onBack = navController::popBackStack,
        contentPadding = PaddingValues(start = 20.dp, end = 20.dp, top = 4.dp, bottom = 32.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        item {
            LingnanPageHeader(
                subtitle = stringResource(R.string.delivery_title),
                title = stringResource(R.string.delivery_publish_title)
            )
        }
        item {
            Text(
                text = stringResource(R.string.delivery_publish_subtitle),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
        item {
            Column(
                modifier = Modifier.fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                OutlinedTextField(
                    value = pickupPlace,
                    onValueChange = { pickupPlace = it },
                    modifier = Modifier.fillMaxWidth(),
                    singleLine = true,
                    shape = LingnanFieldShape,
                    colors = fieldColors,
                    keyboardOptions = KeyboardOptions(imeAction = ImeAction.Next),
                    label = { Text(text = stringResource(R.string.delivery_publish_pickup_place)) }
                )
                OutlinedTextField(
                    value = pickupNumber,
                    onValueChange = { pickupNumber = it },
                    modifier = Modifier.fillMaxWidth(),
                    singleLine = true,
                    shape = LingnanFieldShape,
                    colors = fieldColors,
                    keyboardOptions = KeyboardOptions(imeAction = ImeAction.Next),
                    label = { Text(text = stringResource(R.string.delivery_publish_pickup_code)) }
                )
                OutlinedTextField(
                    value = phone,
                    onValueChange = { phone = it },
                    modifier = Modifier.fillMaxWidth(),
                    singleLine = true,
                    shape = LingnanFieldShape,
                    colors = fieldColors,
                    keyboardOptions = KeyboardOptions(
                        keyboardType = KeyboardType.Phone,
                        imeAction = ImeAction.Next
                    ),
                    label = { Text(text = stringResource(R.string.delivery_publish_phone)) }
                )
                OutlinedTextField(
                    value = rewardText,
                    onValueChange = { rewardText = it },
                    modifier = Modifier.fillMaxWidth(),
                    singleLine = true,
                    shape = LingnanFieldShape,
                    colors = fieldColors,
                    keyboardOptions = KeyboardOptions(
                        keyboardType = KeyboardType.Decimal,
                        imeAction = ImeAction.Next
                    ),
                    label = { Text(text = stringResource(R.string.delivery_publish_reward)) }
                )
                OutlinedTextField(
                    value = address,
                    onValueChange = { address = it },
                    modifier = Modifier.fillMaxWidth(),
                    singleLine = true,
                    shape = LingnanFieldShape,
                    colors = fieldColors,
                    keyboardOptions = KeyboardOptions(imeAction = ImeAction.Next),
                    label = { Text(text = stringResource(R.string.delivery_publish_address)) }
                )
                OutlinedTextField(
                    value = remarks,
                    onValueChange = { remarks = it },
                    modifier = Modifier.fillMaxWidth(),
                    minLines = 3,
                    shape = LingnanFieldShape,
                    colors = fieldColors,
                    label = { Text(text = stringResource(R.string.delivery_publish_remarks)) }
                )
                Spacer(modifier = Modifier.height(4.dp))
                TintButton(
                    text = if (state.isSubmitting) {
                        stringResource(R.string.delivery_publish_submitting)
                    } else {
                        stringResource(R.string.delivery_publish_submit)
                    },
                    onClick = {
                        viewModel.publish(
                            pickupPlace = pickupPlace,
                            pickupNumber = pickupNumber,
                            phone = phone,
                            rewardText = rewardText,
                            address = address,
                            remarks = remarks
                        )
                    },
                    enabled = !state.isSubmitting,
                    modifier = Modifier.fillMaxWidth()
                )
            }
        }
    }
}

@Composable
private fun DeliveryFilterRow(
    selectedFilter: DeliveryFilter,
    onSelect: (DeliveryFilter) -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .horizontalScroll(rememberScrollState()),
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        DeliveryFilter.entries.forEach { filter ->
            LingnanPillChip(
                text = deliveryFilterLabel(filter),
                selected = selectedFilter == filter,
                onClick = { onSelect(filter) },
                surfaceUnselected = true
            )
        }
    }
}

@Composable
private fun DeliveryDetailHero(detail: DeliveryOrderDetail) {
    SurfaceCard(
        modifier = Modifier.fillMaxWidth(),
        contentPadding = PaddingValues(horizontal = 18.dp, vertical = 16.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = "¥%.2f".format(detail.order.price),
                style = LingnanTypography.pageTitle.withTabularNumbers(),
                color = MaterialTheme.extendedColors.warmAccent
            )
            LingnanStatusTag(
                text = deliveryStateLabel(detail.order.state),
                tone = deliveryStateTone(detail.order.state)
            )
        }
        Spacer(modifier = Modifier.height(6.dp))
        Text(
            text = "${detail.order.company} → ${detail.order.address}",
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurface
        )
        Spacer(modifier = Modifier.height(4.dp))
        Text(
            text = deliveryStatusDescription(detail),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Spacer(modifier = Modifier.height(4.dp))
        Text(
            text = detail.order.orderTime,
            style = MaterialTheme.typography.labelMedium.withTabularNumbers(),
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}

@Composable
private fun DeliveryOrderRow(
    order: DeliveryOrder,
    onClick: () -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(role = Role.Button, onClick = onClick)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(vertical = 12.dp),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(3.dp)
            ) {
                Text(
                    text = order.taskName,
                    style = MaterialTheme.typography.bodyMedium.copy(
                        fontSize = 15.sp,
                        lineHeight = 21.sp,
                        fontWeight = FontWeight.Medium
                    ),
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = "${order.company} → ${order.address}",
                    style = MaterialTheme.typography.bodySmall.copy(
                        fontSize = 13.sp,
                        lineHeight = 18.sp
                    ),
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                if (order.orderTime.isNotBlank()) {
                    Text(
                        text = order.orderTime,
                        style = MaterialTheme.typography.labelSmall.withTabularNumbers(),
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
            Column(
                horizontalAlignment = Alignment.End,
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                Text(
                    text = "¥%.2f".format(order.price),
                    style = MaterialTheme.typography.titleMedium.copy(
                        fontFamily = FontFamily.Serif,
                        fontSize = 16.sp,
                        fontWeight = FontWeight.SemiBold
                    ).withTabularNumbers(),
                    color = MaterialTheme.extendedColors.warmAccent,
                    maxLines = 1
                )
                LingnanStatusTag(
                    text = deliveryStateLabel(order.state),
                    tone = deliveryStateTone(order.state)
                )
            }
        }
        HorizontalDivider(
            thickness = 1.dp,
            color = MaterialTheme.colorScheme.outlineVariant
        )
    }
}

private fun deliveryStateTone(state: DeliveryOrderState): LingnanTagTone {
    return when (state) {
        DeliveryOrderState.PENDING -> LingnanTagTone.KAPOK
        DeliveryOrderState.DELIVERING -> LingnanTagTone.PRIMARY
        DeliveryOrderState.COMPLETED,
        DeliveryOrderState.UNKNOWN -> LingnanTagTone.NEUTRAL
    }
}

@Composable
private fun deliveryStatusDescription(detail: DeliveryOrderDetail): String {
    return when (detail.order.state) {
        DeliveryOrderState.PENDING -> when (detail.detailType) {
            0 -> stringResource(R.string.delivery_status_pending_publisher)
            else -> stringResource(R.string.delivery_status_pending_visitor)
        }

        DeliveryOrderState.DELIVERING -> when (detail.detailType) {
            0 -> stringResource(R.string.delivery_status_delivering_publisher)
            3 -> stringResource(R.string.delivery_status_delivering_runner)
            else -> stringResource(R.string.delivery_status_delivering_desc)
        }

        DeliveryOrderState.UNKNOWN -> "—"
        DeliveryOrderState.COMPLETED -> stringResource(R.string.delivery_status_completed_any)
    }
}

private fun maskSensitive(value: String): String {
    if (value.length <= 4) {
        return "*".repeat(value.length.coerceAtLeast(3))
    }
    return "*".repeat((value.length - 4).coerceAtLeast(3)) + value.takeLast(4)
}

@Composable
private fun deliveryFilterLabel(filter: DeliveryFilter): String {
    return when (filter) {
        DeliveryFilter.ALL -> stringResource(R.string.delivery_filter_all)
        DeliveryFilter.PENDING -> stringResource(R.string.delivery_filter_pending)
        DeliveryFilter.DELIVERING -> stringResource(R.string.delivery_filter_delivering)
        DeliveryFilter.COMPLETED -> stringResource(R.string.delivery_filter_completed)
    }
}

@Composable
private fun deliveryStateLabel(state: DeliveryOrderState): String {
    return when (state) {
        DeliveryOrderState.PENDING -> stringResource(R.string.delivery_state_pending)
        DeliveryOrderState.DELIVERING -> stringResource(R.string.delivery_state_delivering)
        DeliveryOrderState.UNKNOWN -> "—"
        DeliveryOrderState.COMPLETED -> stringResource(R.string.delivery_state_completed)
    }
}

@Composable
private fun deliveryRoleTitle(detailType: Int): String {
    return when (detailType) {
        0 -> stringResource(R.string.delivery_role_publisher)
        3 -> stringResource(R.string.delivery_role_runner)
        else -> stringResource(R.string.delivery_role_visitor)
    }
}

@Composable
private fun DeliveryLoadingPane() {
    SurfaceCard(modifier = Modifier.fillMaxWidth()) {
        ShimmerBox(modifier = Modifier.fillMaxWidth(0.4f), height = 24.dp)
        Spacer(modifier = Modifier.size(12.dp))
        ShimmerBox(modifier = Modifier.fillMaxWidth(), height = 16.dp)
        Spacer(modifier = Modifier.size(10.dp))
        ShimmerBox(modifier = Modifier.fillMaxWidth(0.85f), height = 16.dp)
        Spacer(modifier = Modifier.size(10.dp))
        ShimmerBox(modifier = Modifier.fillMaxWidth(0.6f), height = 16.dp)
    }
}
