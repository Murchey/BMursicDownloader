package com.bmursic.bmusicdownloader.ui

import android.app.Application
import android.net.Uri
import android.provider.OpenableColumns
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.bmursic.bmusicdownloader.core.ffmpeg.ExportSpec
import com.bmursic.bmusicdownloader.core.ffmpeg.FfmpegCommandBuilder
import com.bmursic.bmusicdownloader.core.image.NormalizedCropRect
import com.bmursic.bmusicdownloader.core.lyrics.Id3SyltWriter
import com.bmursic.bmusicdownloader.core.model.AudioFormat
import com.bmursic.bmusicdownloader.core.text.LrcFormatter
import com.bmursic.bmusicdownloader.core.text.LrcParser
import com.bmursic.bmusicdownloader.core.text.OutputNaming
import com.bmursic.bmusicdownloader.data.CacheImporter
import com.bmursic.bmusicdownloader.data.CoverChoice
import com.bmursic.bmusicdownloader.data.CoverStore
import com.bmursic.bmusicdownloader.data.Destination
import com.bmursic.bmusicdownloader.data.DestinationStore
import com.bmursic.bmusicdownloader.data.ExportException
import com.bmursic.bmusicdownloader.data.FfmpegExporter
import com.bmursic.bmusicdownloader.data.ImportException
import com.bmursic.bmusicdownloader.data.ImportedSource
import com.bmursic.bmusicdownloader.data.LyricDocument
import com.bmursic.bmusicdownloader.data.LyricsChoice
import com.bmursic.bmusicdownloader.data.TrackDraft
import com.bmursic.bmusicdownloader.data.TrackExportState
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.ByteArrayOutputStream
import java.io.File
import java.util.UUID
import java.util.concurrent.atomic.AtomicLong

sealed interface ImportUiState {
    data object Idle : ImportUiState
    data class Working(val label: String) : ImportUiState
    data class Failure(val message: String) : ImportUiState
}

sealed interface ExportRunState {
    data object Idle : ExportRunState
    data class Running(
        val total: Int,
        val completed: Int,
        val currentProgress: Float?,
        val currentId: String?,
    ) : ExportRunState

    data class Finished(
        val exported: Int,
        val failed: Int,
        val cancelled: Boolean,
        val destinationName: String,
        val savedNames: List<String>,
    ) : ExportRunState
}

data class UiNotice(val id: Long, val text: String)

data class BMusicDownloaderUiState(
    val tracks: List<TrackDraft> = emptyList(),
    val format: AudioFormat = AudioFormat.MP3,
    val destination: Destination? = null,
    val embedCover: Boolean = true,
    val embedLyrics: Boolean = true,
    val importState: ImportUiState = ImportUiState.Idle,
    val exportRun: ExportRunState = ExportRunState.Idle,
    val sourceNames: List<String> = emptyList(),
    val notice: UiNotice? = null,
) {
    val selectedCount: Int get() = tracks.count { it.selected }
    val isExporting: Boolean get() = exportRun is ExportRunState.Running
    val isImporting: Boolean get() = importState is ImportUiState.Working
    val canStartExport: Boolean get() = selectedCount > 0 && destination != null && !isExporting && !isImporting
}

class BMusicDownloaderViewModel(application: Application) : AndroidViewModel(application) {
    private val importer = CacheImporter(application)
    private val destinationStore = DestinationStore(application)
    private val coverStore = CoverStore(application)
    private val exporter = FfmpegExporter()
    private val noticeIds = AtomicLong(0L)
    private var exportJob: Job? = null

    private val _uiState = MutableStateFlow(
        BMusicDownloaderUiState(destination = destinationStore.restore()),
    )
    val uiState: StateFlow<BMusicDownloaderUiState> = _uiState.asStateFlow()

    // 先等上次进程遗留的暂存清理结束，再允许导入或导入封面，避免清理和正在使用的文件相撞。
    private val cleanupJob: Job = viewModelScope.launch(Dispatchers.IO) {
        runCatching { importer.cleanupStaleSessions() }
        runCatching { coverStore.cleanupAll() }
    }

