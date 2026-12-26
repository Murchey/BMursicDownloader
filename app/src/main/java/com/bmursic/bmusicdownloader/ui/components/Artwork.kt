package com.bmursic.bmusicdownloader.ui.components

import android.annotation.SuppressLint
import android.graphics.BitmapFactory
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.MusicNote
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/** 采样解码封面，避免把 2560×1440 的原图整张留在 Compose 的内存里。 */
@Composable
@SuppressLint("ProduceStateDoesNotAssignValue") // This detector misses assignments inside withContext branches.
fun TrackArtwork(
    path: String?,
    modifier: Modifier = Modifier,
    shape: Shape = RoundedCornerShape(22.dp),
    targetPx: Int = 192,
    contentScale: ContentScale = ContentScale.Crop,
) {
    val colors = MaterialTheme.colorScheme
    val image by produceState<ImageBitmap?>(initialValue = null, path, targetPx) {
        value = null
        if (!path.isNullOrBlank()) {
            value = withContext(Dispatchers.IO) {
                decodeSampled(path, targetPx)?.asImageBitmap()
            }
        }
    }
    Box(
        modifier = modifier.clip(shape).background(
            Brush.linearGradient(listOf(colors.primary, colors.tertiary)),
        ),
        contentAlignment = Alignment.Center,
    ) {
        if (image != null) {
            Image(
                bitmap = image!!,
                contentDescription = null,
                contentScale = contentScale,
                modifier = Modifier.fillMaxSize(),
            )
        } else {
            Icon(
                imageVector = Icons.Rounded.MusicNote,
                contentDescription = null,
                tint = colors.onPrimary.copy(alpha = 0.9f),
                modifier = Modifier.fillMaxSize(0.46f),
            )
        }
    }
}

private fun decodeSampled(path: String, targetPx: Int): android.graphics.Bitmap? {
    val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
    BitmapFactory.decodeFile(path, bounds)
    if (bounds.outWidth <= 0 || bounds.outHeight <= 0) return null
    var sample = 1
    while (bounds.outWidth / (sample * 2) >= targetPx || bounds.outHeight / (sample * 2) >= targetPx) {
        sample *= 2
    }
    val options = BitmapFactory.Options().apply {
        inSampleSize = sample
        inPreferredConfig = android.graphics.Bitmap.Config.ARGB_8888
    }
    return BitmapFactory.decodeFile(path, options)
}
