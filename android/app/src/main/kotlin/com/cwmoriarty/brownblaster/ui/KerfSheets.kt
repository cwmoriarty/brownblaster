package com.cwmoriarty.brownblaster.ui

import android.Manifest
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.zIndex
import com.cwmoriarty.brownblaster.audio.AudioRouteState
import com.cwmoriarty.brownblaster.audio.BrownBlasterUiState
import com.cwmoriarty.brownblaster.audio.CastDevice
import com.cwmoriarty.brownblaster.audio.CastState
import com.cwmoriarty.brownblaster.audio.DiscoveredBleMidiDevice
import com.cwmoriarty.brownblaster.audio.KerfFXSlotState
import com.cwmoriarty.brownblaster.audio.KerfFXType
import com.cwmoriarty.brownblaster.audio.KerfMidiClockMode
import com.cwmoriarty.brownblaster.audio.KerfMidiTarget
import com.cwmoriarty.brownblaster.audio.KerfMidiUiState
import kotlin.math.max
import kotlin.math.roundToInt

data class KerfMidiActions(
    val onRefreshDevices: () -> Unit = {},
    val onStartBleScan: () -> Unit = {},
    val onStopBleScan: () -> Unit = {},
    val onConnectBleDevice: (DiscoveredBleMidiDevice) -> Unit = {},
    val onBeginLearn: (KerfMidiTarget) -> Unit = {},
    val onClearLearn: () -> Unit = {},
    val onResetCCDefaults: () -> Unit = {},
    val onSetMidiOutNotes: (Boolean) -> Unit = {},
    val onSetMidiClockMode: (KerfMidiClockMode) -> Unit = {},
    val onSetMidiOutChannel: (Int) -> Unit = {},
    val hasBlePermissions: () -> Boolean = { false },
)

// MARK: - Kerf FX Rack + Connect to a Device Sheet (Opened by clicking "Out" in Kerf Mode)

