package com.bmursic.bmusicdownloader.core.ffmpeg

import com.bmursic.bmusicdownloader.core.model.AudioFormat
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class FfmpegCommandBuilderTest {
    private val lyrics = "[00:00.50]第一句\n[00:01.80]第二句"

    @Test
    fun `builds MP3 command with cover map bitrate and literal multiline lyrics`() {
        val args = FfmpegCommandBuilder.build(spec(AudioFormat.MP3, withCover = true))

        val firstInput = args.indexOf("-i")
        assertEquals("audio.m4s", args[firstInput + 1])
        val secondInput = args.withIndex().first { it.index > firstInput && it.value == "-i" }.index
        assertEquals("cover.jpg", args[secondInput + 1])
        assertTrue(args.containsAll(listOf("-c:a", "libmp3lame", "-b:a", "320k")))
        assertTrue(args.containsAll(listOf("-c:v", "copy", "-disposition:v:0", "attached_pic")))
        assertTrue(args.containsAll(listOf("-id3v2_version", "4")))
        assertEquals("mp3", args[args.lastIndex - 1])
        assertTrue(args.contains("title=测试标题"))
        assertTrue(args.contains("artist=UP 主"))
        assertTrue(args.contains("lyrics=$lyrics"))
        assertTrue(args.contains("comment=Bilibili BV1test · 本地缓存导出"))
        assertTrue(args.indexOf("-map_metadata") < args.indexOf("-metadata"))
        assertFalse(args.any { it.contains("'") })
    }

    @Test
    fun `builds M4A command with AAC faststart and no cover stream when disabled`() {
        val args = FfmpegCommandBuilder.build(spec(AudioFormat.M4A, withCover = false))

        assertTrue(args.containsAll(listOf("-c:a", "aac", "-b:a", "256k", "-movflags", "+faststart")))
        assertFalse(args.contains("-disposition:v:0"))
        assertFalse(args.contains("-c:v"))
        assertTrue(args.containsAll(listOf("-map", "0:a:0")))
        assertEquals("ipod", args[args.lastIndex - 1])
        assertFalse(args.contains("-id3v2_version"))
        assertTrue(args.contains("lyrics=$lyrics"))
    }

    @Test
    fun `omits empty optional metadata and lyrics`() {
        val args = FfmpegCommandBuilder.build(
            ExportSpec(
                audioPath = "/tmp/audio.m4s",
                coverPath = null,
                title = "只有歌名",
                artist = "",
                videoId = "",
                lyrics = null,
                format = AudioFormat.MP3,
                outputPath = "/tmp/out.mp3",
            ),
        )

        assertTrue(args.contains("title=只有歌名"))
        assertFalse(args.any { it.startsWith("artist=") })
        assertFalse(args.any { it.startsWith("lyrics=") })
        assertFalse(args.any { it.startsWith("comment=") })
        assertEquals("mp3", args[args.lastIndex - 1])
    }

    private fun spec(format: AudioFormat, withCover: Boolean) = ExportSpec(
        audioPath = "audio.m4s",
        coverPath = if (withCover) "cover.jpg" else null,
        title = "测试标题",
        artist = "UP 主",
        videoId = "BV1test",
        lyrics = lyrics,
        format = format,
        outputPath = if (format == AudioFormat.MP3) "out.mp3" else "out.m4a",
    )
}
