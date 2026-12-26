package com.bmursic.bmusicdownloader.core.scan

/**
 * 判断缓存目录或 ZIP 条目是否值得复制。ZIP 可能来自 Windows，条目路径可能用反斜杠；
 * 必须只取文件名再判断，不能拿完整路径和 "entry.json" 比较。
 */
object CacheFileSelection {
    private val audioExtensions = setOf("m4s", "aac", "m4a", "mp3", "flv", "blv", "ogg", "opus")
    private val coverExtensions = setOf("jpg", "jpeg", "png")

    fun shouldKeepPath(path: String): Boolean {
        val name = path.substringAfterLast('/').substringAfterLast('\\').lowercase()
        if (name.isEmpty()) return false
        if (name == "entry.json" || name == "index.json") return true
        if (name.startsWith("cover.") && name.substringAfterLast('.') in coverExtensions) return true
        if (name.endsWith(".subtitle")) return true
        if (name.startsWith("video")) return false
        return name.substringAfterLast('.', "") in audioExtensions
    }
}

