package cn.gdeiassistant.ui.theme

import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Shapes
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Outline
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp

private object NotchedShape : Shape {
    override fun createOutline(size: Size, layoutDirection: LayoutDirection, density: Density): Outline {
        val r = with(density) { 10.dp.toPx() }
        fun corner(x: Float, y: Float) = Rect(Offset(x, y), r)
        return Outline.Generic(Path().apply {
            moveTo(r, 0f)
            lineTo(size.width - r, 0f)
            arcTo(corner(size.width, 0f), 180f, -90f, false)
            lineTo(size.width, size.height - r)
            arcTo(corner(size.width, size.height), 270f, -90f, false)
            lineTo(r, size.height)
            arcTo(corner(0f, size.height), 0f, -90f, false)
            lineTo(0f, r)
            arcTo(corner(0f, 0f), 90f, -90f, false)
            close()
        })
    }
}

/** Two radii for the whole app: controls and cards. Only avatars, dots and the publish button are round. */
object AppShapes {
    val small = RoundedCornerShape(6.dp)
    val compact = small
    val button = small
    val input = small
    val medium = RoundedCornerShape(GeneratedDesignTokens.cardRadius)
    val card = medium
    val large = medium
    val container = medium
    val pill = CircleShape
    val sheet = RoundedCornerShape(topStart = 16.dp, topEnd = 16.dp)

    /** Card whose corners are cut in by a quarter circle. */
    val notched: Shape = NotchedShape
}

val AppMaterialShapes = Shapes(
    extraSmall = AppShapes.small,
    small = AppShapes.small,
    medium = AppShapes.medium,
    large = AppShapes.large,
    extraLarge = AppShapes.large,
)
