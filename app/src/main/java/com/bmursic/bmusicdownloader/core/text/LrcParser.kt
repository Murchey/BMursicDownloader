package com.bmursic.bmusicdownloader.core.text

import com.bmursic.bmusicdownloader.core.model.SubtitleCue
import java.nio.ByteBuffer
import java.nio.charset.CharacterCodingException
import java.nio.charset.Charset
import java.nio.charset.CodingErrorAction

/** 读取用户选择的 .lrc 歌词文件（支持 LRC 的常用时间戳、偏移量与中英文编码）。 */
object LrcParser {
    private val timeTag = Regex("\\[(\\d{1,3}):(\\d{1,2})(?:[.:](\\d{1,3}))?\\]")
    private val offsetTag = Regex("\\[offset\\s*:\\s*([+-]?\\d+)\\]", RegexOption.IGNORE_CASE)

    fun parse(raw: String): List<SubtitleCue> {
        val normalized = raw.removePrefix("\uFEFF").replace("\r\n", "\n").replace('\r', '\n')
        val offsetMs = offsetTag.find(normalized)?.groupValues?.get(1)?.toLongOrNull()
            ?.coerceIn(-600_000L, 600_000L) ?: 0L
        val byTime = linkedMapOf<Long, MutableList<String>>()

        normalized.lineSequence().forEach { line ->
            val matches = timeTag.findAll(line).toList()
            if (matches.isEmpty()) return@forEach
            val text = timeTag.replace(line, "").replace(Regex("\\s+"), " ").trim()
            if (text.isBlank()) return@forEach
            matches.forEach { match ->
                val minutes = match.groupValues[1].toLongOrNull() ?: return@forEach
                val seconds = match.groupValues[2].toLongOrNull() ?: return@forEach
                if (seconds > 59L) return@forEach
                val fraction = match.groupValues[3]
                val fractionMs = when (fraction.length) {
                    1 -> (fraction.toLongOrNull() ?: 0L) * 100L
                    2 -> (fraction.toLongOrNull() ?: 0L) * 10L
                    3 -> fraction.toLongOrNull() ?: 0L
                    else -> 0L
                }
                val startMs = (minutes * 60_000L + seconds * 1_000L + fractionMs + offsetMs).coerceAtLeast(0L)
                byTime.getOrPut(startMs) { mutableListOf() }.add(text)
            }
        }

        val starts = byTime.keys.sorted()
        return starts.mapIndexed { index, startMs ->
            val nextStart = starts.getOrNull(index + 1)
            SubtitleCue(
                startMs = startMs,
                endMs = (nextStart ?: (startMs + 10_000L)).coerceAtLeast(startMs + 1L),
                text = byTime.getValue(startMs).distinct().joinToString(" / "),
            )
        }
    }

    /** 先按 BOM；没有 BOM 时严格尝试 UTF-8，失败再回退到 GB18030（常见中文歌词编码）。 */
    fun decode(bytes: ByteArray): String {
        if (bytes.size >= 3 && bytes[0] == 0xEF.toByte() && bytes[1] == 0xBB.toByte() && bytes[2] == 0xBF.toByte()) {
            return String(bytes, 3, bytes.size - 3, Charsets.UTF_8)
        }
        if (bytes.size >= 2 && bytes[0] == 0xFF.toByte() && bytes[1] == 0xFE.toByte()) {
            return String(bytes, 2, bytes.size - 2, Charsets.UTF_16LE)
        }
        if (bytes.size >= 2 && bytes[0] == 0xFE.toByte() && bytes[1] == 0xFF.toByte()) {
            return String(bytes, 2, bytes.size - 2, Charsets.UTF_16BE)
        }
        return try {
            val decoder = Charsets.UTF_8.newDecoder()
                .onMalformedInput(CodingErrorAction.REPORT)
                .onUnmappableCharacter(CodingErrorAction.REPORT)
            decoder.decode(ByteBuffer.wrap(bytes)).toString()
        } catch (_: CharacterCodingException) {
            String(bytes, Charset.forName("GB18030"))
        }
    }
}

