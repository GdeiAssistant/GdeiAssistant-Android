package cn.gdeiassistant.ui.screen

import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.height
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import cn.gdeiassistant.R
import cn.gdeiassistant.ui.components.StatusBanner
import cn.gdeiassistant.ui.components.SurfaceCard
import cn.gdeiassistant.ui.home.HomeTodayNotice
import cn.gdeiassistant.ui.home.actionHandler
import cn.gdeiassistant.ui.theme.LingnanTypography

/** Today card when classes cannot be listed: a genuine failure (Retry) or an unknown teaching week. */
@Composable
internal fun HomeTodayNoticeCard(
    notice: HomeTodayNotice,
    onRetry: () -> Unit,
    onOpenSchedule: () -> Unit,
    modifier: Modifier = Modifier
) {
    val onAction = notice.actionHandler(onRetry = onRetry, onOpenSchedule = onOpenSchedule)
    when (notice) {
        is HomeTodayNotice.Failed -> {
            SurfaceCard(modifier = modifier.testTag("home.scheduleErrorCard")) {
                StatusBanner(
                    title = stringResource(R.string.load_failed),
                    body = notice.message,
                    icon = Icons.Rounded.Refresh
                )
                Spacer(modifier = Modifier.height(4.dp))
                TextButton(onClick = onAction) {
                    Text(stringResource(R.string.grade_retry))
                }
            }
        }
        HomeTodayNotice.WeekUnknown -> {
            SurfaceCard(modifier = modifier.testTag("home.scheduleWeekUnknownCard")) {
                HomeTodayCardText(
                    title = stringResource(R.string.schedule_week_unknown_badge),
                    body = stringResource(R.string.home_today_schedule_week_unknown_body)
                )
                Spacer(modifier = Modifier.height(4.dp))
                TextButton(onClick = onAction) {
                    Text(stringResource(R.string.home_view_schedule))
                }
            }
        }
    }
}

@Composable
internal fun HomeEmptyScheduleCard(
    title: String,
    body: String,
    onOpenSchedule: () -> Unit,
    modifier: Modifier = Modifier
) {
    SurfaceCard(
        modifier = modifier.testTag("home.todayCourseCard"),
        onClick = onOpenSchedule
    ) {
        HomeTodayCardText(title = title, body = body)
    }
}

/** "Today's schedule" kicker, title and body shared by the empty and week-unknown cards. */
@Composable
private fun HomeTodayCardText(title: String, body: String) {
    Text(
        text = stringResource(R.string.home_today_schedule_title),
        style = MaterialTheme.typography.labelLarge.copy(fontSize = 13.sp),
        color = MaterialTheme.colorScheme.primary
    )
    Spacer(modifier = Modifier.height(4.dp))
    Text(
        text = title,
        style = LingnanTypography.cardTitle,
        color = MaterialTheme.colorScheme.onSurface
    )
    Spacer(modifier = Modifier.height(4.dp))
    Text(
        text = body,
        style = MaterialTheme.typography.bodyMedium,
        color = MaterialTheme.colorScheme.onSurfaceVariant
    )
}
