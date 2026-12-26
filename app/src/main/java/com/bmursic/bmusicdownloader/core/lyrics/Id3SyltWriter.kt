package com.bmursic.bmusicdownloader.core.lyrics

import com.bmursic.bmusicdownloader.core.model.SubtitleCue
import java.io.ByteArrayOutputStream
import java.io.File
import java.io.FileInputStream
import java.io.FileOutputStream
import java.io.InputStream
import java.nio.file.Files
import java.nio.file.StandardCopyOption

class SyltException(message: String, cause: Throwable? = null) : Exception(message, cause)

data class SyltLine(val timeMs: Long, val text: String)
data class SyltData(val language: String, val lines: List<SyltLine>)

/**
 * 将逐句歌词写入 MP3 的 ID3v2.4 SYLT 帧（Synchronised lyrics/text）。
 *
 * FFmpeg 只负责写出标题、封面、USLT（带时间戳的 LRC 文本）等标签，不生成 SYLT；
 * 这里在其输出上追加一个 UTF-8、毫秒时间戳、内容类型为歌词的 SYLT 帧。
 * 原有帧（包括 APIC 封面与 USLT 歌词）原样保留。
 */
object Id3SyltWriter {
    private const val FLAG_UNSYNCHRONISATION = 0x80
    private const val FLAG_EXTENDED_HEADER = 0x40
    private const val FLAG_FOOTER = 0x10
    private const val HEADER_SIZE = 10
    private const val UTF_8 = 3
    private const val TIME_FORMAT_MILLISECONDS = 2
    private const val CONTENT_TYPE_LYRICS = 1

    fun inject(mp3File: File, cues: List<SubtitleCue>, languageCode: String = "und") {
        val cleanCues = prepare(cues)
        if (cleanCues.isEmpty()) throw SyltException("没有可烧录的带时间歌词")
        if (!mp3File.isFile) throw SyltException("找不到待烧录歌词的 MP3 文件")

        val temporary = File(mp3File.parentFile, "${mp3File.name}.sylt.tmp")
        try {
            FileInputStream(mp3File).use { input ->
                val header = input.readFully(HEADER_SIZE)
                if (header[0] != 'I'.code.toByte() || header[1] != 'D'.code.toByte() || header[2] != '3'.code.toByte()) {
                    throw SyltException("MP3 缺少 ID3v2 标签，无法写入 SYLT 歌词")
                }
                val majorVersion = header[3].toInt() and 0xFF
                val flags = header[5].toInt() and 0xFF
                if (majorVersion != 4) {
                    throw SyltException("歌词烧录需要 ID3v2.4 标签（当前为 ID3v2.$majorVersion）")
                }
                if ((flags and (FLAG_UNSYNCHRONISATION or FLAG_EXTENDED_HEADER or FLAG_FOOTER)) != 0) {
                    throw SyltException("MP3 的 ID3v2.4 标签使用了不受支持的扩展标志")
                }
                val oldTagSize = decodeSynchsafe(header, 6)
                if (oldTagSize < 0 || oldTagSize > MAX_TAG_BYTES) throw SyltException("MP3 的 ID3 标签过大或不完整")
                val tagBody = input.readFully(oldTagSize)
                val frames = extractFrames(tagBody).filterNot { it.id == "SYLT" }
                val syltFrame = buildSyltFrame(cleanCues, languageCode)
                val newTagSize = frames.sumOf { it.bytes.size } + syltFrame.size
                if (newTagSize > MAX_TAG_BYTES) throw SyltException("歌词过长，无法写入 MP3 标签")

                val newHeader = header.copyOf()
                newHeader[5] = 0 // 重新生成的标签没有扩展头、footer 或 unsync。
                writeSynchsafe(newHeader, 6, newTagSize)

                FileOutputStream(temporary).use { output ->
                    output.write(newHeader)
                    frames.forEach { output.write(it.bytes) }
                    output.write(syltFrame)
                    input.copyTo(output, COPY_BUFFER)
                }
            }
            try {
                Files.move(temporary.toPath(), mp3File.toPath(), StandardCopyOption.REPLACE_EXISTING)
            } catch (error: Exception) {
                throw SyltException("写回带歌词的 MP3 失败：${error.message ?: "文件占用或空间不足"}", error)
            }
        } finally {
            if (temporary.exists()) temporary.delete()
        }
    }

    /** 读取本工具写入的 SYLT 帧；用于自检、自动化测试以及排查播放器兼容性问题。 */
    fun read(mp3File: File): SyltData? {
        FileInputStream(mp3File).use { input ->
            val header = input.readFully(HEADER_SIZE)
            if (header[0] != 'I'.code.toByte() || header[1] != 'D'.code.toByte() || header[2] != '3'.code.toByte()) return null
            if ((header[3].toInt() and 0xFF) != 4) return null
            val flags = header[5].toInt() and 0xFF
            if ((flags and (FLAG_UNSYNCHRONISATION or FLAG_EXTENDED_HEADER or FLAG_FOOTER)) != 0) return null
            val body = input.readFully(decodeSynchsafe(header, 6))
            val frame = extractFrames(body).firstOrNull { it.id == "SYLT" }?.bytes ?: return null
            return parseSyltFrame(frame)
        }
    }

    private fun prepare(cues: List<SubtitleCue>): List<SubtitleCue> = cues
        .filter { it.text.isNotBlank() }
        .map { cue ->
            cue.copy(
                startMs = cue.startMs.coerceAtLeast(0L),
                endMs = cue.endMs.coerceAtLeast(cue.startMs.coerceAtLeast(0L) + 1L),
                text = cue.text.replace(Regex("\\s+"), " ").trim(),
            )
        }
        .filter { it.text.isNotBlank() }
        .sortedBy { it.startMs }
        .distinctBy { it.startMs to it.text }

