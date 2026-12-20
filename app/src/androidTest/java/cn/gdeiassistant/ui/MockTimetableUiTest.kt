package cn.gdeiassistant.ui

import android.content.Context
import android.content.Intent
import android.content.res.Configuration
import android.view.KeyEvent
import android.view.ViewGroup
import android.webkit.WebView
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.SemanticsNodeInteraction
import androidx.compose.ui.test.assert
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.assertHasNoClickAction
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.assertIsOn
import androidx.compose.ui.test.hasAnyAncestor
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasScrollToIndexAction
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.isDialog
import androidx.compose.ui.test.isSelected
import androidx.compose.ui.test.onChildren
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.isRoot
import androidx.compose.ui.test.printToLog
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performScrollToNode
import androidx.compose.ui.test.performTextReplacement
import androidx.core.view.descendants
import androidx.test.core.app.ActivityScenario
import androidx.test.platform.app.InstrumentationRegistry
import cn.gdeiassistant.R
import cn.gdeiassistant.network.mock.MockAllWeeksSchedule
import cn.gdeiassistant.scheduleimport.DebugImportSource
import cn.gdeiassistant.scheduleimport.LocalTimetableStore
import cn.gdeiassistant.scheduleimport.SourceImportCatalog
import cn.gdeiassistant.ui.navigation.Routes
import cn.gdeiassistant.ui.scheduleimport.weekSpan
import okhttp3.Request
import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.ExternalResource
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.time.format.FormatStyle
import java.util.Locale

@OptIn(ExperimentalTestApi::class)
class MockTimetableUiTest : BaseMockUiSmokeTest() {
    private companion object {
        const val DEMO_COURSES = 22
        const val DEMO_SLOTS = 16
    }

    private val instrumentation = InstrumentationRegistry.getInstrumentation()
    private val target = instrumentation.targetContext
    private val locale = Locale.forLanguageTag("zh-CN")
    // Inside Configuration.apply, a bare `locale` would bind to the copied system locale.
    private val localized: Context = target.createConfigurationContext(
        Configuration(target.resources.configuration).also { it.setLocale(locale) }
    )
    private val file = target.noBackupFilesDir.resolve("local-timetable.json")
    private val store = LocalTimetableStore(file)
    private val school by lazy { SourceImportCatalog(DebugImportSource(target.assets)).schools.single() }
    private val adapter get() = school.adapters.single()
    private val inDialog = hasAnyAncestor(isDialog())

    // CLEAR_SESSION only clears account tokens. Wrap the activity so routing sees an empty
    // store on first launch and the saved file survives any recreation inside the test.
    @get:Rule(order = 0)
    val timetable: ExternalResource = object : ExternalResource() {
        override fun before() = store.delete()
        override fun after() = store.delete()
    }

    @Test
    fun loginOffersOtherSchoolsBelowAccountForm() {
        val entry = loginEntry(saved = false)
        val submit = composeRule.onNodeWithTag("login.submit").assertIsDisplayed()
        assertTrue(
            "Other schools must follow the sign-in button",
            submit.fetchSemanticsNode().boundsInRoot.bottom <= entry.fetchSemanticsNode().boundsInRoot.top
        )
    }

    @Test
    fun offlineImportValidatesPromptAndSavesReviewedTimetable() {
        saveImport()
        assertSavedTimetable()
    }

    @Test
    fun savedTimetableSurvivesRecreationAndStartsWithoutLogin() {
        saveImport()
        val scenario = composeRule.activityRule.scenario
        lateinit var relaunch: Intent
        scenario.onActivity {
            it.intent.removeExtra(MainActivity.EXTRA_UI_CLEAR_SESSION)
            relaunch = Intent(it.intent)
        }
        scenario.recreate()
        assertSavedTimetable()

        // A restored back stack alone would not exercise the initial route decision.
        scenario.close()
        ActivityScenario.launch<MainActivity>(relaunch).use {
            assertSavedTimetable()
        }
    }

