package com.bmursic.bmusicdownloader.core.scan

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class BiliSubtitleParserTest {
    @Test
    fun `parses cue times text cleanup and language`() {
        val parsed = BiliSubtitleParser.parse(
            "zh.subtitle",
            """{"lang":"zh-CN","type":"AIsubtitle","body":[{"from":12.7,"to":16.66,"content":"♪ 月光芒\n永不迷途 ♪"},{"from":-1,"to":2,"content":"bad"},{"from":18,"to":19,"content":"   "}]}""",
        )!!

        assertEquals("zh.subtitle", parsed.fileName)
        assertEquals("中文", parsed.languageLabel)
        assertEquals("中文 · AI 字幕", parsed.label)
        assertTrue(parsed.isAi)
        assertEquals(1, parsed.cues.size)
        assertEquals(12_700L, parsed.cues.single().startMs)
        assertEquals(16_660L, parsed.cues.single().endMs)
        assertEquals("♪ 月光芒 永不迷途 ♪", parsed.cues.single().text)
    }

    @Test
    fun `manual subtitle is not labelled AI and unknown languages fall back to code`() {
        val parsed = BiliSubtitleParser.parse(
            "custom.subtitle",
            """{"lang":"fr","type":"Official","body":[{"from":0.5,"to":1.5,"content":"bonjour"}]}""",
        )!!

        assertEquals("FR", parsed.languageLabel)
        assertTrue(!parsed.isAi)
        assertEquals("FR · 字幕", parsed.label)
        assertEquals(500L, parsed.cues.single().startMs)
    }

    @Test
    fun `empty or invalid subtitle data is rejected`() {
        assertNull(BiliSubtitleParser.parse("a.subtitle", "not json"))
        assertNull(BiliSubtitleParser.parse("a.subtitle", """{"lang":"zh","body":[]}"""))
        assertNull(BiliSubtitleParser.parse("a.subtitle", """{"lang":"zh","body":[{"from":2,"to":1,"content":"inverted"}]}"""))
        assertNull(BiliSubtitleParser.parse("a.subtitle", """{"lang":"zh","body":[{"from":1,"to":2,"content":"  "}]}"""))
    }
}

