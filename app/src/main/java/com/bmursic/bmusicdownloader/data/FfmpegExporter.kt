package com.bmursic.bmusicdownloader.data

import com.arthenica.ffmpegkit.FFmpegKit
import com.arthenica.ffmpegkit.FFmpegSessionCompleteCallback
import com.arthenica.ffmpegkit.ReturnCode
import com.arthenica.ffmpegkit.StatisticsCallback
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlin.coroutines.resume
import kotlin.coroutines.resumeWithException

/** 对 FFmpegKit 的薄封装：参数数组调用，不经过字符串拼接；协程取消会中止当前 FFmpeg 会话。 */
class FfmpegExporter {
    suspend fun execute(
        arguments: List<String>,
        durationMs: Long,
        onProgress: (Float) -> Unit,
    ) = suspendCancellableCoroutine<Unit> { continuation ->
        var lastProgress = -1f
        val completeCallback = FFmpegSessionCompleteCallback { session ->
            if (!continuation.isActive) return@FFmpegSessionCompleteCallback
            val returnCode = session.returnCode
            if (ReturnCode.isSuccess(returnCode)) {
                continuation.resume(Unit)
            } else {
                val code = returnCode?.value?.toString() ?: "?"
                val detail = buildErrorDetail(session.output, session.failStackTrace)
                continuation.resumeWithException(ExportException("FFmpeg 转码失败（返回码 $code）", detail))
            }
        }
        val statisticsCallback = StatisticsCallback { statistics ->
            if (durationMs > 0L && continuation.isActive) {
                val progress = (statistics.time.toDouble() / durationMs.toDouble()).toFloat().coerceIn(0f, 0.99f)
                if (progress - lastProgress >= 0.01f) {
                    lastProgress = progress
                    onProgress(progress)
                }
            }
        }
        val session = try {
            FFmpegKit.executeWithArgumentsAsync(
                arguments.toTypedArray(),
                completeCallback,
                null,
                statisticsCallback,
            )
        } catch (error: Throwable) {
            continuation.resumeWithException(
                ExportException("无法启动 FFmpeg 转码引擎。", error.message, error),
            )
            return@suspendCancellableCoroutine
        }
        continuation.invokeOnCancellation {
            runCatching { FFmpegKit.cancel(session.sessionId) }
        }
    }

    private fun buildErrorDetail(output: String?, stackTrace: String?): String? {
        val tail = output?.lineSequence()?.toList()?.takeLast(10)?.joinToString("\n")?.takeIf { it.isNotBlank() }
        if (tail != null) return tail
        return stackTrace?.take(1200)
    }
}

