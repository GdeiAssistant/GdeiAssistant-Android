package cn.gdeiassistant.ui.secret

import android.content.Context
import android.net.Uri
import android.provider.OpenableColumns
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.GraphicEq
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.NavHostController
import cn.gdeiassistant.R
import cn.gdeiassistant.model.SecretDraftMode
import cn.gdeiassistant.ui.components.GhostButton
import cn.gdeiassistant.ui.components.LazyScreen
import cn.gdeiassistant.ui.components.LingnanFieldShape
import cn.gdeiassistant.ui.components.LingnanPageHeader
import cn.gdeiassistant.ui.components.LingnanPillChip
import cn.gdeiassistant.ui.components.SocialFormFieldLabel
import cn.gdeiassistant.ui.components.SurfaceCard
import cn.gdeiassistant.ui.components.TintButton
import cn.gdeiassistant.ui.components.lingnanTextFieldColors
import cn.gdeiassistant.ui.navigation.Routes
import kotlinx.coroutines.flow.collectLatest

@Composable
fun SecretPublishScreen(navController: NavHostController) {
    val context = LocalContext.current
    val viewModel: SecretPublishViewModel = hiltViewModel()
    val state by viewModel.state.collectAsStateWithLifecycle()
    val fieldColors = lingnanTextFieldColors()
    var content by rememberSaveable { mutableStateOf("") }
    var themeId by rememberSaveable { mutableIntStateOf(1) }
    var timerEnabled by rememberSaveable { mutableStateOf(false) }
    var modeRaw by rememberSaveable { mutableStateOf(SecretDraftMode.TEXT.name) }
    var voiceUri by rememberSaveable { mutableStateOf<Uri?>(null) }
    var voiceName by rememberSaveable { mutableStateOf("") }
    val mode = SecretDraftMode.valueOf(modeRaw)

    val voicePicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
        voiceUri = uri
        voiceName = uri?.let { queryDisplayName(context, it) }.orEmpty()
    }

    LaunchedEffect(viewModel) {
        viewModel.events.collectLatest { event ->
            when (event) {
                is SecretPublishEvent.ShowMessage -> Toast.makeText(context, event.message, Toast.LENGTH_LONG).show()
                SecretPublishEvent.Submitted -> {
                    navController.previousBackStackEntry?.savedStateHandle?.set(Routes.SECRET_REFRESH_FLAG, true)
                    navController.popBackStack()
                }
            }
        }
    }

    LazyScreen(
        title = "",
        onBack = navController::popBackStack,
        contentPadding = PaddingValues(start = 20.dp, end = 20.dp, top = 4.dp, bottom = 32.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        item {
            LingnanPageHeader(
                subtitle = stringResource(R.string.secret_title),
                title = stringResource(R.string.secret_publish_title)
            )
        }
        item {
            Text(
                text = stringResource(R.string.secret_publish_subtitle),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
        item {
            Column(
                modifier = Modifier.fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                SocialFormFieldLabel(text = stringResource(R.string.secret_publish_mode_label))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    LingnanPillChip(
                        text = stringResource(R.string.secret_publish_mode_text),
                        selected = mode == SecretDraftMode.TEXT,
                        onClick = { modeRaw = SecretDraftMode.TEXT.name },
                        surfaceUnselected = true
                    )
                    LingnanPillChip(
                        text = stringResource(R.string.secret_publish_mode_voice),
                        selected = mode == SecretDraftMode.VOICE,
                        onClick = { modeRaw = SecretDraftMode.VOICE.name },
                        surfaceUnselected = true
                    )
                }
            }
        }
        item {
            Column(
                modifier = Modifier.fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                SocialFormFieldLabel(text = stringResource(R.string.secret_publish_theme_label))
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    (1..4).forEach { id ->
                        LingnanPillChip(
                            text = secretThemeLabel(id),
                            selected = themeId == id,
                            onClick = { themeId = id },
                            surfaceUnselected = true
                        )
                    }
                }
            }
        }
        item {
            if (mode == SecretDraftMode.TEXT) {
                OutlinedTextField(
                    value = content,
                    onValueChange = { content = it },
                    modifier = Modifier.fillMaxWidth(),
                    label = { Text(text = stringResource(R.string.secret_publish_content_label)) },
                    minLines = 5,
                    shape = LingnanFieldShape,
                    colors = fieldColors
                )
            } else {
                SurfaceCard(modifier = Modifier.fillMaxWidth()) {
                    GhostButton(
                        text = stringResource(R.string.secret_publish_pick_voice),
                        icon = Icons.Rounded.GraphicEq,
                        onClick = { voicePicker.launch(arrayOf("audio/*")) },
                        enabled = !state.isSubmitting,
                        borderColor = MaterialTheme.colorScheme.primary,
                        contentColor = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.fillMaxWidth()
                    )
                    if (voiceName.isNotBlank()) {
                        Spacer(modifier = Modifier.height(10.dp))
                        Text(
                            text = stringResource(R.string.secret_publish_voice_selected, voiceName),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }
        }
        item {
            SurfaceCard(
                modifier = Modifier.fillMaxWidth(),
                contentPadding = PaddingValues(horizontal = 16.dp, vertical = 10.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = stringResource(R.string.secret_publish_timer_label),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Switch(
                        checked = timerEnabled,
                        onCheckedChange = { timerEnabled = it }
                    )
                }
            }
        }
        item {
            TintButton(
                text = stringResource(R.string.secret_publish_submit_action),
                onClick = {
                    viewModel.submit(
                        content = content,
                        themeId = themeId,
                        timerEnabled = timerEnabled,
                        mode = mode,
                        voiceUri = voiceUri
                    )
                },
                enabled = !state.isSubmitting,
                modifier = Modifier.fillMaxWidth()
            )
        }
    }
}

@Composable
private fun secretThemeLabel(themeId: Int): String {
    return when (themeId) {
        1 -> stringResource(R.string.secret_publish_theme_1)
        2 -> stringResource(R.string.secret_publish_theme_2)
        3 -> stringResource(R.string.secret_publish_theme_3)
        else -> stringResource(R.string.secret_publish_theme_4)
    }
}

private fun queryDisplayName(context: Context, uri: Uri): String {
    val cursor = context.contentResolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)
    cursor?.use {
        val index = it.getColumnIndex(OpenableColumns.DISPLAY_NAME)
        if (index >= 0 && it.moveToFirst()) {
            return it.getString(index).orEmpty()
        }
    }
    return uri.lastPathSegment.orEmpty()
}
