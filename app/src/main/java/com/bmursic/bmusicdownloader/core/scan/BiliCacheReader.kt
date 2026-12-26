package com.bmursic.bmusicdownloader.core.scan

import com.bmursic.bmusicdownloader.core.model.CacheTrack
import com.bmursic.bmusicdownloader.core.model.SubtitleTrack
import org.json.JSONObject
import java.io.File
import java.util.Locale

/**
 * 只读扫描缓存目录。支持新版 DASH 缓存：entry.json、<画质>/audio.m4s、cover 图片与 subtitles 目录下的 .subtitle 文件。
 * 也会在缺少 entry.json 时，尝试把目录里的 audio.* 当作单曲导入。
 */
object BiliCacheReader {
    private const val MAX_SCAN_DEPTH = 14
    private const val MAX_SCAN_FILES = 12_000
    private val audioExtensions = setOf("m4s", "aac", "m4a", "mp3", "flv", "blv", "ogg", "opus")
    private val coverExtensions = setOf("jpg", "jpeg", "png")

    fun scan(root: File): List<CacheTrack> {
        if (!root.exists() || !root.isDirectory) return emptyList()
        val entries = mutableListOf<File>()
        var visited = 0
        root.walkTopDown()
            .maxDepth(MAX_SCAN_DEPTH)
            .onEnter { dir ->
                visited++
                if (visited > MAX_SCAN_FILES) return@onEnter false
                val isEntry = File(dir, "entry.json").isFile
                if (isEntry) entries += dir
                !isEntry
            }
            .forEach { /* onEnter 已收集 */ }

        val fromEntries = entries
            .sortedBy { it.invariantSeparatorsPath }
            .mapNotNull { dir -> runCatching { parseEntry(dir) }.getOrNull() }
        // 只要发现过 entry.json，就按缓存条目处理；损坏的缓存不应被误当成普通音频目录。
        if (entries.isNotEmpty()) return fromEntries.distinctBy { it.id }

        // 对没有 entry.json 的纯音频文件夹给出一个温和的回退，而不是静默失败。
        val fallbackDirs = mutableListOf<File>()
        visited = 0
        root.walkTopDown()
            .maxDepth(MAX_SCAN_DEPTH)
            .onEnter { dir ->
                visited++
                if (visited > MAX_SCAN_FILES) return@onEnter false
                if (findDirectAudio(dir) != null) fallbackDirs += dir
                true
            }
            .forEach { }
        return fallbackDirs.distinctBy { it.absolutePath }.mapNotNull { fallbackTrack(it) }.distinctBy { it.id }
    }

    internal fun parseEntry(entryDir: File): CacheTrack? {
        val entryFile = File(entryDir, "entry.json")
        if (!entryFile.isFile) return null
        val entry = runCatching { JSONObject(entryFile.readText(Charsets.UTF_8)) }.getOrNull() ?: return null
        val page = entry.optJSONObject("page_data") ?: JSONObject()
        val audio = findAudio(entryDir) ?: return null
        val title = firstNonBlank(entry.optString("title"), page.optString("part"), entryDir.name)
        val partTitle = page.optString("part").trim()
        val uploader = firstNonBlank(entry.optString("owner_name"), entry.optString("owner", ""))
        val avid = entry.optLong("avid", 0L)
        val cid = page.optLong("cid", 0L)
        val bvid = entry.optString("bvid").trim()
        val videoId = when {
            bvid.isNotBlank() -> bvid
            avid > 0L -> "av$avid"
            else -> ""
        }
        val id = when {
            cid > 0L && avid > 0L -> "av${avid}_c$cid"
            cid > 0L -> "c$cid"
            else -> "path_" + entryDir.absolutePath.hashCode().toUInt().toString(16)
        }
        val durationMs = entry.optLong("total_time_milli", 0L)
            .takeIf { it > 0L }
            ?: (page.optDouble("duration", 0.0) * 1000.0).toLong().coerceAtLeast(0L)

        return CacheTrack(
            id = id,
            title = title,
            partTitle = partTitle,
            uploader = uploader,
            audioPath = audio.absolutePath,
            coverPath = findCover(entryDir)?.absolutePath,
            subtitles = findSubtitles(entryDir),
            durationMs = durationMs,
            videoId = videoId,
        )
    }

