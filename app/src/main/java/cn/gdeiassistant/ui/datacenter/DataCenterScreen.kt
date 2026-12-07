package cn.gdeiassistant.ui.datacenter

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Bolt
import androidx.compose.material.icons.rounded.PhoneAndroid
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.navigation.NavHostController
import cn.gdeiassistant.R
import cn.gdeiassistant.ui.components.LazyScreen
import cn.gdeiassistant.ui.components.LingnanPageHeader
import cn.gdeiassistant.ui.components.SurfaceCard
import cn.gdeiassistant.ui.navigation.Routes
import cn.gdeiassistant.ui.theme.LingnanTypography
import cn.gdeiassistant.ui.theme.extendedColors
import cn.gdeiassistant.ui.theme.withTabularNumbers

private val ToolIconShape = RoundedCornerShape(10.dp)

@Composable
fun DataCenterScreen(navController: NavHostController) {
    LazyScreen(
        title = "",
        onBack = navController::popBackStack,
        contentPadding = PaddingValues(start = 20.dp, end = 20.dp, top = 4.dp, bottom = 32.dp),
        verticalArrangement = Arrangement.spacedBy(18.dp)
    ) {
        item {
            LingnanPageHeader(
                subtitle = stringResource(R.string.feature_data_center_subtitle),
                title = stringResource(R.string.data_center_title)
            )
        }
        item {
            SurfaceCard(
                modifier = Modifier.fillMaxWidth(),
                contentPadding = PaddingValues(horizontal = 18.dp, vertical = 16.dp)
            ) {
                Text(
                    text = stringResource(R.string.data_center_metric_tools),
                    style = MaterialTheme.typography.bodySmall.copy(fontSize = 13.sp),
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Spacer(modifier = Modifier.height(2.dp))
                Text(
                    text = "2",
                    style = LingnanTypography.keyNumber,
                    color = MaterialTheme.colorScheme.onSurface
                )
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    text = "${stringResource(R.string.data_center_metric_scope)} · ${stringResource(R.string.data_center_metric_scope_value)}",
                    style = MaterialTheme.typography.bodySmall.withTabularNumbers(),
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
        item {
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                ToolEntryCard(
                    title = stringResource(R.string.electricity_title),
                    subtitle = stringResource(R.string.electricity_subtitle_short),
                    icon = Icons.Rounded.Bolt,
                    iconContainer = MaterialTheme.colorScheme.errorContainer,
                    iconTint = MaterialTheme.extendedColors.warmAccent,
                    modifier = Modifier.weight(1f),
                    onClick = { navController.navigate(Routes.ELECTRICITY_FEES) }
                )
                ToolEntryCard(
                    title = stringResource(R.string.yellow_page_title),
                    subtitle = stringResource(R.string.yellow_page_subtitle_short),
                    icon = Icons.Rounded.PhoneAndroid,
                    iconContainer = MaterialTheme.colorScheme.primaryContainer,
                    iconTint = MaterialTheme.colorScheme.onPrimaryContainer,
                    modifier = Modifier.weight(1f),
                    onClick = { navController.navigate(Routes.YELLOW_PAGE) }
                )
            }
        }
    }
}

@Composable
private fun ToolEntryCard(
    title: String,
    subtitle: String,
    icon: ImageVector,
    iconContainer: Color,
    iconTint: Color,
    modifier: Modifier = Modifier,
    onClick: () -> Unit
) {
    SurfaceCard(
        modifier = modifier,
        onClick = onClick,
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 16.dp)
    ) {
        Surface(
            modifier = Modifier.size(38.dp),
            shape = ToolIconShape,
            color = iconContainer,
            tonalElevation = 0.dp,
            shadowElevation = 0.dp
        ) {
            Box(contentAlignment = Alignment.Center) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = iconTint,
                    modifier = Modifier.size(20.dp)
                )
            }
        }
        Spacer(modifier = Modifier.height(12.dp))
        Text(
            text = title,
            style = MaterialTheme.typography.titleSmall,
            color = MaterialTheme.colorScheme.onSurface,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
        Spacer(modifier = Modifier.height(4.dp))
        Text(
            text = subtitle,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis
        )
    }
}
