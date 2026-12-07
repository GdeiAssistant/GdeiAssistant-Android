package cn.gdeiassistant.ui.charge

import android.annotation.SuppressLint
import android.content.Context
import android.content.Intent
import android.webkit.CookieManager
import android.webkit.WebChromeClient
import android.webkit.WebResourceRequest
import android.webkit.WebView
import android.webkit.WebViewClient
import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Bolt
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.Payments
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.net.toUri
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.NavHostController
import cn.gdeiassistant.R
import cn.gdeiassistant.model.Charge
import cn.gdeiassistant.model.ChargeOrder
import cn.gdeiassistant.model.ChargeOrderStatuses
import cn.gdeiassistant.ui.components.AppTopBar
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
import cn.gdeiassistant.ui.components.StatusBanner
import cn.gdeiassistant.ui.components.SurfaceCard
import cn.gdeiassistant.ui.components.TintButton
import cn.gdeiassistant.ui.components.lingnanTextFieldColors
import cn.gdeiassistant.ui.theme.LingnanTypography
import cn.gdeiassistant.ui.theme.withTabularNumbers
import cn.gdeiassistant.ui.util.asString
import kotlinx.coroutines.flow.collectLatest

private val ChargeStepIconShape = RoundedCornerShape(10.dp)

@Composable
fun ChargeScreen(navController: NavHostController) {
    val context = LocalContext.current
    val viewModel: ChargeViewModel = hiltViewModel()
    val state by viewModel.state.collectAsStateWithLifecycle()

    LaunchedEffect(viewModel) {
        viewModel.events.collectLatest { event ->
            when (event) {
                is ChargeEvent.ShowMessage -> Toast.makeText(context, event.message, Toast.LENGTH_LONG).show()
            }
        }
    }

    ChargeContent(
        state = state,
        onNavigateBack = navController::popBackStack,
        onRefresh = viewModel::refresh,
        onAmountChange = viewModel::updateAmount,
        onPasswordChange = viewModel::updatePassword,
        onSubmit = viewModel::submitCharge,
        onRefreshOrders = viewModel::refreshChargeOrders,
        onExitPayment = viewModel::clearPaymentPage
    )
}

