package cn.gdeiassistant.ui.profile

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.HorizontalDivider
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.role
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import cn.gdeiassistant.R
import cn.gdeiassistant.model.AppLocaleSupport
import cn.gdeiassistant.model.ProfileFormSupport
import cn.gdeiassistant.model.ProfileLocationCatalog
import cn.gdeiassistant.model.UserProfileSummary
import cn.gdeiassistant.ui.theme.AppShapes

@Composable
internal fun ProfileSummaryContent(
    profile: UserProfileSummary,
    profileOptions: cn.gdeiassistant.model.ProfileOptions,
    isSaving: Boolean,
    onEditNickname: () -> Unit,
    onEditBirthday: () -> Unit,
    onEditCollege: () -> Unit,
    onEditMajor: () -> Unit,
    onEditEnrollment: () -> Unit,
    onEditLocation: () -> Unit,
    onEditHometown: () -> Unit,
    onEditBio: () -> Unit
) {
    val locale = AppLocaleSupport.normalizeLocale(LocalConfiguration.current.locales[0].toLanguageTag())
    val faculty = profileOptions.facultyNameFor(profile.facultyCode) ?: profile.faculty
    val major = profileOptions.majorLabelFor(profile.facultyCode, profile.majorCode) ?: profile.major
    Column(modifier = Modifier.testTag("profile.details")) {
        ProfileSummaryRow(
            title = stringResource(R.string.profile_info_nickname),
            value = displayText(profile.nickname, stringResource(R.string.profile_info_not_set)),
            onClick = onEditNickname,
            enabled = !isSaving
        )
        HorizontalDivider(thickness = 1.dp, color = MaterialTheme.colorScheme.outlineVariant)
        ProfileSummaryRow(
            title = stringResource(R.string.profile_info_birthday),
            value = displayText(profile.birthday, stringResource(R.string.profile_not_selected)),
            onClick = onEditBirthday,
            enabled = !isSaving
        )
        HorizontalDivider(thickness = 1.dp, color = MaterialTheme.colorScheme.outlineVariant)
        ProfileSummaryRow(
            title = stringResource(R.string.profile_college_label),
            value = displayText(faculty, stringResource(R.string.profile_not_selected)),
            onClick = onEditCollege,
            enabled = !isSaving
        )
        HorizontalDivider(thickness = 1.dp, color = MaterialTheme.colorScheme.outlineVariant)
        ProfileSummaryRow(
            title = stringResource(R.string.profile_info_major),
            value = displayText(major, stringResource(R.string.profile_not_selected)),
            onClick = onEditMajor,
            enabled = !isSaving
        )
        HorizontalDivider(thickness = 1.dp, color = MaterialTheme.colorScheme.outlineVariant)
        ProfileSummaryRow(
            title = stringResource(R.string.profile_info_enrollment),
            value = displayText(profile.enrollment, stringResource(R.string.profile_not_selected)),
            monospace = true,
            onClick = onEditEnrollment,
            enabled = !isSaving
        )
        HorizontalDivider(thickness = 1.dp, color = MaterialTheme.colorScheme.outlineVariant)
        ProfileSummaryRow(
            title = stringResource(R.string.profile_country_region_label),
            value = displayText(ProfileLocationCatalog.selectionDisplayName(profile.locationSelection, profile.location, locale), stringResource(R.string.profile_not_selected)),
            onClick = onEditLocation,
            enabled = !isSaving
        )
        HorizontalDivider(thickness = 1.dp, color = MaterialTheme.colorScheme.outlineVariant)
        ProfileSummaryRow(
            title = stringResource(R.string.profile_info_hometown),
            value = displayText(ProfileLocationCatalog.selectionDisplayName(profile.hometownSelection, profile.hometown, locale), stringResource(R.string.profile_not_selected)),
            onClick = onEditHometown,
            enabled = !isSaving
        )
        HorizontalDivider(thickness = 1.dp, color = MaterialTheme.colorScheme.outlineVariant)
        ProfileSummaryRow(
            title = stringResource(R.string.profile_info_intro),
            value = displayText(profile.introduction, stringResource(R.string.profile_info_not_set)),
            onClick = onEditBio,
            enabled = !isSaving,
            multiline = true
        )
        HorizontalDivider(thickness = 1.dp, color = MaterialTheme.colorScheme.outlineVariant)
    }
}

