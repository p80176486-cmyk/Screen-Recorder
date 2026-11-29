package com.example.data

import android.content.IntentSender
import android.net.Uri
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow

data class RecordingItem(
    val id: Long,
    val uri: Uri,
    val displayName: String,
    val durationMs: Long,
    val sizeBytes: Long,
    val width: Int,
    val height: Int,
    val dateAddedSeconds: Long,
    val relativePath: String,
    val isMediaStoreOwned: Boolean,
)

data class StorageStats(
    val availableBytes: Long,
    val totalBytes: Long,
) {
    val usedFraction: Float
        get() = if (totalBytes > 0L) {
            ((totalBytes - availableBytes).toDouble() / totalBytes.toDouble()).toFloat().coerceIn(0f, 1f)
        } else {
            0f
        }
}

sealed interface RecorderServiceState {
    data object Idle : RecorderServiceState
    data class Recording(
        val elapsedMs: Long,
        val isPaused: Boolean,
        val width: Int,
        val height: Int,
        val fps: Int,
        val audioSource: AudioSourceOption,
        val hasSystemOverlay: Boolean = false,
    ) : RecorderServiceState
    data object Saving : RecorderServiceState
}

sealed interface RecorderEvent {
    data class Saved(val uri: Uri?, val title: String) : RecorderEvent
    data class Notice(val message: String) : RecorderEvent
    data class Error(val message: String) : RecorderEvent
}

sealed interface DeleteOutcome {
    data object Deleted : DeleteOutcome
    data class NeedsUserConfirmation(val intentSender: IntentSender) : DeleteOutcome
    data class Failed(val message: String) : DeleteOutcome
}

enum class RecordingSortOrder(val label: String) {
    NEWEST("Newest"),
    LARGEST("Largest"),
    LONGEST("Longest"),
}

object RecorderBus {
    private val _serviceState = MutableStateFlow<RecorderServiceState>(RecorderServiceState.Idle)
    val serviceState = _serviceState.asStateFlow()

    private val _events = MutableSharedFlow<RecorderEvent>(extraBufferCapacity = 8)
    val events = _events.asSharedFlow()

    fun updateState(state: RecorderServiceState) {
        _serviceState.value = state
    }

    fun emitEvent(event: RecorderEvent) {
        _events.tryEmit(event)
    }
}