    fun importDirectory(uri: Uri) = launchImport("正在复制并解析缓存目录…") {
        importer.importDirectory(uri)
    }

    fun importZip(uri: Uri) = launchImport("正在解压并解析 ZIP 压缩包…") {
        importer.importZip(uri)
    }

    private fun launchImport(label: String, block: suspend () -> ImportedSource) {
        val state = _uiState.value
        if (state.isExporting || state.isImporting) return
        viewModelScope.launch {
            cleanupJob.join()
            _uiState.update { it.copy(importState = ImportUiState.Working(label)) }
            try {
                val source = block()
                var added = 0
                var duplicate = 0
                _uiState.update { current ->
                    val knownIds = current.tracks.mapTo(HashSet()) { it.id }
                    val fresh = source.tracks.filter { it.id !in knownIds }.map { track ->
                        TrackDraft(
                            track = track,
                            outputName = OutputNaming.initialBaseName(track.displayTitle),
                        )
                    }
                    added = fresh.size
                    duplicate = source.tracks.size - fresh.size
                    val message = when {
                        added > 0 && duplicate > 0 -> "已加入 $added 首，另有 $duplicate 首已在列表中"
                        added > 0 -> "已识别 $added 首缓存音频"
                        else -> "这 $duplicate 首缓存已经在列表中"
                    }
                    current.copy(
                        tracks = current.tracks + fresh,
                        sourceNames = if (fresh.isEmpty()) current.sourceNames else current.sourceNames + source.displayName,
                        importState = ImportUiState.Idle,
                        exportRun = if (fresh.isEmpty()) current.exportRun else ExportRunState.Idle,
                        notice = newNotice(message),
                    )
                }
            } catch (cancelled: CancellationException) {
                _uiState.update { it.copy(importState = ImportUiState.Idle) }
                throw cancelled
            } catch (error: ImportException) {
                _uiState.update {
                    it.copy(importState = ImportUiState.Failure(error.message ?: "导入失败，请换一个缓存来源。"))
                }
            } catch (error: Throwable) {
                _uiState.update {
                    it.copy(importState = ImportUiState.Failure("导入失败：${error.message ?: "未知错误"}"))
                }
            }
        }
    }

    fun dismissImportFailure() {
        _uiState.update { state ->
            if (state.importState is ImportUiState.Failure) state.copy(importState = ImportUiState.Idle) else state
        }
    }

    fun chooseDestination(uri: Uri) {
        if (_uiState.value.isExporting) return
        viewModelScope.launch {
            try {
                val destination = withContext(Dispatchers.IO) { destinationStore.remember(uri) }
                _uiState.update { state ->
                    state.copy(
                        destination = destination,
                        tracks = state.tracks.map { it.copy(exportState = TrackExportState.Idle) },
                        exportRun = ExportRunState.Idle,
                    )
                }
            } catch (error: ImportException) {
                _uiState.update { it.copy(notice = newNotice(error.message ?: "无法使用该保存目录")) }
            } catch (error: Throwable) {
                _uiState.update { it.copy(notice = newNotice("无法使用该保存目录：${error.message ?: "未知错误"}")) }
            }
        }
    }

    fun setFormat(format: AudioFormat) {
        val state = _uiState.value
        if (state.isExporting || state.format == format) return
        _uiState.update { it.copy(format = format, tracks = it.tracks.resetExportStates(), exportRun = ExportRunState.Idle) }
    }

    fun setEmbedCover(enabled: Boolean) {
        val state = _uiState.value
        if (state.isExporting || state.embedCover == enabled) return
        _uiState.update { it.copy(embedCover = enabled, tracks = it.tracks.resetExportStates(), exportRun = ExportRunState.Idle) }
    }

    fun setEmbedLyrics(enabled: Boolean) {
        val state = _uiState.value
        if (state.isExporting || state.embedLyrics == enabled) return
        _uiState.update { it.copy(embedLyrics = enabled, tracks = it.tracks.resetExportStates(), exportRun = ExportRunState.Idle) }
    }

