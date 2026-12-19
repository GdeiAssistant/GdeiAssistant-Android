package cn.gdeiassistant.ui.messages

import java.util.concurrent.atomic.AtomicInteger
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.Job
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.job

/**
 * List and count requests run concurrently. Join the selected IO call before marking items read
 * so the test knows it captured the old read epoch, even when the other call started first.
 */
internal class RequestCompletion(private val requestNumber: Int) {
    private val calls = AtomicInteger()
    private val request = CompletableDeferred<Job>()

    suspend fun record() {
        if (calls.incrementAndGet() == requestNumber) {
            request.complete(currentCoroutineContext().job)
        }
    }

    suspend fun await() = request.await().join()
}
