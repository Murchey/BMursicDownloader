package com.bmursic.bmusicdownloader.ui

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Block
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Crop
import androidx.compose.material.icons.rounded.ExpandLess
import androidx.compose.material.icons.rounded.ExpandMore
import androidx.compose.material.icons.rounded.PhotoLibrary
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Subtitles
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material3.BottomSheetDefaults
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.bmursic.bmusicdownloader.core.model.AudioFormat
import com.bmursic.bmusicdownloader.core.text.OutputNaming
import com.bmursic.bmusicdownloader.data.CoverChoice
import com.bmursic.bmusicdownloader.data.DEFAULT_ALBUM
import com.bmursic.bmusicdownloader.data.LyricsChoice
import com.bmursic.bmusicdownloader.data.TrackDraft
import com.bmursic.bmusicdownloader.ui.components.TrackArtwork
import java.util.Locale
import androidx.compose.foundation.text.KeyboardOptions

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun TrackEditorSheet(
    draft: TrackDraft,
    format: AudioFormat,
    embedCover: Boolean,
    embedLyrics: Boolean,
    onSave: (TrackDraft) -> Unit,
    onDismiss: () -> Unit,
    onRequestCustomCover: (String) -> Unit,
    onRequestLyricsFile: (String) -> Unit,
    onRequestCoverCrop: (String, CoverChoice, String) -> Unit,
    onResetCacheCoverCrop: (String) -> Unit,
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    var outputName by rememberSaveable(draft.id) { mutableStateOf(draft.outputName) }
    var selected by rememberSaveable(draft.id) { mutableStateOf(draft.selected) }
    var coverChoice by rememberSaveable(draft.id) { mutableStateOf(draft.coverChoice) }
    var lyricsChoice by rememberSaveable(draft.id) { mutableStateOf(draft.lyricsChoice) }
    var metadataExpanded by rememberSaveable(draft.id) {
        mutableStateOf(
            draft.metadataTitleOverride != null || draft.metadataArtistOverride != null || draft.metadataAlbumOverride != null,
        )
    }
    var titleOverride by rememberSaveable(draft.id) { mutableStateOf(draft.metadataTitleOverride) }
    var artistOverride by rememberSaveable(draft.id) { mutableStateOf(draft.metadataArtistOverride) }
    var albumOverride by rememberSaveable(draft.id) { mutableStateOf(draft.metadataAlbumOverride) }
    val trimmedName = outputName.trim()
    val nameError = remember(trimmedName) { OutputNaming.validate(trimmedName) }

    // A newly picked custom cover is imported asynchronously by the ViewModel; adopt it here.
    LaunchedEffect(draft.customCoverPath, draft.coverChoice) {
        if (draft.customCoverPath != null && draft.coverChoice == CoverChoice.CUSTOM) {
            coverChoice = CoverChoice.CUSTOM
        }
    }

    // A newly picked .lrc file is parsed asynchronously by the ViewModel; adopt its source choice here.
    LaunchedEffect(draft.customLyrics, draft.lyricsChoice) {
        if (draft.customLyrics != null && draft.lyricsChoice == LyricsChoice.CUSTOM) {
            lyricsChoice = LyricsChoice.CUSTOM
        }
    }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        shape = RoundedCornerShape(topStart = 38.dp, topEnd = 38.dp),
        containerColor = MaterialTheme.colorScheme.surface,
        tonalElevation = 2.dp,
        dragHandle = { BottomSheetDefaults.DragHandle(color = MaterialTheme.colorScheme.outlineVariant) },
    ) {
        val colors = MaterialTheme.colorScheme
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .imePadding()
                .navigationBarsPadding()
                .padding(horizontal = 24.dp)
                .padding(bottom = 22.dp),
        ) {
            Text(
                text = "TRACK EDITOR",
                style = MaterialTheme.typography.labelSmall,
                color = colors.primary,
                fontWeight = FontWeight.Bold,
                letterSpacing = 1.6.sp,
            )
            Spacer(Modifier.height(4.dp))
            Text("改一个喜欢的名字", style = MaterialTheme.typography.headlineMedium, color = colors.onSurface)
            Spacer(Modifier.height(14.dp))

            Row(verticalAlignment = Alignment.CenterVertically) {
                TrackArtwork(
                    path = draft.track.coverPath,
                    modifier = Modifier.size(62.dp),
                    targetPx = 192,
                )
                Spacer(Modifier.width(12.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text("原始缓存", style = MaterialTheme.typography.labelSmall, color = colors.onSurfaceVariant)
                    Text(
                        draft.track.displayTitle,
                        style = MaterialTheme.typography.titleSmall,
                        color = colors.onSurface,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Text(
                        listOf(draft.track.uploader.ifBlank { "未知 UP 主" }, draft.track.durationLabel).joinToString(" · "),
                        style = MaterialTheme.typography.labelSmall,
                        color = colors.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }

            Spacer(Modifier.height(16.dp))
            OutlinedTextField(
                value = outputName,
                onValueChange = { if (it.length <= 140) outputName = it },
                modifier = Modifier.fillMaxWidth(),
                singleLine = true,
                label = { Text("导出文件名") },
                suffix = { Text(".${format.extension}", color = colors.primary, fontWeight = FontWeight.SemiBold) },
                isError = nameError != null,
                supportingText = {
                    Text(nameError ?: "只作为导出文件名；写入音频的歌曲标题可在下方高级选项中修改")
                },
                shape = RoundedCornerShape(20.dp),
                textStyle = MaterialTheme.typography.titleMedium,
                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
            )

            Spacer(Modifier.height(10.dp))
            AdvancedMetadataSection(
                expanded = metadataExpanded,
                onToggle = { metadataExpanded = !metadataExpanded },
                filename = trimmedName,
                defaultArtist = draft.track.uploader.trim(),
                titleOverride = titleOverride,
                artistOverride = artistOverride,
                albumOverride = albumOverride,
                onTitleOverrideChange = { titleOverride = it },
                onArtistOverrideChange = { artistOverride = it },
                onAlbumOverrideChange = { albumOverride = it },
            )

            Spacer(Modifier.height(14.dp))
            HorizontalDivider(color = colors.outlineVariant.copy(alpha = 0.55f))
            Spacer(Modifier.height(15.dp))

            Text("封面", style = MaterialTheme.typography.titleMedium, color = colors.onSurface)
            Text("选择会写进音频文件的专辑图", style = MaterialTheme.typography.bodySmall, color = colors.onSurfaceVariant)
            Spacer(Modifier.height(9.dp))
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                if (draft.track.coverPath != null) {
                    CoverOptionCard(
                        label = if (draft.cacheCoverCropPath != null) "缓存·已裁剪" else "缓存封面",
                        selected = coverChoice == CoverChoice.CACHE,
                        onClick = { coverChoice = CoverChoice.CACHE },
                        modifier = Modifier.weight(1f),
                        artworkPath = draft.cacheCoverCropPath ?: draft.track.coverPath,
                    )
                }
                CoverOptionCard(
                    label = "自定义",
                    selected = coverChoice == CoverChoice.CUSTOM && draft.customCoverPath != null,
                    onClick = {
                        if (draft.customCoverPath != null) coverChoice = CoverChoice.CUSTOM
                        else onRequestCustomCover(draft.id)
                    },
                    modifier = Modifier.weight(1f),
                    artworkPath = draft.customCoverPath,
                    icon = Icons.Rounded.PhotoLibrary,
                )
                CoverOptionCard(
                    label = "不用封面",
                    selected = coverChoice == CoverChoice.NONE,
                    onClick = { coverChoice = CoverChoice.NONE },
                    modifier = Modifier.weight(1f),
                    icon = Icons.Rounded.Block,
                )
            }
            val activeCoverPath = when (coverChoice) {
                CoverChoice.CACHE -> draft.track.coverPath
                CoverChoice.CUSTOM -> draft.customCoverPath
                CoverChoice.NONE -> null
            }
            if (activeCoverPath != null) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    TextButton(
                        onClick = { onRequestCoverCrop(draft.id, coverChoice, activeCoverPath) },
                        contentPadding = PaddingValues(horizontal = 4.dp, vertical = 2.dp),
                    ) {
                        Icon(Icons.Rounded.Crop, contentDescription = null, modifier = Modifier.size(17.dp))
                        Spacer(Modifier.width(5.dp))
                        Text(
                            when {
                                coverChoice == CoverChoice.CACHE && draft.cacheCoverCropPath != null -> "重新裁剪封面"
                                coverChoice == CoverChoice.CUSTOM -> "裁剪自定义封面"
                                else -> "裁剪缓存封面"
                            },
                            style = MaterialTheme.typography.labelMedium,
                        )
                    }
                    if (coverChoice == CoverChoice.CACHE && draft.cacheCoverCropPath != null) {
                        TextButton(
                            onClick = { onResetCacheCoverCrop(draft.id) },
                            contentPadding = PaddingValues(horizontal = 6.dp, vertical = 2.dp),
                        ) {
                            Text("恢复原封面", style = MaterialTheme.typography.labelMedium)
                        }
                    }
                }
            }
            if (draft.customCoverPath != null) {
                TextButton(
                    onClick = { onRequestCustomCover(draft.id) },
                    contentPadding = PaddingValues(horizontal = 4.dp, vertical = 2.dp),
                ) {
                    Text("更换自定义图片", style = MaterialTheme.typography.labelMedium)
                }
            }
            if (coverChoice == CoverChoice.CACHE && draft.cacheCoverCropPath != null) {
                Text(
                    "当前使用裁剪后的缓存封面；原缓存图片不会被修改。",
                    style = MaterialTheme.typography.labelSmall,
                    color = colors.onSurfaceVariant,
                )
            }
            if (!embedCover) {
                Text(
                    "导出设置里的「内嵌封面」已关闭，本次不会写入封面。",
                    style = MaterialTheme.typography.labelSmall,
                    color = colors.secondary,
                )
            }

            Spacer(Modifier.height(14.dp))
            HorizontalDivider(color = colors.outlineVariant.copy(alpha = 0.55f))
            Spacer(Modifier.height(15.dp))

            LyricsSection(
                draft = draft,
                format = format,
                embedLyrics = embedLyrics,
                selectedChoice = lyricsChoice,
                onChoiceChange = { lyricsChoice = it },
                onRequestLyricsFile = { onRequestLyricsFile(draft.id) },
            )

            Spacer(Modifier.height(15.dp))
            HorizontalDivider(color = colors.outlineVariant.copy(alpha = 0.55f))
            Spacer(Modifier.height(8.dp))
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(modifier = Modifier.weight(1f)) {
                    Text("加入本次导出", style = MaterialTheme.typography.titleSmall, color = colors.onSurface)
                    Text("取消后仍保留在列表里", style = MaterialTheme.typography.bodySmall, color = colors.onSurfaceVariant)
                }
                Switch(checked = selected, onCheckedChange = { selected = it })
            }

            Spacer(Modifier.height(16.dp))
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedButton(
                    onClick = onDismiss,
                    shape = CircleShape,
                    modifier = Modifier.weight(1f).height(52.dp),
                ) {
                    Text("取消", style = MaterialTheme.typography.labelLarge)
                }
                Button(
                    onClick = {
                        onSave(
                            draft.copy(
                                outputName = trimmedName,
                                selected = selected,
                                coverChoice = coverChoice,
                                lyricsChoice = when (lyricsChoice) {
                                    LyricsChoice.CACHE -> if (draft.track.defaultSubtitle != null) LyricsChoice.CACHE else LyricsChoice.NONE
                                    LyricsChoice.CUSTOM -> if (draft.customLyrics != null) LyricsChoice.CUSTOM else LyricsChoice.NONE
                                    LyricsChoice.NONE -> LyricsChoice.NONE
                                },
                                customCoverPath = draft.customCoverPath,
                                cacheCoverCropPath = draft.cacheCoverCropPath,
                                customLyrics = draft.customLyrics,
                                metadataTitleOverride = cleanMetadata(titleOverride)?.takeIf {
                                    it.isNotEmpty() && it != trimmedName
                                },
                                metadataArtistOverride = cleanMetadata(artistOverride)?.takeIf {
                                    it != draft.track.uploader.trim()
                                },
                                metadataAlbumOverride = cleanMetadata(albumOverride)?.takeIf {
                                    it != DEFAULT_ALBUM
                                },
                            ),
                        )
                    },
                    enabled = nameError == null,
                    shape = CircleShape,
                    modifier = Modifier.weight(1f).height(52.dp),
                ) {
                    Icon(Icons.Rounded.Check, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(5.dp))
                    Text("保存修改", style = MaterialTheme.typography.labelLarge)
                }
            }
            Spacer(Modifier.height(6.dp))
        }
    }
}

