package cn.gdeiassistant.ui.components.scenery

import android.app.Activity
import androidx.annotation.DrawableRes
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.CacheDrawScope
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Canvas
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.CanvasDrawScope
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.graphics.painter.Painter
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.unit.dp
import androidx.core.view.WindowCompat
import cn.gdeiassistant.R
import cn.gdeiassistant.ui.theme.extendedColors
import kotlin.math.ceil

/** Time of day of the full scenery. Home follows the theme; the sign-in page is always at dusk. */
enum class SceneTime(
    internal val sky: List<Color>,
    internal val sun: Color,
    internal val farHill: Color,
    internal val nearHill: Color,
    internal val water: Color,
    internal val ripple: Color,
    @DrawableRes internal val street: Int,
    @DrawableRes internal val temple: Int,
    @DrawableRes internal val rams: Int,
    @DrawableRes internal val tower: Int
) {
    DAY(
        listOf(Color(0xFFBFDCDD), Color(0xFFDCEAE4), Color(0xFFFBE3CD)),
        Color(0xFFFFF6E4), Color(0xFFBCD6D3), Color(0xFFA3C6C3), Color(0xFFA9CDCC), Color(0xFFD3E7E3),
        R.drawable.scenery_street_day, R.drawable.scenery_chenjiaci_day,
        R.drawable.scenery_rams_far_day, R.drawable.scenery_tower_far_day
    ),
    DUSK(
        listOf(Color(0xFF33566F), Color(0xFFB97E7C), Color(0xFFF8C48B)),
        Color(0xFFFFE3AE), Color(0xFF8D7683), Color(0xFF6E6A80), Color(0xFF6E7F92), Color(0xFFE8B48F),
        R.drawable.scenery_street_dusk, R.drawable.scenery_chenjiaci_dusk,
        R.drawable.scenery_rams_far_dusk, R.drawable.scenery_tower_far_dusk
    ),
    NIGHT(
        listOf(Color(0xFF0B1A28), Color(0xFF15303F), Color(0xFF2B4C5A)),
        Color(0xFFF3E8C8), Color(0xFF1B3A48), Color(0xFF16303D), Color(0xFF122A39), Color(0xFF2C5262),
        R.drawable.scenery_street_night, R.drawable.scenery_chenjiaci_night,
        R.drawable.scenery_rams_far_night, R.drawable.scenery_tower_night
    )
}

/** Space the town and the water take at the foot of [LingnanScene]; keep text above it. */
val LingnanSceneTownHeight = 196.dp

// Every measure is a fraction of a 390dp wide phone; wider windows keep the size and repeat the street.
private val StreetHeight = 90.dp
private val StreetWidth = StreetHeight * (2280f / 504f)
private val TempleHeight = 105.dp
private const val TempleAspect = 650f / 483f
private val WaterHeight = 50.dp
private val HillsHeight = 122.dp
private val RippleRows = listOf(
    Offset(20f, 8f) to 118f, Offset(214f, 8f) to 74f, Offset(96f, 21f) to 92f, Offset(262f, 21f) to 60f,
    Offset(8f, 35f) to 70f, Offset(150f, 35f) to 128f, Offset(72f, 50f) to 104f, Offset(236f, 50f) to 88f
)

