package com.example.media

import android.content.Context
import android.net.Uri
import android.util.Log
import com.example.data.model.StreamQuality
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import org.videolan.libvlc.LibVLC
import org.videolan.libvlc.Media
import org.videolan.libvlc.MediaPlayer

import java.util.Collections
import java.util.WeakHashMap

object LibVlcEngine {
    private const val TAG = "DAM_CMS_VLC"

    @Volatile
    private var instance: LibVLC? = null
    private val releaseScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val releasedPlayers: MutableSet<MediaPlayer> =
        Collections.synchronizedSet(Collections.newSetFromMap(WeakHashMap()))

    fun getLibVlc(context: Context): LibVLC {
        return instance ?: synchronized(this) {
            instance ?: LibVLC(
                context.applicationContext,
                arrayListOf(
                    "--no-drop-late-frames",
                    "--no-skip-frames",
                    "--rtsp-frame-buffer-size=500000",
                    "--network-caching=400",
                    "--live-caching=400",
                    "--file-caching=400",
                    "--clock-jitter=0",
                    "--clock-synchro=0",
                    "--no-stats"
                )
            ).also { instance = it }
        }
    }

    fun createRtspPlayer(context: Context): MediaPlayer {
        return MediaPlayer(getLibVlc(context))
    }

    fun buildRtspMedia(
        context: Context,
        streamUri: String,
        useTcp: Boolean,
        disableAudio: Boolean,
        quality: StreamQuality = StreamQuality.HD
    ): Media {
        val libVlc = getLibVlc(context)
        val cacheMs = if (quality == StreamQuality.SD) 250 else 400
        return Media(libVlc, Uri.parse(streamUri)).apply {
            // Try hardware MediaCodec first, automatically fallback to FFmpeg software decode
            // when cameras like V380 send non-standard SPS/PPS or HEVC streams
            setHWDecoderEnabled(true, false)
            addOption(if (useTcp) ":rtsp-tcp" else ":no-rtsp-tcp")
            addOption(":network-caching=$cacheMs")
            addOption(":live-caching=$cacheMs")
            addOption(":rtsp-timeout=6")
            if (disableAudio) {
                addOption(":no-audio")
            }
        }
    }

    fun releasePlayerAsync(player: MediaPlayer) {
        if (!releasedPlayers.add(player)) return
        releaseScope.launch {
            runCatching {
                player.stop()
            }.onFailure { err ->
                Log.w(TAG, "Error stopping VLC player", err)
            }
            runCatching {
                player.release()
            }.onFailure { err ->
                Log.w(TAG, "Error releasing VLC player", err)
            }
        }
    }
}
