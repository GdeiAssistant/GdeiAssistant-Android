package cn.gdeiassistant.ui.schedule

import android.content.Context
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import cn.gdeiassistant.R
import cn.gdeiassistant.data.ScheduleRepository
import cn.gdeiassistant.data.SettingsRepository
import cn.gdeiassistant.network.isSchoolFeatureDisabled
import cn.gdeiassistant.ui.schedule.presentation.ALL_WEEKS
import cn.gdeiassistant.ui.schedule.presentation.campusWeekMonday
import cn.gdeiassistant.ui.schedule.presentation.resolveWeekSelection
import cn.gdeiassistant.ui.schedule.presentation.scheduleRequestWeek
import dagger.hilt.android.lifecycle.HiltViewModel
import dagger.hilt.android.qualifiers.ApplicationContext
import javax.inject.Inject
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

@HiltViewModel
class ScheduleViewModel @Inject constructor(
    private val repository: ScheduleRepository,
    private val settingsRepository: SettingsRepository,
    @ApplicationContext private val context: Context
) : ViewModel() {

    private val _state = MutableStateFlow(ScheduleUiState())
    val state: StateFlow<ScheduleUiState> = _state.asStateFlow()


    private var loadJob: Job? = null
    private var sectionTimesJob: Job? = null
    private var loadGeneration = 0

    /** null 表示由后端决定当前教学周 */
    private var requestedWeek: Int? = null

    init {
        observeBackgroundSetting()
        ensureSectionTimesLoaded()
        loadSchedule(null)
    }

    fun ensureSectionTimesLoaded() {
        if (_state.value.sectionTimes != null || sectionTimesJob?.isActive == true) return
        sectionTimesJob = viewModelScope.launch {
            try {
                val times = try {
                    repository.loadSectionTimes().getOrNull()
                } catch (cancelled: CancellationException) {
                    throw cancelled
                } catch (_: Throwable) {
                    null
                }
                if (times != null) {
                    _state.update { it.copy(sectionTimes = times) }
                }
            } finally {
                sectionTimesJob = null
            }
        }
    }


    fun loadSchedule(week: Int?) {
        requestedWeek = week
        val generation = ++loadGeneration
        loadJob?.cancel()
        loadJob = viewModelScope.launch {
            _state.update { it.copy(isLoading = true, error = null, schoolUnavailable = false) }
            repository.loadSchedule(week).fold(
                onSuccess = { result ->
                    if (generation != loadGeneration) return@fold
                    val list = result?.scheduleList.orEmpty()
                    val maxRow = list.maxOfOrNull { (it.row ?: 0) + (it.scheduleLength ?: 1).coerceAtLeast(1) - 1 } ?: 0
                    val serverWeek = result?.week
                    val serverCurrentWeek = serverWeek?.takeIf { w -> w > 0 }
                    _state.update {
                        val currentWeek = if (week == null) serverCurrentWeek else it.currentWeek
                        it.copy(
                            isLoading = false,
                            scheduleList = list,
                            // Without a requested week, `week = 0` selects "All weeks"; an explicit
                            // week is never replaced by 0.
                            selectedWeek = if (week == null) serverWeek ?: it.selectedWeek else serverCurrentWeek ?: week,
                            currentWeek = currentWeek,
                            weekUnknown = if (week == null) serverWeek == ALL_WEEKS else it.weekUnknown,
                            currentWeekMonday = if (week == null) {
                                currentWeek?.let { campusWeekMonday() }
                            } else {
                                it.currentWeekMonday
                            },
                            totalSections = (maxRow + 1).coerceIn(10, 14)
                        )
                    }
                },
                onFailure = { e ->
                    if (generation != loadGeneration) return@fold
                    if (e.isSchoolFeatureDisabled()) {
                        _state.update { it.copy(isLoading = false, schoolUnavailable = true) }
                        return@fold
                    }
                    _state.update {
                        it.copy(isLoading = false, error = e.message ?: context.getString(R.string.load_failed))
                    }
                }
            )
        }
    }

    /** Week 1..maxWeeks requests that week; [ALL_WEEKS] (only while the week is unknown) requests every course. */
    fun setWeek(week: Int) {
        val selection = _state.value.let { resolveWeekSelection(week, it.maxWeeks, it.weekUnknown) }
        _state.update { it.copy(selectedWeek = selection) }
        loadSchedule(scheduleRequestWeek(selection))
    }

    fun refresh() {
        ensureSectionTimesLoaded()
        loadSchedule(requestedWeek)
    }

    fun setBackgroundImageUri(uri: String?) {
        viewModelScope.launch {
            settingsRepository.setScheduleBackgroundUri(uri)
        }
    }

    private fun observeBackgroundSetting() {
        viewModelScope.launch {
            settingsRepository.scheduleBackgroundUri.collectLatest { uri ->
                _state.update { it.copy(backgroundImageUri = uri) }
            }
        }
    }
}
