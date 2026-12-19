package cn.gdeiassistant

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.TestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.setMain
import org.junit.rules.ExternalResource

/** Keep Main installed through @After, including when setup, assertions or cleanup fail. */
@OptIn(ExperimentalCoroutinesApi::class)
class MainDispatcherRule(
    private val dispatcher: TestDispatcher = StandardTestDispatcher()
) : ExternalResource() {
    override fun before() {
        Dispatchers.setMain(dispatcher)
    }

    override fun after() {
        try {
            // Synchronous callers can enqueue fire-and-forget events without entering runTest.
            dispatcher.scheduler.runCurrent()
        } finally {
            Dispatchers.resetMain()
        }
    }
}
