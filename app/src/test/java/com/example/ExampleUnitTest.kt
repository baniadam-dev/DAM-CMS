package com.example

import androidx.media3.common.PlaybackException
import androidx.media3.exoplayer.source.BehindLiveWindowException
import com.example.data.local.CameraEntity
import com.example.data.model.CameraProtocol
import com.example.data.model.StreamQuality
import com.example.media.StreamExceptionGuard
import com.example.media.StreamPlayerFactory
import com.example.ui.components.Formatters
import com.example.ui.components.isBehindLiveWindowCause
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class ExampleUnitTest {

    @Test
    fun addition_isCorrect() {
        assertEquals(4, 2 + 2)
    }

    @Test
    fun camera_resolvedStreamUri_injectsCredentials() {
        val cam = CameraEntity(
            name = "Lobby",
            zone = "Lobby",
            protocol = CameraProtocol.RTSP,
            streamUrl = "rtsp://192.168.1.100:554/stream1",
            username = "admin",
            password = "secret"
        )
        assertEquals(
            "rtsp://admin:secret@192.168.1.100:554/stream1",
            cam.resolvedStreamUri()
        )
    }

    @Test
    fun camera_resolvedStreamUri_emptyPasswordStillIncludesColonForRtsp() {
        val cam = CameraEntity(
            name = "Lobby",
            zone = "Lobby",
            protocol = CameraProtocol.RTSP,
            streamUrl = "rtsp://192.168.1.100:554/stream1",
            username = "admin",
            password = ""
        )
        assertEquals(
            "rtsp://admin:@192.168.1.100:554/stream1",
            cam.resolvedStreamUri()
        )
    }

    @Test
    fun camera_resolvedStreamUri_encodesAtHashAndQuestionInEmbeddedPassword() {
        val cam = CameraEntity(
            name = "Gudang",
            zone = "Gudang",
            protocol = CameraProtocol.RTSP,
            streamUrl = "RTSP://admin:p@ss#1?2@192.168.1.100:554/stream1?subtype=0"
        )
        assertEquals(
            "rtsp://admin:p%40ss%231%3F2@192.168.1.100:554/stream1?subtype=0",
            cam.resolvedStreamUri()
        )
    }

    @Test
    fun camera_maskedDisplayUrl_hidesCredentials() {
        val cam = CameraEntity(
            name = "Gerbang",
            zone = "Luar",
            protocol = CameraProtocol.RTSP,
            streamUrl = "rtsp://admin:pass123@10.0.0.15:554/h264"
        )
        assertEquals(
            "rtsp://•••@10.0.0.15:554/h264",
            cam.maskedDisplayUrl()
        )
    }

    @Test
    fun camera_resolveStreamForQuality_derivesV380SubAndMainStreams() {
        val camHd = CameraEntity(
            name = "CCTV 1",
            zone = "Pintu Utama",
            protocol = CameraProtocol.RTSP,
            streamUrl = "rtsp://192.168.1.25:554/live/ch00_1",
            username = "admin",
            password = "123"
        )
        val sdResult = camHd.resolveStreamForQuality(StreamQuality.SD)
        assertEquals("rtsp://admin:123@192.168.1.25:554/live/ch00_0", sdResult.uri)
        assertEquals("rtsp://admin:123@192.168.1.25:554/live/ch00_1", sdResult.fallbackUri)
        assertTrue(sdResult.isAutoDerived)

        val camSd = camHd.copy(streamUrl = "rtsp://192.168.1.25:554/live/ch00_0")
        val hdResult = camSd.resolveStreamForQuality(StreamQuality.HD)
        assertEquals("rtsp://admin:123@192.168.1.25:554/live/ch00_1", hdResult.uri)
        assertEquals("rtsp://admin:123@192.168.1.25:554/live/ch00_0", hdResult.fallbackUri)
        assertTrue(hdResult.isAutoDerived)
    }

    @Test
    fun camera_resolveStreamForQuality_prefersExplicitSdUrl() {
        val cam = CameraEntity(
            name = "Gudang",
            zone = "Gudang",
            protocol = CameraProtocol.RTSP,
            streamUrl = "rtsp://192.168.1.40:554/live/ch00_1",
            streamUrlSd = "rtsp://192.168.1.40:554/custom_sd",
            username = "user",
            password = "pw"
        )
        val sd = cam.resolveStreamForQuality(StreamQuality.SD)
        assertEquals("rtsp://user:pw@192.168.1.40:554/custom_sd", sd.uri)
        assertEquals("rtsp://user:pw@192.168.1.40:554/live/ch00_1", sd.fallbackUri)
        assertFalse(sd.isAutoDerived)

        val hd = cam.resolveStreamForQuality(StreamQuality.HD)
        assertEquals("rtsp://user:pw@192.168.1.40:554/live/ch00_1", hd.uri)
        assertNull(hd.fallbackUri)
    }

    @Test
    fun camera_deriveQualityPathUrl_supportsCommonBrands() {
        assertEquals(
            "rtsp://10.0.0.2:554/Streaming/Channels/102",
            CameraEntity.deriveQualityPathUrl("rtsp://10.0.0.2:554/Streaming/Channels/101", targetSd = true)
        )
        assertEquals(
            "rtsp://10.0.0.2:554/cam/realmonitor?channel=1&subtype=1",
            CameraEntity.deriveQualityPathUrl("rtsp://10.0.0.2:554/cam/realmonitor?channel=1&subtype=0", targetSd = true)
        )
        assertEquals(
            "rtsp://10.0.0.2:554/stream2",
            CameraEntity.deriveQualityPathUrl("rtsp://10.0.0.2:554/stream1", targetSd = true)
        )
    }

    @Test
    fun camera_resolveStreamForQuality_keepsHlsUrlUnchangedWithoutExplicitSd() {
        val hls = CameraEntity(
            name = "Public",
            zone = "Lobby",
            protocol = CameraProtocol.HLS,
            streamUrl = "https://test-streams.mux.dev/x36xhzz/x36xhzz.m3u8"
        )
        val sd = hls.resolveStreamForQuality(StreamQuality.SD)
        assertEquals(hls.streamUrl, sd.uri)
        assertNull(sd.fallbackUri)
        assertFalse(sd.isAutoDerived)
    }

    @Test
    fun streamExceptionGuard_targetsOnlyMediaPlayerWorkerThreads() {
        assertTrue(StreamExceptionGuard.isMediaPlayerWorkerThread(Thread("ExoPlayer:Playback")))
        assertTrue(StreamExceptionGuard.isMediaPlayerWorkerThread(Thread("ExoPlayer:RtspMessageChannel:Sender")))
        assertTrue(StreamExceptionGuard.isMediaPlayerWorkerThread(Thread("ExoPlayer:Loader:RtspClient")))
        assertFalse(StreamExceptionGuard.isMediaPlayerWorkerThread(Thread("main")))
        assertFalse(StreamExceptionGuard.isMediaPlayerWorkerThread(Thread("DefaultDispatcher-worker-1")))
    }

    @Test
    fun formatters_outputReadableDurationsAndSizes() {
        assertEquals("01:05", Formatters.formatDuration(65_000L))
        assertEquals("01:01:05", Formatters.formatDuration(3_665_000L))
        assertEquals("2.0 MB", Formatters.formatFileSize(2L * 1024L * 1024L))
    }

    @Test
    fun formatters_formatCopyright_usesProvidedAndCurrentYear() {
        assertEquals("© 2027 BANI ADAM & Asisten AI Gemini", Formatters.formatCopyright(year = 2027))
        val autoLine = Formatters.formatCopyright()
        assertTrue(autoLine.startsWith("© ${Formatters.currentYear()} "))
        assertTrue(autoLine.contains("BANI ADAM"))
        assertTrue(autoLine.contains("Asisten AI Gemini"))
    }

    @Test
    fun liveCameraSurface_detectsBehindLiveWindowErrorCodeAndCause() {
        assertTrue(isBehindLiveWindowCause(PlaybackException.ERROR_CODE_BEHIND_LIVE_WINDOW, null))
        assertTrue(
            isBehindLiveWindowCause(
                PlaybackException.ERROR_CODE_IO_UNSPECIFIED,
                RuntimeException("wrapped", BehindLiveWindowException())
            )
        )
        assertFalse(
            isBehindLiveWindowCause(
                PlaybackException.ERROR_CODE_IO_NETWORK_CONNECTION_TIMEOUT,
                RuntimeException("timeout")
            )
        )
    }

    @Test
    fun streamPlayerFactory_classifiesRtspAndHlsFromResolvedUri() {
        assertTrue(StreamPlayerFactory.isHlsStream(CameraProtocol.HTTP, "https://example.com/live/stream.m3u8"))
        assertTrue(StreamPlayerFactory.isHlsStream(CameraProtocol.HLS, "https://example.com/live/index"))
        assertFalse(StreamPlayerFactory.isHlsStream(CameraProtocol.HTTP, "https://example.com/video.mp4"))
        assertTrue(StreamPlayerFactory.isRtspStream(CameraProtocol.HTTP, "rtsp://192.168.1.10:554/live/ch00_1"))
        assertFalse(StreamPlayerFactory.isRtspStream(CameraProtocol.HLS, "https://example.com/live/stream.m3u8"))
    }
}
