package com.bmursic.bmusicdownloader.data

import android.content.Context
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.arthenica.ffmpegkit.FFprobeKit
import com.arthenica.ffmpegkit.ReturnCode
import com.bmursic.bmusicdownloader.core.ffmpeg.ExportSpec
import com.bmursic.bmusicdownloader.core.ffmpeg.FfmpegCommandBuilder
import com.bmursic.bmusicdownloader.core.lyrics.Id3SyltWriter
import com.bmursic.bmusicdownloader.core.lyrics.SyltLine
import com.bmursic.bmusicdownloader.core.model.AudioFormat
import com.bmursic.bmusicdownloader.core.model.SubtitleCue
import kotlinx.coroutines.runBlocking
import org.json.JSONObject
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import java.io.File

/** 在真机/模拟器的 FFmpegKit 原生库上验证封面、歌词和两种编码器。 */
@RunWith(AndroidJUnit4::class)
class FfmpegInstrumentedTest {
    private lateinit var targetContext: Context
    private lateinit var testAssets: android.content.res.AssetManager
    private lateinit var directory: File
    private lateinit var input: File
    private lateinit var cover: File

    @Before
    fun setUp() {
        val instrumentation = InstrumentationRegistry.getInstrumentation()
        targetContext = instrumentation.targetContext
        testAssets = instrumentation.context.assets
        directory = File(targetContext.cacheDir, "ffmpeg-instrumented-${System.nanoTime()}").apply { mkdirs() }
        input = File(directory, "audio.m4s")
        cover = File(directory, "cover.jpg")
        copyAsset("fixture/audio.m4s", input)
        copyAsset("fixture/cover.jpg", cover)
    }

    @After
    fun tearDown() {
        if (::directory.isInitialized) directory.deleteRecursively()
    }

    @Test
    fun exportsMp3AndM4aWithCoverAndLyricsOnDevice() = runBlocking {
        val lyrics = "[ti:仪器测试]\n[ar:BMusicDownloader]\n[by:BMusicDownloader]\n[00:00.50]第一句\n[00:01.20]第二句"
        for (format in AudioFormat.entries) {
            val output = File(directory, "on-device.${format.extension}")
            val arguments = FfmpegCommandBuilder.build(
                ExportSpec(
                    audioPath = input.absolutePath,
                    coverPath = cover.absolutePath,
                    title = "仪器测试",
                    artist = "BMusicDownloader",
                    videoId = "BV1instrument",
                    lyrics = lyrics,
                    format = format,
                    outputPath = output.absolutePath,
                ),
            )
            FfmpegExporter().execute(arguments, durationMs = 2000L) { }
            if (format == AudioFormat.MP3) {
                Id3SyltWriter.inject(output, TEST_CUES, "zh-CN")
            }

            assertTrue("${format.label} output missing", output.isFile)
            assertTrue("${format.label} output is too small", output.length() > 15_000L)
            val probe = FFprobeKit.executeWithArguments(
                arrayOf(
                    "-v", "error", "-print_format", "json", "-show_format", "-show_streams",
                    output.absolutePath,
                ),
            )
            assertTrue(
                "ffprobe failed for ${format.label}: ${probe.output}",
                ReturnCode.isSuccess(probe.returnCode),
            )
            val json = JSONObject(probe.output)
            val formatNode = json.getJSONObject("format")
            val tags = formatNode.getJSONObject("tags")
            assertEquals("仪器测试", tags.getString("title"))
            assertEquals("BMusicDownloader", tags.getString("artist"))
            assertEquals("BMusicDownloader", tags.getString("album"))
            assertEquals(lyrics, tags.getString("lyrics"))
            assertTrue(tags.getString("comment").contains("BV1instrument"))
            assertTrue(formatNode.getString("duration").toDouble() in 1.5..2.8)
            val streams = json.getJSONArray("streams")
            var audioCodec = ""
            var pictureCodec = ""
            var attached = 0
            for (index in 0 until streams.length()) {
                val stream = streams.getJSONObject(index)
                when (stream.getString("codec_type")) {
                    "audio" -> audioCodec = stream.getString("codec_name")
                    "video" -> {
                        pictureCodec = stream.getString("codec_name")
                        attached = stream.getJSONObject("disposition").getInt("attached_pic")
                        assertEquals(320, stream.getInt("width"))
                        assertEquals(320, stream.getInt("height"))
                    }
                }
            }
            assertEquals(if (format == AudioFormat.MP3) "mp3" else "aac", audioCodec)
            assertEquals("mjpeg", pictureCodec)
            assertEquals(1, attached)
            if (format == AudioFormat.MP3) {
                val sylt = Id3SyltWriter.read(output)
                requireNotNull(sylt) { "MP3 没有写入 SYLT 帧" }
                assertEquals("zho", sylt!!.language)
                assertEquals(TEST_CUES.map { SyltLine(it.startMs, it.text) }, sylt.lines)
            }
        }
    }

    private fun copyAsset(name: String, target: File) {
        testAssets.open(name).use { input -> target.outputStream().use { output -> input.copyTo(output) } }
    }

    private companion object {
        val TEST_CUES = listOf(
            SubtitleCue(500L, 1_000L, "第一句"),
            SubtitleCue(1_200L, 1_900L, "第二句"),
        )
    }
}
