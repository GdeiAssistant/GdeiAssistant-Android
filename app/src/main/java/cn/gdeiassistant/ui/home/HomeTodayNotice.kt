package cn.gdeiassistant.ui.home

/** What the home today card offers when it cannot list today's classes. */
enum class HomeTodayNoticeAction { RETRY, OPEN_SCHEDULE }

/** Why the home today card shows a notice instead of today's classes. */
sealed interface HomeTodayNotice {
    val action: HomeTodayNoticeAction

    /** The school has no current teaching week; the timetable still lists every week. */
    data object WeekUnknown : HomeTodayNotice {
        override val action = HomeTodayNoticeAction.OPEN_SCHEDULE
    }

    /** A genuine load failure; retrying may help. */
    data class Failed(val message: String) : HomeTodayNotice {
        override val action = HomeTodayNoticeAction.RETRY
    }
}

/** The notice for the today card, or null when it can show classes (or is still loading). */
fun HomeUiState.todayNotice(): HomeTodayNotice? = when {
    scheduleWeekUnknown -> HomeTodayNotice.WeekUnknown
    scheduleError != null -> HomeTodayNotice.Failed(scheduleError)
    else -> null
}

/** The callback the notice's single button runs. */
fun HomeTodayNotice.actionHandler(onRetry: () -> Unit, onOpenSchedule: () -> Unit): () -> Unit =
    when (action) {
        HomeTodayNoticeAction.RETRY -> onRetry
        HomeTodayNoticeAction.OPEN_SCHEDULE -> onOpenSchedule
    }
