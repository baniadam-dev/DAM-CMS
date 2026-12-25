package com.example.ui.screens

import android.view.TextureView
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTransformGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.automirrored.filled.VolumeOff
import androidx.compose.material.icons.automirrored.filled.VolumeUp
import androidx.compose.material.icons.filled.CameraAlt
import androidx.compose.material.icons.filled.CenterFocusStrong
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.FiberManualRecord
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.KeyboardArrowUp
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Stop
import androidx.compose.material.icons.filled.ZoomIn
import androidx.compose.material.icons.filled.ZoomOut
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.local.CameraEntity
import com.example.data.local.RecordingEntity
import com.example.data.model.CameraProtocol
import com.example.data.model.StreamQuality
import com.example.data.model.StreamStatus
import com.example.media.ActiveRecordingState
import com.example.network.PtzDirection
import com.example.ui.components.Formatters
import com.example.ui.components.LiveCameraSurface
import com.example.ui.theme.LiveEmerald
import com.example.ui.theme.RecordCrimson
import com.example.ui.theme.WarningAmber
import kotlinx.coroutines.delay

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CameraDetailScreen(
    camera: CameraEntity,
    allCameras: List<CameraEntity>,
    cameraRecordings: List<RecordingEntity>,
    status: StreamStatus,
    recordingState: ActiveRecordingState?,
    reconnectNonce: Int,
    autoReconnect: Boolean,
    onBack: () -> Unit,
    onSwitchCamera: (Int) -> Unit,
    onEditCamera: (CameraEntity) -> Unit,
    onToggleRecord: () -> Unit,
    onSnapshot: () -> Unit,
    onToggleMute: () -> Unit,
    onStreamQualityChange: (StreamQuality) -> Unit = {},
    onReconnect: () -> Unit,
    onSendPtz: (PtzDirection) -> Unit,
    onOpenRecording: (Int) -> Unit,
    onStatusChanged: (StreamStatus) -> Unit,
    onRegisterTextureView: (TextureView) -> Unit,
    onUnregisterTextureView: (TextureView) -> Unit,
    modifier: Modifier = Modifier
) {
    var zoomScale by remember(camera.id) { mutableFloatStateOf(1f) }
    var panX by remember(camera.id) { mutableFloatStateOf(0f) }
    var panY by remember(camera.id) { mutableFloatStateOf(0f) }
    var resolution by remember(camera.id) { mutableStateOf("") }
    var detailErrorMessage by remember(camera.id) { mutableStateOf<String?>(null) }
    var liveClock by remember { mutableStateOf(Formatters.formatClock()) }

    LaunchedEffect(Unit) {
        while (true) {
            liveClock = Formatters.formatClock()
            delay(1_000L)
        }
    }

    val isRecording = recordingState != null
    val hasHardwarePtz = camera.ptzEndpointUrl.isNotBlank()

    Column(
        modifier = modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
    ) {
        TopAppBar(
            title = {
                Column {
                    Text(
                        text = camera.name,
                        style = MaterialTheme.typography.titleLarge,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = "${camera.zone} • ${camera.protocol.name} • ${camera.streamQuality.shortLabel}${if (resolution.isNotEmpty()) " ($resolution)" else ""}",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            },
            navigationIcon = {
                IconButton(
                    onClick = onBack,
                    modifier = Modifier.testTag("detail_back_button")
                ) {
                    Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Kembali")
                }
            },
            actions = {
                IconButton(onClick = onReconnect) {
                    Icon(Icons.Default.Refresh, contentDescription = "Hubungkan ulang")
                }
                IconButton(onClick = { onEditCamera(camera) }) {
                    Icon(Icons.Default.Edit, contentDescription = "Edit kamera")
                }
            },
            colors = TopAppBarDefaults.topAppBarColors(
                containerColor = MaterialTheme.colorScheme.surface
            )
        )

        // Primary Full-Width Video Stage with Pinch/Drag Digital PTZ
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .aspectRatio(16f / 9f)
                .background(Color.Black)
                .pointerInput(camera.id) {
                    detectTransformGestures { _, pan, zoom, _ ->
                        val newScale = (zoomScale * zoom).coerceIn(1f, 4f)
                        zoomScale = newScale
                        if (newScale > 1f) {
                            val maxPanX = (size.width * (newScale - 1f)) / 2f
                            val maxPanY = (size.height * (newScale - 1f)) / 2f
                            panX = (panX + pan.x).coerceIn(-maxPanX, maxPanX)
                            panY = (panY + pan.y).coerceIn(-maxPanY, maxPanY)
                        } else {
                            panX = 0f
                            panY = 0f
                        }
                    }
                }
        ) {
            LiveCameraSurface(
                camera = camera,
                reconnectNonce = reconnectNonce,
                autoReconnect = autoReconnect,
                zoomScale = zoomScale,
                panX = panX,
                panY = panY,
                onStatusChanged = onStatusChanged,
                onErrorMessage = { detailErrorMessage = it },
                onResolutionChanged = { resolution = it },
                onRegisterTextureView = onRegisterTextureView,
                onUnregisterTextureView = onUnregisterTextureView,
                modifier = Modifier.fillMaxSize()
            )

            val currentError = detailErrorMessage
            if (currentError != null && (status == StreamStatus.OFFLINE || status == StreamStatus.CONNECTING)) {
                Surface(
                    color = Color.Black.copy(alpha = 0.78f),
                    shape = RoundedCornerShape(8.dp),
                    modifier = Modifier
                        .align(Alignment.Center)
                        .padding(horizontal = 24.dp)
                ) {
                    Text(
                        text = currentError,
                        style = MaterialTheme.typography.bodyMedium,
                        color = Color.White,
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp)
                    )
                }
            }

            // Quality HUD top-left
            Surface(
                color = if (camera.streamQuality == StreamQuality.HD) {
                    MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.88f)
                } else {
                    Color.Black.copy(alpha = 0.72f)
                },
                shape = RoundedCornerShape(6.dp),
                modifier = Modifier
                    .align(Alignment.TopStart)
                    .padding(10.dp)
            ) {
                Text(
                    text = camera.streamQuality.shortLabel,
                    style = MaterialTheme.typography.labelMedium,
                    color = if (camera.streamQuality == StreamQuality.HD) {
                        MaterialTheme.colorScheme.onPrimaryContainer
                    } else {
                        Color.White
                    },
                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                )
            }

            // Status HUD top-right
            Row(
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .padding(10.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                if (zoomScale > 1.05f) {
                    Surface(
                        color = Color.Black.copy(alpha = 0.7f),
                        shape = RoundedCornerShape(6.dp)
                    ) {
                        Text(
                            text = "${String.format(java.util.Locale.US, "%.1f", zoomScale)}x ZOOM",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                        )
                    }
                }

                val pillColor = when {
                    isRecording -> RecordCrimson
                    status == StreamStatus.LIVE -> Color.Black.copy(alpha = 0.7f)
                    else -> Color.Black.copy(alpha = 0.8f)
                }
                val dotColor = when {
                    isRecording -> Color.White
                    status == StreamStatus.LIVE -> LiveEmerald
                    status == StreamStatus.CONNECTING -> WarningAmber
                    else -> RecordCrimson
                }
                Surface(color = pillColor, shape = RoundedCornerShape(6.dp)) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(7.dp)
                                .background(dotColor, CircleShape)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = if (isRecording && recordingState != null) {
                                "REC ${Formatters.formatDuration(recordingState.elapsedMs)}"
                            } else {
                                status.label
                            },
                            style = MaterialTheme.typography.labelMedium,
                            color = Color.White
                        )
                    }
                }
            }

            // Bottom clock
            Surface(
                color = Color.Black.copy(alpha = 0.65f),
                shape = RoundedCornerShape(6.dp),
                modifier = Modifier
                    .align(Alignment.BottomStart)
                    .padding(10.dp)
            ) {
                Text(
                    text = liveClock,
                    style = MaterialTheme.typography.labelMedium,
                    color = Color.White,
                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                )
            }
        }

        // Primary Tactical Action Bar
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 12.dp),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Button(
                onClick = onToggleRecord,
                colors = ButtonDefaults.buttonColors(
                    containerColor = if (isRecording) RecordCrimson else MaterialTheme.colorScheme.errorContainer,
                    contentColor = if (isRecording) Color.White else MaterialTheme.colorScheme.onErrorContainer
                ),
                modifier = Modifier
                    .weight(1f)
                    .testTag("detail_record_button")
            ) {
                Icon(
                    imageVector = if (isRecording) Icons.Default.Stop else Icons.Default.FiberManualRecord,
                    contentDescription = null,
                    modifier = Modifier.size(18.dp)
                )
                Spacer(modifier = Modifier.width(6.dp))
                Text(if (isRecording) "Hentikan Rekam" else "Rekam Video")
            }

            FilledTonalButton(
                onClick = onSnapshot,
                modifier = Modifier
                    .weight(1f)
                    .testTag("detail_snapshot_button")
            ) {
                Icon(Icons.Default.CameraAlt, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(modifier = Modifier.width(6.dp))
                Text("Snapshot")
            }

            FilledTonalIconButton(
                onClick = onToggleMute,
                modifier = Modifier.size(48.dp)
            ) {
                Icon(
                    imageVector = if (camera.isMuted) Icons.AutoMirrored.Filled.VolumeOff
                    else Icons.AutoMirrored.Filled.VolumeUp,
                    contentDescription = if (camera.isMuted) "Nyalakan audio" else "Bisukan audio"
                )
            }
        }

        // Stream Quality Selector Card (HD vs SD)
        Card(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp)
                .padding(bottom = 12.dp),
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer),
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
        ) {
            Column(
                modifier = Modifier.padding(14.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "Kualitas Video Streaming",
                            style = MaterialTheme.typography.titleSmall
                        )
                        Text(
                            text = if (camera.protocol == CameraProtocol.RTSP) {
                                if (camera.streamUrlSd.isNotBlank()) {
                                    "Menggunakan URL main-stream (HD) & sub-stream (SD) tersimpan"
                                } else {
                                    "${camera.streamQuality.description} • Auto sub-stream"
                                }
                            } else {
                                camera.streamQuality.description
                            },
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }

                SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
                    StreamQuality.entries.forEachIndexed { idx, quality ->
                        SegmentedButton(
                            selected = camera.streamQuality == quality,
                            onClick = { onStreamQualityChange(quality) },
                            shape = SegmentedButtonDefaults.itemShape(idx, StreamQuality.entries.size),
                            modifier = Modifier.testTag("detail_quality_${quality.name}")
                        ) {
                            Text(quality.label, style = MaterialTheme.typography.labelLarge)
                        }
                    }
                }
            }
        }

        // PTZ Control Card (Digital PTZ + Hardware HTTP PTZ when configured)
        Card(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp),
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer),
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
        ) {
            Column(
                modifier = Modifier.padding(14.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = if (hasHardwarePtz) "Kontrol PTZ (ONVIF / HTTP + Digital)" else "Kontrol PTZ Digital (Cubit / Geser)",
                        style = MaterialTheme.typography.titleSmall
                    )
                    OutlinedButton(
                        onClick = {
                            zoomScale = 1f
                            panX = 0f
                            panY = 0f
                            if (hasHardwarePtz) onSendPtz(PtzDirection.HOME)
                        },
                        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp)
                    ) {
                        Icon(Icons.Default.CenterFocusStrong, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(4.dp))
                        Text("Reset")
                    }
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceEvenly,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    // D-Pad
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        FilledTonalIconButton(
                            onClick = {
                                if (hasHardwarePtz) onSendPtz(PtzDirection.UP)
                                else if (zoomScale > 1f) panY += 40f
                            }
                        ) {
                            Icon(Icons.Default.KeyboardArrowUp, contentDescription = "Geser atas")
                        }
                        Row(horizontalArrangement = Arrangement.spacedBy(24.dp)) {
                            FilledTonalIconButton(
                                onClick = {
                                    if (hasHardwarePtz) onSendPtz(PtzDirection.LEFT)
                                    else if (zoomScale > 1f) panX += 40f
                                }
                            ) {
                                Icon(Icons.AutoMirrored.Filled.KeyboardArrowLeft, contentDescription = "Geser kiri")
                            }
                            FilledTonalIconButton(
                                onClick = {
                                    if (hasHardwarePtz) onSendPtz(PtzDirection.RIGHT)
                                    else if (zoomScale > 1f) panX -= 40f
                                }
                            ) {
                                Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, contentDescription = "Geser kanan")
                            }
                        }
                        FilledTonalIconButton(
                            onClick = {
                                if (hasHardwarePtz) onSendPtz(PtzDirection.DOWN)
                                else if (zoomScale > 1f) panY -= 40f
                            }
                        ) {
                            Icon(Icons.Default.KeyboardArrowDown, contentDescription = "Geser bawah")
                        }
                    }

                    // Zoom Controls
                    Column(
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        FilledTonalButton(
                            onClick = {
                                zoomScale = (zoomScale + 0.5f).coerceAtMost(4f)
                                if (hasHardwarePtz) onSendPtz(PtzDirection.ZOOM_IN)
                            }
                        ) {
                            Icon(Icons.Default.ZoomIn, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("Zoom +")
                        }
                        FilledTonalButton(
                            onClick = {
                                zoomScale = (zoomScale - 0.5f).coerceAtLeast(1f)
                                if (zoomScale <= 1f) {
                                    panX = 0f
                                    panY = 0f
                                }
                                if (hasHardwarePtz) onSendPtz(PtzDirection.ZOOM_OUT)
                            }
                        ) {
                            Icon(Icons.Default.ZoomOut, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("Zoom -")
                        }
                    }
                }
            }
        }

        // Quick Channel Switcher
        if (allCameras.size > 1) {
            Text(
                text = "Pindah Kanal Cepat",
                style = MaterialTheme.typography.titleSmall,
                modifier = Modifier.padding(start = 16.dp, top = 16.dp, bottom = 8.dp)
            )
            LazyRow(
                contentPadding = PaddingValues(horizontal = 16.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                items(allCameras, key = { it.id }) { item ->
                    val selected = item.id == camera.id
                    Surface(
                        shape = MaterialTheme.shapes.small,
                        color = if (selected) MaterialTheme.colorScheme.primaryContainer
                        else MaterialTheme.colorScheme.surfaceContainer,
                        border = BorderStroke(
                            1.dp,
                            if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outline
                        ),
                        modifier = Modifier.clickable { onSwitchCamera(item.id) }
                    ) {
                        Column(modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp)) {
                            Text(
                                text = item.name,
                                style = MaterialTheme.typography.labelLarge,
                                color = if (selected) MaterialTheme.colorScheme.onPrimaryContainer
                                else MaterialTheme.colorScheme.onSurface
                            )
                            Text(
                                text = item.zone,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
            }
        }

        // Recent Recordings for this camera
        if (cameraRecordings.isNotEmpty()) {
            Text(
                text = "Rekaman Terbaru Kanal Ini",
                style = MaterialTheme.typography.titleSmall,
                modifier = Modifier.padding(start = 16.dp, top = 16.dp, bottom = 8.dp)
            )
            Column(
                modifier = Modifier
                    .padding(horizontal = 16.dp)
                    .padding(bottom = 20.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                cameraRecordings.take(5).forEach { rec ->
                    Card(
                        onClick = { onOpenRecording(rec.id) },
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer)
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(12.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column {
                                Text(
                                    text = Formatters.formatDateTime(rec.startedAt),
                                    style = MaterialTheme.typography.titleSmall
                                )
                                Text(
                                    text = "${Formatters.formatDuration(rec.durationMs)} • ${Formatters.formatFileSize(rec.fileSizeBytes)} • ${rec.resolution}",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            Icon(
                                imageVector = Icons.Default.PlayArrow,
                                contentDescription = "Putar rekaman",
                                tint = MaterialTheme.colorScheme.primary
                            )
                        }
                    }
                }
            }
        } else {
            Spacer(modifier = Modifier.height(24.dp))
        }
    }
}
