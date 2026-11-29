package com.example.recorder

import android.annotation.SuppressLint
import android.media.AudioAttributes
import android.media.AudioFormat
import android.media.AudioPlaybackCaptureConfiguration
import android.media.AudioRecord
import android.media.MediaCodec
import android.media.MediaCodecInfo
import android.media.MediaFormat
import android.media.MediaMuxer
import android.media.MediaRecorder
import android.media.projection.MediaProjection
import android.os.Build
import android.view.Surface
import androidx.annotation.RequiresApi
import java.io.File
import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.util.concurrent.atomic.AtomicBoolean
import kotlin.concurrent.thread

@RequiresApi(Build.VERSION_CODES.Q)
class InternalAudioCaptureMuxer(
    private val outputFile: File,
    private val width: Int,
    private val height: Int,
    private val fps: Int,
    private val bitrateBps: Int,
    private val captureMic: Boolean,
    private val mediaProjection: MediaProjection,
) {
    private var videoEncoder: MediaCodec? = null
    private var audioEncoder: MediaCodec? = null
    private var muxer: MediaMuxer? = null
    private var inputSurface: Surface? = null

    private var internalAudioRecord: AudioRecord? = null
    private var micAudioRecord: AudioRecord? = null

    private val isRunning = AtomicBoolean(false)
    private val isPaused = AtomicBoolean(false)
    private val muxerLock = Any()

    @Volatile private var videoTrackIndex = -1
    @Volatile private var audioTrackIndex = -1
    @Volatile private var muxerStarted = false

    private var videoDrainThread: Thread? = null
    private var audioCaptureThread: Thread? = null
    private var audioDrainThread: Thread? = null

    @Volatile private var pauseStartNs = 0L
    @Volatile private var totalPausedNs = 0L
    @Volatile private var videoBasePtsUs = -1L
    @Volatile private var audioSamplesWritten = 0L

    companion object {
        private const val SAMPLE_RATE = 44100
        private const val CHANNEL_COUNT = 2
        private const val AUDIO_BITRATE = 128_000
    }

    @SuppressLint("MissingPermission")
    fun prepare(): Surface {
        val videoFormat = MediaFormat.createVideoFormat(MediaFormat.MIMETYPE_VIDEO_AVC, width, height).apply {
            setInteger(MediaFormat.KEY_COLOR_FORMAT, MediaCodecInfo.CodecCapabilities.COLOR_FormatSurface)
            setInteger(MediaFormat.KEY_BIT_RATE, bitrateBps)
            setInteger(MediaFormat.KEY_FRAME_RATE, fps)
            setInteger(MediaFormat.KEY_I_FRAME_INTERVAL, 1)
        }

        val vCodec = MediaCodec.createEncoderByType(MediaFormat.MIMETYPE_VIDEO_AVC).apply {
            configure(videoFormat, null, null, MediaCodec.CONFIGURE_FLAG_ENCODE)
        }
        val surface = vCodec.createInputSurface()
        videoEncoder = vCodec
        inputSurface = surface

        val audioFormat = MediaFormat.createAudioFormat(
            MediaFormat.MIMETYPE_AUDIO_AAC,
            SAMPLE_RATE,
            CHANNEL_COUNT,
        ).apply {
            setInteger(MediaFormat.KEY_AAC_PROFILE, MediaCodecInfo.CodecProfileLevel.AACObjectLC)
            setInteger(MediaFormat.KEY_BIT_RATE, AUDIO_BITRATE)
            setInteger(MediaFormat.KEY_MAX_INPUT_SIZE, 16384)
        }

        val aCodec = MediaCodec.createEncoderByType(MediaFormat.MIMETYPE_AUDIO_AAC).apply {
            configure(audioFormat, null, null, MediaCodec.CONFIGURE_FLAG_ENCODE)
        }
        audioEncoder = aCodec

        val minBuf = AudioRecord.getMinBufferSize(
            SAMPLE_RATE,
            AudioFormat.CHANNEL_IN_STEREO,
            AudioFormat.ENCODING_PCM_16BIT,
        ).coerceAtLeast(4096) * 2

        val playbackConfig = AudioPlaybackCaptureConfiguration.Builder(mediaProjection)
            .addMatchingUsage(AudioAttributes.USAGE_MEDIA)
            .addMatchingUsage(AudioAttributes.USAGE_GAME)
            .addMatchingUsage(AudioAttributes.USAGE_UNKNOWN)
            .build()

        val recordFormat = AudioFormat.Builder()
            .setEncoding(AudioFormat.ENCODING_PCM_16BIT)
            .setSampleRate(SAMPLE_RATE)
            .setChannelMask(AudioFormat.CHANNEL_IN_STEREO)
            .build()

        internalAudioRecord = AudioRecord.Builder()
            .setAudioFormat(recordFormat)
            .setBufferSizeInBytes(minBuf)
            .setAudioPlaybackCaptureConfig(playbackConfig)
            .build()

        if (captureMic) {
            val micBuf = AudioRecord.getMinBufferSize(
                SAMPLE_RATE,
                AudioFormat.CHANNEL_IN_MONO,
                AudioFormat.ENCODING_PCM_16BIT,
            ).coerceAtLeast(2048) * 2

            micAudioRecord = AudioRecord(
                MediaRecorder.AudioSource.MIC,
                SAMPLE_RATE,
                AudioFormat.CHANNEL_IN_MONO,
                AudioFormat.ENCODING_PCM_16BIT,
                micBuf,
            )
        }

        muxer = MediaMuxer(outputFile.absolutePath, MediaMuxer.OutputFormat.MUXER_OUTPUT_MPEG_4)
        return surface
    }

    fun start() {
        isRunning.set(true)
        isPaused.set(false)
        videoEncoder?.start()
        audioEncoder?.start()
        internalAudioRecord?.startRecording()
        micAudioRecord?.startRecording()

        videoDrainThread = thread(name = "FF-VideoDrain") { drainVideoEncoder() }
        audioCaptureThread = thread(name = "FF-AudioCapture") { pumpPcmToAudioEncoder() }
        audioDrainThread = thread(name = "FF-AudioDrain") { drainAudioEncoder() }
    }

    fun pause() {
        if (!isPaused.getAndSet(true)) {
            pauseStartNs = System.nanoTime()
        }
    }

    fun resume() {
        if (isPaused.getAndSet(false)) {
            if (pauseStartNs > 0L) {
                totalPausedNs += (System.nanoTime() - pauseStartNs).coerceAtLeast(0L)
                pauseStartNs = 0L
            }
        }
    }

    fun stopAndRelease() {
        if (!isRunning.getAndSet(false)) {
            releaseAll()
            return
        }
        runCatching { videoEncoder?.signalEndOfInputStream() }
        runCatching { internalAudioRecord?.stop() }
        runCatching { micAudioRecord?.stop() }

        runCatching { audioCaptureThread?.join(1500) }
        runCatching { videoDrainThread?.join(2000) }
        runCatching { audioDrainThread?.join(1500) }

        releaseAll()
    }

    private fun releaseAll() {
        synchronized(muxerLock) {
            if (muxerStarted) {
                runCatching { muxer?.stop() }
                muxerStarted = false
            }
            runCatching { muxer?.release() }
            muxer = null
        }
        runCatching { videoEncoder?.stop() }
        runCatching { videoEncoder?.release() }
        videoEncoder = null

        runCatching { audioEncoder?.stop() }
        runCatching { audioEncoder?.release() }
        audioEncoder = null

        runCatching { internalAudioRecord?.release() }
        internalAudioRecord = null
        runCatching { micAudioRecord?.release() }
        micAudioRecord = null

        runCatching { inputSurface?.release() }
        inputSurface = null
    }

    private fun maybeStartMuxer() {
        synchronized(muxerLock) {
            if (!muxerStarted && videoTrackIndex >= 0 && audioTrackIndex >= 0) {
                muxer?.start()
                muxerStarted = true
                (muxerLock as Object).notifyAll()
            }
        }
    }

    private fun waitForMuxerStart(): Boolean {
        synchronized(muxerLock) {
            val deadline = System.currentTimeMillis() + 2000L
            while (!muxerStarted && isRunning.get() && System.currentTimeMillis() < deadline) {
                runCatching { (muxerLock as Object).wait(200) }
            }
            return muxerStarted
        }
    }

    private fun drainVideoEncoder() {
        val codec = videoEncoder ?: return
        val info = MediaCodec.BufferInfo()
        while (true) {
            val outIndex = try {
                codec.dequeueOutputBuffer(info, 15_000L)
            } catch (_: Exception) {
                break
            }

            if (outIndex == MediaCodec.INFO_OUTPUT_FORMAT_CHANGED) {
                synchronized(muxerLock) {
                    if (videoTrackIndex < 0) {
                        videoTrackIndex = muxer?.addTrack(codec.outputFormat) ?: -1
                        maybeStartMuxer()
                    }
                }
            } else if (outIndex >= 0) {
                val buffer = codec.getOutputBuffer(outIndex)
                if (buffer != null && info.size > 0 && (info.flags and MediaCodec.BUFFER_FLAG_CODEC_CONFIG) == 0) {
                    if (!isPaused.get() && waitForMuxerStart()) {
                        val adjustedUs = (info.presentationTimeUs - (totalPausedNs / 1000L)).coerceAtLeast(0L)
                        if (videoBasePtsUs < 0L) videoBasePtsUs = adjustedUs
                        info.presentationTimeUs = (adjustedUs - videoBasePtsUs).coerceAtLeast(0L)
                        buffer.position(info.offset)
                        buffer.limit(info.offset + info.size)
                        synchronized(muxerLock) {
                            if (muxerStarted && videoTrackIndex >= 0) {
                                runCatching { muxer?.writeSampleData(videoTrackIndex, buffer, info) }
                            }
                        }
                    }
                }
                codec.releaseOutputBuffer(outIndex, false)
                if ((info.flags and MediaCodec.BUFFER_FLAG_END_OF_STREAM) != 0) break
            } else if (outIndex == MediaCodec.INFO_TRY_AGAIN_LATER && !isRunning.get()) {
                break
            }
        }
    }

    private fun pumpPcmToAudioEncoder() {
        val codec = audioEncoder ?: return
        val internal = internalAudioRecord ?: return
        val mic = micAudioRecord

        val framesPerChunk = 1024
        val stereoShorts = ShortArray(framesPerChunk * CHANNEL_COUNT)
        val micShorts = if (mic != null) ShortArray(framesPerChunk) else null
        val byteChunk = ByteArray(stereoShorts.size * 2)

        while (isRunning.get()) {
            val readStereo = internal.read(stereoShorts, 0, stereoShorts.size)
            val readMic = if (mic != null && micShorts != null) {
                mic.read(micShorts, 0, micShorts.size)
            } else {
                0
            }

            if (readStereo <= 0) continue
            if (isPaused.get()) continue

            if (micShorts != null && readMic > 0) {
                val frameCount = minOf(readStereo / 2, readMic)
                for (f in 0 until frameCount) {
                    val m = micShorts[f].toInt()
                    val l = (stereoShorts[f * 2].toInt() + m).coerceIn(Short.MIN_VALUE.toInt(), Short.MAX_VALUE.toInt())
                    val r = (stereoShorts[f * 2 + 1].toInt() + m).coerceIn(Short.MIN_VALUE.toInt(), Short.MAX_VALUE.toInt())
                    stereoShorts[f * 2] = l.toShort()
                    stereoShorts[f * 2 + 1] = r.toShort()
                }
            }

            ByteBuffer.wrap(byteChunk).order(ByteOrder.LITTLE_ENDIAN).asShortBuffer().put(stereoShorts, 0, readStereo)
            val validBytes = readStereo * 2

            val inIndex = try {
                codec.dequeueInputBuffer(10_000L)
            } catch (_: Exception) {
                break
            }
            if (inIndex >= 0) {
                val inBuf = codec.getInputBuffer(inIndex) ?: continue
                inBuf.clear()
                val copyLen = minOf(validBytes, inBuf.remaining())
                inBuf.put(byteChunk, 0, copyLen)
                val ptsUs = (audioSamplesWritten * 1_000_000L) / SAMPLE_RATE
                audioSamplesWritten += (copyLen / (CHANNEL_COUNT * 2))
                codec.queueInputBuffer(inIndex, 0, copyLen, ptsUs, 0)
            }
        }

        val eosIndex = runCatching { codec.dequeueInputBuffer(20_000L) }.getOrDefault(-1)
        if (eosIndex >= 0) {
            val ptsUs = (audioSamplesWritten * 1_000_000L) / SAMPLE_RATE
            runCatching {
                codec.queueInputBuffer(eosIndex, 0, 0, ptsUs, MediaCodec.BUFFER_FLAG_END_OF_STREAM)
            }
        }
    }

    private fun drainAudioEncoder() {
        val codec = audioEncoder ?: return
        val info = MediaCodec.BufferInfo()
        while (true) {
            val outIndex = try {
                codec.dequeueOutputBuffer(info, 15_000L)
            } catch (_: Exception) {
                break
            }
            if (outIndex == MediaCodec.INFO_OUTPUT_FORMAT_CHANGED) {
                synchronized(muxerLock) {
                    if (audioTrackIndex < 0) {
                        audioTrackIndex = muxer?.addTrack(codec.outputFormat) ?: -1
                        maybeStartMuxer()
                    }
                }
            } else if (outIndex >= 0) {
                val buffer = codec.getOutputBuffer(outIndex)
                if (buffer != null && info.size > 0 && (info.flags and MediaCodec.BUFFER_FLAG_CODEC_CONFIG) == 0) {
                    if (waitForMuxerStart()) {
                        buffer.position(info.offset)
                        buffer.limit(info.offset + info.size)
                        synchronized(muxerLock) {
                            if (muxerStarted && audioTrackIndex >= 0) {
                                runCatching { muxer?.writeSampleData(audioTrackIndex, buffer, info) }
                            }
                        }
                    }
                }
                codec.releaseOutputBuffer(outIndex, false)
                if ((info.flags and MediaCodec.BUFFER_FLAG_END_OF_STREAM) != 0) break
            } else if (outIndex == MediaCodec.INFO_TRY_AGAIN_LATER && !isRunning.get()) {
                break
            }
        }
    }
}
