package com.bmursic.bmusicdownloader.core.text

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.nio.charset.Charset

class LrcParserTest {
    @Test
    fun `parses offsets multiple timestamps fractions and joins same-time lines`() {
        val cues = LrcParser.parse(
            """
            [ti:测试歌词]
            [ar:UP 主]
            [offset:+500]
            [00:01.00][00:03.00]Hello
            [00:02.5]世界
            [00:02.50]第二行
            [00:60.00]无效的秒数
            [00:04.123]Last
            """.trimIndent(),
        )

        assertEquals(4, cues.size)
        assertEquals(1_500L, cues[0].startMs)
        assertEquals("Hello", cues[0].text)
        assertEquals(3_000L, cues[1].startMs)
        assertEquals("世界 / 第二行", cues[1].text)
        assertEquals(3_500L, cues[2].startMs)
        assertEquals("Hello", cues[2].text)
        assertEquals(4_623L, cues[3].startMs)
        assertEquals("Last", cues[3].text)
        // endMs 由下一句开始时间推导，最后一句用兜底时长。
        assertEquals(3_000L, cues[0].endMs)
        assertEquals(3_500L, cues[1].endMs)
        assertEquals(4_623L, cues[2].endMs)
        assertEquals(14_623L, cues[3].endMs)
    }

    @Test
    fun `ignores metadata-only and untimed lines and clamps negative times`() {
        assertTrue(LrcParser.parse("[ti:only metadata]\nplain lyrics").isEmpty())
        val cues = LrcParser.parse("[offset:-5000]\n[00:01.50]开头\n[00:09.00]后面")
        assertEquals(2, cues.size)
        assertEquals(0L, cues[0].startMs)
        assertEquals(4_000L, cues[1].startMs)
    }

    @Test
    fun `decodes utf8 gb18030 and utf16 lyrics with or without bom`() {
        val text = "第一句歌词"
        assertEquals(text, LrcParser.decode(text.toByteArray(Charsets.UTF_8)))
        assertEquals(text, LrcParser.decode(byteArrayOf(0xEF.toByte(), 0xBB.toByte(), 0xBF.toByte()) + text.toByteArray(Charsets.UTF_8)))
        assertEquals(text, LrcParser.decode(text.toByteArray(Charset.forName("GB18030"))))
        assertEquals(text, LrcParser.decode(byteArrayOf(0xFF.toByte(), 0xFE.toByte()) + text.toByteArray(Charsets.UTF_16LE)))
        assertEquals(text, LrcParser.decode(byteArrayOf(0xFE.toByte(), 0xFF.toByte()) + text.toByteArray(Charsets.UTF_16BE)))
        assertTrue(LrcParser.parse(LrcParser.decode("[00:01.00]中文歌词".toByteArray(Charset.forName("GB18030")))).single().text == "中文歌词")
    }
}

