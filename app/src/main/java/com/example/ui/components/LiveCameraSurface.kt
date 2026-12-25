package com.example.ui.components

import android.os.SystemClock
import android.view.TextureView
import androidx.annotation.OptIn
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.viewinterop.AndroidView
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.media3.common.C
import androidx.media3.common.PlaybackException
import androidx.media3.common.Player
import androidx.media3.common.Tracks
import androidx.media3.common.VideoSize
import androidx.media3.common.util.UnstableApi
import androidx.media3.datasource.HttpDataSource
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.exoplayer.source.BehindLiveWindowException
import com.example.data.local.CameraEntity
import com.example.data.model.CameraProtocol
import com.example.data.model.StreamQuality
import com.example.data.model.StreamStatus
import com.example.data.repository.CmsRepository
import com.example.media.StreamExceptionGuard
import com.example.media.StreamPlayerFactory
import kotlinx.coroutines.delay

@OptIn(UnstableApi::class)
@Composable
fun LiveCameraSurface(
    camera: CameraEntity,
    reconnectNonce: Int,
    autoReconnect: Boolean,
    isStreamActive: Boolean = true,
    zoomScale: Float = 1f,
    panX: Float = 0f,
    panY: Float = 0f,
    onStatusChanged: (StreamStatus) -> Unit,
    onErrorMessage: (String?) -> Unit = {},
    onResolutionChanged: (String) -> Unit = {},
    onRegisterTextureView: (TextureView) -> Unit,
    onUnregisterTextureView: (TextureView) -> Unit,
    modifier: Modifier = Modifier
) {
    key(camera.id) {
        val context = LocalContext.current
        val lifecycleOwner = LocalLifecycleOwner.current

        var isLifecycleStarted by remember {
            mutableStateOf(lifecycleOwner.lifecycle.currentState.isAtLeast(Lifecycle.State.STARTED))
        }
        DisposableEffect(lifecycleOwner) {
            val observer = LifecycleEventObserver { _, _ ->
                isLifecycleStarted = lifecycleOwner.lifecycle.currentState.isAtLeast(Lifecycle.State.STARTED)
            }
            lifecycleOwner.lifecycle.addObserver(observer)
            onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
        }

        val shouldRun = isStreamActive && isLifecycleStarted
        val isRtsp = camera.protocol == CameraProtocol.RTSP ||
            camera.streamUrl.trim().startsWith("rtsp", ignoreCase = true)

        if (isRtsp) {
            LibVlcCameraSurface(
                camera = camera,
                shouldRun = shouldRun,
                reconnectNonce = reconnectNonce,
                autoReconnect = autoReconnect,
                zoomScale = zoomScale,
                panX = panX,
                panY = panY,
                onStatusChanged = onStatusChanged,
                onErrorMessage = onErrorMessage,
                onResolutionChanged = onResolutionChanged,
                onRegisterTextureView = onRegisterTextureView,
                onUnregisterTextureView = onUnregisterTextureView,
                modifier = modifier
            )
        } else {
            val resolvedStream = remember(
                camera.streamUrl,
                camera.streamUrlSd,
                camera.username,
                camera.password,
                camera.protocol,
                camera.streamQuality
            ) {
                camera.resolveStreamForQuality(camera.streamQuality)
            }
            val fallbackUri = remember(resolvedStream.uri, resolvedStream.fallbackUri) {
                when {
                    resolvedStream.fallbackUri != null -> resolvedStream.fallbackUri
                    resolvedStream.uri.equals(CmsRepository.LEGACY_APPLE_DEMO_HLS_URL, ignoreCase = true) ->
                        CmsRepository.WORKING_DEMO_HLS_URL
                    else -> null
                }
            }

            var retryCounter by remember { mutableIntStateOf(0) }
            var liveWindowRecoveryCount by remember(
                camera.streamUrl,
                camera.streamUrlSd,
                camera.streamQuality,
                reconnectNonce
            ) { mutableIntStateOf(0) }
            var lastLiveWindowRecoveryMs by remember(
                camera.streamUrl,
                camera.streamUrlSd,
                camera.streamQuality,
                reconnectNonce
            ) { mutableLongStateOf(0L) }
            var useFallbackUrl by remember(
                camera.streamUrl,
                camera.streamUrlSd,
                camera.streamQuality,
                reconnectNonce
            ) { mutableStateOf(false) }
            var relaxQualityFallback by remember(
                camera.streamUrl,
                camera.streamUrlSd,
                camera.streamQuality,
                reconnectNonce
            ) { mutableStateOf(false) }
            var disableAudioOverride by remember(reconnectNonce) { mutableStateOf<Boolean?>(null) }
            var statusHint by remember(camera.streamQuality, reconnectNonce) { mutableStateOf<String?>(null) }
            var internalStatus by remember { mutableStateOf(StreamStatus.CONNECTING) }
            var allowAutoRetry by remember { mutableStateOf(true) }
            var activePlayer by remember { mutableStateOf<ExoPlayer?>(null) }

            val activeUri = if (useFallbackUrl && fallbackUri != null) {
                fallbackUri
            } else {
                resolvedStream.uri
            }

            val textureView = remember {
                TextureView(context).apply {
                    isOpaque = true
                }
            }

            LaunchedEffect(camera.id) {
                StreamExceptionGuard.events.collect { crash ->
                    if (activePlayer != null && internalStatus != StreamStatus.LIVE) {
                        allowAutoRetry = false
                        internalStatus = StreamStatus.OFFLINE
                        onErrorMessage("Stream tidak didukung (${crash.summary})")
                        onStatusChanged(StreamStatus.OFFLINE)
                        val stalled = activePlayer
                        activePlayer = null
                        runCatching { stalled?.release() }
                    }
                }
            }

            LaunchedEffect(activePlayer, camera.isMuted, disableAudioOverride, camera.streamQuality, relaxQualityFallback) {
                runCatching {
                    val player = activePlayer ?: return@runCatching
                    val disableAudio = disableAudioOverride ?: camera.isMuted
                    val quality = if (relaxQualityFallback) StreamQuality.HD else camera.streamQuality
                    player.volume = if (camera.isMuted) 0f else 1f
                    player.trackSelectionParameters = player.trackSelectionParameters
                        .buildUpon()
                        .setTrackTypeDisabled(C.TRACK_TYPE_AUDIO, disableAudio)
                        .apply {
                            if (quality == StreamQuality.SD) {
                                setMaxVideoSize(quality.maxWidth, quality.maxHeight)
                                setMaxVideoBitrate(quality.maxBitrate)
                            } else {
                                clearVideoSizeConstraints()
                                setMaxVideoBitrate(Int.MAX_VALUE)
                            }
                        }
                        .build()
                }
            }

            LaunchedEffect(shouldRun, internalStatus, disableAudioOverride, reconnectNonce, retryCounter, liveWindowRecoveryCount) {
                if (!shouldRun || internalStatus != StreamStatus.CONNECTING) return@LaunchedEffect
                delay(8_000L)
                if (!shouldRun || internalStatus != StreamStatus.CONNECTING) return@LaunchedEffect

                if (!camera.isMuted && disableAudioOverride != true) {
                    statusHint = "Memuat video tanpa audio…"
                    disableAudioOverride = true
                } else {
                    allowAutoRetry = true
                    internalStatus = StreamStatus.OFFLINE
                    onErrorMessage("Stream buffering terlalu lama.")
                    onStatusChanged(StreamStatus.OFFLINE)
                    val stalled = activePlayer
                    activePlayer = null
                    runCatching {
                        stalled?.stop()
                        stalled?.release()
                    }
                }
            }

            LaunchedEffect(internalStatus, autoReconnect, allowAutoRetry, shouldRun) {
                if (shouldRun && internalStatus == StreamStatus.OFFLINE && autoReconnect && allowAutoRetry) {
                    delay(5_000L)
                    statusHint = null
                    retryCounter++
                }
            }

            DisposableEffect(
                shouldRun,
                camera.id,
                activeUri,
                relaxQualityFallback,
                camera.protocol,
                disableAudioOverride,
                reconnectNonce,
                retryCounter,
                textureView
            ) {
                if (!shouldRun) {
                    return@DisposableEffect onDispose { }
                }

                allowAutoRetry = true
                internalStatus = StreamStatus.CONNECTING
                onErrorMessage(statusHint)
                onStatusChanged(StreamStatus.CONNECTING)

                val createdPlayer = try {
                    StreamPlayerFactory.createLivePlayer(
                        context = context,
                        camera = camera,
                        prepareNow = false,
                        disableAudioOverride = disableAudioOverride,
                        overrideUri = activeUri,
                        relaxQualityConstraint = relaxQualityFallback
                    )
                } catch (t: Throwable) {
                    allowAutoRetry = false
                    internalStatus = StreamStatus.OFFLINE
                    onErrorMessage(t.localizedMessage ?: "URL atau stream kamera tidak valid")
                    onStatusChanged(StreamStatus.OFFLINE)
                    null
                }

                if (createdPlayer == null) {
                    return@DisposableEffect onDispose { }
                }

                activePlayer = createdPlayer

                val listener = object : Player.Listener {
                    override fun onPlaybackStateChanged(playbackState: Int) {
                        val status = when (playbackState) {
                            Player.STATE_BUFFERING -> StreamStatus.CONNECTING
                            Player.STATE_READY -> if (createdPlayer.playWhenReady) StreamStatus.LIVE else StreamStatus.PAUSED
                            Player.STATE_ENDED, Player.STATE_IDLE -> {
                                val pendingError = createdPlayer.playerError
                                val canRecoverLiveWindow = pendingError != null &&
                                    isBehindLiveWindowError(pendingError) &&
                                    (SystemClock.elapsedRealtime() - lastLiveWindowRecoveryMs > LIVE_WINDOW_RECOVERY_RESET_MS ||
                                        liveWindowRecoveryCount < MAX_LIVE_WINDOW_RECOVERIES)
                                if (canRecoverLiveWindow) {
                                    StreamStatus.CONNECTING
                                } else if (pendingError != null || internalStatus == StreamStatus.OFFLINE) {
                                    StreamStatus.OFFLINE
                                } else {
                                    StreamStatus.CONNECTING
                                }
                            }
                            else -> StreamStatus.CONNECTING
                        }
                        internalStatus = status
                        if (status == StreamStatus.LIVE) {
                            statusHint = null
                            onErrorMessage(null)
                        }
                        onStatusChanged(status)
                    }

                    override fun onRenderedFirstFrame() {
                        statusHint = null
                        internalStatus = StreamStatus.LIVE
                        onErrorMessage(null)
                        onStatusChanged(StreamStatus.LIVE)
                    }

                    override fun onTracksChanged(tracks: Tracks) {
                        val videoGroups = tracks.groups.filter { it.type == C.TRACK_TYPE_VIDEO }
                        if (videoGroups.isNotEmpty() && videoGroups.none { it.isSupported }) {
                            val codecs = videoGroups
                                .flatMap { group ->
                                    (0 until group.length).mapNotNull { idx ->
                                        group.getTrackFormat(idx).sampleMimeType?.substringAfter('/')
                                    }
                                }
                                .distinct()
                                .joinToString("/")
                                .ifEmpty { "video" }
                            allowAutoRetry = false
                            internalStatus = StreamStatus.OFFLINE
                            onErrorMessage("Codec $codecs tidak didukung pemutar.")
                            onStatusChanged(StreamStatus.OFFLINE)
                        }
                    }

                    override fun onPlayerError(error: PlaybackException) {
                        if (isBehindLiveWindowError(error)) {
                            val now = SystemClock.elapsedRealtime()
                            if (now - lastLiveWindowRecoveryMs > LIVE_WINDOW_RECOVERY_RESET_MS) {
                                liveWindowRecoveryCount = 0
                            }
                            if (liveWindowRecoveryCount < MAX_LIVE_WINDOW_RECOVERIES) {
                                liveWindowRecoveryCount++
                                lastLiveWindowRecoveryMs = now
                                internalStatus = StreamStatus.CONNECTING
                                onErrorMessage("Menyinkronkan ulang ke siaran langsung…")
                                onStatusChanged(StreamStatus.CONNECTING)
                                runCatching {
                                    createdPlayer.seekToDefaultPosition()
                                    createdPlayer.playWhenReady = true
                                    createdPlayer.prepare()
                                }.onFailure {
                                    allowAutoRetry = true
                                    internalStatus = StreamStatus.OFFLINE
                                    onErrorMessage(formatPlaybackError(error))
                                    onStatusChanged(StreamStatus.OFFLINE)
                                }
                                return
                            }
                        }
                        val is404 = isHttp404Error(error)
                        if (is404 && !useFallbackUrl && fallbackUri != null) {
                            statusHint = "Stream tidak ditemukan (404), beralih ke cadangan…"
                            useFallbackUrl = true
                            return
                        }
                        if (is404 && !relaxQualityFallback && camera.streamQuality == StreamQuality.SD) {
                            statusHint = "Varian SD tidak tersedia (404), mencoba kualitas otomatis…"
                            relaxQualityFallback = true
                            return
                        }
                        val msg = "${error.message.orEmpty()} ${error.cause?.message.orEmpty()}"
                        allowAutoRetry = isTransientError(error, msg)
                        internalStatus = StreamStatus.OFFLINE
                        onErrorMessage(formatPlaybackError(error))
                        onStatusChanged(StreamStatus.OFFLINE)
                    }

                    override fun onVideoSizeChanged(videoSize: VideoSize) {
                        if (videoSize.width > 0 && videoSize.height > 0) {
                            onResolutionChanged("${videoSize.height}p")
                        }
                    }
                }

                createdPlayer.addListener(listener)
                runCatching {
                    createdPlayer.setVideoTextureView(textureView)
                    onRegisterTextureView(textureView)
                    createdPlayer.prepare()
                }.onFailure { err ->
                    allowAutoRetry = false
                    internalStatus = StreamStatus.OFFLINE
                    onErrorMessage(err.localizedMessage ?: "Gagal membuka koneksi stream")
                    onStatusChanged(StreamStatus.OFFLINE)
                }

                onDispose {
                    activePlayer = null
                    onUnregisterTextureView(textureView)
                    createdPlayer.removeListener(listener)
                    runCatching { createdPlayer.stop() }
                    runCatching { createdPlayer.clearVideoTextureView(textureView) }
                    runCatching { createdPlayer.release() }
                }
            }

            AndroidView(
                factory = { textureView },
                modifier = modifier
                    .clipToBounds()
                    .graphicsLayer {
                        scaleX = zoomScale
                        scaleY = zoomScale
                        translationX = panX
                        translationY = panY
                    }
            )
        }
    }
}