    fun updateDraft(updated: TrackDraft) {
        if (_uiState.value.isExporting) return
        if (OutputNaming.validate(updated.outputName) != null) return
        val oldFiles = mutableListOf<String>()
        _uiState.update { state ->
            val old = state.tracks.firstOrNull { it.id == updated.id } ?: return@update state
            if (old.customCoverPath != updated.customCoverPath) old.customCoverPath?.let(oldFiles::add)
            if (old.cacheCoverCropPath != updated.cacheCoverCropPath) old.cacheCoverCropPath?.let(oldFiles::add)
            state.copy(
                tracks = state.tracks.map { draft ->
                    if (draft.id == updated.id) updated.copy(exportState = TrackExportState.Idle) else draft
                },
                exportRun = ExportRunState.Idle,
            )
        }
        oldFiles.forEach { coverStore.delete(it) }
    }

    fun importCustomCover(trackId: String, uri: Uri) {
        if (_uiState.value.isExporting) return
        viewModelScope.launch {
            cleanupJob.join()
            try {
                val newPath = withContext(Dispatchers.IO) { coverStore.import(uri) }
                var oldCustomCover: String? = null
                _uiState.update { state ->
                    val existing = state.tracks.firstOrNull { it.id == trackId } ?: return@update state
                    if (existing.customCoverPath != null && existing.customCoverPath != newPath) {
                        oldCustomCover = existing.customCoverPath
                    }
                    state.copy(
                        tracks = state.tracks.map { draft ->
                            if (draft.id == trackId) {
                                draft.copy(
                                    customCoverPath = newPath,
                                    coverChoice = CoverChoice.CUSTOM,
                                    exportState = TrackExportState.Idle,
                                )
                            } else draft
                        },
                        exportRun = ExportRunState.Idle,
                        notice = newNotice("已更换自定义封面"),
                    )
                }
                oldCustomCover?.let { coverStore.delete(it) }
            } catch (error: ImportException) {
                _uiState.update { it.copy(notice = newNotice(error.message ?: "无法读取这张图片")) }
            } catch (error: Throwable) {
                _uiState.update { it.copy(notice = newNotice("无法读取这张图片：${error.message ?: "未知错误"}")) }
            }
        }
    }

    /** 对缓存原图或当前自定义封面按视口裁剪；结果保存在应用私有封面目录，并在导出时使用。 */
    fun cropCover(trackId: String, source: CoverChoice, crop: NormalizedCropRect) {
        if (_uiState.value.isExporting) return
        if (source == CoverChoice.NONE) return
        viewModelScope.launch {
            cleanupJob.join()
            try {
                val newPath = withContext(Dispatchers.IO) {
                    val draft = _uiState.value.tracks.firstOrNull { it.id == trackId }
                        ?: throw ImportException("曲目已不在列表中。")
                    val sourcePath = when (source) {
                        CoverChoice.CACHE -> draft.track.coverPath
                        CoverChoice.CUSTOM -> draft.customCoverPath
                        CoverChoice.NONE -> null
                    } ?: throw ImportException("当前没有可裁剪的封面。")
                    coverStore.cropCover(sourcePath, crop)
                }
                var oldPath: String? = null
                _uiState.update { state ->
                    val existing = state.tracks.firstOrNull { it.id == trackId } ?: return@update state
                    if (source == CoverChoice.CACHE) {
                        if (existing.cacheCoverCropPath != null && existing.cacheCoverCropPath != newPath) oldPath = existing.cacheCoverCropPath
                    } else if (existing.customCoverPath != null && existing.customCoverPath != newPath) {
                        oldPath = existing.customCoverPath
                    }
                    state.copy(
                        tracks = state.tracks.replaceTrack(trackId) { draft ->
                            if (source == CoverChoice.CACHE) {
                                draft.copy(cacheCoverCropPath = newPath, coverChoice = CoverChoice.CACHE, exportState = TrackExportState.Idle)
                            } else {
                                draft.copy(customCoverPath = newPath, coverChoice = CoverChoice.CUSTOM, exportState = TrackExportState.Idle)
                            }
                        },
                        exportRun = ExportRunState.Idle,
                        notice = newNotice(if (source == CoverChoice.CACHE) "已裁剪缓存封面" else "已裁剪自定义封面"),
                    )
                }
                oldPath?.let { coverStore.delete(it) }
            } catch (error: ImportException) {
                _uiState.update { it.copy(notice = newNotice(error.message ?: "裁剪封面失败")) }
            } catch (error: Throwable) {
                _uiState.update { it.copy(notice = newNotice("裁剪封面失败：${error.message ?: "未知错误"}")) }
            }
        }
    }

