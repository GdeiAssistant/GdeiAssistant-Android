package cn.gdeiassistant.ui

import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.onFirst
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import cn.gdeiassistant.ui.navigation.Routes
import org.junit.Test

@OptIn(ExperimentalTestApi::class)
class MockReportUiTest : BaseMockUiSmokeTest(seedSession = true, initialRoute = Routes.TOPIC) {

    @Test
    fun aPostCanBeReportedFromItsDetailPage() {
        composeRule.waitUntilAtLeastOneExists(hasText("春招准备", substring = true), 20_000)
        composeRule.onAllNodes(hasText("春招准备", substring = true)).onFirst().performClick()

        composeRule.waitUntilAtLeastOneExists(hasTestTag("report.open"), 20_000)
        composeRule.onNodeWithTag("report.open").performClick()
        waitForText("举报内容")
        composeRule.onNodeWithText("欺诈或虚假信息").performClick().assertIsSelected()
        composeRule.onNodeWithText("提交举报").performClick()

        composeRule.waitUntilDoesNotExist(hasText("举报内容"), 20_000)
    }
}
