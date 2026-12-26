package cn.gdeiassistant.ui.home

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import cn.gdeiassistant.R
import cn.gdeiassistant.ui.components.WeekRuler
import cn.gdeiassistant.ui.components.scenery.LingnanScene
import cn.gdeiassistant.ui.components.scenery.LingnanSceneTownHeight
import cn.gdeiassistant.ui.theme.LingnanTypography
import cn.gdeiassistant.ui.theme.withTabularNumbers
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.util.Locale

/** Today over the old town: weekday, date and teaching week. The sky runs behind the status bar. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun HomeHero(
    today: LocalDate,
    locale: Locale,
    currentWeek: Int?,
    maxWeeks: Int,
    modifier: Modifier = Modifier
) {
    val dayPattern = stringResource(R.string.home_day_format)
    val weekdayPattern = stringResource(R.string.home_weekday_format)
    val dayLabel = remember(today, dayPattern, locale) {
        today.format(DateTimeFormatter.ofPattern(dayPattern, locale))
    }
    val weekdayLabel = remember(today, weekdayPattern, locale) {
        today.format(DateTimeFormatter.ofPattern(weekdayPattern, locale))
    }
    val weeks = if (maxWeeks > 0) maxWeeks else HomeWeekRulerSlots

    Box(modifier = modifier.fillMaxWidth().testTag("home.hero")) {
        LingnanScene(modifier = Modifier.matchParentSize())
        Column(
            modifier = Modifier
                .statusBarsPadding()
                .padding(start = 22.dp, end = 22.dp, top = 20.dp, bottom = LingnanSceneTownHeight + 12.dp)
        ) {
            Text(
                text = weekdayLabel,
                modifier = Modifier.semantics { heading() },
                style = LingnanTypography.hero,
                color = MaterialTheme.colorScheme.onBackground,
                maxLines = 1
            )
            FlowRow(
                // Stops before the sun.
                modifier = Modifier
                    .padding(top = 2.dp)
                    .widthIn(max = 230.dp),
                horizontalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                val style = MaterialTheme.typography.bodyMedium.withTabularNumbers()
                Text(text = dayLabel, style = style, color = MaterialTheme.colorScheme.onBackground)
                if (currentWeek != null) {
                    Text(
                        text = stringResource(R.string.home_week_ruler_description, currentWeek, weeks),
                        style = style,
                        color = MaterialTheme.colorScheme.onBackground
                    )
                }
            }
            if (currentWeek != null) {
                WeekRuler(currentWeek, weeks, Modifier.padding(top = 8.dp))
            }
        }
    }
}
