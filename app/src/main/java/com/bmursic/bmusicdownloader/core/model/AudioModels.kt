package com.bmursic.bmusicdownloader.core.model

/** 可导出的音频容器。码率与文件后缀都集中在这里，界面和命令构建器共用。 */
enum class AudioFormat(
    val extension: String,
    val label: String,
    val detail: String,
    val mimeType: String,
) {
    MP3("mp3", "MP3", "320 kbps", "audio/mpeg"),
    M4A("m4a", "M4A", "AAC 256 kbps", "audio/mp4"),
}

data class SubtitleCue(
    val startMs: Long,
    val endMs: Long,
    val text: String,
)

data class SubtitleTrack(
    val languageCode: String,
    val languageLabel: String,
    val isAi: Boolean,
    val fileName: String,
    val cues: List<SubtitleCue>,
) {
    val label: String
        get() = listOf(languageLabel, if (isAi) "AI 字幕" else "字幕").joinToString(" · ")
}

/** 从一份缓存中解析出的只读来源信息。 */
data class CacheTrack(
    val id: String,
    val title: String,
    val partTitle: String,
    val uploader: String,
    val audioPath: String,
    val coverPath: String?,
    val subtitles: List<SubtitleTrack>,
    val durationMs: Long,
    val videoId: String,
) {
    /** 多 P 缓存中，分 P 名与总标题不同时一起显示；相同则只显示一次。 */
    val displayTitle: String
        get() = if (partTitle.isNotBlank() && partTitle != title) "$title · $partTitle" else title

    val durationLabel: String
        get() {
            if (durationMs <= 0L) return "时长未知"
            val totalSeconds = durationMs / 1000
            val hours = totalSeconds / 3600
            val minutes = (totalSeconds % 3600) / 60
            val seconds = totalSeconds % 60
            return if (hours > 0) "%d:%02d:%02d".format(hours, minutes, seconds)
            else "%d:%02d".format(minutes, seconds)
        }

    val defaultSubtitle: SubtitleTrack?
        get() = subtitles.firstOrNull()
}

