package com.bmursic.bmusicdownloader.core.ffmpeg

import com.bmursic.bmusicdownloader.core.model.AudioFormat
import com.bmursic.bmusicdownloader.core.model.SubtitleCue
import com.bmursic.bmusicdownloader.core.lyrics.Id3SyltWriter
import com.bmursic.bmusicdownloader.core.lyrics.SyltLine
import org.json.JSONObject
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Assume.assumeTrue
import org.junit.Before
import org.junit.Test
import java.io.File
import java.nio.file.Files

/**
 * 用电脑上的 FFmpeg 验证命令构建器真的能产出可播放、带封面和歌词的 MP3 / M4A。
 * 这是 JVM 测试，不依赖 Android 运行时；没有安装 ffmpeg 的机器会自动跳过。
 */
class FfmpegHostIntegrationTest {
    private lateinit var root: File
    private lateinit var input: File
    private lateinit var cover: File
    private var available = false

    @Before
    fun setUp() {
        available = isOnPath("ffmpeg") && isOnPath("ffprobe")
        assumeTrue("需要 ffmpeg 和 ffprobe 才能运行真实转码测试", available)
        root = Files.createTempDirectory("bmursic-ffmpeg-test").toFile()
        input = File(root, "audio.m4s")
        cover = File(root, "cover.jpg")
        runHost(
            listOf(
                "ffmpeg", "-hide_banner", "-loglevel", "error", "-y",
                "-f", "lavfi", "-i", "sine=frequency=440:sample_rate=44100:duration=2",
                "-c:a", "aac", "-b:a", "192k", "-f", "ipod", input.absolutePath,
            ),
        )
        runHost(
            listOf(
                "ffmpeg", "-hide_banner", "-loglevel", "error", "-y",
                "-f", "lavfi", "-i", "color=c=0x1D604A:s=320x320",
                "-frames:v", "1", "-update", "1", "-q:v", "2", cover.absolutePath,
            ),
        )
    }

    @After
    fun tearDown() {
        if (::root.isInitialized) root.deleteRecursively()
    }

    @Test
    fun `MP3 output contains 320k audio attached cover exact lyrics and SYLT`() {
        val probe = exportAndProbe(AudioFormat.MP3, withCover = true, withLyrics = true)
        assertEmbedded(probe, AudioFormat.MP3)
        val output = File(root, "result.mp3")
        assertTrue(output.isFile && output.length() > 20_000L)
    }

    @Test
    fun `M4A output contains AAC audio attached cover and exact multiline lyrics`() {
        val probe = exportAndProbe(AudioFormat.M4A, withCover = true, withLyrics = true)
        assertEmbedded(probe, AudioFormat.M4A)
        val output = File(root, "result.m4a")
        assertTrue(output.isFile && output.length() > 20_000L)
    }

    @Test
    fun `output without cover or subtitle stays a single audio stream`() {
        val probe = exportAndProbe(AudioFormat.MP3, withCover = false, withLyrics = false)
        val format = probe.getJSONObject("format")
        val tags = format.getJSONObject("tags")
        assertEquals("测试标题", tags.getString("title"))
        assertEquals("UP 主", tags.getString("artist"))
        assertEquals("BMusicDownloader", tags.getString("album"))
        assertFalse(tags.has("lyrics"))
        val streams = probe.getJSONArray("streams")
        assertEquals(1, streams.length())
        assertEquals("audio", streams.getJSONObject(0).getString("codec_type"))
        assertEquals("mp3", streams.getJSONObject(0).getString("codec_name"))
        assertEquals("320000", streams.getJSONObject(0).getString("bit_rate"))
    }

