package com.example.core

import android.content.Context
import android.media.MediaPlayer
import android.media.MediaRecorder
import android.os.Build
import android.util.Base64
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import java.io.File

data class VoiceRecordingState(
    val recording: Boolean = false,
    val elapsedMs: Long = 0L,
    val amplitude: Float = 0f
)

data class VoicePlaybackState(
    val messageId: String? = null,
    val playing: Boolean = false,
    val progress: Float = 0f,
    val currentMs: Long = 0L,
    val totalMs: Long = 0L
)

data class RecordedVoiceClip(
    val base64Audio: String,
    val durationMs: Long,
    val sizeBytes: Long
)

class VoiceRecorderManager(private val context: Context) {
    private var recorder: MediaRecorder? = null
    private var outputFile: File? = null
    private var recordingStartMs: Long = 0L
    private var meterJob: Job? = null

    private var player: MediaPlayer? = null
    private var playbackJob: Job? = null
    private var activeTempPlaybackFile: File? = null

    private val _recordingState = MutableStateFlow(VoiceRecordingState())
    val recordingState: StateFlow<VoiceRecordingState> = _recordingState.asStateFlow()

    private val _playbackState = MutableStateFlow(VoicePlaybackState())
    val playbackState: StateFlow<VoicePlaybackState> = _playbackState.asStateFlow()

    fun startRecording(scope: CoroutineScope, onMaxDurationReached: () -> Unit): Result<Unit> {
        return try {
            stopPlayback()
            cancelRecording()

            val file = File(context.cacheDir, "rock_voice_${System.currentTimeMillis()}.m4a")
            val mediaRecorder = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                MediaRecorder(context)
            } else {
                @Suppress("DEPRECATION")
                MediaRecorder()
            }

            mediaRecorder.apply {
                setAudioSource(MediaRecorder.AudioSource.MIC)
                setOutputFormat(MediaRecorder.OutputFormat.MPEG_4)
                setAudioEncoder(MediaRecorder.AudioEncoder.AAC)
                setAudioEncodingBitRate(32_000)
                setAudioSamplingRate(16_000)
                setOutputFile(file.absolutePath)
                setMaxDuration(60_000)
                prepare()
                start()
            }

            recorder = mediaRecorder
            outputFile = file
            recordingStartMs = System.currentTimeMillis()
            _recordingState.value = VoiceRecordingState(recording = true)

            meterJob = scope.launch(Dispatchers.Main) {
                while (_recordingState.value.recording) {
                    val elapsed = System.currentTimeMillis() - recordingStartMs
                    val amp = try {
                        (recorder?.maxAmplitude ?: 0) / 32767f
                    } catch (_: Exception) {
                        0f
                    }
                    _recordingState.value = VoiceRecordingState(
                        recording = true,
                        elapsedMs = elapsed,
                        amplitude = amp.coerceIn(0f, 1f)
                    )
                    if (elapsed >= 58_000L) {
                        onMaxDurationReached()
                        break
                    }
                    delay(100L)
                }
            }
            Result.success(Unit)
        } catch (e: Exception) {
            cancelRecording()
            Result.failure(e)
        }
    }

    fun stopRecordingAndEncode(): Result<RecordedVoiceClip> {
        meterJob?.cancel()
        meterJob = null
        val duration = (System.currentTimeMillis() - recordingStartMs).coerceAtLeast(300L)
        val file = outputFile
        return try {
            recorder?.apply {
                stop()
                release()
            }
            recorder = null
            _recordingState.value = VoiceRecordingState()

            if (file == null || !file.exists() || file.length() == 0L) {
                return Result.failure(IllegalStateException("Recording was empty."))
            }
            val bytes = file.readBytes()
            file.delete()
            outputFile = null

            if (bytes.size > MediaUtils.MAX_INLINE_ATTACHMENT_BYTES) {
                return Result.failure(IllegalArgumentException("Voice note exceeded 350 KB limit."))
            }
            val base64 = Base64.encodeToString(bytes, Base64.NO_WRAP)
            Result.success(
                RecordedVoiceClip(
                    base64Audio = base64,
                    durationMs = duration,
                    sizeBytes = bytes.size.toLong()
                )
            )
        } catch (e: Exception) {
            cancelRecording()
            Result.failure(e)
        }
    }

    fun cancelRecording() {
        meterJob?.cancel()
        meterJob = null
        try {
            recorder?.stop()
        } catch (_: Exception) {
        }
        try {
            recorder?.release()
        } catch (_: Exception) {
        }
        recorder = null
        outputFile?.delete()
        outputFile = null
        _recordingState.value = VoiceRecordingState()
    }

    fun togglePlayVoice(
        scope: CoroutineScope,
        messageId: String,
        base64Audio: String,
        fallbackDurationMs: Long
    ): Result<Unit> {
        if (base64Audio.isBlank()) {
            return Result.failure(IllegalStateException("Audio payload is unavailable."))
        }
        val current = _playbackState.value
        if (current.messageId == messageId && current.playing) {
            stopPlayback()
            return Result.success(Unit)
        }
        return try {
            stopPlayback()
            val bytes = Base64.decode(base64Audio, Base64.DEFAULT)
            val tempFile = File(context.cacheDir, "rock_play_${messageId.hashCode()}.m4a")
            tempFile.writeBytes(bytes)
            activeTempPlaybackFile = tempFile

            val mediaPlayer = MediaPlayer().apply {
                setDataSource(tempFile.absolutePath)
                prepare()
                start()
            }
            player = mediaPlayer
            val total = mediaPlayer.duration.toLong().takeIf { it > 0L } ?: fallbackDurationMs.coerceAtLeast(1000L)
            _playbackState.value = VoicePlaybackState(
                messageId = messageId,
                playing = true,
                progress = 0f,
                currentMs = 0L,
                totalMs = total
            )

            mediaPlayer.setOnCompletionListener {
                stopPlayback()
            }

            playbackJob = scope.launch(Dispatchers.Main) {
                while (_playbackState.value.playing && _playbackState.value.messageId == messageId) {
                    val pos = try {
                        player?.currentPosition?.toLong() ?: 0L
                    } catch (_: Exception) {
                        0L
                    }
                    _playbackState.value = VoicePlaybackState(
                        messageId = messageId,
                        playing = true,
                        progress = (pos.toFloat() / total.toFloat()).coerceIn(0f, 1f),
                        currentMs = pos,
                        totalMs = total
                    )
                    delay(80L)
                }
            }
            Result.success(Unit)
        } catch (e: Exception) {
            stopPlayback()
            Result.failure(e)
        }
    }

    fun stopPlayback() {
        playbackJob?.cancel()
        playbackJob = null
        try {
            player?.stop()
        } catch (_: Exception) {
        }
        try {
            player?.release()
        } catch (_: Exception) {
        }
        player = null
        activeTempPlaybackFile?.delete()
        activeTempPlaybackFile = null
        _playbackState.value = VoicePlaybackState()
    }

    fun release() {
        cancelRecording()
        stopPlayback()
    }
}
