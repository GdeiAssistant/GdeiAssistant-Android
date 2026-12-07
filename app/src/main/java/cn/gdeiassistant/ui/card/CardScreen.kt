package cn.gdeiassistant.ui.card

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
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AccountBalanceWallet
import androidx.compose.material.icons.rounded.CreditCard
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Report
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SelectableDates
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberDatePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.NavHostController
import cn.gdeiassistant.R
import cn.gdeiassistant.model.Card
import cn.gdeiassistant.ui.components.EmptyCategory
import cn.gdeiassistant.ui.components.EmptyState
import cn.gdeiassistant.ui.components.GhostButton
import cn.gdeiassistant.ui.components.LazyScreen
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
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneOffset
import java.time.format.DateTimeFormatter

private val CardActionIconShape = RoundedCornerShape(10.dp)

@Composable
fun CardScreen(navController: NavHostController) {
    val viewModel: CardViewModel = hiltViewModel()
    val state by viewModel.state.collectAsStateWithLifecycle()

    CardContent(
        state = state,
        onBack = navController::popBackStack,
        onRefresh = viewModel::refresh,
        onDateQuery = viewModel::queryByDate,
        onChargeClick = { navController.navigate(Routes.CHARGE) },
        onLostClick = { navController.navigate(Routes.LOST) }
    )
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun CardContent(
    state: CardUiState,
    onBack: () -> Unit,
    onRefresh: () -> Unit,
    onDateQuery: (LocalDate?) -> Unit,
    onChargeClick: () -> Unit,
    onLostClick: () -> Unit
) {
    val monthSections = state.recordsByMonth.toList().sortedByDescending { it.first }
    var showDatePicker by remember { mutableStateOf(false) }
    val dateFormatter = remember { DateTimeFormatter.ofPattern("yyyy-MM-dd") }

    LazyScreen(
        title = "",
        onBack = onBack,
        actions = {
            IconButton(onClick = onRefresh, enabled = !state.isLoading) {
                Icon(
                    imageVector = Icons.Rounded.Refresh,
                    contentDescription = stringResource(R.string.schedule_refresh),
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
                subtitle = stringResource(R.string.card_v4_eyebrow),
                title = stringResource(R.string.card_title)
            )
        }
        item {
            CardOverviewCard(state = state)
        }
        item {
            ActionRow(
                onChargeClick = onChargeClick,
                onLostClick = onLostClick
            )
        }
        item {
            SurfaceCard(modifier = Modifier.fillMaxWidth()) {
                Text(
                    text = stringResource(R.string.card_notice_title),
                    style = MaterialTheme.typography.titleSmall,
                    color = MaterialTheme.colorScheme.onSurface
                )
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    text = stringResource(R.string.card_notice_body),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }

        if (!state.error.isNullOrBlank()) {
            item {
                StatusBanner(
                    title = stringResource(R.string.load_failed),
                    body = state.error,
                    icon = Icons.Rounded.CreditCard
                )
            }
        }

        item {
            Column(
                modifier = Modifier.fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                LingnanSectionTitle(
                    title = stringResource(R.string.card_recent_records),
                    meta = state.selectedDate?.format(dateFormatter)
                )
                Text(
                    text = state.selectedDate?.format(dateFormatter)
                        ?: stringResource(R.string.card_recent_records_hint),
                    style = MaterialTheme.typography.bodySmall.withTabularNumbers(),
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    TintButton(
                        text = stringResource(R.string.card_select_date),
                        onClick = { showDatePicker = true },
                        modifier = Modifier.weight(1f)
                    )
                    GhostButton(
                        text = stringResource(R.string.card_date_filter_clear),
                        onClick = { onDateQuery(null) },
                        enabled = state.selectedDate != null,
                        borderColor = MaterialTheme.colorScheme.outlineVariant,
                        contentColor = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.weight(1f)
                    )
                }
            }
        }

        if (monthSections.isEmpty()) {
            item {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(220.dp)
                ) {
                    EmptyState(
                        icon = Icons.Rounded.CreditCard,
                        category = EmptyCategory.Life,
                        message = stringResource(R.string.card_empty_records),
                        modifier = Modifier.fillMaxSize()
                    )
                }
            }
        } else {
            items(monthSections, key = { it.first }) { (month, records) ->
                MonthSection(
                    title = month.ifBlank { stringResource(R.string.card_month_unknown) },
                    records = records
                )
            }
        }
    }

    if (showDatePicker) {
        val todayMillis = remember {
            LocalDate.now().atStartOfDay(ZoneOffset.UTC).toInstant().toEpochMilli()
        }
        val datePickerState = rememberDatePickerState(
            initialSelectedDateMillis = state.selectedDate
                ?.atStartOfDay(ZoneOffset.UTC)?.toInstant()?.toEpochMilli(),
            selectableDates = object : SelectableDates {
                override fun isSelectableDate(utcTimeMillis: Long): Boolean = utcTimeMillis <= todayMillis
            }
        )
        DatePickerDialog(
            onDismissRequest = { showDatePicker = false },
            confirmButton = {
                TextButton(onClick = {
                    showDatePicker = false
                    val millis = datePickerState.selectedDateMillis
                    val date = millis?.let {
                        Instant.ofEpochMilli(it).atZone(ZoneOffset.UTC).toLocalDate()
                    }
                    onDateQuery(date)
                }) {
                    Text(stringResource(R.string.card_date_filter_confirm))
                }
            },
            dismissButton = {
                TextButton(onClick = { showDatePicker = false }) {
                    Text(stringResource(R.string.back))
                }
            }
        ) {
            DatePicker(state = datePickerState)
        }
    }
}

@Composable
private fun CardOverviewCard(state: CardUiState) {
    val holderName = state.cardInfo?.name?.takeIf { it.isNotBlank() }
        ?: stringResource(R.string.card_holder_default)
    val lost = state.cardInfo?.cardLostState == "1"
    val frozen = state.cardInfo?.cardFreezeState == "1"
    val cardStatusText = when {
        lost -> stringResource(R.string.card_status_lost)
        frozen -> stringResource(R.string.home_card_status_frozen)
        else -> stringResource(R.string.card_status_normal)
    }
    val statusTone = if (lost || frozen) LingnanTagTone.KAPOK else LingnanTagTone.PRIMARY
    val interimBalance = state.cardInfo?.cardInterimBalance?.takeIf { it.isNotBlank() } ?: "—"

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
                text = "${stringResource(R.string.card_balance)} · $holderName",
                style = MaterialTheme.typography.bodySmall.copy(fontSize = 13.sp),
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f)
            )
            Spacer(modifier = Modifier.width(8.dp))
            LingnanStatusTag(text = cardStatusText, tone = statusTone)
        }
        Spacer(modifier = Modifier.height(4.dp))
        Text(
            text = state.balanceText,
            style = LingnanTypography.keyNumber,
            color = MaterialTheme.colorScheme.onSurface
        )
        Spacer(modifier = Modifier.height(6.dp))
        Text(
            text = stringResource(R.string.card_number_status, state.cardNumberText, cardStatusText),
            style = MaterialTheme.typography.bodySmall.copy(fontSize = 13.sp).withTabularNumbers(),
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Spacer(modifier = Modifier.height(4.dp))
        Text(
            text = "${stringResource(R.string.home_interim_balance)} $interimBalance · ${stringResource(R.string.card_status_title)} $cardStatusText",
            style = MaterialTheme.typography.bodySmall.withTabularNumbers(),
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}

@Composable
private fun ActionRow(
    onChargeClick: () -> Unit,
    onLostClick: () -> Unit
) {
    Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
        CardActionTile(
            modifier = Modifier.weight(1f),
            icon = Icons.Rounded.AccountBalanceWallet,
            title = stringResource(R.string.card_recharge),
            subtitle = stringResource(R.string.card_action_charge_subtitle),
            iconContainer = MaterialTheme.colorScheme.primaryContainer,
            iconTint = MaterialTheme.colorScheme.onPrimaryContainer,
            onClick = onChargeClick
        )
        CardActionTile(
            modifier = Modifier.weight(1f),
            icon = Icons.Rounded.Report,
            title = stringResource(R.string.card_lost),
            subtitle = stringResource(R.string.card_action_lost_subtitle),
            iconContainer = MaterialTheme.colorScheme.errorContainer,
            iconTint = MaterialTheme.extendedColors.warmAccent,
            onClick = onLostClick
        )
    }
}

