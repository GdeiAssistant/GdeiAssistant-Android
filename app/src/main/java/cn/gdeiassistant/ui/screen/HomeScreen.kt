package cn.gdeiassistant.ui.screen

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.wrapContentWidth
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.VerticalDivider
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.NavController
import cn.gdeiassistant.R
import cn.gdeiassistant.model.AnnouncementItem
import cn.gdeiassistant.model.Schedule
import cn.gdeiassistant.ui.components.ListRow
import cn.gdeiassistant.ui.components.ShimmerScreen
import cn.gdeiassistant.ui.components.StatusBanner
import cn.gdeiassistant.ui.components.TodayCourseRow
import cn.gdeiassistant.ui.components.isKapokSeason
import cn.gdeiassistant.ui.components.hairline
import cn.gdeiassistant.ui.home.HomeFeatureIcons
import cn.gdeiassistant.ui.home.HomeUiState
import cn.gdeiassistant.ui.home.HomeViewModel
import cn.gdeiassistant.ui.home.TodayHeadlineCopy
import cn.gdeiassistant.ui.home.todayHeadlineText
import cn.gdeiassistant.ui.schedule.presentation.WeekTick
import cn.gdeiassistant.ui.schedule.presentation.campusToday
import cn.gdeiassistant.ui.schedule.presentation.isDateInWeek
import cn.gdeiassistant.ui.schedule.presentation.weekTick
import cn.gdeiassistant.ui.navigation.AppFeature
import cn.gdeiassistant.ui.navigation.AppFeatureCatalog
import cn.gdeiassistant.ui.navigation.AppFeatureGroup
import cn.gdeiassistant.ui.navigation.Routes
import cn.gdeiassistant.ui.theme.AppShapes
import cn.gdeiassistant.ui.theme.AppSpacing
import cn.gdeiassistant.ui.theme.HomeScheduleType
import cn.gdeiassistant.ui.theme.withTabularNumbers
import java.time.LocalDate
import java.time.format.DateTimeFormatter

