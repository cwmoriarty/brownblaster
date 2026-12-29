package com.cwmoriarty.brownblaster.ui

import androidx.compose.animation.Crossfade
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.horizontalScroll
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
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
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
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.cwmoriarty.brownblaster.audio.AppThemeMode
import com.cwmoriarty.brownblaster.audio.AudioRouteState
import com.cwmoriarty.brownblaster.audio.BrownBlasterUiState
import com.cwmoriarty.brownblaster.audio.KerfArpMode
import com.cwmoriarty.brownblaster.audio.KerfFXType
import com.cwmoriarty.brownblaster.audio.KerfGesturePoint
import com.cwmoriarty.brownblaster.audio.KerfPatternCategory
import com.cwmoriarty.brownblaster.audio.KerfPatternPreset
import com.cwmoriarty.brownblaster.audio.KerfPlaitsEngine
import com.cwmoriarty.brownblaster.audio.KerfSculptTool
import com.cwmoriarty.brownblaster.audio.KerfWaveFamily
import com.cwmoriarty.brownblaster.audio.OutputRouteKind
import java.util.Locale
import kotlin.math.abs
import kotlin.math.floor
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt

data class KerfActions(
    val onExitKerf: () -> Unit = {},
    val onSelectTool: (KerfSculptTool) -> Unit = {},
    val onToggleGestureLoop: () -> Unit = {},
    val onResetBlock: () -> Unit = {},
    val onBeginSculptStroke: () -> Unit = {},
    val onSculptBlock: (Float, Float, Float) -> Unit = { _, _, _ -> },
    val onEndSculptStroke: () -> Unit = {},
    val onTriggerNote: (Int) -> Unit = {},
    val onTriggerMidiNote: (Int, Float, Boolean) -> Unit = { _, _, _ -> },
    val onReleaseMidiNote: (Int) -> Unit = {},
    val onSelectPattern: (KerfPatternPreset, Boolean) -> Unit = { _, _ -> },
    val onStepPattern: (Int) -> Unit = {},
    val onSetStrike: (Float) -> Unit = {},
    val onSetBore: (Float) -> Unit = {},
    val onSetDrift: (Float) -> Unit = {},
    val onSetDecay: (Float) -> Unit = {},
    val onSetBpm: (Float) -> Unit = {},
    val onToggleSequencer: () -> Unit = {},
    val onSetSwing: (Int, Boolean) -> Unit = { _, _ -> },
    val onSetTuringAmount: (Int, Boolean) -> Unit = { _, _ -> },
    val onFinishLcdHold: () -> Unit = {},
    val onCycleScale: () -> Unit = {},
    val onRandomizePatch: () -> Unit = {},
    val onSelectWaveFamily: (KerfWaveFamily) -> Unit = {},
    val onSelectOrCycleHair: () -> Unit = {},
    val onStepPlaitsEngine: (Int) -> Unit = {},
    val onSelectOrCycleEightBit: () -> Unit = {},
    val onStepEightBitEngine: (Int) -> Unit = {},
    val onCycleArpMode: () -> Unit = {},
    val onDisableArp: () -> Unit = {},
    val onToggleArpHoldOrClear: () -> Unit = {},
    val onToggleArpNote: (Int) -> Unit = {},
    val onShiftOctave: (Int) -> Unit = {},
    val onToggleFX: (KerfFXType) -> Unit = {},
    val onSetFXParam: (KerfFXType, Int, Float) -> Unit = { _, _, _ -> },
    val onMoveFX: (Int, Int) -> Unit = { _, _ -> },
    val onResetFX: () -> Unit = {},
)

/**
 * Hidden Braun-styled synthesizer ("BP32") unlocked by setting all 12 EQ sliders to OFF
 * and holding `60`, or by holding `15` and `60` simultaneously.
 */
@Composable
fun KerfSynthScreen(
    uiState: BrownBlasterUiState,
    routeState: AudioRouteState,
    isMidiConnected: Boolean = false,
    isExternalClockLocked: Boolean = false,
    widthDp: Float,
    heightDp: Float,
    isWide: Boolean,
    scale: Float,
    onSetPowerVolume: (Float) -> Unit,
    onTogglePower: () -> Unit = {},
    onCycleThemeMode: () -> Unit,
    onOpenFXOutputSheet: () -> Unit,
    onOpenMidiSheet: () -> Unit = {},
    actions: KerfActions,
    initialSequencerView: Boolean = false,
) {
    var isSequencerView by remember { mutableStateOf(initialSequencerView) }
    var selectedCategory by remember { mutableStateOf(uiState.kerfPattern.category) }

    LaunchedEffect(uiState.kerfPattern) {
        selectedCategory = uiState.kerfPattern.category
    }

    Box(modifier = Modifier.size(width = widthDp.dp, height = heightDp.dp)) {
        if (isWide) {
            KerfLandscapeLayout(
                widthDp = widthDp,
                heightDp = heightDp,
                scale = scale,
                uiState = uiState,
                routeState = routeState,
                isMidiConnected = isMidiConnected,
                isExternalClockLocked = isExternalClockLocked,
                isSequencerView = isSequencerView,
                selectedCategory = selectedCategory,
                onSelectCategory = { cat ->
                    selectedCategory = cat
                    if (uiState.kerfPattern.category != cat) {
                        KerfPatternPreset.presetsIn(cat).firstOrNull()?.let { first ->
                            actions.onSelectPattern(first, true)
                        }
                    }
                },
                onToggleSequencerView = { isSequencerView = !isSequencerView },
                onSetPowerVolume = onSetPowerVolume,
                onTogglePower = onTogglePower,
                onCycleThemeMode = onCycleThemeMode,
                onOpenFXOutputSheet = onOpenFXOutputSheet,
                onOpenMidiSheet = onOpenMidiSheet,
                actions = actions,
            )
        } else {
            KerfPortraitLayout(
                widthDp = widthDp,
                heightDp = heightDp,
                scale = scale,
                uiState = uiState,
                routeState = routeState,
                isMidiConnected = isMidiConnected,
                isExternalClockLocked = isExternalClockLocked,
                isSequencerView = isSequencerView,
                selectedCategory = selectedCategory,
                onSelectCategory = { cat ->
                    selectedCategory = cat
                    if (uiState.kerfPattern.category != cat) {
                        KerfPatternPreset.presetsIn(cat).firstOrNull()?.let { first ->
                            actions.onSelectPattern(first, true)
                        }
                    }
                },
                onToggleSequencerView = { isSequencerView = !isSequencerView },
                onSetPowerVolume = onSetPowerVolume,
                onTogglePower = onTogglePower,
                onCycleThemeMode = onCycleThemeMode,
                onOpenFXOutputSheet = onOpenFXOutputSheet,
                onOpenMidiSheet = onOpenMidiSheet,
                actions = actions,
            )
        }
    }
}

@Composable
private fun KerfLandscapeLayout(
    widthDp: Float,
    heightDp: Float,
    scale: Float,
    uiState: BrownBlasterUiState,
    routeState: AudioRouteState,
    isMidiConnected: Boolean,
    isExternalClockLocked: Boolean,
    isSequencerView: Boolean,
    selectedCategory: KerfPatternCategory,
    onSelectCategory: (KerfPatternCategory) -> Unit,
    onToggleSequencerView: () -> Unit,
    onSetPowerVolume: (Float) -> Unit,
    onTogglePower: () -> Unit,
    onCycleThemeMode: () -> Unit,
    onOpenFXOutputSheet: () -> Unit,
    onOpenMidiSheet: () -> Unit,
    actions: KerfActions,
) {
    val gap = 9f * scale
    val availW = max(0f, widthDp - gap)
    val leftW = availW * 0.645f
    val rightW = availW * 0.355f
    val headerH = 38f * scale
    val mainH = max(120f, heightDp - headerH - gap)

    val rightUsable = max(0f, heightDp - gap * 2f)
    val dialsH = rightUsable * 0.36f
    val seqH = rightUsable * 0.30f
    val bottomH = rightUsable * 0.34f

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
            KerfHeaderPanel(
                showGrille = leftW >= 290f,
                isSequencerView = isSequencerView,
                isMidiConnected = isMidiConnected,
                themeMode = uiState.themeMode,
                scale = scale,
                onToggleSequencerView = onToggleSequencerView,
                onOpenMidiSheet = onOpenMidiSheet,
                onCycleThemeMode = onCycleThemeMode,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(headerH.dp),
            )
            KerfMainViewportPanel(
                uiState = uiState,
                isSequencerView = isSequencerView,
                selectedCategory = selectedCategory,
                onSelectCategory = onSelectCategory,
                compact = true,
                scale = scale,
                actions = actions,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(mainH.dp),
            )
        }

        Column(
            modifier = Modifier
                .width(rightW.dp)
                .height(heightDp.dp),
            verticalArrangement = Arrangement.spacedBy(gap.dp),
        ) {
            KerfDialsPanel(
                uiState = uiState,
                compact = true,
                scale = scale,
                actions = actions,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(dialsH.dp),
            )
            KerfControlModule(
                uiState = uiState,
                stacked = false,
                scale = scale,
                actions = actions,
                isExternalClockLocked = isExternalClockLocked,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(seqH.dp),
            )
            KerfLandscapeBottomRow(
                panelWidthDp = rightW,
                scale = scale,
                uiState = uiState,
                routeState = routeState,
                onSetPowerVolume = onSetPowerVolume,
                onTogglePower = onTogglePower,
                onOpenFXOutputSheet = onOpenFXOutputSheet,
                actions = actions,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(bottomH.dp),
            )
        }
    }
}

@Composable
private fun KerfPortraitLayout(
    widthDp: Float,
    heightDp: Float,
    scale: Float,
    uiState: BrownBlasterUiState,
    routeState: AudioRouteState,
    isMidiConnected: Boolean,
    isExternalClockLocked: Boolean,
    isSequencerView: Boolean,
    selectedCategory: KerfPatternCategory,
    onSelectCategory: (KerfPatternCategory) -> Unit,
    onToggleSequencerView: () -> Unit,
    onSetPowerVolume: (Float) -> Unit,
    onTogglePower: () -> Unit,
    onCycleThemeMode: () -> Unit,
    onOpenFXOutputSheet: () -> Unit,
    onOpenMidiSheet: () -> Unit,
    actions: KerfActions,
) {
    val gap = 9f * scale
    val headerH = 42f * scale
    val bodyH = max(280f, heightDp - headerH - gap * 4f)
    val bottomH = (bodyH * 0.132f).coerceIn(80f * scale, 108f * scale)
    val midH = (bodyH * 0.22f).coerceIn(122f * scale, 168f * scale)
    val dialsH = (bodyH * 0.16f).coerceIn(88f * scale, 116f * scale)
    val mainH = max(150f, bodyH - bottomH - midH - dialsH)

    val midUsableW = max(0f, widthDp - gap)
    val leftMidW = midUsableW * 0.54f
    val rightMidW = midUsableW * 0.46f

    Column(
        modifier = Modifier.fillMaxSize(),
        verticalArrangement = Arrangement.spacedBy(gap.dp),
    ) {
        KerfHeaderPanel(
            showGrille = widthDp >= 300f,
            isSequencerView = isSequencerView,
            isMidiConnected = isMidiConnected,
            themeMode = uiState.themeMode,
            scale = scale,
            onToggleSequencerView = onToggleSequencerView,
            onOpenMidiSheet = onOpenMidiSheet,
            onCycleThemeMode = onCycleThemeMode,
            modifier = Modifier
                .fillMaxWidth()
                .height(headerH.dp),
        )

        KerfMainViewportPanel(
            uiState = uiState,
            isSequencerView = isSequencerView,
            selectedCategory = selectedCategory,
            onSelectCategory = onSelectCategory,
            compact = false,
            scale = scale,
            actions = actions,
            modifier = Modifier
                .fillMaxWidth()
                .height(mainH.dp),
        )

        KerfDialsPanel(
            uiState = uiState,
            compact = false,
            scale = scale,
            actions = actions,
            modifier = Modifier
                .fillMaxWidth()
                .height(dialsH.dp),
        )

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(midH.dp),
            horizontalArrangement = Arrangement.spacedBy(gap.dp),
        ) {
            KerfControlModule(
                uiState = uiState,
                stacked = true,
                scale = scale,
                actions = actions,
                isExternalClockLocked = isExternalClockLocked,
                modifier = Modifier
                    .width(leftMidW.dp)
                    .fillMaxHeight(),
            )
            KerfVolumePanel(
                dialValue = uiState.powerVolumeDialValue,
                isPoweredOn = uiState.isPlaying,
                showNumbers = true,
                scale = scale,
                onPowerVolumeChange = onSetPowerVolume,
                onTogglePower = onTogglePower,
                modifier = Modifier
                    .width(rightMidW.dp)
                    .fillMaxHeight(),
            )
        }

        KerfWaveOutputPanel(
            isPortrait = true,
            scale = scale,
            uiState = uiState,
            routeState = routeState,
            onOpenFXOutputSheet = onOpenFXOutputSheet,
            actions = actions,
            modifier = Modifier
                .fillMaxWidth()
                .height(bottomH.dp),
        )
    }
}

