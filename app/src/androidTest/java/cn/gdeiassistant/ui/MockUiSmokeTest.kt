package cn.gdeiassistant.ui

import android.content.Intent
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.AndroidComposeTestRule
import androidx.compose.ui.test.junit4.v2.AndroidComposeTestRule as createScheduledComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTextReplacement
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.rules.ActivityScenarioRule
import cn.gdeiassistant.network.mock.MockSocialProvider
import cn.gdeiassistant.ui.navigation.Routes
import org.junit.Rule
import org.junit.Test

private const val MOCK_USERNAME = "gdeiassistant"
private const val MOCK_PASSWORD = "gdeiassistant"
private const val MOCK_TOKEN = "mock_ui_token"

private fun createMockComposeRule(
    seedSession: Boolean = false,
    initialRoute: String? = null
): AndroidComposeTestRule<ActivityScenarioRule<MainActivity>, MainActivity> {
    if (initialRoute == Routes.MESSAGES) {
        MockSocialProvider.resetDemoGraph()
    }
    // Queue recomposition on Compose's test scheduler. The legacy unconfined rule
    // can resume DataStore locale changes on a worker thread during activity recreation.
    return createScheduledComposeRule(
        ActivityScenarioRule<MainActivity>(
            Intent(ApplicationProvider.getApplicationContext(), MainActivity::class.java).apply {
                putExtra(MainActivity.EXTRA_UI_USE_MOCK, true)
                putExtra(MainActivity.EXTRA_UI_LOCALE, "zh-CN")
                putExtra(MainActivity.EXTRA_UI_CLEAR_SESSION, true)
                if (seedSession) {
                    putExtra(MainActivity.EXTRA_UI_SEED_TOKEN, MOCK_TOKEN)
                    putExtra(MainActivity.EXTRA_UI_SEED_USERNAME, MOCK_USERNAME)
                }
                if (!initialRoute.isNullOrBlank()) {
                    putExtra(MainActivity.EXTRA_UI_INITIAL_ROUTE, initialRoute)
                }
            }
        )
    ) { rule ->
        var activity: MainActivity? = null
        rule.scenario.onActivity { activity = it }
        checkNotNull(activity)
    }
}

@OptIn(ExperimentalTestApi::class)
abstract class BaseMockUiSmokeTest(
    seedSession: Boolean = false,
    initialRoute: String? = null
) {

    @get:Rule(order = 1)
    val composeRule = createMockComposeRule(
        seedSession = seedSession,
        initialRoute = initialRoute
    )

    protected fun waitForText(text: String, timeoutMillis: Long = 20_000) {
        composeRule.waitUntilAtLeastOneExists(hasText(text), timeoutMillis)
    }

    protected fun signInToMockHome(username: String = MOCK_USERNAME) {
        composeRule.onNodeWithTag("login.username").performScrollTo().assertIsDisplayed().performTextReplacement(username)
        composeRule.onNodeWithTag("login.password").performScrollTo().assertIsDisplayed().performTextReplacement(MOCK_PASSWORD)
        composeRule.onNodeWithTag("login.submit").performScrollTo().assertIsEnabled().performClick()

        assertPrimaryTabsVisible()
    }

    protected fun assertPrimaryTabsVisible() {
        composeRule.waitUntilAtLeastOneExists(hasTestTag("tab.${Routes.HOME}"), 20_000)
        composeRule.onNodeWithTag("tab.${Routes.HOME}").assertIsDisplayed()
        composeRule.onNodeWithTag("tab.${Routes.MESSAGES}").assertIsDisplayed()
        composeRule.onNodeWithTag("tab.${Routes.PROFILE}").assertIsDisplayed()
    }
}

class MockLoginUiSmokeTest : BaseMockUiSmokeTest() {

    @Test
    fun mockLoginShowsPrimaryTabs() {
        signInToMockHome()
    }
}

class MockMessagesUiSmokeTest : BaseMockUiSmokeTest(
    seedSession = true,
    initialRoute = Routes.MESSAGES
) {

    @Test
    fun mockMessagesRouteShowsChatsInteractionsAndNotices() {
        waitForText("苏晚晴")
        composeRule.onNodeWithText("公告").assertIsDisplayed().performClick()
        waitForText("系统公告")
        composeRule.onNodeWithText("系统公告").assertIsDisplayed()
    }
}

class MockMarketplaceUiSmokeTest : BaseMockUiSmokeTest(
    seedSession = true,
    initialRoute = Routes.MARKETPLACE
) {

    @Test
    fun mockMarketplaceRouteShowsListAndDetail() {
        waitForText("二手交易")
        composeRule.onNodeWithText("二手交易").assertIsDisplayed()
        composeRule.onNodeWithText("我的发布").assertIsDisplayed()
        composeRule.onNodeWithText("发布商品").assertIsDisplayed()
    }
}

class MockGradeUiSmokeTest : BaseMockUiSmokeTest(
    seedSession = true,
    initialRoute = Routes.GRADE
) {

    @Test
    fun mockGradeRouteShowsAcademicContent() {
        waitForText("成绩查询")
        composeRule.onNodeWithText("成绩查询").assertIsDisplayed()
        composeRule.onNodeWithText("大一").assertIsDisplayed()
        composeRule.onNodeWithText("3 门课程").assertIsDisplayed()
    }
}
