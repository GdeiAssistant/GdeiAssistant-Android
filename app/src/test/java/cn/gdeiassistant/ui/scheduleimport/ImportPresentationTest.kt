package cn.gdeiassistant.ui.scheduleimport

import cn.gdeiassistant.scheduleimport.HiddenReason
import cn.gdeiassistant.scheduleimport.ImportPhase
import cn.gdeiassistant.scheduleimport.ImportProblem
import cn.gdeiassistant.scheduleimport.ImportState
import cn.gdeiassistant.scheduleimport.ImportWarning
import cn.gdeiassistant.scheduleimport.School
import cn.gdeiassistant.scheduleimport.localFixture
import cn.gdeiassistant.ui.navigation.Routes
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import java.time.LocalDate
import java.util.Locale

class ImportPresentationTest {
    private val school = School("s", "Example", "E", emptyList())

    @Test
    fun phasesMapToStepsAndFailuresReturnToTheirOwnStep() {
        val expected = mapOf(
            ImportPhase.INDEX to ImportStep.LOADING, ImportPhase.SEARCH to ImportStep.SEARCH,
            ImportPhase.OPENING to ImportStep.OPENING, ImportPhase.SCHOOL to ImportStep.SCHOOL,
            ImportPhase.PAGE to ImportStep.PAGE, ImportPhase.RUNNING to ImportStep.PAGE,
            ImportPhase.REVIEW to ImportStep.REVIEW, ImportPhase.SAVING to ImportStep.REVIEW,
            ImportPhase.SAVED to ImportStep.DONE,
        )
        expected.forEach { (phase, step) -> assertEquals(phase.name, step, ImportState(phase).step()) }
        val failed = ImportState(ImportPhase.FAILED, error = ImportProblem.NO_NETWORK)
        assertEquals(ImportStep.INDEX_ERROR, failed.step())
        assertEquals(ImportStep.SEARCH, failed.copy(results = listOf(school)).step())
        assertEquals(ImportStep.SCHOOL, failed.copy(results = listOf(school), school = school).step())
    }

    @Test
    fun cancellationIsSilentButOtherProblemsAreShown() {
        assertNull(ImportState(ImportPhase.FAILED, error = ImportProblem.CANCELLED).visibleProblem())
        assertEquals(ImportProblem.VALIDATION,
            ImportState(ImportPhase.FAILED, error = ImportProblem.VALIDATION).visibleProblem())
    }

    @Test
    fun backCancelsRunningAttemptsAndProtectsReviewAndSaving() {
        assertEquals(ImportBack.LEAVE, ImportState(ImportPhase.SEARCH).backAction())
        assertEquals(ImportBack.LEAVE, ImportState(ImportPhase.FAILED).backAction())
        assertEquals(ImportBack.TO_SEARCH, ImportState(ImportPhase.OPENING).backAction())
        assertEquals(ImportBack.TO_SEARCH, ImportState(ImportPhase.FAILED, school = school).backAction())
        assertEquals(ImportBack.CANCEL_ATTEMPT, ImportState(ImportPhase.PAGE).backAction())
        assertEquals(ImportBack.CANCEL_ATTEMPT, ImportState(ImportPhase.RUNNING).backAction())
        assertEquals(ImportBack.CONFIRM_DISCARD, ImportState(ImportPhase.REVIEW).backAction())
        assertEquals(ImportBack.IGNORE, ImportState(ImportPhase.SAVING).backAction())
    }

    @Test
    fun pageBackWalksTheSchoolSiteHistoryBeforeCancelling() {
        for (phase in listOf(ImportPhase.PAGE, ImportPhase.RUNNING)) {
            assertEquals(ImportBack.PAGE_BACK, ImportState(phase).backAction(canGoBackInPage = true))
            assertEquals(ImportBack.CANCEL_ATTEMPT, ImportState(phase).backAction(canGoBackInPage = false))
        }
        // Page history never overrides the other steps.
        assertEquals(ImportBack.TO_SEARCH, ImportState(ImportPhase.SCHOOL, school = school).backAction(true))
        assertEquals(ImportBack.CONFIRM_DISCARD, ImportState(ImportPhase.REVIEW).backAction(true))
        assertEquals(ImportBack.IGNORE, ImportState(ImportPhase.SAVING).backAction(true))
        assertEquals(ImportBack.LEAVE, ImportState(ImportPhase.SEARCH).backAction(true))
    }

