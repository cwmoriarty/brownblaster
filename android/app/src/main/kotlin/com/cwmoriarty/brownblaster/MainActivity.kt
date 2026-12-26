package com.cwmoriarty.brownblaster

import android.Manifest
import android.content.pm.PackageManager
import android.graphics.Color
import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalWindowInfo
import androidx.core.content.ContextCompat
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.cwmoriarty.brownblaster.audio.AppThemeMode
import com.cwmoriarty.brownblaster.ui.BraunTheme
import com.cwmoriarty.brownblaster.ui.BrownBlasterScreen
import com.cwmoriarty.brownblaster.ui.KerfActions
import com.cwmoriarty.brownblaster.ui.KerfMidiActions

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()

        val engine = (application as BrownBlasterApplication).engine

        setContent {
            val uiState by engine.uiState.collectAsStateWithLifecycle()
            val routeState by engine.router.routeState.collectAsStateWithLifecycle()
            val castState by engine.castProvider.state.collectAsStateWithLifecycle()
            val midiState by engine.midiManager.state.collectAsStateWithLifecycle()

            val systemDark = isSystemInDarkTheme()
            val darkTheme = when (uiState.themeMode) {
                AppThemeMode.SYSTEM -> systemDark
                AppThemeMode.DARK -> true
                AppThemeMode.LIGHT -> false
            }

            val density = LocalDensity.current
            val containerPx = LocalWindowInfo.current.containerSize
            val containerWidthDp = with(density) { containerPx.width.toDp().value }
            val containerHeightDp = with(density) { containerPx.height.toDp().value }
            val isCompactLandscape = containerHeightDp < 500f && containerWidthDp > containerHeightDp
            val context = LocalContext.current
            var requestedNotifOnce by remember { mutableStateOf(false) }

            val notificationPermLauncher = rememberLauncherForActivityResult(
                contract = ActivityResultContracts.RequestPermission(),
            ) { /* Playback proceeds regardless of notification permission */ }

            // Sync edge-to-edge status/navigation bar icon contrast & compact landscape status bar visibility
            LaunchedEffect(darkTheme, isCompactLandscape) {
                enableEdgeToEdge(
                    statusBarStyle = if (darkTheme) {
                        SystemBarStyle.dark(Color.TRANSPARENT)
                    } else {
                        SystemBarStyle.light(Color.TRANSPARENT, Color.TRANSPARENT)
                    },
                    navigationBarStyle = if (darkTheme) {
                        SystemBarStyle.dark(Color.TRANSPARENT)
                    } else {
                        SystemBarStyle.light(Color.TRANSPARENT, Color.TRANSPARENT)
                    },
                )

                val controller = WindowCompat.getInsetsController(window, window.decorView)
                controller.systemBarsBehavior =
                    WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
                if (isCompactLandscape) {
                    controller.hide(WindowInsetsCompat.Type.statusBars())
                } else {
                    controller.show(WindowInsetsCompat.Type.statusBars())
                }
            }

            // Pause FFT spectrum monitoring while backgrounded, and resume on return if active
            var spectrumRequested by remember { mutableStateOf(false) }
            val lifecycleOwner = LocalLifecycleOwner.current
            DisposableEffect(lifecycleOwner) {
                val observer = LifecycleEventObserver { _, event ->
                    when (event) {
                        Lifecycle.Event.ON_STOP -> engine.setSpectrumMonitoring(false)
                        Lifecycle.Event.ON_START -> if (spectrumRequested && !engine.uiState.value.isKerfMode) {
                            engine.setSpectrumMonitoring(true)
                        }
                        else -> Unit
                    }
                }
                lifecycleOwner.lifecycle.addObserver(observer)
                onDispose {
                    lifecycleOwner.lifecycle.removeObserver(observer)
                }
            }

            BraunTheme(darkTheme = darkTheme) {
                BrownBlasterScreen(
                    uiState = uiState,
                    routeState = routeState,
                    castState = castState,
                    onSetPowerVolume = { rawVal ->
                        if (rawVal > 0.001f && !uiState.isPlaying && !requestedNotifOnce && Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                            requestedNotifOnce = true
                            val granted = ContextCompat.checkSelfPermission(
                                context,
                                Manifest.permission.POST_NOTIFICATIONS,
                            ) == PackageManager.PERMISSION_GRANTED
                            if (!granted) {
                                notificationPermLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                            }
                        }
                        engine.setPowerVolumeFromDial(rawVal)
                    },
                    onTogglePower = {
                        if (!uiState.isPlaying && !requestedNotifOnce && Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                            requestedNotifOnce = true
                            val granted = ContextCompat.checkSelfPermission(
                                context,
                                Manifest.permission.POST_NOTIFICATIONS,
                            ) == PackageManager.PERMISSION_GRANTED
                            if (!granted) {
                                notificationPermLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                            }
                        }
                        engine.togglePlayback()
                    },
                    onSetBandGain = engine::setBandGain,
                    onAddSleepMinutes = engine::addSleepMinutes,
                    onClearSleepTimer = engine::clearSleepTimer,
                    onCycleThemeMode = engine::cycleThemeMode,
                    onSpectrumModeChanged = { enabled ->
                        spectrumRequested = enabled
                        engine.setSpectrumMonitoring(enabled)
                    },
                    onRefreshRoutes = engine.router::refreshRoute,
                    onOpenSystemAudioPicker = { engine.router.openSystemAudioOutputPicker(context) },
                    onStartCastDiscovery = engine.castProvider::startDiscovery,
                    onConnectCast = engine.castProvider::connect,
                    onDisconnectCast = engine.castProvider::disconnect,
                    onEnterKerfMode = engine::enterKerfMode,
                    kerfActions = remember(engine) {
                        KerfActions(
                            onExitKerf = engine::exitKerfMode,
                            onSelectTool = engine::setKerfTool,
                            onToggleGestureLoop = engine::toggleKerfGestureLoop,
                            onResetBlock = engine::resetKerfBlock,
                            onBeginSculptStroke = engine::beginKerfSculptStroke,
                            onSculptBlock = engine::sculptKerfBlock,
                            onEndSculptStroke = engine::endKerfSculptStroke,
                            onTriggerNote = engine::triggerKerfNote,
                            onTriggerMidiNote = engine::triggerKerfMidiNote,
                            onReleaseMidiNote = engine::releaseKerfMidiNote,
                            onSelectPattern = engine::selectKerfPattern,
                            onStepPattern = engine::stepKerfPattern,
                            onSetStrike = engine::setKerfStrike,
                            onSetBore = engine::setKerfBore,
                            onSetDrift = engine::setKerfDrift,
                            onSetDecay = engine::setKerfDecay,
                            onSetBpm = engine::setKerfBpm,
                            onToggleSequencer = engine::toggleKerfSequencer,
                            onSetSwing = engine::setKerfSwing,
                            onSetTuringAmount = engine::setKerfTuringAmount,
                            onFinishLcdHold = engine::finishKerfLcdHold,
                            onCycleScale = engine::cycleKerfScale,
                            onRandomizePatch = engine::randomizeKerfPatch,
                            onSelectWaveFamily = engine::setKerfWaveFamily,
                            onSelectOrCycleHair = engine::selectOrCycleHairEngine,
                            onStepPlaitsEngine = engine::stepPlaitsEngine,
                            onSelectOrCycleEightBit = engine::selectOrCycleEightBitEngine,
                            onStepEightBitEngine = engine::stepEightBitEngine,
                            onCycleArpMode = engine::cycleKerfArpMode,
                            onDisableArp = engine::disableKerfArp,
                            onToggleArpHoldOrClear = engine::toggleKerfArpHoldOrClear,
                            onToggleArpNote = engine::toggleKerfArpNote,
                            onShiftOctave = engine::shiftKerfOctave,
                            onToggleFX = engine::toggleKerfFX,
                            onSetFXParam = engine::setKerfFXParam,
                            onMoveFX = engine::moveKerfFX,
                            onResetFX = engine::resetKerfFXChain,
                        )
                    },
                    midiState = midiState,
                    midiActions = remember(engine) {
                        KerfMidiActions(
                            onRefreshDevices = engine.midiManager::startIfNeeded,
                            onStartBleScan = engine.midiManager::startBleScan,
                            onStopBleScan = engine.midiManager::stopBleScan,
                            onConnectBleDevice = engine.midiManager::connectBleMidiDevice,
                            onBeginLearn = engine.midiManager::beginLearn,
                            onClearLearn = engine.midiManager::clearLearn,
                            onResetCCDefaults = engine.midiManager::resetCCDefaults,
                            onSetMidiOutNotes = engine.midiManager::setMidiOutNotesEnabled,
                            onSetMidiClockMode = engine.midiManager::setMidiClockMode,
                            onSetMidiOutChannel = engine.midiManager::setMidiOutChannel,
                            hasBlePermissions = engine.midiManager::hasBleScanPermissions,
                        )
                    },
                )
            }
        }
    }
}
