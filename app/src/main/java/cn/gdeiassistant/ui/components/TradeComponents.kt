package cn.gdeiassistant.ui.components

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.net.Uri
import android.widget.Toast
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Image
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import cn.gdeiassistant.R
import cn.gdeiassistant.ui.theme.withTabularNumbers
import coil.compose.SubcomposeAsyncImage
import coil.compose.SubcomposeAsyncImageContent

/**
 * Shared mobile design v4 helpers for marketplace and lost-and-found screens:
 * thumbnails, full-bleed detail galleries, dashed photo upload tiles, bottom action bars,
 * and distinct error-with-retry vs no-results empty states.
 */

fun copyTradeContact(
    context: Context,
    label: String,
    value: String,
    copiedMessage: String
) {
    val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager
    if (clipboard != null) {
        clipboard.setPrimaryClip(ClipData.newPlainText(label, value))
    }
    Toast.makeText(context, copiedMessage, Toast.LENGTH_SHORT).show()
}

/**
 * Appends newly picked photo URIs to [existing] without clearing earlier selections,
 * skipping duplicates and enforcing [maxCount].
 */
fun mergeSelectedPhotos(
    existing: List<Uri>,
    added: List<Uri>,
    maxCount: Int = 4
): List<Uri> {
    if (added.isEmpty() || existing.size >= maxCount) return existing
    val remaining = maxCount - existing.size
    val uniqueAdded = added.distinct().filterNot { it in existing }.take(remaining)
    return if (uniqueAdded.isEmpty()) existing else existing + uniqueAdded
}

@Composable
fun TradeLoadingPane(modifier: Modifier = Modifier) {
    SurfaceCard(modifier = modifier.fillMaxWidth()) {
        ShimmerBox(modifier = Modifier.fillMaxWidth(0.45f), height = 22.dp)
        Spacer(modifier = Modifier.height(12.dp))
        ShimmerBox(modifier = Modifier.fillMaxWidth(), height = 16.dp)
        Spacer(modifier = Modifier.height(10.dp))
        ShimmerBox(modifier = Modifier.fillMaxWidth(0.82f), height = 16.dp)
        Spacer(modifier = Modifier.height(10.dp))
        ShimmerBox(modifier = Modifier.fillMaxWidth(0.6f), height = 16.dp)
    }
}

@Composable
fun TradeErrorState(
    message: String?,
    retryLabel: String,
    onRetry: () -> Unit,
    icon: ImageVector,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier
            .fillMaxWidth()
            .padding(vertical = 8.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(220.dp)
        ) {
            EmptyState(
                icon = icon,
                category = EmptyCategory.LoadError,
                message = stringResource(R.string.load_failed),
                supporting = message?.takeIf { it.isNotBlank() },
                modifier = Modifier.fillMaxSize()
            )
        }
        GhostButton(
            text = retryLabel,
            onClick = onRetry,
            borderColor = MaterialTheme.colorScheme.primary,
            contentColor = MaterialTheme.colorScheme.primary
        )
    }
}

/** Compact failure row shown above content that is already on screen, with a retry action. */
@Composable
fun TradeRetryBanner(
    message: String?,
    retryLabel: String,
    onRetry: () -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(12.dp),
        color = MaterialTheme.colorScheme.errorContainer
    ) {
        Row(
            modifier = Modifier.padding(start = 14.dp, end = 4.dp, top = 4.dp, bottom = 4.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = message?.takeIf { it.isNotBlank() } ?: stringResource(R.string.load_failed),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onErrorContainer,
                modifier = Modifier.weight(1f)
            )
            TextButton(onClick = onRetry) {
                Text(text = retryLabel)
            }
        }
    }
}

@Composable
fun TradeNoResultsState(
    message: String,
    clearLabel: String,
    onClear: () -> Unit,
    icon: ImageVector,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier
            .fillMaxWidth()
            .padding(vertical = 8.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(220.dp)
        ) {
            EmptyState(
                icon = icon,
                category = EmptyCategory.NoResults,
                message = message,
                modifier = Modifier.fillMaxSize()
            )
        }
        GhostButton(
            text = clearLabel,
            onClick = onClear,
            borderColor = MaterialTheme.colorScheme.primary,
            contentColor = MaterialTheme.colorScheme.primary
        )
    }
}

