package cn.gdeiassistant.ui.login

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Visibility
import androidx.compose.material.icons.outlined.VisibilityOff
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.ListItem
import androidx.compose.material3.ListItemDefaults
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.NavHostController
import cn.gdeiassistant.R
import cn.gdeiassistant.ui.components.hairline
import cn.gdeiassistant.ui.components.lingnanTextFieldColors
import cn.gdeiassistant.ui.components.scenery.DarkSkyStatusBar
import cn.gdeiassistant.ui.components.scenery.LingnanScene
import cn.gdeiassistant.ui.components.scenery.LingnanSceneTownHeight
import cn.gdeiassistant.ui.components.scenery.SceneTime
import cn.gdeiassistant.ui.navigation.Routes
import cn.gdeiassistant.ui.scheduleimport.LocalModeEntry
import cn.gdeiassistant.ui.theme.AppShapes
import cn.gdeiassistant.ui.theme.LingnanTypography
import cn.gdeiassistant.ui.theme.extendedColors
import cn.gdeiassistant.ui.util.asString
import kotlinx.coroutines.flow.collectLatest

private val DuskText = Color(0xFFFFF6E6)

@Composable
fun LoginScreen(navController: NavHostController) {
    val viewModel: LoginViewModel = hiltViewModel()
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()

    LaunchedEffect(viewModel, navController) {
        viewModel.events.collectLatest { event ->
            when (event) {
                LoginEvent.NavigateToHome -> {
                    navController.navigate(Routes.HOME) {
                        popUpTo(Routes.LOGIN) { inclusive = true }
                        launchSingleTop = true
                    }
                }
            }
        }
    }

    LoginContent(
        state = uiState,
        onSchoolChange = viewModel::selectSchool,
        onUsernameChange = viewModel::updateUsername,
        onPasswordChange = viewModel::updatePassword,
        onCampusCredentialConsentChange = viewModel::setCampusCredentialConsentChecked,
        onMockModeChange = viewModel::setMockModeEnabled,
        onLoginClick = viewModel::login,
        localEntry = { LocalModeEntry(navController = navController, enabled = !uiState.isLoading) }
    )
}

@Composable
private fun LoginContent(
    state: LoginUiState,
    onSchoolChange: (String) -> Unit,
    onUsernameChange: (String) -> Unit,
    onPasswordChange: (String) -> Unit,
    onCampusCredentialConsentChange: (Boolean) -> Unit,
    onMockModeChange: (Boolean) -> Unit,
    onLoginClick: () -> Unit,
    localEntry: @Composable () -> Unit = {}
) {
    val focusManager = LocalFocusManager.current

    DarkSkyStatusBar()
    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .verticalScroll(rememberScrollState())
            .imePadding()
            .navigationBarsPadding()
    ) {
        LoginHeader()
        Column(
            modifier = Modifier.padding(start = 20.dp, end = 20.dp, top = 8.dp, bottom = 32.dp),
            verticalArrangement = Arrangement.spacedBy(20.dp)
        ) {
            LoginForm(
                state = state,
                onSchoolChange = onSchoolChange,
                onUsernameChange = onUsernameChange,
                onPasswordChange = onPasswordChange,
                onCampusCredentialConsentChange = onCampusCredentialConsentChange,
                onLoginClick = {
                    focusManager.clearFocus(force = true)
                    onLoginClick()
                }
            )
            localEntry()
            if (state.canUseDemoMode) {
                LoginMockCard(
                    enabled = state.isMockModeEnabled,
                    switchEnabled = !state.isLoading && !state.isMockModeUpdating,
                    onToggle = onMockModeChange
                )
            }
        }
    }
}

/** The old town at dusk; the sky stays dark in both themes, so its text is always light. */
@Composable
private fun LoginHeader() {
    Box(modifier = Modifier.fillMaxWidth()) {
        LingnanScene(modifier = Modifier.matchParentSize(), time = SceneTime.DUSK)
        Column(
            modifier = Modifier
                .statusBarsPadding()
                .padding(start = 22.dp, end = 22.dp, top = 24.dp, bottom = LingnanSceneTownHeight + 20.dp)
        ) {
            Text(
                text = stringResource(R.string.app_name),
                modifier = Modifier.semantics { heading() },
                style = LingnanTypography.pageTitle,
                color = DuskText
            )
            Text(
                text = stringResource(R.string.login_subtitle),
                modifier = Modifier.padding(top = 2.dp),
                style = MaterialTheme.typography.bodyMedium,
                color = DuskText
            )
        }
    }
}