    fun resetCacheCoverCrop(trackId: String) {
        if (_uiState.value.isExporting) return
        var oldPath: String? = null
        _uiState.update { state ->
            val existing = state.tracks.firstOrNull { it.id == trackId } ?: return@update state
            oldPath = existing.cacheCoverCropPath
            state.copy(
                tracks = state.tracks.replaceTrack(trackId) { it.copy(cacheCoverCropPath = null, exportState = TrackExportState.Idle) },
                exportRun = ExportRunState.Idle,
            )
        }
        oldPath?.let { coverStore.delete(it) }
    }

    /** 读取用户选择的 .lrc 文件，解析为带毫秒时间戳的歌词，并切换该曲目为自定义 LRC。 */
    fun importCustomLyrics(trackId: String, uri: Uri) {
        if (_uiState.value.isExporting) return
        viewModelScope.launch {
            cleanupJob.join()
            try {
                val application = getApplication<Application>()
                val document = withContext(Dispatchers.IO) {
                    val fileName = queryDisplayName(application, uri) ?: "自定义歌词.lrc"
                    val bytes = readUriBytes(application, uri, MAX_LYRIC_FILE_BYTES)
                    val cues = LrcParser.parse(LrcParser.decode(bytes))
                    if (cues.isEmpty()) {
                        throw ImportException("没有在文件中找到带时间戳的歌词。请选择包含 [00:12.70] 这类时间标签的 .lrc 文件。")
                    }
                    LyricDocument(fileName = fileName, cues = cues)
                }
                _uiState.update { state ->
                    if (state.tracks.none { it.id == trackId }) return@update state
                    state.copy(
                        tracks = state.tracks.replaceTrack(trackId) { draft ->
                            draft.copy(
                                customLyrics = document,
                                lyricsChoice = LyricsChoice.CUSTOM,
                                exportState = TrackExportState.Idle,
                            )
                        },
                        exportRun = ExportRunState.Idle,
                        notice = newNotice("已载入歌词：${document.cues.size} 句 · ${document.fileName}"),
                    )
                }
            } catch (error: ImportException) {
                _uiState.update { it.copy(notice = newNotice(error.message ?: "无法读取歌词文件")) }
            } catch (error: Throwable) {
                _uiState.update { it.copy(notice = newNotice("无法读取歌词文件：${error.message ?: "未知错误"}")) }
            }
        }
    }

    fun clearTracks() {
        if (_uiState.value.isExporting) return
        val oldCovers = _uiState.value.tracks.flatMap { listOfNotNull(it.customCoverPath, it.cacheCoverCropPath) }.distinct()
        _uiState.update {
            BMusicDownloaderUiState(
                format = it.format,
                destination = it.destination,
                embedCover = it.embedCover,
                embedLyrics = it.embedLyrics,
            )
        }
        oldCovers.forEach { coverStore.delete(it) }
    }