@Composable
fun TradeThumbnailBox(
    imageModel: Any?,
    contentDescription: String?,
    modifier: Modifier = Modifier,
    width: Dp = 64.dp,
    height: Dp = 64.dp,
    shape: RoundedCornerShape = LingnanTagShape
) {
    Box(
        modifier = modifier
            .size(width = width, height = height)
            .clip(shape)
            .background(MaterialTheme.colorScheme.surface),
        contentAlignment = Alignment.Center
    ) {
        if (imageModel == null) {
            Icon(
                imageVector = Icons.Rounded.Image,
                contentDescription = contentDescription,
                tint = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.55f),
                modifier = Modifier.size(22.dp)
            )
        } else {
            SubcomposeAsyncImage(
                model = imageModel,
                contentDescription = contentDescription,
                modifier = Modifier.fillMaxSize(),
                contentScale = ContentScale.Crop,
                loading = {
                    Icon(
                        imageVector = Icons.Rounded.Image,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.45f),
                        modifier = Modifier.size(22.dp)
                    )
                },
                error = {
                    Icon(
                        imageVector = Icons.Rounded.Image,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.55f),
                        modifier = Modifier.size(22.dp)
                    )
                },
                success = { SubcomposeAsyncImageContent() }
            )
        }
    }
}

@Composable
fun TradeHeroImageGallery(
    imageUrls: List<String>,
    contentDescription: String,
    onImageClick: (String) -> Unit,
    modifier: Modifier = Modifier,
    height: Dp = 280.dp
) {
    if (imageUrls.isEmpty()) {
        Box(
            modifier = modifier
                .fillMaxWidth()
                .height(200.dp)
                .background(MaterialTheme.colorScheme.surface),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = Icons.Rounded.Image,
                contentDescription = contentDescription,
                tint = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.5f),
                modifier = Modifier.size(34.dp)
            )
        }
        return
    }

    if (imageUrls.size == 1) {
        val url = imageUrls.first()
        TradeHeroImageTile(
            url = url,
            badgeText = "1 / 1",
            contentDescription = contentDescription,
            onClick = { onImageClick(url) },
            modifier = modifier
                .fillMaxWidth()
                .height(height)
        )
    } else {
        BoxWithConstraints(modifier = modifier.fillMaxWidth()) {
            val tileWidth = (maxWidth - 28.dp).coerceAtLeast(240.dp)
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                imageUrls.forEachIndexed { index, url ->
                    TradeHeroImageTile(
                        url = url,
                        badgeText = "${index + 1} / ${imageUrls.size}",
                        contentDescription = stringResource(
                            R.string.native_media_image_position,
                            index + 1,
                            imageUrls.size
                        ),
                        onClick = { onImageClick(url) },
                        modifier = Modifier
                            .width(tileWidth)
                            .height(height)
                    )
                }
            }
        }
    }
}

@Composable
private fun TradeHeroImageTile(
    url: String,
    badgeText: String,
    contentDescription: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Box(
        modifier = modifier
            .background(MaterialTheme.colorScheme.surface)
            .clickable(role = Role.Button, onClick = onClick)
    ) {
        SubcomposeAsyncImage(
            model = url,
            contentDescription = contentDescription,
            modifier = Modifier.fillMaxSize(),
            contentScale = ContentScale.Crop,
            loading = {
                Box(
                    modifier = Modifier.fillMaxSize(),
                    contentAlignment = Alignment.Center
                ) {
                    CircularProgressIndicator(
                        modifier = Modifier.size(24.dp),
                        strokeWidth = 2.dp
                    )
                }
            },
            error = {
                Box(
                    modifier = Modifier.fillMaxSize(),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Image,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.55f),
                        modifier = Modifier.size(32.dp)
                    )
                }
            },
            success = { SubcomposeAsyncImageContent() }
        )
        Surface(
            modifier = Modifier
                .align(Alignment.BottomEnd)
                .padding(12.dp),
            shape = LingnanPillShape,
            color = MaterialTheme.colorScheme.scrim.copy(alpha = 0.55f),
            contentColor = MaterialTheme.colorScheme.onPrimary
        ) {
            Text(
                text = badgeText,
                modifier = Modifier.padding(horizontal = 10.dp, vertical = 3.dp),
                style = MaterialTheme.typography.labelSmall.withTabularNumbers(),
                color = MaterialTheme.colorScheme.onPrimary
            )
        }
    }
}

