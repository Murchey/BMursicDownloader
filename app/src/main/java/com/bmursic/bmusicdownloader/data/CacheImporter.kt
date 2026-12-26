package com.bmursic.bmusicdownloader.data

import android.content.Context
import android.net.Uri
import android.provider.OpenableColumns
import androidx.documentfile.provider.DocumentFile
import com.bmursic.bmusicdownloader.core.scan.BiliCacheReader
import com.bmursic.bmusicdownloader.core.scan.CacheFileSelection
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withContext
import java.io.BufferedInputStream
import java.io.BufferedOutputStream
import java.io.File
import java.io.FileOutputStream
import java.util.UUID
import java.util.zip.ZipEntry
import java.util.zip.ZipFile

/**
 * 把用户通过 SAF 选择的目录或 ZIP 复制到应用私有暂存区，再交给只读扫描器。
 * 只复制解析需要的文件：entry.json / 音频 / cover / *.subtitle，跳过视频与弹幕。
 */
class CacheImporter(private val context: Context) {
    private val importsRoot = File(context.filesDir, "imports")

    suspend fun importDirectory(uri: Uri): ImportedSource = withContext(Dispatchers.IO) {
        val tree = DocumentFile.fromTreeUri(context, uri)
            ?: throw ImportException("无法打开所选目录，请重新选择。")
        if (!tree.isDirectory) throw ImportException("所选内容不是目录。")
        val sessionDir = newSessionDir()
        try {
            val limits = Limits()
            copyDirectory(tree, sessionDir, depth = 0, limits = limits)
            val tracks = BiliCacheReader.scan(sessionDir)
            if (tracks.isEmpty()) {
                throw ImportException("没有找到可用的 B 站缓存音频。目录里需要 B 站的 entry.json、audio.m4s（或 audio.blv）等文件。")
            }
            ImportedSource(tracks = tracks, displayName = safeDisplayName(tree.name, "缓存目录"))
        } catch (error: Throwable) {
            sessionDir.deleteRecursively()
            if (error is ImportException) throw error
            if (error is kotlinx.coroutines.CancellationException) throw error
            throw ImportException("读取目录失败：${friendlyMessage(error)}", error)
        }
    }

    suspend fun importZip(uri: Uri): ImportedSource = withContext(Dispatchers.IO) {
        val sessionDir = newSessionDir()
        val archive = File(sessionDir, "source.zip")
        val extractDir = File(sessionDir, "extracted").apply { mkdirs() }
        try {
            copyUriToFile(uri, archive, Limits.MAX_ARCHIVE_BYTES, currentCoroutineContext())
            val displayName = queryDisplayName(uri) ?: "缓存压缩包"
            val limits = Limits()
            var files = 0
            ZipFile(archive, Charsets.UTF_8).use { zip ->
                val entries = zip.entries()
                while (entries.hasMoreElements()) {
                    currentCoroutineContext().ensureActive()
                    val entry = entries.nextElement()
                    if (entry.isDirectory) continue
                    files++
                    if (files > Limits.MAX_VISITED_FILES) throw ImportException("压缩包内文件过多，已停止读取。")
                    if (!CacheFileSelection.shouldKeepPath(entry.name)) continue
                    val target = safeZipTarget(extractDir, entry.name) ?: throw ImportException("压缩包包含不安全的路径，已停止读取。")
                    target.parentFile?.mkdirs()
                    zip.getInputStream(entry).use { input ->
                        BufferedOutputStream(FileOutputStream(target), BUFFER_SIZE).use { output ->
                            val copied = copyWithLimit(input, output, Limits.MAX_TOTAL_BYTES - limits.totalBytes)
                            limits.totalBytes += copied
                            limits.fileCount++
                            if (limits.fileCount > Limits.MAX_COPIED_FILES || limits.totalBytes > Limits.MAX_TOTAL_BYTES) {
                                throw ImportException("压缩包解压后过大（上限 4 GB），已停止读取。")
                            }
                        }
                    }
                }
            }
            archive.delete()
            val tracks = BiliCacheReader.scan(extractDir)
            if (tracks.isEmpty()) {
                throw ImportException("压缩包里没有找到可用的 B 站缓存音频。请确认它包含 entry.json 与 audio.m4s（或 audio.blv）等文件。")
            }
            ImportedSource(tracks = tracks, displayName = safeDisplayName(displayName, "缓存压缩包"))
        } catch (error: Throwable) {
            sessionDir.deleteRecursively()
            if (error is ImportException) throw error
            if (error is kotlinx.coroutines.CancellationException) throw error
            throw ImportException("读取压缩包失败：${friendlyMessage(error)}", error)
        }
    }

    /** 清理上次进程留下的暂存内容；本次会话的草稿都引用本次创建的暂存目录。 */
    fun cleanupStaleSessions() {
        val old = importsRoot.listFiles()?.toList().orEmpty()
        old.forEach { runCatching { it.deleteRecursively() } }
    }

    private fun newSessionDir(): File {
        importsRoot.mkdirs()
        val dir = File(importsRoot, UUID.randomUUID().toString())
        if (!dir.mkdirs()) throw ImportException("无法创建本地暂存目录，请检查可用存储空间。")
        return dir
    }

