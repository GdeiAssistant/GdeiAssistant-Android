package cn.gdeiassistant.ui.profile

import android.widget.Toast
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Block
import androidx.compose.material.icons.rounded.ChatBubbleOutline
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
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
import cn.gdeiassistant.ui.components.TintButton
import cn.gdeiassistant.ui.components.TradeErrorState
import cn.gdeiassistant.ui.components.TradeRetryBanner
import cn.gdeiassistant.ui.navigation.Routes
import kotlinx.coroutines.flow.collectLatest

@Composable
fun PrivacySettingsScreen(navController: NavHostController) {
    val context = LocalContext.current
    val viewModel: PrivacySettingsViewModel = hiltViewModel()
    val state by viewModel.state.collectAsStateWithLifecycle()

    LaunchedEffect(viewModel) {
        viewModel.events.collectLatest { event ->
            when (event) {
                is PrivacySettingsEvent.ShowMessage -> Toast.makeText(context, event.message, Toast.LENGTH_LONG).show()
            }
        }
    }

    LazyScreen(
        title = "",
        onBack = navController::popBackStack,
        actions = {
            IconButton(onClick = viewModel::refresh, enabled = !state.isLoading && !state.isSaving) {
                Icon(
                    imageVector = Icons.Rounded.Refresh,
                    contentDescription = stringResource(R.string.schedule_refresh),
                    tint = MaterialTheme.colorScheme.primary
                )
            }
        },
        // Present only once the settings have loaded, so tests can wait on it before scrolling.
        listModifier = if (state.isLoaded) Modifier.testTag("profile.privacy.list") else Modifier,
        showLoadingPlaceholder = state.isLoading && !state.isLoaded,
        contentPadding = PaddingValues(start = 20.dp, end = 20.dp, top = 4.dp, bottom = 32.dp),
        verticalArrangement = Arrangement.spacedBy(18.dp)
    ) {
        item {
            LingnanPageHeader(
                subtitle = stringResource(R.string.profile_privacy_subtitle),
                title = stringResource(R.string.profile_privacy_title)
            )
        }
        val errorMessage = state.error
        if (!state.isLoaded && !state.isLoading && !errorMessage.isNullOrBlank()) {
            item {
                TradeErrorState(
                    message = errorMessage,
                    retryLabel = stringResource(R.string.grade_retry),
                    onRetry = viewModel::refresh,
                    icon = Icons.Rounded.Lock
                )
            }
        } else if (!errorMessage.isNullOrBlank()) {
            item {
                TradeRetryBanner(
                    message = errorMessage,
                    retryLabel = stringResource(R.string.grade_retry),
                    onRetry = viewModel::refresh
                )
            }
        }
        if (state.isLoaded) item {
            Column(
                modifier = Modifier.fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                LingnanSectionTitle(title = stringResource(R.string.profile_privacy_profile_title))
                PrivacyToggleRow(
                    label = stringResource(R.string.profile_privacy_faculty),
                    checked = state.settings.facultyOpen,
                    onCheckedChange = { checked -> viewModel.updateSettings { it.copy(facultyOpen = checked) } }
                )
                HorizontalDivider(thickness = 1.dp, color = MaterialTheme.colorScheme.outlineVariant)
                PrivacyToggleRow(
                    label = stringResource(R.string.profile_privacy_major),
                    checked = state.settings.majorOpen,
                    onCheckedChange = { checked -> viewModel.updateSettings { it.copy(majorOpen = checked) } }
                )
                HorizontalDivider(thickness = 1.dp, color = MaterialTheme.colorScheme.outlineVariant)
                PrivacyToggleRow(
                    label = stringResource(R.string.profile_privacy_location),
                    checked = state.settings.locationOpen,
                    onCheckedChange = { checked -> viewModel.updateSettings { it.copy(locationOpen = checked) } }
                )
                HorizontalDivider(thickness = 1.dp, color = MaterialTheme.colorScheme.outlineVariant)
                PrivacyToggleRow(
                    label = stringResource(R.string.profile_privacy_hometown),
                    checked = state.settings.hometownOpen,
                    onCheckedChange = { checked -> viewModel.updateSettings { it.copy(hometownOpen = checked) } }
                )
                HorizontalDivider(thickness = 1.dp, color = MaterialTheme.colorScheme.outlineVariant)
                PrivacyToggleRow(
                    label = stringResource(R.string.profile_privacy_intro),
                    checked = state.settings.introductionOpen,
                    onCheckedChange = { checked -> viewModel.updateSettings { it.copy(introductionOpen = checked) } }
                )
                HorizontalDivider(thickness = 1.dp, color = MaterialTheme.colorScheme.outlineVariant)
                PrivacyToggleRow(
                    label = stringResource(R.string.profile_privacy_enrollment),
                    checked = state.settings.enrollmentOpen,
                    onCheckedChange = { checked -> viewModel.updateSettings { it.copy(enrollmentOpen = checked) } }
                )
                HorizontalDivider(thickness = 1.dp, color = MaterialTheme.colorScheme.outlineVariant)
                PrivacyToggleRow(
                    label = stringResource(R.string.profile_privacy_age),
                    checked = state.settings.ageOpen,
                    onCheckedChange = { checked -> viewModel.updateSettings { it.copy(ageOpen = checked) } }
                )
                HorizontalDivider(thickness = 1.dp, color = MaterialTheme.colorScheme.outlineVariant)
            }
        }
        if (state.isLoaded) item {
            Column(
                modifier = Modifier.fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                LingnanSectionTitle(title = stringResource(R.string.profile_privacy_platform_title))
                PrivacyToggleRow(
                    label = stringResource(R.string.profile_privacy_cache),
                    checked = state.settings.cacheAllow,
                    onCheckedChange = { checked -> viewModel.updateSettings { it.copy(cacheAllow = checked) } }
                )
                HorizontalDivider(thickness = 1.dp, color = MaterialTheme.colorScheme.outlineVariant)
                PrivacyToggleRow(
                    label = stringResource(R.string.profile_privacy_robots),
                    checked = state.settings.robotsIndexAllow,
                    onCheckedChange = { checked -> viewModel.updateSettings { it.copy(robotsIndexAllow = checked) } }
                )
                HorizontalDivider(thickness = 1.dp, color = MaterialTheme.colorScheme.outlineVariant)
            }
        }
        item {
            Column(modifier = Modifier.fillMaxWidth()) {
                HairlineListRow(
                    title = stringResource(R.string.social_dm_privacy_title),
                    subtitle = stringResource(R.string.social_dm_privacy_entry_subtitle),
                    leading = {
                        Icon(
                            imageVector = Icons.Rounded.ChatBubbleOutline,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(22.dp)
                        )
                    },
                    modifier = Modifier.testTag("profile.privacy.dm"),
                    onClick = { navController.navigate(Routes.SOCIAL_DM_PRIVACY) }
                )
                HairlineListRow(
                    title = stringResource(R.string.social_blocks_title),
                    subtitle = stringResource(R.string.social_blocks_entry_subtitle),
                    leading = {
                        Icon(
                            imageVector = Icons.Rounded.Block,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(22.dp)
                        )
                    },
                    modifier = Modifier.testTag("profile.privacy.blocks"),
                    onClick = { navController.navigate(Routes.SOCIAL_BLOCKS) }
                )
            }
        }
        if (state.isLoaded) item {
            TintButton(
                text = stringResource(R.string.profile_privacy_save_action),
                onClick = viewModel::save,
                enabled = !state.isSaving,
                modifier = Modifier.fillMaxWidth()
            )
        }
    }
}
