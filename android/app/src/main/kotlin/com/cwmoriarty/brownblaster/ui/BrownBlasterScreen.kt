package com.cwmoriarty.brownblaster.ui

import androidx.activity.compose.BackHandler
import androidx.compose.animation.Crossfade
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import java.util.Locale
import com.cwmoriarty.brownblaster.audio.AppThemeMode
import com.cwmoriarty.brownblaster.audio.AudioRouteState
import com.cwmoriarty.brownblaster.audio.BrownBandCurve
import com.cwmoriarty.brownblaster.audio.BrownBlasterUiState
import com.cwmoriarty.brownblaster.audio.CastDevice
import com.cwmoriarty.brownblaster.audio.CastState
import com.cwmoriarty.brownblaster.audio.KerfMidiUiState
import com.cwmoriarty.brownblaster.audio.OutputRouteKind
import com.cwmoriarty.brownblaster.audio.SpectrumAnalyzer
import kotlinx.coroutines.delay
import kotlin.math.PI
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sin

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun BrownBlasterScreen(
    uiState: BrownBlasterUiState,
    routeState: AudioRouteState,
    castState: CastState,
    onSetPowerVolume: (Float) -> Unit,
    onTogglePower: () -> Unit = {},
    onSetBandGain: (Float, Int) -> Unit,
    onAddSleepMinutes: (Int) -> Unit,
    onClearSleepTimer: () -> Unit,
    onCycleThemeMode: () -> Unit,
    onSpectrumModeChanged: (Boolean) -> Unit,
    onRefreshRoutes: () -> Unit,
    onOpenSystemAudioPicker: () -> Unit,
    onStartCastDiscovery: () -> Unit,
    onConnectCast: (CastDevice) -> Unit,
    onDisconnectCast: () -> Unit,
    onEnterKerfMode: () -> Unit = {},
    kerfActions: KerfActions = KerfActions(),
    midiState: KerfMidiUiState = KerfMidiUiState(),
    midiActions: KerfMidiActions = KerfMidiActions(),
    initialSpectrumMode: Boolean = false,
) {
    val palette = LocalBraunColors.current
    val haptic = LocalHapticFeedback.current
    var isSpectrumMode by remember { mutableStateOf(initialSpectrumMode) }
    var isShowingOutputSheet by remember { mutableStateOf(false) }
    var isShowingKerfFXSheet by remember { mutableStateOf(false) }
    var isShowingMidiSheet by remember { mutableStateOf(false) }

    // Hidden Kerf unlock state:
    // Trigger A: all 12 EQ sliders at OFF + hold 60 (~1.1s)
    // Trigger B: hold 15 and 60 simultaneously (~1.1s)
    var isHolding15 by remember { mutableStateOf(false) }
    var isHolding60 by remember { mutableStateOf(false) }
    var isChargingKerfUnlock by remember { mutableStateOf(false) }
    var suppressTapDuringHold by remember { mutableStateOf(false) }

    val shouldHoldUnlock = !uiState.isKerfMode &&
        ((isHolding15 && isHolding60) || (isHolding60 && uiState.allBandsAtMinimum))

    LaunchedEffect(shouldHoldUnlock) {
        if (shouldHoldUnlock) {
            delay(350L)
            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
            isChargingKerfUnlock = true
            suppressTapDuringHold = true
            delay(750L)
            isChargingKerfUnlock = false
            haptic.performHapticFeedback(HapticFeedbackType.LongPress)
            onEnterKerfMode()
        } else {
            isChargingKerfUnlock = false
        }
    }

    LaunchedEffect(uiState.isKerfMode) {
        if (uiState.isKerfMode) {
            isHolding15 = false
            isHolding60 = false
            isChargingKerfUnlock = false
            suppressTapDuringHold = false
        }
    }

    BackHandler(enabled = uiState.isKerfMode) {
        kerfActions.onExitKerf()
    }

    val onPresetPressDown: (Int) -> Unit = { minutes ->
        if (minutes == 15) isHolding15 = true
        if (minutes == 60) isHolding60 = true
        if (isHolding15 && isHolding60) {
            suppressTapDuringHold = true
        }
    }

    val onPresetReleased: (Int, Boolean) -> Unit = { minutes, insideBounds ->
        val shouldTap = insideBounds && !suppressTapDuringHold && !uiState.isKerfMode
        if (minutes == 15) isHolding15 = false
        if (minutes == 60) isHolding60 = false
        if (!isHolding15 && !isHolding60) {
            suppressTapDuringHold = false
        }
        if (shouldTap) {
            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
            onAddSleepMinutes(minutes)
        }
    }

    val onPresetCancelled: (Int) -> Unit = { minutes ->
        if (minutes == 15) isHolding15 = false
        if (minutes == 60) isHolding60 = false
        if (!isHolding15 && !isHolding60) {
            suppressTapDuringHold = false
        }
    }

    LaunchedEffect(isSpectrumMode, uiState.isKerfMode) {
        onSpectrumModeChanged(isSpectrumMode && !uiState.isKerfMode)
    }

    DisposableEffect(Unit) {
        onDispose {
            onSpectrumModeChanged(false)
        }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(palette.chassis)
            .safeDrawingPadding(),
        contentAlignment = Alignment.Center,
    ) {
        BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
            val rawW = maxWidth.value
            val rawH = maxHeight.value
            val isWide = rawW >= 560f && rawW > rawH * 1.05f
            val maxConsoleW = if (isWide) 1240f else 880f
            val maxConsoleH = if (isWide) 860f else 1260f
            val hPad = min(22f, max(10f, rawW * (if (isWide) 0.018f else 0.030f)))
            val vPad = min(20f, max(8f, rawH * (if (isWide) 0.022f else 0.014f)))
            val usableW = min(maxConsoleW, max(0f, rawW - hPad * 2f))
            val usableH = min(maxConsoleH, max(0f, rawH - vPad * 2f))
            val uiScale = computeUiScale(usableW, usableH, isWide)

            Box(
                modifier = Modifier
                    .align(Alignment.Center)
                    .size(width = usableW.dp, height = usableH.dp),
            ) {
                Crossfade(
                    targetState = uiState.isKerfMode,
                    animationSpec = tween(durationMillis = 280),
                    label = "consoleModeCrossfade",
                ) { kerfActive ->
                    if (kerfActive) {
                        KerfSynthScreen(
                            uiState = uiState,
                            routeState = routeState,
                            isMidiConnected = midiState.isConnected,
                            isExternalClockLocked = midiState.isExternalClockLocked,
                            widthDp = usableW,
                            heightDp = usableH,
                            isWide = isWide,
                            scale = uiScale,
                            onSetPowerVolume = onSetPowerVolume,
                            onTogglePower = onTogglePower,
                            onCycleThemeMode = onCycleThemeMode,
                            onOpenFXOutputSheet = {
                                onRefreshRoutes()
                                isShowingKerfFXSheet = true
                            },
                            onOpenMidiSheet = {
                                midiActions.onRefreshDevices()
                                isShowingMidiSheet = true
                            },
                            actions = kerfActions,
                        )
                    } else if (isWide) {
                        LandscapeConsoleLayout(
                            widthDp = usableW,
                            heightDp = usableH,
                            scale = uiScale,
                            uiState = uiState,
                            routeState = routeState,
                            isSpectrumMode = isSpectrumMode,
                            isChargingKerfUnlock = isChargingKerfUnlock,
                            onToggleSpectrum = { isSpectrumMode = !isSpectrumMode },
                            onCycleThemeMode = onCycleThemeMode,
                            onSetBandGain = onSetBandGain,
                            onSetPowerVolume = onSetPowerVolume,
                            onTogglePower = onTogglePower,
                            onAddSleepMinutes = onAddSleepMinutes,
                            onClearSleepTimer = onClearSleepTimer,
                            onPresetPressDown = onPresetPressDown,
                            onPresetReleased = onPresetReleased,
                            onPresetCancelled = onPresetCancelled,
                            onOpenOutputSheet = {
                                onRefreshRoutes()
                                isShowingOutputSheet = true
                            },
                        )
                    } else {
                        PortraitConsoleLayout(
                            widthDp = usableW,
                            heightDp = usableH,
                            scale = uiScale,
                            uiState = uiState,
                            routeState = routeState,
                            isSpectrumMode = isSpectrumMode,
                            isChargingKerfUnlock = isChargingKerfUnlock,
                            onToggleSpectrum = { isSpectrumMode = !isSpectrumMode },
                            onCycleThemeMode = onCycleThemeMode,
                            onSetBandGain = onSetBandGain,
                            onSetPowerVolume = onSetPowerVolume,
                            onTogglePower = onTogglePower,
                            onAddSleepMinutes = onAddSleepMinutes,
                            onClearSleepTimer = onClearSleepTimer,
                            onPresetPressDown = onPresetPressDown,
                            onPresetReleased = onPresetReleased,
                            onPresetCancelled = onPresetCancelled,
                            onOpenOutputSheet = {
                                onRefreshRoutes()
                                isShowingOutputSheet = true
                            },
                        )
                    }
                }
            }
        }
    }

    if (isShowingOutputSheet) {
        val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = false)
        LaunchedEffect(Unit) {
            onRefreshRoutes()
            onStartCastDiscovery()
        }
        ModalBottomSheet(
            onDismissRequest = { isShowingOutputSheet = false },
            sheetState = sheetState,
            containerColor = palette.chassis,
            contentColor = palette.charcoal,
            dragHandle = null,
        ) {
            OutputDevicePickerSheet(
                routeState = routeState,
                castState = castState,
                onDismiss = { isShowingOutputSheet = false },
                onOpenSystemAudioPicker = onOpenSystemAudioPicker,
                onConnectCast = { device ->
                    onConnectCast(device)
                    onRefreshRoutes()
                },
                onDisconnectCast = {
                    onDisconnectCast()
                    onRefreshRoutes()
                },
            )
        }
    }

    if (isShowingKerfFXSheet) {
        val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
        LaunchedEffect(Unit) {
            onRefreshRoutes()
            onStartCastDiscovery()
        }
        ModalBottomSheet(
            onDismissRequest = { isShowingKerfFXSheet = false },
            sheetState = sheetState,
            containerColor = palette.chassis,
            contentColor = palette.charcoal,
            dragHandle = null,
        ) {
            KerfFXOutputSheetContent(
                uiState = uiState,
                routeState = routeState,
                castState = castState,
                onDismiss = { isShowingKerfFXSheet = false },
                onToggleFX = kerfActions.onToggleFX,
                onSetFXParam = kerfActions.onSetFXParam,
                onMoveFX = kerfActions.onMoveFX,
                onResetFX = kerfActions.onResetFX,
                onOpenSystemAudioPicker = onOpenSystemAudioPicker,
                onConnectCast = { device ->
                    onConnectCast(device)
                    onRefreshRoutes()
                },
                onDisconnectCast = {
                    onDisconnectCast()
                    onRefreshRoutes()
                },
            )
        }
    }

    if (isShowingMidiSheet) {
        val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
        ModalBottomSheet(
            onDismissRequest = {
                midiActions.onClearLearn()
                midiActions.onStopBleScan()
                isShowingMidiSheet = false
            },
            sheetState = sheetState,
            containerColor = palette.chassis,
            contentColor = palette.charcoal,
            dragHandle = null,
        ) {
            KerfBluetoothMidiSheetContent(
                midiState = midiState,
                actions = midiActions,
                onDismiss = { isShowingMidiSheet = false },
                currentBpm = uiState.kerfBpm,
            )
        }
    }
}

