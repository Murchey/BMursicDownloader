package com.bmursic.bmusicdownloader.core.text

import com.bmursic.bmusicdownloader.core.model.SubtitleCue
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class LrcFormatterTest {
    @Test
    fun `formats sorted cues with title artist and centisecond timestamps`() {
        val lrc = LrcFormatter.format(
            title = "星炬\n不熄",
            artist = "JLRS-jayfm",
            cues = listOf(
                SubtitleCue(62_340L, 65_000L, "第二句"),
                SubtitleCue(12_700L, 16_660L, "  ♪ 第一句\n多行 ♪ "),
            ),
        )
        val lines = lrc.lines()

        assertEquals("[ti:星炬 不熄]", lines[0])
        assertEquals("[ar:JLRS-jayfm]", lines[1])
        assertEquals("[by:BMusicDownloader]", lines[2])
        assertEquals("[00:12.70]♪ 第一句 多行 ♪", lines[3])
        assertEquals("[01:02.34]第二句", lines[4])
        assertFalse(lrc.contains("\r"))
        assertTrue(lrc.endsWith("第二句"))
    }

    @Test
    fun `omits blank header values and negative timestamps are clamped`() {
        val lrc = LrcFormatter.format("", "", listOf(SubtitleCue(-100L, 1000L, "开头")))
        assertEquals("[by:BMusicDownloader]\n[00:00.00]开头", lrc)
    }
}

