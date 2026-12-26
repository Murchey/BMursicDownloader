package com.bmursic.bmusicdownloader.core.text

import com.bmursic.bmusicdownloader.core.model.SubtitleCue
import com.bmursic.bmusicdownloader.core.model.SubtitleTrack
import java.util.Locale

/** 把字幕 cue 转成带时间戳的 LRC 文本，随后由 FFmpeg 写进音频标签。 */
object LrcFormatter {
    fun format(title: String, artist: String, cues: List<SubtitleCue>): String = buildString {
        if (title.isNotBlank()) appendLine("[ti:${oneLine(title)}]")
        if (artist.isNotBlank()) appendLine("[ar:${oneLine(artist)}]")
        appendLine("[by:BMusicDownloader]")
        cues.sortedBy { it.startMs }.forEach { cue ->
            val text = oneLine(cue.text)
            if (text.isNotBlank()) {
                append('[').append(timestamp(cue.startMs.coerceAtLeast(0L))).append(']')
                appendLine(text)
            }
        }
    }.trimEnd()

    fun format(title: String, artist: String, subtitle: SubtitleTrack): String =
        format(title, artist, subtitle.cues)

    private fun oneLine(value: String): String =
        value.replace(Regex("\\s+"), " ").trim()

    private fun timestamp(totalMs: Long): String {
        val minutes = totalMs / 60_000L
        val seconds = (totalMs % 60_000L) / 1_000L
        val centiseconds = (totalMs % 1_000L) / 10L
        return String.format(Locale.ROOT, "%02d:%02d.%02d", minutes, seconds, centiseconds)
    }
}

