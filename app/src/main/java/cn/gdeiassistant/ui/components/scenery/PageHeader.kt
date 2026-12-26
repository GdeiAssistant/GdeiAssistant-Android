package cn.gdeiassistant.ui.components.scenery

import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.Saver
import androidx.compose.runtime.saveable.listSaver
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInWindow
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import cn.gdeiassistant.ui.theme.LingnanTypography
import cn.gdeiassistant.ui.theme.extendedColors

/** What the top bar and the page header of one destination share. */
@Stable
class PageChrome(val scene: PageScene) {
    /** Title of the header, repeated in the top bar once the header has scrolled away. */
    var title by mutableStateOf("")
        internal set
    var titleScrolledAway by mutableStateOf(false)
        internal set

    /** The header is still in the list, so assistive technology already has its title. */
    var headerComposed by mutableStateOf(false)
        internal set
    internal var topBarBottom by mutableFloatStateOf(0f)

    internal companion object {
        /** A restored list may start below its header, which then cannot report its title again. */
        fun saver(scene: PageScene): Saver<PageChrome, Any> = listSaver(
            save = { listOf(it.title, it.titleScrolledAway) },
            restore = { (title, scrolledAway) ->
                PageChrome(scene).apply {
                    this.title = title as String
                    titleScrolledAway = scrolledAway as Boolean
                }
            }
        )
    }
}

val LocalPageChrome = staticCompositionLocalOf { PageChrome(PageScene.PLAIN) }

/** Gives one navigation destination its own sky; see `pageSceneFor` for the route mapping. */
@Composable
fun ProvidePageScene(scene: PageScene, content: @Composable () -> Unit) {
    val chrome = rememberSaveable(scene, saver = PageChrome.saver(scene)) { PageChrome(scene) }
    CompositionLocalProvider(LocalPageChrome provides chrome, content = content)
}

private val HillsHeight = 86.dp

/**
 * Page title under a pale sky, with the page's landmark standing on the horizon. It is the first
 * item of a page's list; the sky and the horizon reach both screen edges whatever the list padding.
 */
@Composable
fun LingnanPageHeader(
    title: String,
    modifier: Modifier = Modifier,
    subtitle: String? = null,
    action: (@Composable () -> Unit)? = null
) {
    val chrome = LocalPageChrome.current
    val landmark = chrome.scene.landmark
    val density = LocalDensity.current
    // Distance from the window edge to the list content; the sky draws across it.
    var inset by remember { mutableFloatStateOf(with(density) { 20.dp.toPx() }) }
    val sky = chrome.scene.sky
    val farHill = chrome.scene.farHill
    val nearHill = chrome.scene.nearHill
    val page = MaterialTheme.colorScheme.background
    val horizon = MaterialTheme.colorScheme.outline

    SideEffect { chrome.title = title }
    DisposableEffect(chrome) {
        chrome.titleScrolledAway = false
        chrome.headerComposed = true
        onDispose {
            chrome.titleScrolledAway = true
            chrome.headerComposed = false
        }
    }

    Box(
        modifier = modifier
            .fillMaxWidth()
            .onGloballyPositioned { inset = it.positionInWindow().x }
            .drawBehind {
                val left = -inset
                val width = size.width + inset * 2
                val above = 32.dp.toPx()
                drawRect(sky, Offset(left, -above), Size(width, above))
                drawRect(
                    Brush.verticalGradient(listOf(sky, page), endY = size.height * 0.94f),
                    Offset(left, 0f),
                    Size(width, size.height)
                )
                val hills = HillsHeight.toPx().coerceAtMost(size.height)
                drawHills(left, width, hills, farHill, nearHill)
                drawRect(horizon, Offset(left, size.height - 1.dp.toPx()), Size(width, 1.dp.toPx()))
            }
    ) {
        if (landmark != null) {
            Image(
                painter = painterResource(
                    if (MaterialTheme.extendedColors.isDark) landmark.night else landmark.day
                ),
                contentDescription = null,
                contentScale = ContentScale.FillBounds,
                modifier = Modifier
                    .align(Alignment.BottomEnd)
                    .offset(x = with(density) { inset.toDp() } - landmark.end)
                    .size(landmark.width, landmark.height)
                    .clearAndSetSemantics { }
            )
        }
        Column(
            modifier = Modifier
                .align(Alignment.CenterStart)
                .fillMaxWidth()
                .heightIn(min = if (landmark != null) 96.dp else 72.dp)
                .padding(
                    top = 4.dp,
                    bottom = 18.dp,
                    // The text column stops before the landmark.
                    end = landmark?.let { (it.width + it.end - 12.dp).coerceAtLeast(0.dp) } ?: 0.dp
                ),
            verticalArrangement = Arrangement.Center
        ) {
            Text(
                text = title,
                modifier = Modifier
                    .semantics { heading() }
                    .onGloballyPositioned { coordinates ->
                        val bottom = coordinates.positionInWindow().y + coordinates.size.height
                        chrome.titleScrolledAway = bottom <= chrome.topBarBottom
                    },
                style = LingnanTypography.pageTitle,
                color = MaterialTheme.colorScheme.onBackground
            )
            subtitle?.takeIf { it.isNotBlank() }?.let { text ->
                Text(
                    text = text,
                    modifier = Modifier.padding(top = 2.dp),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 3,
                    overflow = TextOverflow.Ellipsis
                )
            }
            action?.let { content ->
                Box(modifier = Modifier.padding(top = 6.dp)) { content() }
            }
        }
    }
}

/** Two ridges that fade out towards the title, so they never run behind the text. */
private fun DrawScope.drawHills(
    left: Float,
    width: Float,
    height: Float,
    far: androidx.compose.ui.graphics.Color,
    near: androidx.compose.ui.graphics.Color
) {
    val top = size.height - height
    fun x(value: Float) = left + value / 750f * width
    fun y(value: Float) = top + value / 170f * height
    val farRidge = Path().apply {
        moveTo(x(0f), y(170f))
        cubicTo(x(120f), y(108f), x(230f), y(66f), x(330f), y(86f))
        cubicTo(x(430f), y(106f), x(520f), y(40f), x(600f), y(28f))
        cubicTo(x(680f), y(16f), x(700f), y(58f), x(750f), y(36f))
        lineTo(x(750f), y(170f))
        close()
    }
    val nearRidge = Path().apply {
        moveTo(x(170f), y(170f))
        cubicTo(x(270f), y(128f), x(380f), y(118f), x(470f), y(132f))
        cubicTo(x(560f), y(146f), x(640f), y(88f), x(750f), y(110f))
        lineTo(x(750f), y(170f))
        close()
    }
    fun fade(color: androidx.compose.ui.graphics.Color) = Brush.horizontalGradient(
        listOf(color.copy(alpha = 0f), color),
        startX = x(130f),
        endX = x(520f)
    )
    drawPath(farRidge, fade(far))
    drawPath(nearRidge, fade(near))
}