@Composable
internal fun ProfileSelectionField(
    title: String,
    value: String,
    options: List<String>,
    onSelect: (String) -> Unit,
    enabled: Boolean = true,
    disabledLabel: String? = null,
    monospace: Boolean = false
) {
    var expanded by remember { mutableStateOf(false) }

    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text(
            text = title,
            style = MaterialTheme.typography.titleSmall,
            fontWeight = FontWeight.Bold
        )
        Box {
            Surface(
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable(enabled = enabled && options.isNotEmpty()) { expanded = true },
                shape = AppShapes.button,
                color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.36f),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f))
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 14.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = if (enabled) {
                            displayText(value, ProfileFormSupport.UnselectedOption)
                        } else {
                            disabledLabel ?: ProfileFormSupport.UnselectedOption
                        },
                        style = MaterialTheme.typography.bodyLarge,
                        fontFamily = if (monospace) FontFamily.Monospace else FontFamily.Default,
                        color = if (enabled) {
                            MaterialTheme.colorScheme.onSurface
                        } else {
                            MaterialTheme.colorScheme.onSurfaceVariant
                        },
                        modifier = Modifier.weight(1f)
                    )
                    Icon(
                        imageVector = Icons.Rounded.ChevronRight,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.65f)
                    )
                }
            }

            DropdownMenu(
                expanded = expanded,
                onDismissRequest = { expanded = false }
            ) {
                options.forEach { option ->
                    DropdownMenuItem(
                        text = {
                            Text(
                                text = option,
                                fontFamily = if (monospace) FontFamily.Monospace else FontFamily.Default
                            )
                        },
                        onClick = {
                            onSelect(option)
                            expanded = false
                        }
                    )
                }
            }
        }
    }
}

@Composable
internal fun ProfileSummaryRow(
    title: String,
    value: String,
    monospace: Boolean = false,
    onClick: (() -> Unit)? = null,
    enabled: Boolean = true,
    actionLabel: String? = null,
    onActionClick: (() -> Unit)? = null,
    multiline: Boolean = false
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 48.dp)
            .clickable(enabled = enabled && onClick != null, role = Role.Button) { onClick?.invoke() }
            .padding(vertical = 12.dp),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        verticalAlignment = if (multiline) Alignment.Top else Alignment.CenterVertically
    ) {
        Text(
            text = title,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.widthIn(min = 84.dp)
        )
        Text(
            text = value,
            style = MaterialTheme.typography.bodyMedium,
            fontFamily = if (monospace) FontFamily.Monospace else FontFamily.Default,
            color = MaterialTheme.colorScheme.onSurface,
            textAlign = TextAlign.End,
            modifier = Modifier.weight(1f),
            maxLines = if (multiline) Int.MAX_VALUE else 2,
            overflow = if (multiline) TextOverflow.Clip else TextOverflow.Ellipsis
        )
        actionLabel?.let { label ->
            Text(
                text = label,
                style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.primary,
                modifier = Modifier
                    .clip(AppShapes.pill)
                    .clickable(enabled = enabled && onActionClick != null) { onActionClick?.invoke() }
                    .padding(horizontal = 12.dp, vertical = 12.dp)
            )
        }
        if (onClick != null) {
            Icon(
                imageVector = Icons.Rounded.ChevronRight,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.7f),
                modifier = Modifier.size(20.dp)
            )
        }
    }
}

@Composable
internal fun ProfileGhostButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        modifier = modifier.clickable(onClick = onClick),
        shape = AppShapes.button,
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.75f))
    ) {
        Box(
            modifier = Modifier
                .padding(horizontal = 18.dp, vertical = 12.dp),
            contentAlignment = Alignment.Center
        ) {
            Text(
                text = text,
                style = MaterialTheme.typography.labelLarge,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onSurface
            )
        }
    }
}

@Composable
internal fun ProfileTintButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    loading: Boolean = false,
    destructive: Boolean = false
) {
    val containerColor = if (destructive) {
        MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.72f)
    } else {
        MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.72f)
    }
    val contentColor = if (destructive) {
        MaterialTheme.colorScheme.error
    } else {
        MaterialTheme.colorScheme.primary
    }

    Surface(
        modifier = modifier.clickable(enabled = enabled && !loading, onClick = onClick),
        shape = AppShapes.button,
        color = containerColor,
        border = BorderStroke(1.dp, contentColor.copy(alpha = 0.16f))
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 18.dp, vertical = 12.dp),
            contentAlignment = Alignment.Center
        ) {
            if (loading) {
                CircularProgressIndicator(
                    modifier = Modifier.size(18.dp),
                    strokeWidth = 2.dp,
                    color = contentColor
                )
            } else {
                Text(
                    text = text,
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.Bold,
                    color = if (enabled) contentColor else contentColor.copy(alpha = 0.45f)
                )
            }
        }
    }
}

internal fun displayText(value: String?, fallback: String): String {
    val trimmed = value?.trim().orEmpty()
    return if (trimmed.isEmpty()) fallback else trimmed
}
