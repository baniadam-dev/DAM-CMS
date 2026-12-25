package com.example.media

import android.content.ContentValues
import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Rect
import android.graphics.Typeface
import android.media.MediaCodec
import android.media.MediaCodecInfo
import android.media.MediaFormat
import android.media.MediaMuxer
import android.os.Build
import android.os.Environment
import android.os.Handler
import android.os.HandlerThread
import android.os.Looper
import android.provider.MediaStore
import android.view.Surface
import android.view.TextureView
import com.example.data.local.CameraEntity
import com.example.data.local.RecordingEntity
import com.example.data.model.RecordingQuality
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileOutputStream
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.concurrent.CountDownLatch
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicBoolean

data class ActiveRecordingState(
    val cameraId: Int,
    val cameraName: String,
    val startedAt: Long,
    val elapsedMs: Long
)

class StreamVideoRecorder(private val context: Context) {

    private val sessions = mutableMapOf<Int, RecordingSession>()
    private val mainHandler = Handler(Looper.getMainLooper())

    private val _activeRecordings = MutableStateFlow<Map<Int, ActiveRecordingState>>(emptyMap())
    val activeRecordings: StateFlow<Map<Int, ActiveRecordingState>> = _activeRecordings.asStateFlow()

    fun isRecording(cameraId: Int): Boolean = sessions.containsKey(cameraId)

    fun startRecording(
        camera: CameraEntity,
        textureView: TextureView,
        quality: RecordingQuality,
        burnTimestampHud: Boolean,
        recordingsDir: File,
        thumbnailsDir: File
    ): Boolean {
        if (sessions.containsKey(camera.id)) return false
        if (!textureView.isAvailable || textureView.width <= 0 || textureView.height <= 0) {
            return false
        }

        val timestamp = System.currentTimeMillis()
        val safeName = camera.name.replace(Regex("[^A-Za-z0-9_-]"), "_").take(24)
        val outputFile = File(recordingsDir, "REC_${safeName}_$timestamp.mp4")
        val thumbFile = File(thumbnailsDir, "THUMB_${safeName}_$timestamp.jpg")

        val session = RecordingSession(
            camera = camera,
            textureView = textureView,
            outputFile = outputFile,
            thumbnailFile = thumbFile,
            quality = quality,
            burnTimestampHud = burnTimestampHud,
            startedAt = timestamp,
            mainHandler = mainHandler,
            onTick = { elapsed ->
                _activeRecordings.update { current ->
                    val existing = current[camera.id] ?: return@update current
                    current + (camera.id to existing.copy(elapsedMs = elapsed))
                }
            }
        )

        if (!session.start()) {
            outputFile.delete()
            return false
        }

        sessions[camera.id] = session
        _activeRecordings.update {
            it + (camera.id to ActiveRecordingState(camera.id, camera.name, timestamp, 0L))
        }
        return true
    }

    suspend fun stopRecording(cameraId: Int): RecordingEntity? {
        val session = sessions.remove(cameraId) ?: return null
        _activeRecordings.update { it - cameraId }
        return withContext(Dispatchers.IO) {
            session.stopAndFinalize()
        }
    }

    suspend fun stopAllRecordings(): List<RecordingEntity> {
        val ids = sessions.keys.toList()
        return ids.mapNotNull { stopRecording(it) }
    }

    suspend fun captureSnapshot(
        textureView: TextureView,
        camera: CameraEntity,
        snapshotsDir: File
    ): File? = withContext(Dispatchers.Main) {
        if (!textureView.isAvailable || textureView.width <= 0 || textureView.height <= 0) {
            return@withContext null
        }
        val bitmap = textureView.bitmap ?: return@withContext null
        withContext(Dispatchers.IO) {
            val timestamp = System.currentTimeMillis()
            val safeName = camera.name.replace(Regex("[^A-Za-z0-9_-]"), "_").take(24)
            val file = File(snapshotsDir, "SNAP_${safeName}_$timestamp.jpg")
            FileOutputStream(file).use { out ->
                bitmap.compress(Bitmap.CompressFormat.JPEG, 92, out)
            }
            saveSnapshotToGallery(file, safeName, timestamp)
            bitmap.recycle()
            file
        }
    }

