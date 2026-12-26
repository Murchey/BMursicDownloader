package com.bmursic.bmusicdownloader.ui

import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import androidx.compose.animation.animateContentSize
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Album
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.ErrorOutline
import androidx.compose.material.icons.rounded.FolderOpen
import androidx.compose.material.icons.rounded.FolderZip
import androidx.compose.material.icons.rounded.Image
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.MusicNote
import androidx.compose.material.icons.rounded.QueueMusic
import androidx.compose.material.icons.rounded.Subtitles
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.view.WindowCompat
import com.bmursic.bmusicdownloader.core.model.AudioFormat
import com.bmursic.bmusicdownloader.data.CoverChoice
import com.bmursic.bmusicdownloader.data.TrackDraft
import com.bmursic.bmusicdownloader.data.TrackExportState
import com.bmursic.bmusicdownloader.ui.components.EmptyArtwork
import com.bmursic.bmusicdownloader.ui.components.HeroCurveBackdrop
import com.bmursic.bmusicdownloader.ui.components.TrackArtwork
import com.bmursic.bmusicdownloader.ui.components.WavyProgressIndicator

private val HeroHeight = 174.dp

@Composable
fun HomeScreen(
    state: BMusicDownloaderUiState,
    bottomPadding: Dp,
    onImportFolder: () -> Unit,
    onImportZip: () -> Unit,
    onChooseDestination: () -> Unit,
    onFormatChange: (AudioFormat) -> Unit,
    onEmbedCoverChange: (Boolean) -> Unit,
    onEmbedLyricsChange: (Boolean) -> Unit,
    onEditTrack: (String) -> Unit,
    onToggleTrack: (TrackDraft) -> Unit,
    onClearRequest: () -> Unit,
    onDismissImportFailure: () -> Unit,
    onShowError: (String, String?) -> Unit,
    modifier: Modifier = Modifier,
) {
    val scrollState = rememberScrollState()
    val density = LocalDensity.current
    val heroScrolledAway by remember(density) {
        derivedStateOf { scrollState.value > with(density) { (HeroHeight - 54.dp).toPx() } }
    }
    val view = LocalView.current
    val darkTheme = isSystemInDarkTheme()
    val lightStatusIcons = heroScrolledAway && !darkTheme
    // 在组合阶段读取派生状态，滚动跨过首屏时才会重新启动该副作用。
    LaunchedEffect(lightStatusIcons) {
        val activity = view.context.findActivity()
        if (activity != null) {
            WindowCompat.getInsetsController(activity.window, view).isAppearanceLightStatusBars =
                lightStatusIcons
        }
    }

    Column(
        modifier = modifier.fillMaxSize().verticalScroll(scrollState),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        HeroHeader()
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .widthIn(max = 760.dp)
                .padding(horizontal = 20.dp)
                .padding(top = 18.dp, bottom = bottomPadding + 26.dp),
        ) {
            SectionTitle(step = "01", eyebrow = "IMPORT", title = "导入缓存")
            Spacer(Modifier.height(12.dp))
            ImportCard(
                state = state,
                onImportFolder = onImportFolder,
                onImportZip = onImportZip,
                onClearRequest = onClearRequest,
                onDismissImportFailure = onDismissImportFailure,
            )

            if (state.exportRun is ExportRunState.Finished) {
                Spacer(Modifier.height(14.dp))
                ExportSummaryCard(state.exportRun)
            }

            if (state.tracks.isEmpty()) {
                Spacer(Modifier.height(16.dp))
                EmptyLibraryCard()
            } else {
                Spacer(Modifier.height(28.dp))
                SectionTitle(
                    step = "02",
                    eyebrow = "LIBRARY",
                    title = "这一批声音",
                    trailing = { CountBadge(state.tracks.size) },
                )
                Spacer(Modifier.height(12.dp))
                state.tracks.forEachIndexed { index, draft ->
                    TrackCard(
                        draft = draft,
                        embedCover = state.embedCover,
                        embedLyrics = state.embedLyrics,
                        exporting = state.isExporting,
                        onEdit = { onEditTrack(draft.id) },
                        onToggle = { onToggleTrack(draft) },
                        onShowError = onShowError,
                    )
                    if (index != state.tracks.lastIndex) Spacer(Modifier.height(10.dp))
                }
            }

            Spacer(Modifier.height(28.dp))
            SectionTitle(
                step = if (state.tracks.isEmpty()) "02" else "03",
                eyebrow = "EXPORT",
                title = "导出设置",
            )
            Spacer(Modifier.height(12.dp))
            ExportSettingsCard(
                state = state,
                onFormatChange = onFormatChange,
                onChooseDestination = onChooseDestination,
                onEmbedCoverChange = onEmbedCoverChange,
                onEmbedLyricsChange = onEmbedLyricsChange,
            )
            Spacer(Modifier.height(22.dp))
            PrivacyFooter()
        }
    }
}

