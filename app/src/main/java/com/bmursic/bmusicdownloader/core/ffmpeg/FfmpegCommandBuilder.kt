package com.bmursic.bmusicdownloader.core.ffmpeg

import com.bmursic.bmusicdownloader.core.model.AudioFormat

data class ExportSpec(
    val audioPath: String,
    val coverPath: String?,
    val title: String,
    val artist: String,
    val videoId: String = "",
    val lyrics: String?,
    val format: AudioFormat,
    val outputPath: String,
    val album: String = "BMusicDownloader",
)

/**
 * 生成直接传给 FFmpeg 的参数数组（不含可执行文件名）。
 * 音频重编码、封面作为 attached_pic 写入容器、LRC 作为 lyrics 标签写入。
 * MP3 使用 ID3v2.4，以便转码后追加逐句同步的 SYLT 歌词帧。
 */
object FfmpegCommandBuilder {
    fun build(spec: ExportSpec): List<String> = buildList {
        addAll(listOf("-hide_banner", "-nostdin", "-y", "-i", spec.audioPath))

        var coverInputIndex: Int? = null
        if (!spec.coverPath.isNullOrBlank()) {
            coverInputIndex = nextInputIndex()
            addAll(listOf("-i", spec.coverPath))
        }

        addAll(listOf("-map", "0:a:0"))
        if (coverInputIndex != null) addAll(listOf("-map", "$coverInputIndex:v:0"))

        when (spec.format) {
            AudioFormat.MP3 -> addAll(listOf("-c:a", "libmp3lame", "-b:a", "320k"))
            AudioFormat.M4A -> addAll(listOf("-c:a", "aac", "-b:a", "256k", "-movflags", "+faststart"))
        }
        if (coverInputIndex != null) {
            addAll(listOf("-c:v", "copy", "-disposition:v:0", "attached_pic"))
        }

        // 不复制缓存中可能存在的其它软件写入的元数据；只写下面这组清晰的标签。
        addAll(listOf("-map_metadata", "-1"))
        if (coverInputIndex != null) addAll(listOf("-map_metadata:s:v:0", "-1"))
        addAll(listOf("-map_metadata:s:a:0", "-1"))
        addMetadata("title", spec.title)
        addMetadata("artist", spec.artist)
        addMetadata("album", spec.album)
        if (spec.videoId.isNotBlank()) {
            addMetadata("comment", "Bilibili ${spec.videoId} · 本地缓存导出")
        }
        if (!spec.lyrics.isNullOrBlank()) addMetadata("lyrics", spec.lyrics)

        if (coverInputIndex != null) {
            addAll(listOf("-metadata:s:v:0", "title=Album cover"))
            addAll(listOf("-metadata:s:v:0", "comment=Cover (front)"))
        }
        if (spec.format == AudioFormat.MP3) {
            addAll(listOf("-id3v2_version", "4"))
        }
        addAll(listOf("-f", if (spec.format == AudioFormat.MP3) "mp3" else "ipod", spec.outputPath))
    }

    /** 输入索引只用于内部 map，必要时由调用方在封面和元数据之间扩展。 */
    private fun nextInputIndex(): Int = 1

    private fun MutableList<String>.addMetadata(key: String, value: String) {
        if (value.isNotBlank()) addAll(listOf("-metadata", "$key=$value"))
    }
}
