package com.cwmoriarty.brownblaster.audio

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.media.AudioAttributes
import android.media.AudioFocusRequest
import android.media.AudioFormat
import android.media.AudioManager
import android.media.AudioTrack
import android.os.Build
import android.os.Process
import android.os.SystemClock
import android.util.Log
import androidx.core.content.ContextCompat
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlin.math.PI
import kotlin.math.ceil
import kotlin.math.cos
import kotlin.math.max
import kotlin.math.roundToInt
import kotlin.random.Random

enum class AppThemeMode(val storageValue: String) {
    SYSTEM("system"),
    LIGHT("light"),
    DARK("dark");

    val next: AppThemeMode
        get() = when (this) {
            SYSTEM -> DARK
            DARK -> LIGHT
            LIGHT -> SYSTEM
        }

    companion object {
        fun fromStorage(raw: String?): AppThemeMode =
            entries.firstOrNull { it.storageValue == raw } ?: SYSTEM
    }
}

data class BrownBlasterUiState(
    val isPlaying: Boolean = false,
    val volume: Float = BrownBandCurve.DEFAULT_VOLUME,
    val bandGains: List<Float> = BrownBandCurve.defaultBandGains.toList(),
    val remainingSeconds: Int = 0,
    val playbackError: String? = null,
    val spectrumLevels: List<Float> = List(SpectrumAnalyzer.POINT_COUNT) { 0.0f },
    val themeMode: AppThemeMode = AppThemeMode.SYSTEM,
    val isCastingExternally: Boolean = false,
    val isKerfMode: Boolean = false,
    val kerfBlock: List<Float> = KerfBlockSculptor.defaultBlock().toList(),
    val kerfTool: KerfSculptTool = KerfSculptTool.CARVE,
    val kerfWaveFamily: KerfWaveFamily = KerfWaveFamily.BEND,
    val kerfScale: KerfScale = KerfScale.MINOR_PENT,
    val kerfStrike: Float = 0.48f,
    val kerfBore: Float = 0.58f,
    val kerfDrift: Float = 0.42f,
    val kerfBpm: Float = 112.0f,
    val kerfSequencerRunning: Boolean = true,
    val kerfSequence: List<Int> = KerfDsp.defaultSequenceBytes.toList(),
    val kerfCurrentStep: Int = 0,
    val kerfStatusFlash: String? = null,
    val kerfGestureLoopEnabled: Boolean = false,
    val kerfGestureTrail: List<KerfGesturePoint> = emptyList(),
    val kerfGestureCursor: Pair<Float, Float>? = null,
) {
    val allBandsAtMinimum: Boolean
        get() = bandGains.all { it <= BrownBandCurve.MUTE_THRESHOLD_DB }
}

class BrownNoiseEngine(context: Context) {
    companion object {
        private const val TAG = "BrownNoiseEngine"
        private const val PREFS_NAME = "brownblaster_prefs"
        private const val KEY_BAND_GAINS = "band_gains"
        private const val KEY_VOLUME = "volume"
        private const val KEY_THEME = "theme_mode"
        private const val CHUNK_FRAMES = 512
    }