    private fun buildSyltFrame(cues: List<SubtitleCue>, languageCode: String): ByteArray {
        val payload = ByteArrayOutputStream()
        payload.write(UTF_8)
        payload.write(id3Language(languageCode).toByteArray(Charsets.ISO_8859_1))
        payload.write(TIME_FORMAT_MILLISECONDS)
        payload.write(CONTENT_TYPE_LYRICS)
        payload.write("BMusicDownloader".toByteArray(Charsets.UTF_8))
        payload.write(0)
        cues.forEach { cue ->
            payload.write(cue.text.toByteArray(Charsets.UTF_8))
            payload.write(0)
            val timestamp = cue.startMs.coerceAtMost(0xFFFF_FFFFL).toInt()
            payload.write((timestamp ushr 24) and 0xFF)
            payload.write((timestamp ushr 16) and 0xFF)
            payload.write((timestamp ushr 8) and 0xFF)
            payload.write(timestamp and 0xFF)
        }
        val payloadBytes = payload.toByteArray()
        val frame = ByteArray(HEADER_SIZE + payloadBytes.size)
        "SYLT".toByteArray(Charsets.ISO_8859_1).copyInto(frame, 0)
        writeSynchsafe(frame, 4, payloadBytes.size)
        // frame[8..9] = 0,0 (status + format flags)
        payloadBytes.copyInto(frame, HEADER_SIZE)
        return frame
    }

    private fun parseSyltFrame(frame: ByteArray): SyltData? {
        if (frame.size < HEADER_SIZE + 6) return null
        val payload = frame.copyOfRange(HEADER_SIZE, frame.size)
        if ((payload[0].toInt() and 0xFF) != UTF_8) return null
        val language = String(payload, 1, 3, Charsets.ISO_8859_1)
        if ((payload[4].toInt() and 0xFF) != TIME_FORMAT_MILLISECONDS) return null
        var cursor = 6
        val descriptorEnd = payload.indexOf(0, cursor)
        if (descriptorEnd < 0) return null
        cursor = descriptorEnd + 1
        val lines = mutableListOf<SyltLine>()
        while (cursor < payload.size) {
            val end = payload.indexOf(0, cursor)
            if (end < 0 || end + 5 > payload.size) return null
            val text = String(payload, cursor, end - cursor, Charsets.UTF_8)
            cursor = end + 1
            val time = ((payload[cursor].toLong() and 0xFF) shl 24) or
                ((payload[cursor + 1].toLong() and 0xFF) shl 16) or
                ((payload[cursor + 2].toLong() and 0xFF) shl 8) or
                (payload[cursor + 3].toLong() and 0xFF)
            cursor += 4
            lines += SyltLine(time, text)
        }
        return SyltData(language, lines)
    }

    private data class Frame(val id: String, val bytes: ByteArray)

    private fun extractFrames(tagBody: ByteArray): List<Frame> {
        val frames = mutableListOf<Frame>()
        var cursor = 0
        while (cursor + HEADER_SIZE <= tagBody.size) {
            if (tagBody[cursor] == 0.toByte()) break // 其余是 ID3v2.4 的零填充。
            val id = String(tagBody, cursor, 4, Charsets.ISO_8859_1)
            if (!id.all { it in 'A'..'Z' || it in '0'..'9' }) throw SyltException("ID3 标签帧标识无效：$id")
            val size = decodeSynchsafe(tagBody, cursor + 4)
            val end = cursor + HEADER_SIZE + size
            if (size < 0 || end > tagBody.size) throw SyltException("ID3 标签帧不完整，无法写入歌词")
            frames += Frame(id, tagBody.copyOfRange(cursor, end))
            cursor = end
        }
        return frames
    }

    private fun id3Language(code: String): String {
        val language = code.trim().lowercase()
        return when {
            language.startsWith("zh") -> "zho"
            language.startsWith("en") -> "eng"
            language.startsWith("ja") -> "jpn"
            language.startsWith("ko") -> "kor"
            else -> "und"
        }
    }

    private fun InputStream.readFully(count: Int): ByteArray {
        if (count < 0) throw SyltException("MP3 标签长度无效")
        val bytes = ByteArray(count)
        var offset = 0
        while (offset < count) {
            val read = read(bytes, offset, count - offset)
            if (read < 0) throw SyltException("MP3 标签不完整")
            offset += read
        }
        return bytes
    }

    private fun decodeSynchsafe(bytes: ByteArray, offset: Int): Int =
        ((bytes[offset].toInt() and 0x7F) shl 21) or
            ((bytes[offset + 1].toInt() and 0x7F) shl 14) or
            ((bytes[offset + 2].toInt() and 0x7F) shl 7) or
            (bytes[offset + 3].toInt() and 0x7F)

    private fun writeSynchsafe(bytes: ByteArray, offset: Int, value: Int) {
        bytes[offset] = ((value ushr 21) and 0x7F).toByte()
        bytes[offset + 1] = ((value ushr 14) and 0x7F).toByte()
        bytes[offset + 2] = ((value ushr 7) and 0x7F).toByte()
        bytes[offset + 3] = (value and 0x7F).toByte()
    }

    private fun ByteArray.indexOf(value: Int, start: Int): Int {
        for (index in start until size) if ((this[index].toInt() and 0xFF) == value) return index
        return -1
    }

    private const val COPY_BUFFER = 128 * 1024
    private const val MAX_TAG_BYTES = 64 * 1024 * 1024
}

