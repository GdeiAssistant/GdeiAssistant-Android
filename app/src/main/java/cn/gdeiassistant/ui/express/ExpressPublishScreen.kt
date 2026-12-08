package cn.gdeiassistant.ui.express

import android.widget.Toast
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.NavHostController
import cn.gdeiassistant.R
import cn.gdeiassistant.model.ExpressGender
import cn.gdeiassistant.ui.components.LazyScreen
import cn.gdeiassistant.ui.components.LingnanFieldShape
import cn.gdeiassistant.ui.components.LingnanPageHeader
import cn.gdeiassistant.ui.components.LingnanPillChip
import cn.gdeiassistant.ui.components.SocialFormFieldLabel
import cn.gdeiassistant.ui.components.TintButton
import cn.gdeiassistant.ui.components.lingnanTextFieldColors
import cn.gdeiassistant.ui.navigation.Routes
import kotlinx.coroutines.flow.collectLatest

@Composable
fun ExpressPublishScreen(navController: NavHostController) {
    val context = LocalContext.current
    val viewModel: ExpressPublishViewModel = hiltViewModel()
    val state by viewModel.state.collectAsStateWithLifecycle()
    val fieldColors = lingnanTextFieldColors()
    var nickname by rememberSaveable { mutableStateOf("") }
    var realName by rememberSaveable { mutableStateOf("") }
    var targetName by rememberSaveable { mutableStateOf("") }
    var content by rememberSaveable { mutableStateOf("") }
    var selfGender by rememberSaveable { mutableStateOf(ExpressGender.SECRET.name) }
    var targetGender by rememberSaveable { mutableStateOf(ExpressGender.SECRET.name) }

    LaunchedEffect(viewModel) {
        viewModel.events.collectLatest { event ->
            when (event) {
                is ExpressPublishEvent.ShowMessage -> Toast.makeText(context, event.message, Toast.LENGTH_LONG).show()
                ExpressPublishEvent.Submitted -> {
                    navController.previousBackStackEntry?.savedStateHandle?.set(Routes.EXPRESS_REFRESH_FLAG, true)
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
                subtitle = stringResource(R.string.express_title),
                title = stringResource(R.string.express_publish_title)
            )
        }
        item {
            Text(
                text = stringResource(R.string.express_publish_subtitle),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
        item {
            Column(
                modifier = Modifier.fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                OutlinedTextField(
                    value = nickname,
                    onValueChange = { nickname = it },
                    modifier = Modifier.fillMaxWidth(),
                    label = { Text(text = stringResource(R.string.express_publish_nickname_label)) },
                    singleLine = true,
                    shape = LingnanFieldShape,
                    colors = fieldColors,
                    keyboardOptions = KeyboardOptions(imeAction = ImeAction.Next)
                )
                OutlinedTextField(
                    value = realName,
                    onValueChange = { realName = it },
                    modifier = Modifier.fillMaxWidth(),
                    label = { Text(text = stringResource(R.string.express_publish_real_name_label)) },
                    singleLine = true,
                    shape = LingnanFieldShape,
                    colors = fieldColors,
                    keyboardOptions = KeyboardOptions(imeAction = ImeAction.Next)
                )
                OutlinedTextField(
                    value = targetName,
                    onValueChange = { targetName = it },
                    modifier = Modifier.fillMaxWidth(),
                    label = { Text(text = stringResource(R.string.express_publish_target_label)) },
                    singleLine = true,
                    shape = LingnanFieldShape,
                    colors = fieldColors,
                    keyboardOptions = KeyboardOptions(imeAction = ImeAction.Next)
                )
                OutlinedTextField(
                    value = content,
                    onValueChange = { content = it },
                    modifier = Modifier.fillMaxWidth(),
                    label = { Text(text = stringResource(R.string.express_publish_content_label)) },
                    minLines = 4,
                    shape = LingnanFieldShape,
                    colors = fieldColors
                )
            }
        }
        item {
            Column(
                modifier = Modifier.fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                SocialFormFieldLabel(text = stringResource(R.string.express_publish_self_gender_label))
                GenderChips(
                    selected = selfGender,
                    onSelected = { selfGender = it.name }
                )
            }
        }
        item {
            Column(
                modifier = Modifier.fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                SocialFormFieldLabel(text = stringResource(R.string.express_publish_target_gender_label))
                GenderChips(
                    selected = targetGender,
                    onSelected = { targetGender = it.name }
                )
            }
        }
        item {
            TintButton(
                text = stringResource(R.string.express_publish_submit_action),
                onClick = {
                    viewModel.submit(
                        nickname = nickname,
                        realName = realName,
                        selfGender = ExpressGender.valueOf(selfGender),
                        targetName = targetName,
                        content = content,
                        targetGender = ExpressGender.valueOf(targetGender)
                    )
                },
                enabled = !state.isSubmitting,
                modifier = Modifier.fillMaxWidth()
            )
        }
    }
}

@Composable
private fun GenderChips(
    selected: String,
    onSelected: (ExpressGender) -> Unit
) {
    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        ExpressGender.entries.forEach { gender ->
            LingnanPillChip(
                text = expressPublishGenderLabel(gender),
                selected = selected == gender.name,
                onClick = { onSelected(gender) },
                surfaceUnselected = true
            )
        }
    }
}

@Composable
private fun expressPublishGenderLabel(gender: ExpressGender): String {
    return when (gender) {
        ExpressGender.MALE -> stringResource(R.string.express_gender_male)
        ExpressGender.FEMALE -> stringResource(R.string.express_gender_female)
        ExpressGender.SECRET -> stringResource(R.string.express_gender_secret)
    }
}