    private val appContext = context.applicationContext
    private val prefs = appContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
    private val audioManager = appContext.getSystemService(Context.AUDIO_SERVICE) as AudioManager
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)

    private val initialGains: FloatArray = loadSavedBandGains()
    private val initialVolume: Float = prefs.getFloat(KEY_VOLUME, BrownBandCurve.DEFAULT_VOLUME).coerceIn(0f, 1f)
    private val initialTheme: AppThemeMode = AppThemeMode.fromStorage(prefs.getString(KEY_THEME, null))

    private val dsp = BrownNoiseDsp(initialGainsDB = initialGains, sampleRate = BrownBandCurve.SAMPLE_RATE)
    private val spectrumAnalyzer = SpectrumAnalyzer(sampleRate = BrownBandCurve.SAMPLE_RATE)

    val castProvider = GoogleCastProvider(appContext) { connected ->
        scope.launch {
            onCastConnectionChanged(connected)
        }
    }
    val router = AudioOutputRouter(appContext, castProvider)

    private val _uiState = MutableStateFlow(
        BrownBlasterUiState(
            isPlaying = false,
            volume = initialVolume,
            bandGains = initialGains.toList(),
            themeMode = initialTheme,
        ),
    )
    val uiState: StateFlow<BrownBlasterUiState> = _uiState.asStateFlow()

    @Volatile private var audioThread: Thread? = null
    @Volatile private var audioRunning = false
    private val audioLifecycleLock = Any()

    private var fadeMultiplier = 0.0f
    private var fadeJob: Job? = null
    private var sleepJob: Job? = null
    private var spectrumJob: Job? = null
    private var kerfTickJob: Job? = null
    private var kerfFlashJob: Job? = null
    private var kerfBlockArray = KerfBlockSculptor.defaultBlock()
    private var kerfSequenceArray = KerfDsp.defaultSequenceBytes.copyOf()
    private val kerfTrailList = mutableListOf<KerfGesturePoint>()
    private var kerfGesturePlaybackIndex = 0
    private var sleepDeadlineElapsedMs: Long? = null
    private var isSleepFadingOut = false
    private var wasPlayingBeforeFocusLoss = false
    private var duckMultiplier = 1.0f
    private var noisyReceiverRegistered = false

    private val focusChangeListener = AudioManager.OnAudioFocusChangeListener { change ->
        scope.launch {
            handleAudioFocusChange(change)
        }
    }

    private val audioAttributes = AudioAttributes.Builder()
        .setUsage(AudioAttributes.USAGE_MEDIA)
        .setContentType(AudioAttributes.CONTENT_TYPE_MUSIC)
        .build()

    private val audioFocusRequest = AudioFocusRequest.Builder(AudioManager.AUDIOFOCUS_GAIN)
        .setAudioAttributes(audioAttributes)
        .setAcceptsDelayedFocusGain(false)
        .setWillPauseWhenDucked(false)
        .setOnAudioFocusChangeListener(focusChangeListener)
        .build()

    private val noisyReceiver = object : BroadcastReceiver() {
        override fun onReceive(ctx: Context?, intent: Intent?) {
            if (intent?.action == AudioManager.ACTION_AUDIO_BECOMING_NOISY) {
                scope.launch {
                    if (_uiState.value.isPlaying && !_uiState.value.isCastingExternally) {
                        stop(fadeDurationSec = 0.15)
                    }
                }
            }
        }
    }

    fun togglePlayback() {
        if (_uiState.value.isPlaying) {
            stop(fadeDurationSec = 0.15)
        } else {
            start()
        }
    }

    fun start() {
        val casting = _uiState.value.isCastingExternally
        if (!casting) {
            val focusResult = audioManager.requestAudioFocus(audioFocusRequest)
            if (focusResult != AudioManager.AUDIOFOCUS_REQUEST_GRANTED) {
                _uiState.update { it.copy(playbackError = "Audio focus denied", isPlaying = false) }
                return
            }
            registerNoisyReceiver()
            try {
                startAudioThread()
            } catch (t: Throwable) {
                Log.e(TAG, "AudioTrack start failed", t)
                _uiState.update { it.copy(playbackError = t.message ?: "Audio failed", isPlaying = false) }
                return
            }
        }

        duckMultiplier = 1.0f
        isSleepFadingOut = false
        _uiState.update { it.copy(isPlaying = true, playbackError = null) }
        pushCastState()
        updateForegroundService(shouldRun = true)
        rampFade(target = 1.0f, durationSec = 0.15, stopOnZero = false)
    }

    fun stop(fadeDurationSec: Double = 0.15) {
        clearSleepTimer()
        isSleepFadingOut = false
        _uiState.update { it.copy(isPlaying = false) }
        pushCastState()
        rampFade(target = 0.0f, durationSec = fadeDurationSec, stopOnZero = true)
    }

    fun setBandGain(gain: Float, index: Int) {
        val current = _uiState.value.bandGains
        if (index !in current.indices) return
        val clamped = gain.coerceIn(BrownBandCurve.MIN_GAIN_DB, BrownBandCurve.MAX_GAIN_DB)
        if (current[index] == clamped) return

        val updated = current.toMutableList()
        updated[index] = clamped
        val arr = updated.toFloatArray()
        dsp.setTargetGains(arr)
        saveBandGains(arr)
        _uiState.update { it.copy(bandGains = updated) }
        pushCastState()
    }

    fun setVolume(volume: Float) {
        val clamped = volume.coerceIn(0.0f, 1.0f)
        if (_uiState.value.volume == clamped) return
        prefs.edit().putFloat(KEY_VOLUME, clamped).apply()
        _uiState.update { it.copy(volume = clamped) }
        applyMasterGain()
        pushCastState()
    }

    fun cycleThemeMode() {
        val next = _uiState.value.themeMode.next
        prefs.edit().putString(KEY_THEME, next.storageValue).apply()
        _uiState.update { it.copy(themeMode = next) }
    }

    fun addSleepMinutes(minutes: Int) {
        if (minutes <= 0) return
        val now = SystemClock.elapsedRealtime()
        val maxMs = 99L * 3600L * 1000L
        val base = sleepDeadlineElapsedMs?.let { max(it, now) } ?: now
        val updatedDeadline = minOf(base + minutes * 60_000L, now + maxMs)
        sleepDeadlineElapsedMs = updatedDeadline
        val remaining = max(0, ceil((updatedDeadline - now) / 1000.0).toInt())
        _uiState.update { it.copy(remainingSeconds = remaining) }
        pushCastState()

        if (isSleepFadingOut && _uiState.value.isPlaying) {
            isSleepFadingOut = false
            rampFade(target = 1.0f, durationSec = 0.15, stopOnZero = false)
        }

        if (sleepJob != null) return
        sleepJob = scope.launch {
            while (isActive) {
                delay(250L)
                val deadline = sleepDeadlineElapsedMs ?: return@launch
                val left = max(0, ceil((deadline - SystemClock.elapsedRealtime()) / 1000.0).toInt())
                if (_uiState.value.remainingSeconds != left) {
                    _uiState.update { it.copy(remainingSeconds = left) }
                    pushCastState()
                }
                if (left == 0) {
                    finishSleepTimer()
                    return@launch
                }
            }
        }
    }

    fun clearSleepTimer() {
        sleepJob?.cancel()
        sleepJob = null
        sleepDeadlineElapsedMs = null
        if (_uiState.value.remainingSeconds != 0) {
            _uiState.update { it.copy(remainingSeconds = 0) }
            pushCastState()
        }
    }

    fun setSpectrumMonitoring(enabled: Boolean) {
        dsp.setCaptureEnabled(enabled)
        if (enabled) {
            if (spectrumJob != null) return
            spectrumJob = scope.launch(Dispatchers.Default) {
                while (isActive) {
                    val st = _uiState.value
                    val activeGain = if (audioRunning && !st.isCastingExternally) {
                        st.volume * fadeMultiplier * duckMultiplier
                    } else if (st.isPlaying && st.isCastingExternally) {
                        // When casting, keep subtle preview decay since local audio thread is muted
                        0.0f
                    } else {
                        0.0f
                    }
                    val levels = spectrumAnalyzer.compute(dsp, activeGain)
                    _uiState.update { it.copy(spectrumLevels = levels) }
                    delay(33L) // ~30 fps
                }
            }
        } else {
            spectrumJob?.cancel()
            spectrumJob = null
            dsp.clearRingBuffer()
            spectrumAnalyzer.reset()
            _uiState.update { it.copy(spectrumLevels = List(SpectrumAnalyzer.POINT_COUNT) { 0.0f }) }
        }
    }

    // MARK: - Hidden Kerf Synth Controls

    fun enterKerfMode() {
        val st = _uiState.value
        if (st.isKerfMode) return
        clearSleepTimer()
        dsp.kerfDsp.setBlock(kerfBlockArray)
        dsp.kerfDsp.setSequenceBytes(kerfSequenceArray)
        dsp.kerfDsp.setWaveFamily(st.kerfWaveFamily)
        dsp.kerfDsp.setScale(st.kerfScale)
        dsp.kerfDsp.setStrike(st.kerfStrike)
        dsp.kerfDsp.setBore(st.kerfBore)
        dsp.kerfDsp.setDrift(st.kerfDrift)
        dsp.kerfDsp.setBpm(st.kerfBpm)
        dsp.kerfDsp.setSequencerRunning(st.kerfSequencerRunning)
        dsp.setKerfEnabled(true)
        _uiState.update { it.copy(isKerfMode = true) }
        flashKerfLcd("CrF")
        startKerfUiTick()
        if (!st.isPlaying) {
            start()
        } else {
            updateForegroundService(shouldRun = true)
        }
    }

    fun exitKerfMode() {
        if (!_uiState.value.isKerfMode) return
        stop(fadeDurationSec = 0.15)
        kerfTickJob?.cancel()
        kerfTickJob = null
        kerfFlashJob?.cancel()
        kerfFlashJob = null
        dsp.setKerfEnabled(false)
        dsp.kerfDsp.resetAudioState()
        _uiState.update {
            it.copy(
                isKerfMode = false,
                kerfStatusFlash = null,
                kerfGestureCursor = null,
            )
        }
    }

    fun setKerfTool(tool: KerfSculptTool) {
        _uiState.update { it.copy(kerfTool = tool) }
        flashKerfLcd(tool.lcdCode)
    }

    fun setKerfWaveFamily(family: KerfWaveFamily) {
        dsp.kerfDsp.setWaveFamily(family)
        _uiState.update { it.copy(kerfWaveFamily = family) }
        flashKerfLcd(family.lcdCode)
    }

    fun cycleKerfScale() {
        val next = _uiState.value.kerfScale.next()
        dsp.kerfDsp.setScale(next)
        _uiState.update { it.copy(kerfScale = next) }
        flashKerfLcd(next.lcdCode)
    }

    fun setKerfStrike(value: Float) {
        val clamped = value.coerceIn(0f, 1f)
        dsp.kerfDsp.setStrike(clamped)
        _uiState.update { it.copy(kerfStrike = clamped) }
    }

    fun setKerfBore(value: Float) {
        val clamped = value.coerceIn(0f, 1f)
        dsp.kerfDsp.setBore(clamped)
        _uiState.update { it.copy(kerfBore = clamped) }
    }

    fun setKerfDrift(value: Float) {
        val clamped = value.coerceIn(0f, 1f)
        dsp.kerfDsp.setDrift(clamped)
        _uiState.update { it.copy(kerfDrift = clamped) }
    }

    fun setKerfBpm(bpm: Float) {
        val clamped = bpm.coerceIn(56f, 184f)
        dsp.kerfDsp.setBpm(clamped)
        _uiState.update { it.copy(kerfBpm = clamped) }
    }

    fun toggleKerfSequencer() {
        val next = !_uiState.value.kerfSequencerRunning
        dsp.kerfDsp.setSequencerRunning(next)
        _uiState.update { it.copy(kerfSequencerRunning = next) }
        flashKerfLcd(if (next) "SEq" else "FrEE")
    }

    fun beginKerfSculptStroke() {
        if (_uiState.value.kerfGestureLoopEnabled) {
            kerfTrailList.clear()
            kerfGesturePlaybackIndex = 0
            _uiState.update { it.copy(kerfGestureTrail = emptyList()) }
        }
    }

    fun sculptKerfBlock(u: Float, v: Float, deltaX: Float) {
        val st = _uiState.value
        val updated = kerfBlockArray.copyOf()
        KerfBlockSculptor.apply(
            tool = st.kerfTool,
            u = u,
            v = v,
            deltaX = deltaX,
            strength = 0.42f,
            block = updated,
        )
        kerfBlockArray = updated
        dsp.kerfDsp.setBlock(updated)
        if (st.kerfGestureLoopEnabled && kerfTrailList.size < 72) {
            kerfTrailList.add(KerfGesturePoint(u = u, v = v, tool = st.kerfTool))
        }
        _uiState.update {
            it.copy(
                kerfBlock = updated.toList(),
                kerfGestureCursor = u to v,
                kerfGestureTrail = if (st.kerfGestureLoopEnabled) kerfTrailList.toList() else it.kerfGestureTrail,
            )
        }
    }

    fun endKerfSculptStroke() {
        if (!_uiState.value.kerfGestureLoopEnabled) {
            _uiState.update { it.copy(kerfGestureCursor = null) }
        }
    }

    fun resetKerfBlock() {
        kerfTrailList.clear()
        kerfGesturePlaybackIndex = 0
        val fresh = KerfBlockSculptor.defaultBlock()
        kerfBlockArray = fresh
        dsp.kerfDsp.setBlock(fresh)
        _uiState.update {
            it.copy(
                kerfBlock = fresh.toList(),
                kerfGestureTrail = emptyList(),
                kerfGestureCursor = null,
            )
        }
        flashKerfLcd("rSt")
    }

    fun toggleKerfGestureLoop() {
        val next = !_uiState.value.kerfGestureLoopEnabled
        if (!next) {
            kerfTrailList.clear()
            kerfGesturePlaybackIndex = 0
            _uiState.update {
                it.copy(
                    kerfGestureLoopEnabled = false,
                    kerfGestureTrail = emptyList(),
                    kerfGestureCursor = null,
                )
            }
            flashKerfLcd("HoLd")
        } else {
            _uiState.update { it.copy(kerfGestureLoopEnabled = true) }
            flashKerfLcd("Loop")
        }
    }

    fun toggleKerfPin(step: Int, bit: Int) {
        if (step !in kerfSequenceArray.indices || bit !in 0..7) return
        kerfSequenceArray[step] = (kerfSequenceArray[step] xor (1 shl bit)) and 0xFF
        dsp.kerfDsp.setSequenceBytes(kerfSequenceArray)
        _uiState.update { it.copy(kerfSequence = kerfSequenceArray.toList()) }
    }

    fun clearKerfSequence() {
        kerfSequenceArray = IntArray(KerfDsp.STEP_COUNT)
        dsp.kerfDsp.setSequenceBytes(kerfSequenceArray)
        _uiState.update { it.copy(kerfSequence = kerfSequenceArray.toList()) }
        flashKerfLcd("CLr")
    }

    fun triggerKerfNote(degree: Int) {
        if (!_uiState.value.isPlaying) {
            start()
        }
        dsp.kerfDsp.triggerPadNote(degree)
    }

    fun randomizeKerfPatch() {
        val bytes = IntArray(KerfDsp.STEP_COUNT)
        for (s in 0 until KerfDsp.STEP_COUNT) {
            if (s == 0 || Random.nextDouble() < 0.72) {
                val deg = Random.nextInt(0, 8)
                val oct = if (Random.nextDouble() < 0.28) (1 shl 3) else 0
                val acc = if (s % 4 == 0 || Random.nextDouble() < 0.25) (1 shl 4) else 0
                val gate = 1 shl 5
                val morph = if (Random.nextDouble() < 0.30) (1 shl 6) else 0
                val cut = if (Random.nextDouble() < 0.16) (1 shl 7) else 0
                bytes[s] = deg or oct or acc or gate or morph or cut
            }
        }
        kerfSequenceArray = bytes
        dsp.kerfDsp.setSequenceBytes(bytes)

        val block = KerfBlockSculptor.defaultBlock()
        val tools = listOf(
            KerfSculptTool.CARVE,
            KerfSculptTool.PULL,
            KerfSculptTool.PINCH,
            KerfSculptTool.TWIST,
        )
        repeat(4) {
            val t = tools[Random.nextInt(tools.size)]
            KerfBlockSculptor.apply(
                tool = t,
                u = 0.12f + Random.nextFloat() * 0.76f,
                v = -0.85f + Random.nextFloat() * 1.70f,
                deltaX = -1f + Random.nextFloat() * 2f,
                strength = 0.65f,
                block = block,
            )
        }
        kerfBlockArray = block
        dsp.kerfDsp.setBlock(block)
        _uiState.update {
            it.copy(
                kerfSequence = bytes.toList(),
                kerfBlock = block.toList(),
            )
        }
        flashKerfLcd("rnd")
    }

    fun flashKerfLcd(code: String) {
        kerfFlashJob?.cancel()
        _uiState.update { it.copy(kerfStatusFlash = code) }
        kerfFlashJob = scope.launch {
            delay(900L)
            _uiState.update { it.copy(kerfStatusFlash = null) }
        }
    }

    private fun startKerfUiTick() {
        kerfTickJob?.cancel()
        kerfTickJob = scope.launch {
            while (isActive) {
                val st = _uiState.value
                if (!st.isKerfMode) return@launch
                val step = dsp.kerfDsp.currentPlayingStep
                var updatedBlockList: List<Float>? = null
                var updatedCursor: Pair<Float, Float>? = null

                if (st.kerfGestureLoopEnabled && kerfTrailList.isNotEmpty() && st.isPlaying) {
                    val pt = kerfTrailList[kerfGesturePlaybackIndex % kerfTrailList.size]
                    kerfGesturePlaybackIndex = (kerfGesturePlaybackIndex + 1) % kerfTrailList.size
                    val nextBlock = kerfBlockArray.copyOf()
                    KerfBlockSculptor.apply(
                        tool = pt.tool,
                        u = pt.u,
                        v = pt.v,
                        deltaX = 0.2f,
                        strength = 0.16f,
                        block = nextBlock,
                    )
                    kerfBlockArray = nextBlock
                    dsp.kerfDsp.setBlock(nextBlock)
                    updatedBlockList = nextBlock.toList()
                    updatedCursor = pt.u to pt.v
                }

                if (st.kerfCurrentStep != step || updatedBlockList != null) {
                    _uiState.update { cur ->
                        cur.copy(
                            kerfCurrentStep = step,
                            kerfBlock = updatedBlockList ?: cur.kerfBlock,
                            kerfGestureCursor = updatedCursor ?: cur.kerfGestureCursor,
                        )
                    }
                }
                delay(33L) // ~30 fps
            }
        }
    }

    private fun finishSleepTimer() {
        clearSleepTimer()
        if (!_uiState.value.isPlaying) return
        isSleepFadingOut = true
        rampFade(target = 0.0f, durationSec = 5.0, stopOnZero = true)
    }

    private fun rampFade(target: Float, durationSec: Double, stopOnZero: Boolean) {
        fadeJob?.cancel()
        val startVal = fadeMultiplier
        val steps = max(1, (durationSec / 0.015).roundToInt())
        val stepMs = max(1L, ((durationSec * 1000.0) / steps).toLong())

        fadeJob = scope.launch {
            for (step in 1..steps) {
                delay(stepMs)
                val progress = step.toFloat() / steps.toFloat()
                val eased = (0.5 - 0.5 * cos(progress * PI)).toFloat()
                fadeMultiplier = startVal + (target - startVal) * eased
                applyMasterGain()
            }
            fadeMultiplier = target
            applyMasterGain()

            if (stopOnZero && target == 0.0f) {
                isSleepFadingOut = false
                _uiState.update { it.copy(isPlaying = false) }
                stopAudioThread()
                unregisterNoisyReceiver()
                audioManager.abandonAudioFocusRequest(audioFocusRequest)
                pushCastState()
                updateForegroundService(shouldRun = false)
            }
        }
    }

    private fun applyMasterGain() {
        val st = _uiState.value
        val effective = if (st.isCastingExternally) {
            0.0f
        } else {
            st.volume * fadeMultiplier * duckMultiplier
        }
        dsp.setTargetOutputGain(effective)
    }

    private fun onCastConnectionChanged(connected: Boolean) {
        _uiState.update { it.copy(isCastingExternally = connected) }
        router.refreshRoute()
        applyMasterGain()
        if (connected) {
            stopAudioThread()
        } else if (_uiState.value.isPlaying) {
            runCatching { startAudioThread() }
        }
        pushCastState()
    }

    private fun pushCastState() {
        val st = _uiState.value
        castProvider.sendCastState(
            isPlaying = st.isPlaying,
            volume = st.volume,
            bandGains = st.bandGains.toFloatArray(),
            remainingSeconds = st.remainingSeconds,
        )
    }

    private fun handleAudioFocusChange(change: Int) {
        when (change) {
            AudioManager.AUDIOFOCUS_LOSS -> {
                wasPlayingBeforeFocusLoss = false
                if (_uiState.value.isPlaying) {
                    stop(fadeDurationSec = 0.15)
                }
            }
            AudioManager.AUDIOFOCUS_LOSS_TRANSIENT -> {
                wasPlayingBeforeFocusLoss = _uiState.value.isPlaying
                if (_uiState.value.isPlaying) {
                    fadeJob?.cancel()
                    fadeMultiplier = 0.0f
                    applyMasterGain()
                    stopAudioThread()
                    _uiState.update { it.copy(isPlaying = false) }
                    updateForegroundService(shouldRun = false)
                }
            }
            AudioManager.AUDIOFOCUS_LOSS_TRANSIENT_CAN_DUCK -> {
                duckMultiplier = 0.25f
                applyMasterGain()
            }
            AudioManager.AUDIOFOCUS_GAIN -> {
                duckMultiplier = 1.0f
                applyMasterGain()
                if (wasPlayingBeforeFocusLoss && !_uiState.value.isPlaying) {
                    wasPlayingBeforeFocusLoss = false
                    start()
                }
            }
        }
    }

    private fun startAudioThread() {
        synchronized(audioLifecycleLock) {
            if (audioRunning && audioThread?.isAlive == true) return
            audioRunning = true

            val sampleRate = BrownBandCurve.SAMPLE_RATE.toInt()
            val minBufBytes = AudioTrack.getMinBufferSize(
                sampleRate,
                AudioFormat.CHANNEL_OUT_STEREO,
                AudioFormat.ENCODING_PCM_FLOAT,
            ).coerceAtLeast(CHUNK_FRAMES * 2 * 4)
            val bufferBytes = max(minBufBytes, CHUNK_FRAMES * 2 * 4 * 2)

            val trackBuilder = AudioTrack.Builder()
                .setAudioAttributes(audioAttributes)
                .setAudioFormat(
                    AudioFormat.Builder()
                        .setSampleRate(sampleRate)
                        .setChannelMask(AudioFormat.CHANNEL_OUT_STEREO)
                        .setEncoding(AudioFormat.ENCODING_PCM_FLOAT)
                        .build(),
                )
                .setTransferMode(AudioTrack.MODE_STREAM)
                .setBufferSizeInBytes(bufferBytes)
                .setPerformanceMode(AudioTrack.PERFORMANCE_MODE_LOW_LATENCY)

            val track = trackBuilder.build()
            if (track.state != AudioTrack.STATE_INITIALIZED) {
                audioRunning = false
                track.release()
                throw IllegalStateException("AudioTrack failed to initialize")
            }

            val worker = Thread(
                {
                    Process.setThreadPriority(Process.THREAD_PRIORITY_URGENT_AUDIO)
                    val interleaved = FloatArray(CHUNK_FRAMES * 2)
                    try {
                        track.play()
                        while (audioRunning) {
                            dsp.renderInterleaved(interleaved, CHUNK_FRAMES)
                            val written = track.write(
                                interleaved,
                                0,
                                interleaved.size,
                                AudioTrack.WRITE_BLOCKING,
                            )
                            if (written < 0) {
                                Log.w(TAG, "AudioTrack write returned $written")
                                break
                            }
                        }
                    } catch (t: Throwable) {
                        Log.e(TAG, "Audio render thread error", t)
                    } finally {
                        runCatching { track.pause() }
                        runCatching { track.flush() }
                        runCatching { track.stop() }
                        runCatching { track.release() }
                    }
                },
                "BrownBlaster-AudioDSP",
            )
            audioThread = worker
            worker.start()
        }
    }

    private fun stopAudioThread() {
        val threadToJoin: Thread?
        synchronized(audioLifecycleLock) {
            audioRunning = false
            threadToJoin = audioThread
            audioThread = null
        }
        if (threadToJoin != null && threadToJoin !== Thread.currentThread()) {
            runCatching { threadToJoin.join(350L) }
        }
    }

    private fun updateForegroundService(shouldRun: Boolean) {
        val intent = Intent(appContext, BrownNoisePlaybackService::class.java).apply {
            action = if (shouldRun) {
                BrownNoisePlaybackService.ACTION_START_OR_UPDATE
            } else {
                BrownNoisePlaybackService.ACTION_STOP
            }
        }
        runCatching {
            if (shouldRun) {
                ContextCompat.startForegroundService(appContext, intent)
            } else {
                appContext.startService(intent)
            }
        }.onFailure { t ->
            Log.w(TAG, "Foreground service update skipped: ${t.message}")
        }
    }

    private fun registerNoisyReceiver() {
        if (noisyReceiverRegistered) return
        val filter = IntentFilter(AudioManager.ACTION_AUDIO_BECOMING_NOISY)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            appContext.registerReceiver(noisyReceiver, filter, Context.RECEIVER_NOT_EXPORTED)
        } else {
            appContext.registerReceiver(noisyReceiver, filter)
        }
        noisyReceiverRegistered = true
    }

    private fun unregisterNoisyReceiver() {
        if (!noisyReceiverRegistered) return
        runCatching { appContext.unregisterReceiver(noisyReceiver) }
        noisyReceiverRegistered = false
    }

    private fun loadSavedBandGains(): FloatArray {
        val raw = prefs.getString(KEY_BAND_GAINS, null) ?: return BrownBandCurve.defaultBandGains.copyOf()
        val parts = raw.split(",")
        if (parts.size != BrownBandCurve.BAND_COUNT) return BrownBandCurve.defaultBandGains.copyOf()
        return FloatArray(BrownBandCurve.BAND_COUNT) { idx ->
            parts[idx].toFloatOrNull()
                ?.coerceIn(BrownBandCurve.MIN_GAIN_DB, BrownBandCurve.MAX_GAIN_DB)
                ?: BrownBandCurve.defaultBandGains[idx]
        }
    }

    private fun saveBandGains(gains: FloatArray) {
        prefs.edit().putString(KEY_BAND_GAINS, gains.joinToString(",")).apply()
    }
}
