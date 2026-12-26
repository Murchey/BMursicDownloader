package com.bmursic.bmusicdownloader.ui

import android.graphics.BitmapFactory
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.detectTransformGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Crop
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.FilterQuality
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.bmursic.bmusicdownloader.core.image.CropGeometry
import com.bmursic.bmusicdownloader.core.image.NormalizedCropRect
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlin.math.roundToInt

/** 全屏封面裁剪：视口内即最终输出，拖动平移、双指缩放，并可选择常见宽高比。 */
@Composable
fun CoverCropDialog(
    sourcePath: String,
    sourceLabel: String,
    onDismiss: () -> Unit,
    onConfirm: (NormalizedCropRect) -> Unit,
) {
    var image by remember(sourcePath) { mutableStateOf<ImageBitmap?>(null) }
    var loadError by remember(sourcePath) { mutableStateOf<String?>(null) }
    LaunchedEffect(sourcePath) {
        val decoded = withContext(Dispatchers.IO) { decodeCropPreview(sourcePath) }
        image = decoded?.asImageBitmap()
        loadError = if (decoded == null) "无法加载这张封面图片" else null
    }

    var aspectKey by rememberSaveable(sourcePath) { mutableStateOf("original") }
    var zoom by remember(sourcePath) { mutableFloatStateOf(1f) }
    var offset by remember(sourcePath) { mutableStateOf(Offset.Zero) }
    var viewportSize by remember(sourcePath) { mutableStateOf(IntSize.Zero) }
    val aspectOptions = listOf("original" to "原始", "square" to "1:1", "fourThree" to "4:3", "sixteenNine" to "16:9")
    val bitmap = image

    LaunchedEffect(aspectKey, bitmap) {
        zoom = 1f
        offset = Offset.Zero
    }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false, decorFitsSystemWindows = false),
    ) {
        val colors = MaterialTheme.colorScheme
        Surface(modifier = Modifier.fillMaxSize(), color = colors.surface) {
            Column(
                modifier = Modifier.fillMaxSize().statusBarsPadding().navigationBarsPadding().padding(horizontal = 16.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth().height(64.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    IconButton(onClick = onDismiss) {
                        Icon(Icons.Rounded.Close, contentDescription = "取消裁剪")
                    }
                    Spacer(Modifier.width(4.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text("裁剪封面", style = MaterialTheme.typography.titleLarge, color = colors.onSurface)
                        Text(
                            sourceLabel,
                            style = MaterialTheme.typography.labelSmall,
                            color = colors.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                    Button(
                        onClick = {
                            if (bitmap != null && viewportSize.width > 0 && viewportSize.height > 0) {
                                onConfirm(
                                    CropGeometry.cropRect(
                                        imageWidth = bitmap.width,
                                        imageHeight = bitmap.height,
                                        viewportWidth = viewportSize.width.toFloat(),
                                        viewportHeight = viewportSize.height.toFloat(),
                                        zoom = zoom,
                                        offsetX = offset.x,
                                        offsetY = offset.y,
                                    ),
                                )
                            }
                        },
                        enabled = bitmap != null && viewportSize.width > 0,
                        shape = CircleShape,
                        contentPadding = PaddingValues(horizontal = 20.dp, vertical = 10.dp),
                    ) {
                        Text("完成", style = MaterialTheme.typography.labelLarge)
                    }
                }

                BoxWithConstraints(
                    modifier = Modifier.fillMaxWidth().weight(1f),
                    contentAlignment = Alignment.Center,
                ) {
                    if (bitmap == null) {
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            if (loadError == null) CircularProgressIndicator() else {
                                Icon(Icons.Rounded.Crop, contentDescription = null, tint = colors.onSurfaceVariant, modifier = Modifier.size(42.dp))
                                Spacer(Modifier.height(10.dp))
                                Text(loadError!!, style = MaterialTheme.typography.bodyMedium, color = colors.onSurfaceVariant)
                            }
                        }
                    } else {
                        val sourceAspect = bitmap.width.toFloat() / bitmap.height.toFloat()
                        val aspect = when (aspectKey) {
                            "square" -> 1f
                            "fourThree" -> 4f / 3f
                            "sixteenNine" -> 16f / 9f
                            else -> sourceAspect
                        }
                        val availableWidth = (maxWidth - 12.dp).coerceAtLeast(1.dp)
                        val availableHeight = (maxHeight - 12.dp).coerceAtLeast(1.dp)
                        val viewportWidth = if (availableWidth / aspect <= availableHeight) availableWidth else availableHeight * aspect
                        val viewportHeight = viewportWidth / aspect
                        val density = LocalDensity.current
                        val viewportWidthPx = with(density) { viewportWidth.toPx() }
                        val viewportHeightPx = with(density) { viewportHeight.toPx() }
                        val currentViewport = IntSize(viewportWidthPx.roundToInt(), viewportHeightPx.roundToInt())
                        LaunchedEffect(currentViewport) {
                            viewportSize = currentViewport
                            offset = Offset.Zero
                            zoom = 1f
                        }
                        val baseScale = CropGeometry.baseScale(bitmap.width, bitmap.height, viewportWidthPx, viewportHeightPx)
                        val drawnWidth = bitmap.width * baseScale * zoom
                        val drawnHeight = bitmap.height * baseScale * zoom

                        Box(
                            modifier = Modifier
                                .size(viewportWidth, viewportHeight)
                                .clip(RoundedCornerShape(23.dp))
                                .background(Color(0xFF111713))
                                .pointerInput(bitmap, aspectKey, viewportWidthPx, viewportHeightPx) {
                                    detectTransformGestures { centroid, pan, gestureZoom, _ ->
                                        val oldZoom = zoom
                                        val newZoom = (oldZoom * gestureZoom).coerceIn(1f, 5f)
                                        val relative = Offset(centroid.x - viewportWidthPx / 2f, centroid.y - viewportHeightPx / 2f)
                                        val zoomedOffset = relative - (relative - offset) * (newZoom / oldZoom)
                                        val (x, y) = CropGeometry.clampOffset(
                                            imageWidth = bitmap.width,
                                            imageHeight = bitmap.height,
                                            viewportWidth = viewportWidthPx,
                                            viewportHeight = viewportHeightPx,
                                            zoom = newZoom,
                                            offsetX = zoomedOffset.x + pan.x,
                                            offsetY = zoomedOffset.y + pan.y,
                                        )
                                        zoom = newZoom
                                        offset = Offset(x, y)
                                    }
                                }
                                .border(3.dp, colors.outlineVariant, RoundedCornerShape(23.dp)),
                            contentAlignment = Alignment.Center,
                        ) {
                            Canvas(Modifier.fillMaxSize()) {
                                val left = (size.width / 2f + offset.x - drawnWidth / 2f).roundToInt()
                                val top = (size.height / 2f + offset.y - drawnHeight / 2f).roundToInt()
                                drawImage(
                                    image = bitmap,
                                    dstOffset = IntOffset(left, top),
                                    dstSize = IntSize(drawnWidth.roundToInt().coerceAtLeast(1), drawnHeight.roundToInt().coerceAtLeast(1)),
                                    filterQuality = FilterQuality.High,
                                )
                                val gridColor = Color.White.copy(alpha = 0.42f)
                                val stroke = 1.dp.toPx()
                                for (i in 1..2) {
                                    val x = size.width * i / 3f
                                    val y = size.height * i / 3f
                                    drawLine(gridColor, Offset(x, 0f), Offset(x, size.height), strokeWidth = stroke)
                                    drawLine(gridColor, Offset(0f, y), Offset(size.width, y), strokeWidth = stroke)
                                }
                            }
                        }
                    }
                }

                Column(
                    modifier = Modifier.fillMaxWidth().padding(bottom = 10.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                        aspectOptions.forEach { (key, label) ->
                            val selected = aspectKey == key
                            Surface(
                                onClick = { aspectKey = key },
                                shape = CircleShape,
                                color = if (selected) colors.primaryContainer else colors.surfaceContainerHigh,
                                contentColor = if (selected) colors.onPrimaryContainer else colors.onSurfaceVariant,
                            ) {
                                Text(
                                    label,
                                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                                    style = MaterialTheme.typography.labelMedium,
                                )
                            }
                        }
                    }
                    Spacer(Modifier.height(4.dp))
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(
                            "框内区域就是导出封面；拖动平移，双指缩放",
                            style = MaterialTheme.typography.bodySmall,
                            color = colors.onSurfaceVariant,
                            textAlign = TextAlign.Center,
                            modifier = Modifier.weight(1f, fill = false),
                        )
                        TextButton(onClick = { zoom = 1f; offset = Offset.Zero }) {
                            Text("还原", style = MaterialTheme.typography.labelMedium)
                        }
                    }
                }
            }
        }
    }
}

private fun decodeCropPreview(path: String): android.graphics.Bitmap? {
    val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
    BitmapFactory.decodeFile(path, bounds)
    if (bounds.outWidth <= 0 || bounds.outHeight <= 0) return null
    var sample = 1
    while (maxOf(bounds.outWidth, bounds.outHeight) / (sample * 2) >= 1600) sample *= 2
    val options = BitmapFactory.Options().apply { inSampleSize = sample }
    return BitmapFactory.decodeFile(path, options)
}
