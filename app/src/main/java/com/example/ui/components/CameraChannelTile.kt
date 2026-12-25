package com.example.ui.components

import android.view.TextureView
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.VolumeOff
import androidx.compose.material.icons.automirrored.filled.VolumeUp
import androidx.compose.material.icons.filled.CameraAlt
import androidx.compose.material.icons.filled.FiberManualRecord
import androidx.compose.material.icons.filled.Fullscreen
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Stop
import androidx.compose.material.icons.filled.VideocamOff
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.local.CameraEntity
import com.example.data.model.StreamQuality
import com.example.data.model.StreamStatus
import com.example.media.ActiveRecordingState
import com.example.ui.theme.LiveEmerald
import com.example.ui.theme.RecordCrimson
import com.example.ui.theme.WarningAmber
import kotlinx.coroutines.delay

@Composable
fun CameraChannelTile(
    channelIndex: Int,
    camera: CameraEntity,
    isSelected: Boolean,
    compactMode: Boolean,
    status: StreamStatus,
    recordingState: ActiveRecordingState?,
    reconnectNonce: Int,
    autoReconnect: Boolean,
    isStreamActive: Boolean = true,
    onSelect: () -> Unit,
    onOpenDetail: () -> Unit,
    onToggleRecord: () -> Unit,
    onSnapshot: () -> Unit,
    onToggleMute: () -> Unit,
    onToggleStreamQuality: () -> Unit = {},
    onReconnect: () -> Unit,
    onStatusChanged: (StreamStatus) -> Unit,
    onRegisterTextureView: (TextureView) -> Unit,
    onUnregisterTextureView: (TextureView) -> Unit,
    modifier: Modifier = Modifier
) {
    val isRecording = recordingState != null
    var resolutionBadge by remember { mutableStateOf("") }
    var errorDetail by remember { mutableStateOf<String?>(null) }
    var liveClock by remember { mutableStateOf(Formatters.formatClock()) }

    LaunchedEffect(Unit) {
        while (true) {
            liveClock = Formatters.formatClock()
            delay(1_000L)
        }
    }

    val borderColor by animateColorAsState(
        targetValue = when {
            isRecording -> RecordCrimson
            isSelected -> MaterialTheme.colorScheme.primary
            else -> MaterialTheme.colorScheme.outline
        },
        label = "tileBorder"
    )

    val pulseTransition = rememberInfiniteTransition(label = "recPulse")
    val pulseAlpha by pulseTransition.animateFloat(
        initialValue = 1f,
        targetValue = 0.25f,
        animationSpec = infiniteRepeatable(
            animation = tween(650),
            repeatMode = RepeatMode.Reverse
        ),
        label = "recAlpha"
    )

    Surface(
        modifier = modifier
            .fillMaxWidth()
            .aspectRatio(16f / 10f)
            .testTag("camera_tile_${camera.id}")
            .clickable { onSelect() },
        shape = MaterialTheme.shapes.medium,
        color = Color(0xFF070A0E),
        border = BorderStroke(if (isSelected || isRecording) 1.5.dp else 1.dp, borderColor)
    ) {
        Box(modifier = Modifier.fillMaxSize()) {
            LiveCameraSurface(
                camera = camera,
                reconnectNonce = reconnectNonce,
                autoReconnect = autoReconnect,
                isStreamActive = isStreamActive,
                onStatusChanged = onStatusChanged,
                onErrorMessage = { errorDetail = it },
                onResolutionChanged = { resolutionBadge = it },
                onRegisterTextureView = onRegisterTextureView,
                onUnregisterTextureView = onUnregisterTextureView,
                modifier = Modifier.fillMaxSize()
            )

            // Top & bottom scrim gradients for crisp HUD readability
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .align(Alignment.TopCenter)
                    .background(
                        Brush.verticalGradient(
                            listOf(Color.Black.copy(alpha = 0.72f), Color.Transparent)
                        )
                    )
                    .padding(horizontal = 8.dp, vertical = 6.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.weight(1f)
                    ) {
                        Surface(
                            color = MaterialTheme.colorScheme.surfaceContainerHigh.copy(alpha = 0.85f),
                            shape = RoundedCornerShape(4.dp)
                        ) {
                            Text(
                                text = "CH-${String.format("%02d", channelIndex + 1)}",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.padding(horizontal = 5.dp, vertical = 2.dp)
                            )
                        }
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = camera.name,
                            style = if (compactMode) MaterialTheme.typography.labelLarge else MaterialTheme.typography.titleSmall,
                            color = Color.White,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }

                    Row(
                        horizontalArrangement = Arrangement.spacedBy(4.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        val isHd = camera.streamQuality == StreamQuality.HD
                        Box(
                            modifier = Modifier
                                .minimumInteractiveComponentSize()
                                .testTag("quality_toggle_${camera.id}")
                                .clickable { onToggleStreamQuality() },
                            contentAlignment = Alignment.Center
                        ) {
                            Surface(
                                color = if (isHd) {
                                    MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.92f)
                                } else {
                                    Color.Black.copy(alpha = 0.65f)
                                },
                                border = BorderStroke(
                                    width = 0.8.dp,
                                    color = if (isHd) {
                                        MaterialTheme.colorScheme.primary.copy(alpha = 0.7f)
                                    } else {
                                        Color.White.copy(alpha = 0.45f)
                                    }
                                ),
                                shape = RoundedCornerShape(4.dp)
                            ) {
                                Text(
                                    text = camera.streamQuality.shortLabel,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = if (isHd) {
                                        MaterialTheme.colorScheme.onPrimaryContainer
                                    } else {
                                        Color.White
                                    },
                                    modifier = Modifier.padding(horizontal = 5.dp, vertical = 2.dp)
                                )
                            }
                        }

                        // Live or REC pill
                        if (isRecording && recordingState != null) {
                        Surface(
                            color = RecordCrimson.copy(alpha = 0.9f),
                            shape = RoundedCornerShape(4.dp)
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(6.dp)
                                        .alpha(pulseAlpha)
                                        .background(Color.White, CircleShape)
                                )
                                Spacer(modifier = Modifier.width(4.dp))
                                Text(
                                    text = "REC ${Formatters.formatDuration(recordingState.elapsedMs)}",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = Color.White
                                )
                            }
                        }
                    } else {
                        val dotColor = when (status) {
                            StreamStatus.LIVE -> LiveEmerald
                            StreamStatus.CONNECTING -> WarningAmber
                            StreamStatus.OFFLINE, StreamStatus.PAUSED -> RecordCrimson
                        }
                        Surface(
                            color = Color.Black.copy(alpha = 0.6f),
                            shape = RoundedCornerShape(4.dp)
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(6.dp)
                                        .background(dotColor, CircleShape)
                                )
                                Spacer(modifier = Modifier.width(4.dp))
                                Text(
                                    text = status.label,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = Color.White
                                )
                            }
                        }
                    }
                    }
                }
            }

            // Center state overlays (Connecting / Offline)
            if (status == StreamStatus.CONNECTING) {
                Column(
                    modifier = Modifier.fillMaxSize(),
                    verticalArrangement = Arrangement.Center,
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    CircularProgressIndicator(
                        modifier = Modifier.size(28.dp),
                        color = MaterialTheme.colorScheme.primary,
                        strokeWidth = 2.5.dp
                    )
                    val connectingHint = errorDetail
                    if (connectingHint != null) {
                        Text(
                            text = connectingHint,
                            style = MaterialTheme.typography.labelSmall,
                            color = Color.White,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.padding(top = 6.dp, start = 8.dp, end = 8.dp)
                        )
                    }
                }
            } else if (status == StreamStatus.OFFLINE) {
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(Color.Black.copy(alpha = 0.62f))
                        .padding(12.dp),
                    verticalArrangement = Arrangement.Center,
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Icon(
                        imageVector = Icons.Default.VideocamOff,
                        contentDescription = "Kamera offline",
                        tint = RecordCrimson,
                        modifier = Modifier.size(26.dp)
                    )
                    Text(
                        text = errorDetail ?: "Sinyal terputus",
                        style = MaterialTheme.typography.labelLarge,
                        color = Color.White,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.padding(top = 4.dp)
                    )
                    TextButton(
                        onClick = onReconnect,
                        modifier = Modifier.testTag("reconnect_btn_${camera.id}")
                    ) {
                        Icon(
                            imageVector = Icons.Default.Refresh,
                            contentDescription = null,
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(modifier = Modifier.width(4.dp))
                        Text("Hubungkan Ulang")
                    }
                }
            }

            // Bottom HUD bar with telemetry & quick controls
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .align(Alignment.BottomCenter)
                    .background(
                        Brush.verticalGradient(
                            listOf(Color.Transparent, Color.Black.copy(alpha = 0.8f))
                        )
                    )
                    .padding(horizontal = 8.dp, vertical = 6.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = buildString {
                            append(liveClock)
                            if (resolutionBadge.isNotEmpty()) {
                                append(" • $resolutionBadge")
                            }
                            append(" • ${camera.protocol.name}")
                        },
                        style = MaterialTheme.typography.labelSmall,
                        color = Color(0xFFCBD5E1),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    if (!compactMode) {
                        Text(
                            text = camera.zone,
                            style = MaterialTheme.typography.bodySmall,
                            color = Color(0xFF94A3B8),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }

                Row(
                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    if (!compactMode) {
                        FilledTonalIconButton(
                            onClick = onToggleMute,
                            modifier = Modifier
                                .size(34.dp)
                                .testTag("mute_btn_${camera.id}"),
                            colors = IconButtonDefaults.filledTonalIconButtonColors(
                                containerColor = Color.Black.copy(alpha = 0.55f),
                                contentColor = Color.White
                            )
                        ) {
                            Icon(
                                imageVector = if (camera.isMuted) Icons.AutoMirrored.Filled.VolumeOff
                                else Icons.AutoMirrored.Filled.VolumeUp,
                                contentDescription = if (camera.isMuted) "Nyalakan audio" else "Bisukan audio",
                                modifier = Modifier.size(16.dp)
                            )
                        }

                        FilledTonalIconButton(
                            onClick = onSnapshot,
                            modifier = Modifier
                                .size(34.dp)
                                .testTag("snap_btn_${camera.id}"),
                            colors = IconButtonDefaults.filledTonalIconButtonColors(
                                containerColor = Color.Black.copy(alpha = 0.55f),
                                contentColor = Color.White
                            )
                        ) {
                            Icon(
                                imageVector = Icons.Default.CameraAlt,
                                contentDescription = "Ambil snapshot",
                                modifier = Modifier.size(16.dp)
                            )
                        }
                    }

                    FilledTonalIconButton(
                        onClick = onToggleRecord,
                        modifier = Modifier
                            .size(if (compactMode) 30.dp else 34.dp)
                            .testTag("record_btn_${camera.id}"),
                        colors = IconButtonDefaults.filledTonalIconButtonColors(
                            containerColor = if (isRecording) RecordCrimson else Color.Black.copy(alpha = 0.55f),
                            contentColor = if (isRecording) Color.White else RecordCrimson
                        )
                    ) {
                        Icon(
                            imageVector = if (isRecording) Icons.Default.Stop else Icons.Default.FiberManualRecord,
                            contentDescription = if (isRecording) "Hentikan rekaman" else "Rekam video",
                            modifier = Modifier.size(16.dp)
                        )
                    }

                    FilledTonalIconButton(
                        onClick = onOpenDetail,
                        modifier = Modifier
                            .size(if (compactMode) 30.dp else 34.dp)
                            .testTag("expand_btn_${camera.id}"),
                        colors = IconButtonDefaults.filledTonalIconButtonColors(
                            containerColor = Color.Black.copy(alpha = 0.55f),
                            contentColor = MaterialTheme.colorScheme.primary
                        )
                    ) {
                        Icon(
                            imageVector = Icons.Default.Fullscreen,
                            contentDescription = "Buka layar penuh",
                            modifier = Modifier.size(18.dp)
                        )
                    }
                }
            }
        }
    }
}