private fun computeUiScale(width: Float, height: Float, isWide: Boolean): Float =
    if (isWide) {
        (min(width * 0.52f, height) / 365f).coerceIn(0.88f, 1.32f)
    } else {
        (width / 385f).coerceIn(0.86f, 1.30f)
    }

@Composable
private fun LandscapeConsoleLayout(
    widthDp: Float,
    heightDp: Float,
    scale: Float,
    uiState: BrownBlasterUiState,
    routeState: AudioRouteState,
    isSpectrumMode: Boolean,
    isChargingKerfUnlock: Boolean,
    onToggleSpectrum: () -> Unit,
    onCycleThemeMode: () -> Unit,
    onSetBandGain: (Float, Int) -> Unit,
    onSetPowerVolume: (Float) -> Unit,
    onTogglePower: () -> Unit,
    onAddSleepMinutes: (Int) -> Unit,
    onClearSleepTimer: () -> Unit,
    onPresetPressDown: (Int) -> Unit,
    onPresetReleased: (Int, Boolean) -> Unit,
    onPresetCancelled: (Int) -> Unit,
    onOpenOutputSheet: () -> Unit,
) {
    val gap = 9f * scale
    val availW = max(0f, widthDp - gap)
    val leftW = availW * 0.645f
    val rightW = availW * 0.355f
    val headerH = 38f * scale
    val eqH = max(120f, heightDp - headerH - gap)

    val rightUsable = max(0f, heightDp - gap * 2f)
    val volumeH = rightUsable * 0.38f
    val timerH = rightUsable * 0.295f
    val bottomH = rightUsable * 0.325f

    Row(
        modifier = Modifier.fillMaxSize(),
        horizontalArrangement = Arrangement.spacedBy(gap.dp),
    ) {
        Column(
            modifier = Modifier
                .width(leftW.dp)
                .height(heightDp.dp),
            verticalArrangement = Arrangement.spacedBy(gap.dp),
        ) {
            HeaderPanel(
                showGrille = leftW >= 290f,
                isSpectrumMode = isSpectrumMode,
                themeMode = uiState.themeMode,
                scale = scale,
                onToggleSpectrum = onToggleSpectrum,
                onCycleThemeMode = onCycleThemeMode,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(headerH.dp),
            )
            EqAnalyzerPanel(
                uiState = uiState,
                isSpectrumMode = isSpectrumMode,
                showRightScale = false,
                scale = scale,
                onSetBandGain = onSetBandGain,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(eqH.dp),
            )
        }

        Column(
            modifier = Modifier
                .width(rightW.dp)
                .height(heightDp.dp),
            verticalArrangement = Arrangement.spacedBy(gap.dp),
        ) {
            VolumeModule(
                dialValue = uiState.powerVolumeDialValue,
                isPoweredOn = uiState.isPlaying,
                showNumbers = volumeH >= 118f,
                scale = scale,
                onPowerVolumeChange = onSetPowerVolume,
                onTogglePower = onTogglePower,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(volumeH.dp),
            )
            SleepTimerModule(
                remainingSeconds = uiState.remainingSeconds,
                isChargingKerfUnlock = isChargingKerfUnlock,
                stacked = false,
                useTwoByTwo = true,
                scale = scale,
                onAddMinutes = onAddSleepMinutes,
                onClear = onClearSleepTimer,
                onPresetPressDown = onPresetPressDown,
                onPresetReleased = onPresetReleased,
                onPresetCancelled = onPresetCancelled,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(timerH.dp),
            )
            OutputModule(
                isPortrait = false,
                scale = scale,
                routeState = routeState,
                onOpenOutputSheet = onOpenOutputSheet,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(bottomH.dp),
            )
        }
    }
}