    fun startExport() {
        val snapshot = _uiState.value
        if (snapshot.isExporting) return
        if (snapshot.isImporting) {
            _uiState.update { it.copy(notice = newNotice("缓存还在导入，请稍候")) }
            return
        }
        val destination = snapshot.destination
        if (destination == null) {
            _uiState.update { it.copy(notice = newNotice("请先选择保存目录")) }
            return
        }
        val work = snapshot.tracks.filter { it.selected }
        if (work.isEmpty()) {
            _uiState.update { it.copy(notice = newNotice("请至少勾选一首要导出的音频")) }
            return
        }
        val invalid = work.firstOrNull { OutputNaming.validate(it.outputName) != null }
        if (invalid != null) {
            _uiState.update { it.copy(notice = newNotice("请先修正「${invalid.outputName.ifBlank { "未命名" }}」的文件名")) }
            return
        }

        val format = snapshot.format
        val embedCover = snapshot.embedCover
        val embedLyrics = snapshot.embedLyrics
        _uiState.update { state ->
            state.copy(
                tracks = state.tracks.resetExportStates(),
                exportRun = ExportRunState.Running(
                    total = work.size,
                    completed = 0,
                    currentProgress = null,
                    currentId = null,
                ),
            )
        }

        val runDirectory = File(getApplication<Application>().cacheDir, "export_runs/${UUID.randomUUID()}")
        runDirectory.mkdirs()
        exportJob = viewModelScope.launch {
            var completed = 0
            var exported = 0
            var failed = 0
            try {
                for ((index, snapshotDraft) in work.withIndex()) {
                    ensureActive()
                    val draft = _uiState.value.tracks.firstOrNull { it.id == snapshotDraft.id } ?: continue
                    _uiState.update { state ->
                        state.copy(
                            tracks = state.tracks.replaceTrack(draft.id) {
                                it.copy(exportState = TrackExportState.Running(null))
                            },
                            exportRun = ExportRunState.Running(
                                total = work.size,
                                completed = completed,
                                currentProgress = 0f,
                                currentId = draft.id,
                            ),
                        )
                    }
                    val outputFile = File(runDirectory, "track_$index.${format.extension}")
                    try {
                        val lyricCues = draft.lyricCues?.takeIf { embedLyrics }
                        val metadataTitle = draft.effectiveMetadataTitle
                        val metadataArtist = draft.effectiveMetadataArtist
                        val lyrics = lyricCues?.let { cues ->
                            LrcFormatter.format(metadataTitle, metadataArtist, cues)
                        }
                        val arguments = FfmpegCommandBuilder.build(
                            ExportSpec(
                                audioPath = draft.track.audioPath,
                                coverPath = draft.effectiveCoverPath(embedCover)?.takeIf { File(it).isFile },
                                title = metadataTitle,
                                artist = metadataArtist,
                                album = draft.effectiveMetadataAlbum,
                                videoId = draft.track.videoId,
                                lyrics = lyrics,
                                format = format,
                                outputPath = outputFile.absolutePath,
                            ),
                        )
                        exporter.execute(arguments, draft.track.durationMs) { progress ->
                            _uiState.update { state ->
                                state.copy(
                                    tracks = state.tracks.replaceTrack(draft.id) {
                                        it.copy(exportState = TrackExportState.Running(progress))
                                    },
                                    exportRun = (state.exportRun as? ExportRunState.Running)?.copy(
                                        currentProgress = progress,
                                        currentId = draft.id,
                                    ) ?: state.exportRun,
                                )
                            }
                        }
                        ensureActive()
                        if (!outputFile.isFile || outputFile.length() <= 0L) {
                            throw ExportException("转码完成，但输出文件为空")
                        }
                        if (format == AudioFormat.MP3 && lyricCues != null) {
                            // FFmpeg 负责音频、封面、USLT 与 M4A 的 ©lyr；SYLT 由这一步追加到 MP3。
                            withContext(Dispatchers.IO) {
                                Id3SyltWriter.inject(outputFile, lyricCues, draft.lyricLanguageCode)
                            }
                            ensureActive()
                        }
                        val savedName = destinationStore.publish(destination, outputFile, draft.outputName, format)
                        exported++
                        completed++
                        _uiState.update { state ->
                            state.copy(
                                tracks = state.tracks.replaceTrack(draft.id) {
                                    it.copy(exportState = TrackExportState.Done(savedName))
                                },
                                exportRun = (state.exportRun as? ExportRunState.Running)?.copy(
                                    completed = completed,
                                    currentProgress = null,
                                    currentId = null,
                                ) ?: state.exportRun,
                            )
                        }
                    } catch (cancelled: CancellationException) {
                        throw cancelled
                    } catch (error: Throwable) {
                        failed++
                        completed++
                        val message = when (error) {
                            is ExportException -> error.message ?: "导出失败"
                            else -> "导出失败：${error.message ?: error.javaClass.simpleName}"
                        }
                        val detail = (error as? ExportException)?.detail ?: error.message
                        _uiState.update { state ->
                            state.copy(
                                tracks = state.tracks.replaceTrack(draft.id) {
                                    it.copy(exportState = TrackExportState.Failed(message, detail))
                                },
                                exportRun = (state.exportRun as? ExportRunState.Running)?.copy(
                                    completed = completed,
                                    currentProgress = null,
                                    currentId = null,
                                ) ?: state.exportRun,
                            )
                        }
                    } finally {
                        runCatching { outputFile.delete() }
                    }
                }
                _uiState.update { state ->
                    val finishedMessage = when {
                        failed == 0 -> "已导出 $exported 首到「${destination.name}」"
                        exported == 0 -> "这次没有导出成功，点开曲目查看原因"
                        else -> "已导出 $exported 首，$failed 首未成功"
                    }
                    state.copy(
                        exportRun = ExportRunState.Finished(
                            exported = exported,
                            failed = failed,
                            cancelled = false,
                            destinationName = destination.name,
                            savedNames = state.tracks.mapNotNull {
                                (it.exportState as? TrackExportState.Done)?.savedName
                            },
                        ),
                        notice = newNotice(finishedMessage),
                    )
                }
            } catch (cancelled: CancellationException) {
                withContext(NonCancellable) {
                    _uiState.update { state ->
                        state.copy(
                            tracks = state.tracks.map { draft ->
                                if (draft.exportState is TrackExportState.Running) {
                                    draft.copy(exportState = TrackExportState.Idle)
                                } else draft
                            },
                            exportRun = ExportRunState.Finished(
                                exported = exported,
                                failed = failed,
                                cancelled = true,
                                destinationName = destination.name,
                                savedNames = state.tracks.mapNotNull {
                                    (it.exportState as? TrackExportState.Done)?.savedName
                                },
                            ),
                            notice = newNotice("已取消导出，已保存的 $exported 首仍保留"),
                        )
                    }
                }
                throw cancelled
            } finally {
                withContext(NonCancellable) {
                    runCatching { runDirectory.deleteRecursively() }
                }
            }
        }
    }

