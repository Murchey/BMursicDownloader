package com.bmursic.bmusicdownloader.data

import android.net.Uri
import com.bmursic.bmusicdownloader.core.model.CacheTrack
import com.bmursic.bmusicdownloader.core.model.SubtitleCue

class ImportException(message: String, cause: Throwable? = null) : Exception(message, cause)
class ExportException(message: String, val detail: String? = null, cause: Throwable? = null) : Exception(message, cause)

data class Destination(val uri: Uri, val name: String)

data class ImportedSource(
    val tracks: List<CacheTrack>,
    val displayName: String,
)

enum class CoverChoice { CACHE, CUSTOM, NONE }

enum class LyricsChoice { CACHE, CUSTOM, NONE }

/** 用户导入的 LRC 歌词；实际写入时再按输出格式生成标签。 */
data class LyricDocument(
    val fileName: String,
    val cues: List<SubtitleCue>,
)

sealed interface TrackExportState {
    data object Idle : TrackExportState
    data class Running(val progress: Float?) : TrackExportState
    data class Done(val savedName: String) : TrackExportState
    data class Failed(val message: String, val detail: String? = null) : TrackExportState
    data object Cancelled : TrackExportState
}

/** 用户可编辑的单曲草稿。来源 CacheTrack 不可变，编辑只改导出层字段。 */
data class TrackDraft(
    val track: CacheTrack,
    val outputName: String,
    val selected: Boolean = true,
    val coverChoice: CoverChoice = if (track.coverPath != null) CoverChoice.CACHE else CoverChoice.NONE,
    val customCoverPath: String? = null,
    val lyricsChoice: LyricsChoice = if (track.subtitles.isNotEmpty()) LyricsChoice.CACHE else LyricsChoice.NONE,
    val customLyrics: LyricDocument? = null,
    val exportState: TrackExportState = TrackExportState.Idle,
) {
    val id: String get() = track.id

    fun effectiveCoverPath(embedCover: Boolean): String? {
        if (!embedCover) return null
        return when (coverChoice) {
            CoverChoice.CACHE -> track.coverPath
            CoverChoice.CUSTOM -> customCoverPath
            CoverChoice.NONE -> null
        }
    }

    /** 当前选择的逐句歌词；没有可用歌词或选择不烧录时为 null。 */
    val lyricCues: List<SubtitleCue>?
        get() = when (lyricsChoice) {
            LyricsChoice.CACHE -> track.defaultSubtitle?.cues
            LyricsChoice.CUSTOM -> customLyrics?.cues
            LyricsChoice.NONE -> null
        }?.takeIf { it.isNotEmpty() }

    val lyricBadgeLabel: String?
        get() = when (lyricsChoice) {
            LyricsChoice.CACHE -> track.defaultSubtitle?.let { "${it.languageLabel} · ${it.cues.size} 句" }
            LyricsChoice.CUSTOM -> customLyrics?.takeIf { it.cues.isNotEmpty() }?.let { "LRC · ${it.cues.size} 句" }
            LyricsChoice.NONE -> null
        }

    val lyricLanguageCode: String
        get() = if (lyricsChoice == LyricsChoice.CACHE) track.defaultSubtitle?.languageCode ?: "und" else "und"
}