@Composable
private fun AdvancedMetadataSection(
    expanded: Boolean,
    onToggle: () -> Unit,
    filename: String,
    defaultArtist: String,
    titleOverride: String?,
    artistOverride: String?,
    albumOverride: String?,
    onTitleOverrideChange: (String?) -> Unit,
    onArtistOverrideChange: (String?) -> Unit,
    onAlbumOverrideChange: (String?) -> Unit,
) {
    val colors = MaterialTheme.colorScheme
    Surface(
        onClick = onToggle,
        shape = RoundedCornerShape(20.dp),
        color = colors.surfaceContainerLow,
        border = BorderStroke(1.dp, colors.outlineVariant.copy(alpha = 0.5f)),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(start = 13.dp, end = 10.dp, top = 10.dp, bottom = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Icon(Icons.Rounded.Tune, contentDescription = null, tint = colors.primary, modifier = Modifier.size(20.dp))
            Spacer(Modifier.width(10.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text("高级选项", style = MaterialTheme.typography.titleSmall, color = colors.onSurface)
                Text(
                    if (expanded) "仅改变写入音频的标签，不会重命名文件" else "歌曲标题、艺术家、专辑标签",
                    style = MaterialTheme.typography.bodySmall,
                    color = colors.onSurfaceVariant,
                )
            }
            Icon(
                if (expanded) Icons.Rounded.ExpandLess else Icons.Rounded.ExpandMore,
                contentDescription = if (expanded) "收起高级选项" else "展开高级选项",
                tint = colors.onSurfaceVariant,
                modifier = Modifier.size(22.dp),
            )
        }
    }
    if (expanded) {
        Spacer(Modifier.height(10.dp))
        MetadataField(
            value = titleOverride ?: filename,
            onValueChange = onTitleOverrideChange,
            label = "歌曲标题",
            supporting = "写入 title 标签；留空或恢复默认时跟随导出文件名",
            onReset = if (titleOverride != null) ({ onTitleOverrideChange(null) }) else null,
        )
        Spacer(Modifier.height(4.dp))
        MetadataField(
            value = artistOverride ?: defaultArtist,
            onValueChange = onArtistOverrideChange,
            label = "艺术家",
            supporting = if (defaultArtist.isBlank()) {
                "缓存未提供艺术家；留空则不写入 artist 标签"
            } else {
                "缓存默认：$defaultArtist；清空后不写入 artist 标签"
            },
            onReset = if (artistOverride != null) ({ onArtistOverrideChange(null) }) else null,
        )
        Spacer(Modifier.height(4.dp))
        MetadataField(
            value = albumOverride ?: DEFAULT_ALBUM,
            onValueChange = onAlbumOverrideChange,
            label = "专辑",
            supporting = "留空则不写入 album 标签",
            onReset = if (albumOverride != null) ({ onAlbumOverrideChange(null) }) else null,
        )
        Spacer(Modifier.height(2.dp))
    }
}

@Composable
private fun MetadataField(
    value: String,
    onValueChange: (String) -> Unit,
    label: String,
    supporting: String,
    onReset: (() -> Unit)?,
) {
    val colors = MaterialTheme.colorScheme
    OutlinedTextField(
        value = value,
        onValueChange = { input ->
            if (input.length <= 120) onValueChange(input.replace('\n', ' ').replace('\r', ' '))
        },
        modifier = Modifier.fillMaxWidth(),
        singleLine = true,
        label = { Text(label) },
        supportingText = { Text(supporting) },
        trailingIcon = if (onReset != null) {
            {
                IconButton(onClick = onReset, modifier = Modifier.size(38.dp)) {
                    Icon(Icons.Rounded.Refresh, contentDescription = "恢复默认$label", modifier = Modifier.size(19.dp))
                }
            }
        } else null,
        shape = RoundedCornerShape(20.dp),
        textStyle = MaterialTheme.typography.titleSmall,
    )
}

private fun cleanMetadata(raw: String?): String? {
    if (raw == null) return null
    return raw.replace(Regex("[\\u0000-\\u001F\\u007F]"), " ")
        .replace(Regex("\\s+"), " ")
        .trim()
}

@Composable
private fun LyricsSection(
    draft: TrackDraft,
    format: AudioFormat,
    embedLyrics: Boolean,
    selectedChoice: LyricsChoice,
    onChoiceChange: (LyricsChoice) -> Unit,
    onRequestLyricsFile: () -> Unit,
) {
    val colors = MaterialTheme.colorScheme
    val subtitle = draft.track.defaultSubtitle
    val custom = draft.customLyrics
    val activeCues = when (selectedChoice) {
        LyricsChoice.CACHE -> subtitle?.cues
        LyricsChoice.CUSTOM -> custom?.cues
        LyricsChoice.NONE -> null
    }

    Text("歌词烧录", style = MaterialTheme.typography.titleMedium, color = colors.onSurface)
    Spacer(Modifier.height(2.dp))
    Text(
        if (format == AudioFormat.MP3) {
            "缓存字幕或 LRC 文件都能烧录；MP3 写入逐句同步的 SYLT，并保留 LRC 文本歌词。"
        } else {
            "缓存字幕或 LRC 文件都能烧录；M4A 写入带时间戳的 LRC 文本歌词。"
        },
        style = MaterialTheme.typography.bodySmall,
        color = colors.onSurfaceVariant,
    )
    if (!embedLyrics) {
        Spacer(Modifier.height(8.dp))
        Surface(shape = RoundedCornerShape(16.dp), color = colors.secondaryContainer, modifier = Modifier.fillMaxWidth()) {
            Row(modifier = Modifier.padding(horizontal = 11.dp, vertical = 9.dp), verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Rounded.Subtitles, contentDescription = null, tint = colors.onSecondaryContainer, modifier = Modifier.size(17.dp))
                Spacer(Modifier.width(7.dp))
                Text(
                    "导出设置里的「歌词烧录」已关闭，本次不会写入歌词。",
                    style = MaterialTheme.typography.labelSmall,
                    color = colors.onSecondaryContainer,
                )
            }
        }
    }
    Spacer(Modifier.height(9.dp))
    if (subtitle != null) {
        LyricChoiceRow(
            selected = selectedChoice == LyricsChoice.CACHE,
            title = "缓存字幕",
            detail = "${subtitle.label} · ${subtitle.cues.size} 句",
            onClick = { onChoiceChange(LyricsChoice.CACHE) },
        )
        Spacer(Modifier.height(6.dp))
    }
    if (custom != null) {
        LyricChoiceRow(
            selected = selectedChoice == LyricsChoice.CUSTOM,
            title = "自定义 LRC",
            detail = "${custom.fileName} · ${custom.cues.size} 句",
            onClick = { onChoiceChange(LyricsChoice.CUSTOM) },
        )
        Spacer(Modifier.height(6.dp))
    }
    LyricChoiceRow(
        selected = selectedChoice == LyricsChoice.NONE,
        title = "不烧录歌词",
        detail = "只导出音频与封面",
        onClick = { onChoiceChange(LyricsChoice.NONE) },
    )
    Spacer(Modifier.height(4.dp))
    TextButton(
        onClick = onRequestLyricsFile,
        contentPadding = PaddingValues(horizontal = 4.dp, vertical = 2.dp),
    ) {
        Icon(Icons.Rounded.Subtitles, contentDescription = null, modifier = Modifier.size(17.dp))
        Spacer(Modifier.width(6.dp))
        Text(if (custom == null) "选择 LRC 歌词文件" else "更换 LRC 歌词文件", style = MaterialTheme.typography.labelMedium)
    }
    if (activeCues != null) {
        Spacer(Modifier.height(3.dp))
        SubtitlePreview(activeCues)
    }
}

