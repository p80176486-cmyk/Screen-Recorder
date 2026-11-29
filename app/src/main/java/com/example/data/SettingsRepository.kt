package com.example.data

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.map
import java.io.IOException

private val Context.recorderDataStore: DataStore<Preferences> by preferencesDataStore(
    name = "frameflow_settings"
)

class SettingsRepository(private val context: Context) {

    private object Keys {
        val RESOLUTION = stringPreferencesKey("resolution")
        val FRAME_RATE = stringPreferencesKey("frame_rate")
        val BITRATE = stringPreferencesKey("bitrate")
        val AUDIO_SOURCE = stringPreferencesKey("audio_source")
        val COUNTDOWN = stringPreferencesKey("countdown")
        val ORIENTATION = stringPreferencesKey("orientation")
        val MINIMIZE_ON_START = booleanPreferencesKey("minimize_on_start")
        val FLOATING_TIMER_ENABLED = booleanPreferencesKey("floating_timer_enabled")
    }

    val settingsFlow: Flow<RecorderSettings> = context.recorderDataStore.data
        .catch { exception ->
            if (exception is IOException) {
                emit(androidx.datastore.preferences.core.emptyPreferences())
            } else {
                throw exception
            }
        }
        .map { prefs ->
            RecorderSettings(
                resolution = prefs[Keys.RESOLUTION]?.let { name ->
                    ResolutionPreset.entries.firstOrNull { it.name == name }
                } ?: ResolutionPreset.FHD_1080,
                frameRate = prefs[Keys.FRAME_RATE]?.let { name ->
                    FrameRateOption.entries.firstOrNull { it.name == name }
                } ?: FrameRateOption.FPS_60,
                bitrate = prefs[Keys.BITRATE]?.let { name ->
                    BitrateOption.entries.firstOrNull { it.name == name }
                } ?: BitrateOption.HIGH_12,
                audioSource = prefs[Keys.AUDIO_SOURCE]?.let { name ->
                    AudioSourceOption.entries.firstOrNull { it.name == name }
                } ?: AudioSourceOption.MICROPHONE,
                countdown = prefs[Keys.COUNTDOWN]?.let { name ->
                    CountdownOption.entries.firstOrNull { it.name == name }
                } ?: CountdownOption.SEC_3,
                orientation = prefs[Keys.ORIENTATION]?.let { name ->
                    OrientationOption.entries.firstOrNull { it.name == name }
                } ?: OrientationOption.AUTO,
                minimizeOnStart = prefs[Keys.MINIMIZE_ON_START] ?: false,
                floatingTimerEnabled = prefs[Keys.FLOATING_TIMER_ENABLED] ?: true,
            )
        }

    suspend fun setResolution(resolution: ResolutionPreset) {
        context.recorderDataStore.edit { it[Keys.RESOLUTION] = resolution.name }
    }

    suspend fun setFrameRate(frameRate: FrameRateOption) {
        context.recorderDataStore.edit { it[Keys.FRAME_RATE] = frameRate.name }
    }

    suspend fun setBitrate(bitrate: BitrateOption) {
        context.recorderDataStore.edit { it[Keys.BITRATE] = bitrate.name }
    }

    suspend fun setAudioSource(audioSource: AudioSourceOption) {
        context.recorderDataStore.edit { it[Keys.AUDIO_SOURCE] = audioSource.name }
    }

    suspend fun setCountdown(countdown: CountdownOption) {
        context.recorderDataStore.edit { it[Keys.COUNTDOWN] = countdown.name }
    }

    suspend fun setOrientation(orientation: OrientationOption) {
        context.recorderDataStore.edit { it[Keys.ORIENTATION] = orientation.name }
    }

    suspend fun setMinimizeOnStart(minimize: Boolean) {
        context.recorderDataStore.edit { it[Keys.MINIMIZE_ON_START] = minimize }
    }

    suspend fun setFloatingTimerEnabled(enabled: Boolean) {
        context.recorderDataStore.edit { it[Keys.FLOATING_TIMER_ENABLED] = enabled }
    }
}
