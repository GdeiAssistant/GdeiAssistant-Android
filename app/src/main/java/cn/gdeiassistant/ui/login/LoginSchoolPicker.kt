package cn.gdeiassistant.ui.login

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.KeyboardArrowDown
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import cn.gdeiassistant.R
import cn.gdeiassistant.ui.components.LingnanStatusTag
import cn.gdeiassistant.ui.components.hairline
import cn.gdeiassistant.ui.theme.AppShapes

@Composable
internal fun LoginSchoolPicker(state: LoginUiState, onSelect: (String) -> Unit) {
    var expanded by remember(state.schools) { mutableStateOf(false) }
    val current = state.selectedSchool
    Box {
        Surface(
            onClick = { expanded = true },
            enabled = !state.isLoading && !state.isMockModeUpdating,
            modifier = Modifier.fillMaxWidth().testTag("login.school")
                .semantics(mergeDescendants = true) { role = Role.Button },
            shape = AppShapes.input,
            color = MaterialTheme.colorScheme.surface,
            border = hairline()
        ) {
            Row(
                modifier = Modifier.heightIn(min = 52.dp).padding(horizontal = 16.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(Modifier.weight(1f)) {
                    Text(
                        stringResource(R.string.login_school_label),
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Text(current?.name ?: stringResource(R.string.login_school_choose))
                }
                if (current?.experimental == true) ExperimentalLabel()
                Icon(Icons.Rounded.KeyboardArrowDown, contentDescription = null)
            }
        }
        DropdownMenu(expanded = expanded, onDismissRequest = { expanded = false }) {
            state.schools.forEach { option ->
                DropdownMenuItem(
                    text = { Text(option.name) },
                    modifier = Modifier.testTag("login.school.${option.school.id}")
                        .semantics { selected = option.school.id == state.selectedId },
                    trailingIcon = { if (option.experimental) ExperimentalLabel() },
                    onClick = {
                        expanded = false
                        onSelect(option.school.id)
                    }
                )
            }
        }
    }
}

@Composable
private fun ExperimentalLabel() {
    LingnanStatusTag(text = stringResource(R.string.login_school_experimental))
}
