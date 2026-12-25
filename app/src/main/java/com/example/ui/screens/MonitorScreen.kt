package com.example.ui.screens

import android.view.TextureView
import androidx.compose.foundation.Image
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.FiberManualRecord
import androidx.compose.material.icons.filled.GridView
import androidx.compose.material.icons.filled.Palette
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Stop
import androidx.compose.material.icons.filled.ViewModule
import androidx.compose.material.icons.outlined.CropSquare
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.local.CameraEntity
import com.example.data.model.GridLayoutMode
import com.example.data.model.StreamQuality
import com.example.data.model.StreamStatus
import com.example.media.ActiveRecordingState
import com.example.ui.components.CameraChannelTile
import com.example.ui.theme.LiveEmerald
import com.example.ui.theme.RecordCrimson

@Composable
fun MonitorScreen(
    cameras: List<CameraEntity>,
    gridMode: GridLayoutMode,
    currentPage: Int,
    selectedZone: String?,
    selectedCameraId: Int?,
    streamStatuses: Map<Int, StreamStatus>,
    activeRecordings: Map<Int, ActiveRecordingState>,
    reconnectNonces: Map<Int, Int>,
    autoReconnect: Boolean,
    defaultStreamQuality: StreamQuality = StreamQuality.HD,
    isScreenActive: Boolean = true,
    onGridModeChange: (GridLayoutMode) -> Unit,
    onPageChange: (Int) -> Unit,
    onSelectZone: (String?) -> Unit,
    onSelectCamera: (Int) -> Unit,
    onOpenDetail: (Int) -> Unit,
    onToggleRecord: (CameraEntity) -> Unit,
    onRecordAllVisible: (List<CameraEntity>) -> Unit,
    onStopAllRecordings: () -> Unit,
    onSnapshot: (CameraEntity) -> Unit,
    onToggleMute: (CameraEntity) -> Unit,
    onToggleCameraQuality: (CameraEntity) -> Unit = {},
    onApplyQualityAll: (StreamQuality) -> Unit = {},
    onReconnectCamera: (Int) -> Unit,
    onReconnectAll: () -> Unit,
    onStatusChanged: (Int, StreamStatus) -> Unit,
    onRegisterTextureView: (Int, TextureView) -> Unit,
    onUnregisterTextureView: (Int, TextureView) -> Unit,
    onAddCameraClick: () -> Unit,
    onLoadDemoPresets: () -> Unit,
    onOpenThemePicker: () -> Unit,
    modifier: Modifier = Modifier
) {
    val zones = cameras.map { it.zone }.distinct().sorted()
    val filteredCameras = if (selectedZone == null) cameras else cameras.filter { it.zone == selectedZone }

    val pageSize = gridMode.maxPerPage
    val totalPages = if (filteredCameras.isEmpty()) 1 else ((filteredCameras.size - 1) / pageSize) + 1
    val safePage = currentPage.coerceIn(0, (totalPages - 1).coerceAtLeast(0))
    val visibleCameras = filteredCameras.drop(safePage * pageSize).take(pageSize)

    val liveCount = cameras.count { streamStatuses[it.id] == StreamStatus.LIVE }
    val recCount = activeRecordings.size

    Column(
        modifier = modifier
            .fillMaxSize()
            .padding(horizontal = 12.dp)
    ) {
        // Tactical Top Command Header
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(top = 8.dp, bottom = 6.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column {
                Text(
                    text = "DAM CMS",
                    style = MaterialTheme.typography.headlineSmall
                )
                Row(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "${cameras.size} KANAL",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Text(
                        text = "• $liveCount LIVE",
                        style = MaterialTheme.typography.labelMedium,
                        color = if (liveCount > 0) LiveEmerald else MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    if (recCount > 0) {
                        Text(
                            text = "• $recCount REC",
                            style = MaterialTheme.typography.labelMedium,
                            color = RecordCrimson
                        )
                    }
                }
            }

            Row(
                horizontalArrangement = Arrangement.spacedBy(4.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                IconButton(
                    onClick = onOpenThemePicker,
                    modifier = Modifier.testTag("theme_picker_header_button")
                ) {
                    Icon(
                        imageVector = Icons.Default.Palette,
                        contentDescription = "Ubah warna tema",
                        tint = MaterialTheme.colorScheme.primary
                    )
                }
                if (cameras.isNotEmpty()) {
                    IconButton(
                        onClick = onReconnectAll,
                        modifier = Modifier.testTag("refresh_all_button")
                    ) {
                        Icon(
                            imageVector = Icons.Default.Refresh,
                            contentDescription = "Segarkan semua kamera"
                        )
                    }
                }
                FilledTonalButton(
                    onClick = onAddCameraClick,
                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp),
                    modifier = Modifier.testTag("add_camera_header_button")
                ) {
                    Icon(
                        imageVector = Icons.Default.Add,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.width(4.dp))
                    Text("Kamera")
                }
            }
        }

        if (cameras.isEmpty()) {
            EmptyMonitorState(
                onAddCameraClick = onAddCameraClick,
                onLoadDemoPresets = onLoadDemoPresets,
                modifier = Modifier.fillMaxSize()
            )
            return@Column
        }

        // Grid switcher + Batch Record controls
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(vertical = 4.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            SingleChoiceSegmentedButtonRow {
                GridLayoutMode.entries.forEachIndexed { idx, mode ->
                    SegmentedButton(
                        selected = gridMode == mode,
                        onClick = { onGridModeChange(mode) },
                        shape = SegmentedButtonDefaults.itemShape(idx, GridLayoutMode.entries.size),
                        modifier = Modifier.testTag("grid_mode_${mode.name}"),
                        icon = {
                            val icon = when (mode) {
                                GridLayoutMode.SINGLE -> Icons.Outlined.CropSquare
                                GridLayoutMode.QUAD -> Icons.Default.GridView
                                GridLayoutMode.NINE -> Icons.Default.ViewModule
                            }
                            Icon(icon, contentDescription = null, modifier = Modifier.size(16.dp))
                        }
                    ) {
                        Text(mode.label, style = MaterialTheme.typography.labelMedium)
                    }
                }
            }

            if (recCount > 0) {
                Button(
                    onClick = onStopAllRecordings,
                    colors = ButtonDefaults.buttonColors(containerColor = RecordCrimson),
                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                    modifier = Modifier.testTag("stop_all_recording_button")
                ) {
                    Icon(Icons.Default.Stop, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(modifier = Modifier.width(4.dp))
                    Text("Stop ($recCount)", style = MaterialTheme.typography.labelLarge)
                }
            } else {
                OutlinedButton(
                    onClick = { onRecordAllVisible(visibleCameras) },
                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                    modifier = Modifier.testTag("record_all_button")
                ) {
                    Icon(
                        Icons.Default.FiberManualRecord,
                        contentDescription = null,
                        tint = RecordCrimson,
                        modifier = Modifier.size(14.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Rekam Aktif", style = MaterialTheme.typography.labelLarge)
                }
            }
        }

        // Zone Filter Chips + Pagination
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(bottom = 6.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(
                modifier = Modifier
                    .weight(1f)
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                FilterChip(
                    selected = selectedZone == null,
                    onClick = { onSelectZone(null) },
                    label = { Text("Semua (${cameras.size})") }
                )
                zones.forEach { zone ->
                    FilterChip(
                        selected = selectedZone == zone,
                        onClick = { onSelectZone(if (selectedZone == zone) null else zone) },
                        label = { Text(zone) }
                    )
                }
            }

            // Global HD / SD quick toggle for all channels
            SingleChoiceSegmentedButtonRow(
                modifier = Modifier.padding(start = 6.dp)
            ) {
                val effectiveAllQuality = when {
                    cameras.isNotEmpty() && cameras.all { it.streamQuality == StreamQuality.SD } -> StreamQuality.SD
                    cameras.isNotEmpty() && cameras.all { it.streamQuality == StreamQuality.HD } -> StreamQuality.HD
                    else -> defaultStreamQuality
                }
                StreamQuality.entries.forEachIndexed { idx, quality ->
                    SegmentedButton(
                        selected = effectiveAllQuality == quality,
                        onClick = { onApplyQualityAll(quality) },
                        shape = SegmentedButtonDefaults.itemShape(idx, StreamQuality.entries.size),
                        icon = {},
                        modifier = Modifier.testTag("monitor_quality_all_${quality.name}")
                    ) {
                        Text(
                            text = quality.shortLabel,
                            style = MaterialTheme.typography.labelMedium
                        )
                    }
                }
            }

            if (totalPages > 1) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.padding(start = 6.dp)
                ) {
                    IconButton(
                        onClick = { onPageChange(safePage - 1) },
                        enabled = safePage > 0,
                        modifier = Modifier.size(36.dp)
                    ) {
                        Icon(Icons.AutoMirrored.Filled.KeyboardArrowLeft, contentDescription = "Halaman sebelumnya")
                    }
                    Surface(
                        color = MaterialTheme.colorScheme.surfaceContainer,
                        shape = RoundedCornerShape(6.dp)
                    ) {
                        Text(
                            text = "${safePage + 1}/$totalPages",
                            style = MaterialTheme.typography.labelMedium,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                        )
                    }
                    IconButton(
                        onClick = { onPageChange(safePage + 1) },
                        enabled = safePage < totalPages - 1,
                        modifier = Modifier.size(36.dp)
                    ) {
                        Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, contentDescription = "Halaman berikutnya")
                    }
                }
            }
        }

        // Multi-Channel Video Matrix
        BoxWithConstraints(modifier = Modifier.weight(1f)) {
            val isWide = maxWidth >= 700.dp
            val columns = when (gridMode) {
                GridLayoutMode.SINGLE -> 1
                GridLayoutMode.QUAD -> if (isWide && visibleCameras.size >= 4) 2 else if (maxWidth < 460.dp) 1 else 2
                GridLayoutMode.NINE -> if (isWide) 3 else 2
            }
            val compactTile = columns >= 2

            LazyVerticalGrid(
                columns = GridCells.Fixed(columns),
                modifier = Modifier.fillMaxSize(),
                verticalArrangement = Arrangement.spacedBy(8.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                contentPadding = PaddingValues(bottom = 12.dp)
            ) {
                itemsIndexed(
                    items = visibleCameras,
                    key = { _, cam -> cam.id }
                ) { idx, camera ->
                    val globalIndex = safePage * pageSize + idx
                    CameraChannelTile(
                        channelIndex = globalIndex,
                        camera = camera,
                        isSelected = selectedCameraId == camera.id,
                        compactMode = compactTile,
                        status = streamStatuses[camera.id] ?: StreamStatus.CONNECTING,
                        recordingState = activeRecordings[camera.id],
                        reconnectNonce = reconnectNonces[camera.id] ?: 0,
                        autoReconnect = autoReconnect,
                        isStreamActive = isScreenActive,
                        onSelect = { onSelectCamera(camera.id) },
                        onOpenDetail = { onOpenDetail(camera.id) },
                        onToggleRecord = { onToggleRecord(camera) },
                        onSnapshot = { onSnapshot(camera) },
                        onToggleMute = { onToggleMute(camera) },
                        onToggleStreamQuality = { onToggleCameraQuality(camera) },
                        onReconnect = { onReconnectCamera(camera.id) },
                        onStatusChanged = { status -> onStatusChanged(camera.id, status) },
                        onRegisterTextureView = { tv -> onRegisterTextureView(camera.id, tv) },
                        onUnregisterTextureView = { tv -> onUnregisterTextureView(camera.id, tv) }
                    )
                }
            }
        }
    }
}

@Composable
private fun EmptyMonitorState(
    onAddCameraClick: () -> Unit,
    onLoadDemoPresets: () -> Unit,
    modifier: Modifier = Modifier
) {
    Box(
        modifier = modifier
            .verticalScroll(rememberScrollState())
            .padding(20.dp),
        contentAlignment = Alignment.Center
    ) {
        Column(
            modifier = Modifier.widthIn(max = 460.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Image(
                painter = painterResource(id = R.drawable.img_empty_monitor_1796895860591),
                contentDescription = "Ilustrasi monitor CCTV multi-channel",
                modifier = Modifier
                    .fillMaxWidth()
                    .height(210.dp)
                    .clip(MaterialTheme.shapes.large),
                contentScale = ContentScale.Crop
            )

            Text(
                text = "Pusat Kontrol Belum Terhubung",
                style = MaterialTheme.typography.headlineSmall,
                textAlign = TextAlign.Center
            )

            Text(
                text = "Tambahkan kamera IP berbasis RTSP, HLS (.m3u8), atau HTTP untuk memantau beberapa kanal sekaligus dan merekam video ke perangkat.",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center
            )

            Row(
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                modifier = Modifier.padding(top = 4.dp)
            ) {
                Button(
                    onClick = onAddCameraClick,
                    modifier = Modifier.testTag("empty_add_camera_button")
                ) {
                    Icon(Icons.Default.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Tambah Kamera IP")
                }

                OutlinedButton(
                    onClick = onLoadDemoPresets,
                    modifier = Modifier.testTag("load_demo_presets_button")
                ) {
                    Icon(Icons.Default.PlayArrow, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Coba Stream Publik")
                }
            }
        }
    }
}
