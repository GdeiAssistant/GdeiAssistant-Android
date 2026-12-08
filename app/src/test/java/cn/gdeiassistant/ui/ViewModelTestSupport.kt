package cn.gdeiassistant.ui

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.joinAll
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeout

/**
 * Waits until every coroutine launched in [viewModelScope] has finished, including superseded
 * (stale) loads that are not cancelled. Call it after releasing a stale request so assertions run
 * only once its result has really been delivered to, and handled or dropped by, the view model.
 */
suspend fun ViewModel.awaitViewModelIdle(timeoutMs: Long = 5_000) {
    val scopeJob = viewModelScope.coroutineContext[Job] ?: return
    withContext(Dispatchers.Default) {
        withTimeout(timeoutMs) { scopeJob.children.toList().joinAll() }
    }
}

/**
 * Captures long-lived jobs (such as flow collectors or polling loops) already running in
 * [viewModelScope] so tests can subsequently join only newly launched request jobs.
 */
fun ViewModel.snapshotViewModelJobs(): Set<Job> {
    val scopeJob = viewModelScope.coroutineContext[Job] ?: return emptySet()
    return scopeJob.children.toSet()
}

/**
 * Waits for every coroutine in [viewModelScope] except the [baseline] long-lived jobs to finish.
 */
suspend fun ViewModel.awaitViewModelJobsExcept(baseline: Set<Job>, timeoutMs: Long = 5_000) {
    val scopeJob = viewModelScope.coroutineContext[Job] ?: return
    withContext(Dispatchers.Default) {
        withTimeout(timeoutMs) {
            scopeJob.children.filterNot { it in baseline }.toList().joinAll()
        }
    }
}

/**
 * Cancels all coroutines in [viewModelScope] before [kotlinx.coroutines.test.resetMain] so
 * long-lived flow collectors or polling loops cannot dispatch to Main after a test ends.
 */
fun ViewModel.cancelViewModelScope() {
    viewModelScope.coroutineContext[Job]?.cancel()
}