/** Old town by the water: temple and arcades in front, the tower and the rams far behind. Decorative. */
@Composable
fun LingnanScene(
    modifier: Modifier = Modifier,
    time: SceneTime = if (MaterialTheme.extendedColors.isDark) SceneTime.NIGHT else SceneTime.DAY
) {
    val page = MaterialTheme.colorScheme.background
    BoxWithConstraints(
        modifier = modifier
            .fillMaxSize()
            .clipToBounds()
            .background(Brush.verticalGradient(0f to time.sky[0], 0.55f to time.sky[1], 1f to time.sky[2]))
            .clearAndSetSemantics { }
    ) {
        val width = maxWidth
        val street = painterResource(time.street)
        val temple = painterResource(time.temple)
        Box(
            Modifier
                .align(Alignment.BottomEnd)
                .offset(x = -(width * 0.21f), y = -198.dp)
                .size(54.dp)
                .background(time.sun, CircleShape)
        )
        Box(
            Modifier
                .align(Alignment.BottomCenter)
                .offset(y = -WaterHeight)
                .fillMaxWidth()
                .height(HillsHeight)
                .drawBehind {
                    fun x(value: Float) = value / 750f * size.width
                    fun y(value: Float) = value / 200f * size.height
                    drawPath(Path().apply {
                        moveTo(0f, y(120f))
                        cubicTo(x(90f), y(20f), x(172f), y(10f), x(260f), y(90f))
                        cubicTo(x(348f), y(170f), x(453f), y(130f), x(542f), y(74f))
                        cubicTo(x(631f), y(18f), x(693f), y(40f), x(750f), y(92f))
                        lineTo(x(750f), y(200f))
                        lineTo(0f, y(200f))
                        close()
                    }, time.farHill)
                    drawPath(Path().apply {
                        moveTo(0f, y(160f))
                        cubicTo(x(78f), y(120f), x(188f), y(170f), x(302f), y(146f))
                        cubicTo(x(416f), y(122f), x(526f), y(108f), x(750f), y(150f))
                        lineTo(x(750f), y(200f))
                        lineTo(0f, y(200f))
                        close()
                    }, time.nearHill)
                }
        )
        Art(painterResource(time.rams), Modifier.align(Alignment.BottomStart).offset(4.dp, -133.dp).size(71.dp, 72.dp))
        Art(painterResource(time.tower), Modifier.align(Alignment.BottomEnd).offset(-(20.dp), -WaterHeight).size(52.dp, 206.dp))
        Box(
            Modifier
                .align(Alignment.BottomStart)
                .fillMaxWidth()
                .height(TempleHeight + WaterHeight)
                .townOverWater(time, street, temple, page)
        )
    }
}

/** The row of houses with the temple in front, and its reflection dissolving into the page. */
private fun Modifier.townOverWater(time: SceneTime, street: Painter, temple: Painter, page: Color) = drawWithCache {
    val shore = TempleHeight.toPx()
    val town = drawTown(street, temple, Size(size.width, shore))
    onDrawBehind {
        drawRect(time.water, Offset(0f, shore), Size(size.width, size.height - shore))
        clipRect(top = shore) {
            scale(1f, -1f, Offset(0f, shore)) { drawImage(town, alpha = 0.4f) }
        }
        translate(top = shore) { drawRipples(time.ripple) }
        drawRect(
            Brush.verticalGradient(
                0.2f to page.copy(alpha = 0f), 0.94f to page,
                startY = shore, endY = size.height
            ),
            Offset(0f, shore)
        )
        drawImage(town)
    }
}

/** The artwork has thousands of points, so it is rasterised once and then drawn as a picture. */
private fun CacheDrawScope.drawTown(street: Painter, temple: Painter, area: Size): ImageBitmap {
    val image = ImageBitmap(ceil(area.width).toInt().coerceAtLeast(1), ceil(area.height).toInt().coerceAtLeast(1))
    CanvasDrawScope().draw(this, layoutDirection, Canvas(image), area) {
        val house = Size(StreetWidth.toPx(), StreetHeight.toPx())
        var left = 0f
        while (left < area.width) {
            translate(left, area.height - house.height) { with(street) { draw(house) } }
            left += house.width
        }
        val hall = Size(area.height * TempleAspect, area.height)
        translate((area.width - hall.width) * 0.42f) { with(temple) { draw(hall) } }
    }
    return image
}

private fun DrawScope.drawRipples(color: Color) {
    val unit = 0.52.dp.toPx()
    var left = 0f
    while (left < size.width) {
        RippleRows.forEach { (start, length) ->
            val from = Offset(left + start.x * unit, start.y * unit * 1.5f)
            drawLine(
                color, from, from.copy(x = from.x + length * unit),
                strokeWidth = 1.3.dp.toPx(), cap = StrokeCap.Round, alpha = 0.75f
            )
        }
        left += 340f * unit
    }
}

/** Light status bar icons while a dark sky runs behind them. */
@Composable
fun DarkSkyStatusBar() {
    val view = LocalView.current
    val darkTheme = MaterialTheme.extendedColors.isDark
    val controller = remember(view) {
        (view.context as? Activity)?.let { WindowCompat.getInsetsController(it.window, view) }
    } ?: return
    SideEffect { controller.isAppearanceLightStatusBars = false }
    DisposableEffect(controller, darkTheme) {
        onDispose { controller.isAppearanceLightStatusBars = !darkTheme }
    }
}

@Composable
private fun Art(painter: Painter, modifier: Modifier) {
    Image(
        painter = painter,
        contentDescription = null,
        contentScale = ContentScale.FillBounds,
        modifier = modifier
    )
}