@Composable
private fun CardActionTile(
    modifier: Modifier = Modifier,
    icon: ImageVector,
    title: String,
    subtitle: String,
    iconContainer: Color,
    iconTint: Color,
    onClick: () -> Unit
) {
    SurfaceCard(
        modifier = modifier,
        onClick = onClick,
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 14.dp)
    ) {
        Surface(
            modifier = Modifier.size(36.dp),
            shape = CardActionIconShape,
            color = iconContainer,
            tonalElevation = 0.dp,
            shadowElevation = 0.dp
        ) {
            Box(contentAlignment = Alignment.Center) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = iconTint,
                    modifier = Modifier.size(18.dp)
                )
            }
        }
        Spacer(modifier = Modifier.height(10.dp))
        Text(
            text = title,
            style = MaterialTheme.typography.titleSmall,
            color = MaterialTheme.colorScheme.onSurface,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
        Spacer(modifier = Modifier.height(2.dp))
        Text(
            text = subtitle,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis
        )
    }
}

@Composable
private fun MonthSection(
    title: String,
    records: List<Card>
) {
    Column(modifier = Modifier.fillMaxWidth()) {
        LingnanSectionTitle(title = title)
        Spacer(modifier = Modifier.height(4.dp))
        records.forEach { record ->
            RecordRow(record = record)
        }
    }
}

