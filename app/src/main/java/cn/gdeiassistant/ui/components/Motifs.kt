package cn.gdeiassistant.ui.components

import androidx.annotation.DrawableRes
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.matchParentSize
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.requiredSize
import androidx.compose.foundation.layout.requiredWidth
import androidx.compose.foundation.layout.size
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import cn.gdeiassistant.R
import cn.gdeiassistant.ui.theme.extendedColors
import java.time.LocalDate

/**
 * Traced Lingnan line art shared with Web, iOS and the WeChat Mini Program. Each drawable is a
 * single-colour VectorDrawable that is tinted at runtime (see [MotifImage]); the viewport size is
 * kept so a motif can be sized by width alone.
 */
enum class Motif(
    val assetName: String,
    @DrawableRes val resId: Int,
    val viewportWidth: Float,
    val viewportHeight: Float
) {
    Rams("rams", R.drawable.ic_motif_rams, 640f, 648f),
    Qilou("qilou", R.drawable.ic_motif_qilou, 804f, 504f),
    Frangipani("frangipani", R.drawable.ic_motif_frangipani, 650f, 614f),
    Tower("tower", R.drawable.ic_motif_tower, 186f, 738f),
    Chenjiaci("chenjiaci", R.drawable.ic_motif_chenjiaci, 650f, 483f),
    Diaolou("diaolou", R.drawable.ic_motif_diaolou, 331f, 650f),
    Lion("lion", R.drawable.ic_motif_lion, 562f, 650f),
    Kapok("kapok", R.drawable.ic_motif_kapok, 500f, 504f)
}

/** Which motif an empty state draws, by the function of the page it appears on. */
enum class EmptyCategory(val motif: Motif, val widthDp: Float, val heightDp: Float) {
    /** Study pages: Five Rams. */
    Study(Motif.Rams, 104f, 104f * 648f / 640f),

    /** Card, electricity, library loans, delivery, second-hand, lost-and-found: qilou arcade. */
    Life(Motif.Qilou, 148f, 148f * 504f / 804f),

    /** Community modules: frangipani. */
    Community(Motif.Frangipani, 110f, 110f * 614f / 650f),

    /** Messages, notices, news: Canton Tower. */
    Messages(Motif.Tower, 40f, 150f),

    /** Search or lookup without results: Chen Clan Ancestral Hall. */
    NoResults(Motif.Chenjiaci, 150f, 150f * 483f / 650f),

    /** Load or network failure: Kaiping diaolou. */
    LoadError(Motif.Diaolou, 70f, 138f),

    /** Completed actions: Lingnan lion. */
    Done(Motif.Lion, 104f, 104f * 650f / 562f)
}

/** The kapok sprig shows on the home next-class card from 1 Feb to 31 Mar, inclusive. */
fun isKapokSeason(date: LocalDate): Boolean = date.monthValue == 2 || date.monthValue == 3

private const val ARCH_WIDTH = 200f
private const val ARCH_HEIGHT = 170f
private const val SKYLINE_VIEWPORT_WIDTH = 360f
private const val SKYLINE_ASPECT = 360f / 88f
private const val WAVE_UNITS_W = 464f * 0.041667f
private const val WAVE_UNITS_H = 168f * 0.041667f
private val SKYLINE_WAVE_X = listOf(
    0.0f, 18.9f, 37.9f, 56.8f, 75.7f, 94.7f, 113.6f, 132.5f, 151.5f, 170.4f,
    189.3f, 208.3f, 227.2f, 246.1f, 265.1f, 284.0f, 302.9f, 321.9f, 340.8f, 359.7f
)

/** Draws [motif] as a decorative image tinted with [tint]; never exposed to accessibility. */
@Composable
fun MotifImage(
    motif: Motif,
    tint: Color,
    modifier: Modifier = Modifier,
    alpha: Float = 1f
) {
    Image(
        painter = painterResource(motif.resId),
        contentDescription = null,
        modifier = modifier.clearAndSetSemantics { },
        alpha = alpha,
        colorFilter = ColorFilter.tint(tint)
    )
}

/**
 * Empty-state illustration: a soft qilou-arch (illustration colour at ~13%) with the category's
 * motif on top at ~85% opacity.
 */
