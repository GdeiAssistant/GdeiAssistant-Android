package cn.gdeiassistant.ui.about

import android.content.Context
import androidx.core.content.pm.PackageInfoCompat
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import cn.gdeiassistant.data.SettingsRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import dagger.hilt.android.qualifiers.ApplicationContext
import javax.inject.Inject
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class AboutUiState(
    val currentVersionName: String = "",
    val currentVersionCode: Long = 0L,
    val isMockModeEnabled: Boolean = false
)

@HiltViewModel
class AboutViewModel @Inject constructor(
    private val settingsRepository: SettingsRepository,
    @ApplicationContext private val context: Context
) : ViewModel() {

    private val _state = MutableStateFlow(AboutUiState())
    val state: StateFlow<AboutUiState> = _state.asStateFlow()

    init {
        loadLocalVersionInfo()
        observeDataSource()
    }

    private fun loadLocalVersionInfo() {
        val packageManager = context.packageManager
        val packageName = context.packageName
        @Suppress("DEPRECATION")
        val packageInfo = packageManager.getPackageInfo(packageName, 0)
        _state.update {
            it.copy(
                currentVersionName = packageInfo.versionName.orEmpty(),
                currentVersionCode = PackageInfoCompat.getLongVersionCode(packageInfo)
            )
        }
    }

    private fun observeDataSource() {
        viewModelScope.launch {
            settingsRepository.isMockModeEnabled.collectLatest { enabled ->
                _state.update { it.copy(isMockModeEnabled = enabled) }
            }
        }
    }
}