    private fun saveSnapshotToGallery(file: File, safeName: String, timestamp: Long) {
        runCatching {
            val values = ContentValues().apply {
                put(MediaStore.Images.Media.DISPLAY_NAME, "DAM_CMS_${safeName}_$timestamp.jpg")
                put(MediaStore.Images.Media.MIME_TYPE, "image/jpeg")
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                    put(MediaStore.Images.Media.RELATIVE_PATH, "${Environment.DIRECTORY_PICTURES}/DAM CMS")
                    put(MediaStore.Images.Media.IS_PENDING, 1)
                }
            }
            val resolver = context.contentResolver
            val uri = resolver.insert(MediaStore.Images.Media.EXTERNAL_CONTENT_URI, values) ?: return
            resolver.openOutputStream(uri)?.use { out ->
                file.inputStream().use { input -> input.copyTo(out) }
            }
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                values.clear()
                values.put(MediaStore.Images.Media.IS_PENDING, 0)
                resolver.update(uri, values, null, null)
            }
        }
    }

    private class RecordingSession(
        private val camera: CameraEntity,
        private val textureView: TextureView,
        private val outputFile: File,
        private val thumbnailFile: File,
        private val quality: RecordingQuality,
        private val burnTimestampHud: Boolean,
        private val startedAt: Long,
        private val mainHandler: Handler,
        private val onTick: (Long) -> Unit
    ) {
        private var codec: MediaCodec? = null
        private var inputSurface: Surface? = null
        private var muxer: MediaMuxer? = null
        private var trackIndex = -1
        private var muxerStarted = false
        private val running = AtomicBoolean(false)
        private var workerThread: HandlerThread? = null
        private var workerHandler: Handler? = null
        private var encodedWidth = quality.width
        private var encodedHeight = quality.height
        private var frameCount = 0L
        private var thumbnailSaved = false
        private val bufferInfo = MediaCodec.BufferInfo()
        private val hudDateFormat = SimpleDateFormat("yyyy-MM-dd HH:mm:ss", Locale.getDefault())

        private val bgPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.argb(175, 11, 15, 20)
        }
        private val recDotPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.rgb(255, 59, 92)
        }
        private val textPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.WHITE
            textSize = 22f
            typeface = Typeface.MONOSPACE
        }
        private val bitmapPaint = Paint(Paint.FILTER_BITMAP_FLAG)

        fun start(): Boolean {
            return try {
                val configured = configureCodec(quality.width, quality.height, quality.bitrate)
                    || configureCodec(RecordingQuality.SD_540P.width, RecordingQuality.SD_540P.height, RecordingQuality.SD_540P.bitrate)
                if (!configured) return false

                muxer = MediaMuxer(outputFile.absolutePath, MediaMuxer.OutputFormat.MUXER_OUTPUT_MPEG_4)
                codec?.start()
                running.set(true)

                workerThread = HandlerThread("SentraRec_${camera.id}").apply { start() }
                workerHandler = Handler(workerThread!!.looper)
                scheduleNextFrame()
                true
            } catch (_: Exception) {
                cleanupResources()
                false
            }
        }

        private fun configureCodec(width: Int, height: Int, bitrate: Int): Boolean {
            return try {
                val format = MediaFormat.createVideoFormat(MediaFormat.MIMETYPE_VIDEO_AVC, width, height).apply {
                    setInteger(MediaFormat.KEY_COLOR_FORMAT, MediaCodecInfo.CodecCapabilities.COLOR_FormatSurface)
                    setInteger(MediaFormat.KEY_BIT_RATE, bitrate)
                    setInteger(MediaFormat.KEY_FRAME_RATE, FPS)
                    setInteger(MediaFormat.KEY_I_FRAME_INTERVAL, 2)
                }
                val encoder = MediaCodec.createEncoderByType(MediaFormat.MIMETYPE_VIDEO_AVC)
                encoder.configure(format, null, null, MediaCodec.CONFIGURE_FLAG_ENCODE)
                inputSurface = encoder.createInputSurface()
                codec = encoder
                encodedWidth = width
                encodedHeight = height
                true
            } catch (_: Exception) {
                runCatching { codec?.release() }
                codec = null
                inputSurface = null
                false
            }
        }

        private fun scheduleNextFrame() {
            if (!running.get()) return
            workerHandler?.postDelayed({
                if (!running.get()) return@postDelayed
                encodeSingleFrame()
                scheduleNextFrame()
            }, FRAME_INTERVAL_MS)
        }

        private fun encodeSingleFrame() {
            val surface = inputSurface ?: return
            val bitmap = grabTextureBitmap() ?: return

            try {
                if (!thumbnailSaved) {
                    thumbnailSaved = true
                    runCatching {
                        FileOutputStream(thumbnailFile).use { out ->
                            bitmap.compress(Bitmap.CompressFormat.JPEG, 82, out)
                        }
                    }
                }

                val canvas: Canvas = surface.lockCanvas(null)
                try {
                    canvas.drawColor(Color.BLACK)
                    val destRect = Rect(0, 0, encodedWidth, encodedHeight)
                    canvas.drawBitmap(bitmap, null, destRect, bitmapPaint)
                    if (burnTimestampHud) {
                        drawHudOverlay(canvas)
                    }
                } finally {
                    surface.unlockCanvasAndPost(canvas)
                }

                frameCount++
                drainEncoder(endOfStream = false)
                onTick(System.currentTimeMillis() - startedAt)
            } catch (_: Exception) {
                // Skip transient frame lock errors
            } finally {
                bitmap.recycle()
            }
        }

        private fun grabTextureBitmap(): Bitmap? {
            if (!textureView.isAvailable || textureView.width <= 0 || textureView.height <= 0) {
                return null
            }
            var captured: Bitmap? = null
            val latch = CountDownLatch(1)
            mainHandler.post {
                if (textureView.isAvailable && textureView.width > 0 && textureView.height > 0) {
                    captured = runCatching {
                        val targetW = encodedWidth.coerceAtMost(textureView.width.coerceAtLeast(320))
                        val targetH = encodedHeight.coerceAtMost(textureView.height.coerceAtLeast(240))
                        textureView.getBitmap(targetW, targetH)
                    }.getOrNull()
                }
                latch.countDown()
            }
            latch.await(80, TimeUnit.MILLISECONDS)
            return captured
        }

        private fun drawHudOverlay(canvas: Canvas) {
            val hudText = "REC  ${camera.name} • ${camera.zone} • ${hudDateFormat.format(Date())}"
            val barHeight = 42f
            canvas.drawRect(0f, encodedHeight - barHeight, encodedWidth.toFloat(), encodedHeight.toFloat(), bgPaint)
            canvas.drawCircle(24f, encodedHeight - barHeight / 2f, 7f, recDotPaint)
            canvas.drawText(hudText, 42f, encodedHeight - 14f, textPaint)
        }

        private fun drainEncoder(endOfStream: Boolean) {
            val encoder = codec ?: return
            val localMuxer = muxer ?: return
            if (endOfStream) {
                runCatching { encoder.signalEndOfInputStream() }
            }

            val deadline = System.currentTimeMillis() + 1_500L
            while (System.currentTimeMillis() < deadline) {
                val outputIndex = encoder.dequeueOutputBuffer(bufferInfo, 10_000L)
                when {
                    outputIndex == MediaCodec.INFO_TRY_AGAIN_LATER -> {
                        if (!endOfStream) break
                    }
                    outputIndex == MediaCodec.INFO_OUTPUT_FORMAT_CHANGED -> {
                        if (!muxerStarted) {
                            trackIndex = localMuxer.addTrack(encoder.outputFormat)
                            localMuxer.start()
                            muxerStarted = true
                        }
                    }
                    outputIndex >= 0 -> {
                        val encodedData = encoder.getOutputBuffer(outputIndex)
                        if (encodedData != null) {
                            if ((bufferInfo.flags and MediaCodec.BUFFER_FLAG_CODEC_CONFIG) != 0) {
                                bufferInfo.size = 0
                            }
                            if (bufferInfo.size > 0 && muxerStarted && trackIndex >= 0) {
                                encodedData.position(bufferInfo.offset)
                                encodedData.limit(bufferInfo.offset + bufferInfo.size)
                                localMuxer.writeSampleData(trackIndex, encodedData, bufferInfo)
                            }
                        }
                        encoder.releaseOutputBuffer(outputIndex, false)
                        if ((bufferInfo.flags and MediaCodec.BUFFER_FLAG_END_OF_STREAM) != 0) {
                            break
                        }
                    }
                }
            }
        }

        fun stopAndFinalize(): RecordingEntity? {
            running.set(false)
            val latch = CountDownLatch(1)
            workerHandler?.post {
                runCatching { drainEncoder(endOfStream = true) }
                cleanupResources()
                latch.countDown()
            } ?: run {
                cleanupResources()
                latch.countDown()
            }
            latch.await(2_500L, TimeUnit.MILLISECONDS)
            workerThread?.quitSafely()

            val durationMs = (System.currentTimeMillis() - startedAt).coerceAtLeast(1_000L)
            if (!outputFile.exists() || outputFile.length() < 1024L || frameCount == 0L) {
                outputFile.delete()
                thumbnailFile.delete()
                return null
            }

            return RecordingEntity(
                cameraId = camera.id,
                cameraName = camera.name,
                zone = camera.zone,
                filePath = outputFile.absolutePath,
                thumbnailPath = if (thumbnailFile.exists()) thumbnailFile.absolutePath else null,
                startedAt = startedAt,
                durationMs = durationMs,
                fileSizeBytes = outputFile.length(),
                resolution = "${encodedWidth}x${encodedHeight}"
            )
        }

        private fun cleanupResources() {
            runCatching { codec?.stop() }
            runCatching { codec?.release() }
            codec = null
            runCatching { inputSurface?.release() }
            inputSurface = null
            if (muxerStarted) {
                runCatching { muxer?.stop() }
            }
            runCatching { muxer?.release() }
            muxer = null
            muxerStarted = false
        }

        companion object {
            private const val FPS = 15
            private const val FRAME_INTERVAL_MS = 1000L / FPS
        }
    }
}