@Composable
fun KerfFXOutputSheetContent(
    uiState: BrownBlasterUiState,
    routeState: AudioRouteState,
    castState: CastState,
    onDismiss: () -> Unit,
    onToggleFX: (KerfFXType) -> Unit,
    onSetFXParam: (KerfFXType, Int, Float) -> Unit,
    onMoveFX: (Int, Int) -> Unit,
    onResetFX: () -> Unit,
    onOpenSystemAudioPicker: () -> Unit,
    onConnectCast: (CastDevice) -> Unit,
    onDisconnectCast: () -> Unit,
) {
    val palette = LocalBraunColors.current
    val haptic = LocalHapticFeedback.current
    val density = LocalDensity.current
    val scrollState = rememberScrollState()

    var draggedType by remember { mutableStateOf<KerfFXType?>(null) }
    var dragOffsetPx by remember { mutableFloatStateOf(0f) }
    var cardHeightPx by remember { mutableFloatStateOf(with(density) { 128.dp.toPx() }) }
    val currentSlots by rememberUpdatedState(uiState.kerfFXSlots)
    val currentMoveFX by rememberUpdatedState(onMoveFX)
    val gapPx = with(density) { 10.dp.toPx() }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .verticalScroll(state = scrollState, enabled = draggedType == null)
            .padding(horizontal = 16.dp, vertical = 14.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        // Sheet Header
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Text(
                    text = "FX & Output",
                    style = TextStyle(
                        fontSize = 17.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = palette.charcoal,
                    ),
                )
                Box(
                    modifier = Modifier
                        .size(28.dp)
                        .clickable {
                            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            onResetFX()
                        }
                        .semantics {
                            contentDescription = "Reset FX chain"
                            role = Role.Button
                        },
                    contentAlignment = Alignment.Center,
                ) {
                    BraunResetGlyph(
                        color = palette.mutedLabel,
                        modifier = Modifier.size(14.dp),
                    )
                }
            }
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

        // 8-FX Reorderable Rack
        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = "EFFECTS CHAIN · DRAG TO REORDER",
                    style = TextStyle(
                        fontSize = 10.sp,
                        fontWeight = FontWeight.SemiBold,
                        letterSpacing = 0.75.sp,
                        color = palette.mutedLabel,
                    ),
                )
                Text(
                    text = "${uiState.activeKerfFXCount} ON",
                    style = TextStyle(
                        fontSize = 9.5.sp,
                        fontWeight = FontWeight.Bold,
                        letterSpacing = 0.5.sp,
                        color = if (uiState.activeKerfFXCount > 0) palette.orange else palette.mutedLabel,
                    ),
                )
            }

            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                uiState.kerfFXSlots.forEachIndexed { index, slot ->
                    val isDraggingThis = draggedType == slot.type
                    KerfFXUnitCard(
                        slot = slot,
                        orderNumber = index + 1,
                        isDragging = isDraggingThis,
                        onToggle = {
                            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            onToggleFX(slot.type)
                        },
                        onChangeKnob = { knob, value ->
                            onSetFXParam(slot.type, knob, value)
                        },
                        onDragStart = {
                            draggedType = slot.type
                            dragOffsetPx = 0f
                            haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                        },
                        onDragDelta = { deltaY ->
                            if (draggedType != slot.type) return@KerfFXUnitCard
                            dragOffsetPx += deltaY
                            val stepH = max(120f, cardHeightPx + gapPx)
                            val curIdx = currentSlots.indexOfFirst { it.type == slot.type }
                            if (curIdx >= 0) {
                                if (dragOffsetPx > stepH * 0.52f && curIdx < currentSlots.lastIndex) {
                                    currentMoveFX(curIdx, curIdx + 1)
                                    dragOffsetPx -= stepH
                                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                } else if (dragOffsetPx < -stepH * 0.52f && curIdx > 0) {
                                    currentMoveFX(curIdx, curIdx - 1)
                                    dragOffsetPx += stepH
                                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                }
                            }
                        },
                        onDragEnd = {
                            draggedType = null
                            dragOffsetPx = 0f
                        },
                        modifier = Modifier
                            .fillMaxWidth()
                            .zIndex(if (isDraggingThis) 10f else 0f)
                            .graphicsLayer {
                                translationY = if (isDraggingThis) dragOffsetPx else 0f
                                scaleX = if (isDraggingThis) 1.02f else 1.0f
                                scaleY = if (isDraggingThis) 1.02f else 1.0f
                            }
                            .onSizeChanged { sz ->
                                if (sz.height > 120) {
                                    cardHeightPx = sz.height.toFloat()
                                }
                            },
                    )
                }
            }
        }

        // Divider + Connect to a Device directly below FX
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(1.dp)
                    .background(palette.border.copy(alpha = 0.8f)),
            )
            Text(
                text = "CONNECT TO A DEVICE",
                style = TextStyle(
                    fontSize = 11.sp,
                    fontWeight = FontWeight.SemiBold,
                    letterSpacing = 0.8.sp,
                    color = palette.charcoal,
                ),
            )
        }

        OutputDevicePickerContent(
            routeState = routeState,
            castState = castState,
            onOpenSystemAudioPicker = onOpenSystemAudioPicker,
            onConnectCast = onConnectCast,
            onDisconnectCast = onDisconnectCast,
        )

        Text(
            text = "DSP engines include open-source topologies inspired by Mutable Instruments Plaits (MIT License, Émilie Gillet).",
            style = TextStyle(
                fontSize = 11.sp,
                color = palette.mutedLabel,
            ),
        )

        Spacer(modifier = Modifier.height(14.dp))
    }
}