    @Test
    fun accountLoginAndLogoutKeepTheSavedTimetable() {
        saveImport()
        chooseLocalAction(R.string.local_mode_sign_in)
        loginEntry(saved = true)
        signIn()
        composeRule.onNodeWithTag("tab.${Routes.PROFILE}").performClick()
        await(hasTestTag("profile.identity"))
        scrollTo(label(R.string.profile_logout)).performClick()
        loginEntry(saved = true).performClick()
        assertSavedTimetable()
    }

    @Test
    fun confirmedDeletionRestoresOriginalLoginEntry() {
        saveImport()
        chooseLocalAction(R.string.local_mode_delete)
        dialogNode(R.string.local_mode_delete_title).assertIsDisplayed()
        dialogNode(R.string.local_mode_delete_confirm).performClick()
        loginEntry(saved = false)
        assertFalse(file.exists())
    }

    @Test
    fun discardingReviewReturnsToSchoolWithoutSaving() {
        reviewImport()
        scrollTo(label(R.string.schedule_import_discard)).performClick()
        dialogNode(R.string.schedule_import_discard_title).assertIsDisplayed()
        dialogNode(R.string.schedule_import_discard).performClick()
        assertBackAtSchool()
        composeRule.onNode(label(R.string.schedule_import_review_title)).assertDoesNotExist()
    }

    @Test
    fun systemBackWithNoPageHistoryCancelsAttempt() {
        openImportPage()
        KnownEmulatorSystemAnr.dismissIfPresent()
        val activity = composeRule.activity
        composeRule.waitUntil(20_000) {
            composeRule.runOnUiThread { activity.hasWindowFocus() }
        }
        instrumentation.sendKeyDownUpSync(KeyEvent.KEYCODE_BACK)
        assertBackAtSchool()
        composeRule.onNode(label(R.string.schedule_import_run)).assertDoesNotExist()
    }

    @Test
    fun unknownWeekOpensAllWeeksWithBothOverlappingCourses() {
        signIn(MockAllWeeksSchedule.USERNAME)
        val card = hasTestTag("home.scheduleWeekUnknownCard")
        await(card).performScrollTo().assertIsDisplayed().assertHasNoClickAction()
        val inside = hasAnyAncestor(card)
        composeRule.onNode(inside and label(R.string.schedule_week_unknown_badge)).assertIsDisplayed()
        composeRule.onNode(inside and label(R.string.home_today_schedule_week_unknown_body)).assertIsDisplayed()
        val action = inside and hasClickAction()
        composeRule.onAllNodes(action).assertCountEquals(1)
        composeRule.onNode(action).assert(label(R.string.home_view_schedule)).performClick()

        val allWeeks = localized.getString(R.string.schedule_all_weeks)
        val badge = localized.getString(R.string.schedule_week_unknown_badge)
        await(label(R.string.schedule_week_header_subtitle, allWeeks, badge)).assertIsDisplayed()
        composeRule.onNode(hasText(allWeeks) and hasClickAction()).assertIsDisplayed().performClick()
        dialogNode(R.string.schedule_select_week_title).assertIsDisplayed()
        val options = composeRule.onNode(inDialog and hasScrollToIndexAction()).onChildren()
        options[0].assert(hasText(allWeeks)).assertIsDisplayed()
        options[1].assert(label(R.string.schedule_week_nth, 1)).assertIsDisplayed()
        dialogNode(R.string.back).performClick()
        composeRule.waitUntilDoesNotExist(isDialog(), 20_000)

        showGrid()
        // Resolve localized names from the debug fixture without sending a request.
        val request = Request.Builder()
            .url(adapter.importUrl)
            .header("Accept-Language", locale.toLanguageTag())
            .build()
        val courses = JSONObject(MockAllWeeksSchedule.mockSchedule(request, null))
            .getJSONObject("data").getJSONArray("scheduleList")
        val shared = (0 until courses.length()).map { courses.getJSONObject(it) }
            .filter { it.getInt("column") == 2 && it.getInt("row") == 2 }
        assertEquals(2, shared.size)
        gridCourse(shared.first().getString("scheduleName"))
        val stacked = hasAnyAncestor(hasTestTag("schedule.stackedCourses"))
        scrollTo(stacked and label(R.string.schedule_stacked_title))
        scrollTo(stacked and hasText(shared.last().getString("scheduleName")))
    }

