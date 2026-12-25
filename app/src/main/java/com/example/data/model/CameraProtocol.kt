package com.example.data.model

enum class CameraProtocol(val label: String, val defaultPort: Int) {
    RTSP("RTSP", 554),
    HLS("HLS (.m3u8)", 80),
    HTTP("HTTP Video", 80)
}

enum class GridLayoutMode(val label: String, val columns: Int, val maxPerPage: Int) {
    SINGLE("1x1", 1, 1),
    QUAD("2x2", 2, 4),
    NINE("3x3", 3, 9)
}

enum class RecordingQuality(val label: String, val width: Int, val height: Int, val bitrate: Int) {
    HD_720P("720p HD", 1280, 720, 2_200_000),
    SD_540P("540p SD", 960, 540, 1_200_000)
}

enum class StreamQuality(
    val shortLabel: String,
    val label: String,
    val description: String,
    val maxWidth: Int,
    val maxHeight: Int,
    val maxBitrate: Int
) {
    HD(
        shortLabel = "HD",
        label = "HD (Jernih)",
        description = "Resolusi tinggi hingga 1080p / main-stream",
        maxWidth = Int.MAX_VALUE,
        maxHeight = Int.MAX_VALUE,
        maxBitrate = Int.MAX_VALUE
    ),
    SD(
        shortLabel = "SD",
        label = "SD (Lancar)",
        description = "Resolusi 480p / sub-stream hemat data & anti-lag",
        maxWidth = 854,
        maxHeight = 480,
        maxBitrate = 1_200_000
    )
}

enum class StreamStatus(val label: String) {
    CONNECTING("MEMUAT"),
    LIVE("LIVE"),
    OFFLINE("OFFLINE"),
    PAUSED("JEDA")
}