@Composable
private fun KerfFXUnitCard(
    slot: KerfFXSlotState,
    orderNumber: Int,
    isDragging: Boolean,
    onToggle: () -> Unit,
    onChangeKnob: (Int, Float) -> Unit,
    onDragStart: () -> Unit,
    onDragDelta: (Float) -> Unit,
    onDragEnd: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val palette = LocalBraunColors.current
    val currentDragStart by rememberUpdatedState(onDragStart)
    val currentDragDelta by rememberUpdatedState(onDragDelta)
    val currentDragEnd by rememberUpdatedState(onDragEnd)

    BraunPanel(
        cornerRadius = 11.dp,
        accentTint = if (slot.isEnabled) palette.orange.copy(alpha = 0.05f) else Color.Transparent,
        accentBorder = when {
            isDragging -> palette.orange
            slot.isEnabled -> palette.orange.copy(alpha = 0.45f)
            else -> null
        },
        modifier = modifier,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                // Dedicated tactile 6-dot Braun drag-and-drop grip handle
                Box(
                    modifier = Modifier
                        .size(width = 28.dp, height = 28.dp)
                        .pointerInput(slot.type) {
                            awaitEachGesture {
                                val down = awaitFirstDown(requireUnconsumed = false)
                                currentDragStart()
                                var prevY = down.position.y
                                down.consume()
                                while (true) {
                                    val event = awaitPointerEvent()
                                    val change = event.changes.firstOrNull { it.id == down.id } ?: break
                                    if (!change.pressed) break
                                    val dy = change.position.y - prevY
                                    prevY = change.position.y
                                    if (dy != 0f) {
                                        currentDragDelta(dy)
                                    }
                                    change.consume()
                                }
                                currentDragEnd()
                            }
                        }
                        .semantics {
                            contentDescription = "Reorder ${slot.type.displayName}"
                        },
                    contentAlignment = Alignment.Center,
                ) {
                    val dotColor = if (isDragging) palette.orange else palette.mutedLabel.copy(alpha = 0.72f)
                    Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
                        repeat(3) {
                            Row(horizontalArrangement = Arrangement.spacedBy(3.dp)) {
                                Box(modifier = Modifier.size(2.8.dp).clip(CircleShape).background(dotColor))
                                Box(modifier = Modifier.size(2.8.dp).clip(CircleShape).background(dotColor))
                            }
                        }
                    }
                }

                Text(
                    text = orderNumber.toString(),
                    style = TextStyle(
                        fontSize = 9.5.sp,
                        fontWeight = FontWeight.Bold,
                        fontFeatureSettings = "tnum",
                        color = palette.mutedLabel,
                    ),
                    modifier = Modifier.width(14.dp),
                )

                Box(
                    modifier = Modifier
                        .size(7.dp)
                        .then(
                            if (slot.isEnabled) {
                                Modifier.braunDropShadow(
                                    color = palette.amberLED.copy(alpha = 0.8f),
                                    blurRadius = 3.dp,
                                    isCircle = true,
                                )
                            } else {
                                Modifier
                            },
                        )
                        .clip(CircleShape)
                        .background(if (slot.isEnabled) palette.amberLED else palette.inactiveLED),
                )

                Text(
                    text = slot.type.displayName,
                    style = TextStyle(
                        fontSize = 13.5.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = if (slot.isEnabled) palette.charcoal else palette.mutedLabel,
                    ),
                    modifier = Modifier.weight(1f),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )

                BraunKeycap(
                    onClick = onToggle,
                    cornerRadius = 5.5.dp,
                    isActive = slot.isEnabled,
                    modifier = Modifier
                        .size(width = 44.dp, height = 24.dp)
                        .semantics {
                            contentDescription = "${slot.type.displayName} power"
                            stateDescription = if (slot.isEnabled) "On" else "Off"
                            role = Role.Switch
                        },
                ) {
                    Text(
                        text = if (slot.isEnabled) "ON" else "OFF",
                        style = TextStyle(
                            fontSize = 9.5.sp,
                            fontWeight = FontWeight.Bold,
                            letterSpacing = 0.5.sp,
                            color = if (slot.isEnabled) palette.orange else palette.mutedLabel,
                        ),
                    )
                }
            }

            // 4 tactile Braun rotary knobs for every FX unit
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .alpha(if (slot.isEnabled) 1f else 0.56f),
                horizontalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                FXKnobCell(
                    label = slot.type.knob1,
                    value = slot.p1,
                    fullLabel = "${slot.type.displayName} ${slot.type.knob1}",
                    onChange = { onChangeKnob(0, it) },
                    modifier = Modifier.weight(1f),
                )
                FXKnobCell(
                    label = slot.type.knob2,
                    value = slot.p2,
                    fullLabel = "${slot.type.displayName} ${slot.type.knob2}",
                    onChange = { onChangeKnob(1, it) },
                    modifier = Modifier.weight(1f),
                )
                FXKnobCell(
                    label = slot.type.knob3,
                    value = slot.p3,
                    fullLabel = "${slot.type.displayName} ${slot.type.knob3}",
                    onChange = { onChangeKnob(2, it) },
                    modifier = Modifier.weight(1f),
                )
                FXKnobCell(
                    label = slot.type.knob4,
                    value = slot.p4,
                    fullLabel = "${slot.type.displayName} ${slot.type.knob4}",
                    onChange = { onChangeKnob(3, it) },
                    modifier = Modifier.weight(1f),
                )
            }
        }
    }
}