    private fun signIn(username: String? = null) {
        await(hasTestTag("login.username")).performScrollTo()
        composeRule.onNodeWithTag("login.mock.toggle").assertIsOn()
        if (username == null) signInToMockHome() else signInToMockHome(username)
        await(hasTestTag("home.list")).assertIsDisplayed()
    }

    private fun loginEntry(saved: Boolean): SemanticsNodeInteraction {
        val title = if (saved) R.string.local_mode_entry_resume_title else R.string.local_mode_entry_title
        val entry = await(hasTestTag("login.localMode") and label(title))
        composeRule.onNodeWithTag("login.username").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithTag("login.password").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithTag("login.submit").performScrollTo().assertIsDisplayed()
        return entry.performScrollTo().assertIsDisplayed().assertIsEnabled()
    }

    private fun openImportPage() {
        loginEntry(saved = false).performClick()
        await(label(R.string.schedule_import_search_subtitle)).assertIsDisplayed()
        await(label(R.string.schedule_import_school_count, 1)).assertIsDisplayed()
        scrollTo(hasText(school.name) and hasClickAction()).performClick()
        await(label(R.string.schedule_import_trust_title))
        scrollTo(hasText(adapter.name) and hasClickAction()).performClick()
        await(label(R.string.schedule_import_run)).assertIsDisplayed()

        // The native Run button is enabled even before loadDataWithBaseURL commits.
        val activity = composeRule.activity
        composeRule.waitUntil(20_000) {
            composeRule.runOnUiThread {
                val root = activity.window.decorView as ViewGroup
                val page = root.descendants.filterIsInstance<WebView>().singleOrNull()
                page != null && page.url == adapter.importUrl && page.progress == 100 &&
                    page.settings.blockNetworkLoads && !page.canGoBack()
            }
        }
    }

    private fun reviewImport() {
        openImportPage()
        KnownEmulatorSystemAnr.dismissIfPresent()
        composeRule.onNode(label(R.string.schedule_import_run)).assertIsEnabled().performClick()
        // The adapter supplies its own alert label and exactly one action.
        await(inDialog and hasClickAction()).assertIsDisplayed().performClick()
        val input = inDialog and hasSetTextAction()
        await(input).performTextReplacement("A")
        dialogNode(R.string.schedule_import_dialog_ok).performClick()

        // Only the re-issued prompt has supporting text announced as a live region.
        val validation = inDialog and SemanticsMatcher.expectValue(
            SemanticsProperties.LiveRegion, LiveRegionMode.Polite
        ) and SemanticsMatcher.keyIsDefined(SemanticsProperties.Text)
        composeRule.waitUntil(20_000) {
            composeRule.onAllNodes(validation, useUnmergedTree = true).fetchSemanticsNodes().isNotEmpty()
        }
        val error = composeRule.onNode(validation, useUnmergedTree = true)
            .performScrollTo().assertIsDisplayed().fetchSemanticsNode()
        assertTrue(error.config[SemanticsProperties.Text].any { it.text.isNotBlank() })
        composeRule.onNode(input).performTextReplacement("AB")
        dialogNode(R.string.schedule_import_dialog_ok).performClick()
        await(inDialog and isSelected() and hasClickAction()).assertIsDisplayed().performClick()

        await(label(R.string.schedule_import_review_title)).assertIsDisplayed()
        scrollTo(label(R.string.schedule_import_review_courses))
        composeRule.onNode(hasText(DEMO_COURSES.toString())).assertIsDisplayed()
        composeRule.onNode(label(R.string.schedule_import_review_weeks)).assertIsDisplayed()
        composeRule.onNode(hasText(weekSpan(1..20))).assertIsDisplayed()
        composeRule.onNode(label(R.string.schedule_import_review_slots)).assertIsDisplayed()
        composeRule.onNode(hasText(DEMO_SLOTS.toString())).assertIsDisplayed()
        scrollTo(label(R.string.schedule_import_review_templates, 2))
        scrollTo(label(R.string.schedule_import_save)).assertIsEnabled()
        scrollTo(label(R.string.schedule_import_discard)).assertIsEnabled()
        assertFalse(file.exists())
    }