@Composable
private fun PortraitConsoleLayout(
    widthDp: Float,
    heightDp: Float,
    scale: Float,
    uiState: BrownBlasterUiState,
    routeState: AudioRouteState,
    isSpectrumMode: Boolean,
    isChargingKerfUnlock: Boolean,
    onToggleSpectrum: () -> Unit,
    onCycleThemeMode: () -> Unit,
    onSetBandGain: (Float, Int) -> Unit,
    onSetPowerVolume: (Float) -> Unit,
    onTogglePower: () -> Unit,
    onAddSleepMinutes: (Int) -> Unit,
    onClearSleepTimer: () -> Unit,
    onPresetPressDown: (Int) -> Unit,
    onPresetReleased: (Int, Boolean) -> Unit,
    onPresetCancelled: (Int) -> Unit,
    onOpenOutputSheet: () -> Unit,
) {
    val gap = 9f * scale
    val headerH = 42f * scale
    val bodyH = max(240f, heightDp - headerH - gap * 3f)
    val bottomH = (bodyH * 0.165f).coerceIn(86f * scale, 122f * scale)
    val remaining = max(140f, bodyH - bottomH)
    val midH = (remaining * 0.355f).coerceIn(148f * scale, 245f * scale)
    val eqH = max(120f, remaining - midH)

    val midUsableW = max(0f, widthDp - gap)
    val timerW = midUsableW * 0.515f
    val volumeW = midUsableW * 0.485f
    val useTwoByTwo = timerW < 168f

    Column(
        modifier = Modifier.fillMaxSize(),
        verticalArrangement = Arrangement.spacedBy(gap.dp),
    ) {
        HeaderPanel(
            showGrille = widthDp >= 300f,
            isSpectrumMode = isSpectrumMode,
            themeMode = uiState.themeMode,
            scale = scale,
            onToggleSpectrum = onToggleSpectrum,
            onCycleThemeMode = onCycleThemeMode,
            modifier = Modifier
                .fillMaxWidth()
                .height(headerH.dp),
        )

        EqAnalyzerPanel(
            uiState = uiState,
            isSpectrumMode = isSpectrumMode,
            showRightScale = widthDp >= 355f,
            scale = scale,
            onSetBandGain = onSetBandGain,
            modifier = Modifier
                .fillMaxWidth()
                .height(eqH.dp),
        )

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(midH.dp),
            horizontalArrangement = Arrangement.spacedBy(gap.dp),
        ) {
            SleepTimerModule(
                remainingSeconds = uiState.remainingSeconds,
                isChargingKerfUnlock = isChargingKerfUnlock,
                stacked = true,
                useTwoByTwo = useTwoByTwo,
                scale = scale,
                onAddMinutes = onAddSleepMinutes,
                onClear = onClearSleepTimer,
                onPresetPressDown = onPresetPressDown,
                onPresetReleased = onPresetReleased,
                onPresetCancelled = onPresetCancelled,
                modifier = Modifier
                    .width(timerW.dp)
                    .fillMaxHeight(),
            )
            VolumeModule(
                dialValue = uiState.powerVolumeDialValue,
                isPoweredOn = uiState.isPlaying,
                showNumbers = true,
                scale = scale,
                onPowerVolumeChange = onSetPowerVolume,
                onTogglePower = onTogglePower,
                modifier = Modifier
                    .width(volumeW.dp)
                    .fillMaxHeight(),
            )
        }

        OutputModule(
            isPortrait = true,
            scale = scale,
            routeState = routeState,
            onOpenOutputSheet = onOpenOutputSheet,
            modifier = Modifier
                .fillMaxWidth()
                .height(bottomH.dp),
        )
    }
}

@Composable
private fun HeaderPanel(
    showGrille: Boolean,
    isSpectrumMode: Boolean,
    themeMode: AppThemeMode,
    scale: Float,
    onToggleSpectrum: () -> Unit,
    onCycleThemeMode: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val palette = LocalBraunColors.current
    val haptic = LocalHapticFeedback.current

    BraunPanel(
        cornerRadius = (11f * scale).dp,
        modifier = modifier,
    ) {
        Row(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = (12f * scale).dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy((10f * scale).dp),
        ) {
            Text(
                text = "BrownBlaster",
                style = TextStyle(
                    fontSize = (16.5f * scale).sp,
                    fontWeight = FontWeight.SemiBold,
                    letterSpacing = (-0.35).sp,
                    color = palette.charcoal,
                ),
                maxLines = 1,
                softWrap = false,
            )

            if (showGrille) {
                BraunSpeakerGrille(
                    isActive = isSpectrumMode,
                    onClick = {
                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        onToggleSpectrum()
                    },
                    modifier = Modifier
                        .weight(1f)
                        .height((22f * scale).dp),
                )
            } else {
                Spacer(modifier = Modifier.weight(1f))
            }

            BraunThemeToggleButton(
                mode = themeMode,
                onCycle = onCycleThemeMode,
                scale = scale,
            )
        }
    }
}