    @Test
    fun schoolsGroupByInitialWithOtherInitialsLastAndNamesCollated() {
        fun s(name: String, initial: String) = School(name, name, initial, emptyList())
        val sections = groupSchools(
            listOf(s("Zeta", "z"), s("Beta", "B"), s("Alpha 2", "A"), s("Alpha 1", " a "), s("Digit", "1"), s("Blank", "")),
            Locale.ENGLISH,
        )
        assertEquals(listOf("A", "B", "Z", "#"), sections.map { it.letter })
        assertEquals(listOf("Alpha 1", "Alpha 2"), sections.first().schools.map { it.name })
        assertEquals(listOf("Blank", "Digit"), sections.last().schools.map { it.name })
        assertEquals(emptyList<SchoolSection>(), groupSchools(emptyList()))
    }

    @Test
    fun hiddenReasonsCollapseIntoCalmGroupsWithoutTestTools() {
        assertEquals(emptyList<HiddenGroup>(), hiddenGroups(mapOf("t" to HiddenReason.TEST_TOOL)))
        val all = HiddenReason.entries.associateBy { it.name }
        assertEquals(listOf(HiddenGroup.UNVERIFIED_ADDRESS, HiddenGroup.MISSING_ADDRESS), hiddenGroups(all))
        assertEquals(listOf(HiddenGroup.MISSING_ADDRESS), hiddenGroups(mapOf("x" to HiddenReason.EMPTY_URL)))
    }

    @Test
    fun warningsKeepAStableOrderAndWeekSpansAreCompact() {
        assertEquals(listOf(ImportWarning.UNENCRYPTED, ImportWarning.COMBO, ImportWarning.BEYOND_TERM),
            orderedWarnings(setOf(ImportWarning.BEYOND_TERM, ImportWarning.UNENCRYPTED, ImportWarning.COMBO)))
        assertEquals("3", weekSpan(3..3))
        assertEquals("1–18", weekSpan(1..18))
    }

    @Test
    fun repeatedPromptExposesTheValidatorMessage() {
        assertEquals("Year" to null, promptFeedback(null, "Year"))
        assertEquals("Year" to "Use four digits", promptFeedback("Year", "Year\nUse four digits"))
        assertEquals("Year" to null, promptFeedback("Year", "Year\n "))
        assertEquals("Term\nOther" to null, promptFeedback("Year", "Term\nOther"))
    }

    @Test
    fun initialWeekFollowsTheTermStartOrTheFirstCourseWeek() {
        val table = localFixture()
        assertEquals(1, table.currentWeek(LocalDate.of(2024, 12, 2)))
        assertEquals(3, table.currentWeek(LocalDate.of(2024, 12, 18)))
        assertNull(table.currentWeek(LocalDate.of(2024, 12, 1)))
        assertNull(table.currentWeek(LocalDate.of(2025, 4, 21)))
        assertEquals(3, table.initialWeek(LocalDate.of(2024, 12, 18)))
        val undated = table.copy(session = table.session.copy(
            config = null, courses = table.session.courses.map { it.copy(weeks = listOf(4, 6)) },
        ))
        assertNull(undated.currentWeek(LocalDate.of(2024, 12, 18)))
        assertEquals(4, undated.initialWeek(LocalDate.of(2024, 12, 18)))
        assertEquals(1, table.initialWeek(LocalDate.of(2030, 1, 1)))
    }

    @Test
    fun accountAlwaysWinsAndLoginLinkResumesSavedTimetables() {
        assertEquals(Routes.HOME, startRoute(hasAccount = true, localMode = true))
        assertEquals(Routes.LOCAL_HOME, startRoute(hasAccount = false, localMode = true))
        assertEquals(Routes.LOGIN, startRoute(hasAccount = false, localMode = false))
        assertEquals(Routes.LOCAL_HOME, localEntryRoute(hasTimetable = true))
        assertEquals(Routes.SCHEDULE_IMPORT, localEntryRoute(hasTimetable = false))
    }
}