@Composable
fun HomeScreen(navController: NavController) {
    val viewModel: HomeViewModel = hiltViewModel()
    val state by viewModel.state.collectAsStateWithLifecycle()

    val datePattern = stringResource(R.string.home_date_format)
    val today = campusToday()
    val todayLabel = today.format(DateTimeFormatter.ofPattern(datePattern))
    // The cached current week is only trustworthy while today is still in the week it was fetched in.
    val weekIsCurrent = isDateInWeek(today, state.weekMonday)

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        contentWindowInsets = WindowInsets.safeDrawing.only(WindowInsetsSides.Top)
    ) { innerPadding ->
        if (state.isLoading) {
            ShimmerScreen(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding)
            )
        } else {
            BoxWithConstraints(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding)
            ) {
                val compact = maxWidth < 760.dp
                LazyColumn(
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(
                        start = AppSpacing.lg,
                        end = AppSpacing.lg,
                        top = AppSpacing.lg,
                        bottom = AppSpacing.xxxl
                    ),
                    verticalArrangement = Arrangement.spacedBy(22.dp)
                ) {
                    item {
                        HomeMasthead(
                            dateLabel = todayLabel,
                            state = state,
                            compact = compact,
                            showWeek = weekIsCurrent
                        )
                    }
                    if (state.currentWeek != null && weekIsCurrent && state.scheduleError == null) {
                        item {
                            TeachingWeekRuler(
                                currentWeek = state.currentWeek,
                                maxWeeks = state.maxWeeks
                            )
                        }
                    }
                    item {
                        TodaySection(
                            state = state,
                            compact = compact,
                            today = today,
                            onRetry = viewModel::refresh,
                            onOpenSchedule = { navController.navigate(Routes.SCHEDULE) }
                        )
                    }
                    val cardBalance = state.cardInfo?.cardBalance?.takeIf { it.isNotBlank() }
                    val todayCount = state.todayCourses.size.takeIf { state.scheduleError == null }
                    val noticeCount = state.notices.size.takeIf { state.notices.isNotEmpty() }
                    if (cardBalance != null || todayCount != null || noticeCount != null) {
                        item {
                            QuickStatusStrip(
                                cardBalance = cardBalance,
                                courseCount = todayCount,
                                noticeCount = noticeCount,
                                onOpenCard = { navController.navigate(Routes.CARD) },
                                onOpenSchedule = { navController.navigate(Routes.SCHEDULE) },
                                onOpenNotices = { navController.navigate(Routes.NOTICE_LIST) }
                            )
                        }
                    }
                    if (state.notices.isNotEmpty() || !state.noticeError.isNullOrBlank()) {
                        item {
                            NoticeSection(
                                notices = state.notices,
                                noticeError = state.noticeError,
                                onOpenAll = { navController.navigate(Routes.NOTICE_LIST) },
                                onOpenNotice = { notice -> navController.navigate(Routes.noticeDetail(notice.id)) }
                            )
                        }
                    }
                    AppFeatureGroup.entries.forEach { group ->
                        val features = AppFeatureCatalog.featuresFor(group)
                        if (features.isNotEmpty()) {
                            item {
                                FeatureGroupSection(
                                    group = group,
                                    features = features,
                                    compact = compact,
                                    onNavigate = { navController.navigate(it) }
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
private fun HomeMasthead(
    dateLabel: String,
    state: HomeUiState,
    compact: Boolean,
    showWeek: Boolean,
    modifier: Modifier = Modifier
) {
    val copy = TodayHeadlineCopy(
        none = stringResource(R.string.home_today_headline_none),
        one = stringResource(R.string.home_today_headline_one),
        many = stringResource(R.string.home_today_headline_many),
        oneWithRoom = stringResource(R.string.home_today_headline_one_room),
        manyWithRoom = stringResource(R.string.home_today_headline_many_room)
    )
    val title = if (state.scheduleError != null) {
        stringResource(R.string.home_today_schedule_title)
    } else {
        todayHeadlineText(state.todayCourses, copy)
    }
    val currentWeek = state.currentWeek.takeIf { showWeek }
    Column(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 2.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(6.dp)
                    .background(MaterialTheme.colorScheme.primary, CircleShape)
            )
            Text(
                text = dateLabel,
                style = HomeScheduleType.body.withTabularNumbers(),
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            if (currentWeek != null) {
                Text(
                    text = stringResource(R.string.home_week_label, currentWeek),
                    style = HomeScheduleType.sectionLabel,
                    color = MaterialTheme.colorScheme.primary
                )
            }
        }
        Text(
            text = title,
            modifier = Modifier.semantics { heading() },
            style = HomeScheduleType.homeTitle(compact),
            color = MaterialTheme.colorScheme.onBackground
        )
    }
}

/**
 * Twenty equal ticks: past in primary mixed with 45% of the line colour, current solid primary,
 * future in the line colour. Only weeks 1, 5, 10, 15 and 20 are numbered.
 */
@Composable
private fun TeachingWeekRuler(
    currentWeek: Int?,
    maxWeeks: Int,
    modifier: Modifier = Modifier
) {
    val slots = if (maxWeeks > 0) maxWeeks else 20
    val line = MaterialTheme.colorScheme.outlineVariant
    val primary = MaterialTheme.colorScheme.primary
    val description = stringResource(
        R.string.home_week_ruler_description,
        currentWeek ?: 0,
        slots
    )
    Column(
        modifier = modifier
            .fillMaxWidth()
            .padding(top = 18.dp)
            .semantics {
                contentDescription = description
                role = Role.Image
            },
        verticalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            (1..slots).forEach { week ->
                val color = when (weekTick(week, currentWeek)) {
                    WeekTick.PAST -> lerp(primary, line, 0.45f)
                    WeekTick.CURRENT -> primary
                    WeekTick.FUTURE -> line
                }
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .height(10.dp)
                        .background(color, AppShapes.small)
                )
            }
        }
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            (1..slots).forEach { week ->
                Box(
                    modifier = Modifier.weight(1f),
                    contentAlignment = Alignment.Center
                ) {
                    if (week in setOf(1, 5, 10, 15, 20) && week <= slots) {
                        // The tick is far narrower than a two-digit label at large font scales.
                        // Measure the label unbounded and centre it so it overflows the tick
                        // instead of being clipped to one character.
                        Text(
                            text = week.toString(),
                            style = HomeScheduleType.caption,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            textAlign = TextAlign.Center,
                            modifier = Modifier
                                .wrapContentWidth(Alignment.CenterHorizontally, unbounded = true)
                                .testTag("home.weekRuler.$week"),
                            maxLines = 1,
                            softWrap = false
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun TodaySection(
    state: HomeUiState,
    compact: Boolean,
    today: LocalDate,
    onRetry: () -> Unit,
    onOpenSchedule: () -> Unit,
    modifier: Modifier = Modifier
) {
    val unit = stringResource(R.string.home_section_unit)
    val roomFallback = stringResource(R.string.home_room_fallback)
    val firstLabel = stringResource(R.string.home_today_first_class)
    Column(modifier = modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        HomeSectionHeader(
            title = stringResource(R.string.home_today_section_title),
            action = {
                TextButton(onClick = onOpenSchedule) {
                    Text(stringResource(R.string.home_view_schedule))
                }
            }
        )
        HorizontalDivider(thickness = 1.dp, color = MaterialTheme.colorScheme.outlineVariant)
        when {
            state.scheduleError != null -> {
                StatusBanner(
                    title = stringResource(R.string.load_failed),
                    body = state.scheduleError,
                    icon = Icons.Rounded.Refresh
                )
                TextButton(onClick = onRetry) {
                    Text(stringResource(R.string.grade_retry))
                }
            }
            state.todayCourses.isEmpty() -> {
                Text(
                    text = stringResource(R.string.home_today_schedule_empty_body),
                    style = HomeScheduleType.body,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(vertical = 14.dp)
                )
            }
            else -> {
                state.todayCourses.forEachIndexed { index, course ->
                    if (index > 0) {
                        HorizontalDivider(
                            thickness = 1.dp,
                            color = MaterialTheme.colorScheme.outlineVariant
                        )
                    }
                    TodayCourseRow(
                        course = course,
                        sectionUnit = unit,
                        roomFallback = roomFallback,
                        firstClassLabel = firstLabel,
                        isFirst = index == 0,
                        compact = compact,
                        onClick = onOpenSchedule,
                        seasonalAccent = index == 0 && isKapokSeason(today)
                    )
                }
            }
        }
    }
}

@Composable
private fun HomeSectionHeader(
    title: String,
    action: (@Composable () -> Unit)? = null
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = title,
            modifier = Modifier
                .weight(1f)
                .semantics { heading() },
            style = HomeScheduleType.sectionTitle,
            color = MaterialTheme.colorScheme.onSurface
        )
        action?.invoke()
    }
}

@Composable
private fun QuickStatusStrip(
    cardBalance: String?,
    courseCount: Int?,
    noticeCount: Int?,
    onOpenCard: () -> Unit,
    onOpenSchedule: () -> Unit,
    onOpenNotices: () -> Unit
) {
    val items = buildList {
        if (cardBalance != null) {
            add(Triple(stringResource(R.string.card_balance), "¥$cardBalance", onOpenCard))
        }
        if (courseCount != null) {
            add(Triple(stringResource(R.string.home_today_schedule_title), courseCount.toString(), onOpenSchedule))
        }
        if (noticeCount != null) {
            add(Triple(stringResource(R.string.home_system_notice_title), noticeCount.toString(), onOpenNotices))
        }
    }
    if (items.isEmpty()) return

    Column(modifier = Modifier.fillMaxWidth()) {
        HorizontalDivider(thickness = 1.dp, color = MaterialTheme.colorScheme.outlineVariant)
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(IntrinsicSize.Min)
        ) {
            items.forEachIndexed { index, (label, value, onClick) ->
                if (index > 0) {
                    VerticalDivider(
                        modifier = Modifier
                            .fillMaxHeight()
                            .padding(vertical = 12.dp),
                        thickness = 1.dp,
                        color = MaterialTheme.colorScheme.outlineVariant
                    )
                }
                Column(
                    modifier = Modifier
                        .weight(1f)
                        .clickable(role = Role.Button, onClick = onClick)
                        .padding(horizontal = 10.dp, vertical = 12.dp),
                    verticalArrangement = Arrangement.spacedBy(2.dp)
                ) {
                    Text(
                        text = value,
                        style = HomeScheduleType.sectionTitle.withTabularNumbers(),
                        color = if (index == 0 && cardBalance != null) {
                            MaterialTheme.colorScheme.primary
                        } else {
                            MaterialTheme.colorScheme.onSurface
                        },
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = label,
                        style = HomeScheduleType.sectionLabel,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
        }
        HorizontalDivider(thickness = 1.dp, color = MaterialTheme.colorScheme.outlineVariant)
    }
}

@Composable
private fun NoticeSection(
    notices: List<AnnouncementItem>,
    noticeError: String?,
    onOpenAll: () -> Unit,
    onOpenNotice: (AnnouncementItem) -> Unit
) {
    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        HomeSectionHeader(
            title = stringResource(R.string.home_system_notice_title),
            action = {
                TextButton(onClick = onOpenAll) {
                    Text(stringResource(R.string.home_view_all))
                }
            }
        )
        HorizontalDivider(thickness = 1.dp, color = MaterialTheme.colorScheme.outlineVariant)
        if (notices.isEmpty() && !noticeError.isNullOrBlank()) {
            Text(
                text = noticeError,
                modifier = Modifier.padding(vertical = 12.dp),
                style = HomeScheduleType.body,
                color = MaterialTheme.colorScheme.error
            )
            HorizontalDivider(thickness = 1.dp, color = MaterialTheme.colorScheme.outlineVariant)
        } else {
            notices.take(4).forEachIndexed { index, notice ->
                if (index > 0) {
                    HorizontalDivider(thickness = 1.dp, color = MaterialTheme.colorScheme.outlineVariant)
                }
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 54.dp)
                        .clickable(role = Role.Button, onClick = { onOpenNotice(notice) })
                        .padding(vertical = 10.dp),
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(
                        modifier = Modifier.weight(1f),
                        verticalArrangement = Arrangement.spacedBy(2.dp)
                    ) {
                        Text(
                            text = notice.title,
                            style = HomeScheduleType.body,
                            color = MaterialTheme.colorScheme.onSurface,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        if (notice.publishTime.isNotBlank()) {
                            Text(
                                text = notice.publishTime,
                                style = HomeScheduleType.caption,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                    Icon(
                        imageVector = Icons.AutoMirrored.Rounded.KeyboardArrowRight,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.7f)
                    )
                }
            }
            HorizontalDivider(thickness = 1.dp, color = MaterialTheme.colorScheme.outlineVariant)
        }
    }
}

@Composable
private fun FeatureGroupSection(
    group: AppFeatureGroup,
    features: List<AppFeature>,
    compact: Boolean,
    onNavigate: (String) -> Unit
) {
    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Text(
            text = stringResource(group.titleRes),
            style = HomeScheduleType.sectionLabel,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.semantics { heading() }
        )
        HorizontalDivider(thickness = 1.dp, color = MaterialTheme.colorScheme.outlineVariant)
        if (compact) {
            Column(modifier = Modifier.fillMaxWidth()) {
                features.forEachIndexed { index, feature ->
                    if (index > 0) {
                        HorizontalDivider(
                            thickness = 1.dp,
                            color = MaterialTheme.colorScheme.outlineVariant
                        )
                    }
                    FeatureRow(feature = feature, onClick = { onNavigate(feature.route) })
                }
            }
        } else {
            Column(
                modifier = Modifier.fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                features.chunked(4).forEach { rowItems ->
                    Row(modifier = Modifier.fillMaxWidth()) {
                        rowItems.forEach { feature ->
                            FeatureGridItem(
                                feature = feature,
                                onClick = { onNavigate(feature.route) },
                                modifier = Modifier.weight(1f)
                            )
                        }
                        repeat(4 - rowItems.size) { Spacer(Modifier.weight(1f)) }
                    }
                }
            }
        }
    }
}

@Composable
private fun FeatureRow(feature: AppFeature, onClick: () -> Unit) {
    ListRow(
        title = stringResource(feature.titleRes),
        icon = HomeFeatureIcons.forRoute(feature.route) ?: feature.icon,
        onClick = onClick,
        modifier = Modifier.testTag("home.entry.${feature.route}")
    )
}

@Composable
private fun FeatureGridItem(
    feature: AppFeature,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier
            .testTag("home.entry.${feature.route}")
            .heightIn(min = 82.dp)
            .clickable(role = Role.Button, onClick = onClick)
            .padding(horizontal = 4.dp, vertical = 8.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Surface(
            modifier = Modifier.size(44.dp),
            shape = AppShapes.button,
            color = MaterialTheme.colorScheme.surface,
            tonalElevation = 0.dp,
            shadowElevation = 0.dp,
            border = hairline()
        ) {
            Box(contentAlignment = Alignment.Center) {
                Icon(
                    imageVector = HomeFeatureIcons.forRoute(feature.route) ?: feature.icon,
                    contentDescription = stringResource(feature.titleRes),
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(21.dp)
                )
            }
        }
        Text(
            text = stringResource(feature.titleRes),
            style = HomeScheduleType.body,
            color = MaterialTheme.colorScheme.onSurface,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
            textAlign = TextAlign.Center
        )
    }
}