    private fun exportAndProbe(format: AudioFormat, withCover: Boolean, withLyrics: Boolean): JSONObject {
        val output = File(root, "result.${format.extension}")
        val lyrics = if (withLyrics) LYRICS else null
        val arguments = FfmpegCommandBuilder.build(
            ExportSpec(
                audioPath = input.absolutePath,
                coverPath = if (withCover) cover.absolutePath else null,
                title = "测试标题",
                artist = "UP 主",
                videoId = "BV1test",
                lyrics = lyrics,
                format = format,
                outputPath = output.absolutePath,
            ),
        )
        runHost(listOf("ffmpeg") + arguments)
        if (format == AudioFormat.MP3 && withLyrics) {
            Id3SyltWriter.inject(output, TEST_CUES, "zh-CN")
        }
        return probe(output)
    }

    private fun assertEmbedded(probe: JSONObject, format: AudioFormat) {
        val formatNode = probe.getJSONObject("format")
        val tags = formatNode.getJSONObject("tags")
        assertEquals("测试标题", tags.getString("title"))
        assertEquals("UP 主", tags.getString("artist"))
        assertEquals("BMusicDownloader", tags.getString("album"))
        assertEquals("Bilibili BV1test · 本地缓存导出", tags.getString("comment"))
        assertEquals(LYRICS, tags.getString("lyrics"))
        val duration = formatNode.getString("duration").toDouble()
        assertTrue("duration was $duration", duration in 1.5..2.8)

        val streams = probe.getJSONArray("streams")
        var audio: JSONObject? = null
        var picture: JSONObject? = null
        for (index in 0 until streams.length()) {
            val stream = streams.getJSONObject(index)
            if (stream.getString("codec_type") == "audio") audio = stream
            if (stream.getString("codec_type") == "video") picture = stream
        }
        requireNotNull(audio) { "没有音频流" }
        requireNotNull(picture) { "没有封面流" }
        assertEquals(if (format == AudioFormat.MP3) "mp3" else "aac", audio!!.getString("codec_name"))
        assertEquals("mjpeg", picture!!.getString("codec_name"))
        assertEquals(1, picture.getJSONObject("disposition").getInt("attached_pic"))
        assertEquals(320, picture.getInt("width"))
        assertEquals(320, picture.getInt("height"))
        val audioBitrate = audio.optString("bit_rate").toLongOrNull() ?: 0L
        if (format == AudioFormat.MP3) assertEquals(320_000L, audioBitrate)
        if (format == AudioFormat.MP3) {
            val sylt = Id3SyltWriter.read(File(root, "result.mp3"))
            requireNotNull(sylt) { "MP3 没有写入 SYLT 歌词帧" }
            assertEquals("zho", sylt!!.language)
            assertEquals(TEST_CUES.map { SyltLine(it.startMs, it.text) }, sylt.lines)
        }
    }

    private fun probe(file: File): JSONObject = JSONObject(
        runHost(
            listOf(
                "ffprobe", "-v", "error", "-print_format", "json",
                "-show_format", "-show_streams", file.absolutePath,
            ),
        ),
    )

    private fun runHost(command: List<String>): String {
        val process = ProcessBuilder(command).redirectErrorStream(true).start()
        val output = process.inputStream.bufferedReader(Charsets.UTF_8).use { it.readText() }
        val exit = process.waitFor()
        if (exit != 0) throw AssertionError("Command failed ($exit): ${command.joinToString(" ")}\n$output")
        return output
    }

    private fun isOnPath(executable: String): Boolean = runCatching {
        val process = ProcessBuilder(executable, "-version").redirectErrorStream(true).start()
        process.inputStream.bufferedReader().use { it.readText() }
        process.waitFor() == 0
    }.getOrDefault(false)

    private companion object {
        const val LYRICS = "[ti:测试标题]\n[ar:UP 主]\n[by:BMusicDownloader]\n[00:00.40]第一句歌词\n[00:01.10]第二句歌词"
        val TEST_CUES = listOf(
            SubtitleCue(400L, 1_000L, "第一句歌词"),
            SubtitleCue(1_100L, 2_000L, "第二句歌词"),
        )
    }
}