@Composable
private fun KerfHeaderPanel(
    showGrille: Boolean,
    isSequencerView: Boolean,
    isMidiConnected: Boolean,
    themeMode: AppThemeMode,
    scale: Float,
    onToggleSequencerView: () -> Unit,
    onOpenMidiSheet: () -> Unit,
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
                .padding(horizontal = (11f * scale).dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy((8f * scale).dp),
        ) {
            Text(
                text = "BP32",
                style = TextStyle(
                    fontSize = (15.5f * scale).sp,
                    fontWeight = FontWeight.SemiBold,
                    letterSpacing = (-0.35).sp,
                    color = palette.charcoal,
                ),
                maxLines = 1,
                softWrap = false,
            )

            if (showGrille) {
                BraunSpeakerGrille(
                    isActive = isSequencerView,
                    onClick = {
                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        onToggleSequencerView()
                    },
                    activeDescription = "Melody sequencer",
                    inactiveDescription = "Carving block",
                    modifier = Modifier
                        .weight(1f)
                        .height((22f * scale).dp),
                )
            } else {
                Spacer(modifier = Modifier.weight(1f))
            }

            // Bluetooth MIDI button
            BraunKeycap(
                onClick = {
                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                    onOpenMidiSheet()
                },
                cornerRadius = (5.5f * scale).dp,
                isActive = isMidiConnected,
                modifier = Modifier
                    .height((24f * scale).dp)
                    .semantics {
                        contentDescription = "Bluetooth MIDI"
                        stateDescription = if (isMidiConnected) "Connected" else "Not connected"
                        role = Role.Button
                    },
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Row(
                        modifier = Modifier.padding(horizontal = (5.5f * scale).dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy((3f * scale).dp),
                    ) {
                        BraunMidiWavesGlyph(
                            color = if (isMidiConnected) palette.orange else palette.charcoal.copy(alpha = 0.82f),
                            modifier = Modifier.size((10f * scale).dp),
                        )
                        Text(
                            text = "MIDI",
                            style = TextStyle(
                                fontSize = (7.4f * scale).sp,
                                fontWeight = FontWeight.Bold,
                                letterSpacing = 0.3.sp,
                                color = if (isMidiConnected) palette.orange else palette.charcoal.copy(alpha = 0.82f),
                            ),
                            maxLines = 1,
                            softWrap = false,
                        )
                    }
                    if (isMidiConnected) {
                        Box(
                            modifier = Modifier
                                .align(Alignment.TopEnd)
                                .padding(top = (2f * scale).dp, end = (2f * scale).dp)
                                .size((4.5f * scale).dp)
                                .clip(CircleShape)
                                .background(palette.amberLED),
                        )
                    }
                }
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
private fun KerfMainViewportPanel(
    uiState: BrownBlasterUiState,
    isSequencerView: Boolean,
    selectedCategory: KerfPatternCategory,
    onSelectCategory: (KerfPatternCategory) -> Unit,
    compact: Boolean,
    scale: Float,
    actions: KerfActions,
    modifier: Modifier = Modifier,
) {
    BraunPanel(
        cornerRadius = (11f * scale).dp,
        modifier = modifier,
    ) {
        Crossfade(
            targetState = isSequencerView,
            animationSpec = tween(durationMillis = 200),
            label = "kerfViewportCrossfade",
            modifier = Modifier
                .fillMaxSize()
                .padding(
                    start = (9f * scale).dp,
                    end = (9f * scale).dp,
                    top = ((if (compact) 8f else 9f) * scale).dp,
                    bottom = ((if (compact) 7f else 8f) * scale).dp,
                ),
        ) { seq ->
            if (seq) {
                KerfSequencerViewport(
                    uiState = uiState,
                    selectedCategory = selectedCategory,
                    onSelectCategory = onSelectCategory,
                    compact = compact,
                    scale = scale,
                    actions = actions,
                    modifier = Modifier.fillMaxSize(),
                )
            } else {
                KerfBlockViewport(
                    uiState = uiState,
                    compact = compact,
                    scale = scale,
                    actions = actions,
                    modifier = Modifier.fillMaxSize(),
                )
            }
        }
    }
}

@Composable
private fun KerfBlockViewport(
    uiState: BrownBlasterUiState,
    compact: Boolean,
    scale: Float,
    actions: KerfActions,
    modifier: Modifier = Modifier,
) {
    val palette = LocalBraunColors.current
    val haptic = LocalHapticFeedback.current
    val toolH = ((if (compact) 23f else 26f) * scale).dp
    val keyboardH = ((if (compact) 50f else 60f) * scale).dp
    val iconBtnW = ((if (compact) 25f else 28f) * scale).dp
    val isHairMode = uiState.kerfWaveFamily == KerfWaveFamily.HAIR
    val isEightBitMode = uiState.kerfWaveFamily == KerfWaveFamily.EIGHT_BIT
    val titleShape = RoundedCornerShape((5f * scale).dp)

    val activePitchClasses = remember(uiState.kerfSequencerRunning, uiState.kerfPattern, uiState.kerfScale) {
        if (uiState.kerfSequencerRunning) {
            uiState.kerfPattern.pitchClasses
        } else {
            uiState.kerfScale.pitchClasses
        }
    }

    Column(
        modifier = modifier,
        verticalArrangement = Arrangement.spacedBy(((if (compact) 6f else 7f) * scale).dp),
    ) {
        if (isHairMode) {
            // Mutable Instruments Plaits engine navigator: < | [GRN/RED] ENGINE NAME | >
            val plaits = uiState.kerfPlaitsEngine
            val badgeColor = if (plaits.isRedBank) palette.orange else palette.plaitsGreen
            val navW = (26f * scale).dp

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(toolH),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy((4.5f * scale).dp),
            ) {
                BraunKeycap(
                    onClick = {
                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        actions.onStepPlaitsEngine(-1)
                    },
                    cornerRadius = (5f * scale).dp,
                    modifier = Modifier
                        .width(navW)
                        .fillMaxHeight()
                        .semantics {
                            contentDescription = "Previous Plaits engine"
                            role = Role.Button
                        },
                ) {
                    BraunChevronGlyph(pointLeft = true, color = palette.charcoal, modifier = Modifier.size((9f * scale).dp))
                }

                Box(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxHeight()
                        .clip(titleShape)
                        .background(palette.wellRecess.copy(alpha = 0.65f))
                        .border(0.75.dp, palette.border.copy(alpha = 0.85f), titleShape)
                        .clickable {
                            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            actions.onSelectOrCycleHair()
                        }
                        .padding(horizontal = (7f * scale).dp)
                        .semantics {
                            contentDescription = "Active Plaits engine ${plaits.displayName}"
                            role = Role.Button
                        },
                    contentAlignment = Alignment.Center,
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy((5.5f * scale).dp),
                    ) {
                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape((3f * scale).dp))
                                .background(badgeColor.copy(alpha = 0.14f))
                                .padding(horizontal = (4.5f * scale).dp, vertical = (1.5f * scale).dp),
                        ) {
                            Text(
                                text = plaits.bankLabel,
                                style = TextStyle(
                                    fontSize = ((if (compact) 6.4f else 6.8f) * scale).sp,
                                    fontWeight = FontWeight.Bold,
                                    letterSpacing = 0.4.sp,
                                    color = badgeColor,
                                ),
                                maxLines = 1,
                                softWrap = false,
                            )
                        }
                        Text(
                            text = plaits.displayName.uppercase(Locale.US),
                            style = TextStyle(
                                fontSize = ((if (compact) 7.5f else 8.2f) * scale).sp,
                                fontWeight = FontWeight.Bold,
                                letterSpacing = 0.35.sp,
                                color = palette.charcoal,
                            ),
                            maxLines = 1,
                            softWrap = false,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                }

                BraunKeycap(
                    onClick = {
                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        actions.onStepPlaitsEngine(1)
                    },
                    cornerRadius = (5f * scale).dp,
                    modifier = Modifier
                        .width(navW)
                        .fillMaxHeight()
                        .semantics {
                            contentDescription = "Next Plaits engine"
                            role = Role.Button
                        },
                ) {
                    BraunChevronGlyph(pointLeft = false, color = palette.charcoal, modifier = Modifier.size((9f * scale).dp))
                }
            }

            // Live Mutable Plaits waveform LCD (drag X/Y to sweep Timbre & Morph live)
            val plaitsSamples = remember(plaits, uiState.kerfStrike, uiState.kerfBore, uiState.kerfDrift) {
                plaits.previewWaveform(uiState.kerfStrike, uiState.kerfBore, uiState.kerfDrift)
            }
            KerfEngineLcdCanvas(
                samples = plaitsSamples,
                xParam = uiState.kerfBore,
                yParam = uiState.kerfDrift,
                scale = scale,
                description = "Plaits waveform display",
                stateDesc = plaits.displayName,
                onDragXY = { x, y ->
                    actions.onSetBore(x)
                    actions.onSetDrift(y)
                },
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth(),
            )
        } else if (isEightBitMode) {
            // 10 Retro 8-Bit Video Game Sound Generators (PWM, Triangle & HPF)
            val chip = uiState.kerfEightBitEngine
            val badgeColor = when (chip.bankLabel) {
                "PWM" -> palette.orange
                "TRI" -> palette.plaitsGreen
                else -> palette.charcoal
            }
            val navW = (26f * scale).dp

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(toolH),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy((4.5f * scale).dp),
            ) {
                BraunKeycap(
                    onClick = {
                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        actions.onStepEightBitEngine(-1)
                    },
                    cornerRadius = (5f * scale).dp,
                    modifier = Modifier
                        .width(navW)
                        .fillMaxHeight()
                        .semantics {
                            contentDescription = "Previous 8-bit generator"
                            role = Role.Button
                        },
                ) {
                    BraunChevronGlyph(pointLeft = true, color = palette.charcoal, modifier = Modifier.size((9f * scale).dp))
                }

                Box(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxHeight()
                        .clip(titleShape)
                        .background(palette.wellRecess.copy(alpha = 0.65f))
                        .border(0.75.dp, palette.border.copy(alpha = 0.85f), titleShape)
                        .clickable {
                            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            actions.onSelectOrCycleEightBit()
                        }
                        .padding(horizontal = (7f * scale).dp)
                        .semantics {
                            contentDescription = "Active 8-bit generator ${chip.displayName}"
                            role = Role.Button
                        },
                    contentAlignment = Alignment.Center,
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy((5.5f * scale).dp),
                    ) {
                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape((3f * scale).dp))
                                .background(badgeColor.copy(alpha = 0.14f))
                                .padding(horizontal = (4.5f * scale).dp, vertical = (1.5f * scale).dp),
                        ) {
                            Text(
                                text = chip.bankLabel,
                                style = TextStyle(
                                    fontSize = ((if (compact) 6.4f else 6.8f) * scale).sp,
                                    fontWeight = FontWeight.Bold,
                                    letterSpacing = 0.4.sp,
                                    color = badgeColor,
                                ),
                                maxLines = 1,
                                softWrap = false,
                            )
                        }
                        Text(
                            text = chip.displayName.uppercase(Locale.US),
                            style = TextStyle(
                                fontSize = ((if (compact) 7.5f else 8.2f) * scale).sp,
                                fontWeight = FontWeight.Bold,
                                letterSpacing = 0.35.sp,
                                color = palette.charcoal,
                            ),
                            maxLines = 1,
                            softWrap = false,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                }

                BraunKeycap(
                    onClick = {
                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        actions.onStepEightBitEngine(1)
                    },
                    cornerRadius = (5f * scale).dp,
                    modifier = Modifier
                        .width(navW)
                        .fillMaxHeight()
                        .semantics {
                            contentDescription = "Next 8-bit generator"
                            role = Role.Button
                        },
                ) {
                    BraunChevronGlyph(pointLeft = false, color = palette.charcoal, modifier = Modifier.size((9f * scale).dp))
                }
            }

            val chipSamples = remember(chip, uiState.kerfStrike, uiState.kerfBore, uiState.kerfDrift) {
                chip.previewWaveform(uiState.kerfStrike, uiState.kerfBore, uiState.kerfDrift)
            }
            KerfEngineLcdCanvas(
                samples = chipSamples,
                xParam = uiState.kerfBore,
                yParam = uiState.kerfDrift,
                scale = scale,
                description = "8-bit waveform display",
                stateDesc = chip.displayName,
                onDragXY = { x, y ->
                    actions.onSetBore(x)
                    actions.onSetDrift(y)
                },
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth(),
            )
        } else {
            // 5 carving tools + gesture loop toggle + block reset icon
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(toolH),
                horizontalArrangement = Arrangement.spacedBy((4.5f * scale).dp),
            ) {
                for (tool in KerfSculptTool.entries) {
                    val isSelected = uiState.kerfTool == tool
                    BraunKeycap(
                        onClick = {
                            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            actions.onSelectTool(tool)
                        },
                        cornerRadius = (5f * scale).dp,
                        isActive = isSelected,
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxHeight()
                            .semantics {
                                contentDescription = "${tool.label} sculpting tool"
                                stateDescription = if (isSelected) "Selected" else "Not selected"
                                role = Role.Button
                            },
                    ) {
                        Text(
                            text = tool.label,
                            style = TextStyle(
                                fontSize = ((if (compact) 7.2f else 7.8f) * scale).sp,
                                fontWeight = FontWeight.Bold,
                                letterSpacing = 0.25.sp,
                                color = if (isSelected) palette.orange else palette.charcoal.copy(alpha = 0.84f),
                            ),
                            maxLines = 1,
                            softWrap = false,
                            overflow = TextOverflow.Clip,
                        )
                    }
                }

                BraunKeycap(
                    onClick = {
                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        actions.onToggleGestureLoop()
                    },
                    cornerRadius = (5f * scale).dp,
                    isActive = uiState.kerfGestureLoopEnabled,
                    modifier = Modifier
                        .width(iconBtnW)
                        .fillMaxHeight()
                        .semantics {
                            contentDescription = "Loop carving motion"
                            stateDescription = if (uiState.kerfGestureLoopEnabled) "On" else "Off"
                            role = Role.Button
                        },
                ) {
                    BraunLoopGlyph(
                        color = if (uiState.kerfGestureLoopEnabled) palette.orange else palette.charcoal.copy(alpha = 0.78f),
                        modifier = Modifier.size(((if (compact) 11f else 12f) * scale).dp),
                    )
                }

                BraunKeycap(
                    onClick = {
                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        actions.onResetBlock()
                    },
                    cornerRadius = (5f * scale).dp,
                    modifier = Modifier
                        .width(iconBtnW)
                        .fillMaxHeight()
                        .semantics {
                            contentDescription = "Reset carved block"
                            role = Role.Button
                        },
                ) {
                    BraunResetGlyph(
                        color = palette.charcoal.copy(alpha = 0.80f),
                        modifier = Modifier.size(((if (compact) 10.5f else 11.5f) * scale).dp),
                    )
                }
            }

            // Full-width sculpted acoustic block
            KerfCarvingBlockCanvas(
                block = uiState.kerfBlock,
                activeTool = uiState.kerfTool,
                gestureTrail = uiState.kerfGestureTrail,
                cursor = uiState.kerfGestureCursor,
                isLooping = uiState.kerfGestureLoopEnabled,
                scale = scale,
                onBeginStroke = actions.onBeginSculptStroke,
                onSculpt = actions.onSculptBlock,
                onEndStroke = actions.onEndSculptStroke,
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth(),
            )
        }

        // Latching Arpeggiator column + In-sequence / in-scale Braun keyboard
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(keyboardH),
            horizontalArrangement = Arrangement.spacedBy((5f * scale).dp),
        ) {
            KerfArpControlColumn(
                arpMode = uiState.kerfArpMode,
                arpLatch = uiState.kerfArpLatch,
                latchedCount = uiState.kerfArpLatchedNotes.size,
                octaveShift = uiState.kerfOctaveShift,
                compact = compact,
                scale = scale,
                onCycleArpMode = actions.onCycleArpMode,
                onDisableArp = actions.onDisableArp,
                onToggleHoldOrClear = actions.onToggleArpHoldOrClear,
                onShiftOctave = actions.onShiftOctave,
                modifier = Modifier
                    .width(((if (compact) 38f else 44f) * scale).dp)
                    .fillMaxHeight(),
            )

            KerfInScaleKeyboard(
                activePitchClasses = activePitchClasses,
                octaveShift = uiState.kerfOctaveShift,
                isArpLatchMode = uiState.kerfArpMode != KerfArpMode.OFF && uiState.kerfArpLatch,
                latchedNotes = uiState.kerfArpLatchedNotes,
                arpPlayingNote = uiState.kerfArpPlayingNote,
                scale = scale,
                onNoteOn = { midi -> actions.onTriggerMidiNote(midi, 0.92f, true) },
                onNoteOff = { midi -> actions.onReleaseMidiNote(midi) },
                onToggleArpNote = actions.onToggleArpNote,
                modifier = Modifier
                    .weight(1f)
                    .fillMaxHeight(),
            )
        }
    }
}

