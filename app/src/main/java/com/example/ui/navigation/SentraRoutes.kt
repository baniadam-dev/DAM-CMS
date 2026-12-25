package com.example.ui.navigation

import kotlinx.serialization.Serializable

@Serializable
object MonitorRoute

@Serializable
object RecordingsRoute

@Serializable
object CamerasRoute

@Serializable
object SettingsRoute

@Serializable
data class CameraDetailRoute(val cameraId: Int)

@Serializable
data class RecordingPlayerRoute(val recordingId: Int)

@Serializable
object AboutRoute
