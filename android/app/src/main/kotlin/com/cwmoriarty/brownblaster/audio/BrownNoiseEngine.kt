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
import java.util.Locale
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
    val kerfPlaitsEngine: KerfPlaitsEngine = KerfPlaitsEngine.VIRTUAL_ANALOG,
    val kerfEightBitEngine: KerfEightBitEngine = KerfEightBitEngine.NES_PULSE,
    val kerfScale: KerfScale = KerfScale.MINOR_PENT,
    val kerfStrike: Float = 0.48f,
    val kerfBore: Float = 0.58f,
    val kerfDrift: Float = 0.42f,
    val kerfDecay: Float = 0.52f,
    val kerfBpm: Float = 94.0f,
    val kerfSequencerRunning: Boolean = true,
    val kerfPattern: KerfPatternPreset = KerfPatternPreset.BACH_C_MINOR_FUGUE,
    val kerfFXSlots: List<KerfFXSlotState> = KerfFXSlotState.defaults(),
    val kerfCurrentStep: Int = 0,
    val kerfStatusFlash: String? = null,
    val kerfStatusUnit: String? = null,
    val kerfSwing: Int = 0, // 0..128
    val kerfTuringAmount: Int = 0, // 0 (locked) .. 128 (pure randomness)
    val kerfTuringLockedLoop: Boolean = false,
    val kerfTuringDisplaySteps: List<Pair<Int?, Int?>>? = null,
    val kerfArpMode: KerfArpMode = KerfArpMode.OFF,
    val kerfArpLatch: Boolean = true,
    val kerfArpLatchedNotes: Set<Int> = emptySet(),
    val kerfArpPlayingNote: Int = -1,
    val kerfOctaveShift: Int = 0, // -2..2
    val kerfGestureLoopEnabled: Boolean = false,
    val kerfGestureTrail: List<KerfGesturePoint> = emptyList(),
    val kerfGestureCursor: Pair<Float, Float>? = null,
) {
    val allBandsAtMinimum: Boolean
        get() = bandGains.all { it <= BrownBandCurve.MUTE_THRESHOLD_DB }

    val activeKerfFXCount: Int
        get() = kerfFXSlots.count { it.isEnabled }

    val powerVolumeDialValue: Float
        get() = if (isPlaying) volume else 0.0f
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
    val midiManager = KerfMidiManager(appContext, dsp.kerfDsp)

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
    private val kerfTrailList = mutableListOf<KerfGesturePoint>()
    private var kerfGesturePlaybackIndex = 0
    private var kerfMidiSculptU = 0.5f
    private var lastNonZeroVolume = if (initialVolume >= 0.15f) initialVolume else BrownBandCurve.DEFAULT_VOLUME
    private var sleepDeadlineElapsedMs: Long? = null

    init {
        configureMidiCallbacks()
    }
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
        if (_uiState.value.volume < 0.06f) {
            setVolume(max(0.35f, lastNonZeroVolume))
        }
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
        if (_uiState.value.isKerfMode) {
            midiManager.sendAllNotesOffAndStop(sendStop = true)
        }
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
        if (clamped >= 0.12f) {
            lastNonZeroVolume = clamped
        }
        if (_uiState.value.volume == clamped) return
        prefs.edit().putFloat(KEY_VOLUME, clamped).apply()
        _uiState.update { it.copy(volume = clamped) }
        applyMasterGain()
        pushCastState()
    }

    /** Handles the Braun rotary power-volume dial: powers off easily at zero and clicks on past the dead zone. */
    fun setPowerVolumeFromDial(rawValue: Float) {
        val clamped = rawValue.coerceIn(0.0f, 1.0f)
        if (clamped <= 0.001f) {
            if (_uiState.value.isPlaying) {
                stop(fadeDurationSec = 0.15)
            }
        } else {
            setVolume(clamped)
            if (!_uiState.value.isPlaying) {
                start()
            }
        }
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
                        BrownBandCurve.audioTaperGain(st.volume) * fadeMultiplier * duckMultiplier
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
        dsp.kerfDsp.setWaveFamily(st.kerfWaveFamily)
        dsp.kerfDsp.setPlaitsEngine(st.kerfPlaitsEngine)
        dsp.kerfDsp.setEightBitEngine(st.kerfEightBitEngine)
        dsp.kerfDsp.setScale(st.kerfScale)
        dsp.kerfDsp.setStrike(st.kerfStrike)
        dsp.kerfDsp.setBore(st.kerfBore)
        dsp.kerfDsp.setDrift(st.kerfDrift)
        dsp.kerfDsp.setDecay(st.kerfDecay)
        dsp.kerfDsp.setBpm(st.kerfBpm)
        dsp.kerfDsp.setSwing(st.kerfSwing)
        dsp.kerfDsp.setTuringAmount(st.kerfTuringAmount)
        dsp.kerfDsp.setArpMode(st.kerfArpMode)
        dsp.kerfDsp.setArpLatch(st.kerfArpLatch)
        dsp.kerfDsp.setPattern(st.kerfPattern)
        dsp.kerfDsp.setSequencerRunning(st.kerfSequencerRunning)
        dsp.kerfDsp.fxChain.syncSlots(st.kerfFXSlots)
        dsp.setKerfEnabled(true)
        midiManager.startIfNeeded()
        _uiState.update { it.copy(isKerfMode = true) }
        flashKerfLcd(st.kerfPattern.lcdCode)
        startKerfUiTick()
        if (!st.isPlaying) {
            start()
        } else {
            updateForegroundService(shouldRun = true)
        }
    }

    fun exitKerfMode() {
        if (!_uiState.value.isKerfMode) return
        midiManager.sendAllNotesOffAndStop(sendStop = true)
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
                kerfStatusUnit = null,
                kerfGestureCursor = null,
                kerfArpLatchedNotes = emptySet(),
                kerfArpPlayingNote = -1,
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
        val code = when (family) {
            KerfWaveFamily.HAIR -> _uiState.value.kerfPlaitsEngine.lcdCode
            KerfWaveFamily.EIGHT_BIT -> _uiState.value.kerfEightBitEngine.lcdCode
            else -> family.lcdCode
        }
        flashKerfLcd(code)
    }

    /** Tapping "Hair": enters Mutable Plaits mode if not active, or cycles to the next Plaits engine. */
    fun selectOrCycleHairEngine() {
        val st = _uiState.value
        if (st.kerfWaveFamily != KerfWaveFamily.HAIR) {
            dsp.kerfDsp.setWaveFamily(KerfWaveFamily.HAIR)
            dsp.kerfDsp.setPlaitsEngine(st.kerfPlaitsEngine)
            _uiState.update { it.copy(kerfWaveFamily = KerfWaveFamily.HAIR) }
            flashKerfLcd(st.kerfPlaitsEngine.lcdCode)
        } else {
            val next = st.kerfPlaitsEngine.next()
            dsp.kerfDsp.setPlaitsEngine(next)
            _uiState.update { it.copy(kerfPlaitsEngine = next) }
            flashKerfLcd(next.lcdCode)
        }
    }

    fun stepPlaitsEngine(delta: Int) {
        val st = _uiState.value
        val next = st.kerfPlaitsEngine.stepped(delta)
        dsp.kerfDsp.setWaveFamily(KerfWaveFamily.HAIR)
        dsp.kerfDsp.setPlaitsEngine(next)
        _uiState.update { it.copy(kerfWaveFamily = KerfWaveFamily.HAIR, kerfPlaitsEngine = next) }
        flashKerfLcd(next.lcdCode)
    }

    /** Tapping "8-bit": enters 8-bit chiptune mode if not active, or scrolls to the next generator. */
    fun selectOrCycleEightBitEngine() {
        val st = _uiState.value
        if (st.kerfWaveFamily != KerfWaveFamily.EIGHT_BIT) {
            dsp.kerfDsp.setWaveFamily(KerfWaveFamily.EIGHT_BIT)
            dsp.kerfDsp.setEightBitEngine(st.kerfEightBitEngine)
            _uiState.update { it.copy(kerfWaveFamily = KerfWaveFamily.EIGHT_BIT) }
            flashKerfLcd(st.kerfEightBitEngine.lcdCode)
        } else {
            val next = st.kerfEightBitEngine.next()
            dsp.kerfDsp.setEightBitEngine(next)
            _uiState.update { it.copy(kerfEightBitEngine = next) }
            flashKerfLcd(next.lcdCode)
        }
    }

    fun stepEightBitEngine(delta: Int) {
        val st = _uiState.value
        val next = st.kerfEightBitEngine.stepped(delta)
        dsp.kerfDsp.setWaveFamily(KerfWaveFamily.EIGHT_BIT)
        dsp.kerfDsp.setEightBitEngine(next)
        _uiState.update { it.copy(kerfWaveFamily = KerfWaveFamily.EIGHT_BIT, kerfEightBitEngine = next) }
        flashKerfLcd(next.lcdCode)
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

    fun setKerfDecay(value: Float) {
        val clamped = value.coerceIn(0f, 1f)
        dsp.kerfDsp.setDecay(clamped)
        _uiState.update { it.copy(kerfDecay = clamped) }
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

    fun selectKerfPattern(pattern: KerfPatternPreset, applyDefaultTempo: Boolean = true) {
        dsp.kerfDsp.setPattern(pattern)
        dsp.kerfDsp.resetTuringToPattern()
        if (applyDefaultTempo) {
            dsp.kerfDsp.setBpm(pattern.defaultBpm)
        }
        if (!_uiState.value.kerfSequencerRunning) {
            dsp.kerfDsp.setSequencerRunning(true)
        }
        _uiState.update { cur ->
            cur.copy(
                kerfPattern = pattern,
                kerfBpm = if (applyDefaultTempo) pattern.defaultBpm else cur.kerfBpm,
                kerfSequencerRunning = true,
                kerfTuringLockedLoop = false,
                kerfTuringDisplaySteps = null,
            )
        }
        flashKerfLcd(pattern.lcdCode)
    }

    fun setKerfSwing(value: Int, holdLcd: Boolean = false) {
        val clamped = value.coerceIn(0, 128)
        dsp.kerfDsp.setSwing(clamped)
        _uiState.update { it.copy(kerfSwing = clamped) }
        flashKerfLcd(String.format(Locale.US, "%3d", clamped), unit = "SWG", autoDismiss = !holdLcd)
    }

    fun setKerfTuringAmount(value: Int, holdLcd: Boolean = false) {
        val clamped = value.coerceIn(0, 128)
        dsp.kerfDsp.setTuringAmount(clamped)
        _uiState.update { it.copy(kerfTuringAmount = clamped) }
        val unit = when {
            clamped == 0 -> "LCK"
            clamped >= 128 -> "RND"
            else -> "TRN"
        }
        flashKerfLcd(String.format(Locale.US, "%3d", clamped), unit = unit, autoDismiss = !holdLcd)
    }

    fun finishKerfLcdHold() {
        val st = _uiState.value
        val code = st.kerfStatusFlash ?: return
        flashKerfLcd(code, unit = st.kerfStatusUnit, autoDismiss = true)
    }

    fun stepKerfPattern(delta: Int) {
        val all = KerfPatternPreset.entries
        val count = all.size
        val nextIdx = ((_uiState.value.kerfPattern.ordinal + delta) % count + count) % count
        selectKerfPattern(all[nextIdx], applyDefaultTempo = true)
    }

    fun triggerKerfNote(degree: Int) {
        if (!_uiState.value.isPlaying) {
            start()
        }
        dsp.kerfDsp.triggerPadNote(degree)
    }

    fun triggerKerfMidiNote(midi: Int, velocity: Float = 0.90f, sustain: Boolean = false) {
        if (!_uiState.value.isPlaying) {
            start()
        }
        dsp.kerfDsp.enqueueMidiNoteOn(midi = midi, velocity = velocity, sustain = sustain)
    }

    fun releaseKerfMidiNote(midi: Int) {
        dsp.kerfDsp.enqueueMidiNoteOff(midi = midi, fromExternalMidi = false)
    }

    fun shiftKerfOctave(delta: Int) {
        val current = _uiState.value.kerfOctaveShift
        val next = (current + delta).coerceIn(-2, 2)
        if (next == current) return
        _uiState.update { it.copy(kerfOctaveShift = next) }
        val label = if (next < 0) "-${-next}" else " $next"
        flashKerfLcd(label, unit = "OCT")
    }

    fun cycleKerfArpMode() {
        val st = _uiState.value
        val wasOff = st.kerfArpMode == KerfArpMode.OFF
        val next = st.kerfArpMode.next()
        var nextLatch = st.kerfArpLatch
        var nextSeqRun = st.kerfSequencerRunning
        if (wasOff && next != KerfArpMode.OFF) {
            if (!nextLatch) {
                nextLatch = true
                dsp.kerfDsp.setArpLatch(true)
            }
            if (nextSeqRun) {
                nextSeqRun = false
                dsp.kerfDsp.setSequencerRunning(false)
            }
        }
        dsp.kerfDsp.setArpMode(next)
        _uiState.update {
            it.copy(
                kerfArpMode = next,
                kerfArpLatch = nextLatch,
                kerfSequencerRunning = nextSeqRun,
                kerfArpPlayingNote = if (next == KerfArpMode.OFF) -1 else it.kerfArpPlayingNote,
            )
        }
        flashKerfLcd(next.lcdCode, unit = "ARP")
    }

    fun disableKerfArp() {
        dsp.kerfDsp.setArpMode(KerfArpMode.OFF)
        dsp.kerfDsp.enqueueArpClear()
        _uiState.update {
            it.copy(
                kerfArpMode = KerfArpMode.OFF,
                kerfArpLatchedNotes = emptySet(),
                kerfArpPlayingNote = -1,
            )
        }
        flashKerfLcd("OFF", unit = "ARP")
    }

    fun toggleKerfArpHoldOrClear() {
        val st = _uiState.value
        if (st.kerfArpLatchedNotes.isNotEmpty()) {
            clearKerfArpNotes()
        } else {
            val next = !st.kerfArpLatch
            dsp.kerfDsp.setArpLatch(next)
            _uiState.update { it.copy(kerfArpLatch = next) }
            flashKerfLcd(if (next) "HoLd" else "FrEE", unit = "ARP")
        }
    }

    fun toggleKerfArpNote(midi: Int) {
        if (!_uiState.value.isPlaying) {
            start()
        }
        dsp.kerfDsp.enqueueArpToggleNote(midi)
        _uiState.update { cur ->
            val updated = cur.kerfArpLatchedNotes.toMutableSet()
            if (!updated.add(midi)) updated.remove(midi)
            cur.copy(kerfArpLatchedNotes = updated)
        }
    }

    fun clearKerfArpNotes() {
        dsp.kerfDsp.enqueueArpClear()
        _uiState.update { it.copy(kerfArpLatchedNotes = emptySet(), kerfArpPlayingNote = -1) }
        flashKerfLcd("CLr", unit = "ARP")
    }

    fun toggleKerfFX(type: KerfFXType) {
        val slots = _uiState.value.kerfFXSlots.toMutableList()
        val idx = slots.indexOfFirst { it.type == type }
        if (idx < 0) return
        val nextEnabled = !slots[idx].isEnabled
        slots[idx] = slots[idx].copy(isEnabled = nextEnabled)
        dsp.kerfDsp.fxChain.setEnabled(type, nextEnabled)
        _uiState.update { it.copy(kerfFXSlots = slots) }
    }

    fun setKerfFXEnabled(type: KerfFXType, enabled: Boolean) {
        val slots = _uiState.value.kerfFXSlots.toMutableList()
        val idx = slots.indexOfFirst { it.type == type }
        if (idx < 0 || slots[idx].isEnabled == enabled) return
        slots[idx] = slots[idx].copy(isEnabled = enabled)
        dsp.kerfDsp.fxChain.setEnabled(type, enabled)
        _uiState.update { it.copy(kerfFXSlots = slots) }
    }

    fun setKerfFXParam(type: KerfFXType, knob: Int, value: Float) {
        val slots = _uiState.value.kerfFXSlots.toMutableList()
        val idx = slots.indexOfFirst { it.type == type }
        if (idx < 0) return
        slots[idx] = slots[idx].withKnob(knob, value)
        dsp.kerfDsp.fxChain.setParam(type, knob, value)
        _uiState.update { it.copy(kerfFXSlots = slots) }
    }

    fun moveKerfFX(fromIndex: Int, toIndex: Int) {
        val slots = _uiState.value.kerfFXSlots.toMutableList()
        if (fromIndex == toIndex || fromIndex !in slots.indices || toIndex !in slots.indices) return
        val moved = slots.removeAt(fromIndex)
        slots.add(toIndex, moved)
        dsp.kerfDsp.fxChain.setOrder(slots.map { it.type })
        _uiState.update { it.copy(kerfFXSlots = slots) }
    }

    fun resetKerfFXChain() {
        val defaults = KerfFXSlotState.defaults()
        dsp.kerfDsp.fxChain.syncSlots(defaults)
        dsp.kerfDsp.fxChain.clearAudioState()
        _uiState.update { it.copy(kerfFXSlots = defaults) }
    }

    private fun configureMidiCallbacks() {
        midiManager.onNoteActivity = {
            if (!_uiState.value.isKerfMode) {
                enterKerfMode()
            } else if (!_uiState.value.isPlaying) {
                start()
            }
        }
        midiManager.onProgramChange = { program ->
            val all = KerfPatternPreset.entries
            selectKerfPattern(all[program % all.size], applyDefaultTempo = true)
        }
        midiManager.onControlChange = { target, value ->
            applyMidiControl(target, value)
        }
        midiManager.onExternalClockBpm = { extBpm ->
            val rounded = extBpm.roundToInt().toFloat()
            if (kotlin.math.abs(_uiState.value.kerfBpm - rounded) >= 0.5f) {
                setKerfBpm(rounded)
            }
        }
        midiManager.onExternalTransport = { running ->
            if (running) {
                if (!_uiState.value.isKerfMode) {
                    enterKerfMode()
                } else if (!_uiState.value.isPlaying) {
                    start()
                }
            }
            if (_uiState.value.kerfSequencerRunning != running) {
                dsp.kerfDsp.setSequencerRunning(running)
                _uiState.update { it.copy(kerfSequencerRunning = running) }
            }
        }
    }

    private fun applyMidiControl(target: KerfMidiTarget, value: Float) {
        when (target) {
            KerfMidiTarget.VOLUME -> setPowerVolumeFromDial(value)
            KerfMidiTarget.STRIKE -> setKerfStrike(value)
            KerfMidiTarget.BORE -> setKerfBore(value)
            KerfMidiTarget.DRIFT -> setKerfDrift(value)
            KerfMidiTarget.DECAY -> setKerfDecay(value)
            KerfMidiTarget.BPM -> setKerfBpm((56f + value * 128f).roundToInt().toFloat())
            KerfMidiTarget.WAVE_FAMILY -> {
                val all = KerfWaveFamily.entries
                val idx = (value * all.size).toInt().coerceIn(0, all.lastIndex)
                if (_uiState.value.kerfWaveFamily != all[idx]) setKerfWaveFamily(all[idx])
            }
            KerfMidiTarget.SCALE -> {
                val all = KerfScale.entries
                val idx = (value * all.size).toInt().coerceIn(0, all.lastIndex)
                val next = all[idx]
                if (_uiState.value.kerfScale != next) {
                    dsp.kerfDsp.setScale(next)
                    _uiState.update { it.copy(kerfScale = next) }
                    flashKerfLcd(next.lcdCode)
                }
            }
            KerfMidiTarget.PATTERN -> {
                val all = KerfPatternPreset.entries
                val idx = (value * all.size).toInt().coerceIn(0, all.lastIndex)
                if (_uiState.value.kerfPattern != all[idx]) selectKerfPattern(all[idx])
            }
            KerfMidiTarget.SEQUENCER_RUN -> {
                val shouldRun = value >= 0.5f
                if (_uiState.value.kerfSequencerRunning != shouldRun) toggleKerfSequencer()
            }
            KerfMidiTarget.BLOCK_SCULPT_POS -> kerfMidiSculptU = value
            KerfMidiTarget.BLOCK_SCULPT_DEPTH -> sculptKerfBlock(kerfMidiSculptU, value * 2f - 1f, 0.25f)
            KerfMidiTarget.PLAITS_ENGINE -> {
                val all = KerfPlaitsEngine.entries
                val idx = (value * all.size).toInt().coerceIn(0, all.lastIndex)
                val targetEng = all[idx]
                dsp.kerfDsp.setWaveFamily(KerfWaveFamily.HAIR)
                dsp.kerfDsp.setPlaitsEngine(targetEng)
                _uiState.update { it.copy(kerfWaveFamily = KerfWaveFamily.HAIR, kerfPlaitsEngine = targetEng) }
                flashKerfLcd(targetEng.lcdCode)
            }
            KerfMidiTarget.SWING -> setKerfSwing((value * 128f).roundToInt())
            KerfMidiTarget.TURING_MACHINE -> setKerfTuringAmount((value * 128f).roundToInt())
            KerfMidiTarget.EIGHT_BIT_ENGINE -> {
                val all = KerfEightBitEngine.entries
                val idx = (value * all.size).toInt().coerceIn(0, all.lastIndex)
                val targetEng = all[idx]
                dsp.kerfDsp.setWaveFamily(KerfWaveFamily.EIGHT_BIT)
                dsp.kerfDsp.setEightBitEngine(targetEng)
                _uiState.update { it.copy(kerfWaveFamily = KerfWaveFamily.EIGHT_BIT, kerfEightBitEngine = targetEng) }
                flashKerfLcd(targetEng.lcdCode)
            }
            KerfMidiTarget.ARP_MODE -> {
                val all = KerfArpMode.entries
                val idx = (value * all.size).toInt().coerceIn(0, all.lastIndex)
                val mode = all[idx]
                if (_uiState.value.kerfArpMode != mode) {
                    dsp.kerfDsp.setArpMode(mode)
                    _uiState.update { it.copy(kerfArpMode = mode) }
                    flashKerfLcd(mode.lcdCode, unit = "ARP")
                }
            }
            KerfMidiTarget.ARP_LATCH -> {
                val latch = value >= 0.5f
                if (_uiState.value.kerfArpLatch != latch) {
                    dsp.kerfDsp.setArpLatch(latch)
                    _uiState.update { it.copy(kerfArpLatch = latch) }
                    flashKerfLcd(if (latch) "HoLd" else "FrEE", unit = "ARP")
                }
            }

            KerfMidiTarget.FX_DISTORTION_ON -> setKerfFXEnabled(KerfFXType.DISTORTION, value >= 0.5f)
            KerfMidiTarget.FX_DISTORTION_P1 -> setKerfFXParam(KerfFXType.DISTORTION, 0, value)
            KerfMidiTarget.FX_DISTORTION_P2 -> setKerfFXParam(KerfFXType.DISTORTION, 1, value)
            KerfMidiTarget.FX_DISTORTION_P3 -> setKerfFXParam(KerfFXType.DISTORTION, 2, value)
            KerfMidiTarget.FX_DISTORTION_P4 -> setKerfFXParam(KerfFXType.DISTORTION, 3, value)
            KerfMidiTarget.FX_REVERB_ON -> setKerfFXEnabled(KerfFXType.REVERB, value >= 0.5f)
            KerfMidiTarget.FX_REVERB_P1 -> setKerfFXParam(KerfFXType.REVERB, 0, value)
            KerfMidiTarget.FX_REVERB_P2 -> setKerfFXParam(KerfFXType.REVERB, 1, value)
            KerfMidiTarget.FX_REVERB_P3 -> setKerfFXParam(KerfFXType.REVERB, 2, value)
            KerfMidiTarget.FX_REVERB_P4 -> setKerfFXParam(KerfFXType.REVERB, 3, value)
            KerfMidiTarget.FX_REVERSE_BLOOM_ON -> setKerfFXEnabled(KerfFXType.REVERSE_BLOOM, value >= 0.5f)
            KerfMidiTarget.FX_REVERSE_BLOOM_P1 -> setKerfFXParam(KerfFXType.REVERSE_BLOOM, 0, value)
            KerfMidiTarget.FX_REVERSE_BLOOM_P2 -> setKerfFXParam(KerfFXType.REVERSE_BLOOM, 1, value)
            KerfMidiTarget.FX_REVERSE_BLOOM_P3 -> setKerfFXParam(KerfFXType.REVERSE_BLOOM, 2, value)
            KerfMidiTarget.FX_REVERSE_BLOOM_P4 -> setKerfFXParam(KerfFXType.REVERSE_BLOOM, 3, value)
            KerfMidiTarget.FX_DELAY_ON -> setKerfFXEnabled(KerfFXType.DELAY, value >= 0.5f)
            KerfMidiTarget.FX_DELAY_P1 -> setKerfFXParam(KerfFXType.DELAY, 0, value)
            KerfMidiTarget.FX_DELAY_P2 -> setKerfFXParam(KerfFXType.DELAY, 1, value)
            KerfMidiTarget.FX_DELAY_P3 -> setKerfFXParam(KerfFXType.DELAY, 2, value)
            KerfMidiTarget.FX_DELAY_P4 -> setKerfFXParam(KerfFXType.DELAY, 3, value)
            KerfMidiTarget.FX_PHASER_ON -> setKerfFXEnabled(KerfFXType.PHASER, value >= 0.5f)
            KerfMidiTarget.FX_PHASER_P1 -> setKerfFXParam(KerfFXType.PHASER, 0, value)
            KerfMidiTarget.FX_PHASER_P2 -> setKerfFXParam(KerfFXType.PHASER, 1, value)
            KerfMidiTarget.FX_PHASER_P3 -> setKerfFXParam(KerfFXType.PHASER, 2, value)
            KerfMidiTarget.FX_PHASER_P4 -> setKerfFXParam(KerfFXType.PHASER, 3, value)
            KerfMidiTarget.FX_FLANGER_ON -> setKerfFXEnabled(KerfFXType.FLANGER, value >= 0.5f)
            KerfMidiTarget.FX_FLANGER_P1 -> setKerfFXParam(KerfFXType.FLANGER, 0, value)
            KerfMidiTarget.FX_FLANGER_P2 -> setKerfFXParam(KerfFXType.FLANGER, 1, value)
            KerfMidiTarget.FX_FLANGER_P3 -> setKerfFXParam(KerfFXType.FLANGER, 2, value)
            KerfMidiTarget.FX_FLANGER_P4 -> setKerfFXParam(KerfFXType.FLANGER, 3, value)
            KerfMidiTarget.FX_BITCRUSH_ON -> setKerfFXEnabled(KerfFXType.BITCRUSH, value >= 0.5f)
            KerfMidiTarget.FX_BITCRUSH_P1 -> setKerfFXParam(KerfFXType.BITCRUSH, 0, value)
            KerfMidiTarget.FX_BITCRUSH_P2 -> setKerfFXParam(KerfFXType.BITCRUSH, 1, value)
            KerfMidiTarget.FX_BITCRUSH_P3 -> setKerfFXParam(KerfFXType.BITCRUSH, 2, value)
            KerfMidiTarget.FX_BITCRUSH_P4 -> setKerfFXParam(KerfFXType.BITCRUSH, 3, value)
            KerfMidiTarget.FX_CHORUS_ON -> setKerfFXEnabled(KerfFXType.CHORUS, value >= 0.5f)
            KerfMidiTarget.FX_CHORUS_P1 -> setKerfFXParam(KerfFXType.CHORUS, 0, value)
            KerfMidiTarget.FX_CHORUS_P2 -> setKerfFXParam(KerfFXType.CHORUS, 1, value)
            KerfMidiTarget.FX_CHORUS_P3 -> setKerfFXParam(KerfFXType.CHORUS, 2, value)
            KerfMidiTarget.FX_CHORUS_P4 -> setKerfFXParam(KerfFXType.CHORUS, 3, value)
            KerfMidiTarget.FX_TAPE_ON -> setKerfFXEnabled(KerfFXType.TAPE, value >= 0.5f)
            KerfMidiTarget.FX_TAPE_P1 -> setKerfFXParam(KerfFXType.TAPE, 0, value)
            KerfMidiTarget.FX_TAPE_P2 -> setKerfFXParam(KerfFXType.TAPE, 1, value)
            KerfMidiTarget.FX_TAPE_P3 -> setKerfFXParam(KerfFXType.TAPE, 2, value)
            KerfMidiTarget.FX_TAPE_P4 -> setKerfFXParam(KerfFXType.TAPE, 3, value)
            KerfMidiTarget.FX_FREEZE_ON -> setKerfFXEnabled(KerfFXType.FREEZE, value >= 0.5f)
            KerfMidiTarget.FX_FREEZE_P1 -> setKerfFXParam(KerfFXType.FREEZE, 0, value)
            KerfMidiTarget.FX_FREEZE_P2 -> setKerfFXParam(KerfFXType.FREEZE, 1, value)
            KerfMidiTarget.FX_FREEZE_P3 -> setKerfFXParam(KerfFXType.FREEZE, 2, value)
            KerfMidiTarget.FX_FREEZE_P4 -> setKerfFXParam(KerfFXType.FREEZE, 3, value)
            KerfMidiTarget.FX_HARMONIC_TREM_ON -> setKerfFXEnabled(KerfFXType.HARMONIC_TREMOLO, value >= 0.5f)
            KerfMidiTarget.FX_HARMONIC_TREM_P1 -> setKerfFXParam(KerfFXType.HARMONIC_TREMOLO, 0, value)
            KerfMidiTarget.FX_HARMONIC_TREM_P2 -> setKerfFXParam(KerfFXType.HARMONIC_TREMOLO, 1, value)
            KerfMidiTarget.FX_HARMONIC_TREM_P3 -> setKerfFXParam(KerfFXType.HARMONIC_TREMOLO, 2, value)
            KerfMidiTarget.FX_HARMONIC_TREM_P4 -> setKerfFXParam(KerfFXType.HARMONIC_TREMOLO, 3, value)
        }
    }

    /** Randomizes only the melody (never changes the active synth engine, wave family, block, or knobs). */
    fun randomizeKerfPatch() {
        val current = _uiState.value.kerfPattern
        val candidates = KerfPatternPreset.entries.filter { it != current }
        val pool = if (candidates.isEmpty()) KerfPatternPreset.entries else candidates
        val pick = pool[Random.nextInt(pool.size)]
        selectKerfPattern(pick, applyDefaultTempo = true)
        flashKerfLcd("rnd")
    }

    fun flashKerfLcd(code: String, unit: String? = null, autoDismiss: Boolean = true) {
        kerfFlashJob?.cancel()
        _uiState.update { it.copy(kerfStatusFlash = code, kerfStatusUnit = unit) }
        if (!autoDismiss) return
        kerfFlashJob = scope.launch {
            delay(900L)
            _uiState.update { it.copy(kerfStatusFlash = null, kerfStatusUnit = null) }
        }
    }

    private fun startKerfUiTick() {
        kerfTickJob?.cancel()
        kerfTickJob = scope.launch {
            while (isActive) {
                val st = _uiState.value
                if (!st.isKerfMode) return@launch
                val step = dsp.kerfDsp.currentPlayingStep
                val mutated = dsp.kerfDsp.isTuringSequenceMutated
                val turingSteps = if (mutated) {
                    dsp.kerfDsp.snapshotTuringSteps(st.kerfPattern.melodySteps.size)
                } else {
                    null
                }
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

                val arpLatched = dsp.kerfDsp.snapshotArpLatchedNotes()
                val arpNote = dsp.kerfDsp.currentArpPlayingNote
                midiManager.updateExternalClockLockState()

                if (
                    st.kerfCurrentStep != step ||
                    st.kerfTuringLockedLoop != mutated ||
                    st.kerfTuringDisplaySteps != turingSteps ||
                    st.kerfArpLatchedNotes != arpLatched ||
                    st.kerfArpPlayingNote != arpNote ||
                    updatedBlockList != null
                ) {
                    _uiState.update { cur ->
                        cur.copy(
                            kerfCurrentStep = step,
                            kerfTuringLockedLoop = mutated,
                            kerfTuringDisplaySteps = turingSteps,
                            kerfArpLatchedNotes = arpLatched,
                            kerfArpPlayingNote = arpNote,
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
            BrownBandCurve.audioTaperGain(st.volume) * fadeMultiplier * duckMultiplier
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