@Composable
private fun ChargeContent(
    state: ChargeUiState,
    onNavigateBack: () -> Unit,
    onRefresh: () -> Unit,
    onAmountChange: (String) -> Unit,
    onPasswordChange: (String) -> Unit,
    onSubmit: () -> Unit,
    onRefreshOrders: () -> Unit,
    onExitPayment: () -> Unit
) {
    val context = LocalContext.current
    val externalOpenFailedText = stringResource(R.string.charge_external_open_failed)
    val errorText = state.error?.asString()
    val isLost = state.cardInfo?.cardLostState == "1"
    val cardStatusText = if (isLost) {
        stringResource(R.string.card_status_lost)
    } else {
        stringResource(R.string.card_status_normal)
    }
    val holderName = state.cardInfo?.name?.takeIf { it.isNotBlank() }
        ?: stringResource(R.string.charge_account_fallback)
    val interimBalance = state.cardInfo?.cardInterimBalance?.takeIf { it.isNotBlank() } ?: "—"
    var paymentWebView by remember { mutableStateOf<WebView?>(null) }
    var paymentCanGoBack by remember { mutableStateOf(false) }

    BackHandler(enabled = state.paymentSession != null) {
        if (paymentCanGoBack) {
            paymentWebView?.goBack()
        } else {
            onExitPayment()
        }
    }

    DisposableEffect(state.paymentSession) {
        onDispose {
            paymentWebView?.stopLoading()
            paymentWebView?.destroy()
            paymentWebView = null
            paymentCanGoBack = false
        }
    }

    if (state.paymentSession != null) {
        PaymentScreen(
            session = state.paymentSession,
            order = state.currentPaymentOrder,
            onBack = {
                if (paymentCanGoBack) {
                    paymentWebView?.goBack()
                } else {
                    onExitPayment()
                }
            },
            onReload = { paymentWebView?.reload() },
            onBackToForm = onExitPayment,
            onWebViewCreated = { paymentWebView = it },
            onCanGoBackChanged = { paymentCanGoBack = it },
            onOpenExternalFailed = {
                Toast.makeText(context, externalOpenFailedText, Toast.LENGTH_LONG).show()
            }
        )
        return
    }

    LazyScreen(
        title = "",
        onBack = onNavigateBack,
        actions = {
            IconButton(onClick = onRefresh, enabled = !state.isLoading && !state.isSubmitting) {
                Icon(
                    imageVector = Icons.Rounded.Refresh,
                    contentDescription = stringResource(R.string.charge_refresh),
                    tint = MaterialTheme.colorScheme.primary
                )
            }
        },
        showLoadingPlaceholder = state.isLoading && state.cardInfo == null,
        contentPadding = PaddingValues(start = 20.dp, end = 20.dp, top = 4.dp, bottom = 32.dp),
        verticalArrangement = Arrangement.spacedBy(18.dp)
    ) {
        item {
            LingnanPageHeader(
                subtitle = holderName,
                title = stringResource(R.string.charge_title)
            )
        }
        item {
            ChargeOverviewCard(
                balance = state.balanceText,
                status = cardStatusText,
                isLost = isLost,
                cardNumber = state.cardNumber,
                interimBalance = interimBalance
            )
        }
        item {
            ChargeProcessSection()
        }
        state.latestOrder?.let { order ->
            item {
                ChargeOrderStatusCard(order = order)
            }
        }
        if (!errorText.isNullOrBlank()) {
            item {
                StatusBanner(
                    title = stringResource(R.string.load_failed),
                    body = errorText,
                    icon = Icons.Rounded.Payments
                )
            }
        }
        item {
            ChargeFormSection(
                state = state,
                onAmountChange = onAmountChange,
                onPasswordChange = onPasswordChange,
                onSubmit = onSubmit
            )
        }
        item {
            RecentChargeOrdersSection(
                orders = state.recentOrders,
                isLoading = state.isLoadingOrders,
                error = state.orderError?.asString(),
                onRefresh = onRefreshOrders
            )
        }
    }
}

@Composable
private fun ChargeOverviewCard(
    balance: String,
    status: String,
    isLost: Boolean,
    cardNumber: String,
    interimBalance: String
) {
    Column(
        modifier = Modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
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
                    text = stringResource(R.string.charge_current_balance),
                    style = MaterialTheme.typography.bodySmall.copy(fontSize = 13.sp),
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                LingnanStatusTag(
                    text = status,
                    tone = if (isLost) LingnanTagTone.KAPOK else LingnanTagTone.PRIMARY
                )
            }
            Spacer(modifier = Modifier.height(4.dp))
            Text(
                text = balance,
                style = LingnanTypography.keyNumber,
                color = MaterialTheme.colorScheme.onSurface
            )
            Spacer(modifier = Modifier.height(6.dp))
            Text(
                text = stringResource(R.string.charge_subtitle),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
        Column(modifier = Modifier.fillMaxWidth()) {
            LingnanInfoRow(
                label = stringResource(R.string.card_card_number),
                value = cardNumber
            )
            LingnanInfoRow(
                label = stringResource(R.string.card_interim_balance),
                value = interimBalance
            )
            LingnanInfoRow(
                label = stringResource(R.string.card_status),
                value = status
            )
        }
    }
}

@Composable
private fun ChargeProcessSection() {
    Column(
        modifier = Modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        LingnanSectionTitle(title = stringResource(R.string.charge_process_title))
        Text(
            text = stringResource(R.string.charge_process_hint),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            ProcessStep(
                icon = Icons.Rounded.Lock,
                title = stringResource(R.string.charge_step_verify),
                modifier = Modifier.weight(1f)
            )
            ProcessStep(
                icon = Icons.Rounded.Bolt,
                title = stringResource(R.string.charge_step_order),
                modifier = Modifier.weight(1f)
            )
            ProcessStep(
                icon = Icons.Rounded.Payments,
                title = stringResource(R.string.charge_step_payment),
                modifier = Modifier.weight(1f)
            )
        }
    }
}

