package com.bmursic.bmusicdownloader.core.scan

import com.bmursic.bmusicdownloader.core.model.SubtitleCue
import com.bmursic.bmusicdownloader.core.model.SubtitleTrack
import org.json.JSONObject
import java.io.File
import kotlin.math.roundToLong

/** 解析新版 B 站缓存中的 *.subtitle JSON（AI 字幕与人工 CC 使用相同的外壳）。 */
object BiliSubtitleParser {
    fun parseFile(file: File): SubtitleTrack? =
        runCatching { parse(file.name, file.readText(Charsets.UTF_8)) }.getOrNull()

    fun parse(fileName: String, raw: String): SubtitleTrack? {
        val root = runCatching { JSONObject(raw) }.getOrNull() ?: return null
        val body = root.optJSONArray("body") ?: return null
        val cues = buildList {
            for (index in 0 until body.length()) {
                val item = body.optJSONObject(index) ?: continue
                val from = item.optDouble("from", Double.NaN)
                val to = item.optDouble("to", Double.NaN)
                if (from.isNaN() || to.isNaN() || from < 0.0 || to < from) continue
                val text = cleanText(item.optString("content"))
                if (text.isBlank()) continue
                val startMs = (from * 1000.0).roundToLong()
                val endMs = (to * 1000.0).roundToLong().coerceAtLeast(startMs + 1L)
                add(SubtitleCue(startMs = startMs, endMs = endMs, text = text))
            }
        }.sortedBy { it.startMs }
        if (cues.isEmpty()) return null

        val languageCode = root.optString("lang")
            .ifBlank { root.optString("lan") }
            .ifBlank { root.optString("language") }
            .ifBlank { "und" }
        val languageLabel = languageLabel(languageCode, root.optString("lan_doc"))
        val type = root.optString("type")
        val isAi = type.contains("ai", ignoreCase = true) || type.contains("auto", ignoreCase = true)
        return SubtitleTrack(
            languageCode = languageCode,
            languageLabel = languageLabel,
            isAi = isAi,
            fileName = fileName,
            cues = cues,
        )
    }

    private fun cleanText(value: String): String =
        value.replace(Regex("\\s+"), " ").trim()

    private fun languageLabel(code: String, documented: String): String {
        if (documented.isNotBlank()) return documented
        val normalized = code.lowercase()
        return when {
            normalized.startsWith("zh") -> "中文"
            normalized.startsWith("en") -> "English"
            normalized.startsWith("ja") -> "日本語"
            normalized.startsWith("ko") -> "한국어"
            normalized == "und" || normalized.isBlank() -> "未标注语言"
            else -> code.uppercase()
        }
    }
}