@Composable
private fun RecordRow(record: Card) {
    val amount = record.tradePrice.orEmpty().ifBlank { "0.00" }
    val isTopUp = amount.startsWith("+") || (!amount.startsWith("-") && (amount.toDoubleOrNull() ?: 0.0) > 0.0)
    val amountColor = if (isTopUp) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onBackground
    val tradeTitle = record.tradeName?.takeIf { it.isNotBlank() }
        ?: stringResource(R.string.card_record_default)
    val merchant = record.merchantName?.takeIf { it.isNotBlank() }
        ?: stringResource(R.string.card_merchant_unknown)
    val timeText = record.tradeTime?.takeIf { it.isNotBlank() } ?: "—"
    val balanceLabel = stringResource(R.string.card_record_balance, record.accountBalance ?: "—")

    Column(modifier = Modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(vertical = 12.dp),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(2.dp)
            ) {
                Text(
                    text = tradeTitle,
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
                    text = "$merchant · $timeText",
                    style = MaterialTheme.typography.bodySmall.withTabularNumbers(),
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            Column(
                horizontalAlignment = Alignment.End,
                verticalArrangement = Arrangement.spacedBy(2.dp)
            ) {
                Text(
                    text = amount,
                    style = MaterialTheme.typography.bodyMedium.copy(
                        fontSize = 15.sp,
                        fontWeight = FontWeight.Medium
                    ).withTabularNumbers(),
                    color = amountColor,
                    textAlign = TextAlign.End,
                    maxLines = 1
                )
                Text(
                    text = balanceLabel,
                    style = MaterialTheme.typography.bodySmall.withTabularNumbers(),
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    textAlign = TextAlign.End,
                    maxLines = 1
                )
            }
        }
        HorizontalDivider(
            thickness = 1.dp,
            color = MaterialTheme.colorScheme.outlineVariant
        )
    }
}
