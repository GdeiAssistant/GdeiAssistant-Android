package cn.gdeiassistant.ui

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.cancelAndJoin
import kotlinx.coroutines.joinAll
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.withContext

/** Wait for finite requests, including any follow-up jobs they start before returning. */
suspend fun ViewModel.awaitViewModelIdle() = awaitViewModelJobsExcept(emptySet())

/** Capture persistent collectors and polling loops before starting a new request. */
fun ViewModel.snapshotViewModelJobs(): Set<Job> =
    viewModelScope.coroutineContext[Job]?.children?.toSet().orEmpty()

suspend fun ViewModel.awaitViewModelJobsExcept(baseline: Set<Job>) {
    while (true) {
        val requests = snapshotViewModelJobs() - baseline
        if (requests.isEmpty()) return
        requests.joinAll()
    }
}

fun ViewModel.cancelViewModelScope() {
    viewModelScope.coroutineContext[Job]?.cancel()
}

suspend fun ViewModel.cancelAndJoinViewModelScope() {
    val scopeJob = viewModelScope.coroutineContext[Job] ?: return
    withContext(NonCancellable) { scopeJob.cancelAndJoin() }
}

/** JUnit creates one tracker per test. Call cancelAll in @After while test Main is installed. */
class TrackedViewModels {
    private val created = mutableListOf<ViewModel>()

    fun <T : ViewModel> track(viewModel: T): T {
        created += viewModel
        return viewModel
    }

    fun cancelAll() {
        val jobs = created.mapNotNull { it.viewModelScope.coroutineContext[Job] }
        created.clear()
        jobs.forEach { it.cancel() }
        // runTest inherits Main's scheduler and runs queued cancellation continuations.
        // Blocking the test thread on a real dispatcher would strand those continuations.
        if (jobs.any { !it.isCompleted }) runTest { jobs.joinAll() }
    }
}
