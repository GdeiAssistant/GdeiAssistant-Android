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
