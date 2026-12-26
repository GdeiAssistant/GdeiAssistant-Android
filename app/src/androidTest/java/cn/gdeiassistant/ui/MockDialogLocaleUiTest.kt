package cn.gdeiassistant.ui

import android.content.res.Configuration
import android.content.res.Resources
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.hasAnyAncestor
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.isDialog
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.test.platform.app.InstrumentationRegistry
import cn.gdeiassistant.R
import cn.gdeiassistant.ui.navigation.Routes
import java.util.Locale
import org.junit.Assume.assumeTrue
import org.junit.Test

@OptIn(ExperimentalTestApi::class)
class MockDialogLocaleUiTest : BaseMockUiSmokeTest(seedSession = true, initialRoute = Routes.SCHEDULE) {
    @Test
    fun weekPickerUsesSimplifiedChineseOnANonChineseSystem() {
        val zhCn = Locale.forLanguageTag("zh-CN")
        assumeTrue(
            // Default resources are Chinese, so only a translated system language can expose the bug.
            "This regression requires an English system language",
            Resources.getSystem().configuration.locales[0].language == "en"
        )
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        val configuration = Configuration(context.resources.configuration).also { it.setLocale(zhCn) }
        val chinese = context.createConfigurationContext(configuration)
        composeRule.waitUntilAtLeastOneExists(hasTestTag("schedule.week"), 20_000)
        composeRule.onNodeWithTag("schedule.week").performClick()

        composeRule.waitUntilAtLeastOneExists(isDialog(), 20_000)
        val inDialog = hasAnyAncestor(isDialog())
        listOf(
            chinese.getString(R.string.schedule_select_week_title),
            chinese.getString(R.string.schedule_week_nth, 1),
            chinese.getString(R.string.back)
        ).forEach { text ->
            composeRule.onNode(hasText(text) and inDialog).assertIsDisplayed()
        }
    }
}
