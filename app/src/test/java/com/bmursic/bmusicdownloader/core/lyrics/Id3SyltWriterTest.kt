package com.bmursic.bmusicdownloader.core.lyrics

import com.bmursic.bmusicdownloader.core.model.SubtitleCue
import org.junit.After
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import java.io.ByteArrayOutputStream
import java.io.File
import java.nio.file.Files

class Id3SyltWriterTest {
    private lateinit var directory: File

    @Before
    fun setUp() {
        directory = Files.createTempDirectory("bmursic-sylt-test").toFile()
    }

    @After
    fun tearDown() {
        directory.deleteRecursively()
    }

    @Test
    fun `adds SYLT without touching existing frames or audio bytes`() {
        val titleFrame = frame("TIT2", byteArrayOf(3) + "测试标题".toByteArray(Charsets.UTF_8))
        val pictureFrame = frame("APIC", "fake picture payload".toByteArray(Charsets.UTF_8))
        val audio = ByteArray(512) { (it % 251).toByte() } + byteArrayOf(0xFF.toByte(), 0xFB.toByte(), 0x90.toByte())
        val file = File(directory, "song.mp3")
        file.writeBytes(id3Tag(4, titleFrame + pictureFrame) + audio)
        val cues = listOf(
            SubtitleCue(12_700L, 16_660L, "♪ 第一句 ♪"),
            SubtitleCue(500L, 900L, "  second   line  "),
            SubtitleCue(20_000L, 21_000L, "  "),
            SubtitleCue(-20L, 10L, "开头"),
        )

        Id3SyltWriter.inject(file, cues, "zh-CN")

        val bytes = file.readBytes()
        assertEquals('I'.code.toByte(), bytes[0]); assertEquals('D'.code.toByte(), bytes[1]); assertEquals('3'.code.toByte(), bytes[2])
        assertEquals(4, bytes[3].toInt() and 0xFF)
        assertEquals(0, bytes[5].toInt() and 0xFF)
        val tagSize = synchsafe(bytes, 6)
        assertEquals(audio.size.toLong(), (bytes.size - 10 - tagSize).toLong())
        assertArrayEquals(audio, bytes.copyOfRange(10 + tagSize, bytes.size))
        assertArrayEquals(titleFrame, bytes.copyOfRange(10, 10 + titleFrame.size))
        assertArrayEquals(pictureFrame, bytes.copyOfRange(10 + titleFrame.size, 10 + titleFrame.size + pictureFrame.size))

        val sylt = Id3SyltWriter.read(file)!!
        assertEquals("zho", sylt.language)
        assertEquals(
            listOf(
                SyltLine(0L, "开头"),
                SyltLine(500L, "second line"),
                SyltLine(12_700L, "♪ 第一句 ♪"),
            ),
            sylt.lines,
        )
        // The SYLT frame is UTF-8 (3), milliseconds (2), lyrics (1), and uses "BMusicDownloader" as descriptor.
        val raw = String(bytes, Charsets.ISO_8859_1)
        assertTrue(raw.contains("SYLT"))
    }

    @Test
    fun `re-injection replaces the old SYLT instead of duplicating it`() {
        val file = File(directory, "again.mp3")
        file.writeBytes(id3Tag(4, frame("TIT2", byteArrayOf(3) + "t".toByteArray())) + ByteArray(64))
        Id3SyltWriter.inject(file, listOf(SubtitleCue(100L, 200L, "old")), "en-US")
        assertEquals("eng", Id3SyltWriter.read(file)!!.language)
        Id3SyltWriter.inject(file, listOf(SubtitleCue(300L, 400L, "new")), "")
        val sylt = Id3SyltWriter.read(file)!!
        assertEquals("und", sylt.language)
        assertEquals(listOf(SyltLine(300L, "new")), sylt.lines)
    }

    @Test
    fun `rejects missing header old ID3 version and empty lyrics`() {
        val plain = File(directory, "plain.mp3").apply { writeBytes(ByteArray(64)) }
        val v3 = File(directory, "v3.mp3").apply { writeBytes(id3Tag(3, frame("TIT2", byteArrayOf(3) + "old".toByteArray())) + ByteArray(32)) }
        val cue = listOf(SubtitleCue(100L, 200L, "line"))
        assertThrows(SyltException::class.java) { Id3SyltWriter.inject(plain, cue) }
        assertThrows(SyltException::class.java) { Id3SyltWriter.inject(v3, cue) }
        var thrown = false
        try { Id3SyltWriter.inject(plain, emptyList()) } catch (_: SyltException) { thrown = true }
        assertTrue(thrown)
    }

    private fun frame(id: String, payload: ByteArray): ByteArray {
        val header = ByteArray(10)
        id.toByteArray(Charsets.ISO_8859_1).copyInto(header, 0)
        synchsafeBytes(payload.size).copyInto(header, 4)
        return header + payload
    }

    private fun id3Tag(version: Int, frames: ByteArray): ByteArray {
        val out = ByteArrayOutputStream()
        out.write("ID3".toByteArray(Charsets.ISO_8859_1))
        out.write(version); out.write(0); out.write(0)
        out.write(synchsafeBytes(frames.size))
        out.write(frames)
        return out.toByteArray()
    }

    private fun synchsafeBytes(value: Int) = byteArrayOf(
        ((value ushr 21) and 0x7F).toByte(),
        ((value ushr 14) and 0x7F).toByte(),
        ((value ushr 7) and 0x7F).toByte(),
        (value and 0x7F).toByte(),
    )

    private fun synchsafe(bytes: ByteArray, offset: Int): Int =
        ((bytes[offset].toInt() and 0x7F) shl 21) or
            ((bytes[offset + 1].toInt() and 0x7F) shl 14) or
            ((bytes[offset + 2].toInt() and 0x7F) shl 7) or
            (bytes[offset + 3].toInt() and 0x7F)
}