/** ComposeView 的 context 可能是 ContextThemeWrapper，而不是 Activity 本身。 */
private tailrec fun Context.findActivity(): Activity? = when (this) {
    is Activity -> this
    is ContextWrapper -> baseContext.findActivity()
    else -> null
}

@Composable
private fun HeroHeader() {
    val white = Color.White
    val butter = Color(0xFFFFD78C)
    Box(modifier = Modifier.fillMaxWidth().height(HeroHeight)) {
        HeroCurveBackdrop(Modifier.matchParentSize())
        Column(
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding()
                .padding(horizontal = 24.dp)
                .padding(top = 16.dp, bottom = 46.dp),
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(
                    modifier = Modifier.size(44.dp).clip(CircleShape).background(white.copy(alpha = 0.13f)),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(
                        imageVector = Icons.Rounded.MusicNote,
                        contentDescription = null,
                        tint = butter,
                        modifier = Modifier.size(24.dp),
                    )
                }
                Spacer(Modifier.width(11.dp))
                Text(
                    text = "BMusicDownloader",
                    style = MaterialTheme.typography.titleMedium.copy(letterSpacing = 0.sp),
                    color = white,
                    fontWeight = FontWeight.Bold,
                )
                Spacer(Modifier.weight(1f))
                Row(
                    modifier = Modifier.clip(CircleShape).background(white.copy(alpha = 0.12f)).padding(horizontal = 11.dp, vertical = 7.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Lock,
                        contentDescription = null,
                        tint = white.copy(alpha = 0.86f),
                        modifier = Modifier.size(12.dp),
                    )
                    Spacer(Modifier.width(4.dp))
                    Text("仅本机", style = MaterialTheme.typography.labelSmall, color = white.copy(alpha = 0.9f))
                }
            }
        }
    }
}

@Composable
private fun SectionTitle(
    step: String,
    eyebrow: String,
    title: String,
    trailing: (@Composable () -> Unit)? = null,
) {
    Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        Box(
            modifier = Modifier.size(34.dp).clip(RoundedCornerShape(12.dp)).background(MaterialTheme.colorScheme.primaryContainer),
            contentAlignment = Alignment.Center,
        ) {
            Text(
                text = step,
                style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.onPrimaryContainer,
                fontWeight = FontWeight.Bold,
            )
        }
        Spacer(Modifier.width(11.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = eyebrow,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.primary,
                fontWeight = FontWeight.Bold,
                letterSpacing = 1.6.sp,
            )
            Text(text = title, style = MaterialTheme.typography.headlineSmall, color = MaterialTheme.colorScheme.onBackground)
        }
        if (trailing != null) trailing()
    }
}

