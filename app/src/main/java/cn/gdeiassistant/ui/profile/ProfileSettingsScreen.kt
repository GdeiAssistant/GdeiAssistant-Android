package cn.gdeiassistant.ui.profile

import android.widget.Toast
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Refresh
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
import cn.gdeiassistant.ui.components.GhostButton
import cn.gdeiassistant.ui.components.HairlineListRow
import cn.gdeiassistant.ui.components.LazyScreen
import cn.gdeiassistant.ui.components.LingnanSectionTitle
import cn.gdeiassistant.ui.components.scenery.LingnanPageHeader
import cn.gdeiassistant.ui.navigation.LocalSchool
import cn.gdeiassistant.ui.navigation.Routes
import cn.gdeiassistant.ui.navigation.returnToLogin
import cn.gdeiassistant.ui.theme.extendedColors
import kotlinx.coroutines.flow.collectLatest

@Composable
fun ProfileSettingsScreen(navController: NavHostController) {
    val context = LocalContext.current
    val viewModel: ProfileSettingsViewModel = hiltViewModel()
    val state by viewModel.state.collectAsStateWithLifecycle()
    val canDeleteAccount = LocalSchool.current.isDefault
    var showRevokeConfirmation by rememberSaveable { mutableStateOf(false) }
    var showDeleteConfirmation by rememberSaveable { mutableStateOf(false) }

    LaunchedEffect(viewModel) {
        viewModel.events.collectLatest { event ->
            when (event) {
                ProfileSettingsEvent.NavigateToLogin -> navController.returnToLogin()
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
        contentPadding = PaddingValues(start = 20.dp, end = 20.dp, bottom = 32.dp),
        verticalArrangement = Arrangement.spacedBy(26.dp)
    ) {
        item {
            LingnanPageHeader(
                title = stringResource(R.string.profile_settings_title)
            )
        }
        item {
            SettingsSection(stringResource(R.string.profile_settings_general_title)) {
                HairlineListRow(
                    title = stringResource(R.string.appearance_title),
                    onClick = { navController.navigate(Routes.APPEARANCE) }
                )
                if (state.canUseDemoMode) {
                    SettingSwitchRow(
                        title = stringResource(R.string.profile_settings_mock_title),
                        subtitle = stringResource(R.string.profile_settings_mock_subtitle),
                        checked = state.isMockModeEnabled,
                        enabled = !state.isBackendTargetChanging && !state.isCampusCredentialActionRunning,
                        onCheckedChange = viewModel::setMockModeEnabled
                    )
                }
                if (state.canChangeNetworkEnvironment) {
                    SettingEnvironmentRow(
                        selectedEnvironment = state.networkEnvironment,
                        baseUrl = state.environmentBaseUrl,
                        enabled = !state.isBackendTargetChanging && !state.isCampusCredentialActionRunning,
                        onEnvironmentSelected = viewModel::setNetworkEnvironment
                    )
                }
            }
        }
        item {
            SettingsSection(stringResource(R.string.profile_settings_account_title)) {
                SettingsLinks(navController, buildList {
                    add(R.string.profile_privacy_title to Routes.PROFILE_PRIVACY)
                    add(R.string.profile_login_records_title to Routes.PROFILE_LOGIN_RECORDS)
                    add(R.string.profile_bind_phone_title to Routes.PROFILE_BIND_PHONE)
                    add(R.string.profile_bind_email_title to Routes.PROFILE_BIND_EMAIL)
                    if (canDeleteAccount) add(R.string.profile_delete_title to Routes.PROFILE_DELETE_ACCOUNT)
                })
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
            SettingsSection(stringResource(R.string.profile_settings_more_title)) {
                SettingsLinks(
                    navController,
                    listOf(
                        R.string.profile_download_data_title to Routes.PROFILE_DOWNLOAD_DATA,
                        R.string.profile_feedback_title to Routes.PROFILE_FEEDBACK,
                        R.string.about_title to Routes.ABOUT
                    )
                )
            }
        }
        item {
            GhostButton(
                text = stringResource(R.string.profile_logout),
                onClick = viewModel::logout,
                contentColor = MaterialTheme.extendedColors.warmAccent,
                modifier = Modifier.fillMaxWidth()
            )
        }
    }
}

@Composable
private fun SettingsSection(title: String, content: @Composable () -> Unit) {
    Column(modifier = Modifier.fillMaxWidth()) {
        LingnanSectionTitle(title = title)
        content()
    }
}

@Composable
private fun SettingsLinks(navController: NavHostController, links: List<Pair<Int, String>>) {
    links.forEach { (title, route) ->
        HairlineListRow(title = stringResource(title), onClick = { navController.navigate(route) })
    }
}
