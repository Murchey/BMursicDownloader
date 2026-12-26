package com.bmursic.bmusicdownloader.ui.components

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.unit.dp
import kotlin.math.PI
import kotlin.math.sin

private val HeroForest = Color(0xFF0B3D30)
private val HeroGreen = Color(0xFF1D614C)
private val HeroSage = Color(0xFF397F66)
private val HeroButter = Color(0xFFFFD78C)

/** 首页顶部的有机曲线：一段深松石渐变从顶部流下来，底部是缓慢起伏的波浪。 */
@Composable
fun HeroCurveBackdrop(modifier: Modifier = Modifier) {
    Canvas(modifier) {
        val width = size.width
        val height = size.height
        val curve = Path().apply {
            moveTo(0f, 0f)
            lineTo(width, 0f)
            lineTo(width, height * 0.80f)
            cubicTo(width * 0.86f, height * 0.95f, width * 0.73f, height * 0.80f, width * 0.55f, height * 0.88f)
            cubicTo(width * 0.38f, height * 0.96f, width * 0.20f, height * 0.83f, width * 0.08f, height * 0.89f)
            cubicTo(width * 0.04f, height * 0.91f, width * 0.01f, height * 0.91f, 0f, height * 0.90f)
            close()
        }
        drawPath(
            path = curve,
            brush = Brush.linearGradient(
                colors = listOf(HeroForest, HeroGreen, HeroSage),
                start = Offset(0f, 0f),
                end = Offset(width, height),
            ),
        )
        clipPath(curve) {
            drawCircle(
                color = HeroButter.copy(alpha = 0.13f),
                radius = width * 0.47f,
                center = Offset(width * 0.98f, height * 0.12f),
            )
            drawCircle(
                color = Color.White.copy(alpha = 0.055f),
                radius = width * 0.31f,
                center = Offset(width * 0.06f, height * 0.82f),
            )
            // A broad, quiet ribbon that echoes Google's expressive curved shapes.
            val ribbon = Path().apply {
                moveTo(width * 0.58f, height * 0.09f)
                cubicTo(width * 0.78f, height * 0.11f, width * 0.96f, height * 0.28f, width * 0.95f, height * 0.48f)
                cubicTo(width * 0.94f, height * 0.65f, width * 0.77f, height * 0.72f, width * 0.57f, height * 0.65f)
            }
            drawPath(
                path = ribbon,
                color = HeroButter.copy(alpha = 0.22f),
                style = Stroke(width = 2.2.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round),
            )
            // Three sound-wave arcs peeking in from the right edge.
            val center = Offset(width * 0.90f, height * 0.26f)
            for (index in 0..2) {
                val radius = width * (0.105f + index * 0.05f)
                drawArc(
                    color = HeroButter.copy(alpha = 0.50f - index * 0.11f),
                    startAngle = -74f,
                    sweepAngle = 148f,
                    useCenter = false,
                    topLeft = Offset(center.x - radius, center.y - radius),
                    size = Size(radius * 2f, radius * 2f),
                    style = Stroke(
                        width = (2.8f - index * 0.45f).dp.toPx(),
                        cap = StrokeCap.Round,
                    ),
                )
            }
            // Small confetti-like beats (kept sparse and translucent).
            drawCircle(color = HeroButter.copy(alpha = 0.72f), radius = 3.2.dp.toPx(), center = Offset(width * 0.72f, height * 0.61f))
            drawCircle(color = Color.White.copy(alpha = 0.45f), radius = 1.8.dp.toPx(), center = Offset(width * 0.61f, height * 0.68f))
            drawCircle(color = HeroButter.copy(alpha = 0.35f), radius = 2.3.dp.toPx(), center = Offset(width * 0.06f, height * 0.38f))
        }
    }
}

/**
 * Material 3 Expressive 风格的波浪进度。
 * progress 为 null 时显示流动的不定进度；否则左侧填充到 progress，并持续缓慢起伏。
 */
