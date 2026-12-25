package com.example.ui.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material.icons.filled.VisibilityOff
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.unit.dp
import com.example.data.local.CameraEntity
import com.example.data.model.CameraProtocol
import com.example.data.model.StreamQuality

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun AddEditCameraSheet(
    initialCamera: CameraEntity?,
    defaultRtspTcp: Boolean,
    defaultMuted: Boolean,
    defaultStreamQuality: StreamQuality = StreamQuality.HD,
    onDismiss: () -> Unit,
    onSave: (CameraEntity) -> Unit
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)

    var name by remember { mutableStateOf(initialCamera?.name ?: "") }
    var zone by remember { mutableStateOf(initialCamera?.zone ?: "Umum") }
    var protocol by remember { mutableStateOf(initialCamera?.protocol ?: CameraProtocol.RTSP) }
    var streamUrl by remember { mutableStateOf(initialCamera?.streamUrl ?: "") }
    var streamUrlSd by remember { mutableStateOf(initialCamera?.streamUrlSd ?: "") }
    var streamQuality by remember { mutableStateOf(initialCamera?.streamQuality ?: defaultStreamQuality) }
    var username by remember { mutableStateOf(initialCamera?.username ?: "") }
    var password by remember { mutableStateOf(initialCamera?.password ?: "") }
    var useTcp by remember { mutableStateOf(initialCamera?.useTcp ?: defaultRtspTcp) }
    var ptzEndpoint by remember { mutableStateOf(initialCamera?.ptzEndpointUrl ?: "") }
    var showPassword by remember { mutableStateOf(false) }
    var errorMessage by remember { mutableStateOf<String?>(null) }

    val zoneSuggestions = listOf("Pintu Utama", "Lobby", "Parkir", "Gudang", "Kantor", "Koridor")

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = MaterialTheme.colorScheme.surface
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp)
                .padding(bottom = 28.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Text(
                text = if (initialCamera == null) "Tambah Kamera IP / CCTV" else "Edit Konfigurasi Kamera",
                style = MaterialTheme.typography.headlineSmall
            )

            OutlinedTextField(
                value = name,
                onValueChange = {
                    name = it
                    errorMessage = null
                },
                label = { Text("Nama Kamera") },
                placeholder = { Text("Contoh: Kamera Gerbang Depan") },
                singleLine = true,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("camera_name_input")
            )

            OutlinedTextField(
                value = zone,
                onValueChange = { zone = it },
                label = { Text("Zona / Lokasi") },
                singleLine = true,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("camera_zone_input")
            )

            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                zoneSuggestions.forEach { preset ->
                    FilterChip(
                        selected = zone.equals(preset, ignoreCase = true),
                        onClick = { zone = preset },
                        label = { Text(preset, style = MaterialTheme.typography.bodySmall) }
                    )
                }
            }

            Text(
                text = "Protokol Streaming",
                style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )

            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                CameraProtocol.entries.forEach { item ->
                    FilterChip(
                        selected = protocol == item,
                        onClick = { protocol = item },
                        label = { Text(item.label) }
                    )
                }
            }

            OutlinedTextField(
                value = streamUrl,
                onValueChange = {
                    streamUrl = it
                    errorMessage = null
                },
                label = { Text("URL Stream") },
                placeholder = {
                    Text(
                        when (protocol) {
                            CameraProtocol.RTSP -> "rtsp://192.168.1.50:554/stream1"
                            CameraProtocol.HLS -> "https://server/live/index.m3u8"
                            CameraProtocol.HTTP -> "http://192.168.1.50/video.mp4"
                        }
                    )
                },
                singleLine = true,
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Uri),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("camera_url_input")
            )

            OutlinedTextField(
                value = streamUrlSd,
                onValueChange = {
                    streamUrlSd = it
                    errorMessage = null
                },
                label = { Text("URL Sub-Stream SD (Opsional)") },
                placeholder = {
                    Text(
                        when (protocol) {
                            CameraProtocol.RTSP -> "rtsp://192.168.1.50:554/live/ch00_0"
                            CameraProtocol.HLS -> "https://server/live/sd.m3u8"
                            CameraProtocol.HTTP -> "http://192.168.1.50/video_sd.mp4"
                        }
                    )
                },
                supportingText = {
                    Text(
                        text = if (protocol == CameraProtocol.RTSP) {
                            "Kosongkan agar otomatis terdeteksi (V380: ch00_1=HD, ch00_0=SD)"
                        } else {
                            "Kosongkan untuk penyesuaian kualitas otomatis pada HLS"
                        }
                    )
                },
                singleLine = true,
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Uri),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("camera_url_sd_input")
            )

            Text(
                text = "Kualitas Streaming Awal",
                style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )

            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                StreamQuality.entries.forEach { q ->
                    FilterChip(
                        selected = streamQuality == q,
                        onClick = { streamQuality = q },
                        label = { Text(q.label) },
                        modifier = Modifier.testTag("camera_quality_chip_${q.name}")
                    )
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                OutlinedTextField(
                    value = username,
                    onValueChange = { username = it },
                    label = { Text("Username (Opsional)") },
                    singleLine = true,
                    modifier = Modifier.weight(1f)
                )
                OutlinedTextField(
                    value = password,
                    onValueChange = { password = it },
                    label = { Text("Password") },
                    singleLine = true,
                    visualTransformation = if (showPassword) VisualTransformation.None else PasswordVisualTransformation(),
                    trailingIcon = {
                        IconButton(onClick = { showPassword = !showPassword }) {
                            Icon(
                                imageVector = if (showPassword) Icons.Default.VisibilityOff else Icons.Default.Visibility,
                                contentDescription = "Tampilkan password"
                            )
                        }
                    },
                    modifier = Modifier.weight(1f)
                )
            }

            if (protocol == CameraProtocol.RTSP) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text("Gunakan RTSP over TCP", style = MaterialTheme.typography.titleSmall)
                        Text(
                            "Lebih stabil di balik NAT/Wi-Fi dibanding UDP",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    Switch(
                        checked = useTcp,
                        onCheckedChange = { useTcp = it }
                    )
                }
            }

            OutlinedTextField(
                value = ptzEndpoint,
                onValueChange = { ptzEndpoint = it },
                label = { Text("Endpoint HTTP PTZ (Opsional)") },
                placeholder = { Text("http://192.168.1.50/cgi-bin/ptz.cgi") },
                singleLine = true,
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Uri),
                modifier = Modifier.fillMaxWidth()
            )

            if (errorMessage != null) {
                Text(
                    text = errorMessage!!,
                    color = MaterialTheme.colorScheme.error,
                    style = MaterialTheme.typography.bodyMedium
                )
            }

            Spacer(modifier = Modifier.height(4.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.End
            ) {
                TextButton(onClick = onDismiss) {
                    Text("Batal")
                }
                Button(
                    onClick = {
                        val trimmedName = name.trim()
                        val trimmedUrl = streamUrl.trim().let { rawUrl ->
                            if (!rawUrl.contains("://") && protocol == CameraProtocol.RTSP) {
                                "rtsp://$rawUrl"
                            } else {
                                rawUrl
                            }
                        }
                        if (trimmedName.isEmpty()) {
                            errorMessage = "Nama kamera wajib diisi."
                            return@Button
                        }
                        if (!trimmedUrl.startsWith("rtsp://", ignoreCase = true) &&
                            !trimmedUrl.startsWith("rtsps://", ignoreCase = true) &&
                            !trimmedUrl.startsWith("http://", ignoreCase = true) &&
                            !trimmedUrl.startsWith("https://", ignoreCase = true)
                        ) {
                            errorMessage = "URL stream harus diawali rtsp://, http://, atau https://"
                            return@Button
                        }
                        val trimmedUrlSd = streamUrlSd.trim().let { rawUrl ->
                            if (rawUrl.isNotEmpty() && !rawUrl.contains("://") && protocol == CameraProtocol.RTSP) {
                                "rtsp://$rawUrl"
                            } else {
                                rawUrl
                            }
                        }
                        if (trimmedUrlSd.isNotEmpty() &&
                            !trimmedUrlSd.startsWith("rtsp://", ignoreCase = true) &&
                            !trimmedUrlSd.startsWith("rtsps://", ignoreCase = true) &&
                            !trimmedUrlSd.startsWith("http://", ignoreCase = true) &&
                            !trimmedUrlSd.startsWith("https://", ignoreCase = true)
                        ) {
                            errorMessage = "URL Sub-Stream SD harus diawali rtsp://, http://, atau https://"
                            return@Button
                        }
                        val candidate = CameraEntity(
                            id = initialCamera?.id ?: 0,
                            name = trimmedName,
                            zone = zone.trim().ifEmpty { "Umum" },
                            protocol = protocol,
                            streamUrl = trimmedUrl,
                            username = username.trim(),
                            password = password,
                            useTcp = useTcp,
                            ptzEndpointUrl = ptzEndpoint.trim(),
                            isMuted = initialCamera?.isMuted ?: defaultMuted,
                            sortOrder = initialCamera?.sortOrder ?: 0,
                            createdAt = initialCamera?.createdAt ?: System.currentTimeMillis(),
                            streamUrlSd = trimmedUrlSd,
                            streamQuality = streamQuality
                        )
                        val parsed = android.net.Uri.parse(candidate.resolvedStreamUri())
                        if (parsed.host.isNullOrBlank()) {
                            errorMessage = "Alamat IP / host kamera tidak valid."
                            return@Button
                        }
                        if (parsed.port !in -1..65535) {
                            errorMessage = "Nomor port harus antara 1 sampai 65535."
                            return@Button
                        }
                        onSave(candidate)
                    },
                    modifier = Modifier.testTag("save_camera_button")
                ) {
                    Text(if (initialCamera == null) "Simpan Kamera" else "Perbarui")
                }
            }
        }
    }
}
