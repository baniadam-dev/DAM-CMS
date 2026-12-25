package com.example.media

import android.content.Context
import android.net.Uri
import androidx.annotation.OptIn
import androidx.media3.common.C
import androidx.media3.common.MediaItem
import androidx.media3.common.Player
import androidx.media3.common.util.UnstableApi
import androidx.media3.datasource.DefaultHttpDataSource
import androidx.media3.datasource.HttpDataSource
import androidx.media3.exoplayer.DefaultLoadControl
import androidx.media3.exoplayer.DefaultRenderersFactory
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.exoplayer.hls.HlsMediaSource
import androidx.media3.exoplayer.rtsp.RtspMediaSource
import androidx.media3.exoplayer.source.DefaultMediaSourceFactory
import androidx.media3.exoplayer.source.MediaSource
import androidx.media3.exoplayer.trackselection.DefaultTrackSelector
import androidx.media3.exoplayer.upstream.DefaultLoadErrorHandlingPolicy
import androidx.media3.exoplayer.upstream.LoadErrorHandlingPolicy
import com.example.BuildConfig
import com.example.data.local.CameraEntity
import com.example.data.model.CameraProtocol
import com.example.data.model.StreamQuality
import javax.net.ssl.SSLSocketFactory

object StreamPlayerFactory {

    private const val STREAM_USER_AGENT = "DAM-CMS/1.0 (Android; Media3)"

    @OptIn(UnstableApi::class)
    fun createLivePlayer(
        context: Context,
        camera: CameraEntity,
        prepareNow: Boolean = true,
        forceTcpOverride: Boolean? = null,
        disableAudioOverride: Boolean? = null,
        overrideUri: String? = null,
        relaxQualityConstraint: Boolean = false
    ): ExoPlayer {
        val resolvedUri = overrideUri ?: camera.resolveStreamForQuality(camera.streamQuality).uri
        val parsedUri = Uri.parse(resolvedUri)
        val host = parsedUri.host
        require(!host.isNullOrBlank()) { "Host kamera tidak valid pada URL stream" }
        require(parsedUri.port in -1..65535) { "Port stream tidak valid" }

        val isRtsp = isRtspStream(camera.protocol, resolvedUri)
        val isHls = isHlsStream(camera.protocol, resolvedUri)

        // RTSP stays ultra-low-latency; HLS/HTTP uses larger buffers so live playlists do not fall behind the live window
        val loadControl = if (isRtsp) {
            DefaultLoadControl.Builder()
                .setBufferDurationsMs(
                    /* minBufferMs = */ 400,
                    /* maxBufferMs = */ 3_000,
                    /* bufferForPlaybackMs = */ 50,
                    /* bufferForPlaybackAfterRebufferMs = */ 150
                )
                .setPrioritizeTimeOverSizeThresholds(true)
                .build()
        } else {
            DefaultLoadControl.Builder()
                .setBufferDurationsMs(
                    /* minBufferMs = */ 2_500,
                    /* maxBufferMs = */ 15_000,
                    /* bufferForPlaybackMs = */ 1_000,
                    /* bufferForPlaybackAfterRebufferMs = */ 2_000
                )
                .setPrioritizeTimeOverSizeThresholds(true)
                .build()
        }

        // Disabling audio when muted prevents silent/empty RTSP audio tracks from stalling video in STATE_BUFFERING
        val disableAudio = disableAudioOverride ?: camera.isMuted
        val effectiveQuality = if (relaxQualityConstraint) StreamQuality.HD else camera.streamQuality
        val trackSelector = DefaultTrackSelector(context).apply {
            parameters = buildUponParameters()
                .setTrackTypeDisabled(C.TRACK_TYPE_AUDIO, disableAudio)
                .setAllowVideoMixedMimeTypeAdaptiveness(true)
                .apply {
                    if (effectiveQuality == StreamQuality.SD) {
                        setMaxVideoSize(effectiveQuality.maxWidth, effectiveQuality.maxHeight)
                        setMaxVideoBitrate(effectiveQuality.maxBitrate)
                    } else {
                        clearVideoSizeConstraints()
                        setMaxVideoBitrate(Int.MAX_VALUE)
                    }
                }
                .build()
        }

        val renderersFactory = DefaultRenderersFactory(context)
            .setEnableDecoderFallback(true)

        val player = ExoPlayer.Builder(context, renderersFactory)
            .setTrackSelector(trackSelector)
            .setLoadControl(loadControl)
            .setDetachSurfaceTimeoutMs(1_000L)
            .setReleaseTimeoutMs(1_000L)
            .build()

        try {
            val effectiveTcp = forceTcpOverride ?: camera.useTcp
            val mediaSource = buildMediaSource(context, camera, parsedUri, effectiveTcp)
            player.setMediaSource(mediaSource)
            player.videoScalingMode = C.VIDEO_SCALING_MODE_SCALE_TO_FIT
            player.volume = if (camera.isMuted) 0f else 1f
            player.repeatMode = if (!isRtsp && !isHls && camera.protocol == CameraProtocol.HTTP) {
                Player.REPEAT_MODE_ONE
            } else {
                Player.REPEAT_MODE_OFF
            }
            player.playWhenReady = true
            if (prepareNow) {
                player.prepare()
            }
            return player
        } catch (t: Throwable) {
            runCatching { player.release() }
            throw t
        }
    }

