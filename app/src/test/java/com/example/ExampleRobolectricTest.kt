package com.example

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import com.example.data.local.CameraEntity
import com.example.data.model.CameraProtocol
import com.example.ui.components.Formatters
import org.junit.Assert.assertEquals
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class ExampleRobolectricTest {

    @Test
    fun `read app_name string from context`() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val appName = context.getString(R.string.app_name)
        assertEquals("DAM CMS", appName)
    }

    @Test
    fun `camera resolvedStreamUri injects credentials cleanly`() {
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
    fun `camera maskedDisplayUrl hides embedded credentials`() {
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
    fun `formatters output readable durations and sizes`() {
        assertEquals("01:05", Formatters.formatDuration(65_000L))
        assertEquals("01:01:05", Formatters.formatDuration(3_665_000L))
        assertEquals("2.0 MB", Formatters.formatFileSize(2L * 1024L * 1024L))
    }
}