@Composable
private fun KerfArpControlColumn(
    arpMode: KerfArpMode,
    arpLatch: Boolean,
    latchedCount: Int,
    octaveShift: Int,
    compact: Boolean,
    scale: Float,
    onCycleArpMode: () -> Unit,
    onDisableArp: () -> Unit,
    onToggleHoldOrClear: () -> Unit,
    onShiftOctave: (Int) -> Unit,
    modifier: Modifier = Modifier,
) {
    val palette = LocalBraunColors.current
    val haptic = LocalHapticFeedback.current
    val arpActive = arpMode != KerfArpMode.OFF
    val hasLatched = latchedCount > 0
    val holdLabel = if (hasLatched) "CLR" else if (arpLatch) "HLD" else "MOM"
    val currentCycle by rememberUpdatedState(onCycleArpMode)
    val currentDisable by rememberUpdatedState(onDisableArp)

    Column(
        modifier = modifier,
        verticalArrangement = Arrangement.spacedBy((4f * scale).dp),
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f)
                .pointerInput(Unit) {
                    awaitEachGesture {
                        val down = awaitFirstDown(requireUnconsumed = false)
                        down.consume()
                        val releasedBeforeHold = withTimeoutOrNull(450L) {
                            while (true) {
                                val ev = awaitPointerEvent()
                                val ch = ev.changes.firstOrNull { it.id == down.id } ?: return@withTimeoutOrNull true
                                if (!ch.pressed) {
                                    ch.consume()
                                    return@withTimeoutOrNull true
                                }
                                ch.consume()
                            }
                        }
                        if (releasedBeforeHold == true) {
                            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            currentCycle()
                        } else {
                            haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                            currentDisable()
                            while (true) {
                                val ev = awaitPointerEvent()
                                val ch = ev.changes.firstOrNull { it.id == down.id } ?: break
                                if (!ch.pressed) break
                                ch.consume()
                            }
                        }
                    }
                }
                .semantics {
                    contentDescription = "Arpeggiator mode"
                    stateDescription = arpMode.displayName
                    role = Role.Button
                    onClick {
                        currentCycle()
                        true
                    }
                },
        ) {
            BraunKeycapSurface(
                isPressed = false,
                isActive = arpActive,
                cornerRadius = (5f * scale).dp,
                modifier = Modifier.fillMaxSize(),
            ) {
                Text(
                    text = arpMode.shortLabel,
                    style = TextStyle(
                        fontSize = ((if (compact) 7.2f else 7.8f) * scale).sp,
                        fontWeight = FontWeight.Bold,
                        letterSpacing = 0.3.sp,
                        color = if (arpActive) palette.orange else palette.charcoal.copy(alpha = 0.84f),
                    ),
                    maxLines = 1,
                    softWrap = false,
                )
                if (arpActive) {
                    Box(
                        modifier = Modifier
                            .align(Alignment.TopEnd)
                            .padding((3f * scale).dp)
                            .size((4.2f * scale).dp)
                            .clip(CircleShape)
                            .background(palette.amberLED),
                    )
                }
            }
        }

        BraunKeycap(
            onClick = {
                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                onToggleHoldOrClear()
            },
            cornerRadius = (5f * scale).dp,
            isActive = hasLatched || (arpActive && arpLatch),
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f)
                .semantics {
                    contentDescription = if (hasLatched) "Clear latched arpeggiator notes" else "Arpeggiator latch hold"
                    stateDescription = if (hasLatched) "$latchedCount notes latched" else if (arpLatch) "Hold on" else "Momentary"
                    role = Role.Button
                },
        ) {
            Text(
                text = holdLabel,
                style = TextStyle(
                    fontSize = ((if (compact) 6.8f else 7.4f) * scale).sp,
                    fontWeight = FontWeight.Bold,
                    letterSpacing = 0.25.sp,
                    color = when {
                        hasLatched -> palette.orange
                        arpLatch && arpActive -> palette.charcoal
                        else -> palette.mutedLabel
                    },
                ),
                maxLines = 1,
                softWrap = false,
            )
        }

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(((if (compact) 17f else 20f) * scale).dp),
            horizontalArrangement = Arrangement.spacedBy((2.5f * scale).dp),
        ) {
            BraunKeycap(
                onClick = {
                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                    onShiftOctave(-1)
                },
                cornerRadius = (4f * scale).dp,
                isActive = octaveShift < 0,
                modifier = Modifier
                    .weight(1f)
                    .fillMaxHeight()
                    .semantics {
                        contentDescription = "Octave down"
                        role = Role.Button
                    },
            ) {
                Text(
                    text = "−",
                    style = TextStyle(
                        fontSize = ((if (compact) 9f else 10f) * scale).sp,
                        fontWeight = FontWeight.Bold,
                        color = if (octaveShift < 0) palette.orange else palette.charcoal.copy(alpha = 0.84f),
                    ),
                )
            }
            BraunKeycap(
                onClick = {
                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                    onShiftOctave(1)
                },
                cornerRadius = (4f * scale).dp,
                isActive = octaveShift > 0,
                modifier = Modifier
                    .weight(1f)
                    .fillMaxHeight()
                    .semantics {
                        contentDescription = "Octave up"
                        role = Role.Button
                    },
            ) {
                Text(
                    text = "+",
                    style = TextStyle(
                        fontSize = ((if (compact) 9f else 10f) * scale).sp,
                        fontWeight = FontWeight.Bold,
                        color = if (octaveShift > 0) palette.orange else palette.charcoal.copy(alpha = 0.84f),
                    ),
                )
            }
        }
    }
}

