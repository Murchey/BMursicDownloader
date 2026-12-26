package com.bmursic.bmusicdownloader.core.ffmpeg

import com.bmursic.bmusicdownloader.core.model.AudioFormat
import com.bmursic.bmusicdownloader.core.lyrics.Id3SyltWriter
import com.bmursic.bmusicdownloader.core.scan.BiliCacheReader
import com.bmursic.bmusicdownloader.core.text.LrcFormatter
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

/** 只有设置 BMURSIC_FIXTURE_ROOT 时才会读真实私有缓存并执行真实 FFmpeg 转码。 */
class PrivateFixtureIntegrationTest {
    private var root: File? = null
    private lateinit var outputDir: File

    @Before
    fun setUp() {
        val configured = System.getProperty("bmursic.fixture.root").orEmpty()
        val directory = configured.takeIf { it.isNotBlank() }?.let(::File)
        assumeTrue("未设置 BMURSIC_FIXTURE_ROOT，跳过私有真实缓存验证", directory != null && directory.isDirectory)
        assumeTrue("需要 ffmpeg 与 ffprobe", isOnPath("ffmpeg") && isOnPath("ffprobe"))
        root = directory
        outputDir = Files.createTempDirectory("bmursic-private-fixture-output").toFile()
    }

    @After
    fun tearDown() {
        if (::outputDir.isInitialized) outputDir.deleteRecursively()
    }

    @Test
    fun `two real cache entries export to tagged MP3 with cover and LRC lyrics`() {
        val tracks = BiliCacheReader.scan(requireNotNull(root))
        assertEquals(2, tracks.size)
        assertEquals(2, tracks.map { it.id }.distinct().size)
        val withSubtitle = tracks.first { it.subtitles.isNotEmpty() }
        val withoutSubtitle = tracks.first { it.subtitles.isEmpty() }
        val subtitle = withSubtitle.defaultSubtitle!!
        assertTrue("fixture subtitle should have many cues", subtitle.cues.size > 20)
        assertTrue(File(withSubtitle.audioPath).length() > 1_000_000L)
        assertTrue(File(withSubtitle.coverPath!!).length() > 10_000L)

        // 第一首：MP3 + 缓存封面 + LRC 歌词
        val titleOne = "BMusicDownloader测试 · 星炬"
        val lyrics = LrcFormatter.format(titleOne, withSubtitle.uploader, subtitle)
        val mp3 = File(outputDir, "with-subtitle.mp3")
        val args = FfmpegCommandBuilder.build(
            ExportSpec(
                audioPath = withSubtitle.audioPath,
                coverPath = withSubtitle.coverPath,
                title = titleOne,
                artist = withSubtitle.uploader,
                videoId = withSubtitle.videoId,
                lyrics = lyrics,
                format = AudioFormat.MP3,
                outputPath = mp3.absolutePath,
            ),
        )
        runHost(listOf("ffmpeg") + args)
        Id3SyltWriter.inject(mp3, subtitle.cues, subtitle.languageCode)
        assertTrue(mp3.length() > 2_000_000L)
        val mp3Probe = probe(mp3)
        val mp3Format = mp3Probe.getJSONObject("format")
        val mp3Tags = mp3Format.getJSONObject("tags")
        assertEquals(titleOne, mp3Tags.getString("title"))
        assertEquals(withSubtitle.uploader, mp3Tags.getString("artist"))
        assertEquals(lyrics, mp3Tags.getString("lyrics"))
        assertTrue(mp3Tags.getString("lyrics").contains("[by:BMusicDownloader]"))
        assertTrue(mp3Format.getString("duration").toDouble() > 200.0)
        val streams = mp3Probe.getJSONArray("streams")
        assertEquals(2, streams.length())
        assertEquals("mp3", streams.getJSONObject(0).getString("codec_name"))
        assertEquals("mjpeg", streams.getJSONObject(1).getString("codec_name"))
        assertEquals(1, streams.getJSONObject(1).getJSONObject("disposition").getInt("attached_pic"))
        assertTrue(streams.getJSONObject(1).getInt("width") >= 1000)
        val sylt = Id3SyltWriter.read(mp3)
        requireNotNull(sylt) { "真实缓存导出后没有 SYLT 帧" }
        assertEquals("zho", sylt!!.language)
        assertEquals(subtitle.cues.size, sylt.lines.size)
        assertEquals(subtitle.cues.first().startMs, sylt.lines.first().timeMs)
        assertEquals(subtitle.cues.first().text, sylt.lines.first().text)

        // 第二首：M4A + 缓存封面 + 无字幕（夹具本身没有字幕），验证 AAC 转码与无歌词标签。
        val titleTwo = "BMusicDownloader测试 · 小小奇迹"
        val m4a = File(outputDir, "without-subtitle.m4a")
        val argsTwo = FfmpegCommandBuilder.build(
            ExportSpec(
                audioPath = withoutSubtitle.audioPath,
                coverPath = withoutSubtitle.coverPath,
                title = titleTwo,
                artist = withoutSubtitle.uploader,
                videoId = withoutSubtitle.videoId,
                lyrics = null,
                format = AudioFormat.M4A,
                outputPath = m4a.absolutePath,
            ),
        )
        runHost(listOf("ffmpeg") + argsTwo)
        assertTrue(m4a.length() > 2_000_000L)
        val m4aProbe = probe(m4a)
        val m4aTags = m4aProbe.getJSONObject("format").getJSONObject("tags")
        assertEquals(titleTwo, m4aTags.getString("title"))
        assertEquals(withoutSubtitle.uploader, m4aTags.getString("artist"))
        assertFalse(m4aTags.has("lyrics"))
        assertTrue(m4aProbe.getJSONObject("format").getString("duration").toDouble() > 240.0)
        val streamsTwo = m4aProbe.getJSONArray("streams")
        assertEquals("aac", streamsTwo.getJSONObject(0).getString("codec_name"))
        assertEquals("attached_pic", if (streamsTwo.getJSONObject(1).getJSONObject("disposition").getInt("attached_pic") == 1) "attached_pic" else "")
    }

    private fun probe(file: File): JSONObject = JSONObject(
        runHost(
            listOf(
                "ffprobe", "-v", "error", "-print_format", "json", "-show_format", "-show_streams",
                file.absolutePath,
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
}
