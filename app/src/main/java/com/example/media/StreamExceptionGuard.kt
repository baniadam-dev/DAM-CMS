package com.example.media

import android.util.Log
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.asSharedFlow
import java.util.concurrent.atomic.AtomicBoolean

data class StreamThreadCrash(
    val threadName: String,
    val summary: String,
    val timestampMs: Long = System.currentTimeMillis()
)

/**
 * Guards against uncaught RuntimeExceptions / Errors thrown asynchronously inside Media3
 * RTSP/ExoPlayer internal worker threads (e.g. malformed CCTV SDP, unsupported RTP headers,
 * or assertions on RtspClient's playback handler) so the channel transitions cleanly to OFFLINE
 * with diagnostics instead of force-closing the entire app.
 *
 * All non-player threads (main UI thread, coroutines, Room, etc.) are forwarded directly to the
 * system's default UncaughtExceptionHandler.
 */
object StreamExceptionGuard {
    private const val TAG = "DAM_CMS_StreamGuard"
    private val installed = AtomicBoolean(false)

    private val _events = MutableSharedFlow<StreamThreadCrash>(extraBufferCapacity = 16)
    val events: SharedFlow<StreamThreadCrash> = _events.asSharedFlow()

    fun install() {
        if (!installed.compareAndSet(false, true)) return
        val previousHandler = Thread.getDefaultUncaughtExceptionHandler()
        Thread.setDefaultUncaughtExceptionHandler { thread, throwable ->
            if (isMediaPlayerWorkerThread(thread)) {
                val simpleName = throwable::class.java.simpleName.ifBlank { "Error" }
                val detail = throwable.message?.takeIf { it.isNotBlank() } ?: "Kesalahan internal pemutar stream"
                val summary = "$simpleName: $detail"
                Log.e(TAG, "Intercepted internal Media3/RTSP crash on thread '${thread.name}': $summary", throwable)
                _events.tryEmit(StreamThreadCrash(threadName = thread.name, summary = summary))
            } else {
                previousHandler?.uncaughtException(thread, throwable)
            }
        }
    }

    internal fun isMediaPlayerWorkerThread(thread: Thread): Boolean {
        val name = thread.name
        return name.startsWith("ExoPlayer:", ignoreCase = true) ||
            name.contains("RtspMessageChannel", ignoreCase = true) ||
            name.contains("MediaCodec", ignoreCase = true)
    }
}
