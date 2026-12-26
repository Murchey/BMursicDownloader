package com.bmursic.bmusicdownloader.ui

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.ErrorOutline
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.bmursic.bmusicdownloader.data.CoverChoice

private data class ErrorDialogData(val message: String, val detail: String?)
private data class CropRequest(
    val trackId: String,
    val source: CoverChoice,
    val sourcePath: String,
    val sourceLabel: String,
)

@Composable
fun BMusicDownloaderApp(viewModel: BMusicDownloaderViewModel = viewModel()) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val snackbarHostState = remember { SnackbarHostState() }
    var editingTrackId by rememberSaveable { mutableStateOf<String?>(null) }
    var pendingCoverTarget by rememberSaveable { mutableStateOf<String?>(null) }
    var pendingLyricsTarget by rememberSaveable { mutableStateOf<String?>(null) }
    var showClearDialog by rememberSaveable { mutableStateOf(false) }
    var errorDialog by remember { mutableStateOf<ErrorDialogData?>(null) }
    var cropRequest by remember { mutableStateOf<CropRequest?>(null) }

    val folderPicker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocumentTree()) { uri ->
        if (uri != null) viewModel.importDirectory(uri)
    }
    val zipPicker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) viewModel.importZip(uri)
    }
    val destinationPicker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocumentTree()) { uri ->
        if (uri != null) viewModel.chooseDestination(uri)
    }
    val coverPicker = rememberLauncherForActivityResult(ActivityResultContracts.GetContent()) { uri ->
        val target = pendingCoverTarget
        pendingCoverTarget = null
        if (uri != null && target != null) viewModel.importCustomCover(target, uri)
    }
    val lyricsPicker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        val target = pendingLyricsTarget
        pendingLyricsTarget = null
        if (uri != null && target != null) viewModel.importCustomLyrics(target, uri)
    }

    LaunchedEffect(state.notice?.id) {
        val notice = state.notice ?: return@LaunchedEffect
        snackbarHostState.showSnackbar(
            message = notice.text,
            withDismissAction = true,
            duration = SnackbarDuration.Short,
        )
        viewModel.dismissNotice(notice.id)
    }

    LaunchedEffect(state.tracks) {
        if (editingTrackId != null && state.tracks.none { it.id == editingTrackId }) editingTrackId = null
    }

    Scaffold(
        modifier = Modifier.fillMaxSize(),
        containerColor = MaterialTheme.colorScheme.background,
        snackbarHost = { SnackbarHost(hostState = snackbarHostState) },
        bottomBar = {
            if (state.tracks.isNotEmpty()) {
                ExportDock(
                    state = state,
                    onStart = viewModel::startExport,
                    onCancel = viewModel::cancelExport,
                    onChooseDestination = { destinationPicker.launch(null) },
                )
            }
        },
    ) { innerPadding ->
        HomeScreen(
            state = state,
            bottomPadding = innerPadding.calculateBottomPadding(),
            onImportFolder = { folderPicker.launch(null) },
            onImportZip = {
                zipPicker.launch(
                    arrayOf("application/zip", "application/x-zip-compressed", "application/octet-stream"),
                )
            },
            onChooseDestination = { destinationPicker.launch(null) },
            onFormatChange = viewModel::setFormat,
            onEmbedCoverChange = viewModel::setEmbedCover,
            onEmbedLyricsChange = viewModel::setEmbedLyrics,
            onEditTrack = { editingTrackId = it },
            onToggleTrack = { draft -> viewModel.updateDraft(draft.copy(selected = !draft.selected)) },
            onClearRequest = { showClearDialog = true },
            onDismissImportFailure = viewModel::dismissImportFailure,
            onShowError = { message, detail -> errorDialog = ErrorDialogData(message, detail) },
        )
    }

    val editingDraft = editingTrackId?.let { id -> state.tracks.firstOrNull { it.id == id } }
    if (editingDraft != null) {
        TrackEditorSheet(
            draft = editingDraft,
            format = state.format,
            embedCover = state.embedCover,
            embedLyrics = state.embedLyrics,
            onSave = { updated ->
                viewModel.updateDraft(updated)
                editingTrackId = null
            },
            onDismiss = { editingTrackId = null },
            onRequestCustomCover = { trackId ->
                pendingCoverTarget = trackId
                coverPicker.launch("image/*")
            },
            onRequestLyricsFile = { trackId ->
                pendingLyricsTarget = trackId
                // OEM 文件管理器对 .lrc 的 MIME 识别不一致（例如 MIUI 报 application/lrc）。
                // 这里不做 MIME 过滤，选中后再严格校验 LRC 时间戳。
                lyricsPicker.launch(arrayOf("*/*"))
            },
            onRequestCoverCrop = { trackId, source, sourcePath ->
                cropRequest = CropRequest(
                    trackId = trackId,
                    source = source,
                    sourcePath = sourcePath,
                    sourceLabel = if (source == CoverChoice.CACHE) "缓存封面" else "自定义封面",
                )
            },
            onResetCacheCoverCrop = viewModel::resetCacheCoverCrop,
        )
    }

    cropRequest?.let { request ->
        CoverCropDialog(
            sourcePath = request.sourcePath,
            sourceLabel = request.sourceLabel,
            onDismiss = { cropRequest = null },
            onConfirm = { crop ->
                cropRequest = null
                viewModel.cropCover(request.trackId, request.source, crop)
            },
        )
    }

    if (showClearDialog) {
        AlertDialog(
            onDismissRequest = { showClearDialog = false },
            icon = { Icon(Icons.Rounded.DeleteOutline, contentDescription = null) },
            title = { Text("清空这批声音？") },
            text = {
                Text("会移除当前的 ${state.tracks.size} 首曲目、改名、封面与歌词选择；已经导出到保存目录的文件不会受影响。")
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        showClearDialog = false
                        editingTrackId = null
                        viewModel.clearTracks()
                    },
                ) {
                    Text("清空列表", color = MaterialTheme.colorScheme.error)
                }
            },
            dismissButton = {
                TextButton(onClick = { showClearDialog = false }) { Text("保留") }
            },
            shape = RoundedCornerShape(32.dp),
            containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
        )
    }

    errorDialog?.let { data ->
        AlertDialog(
            onDismissRequest = { errorDialog = null },
            icon = { Icon(Icons.Rounded.ErrorOutline, contentDescription = null, tint = MaterialTheme.colorScheme.error) },
            title = { Text("这首没有导出成功") },
            text = {
                Column(modifier = Modifier.heightIn(max = 360.dp).verticalScroll(rememberScrollState())) {
                    Text(data.message, style = MaterialTheme.typography.bodyMedium)
                    if (!data.detail.isNullOrBlank()) {
                        Spacer(Modifier.height(10.dp))
                        Surface(shape = RoundedCornerShape(14.dp), color = MaterialTheme.colorScheme.surfaceContainerHighest) {
                            Text(
                                text = data.detail,
                                style = MaterialTheme.typography.labelSmall.copy(fontFamily = FontFamily.Monospace),
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.fillMaxWidth().padding(11.dp),
                            )
                        }
                        Spacer(Modifier.height(8.dp))
                        Text(
                            "常见原因：缓存音频不完整、下载目录失去写入权限，或剩余空间不足。",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            fontWeight = FontWeight.Normal,
                        )
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { errorDialog = null }) { Text("知道了") }
            },
            shape = RoundedCornerShape(32.dp),
            containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
        )
    }
}
