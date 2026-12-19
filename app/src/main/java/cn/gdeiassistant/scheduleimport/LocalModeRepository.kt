package cn.gdeiassistant.scheduleimport

import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.withContext

class LocalModeRepository(
    private val store: LocalTimetableStore,
    private val io: CoroutineDispatcher,
    private val hasAccount: () -> Boolean,
) {
    private val revision = MutableStateFlow(0L)
    private val enabled = MutableStateFlow(true)
    val timetable: Flow<LocalTimetable?> = revision.map { store.read() }.flowOn(io)

    // SessionManager has a snapshot API only. Observe it only while a local route is possible.
    @OptIn(ExperimentalCoroutinesApi::class)
    val isLocalMode: Flow<Boolean> = combine(timetable, enabled) { table, active ->
        table != null && active
    }.flatMapLatest { available ->
        if (!available) flowOf(false) else flow {
            while (true) {
                emit(!hasAccount())
                delay(1000)
            }
        }
    }.distinctUntilChanged().flowOn(io)

    fun enter() { enabled.value = true }

    /** Suspend local routing for this process, for example while choosing account login. */
    fun leave() { enabled.value = false }

    suspend fun save(value: LocalTimetable) = withContext(io) {
        store.replace(value)
        revision.update { it + 1 }
        enter()
    }

    suspend fun delete() = withContext(io) {
        store.delete()
        revision.update { it + 1 }
    }
}