private const val MAX_LIVE_WINDOW_RECOVERIES = 3
private const val LIVE_WINDOW_RECOVERY_RESET_MS = 30_000L

private fun isBehindLiveWindowError(error: PlaybackException): Boolean {
    return isBehindLiveWindowCause(error.errorCode, error.cause)
}

internal fun isBehindLiveWindowCause(errorCode: Int, cause: Throwable?): Boolean {
    if (errorCode == PlaybackException.ERROR_CODE_BEHIND_LIVE_WINDOW) {
        return true
    }
    var current = cause
    while (current != null) {
        if (current is BehindLiveWindowException) {
            return true
        }
        current = current.cause
    }
    return false
}

private fun isHttp404Error(error: PlaybackException): Boolean {
    var current: Throwable? = error.cause
    while (current != null) {
        if (current is HttpDataSource.InvalidResponseCodeException && current.responseCode == 404) {
            return true
        }
        current = current.cause
    }
    val combined = "${error.message.orEmpty()} ${error.cause?.message.orEmpty()}"
    return combined.contains("404") || combined.contains("Not Found", ignoreCase = true)
}

private fun isTransientError(error: PlaybackException, combinedMessage: String): Boolean {
    if (combinedMessage.contains("401") || combinedMessage.contains("Unauthorized", ignoreCase = true)) {
        return false
    }
    return when (error.errorCode) {
        PlaybackException.ERROR_CODE_IO_NETWORK_CONNECTION_FAILED,
        PlaybackException.ERROR_CODE_IO_NETWORK_CONNECTION_TIMEOUT,
        PlaybackException.ERROR_CODE_IO_UNSPECIFIED,
        PlaybackException.ERROR_CODE_TIMEOUT,
        PlaybackException.ERROR_CODE_BEHIND_LIVE_WINDOW -> true
        else -> false
    }
}

