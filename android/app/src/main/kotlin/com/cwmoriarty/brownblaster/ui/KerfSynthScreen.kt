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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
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
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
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
import com.cwmoriarty.brownblaster.audio.KerfBlockSculptor
import com.cwmoriarty.brownblaster.audio.KerfDsp
import com.cwmoriarty.brownblaster.audio.KerfFXType
import com.cwmoriarty.brownblaster.audio.KerfGesturePoint
import com.cwmoriarty.brownblaster.audio.KerfPatternPreset
import com.cwmoriarty.brownblaster.audio.KerfScale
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
    val onTogglePin: (Int, Int) -> Unit = { _, _ -> },
    val onClearSequence: () -> Unit = {},
    val onSetStrike: (Float) -> Unit = {},
    val onSetBore: (Float) -> Unit = {},
    val onSetDrift: (Float) -> Unit = {},
    val onSetBpm: (Float) -> Unit = {},
    val onToggleSequencer: () -> Unit = {},
    val onCycleScale: () -> Unit = {},
    val onRandomizePatch: () -> Unit = {},
    val onSelectWaveFamily: (KerfWaveFamily) -> Unit = {},
    val onToggleFX: (KerfFXType) -> Unit = {},
    val onSetFXParam: (KerfFXType, Int, Float) -> Unit = { _, _, _ -> },
    val onMoveFX: (Int, Int) -> Unit = { _, _ -> },
    val onResetFX: () -> Unit = {},
)

/**
 * Hidden Braun-styled Kerf synthesizer interface unlocked by setting all 12 EQ sliders to OFF
 * and holding `60`, or by holding `15` and `60` simultaneously.
 */
