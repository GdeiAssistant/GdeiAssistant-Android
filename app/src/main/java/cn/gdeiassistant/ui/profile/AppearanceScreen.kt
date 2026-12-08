package cn.gdeiassistant.ui.profile

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import cn.gdeiassistant.R
import cn.gdeiassistant.data.UserPreferencesRepository
import cn.gdeiassistant.ui.components.LazyScreen
import cn.gdeiassistant.ui.components.LingnanPageHeader
import cn.gdeiassistant.ui.components.LingnanSectionTitle
import cn.gdeiassistant.ui.components.SurfaceCard
import kotlin.math.roundToInt

private val SwatchLightColor = Color(0xFFFBF4EC)
private val SwatchDarkColor = Color(0xFF15130F)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AppearanceScreen(
    onBack: () -> Unit,
    viewModel: AppearanceViewModel = hiltViewModel()
) {
    val themeMode by viewModel.themeMode.collectAsStateWithLifecycle()
    val fontScaleStep by viewModel.fontScaleStep.collectAsStateWithLifecycle()
    val locale by viewModel.locale.collectAsStateWithLifecycle()

    LazyScreen(
        title = "",
        onBack = onBack,
        contentPadding = PaddingValues(start = 20.dp, end = 20.dp, top = 4.dp, bottom = 32.dp),
        verticalArrangement = Arrangement.spacedBy(20.dp)
    ) {
        item {
            LingnanPageHeader(
                subtitle = stringResource(R.string.appearance_v4_eyebrow),
                title = stringResource(R.string.appearance_title)
            )
        }
        item { ThemeSection(themeMode, viewModel::setThemeMode) }
        item { FontScaleSection(fontScaleStep, viewModel::setFontScaleStep) }
        item { LanguageSection(locale, viewModel::setLocale) }
    }
}

@Composable
private fun ThemeSection(selected: String, onSelect: (String) -> Unit) {
    val options = listOf(
        UserPreferencesRepository.THEME_SYSTEM to R.string.appearance_theme_system,
        UserPreferencesRepository.THEME_LIGHT to R.string.appearance_theme_light,
        UserPreferencesRepository.THEME_DARK to R.string.appearance_theme_dark,
    )

    Column(
        modifier = Modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        LingnanSectionTitle(title = stringResource(R.string.appearance_theme_label))
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .selectableGroup(),
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            options.forEach { (value, labelRes) ->
                val isSelected = selected == value
                Surface(
                    modifier = Modifier
                        .weight(1f)
                        .selectable(
                            selected = isSelected,
                            onClick = { onSelect(value) },
                            role = Role.RadioButton
                        ),
                    shape = RoundedCornerShape(12.dp),
                    color = MaterialTheme.colorScheme.background,
                    border = BorderStroke(
                        width = if (isSelected) 2.dp else 1.dp,
                        color = if (isSelected) {
                            MaterialTheme.colorScheme.primary
                        } else {
                            MaterialTheme.colorScheme.outlineVariant
                        }
                    )
                ) {
                    Column(
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 12.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        ThemeSwatch(themeValue = value)
                        Text(
                            text = stringResource(labelRes),
                            style = MaterialTheme.typography.bodySmall.copy(
                                fontSize = 13.sp,
                                fontWeight = if (isSelected) FontWeight.SemiBold else FontWeight.Normal
                            ),
                            color = if (isSelected) {
                                MaterialTheme.colorScheme.primary
                            } else {
                                MaterialTheme.colorScheme.onSurface
                            },
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun ThemeSwatch(themeValue: String) {
    val shape = RoundedCornerShape(6.dp)
    val borderColor = MaterialTheme.colorScheme.outlineVariant
    when (themeValue) {
        UserPreferencesRepository.THEME_LIGHT -> {
            Box(
                modifier = Modifier
                    .width(44.dp)
                    .height(28.dp)
                    .clip(shape)
                    .background(SwatchLightColor)
                    .border(1.dp, borderColor, shape)
            )
        }
        UserPreferencesRepository.THEME_DARK -> {
            Box(
                modifier = Modifier
                    .width(44.dp)
                    .height(28.dp)
                    .clip(shape)
                    .background(SwatchDarkColor)
                    .border(1.dp, borderColor, shape)
            )
        }
        else -> {
            Canvas(
                modifier = Modifier
                    .width(44.dp)
                    .height(28.dp)
                    .clip(shape)
                    .border(1.dp, borderColor, shape)
            ) {
                drawRect(color = SwatchLightColor)
                val darkTriangle = Path().apply {
                    moveTo(size.width, 0f)
                    lineTo(size.width, size.height)
                    lineTo(0f, size.height)
                    close()
                }
                drawPath(path = darkTriangle, color = SwatchDarkColor)
            }
        }
    }
}

@Composable
private fun FontScaleSection(step: Int, onSelect: (Int) -> Unit) {
    val labels = listOf(
        R.string.appearance_font_small,
        R.string.appearance_font_standard,
        R.string.appearance_font_large,
        R.string.appearance_font_xlarge,
    )
    val scales = UserPreferencesRepository.FONT_SCALE_VALUES
    val safeStep = step.coerceIn(0, scales.lastIndex)

    Column(
        modifier = Modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        LingnanSectionTitle(title = stringResource(R.string.appearance_font_label))
        Slider(
            value = safeStep.toFloat(),
            onValueChange = { onSelect(it.roundToInt()) },
            valueRange = 0f..3f,
            steps = 2,
            modifier = Modifier.fillMaxWidth()
        )
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            labels.forEach {
                Text(
                    text = stringResource(it),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
        Spacer(modifier = Modifier.height(4.dp))
        SurfaceCard(
            modifier = Modifier.fillMaxWidth(),
            contentPadding = PaddingValues(horizontal = 14.dp, vertical = 12.dp)
        ) {
            Text(
                text = stringResource(R.string.appearance_font_preview),
                style = MaterialTheme.typography.bodyLarge,
                fontSize = (16 * scales[safeStep]).sp,
                color = MaterialTheme.colorScheme.onSurface
            )
        }
    }
}

@Composable
private fun LanguageSection(selected: String, onSelect: (String) -> Unit) {
    Column(
        modifier = Modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        LingnanSectionTitle(title = stringResource(R.string.appearance_language_label))
        Column(modifier = Modifier.selectableGroup()) {
            supportedLanguageOptions.forEach { option ->
                val isSelected = selected == option.code
                Column(modifier = Modifier.fillMaxWidth()) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 52.dp)
                            .selectable(
                                selected = isSelected,
                                onClick = { onSelect(option.code) },
                                role = Role.RadioButton
                            )
                            .padding(vertical = 12.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = option.nativeName,
                            style = MaterialTheme.typography.bodyLarge.copy(
                                fontWeight = if (isSelected) FontWeight.SemiBold else FontWeight.Normal
                            ),
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        if (isSelected) {
                            Icon(
                                imageVector = Icons.Rounded.Check,
                                contentDescription = stringResource(R.string.accessibility_selected),
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(20.dp)
                            )
                        }
                    }
                    HorizontalDivider(
                        thickness = 1.dp,
                        color = MaterialTheme.colorScheme.outlineVariant
                    )
                }
            }
        }
    }
}