private fun formatPlaybackError(error: PlaybackException): String {
    val msg = error.message.orEmpty()
    val causeMsg = error.cause?.message.orEmpty()
    val combined = "$msg $causeMsg"
    return when {
        isBehindLiveWindowError(error) ->
            "Siaran langsung tertinggal dari server. Menghubungkan ulang…"
        combined.contains("401") || combined.contains("Unauthorized", ignoreCase = true) ->
            "Autentikasi ditolak (401). Cek username/password."
        combined.contains("404") || combined.contains("Not Found", ignoreCase = true) ->
            "Path stream tidak ditemukan (404). Cek URL stream."
        combined.contains("timeout", ignoreCase = true) ||
            error.errorCode == PlaybackException.ERROR_CODE_IO_NETWORK_CONNECTION_TIMEOUT ->
            "Koneksi timeout."
        error.errorCode == PlaybackException.ERROR_CODE_IO_NETWORK_CONNECTION_FAILED ->
            "Kamera tidak terjangkau di jaringan."
        error.errorCode == PlaybackException.ERROR_CODE_DECODER_INIT_FAILED ||
            error.errorCode == PlaybackException.ERROR_CODE_DECODING_FAILED ->
            "Codec video tidak didukung perangkat."
        else -> "Sinyal terputus (${error.errorCodeName})"
    }
}