    private suspend fun copyDirectory(source: DocumentFile, target: File, depth: Int, limits: Limits) {
        currentCoroutineContext().ensureActive()
        if (depth > Limits.MAX_DIRECTORY_DEPTH) return
        val children = try { source.listFiles() } catch (error: SecurityException) {
            throw ImportException("没有读取该目录的权限，请重新选择目录。", error)
        }
        for (child in children) {
            currentCoroutineContext().ensureActive()
            val name = child.name ?: continue
            if (name == "." || name == ".." || name.contains('/') || name.contains('\\')) continue
            if (child.isDirectory) {
                val dir = File(target, name)
                if (!dir.exists() && !dir.mkdirs()) throw ImportException("无法创建本地暂存目录，请检查可用存储空间。")
                if (depth < Limits.MAX_DIRECTORY_DEPTH) copyDirectory(child, dir, depth + 1, limits)
            } else if (child.isFile && CacheFileSelection.shouldKeepPath(name)) {
                limits.fileCount++
                if (limits.fileCount > Limits.MAX_COPIED_FILES) throw ImportException("缓存目录内文件过多，已停止读取。")
                val destination = File(target, name)
                val remaining = Limits.MAX_TOTAL_BYTES - limits.totalBytes
                if (remaining <= 0L) throw ImportException("缓存内容超过 4 GB，已停止读取。")
                val copied = copyDocument(child, destination, remaining)
                limits.totalBytes += copied
            }
        }
    }

    private fun copyDocument(source: DocumentFile, target: File, maxBytes: Long): Long {
        val input = try { context.contentResolver.openInputStream(source.uri) } catch (_: Exception) { null }
            ?: throw ImportException("无法读取文件：${source.name ?: "未知文件"}\n请确认所选目录仍可访问。")
        input.use { raw ->
            BufferedInputStream(raw, BUFFER_SIZE).use { buffered ->
                BufferedOutputStream(FileOutputStream(target), BUFFER_SIZE).use { output ->
                    return copyWithLimit(buffered, output, maxBytes)
                }
            }
        }
    }

    private fun copyUriToFile(uri: Uri, target: File, maxBytes: Long, coroutineContext: kotlin.coroutines.CoroutineContext): Long {
        val input = context.contentResolver.openInputStream(uri)
            ?: throw ImportException("无法打开所选压缩包，请重新选择。")
        input.use { raw ->
            BufferedInputStream(raw, BUFFER_SIZE).use { buffered ->
                BufferedOutputStream(FileOutputStream(target), BUFFER_SIZE).use { output ->
                    var total = 0L
                    val buffer = ByteArray(BUFFER_SIZE)
                    while (true) {
                        coroutineContext.ensureActive()
                        val read = buffered.read(buffer)
                        if (read < 0) break
                        total += read
                        if (total > maxBytes) throw ImportException("压缩包超过 2 GB，已停止读取。")
                        output.write(buffer, 0, read)
                    }
                    return total
                }
            }
        }
    }

    private fun copyWithLimit(raw: java.io.InputStream, output: java.io.OutputStream, maxBytes: Long): Long {
        val buffer = ByteArray(BUFFER_SIZE)
        var total = 0L
        while (true) {
            val read = raw.read(buffer)
            if (read < 0) break
            total += read
            if (total > maxBytes) throw ImportException("缓存内容超过 4 GB，已停止读取。")
            output.write(buffer, 0, read)
        }
        return total
    }

    private fun queryDisplayName(uri: Uri): String? {
        return try {
            context.contentResolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)?.use { cursor ->
                if (cursor.moveToFirst()) cursor.getString(0) else null
            }
        } catch (_: Exception) { null }
    }

    private fun safeDisplayName(value: String?, fallback: String): String =
        value?.trim()?.takeIf { it.isNotEmpty() } ?: fallback

    private fun friendlyMessage(error: Throwable): String =
        error.message?.lineSequence()?.firstOrNull()?.take(140)?.ifBlank { "未知错误" } ?: "未知错误"

    private fun safeZipTarget(root: File, entryName: String): File? {
        val normalized = entryName.replace('\\', '/')
        if (normalized.startsWith("/") || normalized.split('/').any { it == ".." }) return null
        val target = File(root, normalized)
        val rootPath = root.canonicalPath + File.separator
        return target.takeIf { it.canonicalPath.startsWith(rootPath) }
    }

    private data class Limits(
        var totalBytes: Long = 0L,
        var fileCount: Int = 0,
    ) {
        companion object {
            const val MAX_ARCHIVE_BYTES = 2L * 1024 * 1024 * 1024
            const val MAX_TOTAL_BYTES = 4L * 1024 * 1024 * 1024
            const val MAX_COPIED_FILES = 8_000
            const val MAX_VISITED_FILES = 25_000
            const val MAX_DIRECTORY_DEPTH = 14
        }
    }

    private companion object {
        const val BUFFER_SIZE = 128 * 1024
    }
}
