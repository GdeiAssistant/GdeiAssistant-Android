package cn.gdeiassistant.ui.profile

import android.widget.Toast
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import cn.gdeiassistant.R
import cn.gdeiassistant.model.AppLocaleSupport
import cn.gdeiassistant.model.ProfileFormSupport
import cn.gdeiassistant.model.ProfileLocationCatalog
import cn.gdeiassistant.model.ProfileLocationSelection
import cn.gdeiassistant.model.SocialRelationshipKind
import cn.gdeiassistant.model.UserProfileSummary
import cn.gdeiassistant.ui.components.HairlineListRow
import cn.gdeiassistant.ui.components.LingnanSectionTitle
import cn.gdeiassistant.ui.components.RemoteAvatar
import cn.gdeiassistant.ui.components.SurfaceCard
import cn.gdeiassistant.ui.theme.LingnanTypography
import cn.gdeiassistant.ui.theme.withTabularNumbers

@Composable
internal fun ProfileAccountCard(
    profile: UserProfileSummary,
    state: ProfileUiState,
    onOpenSettings: () -> Unit,
    onOpenAvatarManager: () -> Unit,
    onOpenRelations: (String, SocialRelationshipKind) -> Unit,
    onSaveNickname: (String) -> Unit,
    onSaveBirthday: (String) -> Unit,
    onSaveCollege: (Int) -> Unit,
    onSaveMajor: (String?) -> Unit,
    onSaveEnrollment: (Int?) -> Unit,
    onSaveBio: (String) -> Unit,
    onSaveLocation: (ProfileLocationField, ProfileLocationSelection?) -> Unit
) {
    val context = LocalContext.current
    val locale = AppLocaleSupport.normalizeLocale(LocalConfiguration.current.locales[0].toLanguageTag())
    var showBirthdayPicker by rememberSaveable { mutableStateOf(false) }
    var activeLocationField by remember { mutableStateOf<ProfileLocationField?>(null) }
    var activeTextEditor by remember { mutableStateOf<ProfileTextEditorField?>(null) }
    var textEditorValue by rememberSaveable { mutableStateOf("") }
    var activeSelectionEditor by remember { mutableStateOf<ProfileSelectionEditorField?>(null) }
    val displayName = profile.nickname?.takeIf(String::isNotBlank)
        ?: stringResource(R.string.profile_info_not_set)
    val profileOptions = state.profileOptions.localizedForLocale(locale)
    val currentFacultyCode = profile.facultyCode ?: 0
    val currentMajorCode = profile.majorCode?.trim()
        ?.takeIf { it.isNotEmpty() && it != ProfileFormSupport.UnselectedCode }
    val currentEnrollment = profile.enrollment?.trim()?.toIntOrNull()
    val canSelectMajor = profileOptions.canSelectMajor(currentFacultyCode)
    val selectCollegeFirstText = stringResource(R.string.profile_select_college_first)

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .testTag("profile.account"),
        verticalArrangement = Arrangement.spacedBy(18.dp)
    ) {
        SurfaceCard(
            modifier = Modifier.fillMaxWidth(),
            contentPadding = PaddingValues(16.dp)
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("profile.identity"),
                horizontalArrangement = Arrangement.spacedBy(14.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                RemoteAvatar(
                    imageModel = profile.avatar?.trim()?.takeIf(String::isNotBlank),
                    size = 64.dp,
                    modifier = Modifier.clickable(role = Role.Button, onClick = onOpenAvatarManager)
                )

                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(3.dp)
                ) {
                    Text(
                        text = displayName,
                        style = LingnanTypography.cardTitle.copy(fontSize = 22.sp, lineHeight = 28.sp),
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = stringResource(R.string.profile_username_label, profile.username),
                        style = MaterialTheme.typography.bodySmall.copy(fontSize = 13.sp).withTabularNumbers(),
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    if (!profile.ipArea.isNullOrBlank()) {
                        Text(
                            text = stringResource(
                                R.string.profile_ip_area_label,
                                ProfileLocationCatalog.localizeIpArea(profile.ipArea, locale)
                            ),
                            style = MaterialTheme.typography.bodySmall.copy(fontSize = 12.5.sp),
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }

            state.socialMe?.let { socialMe ->
                HorizontalDivider(
                    modifier = Modifier.padding(top = 14.dp, bottom = 12.dp),
                    thickness = 1.dp,
                    color = MaterialTheme.colorScheme.outlineVariant
                )
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("profile.social.stats"),
                    horizontalArrangement = Arrangement.SpaceAround
                ) {
                    ProfileRelationStatColumn(
                        value = socialMe.followingCount.toString(),
                        label = stringResource(R.string.social_stat_following),
                        modifier = Modifier
                            .weight(1f)
                            .testTag("profile.social.following"),
                        onClick = { onOpenRelations(socialMe.id, SocialRelationshipKind.FOLLOWING) }
                    )
                    ProfileRelationStatColumn(
                        value = socialMe.followerCount.toString(),
                        label = stringResource(R.string.social_stat_followers),
                        modifier = Modifier
                            .weight(1f)
                            .testTag("profile.social.followers"),
                        onClick = { onOpenRelations(socialMe.id, SocialRelationshipKind.FOLLOWERS) }
                    )
                    ProfileRelationStatColumn(
                        value = socialMe.friendCount.toString(),
                        label = stringResource(R.string.social_stat_friends),
                        modifier = Modifier
                            .weight(1f)
                            .testTag("profile.social.friends"),
                        onClick = { onOpenRelations(socialMe.id, SocialRelationshipKind.FRIENDS) }
                    )
                }
            }
        }

        HairlineListRow(
            title = stringResource(R.string.profile_settings_title),
            modifier = Modifier.testTag("profile.settings"),
            onClick = onOpenSettings
        )

        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
            LingnanSectionTitle(title = stringResource(R.string.profile_account_data_title))
            ProfileSummaryContent(
                profile = profile,
                profileOptions = profileOptions,
                isSaving = state.isSaving,
                onEditNickname = {
                    textEditorValue = profile.nickname.orEmpty()
                    activeTextEditor = ProfileTextEditorField.Nickname
                },
                onEditBirthday = { showBirthdayPicker = true },
                onEditCollege = { activeSelectionEditor = ProfileSelectionEditorField.College },
                onEditMajor = {
                    if (!canSelectMajor) {
                        Toast.makeText(context, selectCollegeFirstText, Toast.LENGTH_LONG).show()
                    } else {
                        activeSelectionEditor = ProfileSelectionEditorField.Major
                    }
                },
                onEditEnrollment = { activeSelectionEditor = ProfileSelectionEditorField.Enrollment },
                onEditLocation = { activeLocationField = ProfileLocationField.Location },
                onEditHometown = { activeLocationField = ProfileLocationField.Hometown },
                onEditBio = {
                    textEditorValue = profile.introduction.orEmpty()
                    activeTextEditor = ProfileTextEditorField.Bio
                }
            )
        }

        state.saveError?.takeIf(String::isNotBlank)?.let { errorMessage ->
            Text(
                text = errorMessage,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.error
            )
        }
    }

    if (showBirthdayPicker) {
        ProfileBirthdayPickerDialog(
            currentBirthday = profile.birthday.orEmpty(),
            onDismiss = { showBirthdayPicker = false },
            onConfirm = { selectedBirthday ->
                onSaveBirthday(selectedBirthday)
                showBirthdayPicker = false
            }
        )
    }

    activeLocationField?.let { field ->
        ProfileLocationPickerSheet(
            title = when (field) {
                ProfileLocationField.Location -> stringResource(R.string.profile_country_region_picker_title)
                ProfileLocationField.Hometown -> stringResource(R.string.profile_hometown_picker_title)
            },
            currentSelection = when (field) {
                ProfileLocationField.Location -> profile.locationSelection
                ProfileLocationField.Hometown -> profile.hometownSelection
            },
            regions = state.locationRegions,
            onDismiss = { activeLocationField = null },
            onConfirm = { selection ->
                onSaveLocation(field, selection)
                activeLocationField = null
            }
        )
    }
    activeTextEditor?.let { editor ->
        ProfileTextEditorDialog(
            title = when (editor) {
                ProfileTextEditorField.Nickname -> stringResource(R.string.profile_info_nickname)
                ProfileTextEditorField.Bio -> stringResource(R.string.profile_info_intro)
            },
            placeholder = when (editor) {
                ProfileTextEditorField.Nickname -> stringResource(R.string.profile_nickname_placeholder)
                ProfileTextEditorField.Bio -> stringResource(R.string.profile_bio_placeholder)
            },
            value = textEditorValue,
            onValueChange = { textEditorValue = it },
            onDismiss = { activeTextEditor = null },
            onConfirm = {
                when (editor) {
                    ProfileTextEditorField.Nickname -> onSaveNickname(textEditorValue)
                    ProfileTextEditorField.Bio -> onSaveBio(textEditorValue)
                }
                activeTextEditor = null
            },
            isSaving = state.isSaving,
            singleLine = editor == ProfileTextEditorField.Nickname
        )
    }

    when (activeSelectionEditor) {
        ProfileSelectionEditorField.College -> {
            ProfileSelectionPickerSheet(
                title = stringResource(R.string.profile_college_label),
                options = profileOptions.faculties.map { ProfileSelectionOption(it.code, it.label) },
                selectedValue = currentFacultyCode,
                monospace = false,
                onDismiss = { activeSelectionEditor = null },
                onSelect = { facultyCode ->
                    onSaveCollege(facultyCode)
                    activeSelectionEditor = null
                }
            )
        }
        ProfileSelectionEditorField.Major -> {
            ProfileSelectionPickerSheet(
                title = stringResource(R.string.profile_info_major),
                options = profileOptions.majorOptionsFor(currentFacultyCode, locale).map { major ->
                    ProfileSelectionOption(
                        value = major.code.takeUnless { it == ProfileFormSupport.UnselectedCode },
                        label = major.label
                    )
                },
                selectedValue = currentMajorCode,
                monospace = false,
                onDismiss = { activeSelectionEditor = null },
                onSelect = { majorCode ->
                    onSaveMajor(majorCode)
                    activeSelectionEditor = null
                }
            )
        }
        ProfileSelectionEditorField.Enrollment -> {
            ProfileSelectionPickerSheet(
                title = stringResource(R.string.profile_info_enrollment),
                options = listOf(
                    ProfileSelectionOption<Int?>(null, ProfileFormSupport.UnselectedOption)
                ) + ProfileFormSupport.enrollmentYearOptions.map { year ->
                    ProfileSelectionOption<Int?>(year, year.toString())
                },
                selectedValue = currentEnrollment,
                monospace = true,
                onDismiss = { activeSelectionEditor = null },
                onSelect = { year ->
                    onSaveEnrollment(year)
                    activeSelectionEditor = null
                }
            )
        }
        null -> Unit
    }
}

@Composable
private fun ProfileRelationStatColumn(
    value: String,
    label: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier
            .heightIn(min = 48.dp)
            .clickable(role = Role.Button, onClick = onClick)
            .padding(horizontal = 4.dp, vertical = 2.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(2.dp)
    ) {
        Text(
            text = value,
            style = LingnanTypography.barTitle,
            color = MaterialTheme.colorScheme.onSurface,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
        Text(
            text = label,
            style = MaterialTheme.typography.bodySmall.copy(fontSize = 12.5.sp),
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}
