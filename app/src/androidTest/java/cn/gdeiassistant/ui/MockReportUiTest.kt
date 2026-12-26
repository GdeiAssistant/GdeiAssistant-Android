package cn.gdeiassistant.ui

import android.content.ContentValues
import android.graphics.Bitmap
import android.os.Environment
import android.provider.MediaStore
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.captureToImage
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.isDialog
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.test.platform.app.InstrumentationRegistry
import cn.gdeiassistant.ui.navigation.Routes
import org.junit.Test

@OptIn(ExperimentalTestApi::class)
class MockReportUiTest : BaseMockUiSmokeTest(seedSession = true, initialRoute = Routes.MARKETPLACE) {

    @Test
    fun aPostCanBeReportedFromItsDetailPage() {
        waitForText("公路自行车头盔")
        composeRule.onNodeWithText("公路自行车头盔").performClick()

        composeRule.waitUntilAtLeastOneExists(hasTestTag("report.open"), 20_000)
        composeRule.onNodeWithTag("report.open").performClick()
        waitForText("举报内容")
        composeRule.onNodeWithText("欺诈或虚假信息").performClick().assertIsSelected()
        captureDialog()
        composeRule.onNodeWithText("提交举报").performClick()

        composeRule.waitUntilDoesNotExist(hasText("举报内容"), 20_000)
    }

    private fun captureDialog() {
        val bitmap = composeRule.onNode(isDialog()).captureToImage().asAndroidBitmap()
        val resolver = InstrumentationRegistry.getInstrumentation().targetContext.contentResolver
        val uri = checkNotNull(resolver.insert(MediaStore.Downloads.EXTERNAL_CONTENT_URI, ContentValues().apply {
            put(MediaStore.MediaColumns.DISPLAY_NAME, "report-dialog.png")
            put(MediaStore.MediaColumns.MIME_TYPE, "image/png")
            put(MediaStore.MediaColumns.RELATIVE_PATH, "${Environment.DIRECTORY_DOWNLOADS}/GdeiSocialUiEvidence")
        }))
        checkNotNull(resolver.openOutputStream(uri)).use { bitmap.compress(Bitmap.CompressFormat.PNG, 100, it) }
    }
}
