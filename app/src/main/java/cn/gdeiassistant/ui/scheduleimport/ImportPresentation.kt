package cn.gdeiassistant.ui.scheduleimport

import cn.gdeiassistant.scheduleimport.HiddenReason
import cn.gdeiassistant.scheduleimport.ImportPhase
import cn.gdeiassistant.scheduleimport.ImportProblem
import cn.gdeiassistant.scheduleimport.ImportState
import cn.gdeiassistant.scheduleimport.ImportWarning
import cn.gdeiassistant.scheduleimport.LocalTimetable
import cn.gdeiassistant.scheduleimport.School
import cn.gdeiassistant.ui.navigation.Routes
import java.text.Collator
import java.time.LocalDate
import java.time.temporal.ChronoUnit
import java.util.Locale

/** Which screen of the import flow represents the current view model state. */
enum class ImportStep { LOADING, INDEX_ERROR, SEARCH, OPENING, SCHOOL, PAGE, REVIEW, DONE }

fun ImportState.step(): ImportStep = when (phase) {
    ImportPhase.INDEX -> ImportStep.LOADING
    ImportPhase.SEARCH -> ImportStep.SEARCH
    ImportPhase.OPENING -> ImportStep.OPENING
    ImportPhase.SCHOOL -> ImportStep.SCHOOL
    ImportPhase.PAGE, ImportPhase.RUNNING -> ImportStep.PAGE
    ImportPhase.REVIEW, ImportPhase.SAVING -> ImportStep.REVIEW
    ImportPhase.SAVED -> ImportStep.DONE
    // A failed attempt keeps its school; a failed school download keeps the results; only the index has neither.
    ImportPhase.FAILED -> when {
        school != null -> ImportStep.SCHOOL
        results.isNotEmpty() -> ImportStep.SEARCH
        else -> ImportStep.INDEX_ERROR
    }
}

/** Problem worth showing on the current step. Cancellation is the user's own action and stays silent. */
fun ImportState.visibleProblem(): ImportProblem? = error?.takeUnless { it == ImportProblem.CANCELLED }

/** What system back does on each step. */
enum class ImportBack { LEAVE, TO_SEARCH, PAGE_BACK, CANCEL_ATTEMPT, CONFIRM_DISCARD, IGNORE }

/**
 * On the import page, back first walks the school site's own history (login flows span several
 * pages); only when the page cannot go back does it cancel the attempt.
 */
fun ImportState.backAction(canGoBackInPage: Boolean = false): ImportBack = when (step()) {
    ImportStep.LOADING, ImportStep.INDEX_ERROR, ImportStep.SEARCH, ImportStep.DONE -> ImportBack.LEAVE
    ImportStep.OPENING, ImportStep.SCHOOL -> ImportBack.TO_SEARCH
    ImportStep.PAGE -> if (canGoBackInPage) ImportBack.PAGE_BACK else ImportBack.CANCEL_ATTEMPT
    ImportStep.REVIEW -> if (phase == ImportPhase.SAVING) ImportBack.IGNORE else ImportBack.CONFIRM_DISCARD
}

data class SchoolSection(val letter: String, val schools: List<School>)

private const val OTHER_LETTER = "#"

/** Groups schools under A–Z by their catalogue initial, with anything else last under "#". */
fun groupSchools(schools: List<School>, locale: Locale = Locale.CHINA): List<SchoolSection> {
    val collator = Collator.getInstance(locale)
    return schools
        .groupBy { school ->
            val letter = school.initial.trim().firstOrNull()?.uppercaseChar()
            if (letter != null && letter in 'A'..'Z') letter.toString() else OTHER_LETTER
        }
        .toSortedMap(compareBy<String> { it == OTHER_LETTER }.thenBy { it })
        .map { (letter, members) ->
            SchoolSection(letter, members.sortedWith { a, b -> collator.compare(a.name, b.name) })
        }
}

/** Plain-language buckets for adapters the catalogue hides. Upstream test tools are not for students. */
enum class HiddenGroup { UNVERIFIED_ADDRESS, MISSING_ADDRESS }

fun hiddenGroups(hidden: Map<String, HiddenReason>): List<HiddenGroup> = hidden.values.mapNotNull {
    when (it) {
        HiddenReason.TEST_TOOL -> null
        HiddenReason.EMPTY_URL, HiddenReason.MALFORMED_URL -> HiddenGroup.MISSING_ADDRESS
        HiddenReason.CREDENTIALS, HiddenReason.IP_LITERAL, HiddenReason.SCHEME,
        HiddenReason.HTTP_OUTSIDE_EDU -> HiddenGroup.UNVERIFIED_ADDRESS
    }
}.distinct().sorted()

/** Review warnings in a stable reading order: data safety first, then display limits. */
fun orderedWarnings(warnings: Set<ImportWarning>): List<ImportWarning> =
    ImportWarning.entries.filter { it in warnings }

/**
 * The bridge shim re-asks a prompt after a validator rejects the input and appends the message
 * to the original tip after a line break. Returns the tip to show and the validation message.
 */
fun promptFeedback(previousTip: String?, tip: String): Pair<String, String?> {
    if (previousTip == null || !tip.startsWith("$previousTip\n")) return tip to null
    val message = tip.removePrefix("$previousTip\n").trim()
    return previousTip to message.ifEmpty { null }
}

/** Teaching week for [today] when the school supplied a term start date, otherwise null. */
fun LocalTimetable.currentWeek(today: LocalDate): Int? {
    val config = session.config ?: return null
    val start = config.semesterStartDate ?: return null
    val days = ChronoUnit.DAYS.between(start, today)
    if (days < 0) return null
    val week = (days / 7 + 1).toInt()
    val lastWeek = maxOf(config.semesterTotalWeeks, session.courses.maxOf { it.weeks.max() })
    return week.takeIf { it <= lastWeek }
}

/** Opens on the current teaching week when known, otherwise on the first week with any course. */
fun LocalTimetable.initialWeek(today: LocalDate): Int =
    currentWeek(today) ?: session.courses.minOfOrNull { it.weeks.min() }?.coerceAtLeast(1) ?: 1

/** Start destination: an account session always wins over a local timetable. */
fun startRoute(hasAccount: Boolean, localMode: Boolean): String = when {
    hasAccount -> Routes.HOME
    localMode -> Routes.LOCAL_HOME
    else -> Routes.LOGIN
}

/** The login link resumes a saved timetable when there is one and starts an import otherwise. */
fun localEntryRoute(hasTimetable: Boolean): String =
    if (hasTimetable) Routes.LOCAL_HOME else Routes.SCHEDULE_IMPORT