@Composable
fun KerfSynthScreen(
    uiState: BrownBlasterUiState,
    routeState: AudioRouteState,
    isMidiConnected: Boolean = false,
    widthDp: Float,
    heightDp: Float,
    isWide: Boolean,
    scale: Float,
    onTogglePlayback: () -> Unit,
    onSetVolume: (Float) -> Unit,
    onCycleThemeMode: () -> Unit,
    onOpenFXOutputSheet: () -> Unit,
    onOpenMidiSheet: () -> Unit = {},
    actions: KerfActions,
    initialMatrixMode: Boolean = false,
) {
    var isMatrixMode by remember { mutableStateOf(initialMatrixMode) }

    Box(modifier = Modifier.size(width = widthDp.dp, height = heightDp.dp)) {
        if (isWide) {
            KerfLandscapeLayout(
                widthDp = widthDp,
                heightDp = heightDp,
                scale = scale,
                uiState = uiState,
                routeState = routeState,
                isMidiConnected = isMidiConnected,
                isMatrixMode = isMatrixMode,
                onToggleMatrix = { isMatrixMode = !isMatrixMode },
                onTogglePlayback = onTogglePlayback,
                onSetVolume = onSetVolume,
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
                isMatrixMode = isMatrixMode,
                onToggleMatrix = { isMatrixMode = !isMatrixMode },
                onTogglePlayback = onTogglePlayback,
                onSetVolume = onSetVolume,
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
    isMatrixMode: Boolean,
    onToggleMatrix: () -> Unit,
    onTogglePlayback: () -> Unit,
    onSetVolume: (Float) -> Unit,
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
    val dialsH = rightUsable * 0.38f
    val seqH = rightUsable * 0.295f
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
            KerfHeaderPanel(
                showGrille = leftW >= 310f,
                isMatrixMode = isMatrixMode,
                isMidiConnected = isMidiConnected,
                themeMode = uiState.themeMode,
                scale = scale,
                onToggleMatrix = onToggleMatrix,
                onOpenMidiSheet = onOpenMidiSheet,
                onCycleThemeMode = onCycleThemeMode,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(headerH.dp),
            )
            KerfMainViewportPanel(
                uiState = uiState,
                isMatrixMode = isMatrixMode,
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
            KerfLandscapeDialsPanel(
                uiState = uiState,
                scale = scale,
                onSetVolume = onSetVolume,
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
                modifier = Modifier
                    .fillMaxWidth()
                    .height(seqH.dp),
            )
            KerfBottomSplitPanel(
                panelWidthDp = rightW,
                isPortrait = false,
                scale = scale,
                uiState = uiState,
                routeState = routeState,
                onTogglePlayback = onTogglePlayback,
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
    isMatrixMode: Boolean,
    onToggleMatrix: () -> Unit,
    onTogglePlayback: () -> Unit,
    onSetVolume: (Float) -> Unit,
    onCycleThemeMode: () -> Unit,
    onOpenFXOutputSheet: () -> Unit,
    onOpenMidiSheet: () -> Unit,
    actions: KerfActions,
) {
    val gap = 9f * scale
    val headerH = 42f * scale
    val bodyH = max(280f, heightDp - headerH - gap * 4f)
    val bottomH = (bodyH * 0.145f).coerceIn(88f * scale, 124f * scale)
    val midH = (bodyH * 0.22f).coerceIn(122f * scale, 168f * scale)
    val dialsH = (bodyH * 0.175f).coerceIn(98f * scale, 132f * scale)
    val mainH = max(150f, bodyH - bottomH - midH - dialsH)

    val midUsableW = max(0f, widthDp - gap)
    val leftMidW = midUsableW * 0.54f
    val rightMidW = midUsableW * 0.46f

    Column(
        modifier = Modifier.fillMaxSize(),
        verticalArrangement = Arrangement.spacedBy(gap.dp),
    ) {
        KerfHeaderPanel(
            showGrille = widthDp >= 320f,
            isMatrixMode = isMatrixMode,
            isMidiConnected = isMidiConnected,
            themeMode = uiState.themeMode,
            scale = scale,
            onToggleMatrix = onToggleMatrix,
            onOpenMidiSheet = onOpenMidiSheet,
            onCycleThemeMode = onCycleThemeMode,
            modifier = Modifier
                .fillMaxWidth()
                .height(headerH.dp),
        )

        KerfMainViewportPanel(
            uiState = uiState,
            isMatrixMode = isMatrixMode,
            compact = false,
            scale = scale,
            actions = actions,
            modifier = Modifier
                .fillMaxWidth()
                .height(mainH.dp),
        )

        KerfPortraitDialsPanel(
            uiState = uiState,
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
                modifier = Modifier
                    .width(leftMidW.dp)
                    .fillMaxHeight(),
            )
            KerfVolumePanel(
                volume = uiState.volume,
                showNumbers = true,
                scale = scale,
                onVolumeChange = onSetVolume,
                modifier = Modifier
                    .width(rightMidW.dp)
                    .fillMaxHeight(),
            )
        }

        KerfBottomSplitPanel(
            panelWidthDp = widthDp,
            isPortrait = true,
            scale = scale,
            uiState = uiState,
            routeState = routeState,
            onTogglePlayback = onTogglePlayback,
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
    isMatrixMode: Boolean,
    isMidiConnected: Boolean,
    themeMode: AppThemeMode,
    scale: Float,
    onToggleMatrix: () -> Unit,
    onOpenMidiSheet: () -> Unit,
    onCycleThemeMode: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val palette = LocalBraunColors.current
    val haptic = LocalHapticFeedback.current
    val badgeShape = RoundedCornerShape((4f * scale).dp)

    BraunPanel(
        cornerRadius = (11f * scale).dp,
        modifier = modifier,
    ) {
        Row(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = (10f * scale).dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy((7f * scale).dp),
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy((5f * scale).dp),
            ) {
                Text(
                    text = "BrownBlaster",
                    style = TextStyle(
                        fontSize = (15.5f * scale).sp,
                        fontWeight = FontWeight.SemiBold,
                        letterSpacing = (-0.35).sp,
                        color = palette.charcoal,
                    ),
                    maxLines = 1,
                    softWrap = false,
                )

                Box(
                    modifier = Modifier
                        .clip(badgeShape)
                        .background(palette.orange.copy(alpha = 0.14f))
                        .border(0.75.dp, palette.orange.copy(alpha = 0.45f), badgeShape)
                        .padding(horizontal = (4.5f * scale).dp, vertical = (2f * scale).dp),
                    contentAlignment = Alignment.Center,
                ) {
                    Text(
                        text = "KRF",
                        style = TextStyle(
                            fontSize = (7.6f * scale).sp,
                            fontWeight = FontWeight.Bold,
                            letterSpacing = 0.8.sp,
                            color = palette.orange,
                        ),
                        maxLines = 1,
                        softWrap = false,
                    )
                }
            }

            if (showGrille) {
                BraunSpeakerGrille(
                    isActive = isMatrixMode,
                    onClick = {
                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        onToggleMatrix()
                    },
                    activeDescription = "Binary step sequencer",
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
    isMatrixMode: Boolean,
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
            targetState = isMatrixMode,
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
        ) { matrix ->
            if (matrix) {
                KerfMatrixViewport(
                    uiState = uiState,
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
    val keyboardH = ((if (compact) 48f else 58f) * scale).dp
    val strumW = ((if (compact) 34f else 40f) * scale).dp
    val iconBtnW = ((if (compact) 25f else 28f) * scale).dp

    Column(
        modifier = modifier,
        verticalArrangement = Arrangement.spacedBy(((if (compact) 6f else 7f) * scale).dp),
    ) {
        // 5 Kerf sculpting tools + gesture loop toggle + block reset icon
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

        // Main carving surface + chromatic keyboard with accidentals beside vertical strum plate
        Row(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(((if (compact) 6f else 7f) * scale).dp),
        ) {
            Column(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxHeight(),
                verticalArrangement = Arrangement.spacedBy(((if (compact) 5.5f else 7f) * scale).dp),
            ) {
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

                KerfChromaticKeyboard(
                    scale = scale,
                    onNoteOn = { midi -> actions.onTriggerMidiNote(midi, 0.92f, true) },
                    onNoteOff = { midi -> actions.onReleaseMidiNote(midi) },
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(keyboardH),
                )
            }

            KerfVerticalStrumStrip(
                activeScale = uiState.kerfScale,
                scale = scale,
                onStrumNote = { midi, vel -> actions.onTriggerMidiNote(midi, vel, false) },
                modifier = Modifier
                    .width(strumW)
                    .fillMaxHeight(),
            )
        }
    }
}

@Composable
private fun KerfMatrixViewport(
    uiState: BrownBlasterUiState,
    compact: Boolean,
    scale: Float,
    actions: KerfActions,
    modifier: Modifier = Modifier,
) {
    val palette = LocalBraunColors.current
    val haptic = LocalHapticFeedback.current
    val barH = ((if (compact) 23f else 26f) * scale).dp
    val btnW = (24f * scale).dp
    val navW = (22f * scale).dp
    var menuExpanded by remember { mutableStateOf(false) }

    Column(
        modifier = modifier,
        verticalArrangement = Arrangement.spacedBy(((if (compact) 6f else 7f) * scale).dp),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(barH),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy((4.5f * scale).dp),
        ) {
            BraunKeycap(
                onClick = {
                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                    actions.onStepPattern(-1)
                },
                cornerRadius = (5f * scale).dp,
                modifier = Modifier
                    .width(navW)
                    .fillMaxHeight()
                    .semantics {
                        contentDescription = "Previous sequencer pattern"
                        role = Role.Button
                    },
            ) {
                BraunChevronGlyph(pointLeft = true, color = palette.charcoal, modifier = Modifier.size((9f * scale).dp))
            }

            Box {
                BraunKeycap(
                    onClick = { menuExpanded = true },
                    cornerRadius = (5f * scale).dp,
                    isActive = uiState.kerfPattern != KerfPatternPreset.BINARY_MATRIX,
                    modifier = Modifier
                        .fillMaxHeight()
                        .semantics {
                            contentDescription = "Sequencer pattern"
                            stateDescription = uiState.kerfPattern.displayName
                            role = Role.Button
                        },
                ) {
                    Text(
                        text = uiState.kerfPattern.displayName.uppercase(Locale.US),
                        style = TextStyle(
                            fontSize = ((if (compact) 7.4f else 8.0f) * scale).sp,
                            fontWeight = FontWeight.Bold,
                            letterSpacing = 0.35.sp,
                            color = if (uiState.kerfPattern == KerfPatternPreset.BINARY_MATRIX) {
                                palette.charcoal
                            } else {
                                palette.orange
                            },
                        ),
                        maxLines = 1,
                        softWrap = false,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.padding(horizontal = (7f * scale).dp),
                    )
                }

                DropdownMenu(
                    expanded = menuExpanded,
                    onDismissRequest = { menuExpanded = false },
                ) {
                    for (preset in KerfPatternPreset.entries) {
                        DropdownMenuItem(
                            text = {
                                Text(
                                    text = preset.displayName,
                                    color = if (preset == uiState.kerfPattern) palette.orange else palette.charcoal,
                                    fontWeight = if (preset == uiState.kerfPattern) FontWeight.Bold else FontWeight.Normal,
                                )
                            },
                            onClick = {
                                menuExpanded = false
                                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                actions.onSelectPattern(preset, preset != KerfPatternPreset.BINARY_MATRIX)
                            },
                        )
                    }
                }
            }

            BraunKeycap(
                onClick = {
                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                    actions.onStepPattern(1)
                },
                cornerRadius = (5f * scale).dp,
                modifier = Modifier
                    .width(navW)
                    .fillMaxHeight()
                    .semantics {
                        contentDescription = "Next sequencer pattern"
                        role = Role.Button
                    },
            ) {
                BraunChevronGlyph(pointLeft = false, color = palette.charcoal, modifier = Modifier.size((9f * scale).dp))
            }

            Spacer(modifier = Modifier.weight(1f))

            BraunKeycap(
                onClick = {
                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                    actions.onSetBpm(uiState.kerfBpm - 4f)
                },
                cornerRadius = (5f * scale).dp,
                modifier = Modifier
                    .width(btnW)
                    .fillMaxHeight()
                    .semantics {
                        contentDescription = "Decrease tempo"
                        role = Role.Button
                    },
            ) {
                BraunMinusGlyph(
                    color = palette.charcoal,
                    modifier = Modifier.size((10f * scale).dp),
                )
            }

            BraunKeycap(
                onClick = {
                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                    actions.onSetBpm(uiState.kerfBpm + 4f)
                },
                cornerRadius = (5f * scale).dp,
                modifier = Modifier
                    .width(btnW)
                    .fillMaxHeight()
                    .semantics {
                        contentDescription = "Increase tempo"
                        role = Role.Button
                    },
            ) {
                BraunPlusGlyph(
                    color = palette.charcoal,
                    modifier = Modifier.size((10f * scale).dp),
                )
            }

            BraunKeycap(
                onClick = {
                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                    actions.onClearSequence()
                },
                cornerRadius = (5f * scale).dp,
                modifier = Modifier
                    .width(btnW)
                    .fillMaxHeight()
                    .semantics {
                        contentDescription = "Clear binary matrix"
                        role = Role.Button
                    },
            ) {
                BraunTrashGlyph(
                    color = palette.charcoal.copy(alpha = 0.80f),
                    modifier = Modifier.size((11f * scale).dp),
                )
            }
        }

        if (uiState.kerfPattern == KerfPatternPreset.BINARY_MATRIX) {
            KerfPinMatrixView(
                sequence = uiState.kerfSequence,
                activeStep = if (uiState.isPlaying && uiState.kerfSequencerRunning) {
                    uiState.kerfCurrentStep % KerfDsp.STEP_COUNT
                } else {
                    -1
                },
                scale = scale,
                onTogglePin = actions.onTogglePin,
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth(),
            )
        } else {
            KerfMelodyRollView(
                pattern = uiState.kerfPattern,
                activeStep = if (uiState.isPlaying && uiState.kerfSequencerRunning) uiState.kerfCurrentStep else -1,
                scale = scale,
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth(),
            )
        }

        // One-tap preset strip (Binary Matrix + 4 Bach Fugues + 5 Classic IDM melodies)
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(((if (compact) 22f else 25f) * scale).dp)
                .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy((4.5f * scale).dp),
        ) {
            for (preset in KerfPatternPreset.entries) {
                val selected = preset == uiState.kerfPattern
                BraunKeycap(
                    onClick = {
                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        actions.onSelectPattern(preset, preset != KerfPatternPreset.BINARY_MATRIX)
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
                        modifier = Modifier.padding(horizontal = (7f * scale).dp),
                    )
                }
            }
        }
    }
}

@Composable
private fun KerfPortraitDialsPanel(
    uiState: BrownBlasterUiState,
    scale: Float,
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
                .padding(horizontal = (8f * scale).dp, vertical = (6f * scale).dp),
            horizontalArrangement = Arrangement.spacedBy((6f * scale).dp),
        ) {
            KerfKnobTile(
                title = "STRIKE",
                value = uiState.kerfStrike,
                onValueChange = actions.onSetStrike,
                scale = scale,
                modifier = Modifier.weight(1f).fillMaxHeight(),
            )
            KerfKnobTile(
                title = "BORE",
                value = uiState.kerfBore,
                onValueChange = actions.onSetBore,
                scale = scale,
                modifier = Modifier.weight(1f).fillMaxHeight(),
            )
            KerfKnobTile(
                title = "DRIFT",
                value = uiState.kerfDrift,
                onValueChange = actions.onSetDrift,
                scale = scale,
                modifier = Modifier.weight(1f).fillMaxHeight(),
            )
        }
    }
}

@Composable
private fun KerfLandscapeDialsPanel(
    uiState: BrownBlasterUiState,
    scale: Float,
    onSetVolume: (Float) -> Unit,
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
                .padding(horizontal = (6f * scale).dp, vertical = (6f * scale).dp),
            horizontalArrangement = Arrangement.spacedBy((3f * scale).dp),
        ) {
            KerfKnobTile(
                title = "STRIKE",
                value = uiState.kerfStrike,
                onValueChange = actions.onSetStrike,
                scale = scale,
                modifier = Modifier.weight(1f).fillMaxHeight(),
            )
            KerfKnobTile(
                title = "BORE",
                value = uiState.kerfBore,
                onValueChange = actions.onSetBore,
                scale = scale,
                modifier = Modifier.weight(1f).fillMaxHeight(),
            )
            KerfKnobTile(
                title = "DRIFT",
                value = uiState.kerfDrift,
                onValueChange = actions.onSetDrift,
                scale = scale,
                modifier = Modifier.weight(1f).fillMaxHeight(),
            )
            KerfKnobTile(
                title = "VOL",
                value = uiState.volume,
                onValueChange = onSetVolume,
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
    volume: Float,
    showNumbers: Boolean,
    scale: Float,
    onVolumeChange: (Float) -> Unit,
    modifier: Modifier = Modifier,
) {
    BraunPanel(
        cornerRadius = (11f * scale).dp,
        modifier = modifier,
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = (10f * scale).dp, vertical = (6f * scale).dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy((3f * scale).dp),
        ) {
            BraunRotaryKnob(
                volume = volume,
                onVolumeChange = onVolumeChange,
                showScaleNumbers = showNumbers,
                label = "Volume",
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .padding(top = (2f * scale).dp),
            )
            KerfModuleLabel("VOLUME", scale = scale, modifier = Modifier.height((11f * scale).dp))
        }
    }
}

@Composable
private fun KerfControlModule(
    uiState: BrownBlasterUiState,
    stacked: Boolean,
    scale: Float,
    actions: KerfActions,
    modifier: Modifier = Modifier,
) {
    val palette = LocalBraunColors.current
    val haptic = LocalHapticFeedback.current
    val currentBpm by rememberUpdatedState(uiState.kerfBpm)
    val currentSetBpm by rememberUpdatedState(actions.onSetBpm)
    val readoutText = uiState.kerfStatusFlash ?: String.format(Locale.US, "%3d", uiState.kerfBpm.roundToInt())
    val unitLabel = if (uiState.kerfStatusFlash == null) "BPM" else null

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
        BraunKeycap(
            onClick = {
                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                actions.onToggleSequencer()
            },
            cornerRadius = (5.5f * scale).dp,
            isActive = uiState.kerfSequencerRunning,
            modifier = btnMod.semantics {
                contentDescription = "Step sequencer"
                stateDescription = if (uiState.kerfSequencerRunning) "Running" else "Stopped"
                role = Role.Button
            },
        ) {
            Text(
                text = "SEQ",
                style = TextStyle(
                    fontSize = (9.0f * scale).sp,
                    fontWeight = FontWeight.Bold,
                    color = if (uiState.kerfSequencerRunning) palette.orange else palette.charcoal,
                ),
                maxLines = 1,
                softWrap = false,
            )
        }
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
        BraunKeycap(
            onClick = {
                haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                actions.onRandomizePatch()
            },
            cornerRadius = (5.5f * scale).dp,
            modifier = btnMod.semantics {
                contentDescription = "Randomize synth pattern and block"
                role = Role.Button
            },
        ) {
            Text(
                text = "RND",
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

    val exitButton: @Composable (Modifier) -> Unit = { btnMod ->
        BraunKeycap(
            onClick = {
                haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                actions.onExitKerf()
            },
            cornerRadius = (5.5f * scale).dp,
            modifier = btnMod.semantics {
                contentDescription = "Exit Kerf synthesizer"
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

            KerfModuleLabel("KERF SYNTH", scale = scale, modifier = Modifier.height((11f * scale).dp))
        }
    }
}

@Composable
private fun KerfBottomSplitPanel(
    panelWidthDp: Float,
    isPortrait: Boolean,
    scale: Float,
    uiState: BrownBlasterUiState,
    routeState: AudioRouteState,
    onTogglePlayback: () -> Unit,
    onOpenFXOutputSheet: () -> Unit,
    actions: KerfActions,
    modifier: Modifier = Modifier,
) {
    val gap = 9f * scale
    val usable = max(0f, panelWidthDp - gap)
    val powerW = usable * 0.305f
    val rightW = usable * 0.695f

    Row(
        modifier = modifier,
        horizontalArrangement = Arrangement.spacedBy(gap.dp),
    ) {
        BraunPowerSwitch(
            isOn = uiState.isPlaying,
            hasError = !uiState.playbackError.isNullOrEmpty(),
            scale = scale,
            onClick = onTogglePlayback,
            modifier = Modifier
                .width(powerW.dp)
                .fillMaxHeight(),
        )

        BraunPanel(
            cornerRadius = (11f * scale).dp,
            modifier = Modifier
                .width(rightW.dp)
                .fillMaxHeight(),
        ) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(
                        start = ((if (isPortrait) 10f else 7f) * scale).dp,
                        end = ((if (isPortrait) 10f else 7f) * scale).dp,
                        top = (7f * scale).dp,
                        bottom = (6f * scale).dp,
                    ),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy((4.5f * scale).dp),
            ) {
                Row(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(((if (isPortrait) 7f else 5f) * scale).dp),
                ) {
                    for (family in KerfWaveFamily.entries) {
                        KerfWaveColumn(
                            family = family,
                            isActive = uiState.kerfWaveFamily == family,
                            isPortrait = isPortrait,
                            scale = scale,
                            onSelect = { actions.onSelectWaveFamily(family) },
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

                KerfModuleLabel("WAVE · OUTPUT", scale = scale, modifier = Modifier.height((11f * scale).dp))
            }
        }
    }
}

@Composable
private fun KerfWaveColumn(
    family: KerfWaveFamily,
    isActive: Boolean,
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
    val keyH = ((if (isPortrait) 32f else 25f) * scale).dp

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
                contentDescription = "${family.label} wave family"
                stateDescription = if (isActive) "Active" else "Inactive"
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
                modifier = Modifier.size(((if (isPortrait) 14f else 12f) * scale).dp),
            )
        }

        Text(
            text = family.label,
            style = TextStyle(
                fontSize = (7.6f * scale).sp,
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
    val keyH = ((if (isPortrait) 32f else 25f) * scale).dp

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
            text = "Out",
            style = TextStyle(
                fontSize = (7.6f * scale).sp,
                fontWeight = if (isFXOrExternal) FontWeight.SemiBold else FontWeight.Medium,
                color = if (isFXOrExternal) palette.charcoal else palette.mutedLabel,
                textAlign = TextAlign.Center,
            ),
            maxLines = 1,
            softWrap = false,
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

            // Drafting grid (0 datum + +/-0.5 + 8 vertical step divisions)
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

            // Receding topographic depth slices behind main carved ridge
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

            // Main carved ridge path + solid body silhouette gradient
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

            // Crisp carved contour + dark-mode phosphor halo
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

            // Recorded gesture motion loop ghost trail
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

            // Active sculpting reticle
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

// MARK: - Chromatic Braun Keyboard (8 Main Natural Keys + 5 Dark Accidentals Above)

private data class KeyboardKeySpec(
    val label: String,
    val midi: Int,
    val seamIndex: Float = 0f,
)

private val NATURAL_KEYS = listOf(
    KeyboardKeySpec("C", 60),
    KeyboardKeySpec("D", 62),
    KeyboardKeySpec("E", 64),
    KeyboardKeySpec("F", 65),
    KeyboardKeySpec("G", 67),
    KeyboardKeySpec("A", 69),
    KeyboardKeySpec("B", 71),
    KeyboardKeySpec("C5", 72),
)

private val ACCIDENTAL_KEYS = listOf(
    KeyboardKeySpec("C#", 61, 1f),
    KeyboardKeySpec("D#", 63, 2f),
    KeyboardKeySpec("F#", 66, 4f),
    KeyboardKeySpec("G#", 68, 5f),
    KeyboardKeySpec("A#", 70, 6f),
)

@Composable
private fun KerfChromaticKeyboard(
    scale: Float,
    onNoteOn: (Int) -> Unit,
    onNoteOff: (Int) -> Unit,
    modifier: Modifier = Modifier,
) {
    val palette = LocalBraunColors.current
    val haptic = LocalHapticFeedback.current
    val currentNoteOn by rememberUpdatedState(onNoteOn)
    val currentNoteOff by rememberUpdatedState(onNoteOff)
    var activeMidi by remember { mutableIntStateOf(-1) }

    BoxWithConstraints(
        modifier = modifier
            .pointerInput(Unit) {
                awaitEachGesture {
                    val down = awaitFirstDown(requireUnconsumed = false)

                    fun resolveMidi(pos: Offset): Int {
                        val colW = max(1f, size.width.toFloat() / NATURAL_KEYS.size.toFloat())
                        val accW = colW * 0.66f
                        val accH = size.height.toFloat() * 0.56f
                        if (pos.y <= accH + 4f) {
                            val halfHit = accW * 0.56f
                            for (acc in ACCIDENTAL_KEYS) {
                                val cx = acc.seamIndex * colW
                                if (abs(pos.x - cx) <= halfHit) {
                                    return acc.midi
                                }
                            }
                        }
                        val idx = floor(pos.x / colW).toInt().coerceIn(0, NATURAL_KEYS.lastIndex)
                        return NATURAL_KEYS[idx].midi
                    }

                    fun updateAt(pos: Offset) {
                        val hit = resolveMidi(pos)
                        if (activeMidi != hit) {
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
                    if (activeMidi >= 0) currentNoteOff(activeMidi)
                    activeMidi = -1
                }
            }
            .semantics {
                contentDescription = "Chromatic keyboard with accidentals"
            },
    ) {
        val totalWDp = maxWidth.value
        val totalHDp = maxHeight.value
        val colWDp = totalWDp / NATURAL_KEYS.size.toFloat()
        val accWDp = colWDp * 0.66f
        val accHDp = totalHDp * 0.56f

        // Bottom 8 main natural Braun keycaps
        Row(
            modifier = Modifier.fillMaxSize(),
            horizontalArrangement = Arrangement.spacedBy((3f * scale).dp),
        ) {
            for (key in NATURAL_KEYS) {
                val pressed = activeMidi == key.midi
                BraunKeycapSurface(
                    isPressed = pressed,
                    isActive = pressed,
                    cornerRadius = (5f * scale).dp,
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxHeight(),
                ) {
                    Text(
                        text = key.label,
                        style = TextStyle(
                            fontSize = (7.8f * scale).sp,
                            fontWeight = if (pressed) FontWeight.Bold else FontWeight.SemiBold,
                            fontFeatureSettings = "tnum",
                            color = if (pressed) palette.orange else palette.charcoal.copy(alpha = 0.84f),
                        ),
                        maxLines = 1,
                        softWrap = false,
                        modifier = Modifier
                            .align(Alignment.BottomCenter)
                            .padding(bottom = (4f * scale).dp),
                    )
                }
            }
        }

        // Upper 5 dark matte charcoal accidental keys positioned cleanly over natural seams
        val accCorner = (4.2f * scale).dp
        val accShape = RoundedCornerShape(accCorner)
        for (acc in ACCIDENTAL_KEYS) {
            val pressed = activeMidi == acc.midi
            val leftDp = (acc.seamIndex * colWDp) - (accWDp * 0.5f)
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
                        width = if (pressed) 1.15.dp else 0.7.dp,
                        color = if (pressed) palette.orange else Color.White.copy(alpha = 0.18f),
                        shape = accShape,
                    ),
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    text = acc.label,
                    style = TextStyle(
                        fontSize = (6.4f * scale).sp,
                        fontWeight = FontWeight.Bold,
                        color = if (pressed) palette.orangeBright else Color.White.copy(alpha = 0.78f),
                    ),
                    maxLines = 1,
                    softWrap = false,
                )
            }
        }
    }
}

// MARK: - Vertical Braun Capacitive Strum Plate

@Composable
private fun KerfVerticalStrumStrip(
    activeScale: KerfScale,
    scale: Float,
    onStrumNote: (Int, Float) -> Unit,
    modifier: Modifier = Modifier,
) {
    val palette = LocalBraunColors.current
    val haptic = LocalHapticFeedback.current
    val currentScale by rememberUpdatedState(activeScale)
    val currentStrum by rememberUpdatedState(onStrumNote)
    val stringCount = 12
    val radius = (7f * scale).dp
    val shape = RoundedCornerShape(radius)
    var activeString by remember { mutableIntStateOf(-1) }

    BoxWithConstraints(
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
            )
            .pointerInput(scale) {
                val headerPx = (14f * scale) * density
                val padBottomPx = (6f * scale) * density
                awaitEachGesture {
                    val down = awaitFirstDown(requireUnconsumed = false)
                    var lastY = down.position.y

                    fun strumAt(y: Float) {
                        val trackH = max(1f, size.height - headerPx - padBottomPx)
                        val norm = ((y - headerPx) / trackH).coerceIn(0f, 0.999f)
                        val row = floor(norm * stringCount.toFloat()).toInt()
                        val degree = (stringCount - 1) - row
                        if (activeString != degree) {
                            val speed = abs(y - lastY) / density
                            val vel = (0.58f + speed * 0.018f).coerceIn(0.58f, 1.0f)
                            activeString = degree
                            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            val midi = 48 + currentScale.intervals12[degree.coerceIn(0, 11)]
                            currentStrum(midi, vel)
                        }
                        lastY = y
                    }

                    strumAt(down.position.y)
                    down.consume()

                    while (true) {
                        val event = awaitPointerEvent()
                        val change = event.changes.firstOrNull { it.id == down.id } ?: break
                        if (!change.pressed) break
                        strumAt(change.position.y)
                        change.consume()
                    }
                    activeString = -1
                }
            }
            .semantics {
                contentDescription = "Vertical strum plate"
            },
    ) {
        val wDp = maxWidth.value
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(bottom = (6f * scale).dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height((14f * scale).dp),
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    text = "STRM",
                    style = TextStyle(
                        fontSize = (6.4f * scale).sp,
                        fontWeight = FontWeight.SemiBold,
                        letterSpacing = 0.55.sp,
                        color = palette.mutedLabel.copy(alpha = 0.88f),
                    ),
                    maxLines = 1,
                )
            }

            Column(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth(),
            ) {
                for (row in 0 until stringCount) {
                    val degree = (stringCount - 1) - row
                    val isLit = activeString == degree
                    val isRoot = degree == 0 || degree == 5 || degree == 7 || degree == 11
                    val barH = ((if (isLit) 3.2f else if (isRoot) 2.1f else 1.5f) * scale).dp
                    val barW = max(8f, wDp - (if (isRoot) 9f else 13f) * scale).dp

                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxWidth(),
                        contentAlignment = Alignment.Center,
                    ) {
                        if (isLit) {
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth(0.84f)
                                    .fillMaxHeight(0.82f)
                                    .clip(CircleShape)
                                    .background(palette.orange.copy(alpha = 0.24f)),
                            )
                        }
                        Box(
                            modifier = Modifier
                                .size(width = barW, height = barH)
                                .then(
                                    if (isLit) {
                                        Modifier.braunDropShadow(
                                            color = palette.orange.copy(alpha = 0.8f),
                                            blurRadius = (4f * scale).dp,
                                            cornerRadius = barH,
                                        )
                                    } else {
                                        Modifier
                                    },
                                )
                                .clip(CircleShape)
                                .background(
                                    if (isLit) {
                                        palette.orange
                                    } else {
                                        palette.lcdSegmentOn.copy(alpha = if (isRoot) 0.56f else 0.28f)
                                    },
                                ),
                        )
                    }
                }
            }
        }
    }
}

// MARK: - Bach & Classic IDM Pattern Piano-Roll Visualizer

@Composable
private fun KerfMelodyRollView(
    pattern: KerfPatternPreset,
    activeStep: Int,
    scale: Float,
    modifier: Modifier = Modifier,
) {
    val palette = LocalBraunColors.current
    val steps = pattern.melodySteps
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
            val count = max(1, steps.size)
            val colW = plotW / count.toFloat()

            var col = 0
            while (col <= count) {
                val x = padX + col * colW
                drawLine(
                    color = ink.copy(alpha = if (col % 8 == 0) 0.20f else 0.09f),
                    start = Offset(x, padY),
                    end = Offset(x, size.height - padY),
                    strokeWidth = (0.7f * scale).dp.toPx(),
                )
                col += 4
            }

            if (activeStep in 0 until count) {
                val px = padX + activeStep * colW
                drawRect(
                    color = palette.orange.copy(alpha = if (palette.isDark) 0.18f else 0.14f),
                    topLeft = Offset(px, padY),
                    size = Size(colW, plotH),
                )
            }

            val allNotes = steps.flatMap { listOfNotNull(it.note, it.bassNote) }
            val minMidi = ((allNotes.minOrNull() ?: 42) - 2).toFloat()
            val maxMidi = ((allNotes.maxOrNull() ?: 78) + 2).toFloat()
            val span = max(12f, maxMidi - minMidi)

            val noteR = CornerRadius((2.0f * scale).dp.toPx(), (2.0f * scale).dp.toPx())
            for (idx in steps.indices) {
                val st = steps[idx]
                val isLit = idx == activeStep
                val x = padX + idx * colW + colW * 0.12f
                val w = max((2.2f * scale).dp.toPx(), colW * 0.76f)

                val bass = st.bassNote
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

                val note = st.note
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

// MARK: - Kerf Binary Pin-Matrix Step Sequencer (8 Steps x 8 Bits)

private val KERF_BIT_LABELS = listOf("CUT", "WRP", "TRG", "ACC", "OCT", "P2", "P1", "P0")

@Composable
private fun KerfPinMatrixView(
    sequence: List<Int>,
    activeStep: Int,
    scale: Float,
    onTogglePin: (Int, Int) -> Unit,
    modifier: Modifier = Modifier,
) {
    val palette = LocalBraunColors.current
    val haptic = LocalHapticFeedback.current
    val steps = max(1, sequence.size)
    val labelW = (24f * scale).dp
    val shape = RoundedCornerShape((7f * scale).dp)
    val currentSequence by rememberUpdatedState(sequence)
    val currentTogglePin by rememberUpdatedState(onTogglePin)

    Column(
        modifier = modifier.semantics {
            contentDescription = "Binary step sequencer pin matrix"
        },
        verticalArrangement = Arrangement.spacedBy((4f * scale).dp),
    ) {
        // Step cursor amber LED bar along the top
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height((4f * scale).dp),
            horizontalArrangement = Arrangement.spacedBy((4f * scale).dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Spacer(modifier = Modifier.width(labelW))
            Row(
                modifier = Modifier.weight(1f),
                horizontalArrangement = Arrangement.spacedBy((4f * scale).dp),
            ) {
                for (step in 0 until steps) {
                    val lit = activeStep == step
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .height((3.5f * scale).dp)
                            .then(
                                if (lit) {
                                    Modifier.braunDropShadow(
                                        color = palette.amberLED.copy(alpha = 0.8f),
                                        blurRadius = (3.5f * scale).dp,
                                        cornerRadius = (2f * scale).dp,
                                    )
                                } else {
                                    Modifier
                                },
                            )
                            .clip(CircleShape)
                            .background(if (lit) palette.amberLED else palette.inactiveLED),
                    )
                }
            }
        }

        // Recessed pin-matrix socket field
        Row(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy((4f * scale).dp),
        ) {
            Column(
                modifier = Modifier
                    .width(labelW)
                    .fillMaxHeight(),
            ) {
                for (row in 0 until 8) {
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxWidth(),
                        contentAlignment = Alignment.CenterEnd,
                    ) {
                        Text(
                            text = KERF_BIT_LABELS[row],
                            style = TextStyle(
                                fontSize = (7.0f * scale).sp,
                                fontWeight = FontWeight.SemiBold,
                                color = palette.mutedLabel.copy(alpha = 0.82f),
                            ),
                            maxLines = 1,
                            softWrap = false,
                        )
                    }
                }
            }

            BoxWithConstraints(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxHeight()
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
                        cornerRadius = (7f * scale).dp,
                    )
                    .border(
                        width = 1.1.dp,
                        brush = Brush.linearGradient(
                            listOf(palette.lcdBorder, palette.lcdBorder.copy(alpha = 0.72f), palette.wellRimLight),
                        ),
                        shape = shape,
                    )
                    .pointerInput(steps) {
                        awaitEachGesture {
                            val down = awaitFirstDown(requireUnconsumed = false)
                            var lastStep = -1
                            var lastBit = -1
                            var paintTargetOn = true

                            fun paintAt(pos: Offset) {
                                val cellW = max(1f, size.width.toFloat() / steps.toFloat())
                                val cellH = max(1f, size.height.toFloat() / 8f)
                                val step = floor(pos.x / cellW).toInt().coerceIn(0, steps - 1)
                                val row = floor(pos.y / cellH).toInt().coerceIn(0, 7)
                                val bit = 7 - row
                                if (step == lastStep && bit == lastBit) return

                                val currentlySet = ((currentSequence.getOrElse(step) { 0 }) and (1 shl bit)) != 0
                                if (lastStep < 0) {
                                    paintTargetOn = !currentlySet
                                    currentTogglePin(step, bit)
                                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                } else if (currentlySet != paintTargetOn) {
                                    currentTogglePin(step, bit)
                                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                }
                                lastStep = step
                                lastBit = bit
                            }

                            paintAt(down.position)
                            down.consume()

                            while (true) {
                                val event = awaitPointerEvent()
                                val change = event.changes.firstOrNull { it.id == down.id } ?: break
                                if (!change.pressed) break
                                paintAt(change.position)
                                change.consume()
                            }
                        }
                    },
            ) {
                val cellW = maxWidth.value / steps.toFloat()
                val cellH = maxHeight.value / 8f
                val pinSize = (min(cellW, cellH) * 0.56f).dp

                Column(modifier = Modifier.fillMaxSize()) {
                    for (row in 0 until 8) {
                        val bit = 7 - row
                        Row(
                            modifier = Modifier
                                .weight(1f)
                                .fillMaxWidth(),
                        ) {
                            for (step in 0 until steps) {
                                val isSet = ((sequence.getOrElse(step) { 0 }) and (1 shl bit)) != 0
                                val isStepLit = activeStep == step

                                Box(
                                    modifier = Modifier
                                        .weight(1f)
                                        .fillMaxHeight()
                                        .background(
                                            if (isStepLit) {
                                                palette.orange.copy(alpha = if (palette.isDark) 0.11f else 0.08f)
                                            } else {
                                                Color.Transparent
                                            },
                                        ),
                                    contentAlignment = Alignment.Center,
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .size(pinSize)
                                            .then(
                                                if (isSet) {
                                                    Modifier.braunDropShadow(
                                                        color = palette.orange.copy(alpha = 0.55f),
                                                        blurRadius = (2.8f * scale).dp,
                                                        isCircle = true,
                                                    )
                                                } else {
                                                    Modifier
                                                },
                                            )
                                            .clip(CircleShape)
                                            .background(
                                                if (isSet) {
                                                    palette.orange
                                                } else {
                                                    palette.lcdSegmentOn.copy(alpha = 0.14f)
                                                },
                                            )
                                            .border(
                                                width = 0.7.dp,
                                                color = if (isSet) {
                                                    palette.orangeBright.copy(alpha = 0.75f)
                                                } else {
                                                    Color.Black.copy(alpha = 0.22f)
                                                },
                                                shape = CircleShape,
                                            ),
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

// MARK: - Compose Previews

@Composable
private fun KerfPreviewHost(
    darkTheme: Boolean,
    isWide: Boolean,
    matrixMode: Boolean = false,
) {
    val block = remember {
        KerfBlockSculptor.defaultBlock().also { arr ->
            KerfBlockSculptor.apply(KerfSculptTool.CARVE, 0.35f, 0.78f, 0.4f, 0.65f, arr)
            KerfBlockSculptor.apply(KerfSculptTool.TWIST, 0.70f, -0.52f, -0.6f, 0.6f, arr)
        }.toList()
    }
    val w = if (isWide) 840f else 388f
    val h = if (isWide) 388f else 840f
    val scale = if (isWide) 1.02f else 1.0f

    BraunTheme(darkTheme = darkTheme) {
        val palette = LocalBraunColors.current
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(palette.chassis),
            contentAlignment = Alignment.Center,
        ) {
            KerfSynthScreen(
                uiState = BrownBlasterUiState(
                    isPlaying = true,
                    isKerfMode = true,
                    kerfBlock = block,
                    kerfTool = KerfSculptTool.CARVE,
                    kerfWaveFamily = KerfWaveFamily.BEND,
                    kerfScale = KerfScale.MINOR_PENT,
                    kerfSequence = KerfDsp.defaultSequenceBytes.toList(),
                    kerfCurrentStep = 2,
                    themeMode = if (darkTheme) AppThemeMode.DARK else AppThemeMode.LIGHT,
                ),
                routeState = AudioRouteState(
                    activeRoute = OutputRouteKind.PHONE,
                    activeDeviceName = "Phone Speaker",
                    isTablet = false,
                ),
                widthDp = w,
                heightDp = h,
                isWide = isWide,
                scale = scale,
                onTogglePlayback = {},
                onSetVolume = {},
                onCycleThemeMode = {},
                onOpenFXOutputSheet = {},
                actions = KerfActions(),
                initialMatrixMode = matrixMode,
            )
        }
    }
}

@Preview(name = "Kerf Portrait Light", widthDp = 412, heightDp = 915, showBackground = true)
@Composable
fun KerfPortraitLightPreview() {
    KerfPreviewHost(darkTheme = false, isWide = false)
}

@Preview(name = "Kerf Matrix Dark", widthDp = 412, heightDp = 915, showBackground = true)
@Composable
fun KerfMatrixDarkPreview() {
    KerfPreviewHost(darkTheme = true, isWide = false, matrixMode = true)
}

@Preview(name = "Kerf Landscape Light", widthDp = 915, heightDp = 412, showBackground = true)
@Composable
fun KerfLandscapeLightPreview() {
    KerfPreviewHost(darkTheme = false, isWide = true)
}
