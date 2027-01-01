package cn.gdeiassistant.ui.card

import androidx.compose.foundation.background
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
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CreditCard
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SelectableDates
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
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.res.painterResource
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
import cn.gdeiassistant.ui.components.EmptyState
import cn.gdeiassistant.ui.components.GhostButton
import cn.gdeiassistant.ui.components.HairlineListRow
import cn.gdeiassistant.ui.components.LazyScreen
import cn.gdeiassistant.ui.components.LingnanSectionTitle
import cn.gdeiassistant.ui.components.ReloadForTranslation
import cn.gdeiassistant.ui.components.StatusBanner
import cn.gdeiassistant.ui.components.TintButton
import cn.gdeiassistant.ui.components.scenery.LingnanPageHeader
import cn.gdeiassistant.ui.navigation.Routes
import cn.gdeiassistant.ui.theme.AppShapes
import cn.gdeiassistant.ui.theme.LingnanTypography
import cn.gdeiassistant.ui.theme.extendedColors
import cn.gdeiassistant.ui.theme.withTabularNumbers
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneOffset
import java.time.format.DateTimeFormatter

private val CardStreetHeight = 52.dp

@Composable
fun CardScreen(navController: NavHostController) {
    val viewModel: CardViewModel = hiltViewModel()
    ReloadForTranslation(viewModel::refresh)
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
        contentPadding = PaddingValues(start = 20.dp, end = 20.dp, bottom = 32.dp),
        verticalArrangement = Arrangement.spacedBy(18.dp)
    ) {
        item {
            LingnanPageHeader(
                title = stringResource(R.string.card_title)
            )
        }
        item {
            CardFace(state = state)
        }
        item {
            CardFacts(state = state)
        }
        item {
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                TintButton(
                    text = stringResource(R.string.card_recharge),
                    onClick = onChargeClick,
                    modifier = Modifier.weight(1f)
                )
                GhostButton(
                    text = stringResource(R.string.card_lost),
                    onClick = onLostClick,
                    contentColor = MaterialTheme.colorScheme.onSurface,
                    modifier = Modifier.weight(1f)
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
            LingnanSectionTitle(
                title = stringResource(R.string.card_recent_records),
                meta = state.selectedDate?.format(dateFormatter),
                trailing = {
                    TextButton(
                        onClick = { if (state.selectedDate == null) showDatePicker = true else onDateQuery(null) },
                        contentPadding = PaddingValues(start = 12.dp)
                    ) {
                        Text(
                            stringResource(
                                if (state.selectedDate == null) R.string.card_select_date else R.string.card_date_filter_clear
                            )
                        )
                    }
                }
            )
        }

        if (monthSections.isEmpty()) {
            item {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(220.dp)
                ) {
                    EmptyState(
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

/** The card itself: balance, holder and number over a tone-on-tone street of arcades. */
@Composable
private fun CardFace(state: CardUiState) {
    val colors = MaterialTheme.extendedColors
    val holderName = state.cardInfo?.name?.takeIf { it.isNotBlank() }
        ?: stringResource(R.string.card_holder_default)
    val street = painterResource(R.drawable.scenery_street_line)
    val streetTint = ColorFilter.tint(MaterialTheme.colorScheme.scrim)
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .clip(AppShapes.card)
            .background(colors.band)
            .drawBehind {
                val height = CardStreetHeight.toPx()
                val tile = Size(height * street.intrinsicSize.width / street.intrinsicSize.height, height)
                var left = 0f
                while (left < size.width) {
                    translate(left, size.height - height) {
                        with(street) { draw(tile, alpha = 0.28f, colorFilter = streetTint) }
                    }
                    left += tile.width
                }
            }
    ) {
        Column(modifier = Modifier.padding(start = 22.dp, end = 22.dp, top = 20.dp, bottom = CardStreetHeight + 14.dp)) {
            Text(
                text = stringResource(R.string.card_balance),
                style = MaterialTheme.typography.bodyMedium,
                color = colors.onBandMuted
            )
            Text(
                text = state.balanceText,
                style = LingnanTypography.keyNumber,
                color = colors.onBand
            )
            Row(
                modifier = Modifier.padding(top = 18.dp),
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Text(
                    text = holderName,
                    modifier = Modifier.weight(1f),
                    style = MaterialTheme.typography.bodyMedium,
                    color = colors.onBand,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = state.cardNumberText,
                    style = MaterialTheme.typography.bodyMedium.withTabularNumbers(),
                    color = colors.onBand
                )
            }
        }
    }
}

@Composable
private fun CardFacts(state: CardUiState) {
    val lost = state.cardInfo?.cardLostState == "1"
    val frozen = state.cardInfo?.cardFreezeState == "1"
    Column {
        CardFact(
            label = stringResource(R.string.home_interim_balance),
            value = state.cardInfo?.cardInterimBalance?.takeIf { it.isNotBlank() } ?: "\u2014"
        )
        CardFact(
            label = stringResource(R.string.card_status_title),
            value = stringResource(
                when {
                    lost -> R.string.card_status_lost
                    frozen -> R.string.home_card_status_frozen
                    else -> R.string.card_status_normal
                }
            ),
            warning = lost || frozen
        )
        if (lost) {
            Text(
                text = stringResource(R.string.card_notice_body),
                modifier = Modifier.padding(top = 10.dp),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

@Composable
private fun CardFact(label: String, value: String, warning: Boolean = false) {
    HairlineListRow(
        title = label,
        trailing = {
            Text(
                text = value,
                style = MaterialTheme.typography.bodyLarge.withTabularNumbers(),
                color = if (warning) MaterialTheme.extendedColors.warmAccent else MaterialTheme.colorScheme.onSurface
            )
        }
    )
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
