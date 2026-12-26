package cn.gdeiassistant.ui.report

import cn.gdeiassistant.MainDispatcherRule
import cn.gdeiassistant.data.ReportModule
import cn.gdeiassistant.data.ReportReason
import cn.gdeiassistant.data.ReportRepository
import cn.gdeiassistant.model.JsonResult
import cn.gdeiassistant.network.api.ModerationApi
import cn.gdeiassistant.network.api.ReportRequest
import cn.gdeiassistant.ui.TrackedViewModels
import cn.gdeiassistant.ui.awaitViewModelIdle
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.runTest
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class ReportViewModelTest {

    @get:Rule val mainDispatcher = MainDispatcherRule()

    private val viewModels = TrackedViewModels()
    private val sent = mutableListOf<ReportRequest>()

    @After
    fun tearDown() = viewModels.cancelAll()

    private fun viewModel(response: JsonResult) = viewModels.track(
        ReportViewModel(ReportRepository(object : ModerationApi {
            override suspend fun report(body: ReportRequest): JsonResult {
                sent += body
                return response
            }
        }))
    )

    @Test
    fun sendsServerCodesAndTrimsTheNote() = runTest {
        val viewModel = viewModel(JsonResult(success = true))
        viewModel.send(ReportModule.LOST_FOUND, "9", ReportReason.FRAUD, "  fake  ")
        viewModel.awaitViewModelIdle()

        assertEquals(listOf(ReportRequest("lostandfound", "9", "fraud", "fake")), sent)
        assertEquals(ReportState.Sent, viewModel.state.value)
    }

    @Test
    fun aRefusedReportKeepsTheServerMessage() = runTest {
        val viewModel = viewModel(JsonResult(success = false, message = "内容不存在或已删除"))
        viewModel.send(ReportModule.SOCIAL, "public-1", ReportReason.OTHER, "")
        viewModel.awaitViewModelIdle()

        assertEquals(ReportState.Failed("内容不存在或已删除"), viewModel.state.value)
    }
}
