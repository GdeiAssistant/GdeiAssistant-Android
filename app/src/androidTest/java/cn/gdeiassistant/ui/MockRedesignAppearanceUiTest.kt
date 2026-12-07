package cn.gdeiassistant.ui

import android.content.ContentValues
import android.graphics.Bitmap
import android.os.Environment
import android.provider.MediaStore
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.assert
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertTextEquals
import androidx.compose.ui.test.captureToImage
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performScrollToNode
import androidx.test.platform.app.InstrumentationRegistry
import cn.gdeiassistant.data.UserPreferencesRepository
import cn.gdeiassistant.ui.home.campusNow
import cn.gdeiassistant.ui.navigation.Routes
import java.time.LocalTime
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.Test
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream

/** Render the redesigned primary screens with real Compose and demo data. */
@OptIn(ExperimentalTestApi::class)
class MockRedesignAppearanceUiTest : BaseMockUiSmokeTest(seedSession = true, initialRoute = Routes.HOME) {

    @Test
    fun primaryScreensRemainUsableInBothThemesAtMaximumAppFontSize() {
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        val preferences = UserPreferencesRepository(context)
        val originalTheme = runBlocking { preferences.themeMode.first() }
        val originalFont = runBlocking { preferences.fontScaleStep.first() }
        val resolver = context.contentResolver
        val uri = checkNotNull(resolver.insert(MediaStore.Downloads.EXTERNAL_CONTENT_URI, ContentValues().apply {
            put(MediaStore.MediaColumns.DISPLAY_NAME, "redesign-appearance.zip")
            put(MediaStore.MediaColumns.MIME_TYPE, "application/zip")
            put(MediaStore.MediaColumns.RELATIVE_PATH, "${Environment.DIRECTORY_DOWNLOADS}/GdeiSocialUiEvidence")
            put(MediaStore.MediaColumns.IS_PENDING, 1)
        }))
        try {
            ZipOutputStream(checkNotNull(resolver.openOutputStream(uri))).use { output ->
                listOf(UserPreferencesRepository.THEME_LIGHT, UserPreferencesRepository.THEME_DARK).forEach { theme ->
                    setAppearance(preferences, theme, step = 3)
                    assertPrimaryTabsVisible()
                    composeRule.onNodeWithTag("tab.${Routes.HOME}").performClick()

                    // Verify v4 home masthead (knockout date) and today's course card content at the largest scale.
                    scrollHomeToTag("home.knockoutDate")
                    composeRule.onNodeWithTag("home.knockoutDate").assertIsDisplayed()
                    assertHomeCourseCardContent()
                    capture(output, "redesign-$theme-large-home.png")

                    listOf(Routes.MESSAGES, Routes.PROFILE).forEach { route ->
                        composeRule.onNodeWithTag("tab.$route").assertIsDisplayed().performClick()
                        if (route == Routes.PROFILE) {
                            composeRule.waitUntilAtLeastOneExists(hasTestTag("profile.social.stats"), 20_000)
                            listOf("following", "followers", "friends").forEach { kind ->
                                composeRule.onNodeWithTag("profile.social.$kind").assertIsDisplayed()
                            }
                        }
                        composeRule.waitForIdle()
                        capture(output, "redesign-$theme-large-$route.png")
                    }

                    composeRule.onNodeWithTag("tab.${Routes.HOME}").performClick()
                    openSchedule()
                    capture(output, "redesign-$theme-large-schedule.png")

                    // Defect 2 is covered by the large-scale screenshots: the section column
                    // grows so the first-class label keeps its single line when a class is shown.
                    setAppearance(preferences, theme, step = 1)
                    composeRule.waitForIdle()
                    capture(output, "redesign-$theme-normal-schedule.png")

                    composeRule.onNodeWithContentDescription("返回").assertIsDisplayed().performClick()
                    assertPrimaryTabsVisible()
                    scrollHomeToTag("home.knockoutDate")
                    composeRule.onNodeWithTag("home.knockoutDate").assertIsDisplayed()
                    capture(output, "redesign-$theme-normal-home.png")
                }
            }
            resolver.update(uri, ContentValues().apply { put(MediaStore.MediaColumns.IS_PENDING, 0) }, null, null)
        } finally {
            runBlocking {
                preferences.setThemeMode(originalTheme)
                preferences.setFontScaleStep(originalFont)
            }
        }
    }

    private fun setAppearance(preferences: UserPreferencesRepository, theme: String, step: Int) {
        runBlocking {
            preferences.setThemeMode(theme)
            preferences.setFontScaleStep(step)
        }
        composeRule.waitForIdle()
    }

    private fun scrollHomeToTag(tag: String) {
        composeRule.waitUntilAtLeastOneExists(hasTestTag("home.list"), 20_000)
        composeRule.onNodeWithTag("home.list").performScrollToNode(hasTestTag(tag))
        composeRule.onNodeWithTag(tag).performScrollTo()
    }

    private fun assertHomeCourseCardContent() {
        scrollHomeToTag("home.todayCourseCard")
        composeRule.onNodeWithTag("home.scheduleErrorCard").assertDoesNotExist()
        val courseCard = composeRule.onNodeWithTag("home.todayCourseCard").assertIsDisplayed()
        val now = campusNow()
        val expectedCourse = when (now.dayOfWeek.value - 1) {
            0 -> Triple("移动应用开发", "08:30", LocalTime.of(10, 0))
            2 -> Triple("计算机网络", "10:20", LocalTime.of(11, 50))
            4 -> Triple("软件工程", "14:30", LocalTime.of(16, 0))
            5 -> Triple("大学英语", "16:10", LocalTime.of(19, 40))
            else -> null
        }
        when {
            expectedCourse == null -> {
                courseCard.assert(hasText("今日课表"))
                courseCard.assert(hasText("今日无课"))
            }
            expectedCourse.third.isAfter(now.toLocalTime()) -> {
                courseCard.assert(hasText("下一节课 · ${expectedCourse.second}"))
                courseCard.assert(hasText(expectedCourse.first))
            }
            else -> {
                courseCard.assert(hasText("今日课表"))
                courseCard.assert(hasText("今日课程已结束"))
            }
        }
    }

    private fun openSchedule() {
        val scheduleTileTag = "home.common.${Routes.SCHEDULE}"
        scrollHomeToTag(scheduleTileTag)
        composeRule.onNodeWithTag(scheduleTileTag)
            .assertIsDisplayed()
            .assertTextEquals("课表")
            .performClick()
        composeRule.waitForIdle()
        // The day strip is part of the loaded timetable, not of the loading placeholder.
        composeRule.waitUntilAtLeastOneExists(hasText("周一"), 20_000)
        composeRule.waitForIdle()
    }

    private fun capture(output: ZipOutputStream, name: String) {
        composeRule.waitForIdle()
        val bitmap = composeRule.onRoot().captureToImage().asAndroidBitmap()
        output.putNextEntry(ZipEntry(name))
        check(bitmap.compress(Bitmap.CompressFormat.PNG, 100, output))
        output.closeEntry()
    }
}