@Composable
private fun FXKnobCell(
    label: String,
    value: Float,
    fullLabel: String,
    onChange: (Float) -> Unit,
    modifier: Modifier = Modifier,
) {
    val palette = LocalBraunColors.current
    Column(
        modifier = modifier,
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(2.dp),
    ) {
        BraunRotaryKnob(
            volume = value,
            onVolumeChange = onChange,
            showScaleNumbers = false,
            label = fullLabel,
            modifier = Modifier
                .fillMaxWidth()
                .height(50.dp),
        )
        Text(
            text = label,
            style = TextStyle(
                fontSize = 7.8.sp,
                fontWeight = FontWeight.SemiBold,
                letterSpacing = 0.45.sp,
                color = palette.mutedLabel,
            ),
            maxLines = 1,
            softWrap = false,
            overflow = TextOverflow.Clip,
        )
    }
}

// MARK: - Bluetooth MIDI Scanner + Full Parameter CC Map & MIDI Learn Sheet

@Composable
fun KerfBluetoothMidiSheetContent(
    midiState: KerfMidiUiState,
    actions: KerfMidiActions,
    onDismiss: () -> Unit,
    currentBpm: Float = 94f,
) {
    val palette = LocalBraunColors.current
    val haptic = LocalHapticFeedback.current
    var showFxTargets by remember { mutableStateOf(false) }

    val blePermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestMultiplePermissions(),
    ) { results ->
        if (results.values.all { it }) {
            actions.onStartBleScan()
        }
    }

    val targets = remember(showFxTargets) {
        KerfMidiTarget.entries.filter { it.isFx == showFxTargets }
    }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 16.dp, vertical = 14.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        // Header
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Text(
                text = "Bluetooth MIDI",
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
                    .clickable {
                        actions.onClearLearn()
                        actions.onStopBleScan()
                        onDismiss()
                    }
                    .padding(horizontal = 6.dp, vertical = 4.dp),
            )
        }

        // Live MIDI status card
        BraunPanel(
            accentBorder = if (midiState.isConnected) palette.orange.copy(alpha = 0.45f) else null,
            modifier = Modifier.fillMaxWidth(),
        ) {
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
                        .background(if (midiState.isConnected) palette.orange.copy(alpha = 0.15f) else palette.wellRecess),
                    contentAlignment = Alignment.Center,
                ) {
                    BraunMidiWavesGlyph(
                        color = if (midiState.isConnected) palette.orange else palette.mutedLabel,
                        modifier = Modifier.size(19.dp),
                    )
                }

                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(2.dp),
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        Box(
                            modifier = Modifier
                                .size(7.dp)
                                .clip(CircleShape)
                                .background(if (midiState.isConnected) palette.amberLED else palette.inactiveLED),
                        )
                        Text(
                            text = if (midiState.isConnected) "MIDI ACTIVE" else "WAITING FOR MIDI",
                            style = TextStyle(
                                fontSize = 10.sp,
                                fontWeight = FontWeight.SemiBold,
                                letterSpacing = 0.6.sp,
                                color = palette.mutedLabel,
                            ),
                        )
                        if (midiState.isExternalClockLocked) {
                            Text(
                                text = "EXT CLK",
                                style = TextStyle(
                                    fontSize = 8.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = palette.orange,
                                ),
                                modifier = Modifier
                                    .background(palette.orange.copy(alpha = 0.14f), androidx.compose.foundation.shape.RoundedCornerShape(3.5.dp))
                                    .padding(horizontal = 5.dp, vertical = 1.dp),
                            )
                        }
                    }
                    val allConnected = (midiState.connectedDevices + midiState.connectedOutputs).distinct()
                    Text(
                        text = if (allConnected.isEmpty()) {
                            "No Device Connected"
                        } else {
                            allConnected.joinToString(", ")
                        },
                        style = TextStyle(
                            fontSize = 15.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = palette.charcoal,
                        ),
                    )
                    Text(
                        text = midiState.lastEventSummary,
                        style = TextStyle(fontSize = 12.sp, color = palette.mutedLabel),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }

                BraunKeycap(
                    onClick = {
                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        actions.onRefreshDevices()
                    },
                    cornerRadius = 6.dp,
                    modifier = Modifier.size(width = 32.dp, height = 28.dp),
                ) {
                    BraunResetGlyph(
                        color = palette.charcoal,
                        modifier = Modifier.size(13.dp),
                    )
                }
            }
        }

        // MIDI Out & 24 PPQN Clock Sync
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text(
                text = "MIDI OUT & CLOCK SYNC",
                style = TextStyle(
                    fontSize = 10.sp,
                    fontWeight = FontWeight.SemiBold,
                    letterSpacing = 0.7.sp,
                    color = palette.mutedLabel,
                ),
            )
            BraunPanel(modifier = Modifier.fillMaxWidth()) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(12.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "MIDI Out Notes",
                                style = TextStyle(
                                    fontSize = 13.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    color = palette.charcoal,
                                ),
                            )
                            Text(
                                text = if (midiState.connectedOutputs.isEmpty()) {
                                    "Connect BLE/USB MIDI synth"
                                } else {
                                    midiState.connectedOutputs.joinToString(", ")
                                },
                                style = TextStyle(fontSize = 11.sp, color = palette.mutedLabel),
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }

                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp),
                        ) {
                            BraunKeycap(
                                onClick = {
                                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                    val prev = if (midiState.midiOutChannel > 1) midiState.midiOutChannel - 1 else 16
                                    actions.onSetMidiOutChannel(prev)
                                },
                                cornerRadius = 5.dp,
                                modifier = Modifier
                                    .size(24.dp)
                                    .semantics { contentDescription = "Previous MIDI channel" },
                            ) {
                                Text(
                                    text = "-",
                                    style = TextStyle(fontSize = 12.sp, fontWeight = FontWeight.Bold, color = palette.charcoal),
                                )
                            }
                            Text(
                                text = "CH ${midiState.midiOutChannel}",
                                style = TextStyle(
                                    fontSize = 10.sp,
                                    fontWeight = FontWeight.Bold,
                                    fontFeatureSettings = "tnum",
                                    color = palette.charcoal,
                                ),
                                modifier = Modifier.width(34.dp),
                            )
                            BraunKeycap(
                                onClick = {
                                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                    val next = if (midiState.midiOutChannel < 16) midiState.midiOutChannel + 1 else 1
                                    actions.onSetMidiOutChannel(next)
                                },
                                cornerRadius = 5.dp,
                                modifier = Modifier
                                    .size(24.dp)
                                    .semantics { contentDescription = "Next MIDI channel" },
                            ) {
                                Text(
                                    text = "+",
                                    style = TextStyle(fontSize = 11.sp, fontWeight = FontWeight.Bold, color = palette.charcoal),
                                )
                            }
                        }

                        BraunKeycap(
                            onClick = {
                                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                actions.onSetMidiOutNotes(!midiState.midiOutNotesEnabled)
                            },
                            cornerRadius = 5.5.dp,
                            isActive = midiState.midiOutNotesEnabled,
                            modifier = Modifier
                                .size(width = 44.dp, height = 24.dp)
                                .semantics {
                                    contentDescription = "MIDI Out notes"
                                    stateDescription = if (midiState.midiOutNotesEnabled) "On" else "Off"
                                    role = Role.Switch
                                },
                        ) {
                            Text(
                                text = if (midiState.midiOutNotesEnabled) "ON" else "OFF",
                                style = TextStyle(
                                    fontSize = 9.5.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = if (midiState.midiOutNotesEnabled) palette.orange else palette.mutedLabel,
                                ),
                            )
                        }
                    }

                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(0.6.dp)
                            .background(palette.border.copy(alpha = 0.6f)),
                    )

                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Text(
                                text = "Clock Sync (24 PPQN)",
                                style = TextStyle(
                                    fontSize = 13.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    color = palette.charcoal,
                                ),
                            )
                            Text(
                                text = if (midiState.isExternalClockLocked) {
                                    "Locked ${currentBpm.roundToInt()} BPM"
                                } else {
                                    midiState.midiClockMode.summary
                                },
                                style = TextStyle(
                                    fontSize = 11.sp,
                                    color = if (midiState.isExternalClockLocked) palette.orange else palette.mutedLabel,
                                ),
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                        ) {
                            for (mode in KerfMidiClockMode.entries) {
                                val active = midiState.midiClockMode == mode
                                BraunKeycap(
                                    onClick = {
                                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                        actions.onSetMidiClockMode(mode)
                                    },
                                    cornerRadius = 5.5.dp,
                                    isActive = active,
                                    modifier = Modifier
                                        .weight(1f)
                                        .height(28.dp)
                                        .semantics { contentDescription = "MIDI Clock ${mode.label}" },
                                ) {
                                    Text(
                                        text = mode.label,
                                        style = TextStyle(
                                            fontSize = 9.5.sp,
                                            fontWeight = FontWeight.Bold,
                                            letterSpacing = 0.4.sp,
                                            color = if (active) palette.orange else palette.charcoal,
                                        ),
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }

        // BLE MIDI Scanner
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = "BLUETOOTH LE MIDI DEVICES",
                    style = TextStyle(
                        fontSize = 10.sp,
                        fontWeight = FontWeight.SemiBold,
                        letterSpacing = 0.7.sp,
                        color = palette.mutedLabel,
                    ),
                )
                BraunKeycap(
                    onClick = {
                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        if (midiState.isScanning) {
                            actions.onStopBleScan()
                        } else if (actions.hasBlePermissions()) {
                            actions.onStartBleScan()
                        } else {
                            val perms = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                                arrayOf(Manifest.permission.BLUETOOTH_SCAN, Manifest.permission.BLUETOOTH_CONNECT)
                            } else {
                                arrayOf(Manifest.permission.ACCESS_FINE_LOCATION)
                            }
                            blePermissionLauncher.launch(perms)
                        }
                    },
                    cornerRadius = 5.5.dp,
                    isActive = midiState.isScanning,
                    modifier = Modifier.height(26.dp),
                ) {
                    Text(
                        text = if (midiState.isScanning) "STOP SCAN" else "SCAN BLE MIDI",
                        style = TextStyle(
                            fontSize = 9.sp,
                            fontWeight = FontWeight.Bold,
                            letterSpacing = 0.5.sp,
                            color = if (midiState.isScanning) palette.orange else palette.charcoal,
                        ),
                        modifier = Modifier.padding(horizontal = 10.dp),
                    )
                }
            }

            BraunPanel(modifier = Modifier.fillMaxWidth()) {
                if (midiState.discoveredBleDevices.isEmpty()) {
                    Text(
                        text = if (midiState.isScanning) {
                            "Scanning for nearby Bluetooth MIDI keyboards & controllers..."
                        } else {
                            "Tap Scan BLE MIDI to find wireless MIDI controllers, or plug in USB MIDI."
                        },
                        style = TextStyle(fontSize = 12.sp, color = palette.mutedLabel),
                        modifier = Modifier.padding(14.dp),
                    )
                } else {
                    Column(modifier = Modifier.fillMaxWidth()) {
                        midiState.discoveredBleDevices.forEachIndexed { idx, dev ->
                            if (idx > 0) {
                                Box(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(horizontal = 12.dp)
                                        .height(0.6.dp)
                                        .background(palette.border.copy(alpha = 0.6f)),
                                )
                            }
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable {
                                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                        actions.onConnectBleDevice(dev)
                                    }
                                    .padding(12.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween,
                            ) {
                                Column {
                                    Text(
                                        text = dev.name,
                                        style = TextStyle(
                                            fontSize = 13.5.sp,
                                            fontWeight = FontWeight.SemiBold,
                                            color = palette.charcoal,
                                        ),
                                    )
                                    Text(
                                        text = dev.address,
                                        style = TextStyle(fontSize = 11.sp, color = palette.mutedLabel),
                                    )
                                }
                                Text(
                                    text = "Connect",
                                    style = TextStyle(
                                        fontSize = 12.sp,
                                        fontWeight = FontWeight.SemiBold,
                                        color = palette.orange,
                                    ),
                                )
                            }
                        }
                    }
                }
            }
        }

        // Full MIDI CC Map & Learn
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = "MIDI CC MAP & LEARN",
                    style = TextStyle(
                        fontSize = 10.sp,
                        fontWeight = FontWeight.SemiBold,
                        letterSpacing = 0.7.sp,
                        color = palette.mutedLabel,
                    ),
                )
                Text(
                    text = "Reset CC",
                    style = TextStyle(
                        fontSize = 11.5.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = palette.orange,
                    ),
                    modifier = Modifier
                        .clickable {
                            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            actions.onResetCCDefaults()
                        }
                        .padding(horizontal = 4.dp, vertical = 2.dp),
                )
            }

            val synthCount = remember { KerfMidiTarget.entries.count { !it.isFx } }
            val fxCount = remember { KerfMidiTarget.entries.count { it.isFx } }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                BraunKeycap(
                    onClick = { showFxTargets = false },
                    cornerRadius = 6.dp,
                    isActive = !showFxTargets,
                    modifier = Modifier.weight(1f).height(30.dp),
                ) {
                    Text(
                        text = "SYNTH ($synthCount)",
                        style = TextStyle(
                            fontSize = 10.sp,
                            fontWeight = FontWeight.Bold,
                            color = if (!showFxTargets) palette.orange else palette.charcoal,
                        ),
                    )
                }
                BraunKeycap(
                    onClick = { showFxTargets = true },
                    cornerRadius = 6.dp,
                    isActive = showFxTargets,
                    modifier = Modifier.weight(1f).height(30.dp),
                ) {
                    Text(
                        text = "FX RACK ($fxCount)",
                        style = TextStyle(
                            fontSize = 10.sp,
                            fontWeight = FontWeight.Bold,
                            color = if (showFxTargets) palette.orange else palette.charcoal,
                        ),
                    )
                }
            }

            BraunPanel(modifier = Modifier.fillMaxWidth()) {
                Column(modifier = Modifier.fillMaxWidth()) {
                    targets.forEachIndexed { idx, target ->
                        val isLearning = midiState.learningTarget == target
                        val cc = midiState.ccAssignments[target] ?: target.defaultCC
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
                                .padding(horizontal = 12.dp, vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                        ) {
                            Text(
                                text = target.displayName,
                                style = TextStyle(
                                    fontSize = 13.sp,
                                    fontWeight = FontWeight.Medium,
                                    color = palette.charcoal,
                                ),
                                modifier = Modifier.weight(1f),
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                            Text(
                                text = "CC $cc",
                                style = TextStyle(
                                    fontSize = 10.5.sp,
                                    fontWeight = FontWeight.Bold,
                                    fontFeatureSettings = "tnum",
                                    color = palette.mutedLabel,
                                ),
                                modifier = Modifier.width(42.dp),
                            )
                            BraunKeycap(
                                onClick = {
                                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                    actions.onBeginLearn(target)
                                },
                                cornerRadius = 5.dp,
                                isActive = isLearning,
                                modifier = Modifier.size(width = 56.dp, height = 24.dp),
                            ) {
                                Text(
                                    text = if (isLearning) "MOVE..." else "LEARN",
                                    style = TextStyle(
                                        fontSize = 9.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = if (isLearning) palette.orange else palette.charcoal.copy(alpha = 0.84f),
                                    ),
                                )
                            }
                        }
                    }
                }
            }
        }

        Spacer(modifier = Modifier.height(14.dp))
    }
}