@Composable
private fun CountBadge(count: Int) {
    Surface(shape = CircleShape, color = MaterialTheme.colorScheme.surfaceContainerHigh) {
        Row(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 7.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Icon(Icons.Rounded.QueueMusic, contentDescription = null, modifier = Modifier.size(14.dp), tint = MaterialTheme.colorScheme.primary)
            Spacer(Modifier.width(4.dp))
            Text("$count 首", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}

@Composable
private fun ImportCard(
    state: BMusicDownloaderUiState,
    onImportFolder: () -> Unit,
    onImportZip: () -> Unit,
    onClearRequest: () -> Unit,
    onDismissImportFailure: () -> Unit,
) {
    val colors = MaterialTheme.colorScheme
    val busy = state.isImporting || state.isExporting
    Surface(
        shape = RoundedCornerShape(32.dp),
        color = colors.surfaceContainerLow,
        border = BorderStroke(1.dp, colors.outlineVariant.copy(alpha = 0.55f)),
        modifier = Modifier.fillMaxWidth().animateContentSize(),
    ) {
        Column(modifier = Modifier.padding(18.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(
                    modifier = Modifier.size(46.dp).clip(RoundedCornerShape(17.dp)).background(colors.primaryContainer),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(Icons.Rounded.QueueMusic, contentDescription = null, tint = colors.onPrimaryContainer, modifier = Modifier.size(24.dp))
                }
                Spacer(Modifier.width(12.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text("B 站缓存来源", style = MaterialTheme.typography.titleMedium, color = colors.onSurface)
                    Text(
                        "缓存目录或 ZIP · 不复制视频与弹幕",
                        style = MaterialTheme.typography.bodySmall,
                        color = colors.onSurfaceVariant,
                        maxLines = 2,
                    )
                }
            }
            Spacer(Modifier.height(16.dp))
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                SourceActionButton(
                    icon = Icons.Rounded.FolderOpen,
                    label = "选择文件夹",
                    container = colors.primaryContainer,
                    content = colors.onPrimaryContainer,
                    enabled = !busy,
                    onClick = onImportFolder,
                    modifier = Modifier.weight(1f),
                )
                SourceActionButton(
                    icon = Icons.Rounded.FolderZip,
                    label = "选择 ZIP",
                    container = colors.secondaryContainer,
                    content = colors.onSecondaryContainer,
                    enabled = !busy,
                    onClick = onImportZip,
                    modifier = Modifier.weight(1f),
                )
            }

            val importState = state.importState
            if (importState is ImportUiState.Working) {
                Spacer(Modifier.height(15.dp))
                WavyProgressIndicator(
                    progress = null,
                    modifier = Modifier.fillMaxWidth().height(11.dp),
                )
                Spacer(Modifier.height(8.dp))
                Text(importState.label, style = MaterialTheme.typography.bodySmall, color = colors.primary)
            } else if (importState is ImportUiState.Failure) {
                Spacer(Modifier.height(14.dp))
                InlineError(message = importState.message, onDismiss = onDismissImportFailure)
            }

            if (state.tracks.isNotEmpty()) {
                Spacer(Modifier.height(16.dp))
                HorizontalDivider(color = colors.outlineVariant.copy(alpha = 0.5f))
                Spacer(Modifier.height(10.dp))
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Rounded.Album, contentDescription = null, tint = colors.secondary, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(8.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text("本批次来源", style = MaterialTheme.typography.labelSmall, color = colors.onSurfaceVariant)
                        Text(
                            text = state.sourceNames.joinToString(" · ").ifBlank { "已导入的缓存" },
                            style = MaterialTheme.typography.bodySmall,
                            color = colors.onSurface,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                    TextButton(
                        onClick = onClearRequest,
                        enabled = !state.isExporting,
                        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp),
                    ) {
                        Icon(Icons.Rounded.DeleteOutline, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(3.dp))
                        Text("清空", style = MaterialTheme.typography.labelMedium)
                    }
                }
            }
        }
    }
}

@Composable
private fun SourceActionButton(
    icon: ImageVector,
    label: String,
    container: Color,
    content: Color,
    enabled: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Surface(
        onClick = onClick,
        enabled = enabled,
        shape = RoundedCornerShape(21.dp),
        color = container,
        contentColor = content,
        modifier = modifier.height(58.dp).alpha(if (enabled) 1f else 0.52f),
    ) {
        Row(
            modifier = Modifier.fillMaxSize().padding(horizontal = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.Center,
        ) {
            Icon(icon, contentDescription = null, modifier = Modifier.size(20.dp))
            Spacer(Modifier.width(7.dp))
            Text(label, style = MaterialTheme.typography.labelLarge, maxLines = 1)
        }
    }
}

@Composable
private fun InlineError(message: String, onDismiss: () -> Unit) {
    val colors = MaterialTheme.colorScheme
    Surface(shape = RoundedCornerShape(20.dp), color = colors.errorContainer) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(start = 12.dp, top = 10.dp, bottom = 10.dp, end = 6.dp),
            verticalAlignment = Alignment.Top,
        ) {
            Icon(Icons.Rounded.ErrorOutline, contentDescription = null, tint = colors.onErrorContainer, modifier = Modifier.padding(top = 2.dp).size(18.dp))
            Spacer(Modifier.width(8.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text("导入没有完成", style = MaterialTheme.typography.labelLarge, color = colors.onErrorContainer)
                Spacer(Modifier.height(2.dp))
                Text(message, style = MaterialTheme.typography.bodySmall, color = colors.onErrorContainer.copy(alpha = 0.88f))
            }
            Box(
                modifier = Modifier.size(32.dp).clip(CircleShape).clickable(onClick = onDismiss),
                contentAlignment = Alignment.Center,
            ) {
                Icon(Icons.Rounded.Close, contentDescription = "关闭提示", tint = colors.onErrorContainer, modifier = Modifier.size(18.dp))
            }
        }
    }
}

@Composable
private fun EmptyLibraryCard() {
    val colors = MaterialTheme.colorScheme
    Surface(
        shape = RoundedCornerShape(32.dp),
        color = colors.surfaceContainerLow,
        border = BorderStroke(1.dp, colors.outlineVariant.copy(alpha = 0.55f)),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 18.dp, vertical = 16.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            EmptyArtwork(modifier = Modifier.fillMaxWidth().height(186.dp))
            Spacer(Modifier.height(4.dp))
            Text("还没有可导出的音频", style = MaterialTheme.typography.titleLarge, color = colors.onSurface, textAlign = TextAlign.Center)
            Spacer(Modifier.height(6.dp))
            Text(
                "从上方选择缓存目录或 ZIP 开始。\n只读取音频、封面和字幕，不上传任何内容。",
                style = MaterialTheme.typography.bodyMedium,
                color = colors.onSurfaceVariant,
                textAlign = TextAlign.Center,
            )
            Spacer(Modifier.height(14.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                FeatureBadge(Icons.Rounded.Image, "封面")
                FeatureBadge(Icons.Rounded.Subtitles, "字幕歌词")
                FeatureBadge(Icons.Rounded.Album, "批量导出")
            }
        }
    }
}

@Composable
private fun FeatureBadge(icon: ImageVector, label: String) {
    val colors = MaterialTheme.colorScheme
    Surface(shape = CircleShape, color = colors.surfaceContainerHigh) {
        Row(
            modifier = Modifier.padding(horizontal = 9.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Icon(icon, contentDescription = null, tint = colors.primary, modifier = Modifier.size(13.dp))
            Spacer(Modifier.width(4.dp))
            Text(label, style = MaterialTheme.typography.labelSmall, color = colors.onSurfaceVariant)
        }
    }
}

@Composable
private fun TrackCard(
    draft: TrackDraft,
    embedCover: Boolean,
    embedLyrics: Boolean,
    exporting: Boolean,
    onEdit: () -> Unit,
    onToggle: () -> Unit,
    onShowError: (String, String?) -> Unit,
) {
    val colors = MaterialTheme.colorScheme
    val track = draft.track
    Surface(
        onClick = onEdit,
        enabled = !exporting,
        shape = RoundedCornerShape(28.dp),
        color = colors.surfaceContainerLow,
        border = BorderStroke(1.dp, colors.outlineVariant.copy(alpha = 0.52f)),
        modifier = Modifier.fillMaxWidth().animateContentSize(),
    ) {
        Column(modifier = Modifier.padding(13.dp)) {
            Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.Top) {
                Box(
                    modifier = Modifier
                        .size(34.dp)
                        .toggleable(
                            value = draft.selected,
                            enabled = !exporting,
                            role = Role.Checkbox,
                            onValueChange = { onToggle() },
                        ),
                    contentAlignment = Alignment.Center,
                ) {
                    Box(
                        modifier = Modifier
                            .size(22.dp)
                            .clip(CircleShape)
                            .background(if (draft.selected) colors.primary else Color.Transparent)
                            .border(1.6.dp, if (draft.selected) colors.primary else colors.outline, CircleShape),
                        contentAlignment = Alignment.Center,
                    ) {
                        if (draft.selected) {
                            Icon(Icons.Rounded.Check, contentDescription = null, tint = colors.onPrimary, modifier = Modifier.size(15.dp))
                        }
                    }
                }
                Spacer(Modifier.width(7.dp))
                Row(modifier = Modifier.weight(1f).alpha(if (draft.selected) 1f else 0.55f)) {
                    TrackArtwork(
                        path = draft.effectiveCoverPath(embedCover = true) ?: track.coverPath,
                        modifier = Modifier.size(64.dp),
                        targetPx = 192,
                    )
                    Spacer(Modifier.width(12.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Row(verticalAlignment = Alignment.Top) {
                            Text(
                                text = draft.outputName,
                                style = MaterialTheme.typography.titleMedium,
                                color = colors.onSurface,
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.weight(1f),
                            )
                            Spacer(Modifier.width(4.dp))
                            Icon(Icons.Rounded.Edit, contentDescription = "编辑这首", tint = colors.onSurfaceVariant, modifier = Modifier.padding(top = 2.dp).size(17.dp))
                        }
                        Spacer(Modifier.height(3.dp))
                        Text(
                            text = listOf(track.uploader.ifBlank { "未知 UP 主" }, track.durationLabel).joinToString(" · "),
                            style = MaterialTheme.typography.labelMedium,
                            color = colors.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                        Spacer(Modifier.height(6.dp))
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            val hasCover = embedCover && draft.coverChoice != CoverChoice.NONE &&
                                draft.effectiveCoverPath(embedCover = true) != null
                            val lyricLabel = draft.lyricBadgeLabel
                            val hasLyrics = embedLyrics && lyricLabel != null
                            if (hasCover) {
                                Icon(Icons.Rounded.Image, contentDescription = null, tint = colors.primary, modifier = Modifier.size(12.dp))
                                Spacer(Modifier.width(3.dp))
                                Text(
                                    when {
                                        draft.coverChoice == CoverChoice.CUSTOM -> "自定义封面"
                                        draft.coverChoice == CoverChoice.CACHE && draft.cacheCoverCropPath != null -> "裁剪封面"
                                        else -> "缓存封面"
                                    },
                                    style = MaterialTheme.typography.labelSmall,
                                    color = colors.onSurfaceVariant,
                                    maxLines = 1,
                                )
                            }
                            if (hasCover && hasLyrics) Spacer(Modifier.width(9.dp))
                            if (hasLyrics) {
                                Icon(Icons.Rounded.Subtitles, contentDescription = null, tint = colors.secondary, modifier = Modifier.size(12.dp))
                                Spacer(Modifier.width(3.dp))
                                Text(
                                    lyricLabel!!,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = colors.onSurfaceVariant,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            }
                            if (!hasCover && !hasLyrics) {
                                Text("仅音频", style = MaterialTheme.typography.labelSmall, color = colors.onSurfaceVariant)
                            }
                        }
                    }
                }
            }

            when (val exportState = draft.exportState) {
                is TrackExportState.Running -> {
                    Spacer(Modifier.height(12.dp))
                    WavyProgressIndicator(
                        progress = exportState.progress ?: 0f,
                        modifier = Modifier.fillMaxWidth().height(10.dp),
                    )
                    Spacer(Modifier.height(5.dp))
                    Text(
                        text = if (exportState.progress == null) "正在准备转码…" else "正在转码 · ${(exportState.progress * 100).toInt()}%",
                        style = MaterialTheme.typography.labelSmall,
                        color = colors.primary,
                    )
                }

                is TrackExportState.Done -> {
                    Spacer(Modifier.height(10.dp))
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Rounded.CheckCircle, contentDescription = null, tint = colors.primary, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(6.dp))
                        Text(
                            "已保存 · ${exportState.savedName}",
                            style = MaterialTheme.typography.labelSmall,
                            color = colors.primary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                }

                is TrackExportState.Failed -> {
                    Spacer(Modifier.height(10.dp))
                    Surface(shape = RoundedCornerShape(17.dp), color = colors.errorContainer) {
                        Row(
                            modifier = Modifier.fillMaxWidth().padding(start = 10.dp, end = 4.dp, top = 7.dp, bottom = 7.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Icon(Icons.Rounded.ErrorOutline, contentDescription = null, tint = colors.onErrorContainer, modifier = Modifier.size(17.dp))
                            Spacer(Modifier.width(7.dp))
                            Text(
                                text = exportState.message,
                                style = MaterialTheme.typography.labelMedium,
                                color = colors.onErrorContainer,
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.weight(1f),
                            )
                            TextButton(
                                onClick = { onShowError(exportState.message, exportState.detail) },
                                contentPadding = PaddingValues(horizontal = 9.dp, vertical = 2.dp),
                            ) {
                                Text("详情", style = MaterialTheme.typography.labelMedium, color = colors.onErrorContainer)
                            }
                        }
                    }
                }

                TrackExportState.Idle, TrackExportState.Cancelled -> Unit
            }
        }
    }
}

@Composable
private fun ExportSummaryCard(finished: ExportRunState.Finished) {
    val colors = MaterialTheme.colorScheme
    val failed = finished.failed > 0
    val container = when {
        !failed && !finished.cancelled -> colors.primaryContainer
        failed && finished.exported == 0 -> colors.errorContainer
        else -> colors.secondaryContainer
    }
    val content = when (container) {
        colors.primaryContainer -> colors.onPrimaryContainer
        colors.errorContainer -> colors.onErrorContainer
        else -> colors.onSecondaryContainer
    }
    val icon = when {
        finished.cancelled -> Icons.Rounded.Info
        failed -> Icons.Rounded.ErrorOutline
        else -> Icons.Rounded.CheckCircle
    }
    val title = when {
        finished.cancelled -> "已取消导出"
        failed && finished.exported == 0 -> "这次没有导出成功"
        failed -> "部分导出完成"
        else -> "导出完成"
    }
    val detail = when {
        finished.cancelled -> "已保存的 ${finished.exported} 首仍留在「${finished.destinationName}」。"
        failed && finished.exported == 0 -> "${finished.failed} 首需要处理，点开失败的曲目查看原因后可重新导出。"
        failed -> "已将 ${finished.exported} 首保存到「${finished.destinationName}」，${finished.failed} 首未成功。"
        else -> "${finished.exported} 首全部保存到「${finished.destinationName}」了。"
    }
    Surface(shape = RoundedCornerShape(28.dp), color = container, modifier = Modifier.fillMaxWidth()) {
        Row(modifier = Modifier.padding(16.dp), verticalAlignment = Alignment.Top) {
            Box(
                modifier = Modifier.size(38.dp).clip(CircleShape).background(content.copy(alpha = 0.11f)),
                contentAlignment = Alignment.Center,
            ) {
                Icon(icon, contentDescription = null, tint = content, modifier = Modifier.size(21.dp))
            }
            Spacer(Modifier.width(11.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(title, style = MaterialTheme.typography.titleMedium, color = content)
                Spacer(Modifier.height(3.dp))
                Text(detail, style = MaterialTheme.typography.bodySmall, color = content.copy(alpha = 0.86f))
            }
        }
    }
}

@Composable
private fun ExportSettingsCard(
    state: BMusicDownloaderUiState,
    onFormatChange: (AudioFormat) -> Unit,
    onChooseDestination: () -> Unit,
    onEmbedCoverChange: (Boolean) -> Unit,
    onEmbedLyricsChange: (Boolean) -> Unit,
) {
    val colors = MaterialTheme.colorScheme
    Surface(
        shape = RoundedCornerShape(32.dp),
        color = colors.surfaceContainerLow,
        border = BorderStroke(1.dp, colors.outlineVariant.copy(alpha = 0.55f)),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(modifier = Modifier.padding(18.dp)) {
            Text("输出格式", style = MaterialTheme.typography.labelLarge, color = colors.onSurfaceVariant)
            Spacer(Modifier.height(9.dp))
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                FormatChoice(
                    title = "MP3",
                    detail = "320 kbps",
                    hint = "兼容性最好",
                    selected = state.format == AudioFormat.MP3,
                    enabled = !state.isExporting,
                    onClick = { onFormatChange(AudioFormat.MP3) },
                    modifier = Modifier.weight(1f),
                )
                FormatChoice(
                    title = "M4A",
                    detail = "AAC 256 kbps",
                    hint = "更小巧的 AAC",
                    selected = state.format == AudioFormat.M4A,
                    enabled = !state.isExporting,
                    onClick = { onFormatChange(AudioFormat.M4A) },
                    modifier = Modifier.weight(1f),
                )
            }

            Spacer(Modifier.height(17.dp))
            HorizontalDivider(color = colors.outlineVariant.copy(alpha = 0.5f))
            Spacer(Modifier.height(12.dp))

            Surface(
                onClick = onChooseDestination,
                enabled = !state.isExporting,
                shape = RoundedCornerShape(22.dp),
                color = colors.surfaceContainer,
                modifier = Modifier.fillMaxWidth(),
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth().padding(horizontal = 13.dp, vertical = 12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Box(
                        modifier = Modifier.size(40.dp).clip(RoundedCornerShape(14.dp)).background(colors.primaryContainer),
                        contentAlignment = Alignment.Center,
                    ) {
                        Icon(Icons.Rounded.FolderOpen, contentDescription = null, tint = colors.onPrimaryContainer, modifier = Modifier.size(21.dp))
                    }
                    Spacer(Modifier.width(11.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text("保存到", style = MaterialTheme.typography.labelSmall, color = colors.onSurfaceVariant)
                        Text(
                            text = state.destination?.name ?: "选择保存目录",
                            style = MaterialTheme.typography.titleSmall,
                            color = colors.onSurface,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                        Text(
                            "重名会自动编号，不覆盖原文件",
                            style = MaterialTheme.typography.bodySmall,
                            color = colors.onSurfaceVariant,
                        )
                    }
                    Icon(Icons.Rounded.ChevronRight, contentDescription = null, tint = colors.onSurfaceVariant, modifier = Modifier.size(22.dp))
                }
            }

            Spacer(Modifier.height(11.dp))
            SettingToggleRow(
                title = "内嵌封面",
                description = "把所选封面写进 MP3 / M4A 文件",
                checked = state.embedCover,
                enabled = !state.isExporting,
                onCheckedChange = onEmbedCoverChange,
            )
            HorizontalDivider(color = colors.outlineVariant.copy(alpha = 0.42f), modifier = Modifier.padding(start = 4.dp, end = 4.dp))
            SettingToggleRow(
                title = "歌词烧录",
                description = if (state.format == AudioFormat.MP3) {
                    "写入 LRC 歌词，并烧录 SYLT 逐句歌词"
                } else {
                    "写入带时间戳的 LRC 歌词（©lyr）"
                },
                checked = state.embedLyrics,
                enabled = !state.isExporting,
                onCheckedChange = onEmbedLyricsChange,
            )
        }
    }
}

@Composable
private fun FormatChoice(
    title: String,
    detail: String,
    hint: String,
    selected: Boolean,
    enabled: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = MaterialTheme.colorScheme
    val container = if (selected) colors.primaryContainer else colors.surfaceContainerHigh
    val content = if (selected) colors.onPrimaryContainer else colors.onSurface
    Surface(
        onClick = onClick,
        enabled = enabled,
        shape = RoundedCornerShape(23.dp),
        color = container,
        contentColor = content,
        border = if (selected) BorderStroke(1.5.dp, colors.primary.copy(alpha = 0.65f)) else null,
        modifier = modifier.alpha(if (enabled) 1f else 0.62f),
    ) {
        Column(modifier = Modifier.padding(horizontal = 13.dp, vertical = 12.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(title, style = MaterialTheme.typography.headlineSmall, color = content, fontWeight = FontWeight.Bold)
                Spacer(Modifier.weight(1f))
                Box(
                    modifier = Modifier
                        .size(19.dp)
                        .clip(CircleShape)
                        .background(if (selected) colors.primary else Color.Transparent)
                        .border(1.5.dp, if (selected) colors.primary else colors.outline, CircleShape),
                    contentAlignment = Alignment.Center,
                ) {
                    if (selected) Icon(Icons.Rounded.Check, contentDescription = null, tint = colors.onPrimary, modifier = Modifier.size(13.dp))
                }
            }
            Spacer(Modifier.height(3.dp))
            Text(detail, style = MaterialTheme.typography.labelMedium, color = content.copy(alpha = 0.9f))
            Text(hint, style = MaterialTheme.typography.labelSmall, color = content.copy(alpha = 0.68f))
        }
    }
}

@Composable
private fun SettingToggleRow(
    title: String,
    description: String,
    checked: Boolean,
    enabled: Boolean,
    onCheckedChange: (Boolean) -> Unit,
) {
    val colors = MaterialTheme.colorScheme
    Row(
        modifier = Modifier.fillMaxWidth().padding(vertical = 7.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(title, style = MaterialTheme.typography.titleSmall, color = colors.onSurface)
            Text(description, style = MaterialTheme.typography.bodySmall, color = colors.onSurfaceVariant)
        }
        Spacer(Modifier.width(10.dp))
        Switch(checked = checked, onCheckedChange = onCheckedChange, enabled = enabled)
    }
}

@Composable
fun ExportDock(
    state: BMusicDownloaderUiState,
    onStart: () -> Unit,
    onCancel: () -> Unit,
    onChooseDestination: () -> Unit,
) {
    val colors = MaterialTheme.colorScheme
    Surface(
        shape = RoundedCornerShape(topStart = 32.dp, topEnd = 32.dp),
        color = colors.surfaceContainerLow,
        tonalElevation = 4.dp,
        shadowElevation = 14.dp,
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(
            modifier = Modifier.navigationBarsPadding().padding(start = 20.dp, end = 20.dp, top = 13.dp, bottom = 13.dp),
        ) {
            val run = state.exportRun
            if (run is ExportRunState.Running) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = if (run.completed >= run.total) "正在收尾…" else "正在导出 ${run.completed + 1} / ${run.total}",
                            style = MaterialTheme.typography.titleMedium,
                            color = colors.onSurface,
                        )
                        val current = state.tracks.firstOrNull { it.id == run.currentId }?.outputName ?: "准备下一首"
                        Text(current, style = MaterialTheme.typography.bodySmall, color = colors.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    }
                    Spacer(Modifier.width(10.dp))
                    OutlinedButton(
                        onClick = onCancel,
                        shape = CircleShape,
                        contentPadding = PaddingValues(horizontal = 15.dp, vertical = 8.dp),
                        modifier = Modifier.height(44.dp),
                    ) {
                        Icon(Icons.Rounded.Close, contentDescription = null, modifier = Modifier.size(17.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("取消", style = MaterialTheme.typography.labelLarge)
                    }
                }
                Spacer(Modifier.height(10.dp))
                val current = run.currentProgress ?: 0f
                val overall = ((run.completed + current) / run.total.toFloat()).coerceIn(0f, 0.99f)
                WavyProgressIndicator(
                    progress = overall,
                    modifier = Modifier.fillMaxWidth().height(11.dp),
                    color = colors.primary,
                    trackColor = colors.primaryContainer,
                )
            } else {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = if (state.selectedCount > 0) "已选 ${state.selectedCount} 首" else "还没有勾选曲目",
                            style = MaterialTheme.typography.titleMedium,
                            color = colors.onSurface,
                        )
                        val details = buildString {
                            append(state.format.label).append(" · ").append(state.format.detail)
                            state.destination?.let { append("  ·  ").append(it.name) }
                        }
                        Text(details, style = MaterialTheme.typography.labelSmall, color = colors.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    }
                    Spacer(Modifier.width(10.dp))
                    if (state.destination == null) {
                        Button(
                            onClick = onChooseDestination,
                            enabled = !state.isExporting && !state.isImporting,
                            shape = CircleShape,
                            contentPadding = PaddingValues(horizontal = 18.dp, vertical = 12.dp),
                            modifier = Modifier.height(50.dp),
                        ) {
                            Icon(Icons.Rounded.FolderOpen, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("先选目录", style = MaterialTheme.typography.labelLarge)
                        }
                    } else {
                        Button(
                            onClick = onStart,
                            enabled = state.canStartExport,
                            shape = CircleShape,
                            contentPadding = PaddingValues(horizontal = 20.dp, vertical = 12.dp),
                            modifier = Modifier.height(50.dp),
                            colors = ButtonDefaults.buttonColors(containerColor = colors.primary, contentColor = colors.onPrimary),
                        ) {
                            Icon(Icons.Rounded.Download, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("开始导出", style = MaterialTheme.typography.labelLarge)
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun PrivacyFooter() {
    val colors = MaterialTheme.colorScheme
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.Center, modifier = Modifier.fillMaxWidth()) {
        Icon(Icons.Rounded.Lock, contentDescription = null, tint = colors.onSurfaceVariant.copy(alpha = 0.8f), modifier = Modifier.size(13.dp))
        Spacer(Modifier.width(5.dp))
        Text("全部在本机完成 · 应用没有联网权限", style = MaterialTheme.typography.labelSmall, color = colors.onSurfaceVariant)
    }
}
