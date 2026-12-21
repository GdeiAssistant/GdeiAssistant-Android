package cn.gdeiassistant.ui.login

import cn.gdeiassistant.model.LoginSchool
import cn.gdeiassistant.network.AppException
import cn.gdeiassistant.ui.util.UiText
import java.io.InterruptedIOException

data class LoginUiState(
    val username: String = "",
    val password: String = "",
    val isMockModeEnabled: Boolean = false,
    val canUseDemoMode: Boolean = false,
    val isMockModeUpdating: Boolean = false,
    val isCampusCredentialConsentChecked: Boolean = false,
    val isLoading: Boolean = false,
    val schools: List<LoginSchool> = emptyList(),
    val selectedId: String? = null,
    val schoolRejected: Boolean = false,
    val showImportHint: Boolean = false,
    val errorMessage: UiText? = null
) {
    val showSchoolPicker get() = schools.size > 1
    val selectedSchool get() = schools.find { it.school.id == selectedId }

    fun withDataSource(mock: Boolean) = copy(
        isMockModeEnabled = mock,
        schools = emptyList(),
        selectedId = null,
        schoolRejected = false,
        showImportHint = false,
        errorMessage = null
    )

    fun withCatalogue(list: List<LoginSchool>): LoginUiState {
        if (schoolRejected && list.isEmpty()) return this
        return copy(
            schools = list,
            selectedId = if (schoolRejected && list.size > 1) null
                else list.find { it.school.isDefault }?.school?.id
        )
    }

    val requiresCampusCredentialConsent: Boolean
        get() = !isMockModeEnabled

    val canSubmit: Boolean
        get() = username.isNotBlank() && password.isNotBlank() && !isLoading && !isMockModeUpdating &&
            (!showSchoolPicker || selectedSchool != null)
}

sealed class LoginEvent {
    data object NavigateToHome : LoginEvent()
}

internal fun Throwable.isLoginServiceFailure(): Boolean {
    if (this is InterruptedIOException) return true
    if (this !is AppException || errorCode == "LOGIN_THROTTLED" || errorCode == "SCHOOL_NOT_AVAILABLE") return false
    if (code == 401 || code == 429 || code == 40017) return false
    return code == 408 || code in 500..599 || code == 50001 || code == 50301 || cause is InterruptedIOException
}
