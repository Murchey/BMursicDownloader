package com.bmursic.bmusicdownloader.core.scan

import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import java.io.File
import java.nio.file.Files

class BiliCacheReaderTest {
    private lateinit var root: File

    @Before
    fun setUp() {
        root = Files.createTempDirectory("bmursic-reader-test").toFile()
    }

    @After
    fun tearDown() {
        root.deleteRecursively()
    }

    @Test
    fun `reads a DASH cache entry with cover and AI subtitle`() {
        val entryDir = File(root, "116/c_357")
        write(File(entryDir, "80/audio.m4s"), "audio-bytes")
        write(File(entryDir, "80/video.m4s"), "video-is-not-the-audio")
        write(File(entryDir, "cover.jpg"), "cover-bytes")
        write(
            File(entryDir, "subtitles/zh.subtitle"),
            """{"lang":"zh","type":"AIsubtitle","body":[{"from":1.25,"to":3.0,"content":"  第一句\n 歌词 "},{"from":0.5,"to":1.0,"content":"第二句"}]}""",
        )
        write(
            File(entryDir, "entry.json"),
            """{"title":"标题","owner_name":"UP 主","avid":123,"bvid":"","total_time_milli":65000,"type_tag":"80","page_data":{"cid":456,"part":"分P"}}""",
        )

        val tracks = BiliCacheReader.scan(root)

        assertEquals(1, tracks.size)
        val track = tracks.single()
        assertEquals("av123_c456", track.id)
        assertEquals("标题", track.title)
        assertEquals("分P", track.partTitle)
        assertEquals("标题 · 分P", track.displayTitle)
        assertEquals("UP 主", track.uploader)
        assertEquals("av123", track.videoId)
        assertEquals(65000L, track.durationMs)
        assertEquals("audio-bytes", File(track.audioPath).readText())
        assertEquals("cover-bytes", File(track.coverPath!!).readText())
        val subtitle = track.defaultSubtitle!!
        assertEquals("中文", subtitle.languageLabel)
        assertTrue(subtitle.isAi)
        assertEquals(listOf("第二句", "第一句 歌词"), subtitle.cues.map { it.text })
        assertEquals(500L, subtitle.cues.first().startMs)
    }

    @Test
    fun `prefers manual subtitles and keeps display title when part equals title`() {
        val entryDir = File(root, "item")
        write(File(entryDir, "audio.m4s"), "audio")
        write(
            File(entryDir, "subtitles/zh.subtitle"),
            """{"lang":"zh","type":"AIsubtitle","body":[{"from":0,"to":1,"content":"machine"}]}""",
        )
        write(
            File(entryDir, "subtitles/en.subtitle"),
            """{"lang":"en","type":"Official","body":[{"from":0,"to":1,"content":"manual"}]}""",
        )
        write(
            File(entryDir, "entry.json"),
            """{"title":"同名","owner_name":"","avid":9,"total_time_milli":1000,"page_data":{"cid":8,"part":"同名"}}""",
        )

        val track = BiliCacheReader.scan(root).single()

        assertEquals("同名", track.displayTitle)
        assertEquals(2, track.subtitles.size)
        assertEquals("English", track.defaultSubtitle!!.languageLabel)
        assertTrue(!track.defaultSubtitle!!.isAi)
        assertNull(track.coverPath)
    }

    @Test
    fun `falls back to a song folder without entry json only once`() {
        val songDir = File(root, "无 entry 文件夹")
        write(File(songDir, "audio.m4s"), "audio")
        write(File(songDir, "cover.png"), "cover")
        write(File(songDir, "subtitles/cc.subtitle"), """{"lang":"zh","type":"CC","body":[{"from":0,"to":1,"content":"hi"}]}""")

        val tracks = BiliCacheReader.scan(root)

        assertEquals(1, tracks.size)
        assertEquals("无 entry 文件夹", tracks.single().title)
        assertEquals("", tracks.single().uploader)
        assertEquals(1, tracks.single().subtitles.size)
    }

    @Test
    fun `skips incomplete entries and entries without audio`() {
        val noAudio = File(root, "no-audio")
        write(File(noAudio, "entry.json"), """{"title":"没有音频","page_data":{"cid":1}}""")
        write(File(noAudio, "cover.jpg"), "cover")
        val broken = File(root, "broken")
        write(File(broken, "entry.json"), "{not json")
        write(File(broken, "audio.m4s"), "audio")
        val empty = File(root, "empty")
        write(File(empty, "readme.txt"), "nothing here")

        assertTrue(BiliCacheReader.scan(root).isEmpty())
        assertNull(BiliCacheReader.parseEntry(noAudio))
        assertNull(BiliCacheReader.parseEntry(broken))
    }

    private fun write(file: File, text: String) {
        file.parentFile?.mkdirs()
        file.writeText(text)
    }
}