    private fun saveImport() {
        reviewImport()
        scrollTo(label(R.string.schedule_import_save)).performClick()
        await(label(R.string.local_mode_title)).assertIsDisplayed()
    }

    private fun assertSavedTimetable() {
        await(label(R.string.local_mode_title)).assertIsDisplayed()
        composeRule.onNodeWithTag("login.username").assertDoesNotExist()
        val saved = checkNotNull(store.read())
        assertEquals(school.name, saved.schoolName)
        assertEquals(DEMO_COURSES, saved.session.courses.size)
        val date = Instant.ofEpochMilli(saved.importedAtMillis).atZone(ZoneId.systemDefault())
            .format(DateTimeFormatter.ofLocalizedDate(FormatStyle.MEDIUM).withLocale(locale))
        scrollTo(label(R.string.local_mode_source, school.name, date))
        scrollTo(label(R.string.local_mode_device_only))
        showGrid()
        val courses = saved.session.courses
        gridCourse(courses.single { it.day == 1 && it.startSection == 1 }.name)
        gridCourse(courses.single { it.day == 4 && it.startSection == 4 }.name)
    }

    private fun showGrid() {
        val toggle = label(R.string.schedule_week_view_action)
        if (composeRule.onAllNodes(toggle).fetchSemanticsNodes().isNotEmpty()) {
            composeRule.onNode(toggle).performClick()
        }
        scrollTo(label(R.string.schedule_grid_title))
    }

    private fun gridCourse(name: String) {
        scrollTo(hasTestTag("schedule.gridCourse") and hasText(name))
    }

    private fun chooseLocalAction(resource: Int) {
        composeRule.onNode(hasContentDescription(localized.getString(R.string.local_mode_more))).performClick()
        await(label(resource)).assertIsDisplayed().performClick()
    }

    private fun assertBackAtSchool() {
        await(label(R.string.schedule_import_trust_title)).assertIsDisplayed()
        composeRule.onNode(hasText(school.name)).assertIsDisplayed()
        composeRule.onNode(label(R.string.schedule_import_failed_title)).assertDoesNotExist()
        scrollTo(hasText(adapter.name) and hasClickAction()).assertIsEnabled()
        assertFalse(file.exists())
    }

    private fun dialogNode(resource: Int) = await(inDialog and label(resource))

    private fun label(resource: Int, vararg args: Any) = hasText(localized.getString(resource, *args))

    private fun await(matcher: SemanticsMatcher): SemanticsNodeInteraction {
        try {
            composeRule.waitUntilAtLeastOneExists(matcher, 20_000)
        } catch (timeout: Throwable) {
            // Leave the visible tree in logcat; the timeout alone does not say which screen was shown.
            composeRule.onAllNodes(isRoot(), useUnmergedTree = true).printToLog("MockTimetableUiTest", maxDepth = Int.MAX_VALUE)
            throw timeout
        }
        return composeRule.onNode(matcher)
    }

    private fun scrollTo(matcher: SemanticsMatcher): SemanticsNodeInteraction {
        composeRule.onNode(hasScrollToIndexAction()).performScrollToNode(matcher)
        return composeRule.onNode(matcher).performScrollTo().assertIsDisplayed()
    }
}
