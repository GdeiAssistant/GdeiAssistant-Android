package cn.gdeiassistant.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.size
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.Paint
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Fill
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.LineHeightStyle
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import cn.gdeiassistant.ui.theme.GeneratedDesignTokens
import cn.gdeiassistant.ui.theme.TabularNumbers
import cn.gdeiassistant.ui.theme.extendedColors
import java.time.LocalDate
import java.util.Locale

/**
 * Selects the Lingnan line art revealed inside the home knockout date:
 * kapok from 1 Feb to 31 Mar inclusive, qilou arcade all other days of the year.
 */
fun knockoutDateMotif(date: LocalDate): Motif =
    if (isKapokSeason(date)) Motif.Kapok else Motif.Qilou

/** Zero-padded two-digit day of month for the knockout date masthead (e.g. "07"). */
fun formatKnockoutDay(date: LocalDate): String =
    String.format(Locale.ROOT, "%02d", date.dayOfMonth)

/**
 * Large knockout serif date ("07") whose glyphs reveal Lingnan line art inside a soft jade fill,
 * framed by a crisp primary outline. Carries the seasonal motif (qilou all year; kapok 1 Feb–31 Mar).
 */
@Composable
fun KnockoutDate(
    date: LocalDate,
    modifier: Modifier = Modifier,
    fontSizeDp: Dp = 148.dp
) {
    val dayText = remember(date) { formatKnockoutDay(date) }
    val motif = remember(date) { knockoutDateMotif(date) }
    val motifPainter = painterResource(motif.resId)
    val density = LocalDensity.current
    val textMeasurer = rememberTextMeasurer()

    val isDark = MaterialTheme.extendedColors.isDark
    val fillBackground = if (isDark) GeneratedDesignTokens.Dark.band else GeneratedDesignTokens.Light.primarySoft
    val lineColor = MaterialTheme.extendedColors.illustration
    val strokeColor = MaterialTheme.colorScheme.primary

    val safeFontScale = density.fontScale.coerceAtLeast(0.5f)
    val textStyle = remember(fontSizeDp, safeFontScale) {
        TextStyle(
            fontFamily = FontFamily.Serif,
            fontWeight = FontWeight.Black,
            fontSize = (fontSizeDp.value / safeFontScale).sp,
            lineHeight = (fontSizeDp.value * 0.86f / safeFontScale).sp,
            letterSpacing = (-fontSizeDp.value * 0.048f / safeFontScale).sp,
            fontFeatureSettings = TabularNumbers,
            lineHeightStyle = LineHeightStyle(
                alignment = LineHeightStyle.Alignment.Center,
                trim = LineHeightStyle.Trim.Both
            )
        )
    }

    val textLayout = remember(dayText, textStyle, textMeasurer) {
        textMeasurer.measure(
            text = dayText,
            style = textStyle,
            maxLines = 1,
            softWrap = false
        )
    }

    val strokePaddingDp = 3.dp
    val canvasWidthDp = with(density) { textLayout.size.width.toDp() } + strokePaddingDp * 2
    val canvasHeightDp = with(density) { textLayout.size.height.toDp() } + strokePaddingDp * 2
    val srcInPaint = remember { Paint().apply { blendMode = BlendMode.SrcIn } }

    Canvas(
        modifier = modifier
            .size(width = canvasWidthDp, height = canvasHeightDp)
            .graphicsLayer { compositingStrategy = CompositingStrategy.Offscreen }
            .clearAndSetSemantics { contentDescription = dayText }
    ) {
        val textOffset = Offset(strokePaddingDp.toPx(), strokePaddingDp.toPx())

        // 1. Draw solid glyph silhouette as the alpha mask.
        drawText(
            textLayoutResult = textLayout,
            color = Color.Black,
            topLeft = textOffset,
            drawStyle = Fill
        )

        // 2. Clip the soft jade fill + Lingnan line art to the glyph silhouette via SrcIn.
        val bounds = Rect(Offset.Zero, size)
        drawContext.canvas.saveLayer(bounds, srcInPaint)
        try {
            drawRect(color = fillBackground)
            val aspect = motif.viewportHeight / motif.viewportWidth
            val targetWidth = maxOf(size.width * 1.25f, 220.dp.toPx())
            val targetHeight = targetWidth * aspect
            val drawWidth = if (targetHeight < size.height * 1.1f) {
                (size.height * 1.1f) / aspect
            } else {
                targetWidth
            }
            val drawHeight = drawWidth * aspect
            val offsetX = (size.width - drawWidth) * 0.15f
            val offsetY = (size.height - drawHeight) * 0.40f
            translate(left = offsetX, top = offsetY) {
                with(motifPainter) {
                    draw(
                        size = Size(drawWidth, drawHeight),
                        colorFilter = ColorFilter.tint(lineColor)
                    )
                }
            }
        } finally {
            drawContext.canvas.restore()
        }

        // 3. Draw the crisp serif outline on top so counters and edges stay legible.
        drawText(
            textLayoutResult = textLayout,
            color = strokeColor,
            topLeft = textOffset,
            drawStyle = Stroke(
                width = 1.5.dp.toPx(),
                join = StrokeJoin.Round
            )
        )
    }
}
