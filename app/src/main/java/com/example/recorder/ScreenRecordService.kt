package com.example.recorder

import android.app.Activity
import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.hardware.display.DisplayManager
import android.hardware.display.VirtualDisplay
import android.media.MediaRecorder
import android.media.projection.MediaProjection
import android.media.projection.MediaProjectionManager
import android.os.Build
import android.os.Handler
import android.os.IBinder
import android.os.Looper
import android.os.SystemClock
import android.util.DisplayMetrics
import android.view.WindowManager
import androidx.core.app.NotificationCompat
import androidx.core.app.ServiceCompat
import com.example.MainActivity
import com.example.R
import com.example.data.AudioSourceOption
import com.example.data.FormatUtils
import com.example.data.OrientationOption
import com.example.data.RecorderBus
import com.example.data.RecorderEvent
import com.example.data.RecorderServiceState
import com.example.data.RecordingsRepository
import com.example.data.ResolutionPreset
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import java.io.File

class ScreenRecordService : Service() {

    companion object {
        const val ACTION_START = "com.example.action.START_RECORDING"
        const val ACTION_PAUSE = "com.example.action.PAUSE_RECORDING"
        const val ACTION_RESUME = "com.example.action.RESUME_RECORDING"
        const val ACTION_STOP = "com.example.action.STOP_RECORDING"

        const val EXTRA_RESULT_CODE = "extra_result_code"
        const val EXTRA_RESULT_DATA = "extra_result_data"
        const val EXTRA_RESOLUTION = "extra_resolution"
        const val EXTRA_FPS = "extra_fps"
        const val EXTRA_BITRATE = "extra_bitrate"
        const val EXTRA_AUDIO = "extra_audio"
        const val EXTRA_ORIENTATION = "extra_orientation"
        const val EXTRA_FLOATING_TIMER = "extra_floating_timer"

        private const val CHANNEL_ID = "frameflow_recording_channel"
        private const val NOTIFICATION_ID = 4102

        fun createStartIntent(
            context: Context,
            resultCode: Int,
            resultData: Intent,
            resolution: ResolutionPreset,
            fps: Int,
            bitrateBps: Int,
            audioSource: AudioSourceOption,
            orientation: OrientationOption,
            floatingTimerEnabled: Boolean,
        ): Intent = Intent(context, ScreenRecordService::class.java).apply {
            action = ACTION_START
            putExtra(EXTRA_RESULT_CODE, resultCode)
            putExtra(EXTRA_RESULT_DATA, resultData)
            putExtra(EXTRA_RESOLUTION, resolution.name)
            putExtra(EXTRA_FPS, fps)
            putExtra(EXTRA_BITRATE, bitrateBps)
            putExtra(EXTRA_AUDIO, audioSource.name)
            putExtra(EXTRA_ORIENTATION, orientation.name)
            putExtra(EXTRA_FLOATING_TIMER, floatingTimerEnabled)
        }
    }

    private val serviceScope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private lateinit var repository: RecordingsRepository

    private var mediaProjection: MediaProjection? = null
    private var virtualDisplay: VirtualDisplay? = null
    private var mediaRecorder: MediaRecorder? = null
    private var internalMuxer: InternalAudioCaptureMuxer? = null

    private var tempFile: File? = null
    private var activeTitle: String = ""
    private var captureWidth: Int = 1080
    private var captureHeight: Int = 1920
    private var captureFps: Int = 60
    private var captureAudio: AudioSourceOption = AudioSourceOption.NONE

    private var isPaused = false
    private var isStopping = false
    private var segmentStartElapsed = 0L
    private var accumulatedElapsedMs = 0L
    private var timerJob: Job? = null
    private var floatingOverlay: FloatingTimerOverlay? = null

    private val projectionCallback = object : MediaProjection.Callback() {
        override fun onStop() {
            if (!isStopping) {
                stopAndFinalizeRecording()
            }
        }

        override fun onCapturedContentResize(width: Int, height: Int) {
            if (width > 0 && height > 0) {
                val dpi = resources.displayMetrics.densityDpi
                runCatching { virtualDisplay?.resize(width, height, dpi) }
            }
        }
    }

