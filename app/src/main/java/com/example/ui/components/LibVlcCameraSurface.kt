package com.example.ui.components

import android.net.Uri
import android.os.Handler
import android.os.Looper
import android.view.TextureView
import android.view.View
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.viewinterop.AndroidView
import com.example.data.local.CameraEntity
import com.example.data.model.StreamStatus
import com.example.media.LibVlcEngine
import kotlinx.coroutines.delay
import org.videolan.libvlc.MediaPlayer
import org.videolan.libvlc.interfaces.IVLCVout

@Composable
fun LibVlcCameraSurface(
    camera: CameraEntity,
    shouldRun: Boolean,
    reconnectNonce: Int,
    autoReconnect: Boolean,
    zoomScale: Float,
    panX: Float,
    panY: Float,
    onStatusChanged: (StreamStatus) -> Unit,
    onErrorMessage: (String?) -> Unit,
    onResolutionChanged: (String) -> Unit,
    onRegisterTextureView: (TextureView) -> Unit,
    onUnregisterTextureView: (TextureView) -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val mainHandler = remember { Handler(Looper.getMainLooper()) }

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

    var retryCounter by remember { mutableIntStateOf(0) }
    var useFallbackUrl by remember(
        camera.streamUrl,
        camera.streamUrlSd,
        camera.streamQuality,
        reconnectNonce
    ) { mutableStateOf(false) }
    var forceTcpOverride by remember(
        camera.useTcp,
        camera.streamQuality,
        useFallbackUrl,
        reconnectNonce
    ) { mutableStateOf<Boolean?>(null) }
    var triedAlternateTransport by remember(
        camera.useTcp,
        camera.streamQuality,
        useFallbackUrl,
        reconnectNonce
    ) { mutableStateOf(false) }
    var statusHint by remember(
        camera.useTcp,
        camera.streamQuality,
        reconnectNonce
    ) { mutableStateOf<String?>(null) }
    var internalStatus by remember { mutableStateOf(StreamStatus.CONNECTING) }
    var allowAutoRetry by remember { mutableStateOf(true) }
    var activePlayer by remember { mutableStateOf<MediaPlayer?>(null) }

    val activeUri = if (useFallbackUrl && resolvedStream.fallbackUri != null) {
        resolvedStream.fallbackUri
    } else {
        resolvedStream.uri
    }

    val textureView = remember {
        TextureView(context).apply {
            isOpaque = true
        }
    }

    LaunchedEffect(activePlayer, camera.isMuted) {
        runCatching {
            activePlayer?.volume = if (camera.isMuted) 0 else 100
        }
    }

    // Watchdog: if first transport (TCP/UDP) stalls in buffering/connecting > 6s, auto-flip TCP <-> UDP.
    // If an alternate HD/SD sub-stream stalls, fall back to the primary URL before marking OFFLINE.
    LaunchedEffect(shouldRun, internalStatus, forceTcpOverride, useFallbackUrl, camera.streamQuality, reconnectNonce, retryCounter) {
        if (!shouldRun || internalStatus != StreamStatus.CONNECTING) return@LaunchedEffect
        delay(if (!triedAlternateTransport) 6_000L else 8_000L)
        if (!shouldRun || internalStatus != StreamStatus.CONNECTING) return@LaunchedEffect

        if (!triedAlternateTransport) {
            val nextTcp = !(forceTcpOverride ?: camera.useTcp)
            triedAlternateTransport = true
            statusHint = "Mencoba mode ${if (nextTcp) "TCP" else "UDP"}…"
            forceTcpOverride = nextTcp
        } else if (!useFallbackUrl && resolvedStream.fallbackUri != null) {
            statusHint = "Mode ${camera.streamQuality.shortLabel} tidak tersedia, kembali ke URL utama…"
            useFallbackUrl = true
        } else {
            allowAutoRetry = true
            internalStatus = StreamStatus.OFFLINE
            onErrorMessage("Tidak ada respon stream RTSP. Cek IP kamera, port 554, dan username/password.")
            onStatusChanged(StreamStatus.OFFLINE)
            val stalled = activePlayer
            activePlayer = null
            if (stalled != null) {
                runCatching {
                    stalled.setEventListener(null)
                    val vout = stalled.vlcVout
                    if (vout.areViewsAttached()) vout.detachViews()
                }
                LibVlcEngine.releasePlayerAsync(stalled)
            }
        }
    }

    LaunchedEffect(internalStatus, autoReconnect, allowAutoRetry, shouldRun) {
        if (shouldRun && internalStatus == StreamStatus.OFFLINE && autoReconnect && allowAutoRetry) {
            delay(5_000L)
            triedAlternateTransport = false
            forceTcpOverride = null
            useFallbackUrl = false
            statusHint = null
            retryCounter++
        }
    }

    DisposableEffect(
        shouldRun,
        camera.id,
        activeUri,
        camera.useTcp,
        camera.streamQuality,
        forceTcpOverride,
        reconnectNonce,
        retryCounter,
        textureView
    ) {
        if (!shouldRun) {
            return@DisposableEffect onDispose { }
        }

        val resolvedUri = activeUri
        val parsed = runCatching { Uri.parse(resolvedUri) }.getOrNull()
        val host = parsed?.host
        if (host.isNullOrBlank() || parsed.port !in -1..65535) {
            allowAutoRetry = false
            internalStatus = StreamStatus.OFFLINE
            onErrorMessage("Alamat IP atau port RTSP kamera tidak valid.")
            onStatusChanged(StreamStatus.OFFLINE)
            return@DisposableEffect onDispose { }
        }

        allowAutoRetry = true
        internalStatus = StreamStatus.CONNECTING
        onErrorMessage(statusHint)
        onStatusChanged(StreamStatus.CONNECTING)

        val vlcPlayer = try {
            LibVlcEngine.createRtspPlayer(context)
        } catch (t: Throwable) {
            allowAutoRetry = false
            internalStatus = StreamStatus.OFFLINE
            onErrorMessage(t.localizedMessage ?: "Gagal memuat engine RTSP")
            onStatusChanged(StreamStatus.OFFLINE)
            return@DisposableEffect onDispose { }
        }

        activePlayer = vlcPlayer
        val vlcOut = vlcPlayer.vlcVout

        val layoutListener = View.OnLayoutChangeListener { _, left, top, right, bottom, _, _, _, _ ->
            val w = right - left
            val h = bottom - top
            if (w > 0 && h > 0 && vlcOut.areViewsAttached()) {
                vlcOut.setWindowSize(w, h)
            }
        }
        textureView.addOnLayoutChangeListener(layoutListener)

        val videoLayoutListener = IVLCVout.OnNewVideoLayoutListener { vout, width, height, visibleWidth, visibleHeight, _, _ ->
            mainHandler.post {
                val displayW = textureView.width
                val displayH = textureView.height
                if (displayW > 0 && displayH > 0 && vout.areViewsAttached()) {
                    vout.setWindowSize(displayW, displayH)
                }
                val h = if (visibleHeight > 0) visibleHeight else height
                if (h > 0 && (visibleWidth > 0 || width > 0)) {
                    onResolutionChanged("${h}p")
                }
            }
        }

        var disposed = false
        val eventListener = MediaPlayer.EventListener { event ->
            mainHandler.post {
                if (disposed) return@post
                when (event.type) {
                    MediaPlayer.Event.Opening -> {
                        internalStatus = StreamStatus.CONNECTING
                        onStatusChanged(StreamStatus.CONNECTING)
                    }
                    MediaPlayer.Event.Vout -> {
                        if (event.voutCount > 0) {
                            statusHint = null
                            internalStatus = StreamStatus.LIVE
                            onErrorMessage(null)
                            onStatusChanged(StreamStatus.LIVE)
                        }
                    }
                    MediaPlayer.Event.Playing -> {
                        vlcPlayer.volume = if (camera.isMuted) 0 else 100
                        statusHint = null
                        internalStatus = StreamStatus.LIVE
                        onErrorMessage(null)
                        onStatusChanged(StreamStatus.LIVE)
                    }
                    MediaPlayer.Event.Paused -> {
                        internalStatus = StreamStatus.PAUSED
                        onStatusChanged(StreamStatus.PAUSED)
                    }
                    MediaPlayer.Event.EndReached -> {
                        allowAutoRetry = true
                        internalStatus = StreamStatus.OFFLINE
                        onErrorMessage("Stream RTSP terputus.")
                        onStatusChanged(StreamStatus.OFFLINE)
                    }
                    MediaPlayer.Event.EncounteredError -> {
                        val effectiveTcp = forceTcpOverride ?: camera.useTcp
                        if (!triedAlternateTransport) {
                            val nextTcp = !effectiveTcp
                            triedAlternateTransport = true
                            statusHint = "Mencoba mode ${if (nextTcp) "TCP" else "UDP"}…"
                            forceTcpOverride = nextTcp
                        } else if (!useFallbackUrl && resolvedStream.fallbackUri != null) {
                            statusHint = "Mode ${camera.streamQuality.shortLabel} tidak tersedia, kembali ke URL utama…"
                            useFallbackUrl = true
                        } else {
                            allowAutoRetry = true
                            internalStatus = StreamStatus.OFFLINE
                            onErrorMessage("Gagal terhubung ke RTSP kamera. Cek URL, password, atau jaringan Wi-Fi.")
                            onStatusChanged(StreamStatus.OFFLINE)
                        }
                    }
                }
            }
        }

        try {
            vlcPlayer.setEventListener(eventListener)
            vlcOut.setVideoView(textureView)
            vlcOut.attachViews(videoLayoutListener)
            if (textureView.width > 0 && textureView.height > 0) {
                vlcOut.setWindowSize(textureView.width, textureView.height)
            }
            onRegisterTextureView(textureView)

            val effectiveTcp = forceTcpOverride ?: camera.useTcp
            val media = LibVlcEngine.buildRtspMedia(
                context = context,
                streamUri = resolvedUri,
                useTcp = effectiveTcp,
                disableAudio = false,
                quality = camera.streamQuality
            )
            vlcPlayer.media = media
            media.release()
            vlcPlayer.volume = if (camera.isMuted) 0 else 100
            vlcPlayer.play()
        } catch (t: Throwable) {
            allowAutoRetry = false
            internalStatus = StreamStatus.OFFLINE
            onErrorMessage(t.localizedMessage ?: "Gagal memulai stream RTSP")
            onStatusChanged(StreamStatus.OFFLINE)
        }

        onDispose {
            disposed = true
            activePlayer = null
            onUnregisterTextureView(textureView)
            textureView.removeOnLayoutChangeListener(layoutListener)
            vlcPlayer.setEventListener(null)
            runCatching {
                if (vlcOut.areViewsAttached()) {
                    vlcOut.detachViews()
                }
            }
            LibVlcEngine.releasePlayerAsync(vlcPlayer)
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
