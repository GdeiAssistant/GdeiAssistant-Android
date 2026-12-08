package cn.gdeiassistant.ui.profile

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.SubcomposeAsyncImage
import coil.compose.SubcomposeAsyncImageContent

@Composable
internal fun ProfileAvatar(
    imageModel: Any?,
    fallbackLabel: String,
    size: Dp,
    modifier: Modifier = Modifier
) {
    val resolvedLabel = fallbackLabel.trim().firstOrNull()?.uppercase() ?: "G"
    Box(
        modifier = modifier
            .size(size)
            .clip(CircleShape)
            .background(MaterialTheme.colorScheme.primaryContainer),
        contentAlignment = Alignment.Center
    ) {
        if (imageModel == null) {
            ProfileAvatarFallback(label = resolvedLabel, size = size)
        } else {
            SubcomposeAsyncImage(
                model = imageModel,
                contentDescription = null,
                modifier = Modifier.fillMaxSize(),
                contentScale = ContentScale.Crop,
                loading = { ProfileAvatarFallback(label = resolvedLabel, size = size) },
                error = { ProfileAvatarFallback(label = resolvedLabel, size = size) },
                success = { SubcomposeAsyncImageContent() }
            )
        }
    }
}

@Composable
private fun ProfileAvatarFallback(label: String, size: Dp) {
    val fontSize = when {
        size <= 36.dp -> 14.sp
        size <= 48.dp -> 18.sp
        size <= 72.dp -> 24.sp
        else -> 34.sp
    }
    Text(
        text = label,
        style = MaterialTheme.typography.headlineMedium.copy(
            fontFamily = FontFamily.Serif,
            fontSize = fontSize,
            fontWeight = FontWeight.SemiBold
        ),
        color = MaterialTheme.colorScheme.onPrimaryContainer
    )
}
