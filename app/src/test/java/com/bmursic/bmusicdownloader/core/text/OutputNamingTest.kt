package com.bmursic.bmusicdownloader.core.text

import com.bmursic.bmusicdownloader.core.model.AudioFormat
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Test

class OutputNamingTest {
    @Test
    fun `sanitizes invalid path characters and whitespace`() {
        assertEquals("a b c d", OutputNaming.sanitize("  a\\b/c:d*?\"<>|\n"))
        assertEquals("尾部的点", OutputNaming.sanitize("尾部的点..."))
        assertEquals("未命名音频", OutputNaming.initialBaseName("   ", "未命名音频"))
        assertEquals(OutputNaming.MAX_BASE_LENGTH, OutputNaming.sanitize("歌".repeat(150)).length)
    }

    @Test
    fun `validates names for all SAF providers`() {
        assertNull(OutputNaming.validate("星炬不熄"))
        assertNull(OutputNaming.validate("My song (Live) - 2026"))
        assertNotNull(OutputNaming.validate(""))
        assertNotNull(OutputNaming.validate("."))
        assertNotNull(OutputNaming.validate(".."))
        assertNotNull(OutputNaming.validate("a/b"))
        assertNotNull(OutputNaming.validate("a\u0000b"))
        assertNotNull(OutputNaming.validate("末尾. "))
        assertNotNull(OutputNaming.validate("长".repeat(OutputNaming.MAX_BASE_LENGTH + 1)))
    }

    @Test
    fun `chooses next free filename case insensitively without overwriting`() {
        val existing = setOf("Song.mp3", "song (2).MP3")
        assertEquals("song (3).mp3", OutputNaming.uniqueFileName("song", AudioFormat.MP3, existing))
        assertEquals("song.m4a", OutputNaming.uniqueFileName("song", AudioFormat.M4A, existing))
        assertEquals("Song.mp3", OutputNaming.fileName("Song", AudioFormat.MP3))
        assertEquals("未命名音频.m4a", OutputNaming.fileName("   ", AudioFormat.M4A))
    }

    @Test
    fun `keeps the appended sequence suffix within maximum filename length`() {
        val base = "长".repeat(OutputNaming.MAX_BASE_LENGTH)
        val existing = setOf("$base.mp3")
        val next = OutputNaming.uniqueFileName(base, AudioFormat.MP3, existing)
        assertEquals(OutputNaming.MAX_BASE_LENGTH + 4, next.length)
        assertEquals(" (2).mp3", next.takeLast(8))
    }
}
