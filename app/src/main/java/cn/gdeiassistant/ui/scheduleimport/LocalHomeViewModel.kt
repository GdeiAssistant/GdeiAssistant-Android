package cn.gdeiassistant.ui.scheduleimport

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import cn.gdeiassistant.scheduleimport.LocalModeRepository
import cn.gdeiassistant.scheduleimport.LocalTimetable
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import javax.inject.Inject

/** Local-mode home. Holds no account state; leaving or deleting ends local routing. */
@HiltViewModel
class LocalHomeViewModel @Inject constructor(private val local: LocalModeRepository) : ViewModel() {
    /** Null until the first answer; false once an account is active, the file is gone or the user left. */
    val active: StateFlow<Boolean?> = local.isLocalMode
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)

    val timetable: StateFlow<LocalTimetable?> = local.timetable
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)

    private val week = MutableStateFlow<Int?>(null)
    /** The week the student picked, or null to follow the computed initial week. */
    val selectedWeek: StateFlow<Int?> = week.asStateFlow()

    fun selectWeek(value: Int) {
        if (value > 0) week.value = value
    }

    /** Pauses local routing for this process so the account login can take over. */
    fun signIn() = local.leave()

    fun delete() {
        viewModelScope.launch { local.delete() }
    }
}