@Composable
private fun KerfSequencerViewport(
    uiState: BrownBlasterUiState,
    selectedCategory: KerfPatternCategory,
    onSelectCategory: (KerfPatternCategory) -> Unit,
    compact: Boolean,
    scale: Float,
    actions: KerfActions,
    modifier: Modifier = Modifier,
) {
    val palette = LocalBraunColors.current
    val haptic = LocalHapticFeedback.current
    val tabH = ((if (compact) 20f else 22f) * scale).dp
    val stripH = ((if (compact) 22f else 25f) * scale).dp
    val categoryPresets = remember(selectedCategory) { KerfPatternPreset.presetsIn(selectedCategory) }

    Column(
        modifier = modifier,
        verticalArrangement = Arrangement.spacedBy(((if (compact) 5.5f else 6.5f) * scale).dp),
    ) {
        // 32/64-step melodic + counterpoint/bass LCD roll (live Turing Machine steps when mutated)
        KerfMelodyRollView(
            pattern = uiState.kerfPattern,
            activeStep = if (uiState.isPlaying && uiState.kerfSequencerRunning) uiState.kerfCurrentStep else -1,
            scale = scale,
            overrideSteps = uiState.kerfTuringDisplaySteps,
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth(),
        )

        // Category selector tabs: BACH · IDM·TEC · VGM · PC · TV
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(tabH),
            horizontalArrangement = Arrangement.spacedBy((4.0f * scale).dp),
        ) {
            for (category in KerfPatternCategory.entries) {
                val isSelected = selectedCategory == category
                BraunKeycap(
                    onClick = {
                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        onSelectCategory(category)
                    },
                    cornerRadius = (4.5f * scale).dp,
                    isActive = isSelected,
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxHeight()
                        .semantics {
                            contentDescription = "${category.label} category"
                            role = Role.Button
                        },
                ) {
                    Text(
                        text = category.label,
                        style = TextStyle(
                            fontSize = (7.0f * scale).sp,
                            fontWeight = if (isSelected) FontWeight.Bold else FontWeight.SemiBold,
                            letterSpacing = 0.35.sp,
                            color = if (isSelected) palette.orange else palette.charcoal.copy(alpha = 0.80f),
                        ),
                        maxLines = 1,
                        softWrap = false,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }

            var showCatalogDialog by remember { mutableStateOf(false) }
            BraunKeycap(
                onClick = {
                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                    showCatalogDialog = true
                },
                cornerRadius = (4.5f * scale).dp,
                isActive = false,
                modifier = Modifier
                    .width((26f * scale).dp)
                    .fillMaxHeight()
                    .semantics {
                        contentDescription = "Search 1,092 songs"
                        role = Role.Button
                    },
            ) {
                Text(
                    text = "⌕",
                    style = TextStyle(
                        fontSize = (11f * scale).sp,
                        fontWeight = FontWeight.Bold,
                        color = palette.charcoal.copy(alpha = 0.84f),
                    ),
                )
            }

            if (showCatalogDialog) {
                KerfCatalogDialog(
                    currentPattern = uiState.kerfPattern,
                    onSelect = { preset ->
                        actions.onSelectPattern(preset, true)
                        showCatalogDialog = false
                    },
                    onDismiss = { showCatalogDialog = false },
                )
            }
        }

        // One-tap pattern buttons for the selected category (LazyRow for smooth 1,024-Bach scrolling)
        LazyRow(
            modifier = Modifier
                .fillMaxWidth()
                .height(stripH),
            horizontalArrangement = Arrangement.spacedBy((4.5f * scale).dp),
        ) {
            items(categoryPresets, key = { it.ordinal }) { preset ->
                val selected = preset == uiState.kerfPattern
                BraunKeycap(
                    onClick = {
                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        actions.onSelectPattern(preset, true)
                    },
                    cornerRadius = (5f * scale).dp,
                    isActive = selected,
                    modifier = Modifier.fillMaxHeight(),
                ) {
                    Text(
                        text = preset.shortLabel,
                        style = TextStyle(
                            fontSize = (7.4f * scale).sp,
                            fontWeight = if (selected) FontWeight.Bold else FontWeight.SemiBold,
                            color = if (selected) palette.orange else palette.charcoal.copy(alpha = 0.84f),
                        ),
                        maxLines = 1,
                        softWrap = false,
                        modifier = Modifier.padding(horizontal = (7.5f * scale).dp),
                    )
                }
            }
        }
    }
}

// MARK: - 4 Synth Rotary Dials (Dynamic for Hair Plaits vs STRIKE · BORE · DRIFT · DECAY)

@Composable
private fun KerfDialsPanel(
    uiState: BrownBlasterUiState,
    compact: Boolean,
    scale: Float,
    actions: KerfActions,
    modifier: Modifier = Modifier,
) {
    val labels = when (uiState.kerfWaveFamily) {
        KerfWaveFamily.HAIR -> uiState.kerfPlaitsEngine.knobLabels
        KerfWaveFamily.EIGHT_BIT -> uiState.kerfEightBitEngine.knobLabels
        else -> listOf("STRIKE", "BORE", "DRIFT", "DECAY")
    }

    BraunPanel(
        cornerRadius = (11f * scale).dp,
        modifier = modifier,
    ) {
        Row(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = (6f * scale).dp, vertical = (6f * scale).dp),
            horizontalArrangement = Arrangement.spacedBy(((if (compact) 3f else 4f) * scale).dp),
        ) {
            KerfKnobTile(
                title = labels[0],
                value = uiState.kerfStrike,
                onValueChange = actions.onSetStrike,
                scale = scale,
                modifier = Modifier.weight(1f).fillMaxHeight(),
            )
            KerfKnobTile(
                title = labels[1],
                value = uiState.kerfBore,
                onValueChange = actions.onSetBore,
                scale = scale,
                modifier = Modifier.weight(1f).fillMaxHeight(),
            )
            KerfKnobTile(
                title = labels[2],
                value = uiState.kerfDrift,
                onValueChange = actions.onSetDrift,
                scale = scale,
                modifier = Modifier.weight(1f).fillMaxHeight(),
            )
            KerfKnobTile(
                title = labels[3],
                value = uiState.kerfDecay,
                onValueChange = actions.onSetDecay,
                scale = scale,
                modifier = Modifier.weight(1f).fillMaxHeight(),
            )
        }
    }
}

@Composable
private fun KerfKnobTile(
    title: String,
    value: Float,
    onValueChange: (Float) -> Unit,
    scale: Float,
    modifier: Modifier = Modifier,
) {
    Column(
        modifier = modifier,
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy((2f * scale).dp),
    ) {
        BraunRotaryKnob(
            volume = value,
            onVolumeChange = onValueChange,
            showScaleNumbers = false,
            label = title,
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth(),
        )
        KerfModuleLabel(title, scale = scale, modifier = Modifier.height((11f * scale).dp))
    }
}