    override fun onCreate() {
        super.onCreate()
        repository = RecordingsRepository(applicationContext)
        ensureNotificationChannel()
    }

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        when (intent?.action) {
            ACTION_START -> handleStart(intent)
            ACTION_PAUSE -> handlePause()
            ACTION_RESUME -> handleResume()
            ACTION_STOP -> stopAndFinalizeRecording()
        }
        return START_NOT_STICKY
    }

    private fun handleStart(intent: Intent) {
        if (mediaProjection != null) return

        val resultCode = intent.getIntExtra(EXTRA_RESULT_CODE, Activity.RESULT_CANCELED)
        val resultData: Intent? = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            intent.getParcelableExtra(EXTRA_RESULT_DATA, Intent::class.java)
        } else {
            @Suppress("DEPRECATION")
            intent.getParcelableExtra(EXTRA_RESULT_DATA)
        }

        if (resultCode != Activity.RESULT_OK || resultData == null) {
            RecorderBus.emitEvent(RecorderEvent.Error("Screen capture permission was not granted."))
            RecorderBus.updateState(RecorderServiceState.Idle)
            stopSelf()
            return
        }

        // Android 14+ requires foreground service promotion BEFORE getMediaProjection()
        startForegroundCompat(isPaused = false)

        val resolution = intent.getStringExtra(EXTRA_RESOLUTION)?.let { name ->
            ResolutionPreset.entries.firstOrNull { it.name == name }
        } ?: ResolutionPreset.FHD_1080
        captureFps = intent.getIntExtra(EXTRA_FPS, 60)
        val bitrateBps = intent.getIntExtra(EXTRA_BITRATE, 12_000_000)
        captureAudio = intent.getStringExtra(EXTRA_AUDIO)?.let { name ->
            AudioSourceOption.entries.firstOrNull { it.name == name }
        } ?: AudioSourceOption.NONE
        val orientation = intent.getStringExtra(EXTRA_ORIENTATION)?.let { name ->
            OrientationOption.entries.firstOrNull { it.name == name }
        } ?: OrientationOption.AUTO

        val (width, height, dpi) = computeCaptureDimensions(resolution, orientation)
        captureWidth = width
        captureHeight = height

        val projectionManager = getSystemService(MediaProjectionManager::class.java)
        val projection = try {
            projectionManager.getMediaProjection(resultCode, resultData)
        } catch (e: Exception) {
            RecorderBus.emitEvent(RecorderEvent.Error(e.message ?: "Failed to initialize MediaProjection."))
            cleanupOnFailure()
            return
        }

        if (projection == null) {
            RecorderBus.emitEvent(RecorderEvent.Error("Unable to acquire MediaProjection session."))
            cleanupOnFailure()
            return
        }

        mediaProjection = projection
        projection.registerCallback(projectionCallback, Handler(Looper.getMainLooper()))

        activeTitle = FormatUtils.defaultRecordingFilename()
        val outFile = File(cacheDir, "rec_${System.currentTimeMillis()}.mp4")
        tempFile = outFile

        try {
            val useInternalAudioPipeline = Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q &&
                (captureAudio == AudioSourceOption.INTERNAL || captureAudio == AudioSourceOption.MIC_AND_INTERNAL)

            if (useInternalAudioPipeline) {
                val startedInternal = tryStartInternalPipeline(
                    projection = projection,
                    outFile = outFile,
                    width = width,
                    height = height,
                    dpi = dpi,
                    fps = captureFps,
                    bitrateBps = bitrateBps,
                    includeMic = captureAudio == AudioSourceOption.MIC_AND_INTERNAL,
                )
                if (!startedInternal) {
                    val fallbackAudio = if (captureAudio == AudioSourceOption.MIC_AND_INTERNAL) {
                        AudioSourceOption.MICROPHONE
                    } else {
                        AudioSourceOption.NONE
                    }
                    captureAudio = fallbackAudio
                    RecorderBus.emitEvent(
                        RecorderEvent.Notice("Internal audio unavailable on this device; recording with ${fallbackAudio.label}.")
                    )
                    startMediaRecorderPipeline(
                        projection = projection,
                        outFile = outFile,
                        width = width,
                        height = height,
                        dpi = dpi,
                        fps = captureFps,
                        bitrateBps = bitrateBps,
                        useMic = fallbackAudio == AudioSourceOption.MICROPHONE,
                    )
                }
            } else {
                startMediaRecorderPipeline(
                    projection = projection,
                    outFile = outFile,
                    width = width,
                    height = height,
                    dpi = dpi,
                    fps = captureFps,
                    bitrateBps = bitrateBps,
                    useMic = captureAudio == AudioSourceOption.MICROPHONE,
                )
            }

            isPaused = false
            isStopping = false
            accumulatedElapsedMs = 0L
            segmentStartElapsed = SystemClock.elapsedRealtime()
            val showFloatingTimer = intent.getBooleanExtra(EXTRA_FLOATING_TIMER, true)
            if (showFloatingTimer && FloatingTimerOverlay.canDrawOverlay(this)) {
                val overlay = FloatingTimerOverlay(this)
                val shown = overlay.show(
                    onTogglePause = { if (isPaused) handleResume() else handlePause() },
                    onStop = { stopAndFinalizeRecording() },
                )
                if (shown) {
                    floatingOverlay = overlay
                }
            }
            startTimerLoop()
            updateNotification(isPaused = false)
        } catch (e: Exception) {
            RecorderBus.emitEvent(RecorderEvent.Error("Recorder error: ${e.localizedMessage ?: "Failed to start"}"))
            cleanupOnFailure()
        }
    }

    private fun tryStartInternalPipeline(
        projection: MediaProjection,
        outFile: File,
        width: Int,
        height: Int,
        dpi: Int,
        fps: Int,
        bitrateBps: Int,
        includeMic: Boolean,
    ): Boolean {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.Q) return false
        return try {
            val muxerEngine = InternalAudioCaptureMuxer(
                outputFile = outFile,
                width = width,
                height = height,
                fps = fps,
                bitrateBps = bitrateBps,
                captureMic = includeMic,
                mediaProjection = projection,
            )
            val surface = muxerEngine.prepare()
            virtualDisplay = projection.createVirtualDisplay(
                "FrameFlowCapture",
                width,
                height,
                dpi,
                DisplayManager.VIRTUAL_DISPLAY_FLAG_AUTO_MIRROR,
                surface,
                null,
                null,
            )
            muxerEngine.start()
            internalMuxer = muxerEngine
            true
        } catch (_: Throwable) {
            runCatching { virtualDisplay?.release() }
            virtualDisplay = null
            runCatching { internalMuxer?.stopAndRelease() }
            internalMuxer = null
            if (outFile.exists()) outFile.delete()
            false
        }
    }

    private fun startMediaRecorderPipeline(
        projection: MediaProjection,
        outFile: File,
        width: Int,
        height: Int,
        dpi: Int,
        fps: Int,
        bitrateBps: Int,
        useMic: Boolean,
    ) {
        val recorder = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            MediaRecorder(this)
        } else {
            @Suppress("DEPRECATION")
            MediaRecorder()
        }

        recorder.apply {
            if (useMic) {
                setAudioSource(MediaRecorder.AudioSource.MIC)
            }
            setVideoSource(MediaRecorder.VideoSource.SURFACE)
            setOutputFormat(MediaRecorder.OutputFormat.MPEG_4)
            setOutputFile(outFile.absolutePath)
            setVideoSize(width, height)
            setVideoEncoder(MediaRecorder.VideoEncoder.H264)
            setVideoEncodingBitRate(bitrateBps)
            setVideoFrameRate(fps)
            if (useMic) {
                setAudioEncoder(MediaRecorder.AudioEncoder.AAC)
                setAudioEncodingBitRate(128_000)
                setAudioSamplingRate(44_100)
            }
            prepare()
        }

        mediaRecorder = recorder
        virtualDisplay = projection.createVirtualDisplay(
            "FrameFlowCapture",
            width,
            height,
            dpi,
            DisplayManager.VIRTUAL_DISPLAY_FLAG_AUTO_MIRROR,
            recorder.surface,
            null,
            null,
        )
        recorder.start()
    }

    private fun handlePause() {
        if (isPaused || isStopping) return
        try {
            mediaRecorder?.pause()
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                internalMuxer?.pause()
            }
            accumulatedElapsedMs += (SystemClock.elapsedRealtime() - segmentStartElapsed).coerceAtLeast(0L)
            isPaused = true
            publishRecordingState()
            updateNotification(isPaused = true)
        } catch (_: Exception) {
            // Ignore if recorder doesn't support pause in current state
        }
    }

    private fun handleResume() {
        if (!isPaused || isStopping) return
        try {
            mediaRecorder?.resume()
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                internalMuxer?.resume()
            }
            segmentStartElapsed = SystemClock.elapsedRealtime()
            isPaused = false
            publishRecordingState()
            updateNotification(isPaused = false)
        } catch (_: Exception) {
            // Ignore
        }
    }

    private fun stopAndFinalizeRecording() {
        if (isStopping) return
        isStopping = true
        timerJob?.cancel()
        timerJob = null
        floatingOverlay?.dismiss()
        floatingOverlay = null

        val finalDurationMs = if (isPaused) {
            accumulatedElapsedMs
        } else {
            accumulatedElapsedMs + (SystemClock.elapsedRealtime() - segmentStartElapsed).coerceAtLeast(0L)
        }

        RecorderBus.updateState(RecorderServiceState.Saving)

        serviceScope.launch {
            kotlinx.coroutines.withContext(Dispatchers.IO) {
                runCatching { virtualDisplay?.release() }
                virtualDisplay = null

                mediaRecorder?.let { rec ->
                    runCatching { rec.stop() }
                    runCatching { rec.reset() }
                    runCatching { rec.release() }
                }
                mediaRecorder = null

                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                    internalMuxer?.let { mux ->
                        runCatching { mux.stopAndRelease() }
                    }
                    internalMuxer = null
                }

                mediaProjection?.let { proj ->
                    runCatching { proj.unregisterCallback(projectionCallback) }
                    runCatching { proj.stop() }
                }
                mediaProjection = null
            }

            val file = tempFile
            tempFile = null
            if (file != null && file.exists() && file.length() > 0L) {
                val saveResult = repository.saveTempMp4ToStorage(
                    tempFile = file,
                    fileName = activeTitle,
                    width = captureWidth,
                    height = captureHeight,
                    durationMs = finalDurationMs,
                )
                saveResult.onSuccess { uri ->
                    RecorderBus.emitEvent(RecorderEvent.Saved(uri = uri, title = activeTitle))
                }.onFailure { err ->
                    RecorderBus.emitEvent(RecorderEvent.Error(err.message ?: "Could not export MP4 to storage."))
                }
            } else {
                RecorderBus.emitEvent(RecorderEvent.Error("Recording was too short or empty."))
            }

            RecorderBus.updateState(RecorderServiceState.Idle)
            ServiceCompat.stopForeground(this@ScreenRecordService, ServiceCompat.STOP_FOREGROUND_REMOVE)
            stopSelf()
        }
    }

    private fun cleanupOnFailure() {
        timerJob?.cancel()
        floatingOverlay?.dismiss()
        floatingOverlay = null
        runCatching { virtualDisplay?.release() }
        virtualDisplay = null
        runCatching { mediaRecorder?.release() }
        mediaRecorder = null
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            runCatching { internalMuxer?.stopAndRelease() }
            internalMuxer = null
        }
        runCatching {
            mediaProjection?.unregisterCallback(projectionCallback)
            mediaProjection?.stop()
        }
        mediaProjection = null
        tempFile?.delete()
        tempFile = null
        RecorderBus.updateState(RecorderServiceState.Idle)
        ServiceCompat.stopForeground(this, ServiceCompat.STOP_FOREGROUND_REMOVE)
        stopSelf()
    }

    private fun startTimerLoop() {
        timerJob?.cancel()
        timerJob = serviceScope.launch {
            while (isActive && !isStopping) {
                publishRecordingState()
                delay(250L)
            }
        }
    }

    private fun publishRecordingState() {
        val elapsed = if (isPaused) {
            accumulatedElapsedMs
        } else {
            accumulatedElapsedMs + (SystemClock.elapsedRealtime() - segmentStartElapsed).coerceAtLeast(0L)
        }
        val overlayActive = floatingOverlay?.isShowing == true
        floatingOverlay?.update(elapsedMs = elapsed, isPaused = isPaused)
        RecorderBus.updateState(
            RecorderServiceState.Recording(
                elapsedMs = elapsed,
                isPaused = isPaused,
                width = captureWidth,
                height = captureHeight,
                fps = captureFps,
                audioSource = captureAudio,
                hasSystemOverlay = overlayActive,
            )
        )
    }

    private fun computeCaptureDimensions(
        preset: ResolutionPreset,
        orientation: OrientationOption,
    ): Triple<Int, Int, Int> {
        val windowManager = getSystemService(WindowManager::class.java)
        val rawWidth: Int
        val rawHeight: Int
        val dpi = resources.displayMetrics.densityDpi

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            val bounds = windowManager.maximumWindowMetrics.bounds
            rawWidth = bounds.width()
            rawHeight = bounds.height()
        } else {
            val metrics = DisplayMetrics()
            @Suppress("DEPRECATION")
            windowManager.defaultDisplay.getRealMetrics(metrics)
            rawWidth = metrics.widthPixels
            rawHeight = metrics.heightPixels
        }

        val orientedWidth: Int
        val orientedHeight: Int
        when (orientation) {
            OrientationOption.AUTO -> {
                orientedWidth = rawWidth
                orientedHeight = rawHeight
            }
            OrientationOption.PORTRAIT -> {
                orientedWidth = minOf(rawWidth, rawHeight)
                orientedHeight = maxOf(rawWidth, rawHeight)
            }
            OrientationOption.LANDSCAPE -> {
                orientedWidth = maxOf(rawWidth, rawHeight)
                orientedHeight = minOf(rawWidth, rawHeight)
            }
        }

        val targetShort = preset.maxShortSide
        val currentShort = minOf(orientedWidth, orientedHeight)
        val scale = if (targetShort > 0 && currentShort > targetShort) {
            targetShort.toFloat() / currentShort.toFloat()
        } else {
            1f
        }

        // H.264 encoders require even dimensions
        val finalWidth = ((orientedWidth * scale).toInt() and 1.inv()).coerceAtLeast(360)
        val finalHeight = ((orientedHeight * scale).toInt() and 1.inv()).coerceAtLeast(360)
        return Triple(finalWidth, finalHeight, dpi)
    }

    private fun ensureNotificationChannel() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val manager = getSystemService(NotificationManager::class.java)
            val channel = NotificationChannel(
                CHANNEL_ID,
                getString(R.string.notification_channel_name),
                NotificationManager.IMPORTANCE_LOW,
            ).apply {
                description = getString(R.string.notification_channel_desc)
                setShowBadge(false)
            }
            manager.createNotificationChannel(channel)
        }
    }

    private fun startForegroundCompat(isPaused: Boolean) {
        val notification = buildNotification(isPaused)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            ServiceCompat.startForeground(
                this,
                NOTIFICATION_ID,
                notification,
                ServiceInfo.FOREGROUND_SERVICE_TYPE_MEDIA_PROJECTION,
            )
        } else {
            startForeground(NOTIFICATION_ID, notification)
        }
    }

    private fun updateNotification(isPaused: Boolean) {
        val manager = getSystemService(NotificationManager::class.java)
        manager.notify(NOTIFICATION_ID, buildNotification(isPaused))
    }

    private fun buildNotification(isPaused: Boolean): Notification {
        val openAppIntent = PendingIntent.getActivity(
            this,
            0,
            Intent(this, MainActivity::class.java).apply {
                flags = Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP
            },
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )

        val toggleIntent = PendingIntent.getService(
            this,
            1,
            Intent(this, ScreenRecordService::class.java).apply {
                action = if (isPaused) ACTION_RESUME else ACTION_PAUSE
            },
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )

        val stopIntent = PendingIntent.getService(
            this,
            2,
            Intent(this, ScreenRecordService::class.java).apply {
                action = ACTION_STOP
            },
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )

        val title = if (isPaused) {
            getString(R.string.notification_title_paused)
        } else {
            getString(R.string.notification_title_recording)
        }
        val toggleLabel = if (isPaused) {
            getString(R.string.action_resume)
        } else {
            getString(R.string.action_pause)
        }

        return NotificationCompat.Builder(this, CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_stat_record)
            .setContentTitle(title)
            .setContentText("${captureWidth}×${captureHeight} • ${captureFps} fps • MP4")
            .setOngoing(true)
            .setOnlyAlertOnce(true)
            .setUsesChronometer(!isPaused)
            .setContentIntent(openAppIntent)
            .addAction(0, toggleLabel, toggleIntent)
            .addAction(0, getString(R.string.action_stop), stopIntent)
            .setPriority(NotificationCompat.PRIORITY_LOW)
            .build()
    }

    override fun onDestroy() {
        floatingOverlay?.dismiss()
        floatingOverlay = null
        serviceScope.cancel()
        super.onDestroy()
    }
}
