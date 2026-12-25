package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import com.example.BuildConfig
import com.example.data.model.AppThemeAccent
import com.example.data.model.GridLayoutMode
import com.example.data.model.RecordingQuality
import com.example.data.model.StreamQuality
import com.example.data.model.ThemeAppearanceMode
import com.example.data.preferences.CmsSettings
import com.example.ui.components.Formatters
import com.example.ui.components.ThemeColorSelectorContent

@Composable
fun SettingsScreen(
    settings: CmsSettings,
    storageUsedBytes: Long,
    recordingCount: Int,
    onDefaultGridModeChange: (GridLayoutMode) -> Unit,
    onAutoReconnectChange: (Boolean) -> Unit,
    onDefaultRtspTcpChange: (Boolean) -> Unit,
    onBurnTimestampHudChange: (Boolean) -> Unit,
    onRecordingQualityChange: (RecordingQuality) -> Unit,
    onDefaultStreamQualityChange: (StreamQuality) -> Unit = {},
    onMuteInMultiViewChange: (Boolean) -> Unit,
    onAppearanceModeChange: (ThemeAppearanceMode) -> Unit,
    onThemeAccentChange: (AppThemeAccent) -> Unit,
    onUseDynamicColorChange: (Boolean) -> Unit,
    onClearAllRecordings: () -> Unit,
    onOpenAbout: () -> Unit = {},
    modifier: Modifier = Modifier
) {
    var confirmClear by remember { mutableStateOf(false) }

    Column(
        modifier = modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 16.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        Text("Pengaturan CMS", style = MaterialTheme.typography.headlineSmall)

        // Theme & Accent Color Card
        Card(
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer),
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
        ) {
            Column(
                modifier = Modifier.padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Text("Tampilan & Warna Tema", style = MaterialTheme.typography.titleMedium)
                ThemeColorSelectorContent(
                    appearanceMode = settings.appearanceMode,
                    themeAccent = settings.themeAccent,
                    useDynamicColor = settings.useDynamicColor,
                    onAppearanceModeChange = onAppearanceModeChange,
                    onThemeAccentChange = onThemeAccentChange,
                    onDynamicColorChange = onUseDynamicColorChange
                )
            }
        }

        // Live Matrix & Streaming Settings
        Card(
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer),
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
        ) {
            Column(
                modifier = Modifier.padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Text("Streaming & Tampilan Grid", style = MaterialTheme.typography.titleMedium)

                Text(
                    text = "Layout Default Multi-Channel",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    GridLayoutMode.entries.forEach { mode ->
                        FilterChip(
                            selected = settings.defaultGridMode == mode,
                            onClick = { onDefaultGridModeChange(mode) },
                            label = { Text(mode.label) }
                        )
                    }
                }

                Text(
                    text = "Kualitas Video Live Default",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    StreamQuality.entries.forEach { quality ->
                        FilterChip(
                            selected = settings.defaultStreamQuality == quality,
                            onClick = { onDefaultStreamQualityChange(quality) },
                            label = { Text(quality.label) },
                            modifier = Modifier.testTag("settings_stream_quality_${quality.name}")
                        )
                    }
                }
                Text(
                    text = settings.defaultStreamQuality.description,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )

                SettingSwitchRow(
                    title = "Hubungkan Ulang Otomatis",
                    subtitle = "Mencoba koneksi ulang tiap 5 detik saat sinyal RTSP/HLS terputus",
                    checked = settings.autoReconnect,
                    onCheckedChange = onAutoReconnectChange
                )

                SettingSwitchRow(
                    title = "Default RTSP over TCP",
                    subtitle = "Direkomendasikan untuk jaringan Wi-Fi atau NAT",
                    checked = settings.defaultRtspTcp,
                    onCheckedChange = onDefaultRtspTcpChange
                )

                SettingSwitchRow(
                    title = "Bisukan Audio Kamera Baru",
                    subtitle = "Mencegah audio bertumpuk saat memantau multi-channel",
                    checked = settings.muteInMultiView,
                    onCheckedChange = onMuteInMultiViewChange
                )
            }
        }

        // Video Recording Settings
        Card(
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer),
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
        ) {
            Column(
                modifier = Modifier.padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Text("Perekaman Video (MP4)", style = MaterialTheme.typography.titleMedium)

                Text(
                    text = "Resolusi Encoder",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    RecordingQuality.entries.forEach { quality ->
                        FilterChip(
                            selected = settings.recordingQuality == quality,
                            onClick = { onRecordingQualityChange(quality) },
                            label = { Text(quality.label) }
                        )
                    }
                }

                SettingSwitchRow(
                    title = "Sematkan Watermark Waktu & Kanal",
                    subtitle = "Menampilkan nama kamera, zona, dan stempel waktu di video rekaman",
                    checked = settings.burnTimestampHud,
                    onCheckedChange = onBurnTimestampHudChange
                )
            }
        }

        // Storage Summary
        Card(
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer),
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
        ) {
            Column(
                modifier = Modifier.padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Text("Penyimpanan Lokal", style = MaterialTheme.typography.titleMedium)
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(
                        text = "$recordingCount klip video tersimpan",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Text(
                        text = Formatters.formatFileSize(storageUsedBytes),
                        style = MaterialTheme.typography.labelLarge,
                        color = MaterialTheme.colorScheme.primary
                    )
                }

                OutlinedButton(
                    onClick = { confirmClear = true },
                    enabled = recordingCount > 0 || storageUsedBytes > 0L,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("clear_recordings_button")
                ) {
                    Text("Bersihkan Semua Rekaman", color = MaterialTheme.colorScheme.error)
                }
            }
        }

        // About App Entry Card
        Card(
            onClick = onOpenAbout,
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer),
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
            modifier = Modifier
                .fillMaxWidth()
                .testTag("open_about_button")
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(16.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    Icon(
                        imageVector = Icons.Outlined.Info,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary
                    )
                    Column {
                        Text("Tentang Aplikasi", style = MaterialTheme.typography.titleMedium)
                        Text(
                            text = "DAM CMS v${BuildConfig.VERSION_NAME} • ${Formatters.formatCopyright()}",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
                Icon(
                    imageVector = Icons.AutoMirrored.Filled.KeyboardArrowRight,
                    contentDescription = "Buka halaman tentang",
                    tint = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }

        Spacer(modifier = Modifier.height(16.dp))
    }

    if (confirmClear) {
        AlertDialog(
            onDismissRequest = { confirmClear = false },
            title = { Text("Hapus Semua Rekaman?") },
            text = { Text("Seluruh file video rekaman dan thumbnail di penyimpanan aplikasi akan dihapus permanen.") },
            confirmButton = {
                TextButton(
                    onClick = {
                        onClearAllRecordings()
                        confirmClear = false
                    }
                ) {
                    Text("Hapus Semua", color = MaterialTheme.colorScheme.error)
                }
            },
            dismissButton = {
                TextButton(onClick = { confirmClear = false }) {
                    Text("Batal")
                }
            }
        )
    }
}

@Composable
private fun SettingSwitchRow(
    title: String,
    subtitle: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(
            modifier = Modifier
                .weight(1f)
                .padding(end = 12.dp)
        ) {
            Text(title, style = MaterialTheme.typography.titleSmall)
            Text(
                subtitle,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
        Switch(
            checked = checked,
            onCheckedChange = onCheckedChange
        )
    }
}
