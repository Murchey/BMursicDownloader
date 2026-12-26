package com.bmursic.bmusicdownloader.core.text

import com.bmursic.bmusicdownloader.core.model.AudioFormat

/** 文件名清理、校验与避让，保证 SAF 与 Windows 文件管理器中都可使用。 */
object OutputNaming {
    const val MAX_BASE_LENGTH = 96
    private val invalidChars = Regex("[\\\\/:*?\"<>|\\u0000-\\u001F\\u007F]")

    fun initialBaseName(sourceTitle: String, fallback: String = "未命名音频"): String {
        val cleaned = sanitize(sourceTitle)
        return cleaned.ifBlank { fallback }
    }

    fun sanitize(raw: String): String = raw
        .replace(Regex("[\\r\\n\\t]+"), " ")
        .replace(invalidChars, " ")
        .replace(Regex("\\s+"), " ")
        .trim()
        .trimEnd('.', ' ')
        .take(MAX_BASE_LENGTH)
        .trim()
        .trimEnd('.', ' ')

    /** 返回 null 表示合法，否则是给输入框显示的简短错误。 */
    fun validate(raw: String): String? {
        if (raw.isBlank()) return "文件名不能为空"
        if (raw == "." || raw == "..") return "这个名称不可用"
        if (invalidChars.containsMatchIn(raw)) return "不能包含 \\ / : * ? \" < > | 等字符"
        if (raw.endsWith(".") || raw.endsWith(" ")) return "末尾不能是句点或空格"
        if (raw.length > MAX_BASE_LENGTH) return "最多 $MAX_BASE_LENGTH 个字符"
        return null
    }

    fun fileName(base: String, format: AudioFormat): String {
        val safeBase = sanitize(base).ifBlank { "未命名音频" }
        return "$safeBase.${format.extension}"
    }

    /**
     * 在目标目录已有文件时选择 name (2).ext、name (3).ext，绝不悄悄覆盖。
     * existingNames 应包含目录里的完整文件名，大小写不敏感比较。
     */
    fun uniqueFileName(base: String, format: AudioFormat, existingNames: Set<String>): String {
        val safeBase = sanitize(base).ifBlank { "未命名音频" }
        val lowerExisting = existingNames.map { it.lowercase() }.toSet()
        var index = 1
        while (index < 10_000) {
            val suffix = if (index == 1) "" else " ($index)"
            val room = (MAX_BASE_LENGTH - suffix.length).coerceAtLeast(1)
            val candidateBase = safeBase.take(room).trimEnd('.', ' ') + suffix
            val candidate = "$candidateBase.${format.extension}"
            if (candidate.lowercase() !in lowerExisting) return candidate
            index++
        }
        return "${safeBase.take(72)}-${System.currentTimeMillis()}.${format.extension}"
    }
}