@Composable
private fun KerfVolumePanel(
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
                    .padding(horizontal = (8f * scale).dp, vertical = (6f * scale).dp),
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
                        .padding(top = (2f * scale).dp),
                )
                KerfModuleLabel("VOLUME", scale = scale, modifier = Modifier.height((11f * scale).dp))
            }

            Box(
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .padding(top = (8f * scale).dp, end = (8f * scale).dp)
                    .size((5.2f * scale).dp)
                    .then(
                        if (isPoweredOn) {
                            Modifier.braunDropShadow(
                                color = palette.amberLED.copy(alpha = 0.8f),
                                blurRadius = (3.0f * scale).dp,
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
private fun KerfControlModule(
    uiState: BrownBlasterUiState,
    stacked: Boolean,
    scale: Float,
    actions: KerfActions,
    isExternalClockLocked: Boolean = false,
    modifier: Modifier = Modifier,
) {
    val palette = LocalBraunColors.current
    val haptic = LocalHapticFeedback.current
    val currentBpm by rememberUpdatedState(uiState.kerfBpm)
    val currentSetBpm by rememberUpdatedState(actions.onSetBpm)
    val readoutText = uiState.kerfStatusFlash ?: String.format(Locale.US, "%3d", uiState.kerfBpm.roundToInt())
    val unitLabel = when {
        uiState.kerfStatusFlash != null -> uiState.kerfStatusUnit
        isExternalClockLocked -> "EXT"
        else -> "BPM"
    }

    val bpmLcd: @Composable (Modifier) -> Unit = { lcdModifier ->
        SevenSegmentClockView(
            text = readoutText,
            isActive = uiState.isPlaying || uiState.kerfStatusFlash != null,
            unitLabel = unitLabel,
            scale = scale,
            description = "Tempo",
            modifier = lcdModifier.pointerInput(Unit) {
                awaitEachGesture {
                    val down = awaitFirstDown(requireUnconsumed = false)
                    val startBpm = currentBpm
                    val startPos = down.position
                    down.consume()
                    while (true) {
                        val event = awaitPointerEvent()
                        val change = event.changes.firstOrNull { it.id == down.id } ?: break
                        if (!change.pressed) break
                        val dx = change.position.x - startPos.x
                        val dy = change.position.y - startPos.y
                        val delta = ((dx - dy) / density) * 0.35f
                        currentSetBpm((startBpm + delta).roundToInt().toFloat().coerceIn(56f, 184f))
                        change.consume()
                    }
                }
            },
        )
    }

    val seqButton: @Composable (Modifier) -> Unit = { btnMod ->
        KerfHoldScrubKeycap(
            title = "SEQ",
            isActive = uiState.kerfSequencerRunning,
            showBadgeDot = uiState.kerfSwing > 0,
            badgeColor = palette.amberLED,
            value = uiState.kerfSwing,
            scale = scale,
            description = "Step sequencer",
            stateDesc = "${if (uiState.kerfSequencerRunning) "Running" else "Stopped"}, swing ${uiState.kerfSwing}",
            onTap = {
                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                actions.onToggleSequencer()
            },
            onScrubBegin = {
                actions.onSetSwing(uiState.kerfSwing, true)
            },
            onScrubChange = { nextSwing ->
                actions.onSetSwing(nextSwing, true)
            },
            onScrubEnd = { _ ->
                actions.onFinishLcdHold()
            },
            modifier = btnMod,
        )
    }

    val scaleButton: @Composable (Modifier) -> Unit = { btnMod ->
        BraunKeycap(
            onClick = {
                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                actions.onCycleScale()
            },
            cornerRadius = (5.5f * scale).dp,
            modifier = btnMod.semantics {
                contentDescription = "Musical scale"
                stateDescription = uiState.kerfScale.displayName
                role = Role.Button
            },
        ) {
            Text(
                text = "SCL",
                style = TextStyle(
                    fontSize = (9.0f * scale).sp,
                    fontWeight = FontWeight.SemiBold,
                    color = palette.charcoal,
                ),
                maxLines = 1,
                softWrap = false,
            )
        }
    }

    val randomButton: @Composable (Modifier) -> Unit = { btnMod ->
        val turingDesc = when {
            uiState.kerfTuringAmount == 0 -> if (uiState.kerfTuringLockedLoop) "Turing locked" else "Locked"
            uiState.kerfTuringAmount >= 128 -> "Turing pure random 128"
            else -> "Turing ${uiState.kerfTuringAmount}"
        }
        KerfHoldScrubKeycap(
            title = "RND",
            isActive = uiState.kerfTuringAmount > 0,
            showBadgeDot = uiState.kerfTuringAmount > 0 || uiState.kerfTuringLockedLoop,
            badgeColor = if (uiState.kerfTuringAmount > 0) palette.amberLED else palette.orange.copy(alpha = 0.65f),
            value = uiState.kerfTuringAmount,
            scale = scale,
            description = "Randomize melody and Turing Machine",
            stateDesc = turingDesc,
            onTap = {
                haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                actions.onRandomizePatch()
            },
            onScrubBegin = {
                actions.onSetTuringAmount(uiState.kerfTuringAmount, true)
            },
            onScrubChange = { nextTuring ->
                actions.onSetTuringAmount(nextTuring, true)
            },
            onScrubEnd = { didDrag ->
                if (!didDrag) {
                    val toggled = if (uiState.kerfTuringAmount == 0) 32 else 0
                    actions.onSetTuringAmount(toggled, false)
                } else {
                    actions.onFinishLcdHold()
                }
            },
            modifier = btnMod,
        )
    }

    val exitButton: @Composable (Modifier) -> Unit = { btnMod ->
        BraunKeycap(
            onClick = {
                haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                actions.onExitKerf()
            },
            cornerRadius = (5.5f * scale).dp,
            modifier = btnMod.semantics {
                contentDescription = "Exit BP32 synthesizer"
                role = Role.Button
            },
        ) {
            BraunExitGlyph(
                color = palette.charcoal.copy(alpha = 0.85f),
                modifier = Modifier.size((11.5f * scale).dp),
            )
        }
    }

    BraunPanel(
        cornerRadius = (11f * scale).dp,
        modifier = modifier,
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(
                    start = (9f * scale).dp,
                    end = (9f * scale).dp,
                    top = (8f * scale).dp,
                    bottom = (6f * scale).dp,
                ),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy((5f * scale).dp),
        ) {
            if (stacked) {
                Spacer(modifier = Modifier.weight(1f))
                bpmLcd(
                    Modifier
                        .fillMaxWidth()
                        .aspectRatio(2.35f),
                )
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height((33f * scale).dp),
                    horizontalArrangement = Arrangement.spacedBy((5f * scale).dp),
                ) {
                    seqButton(Modifier.weight(1f).fillMaxHeight())
                    scaleButton(Modifier.weight(1f).fillMaxHeight())
                    randomButton(Modifier.weight(1f).fillMaxHeight())
                    exitButton(Modifier.weight(1f).fillMaxHeight())
                }
                Spacer(modifier = Modifier.weight(1f))
            } else {
                Row(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy((7f * scale).dp),
                ) {
                    bpmLcd(
                        Modifier
                            .weight(1f)
                            .fillMaxHeight(),
                    )
                    Column(
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxHeight(),
                        verticalArrangement = Arrangement.spacedBy((5f * scale).dp),
                    ) {
                        Row(
                            modifier = Modifier
                                .weight(1f)
                                .fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy((5f * scale).dp),
                        ) {
                            seqButton(Modifier.weight(1f).fillMaxHeight())
                            scaleButton(Modifier.weight(1f).fillMaxHeight())
                        }
                        Row(
                            modifier = Modifier
                                .weight(1f)
                                .fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy((5f * scale).dp),
                        ) {
                            randomButton(Modifier.weight(1f).fillMaxHeight())
                            exitButton(Modifier.weight(1f).fillMaxHeight())
                        }
                    }
                }
            }

            KerfModuleLabel("SYNTH", scale = scale, modifier = Modifier.height((11f * scale).dp))
        }
    }
}

@Composable
private fun KerfHoldScrubKeycap(
    title: String,
    isActive: Boolean,
    showBadgeDot: Boolean,
    badgeColor: Color,
    value: Int,
    scale: Float,
    description: String,
    stateDesc: String,
    onTap: () -> Unit,
    onScrubBegin: () -> Unit,
    onScrubChange: (Int) -> Unit,
    onScrubEnd: (Boolean) -> Unit,
    modifier: Modifier = Modifier,
) {
    val palette = LocalBraunColors.current
    val haptic = LocalHapticFeedback.current
    var isPressed by remember { mutableStateOf(false) }
    var isScrubbing by remember { mutableStateOf(false) }

    val currentValue by rememberUpdatedState(value)
    val currentOnTap by rememberUpdatedState(onTap)
    val currentOnScrubBegin by rememberUpdatedState(onScrubBegin)
    val currentOnScrubChange by rememberUpdatedState(onScrubChange)
    val currentOnScrubEnd by rememberUpdatedState(onScrubEnd)

    val highlighted = isActive || isScrubbing

    BraunKeycapSurface(
        isPressed = isPressed,
        isActive = highlighted,
        cornerRadius = (5.5f * scale).dp,
        modifier = modifier
            .pointerInput(Unit) {
                val dragThresholdPx = 10f * density
                awaitEachGesture {
                    val down = awaitFirstDown(requireUnconsumed = false)
                    isPressed = true
                    isScrubbing = false
                    val startPos = down.position
                    var curPos = startPos
                    var didDrag = false
                    var startVal = currentValue
                    var lastEmitted = startVal
                    var anchorY = startPos.y
                    down.consume()

                    val preResult = withTimeoutOrNull(220L) {
                        while (true) {
                            val event = awaitPointerEvent()
                            val change = event.changes.firstOrNull { it.id == down.id }
                                ?: return@withTimeoutOrNull "UP"
                            curPos = change.position
                            if (!change.pressed) {
                                change.consume()
                                return@withTimeoutOrNull "UP"
                            }
                            if (abs(curPos.y - startPos.y) >= dragThresholdPx) {
                                change.consume()
                                return@withTimeoutOrNull "DRAG"
                            }
                            change.consume()
                        }
                    }

                    if (preResult == "UP") {
                        isPressed = false
                        isScrubbing = false
                        currentOnTap()
                        return@awaitEachGesture
                    }

                    isScrubbing = true
                    startVal = currentValue
                    lastEmitted = startVal
                    if (preResult == "DRAG") {
                        didDrag = true
                        anchorY = startPos.y
                        haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                        currentOnScrubBegin()
                        val dyDp = -(curPos.y - anchorY) / density
                        val firstVal = (startVal + (dyDp / 1.2f).roundToInt()).coerceIn(0, 128)
                        if (firstVal != lastEmitted) {
                            lastEmitted = firstVal
                            currentOnScrubChange(firstVal)
                        }
                    } else {
                        anchorY = curPos.y
                        haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                        currentOnScrubBegin()
                    }

                    while (true) {
                        val event = awaitPointerEvent()
                        val change = event.changes.firstOrNull { it.id == down.id } ?: break
                        curPos = change.position
                        if (!change.pressed) {
                            change.consume()
                            break
                        }
                        val dyDp = -(curPos.y - anchorY) / density
                        if (abs(dyDp) >= 4f) {
                            didDrag = true
                        }
                        val nextVal = (startVal + (dyDp / 1.2f).roundToInt()).coerceIn(0, 128)
                        if (nextVal != lastEmitted) {
                            val prev = lastEmitted
                            lastEmitted = nextVal
                            if (nextVal == 0 || nextVal == 128) {
                                haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                            } else if (nextVal / 4 != prev / 4) {
                                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            }
                            currentOnScrubChange(nextVal)
                        }
                        change.consume()
                    }

                    isPressed = false
                    isScrubbing = false
                    currentOnScrubEnd(didDrag)
                }
            }
            .semantics {
                contentDescription = description
                stateDescription = stateDesc
                role = Role.Button
                onClick {
                    currentOnTap()
                    true
                }
            },
    ) {
        Text(
            text = title,
            style = TextStyle(
                fontSize = (9.0f * scale).sp,
                fontWeight = if (highlighted) FontWeight.Bold else FontWeight.SemiBold,
                color = if (highlighted) palette.orange else palette.charcoal,
            ),
            maxLines = 1,
            softWrap = false,
        )
        if (showBadgeDot) {
            Box(
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .padding(top = (3.0f * scale).dp, end = (3.2f * scale).dp)
                    .size((4.0f * scale).dp)
                    .braunDropShadow(
                        color = badgeColor.copy(alpha = 0.7f),
                        blurRadius = (2.0f * scale).dp,
                        isCircle = true,
                    )
                    .clip(CircleShape)
                    .background(badgeColor),
            )
        }
    }
}

@Composable
private fun KerfLandscapeBottomRow(
    panelWidthDp: Float,
    scale: Float,
    uiState: BrownBlasterUiState,
    routeState: AudioRouteState,
    onSetPowerVolume: (Float) -> Unit,
    onTogglePower: () -> Unit,
    onOpenFXOutputSheet: () -> Unit,
    actions: KerfActions,
    modifier: Modifier = Modifier,
) {
    val gap = 9f * scale
    val usable = max(0f, panelWidthDp - gap)
    val volW = usable * 0.34f
    val waveW = usable * 0.66f

    Row(
        modifier = modifier,
        horizontalArrangement = Arrangement.spacedBy(gap.dp),
    ) {
        KerfVolumePanel(
            dialValue = uiState.powerVolumeDialValue,
            isPoweredOn = uiState.isPlaying,
            showNumbers = false,
            scale = scale,
            onPowerVolumeChange = onSetPowerVolume,
            onTogglePower = onTogglePower,
            modifier = Modifier
                .width(volW.dp)
                .fillMaxHeight(),
        )
        KerfWaveOutputPanel(
            isPortrait = false,
            scale = scale,
            uiState = uiState,
            routeState = routeState,
            onOpenFXOutputSheet = onOpenFXOutputSheet,
            actions = actions,
            modifier = Modifier
                .width(waveW.dp)
                .fillMaxHeight(),
        )
    }
}

@Composable
private fun KerfWaveOutputPanel(
    isPortrait: Boolean,
    scale: Float,
    uiState: BrownBlasterUiState,
    routeState: AudioRouteState,
    onOpenFXOutputSheet: () -> Unit,
    actions: KerfActions,
    modifier: Modifier = Modifier,
) {
    BraunPanel(
        cornerRadius = (11f * scale).dp,
        modifier = modifier,
    ) {
        Row(
            modifier = Modifier
                .fillMaxSize()
                .padding(
                    horizontal = ((if (isPortrait) 10f else 6f) * scale).dp,
                    vertical = (7f * scale).dp,
                ),
            horizontalArrangement = Arrangement.spacedBy(((if (isPortrait) 7f else 4f) * scale).dp),
        ) {
            for (family in KerfWaveFamily.entries) {
                KerfWaveColumn(
                    family = family,
                    isActive = uiState.kerfWaveFamily == family,
                    activePlaitsName = uiState.kerfPlaitsEngine.displayName,
                    activeEightBitName = uiState.kerfEightBitEngine.displayName,
                    isPortrait = isPortrait,
                    scale = scale,
                    onSelect = {
                        when (family) {
                            KerfWaveFamily.HAIR -> actions.onSelectOrCycleHair()
                            KerfWaveFamily.EIGHT_BIT -> actions.onSelectOrCycleEightBit()
                            else -> actions.onSelectWaveFamily(family)
                        }
                    },
                    modifier = Modifier.weight(1f).fillMaxHeight(),
                )
            }
            KerfOutputShortcutColumn(
                activeFXCount = uiState.activeKerfFXCount,
                routeState = routeState,
                isPortrait = isPortrait,
                scale = scale,
                onOpenFXOutputSheet = onOpenFXOutputSheet,
                modifier = Modifier.weight(1f).fillMaxHeight(),
            )
        }
    }
}

@Composable
private fun KerfWaveColumn(
    family: KerfWaveFamily,
    isActive: Boolean,
    activePlaitsName: String,
    activeEightBitName: String,
    isPortrait: Boolean,
    scale: Float,
    onSelect: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val palette = LocalBraunColors.current
    val haptic = LocalHapticFeedback.current
    val interactionSource = remember { MutableInteractionSource() }
    val isPressed by interactionSource.collectIsPressedAsState()
    val pressScale by animateFloatAsState(
        targetValue = if (isPressed) 0.96f else 1.0f,
        animationSpec = tween(durationMillis = 80),
        label = "waveScale",
    )
    val keyH = ((if (isPortrait) 34f else 26f) * scale).dp

    Column(
        modifier = modifier
            .scale(pressScale)
            .clickable(
                interactionSource = interactionSource,
                indication = null,
                onClick = {
                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                    onSelect()
                },
            )
            .semantics {
                contentDescription = when (family) {
                    KerfWaveFamily.HAIR -> "Hair Plaits synth"
                    KerfWaveFamily.EIGHT_BIT -> "8-bit chip synth"
                    else -> "${family.label} wave family"
                }
                stateDescription = if (isActive) {
                    when (family) {
                        KerfWaveFamily.HAIR -> activePlaitsName
                        KerfWaveFamily.EIGHT_BIT -> activeEightBitName
                        else -> "Active"
                    }
                } else {
                    "Inactive"
                }
                role = Role.Button
            },
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy((4f * scale).dp, Alignment.CenterVertically),
    ) {
        Box(
            modifier = Modifier
                .size(width = (13f * scale).dp, height = (3.0f * scale).dp)
                .then(
                    if (isActive) {
                        Modifier.braunDropShadow(
                            color = palette.amberLED.copy(alpha = 0.75f),
                            blurRadius = (3.2f * scale).dp,
                            cornerRadius = (2f * scale).dp,
                        )
                    } else {
                        Modifier
                    },
                )
                .clip(CircleShape)
                .background(if (isActive) palette.amberLED else palette.inactiveLED)
                .border(0.45.dp, Color.Black.copy(alpha = 0.18f), CircleShape),
        )

        BraunKeycapSurface(
            isPressed = isPressed,
            isActive = isActive,
            cornerRadius = (5.5f * scale).dp,
            modifier = Modifier
                .fillMaxWidth()
                .height(keyH),
        ) {
            BraunWaveFamilyGlyph(
                family = family,
                color = if (isActive) palette.orange else palette.charcoal.copy(alpha = 0.84f),
                modifier = Modifier.size(((if (isPortrait) 14f else 11.5f) * scale).dp),
            )
        }

        Text(
            text = family.label,
            style = TextStyle(
                fontSize = (7.5f * scale).sp,
                fontWeight = if (isActive) FontWeight.SemiBold else FontWeight.Medium,
                color = if (isActive) palette.charcoal else palette.mutedLabel,
                textAlign = TextAlign.Center,
            ),
            maxLines = 1,
            softWrap = false,
            overflow = TextOverflow.Clip,
        )
    }
}

@Composable
private fun KerfOutputShortcutColumn(
    activeFXCount: Int,
    routeState: AudioRouteState,
    isPortrait: Boolean,
    scale: Float,
    onOpenFXOutputSheet: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val palette = LocalBraunColors.current
    val haptic = LocalHapticFeedback.current
    val interactionSource = remember { MutableInteractionSource() }
    val isPressed by interactionSource.collectIsPressedAsState()
    val pressScale by animateFloatAsState(
        targetValue = if (isPressed) 0.96f else 1.0f,
        animationSpec = tween(durationMillis = 80),
        label = "outScale",
    )
    val isFXOrExternal = activeFXCount > 0 || routeState.activeRoute != OutputRouteKind.PHONE
    val keyH = ((if (isPortrait) 34f else 26f) * scale).dp

    Column(
        modifier = modifier
            .scale(pressScale)
            .clickable(
                interactionSource = interactionSource,
                indication = null,
                onClick = {
                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                    onOpenFXOutputSheet()
                },
            )
            .semantics {
                contentDescription = "FX rack and audio output"
                stateDescription = "$activeFXCount effects active, ${routeState.activeDeviceName}"
                role = Role.Button
            },
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy((4f * scale).dp, Alignment.CenterVertically),
    ) {
        Box(
            modifier = Modifier
                .size(width = (13f * scale).dp, height = (3.0f * scale).dp)
                .then(
                    if (isFXOrExternal) {
                        Modifier.braunDropShadow(
                            color = palette.amberLED.copy(alpha = 0.75f),
                            blurRadius = (3.2f * scale).dp,
                            cornerRadius = (2f * scale).dp,
                        )
                    } else {
                        Modifier
                    },
                )
                .clip(CircleShape)
                .background(if (isFXOrExternal) palette.amberLED else palette.inactiveLED)
                .border(0.45.dp, Color.Black.copy(alpha = 0.18f), CircleShape),
        )

        BraunKeycapSurface(
            isPressed = isPressed,
            isActive = isFXOrExternal,
            cornerRadius = (5.5f * scale).dp,
            modifier = Modifier
                .fillMaxWidth()
                .height(keyH),
        ) {
            BraunSlidersGlyph(
                color = if (isFXOrExternal) palette.orange else palette.charcoal.copy(alpha = 0.84f),
                modifier = Modifier.size(((if (isPortrait) 14f else 12f) * scale).dp),
            )
        }

        Text(
            text = "FX/OUT",
            style = TextStyle(
                fontSize = ((if (isPortrait) 7.4f else 6.6f) * scale).sp,
                fontWeight = if (isFXOrExternal) FontWeight.SemiBold else FontWeight.Medium,
                color = if (isFXOrExternal) palette.charcoal else palette.mutedLabel,
                textAlign = TextAlign.Center,
            ),
            maxLines = 1,
            softWrap = false,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

@Composable
private fun KerfModuleLabel(
    text: String,
    scale: Float,
    modifier: Modifier = Modifier,
) {
    val palette = LocalBraunColors.current
    Text(
        text = text,
        style = TextStyle(
            fontSize = (8.4f * scale).sp,
            fontWeight = FontWeight.SemiBold,
            letterSpacing = 0.8.sp,
            color = palette.mutedLabel,
        ),
        maxLines = 1,
        modifier = modifier,
    )
}

// MARK: - Recessed Braun LCD Carvable Block Canvas

@Composable
private fun KerfCarvingBlockCanvas(
    block: List<Float>,
    activeTool: KerfSculptTool,
    gestureTrail: List<KerfGesturePoint>,
    cursor: Pair<Float, Float>?,
    isLooping: Boolean,
    scale: Float,
    onBeginStroke: () -> Unit,
    onSculpt: (Float, Float, Float) -> Unit,
    onEndStroke: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val palette = LocalBraunColors.current
    val haptic = LocalHapticFeedback.current
    val radius = (7f * scale).dp
    val shape = RoundedCornerShape(radius)
    val currentBegin by rememberUpdatedState(onBeginStroke)
    val currentSculpt by rememberUpdatedState(onSculpt)
    val currentEnd by rememberUpdatedState(onEndStroke)

    Box(
        modifier = modifier
            .clip(shape)
            .background(
                Brush.linearGradient(
                    colors = listOf(palette.lcdTop, palette.lcdMid, palette.lcdBottom),
                ),
            )
            .braunInnerShadow(
                color = palette.innerShadow,
                blurRadius = (4.5f * scale).dp,
                offsetX = (1.2f * scale).dp,
                offsetY = (2.8f * scale).dp,
                cornerRadius = radius,
            )
            .braunInnerShadow(
                color = Color.Black.copy(alpha = if (palette.isDark) 0.55f else 0.14f),
                blurRadius = (1.4f * scale).dp,
                offsetX = 0.dp,
                offsetY = (0.9f * scale).dp,
                cornerRadius = radius,
            )
            .border(
                width = 1.15.dp,
                brush = Brush.linearGradient(
                    listOf(palette.lcdBorder, palette.lcdBorder.copy(alpha = 0.72f), palette.wellRimLight),
                ),
                shape = shape,
            )
            .pointerInput(scale) {
                val padX = (8f * scale) * density
                val padY = (10f * scale) * density
                awaitEachGesture {
                    val down = awaitFirstDown(requireUnconsumed = false)
                    val plotW = max(1f, size.width - padX * 2f)
                    val plotH = max(1f, size.height - padY * 2f)
                    var lastX = down.position.x
                    var lastBucket = -1

                    fun emitAt(pos: Offset) {
                        val u = ((pos.x - padX) / plotW).coerceIn(0f, 1f)
                        val normY = (pos.y - padY) / plotH
                        val v = ((0.5f - normY) / 0.44f).coerceIn(-1f, 1f)
                        val dx = (pos.x - lastX) / density
                        lastX = pos.x
                        val bucket = (u * 12f).toInt()
                        if (bucket != lastBucket) {
                            lastBucket = bucket
                            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        }
                        currentSculpt(u, v, dx)
                    }

                    currentBegin()
                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                    emitAt(down.position)
                    down.consume()

                    while (true) {
                        val event = awaitPointerEvent()
                        val change = event.changes.firstOrNull { it.id == down.id } ?: break
                        if (!change.pressed) break
                        emitAt(change.position)
                        change.consume()
                    }
                    currentEnd()
                }
            }
            .semantics {
                contentDescription = "Carvable synthesizer block"
                stateDescription = "Active tool ${activeTool.label}"
            },
    ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val ink = palette.lcdSegmentOn
            val padX = (8f * scale).dp.toPx()
            val padY = (10f * scale).dp.toPx()
            val plotW = max(1f, size.width - padX * 2f)
            val plotH = max(1f, size.height - padY * 2f)
            val midY = padY + plotH * 0.5f
            val hDash = PathEffect.dashPathEffect(floatArrayOf((3f * scale).dp.toPx(), (3f * scale).dp.toPx()))
            val vDash = PathEffect.dashPathEffect(floatArrayOf((2f * scale).dp.toPx(), (3f * scale).dp.toPx()))

            for (idx in 0 until 5) {
                val y = padY + (idx / 4f) * plotH
                val isZero = idx == 2
                drawLine(
                    color = ink.copy(alpha = if (isZero) 0.24f else 0.10f),
                    start = Offset(padX, y),
                    end = Offset(size.width - padX, y),
                    strokeWidth = ((if (isZero) 0.9f else 0.65f) * scale).dp.toPx(),
                    pathEffect = if (isZero) null else hDash,
                )
            }
            for (col in 1 until 8) {
                val x = padX + (col / 8f) * plotW
                drawLine(
                    color = ink.copy(alpha = 0.09f),
                    start = Offset(x, padY),
                    end = Offset(x, size.height - padY),
                    strokeWidth = (0.6f * scale).dp.toPx(),
                    pathEffect = vDash,
                )
            }

            if (block.size < 2) return@Canvas

            val denom = (block.size - 1).toFloat()
            val topPts = Array(block.size) { i ->
                val u = i / denom
                val x = padX + u * plotW
                val v = block[i].coerceIn(-1f, 1f)
                val y = midY - v * (plotH * 0.44f)
                Offset(x, y)
            }

            val layerCount = 5
            for (layer in layerCount downTo 1) {
                val frac = layer.toFloat() / (layerCount + 1).toFloat()
                val yShift = (frac * 14f * scale).dp.toPx()
                val compress = 1f - frac * 0.32f
                val slicePath = Path().apply {
                    for (i in topPts.indices) {
                        val pt = topPts[i]
                        val y = midY + (pt.y - midY) * compress + yShift
                        if (i == 0) moveTo(pt.x, y) else lineTo(pt.x, y)
                    }
                }
                drawPath(
                    path = slicePath,
                    color = ink.copy(alpha = (1f - frac) * 0.24f),
                    style = Stroke(width = (1.0f * scale).dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round),
                )
            }

            val topCurve = Path().apply {
                moveTo(topPts[0].x, topPts[0].y)
                for (i in 1 until topPts.size) {
                    lineTo(topPts[i].x, topPts[i].y)
                }
            }
            val bodyFill = Path().apply {
                addPath(topCurve)
                lineTo(padX + plotW, size.height - padY)
                lineTo(padX, size.height - padY)
                close()
            }
            val fillColors = if (palette.isDark) {
                listOf(Color(0x57B8E0BE), Color(0x248EC498), Color(0x086AA375))
            } else {
                listOf(Color(0x4D1C201B), Color(0x1F1C201B), Color(0x081C201B))
            }
            drawPath(
                path = bodyFill,
                brush = Brush.verticalGradient(
                    colors = fillColors,
                    startY = padY,
                    endY = size.height - padY,
                ),
            )

            if (palette.isDark) {
                drawPath(
                    path = topCurve,
                    color = Color(0x4D95E09D),
                    style = Stroke(width = (4.2f * scale).dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round),
                )
            }
            drawPath(
                path = topCurve,
                color = if (palette.isDark) Color(0xF2DCF0DC) else Color(0xE01C201B),
                style = Stroke(width = (1.9f * scale).dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round),
            )

            if (isLooping && gestureTrail.size >= 2) {
                val trailPath = Path().apply {
                    for (idx in gestureTrail.indices) {
                        val pt = gestureTrail[idx]
                        val gx = padX + pt.u * plotW
                        val gy = midY - pt.v * (plotH * 0.44f)
                        if (idx == 0) moveTo(gx, gy) else lineTo(gx, gy)
                    }
                }
                drawPath(
                    path = trailPath,
                    color = palette.orange.copy(alpha = 0.55f),
                    style = Stroke(
                        width = (1.3f * scale).dp.toPx(),
                        pathEffect = PathEffect.dashPathEffect(
                            floatArrayOf((3f * scale).dp.toPx(), (2.5f * scale).dp.toPx()),
                        ),
                    ),
                )
            }

            if (cursor != null) {
                val cx = padX + cursor.first * plotW
                val cy = midY - cursor.second * (plotH * 0.44f)
                val r = (6.5f * scale).dp.toPx()
                drawLine(
                    color = palette.orange.copy(alpha = 0.35f),
                    start = Offset(cx, padY),
                    end = Offset(cx, size.height - padY),
                    strokeWidth = (0.9f * scale).dp.toPx(),
                )
                drawCircle(
                    color = palette.orange.copy(alpha = 0.24f),
                    radius = r,
                    center = Offset(cx, cy),
                )
                drawCircle(
                    color = palette.orange,
                    radius = r,
                    center = Offset(cx, cy),
                    style = Stroke(width = (1.5f * scale).dp.toPx()),
                )
            }
        }
    }
}

// MARK: - In-Scale / In-Sequence Braun Keyboard (Natural Row + Matching Dark Accidentals Above)

private data class KeyboardKeySpec(
    val label: String,
    val midi: Int,
    val seamIndex: Float = 0f,
)

private val NOTE_NAMES = arrayOf("C", "C#", "D", "D#", "E", "F", "F#", "G", "G#", "A", "A#", "B")
private val NATURAL_PITCH_CLASSES = setOf(0, 2, 4, 5, 7, 9, 11)

private fun buildInKeyKeyboardLayout(
    rawPitchClasses: Set<Int>,
    octaveShift: Int = 0,
): Pair<List<KeyboardKeySpec>, List<KeyboardKeySpec>> {
    val pcs = rawPitchClasses.ifEmpty { NATURAL_PITCH_CLASSES }
    val octOff = octaveShift.coerceIn(-2, 2) * 12

    val natMidis = ((60 + octOff)..(72 + octOff))
        .filter { (((it % 12) + 12) % 12) in pcs && (((it % 12) + 12) % 12) in NATURAL_PITCH_CLASSES }
        .toMutableList()
    if (natMidis.size < 5) {
        for (m in (73 + octOff)..(79 + octOff)) {
            if (natMidis.size >= 6) break
            val pc = ((m % 12) + 12) % 12
            if (pc in pcs && pc in NATURAL_PITCH_CLASSES) {
                natMidis.add(m)
            }
        }
    }

    val minScan = min(60 + octOff, (natMidis.firstOrNull() ?: (60 + octOff)) - 1)
    val maxScan = max(71 + octOff, natMidis.lastOrNull() ?: (72 + octOff))
    val seenAccPc = mutableSetOf<Int>()
    val accMidis = (minScan..maxScan)
        .filter { (((it % 12) + 12) % 12) in pcs && (((it % 12) + 12) % 12) !in NATURAL_PITCH_CLASSES }
        .filter { seenAccPc.add(((it % 12) + 12) % 12) }

    if (natMidis.isEmpty()) {
        val fallback = accMidis.ifEmpty { listOf(60, 62, 64, 67, 69).map { it + octOff } }
        return fallback.mapIndexed { idx, m ->
            KeyboardKeySpec(NOTE_NAMES[((m % 12) + 12) % 12], m, idx.toFloat())
        } to emptyList()
    }

    val seenNatNames = mutableSetOf<String>()
    val naturals = natMidis.mapIndexed { idx, midi ->
        val base = NOTE_NAMES[midi % 12]
        val label = if (base in seenNatNames) "$base${(midi / 12) - 1}" else base
        seenNatNames.add(base)
        KeyboardKeySpec(label, midi, idx.toFloat())
    }

    val buckets = linkedMapOf<Int, MutableList<Int>>()
    for (midi in accMidis) {
        val k = natMidis.indexOfFirst { it > midi }.let { if (it < 0) natMidis.size else it }
        buckets.getOrPut(k) { mutableListOf() }.add(midi)
    }

    val accidentals = mutableListOf<KeyboardKeySpec>()
    for ((k, group) in buckets.entries.sortedBy { it.key }) {
        val baseSeam = when {
            k == 0 -> 0.34f
            k >= natMidis.size -> natMidis.size.toFloat() - 0.34f
            else -> k.toFloat()
        }
        if (group.size == 1) {
            val m = group[0]
            accidentals.add(KeyboardKeySpec(NOTE_NAMES[m % 12], m, baseSeam))
        } else {
            val spread = min(0.56f, 0.28f * (group.size - 1).toFloat())
            group.forEachIndexed { i, m ->
                val frac = i.toFloat() / (group.size - 1).toFloat() - 0.5f
                accidentals.add(KeyboardKeySpec(NOTE_NAMES[m % 12], m, baseSeam + frac * spread))
            }
        }
    }

    return naturals to accidentals
}

@Composable
private fun KerfInScaleKeyboard(
    activePitchClasses: Set<Int>,
    octaveShift: Int,
    isArpLatchMode: Boolean,
    latchedNotes: Set<Int>,
    arpPlayingNote: Int,
    scale: Float,
    onNoteOn: (Int) -> Unit,
    onNoteOff: (Int) -> Unit,
    onToggleArpNote: (Int) -> Unit,
    modifier: Modifier = Modifier,
) {
    val palette = LocalBraunColors.current
    val haptic = LocalHapticFeedback.current
    val currentNoteOn by rememberUpdatedState(onNoteOn)
    val currentNoteOff by rememberUpdatedState(onNoteOff)
    val currentToggleArp by rememberUpdatedState(onToggleArpNote)
    val currentArpLatchMode by rememberUpdatedState(isArpLatchMode)
    val layout = remember(activePitchClasses, octaveShift) { buildInKeyKeyboardLayout(activePitchClasses, octaveShift) }
    val naturals = layout.first
    val accidentals = layout.second
    val currentNaturals by rememberUpdatedState(naturals)
    val currentAccidentals by rememberUpdatedState(accidentals)
    var activeMidi by remember { mutableIntStateOf(-1) }

    BoxWithConstraints(
        modifier = modifier
            .pointerInput(scale) {
                awaitEachGesture {
                    val down = awaitFirstDown(requireUnconsumed = false)
                    var lastToggled = -1

                    fun resolveMidi(pos: Offset): Int {
                        val nats = currentNaturals
                        val accs = currentAccidentals
                        val totalW = max(1f, size.width.toFloat())
                        val colW = totalW / max(1, nats.size).toFloat()
                        val accW = min(colW * 0.64f, (38f * scale) * density)
                        val accH = size.height.toFloat() * 0.55f
                        if (pos.y <= accH + 4f && accs.isNotEmpty()) {
                            val halfHit = accW * 0.56f
                            var bestMidi = -1
                            var bestDist = halfHit + 1f
                            for (acc in accs) {
                                val cx = (acc.seamIndex * colW).coerceIn(accW * 0.52f, totalW - accW * 0.52f)
                                val dist = abs(pos.x - cx)
                                if (dist <= halfHit && dist < bestDist) {
                                    bestDist = dist
                                    bestMidi = acc.midi
                                }
                            }
                            if (bestMidi >= 0) return bestMidi
                        }
                        val idx = floor(pos.x / colW).toInt().coerceIn(0, nats.lastIndex)
                        return nats[idx].midi
                    }

                    fun updateAt(pos: Offset) {
                        val hit = resolveMidi(pos)
                        if (currentArpLatchMode) {
                            if (lastToggled != hit) {
                                lastToggled = hit
                                activeMidi = hit
                                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                currentToggleArp(hit)
                            }
                        } else if (activeMidi != hit) {
                            if (activeMidi >= 0) currentNoteOff(activeMidi)
                            activeMidi = hit
                            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            currentNoteOn(hit)
                        }
                    }

                    updateAt(down.position)
                    down.consume()

                    while (true) {
                        val event = awaitPointerEvent()
                        val change = event.changes.firstOrNull { it.id == down.id } ?: break
                        if (!change.pressed) break
                        updateAt(change.position)
                        change.consume()
                    }
                    if (!currentArpLatchMode && activeMidi >= 0) {
                        currentNoteOff(activeMidi)
                    }
                    activeMidi = -1
                }
            }
            .semantics {
                contentDescription = if (isArpLatchMode) "Latching arpeggiator keyboard" else "In-key synthesizer keyboard"
            },
    ) {
        val totalWDp = max(1f, maxWidth.value)
        val totalHDp = max(1f, maxHeight.value)
        val colWDp = totalWDp / max(1, naturals.size).toFloat()
        val accWDp = min(colWDp * 0.64f, 38f * scale)
        val accHDp = totalHDp * 0.55f

        // Bottom row: strictly in-key natural Braun keycaps
        Row(
            modifier = Modifier.fillMaxSize(),
            horizontalArrangement = Arrangement.spacedBy((3f * scale).dp),
        ) {
            for (key in naturals) {
                val isLatched = key.midi in latchedNotes
                val isSounding = arpPlayingNote == key.midi
                val pressed = activeMidi == key.midi || isSounding
                BraunKeycapSurface(
                    isPressed = pressed,
                    isActive = pressed || isLatched,
                    cornerRadius = (5f * scale).dp,
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxHeight(),
                ) {
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy((1.5f * scale).dp),
                        modifier = Modifier
                            .align(Alignment.BottomCenter)
                            .padding(bottom = (4f * scale).dp),
                    ) {
                        if (isLatched) {
                            Box(
                                modifier = Modifier
                                    .size((4f * scale).dp)
                                    .clip(CircleShape)
                                    .background(if (isSounding) palette.orange else palette.amberLED),
                            )
                        }
                        Text(
                            text = key.label,
                            style = TextStyle(
                                fontSize = (7.8f * scale).sp,
                                fontWeight = if (pressed || isLatched) FontWeight.Bold else FontWeight.SemiBold,
                                fontFeatureSettings = "tnum",
                                color = if (pressed || isLatched) palette.orange else palette.charcoal.copy(alpha = 0.84f),
                            ),
                            maxLines = 1,
                            softWrap = false,
                        )
                    }
                }
            }
        }

        // Upper row: strictly in-key dark matte accidental keycaps positioned cleanly above main notes
        val accCorner = (4.2f * scale).dp
        val accShape = RoundedCornerShape(accCorner)
        for (acc in accidentals) {
            val isLatched = acc.midi in latchedNotes
            val isSounding = arpPlayingNote == acc.midi
            val pressed = activeMidi == acc.midi || isSounding
            val centerX = (acc.seamIndex * colWDp).coerceIn(accWDp * 0.52f, totalWDp - accWDp * 0.52f)
            val leftDp = centerX - (accWDp * 0.5f)
            val yOffDp = if (pressed) 1.0f else 0f

            Box(
                modifier = Modifier
                    .offset { IntOffset(leftDp.dp.roundToPx(), yOffDp.dp.roundToPx()) }
                    .size(width = accWDp.dp, height = accHDp.dp)
                    .braunDropShadow(
                        color = palette.controlShadow.copy(alpha = if (pressed) 0.35f else 0.72f),
                        blurRadius = ((if (pressed) 1.2f else 3.2f) * scale).dp,
                        offsetX = ((if (pressed) 0.2f else 0.8f) * scale).dp,
                        offsetY = ((if (pressed) 0.8f else 2.6f) * scale).dp,
                        cornerRadius = accCorner,
                    )
                    .clip(accShape)
                    .background(
                        Brush.verticalGradient(
                            if (pressed) {
                                listOf(palette.thumbMid, palette.thumbBottom)
                            } else {
                                listOf(palette.thumbCrown, palette.thumbTop, palette.thumbBottom)
                            },
                        ),
                    )
                    .border(
                        width = if (pressed || isLatched) 1.25.dp else 0.7.dp,
                        color = if (pressed || isLatched) palette.orange else Color.White.copy(alpha = 0.18f),
                        shape = accShape,
                    ),
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    text = acc.label,
                    style = TextStyle(
                        fontSize = (6.4f * scale).sp,
                        fontWeight = FontWeight.Bold,
                        color = if (pressed || isLatched) palette.orangeBright else Color.White.copy(alpha = 0.78f),
                    ),
                    maxLines = 1,
                    softWrap = false,
                )
            }
        }
    }
}

// MARK: - 32-Step Melodic + Counterpoint Roll Visualizer

@Composable
private fun KerfMelodyRollView(
    pattern: KerfPatternPreset,
    activeStep: Int,
    scale: Float,
    overrideSteps: List<Pair<Int?, Int?>>? = null,
    modifier: Modifier = Modifier,
) {
    val palette = LocalBraunColors.current
    val displaySteps = remember(pattern, overrideSteps) {
        if (!overrideSteps.isNullOrEmpty()) {
            overrideSteps
        } else {
            pattern.melodySteps.map { it.note to it.bassNote }
        }
    }
    val radius = (7f * scale).dp
    val shape = RoundedCornerShape(radius)

    Box(
        modifier = modifier
            .clip(shape)
            .background(
                Brush.linearGradient(
                    colors = listOf(palette.lcdTop, palette.lcdMid, palette.lcdBottom),
                ),
            )
            .braunInnerShadow(
                color = palette.innerShadow,
                blurRadius = (4.0f * scale).dp,
                offsetX = (1.0f * scale).dp,
                offsetY = (2.2f * scale).dp,
                cornerRadius = radius,
            )
            .border(
                width = 1.1.dp,
                brush = Brush.linearGradient(
                    listOf(palette.lcdBorder, palette.lcdBorder.copy(alpha = 0.72f), palette.wellRimLight),
                ),
                shape = shape,
            ),
    ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val ink = palette.lcdSegmentOn
            val padX = (8f * scale).dp.toPx()
            val padY = (8f * scale).dp.toPx()
            val plotW = max(1f, size.width - padX * 2f)
            val plotH = max(1f, size.height - padY * 2f)
            val count = max(1, displaySteps.size)
            val colW = plotW / count.toFloat()

            val gridStride = if (count >= 64) 8 else 4
            var col = 0
            while (col <= count) {
                val x = padX + col * colW
                drawLine(
                    color = ink.copy(alpha = if (col % (gridStride * 2) == 0) 0.20f else 0.09f),
                    start = Offset(x, padY),
                    end = Offset(x, size.height - padY),
                    strokeWidth = (0.7f * scale).dp.toPx(),
                )
                col += gridStride
            }

            if (activeStep in 0 until count) {
                val px = padX + activeStep * colW
                drawRect(
                    color = palette.orange.copy(alpha = if (palette.isDark) 0.18f else 0.14f),
                    topLeft = Offset(px, padY),
                    size = Size(max((2.0f * scale).dp.toPx(), colW), plotH),
                )
            }

            val allNotes = displaySteps.flatMap { listOfNotNull(it.first, it.second) }
            val minMidi = ((allNotes.minOrNull() ?: 42) - 2).toFloat()
            val maxMidi = ((allNotes.maxOrNull() ?: 78) + 2).toFloat()
            val span = max(12f, maxMidi - minMidi)

            val noteR = CornerRadius((2.0f * scale).dp.toPx(), (2.0f * scale).dp.toPx())
            for (idx in displaySteps.indices) {
                val (note, bass) = displaySteps[idx]
                val isLit = idx == activeStep
                val x = padX + idx * colW + colW * 0.10f
                val w = max((1.8f * scale).dp.toPx(), colW * 0.78f)

                if (bass != null) {
                    val norm = (bass - minMidi) / span
                    val y = padY + (1f - norm) * plotH
                    val h = (4.4f * scale).dp.toPx()
                    drawRoundRect(
                        color = if (isLit) palette.orangeBright else ink.copy(alpha = 0.45f),
                        topLeft = Offset(x, y - h * 0.5f),
                        size = Size(w, h),
                        cornerRadius = noteR,
                    )
                }

                if (note != null) {
                    val norm = (note - minMidi) / span
                    val y = padY + (1f - norm) * plotH
                    val h = (5.6f * scale).dp.toPx()
                    drawRoundRect(
                        color = if (isLit) palette.orange else ink.copy(alpha = 0.86f),
                        topLeft = Offset(x, y - h * 0.5f),
                        size = Size(w, h),
                        cornerRadius = noteR,
                    )
                }
            }
        }
    }
}

// MARK: - Recessed Braun LCD Engine Waveform Display (Hair Plaits & 8-Bit Chip Modes)

@Composable
private fun KerfEngineLcdCanvas(
    samples: FloatArray,
    xParam: Float,
    yParam: Float,
    scale: Float,
    description: String,
    stateDesc: String,
    onDragXY: (Float, Float) -> Unit,
    modifier: Modifier = Modifier,
) {
    val palette = LocalBraunColors.current
    val haptic = LocalHapticFeedback.current
    val currentOnDragXY by rememberUpdatedState(onDragXY)
    val radius = (7f * scale).dp
    val shape = RoundedCornerShape(radius)

    Box(
        modifier = modifier
            .clip(shape)
            .background(
                Brush.linearGradient(
                    colors = listOf(palette.lcdTop, palette.lcdMid, palette.lcdBottom),
                ),
            )
            .braunInnerShadow(
                color = palette.innerShadow,
                blurRadius = (4.5f * scale).dp,
                offsetX = (1.2f * scale).dp,
                offsetY = (2.8f * scale).dp,
                cornerRadius = radius,
            )
            .braunInnerShadow(
                color = Color.Black.copy(alpha = if (palette.isDark) 0.55f else 0.14f),
                blurRadius = (1.4f * scale).dp,
                offsetX = 0.dp,
                offsetY = (0.9f * scale).dp,
                cornerRadius = radius,
            )
            .border(
                width = 1.15.dp,
                brush = Brush.linearGradient(
                    listOf(palette.lcdBorder, palette.lcdBorder.copy(alpha = 0.72f), palette.wellRimLight),
                ),
                shape = shape,
            )
            .pointerInput(scale) {
                awaitEachGesture {
                    val down = awaitFirstDown(requireUnconsumed = false)
                    val padX = (8f * scale).dp.toPx()
                    val padY = (10f * scale).dp.toPx()
                    val plotW = max(1f, size.width - padX * 2f)
                    val plotH = max(1f, size.height - padY * 2f)
                    var lastBucket = -1

                    fun applyPos(pos: Offset) {
                        val x = ((pos.x - padX) / plotW).coerceIn(0f, 1f)
                        val y = (1f - (pos.y - padY) / plotH).coerceIn(0f, 1f)
                        val bucket = (x * 10f).toInt() * 16 + (y * 10f).toInt()
                        if (bucket != lastBucket) {
                            lastBucket = bucket
                            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        }
                        currentOnDragXY(x, y)
                    }

                    applyPos(down.position)
                    down.consume()

                    while (true) {
                        val event = awaitPointerEvent()
                        val change = event.changes.firstOrNull { it.id == down.id } ?: break
                        if (!change.pressed) break
                        applyPos(change.position)
                        change.consume()
                    }
                }
            }
            .semantics {
                contentDescription = description
                stateDescription = stateDesc
            },
    ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val ink = palette.lcdSegmentOn
            val padX = (8f * scale).dp.toPx()
            val padY = (10f * scale).dp.toPx()
            val plotW = max(1f, size.width - padX * 2f)
            val plotH = max(1f, size.height - padY * 2f)
            val midY = padY + plotH * 0.5f

            val dashH = PathEffect.dashPathEffect(floatArrayOf((3f * scale).dp.toPx(), (3f * scale).dp.toPx()))
            for (idx in 0 until 5) {
                val y = padY + (idx / 4f) * plotH
                val isZero = idx == 2
                drawLine(
                    color = ink.copy(alpha = if (isZero) 0.24f else 0.10f),
                    start = Offset(padX, y),
                    end = Offset(size.width - padX, y),
                    strokeWidth = ((if (isZero) 0.9f else 0.65f) * scale).dp.toPx(),
                    pathEffect = if (isZero) null else dashH,
                )
            }
            val dashV = PathEffect.dashPathEffect(floatArrayOf((2f * scale).dp.toPx(), (3f * scale).dp.toPx()))
            for (col in 1 until 8) {
                val x = padX + (col / 8f) * plotW
                drawLine(
                    color = ink.copy(alpha = 0.09f),
                    start = Offset(x, padY),
                    end = Offset(x, size.height - padY),
                    strokeWidth = (0.6f * scale).dp.toPx(),
                    pathEffect = dashV,
                )
            }

            if (samples.size < 2) return@Canvas
            val denom = (samples.size - 1).toFloat()
            val pts = List(samples.size) { i ->
                val u = i / denom
                val x = padX + u * plotW
                val v = samples[i].coerceIn(-1f, 1f)
                Offset(x, midY - v * (plotH * 0.44f))
            }

            for (layer in 3 downTo 1) {
                val frac = layer / 4f
                val yShift = frac * (9f * scale).dp.toPx()
                val compress = 1f - frac * 0.26f
                val echo = Path().apply {
                    pts.forEachIndexed { idx, pt ->
                        val y = midY + (pt.y - midY) * compress + yShift
                        if (idx == 0) moveTo(pt.x, y) else lineTo(pt.x, y)
                    }
                }
                drawPath(
                    path = echo,
                    color = ink.copy(alpha = (1f - frac) * 0.22f),
                    style = Stroke(width = (0.95f * scale).dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round),
                )
            }

            val wavePath = Path().apply {
                moveTo(pts[0].x, pts[0].y)
                for (i in 1 until pts.size) lineTo(pts[i].x, pts[i].y)
            }
            val fillPath = Path().apply {
                addPath(wavePath)
                lineTo(padX + plotW, size.height - padY)
                lineTo(padX, size.height - padY)
                close()
            }
            val fillColors = if (palette.isDark) {
                listOf(Color(0x4DB8E0BE), Color(0x1F8EC498), Color(0x086AA375))
            } else {
                listOf(Color(0x421C201B), Color(0x1A1C201B), Color(0x051C201B))
            }
            drawPath(
                path = fillPath,
                brush = Brush.verticalGradient(colors = fillColors, startY = padY, endY = size.height - padY),
            )
            if (palette.isDark) {
                drawPath(
                    path = wavePath,
                    color = Color(0x4D95E09D),
                    style = Stroke(width = (4.0f * scale).dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round),
                )
            }
            drawPath(
                path = wavePath,
                color = if (palette.isDark) Color(0xF2DCF0DC) else Color(0xE01C201B),
                style = Stroke(width = (1.9f * scale).dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round),
            )

            // Interactive Braun XY reticle mapped to knobs 2 (X) and 3 (Y)
            val cx = padX + xParam.coerceIn(0f, 1f) * plotW
            val cy = padY + (1f - yParam.coerceIn(0f, 1f)) * plotH
            drawLine(
                color = palette.orange.copy(alpha = 0.28f),
                start = Offset(cx, padY),
                end = Offset(cx, size.height - padY),
                strokeWidth = (0.85f * scale).dp.toPx(),
            )
            drawLine(
                color = palette.orange.copy(alpha = 0.28f),
                start = Offset(padX, cy),
                end = Offset(size.width - padX, cy),
                strokeWidth = (0.85f * scale).dp.toPx(),
            )
            val r = (6.0f * scale).dp.toPx()
            drawCircle(color = palette.orange.copy(alpha = 0.22f), radius = r, center = Offset(cx, cy))
            drawCircle(
                color = palette.orange,
                radius = r,
                center = Offset(cx, cy),
                style = Stroke(width = (1.5f * scale).dp.toPx()),
            )
        }
    }
}