@Composable
fun WavyProgressIndicator(
    progress: Float?,
    modifier: Modifier = Modifier,
    color: Color = MaterialTheme.colorScheme.primary,
    trackColor: Color = MaterialTheme.colorScheme.primaryContainer,
) {
    val colors = MaterialTheme.colorScheme
    val resolvedColor = if (color == MaterialTheme.colorScheme.primary) colors.primary else color
    val resolvedTrack = if (trackColor == MaterialTheme.colorScheme.primaryContainer) colors.primaryContainer else trackColor
    val transition = rememberInfiniteTransition(label = "wavy-progress-phase")
    val phase by transition.animateFloat(
        initialValue = 0f,
        targetValue = (2f * PI).toFloat(),
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 1500, easing = LinearEasing),
            repeatMode = RepeatMode.Restart,
        ),
        label = "wavy-progress-angle",
    )
    val target = (progress ?: 0.72f).coerceIn(0f, 1f)
    val animated by animateFloatAsState(targetValue = target, animationSpec = tween(320), label = "wavy-progress-value")

    Canvas(modifier) {
        val height = size.height
        val width = size.width
        val radius = height / 2f
        val centerY = height / 2f
        drawRoundRect(
            color = resolvedTrack,
            topLeft = Offset(0f, centerY - radius * 0.42f),
            size = Size(width, radius * 0.84f),
            cornerRadius = CornerRadius(radius * 0.42f, radius * 0.42f),
        )
        if (width <= 0f) return@Canvas

        val amplitude = radius * 0.38f
        val wave = Path()
        val step = 2.dp.toPx().coerceAtLeast(1f)
        var x = 0f
        while (x <= width + step) {
            val y = centerY + sin(x / (radius * 2.65f) + phase) * amplitude
            if (x == 0f) wave.moveTo(x, y) else wave.lineTo(x, y)
            x += step
        }
        val fraction = if (progress == null) 1f else animated
        val stroke = Stroke(width = radius * 1.18f, cap = StrokeCap.Round, join = StrokeJoin.Round)
        if (fraction > 0f) {
            clipRect(left = 0f, top = 0f, right = width * fraction, bottom = height) {
                drawPath(path = wave, color = resolvedColor, style = stroke)
            }
        }
        if (progress == null) {
            // A soft glint travels across the wave while work is indeterminate.
            val sweep = (phase / (2f * PI).toFloat()) % 1f
            val glintStart = sweep * width * 1.2f - width * 0.25f
            val left = glintStart.coerceAtLeast(0f)
            val right = (glintStart + width * 0.22f).coerceAtMost(width)
            if (right > left) {
                clipRect(left = left, top = 0f, right = right, bottom = height) {
                    drawPath(path = wave, color = Color.White.copy(alpha = 0.40f), style = stroke)
                }
            }
        }
    }
}

/** 列表为空时的插图：一张歪着的唱片从柔软的有机色块里露出来。 */
@Composable
fun EmptyArtwork(modifier: Modifier = Modifier) {
    val colors = MaterialTheme.colorScheme
    Canvas(modifier) {
        val width = size.width
        val height = size.height
        val blob = Path().apply {
            moveTo(width * 0.18f, height * 0.60f)
            cubicTo(width * 0.12f, height * 0.28f, width * 0.38f, height * 0.11f, width * 0.60f, height * 0.17f)
            cubicTo(width * 0.86f, height * 0.13f, width * 0.95f, height * 0.37f, width * 0.87f, height * 0.57f)
            cubicTo(width * 0.82f, height * 0.82f, width * 0.54f, height * 0.92f, width * 0.32f, height * 0.80f)
            close()
        }
        drawPath(blob, colors.primaryContainer.copy(alpha = 0.82f))

        val discCenter = Offset(width * 0.46f, height * 0.49f)
        drawCircle(color = colors.onSurface.copy(alpha = 0.10f), radius = height * 0.27f, center = discCenter + Offset(0f, height * 0.025f))
        drawCircle(color = colors.primary, radius = height * 0.255f, center = discCenter)
        drawCircle(color = colors.primaryContainer, radius = height * 0.172f, center = discCenter)
        drawCircle(color = colors.primary, radius = height * 0.115f, center = discCenter)
        // Grooves
        for (factor in listOf(0.72f, 0.62f)) {
            drawCircle(
                color = colors.onPrimary.copy(alpha = 0.20f),
                radius = height * 0.255f * factor,
                center = discCenter,
                style = Stroke(width = 1.dp.toPx()),
            )
        }
        drawCircle(color = colors.secondary, radius = height * 0.041f, center = discCenter)

        // Sound arcs on the right.
        val arcCenter = Offset(width * 0.72f, height * 0.44f)
        for (index in 0..2) {
            val radius = height * (0.16f + index * 0.058f)
            drawArc(
                color = colors.secondary.copy(alpha = 0.85f - index * 0.18f),
                startAngle = -56f,
                sweepAngle = 112f,
                useCenter = false,
                topLeft = Offset(arcCenter.x - radius, arcCenter.y - radius),
                size = Size(radius * 2f, radius * 2f),
                style = Stroke(width = 2.8.dp.toPx(), cap = StrokeCap.Round),
            )
        }
        // Wavy ribbon underneath.
        val ribbon = Path().apply {
            moveTo(width * 0.17f, height * 0.80f)
            cubicTo(width * 0.32f, height * 0.89f, width * 0.47f, height * 0.81f, width * 0.61f, height * 0.83f)
            cubicTo(width * 0.73f, height * 0.85f, width * 0.82f, height * 0.78f, width * 0.92f, height * 0.82f)
        }
        drawPath(
            path = ribbon,
            color = colors.tertiary,
            style = Stroke(width = 3.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round),
        )
        drawCircle(color = colors.secondary.copy(alpha = 0.75f), radius = 4.dp.toPx(), center = Offset(width * 0.16f, height * 0.30f))
        drawCircle(color = colors.tertiary.copy(alpha = 0.45f), radius = 2.4.dp.toPx(), center = Offset(width * 0.86f, height * 0.67f))
    }
}