    fun cancelExport() {
        if (_uiState.value.exportRun is ExportRunState.Running) exportJob?.cancel()
    }

    fun dismissNotice(id: Long) {
        _uiState.update { state ->
            if (state.notice?.id == id) state.copy(notice = null) else state
        }
    }

    private fun newNotice(text: String): UiNotice = UiNotice(id = noticeIds.incrementAndGet(), text = text)

    private fun queryDisplayName(application: Application, uri: Uri): String? = runCatching {
        application.contentResolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)?.use { cursor ->
            if (cursor.moveToFirst()) cursor.getString(0)?.takeIf { it.isNotBlank() } else null
        }
    }.getOrNull()

    @Throws(ImportException::class)
    private fun readUriBytes(application: Application, uri: Uri, maxBytes: Int): ByteArray {
        val input = application.contentResolver.openInputStream(uri)
            ?: throw ImportException("无法打开所选歌词文件，请重新选择。")
        return input.use { source ->
            val output = ByteArrayOutputStream()
            val buffer = ByteArray(16 * 1024)
            var total = 0
            while (true) {
                val read = source.read(buffer)
                if (read < 0) break
                total += read
                if (total > maxBytes) throw ImportException("歌词文件过大（上限 1.5 MB），请精简歌词后再试。")
                output.write(buffer, 0, read)
            }
            output.toByteArray()
        }
    }

    private fun List<TrackDraft>.replaceTrack(id: String, transform: (TrackDraft) -> TrackDraft): List<TrackDraft> =
        map { draft -> if (draft.id == id) transform(draft) else draft }

    private fun List<TrackDraft>.resetExportStates(): List<TrackDraft> =
        map { it.copy(exportState = TrackExportState.Idle) }

    private companion object {
        const val MAX_LYRIC_FILE_BYTES = 1536 * 1024
    }
}
