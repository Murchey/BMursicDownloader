package com.bmursic.bmusicdownloader.data

import android.net.Uri
import com.bmursic.bmusicdownloader.core.model.CacheTrack

class ImportException(message: String, cause: Throwable? = null) : Exception(message, cause)
class ExportException(message: String, val detail: String? = null, cause: Throwable? = null) : Exception(message, cause)

data class Destination(val uri: Uri, val name: String)

data class ImportedSource(
    val tracks: List<CacheTrack>,
    val displayName: String,
)

enum class CoverChoice { CACHE, CUSTOM, NONE }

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
    val useSubtitles: Boolean = track.subtitles.isNotEmpty(),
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
}

