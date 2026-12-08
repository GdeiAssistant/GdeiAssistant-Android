package cn.gdeiassistant.ui.profile

import android.widget.Toast
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.NavHostController
import cn.gdeiassistant.R
import cn.gdeiassistant.ui.components.HairlineListRow
import cn.gdeiassistant.ui.components.LazyScreen
import cn.gdeiassistant.ui.components.LingnanPageHeader
import cn.gdeiassistant.ui.components.LingnanSectionTitle
import cn.gdeiassistant.ui.components.SurfaceCard
import cn.gdeiassistant.ui.navigation.Routes
import kotlinx.coroutines.flow.collectLatest

@Composable
fun ProfileSettingsScreen(navController: NavHostController) {
    val context = LocalContext.current
    val viewModel: ProfileSettingsViewModel = hiltViewModel()
    val state by viewModel.state.collectAsStateWithLifecycle()
    var showRevokeConfirmation by rememberSaveable { mutableStateOf(false) }
    var showDeleteConfirmation by rememberSaveable { mutableStateOf(false) }

    LaunchedEffect(viewModel) {
        viewModel.events.collectLatest { event ->
            when (event) {
                is ProfileSettingsEvent.ShowMessage -> Toast.makeText(context, event.message, Toast.LENGTH_LONG).show()
            }
        }
    }

    if (showRevokeConfirmation) {
        CampusCredentialConfirmationDialog(
            title = stringResource(R.string.profile_settings_campus_credentials_revoke_title),
            message = stringResource(R.string.profile_settings_campus_credentials_revoke_confirmation),
            confirmText = stringResource(R.string.profile_settings_campus_credentials_revoke_action),
            enabled = !state.isCampusCredentialActionRunning && !state.isBackendTargetChanging,
            onDismiss = { showRevokeConfirmation = false },
            onConfirm = {
                showRevokeConfirmation = false
                viewModel.revokeCampusCredentialConsent()
            }
        )
    }

    if (showDeleteConfirmation) {
        CampusCredentialConfirmationDialog(
            title = stringResource(R.string.profile_settings_campus_credentials_delete_title),
            message = stringResource(R.string.profile_settings_campus_credentials_delete_confirmation),
            confirmText = stringResource(R.string.profile_settings_campus_credentials_delete_action),
            enabled = !state.isCampusCredentialActionRunning && !state.isBackendTargetChanging,
            onDismiss = { showDeleteConfirmation = false },
            onConfirm = {
                showDeleteConfirmation = false
                viewModel.deleteCampusCredential()
            }
        )
    }

    LazyScreen(
        title = "",
        onBack = navController::popBackStack,
        actions = {
            IconButton(
                onClick = viewModel::refreshCampusCredentialStatus,
                enabled = !state.isCampusCredentialLoading &&
                    !state.isCampusCredentialActionRunning &&
                    !state.isBackendTargetChanging
            ) {
                Icon(
                    imageVector = Icons.Rounded.Refresh,
                    contentDescription = stringResource(R.string.schedule_refresh),
                    tint = MaterialTheme.colorScheme.primary
                )
            }
        },
        contentPadding = PaddingValues(start = 20.dp, end = 20.dp, top = 4.dp, bottom = 32.dp),
        verticalArrangement = Arrangement.spacedBy(18.dp)
    ) {
        item {
            LingnanPageHeader(
                subtitle = stringResource(R.string.profile_settings_v4_eyebrow),
                title = stringResource(R.string.profile_settings_title)
            )
        }
        item {
            Column(
                modifier = Modifier.fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                LingnanSectionTitle(title = stringResource(R.string.profile_settings_general_title))
                SurfaceCard(modifier = Modifier.fillMaxWidth()) {
                    if (state.canUseDemoMode) {
                        SettingSwitchRow(
                            title = stringResource(R.string.profile_settings_mock_title),
                            subtitle = stringResource(R.string.profile_settings_mock_subtitle),
                            checked = state.isMockModeEnabled,
                            enabled = !state.isBackendTargetChanging && !state.isCampusCredentialActionRunning,
                            onCheckedChange = viewModel::setMockModeEnabled
                        )
                        HorizontalDivider(
                            modifier = Modifier.padding(vertical = 12.dp),
                            color = MaterialTheme.colorScheme.outlineVariant
                        )
                    }
                    if (state.canChangeNetworkEnvironment) {
                        SettingEnvironmentRow(
                            selectedEnvironment = state.networkEnvironment,
                            baseUrl = state.environmentBaseUrl,
                            enabled = !state.isBackendTargetChanging &&
                                !state.isCampusCredentialActionRunning,
                            onEnvironmentSelected = viewModel::setNetworkEnvironment
                        )
                        HorizontalDivider(
                            modifier = Modifier.padding(vertical = 12.dp),
                            color = MaterialTheme.colorScheme.outlineVariant
                        )
                    }
                    SettingInfoRow(
                        title = stringResource(R.string.profile_settings_version_title),
                        value = state.appVersion
                    )
                }
            }
        }
        item {
            CampusCredentialManagementCard(
                state = state,
                onRetry = viewModel::refreshCampusCredentialStatus,
                onToggleQuickAuth = viewModel::setQuickAuthEnabled,
                onRevokeClick = { showRevokeConfirmation = true },
                onDeleteClick = { showDeleteConfirmation = true }
            )
        }
        item {
            HairlineListRow(
                title = stringResource(R.string.about_title),
                subtitle = stringResource(R.string.feature_about_subtitle),
                leading = {
                    Icon(
                        imageVector = Icons.Rounded.Info,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(22.dp)
                    )
                },
                onClick = { navController.navigate(Routes.ABOUT) }
            )
        }
    }
}
