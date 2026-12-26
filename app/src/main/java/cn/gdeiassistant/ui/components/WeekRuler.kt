package cn.gdeiassistant.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.size
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.unit.dp
import cn.gdeiassistant.ui.schedule.presentation.WeekTick
import cn.gdeiassistant.ui.schedule.presentation.weekTick
import cn.gdeiassistant.ui.theme.extendedColors

/** One tick per teaching week. Decorative: the text next to it says the same in words. */
@Composable
fun WeekRuler(week: Int, weeks: Int, modifier: Modifier = Modifier) {
    val past = MaterialTheme.colorScheme.primary.copy(alpha = 0.65f)
    val current = MaterialTheme.extendedColors.warmAccent
    val coming = MaterialTheme.colorScheme.onBackground.copy(alpha = 0.2f)
    Row(
        modifier = modifier.clearAndSetSemantics { },
        horizontalArrangement = Arrangement.spacedBy(2.dp)
    ) {
        repeat(weeks) { index ->
            Box(
                Modifier
                    .size(width = 7.dp, height = 5.dp)
                    .background(
                        when (weekTick(index + 1, week)) {
                            WeekTick.PAST -> past
                            WeekTick.CURRENT -> current
                            WeekTick.FUTURE -> coming
                        }
                    )
            )
        }
    }
}