// MARK: - Compose Previews

@Preview(name = "BP32 Portrait Light", widthDp = 412, heightDp = 915, showBackground = true)
@Composable
fun BP32PortraitLightPreview() {
    BraunTheme(darkTheme = false) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(LocalBraunColors.current.chassis)
                .padding(12.dp),
            contentAlignment = Alignment.Center,
        ) {
            KerfSynthScreen(
                uiState = BrownBlasterUiState(isPlaying = true, isKerfMode = true),
                routeState = AudioRouteState(),
                widthDp = 388f,
                heightDp = 860f,
                isWide = false,
                scale = 1.0f,
                onSetPowerVolume = {},
                onCycleThemeMode = {},
                onOpenFXOutputSheet = {},
                actions = KerfActions(),
            )
        }
    }
}

@Composable
private fun KerfCatalogDialog(
    currentPattern: KerfPatternPreset,
    onSelect: (KerfPatternPreset) -> Unit,
    onDismiss: () -> Unit,
) {
    val palette = LocalBraunColors.current
    var query by remember { mutableStateOf("") }
    var filterCat by remember { mutableStateOf<KerfPatternCategory?>(null) }

    val filtered = remember(query, filterCat) {
        val base = filterCat?.let { KerfPatternPreset.presetsIn(it) } ?: KerfPatternPreset.entries
        val q = query.trim()
        if (q.isEmpty()) base else base.filter {
            it.displayName.contains(q, ignoreCase = true) ||
                it.shortLabel.contains(q, ignoreCase = true) ||
                String.format(java.util.Locale.US, "%04d", it.ordinal + 1).contains(q)
        }
    }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false),
    ) {
        Surface(
            modifier = Modifier
                .fillMaxWidth(0.92f)
                .height(560.dp),
            shape = RoundedCornerShape(14.dp),
            color = palette.chassis,
            border = androidx.compose.foundation.BorderStroke(1.dp, palette.border),
        ) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(14.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Text(
                        text = "CATALOG · ${filtered.size}",
                        style = TextStyle(
                            fontSize = 13.sp,
                            fontWeight = FontWeight.Bold,
                            letterSpacing = 1.2.sp,
                            color = palette.charcoal,
                        ),
                    )
                    BraunKeycap(
                        onClick = onDismiss,
                        cornerRadius = 6.dp,
                        isActive = true,
                        modifier = Modifier.height(30.dp),
                    ) {
                        Text(
                            text = "DONE",
                            style = TextStyle(
                                fontSize = 10.sp,
                                fontWeight = FontWeight.Bold,
                                color = palette.orange,
                            ),
                            modifier = Modifier.padding(horizontal = 12.dp),
                        )
                    }
                }

                OutlinedTextField(
                    value = query,
                    onValueChange = { query = it },
                    singleLine = true,
                    placeholder = { Text("BWV, Goldberg, Fugue, Chorale…", fontSize = 13.sp) },
                    modifier = Modifier.fillMaxWidth(),
                )

                LazyRow(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    item(key = "ALL") {
                        val active = filterCat == null
                        BraunKeycap(
                            onClick = { filterCat = null },
                            cornerRadius = 5.dp,
                            isActive = active,
                            modifier = Modifier.height(28.dp),
                        ) {
                            Text(
                                text = "ALL",
                                style = TextStyle(
                                    fontSize = 10.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = if (active) palette.orange else palette.charcoal,
                                ),
                                modifier = Modifier.padding(horizontal = 10.dp),
                            )
                        }
                    }
                    items(KerfPatternCategory.entries, key = { it.name }) { cat ->
                        val active = filterCat == cat
                        BraunKeycap(
                            onClick = { filterCat = cat },
                            cornerRadius = 5.dp,
                            isActive = active,
                            modifier = Modifier.height(28.dp),
                        ) {
                            Text(
                                text = cat.label,
                                style = TextStyle(
                                    fontSize = 10.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = if (active) palette.orange else palette.charcoal,
                                ),
                                modifier = Modifier.padding(horizontal = 10.dp),
                            )
                        }
                    }
                }

                LazyColumn(
                    modifier = Modifier.weight(1f).fillMaxWidth(),
                    verticalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    items(filtered, key = { it.ordinal }) { preset ->
                        val selected = preset == currentPattern
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(7.dp))
                                .background(palette.panel)
                                .border(
                                    width = 1.dp,
                                    color = if (selected) palette.orange else palette.border,
                                    shape = RoundedCornerShape(7.dp),
                                )
                                .clickable { onSelect(preset) }
                                .padding(horizontal = 10.dp, vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            Text(
                                text = String.format(java.util.Locale.US, "%04d", preset.ordinal + 1),
                                style = TextStyle(
                                    fontSize = 10.sp,
                                    fontWeight = FontWeight.Bold,
                                    fontFeatureSettings = "tnum",
                                    color = if (selected) palette.orange else palette.mutedLabel,
                                ),
                            )
                            Text(
                                text = preset.displayName,
                                style = TextStyle(
                                    fontSize = 12.5.sp,
                                    fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                                    color = if (selected) palette.orange else palette.charcoal,
                                ),
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.weight(1f),
                            )
                            Text(
                                text = "${preset.defaultBpm.toInt()}",
                                style = TextStyle(
                                    fontSize = 10.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    fontFeatureSettings = "tnum",
                                    color = palette.mutedLabel,
                                ),
                            )
                        }
                    }
                }
            }
        }
    }
}

@Preview(name = "BP32 Sequencer Dark", widthDp = 412, heightDp = 915, showBackground = true)
@Composable
fun BP32SequencerDarkPreview() {
    BraunTheme(darkTheme = true) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(LocalBraunColors.current.chassis)
                .padding(12.dp),
            contentAlignment = Alignment.Center,
        ) {
            KerfSynthScreen(
                uiState = BrownBlasterUiState(
                    isPlaying = true,
                    isKerfMode = true,
                    kerfPattern = KerfPatternPreset.BACH_C_MINOR_FUGUE,
                    kerfCurrentStep = 6,
                ),
                routeState = AudioRouteState(),
                widthDp = 388f,
                heightDp = 860f,
                isWide = false,
                scale = 1.0f,
                onSetPowerVolume = {},
                onCycleThemeMode = {},
                onOpenFXOutputSheet = {},
                actions = KerfActions(),
                initialSequencerView = true,
            )
        }
    }
}
