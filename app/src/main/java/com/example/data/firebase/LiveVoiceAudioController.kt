package com.example.data.firebase

import android.Manifest
import android.annotation.SuppressLint
import android.content.Context
import android.content.pm.PackageManager
import android.media.AudioAttributes
import android.media.AudioFocusRequest
import android.media.AudioFormat
import android.media.AudioManager
import android.media.AudioRecord
import android.media.AudioTrack
import android.media.MediaRecorder
import android.media.audiofx.AcousticEchoCanceler
import android.media.audiofx.NoiseSuppressor
import android.os.Build
import android.util.Log
import androidx.core.content.ContextCompat
import com.example.data.model.AcademicGroup
import com.example.data.model.ClassLevel
import com.example.data.model.PreferredLanguage
import com.example.data.model.VoiceGender
import com.google.firebase.ai.type.InlineData
import com.google.firebase.ai.type.InlineDataPart
import com.google.firebase.ai.type.LiveServerContent
import com.google.firebase.ai.type.LiveServerGoAway
import com.google.firebase.ai.type.LiveSession
import com.google.firebase.ai.type.PublicPreviewAPI
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withTimeoutOrNull
import java.util.concurrent.atomic.AtomicBoolean
import java.util.concurrent.atomic.AtomicLong
import kotlin.math.sqrt

sealed interface LiveVoiceEvent {
    data object Connected : LiveVoiceEvent
    data class UserSpeechDelta(val text: String) : LiveVoiceEvent
    data class AiSpeechDelta(val text: String) : LiveVoiceEvent
    data object AiAudioActivity : LiveVoiceEvent
    data object Interrupted : LiveVoiceEvent
    data object TurnComplete : LiveVoiceEvent
    data class Disconnected(val message: String? = null) : LiveVoiceEvent
    data class Error(
        val message: String,
        val fallbackToStandardMode: Boolean = false
    ) : LiveVoiceEvent
}

interface LiveVoiceEngine {
    val events: Flow<LiveVoiceEvent>
    val micAmplitude: StateFlow<Float>

    suspend fun startSession(
        classLevel: ClassLevel,
        academicGroup: AcademicGroup,
        preferredLanguage: PreferredLanguage,
        voiceGender: VoiceGender = VoiceGender.FEMALE
    ): Result<Unit>

    suspend fun sendTypedMessage(text: String): Result<Unit>
    fun setMicMuted(muted: Boolean)
    fun setSpeakerMuted(muted: Boolean)
    fun interruptAiPlayback()
    suspend fun stopSession()
}