@Composable
fun EmptyMotif(category: EmptyCategory, modifier: Modifier = Modifier, scale: Float = 1f) {
    val illustration = MaterialTheme.extendedColors.illustration
    Box(
        modifier = modifier
            .size(width = (ARCH_WIDTH * scale).dp, height = (ARCH_HEIGHT * scale).dp)
            .clearAndSetSemantics { },
        contentAlignment = Alignment.BottomCenter
    ) {
        Canvas(modifier = Modifier.matchParentSize()) {
            // Path M20 170V80a80 70 0 01160 0v90z in a 200x170 viewbox.
            val arch = Path().apply {
                moveTo(20f, 170f)
                lineTo(20f, 80f)
                arcTo(Rect(20f, 10f, 180f, 150f), 180f, 180f, false)
                lineTo(180f, 170f)
                close()
            }
            scale(size.width / ARCH_WIDTH, size.height / ARCH_HEIGHT, pivot = Offset.Zero) {
                drawPath(arch, illustration.copy(alpha = 0.13f))
            }
        }
        MotifImage(
            motif = category.motif,
            tint = illustration,
            alpha = 0.85f,
            modifier = Modifier
                .offset(y = (-12 * scale).dp)
                .size(width = (category.widthDp * scale).dp, height = (category.heightDp * scale).dp)
        )
    }
}

/**
 * Login background: the skyline bleeding off the bottom edge. Draw it behind the form; it has no
 * touch handling and no semantics.
 */
@Composable
fun LoginSkyline(modifier: Modifier = Modifier) {
    val dark = MaterialTheme.extendedColors.isDark
    val line = if (dark) Color(0xFF3E5A4A) else Color(0xFF9DB8A6)
    val kapok = if (dark) Color(0xFF7A4436) else Color(0xFFE2A493)
    BoxWithConstraints(
        modifier = modifier
            .fillMaxWidth()
            .clipToBounds()
            .clearAndSetSemantics { },
        contentAlignment = Alignment.BottomCenter
    ) {
        val width: Dp = (maxWidth * 1.16f).coerceIn(420.dp, 960.dp)
        Box(
            modifier = Modifier
                .requiredWidth(width)
                .aspectRatio(SKYLINE_ASPECT)
                .offset(y = 10.dp)
        ) {
            Image(
                painter = painterResource(R.drawable.ic_motif_skyline_line),
                contentDescription = null,
                modifier = Modifier.matchParentSize(),
                colorFilter = ColorFilter.tint(line)
            )
            // The SVG's 20 wave copies: translate(x, 80) scale(0.041667) of a 464x168 path, in
            // 360x88 skyline units, at 50% opacity.
            val unit = width / SKYLINE_VIEWPORT_WIDTH
            SKYLINE_WAVE_X.forEach { x ->
                Image(
                    painter = painterResource(R.drawable.ic_motif_skyline_wave),
                    contentDescription = null,
                    modifier = Modifier
                        .offset(x = unit * x, y = unit * 80f)
                        .size(width = unit * WAVE_UNITS_W, height = unit * WAVE_UNITS_H),
                    alpha = 0.5f,
                    colorFilter = ColorFilter.tint(line)
                )
            }
            Image(
                painter = painterResource(R.drawable.ic_motif_skyline_kapok),
                contentDescription = null,
                modifier = Modifier.matchParentSize(),
                colorFilter = ColorFilter.tint(kapok)
            )
        }
    }
}

/**
 * Seasonal kapok sprig for the top-right corner of the home next-class card. Place it as the first
 * child of the card's [Box] so it sits behind the content; the card clips it at its edge.
 */
@Composable
fun SeasonalKapok(modifier: Modifier = Modifier) {
    val colors = MaterialTheme.extendedColors
    Box(modifier = modifier.clipToBounds().clearAndSetSemantics { }) {
        MotifImage(
            motif = Motif.Kapok,
            tint = colors.warmAccent,
            alpha = if (colors.isDark) 0.20f else 0.16f,
            modifier = Modifier
                .align(Alignment.TopEnd)
                .offset(x = 32.dp, y = (-32).dp)
                .requiredSize(184.dp)
        )
    }
}
