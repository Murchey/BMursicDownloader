package com.bmursic.bmusicdownloader.data

import com.bmursic.bmusicdownloader.core.model.CacheTrack
import org.junit.Assert.assertEquals
import org.junit.Test

class TrackDraftMetadataTest {
    private val track = CacheTrack(
        id = "av1",
        title = "视频标题",
        partTitle = "",
        uploader = "UP 主",
        audioPath = "/tmp/audio.m4s",
        coverPath = "/tmp/cover.jpg",
        subtitles = emptyList(),
        durationMs = 1_000L,
        videoId = "av1",
    )

    @Test
    fun `metadata defaults to file name uploader and album`() {
        val draft = TrackDraft(track = track, outputName = "导出的歌曲")

        assertEquals("导出的歌曲", draft.effectiveMetadataTitle)
        assertEquals("UP 主", draft.effectiveMetadataArtist)
        assertEquals("BMusicDownloader", draft.effectiveMetadataAlbum)
        assertEquals("/tmp/cover.jpg", draft.effectiveCoverPath(embedCover = true))
    }

    @Test
    fun `advanced overrides replace tags without changing output file name`() {
        val draft = TrackDraft(track = track, outputName = "导出的歌曲").copy(
            metadataTitleOverride = "  自定义歌名  ",
            metadataArtistOverride = "歌手 A",
            metadataAlbumOverride = "专辑 B",
            cacheCoverCropPath = "/tmp/cropped.jpg",
        )

        assertEquals("导出的歌曲", draft.outputName)
        assertEquals("自定义歌名", draft.effectiveMetadataTitle)
        assertEquals("歌手 A", draft.effectiveMetadataArtist)
        assertEquals("专辑 B", draft.effectiveMetadataAlbum)
        assertEquals("/tmp/cropped.jpg", draft.effectiveCoverPath(embedCover = true))
        assertEquals(null, draft.effectiveCoverPath(embedCover = false))
    }

    @Test
    fun `blank title follows the file name while blank artist and album omit their tags`() {
        val draft = TrackDraft(track = track, outputName = "歌名跟随").copy(
            metadataTitleOverride = "   ",
            metadataArtistOverride = "",
            metadataAlbumOverride = " ",
        )

        assertEquals("歌名跟随", draft.effectiveMetadataTitle)
        assertEquals("", draft.effectiveMetadataArtist)
        assertEquals("", draft.effectiveMetadataAlbum)
    }
}

