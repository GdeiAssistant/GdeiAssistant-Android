package cn.gdeiassistant.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import cn.gdeiassistant.ui.theme.AppSpacing
import cn.gdeiassistant.ui.theme.extendedColors
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp

/**
 * 全站统一空状态：插画（传入 [category] 时为岭南母题，否则为描边方形图标块）+ titleMedium 提示文案 + 可选说明。
 * 未传 [category] 的调用保持原样。
 */
@Composable
fun EmptyState(
    icon: ImageVector,
    message: String,
    modifier: Modifier = Modifier,
    supporting: String? = null,
    tint: Color = MaterialTheme.extendedColors.illustration,
    category: EmptyCategory? = null
) {
    BoxWithConstraints(modifier = modifier) {
        // 固定高度的容器（160–320dp）放不下完整的 170dp 拱形时按比例缩小，避免挤出文案。
        val motifScale = if (constraints.hasBoundedHeight) {
            ((maxHeight - 110.dp) / 170.dp).coerceIn(0.5f, 1f)
        } else {
            1f
        }
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(
                    horizontal = AppSpacing.xxl,
                    vertical = if (category != null) 12.dp else AppSpacing.xxl
                ),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center
        ) {
            if (category != null) {
                EmptyMotif(category, scale = motifScale)
            } else {
                Surface(
                    shape = cn.gdeiassistant.ui.theme.AppShapes.card,
                    color = MaterialTheme.colorScheme.surfaceContainerLowest,
                    border = hairline()
                ) {
                    Box(
                        modifier = Modifier
                            .size(64.dp)
                            .background(Color.Transparent),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = icon,
                            contentDescription = null,
                            modifier = Modifier.size(28.dp),
                            tint = tint
                        )
                    }
                }
            }
            Text(
                text = message,
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.onSurface,
                textAlign = TextAlign.Center,
                modifier = Modifier
                    .padding(top = 16.dp)
                    .padding(horizontal = 24.dp)
            )
            supporting?.takeIf { it.isNotBlank() }?.let {
                Text(
                    text = it,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    textAlign = TextAlign.Center,
                    modifier = Modifier
                        .padding(top = 6.dp)
                        .padding(horizontal = 24.dp)
                )
            }
        }
    }
}
