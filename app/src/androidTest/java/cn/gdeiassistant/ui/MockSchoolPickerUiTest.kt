package cn.gdeiassistant.ui

import android.content.res.Configuration
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.assert
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.hasScrollToIndexAction
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performScrollToNode
import androidx.compose.ui.test.performTextReplacement
import androidx.test.platform.app.InstrumentationRegistry
import cn.gdeiassistant.R
import cn.gdeiassistant.event.GlobalEvent
import cn.gdeiassistant.event.GlobalEventManager
import cn.gdeiassistant.model.SessionSchool
import cn.gdeiassistant.network.mock.MockAuthProvider
import cn.gdeiassistant.network.mock.MockProfileProvider
import cn.gdeiassistant.ui.navigation.Routes
import cn.gdeiassistant.util.TokenUtils
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.util.Locale

@OptIn(ExperimentalTestApi::class)
class MockSchoolPickerUiTest : BaseMockUiSmokeTest() {
    private val target = InstrumentationRegistry.getInstrumentation().targetContext
    private val zhCn = Locale.forLanguageTag("zh-CN")
    private val localized = target.createConfigurationContext(
        Configuration(target.resources.configuration).also { it.setLocale(zhCn) }
    )
    private val tag = localized.getString(R.string.login_school_experimental)
    private val otherOption = "login.school.${MockAuthProvider.SCHOOL_ID}"

    @After
    fun resetMocks() {
        MockAuthProvider.includeExperimentalSchool = true
        MockProfileProvider.resetMockProfile()
    }

    @Test
    fun twoSchoolsDefaultSelectedAndDefaultLoginKeepsCampusFeatures() {
        openPicker()
        composeRule.onNodeWithTag("login.school.gdei").assertIsSelected().performClick()
        signInToMockHome()
        assertEquals(SessionSchool.DEFAULT_ID, TokenUtils.GetSessionSchool(target)?.id)
        homeItem("home.common.${Routes.CARD}").assertIsDisplayed()
        homeItem("home.entry.${Routes.LIBRARY}").assertIsDisplayed()
    }

    @Test
    fun refreshToOneSchoolHidesPickerAndRetainsLocalImportAndDefaultLogin() {
        selectExperimental()
        MockAuthProvider.includeExperimentalSchool = false
        composeRule.onNodeWithTag("login.username").performScrollTo()
            .performTextReplacement(MockAuthProvider.SCHOOL_USERNAME)
        composeRule.onNodeWithTag("login.password").performScrollTo().performTextReplacement("sample")
        composeRule.onNodeWithTag("login.submit").performScrollTo().performClick()
        // This message is emitted only once the refreshed catalogue has been applied.
        waitForText(localized.getString(R.string.login_school_default_only))
        composeRule.onNodeWithTag("login.school").assertDoesNotExist()
        composeRule.onNodeWithTag("login.localMode").performScrollTo().assertIsDisplayed().assertIsEnabled()
        signInToMockHome()
        homeItem("home.common.${Routes.CARD}").assertIsDisplayed()
    }

    @Test
    fun expiredSessionCannotRestorePreviousAccountsSavedProfile() {
        val first = MockProfileProvider.mockProfileSummary
        val firstLabel = localized.getString(R.string.profile_username_label, first.username)
        signInToMockHome()
        composeRule.onNodeWithTag("tab.${Routes.PROFILE}").performClick()
        waitForText(firstLabel)
        composeRule.onNodeWithTag("tab.${Routes.MESSAGES}").performClick()
        composeRule.waitUntilDoesNotExist(hasTestTag("profile.identity"), 20_000)

        // Mirror the current-token 401 path while Profile is saved off the active stack.
        composeRule.activityRule.scenario.onActivity { activity ->
            val session = activity.sessionManager
            assertTrue(session.clearTokensIfCurrent(session.currentToken()))
            GlobalEventManager.emit(GlobalEvent.Unauthorized)
        }
        selectExperimental()
        val second = MockAuthProvider.SCHOOL_USERNAME
        MockProfileProvider.mockProfileSummary = first.copy(username = second)
        signInToMockHome(second)
        composeRule.onNodeWithTag("tab.${Routes.PROFILE}").performClick()
        composeRule.waitUntilAtLeastOneExists(hasTestTag("profile.identity"), 20_000)
        composeRule.onNodeWithText(firstLabel).assertDoesNotExist()
        composeRule.onNodeWithText(localized.getString(R.string.profile_username_label, second)).assertIsDisplayed()
    }

    @Test
    fun experimentalLoginFiltersBothHomeListsAndLogoutClearsSchool() {
        selectExperimental()
        signInToMockHome(MockAuthProvider.SCHOOL_USERNAME)
        val school = SessionSchool(MockAuthProvider.SCHOOL_ID, setOf("academic"))
        assertEquals(school, TokenUtils.GetSessionSchool(target))
        homeItem("home.common.${Routes.GRADE}").assertIsDisplayed()
        composeRule.onNodeWithTag("home.common.${Routes.SCHEDULE}").assertIsDisplayed()
        for (route in listOf(Routes.CARD, Routes.CET, Routes.LIBRARY, Routes.SPARE)) {
            composeRule.onNodeWithTag("home.common.$route").assertDoesNotExist()
        }
        homeItem("home.entry.${Routes.SCHEDULE}").assertIsDisplayed()
        homeItem("home.entry.${Routes.GRADE}").assertIsDisplayed()
        for (route in listOf(Routes.CARD, Routes.CET, Routes.LIBRARY, Routes.SPARE, Routes.EVALUATE, Routes.DATA_CENTER)) {
            composeRule.onNodeWithTag("home.entry.$route").assertDoesNotExist()
        }
        homeItem("home.entry.${Routes.MARKETPLACE}").assertIsDisplayed()
        composeRule.onNodeWithTag("tab.${Routes.PROFILE}").performClick()
        composeRule.waitUntilAtLeastOneExists(hasTestTag("profile.identity"), 20_000)
        val logout = localized.getString(R.string.profile_logout)
        composeRule.onNode(hasScrollToIndexAction()).performScrollToNode(hasText(logout))
        composeRule.onNodeWithText(logout).performScrollTo().performClick()
        composeRule.waitUntilAtLeastOneExists(hasTestTag("login.school"), 20_000)
        assertNull(TokenUtils.GetSessionSchool(target))
        composeRule.activityRule.scenario.onActivity { assertNull(it.sessionManager.currentSchool()) }
        openPicker()
        composeRule.onNodeWithTag("login.school.gdei").assertIsSelected().performClick()
    }

    private fun openPicker() {
        composeRule.waitUntilAtLeastOneExists(hasTestTag("login.school"), 20_000)
        composeRule.onNodeWithTag("login.school").performScrollTo()
            .assert(hasText(localized.getString(R.string.login_school_label))).performClick()
        composeRule.waitUntilAtLeastOneExists(hasTestTag(otherOption), 20_000)
        composeRule.onNodeWithTag(otherOption).assert(hasText(tag)).assertIsDisplayed()
    }

    private fun selectExperimental() {
        openPicker()
        composeRule.onNodeWithTag(otherOption).performClick()
        composeRule.waitUntilDoesNotExist(hasTestTag(otherOption), 20_000)
        composeRule.onNodeWithTag("login.school").assert(hasText(tag))
    }

    private fun homeItem(tag: String) = composeRule.onNodeWithTag(tag).also {
        composeRule.waitUntilAtLeastOneExists(hasTestTag("home.list"), 20_000)
        composeRule.onNodeWithTag("home.list").performScrollToNode(hasTestTag(tag))
        it.performScrollTo()
    }
}