    private fun fallbackTrack(dir: File): CacheTrack? {
        val audio = findDirectAudio(dir) ?: return null
        val title = dir.name.ifBlank { audio.nameWithoutExtension }
        return CacheTrack(
            id = "path_" + audio.absolutePath.hashCode().toUInt().toString(16),
            title = title,
            partTitle = "",
            uploader = "",
            audioPath = audio.absolutePath,
            coverPath = findCover(dir)?.absolutePath,
            subtitles = findSubtitles(dir),
            durationMs = 0L,
            videoId = "",
        )
    }

    private fun findAudio(entryDir: File): File? {
        val directNames = listOf("audio.m4s", "audio.aac", "audio.m4a", "audio.mp3", "audio.flv", "audio.blv", "audio.opus")
        directNames.forEach { name -> File(entryDir, name).takeIf { it.isFile }?.let { return it } }

        val files = entryDir.walkTopDown().maxDepth(4)
            .filter { it.isFile && it.length() > 0L }
            .take(400)
            .toList()
        val byName = files.firstOrNull { it.name.equals("audio.m4s", true) }
            ?: files.firstOrNull { it.name.startsWith("audio.", true) && it.extension.lowercase() in audioExtensions }
        if (byName != null) return byName

        // 老缓存的音频分片有时是 1.blv / *.flv；只在没有明确的视频文件时猜测，并优先排除 video.json。
        return files.firstOrNull { candidate ->
            candidate.extension.lowercase() in audioExtensions &&
                !candidate.name.startsWith("video", true) &&
                candidate.parentFile?.name?.lowercase() != "subtitles"
        }
    }

    /** 无 entry.json 的回退只查看当前目录，避免把祖先目录也识别成重复曲目。 */
    private fun findDirectAudio(dir: File): File? {
        val files = dir.listFiles()?.filter { it.isFile && it.length() > 0L } ?: return null
        return files.firstOrNull { it.name.equals("audio.m4s", true) }
            ?: files.firstOrNull { it.name.startsWith("audio.", true) && it.extension.lowercase() in audioExtensions }
            ?: files.firstOrNull { file ->
                file.extension.lowercase() in audioExtensions && !file.name.startsWith("video", true)
            }
    }

    private fun findCover(entryDir: File): File? {
        val direct = listOf("cover.jpg", "cover.jpeg", "cover.png")
            .map { File(entryDir, it) }
            .firstOrNull { it.isFile }
        if (direct != null) return direct
        return entryDir.listFiles()?.firstOrNull { file ->
            file.isFile && file.nameWithoutExtension.equals("cover", ignoreCase = true) &&
                file.extension.lowercase() in coverExtensions
        }
    }

    private fun findSubtitles(entryDir: File): List<SubtitleTrack> {
        val subsDir = File(entryDir, "subtitles")
        val files = buildList {
            if (subsDir.isDirectory) {
                addAll(subsDir.walkTopDown().maxDepth(3).filter { it.isFile && it.extension.equals("subtitle", true) }.toList())
            }
            // 某些导出工具会把字幕文件放在条目根目录。
            entryDir.listFiles()?.filter { it.isFile && it.extension.equals("subtitle", true) }?.let(::addAll)
        }.distinctBy { it.absolutePath }
        return files.mapNotNull { BiliSubtitleParser.parseFile(it) }
            .sortedWith(
                compareBy<SubtitleTrack> { it.isAi }
                    .thenBy { !it.languageCode.lowercase(Locale.ROOT).startsWith("zh") }
                    .thenBy { it.fileName },
            )
    }

    private fun firstNonBlank(vararg values: String): String =
        values.firstOrNull { it.isNotBlank() }?.trim().orEmpty()
}
