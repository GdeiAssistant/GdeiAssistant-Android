package cn.gdeiassistant.ui.datacenter

import cn.gdeiassistant.ui.TrackedViewModels
import android.content.Context
import cn.gdeiassistant.data.DataCenterRepository
import cn.gdeiassistant.model.ElectricityBill
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.mockito.kotlin.mock
import org.mockito.kotlin.verify
import org.mockito.kotlin.whenever

@OptIn(ExperimentalCoroutinesApi::class)
class ElectricityFeesViewModelTest {

    private val viewModels = TrackedViewModels()

    private val testDispatcher = StandardTestDispatcher()
    private lateinit var repository: DataCenterRepository
    private lateinit var context: Context

    @Before
    fun setUp() {
        Dispatchers.setMain(testDispatcher)
        repository = mock()
        context = mock()
    }

    @After
    fun tearDown() {
        viewModels.cancelAll()
        Dispatchers.resetMain()
    }

    @Test
    fun submitIgnoresDuplicateInvocationWhileLoading() = runTest(testDispatcher) {
        val viewModel = viewModels.track(ElectricityFeesViewModel(repository, context))
        viewModel.updateYear(2025)
        viewModel.updateName("张三")
        viewModel.updateStudentNumber("20230000001")
        val expectedQuery = viewModel.state.value.query
        val expectedBill = ElectricityBill(
            year = 2025,
            buildingNumber = "北苑 1 栋",
            roomNumber = "301",
            peopleNumber = "4",
            department = "计算机学院",
            usedElectricAmount = "120.00",
            freeElectricAmount = "20.00",
            feeBasedElectricAmount = "100.00",
            electricPrice = "0.65",
            totalElectricBill = "65.00",
            averageElectricBill = "16.25"
        )
        whenever(repository.queryElectricity(expectedQuery)).thenReturn(Result.success(expectedBill))

        viewModel.submit()
        assertTrue(viewModel.state.value.isLoading)

        // Second submission while the first request is in flight must be ignored.
        viewModel.submit()
        advanceUntilIdle()

        assertFalse(viewModel.state.value.isLoading)
        assertEquals(expectedBill, viewModel.state.value.bill)
        verify(repository).queryElectricity(expectedQuery)
    }
}