@Composable
private fun LyricChoiceRow(
    selected: Boolean,
    title: String,
    detail: String,
    onClick: () -> Unit,
) {
    val colors = MaterialTheme.colorScheme
    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(20.dp),
        color = if (selected) colors.primaryContainer else colors.surfaceContainerLow,
        border = BorderStroke(
            if (selected) 1.5.dp else 1.dp,
            if (selected) colors.primary else colors.outlineVariant.copy(alpha = 0.5f),
        ),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(start = 12.dp, end = 12.dp, top = 10.dp, bottom = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Icon(
                Icons.Rounded.Subtitles,
                contentDescription = null,
                tint = if (selected) colors.onPrimaryContainer else colors.onSurfaceVariant,
                modifier = Modifier.size(19.dp),
            )
            Spacer(Modifier.width(9.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    title,
                    style = MaterialTheme.typography.titleSmall,
                    color = if (selected) colors.onPrimaryContainer else colors.onSurface,
                )
                Text(
                    detail,
                    style = MaterialTheme.typography.bodySmall,
                    color = if (selected) colors.onPrimaryContainer.copy(alpha = 0.82f) else colors.onSurfaceVariant,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            Spacer(Modifier.width(8.dp))
            Box(
                modifier = Modifier
                    .size(20.dp)
                    .clip(CircleShape)
                    .background(if (selected) colors.primary else colors.surfaceContainerLow)
                    .border(1.5.dp, if (selected) colors.primary else colors.outline, CircleShape),
                contentAlignment = Alignment.Center,
            ) {
                if (selected) {
                    Icon(Icons.Rounded.Check, contentDescription = null, tint = colors.onPrimary, modifier = Modifier.size(13.dp))
                }
            }
        }
    }
}

@Composable
private fun CoverOptionCard(
    label: String,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    artworkPath: String? = null,
    icon: ImageVector? = null,
) {
    val colors = MaterialTheme.colorScheme
    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(21.dp),
        color = if (selected) colors.primaryContainer else colors.surfaceContainerHigh,
        border = BorderStroke(
            if (selected) 2.dp else 1.dp,
            if (selected) colors.primary else colors.outlineVariant.copy(alpha = 0.55f),
        ),
        modifier = modifier.height(99.dp),
    ) {
        Box(modifier = Modifier.fillMaxSize()) {
            Column(
                modifier = Modifier.fillMaxSize().padding(start = 8.dp, end = 8.dp, top = 8.dp, bottom = 6.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                Box(
                    modifier = Modifier.fillMaxWidth().height(52.dp).clip(RoundedCornerShape(15.dp)).background(colors.surface.copy(alpha = 0.62f)),
                    contentAlignment = Alignment.Center,
                ) {
                    if (artworkPath != null) {
                        TrackArtwork(
                            path = artworkPath,
                            modifier = Modifier.fillMaxSize(),
                            shape = RoundedCornerShape(15.dp),
                            targetPx = 128,
                        )
                    } else if (icon != null) {
                        Icon(icon, contentDescription = null, tint = colors.onSurfaceVariant, modifier = Modifier.size(24.dp))
                    }
                }
                Spacer(Modifier.height(5.dp))
                Text(
                    label,
                    style = MaterialTheme.typography.labelSmall,
                    color = if (selected) colors.onPrimaryContainer else colors.onSurfaceVariant,
                    textAlign = TextAlign.Center,
                    maxLines = 1,
                )
            }
            if (selected) {
                Box(
                    modifier = Modifier.align(Alignment.TopEnd).padding(6.dp).size(19.dp).clip(CircleShape).background(colors.primary),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(Icons.Rounded.Check, contentDescription = null, tint = colors.onPrimary, modifier = Modifier.size(13.dp))
                }
            }
        }
    }
}

@Composable
private fun SubtitlePreview(cues: List<com.bmursic.bmusicdownloader.core.model.SubtitleCue>) {
    val colors = MaterialTheme.colorScheme
    Surface(shape = RoundedCornerShape(20.dp), color = colors.surfaceContainerHigh, modifier = Modifier.fillMaxWidth()) {
        Column(modifier = Modifier.padding(horizontal = 13.dp, vertical = 10.dp)) {
            cues.take(2).forEach { cue ->
                Row(verticalAlignment = Alignment.Top, modifier = Modifier.padding(vertical = 2.dp)) {
                    Text(
                        text = formatCueTime(cue.startMs),
                        style = MaterialTheme.typography.labelSmall,
                        color = colors.primary,
                        fontWeight = FontWeight.SemiBold,
                    )
                    Spacer(Modifier.width(8.dp))
                    Text(
                        text = cue.text,
                        style = MaterialTheme.typography.bodySmall,
                        color = colors.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f),
                    )
                }
            }
            if (cues.size > 2) {
                Spacer(Modifier.height(3.dp))
                Text("还有 ${cues.size - 2} 句歌词…", style = MaterialTheme.typography.labelSmall, color = colors.onSurfaceVariant)
            }
        }
    }
}

private fun formatCueTime(ms: Long): String {
    val totalSeconds = ms.coerceAtLeast(0L) / 1000L
    return String.format(Locale.ROOT, "%02d:%02d", totalSeconds / 60L, totalSeconds % 60L)
}
