package com.example.ui.viewmodel

import android.app.Application
import android.view.TextureView
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.local.AppDatabase
import com.example.data.local.CameraEntity
import com.example.data.local.RecordingEntity
import com.example.data.model.AppThemeAccent
import com.example.data.model.GridLayoutMode
import com.example.data.model.RecordingQuality
import com.example.data.model.StreamQuality
import com.example.data.model.StreamStatus
import com.example.data.model.ThemeAppearanceMode
import com.example.data.preferences.CmsSettings
import com.example.data.preferences.SettingsRepository
import com.example.data.repository.CmsRepository
import com.example.media.ActiveRecordingState
import com.example.media.StreamVideoRecorder
import com.example.network.PtzController
import com.example.network.PtzDirection
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

class CmsViewModel(application: Application) : AndroidViewModel(application) {

    private val database = AppDatabase.getInstance(application)
    private val repository = CmsRepository(application, database.cameraDao(), database.recordingDao())
    private val settingsRepository = SettingsRepository(application)
    private val recorder = StreamVideoRecorder(application)
    private val ptzController = PtzController()

    private val textureViews = mutableMapOf<Int, TextureView>()

    val cameras: StateFlow<List<CameraEntity>> = repository.cameras
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    val recordings: StateFlow<List<RecordingEntity>> = repository.recordings
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    val settings: StateFlow<CmsSettings> = settingsRepository.settingsFlow
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), CmsSettings())

    val activeRecordings: StateFlow<Map<Int, ActiveRecordingState>> = recorder.activeRecordings

    private val _gridMode = MutableStateFlow(GridLayoutMode.QUAD)
    val gridMode: StateFlow<GridLayoutMode> = _gridMode.asStateFlow()

    private val _currentPage = MutableStateFlow(0)
    val currentPage: StateFlow<Int> = _currentPage.asStateFlow()

    private val _selectedZone = MutableStateFlow<String?>(null)
    val selectedZone: StateFlow<String?> = _selectedZone.asStateFlow()

    private val _selectedCameraId = MutableStateFlow<Int?>(null)
    val selectedCameraId: StateFlow<Int?> = _selectedCameraId.asStateFlow()

    private val _streamStatuses = MutableStateFlow<Map<Int, StreamStatus>>(emptyMap())
    val streamStatuses: StateFlow<Map<Int, StreamStatus>> = _streamStatuses.asStateFlow()

    private val _reconnectNonces = MutableStateFlow<Map<Int, Int>>(emptyMap())
    val reconnectNonces: StateFlow<Map<Int, Int>> = _reconnectNonces.asStateFlow()

    private val _storageUsedBytes = MutableStateFlow(0L)
    val storageUsedBytes: StateFlow<Long> = _storageUsedBytes.asStateFlow()

    private val _snackbarEvents = MutableSharedFlow<String>(extraBufferCapacity = 8)
    val snackbarEvents: SharedFlow<String> = _snackbarEvents.asSharedFlow()

    init {
        viewModelScope.launch {
            val initialSettings = settingsRepository.settingsFlow.first()
            _gridMode.value = initialSettings.defaultGridMode
            refreshStorageUsage()
        }
    }

    fun registerTextureView(cameraId: Int, textureView: TextureView) {
        textureViews[cameraId] = textureView
    }

    fun unregisterTextureView(cameraId: Int, textureView: TextureView) {
        if (textureViews[cameraId] === textureView) {
            textureViews.remove(cameraId)
        }
    }

    fun updateStreamStatus(cameraId: Int, status: StreamStatus) {
        _streamStatuses.update { it + (cameraId to status) }
    }

    fun setGridMode(mode: GridLayoutMode) {
        _gridMode.value = mode
        _currentPage.value = 0
    }

    fun setPage(page: Int) {
        _currentPage.value = page.coerceAtLeast(0)
    }

    fun selectZone(zone: String?) {
        _selectedZone.value = zone
        _currentPage.value = 0
    }

    fun selectCamera(cameraId: Int?) {
        _selectedCameraId.value = cameraId
    }

    fun reconnectCamera(cameraId: Int) {
        _reconnectNonces.update { it + (cameraId to ((it[cameraId] ?: 0) + 1)) }
    }

    fun reconnectAll() {
        val ids = cameras.value.map { it.id }
        _reconnectNonces.update { current ->
            current.toMutableMap().apply {
                ids.forEach { id -> put(id, (this[id] ?: 0) + 1) }
            }
        }
        _snackbarEvents.tryEmit("Menyegarkan semua kanal kamera…")
    }

    fun saveCamera(camera: CameraEntity) {
        viewModelScope.launch {
            repository.saveCamera(camera)
            _snackbarEvents.emit(
                if (camera.id == 0) "Kamera \"${camera.name}\" ditambahkan"
                else "Kamera \"${camera.name}\" diperbarui"
            )
        }
    }

    fun duplicateCamera(camera: CameraEntity) {
        viewModelScope.launch {
            repository.saveCamera(
                camera.copy(
                    id = 0,
                    name = "${camera.name} (Salinan)",
                    createdAt = System.currentTimeMillis()
                )
            )
            _snackbarEvents.emit("Kamera diduplikasi")
        }
    }

    fun deleteCamera(camera: CameraEntity) {
        viewModelScope.launch {
            if (recorder.isRecording(camera.id)) {
                val rec = recorder.stopRecording(camera.id)
                if (rec != null) repository.saveRecording(rec)
            }
            repository.deleteCamera(camera.id)
            _streamStatuses.update { it - camera.id }
            _snackbarEvents.emit("Kamera \"${camera.name}\" dihapus")
        }
    }

    fun toggleMute(camera: CameraEntity) {
        viewModelScope.launch {
            repository.toggleCameraMute(camera)
        }
    }

    fun setCameraStreamQuality(camera: CameraEntity, quality: StreamQuality) {
        if (camera.streamQuality == quality) return
        viewModelScope.launch {
            repository.updateCameraStreamQuality(camera, quality)
            _snackbarEvents.emit("${camera.name} beralih ke mode ${quality.shortLabel}")
        }
    }

    fun toggleCameraStreamQuality(camera: CameraEntity) {
        val next = if (camera.streamQuality == StreamQuality.HD) StreamQuality.SD else StreamQuality.HD
        setCameraStreamQuality(camera, next)
    }

    fun applyStreamQualityToAll(quality: StreamQuality) {
        viewModelScope.launch {
            settingsRepository.setDefaultStreamQuality(quality)
            repository.updateAllCamerasStreamQuality(quality)
            _snackbarEvents.emit("Semua kanal diatur ke kualitas ${quality.label}")
        }
    }

    fun loadPublicDemoPresets() {
        viewModelScope.launch {
            repository.loadPublicDemoPresets()
            _snackbarEvents.emit("4 kanal stream publik dimuat")
        }
    }

    fun toggleRecording(camera: CameraEntity) {
        viewModelScope.launch {
            if (recorder.isRecording(camera.id)) {
                val saved = recorder.stopRecording(camera.id)
                if (saved != null) {
                    repository.saveRecording(saved)
                    refreshStorageUsage()
                    _snackbarEvents.emit("Rekaman disimpan: ${saved.cameraName}")
                } else {
                    _snackbarEvents.emit("Rekaman dibatalkan (belum ada frame video)")
                }
            } else {
                val tv = textureViews[camera.id]
                val status = _streamStatuses.value[camera.id]
                if (tv == null || !tv.isAvailable || status == StreamStatus.OFFLINE) {
                    _snackbarEvents.emit("Tunggu stream video aktif sebelum merekam")
                    return@launch
                }
                val currentSettings = settings.value
                val started = recorder.startRecording(
                    camera = camera,
                    textureView = tv,
                    quality = currentSettings.recordingQuality,
                    burnTimestampHud = currentSettings.burnTimestampHud,
                    recordingsDir = repository.recordingsDir(),
                    thumbnailsDir = repository.thumbnailsDir()
                )
                if (started) {
                    _snackbarEvents.emit("Merekam ${camera.name}…")
                } else {
                    _snackbarEvents.emit("Gagal memulai encoder rekaman")
                }
            }
        }
    }

    fun recordAllVisible(visibleCameras: List<CameraEntity>) {
        viewModelScope.launch {
            var startedCount = 0
            val currentSettings = settings.value
            visibleCameras.forEach { cam ->
                if (!recorder.isRecording(cam.id)) {
                    val tv = textureViews[cam.id]
                    if (tv != null && tv.isAvailable && _streamStatuses.value[cam.id] == StreamStatus.LIVE) {
                        val ok = recorder.startRecording(
                            camera = cam,
                            textureView = tv,
                            quality = currentSettings.recordingQuality,
                            burnTimestampHud = currentSettings.burnTimestampHud,
                            recordingsDir = repository.recordingsDir(),
                            thumbnailsDir = repository.thumbnailsDir()
                        )
                        if (ok) startedCount++
                    }
                }
            }
            if (startedCount > 0) {
                _snackbarEvents.emit("Memulai rekaman pada $startedCount kanal aktif")
            } else {
                _snackbarEvents.emit("Belum ada kanal LIVE yang siap direkam")
            }
        }
    }

    fun stopAllRecordings() {
        viewModelScope.launch {
            val savedList = recorder.stopAllRecordings()
            savedList.forEach { repository.saveRecording(it) }
            refreshStorageUsage()
            _snackbarEvents.emit("${savedList.size} rekaman disimpan")
        }
    }

    fun captureSnapshot(camera: CameraEntity) {
        viewModelScope.launch {
            val tv = textureViews[camera.id]
            if (tv == null || !tv.isAvailable) {
                _snackbarEvents.emit("Stream belum menampilkan frame video")
                return@launch
            }
            val file = recorder.captureSnapshot(tv, camera, repository.snapshotsDir())
            if (file != null) {
                refreshStorageUsage()
                _snackbarEvents.emit("Snapshot ${camera.name} disimpan ke Galeri")
            } else {
                _snackbarEvents.emit("Gagal mengambil snapshot")
            }
        }
    }

    fun sendPtzCommand(camera: CameraEntity, direction: PtzDirection) {
        if (camera.ptzEndpointUrl.isBlank()) return
        viewModelScope.launch {
            val ok = ptzController.sendCommand(camera.ptzEndpointUrl, direction)
            if (!ok) {
                _snackbarEvents.emit("Perintah PTZ gagal menjangkau kamera")
            }
        }
    }

    fun deleteRecording(recording: RecordingEntity) {
        viewModelScope.launch {
            repository.deleteRecording(recording)
            refreshStorageUsage()
            _snackbarEvents.emit("Rekaman dihapus")
        }
    }

    fun exportRecordingToGallery(recording: RecordingEntity) {
        viewModelScope.launch {
            val ok = repository.exportRecordingToGallery(recording)
            _snackbarEvents.emit(
                if (ok) "Video diekspor ke folder Movies/DAM CMS"
                else "Gagal mengekspor video"
            )
        }
    }

    fun clearAllRecordings() {
        viewModelScope.launch {
            repository.clearAllRecordings()
            refreshStorageUsage()
            _snackbarEvents.emit("Semua rekaman dibersihkan")
        }
    }

    fun refreshStorageUsage() {
        viewModelScope.launch {
            _storageUsedBytes.value = repository.calculateStorageUsageBytes()
        }
    }

    // Settings mutations
    fun updateDefaultGridMode(mode: GridLayoutMode) {
        viewModelScope.launch { settingsRepository.setDefaultGridMode(mode) }
    }

    fun updateAutoReconnect(enabled: Boolean) {
        viewModelScope.launch { settingsRepository.setAutoReconnect(enabled) }
    }

    fun updateDefaultRtspTcp(enabled: Boolean) {
        viewModelScope.launch { settingsRepository.setDefaultRtspTcp(enabled) }
    }

    fun updateBurnTimestampHud(enabled: Boolean) {
        viewModelScope.launch { settingsRepository.setBurnTimestampHud(enabled) }
    }

    fun updateRecordingQuality(quality: RecordingQuality) {
        viewModelScope.launch { settingsRepository.setRecordingQuality(quality) }
    }

    fun updateMuteInMultiView(enabled: Boolean) {
        viewModelScope.launch { settingsRepository.setMuteInMultiView(enabled) }
    }

    fun updateAppearanceMode(mode: ThemeAppearanceMode) {
        viewModelScope.launch { settingsRepository.setAppearanceMode(mode) }
    }

    fun updateThemeAccent(accent: AppThemeAccent) {
        viewModelScope.launch { settingsRepository.setThemeAccent(accent) }
    }

    fun updateUseDynamicColor(enabled: Boolean) {
        viewModelScope.launch { settingsRepository.setUseDynamicColor(enabled) }
    }

    override fun onCleared() {
        super.onCleared()
        // Best-effort flush if ViewModel is torn down while recording
        kotlinx.coroutines.runBlocking {
            val saved = recorder.stopAllRecordings()
            saved.forEach { repository.saveRecording(it) }
        }
    }
}
