package com.bmursic.bmusicdownloader.core.image

import kotlin.math.max

/** 归一化到源图宽高（0..1）的裁剪区域。 */
data class NormalizedCropRect(
    val left: Float,
    val top: Float,
    val right: Float,
    val bottom: Float,
) {
    init {
        require(left in 0f..1f && top in 0f..1f && right in 0f..1f && bottom in 0f..1f) { "裁剪区域必须在 0..1 内" }
        require(right > left && bottom > top) { "裁剪区域宽高必须大于 0" }
    }

    val width: Float get() = right - left
    val height: Float get() = bottom - top
}

/**
 * 裁剪视图的纯数学：图片以 cover 方式填满裁剪框，再允许平移和放大。
 * 这里把视口中心 + 偏移 + 缩放映射回源图上的归一化矩形，供 Bitmap 裁剪与单元测试使用。
 */
object CropGeometry {
    fun baseScale(imageWidth: Int, imageHeight: Int, viewportWidth: Float, viewportHeight: Float): Float {
        require(imageWidth > 0 && imageHeight > 0 && viewportWidth > 0f && viewportHeight > 0f) { "图片与视口尺寸必须大于 0" }
        return max(viewportWidth / imageWidth, viewportHeight / imageHeight)
    }

    /** 保证平移后图片仍完整覆盖视口，不露出空白。 */
    fun clampOffset(
        imageWidth: Int,
        imageHeight: Int,
        viewportWidth: Float,
        viewportHeight: Float,
        zoom: Float,
        offsetX: Float,
        offsetY: Float,
    ): Pair<Float, Float> {
        val scale = baseScale(imageWidth, imageHeight, viewportWidth, viewportHeight) * zoom.coerceAtLeast(1f)
        val maxOffsetX = max(0f, (imageWidth * scale - viewportWidth) / 2f)
        val maxOffsetY = max(0f, (imageHeight * scale - viewportHeight) / 2f)
        return offsetX.coerceIn(-maxOffsetX, maxOffsetX) to offsetY.coerceIn(-maxOffsetY, maxOffsetY)
    }

    fun cropRect(
        imageWidth: Int,
        imageHeight: Int,
        viewportWidth: Float,
        viewportHeight: Float,
        zoom: Float,
        offsetX: Float,
        offsetY: Float,
    ): NormalizedCropRect {
        val scale = baseScale(imageWidth, imageHeight, viewportWidth, viewportHeight) * zoom.coerceAtLeast(1f)
        val (safeX, safeY) = clampOffset(imageWidth, imageHeight, viewportWidth, viewportHeight, zoom, offsetX, offsetY)
        val left = (imageWidth / 2f - (viewportWidth / 2f + safeX) / scale) / imageWidth
        val top = (imageHeight / 2f - (viewportHeight / 2f + safeY) / scale) / imageHeight
        return NormalizedCropRect(
            left = left.coerceIn(0f, 1f),
            top = top.coerceIn(0f, 1f),
            right = (left + viewportWidth / scale / imageWidth).coerceIn(0f, 1f),
            bottom = (top + viewportHeight / scale / imageHeight).coerceIn(0f, 1f),
        )
    }
}

