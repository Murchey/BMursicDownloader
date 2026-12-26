package com.bmursic.bmusicdownloader.data

import android.content.Context
import android.content.Intent
import android.net.Uri
import androidx.documentfile.provider.DocumentFile
import com.bmursic.bmusicdownloader.core.model.AudioFormat
import com.bmursic.bmusicdownloader.core.text.OutputNaming
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File

/** 记住用户选定的保存目录，并把转码完成的临时文件安全地发布过去。 */
class DestinationStore(private val context: Context) {
    private val preferences = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    fun restore(): Destination? {
        val rawUri = preferences.getString(KEY_URI, null) ?: return null
        val uri = runCatching { Uri.parse(rawUri) }.getOrNull() ?: return null
        val tree = DocumentFile.fromTreeUri(context, uri) ?: return null
        val usable = runCatching { tree.exists() && tree.isDirectory && tree.canWrite() }.getOrDefault(false)
        if (!usable) {
            preferences.edit().remove(KEY_URI).remove(KEY_NAME).apply()
            return null
        }
        val name = runCatching { tree.name }.getOrNull()?.takeIf { it.isNotBlank() }
            ?: preferences.getString(KEY_NAME, null)
            ?: "已选目录"
        return Destination(uri, name)
    }

    fun remember(uri: Uri): Destination {
        val flags = Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_GRANT_WRITE_URI_PERMISSION
        runCatching { context.contentResolver.takePersistableUriPermission(uri, flags) }
        val tree = DocumentFile.fromTreeUri(context, uri)
            ?: throw ImportException("无法打开所选保存目录，请重新选择。")
        val exists = runCatching { tree.exists() && tree.isDirectory }.getOrDefault(false)
        if (!exists) throw ImportException("所选保存目录已不存在，请重新选择。")
        if (!runCatching { tree.canWrite() }.getOrDefault(false)) {
            throw ImportException("没有写入该目录的权限，请选择其他目录（例如「下载」或「音乐」）。")
        }
        val name = tree.name?.takeIf { it.isNotBlank() } ?: "已选目录"
        preferences.edit().putString(KEY_URI, uri.toString()).putString(KEY_NAME, name).apply()
        return Destination(uri, name)
    }

    /**
     * 先写转码临时文件，成功后才在目标目录创建文档并拷贝。若目录已有同名文件则使用「name (2)」。
     * 返回提供程序实际保存的文件名，避免某些文件管理器的额外重命名造成界面与磁盘不一致。
     */
    suspend fun publish(
        destination: Destination,
        transcodedFile: File,
        desiredBaseName: String,
        format: AudioFormat,
    ): String = withContext(Dispatchers.IO) {
        val tree = DocumentFile.fromTreeUri(context, destination.uri)
            ?: throw ExportException("保存目录已不可用，请重新选择。")
        if (!runCatching { tree.exists() && tree.isDirectory && tree.canWrite() }.getOrDefault(false)) {
            throw ExportException("保存目录权限已失效，请重新选择保存目录。")
        }
        val existing = try {
            tree.listFiles().mapNotNull { it.name }.toSet()
        } catch (error: Exception) {
            throw ExportException("无法读取保存目录，请重新选择。", cause = error)
        }
        val uniqueName = OutputNaming.uniqueFileName(desiredBaseName, format, existing)
        val document = try {
            tree.createFile(format.mimeType, uniqueName)
        } catch (error: Exception) {
            throw ExportException("无法创建输出文件：${error.message ?: "目录不可写"}", cause = error)
        } ?: throw ExportException("无法在所选目录中创建文件，请换一个目录。")
        try {
            val output = context.contentResolver.openOutputStream(document.uri, "w")
                ?: throw ExportException("无法写入输出文件，请检查目录权限和剩余空间。")
            output.use { target ->
                transcodedFile.inputStream().buffered(BUFFER_SIZE).use { source ->
                    source.copyTo(target, BUFFER_SIZE)
                }
                target.flush()
            }
            if (document.length() <= 0L) throw ExportException("写入后的文件为空，可能存储空间不足。")
            document.name ?: uniqueName
        } catch (error: Throwable) {
            runCatching { document.delete() }
            if (error is ExportException) throw error
            throw ExportException("写入保存目录失败：${error.message ?: "权限或存储空间不足"}", cause = error)
        }
    }

    private companion object {
        const val PREFS_NAME = "bmusicdownloader_destination"
        const val KEY_URI = "tree_uri"
        const val KEY_NAME = "tree_name"
        const val BUFFER_SIZE = 128 * 1024
    }
}