    @OptIn(UnstableApi::class)
    fun buildMediaSource(
        context: Context,
        camera: CameraEntity,
        parsedUri: Uri = Uri.parse(camera.resolvedStreamUri()),
        forceTcp: Boolean = camera.useTcp
    ): MediaSource {
        val uriText = parsedUri.toString()
        val mediaItem = MediaItem.fromUri(parsedUri)

        val isRtsp = isRtspStream(camera.protocol, uriText)
        val isHls = isHlsStream(camera.protocol, uriText)

        return when {
            isRtsp -> {
                RtspMediaSource.Factory()
                    .setForceUseRtpTcp(forceTcp)
                    .setTimeoutMs(6_000L)
                    .apply {
                        if (uriText.startsWith("rtsps://", ignoreCase = true)) {
                            setSocketFactory(SSLSocketFactory.getDefault())
                        }
                        if (BuildConfig.DEBUG) {
                            setDebugLoggingEnabled(true)
                        }
                    }
                    .createMediaSource(mediaItem)
            }
            isHls -> {
                HlsMediaSource.Factory(createHttpDataSourceFactory())
                    .setLoadErrorHandlingPolicy(createHlsLoadErrorPolicy())
                    .createMediaSource(mediaItem)
            }
            else -> {
                DefaultMediaSourceFactory(context)
                    .setDataSourceFactory(createHttpDataSourceFactory())
                    .createMediaSource(mediaItem)
            }
        }
    }

    @OptIn(UnstableApi::class)
    private fun createHttpDataSourceFactory(): DefaultHttpDataSource.Factory {
        return DefaultHttpDataSource.Factory()
            .setUserAgent(STREAM_USER_AGENT)
            .setConnectTimeoutMs(8_000)
            .setReadTimeoutMs(8_000)
            .setAllowCrossProtocolRedirects(true)
    }

    @OptIn(UnstableApi::class)
    private fun createHlsLoadErrorPolicy(): LoadErrorHandlingPolicy {
        return object : DefaultLoadErrorHandlingPolicy(3) {
            override fun getFallbackSelectionFor(
                fallbackOptions: LoadErrorHandlingPolicy.FallbackOptions,
                loadErrorInfo: LoadErrorHandlingPolicy.LoadErrorInfo
            ): LoadErrorHandlingPolicy.FallbackSelection? {
                val httpEx = loadErrorInfo.exception as? HttpDataSource.InvalidResponseCodeException
                if (httpEx != null && (httpEx.responseCode == 404 || httpEx.responseCode == 410)) {
                    if (fallbackOptions.isFallbackAvailable(FALLBACK_TYPE_TRACK)) {
                        return LoadErrorHandlingPolicy.FallbackSelection(
                            FALLBACK_TYPE_TRACK,
                            DEFAULT_TRACK_EXCLUSION_MS
                        )
                    }
                    if (fallbackOptions.isFallbackAvailable(FALLBACK_TYPE_LOCATION)) {
                        return LoadErrorHandlingPolicy.FallbackSelection(
                            FALLBACK_TYPE_LOCATION,
                            DEFAULT_LOCATION_EXCLUSION_MS
                        )
                    }
                }
                return super.getFallbackSelectionFor(fallbackOptions, loadErrorInfo)
            }
        }
    }

    fun createFilePlayer(context: Context, filePath: String): ExoPlayer {
        return ExoPlayer.Builder(context).build().apply {
            setMediaItem(MediaItem.fromUri(Uri.fromFile(java.io.File(filePath))))
            playWhenReady = true
            prepare()
        }
    }

    internal fun isRtspStream(protocol: CameraProtocol, uriText: String): Boolean {
        return protocol == CameraProtocol.RTSP ||
            uriText.startsWith("rtsp://", ignoreCase = true) ||
            uriText.startsWith("rtsps://", ignoreCase = true)
    }

    internal fun isHlsStream(protocol: CameraProtocol, uriText: String): Boolean {
        return protocol == CameraProtocol.HLS ||
            uriText.contains(".m3u8", ignoreCase = true)
    }
}
