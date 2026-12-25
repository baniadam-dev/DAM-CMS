package com.example.data.repository

import android.content.ContentValues
import android.content.Context
import android.os.Build
import android.os.Environment
import android.provider.MediaStore
import com.example.data.local.CameraDao
import com.example.data.local.CameraEntity
import com.example.data.local.RecordingDao
import com.example.data.local.RecordingEntity
import com.example.data.model.CameraProtocol
import com.example.data.model.StreamQuality
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.withContext
import java.io.File

class CmsRepository(
    private val context: Context,
    private val cameraDao: CameraDao,
    private val recordingDao: RecordingDao
) {
    val cameras: Flow<List<CameraEntity>> = cameraDao.observeAll()
    val recordings: Flow<List<RecordingEntity>> = recordingDao.observeAll()

    fun recordingsForCamera(cameraId: Int): Flow<List<RecordingEntity>> =
        recordingDao.observeByCamera(cameraId)

    suspend fun getCamera(id: Int): CameraEntity? = cameraDao.getById(id)

    suspend fun saveCamera(camera: CameraEntity): Long {
        return if (camera.id == 0) {
            val nextOrder = cameraDao.count()
            cameraDao.insert(camera.copy(sortOrder = nextOrder))
        } else {
            cameraDao.update(camera)
            camera.id.toLong()
        }
    }

    suspend fun deleteCamera(cameraId: Int) {
        cameraDao.deleteById(cameraId)
    }

    suspend fun toggleCameraMute(camera: CameraEntity) {
        cameraDao.update(camera.copy(isMuted = !camera.isMuted))
    }

    suspend fun updateCameraStreamQuality(camera: CameraEntity, quality: StreamQuality) {
        cameraDao.update(camera.copy(streamQuality = quality))
    }

    suspend fun updateAllCamerasStreamQuality(quality: StreamQuality) {
        cameraDao.updateAllStreamQuality(quality)
    }

    suspend fun loadPublicDemoPresets() {
        val existingCount = cameraDao.count()
        val presets = listOf(
            CameraEntity(
                name = "Gerbang Utama (HLS)",
                zone = "Pintu Masuk",
                protocol = CameraProtocol.HLS,
                streamUrl = "https://test-streams.mux.dev/x36xhzz/x36xhzz.m3u8",
                useTcp = true,
                isMuted = true,
                sortOrder = existingCount
            ),
            CameraEntity(
                name = "Koridor Lobby (HLS)",
                zone = "Lobby",
                protocol = CameraProtocol.HLS,
                streamUrl = WORKING_DEMO_HLS_URL,
                useTcp = true,
                isMuted = true,
                sortOrder = existingCount + 1
            ),
            CameraEntity(
                name = "Area Parkir Utara",
                zone = "Parkir",
                protocol = CameraProtocol.HTTP,
                streamUrl = "https://commondatastorage.googleapis.com/gtv-videos-bucket/sample/ForBiggerBlazes.mp4",
                useTcp = true,
                isMuted = true,
                sortOrder = existingCount + 2
            ),
            CameraEntity(
                name = "Gudang Logistik",
                zone = "Gudang",
                protocol = CameraProtocol.HTTP,
                streamUrl = "https://commondatastorage.googleapis.com/gtv-videos-bucket/sample/ForBiggerEscapes.mp4",
                useTcp = true,
                isMuted = true,
                sortOrder = existingCount + 3
            )
        )
        cameraDao.insertAll(presets)
    }

    companion object {
        const val LEGACY_APPLE_DEMO_HLS_URL =
            "https://devstreaming-cdn.apple.com/videos/streaming/examples/img_bipbop_adv_example_fmp4/master.m3u8"
        const val WORKING_DEMO_HLS_URL =
            "https://demo.unified-streaming.com/k8s/features/stable/video/tears-of-steel/tears-of-steel.ism/.m3u8"
    }

    suspend fun saveRecording(recording: RecordingEntity): Long {
        return recordingDao.insert(recording)
    }

    suspend fun deleteRecording(recording: RecordingEntity) = withContext(Dispatchers.IO) {
        runCatching { File(recording.filePath).delete() }
        recording.thumbnailPath?.let { path -> runCatching { File(path).delete() } }
        recordingDao.deleteById(recording.id)
    }

    suspend fun clearAllRecordings() = withContext(Dispatchers.IO) {
        recordingsDir().listFiles()?.forEach { it.delete() }
        thumbnailsDir().listFiles()?.forEach { it.delete() }
        recordingDao.deleteAll()
    }

    suspend fun calculateStorageUsageBytes(): Long = withContext(Dispatchers.IO) {
        val recSize = recordingsDir().listFiles()?.sumOf { it.length() } ?: 0L
        val thumbSize = thumbnailsDir().listFiles()?.sumOf { it.length() } ?: 0L
        val snapSize = snapshotsDir().listFiles()?.sumOf { it.length() } ?: 0L
        recSize + thumbSize + snapSize
    }

    suspend fun exportRecordingToGallery(recording: RecordingEntity): Boolean =
        withContext(Dispatchers.IO) {
            val source = File(recording.filePath)
            if (!source.exists()) return@withContext false

            val displayName = "DAM_CMS_${recording.cameraName.replace(Regex("[^A-Za-z0-9_-]"), "_")}_${recording.startedAt}.mp4"
            val values = ContentValues().apply {
                put(MediaStore.Video.Media.DISPLAY_NAME, displayName)
                put(MediaStore.Video.Media.MIME_TYPE, "video/mp4")
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                    put(MediaStore.Video.Media.RELATIVE_PATH, "${Environment.DIRECTORY_MOVIES}/DAM CMS")
                    put(MediaStore.Video.Media.IS_PENDING, 1)
                }
            }

            val resolver = context.contentResolver
            val uri = resolver.insert(MediaStore.Video.Media.EXTERNAL_CONTENT_URI, values)
                ?: return@withContext false

            return@withContext try {
                resolver.openOutputStream(uri)?.use { out ->
                    source.inputStream().use { input -> input.copyTo(out) }
                }
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                    values.clear()
                    values.put(MediaStore.Video.Media.IS_PENDING, 0)
                    resolver.update(uri, values, null, null)
                }
                true
            } catch (_: Exception) {
                resolver.delete(uri, null, null)
                false
            }
        }

    fun recordingsDir(): File = File(context.filesDir, "recordings").apply { mkdirs() }
    fun thumbnailsDir(): File = File(context.filesDir, "thumbnails").apply { mkdirs() }
    fun snapshotsDir(): File = File(context.filesDir, "snapshots").apply { mkdirs() }
}
