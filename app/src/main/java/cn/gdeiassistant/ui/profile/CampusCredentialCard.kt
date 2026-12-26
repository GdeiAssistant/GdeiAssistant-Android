package cn.gdeiassistant.ui.profile

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import cn.gdeiassistant.R
import cn.gdeiassistant.ui.components.GhostButton
import cn.gdeiassistant.ui.components.LingnanSectionTitle
import cn.gdeiassistant.ui.components.TradeRetryBanner
import cn.gdeiassistant.ui.theme.extendedColors

@Composable
internal fun CampusCredentialManagementCard(
    state: ProfileSettingsUiState,
    onRetry: () -> Unit,
    onToggleQuickAuth: (Boolean) -> Unit,
    onRevokeClick: () -> Unit,
    onDeleteClick: () -> Unit
) {
    val status = state.campusCredentialStatus
    val quickAuthSubtitle = if (status.quickAuthEnabled) {
        stringResource(R.string.profile_settings_campus_credentials_quick_auth_enabled_subtitle)
    } else {
        stringResource(R.string.profile_settings_campus_credentials_quick_auth_disabled_subtitle)
    }
    val canRunCredentialAction = !state.isCampusCredentialLoading &&
        !state.isCampusCredentialActionRunning &&
        !state.isBackendTargetChanging
    val canToggleQuickAuth = canRunCredentialAction &&
        (status.quickAuthEnabled || (status.hasActiveConsent && status.hasSavedCredential))

    Column(
        modifier = Modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        LingnanSectionTitle(title = stringResource(R.string.profile_settings_campus_credentials_title))
        Text(
            text = stringResource(R.string.profile_settings_campus_credentials_subtitle),
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        if (!state.campusCredentialError.isNullOrBlank()) {
            TradeRetryBanner(
                message = state.campusCredentialError,
                retryLabel = stringResource(R.string.grade_retry),
                onRetry = onRetry
            )
        }
        Column {
            SettingSwitchRow(
                title = stringResource(R.string.profile_settings_campus_credentials_quick_auth_label),
                subtitle = quickAuthSubtitle,
                checked = status.quickAuthEnabled,
                enabled = canToggleQuickAuth,
                onCheckedChange = onToggleQuickAuth
            )
            if (state.isCampusCredentialLoading) {
                SettingInfoRow(stringResource(R.string.profile_settings_campus_credentials_loading), "")
            } else {
                SettingInfoRow(
                    title = stringResource(R.string.profile_settings_campus_credentials_consent_status_label),
                    value = stringResource(
                        if (status.hasActiveConsent) R.string.profile_settings_campus_credentials_status_authorized
                        else R.string.profile_settings_campus_credentials_status_unauthorized
                    )
                )
                SettingInfoRow(
                    title = stringResource(R.string.profile_settings_campus_credentials_saved_label),
                    value = stringResource(
                        if (status.hasSavedCredential) R.string.profile_settings_campus_credentials_boolean_yes
                        else R.string.profile_settings_campus_credentials_boolean_no
                    )
                )
            }
            status.maskedCampusAccount?.takeIf(String::isNotBlank)?.let {
                SettingInfoRow(stringResource(R.string.profile_settings_campus_credentials_account_label), it)
            }
            status.consentedAt?.takeIf(String::isNotBlank)?.let {
                SettingInfoRow(stringResource(R.string.profile_settings_campus_credentials_consented_at_label), it)
            }
            status.revokedAt?.takeIf(String::isNotBlank)?.let {
                SettingInfoRow(stringResource(R.string.profile_settings_campus_credentials_revoked_at_label), it)
            }
        }
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            GhostButton(
                text = stringResource(R.string.profile_settings_campus_credentials_revoke_action),
                onClick = onRevokeClick,
                enabled = canRunCredentialAction,
                modifier = Modifier.weight(1f),
                contentColor = MaterialTheme.colorScheme.onSurface
            )
            GhostButton(
                text = stringResource(R.string.profile_settings_campus_credentials_delete_action),
                onClick = onDeleteClick,
                enabled = canRunCredentialAction,
                modifier = Modifier.weight(1f),
                contentColor = MaterialTheme.extendedColors.warmAccent
            )
        }
    }
}

@Composable
internal fun CampusCredentialConfirmationDialog(
    title: String,
    message: String,
    confirmText: String,
    enabled: Boolean,
    onDismiss: () -> Unit,
    onConfirm: () -> Unit
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(text = title) },
        text = { Text(text = message) },
        confirmButton = {
            TextButton(onClick = onConfirm, enabled = enabled) {
                Text(text = confirmText)
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss, enabled = enabled) {
                Text(text = stringResource(R.string.profile_info_cancel))
            }
        }
    )
}