@Composable
private fun EqAnalyzerPanel(
    uiState: BrownBlasterUiState,
    isSpectrumMode: Boolean,
    showRightScale: Boolean,
    scale: Float,
    onSetBandGain: (Float, Int) -> Unit,
    modifier: Modifier = Modifier,
) {
    val palette = LocalBraunColors.current
    val labelRowH = (11f * scale).dp
    val faderSpacing = (7f * scale).dp

    BraunPanel(
        cornerRadius = (11f * scale).dp,
        modifier = modifier,
    ) {
        Row(
            modifier = Modifier
                .fillMaxSize()
                .padding(
                    start = (8f * scale).dp,
                    end = (8f * scale).dp,
                    top = (11f * scale).dp,
                    bottom = (9f * scale).dp,
                ),
            horizontalArrangement = Arrangement.spacedBy((2f * scale).dp),
        ) {
            ScaleColumn(
                alignEnd = true,
                footer = "dB",
                labelRowHeight = labelRowH,
                spacing = faderSpacing,
                scale = scale,
                modifier = Modifier
                    .width((22f * scale).dp)
                    .fillMaxHeight(),
            )

            Crossfade(
                targetState = isSpectrumMode,
                animationSpec = tween(durationMillis = 200),
                label = "eqModeCrossfade",
                modifier = Modifier
                    .weight(1f)
                    .fillMaxHeight(),
            ) { spectrum ->
                if (spectrum) {
                    BraunSpectrumAnalyzer(
                        bandGains = uiState.bandGains,
                        bandLabels = BrownBandCurve.bandLabels,
                        spectrumLevels = uiState.spectrumLevels,
                        onSetGain = onSetBandGain,
                        columnSpacing = (1.5f * scale).dp,
                        scale = scale,
                        modifier = Modifier.fillMaxSize(),
                    )
                } else {
                    Row(
                        modifier = Modifier.fillMaxSize(),
                        horizontalArrangement = Arrangement.spacedBy((1.5f * scale).dp),
                    ) {
                        for (index in 0 until BrownBandCurve.BAND_COUNT) {
                            BraunFader(
                                gain = uiState.bandGains.getOrElse(index) { 0f },
                                label = BrownBandCurve.bandLabels[index],
                                onGainChange = { g -> onSetBandGain(g, index) },
                                scale = scale,
                                modifier = Modifier
                                    .weight(1f)
                                    .fillMaxHeight(),
                            )
                        }
                    }
                }
            }

            if (showRightScale) {
                ScaleColumn(
                    alignEnd = false,
                    footer = "Hz",
                    labelRowHeight = labelRowH,
                    spacing = faderSpacing,
                    scale = scale,
                    modifier = Modifier
                        .width((22f * scale).dp)
                        .fillMaxHeight(),
                )
            } else {
                Column(
                    modifier = Modifier
                        .width((15f * scale).dp)
                        .fillMaxHeight(),
                    verticalArrangement = Arrangement.Bottom,
                    horizontalAlignment = Alignment.End,
                ) {
                    Text(
                        text = "Hz",
                        style = TextStyle(
                            fontSize = (8.6f * scale).sp,
                            fontWeight = FontWeight.SemiBold,
                            color = palette.mutedLabel,
                        ),
                        maxLines = 1,
                        modifier = Modifier.height(labelRowH),
                    )
                }
            }
        }
    }
}

@Composable
private fun ScaleColumn(
    alignEnd: Boolean,
    footer: String,
    labelRowHeight: Dp,
    spacing: Dp,
    scale: Float,
    modifier: Modifier = Modifier,
) {
    val palette = LocalBraunColors.current
    val marks = remember {
        listOf(
            "+12" to 0.0f,
            "+6" to 0.25f,
            "0" to 0.50f,
            "-6" to 0.75f,
            "OFF" to 1.0f,
        )
    }

    Column(
        modifier = modifier,
        verticalArrangement = Arrangement.spacedBy(spacing),
    ) {
        BoxWithConstraints(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth(),
        ) {
            val h = maxHeight.value
            val thumbH = computeThumbHeightDp(h)
            val topY = thumbH * 0.5f
            val usable = max(1f, h - thumbH)
            val showMidMarks = usable >= 125f
            val rowEstH = 10f * scale

            for ((text, frac) in marks) {
                if (showMidMarks || frac == 0f || frac == 0.5f || frac == 1f) {
                    val yCenter = topY + frac * usable
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(rowEstH.dp)
                            .offset(y = (yCenter - rowEstH * 0.5f).dp),
                        contentAlignment = if (alignEnd) Alignment.CenterEnd else Alignment.CenterStart,
                    ) {
                        Text(
                            text = text,
                            style = TextStyle(
                                fontSize = (7.4f * scale).sp,
                                fontWeight = if (frac == 0.5f) FontWeight.SemiBold else FontWeight.Medium,
                                fontFeatureSettings = "tnum",
                                color = palette.mutedLabel.copy(alpha = if (frac == 0.5f) 0.95f else 0.78f),
                            ),
                            maxLines = 1,
                            softWrap = false,
                            overflow = TextOverflow.Clip,
                        )
                    }
                }
            }
        }

        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(labelRowHeight),
            contentAlignment = if (alignEnd) Alignment.CenterEnd else Alignment.CenterStart,
        ) {
            Text(
                text = footer,
                style = TextStyle(
                    fontSize = (8.2f * scale).sp,
                    fontWeight = FontWeight.SemiBold,
                    color = palette.mutedLabel.copy(alpha = 0.85f),
                ),
                maxLines = 1,
            )
        }
    }
}

@Composable
private fun VolumeModule(
    dialValue: Float,
    isPoweredOn: Boolean,
    showNumbers: Boolean,
    scale: Float,
    onPowerVolumeChange: (Float) -> Unit,
    onTogglePower: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val palette = LocalBraunColors.current
    BraunPanel(
        cornerRadius = (11f * scale).dp,
        modifier = modifier,
    ) {
        Box(modifier = Modifier.fillMaxSize()) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(horizontal = (10f * scale).dp, vertical = (7f * scale).dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy((3f * scale).dp),
            ) {
                BraunRotaryKnob(
                    volume = dialValue,
                    onVolumeChange = onPowerVolumeChange,
                    showScaleNumbers = showNumbers,
                    label = "Power and Volume",
                    isPowerSwitch = true,
                    isPoweredOn = isPoweredOn,
                    onPowerToggle = onTogglePower,
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth()
                        .padding(top = (3f * scale).dp),
                )
                ModuleLabel("VOLUME", scale = scale, modifier = Modifier.height((12f * scale).dp))
            }

            // Subtle Braun power pilot LED dot
            Box(
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .padding(top = (9f * scale).dp, end = (10f * scale).dp)
                    .size((5.5f * scale).dp)
                    .then(
                        if (isPoweredOn) {
                            Modifier.braunDropShadow(
                                color = palette.amberLED.copy(alpha = 0.8f),
                                blurRadius = (3.2f * scale).dp,
                                isCircle = true,
                            )
                        } else {
                            Modifier
                        },
                    )
                    .clip(CircleShape)
                    .background(if (isPoweredOn) palette.amberLED else palette.inactiveLED)
                    .border(0.45.dp, Color.Black.copy(alpha = 0.18f), CircleShape),
            )
        }
    }
}

