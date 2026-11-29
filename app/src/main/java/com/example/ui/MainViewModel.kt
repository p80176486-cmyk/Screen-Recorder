package com.example.ui

import android.app.Application
import android.content.Intent
import android.content.IntentSender
import android.net.Uri
import androidx.compose.ui.graphics.ImageBitmap
import androidx.core.content.ContextCompat
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.AudioSourceOption
import com.example.data.BitrateOption
import com.example.data.CountdownOption
import com.example.data.DeleteOutcome
import com.example.data.FrameRateOption
import com.example.data.OrientationOption
import com.example.data.RecorderBus
import com.example.data.RecorderEvent
import com.example.data.RecorderServiceState
import com.example.data.RecorderSettings
import com.example.data.RecordingItem
import com.example.data.RecordingSortOrder
import com.example.data.RecordingsRepository
import com.example.data.ResolutionPreset
import com.example.data.SettingsRepository
import com.example.data.StorageStats
import com.example.recorder.ScreenRecordService
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

class MainViewModel(application: Application) : AndroidViewModel(application) {

    private val settingsRepo = SettingsRepository(application)
    private val recordingsRepo = RecordingsRepository(application)

    val settings: StateFlow<RecorderSettings> = settingsRepo.settingsFlow.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = RecorderSettings(),
    )

    val serviceState: StateFlow<RecorderServiceState> = RecorderBus.serviceState

    private val _allRecordings = MutableStateFlow<List<RecordingItem>>(emptyList())
    private val _searchQuery = MutableStateFlow("")
    val searchQuery: StateFlow<String> = _searchQuery.asStateFlow()

    private val _sortOrder = MutableStateFlow(RecordingSortOrder.NEWEST)
    val sortOrder: StateFlow<RecordingSortOrder> = _sortOrder.asStateFlow()

    val filteredRecordings: StateFlow<List<RecordingItem>> = combine(
        _allRecordings,
        _searchQuery,
        _sortOrder,
    ) { items, query, sort ->
        val filtered = if (query.isBlank()) {
            items
        } else {
            items.filter { it.displayName.contains(query.trim(), ignoreCase = true) }
        }
        when (sort) {
            RecordingSortOrder.NEWEST -> filtered.sortedByDescending { it.dateAddedSeconds }
            RecordingSortOrder.LARGEST -> filtered.sortedByDescending { it.sizeBytes }
            RecordingSortOrder.LONGEST -> filtered.sortedByDescending { it.durationMs }
        }
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = emptyList(),
    )

    private val _isLoadingLibrary = MutableStateFlow(true)
    val isLoadingLibrary: StateFlow<Boolean> = _isLoadingLibrary.asStateFlow()

    private val _storageStats = MutableStateFlow(recordingsRepo.getStorageStats())
    val storageStats: StateFlow<StorageStats> = _storageStats.asStateFlow()

    private val _countdownSecondsLeft = MutableStateFlow<Int?>(null)
    val countdownSecondsLeft: StateFlow<Int?> = _countdownSecondsLeft.asStateFlow()

    private val _isExporting = MutableStateFlow(false)
    val isExporting: StateFlow<Boolean> = _isExporting.asStateFlow()

    private val _pendingDeleteSender = MutableStateFlow<IntentSender?>(null)
    val pendingDeleteSender: StateFlow<IntentSender?> = _pendingDeleteSender.asStateFlow()

    private val _isProBoostUnlocked = MutableStateFlow(false)
    val isProBoostUnlocked: StateFlow<Boolean> = _isProBoostUnlocked.asStateFlow()

    private val _exportCompletedEvents = MutableSharedFlow<Unit>(extraBufferCapacity = 4)
    val exportCompletedEvents = _exportCompletedEvents.asSharedFlow()

    private val _uiMessages = MutableSharedFlow<String>(extraBufferCapacity = 8)
    val uiMessages = _uiMessages.asSharedFlow()

    private val _projectionLaunchTrigger = MutableSharedFlow<Unit>(extraBufferCapacity = 4)
    val projectionLaunchTrigger = _projectionLaunchTrigger.asSharedFlow()

    private var countdownJob: Job? = null

    init {
        refreshLibrary()
        viewModelScope.launch {
            RecorderBus.events.collect { event ->
                when (event) {
                    is RecorderEvent.Saved -> {
                        refreshLibrary()
                        _uiMessages.tryEmit("Saved ${event.title} to Movies/ScreenRecorder")
                        _exportCompletedEvents.tryEmit(Unit)
                    }
                    is RecorderEvent.Notice -> {
                        _uiMessages.tryEmit(event.message)
                    }
                    is RecorderEvent.Error -> {
                        _uiMessages.tryEmit(event.message)
                    }
                }
            }
        }
    }

    fun refreshLibrary() {
        viewModelScope.launch {
            _isLoadingLibrary.value = true
            _allRecordings.value = recordingsRepo.loadRecordings()
            _storageStats.value = recordingsRepo.getStorageStats()
            _isLoadingLibrary.value = false
        }
    }

    fun updateSearchQuery(query: String) {
        _searchQuery.value = query
    }

    fun updateSortOrder(order: RecordingSortOrder) {
        _sortOrder.value = order
    }

    fun requestStartRecording() {
        if (serviceState.value != RecorderServiceState.Idle || countdownJob != null) return
        _projectionLaunchTrigger.tryEmit(Unit)
    }

    fun onProjectionPermissionGranted(resultCode: Int, resultData: Intent) {
        val currentSettings = settings.value
        val delaySecs = currentSettings.countdown.seconds
        if (delaySecs <= 0) {
            launchRecordService(resultCode, resultData, currentSettings)
        } else {
            countdownJob?.cancel()
            countdownJob = viewModelScope.launch {
                for (sec in delaySecs downTo 1) {
                    _countdownSecondsLeft.value = sec
                    delay(1_000L)
                }
                _countdownSecondsLeft.value = null
                countdownJob = null
                launchRecordService(resultCode, resultData, currentSettings)
            }
        }
    }

    fun cancelCountdown() {
        countdownJob?.cancel()
        countdownJob = null
        _countdownSecondsLeft.value = null
    }

    private fun launchRecordService(
        resultCode: Int,
        resultData: Intent,
        currentSettings: RecorderSettings,
    ) {
        val app = getApplication<Application>()
        val intent = ScreenRecordService.createStartIntent(
            context = app,
            resultCode = resultCode,
            resultData = resultData,
            resolution = currentSettings.resolution,
            fps = currentSettings.frameRate.fps,
            bitrateBps = currentSettings.bitrate.bps,
            audioSource = currentSettings.audioSource,
            orientation = currentSettings.orientation,
            floatingTimerEnabled = currentSettings.floatingTimerEnabled,
        )
        ContextCompat.startForegroundService(app, intent)
    }

    fun pauseRecording() {
        val app = getApplication<Application>()
        app.startService(
            Intent(app, ScreenRecordService::class.java).apply {
                action = ScreenRecordService.ACTION_PAUSE
            }
        )
    }

    fun resumeRecording() {
        val app = getApplication<Application>()
        app.startService(
            Intent(app, ScreenRecordService::class.java).apply {
                action = ScreenRecordService.ACTION_RESUME
            }
        )
    }

    fun stopRecording() {
        val app = getApplication<Application>()
        app.startService(
            Intent(app, ScreenRecordService::class.java).apply {
                action = ScreenRecordService.ACTION_STOP
            }
        )
    }

    suspend fun loadThumbnail(uri: Uri): ImageBitmap? = recordingsRepo.loadThumbnail(uri)

    suspend fun loadTimelineFrames(uri: Uri): List<ImageBitmap> =
        recordingsRepo.extractTimelineFrames(uri, frameCount = 8)

    fun saveTrimmedToLibrary(
        item: RecordingItem,
        fileName: String,
        startMs: Long,
        endMs: Long,
    ) {
        viewModelScope.launch {
            _isExporting.value = true
            recordingsRepo.saveTrimmedCopyToLibrary(item, fileName, startMs, endMs)
                .onSuccess {
                    refreshLibrary()
                    _uiMessages.tryEmit("Saved trimmed clip to Movies/ScreenRecorder")
                    _exportCompletedEvents.tryEmit(Unit)
                }
                .onFailure { err ->
                    _uiMessages.tryEmit("Trim failed: ${err.message ?: "Unknown error"}")
                }
            _isExporting.value = false
        }
    }

    fun exportToCustomUri(
        item: RecordingItem,
        destUri: Uri,
        trimStartMs: Long? = null,
        trimEndMs: Long? = null,
    ) {
        viewModelScope.launch {
            _isExporting.value = true
            recordingsRepo.exportMp4ToUri(item.uri, destUri, trimStartMs, trimEndMs)
                .onSuccess {
                    _uiMessages.tryEmit("Exported HD MP4 successfully")
                    _exportCompletedEvents.tryEmit(Unit)
                }
                .onFailure { err ->
                    _uiMessages.tryEmit("Export failed: ${err.message ?: "Unknown error"}")
                }
            _isExporting.value = false
        }
    }

    fun exportToDownloads(
        item: RecordingItem,
        trimStartMs: Long? = null,
        trimEndMs: Long? = null,
    ) {
        viewModelScope.launch {
            _isExporting.value = true
            val baseName = item.displayName.removeSuffix(".mp4")
            val exportName = if (trimStartMs != null && trimEndMs != null) {
                "${baseName}_HD_clip.mp4"
            } else {
                "${baseName}_HD.mp4"
            }
            recordingsRepo.exportCopyToDownloads(item.uri, exportName, trimStartMs, trimEndMs)
                .onSuccess {
                    _uiMessages.tryEmit("Exported $exportName to Downloads/ScreenRecorder")
                    _exportCompletedEvents.tryEmit(Unit)
                }
                .onFailure { err ->
                    _uiMessages.tryEmit("Export failed: ${err.message ?: "Unknown error"}")
                }
            _isExporting.value = false
        }
    }

    fun unlockProBoost() {
        _isProBoostUnlocked.value = true
        setBitrate(BitrateOption.ULTRA_20)
        _uiMessages.tryEmit("20 Mbps Studio HD & ad-free exports unlocked!")
    }

    fun renameRecording(item: RecordingItem, newTitle: String) {
        viewModelScope.launch {
            recordingsRepo.renameRecording(item, newTitle)
                .onSuccess {
                    refreshLibrary()
                    _uiMessages.tryEmit("Recording renamed")
                }
                .onFailure { err ->
                    _uiMessages.tryEmit(err.message ?: "Could not rename file")
                }
        }
    }

    fun deleteRecording(item: RecordingItem) {
        viewModelScope.launch {
            when (val outcome = recordingsRepo.deleteRecording(item)) {
                DeleteOutcome.Deleted -> {
                    refreshLibrary()
                    _uiMessages.tryEmit("Deleted ${item.displayName}")
                }
                is DeleteOutcome.NeedsUserConfirmation -> {
                    _pendingDeleteSender.value = outcome.intentSender
                }
                is DeleteOutcome.Failed -> {
                    _uiMessages.tryEmit(outcome.message)
                }
            }
        }
    }

    fun deleteMultipleRecordings(items: List<RecordingItem>) {
        if (items.isEmpty()) return
        viewModelScope.launch {
            when (val outcome = recordingsRepo.deleteRecordings(items)) {
                DeleteOutcome.Deleted -> {
                    refreshLibrary()
                    _uiMessages.tryEmit("Deleted ${items.size} recording(s)")
                }
                is DeleteOutcome.NeedsUserConfirmation -> {
                    _pendingDeleteSender.value = outcome.intentSender
                }
                is DeleteOutcome.Failed -> {
                    _uiMessages.tryEmit(outcome.message)
                }
            }
        }
    }

    fun consumePendingDeleteSender() {
        _pendingDeleteSender.value = null
    }

    fun setResolution(preset: ResolutionPreset) = viewModelScope.launch {
        settingsRepo.setResolution(preset)
    }

    fun setFrameRate(fps: FrameRateOption) = viewModelScope.launch {
        settingsRepo.setFrameRate(fps)
    }

    fun setBitrate(bitrate: BitrateOption) = viewModelScope.launch {
        settingsRepo.setBitrate(bitrate)
    }

    fun setAudioSource(audio: AudioSourceOption) = viewModelScope.launch {
        settingsRepo.setAudioSource(audio)
    }

    fun setCountdown(countdown: CountdownOption) = viewModelScope.launch {
        settingsRepo.setCountdown(countdown)
    }

    fun setOrientation(orientation: OrientationOption) = viewModelScope.launch {
        settingsRepo.setOrientation(orientation)
    }

    fun setMinimizeOnStart(minimize: Boolean) = viewModelScope.launch {
        settingsRepo.setMinimizeOnStart(minimize)
    }

    fun setFloatingTimerEnabled(enabled: Boolean) = viewModelScope.launch {
        settingsRepo.setFloatingTimerEnabled(enabled)
    }

    fun notifyMessage(msg: String) {
        _uiMessages.tryEmit(msg)
    }
}
