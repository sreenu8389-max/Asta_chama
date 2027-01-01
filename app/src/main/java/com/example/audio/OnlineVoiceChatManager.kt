package com.example.audio

import android.Manifest
import android.annotation.SuppressLint
import android.content.Context
import android.content.pm.PackageManager
import android.media.AudioAttributes
import android.media.AudioDeviceInfo
import android.media.AudioFormat
import android.media.AudioManager
import android.media.AudioRecord
import android.media.AudioTrack
import android.media.MediaRecorder
import android.media.audiofx.AcousticEchoCanceler
import android.media.audiofx.AutomaticGainControl
import android.media.audiofx.NoiseSuppressor
import android.os.Build
import android.util.Base64
import android.util.Log
import androidx.core.content.ContextCompat
import com.example.data.OnlineRepository
import com.example.data.isQuotaExceededError
import com.example.model.PlayerId
import com.example.model.VoiceAudioPacket
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.channels.BufferOverflow
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import java.util.concurrent.atomic.AtomicReference
import kotlin.math.sqrt

class OnlineVoiceChatManager(
    private val onlineRepository: OnlineRepository,
    appContext: Context? = null,
    private val onRecordingError: ((String) -> Unit)? = null
) {
    private val applicationContext: Context? = appContext?.applicationContext
    private val audioManager: AudioManager? =
        applicationContext?.getSystemService(Context.AUDIO_SERVICE) as? AudioManager

    private val scope = CoroutineScope(Dispatchers.IO + SupervisorJob())
    private val recordingMutex = Mutex()
    private val activeRecorderRef = AtomicReference<AudioRecord?>(null)

    private val routingLock = Any()
    private val playbackLock = Any()
    private val packetKeysLock = Any()

    private var recordJob: Job? = null
    private var playbackJob: Job? = null
    private var playTrack: AudioTrack? = null
    private var playTrackSampleRate: Int = TARGET_SAMPLE_RATE
    private val playedPacketKeys = LinkedHashSet<String>()
    private var previousAudioMode: Int? = null
    private var isAudioRoutingActive: Boolean = false

    private val incomingAudioQueue = Channel<ByteArray>(
        capacity = 24,
        onBufferOverflow = BufferOverflow.DROP_OLDEST
    )

    @Volatile
    private var currentMatchId: String? = null
    @Volatile
    private var currentLocalUid: String? = null
    @Volatile
    private var currentSeat: PlayerId = PlayerId.ONE
    @Volatile
    private var currentDisplayName: String = "Player"
    @Volatile
    private var micMuted: Boolean = true
    @Volatile
    private var speakerMuted: Boolean = false
    @Volatile
    private var loudspeakerEnabled: Boolean = true
    @Volatile
    private var seqCounter: Long = 0L
    @Volatile
    private var suppressMicUntilMs: Long = 0L
    @Volatile
    private var lastSpeakingStatePushMs: Long = 0L

    fun bindSession(
        matchId: String,
        localUid: String,
        localSeat: PlayerId,
        displayName: String,
        defaultLoudspeaker: Boolean = true
    ) {
        stopRecording()
        stopPlaybackTrackAsync()
        currentMatchId = matchId
        currentLocalUid = localUid
        currentSeat = localSeat
        currentDisplayName = displayName
        micMuted = true
        loudspeakerEnabled = defaultLoudspeaker
        synchronized(packetKeysLock) {
            playedPacketKeys.clear()
        }
        seqCounter = 0L
        suppressMicUntilMs = 0L
        ensurePlaybackConsumer()
        pushVoiceState(isSpeaking = false)
    }

    fun setLoudspeakerEnabled(enabled: Boolean) {
        loudspeakerEnabled = enabled
        if (enabled && speakerMuted) {
            speakerMuted = false
            ensurePlaybackConsumer()
        }
        if (isAudioRoutingActive || !micMuted) {
            applyAudioRoutingAsync()
        }
        pushVoiceState(isSpeaking = false)
    }

    fun setSpeakerMuted(muted: Boolean) {
        speakerMuted = muted
        if (muted) {
            drainIncomingQueue()
            stopPlaybackTrackAsync()
            if (micMuted) {
                restoreAudioRoutingAsync()
            }
        } else {
            ensurePlaybackConsumer()
            if (!micMuted) {
                applyAudioRoutingAsync()
            }
        }
        pushVoiceState(isSpeaking = false)
    }

    @SuppressLint("MissingPermission")
    fun setMicMuted(muted: Boolean, hasRecordPermission: Boolean): Boolean {
        val granted = hasRecordPermission && hasRuntimeAudioPermission()
        if (!muted && !granted) {
            micMuted = true
            stopRecording()
            pushVoiceState(isSpeaking = false)
            return false
        }
        micMuted = muted
        if (muted) {
            stopRecording()
            if (speakerMuted) {
                restoreAudioRoutingAsync()
            }
            pushVoiceState(isSpeaking = false)
        } else {
            applyAudioRoutingAsync()
            startRecording()
            pushVoiceState(isSpeaking = false)
        }
        return true
    }

    fun onAppBackgrounded() {
        if (!micMuted) {
            micMuted = true
            stopRecording()
            pushVoiceState(isSpeaking = false)
        }
    }

    fun onIncomingPackets(packets: List<VoiceAudioPacket>, localUid: String?) {
        if (speakerMuted || packets.isEmpty() || currentMatchId == null) return
        ensurePlaybackConsumer()
        val nowMs = System.currentTimeMillis()
        for (pkt in packets) {
            if (pkt.senderUid == localUid) continue
            val key = "${pkt.senderUid}_${pkt.seq}_${pkt.id}"
            val isNew = synchronized(packetKeysLock) {
                val added = playedPacketKeys.add(key)
                if (added && playedPacketKeys.size > 120) {
                    val oldest = playedPacketKeys.firstOrNull()
                    if (oldest != null) playedPacketKeys.remove(oldest)
                }
                added
            }
            if (!isNew) continue
            val createdMs = pkt.createdAt?.toDate()?.time ?: nowMs
            // Drop stale packets older than 8 seconds
            if (nowMs - createdMs > 8_000L) continue
            val b64 = pkt.audioB64
            if (b64.isBlank()) continue
            val decoded = try {
                Base64.decode(b64, Base64.DEFAULT)
            } catch (_: Throwable) {
                null
            }
            if (decoded != null && decoded.isNotEmpty()) {
                incomingAudioQueue.trySend(decoded)
            }
        }
    }

    fun unbind() {
        val mId = currentMatchId
        currentMatchId = null
        micMuted = true
        speakerMuted = false
        loudspeakerEnabled = true
        stopRecording()
        drainIncomingQueue()
        stopPlaybackTrackAsync()
        restoreAudioRoutingAsync()
        synchronized(packetKeysLock) {
            playedPacketKeys.clear()
        }
        if (!mId.isNullOrBlank()) {
            scope.launch {
                onlineRepository.clearVoiceState(mId)
            }
        }
    }

    fun release() {
        val mId = currentMatchId
        currentMatchId = null
        micMuted = true
        speakerMuted = true
        stopRecording()
        drainIncomingQueue()
        incomingAudioQueue.close()
        playbackJob?.cancel()
        playbackJob = null
        stopPlaybackTrackSync()
        restoreAudioRoutingSync()
        synchronized(packetKeysLock) {
            playedPacketKeys.clear()
        }
        if (!mId.isNullOrBlank()) {
            scope.launch {
                onlineRepository.clearVoiceState(mId)
            }
        }
        scope.cancel()
    }

    private fun hasRuntimeAudioPermission(): Boolean {
        val ctx = applicationContext ?: return true
        return try {
            ContextCompat.checkSelfPermission(
                ctx,
                Manifest.permission.RECORD_AUDIO
            ) == PackageManager.PERMISSION_GRANTED
        } catch (_: Throwable) {
            false
        }
    }

    private fun applyAudioRoutingAsync() {
        scope.launch {
            applyAudioRoutingSync()
        }
    }

    private fun restoreAudioRoutingAsync() {
        scope.launch {
            restoreAudioRoutingSync()
        }
    }

    private fun isExternalHeadsetConnected(): Boolean {
        val am = audioManager ?: return false
        return try {
            val outputs = am.getDevices(AudioManager.GET_DEVICES_OUTPUTS)
            outputs.any { dev ->
                dev.type == AudioDeviceInfo.TYPE_WIRED_HEADSET ||
                    dev.type == AudioDeviceInfo.TYPE_WIRED_HEADPHONES ||
                    dev.type == AudioDeviceInfo.TYPE_USB_HEADSET ||
                    dev.type == AudioDeviceInfo.TYPE_BLUETOOTH_SCO ||
                    dev.type == AudioDeviceInfo.TYPE_BLUETOOTH_A2DP ||
                    (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S &&
                        dev.type == AudioDeviceInfo.TYPE_BLE_HEADSET)
            }
        } catch (_: Throwable) {
            false
        }
    }

    private fun applyAudioRoutingSync() {
        val am = audioManager ?: return
        if (currentMatchId == null) return
        var selectedDevice: AudioDeviceInfo? = null
        val headsetConnected = isExternalHeadsetConnected()
        synchronized(routingLock) {
            try {
                if (!isAudioRoutingActive) {
                    previousAudioMode = am.mode
                    isAudioRoutingActive = true
                }
                am.mode = AudioManager.MODE_IN_COMMUNICATION

                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                    val devices = am.availableCommunicationDevices
                    if (headsetConnected) {
                        val headset = devices.firstOrNull {
                            it.type == AudioDeviceInfo.TYPE_WIRED_HEADSET ||
                                it.type == AudioDeviceInfo.TYPE_USB_HEADSET ||
                                it.type == AudioDeviceInfo.TYPE_BLUETOOTH_SCO ||
                                it.type == AudioDeviceInfo.TYPE_BLE_HEADSET
                        }
                        if (headset != null) {
                            am.setCommunicationDevice(headset)
                            selectedDevice = headset
                        } else {
                            am.clearCommunicationDevice()
                        }
                    } else if (loudspeakerEnabled) {
                        val speaker = devices.firstOrNull {
                            it.type == AudioDeviceInfo.TYPE_BUILTIN_SPEAKER
                        }
                        if (speaker != null) {
                            am.setCommunicationDevice(speaker)
                            selectedDevice = speaker
                        }
                    } else {
                        val earpiece = devices.firstOrNull {
                            it.type == AudioDeviceInfo.TYPE_BUILTIN_EARPIECE
                        }
                        if (earpiece != null) {
                            am.setCommunicationDevice(earpiece)
                            selectedDevice = earpiece
                        } else {
                            am.clearCommunicationDevice()
                        }
                    }
                } else {
                    @Suppress("DEPRECATION")
                    am.isSpeakerphoneOn = loudspeakerEnabled && !headsetConnected
                }
            } catch (t: Throwable) {
                Log.w(TAG, "Audio routing update skipped", t)
            }
        }
        synchronized(playbackLock) {
            try {
                val track = playTrack
                if (track != null && track.state == AudioTrack.STATE_INITIALIZED) {
                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                        track.preferredDevice = selectedDevice
                    }
                    val gain = if (loudspeakerEnabled && !headsetConnected) {
                        LOUDSPEAKER_PLAYBACK_GAIN
                    } else {
                        EARPIECE_PLAYBACK_GAIN
                    }
                    track.setVolume(AudioTrack.getMaxVolume() * gain)
                }
            } catch (_: Throwable) {
            }
        }
    }

    private fun restoreAudioRoutingSync() {
        val am = audioManager ?: return
        synchronized(routingLock) {
            if (!isAudioRoutingActive) return
            try {
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                    am.clearCommunicationDevice()
                } else {
                    @Suppress("DEPRECATION")
                    am.isSpeakerphoneOn = false
                }
                am.mode = previousAudioMode ?: AudioManager.MODE_NORMAL
            } catch (t: Throwable) {
                Log.w(TAG, "Audio routing restore skipped", t)
            } finally {
                previousAudioMode = null
                isAudioRoutingActive = false
            }
        }
    }

    private fun pushVoiceState(isSpeaking: Boolean, force: Boolean = true) {
        val mId = currentMatchId ?: return
        val now = System.currentTimeMillis()
        if (!force && (now - lastSpeakingStatePushMs) < MIN_SPEAKING_STATE_PUSH_MS) {
            return
        }
        lastSpeakingStatePushMs = now
        val seat = currentSeat
        val name = currentDisplayName
        val mMuted = micMuted
        val sMuted = speakerMuted
        scope.launch {
            onlineRepository.updateVoiceState(
                matchId = mId,
                seatId = seat,
                displayName = name,
                isMicMuted = mMuted,
                isSpeakerMuted = sMuted,
                isSpeaking = isSpeaking && !mMuted
            )
        }
    }

    private data class RecorderSetup(
        val recorder: AudioRecord,
        val sampleRate: Int
    )

    @SuppressLint("MissingPermission")
    private fun createBestAudioRecord(): RecorderSetup? {
        // Prefer 16kHz VOICE_COMMUNICATION first because Android hardware DSP AEC/NS
        // engages far more reliably at 16kHz wideband than at 8kHz narrowband.
        val configs = listOf(
            MediaRecorder.AudioSource.VOICE_COMMUNICATION to WIDEBAND_SAMPLE_RATE,
            MediaRecorder.AudioSource.VOICE_COMMUNICATION to TARGET_SAMPLE_RATE,
            MediaRecorder.AudioSource.MIC to WIDEBAND_SAMPLE_RATE,
            MediaRecorder.AudioSource.MIC to TARGET_SAMPLE_RATE
        )
        for ((source, rate) in configs) {
            val minBuf = AudioRecord.getMinBufferSize(
                rate,
                AudioFormat.CHANNEL_IN_MONO,
                AudioFormat.ENCODING_PCM_16BIT
            )
            if (minBuf <= 0) continue
            val chunkBytes = ((rate * CHUNK_DURATION_MS) / 1000) * 2
            val bufferSize = maxOf(minBuf * 2, chunkBytes * 2)
            var candidate: AudioRecord? = null
            try {
                candidate = AudioRecord.Builder()
                    .setAudioSource(source)
                    .setAudioFormat(
                        AudioFormat.Builder()
                            .setEncoding(AudioFormat.ENCODING_PCM_16BIT)
                            .setSampleRate(rate)
                            .setChannelMask(AudioFormat.CHANNEL_IN_MONO)
                            .build()
                    )
                    .setBufferSizeInBytes(bufferSize)
                    .build()
                if (candidate.state == AudioRecord.STATE_INITIALIZED) {
                    return RecorderSetup(candidate, rate)
                }
                candidate.release()
            } catch (t: Throwable) {
                Log.w(TAG, "AudioRecord init failed for source=$source rate=$rate", t)
                try {
                    candidate?.release()
                } catch (_: Throwable) {
                }
            }
        }
        return null
    }

    @SuppressLint("MissingPermission")
    private fun startRecording() {
        val mId = currentMatchId ?: return
        if (!hasRuntimeAudioPermission()) {
            micMuted = true
            onRecordingError?.invoke("Microphone permission is needed to unmute voice chat")
            return
        }
        recordJob?.cancel()
        recordJob = scope.launch {
            // Serialize AudioRecord hardware access so a previous recorder always finishes
            // stop() + release() before a new one opens.
            recordingMutex.withLock {
                if (!isActive || micMuted || currentMatchId != mId) return@withLock
                val setup = createBestAudioRecord()
                if (setup == null) {
                    micMuted = true
                    pushVoiceState(isSpeaking = false)
                    onRecordingError?.invoke("Microphone is busy or unavailable on this device")
                    return@withLock
                }

                val recorder = setup.recorder
                val captureRate = setup.sampleRate
                val captureChunkSamples = (captureRate * CHUNK_DURATION_MS) / 1000
                activeRecorderRef.set(recorder)
                var aec: AcousticEchoCanceler? = null
                var ns: NoiseSuppressor? = null
                var agc: AutomaticGainControl? = null
                try {
                    val sessionId = recorder.audioSessionId
                    try {
                        if (AcousticEchoCanceler.isAvailable()) {
                            aec = AcousticEchoCanceler.create(sessionId)?.apply { enabled = true }
                        }
                    } catch (t: Throwable) {
                        Log.w(TAG, "AEC unavailable on this device", t)
                    }
                    try {
                        if (NoiseSuppressor.isAvailable()) {
                            ns = NoiseSuppressor.create(sessionId)?.apply { enabled = true }
                        }
                    } catch (t: Throwable) {
                        Log.w(TAG, "NoiseSuppressor unavailable on this device", t)
                    }
                    try {
                        if (AutomaticGainControl.isAvailable()) {
                            agc = AutomaticGainControl.create(sessionId)?.apply { enabled = true }
                        }
                    } catch (t: Throwable) {
                        Log.w(TAG, "AGC unavailable on this device", t)
                    }

                    recorder.startRecording()
                    if (recorder.recordingState != AudioRecord.RECORDSTATE_RECORDING) {
                        micMuted = true
                        onRecordingError?.invoke("Unable to start microphone recording")
                        return@withLock
                    }

                    val pcmBuffer = ShortArray(captureChunkSamples)
                    var wasSpeaking = false
                    var consecutiveReadErrors = 0

                    while (isActive && !micMuted && currentMatchId == mId) {
                        var offset = 0
                        while (offset < captureChunkSamples && isActive && !micMuted && currentMatchId == mId) {
                            val read = recorder.read(pcmBuffer, offset, captureChunkSamples - offset)
                            if (read > 0) {
                                offset += read
                                consecutiveReadErrors = 0
                            } else {
                                consecutiveReadErrors++
                                break
                            }
                        }
                        if (consecutiveReadErrors >= 5) {
                            micMuted = true
                            onRecordingError?.invoke("Microphone was interrupted")
                            break
                        }
                        val minSamples = (captureRate * 50) / 1000
                        if (offset < minSamples) continue

                        // Suppress microphone pickup while the built-in loudspeaker is playing remote
                        // audio (+ acoustic tail) so remote voices never loop back as heavy echo.
                        val nowMs = System.currentTimeMillis()
                        val speakerEchoGateActive = loudspeakerEnabled &&
                            !speakerMuted &&
                            !isExternalHeadsetConnected() &&
                            nowMs < suppressMicUntilMs

                        if (speakerEchoGateActive) {
                            if (wasSpeaking) {
                                wasSpeaking = false
                                pushVoiceState(isSpeaking = false, force = false)
                            }
                            continue
                        }

                        val rms = computeRms(pcmBuffer, offset)
                        val speakingNow = rms >= VOICE_RMS_THRESHOLD
                        if (speakingNow != wasSpeaking) {
                            wasSpeaking = speakingNow
                            pushVoiceState(isSpeaking = speakingNow, force = false)
                        }
                        if (speakingNow && isActive && !micMuted && currentMatchId == mId) {
                            val normalized8k = if (captureRate == WIDEBAND_SAMPLE_RATE) {
                                downsample2xTo8k(pcmBuffer, offset)
                            } else {
                                pcmBuffer.copyOf(offset)
                            }
                            val muLaw = ByteArray(normalized8k.size) { idx ->
                                linearToMuLaw(normalized8k[idx])
                            }
                            val encoded = Base64.encodeToString(muLaw, Base64.NO_WRAP)
                            val nextSeq = ++seqCounter
                            val sendRes = onlineRepository.sendVoicePacket(
                                matchId = mId,
                                senderSeat = currentSeat,
                                seq = nextSeq,
                                audioB64 = encoded,
                                sampleRate = TARGET_SAMPLE_RATE
                            )
                            if (sendRes.isFailure && isQuotaExceededError(sendRes.exceptionOrNull())) {
                                micMuted = true
                                onRecordingError?.invoke("Voice chat paused — online server daily limit reached")
                                break
                            }
                        }
                    }
                } catch (ce: CancellationException) {
                    throw ce
                } catch (t: Throwable) {
                    Log.w(TAG, "Voice recording stopped unexpectedly", t)
                    micMuted = true
                    onRecordingError?.invoke("Voice chat microphone stopped")
                } finally {
                    activeRecorderRef.compareAndSet(recorder, null)
                    try { aec?.release() } catch (_: Throwable) {}
                    try { ns?.release() } catch (_: Throwable) {}
                    try { agc?.release() } catch (_: Throwable) {}
                    try {
                        if (recorder.recordingState == AudioRecord.RECORDSTATE_RECORDING) {
                            recorder.stop()
                        }
                    } catch (_: Throwable) {
                    }
                    try {
                        recorder.release()
                    } catch (_: Throwable) {
                    }
                    pushVoiceState(isSpeaking = false)
                }
            }
        }
    }

    private fun stopRecording() {
        recordJob?.cancel()
        recordJob = null
        // Signal the active recorder to stop so a blocking read() exits immediately.
        // release() is performed strictly inside the recordingMutex finally block.
        val active = activeRecorderRef.get()
        if (active != null) {
            try {
                if (active.recordingState == AudioRecord.RECORDSTATE_RECORDING) {
                    active.stop()
                }
            } catch (_: Throwable) {
            }
        }
    }

    private fun ensurePlaybackConsumer() {
        if (playbackJob?.isActive == true) return
        playbackJob = scope.launch {
            for (compressed in incomingAudioQueue) {
                if (!isActive) break
                if (speakerMuted || currentMatchId == null) continue
                playDecodedBytesSerialized(compressed)
            }
        }
    }

    private fun drainIncomingQueue() {
        while (incomingAudioQueue.tryReceive().isSuccess) {
            // Drain queued audio packets cleanly
        }
    }

    private fun createPlaybackTrackLocked(): AudioTrack? {
        val existing = playTrack
        if (existing != null && existing.state == AudioTrack.STATE_INITIALIZED) {
            return existing
        }
        val candidateRates = listOf(WIDEBAND_SAMPLE_RATE, TARGET_SAMPLE_RATE)
        val headsetConnected = isExternalHeadsetConnected()
        for (rate in candidateRates) {
            val minBuf = AudioTrack.getMinBufferSize(
                rate,
                AudioFormat.CHANNEL_OUT_MONO,
                AudioFormat.ENCODING_PCM_16BIT
            )
            if (minBuf <= 0) continue
            val chunkBytes = ((rate * CHUNK_DURATION_MS) / 1000) * 2
            val bufferSize = maxOf(minBuf * 2, chunkBytes * 2)
            var track: AudioTrack? = null
            try {
                track = AudioTrack.Builder()
                    .setAudioAttributes(
                        AudioAttributes.Builder()
                            .setUsage(AudioAttributes.USAGE_VOICE_COMMUNICATION)
                            .setContentType(AudioAttributes.CONTENT_TYPE_SPEECH)
                            .build()
                    )
                    .setAudioFormat(
                        AudioFormat.Builder()
                            .setEncoding(AudioFormat.ENCODING_PCM_16BIT)
                            .setSampleRate(rate)
                            .setChannelMask(AudioFormat.CHANNEL_OUT_MONO)
                            .build()
                    )
                    .setBufferSizeInBytes(bufferSize)
                    .setTransferMode(AudioTrack.MODE_STREAM)
                    .build()
                if (track.state != AudioTrack.STATE_INITIALIZED) {
                    track.release()
                    continue
                }
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S && !headsetConnected) {
                    val targetType = if (loudspeakerEnabled) {
                        AudioDeviceInfo.TYPE_BUILTIN_SPEAKER
                    } else {
                        AudioDeviceInfo.TYPE_BUILTIN_EARPIECE
                    }
                    val targetDevice = audioManager?.availableCommunicationDevices
                        ?.firstOrNull { it.type == targetType }
                    if (targetDevice != null) {
                        track.preferredDevice = targetDevice
                    }
                }
                val gain = if (loudspeakerEnabled && !headsetConnected) {
                    LOUDSPEAKER_PLAYBACK_GAIN
                } else {
                    EARPIECE_PLAYBACK_GAIN
                }
                track.setVolume(AudioTrack.getMaxVolume() * gain)
                track.play()
                playTrack = track
                playTrackSampleRate = rate
                return track
            } catch (t: Throwable) {
                Log.w(TAG, "AudioTrack init failed for rate=$rate", t)
                try {
                    track?.release()
                } catch (_: Throwable) {
                }
            }
        }
        return null
    }

    private fun playDecodedBytesSerialized(compressed: ByteArray) {
        if (speakerMuted || compressed.isEmpty()) return
        applyAudioRoutingSync()
        val pcm8k = ShortArray(compressed.size) { i -> muLawToLinear(compressed[i]) }
        val chunkDurationMs = ((pcm8k.size * 1000L) / TARGET_SAMPLE_RATE).coerceIn(120L, 1200L)
        if (loudspeakerEnabled && !isExternalHeadsetConnected()) {
            val gateUntil = System.currentTimeMillis() + chunkDurationMs + ECHO_TAIL_MS
            if (gateUntil > suppressMicUntilMs) {
                suppressMicUntilMs = gateUntil
            }
        }
        synchronized(playbackLock) {
            if (speakerMuted || currentMatchId == null) return
            try {
                val track = createPlaybackTrackLocked() ?: return
                val outputPcm = if (playTrackSampleRate == WIDEBAND_SAMPLE_RATE) {
                    upsample8kTo16k(pcm8k)
                } else {
                    pcm8k
                }
                val written = track.write(outputPcm, 0, outputPcm.size)
                if (written < 0) {
                    releasePlaybackTrackLocked()
                }
            } catch (t: Throwable) {
                Log.w(TAG, "Voice playback write failed, resetting track", t)
                releasePlaybackTrackLocked()
            }
        }
    }

    private fun stopPlaybackTrackAsync() {
        scope.launch {
            stopPlaybackTrackSync()
        }
    }

    private fun stopPlaybackTrackSync() {
        synchronized(playbackLock) {
            releasePlaybackTrackLocked()
        }
    }

    private fun releasePlaybackTrackLocked() {
        val track = playTrack ?: return
        playTrack = null
        try {
            if (track.playState == AudioTrack.PLAYSTATE_PLAYING) {
                track.pause()
                track.flush()
                track.stop()
            }
        } catch (_: Throwable) {
        }
        try {
            track.release()
        } catch (_: Throwable) {
        }
    }

    private fun computeRms(samples: ShortArray, count: Int): Double {
        if (count <= 0) return 0.0
        var sumSq = 0.0
        for (i in 0 until count) {
            val s = samples[i].toDouble()
            sumSq += s * s
        }
        return sqrt(sumSq / count)
    }

    companion object {
        private const val TAG = "OnlineVoiceChat"
        const val TARGET_SAMPLE_RATE = 8000
        private const val WIDEBAND_SAMPLE_RATE = 16000
        private const val CHUNK_DURATION_MS = 650
        private const val VOICE_RMS_THRESHOLD = 680.0
        private const val MIN_SPEAKING_STATE_PUSH_MS = 2_500L
        private const val ECHO_TAIL_MS = 480L
        private const val LOUDSPEAKER_PLAYBACK_GAIN = 0.68f
        private const val EARPIECE_PLAYBACK_GAIN = 0.95f

        private const val MULAW_BIAS = 0x84
        private const val MULAW_MAX = 0x7FFF

        fun downsample2xTo8k(pcm16k: ShortArray, count: Int = pcm16k.size): ShortArray {
            val outSize = (count.coerceAtMost(pcm16k.size)) / 2
            if (outSize <= 0) return ShortArray(0)
            return ShortArray(outSize) { i ->
                val a = pcm16k[i * 2].toInt()
                val b = pcm16k[i * 2 + 1].toInt()
                ((a + b) / 2).toShort()
            }
        }

        fun upsample8kTo16k(pcm8k: ShortArray): ShortArray {
            if (pcm8k.isEmpty()) return ShortArray(0)
            val out = ShortArray(pcm8k.size * 2)
            for (i in pcm8k.indices) {
                val cur = pcm8k[i].toInt()
                val next = if (i + 1 < pcm8k.size) pcm8k[i + 1].toInt() else cur
                out[i * 2] = cur.toShort()
                out[i * 2 + 1] = ((cur + next) / 2).toShort()
            }
            return out
        }

        fun linearToMuLaw(sample: Short): Byte {
            var pcm = sample.toInt()
            val sign = (pcm shr 8) and 0x80
            if (sign != 0) pcm = -pcm
            if (pcm > MULAW_MAX) pcm = MULAW_MAX
            pcm += MULAW_BIAS
            var exponent = 7
            var expMask = 0x4000
            while ((pcm and expMask) == 0 && exponent > 0) {
                exponent--
                expMask = expMask shr 1
            }
            val mantissa = (pcm shr (exponent + 3)) and 0x0F
            return (sign or (exponent shl 4) or mantissa).inv().toByte()
        }

        fun muLawToLinear(muLawByte: Byte): Short {
            val u = muLawByte.toInt().inv() and 0xFF
            val sign = u and 0x80
            val exponent = (u shr 4) and 0x07
            val mantissa = u and 0x0F
            var sample = ((mantissa shl 3) + MULAW_BIAS) shl exponent
            sample -= MULAW_BIAS
            return (if (sign != 0) -sample else sample).toShort()
        }
    }
}