@Composable
private fun ProcessStep(
    icon: ImageVector,
    title: String,
    modifier: Modifier = Modifier
) {
    SurfaceCard(
        modifier = modifier,
        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 14.dp)
    ) {
        Column(
            modifier = Modifier.fillMaxWidth(),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Surface(
                modifier = Modifier.size(34.dp),
                shape = ChargeStepIconShape,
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
            Text(
                text = title,
                style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Medium),
                color = MaterialTheme.colorScheme.onSurface,
                textAlign = TextAlign.Center,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
private fun ChargeFormSection(
    state: ChargeUiState,
    onAmountChange: (String) -> Unit,
    onPasswordChange: (String) -> Unit,
    onSubmit: () -> Unit
) {
    val fieldColors = lingnanTextFieldColors()

    Column(
        modifier = Modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        LingnanSectionTitle(title = stringResource(R.string.charge_input_title))
        Text(
            text = stringResource(R.string.charge_quick_amount_title),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            listOf("20", "50", "100", "200").forEach { preset ->
                LingnanPillChip(
                    text = preset,
                    selected = state.amount == preset,
                    onClick = { onAmountChange(preset) },
                    surfaceUnselected = true,
                    modifier = Modifier.weight(1f)
                )
            }
        }
        OutlinedTextField(
            value = state.amount,
            onValueChange = onAmountChange,
            modifier = Modifier.fillMaxWidth(),
            label = { Text(stringResource(R.string.charge_amount_hint)) },
            singleLine = true,
            shape = LingnanFieldShape,
            colors = fieldColors,
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
            trailingIcon = {
                Text(
                    text = stringResource(R.string.charge_currency_unit),
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        )
        Text(
            text = stringResource(R.string.charge_password_label),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        OutlinedTextField(
            value = state.password,
            onValueChange = onPasswordChange,
            modifier = Modifier.fillMaxWidth(),
            label = { Text(stringResource(R.string.charge_password_hint)) },
            singleLine = true,
            shape = LingnanFieldShape,
            colors = fieldColors,
            visualTransformation = PasswordVisualTransformation(),
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password)
        )
        TintButton(
            text = if (state.isSubmitting) {
                stringResource(R.string.charge_processing)
            } else {
                stringResource(R.string.charge_submit)
            },
            onClick = onSubmit,
            enabled = state.canSubmit,
            icon = if (state.isSubmitting) null else Icons.Rounded.Payments,
            modifier = Modifier.fillMaxWidth()
        )
    }
}

@Composable
private fun ChargeOrderStatusCard(
    order: ChargeOrder,
    modifier: Modifier = Modifier
) {
    SurfaceCard(
        modifier = modifier.fillMaxWidth(),
        contentPadding = PaddingValues(horizontal = 18.dp, vertical = 16.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.Top
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = stringResource(R.string.charge_order_status_title),
                    style = MaterialTheme.typography.titleSmall,
                    color = MaterialTheme.colorScheme.onSurface
                )
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    text = chargeOrderMessage(order),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            Spacer(modifier = Modifier.width(8.dp))
            LingnanStatusTag(
                text = chargeOrderStatusLabel(order.status),
                tone = chargeOrderTone(order.status)
            )
        }
        Spacer(modifier = Modifier.height(10.dp))
        Text(
            text = order.amount?.let { "$it${stringResource(R.string.charge_currency_unit)}" } ?: "—",
            style = LingnanTypography.cardTitle,
            color = MaterialTheme.colorScheme.onSurface
        )
        Spacer(modifier = Modifier.height(4.dp))
        Text(
            text = "${stringResource(R.string.charge_order_amount_label)} · ${stringResource(R.string.charge_order_updated_label)} ${
                order.updatedAt?.takeIf { it.isNotBlank() }
                    ?: order.createdAt?.takeIf { it.isNotBlank() }
                    ?: "—"
            }",
            style = MaterialTheme.typography.bodySmall.withTabularNumbers(),
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        val orderId = order.orderId?.takeIf { it.isNotBlank() }
        if (orderId != null) {
            Spacer(modifier = Modifier.height(6.dp))
            Text(
                text = stringResource(R.string.charge_order_id_label, orderId),
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                fontFamily = FontFamily.Monospace
            )
        }
        val retryAfter = order.retryAfter
        if (retryAfter != null && retryAfter > 0) {
            Spacer(modifier = Modifier.height(4.dp))
            Text(
                text = stringResource(R.string.charge_order_retry_after, retryAfter),
                style = MaterialTheme.typography.labelMedium.withTabularNumbers(),
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

@Composable
private fun RecentChargeOrdersSection(
    orders: List<ChargeOrder>,
    isLoading: Boolean,
    error: String?,
    onRefresh: () -> Unit
) {
    Column(
        modifier = Modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        LingnanSectionTitle(
            title = stringResource(R.string.charge_order_recent_title),
            trailing = {
                IconButton(onClick = onRefresh, enabled = !isLoading) {
                    Icon(
                        imageVector = Icons.Rounded.Refresh,
                        contentDescription = stringResource(R.string.charge_order_refresh),
                        tint = MaterialTheme.colorScheme.primary
                    )
                }
            }
        )
        Text(
            text = stringResource(R.string.charge_order_recent_hint),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        when {
            isLoading -> {
                SurfaceCard(modifier = Modifier.fillMaxWidth()) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        CircularProgressIndicator(modifier = Modifier.size(20.dp), strokeWidth = 2.dp)
                        Text(
                            text = stringResource(R.string.charge_processing),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }

            !error.isNullOrBlank() -> {
                Text(
                    text = error,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.error
                )
            }

            orders.isEmpty() -> {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(200.dp)
                ) {
                    EmptyState(
                        icon = Icons.Rounded.Payments,
                        category = EmptyCategory.Life,
                        message = stringResource(R.string.charge_order_empty),
                        modifier = Modifier.fillMaxSize()
                    )
                }
            }

            else -> {
                Column(modifier = Modifier.fillMaxWidth()) {
                    orders.forEach { order ->
                        ChargeOrderRow(order = order)
                    }
                }
            }
        }
    }
}

@Composable
private fun ChargeOrderRow(order: ChargeOrder) {
    val orderTimeText = order.updatedAt?.takeIf { it.isNotBlank() }
        ?: order.createdAt?.takeIf { it.isNotBlank() }

    Column(modifier = Modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(vertical = 12.dp),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            verticalAlignment = Alignment.Top
        ) {
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(3.dp)
            ) {
                Text(
                    text = order.amount?.let { "$it${stringResource(R.string.charge_currency_unit)}" } ?: "—",
                    style = MaterialTheme.typography.titleSmall.withTabularNumbers(),
                    color = MaterialTheme.colorScheme.onSurface
                )
                Text(
                    text = chargeOrderMessage(order),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                if (orderTimeText != null) {
                    Text(
                        text = orderTimeText,
                        style = MaterialTheme.typography.labelMedium.withTabularNumbers(),
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
            LingnanStatusTag(
                text = chargeOrderStatusLabel(order.status),
                tone = chargeOrderTone(order.status)
            )
        }
        HorizontalDivider(
            thickness = 1.dp,
            color = MaterialTheme.colorScheme.outlineVariant
        )
    }
}

private fun chargeOrderTone(status: String?): LingnanTagTone {
    return when (status?.uppercase()) {
        ChargeOrderStatuses.FAILED -> LingnanTagTone.KAPOK
        ChargeOrderStatuses.PAYMENT_SESSION_CREATED,
        ChargeOrderStatuses.PROCESSING,
        ChargeOrderStatuses.CREATED -> LingnanTagTone.PRIMARY
        else -> LingnanTagTone.NEUTRAL
    }
}

@Composable
private fun chargeOrderStatusLabel(status: String?): String {
    return when (status?.uppercase()) {
        ChargeOrderStatuses.CREATED -> stringResource(R.string.charge_order_status_label_created)
        ChargeOrderStatuses.PROCESSING -> stringResource(R.string.charge_order_status_label_processing)
        ChargeOrderStatuses.PAYMENT_SESSION_CREATED -> stringResource(R.string.charge_order_status_label_payment_session_created)
        ChargeOrderStatuses.FAILED -> stringResource(R.string.charge_order_status_label_failed)
        ChargeOrderStatuses.UNKNOWN -> stringResource(R.string.charge_order_status_label_unknown)
        ChargeOrderStatuses.MANUAL_REVIEW -> stringResource(R.string.charge_order_status_label_manual_review)
        else -> stringResource(R.string.charge_order_status_label_unknown)
    }
}

@Composable
private fun chargeOrderMessage(order: ChargeOrder): String {
    return when (order.status?.uppercase()) {
        ChargeOrderStatuses.CREATED -> stringResource(R.string.charge_order_status_created)
        ChargeOrderStatuses.PROCESSING -> stringResource(R.string.charge_order_status_processing)
        ChargeOrderStatuses.PAYMENT_SESSION_CREATED -> stringResource(R.string.charge_order_status_payment_session_created)
        ChargeOrderStatuses.FAILED -> stringResource(R.string.charge_order_status_failed)
        ChargeOrderStatuses.UNKNOWN -> stringResource(R.string.charge_order_status_unknown)
        ChargeOrderStatuses.MANUAL_REVIEW -> stringResource(R.string.charge_order_status_manual_review)
        else -> stringResource(R.string.charge_order_status_fallback)
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun PaymentScreen(
    session: Charge,
    order: ChargeOrder?,
    onBack: () -> Unit,
    onReload: () -> Unit,
    onBackToForm: () -> Unit,
    onWebViewCreated: (WebView) -> Unit,
    onCanGoBackChanged: (Boolean) -> Unit,
    onOpenExternalFailed: () -> Unit
) {
    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        topBar = {
            AppTopBar(
                title = stringResource(R.string.charge_payment_title),
                onBackClick = onBack,
                actions = {
                    IconButton(onClick = onReload) {
                        Icon(
                            imageVector = Icons.Rounded.Refresh,
                            contentDescription = stringResource(R.string.charge_refresh),
                            tint = MaterialTheme.colorScheme.primary
                        )
                    }
                }
            )
        }
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .padding(horizontal = 20.dp, vertical = 16.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            SurfaceCard(modifier = Modifier.fillMaxWidth()) {
                LingnanStatusTag(
                    text = stringResource(R.string.charge_payment_badge),
                    tone = LingnanTagTone.PRIMARY
                )
                Spacer(modifier = Modifier.height(10.dp))
                Text(
                    text = stringResource(R.string.charge_payment_subtitle),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Spacer(modifier = Modifier.height(12.dp))
                GhostButton(
                    text = stringResource(R.string.charge_back_to_form),
                    onClick = onBackToForm,
                    modifier = Modifier.fillMaxWidth()
                )
            }
            order?.let {
                ChargeOrderStatusCard(order = it)
            }
            PaymentPage(
                modifier = Modifier.weight(1f),
                session = session,
                onWebViewCreated = onWebViewCreated,
                onCanGoBackChanged = onCanGoBackChanged,
                onOpenExternalFailed = onOpenExternalFailed
            )
        }
    }
}

@SuppressLint("SetJavaScriptEnabled")
@Composable
private fun PaymentPage(
    modifier: Modifier,
    session: Charge,
    onWebViewCreated: (WebView) -> Unit,
    onCanGoBackChanged: (Boolean) -> Unit,
    onOpenExternalFailed: () -> Unit
) {
    val context = LocalContext.current

    SurfaceCard(
        modifier = modifier.fillMaxWidth(),
        contentPadding = PaddingValues(0.dp)
    ) {
        Box(modifier = Modifier.fillMaxSize()) {
            AndroidView(
                modifier = Modifier.fillMaxSize(),
                factory = { ctx ->
                    WebView(ctx).apply {
                        onWebViewCreated(this)
                        val cookieManager = CookieManager.getInstance()
                        cookieManager.setAcceptCookie(true)
                        cookieManager.removeAllCookies(null)
                        val allowedCookieDomains = setOf(
                            "alipay.com", ".alipay.com",
                            "alipayobjects.com", ".alipayobjects.com",
                            "epay.gdei.edu.cn", ".epay.gdei.edu.cn",
                            "ecard.gdei.edu.cn", ".ecard.gdei.edu.cn"
                        )
                        session.cookieList.orEmpty().forEach { cookie ->
                            val domain = cookie.domain.orEmpty()
                            if (domain.isNotBlank() && allowedCookieDomains.any { allowed ->
                                    domain.equals(allowed, ignoreCase = true)
                                            || (allowed.startsWith(".") && (domain.equals(allowed.removePrefix("."), ignoreCase = true) || domain.endsWith(allowed, ignoreCase = true)))
                                }) {
                                val cookieString = buildString {
                                    append(cookie.name.orEmpty())
                                    append('=')
                                    append(cookie.value.orEmpty())
                                    append("; domain=")
                                    append(domain)
                                }
                                cookieManager.setCookie(domain, cookieString)
                            }
                        }
                        cookieManager.flush()

                        settings.javaScriptEnabled = true
                        settings.domStorageEnabled = true
                        settings.mixedContentMode = android.webkit.WebSettings.MIXED_CONTENT_NEVER_ALLOW
                        settings.allowFileAccess = false
                        settings.allowContentAccess = false
                        settings.loadsImagesAutomatically = true
                        settings.loadWithOverviewMode = true
                        settings.useWideViewPort = true
                        settings.builtInZoomControls = true
                        settings.displayZoomControls = false
                        webChromeClient = object : WebChromeClient() {}
                        webViewClient = object : WebViewClient() {
                            override fun shouldOverrideUrlLoading(
                                view: WebView?,
                                request: WebResourceRequest?
                            ): Boolean {
                                val targetUrl = request?.url?.toString().orEmpty()
                                return handlePossibleExternalUrl(
                                    context = context,
                                    targetUrl = targetUrl,
                                    onFailed = onOpenExternalFailed
                                )
                            }

                            @Suppress("DEPRECATION", "OVERRIDE_DEPRECATION")
                            override fun shouldOverrideUrlLoading(view: WebView?, url: String?): Boolean {
                                return handlePossibleExternalUrl(
                                    context = context,
                                    targetUrl = url.orEmpty(),
                                    onFailed = onOpenExternalFailed
                                )
                            }

                            override fun onPageFinished(view: WebView?, url: String?) {
                                onCanGoBackChanged(view?.canGoBack() == true)
                            }
                        }
                        loadUrl(session.alipayURL.orEmpty())
                    }
                },
                update = { webView ->
                    onCanGoBackChanged(webView.canGoBack())
                }
            )

            AnimatedContent(
                targetState = session.alipayURL.isNullOrBlank(),
                label = "charge-payment-loading"
            ) { loading ->
                if (loading) {
                    Surface(
                        modifier = Modifier.fillMaxSize(),
                        color = MaterialTheme.colorScheme.surface
                    ) {
                        Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                CircularProgressIndicator()
                                Spacer(modifier = Modifier.height(12.dp))
                                Text(
                                    text = stringResource(R.string.charge_payment_loading),
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

private val ALLOWED_EXTERNAL_SCHEMES = setOf("alipays", "alipay", "weixin", "wechat")

private fun handlePossibleExternalUrl(
    context: Context,
    targetUrl: String,
    onFailed: () -> Unit
): Boolean {
    if (targetUrl.isBlank()) return false
    return if (targetUrl.startsWith("http://") || targetUrl.startsWith("https://")) {
        false
    } else {
        val scheme = targetUrl.toUri().scheme?.lowercase().orEmpty()
        if (scheme in ALLOWED_EXTERNAL_SCHEMES) {
            runCatching {
                context.startActivity(Intent(Intent.ACTION_VIEW, targetUrl.toUri()))
            }.onFailure {
                onFailed()
            }
        } else {
            onFailed()
        }
        true
    }
}
