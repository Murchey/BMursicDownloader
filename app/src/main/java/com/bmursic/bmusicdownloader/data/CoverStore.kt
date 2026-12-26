package com.bmursic.bmusicdownloader.data

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import java.io.File
import java.io.FileOutputStream
import java.util.UUID
import kotlin.math.max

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
        coversDir.mkdirs()
        val target = File(coversDir, "cover_${UUID.randomUUID()}.jpg")
        val ok = runCatching {
            FileOutputStream(target).use { output ->
                scaled.compress(Bitmap.CompressFormat.JPEG, 90, output)
            }
        }.getOrDefault(false)
        if (decoded !== scaled) decoded.recycle()
        scaled.recycle()
        if (!ok || target.length() <= 0L) {
            target.delete()
            throw ImportException("无法保存这张图片，请检查可用存储空间。")
        }
        return target.absolutePath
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

