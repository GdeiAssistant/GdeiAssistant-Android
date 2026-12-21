package cn.gdeiassistant.ui.grade

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import cn.gdeiassistant.R
import cn.gdeiassistant.data.GradeRepository
import cn.gdeiassistant.data.SessionManager
import cn.gdeiassistant.network.isCurrentGradeYearUnavailable
import cn.gdeiassistant.network.isSchoolFeatureDisabled
import cn.gdeiassistant.ui.util.UiText
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject
import kotlinx.collections.immutable.toPersistentList
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

@HiltViewModel
class GradeViewModel @Inject constructor(
    private val repository: GradeRepository,
    sessionManager: SessionManager
) : ViewModel() {

    private val _state = MutableStateFlow(GradeUiState())
    val state: StateFlow<GradeUiState> = _state.asStateFlow()

    private val nonDefaultSchool = sessionManager.currentSchool()?.isDefault == false
    private var loadJob: Job? = null
    private var loadGeneration = 0

    init {
        loadGrades()
    }

    fun loadGrades(year: Int? = null) {
        val generation = ++loadGeneration
        loadJob?.cancel()
        loadJob = viewModelScope.launch {
            _state.update { it.copy(isLoading = true, error = null, unavailableMessage = null) }
            repository.loadGrades(year).fold(
                onSuccess = { result ->
                    if (generation != loadGeneration) return@fold
                    val resolvedYear = year ?: _state.value.selectedYear
                    val firstTermGrades = result?.firstTermGradeList.orEmpty().toPersistentList()
                    val secondTermGrades = result?.secondTermGradeList.orEmpty().toPersistentList()
                    _state.update {
                        it.copy(
                            isLoading = false,
                            rawResult = result,
                            selectedYear = resolvedYear,
                            selectedTerm = it.selectedTerm.resolveWith(
                                firstTermHasData = firstTermGrades.isNotEmpty(),
                                secondTermHasData = secondTermGrades.isNotEmpty()
                            ),
                            firstTermGrades = firstTermGrades,
                            secondTermGrades = secondTermGrades
                        )
                    }
                },
                onFailure = { throwable ->
                    if (generation != loadGeneration) return@fold
                    val message = throwable.message?.takeIf(String::isNotBlank)?.let { UiText.DynamicString(it) }
                        ?: UiText.StringResource(R.string.load_failed)
                    val unavailable = when {
                        throwable.isSchoolFeatureDisabled() -> UiText.StringResource(R.string.school_feature_unavailable)
                        nonDefaultSchool && throwable.isCurrentGradeYearUnavailable() -> message
                        else -> null
                    }
                    _state.update {
                        it.copy(
                            isLoading = false,
                            unavailableMessage = unavailable,
                            error = if (unavailable == null) message else null
                        )
                    }
                }
            )
        }
    }

    fun setYear(year: Int) {
        _state.update { it.copy(selectedYear = year) }
        loadGrades(year)
    }

    fun setTerm(term: GradeTerm) {
        _state.update { it.copy(selectedTerm = term) }
    }

    fun refresh() {
        loadGrades(_state.value.selectedYear)
    }
}

private fun GradeTerm.resolveWith(firstTermHasData: Boolean, secondTermHasData: Boolean): GradeTerm {
    return when (this) {
        GradeTerm.FIRST -> if (firstTermHasData || !secondTermHasData) GradeTerm.FIRST else GradeTerm.SECOND
        GradeTerm.SECOND -> if (secondTermHasData || !firstTermHasData) GradeTerm.SECOND else GradeTerm.FIRST
    }
}