@Composable
private fun LoginForm(
    state: LoginUiState,
    onSchoolChange: (String) -> Unit,
    onUsernameChange: (String) -> Unit,
    onPasswordChange: (String) -> Unit,
    onCampusCredentialConsentChange: (Boolean) -> Unit,
    onLoginClick: () -> Unit
) {
    val focusManager = LocalFocusManager.current
    var passwordVisible by rememberSaveable { mutableStateOf(false) }

    val fieldColors = lingnanTextFieldColors()

    Column(
        modifier = Modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        AnimatedVisibility(
            visible = state.errorMessage != null,
            enter = fadeIn(),
            exit = fadeOut()
        ) {
            Surface(
                modifier = Modifier.fillMaxWidth(),
                shape = AppShapes.input,
                color = MaterialTheme.colorScheme.errorContainer,
                tonalElevation = 0.dp,
                shadowElevation = 0.dp
            ) {
                Text(
                    text = state.errorMessage?.asString().orEmpty(),
                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 12.dp),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onErrorContainer
                )
            }
        }

        if (state.showSchoolPicker) {
            LoginSchoolPicker(state, onSchoolChange)
        }
        if (state.schoolRejected || state.showImportHint || state.selectedSchool?.school?.hasAcademic == false) {
            Text(
                text = stringResource(
                    when {
                        state.showImportHint -> R.string.login_school_import_hint
                        state.schoolRejected && state.showSchoolPicker -> R.string.login_school_reselect
                        state.schoolRejected -> R.string.login_school_default_only
                        else -> R.string.login_school_signin_only
                    }
                ),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }

        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Text(
                text = stringResource(R.string.login_account_label),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            OutlinedTextField(
                value = state.username,
                onValueChange = onUsernameChange,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("login.username"),
                placeholder = {
                    Text(
                        text = stringResource(R.string.login_username_placeholder),
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                },
                singleLine = true,
                enabled = !state.isLoading,
                shape = AppShapes.input,
                colors = fieldColors,
                keyboardOptions = KeyboardOptions(
                    keyboardType = KeyboardType.Text,
                    imeAction = ImeAction.Next
                )
            )
        }

        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Text(
                text = stringResource(R.string.login_password_hint),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            OutlinedTextField(
                value = state.password,
                onValueChange = onPasswordChange,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("login.password"),
                placeholder = {
                    Text(
                        text = stringResource(R.string.login_password_placeholder),
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                },
                singleLine = true,
                enabled = !state.isLoading,
                shape = AppShapes.input,
                colors = fieldColors,
                visualTransformation = if (passwordVisible) {
                    VisualTransformation.None
                } else {
                    PasswordVisualTransformation()
                },
                trailingIcon = {
                    IconButton(
                        onClick = { passwordVisible = !passwordVisible },
                        enabled = !state.isLoading
                    ) {
                        Icon(
                            imageVector = if (passwordVisible) {
                                Icons.Outlined.VisibilityOff
                            } else {
                                Icons.Outlined.Visibility
                            },
                            contentDescription = stringResource(
                                if (passwordVisible) {
                                    R.string.login_hide_password
                                } else {
                                    R.string.login_show_password
                                }
                            ),
                            tint = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                },
                keyboardOptions = KeyboardOptions(
                    keyboardType = KeyboardType.Password,
                    imeAction = ImeAction.Done
                ),
                keyboardActions = KeyboardActions(
                    onDone = {
                        focusManager.clearFocus(force = true)
                        if (state.canSubmit) {
                            onLoginClick()
                        }
                    }
                )
            )
        }

        AnimatedVisibility(
            visible = state.requiresCampusCredentialConsent,
            enter = fadeIn(),
            exit = fadeOut()
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.Top
            ) {
                Checkbox(
                    checked = state.isCampusCredentialConsentChecked,
                    onCheckedChange = onCampusCredentialConsentChange,
                    enabled = !state.isLoading && !state.isMockModeUpdating,
                    modifier = Modifier.testTag("login.campusCredentialConsent")
                )
                Column(
                    modifier = Modifier
                        .weight(1f)
                        .padding(top = 12.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Text(
                        text = stringResource(R.string.login_campus_credential_consent_label),
                        style = MaterialTheme.typography.bodySmall.copy(
                            fontSize = 12.5.sp,
                            lineHeight = 18.sp
                        ),
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Text(
                        text = stringResource(R.string.login_campus_credential_consent_note),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.85f)
                    )
                }
            }
        }

        Button(
            onClick = onLoginClick,
            enabled = state.canSubmit && !state.isLoading,
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 50.dp)
                .testTag("login.submit"),
            shape = AppShapes.button,
            colors = ButtonDefaults.buttonColors(
                containerColor = MaterialTheme.colorScheme.primary,
                contentColor = MaterialTheme.colorScheme.onPrimary
            ),
            elevation = ButtonDefaults.buttonElevation(
                defaultElevation = 0.dp,
                pressedElevation = 0.dp
            ),
            contentPadding = PaddingValues(horizontal = 18.dp, vertical = 12.dp)
        ) {
            if (state.isLoading) {
                CircularProgressIndicator(
                    modifier = Modifier.size(18.dp),
                    strokeWidth = 2.dp,
                    color = LocalContentColor.current
                )
                Spacer(modifier = Modifier.width(10.dp))
            }
            Text(
                text = if (state.isLoading) {
                    stringResource(R.string.login_loading)
                } else {
                    stringResource(R.string.login_button)
                },
                style = MaterialTheme.typography.labelLarge.copy(
                    fontSize = 16.sp,
                    fontWeight = FontWeight.SemiBold
                )
            )
        }
    }
}

@Composable
private fun LoginMockCard(
    enabled: Boolean,
    switchEnabled: Boolean,
    onToggle: (Boolean) -> Unit
) {
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = AppShapes.medium,
        color = MaterialTheme.colorScheme.surface,
        border = hairline()
    ) {
        Column {
            ListItem(
                headlineContent = { Text(stringResource(R.string.login_mock_title)) },
                supportingContent = {
                    AnimatedContent(targetState = enabled, label = "loginMockMode") { isEnabled ->
                        Text(
                            text = if (isEnabled) {
                                stringResource(R.string.login_mock_enabled_subtitle)
                            } else {
                                stringResource(R.string.login_mock_disabled_subtitle)
                            }
                        )
                    }
                },
                trailingContent = {
                    Switch(
                        checked = enabled,
                        onCheckedChange = onToggle,
                        enabled = switchEnabled,
                        modifier = Modifier.testTag("login.mock.toggle")
                    )
                },
                colors = ListItemDefaults.colors(containerColor = Color.Transparent)
            )
            AnimatedVisibility(visible = enabled, enter = fadeIn(), exit = fadeOut()) {
                Text(
                    text = stringResource(R.string.login_mock_account_hint),
                    modifier = Modifier.padding(start = 16.dp, end = 16.dp, bottom = 16.dp),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.extendedColors.warning
                )
            }
        }
    }
}