@Composable
fun TradeImagePreviewDialog(
    imageUrl: String?,
    contentDescription: String,
    onDismiss: () -> Unit
) {
    val url = imageUrl ?: return
    AlertDialog(
        onDismissRequest = onDismiss,
        confirmButton = {
            TextButton(onClick = onDismiss) {
                Text(text = stringResource(android.R.string.ok))
            }
        },
        text = {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(340.dp)
                    .clip(LingnanFieldShape)
                    .background(MaterialTheme.colorScheme.surface),
                contentAlignment = Alignment.Center
            ) {
                SubcomposeAsyncImage(
                    model = url,
                    contentDescription = contentDescription,
                    modifier = Modifier.fillMaxSize(),
                    contentScale = ContentScale.Fit,
                    loading = {
                        CircularProgressIndicator(
                            modifier = Modifier.size(24.dp),
                            strokeWidth = 2.dp
                        )
                    },
                    error = {
                        Icon(
                            imageVector = Icons.Rounded.Image,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(32.dp)
                        )
                    },
                    success = { SubcomposeAsyncImageContent() }
                )
            }
        }
    )
}

@Composable
fun TradeDetailBottomBar(
    copyLabel: String,
    primaryLabel: String,
    copyEnabled: Boolean,
    onCopy: () -> Unit,
    onPrimary: () -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        modifier = modifier.fillMaxWidth(),
        color = MaterialTheme.colorScheme.background,
        tonalElevation = 0.dp,
        shadowElevation = 0.dp
    ) {
        Column(modifier = Modifier.fillMaxWidth()) {
            HorizontalDivider(
                thickness = 1.dp,
                color = MaterialTheme.colorScheme.outlineVariant
            )
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .navigationBarsPadding()
                    .padding(horizontal = 20.dp, vertical = 12.dp),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                GhostButton(
                    text = copyLabel,
                    onClick = onCopy,
                    enabled = copyEnabled,
                    borderColor = MaterialTheme.colorScheme.primary,
                    contentColor = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.weight(1f)
                )
                TintButton(
                    text = primaryLabel,
                    onClick = onPrimary,
                    modifier = Modifier.weight(2f)
                )
            }
        }
    }
}

@Composable
fun TradePhotoUploadTile(
    onClick: () -> Unit,
    enabled: Boolean,
    contentDescription: String,
    modifier: Modifier = Modifier
) {
    val dashColor = MaterialTheme.colorScheme.outlineVariant
    Box(
        modifier = modifier
            .size(80.dp)
            .clip(LingnanFieldShape)
            .clickable(enabled = enabled, role = Role.Button, onClick = onClick),
        contentAlignment = Alignment.Center
    ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val strokePx = 1.5.dp.toPx()
            val radiusPx = 12.dp.toPx()
            drawRoundRect(
                color = dashColor,
                cornerRadius = CornerRadius(radiusPx, radiusPx),
                style = Stroke(
                    width = strokePx,
                    pathEffect = PathEffect.dashPathEffect(floatArrayOf(12f, 8f), 0f)
                )
            )
        }
        Icon(
            imageVector = Icons.Rounded.Add,
            contentDescription = contentDescription,
            tint = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.size(24.dp)
        )
    }
}

@Composable
fun TradeSelectedPhotoStrip(
    uris: List<Uri>,
    maxCount: Int,
    enabled: Boolean,
    addContentDescription: String,
    removeContentDescription: String,
    onAddClick: () -> Unit,
    onRemove: (Uri) -> Unit,
    modifier: Modifier = Modifier
) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .horizontalScroll(rememberScrollState()),
        horizontalArrangement = Arrangement.spacedBy(10.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        uris.forEach { uri ->
            Box(modifier = Modifier.size(80.dp)) {
                TradeThumbnailBox(
                    imageModel = uri,
                    contentDescription = uri.lastPathSegment,
                    width = 80.dp,
                    height = 80.dp,
                    shape = LingnanFieldShape
                )
                Surface(
                    onClick = { onRemove(uri) },
                    enabled = enabled,
                    modifier = Modifier
                        .align(Alignment.TopEnd)
                        .padding(4.dp)
                        .size(22.dp),
                    shape = CircleShape,
                    color = MaterialTheme.colorScheme.scrim.copy(alpha = 0.65f),
                    contentColor = MaterialTheme.colorScheme.onPrimary
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            imageVector = Icons.Rounded.Close,
                            contentDescription = removeContentDescription,
                            tint = MaterialTheme.colorScheme.onPrimary,
                            modifier = Modifier.size(14.dp)
                        )
                    }
                }
            }
        }
        if (uris.size < maxCount) {
            TradePhotoUploadTile(
                onClick = onAddClick,
                enabled = enabled,
                contentDescription = addContentDescription
            )
        }
    }
}