@OptIn(PublicPreviewAPI::class)
class FirebaseLiveVoiceEngine(
    context: Context,
    private val geminiRepo: GeminiTutorRepository
) : LiveVoiceEngine {

    private val appContext = context.applicationContext
    private val engineScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val sessionMutex = Mutex()

    private val _events = MutableSharedFlow<LiveVoiceEvent>(extraBufferCapacity = 64)
    override val events: Flow<LiveVoiceEvent> = _events.asSharedFlow()

    private val _micAmplitude = MutableStateFlow(0f)
    override val micAmplitude: StateFlow<Float> = _micAmplitude.asStateFlow()

    @Volatile
    private var activeSession: LiveSession? = null

    @Volatile
    private var micMuted: Boolean = false

    @Volatile
    private var speakerMuted: Boolean = false

    @Volatile
    private var audioRecord: AudioRecord? = null

    @Volatile
    private var audioTrack: AudioTrack? = null

    @Volatile
    private var aec: AcousticEchoCanceler? = null

    @Volatile
    private var noiseSuppressor: NoiseSuppressor? = null

    @Volatile
    private var currentOutputSampleRate = DEFAULT_OUTPUT_SAMPLE_RATE

    private data class PcmChunk(val epoch: Long, val bytes: ByteArray)

    private var playbackChannel: Channel<PcmChunk>? = null
    private var recordJob: Job? = null
    private var receiveJob: Job? = null
    private var playbackJob: Job? = null

    private var previousAudioMode: Int? = null
    private var previousSpeakerphoneOn: Boolean? = null
    private var audioFocusRequest: AudioFocusRequest? = null
    private val audioTrackLock = Any()
    private val playbackEpoch = AtomicLong(0L)
    private val isAiSpeaking = AtomicBoolean(false)
    @Volatile
    private var hasHardwareAec: Boolean = false
    private val lastAiAudioTimestampMs = AtomicLong(0L)

    @SuppressLint("MissingPermission")
    override suspend fun startSession(
        classLevel: ClassLevel,
        academicGroup: AcademicGroup,
        preferredLanguage: PreferredLanguage,
        voiceGender: VoiceGender
    ): Result<Unit> = sessionMutex.withLock {
        cleanupInternal()

        val hasMicPermission = ContextCompat.checkSelfPermission(
            appContext,
            Manifest.permission.RECORD_AUDIO
        ) == PackageManager.PERMISSION_GRANTED
        if (!hasMicPermission) {
            return@withLock Result.failure(
                IllegalStateException("Microphone permission is required for a live voice call.")
            )
        }

        val openedResult = geminiRepo.openLiveVoiceSession(
            classLevel = classLevel,
            academicGroup = academicGroup,
            preferredLanguage = preferredLanguage,
            voiceGender = voiceGender
        )
        val session = openedResult.getOrElse { err ->
            return@withLock Result.failure(err)
        }

        try {
            configureCallAudioRouting()

            val minRecBuf = AudioRecord.getMinBufferSize(
                INPUT_SAMPLE_RATE,
                AudioFormat.CHANNEL_IN_MONO,
                AudioFormat.ENCODING_PCM_16BIT
            )
            if (minRecBuf <= 0) {
                runCatching { session.close() }
                restoreCallAudioRouting()
                return@withLock Result.failure(
                    IllegalStateException("Microphone hardware is not available on this device.")
                )
            }

            val recorderBufferBytes = maxOf(minRecBuf * 2, INPUT_FRAME_BYTES * 4)
            var recorder = AudioRecord(
                MediaRecorder.AudioSource.VOICE_COMMUNICATION,
                INPUT_SAMPLE_RATE,
                AudioFormat.CHANNEL_IN_MONO,
                AudioFormat.ENCODING_PCM_16BIT,
                recorderBufferBytes
            )
            if (recorder.state != AudioRecord.STATE_INITIALIZED) {
                runCatching { recorder.release() }
                // Fallback to standard MIC source for devices/emulators that reject VOICE_COMMUNICATION
                recorder = AudioRecord(
                    MediaRecorder.AudioSource.MIC,
                    INPUT_SAMPLE_RATE,
                    AudioFormat.CHANNEL_IN_MONO,
                    AudioFormat.ENCODING_PCM_16BIT,
                    recorderBufferBytes
                )
            }
            if (recorder.state != AudioRecord.STATE_INITIALIZED) {
                runCatching { recorder.release() }
                runCatching { session.close() }
                restoreCallAudioRouting()
                return@withLock Result.failure(
                    IllegalStateException("Could not initialize microphone audio capture.")
                )
            }

            hasHardwareAec = false
            if (AcousticEchoCanceler.isAvailable()) {
                runCatching {
                    aec = AcousticEchoCanceler.create(recorder.audioSessionId)?.apply {
                        enabled = true
                        hasHardwareAec = this.enabled
                    }
                }
            }
            if (NoiseSuppressor.isAvailable()) {
                runCatching {
                    noiseSuppressor = NoiseSuppressor.create(recorder.audioSessionId)?.apply {
                        enabled = true
                    }
                }
            }

            val track = createOutputAudioTrack(DEFAULT_OUTPUT_SAMPLE_RATE)
            if (track.state != AudioTrack.STATE_INITIALIZED) {
                runCatching { track.release() }
                runCatching { recorder.release() }
                runCatching { session.close() }
                restoreCallAudioRouting()
                return@withLock Result.failure(
                    IllegalStateException("Could not initialize speaker audio output.")
                )
            }

            currentOutputSampleRate = DEFAULT_OUTPUT_SAMPLE_RATE
            playbackEpoch.set(0L)
            isAiSpeaking.set(false)
            lastAiAudioTimestampMs.set(0L)
            audioRecord = recorder
            audioTrack = track
            activeSession = session

            val pcmOutChannel = Channel<PcmChunk>(Channel.UNLIMITED)
            playbackChannel = pcmOutChannel

            startPlaybackLoop(track, pcmOutChannel)
            startReceiveLoop(session, pcmOutChannel)
            startRecordLoop(session, recorder, pcmOutChannel)

            _events.tryEmit(LiveVoiceEvent.Connected)

            // Trigger a natural opening spoken greeting matching the student's selected language
            val greetingPrompt = when (preferredLanguage) {
                PreferredLanguage.URDU ->
                    "Assalam-o-Alaikum! Greet the student warmly in one short natural Urdu sentence and ask how you can help them study today."
                PreferredLanguage.ROMAN_URDU ->
                    "Assalam-o-Alaikum! Greet the student warmly in one short friendly Roman Urdu sentence and invite their question."
                PreferredLanguage.ENGLISH ->
                    "Hello! Greet the student warmly in one short natural English sentence and invite their question."
            }
            engineScope.launch {
                runCatching {
                    session.send(greetingPrompt, turnComplete = true)
                }
            }

            Result.success(Unit)
        } catch (e: CancellationException) {
            cleanupInternal()
            throw e
        } catch (e: Throwable) {
            Log.e(TAG, "Failed to start live voice audio pipeline", e)
            cleanupInternal()
            Result.failure(
                IllegalStateException(
                    sanitizeErrorForStudent(e, "Live voice call could not start. Please try again."),
                    e
                )
            )
        }
    }

    private fun createOutputAudioTrack(sampleRateHz: Int): AudioTrack {
        val minTrackBuf = AudioTrack.getMinBufferSize(
            sampleRateHz,
            AudioFormat.CHANNEL_OUT_MONO,
            AudioFormat.ENCODING_PCM_16BIT
        ).coerceAtLeast(sampleRateHz / 5)

        val attributes = AudioAttributes.Builder()
            .setUsage(AudioAttributes.USAGE_VOICE_COMMUNICATION)
            .setContentType(AudioAttributes.CONTENT_TYPE_SPEECH)
            .build()
        val format = AudioFormat.Builder()
            .setSampleRate(sampleRateHz)
            .setChannelMask(AudioFormat.CHANNEL_OUT_MONO)
            .setEncoding(AudioFormat.ENCODING_PCM_16BIT)
            .build()

        return AudioTrack.Builder()
            .setAudioAttributes(attributes)
            .setAudioFormat(format)
            .setBufferSizeInBytes(minTrackBuf * 2)
            .setTransferMode(AudioTrack.MODE_STREAM)
            .build()
    }

    private fun startPlaybackLoop(track: AudioTrack, channel: Channel<PcmChunk>) {
        playbackJob = engineScope.launch {
            try {
                synchronized(audioTrackLock) {
                    if (track.state == AudioTrack.STATE_INITIALIZED) {
                        track.play()
                    }
                }
                for (chunk in channel) {
                    if (!isActive) break
                    if (speakerMuted || chunk.bytes.isEmpty()) continue
                    if (chunk.epoch != playbackEpoch.get()) continue

                    var offset = 0
                    val data = chunk.bytes
                    while (offset < data.size && isActive && !speakerMuted && chunk.epoch == playbackEpoch.get()) {
                        val sliceSize = minOf(data.size - offset, 1920)
                        val written = synchronized(audioTrackLock) {
                            val activeTrack = audioTrack
                            if (activeTrack == null || activeTrack.state != AudioTrack.STATE_INITIALIZED) {
                                -1
                            } else {
                                activeTrack.write(data, offset, sliceSize, AudioTrack.WRITE_NON_BLOCKING)
                            }
                        }
                        if (written < 0) {
                            break
                        } else if (written == 0) {
                            delay(8L)
                        } else {
                            offset += written
                            lastAiAudioTimestampMs.set(System.currentTimeMillis())
                        }
                    }
                }
            } catch (e: CancellationException) {
                throw e
            } catch (t: Throwable) {
                Log.w(TAG, "Audio playback loop stopped", t)
            }
        }
    }

    private fun startRecordLoop(
        session: LiveSession,
        recorder: AudioRecord,
        pcmChannel: Channel<PcmChunk>
    ) {
        recordJob = engineScope.launch {
            val frame = ByteArray(INPUT_FRAME_BYTES)
            var consecutiveBargeInFrames = 0
            var consecutiveReadErrors = 0
            try {
                recorder.startRecording()
                while (isActive && !session.isClosed()) {
                    val bytesRead = recorder.read(frame, 0, frame.size)
                    if (bytesRead > 0) {
                        consecutiveReadErrors = 0
                        val level = computeNormalizedRms(frame, bytesRead)
                        _micAmplitude.value = if (micMuted) 0f else level

                        // Hardware-AEC-safe immediate local barge-in when user clearly interrupts AI speech
                        if (!micMuted && hasHardwareAec && isAiSpeaking.get() && level >= BARGE_IN_RMS_THRESHOLD) {
                            consecutiveBargeInFrames++
                            if (consecutiveBargeInFrames >= BARGE_IN_FRAME_COUNT) {
                                consecutiveBargeInFrames = 0
                                isAiSpeaking.set(false)
                                flushAudioTrackImmediately(pcmChannel)
                                _events.tryEmit(LiveVoiceEvent.Interrupted)
                            }
                        } else {
                            consecutiveBargeInFrames = 0
                        }

                        if (!micMuted) {
                            val payload = if (bytesRead == frame.size) {
                                frame.copyOf()
                            } else {
                                frame.copyOf(bytesRead)
                            }
                            session.sendAudioRealtime(
                                InlineData(payload, "audio/pcm;rate=$INPUT_SAMPLE_RATE")
                            )
                        }
                    } else if (bytesRead < 0) {
                        consecutiveReadErrors++
                        Log.w(TAG, "AudioRecord.read returned error code $bytesRead")
                        val isFatal = bytesRead == AudioRecord.ERROR_DEAD_OBJECT ||
                            bytesRead == AudioRecord.ERROR_INVALID_OPERATION ||
                            bytesRead == AudioRecord.ERROR_BAD_VALUE ||
                            consecutiveReadErrors >= 5
                        if (isFatal) {
                            if (activeSession === session) {
                                _events.tryEmit(
                                    LiveVoiceEvent.Error(
                                        message = "Microphone stream stopped unexpectedly. Try reconnecting or use turn-based voice.",
                                        fallbackToStandardMode = true
                                    )
                                )
                            }
                            break
                        }
                        delay(20L)
                    }
                }
            } catch (e: CancellationException) {
                throw e
            } catch (t: Throwable) {
                Log.e(TAG, "Microphone streaming failed", t)
                if (activeSession === session) {
                    _events.tryEmit(
                        LiveVoiceEvent.Error(
                            message = sanitizeErrorForStudent(t, "Live voice connection was interrupted."),
                            fallbackToStandardMode = true
                        )
                    )
                }
            } finally {
                _micAmplitude.value = 0f
            }
        }
    }

    private fun startReceiveLoop(session: LiveSession, pcmChannel: Channel<PcmChunk>) {
        receiveJob = engineScope.launch {
            try {
                session.receive().collect { message ->
                    if (!isActive) return@collect
                    when (message) {
                        is LiveServerContent -> {
                            val inputTranscript = message.inputTranscription?.text.orEmpty()
                            if (inputTranscript.isNotBlank()) {
                                _events.tryEmit(LiveVoiceEvent.UserSpeechDelta(inputTranscript))
                            }

                            if (message.interrupted) {
                                isAiSpeaking.set(false)
                                flushAudioTrackImmediately(pcmChannel)
                                _events.tryEmit(LiveVoiceEvent.Interrupted)
                            }

                            val currentEpoch = playbackEpoch.get()
                            val parts = message.content?.parts.orEmpty()
                            for (part in parts) {
                                if (part is InlineDataPart &&
                                    part.mimeType.startsWith("audio/pcm", ignoreCase = true) &&
                                    part.inlineData.isNotEmpty()
                                ) {
                                    maybeUpdateOutputSampleRate(part.mimeType, pcmChannel)
                                    if (!speakerMuted) {
                                        isAiSpeaking.set(true)
                                        _events.tryEmit(LiveVoiceEvent.AiAudioActivity)
                                        pcmChannel.trySend(PcmChunk(currentEpoch, part.inlineData))
                                    }
                                }
                            }

                            val outputTranscript = message.outputTranscription?.text.orEmpty()
                            if (outputTranscript.isNotBlank()) {
                                if (!speakerMuted) isAiSpeaking.set(true)
                                _events.tryEmit(LiveVoiceEvent.AiSpeechDelta(outputTranscript))
                            }

                            if (message.turnComplete) {
                                isAiSpeaking.set(false)
                                _events.tryEmit(LiveVoiceEvent.TurnComplete)
                            }
                        }

                        is LiveServerGoAway -> {
                            isAiSpeaking.set(false)
                            _events.tryEmit(
                                LiveVoiceEvent.Disconnected("Voice call ended by server. Tap Start Voice Call to continue.")
                            )
                        }
                    }
                }
                if (isActive && activeSession === session) {
                    isAiSpeaking.set(false)
                    _events.tryEmit(LiveVoiceEvent.Disconnected(null))
                }
            } catch (e: CancellationException) {
                throw e
            } catch (t: Throwable) {
                Log.e(TAG, "Live voice receive failed", t)
                if (activeSession === session) {
                    isAiSpeaking.set(false)
                    _events.tryEmit(
                        LiveVoiceEvent.Error(
                            message = sanitizeErrorForStudent(t, "Voice connection lost. Tap Start Voice Call to reconnect."),
                            fallbackToStandardMode = true
                        )
                    )
                }
            }
        }
    }

    private fun maybeUpdateOutputSampleRate(mimeType: String, pcmChannel: Channel<PcmChunk>) {
        val rate = SAMPLE_RATE_REGEX.find(mimeType)?.groupValues?.getOrNull(1)?.toIntOrNull()
        if (rate != null && rate in 8000..48000 && rate != currentOutputSampleRate) {
            synchronized(audioTrackLock) {
                if (rate == currentOutputSampleRate) return
                val newTrack = runCatching { createOutputAudioTrack(rate) }.getOrNull()
                if (newTrack == null || newTrack.state != AudioTrack.STATE_INITIALIZED) {
                    runCatching { newTrack?.release() }
                    Log.w(TAG, "Ignoring unsupported output sample rate $rate Hz; keeping $currentOutputSampleRate Hz")
                    return
                }
                currentOutputSampleRate = rate
                playbackJob?.cancel()
                runCatching {
                    audioTrack?.pause()
                    audioTrack?.flush()
                    audioTrack?.release()
                }
                audioTrack = newTrack
                startPlaybackLoop(newTrack, pcmChannel)
            }
        }
    }

    private fun flushAudioTrackImmediately(pcmChannel: Channel<PcmChunk>?) {
        playbackEpoch.incrementAndGet()
        isAiSpeaking.set(false)
        if (pcmChannel != null) {
            while (pcmChannel.tryReceive().isSuccess) {
                // drain queued PCM audio chunks immediately
            }
        }
        synchronized(audioTrackLock) {
            runCatching {
                audioTrack?.let { track ->
                    if (track.state == AudioTrack.STATE_INITIALIZED) {
                        track.pause()
                        track.flush()
                        track.play()
                    }
                }
            }
        }
    }

    override suspend fun sendTypedMessage(text: String): Result<Unit> {
        val session = activeSession
            ?: return Result.failure(IllegalStateException("Live voice call is not connected."))
        return try {
            interruptAiPlayback()
            session.send(text.trim(), turnComplete = true)
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (t: Throwable) {
            Result.failure(
                IllegalStateException(sanitizeErrorForStudent(t, "Could not send message."), t)
            )
        }
    }

    override fun setMicMuted(muted: Boolean) {
        micMuted = muted
        if (muted) _micAmplitude.value = 0f
    }

    override fun setSpeakerMuted(muted: Boolean) {
        speakerMuted = muted
        if (muted) {
            flushAudioTrackImmediately(playbackChannel)
        }
    }

    override fun interruptAiPlayback() {
        flushAudioTrackImmediately(playbackChannel)
        _events.tryEmit(LiveVoiceEvent.Interrupted)
    }

    override suspend fun stopSession() {
        sessionMutex.withLock {
            cleanupInternal()
        }
    }

    private suspend fun cleanupInternal() {
        playbackEpoch.incrementAndGet()
        isAiSpeaking.set(false)
        hasHardwareAec = false

        recordJob?.cancel()
        receiveJob?.cancel()
        playbackJob?.cancel()
        recordJob = null
        receiveJob = null
        playbackJob = null

        runCatching { playbackChannel?.close() }
        playbackChannel = null

        // Stop & release local audio hardware first so teardown stays instant even if WebSocket stalls.
        runCatching { aec?.release() }
        runCatching { noiseSuppressor?.release() }
        aec = null
        noiseSuppressor = null

        runCatching {
            audioRecord?.let { rec ->
                if (rec.recordingState == AudioRecord.RECORDSTATE_RECORDING) {
                    rec.stop()
                }
                rec.release()
            }
        }
        audioRecord = null

        synchronized(audioTrackLock) {
            runCatching {
                audioTrack?.let { track ->
                    if (track.playState == AudioTrack.PLAYSTATE_PLAYING) {
                        track.pause()
                        track.flush()
                    }
                    track.release()
                }
            }
            audioTrack = null
        }

        val sessionToClose = activeSession
        activeSession = null
        if (sessionToClose != null) {
            withTimeoutOrNull(2_000L) {
                runCatching { sessionToClose.close() }
            }
        }

        _micAmplitude.value = 0f
        restoreCallAudioRouting()
    }

    @Suppress("DEPRECATION")
    private fun configureCallAudioRouting() {
        val am = appContext.getSystemService(Context.AUDIO_SERVICE) as? AudioManager ?: return
        runCatching {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                val req = AudioFocusRequest.Builder(AudioManager.AUDIOFOCUS_GAIN_TRANSIENT_EXCLUSIVE)
                    .setAudioAttributes(
                        AudioAttributes.Builder()
                            .setUsage(AudioAttributes.USAGE_VOICE_COMMUNICATION)
                            .setContentType(AudioAttributes.CONTENT_TYPE_SPEECH)
                            .build()
                    )
                    .setOnAudioFocusChangeListener { change ->
                        if (change == AudioManager.AUDIOFOCUS_LOSS || change == AudioManager.AUDIOFOCUS_LOSS_TRANSIENT) {
                            flushAudioTrackImmediately(playbackChannel)
                        }
                    }
                    .build()
                audioFocusRequest = req
                am.requestAudioFocus(req)
            } else {
                am.requestAudioFocus(
                    null,
                    AudioManager.STREAM_VOICE_CALL,
                    AudioManager.AUDIOFOCUS_GAIN_TRANSIENT
                )
            }
            if (previousAudioMode == null) previousAudioMode = am.mode
            if (previousSpeakerphoneOn == null) previousSpeakerphoneOn = am.isSpeakerphoneOn
            am.mode = AudioManager.MODE_IN_COMMUNICATION
            am.isSpeakerphoneOn = true
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                val speaker = am.availableCommunicationDevices.firstOrNull {
                    it.type == android.media.AudioDeviceInfo.TYPE_BUILTIN_SPEAKER
                }
                if (speaker != null) {
                    am.setCommunicationDevice(speaker)
                }
            }
        }
    }

    @Suppress("DEPRECATION")
    private fun restoreCallAudioRouting() {
        val am = appContext.getSystemService(Context.AUDIO_SERVICE) as? AudioManager ?: return
        runCatching {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                am.clearCommunicationDevice()
            }
            previousSpeakerphoneOn?.let { am.isSpeakerphoneOn = it }
            previousAudioMode?.let { am.mode = it }
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                audioFocusRequest?.let { am.abandonAudioFocusRequest(it) }
                audioFocusRequest = null
            } else {
                am.abandonAudioFocus(null)
            }
        }
        previousAudioMode = null
        previousSpeakerphoneOn = null
    }

    companion object {
        private const val TAG = "LiveVoiceEngine"
        private const val INPUT_SAMPLE_RATE = 16_000
        private const val DEFAULT_OUTPUT_SAMPLE_RATE = 24_000
        private const val INPUT_FRAME_BYTES = 1280 // 40ms of 16kHz 16-bit mono PCM
        private const val BARGE_IN_RMS_THRESHOLD = 0.24f
        private const val BARGE_IN_FRAME_COUNT = 3 // ~120ms of sustained user speech
        private val SAMPLE_RATE_REGEX = Regex("rate=(\\d+)")

        private fun computeNormalizedRms(pcm: ByteArray, length: Int): Float {
            if (length < 2) return 0f
            var sumSq = 0.0
            var samples = 0
            var i = 0
            while (i + 1 < length) {
                val sample = ((pcm[i + 1].toInt() shl 8) or (pcm[i].toInt() and 0xFF)).toShort().toDouble()
                sumSq += sample * sample
                samples++
                i += 2
            }
            if (samples == 0) return 0f
            val rms = sqrt(sumSq / samples)
            return ((rms / 12_000.0).toFloat()).coerceIn(0f, 1f)
        }
    }
}