@Composable
private fun SleepTimerModule(
    remainingSeconds: Int,
    isChargingKerfUnlock: Boolean,
    stacked: Boolean,
    useTwoByTwo: Boolean,
    scale: Float,
    onAddMinutes: (Int) -> Unit,
    onClear: () -> Unit,
    onPresetPressDown: (Int) -> Unit,
    onPresetReleased: (Int, Boolean) -> Unit,
    onPresetCancelled: (Int) -> Unit,
    modifier: Modifier = Modifier,
) {
    val palette = LocalBraunColors.current
    val haptic = LocalHapticFeedback.current
    val isActive = remainingSeconds > 0 || isChargingKerfUnlock
    val unitLabel = if (isChargingKerfUnlock) null else if (remainingSeconds > 3600) "HR" else null
    val readout = if (isChargingKerfUnlock) "88:88" else formatSleepReadout(remainingSeconds)

    BraunPanel(
        cornerRadius = (11f * scale).dp,
        modifier = modifier,
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(
                    start = (10f * scale).dp,
                    end = (10f * scale).dp,
                    top = (10f * scale).dp,
                    bottom = (7f * scale).dp,
                ),
            verticalArrangement = Arrangement.spacedBy((6f * scale).dp),
        ) {
            if (stacked) {
                Spacer(modifier = Modifier.weight(1f))

                SevenSegmentClockView(
                    text = readout,
                    isActive = isActive,
                    unitLabel = unitLabel,
                    scale = scale,
                    modifier = Modifier
                        .fillMaxWidth()
                        .aspectRatio(2.25f),
                )

                if (useTwoByTwo) {
                    PresetGridTwoByTwo(
                        scale = scale,
                        onAddMinutes = onAddMinutes,
                        onPresetPressDown = onPresetPressDown,
                        onPresetReleased = onPresetReleased,
                        onPresetCancelled = onPresetCancelled,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height((62f * scale).dp),
                    )
                } else {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(top = (4f * scale).dp)
                            .height((36f * scale).dp),
                        horizontalArrangement = Arrangement.spacedBy((6f * scale).dp),
                    ) {
                        for (minutes in BrownBandCurve.sleepPresets) {
                            SleepPresetButton(
                                minutes = minutes,
                                scale = scale,
                                onAddMinutes = onAddMinutes,
                                onPresetPressDown = onPresetPressDown,
                                onPresetReleased = onPresetReleased,
                                onPresetCancelled = onPresetCancelled,
                                modifier = Modifier
                                    .weight(1f)
                                    .fillMaxHeight(),
                            )
                        }
                    }
                }

                Spacer(modifier = Modifier.weight(1f))
            } else {
                Row(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy((8f * scale).dp),
                ) {
                    SevenSegmentClockView(
                        text = readout,
                        isActive = isActive,
                        unitLabel = unitLabel,
                        scale = scale,
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxHeight(),
                    )
                    PresetGridTwoByTwo(
                        scale = scale,
                        onAddMinutes = onAddMinutes,
                        onPresetPressDown = onPresetPressDown,
                        onPresetReleased = onPresetReleased,
                        onPresetCancelled = onPresetCancelled,
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxHeight(),
                    )
                }
            }

            // Bottom caption row with icon-only counterclockwise reset button when active (no "RESET" text)
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height((12f * scale).dp),
                contentAlignment = Alignment.Center,
            ) {
                ModuleLabel("SLEEP TIMER", scale = scale)

                if (remainingSeconds > 0) {
                    Box(
                        modifier = Modifier
                            .align(Alignment.CenterEnd)
                            .size(width = (24f * scale).dp, height = (18f * scale).dp)
                            .clickable(
                                interactionSource = remember { MutableInteractionSource() },
                                indication = null,
                                onClick = {
                                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                    onClear()
                                },
                            )
                            .semantics {
                                contentDescription = "Reset sleep timer"
                                role = Role.Button
                            },
                        contentAlignment = Alignment.CenterEnd,
                    ) {
                        BraunResetGlyph(
                            color = palette.orange,
                            modifier = Modifier.size((10.5f * scale).dp),
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun PresetGridTwoByTwo(
    scale: Float,
    onAddMinutes: (Int) -> Unit,
    onPresetPressDown: (Int) -> Unit,
    onPresetReleased: (Int, Boolean) -> Unit,
    onPresetCancelled: (Int) -> Unit,
    modifier: Modifier = Modifier,
) {
    val gap = (5f * scale).dp
    Column(
        modifier = modifier,
        verticalArrangement = Arrangement.spacedBy(gap),
    ) {
        Row(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(gap),
        ) {
            SleepPresetButton(
                minutes = 15,
                scale = scale,
                onAddMinutes = onAddMinutes,
                onPresetPressDown = onPresetPressDown,
                onPresetReleased = onPresetReleased,
                onPresetCancelled = onPresetCancelled,
                modifier = Modifier.weight(1f).fillMaxHeight(),
            )
            SleepPresetButton(
                minutes = 30,
                scale = scale,
                onAddMinutes = onAddMinutes,
                onPresetPressDown = onPresetPressDown,
                onPresetReleased = onPresetReleased,
                onPresetCancelled = onPresetCancelled,
                modifier = Modifier.weight(1f).fillMaxHeight(),
            )
        }
        Row(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(gap),
        ) {
            SleepPresetButton(
                minutes = 45,
                scale = scale,
                onAddMinutes = onAddMinutes,
                onPresetPressDown = onPresetPressDown,
                onPresetReleased = onPresetReleased,
                onPresetCancelled = onPresetCancelled,
                modifier = Modifier.weight(1f).fillMaxHeight(),
            )
            SleepPresetButton(
                minutes = 60,
                scale = scale,
                onAddMinutes = onAddMinutes,
                onPresetPressDown = onPresetPressDown,
                onPresetReleased = onPresetReleased,
                onPresetCancelled = onPresetCancelled,
                modifier = Modifier.weight(1f).fillMaxHeight(),
            )
        }
    }
}

@Composable
private fun SleepPresetButton(
    minutes: Int,
    scale: Float,
    onAddMinutes: (Int) -> Unit,
    onPresetPressDown: (Int) -> Unit,
    onPresetReleased: (Int, Boolean) -> Unit,
    onPresetCancelled: (Int) -> Unit,
    modifier: Modifier = Modifier,
) {
    val palette = LocalBraunColors.current
    val haptic = LocalHapticFeedback.current

    if (minutes == 15 || minutes == 60) {
        var isPressed by remember { mutableStateOf(false) }
        val currentPressDown by rememberUpdatedState(onPresetPressDown)
        val currentReleased by rememberUpdatedState(onPresetReleased)
        val currentCancelled by rememberUpdatedState(onPresetCancelled)
        val currentAddMinutes by rememberUpdatedState(onAddMinutes)

        DisposableEffect(Unit) {
            onDispose {
                if (isPressed) {
                    isPressed = false
                    currentCancelled(minutes)
                }
            }
        }

        BraunKeycapSurface(
            isPressed = isPressed,
            isActive = false,
            cornerRadius = (5.5f * scale).dp,
            modifier = modifier
                .pointerInput(minutes) {
                    awaitPointerEventScope {
                        while (true) {
                            val downEvent = awaitPointerEvent()
                            val down = downEvent.changes.firstOrNull { it.pressed && !it.previousPressed } ?: continue
                            isPressed = true
                            currentPressDown(minutes)
                            var lastPos = down.position
                            var releasedNormally = false
                            while (true) {
                                val event = awaitPointerEvent()
                                val change = event.changes.firstOrNull { it.id == down.id } ?: break
                                lastPos = change.position
                                if (!change.pressed) {
                                    releasedNormally = true
                                    break
                                }
                            }
                            isPressed = false
                            val inside = releasedNormally &&
                                lastPos.x in 0f..size.width.toFloat() &&
                                lastPos.y in 0f..size.height.toFloat()
                            currentReleased(minutes, inside)
                        }
                    }
                }
                .semantics {
                    contentDescription = "Add $minutes minutes to sleep timer"
                    role = Role.Button
                    onClick {
                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        currentAddMinutes(minutes)
                        true
                    }
                },
        ) {
            Text(
                text = minutes.toString(),
                style = TextStyle(
                    fontSize = (10.5f * scale).sp,
                    fontWeight = FontWeight.SemiBold,
                    fontFeatureSettings = "tnum",
                    color = palette.charcoal,
                ),
                maxLines = 1,
            )
        }
    } else {
        BraunKeycap(
            onClick = {
                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                onAddMinutes(minutes)
            },
            cornerRadius = (5.5f * scale).dp,
            modifier = modifier.semantics {
                contentDescription = "Add $minutes minutes to sleep timer"
                role = Role.Button
            },
        ) {
            Text(
                text = minutes.toString(),
                style = TextStyle(
                    fontSize = (10.5f * scale).sp,
                    fontWeight = FontWeight.SemiBold,
                    fontFeatureSettings = "tnum",
                    color = palette.charcoal,
                ),
                maxLines = 1,
            )
        }
    }
}

@Composable
private fun OutputModule(
    isPortrait: Boolean,
    scale: Float,
    routeState: AudioRouteState,
    onOpenOutputSheet: () -> Unit,
    modifier: Modifier = Modifier,
) {
    BraunPanel(
        cornerRadius = (11f * scale).dp,
        modifier = modifier,
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(
                    start = ((if (isPortrait) 14f else 8f) * scale).dp,
                    end = ((if (isPortrait) 14f else 8f) * scale).dp,
                    top = (8f * scale).dp,
                    bottom = (7f * scale).dp,
                ),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy((5f * scale).dp),
        ) {
            Row(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(((if (isPortrait) 10f else 5f) * scale).dp),
            ) {
                for (kind in OutputRouteKind.entries) {
                    OutputRouteColumn(
                        kind = kind,
                        isActive = routeState.activeRoute == kind,
                        isTablet = routeState.isTablet,
                        activeDeviceName = routeState.activeDeviceName,
                        isPortrait = isPortrait,
                        scale = scale,
                        onClick = onOpenOutputSheet,
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxHeight(),
                    )
                }
            }

            ModuleLabel("OUTPUT", scale = scale, modifier = Modifier.height((12f * scale).dp))
        }
    }
}

@Composable
private fun OutputRouteColumn(
    kind: OutputRouteKind,
    isActive: Boolean,
    isTablet: Boolean,
    activeDeviceName: String,
    isPortrait: Boolean,
    scale: Float,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val palette = LocalBraunColors.current
    val haptic = LocalHapticFeedback.current
    val interactionSource = remember { MutableInteractionSource() }
    val isPressed by interactionSource.collectIsPressedAsState()
    val pressScale by animateFloatAsState(
        targetValue = if (isPressed) 0.95f else 1.0f,
        animationSpec = tween(durationMillis = 80),
        label = "routeScale",
    )
    val pressOffsetY by animateFloatAsState(
        targetValue = if (isPressed) 0.9f else 0f,
        animationSpec = tween(durationMillis = 80),
        label = "routeOffset",
    )
    val keyH = ((if (isPortrait) 36f else 28f) * scale).dp
    val keyCorner = (5.5f * scale).dp
    val keyShape = RoundedCornerShape(keyCorner)
    val title = kind.title(isTablet)

    Column(
        modifier = modifier
            .scale(pressScale)
            .offset { IntOffset(0, pressOffsetY.dp.roundToPx()) }
            .clickable(
                interactionSource = interactionSource,
                indication = null,
                onClick = {
                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                    onClick()
                },
            )
            .semantics {
                contentDescription = "$title output"
                stateDescription = if (isActive) "Active, $activeDeviceName" else "Inactive"
                role = Role.Button
            },
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy((4.5f * scale).dp, Alignment.CenterVertically),
    ) {
        // Sleek recessed LED indicator bar
        Box(
            modifier = Modifier
                .size(width = (14f * scale).dp, height = (3.2f * scale).dp)
                .then(
                    if (isActive) {
                        Modifier.braunDropShadow(
                            color = palette.amberLED.copy(alpha = 0.75f),
                            blurRadius = (3.5f * scale).dp,
                            cornerRadius = (2f * scale).dp,
                        )
                    } else {
                        Modifier
                    },
                )
                .clip(CircleShape)
                .background(if (isActive) palette.amberLED else palette.inactiveLED)
                .border(0.45.dp, Color.Black.copy(alpha = 0.17f), CircleShape),
        )

        // Tactile beveled hardware keycap
        Box(
            modifier = Modifier
                .then(if (isPortrait) Modifier.fillMaxWidth().widthIn(max = (86f * scale).dp) else Modifier.fillMaxWidth())
                .height(keyH)
                .braunDropShadow(
                    color = palette.keyShadow,
                    blurRadius = if (isPressed) 1.0.dp else 3.4.dp,
                    offsetX = if (isPressed) 0.dp else 0.7.dp,
                    offsetY = if (isPressed) 0.5.dp else 2.6.dp,
                    cornerRadius = keyCorner,
                )
                .braunDropShadow(
                    color = palette.keyContact,
                    blurRadius = if (isPressed) 0.4.dp else 1.0.dp,
                    offsetX = 0.dp,
                    offsetY = if (isPressed) 0.2.dp else 0.9.dp,
                    cornerRadius = keyCorner,
                )
                .clip(keyShape)
                .background(
                    Brush.verticalGradient(
                        if (isPressed) {
                            listOf(palette.keyPressedTop, palette.keyPressedBottom)
                        } else {
                            listOf(palette.keyTop, palette.keyMid, palette.keyBottom)
                        },
                    ),
                )
                .background(if (isActive) palette.orange.copy(alpha = 0.08f) else Color.Transparent)
                .border(
                    width = 0.9.dp,
                    brush = Brush.verticalGradient(
                        if (isPressed) {
                            listOf(Color.Black.copy(alpha = 0.14f), Color.Transparent)
                        } else {
                            listOf(palette.keyHighlight, Color.Transparent)
                        },
                    ),
                    shape = keyShape,
                )
                .border(
                    width = if (isPressed || isActive) 1.0.dp else 0.85.dp,
                    color = if (isPressed || isActive) {
                        palette.orange.copy(alpha = if (isPressed) 0.85f else 0.45f)
                    } else {
                        palette.keyBorder
                    },
                    shape = keyShape,
                ),
            contentAlignment = Alignment.Center,
        ) {
            BraunOutputRouteGlyph(
                kind = kind,
                isTablet = isTablet,
                color = if (isActive) palette.orange else palette.charcoal.copy(alpha = 0.84f),
                modifier = Modifier.size(((if (isPortrait) 15f else 13f) * scale).dp),
            )
        }

        Text(
            text = title,
            style = TextStyle(
                fontSize = (7.8f * scale).sp,
                fontWeight = if (isActive) FontWeight.SemiBold else FontWeight.Medium,
                color = if (isActive) palette.charcoal else palette.mutedLabel,
                textAlign = TextAlign.Center,
            ),
            maxLines = 1,
            softWrap = false,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

@Composable
private fun ModuleLabel(
    text: String,
    scale: Float,
    modifier: Modifier = Modifier,
) {
    val palette = LocalBraunColors.current
    Text(
        text = text,
        style = TextStyle(
            fontSize = (8.6f * scale).sp,
            fontWeight = FontWeight.SemiBold,
            letterSpacing = 0.8.sp,
            color = palette.mutedLabel,
        ),
        maxLines = 1,
        modifier = modifier,
    )
}

private fun formatSleepReadout(remaining: Int): String {
    if (remaining <= 0) return "--:--"
    return if (remaining > 3600) {
        val totalMinutes = (remaining + 59) / 60
        val hours = totalMinutes / 60
        val minutes = totalMinutes % 60
        String.format(Locale.US, "%02d:%02d", hours, minutes)
    } else {
        val minutes = remaining / 60
        val seconds = remaining % 60
        String.format(Locale.US, "%02d:%02d", minutes, seconds)
    }
}

// MARK: - Output Device Picker Bottom Sheet

@Composable
private fun OutputDevicePickerSheet(
    routeState: AudioRouteState,
    castState: CastState,
    onDismiss: () -> Unit,
    onOpenSystemAudioPicker: () -> Unit,
    onConnectCast: (CastDevice) -> Unit,
    onDisconnectCast: () -> Unit,
) {
    val palette = LocalBraunColors.current

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 16.dp, vertical = 14.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        // Sheet header
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Text(
                text = "Connect to a Device",
                style = TextStyle(
                    fontSize = 17.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = palette.charcoal,
                ),
            )
            Text(
                text = "Done",
                style = TextStyle(
                    fontSize = 15.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = palette.orange,
                ),
                modifier = Modifier
                    .clickable(onClick = onDismiss)
                    .padding(horizontal = 6.dp, vertical = 4.dp),
            )
        }

        OutputDevicePickerContent(
            routeState = routeState,
            castState = castState,
            onOpenSystemAudioPicker = onOpenSystemAudioPicker,
            onConnectCast = onConnectCast,
            onDisconnectCast = onDisconnectCast,
        )

        Spacer(modifier = Modifier.height(14.dp))
    }
}

@Composable
fun OutputDevicePickerContent(
    routeState: AudioRouteState,
    castState: CastState,
    onOpenSystemAudioPicker: () -> Unit,
    onConnectCast: (CastDevice) -> Unit,
    onDisconnectCast: () -> Unit,
) {
    val palette = LocalBraunColors.current

    Column(
        modifier = Modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        // Current output card
        BraunPanel(modifier = Modifier.fillMaxWidth()) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(14.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Box(
                    modifier = Modifier
                        .size(40.dp)
                        .clip(CircleShape)
                        .background(palette.orange.copy(alpha = 0.14f)),
                    contentAlignment = Alignment.Center,
                ) {
                    BraunOutputRouteGlyph(
                        kind = routeState.activeRoute,
                        isTablet = routeState.isTablet,
                        color = palette.orange,
                        modifier = Modifier.size(19.dp),
                    )
                }

                Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        Box(
                            modifier = Modifier
                                .size(7.dp)
                                .braunDropShadow(
                                    color = palette.amberLED.copy(alpha = 0.8f),
                                    blurRadius = 3.dp,
                                    isCircle = true,
                                )
                                .clip(CircleShape)
                                .background(palette.amberLED),
                        )
                        Text(
                            text = "CURRENT OUTPUT",
                            style = TextStyle(
                                fontSize = 10.sp,
                                fontWeight = FontWeight.SemiBold,
                                letterSpacing = 0.6.sp,
                                color = palette.mutedLabel,
                            ),
                        )
                    }
                    Text(
                        text = routeState.activeDeviceName,
                        style = TextStyle(
                            fontSize = 16.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = palette.charcoal,
                        ),
                    )
                    Text(
                        text = routeState.activeRoute.title(routeState.isTablet),
                        style = TextStyle(
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Medium,
                            color = palette.mutedLabel,
                        ),
                    )
                }
            }
        }

        // System Phone & Bluetooth switcher
        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Text(
                text = "PHONE · BLUETOOTH",
                style = TextStyle(
                    fontSize = 10.sp,
                    fontWeight = FontWeight.SemiBold,
                    letterSpacing = 0.7.sp,
                    color = palette.mutedLabel,
                ),
            )
            BraunPanel(
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable(onClick = onOpenSystemAudioPicker),
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    BraunOutputRouteGlyph(
                        kind = OutputRouteKind.BLUETOOTH,
                        isTablet = routeState.isTablet,
                        color = palette.charcoal,
                        modifier = Modifier.size(20.dp),
                    )
                    Column(
                        modifier = Modifier.weight(1f),
                        verticalArrangement = Arrangement.spacedBy(2.dp),
                    ) {
                        Text(
                            text = "Speaker & Bluetooth Devices",
                            style = TextStyle(
                                fontSize = 14.sp,
                                fontWeight = FontWeight.SemiBold,
                                color = palette.charcoal,
                            ),
                        )
                        Text(
                            text = "Switch between device speaker, headphones, or Bluetooth audio",
                            style = TextStyle(fontSize = 12.sp, color = palette.mutedLabel),
                        )
                    }
                }
            }
        }

        // Google Cast section
        if (castState.isAvailable) {
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text(
                    text = "GOOGLE CAST",
                    style = TextStyle(
                        fontSize = 10.sp,
                        fontWeight = FontWeight.SemiBold,
                        letterSpacing = 0.7.sp,
                        color = palette.mutedLabel,
                    ),
                )
                BraunPanel(modifier = Modifier.fillMaxWidth()) {
                    if (castState.discoveredDevices.isNotEmpty()) {
                        Column(modifier = Modifier.fillMaxWidth()) {
                            castState.discoveredDevices.forEachIndexed { idx, device ->
                                val isThisConnected =
                                    castState.isConnected && castState.connectedDeviceName == device.name
                                if (idx > 0) {
                                    Box(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(horizontal = 12.dp)
                                            .height(0.6.dp)
                                            .background(palette.border.copy(alpha = 0.55f)),
                                    )
                                }
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clickable {
                                            if (!isThisConnected) onConnectCast(device)
                                        }
                                        .padding(12.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                                ) {
                                    BraunOutputRouteGlyph(
                                        kind = OutputRouteKind.CAST,
                                        isTablet = routeState.isTablet,
                                        color = if (isThisConnected) palette.orange else palette.charcoal,
                                        modifier = Modifier.size(18.dp),
                                    )
                                    Column(
                                        modifier = Modifier.weight(1f),
                                        verticalArrangement = Arrangement.spacedBy(2.dp),
                                    ) {
                                        Text(
                                            text = device.name,
                                            style = TextStyle(
                                                fontSize = 14.sp,
                                                fontWeight = FontWeight.SemiBold,
                                                color = palette.charcoal,
                                            ),
                                        )
                                        Text(
                                            text = device.modelName,
                                            style = TextStyle(fontSize = 12.sp, color = palette.mutedLabel),
                                        )
                                    }
                                    if (isThisConnected) {
                                        Text(
                                            text = "Disconnect",
                                            style = TextStyle(
                                                fontSize = 12.sp,
                                                fontWeight = FontWeight.SemiBold,
                                                color = palette.orange,
                                            ),
                                            modifier = Modifier
                                                .clickable(onClick = onDisconnectCast)
                                                .padding(horizontal = 6.dp, vertical = 4.dp),
                                        )
                                    }
                                }
                            }
                        }
                    } else {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(12.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp),
                        ) {
                            BraunOutputRouteGlyph(
                                kind = OutputRouteKind.CAST,
                                isTablet = routeState.isTablet,
                                color = palette.mutedLabel,
                                modifier = Modifier.size(18.dp),
                            )
                            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                Text(
                                    text = "Google Cast",
                                    style = TextStyle(
                                        fontSize = 14.sp,
                                        fontWeight = FontWeight.SemiBold,
                                        color = palette.charcoal,
                                    ),
                                )
                                Text(
                                    text = castState.statusMessage,
                                    style = TextStyle(fontSize = 12.sp, color = palette.mutedLabel),
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

// MARK: - Compose Previews for Visual Verification

private fun previewSpectrum(): List<Float> = List(SpectrumAnalyzer.POINT_COUNT) { i ->
    val u = i / (SpectrumAnalyzer.POINT_COUNT - 1f)
    val base = (0.70f - u * 0.45f) + 0.04f * sin(u * 14f * PI).toFloat()
    base.coerceIn(0.05f, 0.92f)
}

@Composable
private fun PreviewHost(
    darkTheme: Boolean,
    isPlaying: Boolean = true,
    remainingSeconds: Int = 2700,
    spectrumMode: Boolean = false,
) {
    BraunTheme(darkTheme = darkTheme) {
        BrownBlasterScreen(
            uiState = BrownBlasterUiState(
                isPlaying = isPlaying,
                volume = 0.72f,
                bandGains = BrownBandCurve.defaultBandGains.toList(),
                remainingSeconds = remainingSeconds,
                spectrumLevels = if (spectrumMode) previewSpectrum() else List(SpectrumAnalyzer.POINT_COUNT) { 0f },
                themeMode = if (darkTheme) AppThemeMode.DARK else AppThemeMode.LIGHT,
            ),
            routeState = AudioRouteState(
                activeRoute = OutputRouteKind.PHONE,
                activeDeviceName = "Phone Speaker",
                isTablet = false,
            ),
            castState = CastState(),
            onSetPowerVolume = {},
            onSetBandGain = { _, _ -> },
            onAddSleepMinutes = {},
            onClearSleepTimer = {},
            onCycleThemeMode = {},
            onSpectrumModeChanged = {},
            onRefreshRoutes = {},
            onOpenSystemAudioPicker = {},
            onStartCastDiscovery = {},
            onConnectCast = {},
            onDisconnectCast = {},
            initialSpectrumMode = spectrumMode,
        )
    }
}

@Preview(name = "Portrait Light", widthDp = 412, heightDp = 915, showBackground = true)
@Composable
fun BrownBlasterPortraitLightPreview() {
    PreviewHost(darkTheme = false)
}

@Preview(name = "Portrait Dark", widthDp = 412, heightDp = 915, showBackground = true)
@Composable
fun BrownBlasterPortraitDarkPreview() {
    PreviewHost(darkTheme = true)
}

@Preview(name = "Landscape Light", widthDp = 915, heightDp = 412, showBackground = true)
@Composable
fun BrownBlasterLandscapeLightPreview() {
    PreviewHost(darkTheme = false)
}

@Preview(name = "Spectrum Dark", widthDp = 412, heightDp = 915, showBackground = true)
@Composable
fun BrownBlasterSpectrumDarkPreview() {
    PreviewHost(darkTheme = true, spectrumMode = true)
}
