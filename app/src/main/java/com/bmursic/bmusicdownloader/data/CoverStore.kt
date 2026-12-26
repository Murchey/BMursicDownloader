package com.bmursic.bmusicdownloader.data

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import com.bmursic.bmusicdownloader.core.image.NormalizedCropRect
import java.io.File
import java.io.FileOutputStream
import java.util.UUID
import kotlin.math.max
import kotlin.math.roundToInt

/** 把用户自定义封面统一成大小适中的 JPEG；FFmpegKit 的音频构建和 M4A covr 都能可靠读取。 */
class CoverStore(private val context: Context) {
    private val coversDir = File(context.filesDir, "custom_covers")

    fun import(uri: Uri): String {
        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        context.contentResolver.openInputStream(uri)?.use { input ->
            BitmapFactory.decodeStream(input, null, bounds)
        } ?: throw ImportException("无法打开所选图片，请重新选择。")
        if (bounds.outWidth <= 0 || bounds.outHeight <= 0) throw ImportException("无法识别这张图片，请选择 JPG、PNG 或 WebP 图片。")

        val options = BitmapFactory.Options().apply {
            inSampleSize = sampleSizeFor(bounds.outWidth, bounds.outHeight, MAX_SIDE * 2)
        }
        val decoded = context.contentResolver.openInputStream(uri)?.use { input ->
            BitmapFactory.decodeStream(input, null, options)
        } ?: throw ImportException("无法解码这张图片，请换一张图片。")

        val scaled = scaleDown(decoded, MAX_SIDE)
        val result = runCatching { writeJpeg(scaled) }
        if (decoded !== scaled) decoded.recycle()
        scaled.recycle()
        return result.getOrElse { error ->
            if (error is ImportException) throw error
            throw ImportException("无法保存这张图片，请检查可用存储空间。", error)
        }
    }

    /** 从缓存封面或自定义图片中按归一化区域裁剪，并统一保存为 JPEG。 */
    fun cropCover(sourcePath: String, crop: NormalizedCropRect): String {
        val sourceFile = File(sourcePath)
        if (!sourceFile.isFile) throw ImportException("找不到待裁剪的封面图片。")
        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        BitmapFactory.decodeFile(sourcePath, bounds)
        if (bounds.outWidth <= 0 || bounds.outHeight <= 0) throw ImportException("无法读取这张封面图片。")
        val options = BitmapFactory.Options().apply {
            inSampleSize = sampleSizeFor(bounds.outWidth, bounds.outHeight, MAX_SIDE * 2)
        }
        val decoded = BitmapFactory.decodeFile(sourcePath, options)
            ?: throw ImportException("无法解码这张封面图片，请换一张图片。")
        val left = (crop.left * decoded.width).roundToInt().coerceIn(0, decoded.width - 1)
        val top = (crop.top * decoded.height).roundToInt().coerceIn(0, decoded.height - 1)
        val right = (crop.right * decoded.width).roundToInt().coerceIn(left + 1, decoded.width)
        val bottom = (crop.bottom * decoded.height).roundToInt().coerceIn(top + 1, decoded.height)
        val cropped = if (left == 0 && top == 0 && right == decoded.width && bottom == decoded.height) {
            decoded
        } else {
            Bitmap.createBitmap(decoded, left, top, right - left, bottom - top)
        }
        val scaled = scaleDown(cropped, MAX_SIDE)
        val result = runCatching { writeJpeg(scaled) }
        if (scaled !== cropped) scaled.recycle()
        if (cropped !== decoded) cropped.recycle()
        decoded.recycle()
        return result.getOrElse { error ->
            if (error is ImportException) throw error
            throw ImportException("无法保存裁剪后的封面，请检查可用存储空间。", error)
        }
    }

    fun delete(path: String?) {
        if (path.isNullOrBlank()) return
        val file = File(path)
        if (file.parentFile?.canonicalFile == coversDir.canonicalFile) runCatching { file.delete() }
    }

    fun cleanupAll() {
        coversDir.listFiles()?.forEach { runCatching { it.delete() } }
    }

    private fun sampleSizeFor(width: Int, height: Int, target: Int): Int {
        var sample = 1
        while (max(width / sample, height / sample) > target * 2) sample *= 2
        return sample
    }

    private fun writeJpeg(bitmap: Bitmap): String {
        coversDir.mkdirs()
        val target = File(coversDir, "cover_${UUID.randomUUID()}.jpg")
        val ok = runCatching {
            FileOutputStream(target).use { output ->
                bitmap.compress(Bitmap.CompressFormat.JPEG, 90, output)
            }
        }.getOrDefault(false)
        if (!ok || target.length() <= 0L) {
            target.delete()
            throw ImportException("无法保存这张图片，请检查可用存储空间。")
        }
        return target.absolutePath
    }

    private fun scaleDown(source: Bitmap, maxSide: Int): Bitmap {
        val longest = max(source.width, source.height)
        if (longest <= maxSide) return source
        val ratio = maxSide.toFloat() / longest.toFloat()
        val width = (source.width * ratio).toInt().coerceAtLeast(1)
        val height = (source.height * ratio).toInt().coerceAtLeast(1)
        return Bitmap.createScaledBitmap(source, width, height, true)
    }

    private companion object {
        const val MAX_SIDE = 1600
    }
}
