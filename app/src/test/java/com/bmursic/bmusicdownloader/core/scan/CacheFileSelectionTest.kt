package com.bmursic.bmusicdownloader.core.scan

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class CacheFileSelectionTest {
    @Test
    fun `keeps metadata cover audio and subtitle from nested paths with either slash style`() {
        assertTrue(CacheFileSelection.shouldKeepPath("bilidownload/116/c_357/entry.json"))
        assertTrue(CacheFileSelection.shouldKeepPath("bilidownload\\116\\c_357\\entry.json"))
        assertTrue(CacheFileSelection.shouldKeepPath("bilidownload/116/c_357/80/audio.m4s"))
        assertTrue(CacheFileSelection.shouldKeepPath("bilidownload\\116\\c_357\\80\\audio.m4s"))
        assertTrue(CacheFileSelection.shouldKeepPath("bilidownload/116/c_357/cover.jpg"))
        assertTrue(CacheFileSelection.shouldKeepPath("bilidownload\\116\\c_357\\cover.png"))
        assertTrue(CacheFileSelection.shouldKeepPath("bilidownload/116/c_357/subtitles/zh.subtitle"))
        assertTrue(CacheFileSelection.shouldKeepPath("bilidownload/116/c_357/80/index.json"))
    }

    @Test
    fun `skips video danmaku images and non-cache files even when directory has misleading words`() {
        assertFalse(CacheFileSelection.shouldKeepPath("bilidownload/116/c_357/80/video.m4s"))
        assertFalse(CacheFileSelection.shouldKeepPath("bilidownload\\116\\c_357\\80\\video.m4s"))
        assertFalse(CacheFileSelection.shouldKeepPath("bilidownload/116/c_357/80/thumbnail.jpg"))
        assertFalse(CacheFileSelection.shouldKeepPath("bilidownload/116/c_357/danmaku.xml"))
        assertFalse(CacheFileSelection.shouldKeepPath("bilidownload/116/c_357/"))
        assertFalse(CacheFileSelection.shouldKeepPath("notes/entry.json.bak"))
        assertFalse(CacheFileSelection.shouldKeepPath("audio/cover.webp"))
    }
}
