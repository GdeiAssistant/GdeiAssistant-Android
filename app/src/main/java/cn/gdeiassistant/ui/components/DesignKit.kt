package cn.gdeiassistant.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.unit.dp
import cn.gdeiassistant.ui.theme.GdeiMotion

/**
 * Small shared pieces: hairlines, press feedback and label rows.
 *
 * Visual language: warm paper or deep ink canvas with crisp 0.75dp hairline rules instead of
 * heavy drop shadows, left-aligned section headers, and tabular numerals on figures.
 */

/** Neutral placeholder for missing values; avoids em / en dash glyphs. */
const val ValuePlaceholder = "\u2014"

/** 0.75dp hairline used by grouped surfaces and dividers. */
@Composable
fun hairline(color: Color = MaterialTheme.colorScheme.outlineVariant): BorderStroke = BorderStroke(0.75.dp, color)

/**
 * Press feedback per the design spec: 0.12s settle at scale 0.98. Pair with the same
 * [MutableInteractionSource] that the clickable Surface / button receives.
 */
@Composable
fun Modifier.gdeiPressScale(interactionSource: MutableInteractionSource): Modifier {
    val isPressed by interactionSource.collectIsPressedAsState()
    val scale by androidx.compose.animation.core.animateFloatAsState(
        targetValue = if (isPressed) GdeiMotion.pressScaleTarget else 1f,
        animationSpec = androidx.compose.animation.core.tween(GdeiMotion.pressDurationMs),
        label = "gdeiPressScale"
    )
    return this.graphicsLayer { scaleX = scale; scaleY = scale }
}
