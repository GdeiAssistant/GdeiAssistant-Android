package cn.gdeiassistant.ui.theme

import androidx.compose.material3.Typography
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp
import cn.gdeiassistant.R

/** OpenType feature that keeps digits equal-width in grades, balances, prices, and times. */
const val TabularNumbers = "tnum"

private fun style(
    size: Int,
    lineHeight: Int,
    weight: FontWeight,
    fontFamily: FontFamily = FontFamily.Default,
    letterSpacing: Float = 0f,
) = TextStyle(
    fontFamily = fontFamily,
    fontWeight = weight,
    fontSize = size.sp,
    lineHeight = lineHeight.sp,
    letterSpacing = letterSpacing.sp,
    fontFeatureSettings = TabularNumbers,
)

/** Returns a copy of this [TextStyle] enforcing equal-width tabular numerals (`tnum`). */
fun TextStyle.withTabularNumbers(): TextStyle = copy(fontFeatureSettings = TabularNumbers)

/**
 * Heavy serif for titles and key numbers. It ships with the app because most Android builds have no
 * bold CJK serif; characters outside the subset fall back to the system font.
 */
val DisplayFont = FontFamily(Font(R.font.noto_serif_sc_black, FontWeight.Black))

/** Serif display roles for page titles and key numbers. Section headings use the sans family. */
object LingnanTypography {
    val hero = style(48, 58, FontWeight.Black, DisplayFont)
    val pageTitle = style(30, 40, FontWeight.Black, DisplayFont)
    val cardTitle = style(25, 34, FontWeight.Black, DisplayFont)
    val keyNumber = style(52, 62, FontWeight.Black, DisplayFont)
    val figure = style(27, 34, FontWeight.Black, DisplayFont)
    val barTitle = style(18, 26, FontWeight.Black, DisplayFont)
    val sectionTitle = style(16, 24, FontWeight.Bold)
}

/** Type scale: serif display and headlines over sans UI copy, always with tabular numerals. */
val AppTypography = Typography(
    displayLarge = style(44, 52, FontWeight.Black, DisplayFont, -0.4f),
    displayMedium = style(36, 44, FontWeight.Black, DisplayFont, -0.3f),
    displaySmall = style(32, 40, FontWeight.Black, DisplayFont, -0.2f),
    headlineLarge = style(28, 36, FontWeight.Black, DisplayFont, -0.2f),
    headlineMedium = style(24, 32, FontWeight.Black, DisplayFont, -0.15f),
    headlineSmall = style(21, 28, FontWeight.SemiBold),
    titleLarge = style(19, 26, FontWeight.SemiBold),
    titleMedium = style(16, 23, FontWeight.SemiBold),
    titleSmall = style(14, 20, FontWeight.SemiBold),
    bodyLarge = style(16, 24, FontWeight.Normal),
    bodyMedium = style(14, 20, FontWeight.Normal),
    bodySmall = style(12, 17, FontWeight.Normal),
    labelLarge = style(14, 20, FontWeight.Medium),
    labelMedium = style(12, 16, FontWeight.Medium),
    labelSmall = style(12, 16, FontWeight.Normal),
)
