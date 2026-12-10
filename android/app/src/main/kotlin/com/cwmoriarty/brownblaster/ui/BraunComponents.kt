package com.cwmoriarty.brownblaster.ui

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.scale
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.graphics.toArgb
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
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.cwmoriarty.brownblaster.audio.AppThemeMode
import com.cwmoriarty.brownblaster.audio.BrownBandCurve
import java.util.Locale
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.floor
import kotlin.math.hypot
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt
import kotlin.math.sin
import kotlin.math.sqrt

// MARK: - Raised Hardware Module Panel

@Composable
fun BraunPanel(
    modifier: Modifier = Modifier,
    cornerRadius: Dp = 11.dp,
    accentTint: Color = Color.Transparent,
    accentBorder: Color? = null,
    content: @Composable BoxScope.() -> Unit,
) {
    val palette = LocalBraunColors.current
    val shape = RoundedCornerShape(cornerRadius)

    Box(
        modifier = modifier
            .braunDropShadow(
                color = palette.panelShadow,
                blurRadius = 4.5.dp,
                offsetX = 0.5.dp,
                offsetY = 2.2.dp,
                cornerRadius = cornerRadius,
            )
            .braunDropShadow(
                color = palette.panelContact,
                blurRadius = 1.0.dp,
                offsetX = 0.dp,
                offsetY = 0.7.dp,
                cornerRadius = cornerRadius,
            )
            .clip(shape)
            .background(
                Brush.verticalGradient(
                    listOf(palette.panelTop, palette.panel, palette.panelBottom),
                ),
            )
            .background(accentTint)
            .border(
                width = 0.9.dp,
                brush = Brush.verticalGradient(
                    listOf(palette.panelBevelTop, Color.Transparent, Color.Transparent),
                ),
                shape = shape,
            )
            .border(
                width = if (accentBorder == null) 0.9.dp else 1.25.dp,
                color = accentBorder ?: palette.border,
                shape = shape,
            ),
        content = content,
    )
}

// MARK: - Shared Tactile Beveled Keycap Surface

@Composable
fun BraunKeycapSurface(
    isPressed: Boolean,
    isActive: Boolean = false,
    cornerRadius: Dp = 6.dp,
    modifier: Modifier = Modifier,
    content: @Composable BoxScope.() -> Unit,
) {
    val palette = LocalBraunColors.current
    val offsetY by animateFloatAsState(
        targetValue = if (isPressed) 1.1f else 0f,
        animationSpec = tween(durationMillis = 80),
        label = "keycapSurfacePress",
    )
    val shape = RoundedCornerShape(cornerRadius)

    Box(
        modifier = modifier
            .offset { IntOffset(0, offsetY.dp.roundToPx()) }
            .braunDropShadow(
                color = palette.keyShadow,
                blurRadius = if (isPressed) 1.0.dp else 3.4.dp,
                offsetX = if (isPressed) 0.dp else 0.7.dp,
                offsetY = if (isPressed) 0.5.dp else 2.6.dp,
                cornerRadius = cornerRadius,
            )
            .braunDropShadow(
                color = palette.keyContact,
                blurRadius = if (isPressed) 0.4.dp else 1.0.dp,
                offsetX = 0.dp,
                offsetY = if (isPressed) 0.2.dp else 0.9.dp,
                cornerRadius = cornerRadius,
            )
            .clip(shape)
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
                shape = shape,
            )
            .border(
                width = if (isPressed || isActive) 1.0.dp else 0.85.dp,
                color = if (isPressed || isActive) {
                    palette.orange.copy(alpha = if (isPressed) 0.85f else 0.45f)
                } else {
                    palette.keyBorder
                },
                shape = shape,
            ),
        contentAlignment = Alignment.Center,
        content = content,
    )
}

@Composable
fun BraunKeycap(
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    cornerRadius: Dp = 6.dp,
    isActive: Boolean = false,
    content: @Composable BoxScope.() -> Unit,
) {
    val interactionSource = remember { MutableInteractionSource() }
    val isPressed by interactionSource.collectIsPressedAsState()

    BraunKeycapSurface(
        isPressed = isPressed,
        isActive = isActive,
        cornerRadius = cornerRadius,
        modifier = modifier.clickable(
            interactionSource = interactionSource,
            indication = null,
            onClick = onClick,
        ),
        content = content,
    )
}

// MARK: - Icon-Only Appearance Toggle Button (No "AUTO" / "LIGHT" / "DARK" text)

@Composable
fun BraunThemeToggleButton(
    mode: AppThemeMode,
    onCycle: () -> Unit,
    scale: Float = 1.0f,
    modifier: Modifier = Modifier,
) {
    val palette = LocalBraunColors.current
    val haptic = LocalHapticFeedback.current
    val modeDesc = when (mode) {
        AppThemeMode.SYSTEM -> "System default"
        AppThemeMode.LIGHT -> "Light"
        AppThemeMode.DARK -> "Dark"
    }

    BraunKeycap(
        onClick = {
            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
            onCycle()
        },
        cornerRadius = (5.5f * scale).dp,
        modifier = modifier
            .size(width = (26f * scale).dp, height = (24f * scale).dp)
            .semantics {
                contentDescription = "Appearance"
                stateDescription = modeDesc
                role = Role.Button
            },
    ) {
        BraunThemeModeGlyph(
            mode = mode,
            color = if (mode == AppThemeMode.SYSTEM) palette.charcoal.copy(alpha = 0.78f) else palette.orange,
            modifier = Modifier.size((12f * scale).dp),
        )
    }
}

// MARK: - Authentic 7-Segment Vector LCD Display

@Composable
fun SevenSegmentClockView(
    text: String,
    isActive: Boolean,
    unitLabel: String? = null,
    scale: Float = 1.0f,
    description: String = "Sleep timer readout",
    modifier: Modifier = Modifier,
) {
    val palette = LocalBraunColors.current
    val radius = (6.5f * scale).dp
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
                blurRadius = (4.2f * scale).dp,
                offsetX = (1.2f * scale).dp,
                offsetY = (2.6f * scale).dp,
                cornerRadius = radius,
            )
            .braunInnerShadow(
                color = Color.Black.copy(alpha = if (palette.isDark) 0.55f else 0.14f),
                blurRadius = (1.2f * scale).dp,
                offsetX = 0.dp,
                offsetY = (0.8f * scale).dp,
                cornerRadius = radius,
            )
            .border(
                width = 1.15.dp,
                brush = Brush.linearGradient(
                    listOf(palette.lcdBorder, palette.lcdBorder.copy(alpha = 0.75f), palette.wellRimLight),
                ),
                shape = shape,
            )
            .semantics {
                contentDescription = description
                stateDescription = if (isActive) text.trim() else "Off"
            },
    ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val chars = text.take(5).toCharArray()
            if (chars.isEmpty()) return@Canvas

            val padX = max(6f.dp.toPx(), size.width * 0.075f)
            val padY = max(5f.dp.toPx(), size.height * 0.14f)
            val availW = max(1f, size.width - padX * 2f)
            val availH = max(1f, size.height - padY * 2f)

            val digitAspect = 0.54f
            val digitGap = 0.15f
            val colonWidth = 0.20f
            val slant = 0.095f

            var totalUnits = 0f
            for (idx in chars.indices) {
                totalUnits += if (chars[idx] == ':') colonWidth else digitAspect
                if (idx < chars.lastIndex) totalUnits += digitGap
            }
            totalUnits += slant

            val digitH = min(availH, availW / max(0.01f, totalUnits))
            val contentW = totalUnits * digitH
            val originX = (size.width - contentW) * 0.5f + (slant * digitH * 0.5f)
            val originY = (size.height - digitH) * 0.5f
            val thickness = max(1.6f.dp.toPx(), digitH * 0.128f)
            val gap = max(0.55f.dp.toPx(), thickness * 0.24f)

            val ghostColor = palette.lcdSegmentGhost
            val litColor = if (isActive) palette.lcdSegmentOn else palette.lcdSegmentDim
            val shadowColor = palette.lcdSegmentDropShadow
            val shadowDx = if (palette.isDark) 0f else max(0.5f.dp.toPx(), digitH * 0.022f)
            val shadowDy = if (palette.isDark) 0f else max(0.6f.dp.toPx(), digitH * 0.030f)

            var cursorX = originX
            for (idx in chars.indices) {
                val ch = chars[idx]
                if (ch == ':') {
                    val cw = colonWidth * digitH
                    val cx = cursorX + cw * 0.5f
                    val dotSize = thickness * 1.06f
                    val upperY = originY + digitH * 0.30f
                    val lowerY = originY + digitH * 0.70f
                    val refY = originY + digitH * 0.5f

                    val upperDot = skewedColonDot(Offset(cx, upperY), dotSize, refY, slant)
                    val lowerDot = skewedColonDot(Offset(cx, lowerY), dotSize, refY, slant)
                    drawPath(upperDot, ghostColor)
                    drawPath(lowerDot, ghostColor)

                    val colonLit = if (isActive) {
                        litColor
                    } else {
                        ghostColor.copy(alpha = (ghostColor.alpha * 2.6f).coerceAtMost(1f))
                    }
                    if (isActive && !palette.isDark) {
                        drawPath(offsetPath(upperDot, shadowDx, shadowDy), shadowColor)
                        drawPath(offsetPath(lowerDot, shadowDx, shadowDy), shadowColor)
                    }
                    drawPath(upperDot, colonLit)
                    drawPath(lowerDot, colonLit)
                    cursorX += cw
                } else {
                    val dw = digitAspect * digitH
                    val rect = Rect(cursorX, originY, cursorX + dw, originY + digitH)
                    val mask = segmentMask(ch)

                    for (segIndex in 0 until 7) {
                        val path = segmentPath(segIndex, rect, thickness, gap, slant)
                        drawPath(path, ghostColor)
                        if ((mask and (1 shl segIndex)) != 0) {
                            if (!palette.isDark) {
                                drawPath(offsetPath(path, shadowDx, shadowDy), shadowColor)
                            }
                            drawPath(path, litColor)
                        }
                    }
                    cursorX += dw
                }
                if (idx < chars.lastIndex) {
                    cursorX += digitGap * digitH
                }
            }
        }

        if (isActive && unitLabel != null) {
            Text(
                text = unitLabel,
                style = TextStyle(
                    fontSize = (6.5f * scale).sp,
                    fontWeight = FontWeight.Bold,
                    letterSpacing = 0.45.sp,
                    color = palette.lcdSegmentOn.copy(alpha = 0.55f),
                ),
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .padding(end = (5f * scale).dp, top = (3f * scale).dp),
            )
        }
    }
}

private fun segmentMask(ch: Char): Int = when (ch) {
    '0', 'O' -> 0b0111111
    '1', 'I', 'l' -> 0b0000110
    '2', 'Z' -> 0b1011011
    '3' -> 0b1001111
    '4' -> 0b1100110
    '5', 'S' -> 0b1101101
    '6' -> 0b1111101
    '7' -> 0b0000111
    '8' -> 0b1111111
    '9', 'g' -> 0b1101111
    '-' -> 0b1000000
    'A' -> 0b1110111
    'a' -> 0b1011111
    'b' -> 0b1111100
    'C' -> 0b0111001
    'c' -> 0b1011000
    'd' -> 0b1011110
    'E' -> 0b1111001
    'e' -> 0b1111011
    'F' -> 0b1110001
    'G' -> 0b0111101
    'H' -> 0b1110110
    'h' -> 0b1110100
    'i' -> 0b0000100
    'L' -> 0b0111000
    'n' -> 0b1010100
    'o' -> 0b1011100
    'P' -> 0b1110011
    'q' -> 0b1100111
    'r' -> 0b1010000
    't' -> 0b1111000
    'U' -> 0b0111110
    'u' -> 0b0011100
    'Y', 'y' -> 0b1101110
    else -> 0b0000000
}

private fun skewPoint(p: Offset, refY: Float, slant: Float): Offset =
    Offset(p.x + (refY - p.y) * slant, p.y)

private fun polygonPath(points: List<Offset>): Path = Path().apply {
    if (points.isEmpty()) return@apply
    moveTo(points[0].x, points[0].y)
    for (i in 1 until points.size) {
        lineTo(points[i].x, points[i].y)
    }
    close()
}

private fun offsetPath(src: Path, dx: Float, dy: Float): Path = Path().apply {
    addPath(src, Offset(dx, dy))
}

private fun skewedColonDot(center: Offset, size: Float, refY: Float, slant: Float): Path {
    val r = size * 0.5f
    val pts = listOf(
        Offset(center.x - r, center.y - r),
        Offset(center.x + r, center.y - r),
        Offset(center.x + r, center.y + r),
        Offset(center.x - r, center.y + r),
    ).map { skewPoint(it, refY, slant) }
    return polygonPath(pts)
}

private fun segmentPath(index: Int, rect: Rect, t: Float, g: Float, slant: Float): Path {
    val x0 = rect.left
    val x1 = rect.right
    val y0 = rect.top
    val y1 = rect.bottom
    val ym = (y0 + y1) * 0.5f
    val ht = t * 0.5f

    val raw = when (index) {
        0 -> listOf(
            Offset(x0 + g, y0),
            Offset(x1 - g, y0),
            Offset(x1 - t - g * 0.35f, y0 + t),
            Offset(x0 + t + g * 0.35f, y0 + t),
        )
        1 -> listOf(
            Offset(x1, y0 + g),
            Offset(x1, ym - g * 0.9f),
            Offset(x1 - ht, ym - g * 0.25f),
            Offset(x1 - t, ym - ht - g * 0.5f),
            Offset(x1 - t, y0 + t + g * 0.4f),
        )
        2 -> listOf(
            Offset(x1 - ht, ym + g * 0.25f),
            Offset(x1, ym + g * 0.9f),
            Offset(x1, y1 - g),
            Offset(x1 - t, y1 - t - g * 0.4f),
            Offset(x1 - t, ym + ht + g * 0.5f),
        )
        3 -> listOf(
            Offset(x0 + t + g * 0.35f, y1 - t),
            Offset(x1 - t - g * 0.35f, y1 - t),
            Offset(x1 - g, y1),
            Offset(x0 + g, y1),
        )
        4 -> listOf(
            Offset(x0 + ht, ym + g * 0.25f),
            Offset(x0 + t, ym + ht + g * 0.5f),
            Offset(x0 + t, y1 - t - g * 0.4f),
            Offset(x0, y1 - g),
            Offset(x0, ym + g * 0.9f),
        )
        5 -> listOf(
            Offset(x0, y0 + g),
            Offset(x0 + t, y0 + t + g * 0.4f),
            Offset(x0 + t, ym - ht - g * 0.5f),
            Offset(x0 + ht, ym - g * 0.25f),
            Offset(x0, ym - g * 0.9f),
        )
        else -> listOf(
            Offset(x0 + ht + g * 0.55f, ym),
            Offset(x0 + t + g * 0.45f, ym - ht),
            Offset(x1 - t - g * 0.45f, ym - ht),
            Offset(x1 - ht - g * 0.55f, ym),
            Offset(x1 - t - g * 0.45f, ym + ht),
            Offset(x0 + t + g * 0.45f, ym + ht),
        )
    }
    return polygonPath(raw.map { skewPoint(it, ym, slant) })
}

// MARK: - 3D Sculpted Rectangular Fader Cap (Shared by Faders & Live Spectrum Analyzer)

fun computeThumbHeightDp(trackHeightDp: Float): Float =
    min(42f, max(22f, trackHeightDp * 0.135f))

fun computeThumbWidthDp(columnWidthDp: Float): Float =
    min(30f, max(14f, columnWidthDp * 0.78f))

@Composable
fun BraunFaderCap(
    width: Dp,
    height: Dp,
    isBandOff: Boolean,
    isActive: Boolean = false,
    scale: Float = 1.0f,
    modifier: Modifier = Modifier,
) {
    val palette = LocalBraunColors.current
    val corner = min(4.2f, width.value * 0.2f).dp
    val shape = RoundedCornerShape(corner)
    val bevelStop = 0.22f
    val capScale by animateFloatAsState(
        targetValue = if (isActive) 1.04f else 1.0f,
        animationSpec = tween(durationMillis = 80),
        label = "capScale",
    )

    Box(
        modifier = modifier
            .size(width = width, height = height)
            .scale(capScale)
            .braunDropShadow(
                color = palette.controlShadow,
                blurRadius = ((if (isActive) 6.5f else 5.5f) * scale).dp,
                offsetX = (2.0f * scale).dp,
                offsetY = ((if (isActive) 6.4f else 5.6f) * scale).dp,
                cornerRadius = corner,
            )
            .braunDropShadow(
                color = palette.controlContact,
                blurRadius = (1.5f * scale).dp,
                offsetX = (0.5f * scale).dp,
                offsetY = (2.0f * scale).dp,
                cornerRadius = corner,
            )
            .clip(shape)
            .background(
                Brush.verticalGradient(
                    0.0f to palette.thumbCrown,
                    bevelStop to palette.thumbTop,
                    0.50f to palette.thumbMid,
                    (1.0f - bevelStop) to palette.thumbTop.copy(alpha = 0.95f),
                    1.0f to palette.thumbBottom,
                ),
            )
            .border(
                width = if (isActive) 1.15.dp else 0.85.dp,
                brush = Brush.linearGradient(
                    listOf(
                        if (isActive) palette.orangeBright.copy(alpha = 0.85f) else Color.White.copy(alpha = 0.24f),
                        Color.Black.copy(alpha = 0.55f),
                    ),
                ),
                shape = shape,
            ),
        contentAlignment = Alignment.Center,
    ) {
        // Upper and lower facet bevel ridges
        Box(
            modifier = Modifier
                .fillMaxSize()
                .drawBehind {
                    val topY = max(1f, size.height * bevelStop)
                    val botY = size.height - max(1f, size.height * bevelStop)
                    drawRect(
                        color = Color.White.copy(alpha = 0.18f),
                        topLeft = Offset(0f, topY),
                        size = Size(size.width, 0.8.dp.toPx()),
                    )
                    drawRect(
                        color = Color.Black.copy(alpha = 0.45f),
                        topLeft = Offset(0f, botY),
                        size = Size(size.width, 0.9.dp.toPx()),
                    )
                },
        )

        // Bright Braun-orange center notch stripe (dimmed when pulled to exact OFF)
        val stripeW = max(6f, width.value - 2.5f).dp
        val stripeH = max(2.0f, 2.2f * scale).dp
        Box(
            modifier = Modifier
                .size(width = stripeW, height = stripeH)
                .clip(CircleShape)
                .background(if (isBandOff) palette.orange.copy(alpha = 0.38f) else palette.orange),
        ) {
            if (!isBandOff) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(0.6.dp)
                        .align(Alignment.TopCenter)
                        .background(Color.White.copy(alpha = 0.25f)),
                )
            }
        }
    }
}

// MARK: - 3D Tactile Vertical Fader

@Composable
fun BraunFader(
    gain: Float,
    label: String,
    onGainChange: (Float) -> Unit,
    scale: Float = 1.0f,
    modifier: Modifier = Modifier,
) {
    val palette = LocalBraunColors.current
    val haptic = LocalHapticFeedback.current
    val currentOnGainChange by rememberUpdatedState(onGainChange)
    var wasInZeroDetent by remember { mutableStateOf(false) }
    var wasMuted by remember { mutableStateOf(false) }
    var isDragging by remember { mutableStateOf(false) }

    Column(
        modifier = modifier
            .semantics {
                contentDescription = "$label Hz band"
                stateDescription = if (gain <= BrownBandCurve.MUTE_THRESHOLD_DB) {
                    "Off, silent"
                } else {
                    String.format(Locale.US, "%+.1f dB", gain)
                }
            },
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy((7f * scale).dp),
    ) {
        BoxWithConstraints(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth(),
        ) {
            val density = LocalDensity.current
            val widthDp = maxWidth.value
            val heightDp = maxHeight.value
            val thumbHDp = computeThumbHeightDp(heightDp)
            val thumbWDp = computeThumbWidthDp(widthDp)
            val trackWDp = min(6.5f, max(4.0f, widthDp * 0.19f))
            val travelDp = max(1f, heightDp - thumbHDp)

            val norm = ((gain - BrownBandCurve.MIN_GAIN_DB) /
                (BrownBandCurve.MAX_GAIN_DB - BrownBandCurve.MIN_GAIN_DB)).coerceIn(0f, 1f)
            val thumbTopDp = (1f - norm) * travelDp
            val isBandOff = gain <= BrownBandCurve.MUTE_THRESHOLD_DB

            val thumbHPx = with(density) { thumbHDp.dp.toPx() }
            val travelPx = with(density) { travelDp.dp.toPx() }.coerceAtLeast(1f)

            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .pointerInput(thumbHPx, travelPx) {
                        awaitEachGesture {
                            val down = awaitFirstDown(requireUnconsumed = false)
                            isDragging = true

                            fun handleY(yPx: Float) {
                                val rawNorm = 1f - ((yPx - thumbHPx * 0.5f) / travelPx)
                                val clampedNorm = rawNorm.coerceIn(0f, 1f)
                                var mapped = BrownBandCurve.MIN_GAIN_DB +
                                    clampedNorm * (BrownBandCurve.MAX_GAIN_DB - BrownBandCurve.MIN_GAIN_DB)

                                if (mapped <= -11.65f) {
                                    mapped = BrownBandCurve.MIN_GAIN_DB
                                    if (!wasMuted) {
                                        wasMuted = true
                                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                    }
                                } else {
                                    wasMuted = false
                                }

                                if (abs(mapped) < 0.42f) {
                                    mapped = 0f
                                    if (!wasInZeroDetent) {
                                        wasInZeroDetent = true
                                        haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                    }
                                } else {
                                    wasInZeroDetent = false
                                }
                                currentOnGainChange(mapped)
                            }

                            handleY(down.position.y)
                            down.consume()

                            while (true) {
                                val event = awaitPointerEvent()
                                val change = event.changes.firstOrNull() ?: break
                                if (!change.pressed) break
                                handleY(change.position.y)
                                change.consume()
                            }
                            isDragging = false
                        }
                    },
            ) {
                // Horizontal dashed silkscreen ticks flanking the vertical slot
                Canvas(modifier = Modifier.fillMaxSize()) {
                    val tickCount = 9 // +12, +9, +6, +3, 0, -3, -6, -9, OFF
                    val topY = thumbHPx * 0.5f
                    val usable = max(1f, size.height - thumbHPx)
                    val centerX = size.width * 0.5f
                    val halfSpan = min(18.dp.toPx(), size.width * 0.48f)
                    val inner = trackWDp.dp.toPx() * 0.5f + 2.2.dp.toPx()
                    if (halfSpan <= inner + 1.2.dp.toPx()) return@Canvas

                    for (idx in 0 until tickCount) {
                        val frac = idx.toFloat() / (tickCount - 1).toFloat()
                        val y = topY + frac * usable
                        val isMajor = idx % 2 == 0
                        val isZero = idx == tickCount / 2
                        val outer = if (isMajor) halfSpan else max(inner + 1.2.dp.toPx(), halfSpan * 0.76f)
                        val strokeW = (if (isZero) 1.35f else if (isMajor) 1.05f else 0.75f) * scale * density.density
                        val color = if (isZero) {
                            palette.charcoal.copy(alpha = 0.68f)
                        } else {
                            palette.mutedLabel.copy(alpha = if (isMajor) 0.52f else 0.28f)
                        }
                        drawLine(color, Offset(centerX - outer, y), Offset(centerX - inner, y), strokeWidth = strokeW)
                        drawLine(color, Offset(centerX + inner, y), Offset(centerX + outer, y), strokeWidth = strokeW)
                    }
                }

                // Milled recessed vertical slot groove
                val slotHeight = max(12f, heightDp - thumbHDp * 0.28f).dp
                val slotCorner = (trackWDp * 0.5f).dp
                Box(
                    modifier = Modifier
                        .align(Alignment.Center)
                        .size(width = trackWDp.dp, height = slotHeight)
                        .clip(CircleShape)
                        .background(palette.trackSlot)
                        .braunInnerShadow(
                            color = Color.Black.copy(alpha = 0.85f),
                            blurRadius = 1.5.dp,
                            offsetX = 0.8.dp,
                            offsetY = 1.2.dp,
                            cornerRadius = slotCorner,
                        )
                        .border(
                            width = 0.75.dp,
                            brush = Brush.linearGradient(
                                listOf(Color.Black.copy(alpha = 0.45f), palette.wellRimLight.copy(alpha = 0.7f)),
                            ),
                            shape = CircleShape,
                        ),
                )

                // Sculpted 3D rectangular fader cap
                BraunFaderCap(
                    width = thumbWDp.dp,
                    height = thumbHDp.dp,
                    isBandOff = isBandOff,
                    isActive = isDragging,
                    scale = scale,
                    modifier = Modifier
                        .align(Alignment.TopCenter)
                        .offset(y = thumbTopDp.dp),
                )
            }
        }

        Text(
            text = label,
            style = TextStyle(
                fontSize = (8.8f * scale).sp,
                fontWeight = FontWeight.SemiBold,
                fontFeatureSettings = "tnum",
                color = palette.mutedLabel,
            ),
            maxLines = 1,
            softWrap = false,
            overflow = TextOverflow.Clip,
            modifier = Modifier.height((11f * scale).dp),
        )
    }
}

// MARK: - Live Frequency-Aligned Spectrum Analyzer (Rectangular Fader Caps, NO "FFT LIVE")

@Composable
fun BraunSpectrumAnalyzer(
    bandGains: List<Float>,
    bandLabels: List<String>,
    spectrumLevels: List<Float>,
    onSetGain: (Float, Int) -> Unit,
    columnSpacing: Dp = 1.5.dp,
    scale: Float = 1.0f,
    modifier: Modifier = Modifier,
) {
    val palette = LocalBraunColors.current
    val haptic = LocalHapticFeedback.current
    val currentGains by rememberUpdatedState(bandGains)
    val currentOnSetGain by rememberUpdatedState(onSetGain)

    val count = max(1, bandLabels.size)
    var activeBandIndex by remember { mutableStateOf<Int?>(null) }

    Column(
        modifier = modifier.semantics {
            contentDescription = "Live spectrum analyzer and 12-band equalizer"
        },
        verticalArrangement = Arrangement.spacedBy((7f * scale).dp),
    ) {
        BoxWithConstraints(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth(),
        ) {
            val density = LocalDensity.current
            val widthDp = maxWidth.value
            val heightDp = maxHeight.value
            val spacingDp = columnSpacing.value
            val thumbHDp = computeThumbHeightDp(heightDp)
            val travelDp = max(1f, heightDp - thumbHDp)
            val colWDp = max(1f, (widthDp - (count - 1) * spacingDp) / count)
            val thumbWDp = computeThumbWidthDp(colWDp)
            val screenRadius = (7f * scale).dp
            val screenShape = RoundedCornerShape(screenRadius)

            val thumbHPx = with(density) { thumbHDp.dp.toPx() }
            val travelPx = with(density) { travelDp.dp.toPx() }.coerceAtLeast(1f)
            val colWPx = with(density) { colWDp.dp.toPx() }
            val spacingPx = with(density) { spacingDp.dp.toPx() }

            fun centerXDp(idx: Int): Float = idx * (colWDp + spacingDp) + colWDp * 0.5f
            fun handleTopDp(idx: Int): Float {
                val g = bandGains.getOrElse(idx) { 0f }
                val norm = ((g - BrownBandCurve.MIN_GAIN_DB) /
                    (BrownBandCurve.MAX_GAIN_DB - BrownBandCurve.MIN_GAIN_DB)).coerceIn(0f, 1f)
                return (1f - norm) * travelDp
            }

            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .pointerInput(count, colWPx, spacingPx, thumbHPx, travelPx) {
                        awaitEachGesture {
                            val down = awaitFirstDown(requireUnconsumed = false)
                            val startX = down.position.x
                            val startIdx = bandIndexForX(startX, count, colWPx, spacingPx)
                            var lockedBand = startIdx
                            var lastPaintedBand = startIdx
                            var isPaintMode = false
                            var zeroDetentBand: Int? = null
                            var mutedDetentBand: Int? = null

                            fun mappedGain(yPx: Float, band: Int): Float {
                                val rawNorm = 1f - ((yPx - thumbHPx * 0.5f) / travelPx)
                                val clamped = rawNorm.coerceIn(0f, 1f)
                                var mapped = BrownBandCurve.MIN_GAIN_DB +
                                    clamped * (BrownBandCurve.MAX_GAIN_DB - BrownBandCurve.MIN_GAIN_DB)

                                if (mapped <= -11.65f) {
                                    mapped = BrownBandCurve.MIN_GAIN_DB
                                    if (mutedDetentBand != band) {
                                        mutedDetentBand = band
                                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                    }
                                } else if (mutedDetentBand == band) {
                                    mutedDetentBand = null
                                }

                                if (!isPaintMode && abs(mapped) < 0.42f) {
                                    mapped = 0f
                                    if (zeroDetentBand != band) {
                                        zeroDetentBand = band
                                        haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                    }
                                } else if (zeroDetentBand == band) {
                                    zeroDetentBand = null
                                }
                                return mapped
                            }

                            fun applyPointer(pos: Offset) {
                                if (!isPaintMode && abs(pos.x - startX) > colWPx * 0.58f) {
                                    isPaintMode = true
                                }
                                val targetIdx = if (isPaintMode) {
                                    bandIndexForX(pos.x, count, colWPx, spacingPx)
                                } else {
                                    lockedBand
                                }
                                val mapped = mappedGain(pos.y, targetIdx)

                                if (isPaintMode && abs(targetIdx - lastPaintedBand) > 1) {
                                    val prevGain = currentGains.getOrElse(lastPaintedBand) { mapped }
                                    val step = if (targetIdx > lastPaintedBand) 1 else -1
                                    val dist = abs(targetIdx - lastPaintedBand)
                                    var cur = lastPaintedBand + step
                                    var k = 1
                                    while (cur != targetIdx) {
                                        val t = k.toFloat() / dist.toFloat()
                                        currentOnSetGain(prevGain + (mapped - prevGain) * t, cur)
                                        cur += step
                                        k++
                                    }
                                }

                                currentOnSetGain(mapped, targetIdx)
                                activeBandIndex = targetIdx
                                lastPaintedBand = targetIdx
                            }

                            applyPointer(down.position)
                            down.consume()

                            while (true) {
                                val event = awaitPointerEvent()
                                val change = event.changes.firstOrNull() ?: break
                                if (!change.pressed) break
                                applyPointer(change.position)
                                change.consume()
                            }

                            activeBandIndex = null
                        }
                    },
            ) {
                // Recessed LCD glass well
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .clip(screenShape)
                        .background(
                            Brush.linearGradient(
                                listOf(palette.lcdTop, palette.lcdMid, palette.lcdBottom),
                            ),
                        )
                        .braunInnerShadow(
                            color = palette.innerShadow,
                            blurRadius = (4.5f * scale).dp,
                            offsetX = (1.2f * scale).dp,
                            offsetY = (2.8f * scale).dp,
                            cornerRadius = screenRadius,
                        )
                        .braunInnerShadow(
                            color = Color.Black.copy(alpha = if (palette.isDark) 0.55f else 0.14f),
                            blurRadius = (1.4f * scale).dp,
                            offsetX = 0.dp,
                            offsetY = (0.9f * scale).dp,
                            cornerRadius = screenRadius,
                        ),
                ) {
                    Canvas(modifier = Modifier.fillMaxSize()) {
                        val ink = palette.lcdSegmentOn
                        val topY = thumbHPx * 0.5f
                        val bottomY = topY + travelPx
                        val pad4 = 4.dp.toPx()

                        // Horizontal dashed gridlines aligned with +12, +6, 0, -6, OFF
                        val dashH = PathEffect.dashPathEffect(floatArrayOf(3.dp.toPx() * scale, 3.dp.toPx() * scale))
                        for (idx in 0 until 5) {
                            val frac = idx / 4f
                            val y = topY + frac * travelPx
                            val isZero = idx == 2
                            drawLine(
                                color = ink.copy(alpha = if (isZero) 0.28f else 0.14f),
                                start = Offset(pad4, y),
                                end = Offset(size.width - pad4, y),
                                strokeWidth = (if (isZero) 1.0f else 0.75f).dp.toPx() * scale,
                                pathEffect = if (isZero) null else dashH,
                            )
                        }

                        // Vertical frequency guide lines directly above each Hz label
                        val dashV = PathEffect.dashPathEffect(floatArrayOf(2.dp.toPx() * scale, 3.dp.toPx() * scale))
                        for (i in 0 until count) {
                            val x = i * (colWPx + spacingPx) + colWPx * 0.5f
                            val isFocused = activeBandIndex == i
                            drawLine(
                                color = if (isFocused) palette.orange.copy(alpha = 0.45f) else ink.copy(alpha = 0.11f),
                                start = Offset(x, pad4),
                                end = Offset(x, size.height - pad4),
                                strokeWidth = (if (isFocused) 1.1f else 0.65f).dp.toPx() * scale,
                                pathEffect = if (isFocused) null else dashV,
                            )
                        }

                        // Live real-time FFT spectrum polygon + crisp top trace
                        if (spectrumLevels.size >= 2) {
                            val denom = (spectrumLevels.size - 1).toFloat()
                            val specPts = List(spectrumLevels.size) { i ->
                                val u = i / denom
                                val x = u * size.width
                                val lvl = spectrumLevels[i].coerceIn(0f, 1f)
                                val y = bottomY - lvl * travelPx
                                Offset(x, y)
                            }
                            val tracePath = smoothCurvePath(specPts)
                            val fillPath = Path().apply {
                                addPath(tracePath)
                                lineTo(size.width, bottomY)
                                lineTo(0f, bottomY)
                                close()
                            }

                            val fillColors = if (palette.isDark) {
                                listOf(
                                    Color(0x5CB8E0BE),
                                    Color(0x248EC498),
                                    Color(0x056AA375),
                                )
                            } else {
                                listOf(
                                    Color(0x571C201B),
                                    Color(0x241C201B),
                                    Color(0x081C201B),
                                )
                            }
                            drawPath(
                                path = fillPath,
                                brush = Brush.verticalGradient(
                                    colors = fillColors,
                                    startY = topY,
                                    endY = bottomY,
                                ),
                            )

                            val traceColor = if (palette.isDark) Color(0xEBDCF0DC) else Color(0xD61C201B)
                            if (palette.isDark) {
                                drawPath(
                                    path = tracePath,
                                    color = Color(0x4795E09D),
                                    style = Stroke(
                                        width = 4.0.dp.toPx() * scale,
                                        cap = StrokeCap.Round,
                                        join = StrokeJoin.Round,
                                    ),
                                )
                            }
                            drawPath(
                                path = tracePath,
                                color = traceColor,
                                style = Stroke(
                                    width = 1.65.dp.toPx() * scale,
                                    cap = StrokeCap.Round,
                                    join = StrokeJoin.Round,
                                ),
                            )
                        }

                        // Target EQ envelope monotone cubic spline through all 12 handle centers
                        val handlePts = List(count) { i ->
                            val x = i * (colWPx + spacingPx) + colWPx * 0.5f
                            val g = bandGains.getOrElse(i) { 0f }
                            val norm = ((g - BrownBandCurve.MIN_GAIN_DB) /
                                (BrownBandCurve.MAX_GAIN_DB - BrownBandCurve.MIN_GAIN_DB)).coerceIn(0f, 1f)
                            val y = topY + (1f - norm) * travelPx
                            Offset(x, y)
                        }
                        val eqPath = monotoneCurvePath(handlePts)
                        drawPath(
                            path = eqPath,
                            color = Color.Black.copy(alpha = if (palette.isDark) 0.50f else 0.16f),
                            style = Stroke(
                                width = 2.2.dp.toPx() * scale,
                                cap = StrokeCap.Round,
                                join = StrokeJoin.Round,
                            ),
                        )
                        drawPath(
                            path = eqPath,
                            color = palette.orange.copy(alpha = 0.86f),
                            style = Stroke(
                                width = 1.6.dp.toPx() * scale,
                                cap = StrokeCap.Round,
                                join = StrokeJoin.Round,
                            ),
                        )
                    }
                }

                // Outer recessed bevel rim
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .border(
                            width = 1.15.dp,
                            brush = Brush.linearGradient(
                                listOf(palette.lcdBorder, palette.lcdBorder.copy(alpha = 0.72f), palette.wellRimLight),
                            ),
                            shape = screenShape,
                        ),
                )

                // Drag-only active band readout (no idle "FFT LIVE" text)
                val focused = activeBandIndex
                if (focused != null && focused in bandGains.indices && focused in bandLabels.indices) {
                    val g = bandGains[focused]
                    val valStr = if (g <= BrownBandCurve.MUTE_THRESHOLD_DB) {
                        "OFF"
                    } else {
                        String.format(Locale.US, "%+.1f dB", g)
                    }
                    Text(
                        text = "${bandLabels[focused]} Hz · $valStr",
                        style = TextStyle(
                            fontSize = (7.0f * scale).sp,
                            fontWeight = FontWeight.Bold,
                            fontFeatureSettings = "tnum",
                            color = palette.lcdSegmentOn.copy(alpha = 0.78f),
                        ),
                        modifier = Modifier
                            .align(Alignment.TopStart)
                            .padding(start = (7f * scale).dp, top = (4f * scale).dp),
                    )
                }

                // Exact same 12 rectangular 3D fader caps positioned cleanly over each frequency column
                for (index in 0 until count) {
                    val g = bandGains.getOrElse(index) { 0f }
                    val isOff = g <= BrownBandCurve.MUTE_THRESHOLD_DB
                    val isActive = activeBandIndex == index
                    val xOffsetDp = centerXDp(index) - thumbWDp * 0.5f
                    val yOffsetDp = handleTopDp(index)

                    BraunFaderCap(
                        width = thumbWDp.dp,
                        height = thumbHDp.dp,
                        isBandOff = isOff,
                        isActive = isActive,
                        scale = scale,
                        modifier = Modifier
                            .align(Alignment.TopStart)
                            .offset {
                                IntOffset(
                                    x = (xOffsetDp * density.density).roundToInt(),
                                    y = (yOffsetDp * density.density).roundToInt(),
                                )
                            },
                    )
                }
            }
        }

        // Bottom frequency labels pinned to exact fader column centers
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(columnSpacing),
        ) {
            for (index in 0 until count) {
                Text(
                    text = bandLabels[index],
                    style = TextStyle(
                        fontSize = (8.8f * scale).sp,
                        fontWeight = FontWeight.SemiBold,
                        fontFeatureSettings = "tnum",
                        color = if (activeBandIndex == index) palette.orange else palette.mutedLabel,
                        textAlign = TextAlign.Center,
                    ),
                    maxLines = 1,
                    softWrap = false,
                    overflow = TextOverflow.Clip,
                    modifier = Modifier
                        .weight(1f)
                        .height((11f * scale).dp),
                )
            }
        }
    }
}

private fun bandIndexForX(x: Float, count: Int, colW: Float, spacing: Float): Int {
    val stride = max(1f, colW + spacing)
    val raw = floor((x + spacing * 0.5f) / stride).toInt()
    return raw.coerceIn(0, count - 1)
}

private fun monotoneCurvePath(pts: List<Offset>): Path {
    val path = Path()
    val n = pts.size
    if (n == 0) return path
    path.moveTo(pts[0].x, pts[0].y)
    if (n == 1) return path
    if (n == 2) {
        path.lineTo(pts[1].x, pts[1].y)
        return path
    }

    val dx = FloatArray(n - 1)
    val slope = FloatArray(n - 1)
    for (i in 0 until n - 1) {
        dx[i] = max(0.001f, pts[i + 1].x - pts[i].x)
        slope[i] = (pts[i + 1].y - pts[i].y) / dx[i]
    }

    val m = FloatArray(n)
    m[0] = slope[0]
    m[n - 1] = slope[n - 2]
    for (i in 1 until n - 1) {
        m[i] = if (slope[i - 1] * slope[i] <= 0f) 0f else (slope[i - 1] + slope[i]) * 0.5f
    }

    for (i in 0 until n - 1) {
        if (abs(slope[i]) < 1e-6f) {
            m[i] = 0f
            m[i + 1] = 0f
        } else {
            val a = m[i] / slope[i]
            val b = m[i + 1] / slope[i]
            val sumSq = a * a + b * b
            if (sumSq > 9f) {
                val tau = 3f / sqrt(sumSq)
                m[i] = tau * a * slope[i]
                m[i + 1] = tau * b * slope[i]
            }
        }
    }

    for (i in 0 until n - 1) {
        val h = dx[i] / 3f
        path.cubicTo(
            pts[i].x + h,
            pts[i].y + m[i] * h,
            pts[i + 1].x - h,
            pts[i + 1].y - m[i + 1] * h,
            pts[i + 1].x,
            pts[i + 1].y,
        )
    }
    return path
}

private fun smoothCurvePath(pts: List<Offset>): Path {
    val path = Path()
    if (pts.isEmpty()) return path
    path.moveTo(pts[0].x, pts[0].y)
    if (pts.size == 1) return path
    if (pts.size == 2) {
        path.lineTo(pts[1].x, pts[1].y)
        return path
    }
    for (i in 1 until pts.size - 1) {
        val midX = (pts[i].x + pts[i + 1].x) * 0.5f
        val midY = (pts[i].y + pts[i + 1].y) * 0.5f
        path.quadraticTo(pts[i].x, pts[i].y, midX, midY)
    }
    val last = pts.last()
    path.quadraticTo(last.x, last.y, last.x, last.y)
    return path
}

// MARK: - Tactile Rotary Knob (With Optional Power-On-Volume Dead-Zone Click)

private const val POWER_OFF_THRESHOLD = 0.04f
private const val POWER_ON_DEAD_ZONE = 0.11f
private const val TAP_MAX_TRAVEL_DP = 6f

@Composable
fun BraunRotaryKnob(
    volume: Float,
    onVolumeChange: (Float) -> Unit,
    showScaleNumbers: Boolean = true,
    label: String = "Volume",
    isPowerSwitch: Boolean = false,
    isPoweredOn: Boolean = true,
    onPowerToggle: (() -> Unit)? = null,
    modifier: Modifier = Modifier,
) {
    val palette = LocalBraunColors.current
    val haptic = LocalHapticFeedback.current
    val currentVolume by rememberUpdatedState(volume)
    val currentPoweredOn by rememberUpdatedState(isPoweredOn)
    val currentOnVolumeChange by rememberUpdatedState(onVolumeChange)
    val currentOnPowerToggle by rememberUpdatedState(onPowerToggle)
    var deadZoneCreep by remember { mutableFloatStateOf(0f) }

    val displayedValue = if (isPowerSwitch) {
        if (isPoweredOn) volume.coerceIn(POWER_OFF_THRESHOLD, 1f) else deadZoneCreep
    } else {
        volume.coerceIn(0f, 1f)
    }

    BoxWithConstraints(
        modifier = modifier
            .semantics {
                contentDescription = label
                stateDescription = if (isPowerSwitch && !isPoweredOn) {
                    "Off"
                } else {
                    "${(displayedValue * 100f).roundToInt()} percent"
                }
            },
        contentAlignment = Alignment.Center,
    ) {
        val density = LocalDensity.current
        val sideDp = min(maxWidth.value, maxHeight.value)
        val renderNumbers = showScaleNumbers && sideDp >= 100f
        val dialDiameterDp = sideDp * (if (renderNumbers) 0.60f else 0.70f)
        val angleDeg = -135f + displayedValue * 270f
        val notchActive = !isPowerSwitch || isPoweredOn

        val sidePx = with(density) { sideDp.dp.toPx() }
        val dialDiameterPx = with(density) { dialDiameterDp.dp.toPx() }
        val tapSlopPx = with(density) { TAP_MAX_TRAVEL_DP.dp.toPx() }

        Box(
            modifier = Modifier
                .fillMaxSize()
                .pointerInput(sidePx, dialDiameterPx, isPowerSwitch) {
                    awaitEachGesture {
                        val down = awaitFirstDown(requireUnconsumed = false)
                        val center = Offset(size.width * 0.5f, size.height * 0.5f)
                        val dx0 = down.position.x - center.x
                        val dy0 = down.position.y - center.y

                        if (isPowerSwitch) {
                            var localPower = currentPoweredOn
                            val startVal = if (localPower) {
                                currentVolume.coerceIn(POWER_OFF_THRESHOLD, 1f)
                            } else {
                                0f
                            }
                            var virtualRaw = startVal
                            var lastTickStep = (startVal * 20f).roundToInt()
                            var preClickTicked = false
                            var maxTravelPx = 0f
                            var didTriggerDragPowerChange = false
                            val useCircular = hypot(dx0, dy0) >= dialDiameterPx * 0.34f
                            var lastAngleDeg = (atan2(dx0.toDouble(), -dy0.toDouble()) * 180.0 / PI).toFloat()

                            fun handlePowerPos(pos: Offset) {
                                val travel = hypot(pos.x - down.position.x, pos.y - down.position.y)
                                if (travel > maxTravelPx) maxTravelPx = travel
                                if (maxTravelPx < tapSlopPx) return

                                if (useCircular) {
                                    val dx = pos.x - center.x
                                    val dy = pos.y - center.y
                                    if (hypot(dx, dy) > 8f * density.density) {
                                        val deg = (atan2(dx.toDouble(), -dy.toDouble()) * 180.0 / PI).toFloat()
                                        var delta = deg - lastAngleDeg
                                        if (delta > 180f) delta -= 360f
                                        if (delta < -180f) delta += 360f
                                        lastAngleDeg = deg
                                        virtualRaw = (virtualRaw + delta / 270f).coerceIn(0f, 1f)
                                    }
                                } else {
                                    val sensitivity = max(110f * density.density, sidePx * 0.90f)
                                    val deltaY = -(pos.y - down.position.y)
                                    val deltaX = (pos.x - down.position.x) * 0.45f
                                    virtualRaw = (startVal + (deltaY + deltaX) / sensitivity).coerceIn(0f, 1f)
                                }

                                if (!localPower) {
                                    if (virtualRaw >= POWER_ON_DEAD_ZONE) {
                                        localPower = true
                                        didTriggerDragPowerChange = true
                                        deadZoneCreep = 0f
                                        preClickTicked = false
                                        haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                        val engaged = max(virtualRaw, POWER_ON_DEAD_ZONE)
                                        lastTickStep = (engaged * 20f).roundToInt()
                                        currentOnVolumeChange(engaged)
                                    } else {
                                        deadZoneCreep = virtualRaw * 0.36f
                                        if (virtualRaw >= 0.055f && !preClickTicked) {
                                            preClickTicked = true
                                            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                        } else if (virtualRaw < 0.03f) {
                                            preClickTicked = false
                                        }
                                    }
                                } else {
                                    if (virtualRaw < POWER_OFF_THRESHOLD) {
                                        localPower = false
                                        didTriggerDragPowerChange = true
                                        deadZoneCreep = 0f
                                        preClickTicked = false
                                        lastTickStep = 0
                                        haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                        currentOnVolumeChange(0f)
                                    } else {
                                        currentOnVolumeChange(virtualRaw)
                                        val tickStep = (virtualRaw * 20f).roundToInt()
                                        if (tickStep != lastTickStep) {
                                            lastTickStep = tickStep
                                            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                        }
                                    }
                                }
                            }

                            down.consume()
                            while (true) {
                                val event = awaitPointerEvent()
                                val change = event.changes.firstOrNull { it.id == down.id } ?: break
                                if (!change.pressed) break
                                handlePowerPos(change.position)
                                change.consume()
                            }
                            deadZoneCreep = 0f
                            if (!didTriggerDragPowerChange && maxTravelPx < tapSlopPx) {
                                haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                val toggle = currentOnPowerToggle
                                if (toggle != null) {
                                    toggle()
                                } else {
                                    currentOnVolumeChange(if (currentPoweredOn) 0f else 0.72f)
                                }
                            }
                        } else {
                            val startVolume = currentVolume
                            var lastTickStep = (startVolume * 20f).roundToInt()
                            val useCircular = hypot(dx0, dy0) >= dialDiameterPx * 0.24f

                            fun handlePos(pos: Offset) {
                                val updated = if (useCircular) {
                                    val dx = pos.x - center.x
                                    val dy = pos.y - center.y
                                    if (hypot(dx, dy) > 8f * density.density) {
                                        val deg = (atan2(dx.toDouble(), -dy.toDouble()) * 180.0 / PI).toFloat()
                                        if (abs(deg) > 150f) {
                                            if (currentVolume < 0.5f) 0f else 1f
                                        } else {
                                            ((deg.coerceIn(-135f, 135f)) + 135f) / 270f
                                        }
                                    } else {
                                        currentVolume
                                    }
                                } else {
                                    val sensitivity = max(115f * density.density, sidePx * 0.9f)
                                    val deltaY = -(pos.y - down.position.y)
                                    val deltaX = (pos.x - down.position.x) * 0.35f
                                    (startVolume + (deltaY + deltaX) / sensitivity).coerceIn(0f, 1f)
                                }
                                currentOnVolumeChange(updated)
                                val tickStep = (updated * 20f).roundToInt()
                                if (tickStep != lastTickStep) {
                                    lastTickStep = tickStep
                                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                }
                            }

                            if (useCircular) {
                                handlePos(down.position)
                            }
                            down.consume()

                            while (true) {
                                val event = awaitPointerEvent()
                                val change = event.changes.firstOrNull() ?: break
                                if (!change.pressed) break
                                handlePos(change.position)
                                change.consume()
                            }
                        }
                    }
                },
            contentAlignment = Alignment.Center,
        ) {
            // Radial precision scale ticks + optional OFF / 1-10 numbers
            Canvas(modifier = Modifier.fillMaxSize()) {
                val c = Offset(size.width * 0.5f, size.height * 0.5f)
                val s = min(size.width, size.height)
                val outerR = s * (if (renderNumbers) 0.395f else 0.475f)
                val innerMinorR = s * (if (renderNumbers) 0.352f else 0.420f)
                val innerMajorR = s * (if (renderNumbers) 0.332f else 0.396f)
                val totalTicks = 40
                val activeThreshold = (displayedValue * totalTicks).roundToInt()
                val tickScale = max(0.85f, sideDp / 128f)

                val textPaint = if (renderNumbers) {
                    android.graphics.Paint(android.graphics.Paint.ANTI_ALIAS_FLAG).apply {
                        textAlign = android.graphics.Paint.Align.CENTER
                        typeface = android.graphics.Typeface.create(
                            android.graphics.Typeface.DEFAULT,
                            android.graphics.Typeface.BOLD,
                        )
                    }
                } else {
                    null
                }

                for (step in 0..totalTicks) {
                    // Leave ticks 1..3 blank in power-switch mode to show the physical click dead zone
                    if (isPowerSwitch && step in 1..3) continue

                    val deg = -135.0 + (step.toDouble() / totalTicks.toDouble()) * 270.0
                    val rad = (deg - 90.0) * PI / 180.0
                    val ux = cos(rad).toFloat()
                    val uy = sin(rad).toFloat()
                    val isMajor = step % 4 == 0
                    val isClickDetent = isPowerSwitch && step == 4
                    val r0 = if (isMajor) innerMajorR else innerMinorR
                    val isActive = notchActive && step <= activeThreshold
                    val color = when {
                        isClickDetent && !isPoweredOn -> palette.orange.copy(alpha = 0.65f)
                        isPowerSwitch && step == 0 && !isPoweredOn -> palette.charcoal.copy(alpha = 0.82f)
                        isActive -> palette.charcoal.copy(alpha = if (isMajor) 0.90f else 0.62f)
                        else -> palette.mutedLabel.copy(alpha = if (isMajor) 0.48f else 0.28f)
                    }
                    drawLine(
                        color = color,
                        start = Offset(c.x + ux * r0, c.y + uy * r0),
                        end = Offset(c.x + ux * outerR, c.y + uy * outerR),
                        strokeWidth = (if (isMajor) 1.35f else 0.8f).dp.toPx() * tickScale,
                        cap = StrokeCap.Round,
                    )

                    if (renderNumbers && isMajor && textPaint != null) {
                        val digit = step / 4
                        val isOffLabel = isPowerSwitch && digit == 0
                        val labelR = s * (if (isOffLabel) 0.468f else 0.456f)
                        textPaint.textSize = if (isOffLabel) {
                            max(6.2f, sideDp * 0.052f).sp.toPx()
                        } else {
                            max(7.5f, sideDp * 0.068f).sp.toPx()
                        }
                        val fm = textPaint.fontMetrics
                        val textVerticalOffset = -(fm.ascent + fm.descent) * 0.5f
                        val lx = c.x + ux * labelR
                        val ly = c.y + uy * labelR + textVerticalOffset
                        textPaint.color = when {
                            isOffLabel && !isPoweredOn -> palette.charcoal.copy(alpha = 0.88f)
                            isActive -> palette.charcoal.copy(alpha = 0.85f)
                            else -> palette.mutedLabel.copy(alpha = 0.68f)
                        }.toArgb()
                        drawContext.canvas.nativeCanvas.drawText(
                            if (isOffLabel) "OFF" else digit.toString(),
                            lx,
                            ly,
                            textPaint,
                        )
                    }
                }
            }

            // Recessed collar seam beneath knob base
            Box(
                modifier = Modifier
                    .size((dialDiameterDp + 2.5f).dp)
                    .border(
                        width = max(1.5f, dialDiameterDp * 0.03f).dp,
                        color = palette.wellRecess.copy(alpha = 0.9f),
                        shape = CircleShape,
                    ),
            )

            // Outer chamfered metallic skirt + overhead-left directional cast shadows
            Box(
                modifier = Modifier
                    .size(dialDiameterDp.dp)
                    .braunDropShadow(
                        color = palette.controlShadow,
                        blurRadius = max(6.5f, sideDp * 0.095f).dp,
                        offsetX = max(2.4f, sideDp * 0.048f).dp,
                        offsetY = max(5.2f, sideDp * 0.088f).dp,
                        isCircle = true,
                    )
                    .braunDropShadow(
                        color = palette.controlContact.copy(alpha = 0.84f),
                        blurRadius = max(2.2f, sideDp * 0.032f).dp,
                        offsetX = max(1.0f, sideDp * 0.018f).dp,
                        offsetY = max(2.2f, sideDp * 0.036f).dp,
                        isCircle = true,
                    )
                    .clip(CircleShape)
                    .background(
                        Brush.linearGradient(
                            listOf(palette.thumbCrown, palette.thumbMid, palette.thumbBottom),
                        ),
                    )
                    .border(
                        width = 1.0.dp,
                        brush = Brush.linearGradient(
                            listOf(Color.White.copy(alpha = 0.28f), Color.Black.copy(alpha = 0.65f)),
                        ),
                        shape = CircleShape,
                    ),
                contentAlignment = Alignment.Center,
            ) {
                // Flat satin top face
                Box(
                    modifier = Modifier
                        .size((dialDiameterDp * 0.90f).dp)
                        .clip(CircleShape)
                        .background(
                            Brush.linearGradient(
                                listOf(
                                    palette.thumbTop,
                                    palette.thumbMid,
                                    palette.thumbBottom.copy(alpha = 0.95f),
                                ),
                            ),
                        )
                        .border(
                            width = 0.75.dp,
                            brush = Brush.linearGradient(
                                listOf(
                                    Color.White.copy(alpha = 0.14f),
                                    Color.Transparent,
                                    Color.Black.copy(alpha = 0.32f),
                                ),
                            ),
                            shape = CircleShape,
                        ),
                )

                // Crisp Braun-orange radial position notch (dims softly when OFF)
                Canvas(modifier = Modifier.fillMaxSize()) {
                    rotate(degrees = angleDeg) {
                        val notchW = max(2.6.dp.toPx(), size.width * 0.044f)
                        val notchH = size.height * 0.25f
                        val centerY = size.height * 0.5f - size.height * 0.285f
                        drawRoundRect(
                            color = if (notchActive) palette.orange else palette.orange.copy(alpha = 0.38f),
                            topLeft = Offset(size.width * 0.5f - notchW * 0.5f, centerY - notchH * 0.5f),
                            size = Size(notchW, notchH),
                            cornerRadius = CornerRadius(notchW * 0.5f, notchW * 0.5f),
                        )
                    }
                }
            }
        }
    }
}

// MARK: - Micro-Perforated Speaker Grille (Tappable Spectrum Toggle)

@Composable
fun BraunSpeakerGrille(
    isActive: Boolean,
    onClick: () -> Unit,
    activeDescription: String = "Spectrum analyzer view",
    inactiveDescription: String = "Fader view",
    modifier: Modifier = Modifier,
) {
    val palette = LocalBraunColors.current
    val interactionSource = remember { MutableInteractionSource() }
    val isPressed by interactionSource.collectIsPressedAsState()
    val pressScale by animateFloatAsState(
        targetValue = if (isPressed) 0.985f else 1.0f,
        animationSpec = tween(durationMillis = 80),
        label = "grillePress",
    )
    val radius = 5.5.dp
    val shape = RoundedCornerShape(radius)

    Box(
        modifier = modifier
            .scale(pressScale)
            .clip(shape)
            .background(palette.grilleBg)
            .braunInnerShadow(
                color = palette.innerShadow.copy(alpha = 0.85f),
                blurRadius = 2.6.dp,
                offsetX = 0.6.dp,
                offsetY = 1.5.dp,
                cornerRadius = radius,
            )
            .background(
                if (isActive) {
                    palette.orange.copy(alpha = if (palette.isDark) 0.16f else 0.11f)
                } else {
                    Color.Transparent
                },
            )
            .border(
                width = if (isActive) 1.15.dp else 0.85.dp,
                brush = if (isActive) {
                    Brush.verticalGradient(listOf(palette.orange.copy(alpha = 0.85f), palette.orange.copy(alpha = 0.55f)))
                } else {
                    Brush.verticalGradient(listOf(palette.border, palette.wellRimLight))
                },
                shape = shape,
            )
            .clickable(
                interactionSource = interactionSource,
                indication = null,
                onClick = onClick,
            )
            .semantics {
                contentDescription = "Speaker grille"
                stateDescription = if (isActive) activeDescription else inactiveDescription
                role = Role.Button
            }
            .padding(horizontal = 5.dp, vertical = 2.5.dp),
    ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val dotR = 1.9.dp.toPx() * 0.5f
            val spacingX = 4.1.dp.toPx()
            val spacingY = 3.9.dp.toPx()
            val cols = max(1, ((size.width - 6.dp.toPx()) / spacingX).toInt())
            val rows = ((size.height - 2.dp.toPx()) / spacingY).toInt().coerceIn(3, 5)

            val gridW = (cols - 1) * spacingX + dotR * 2f
            val gridH = (rows - 1) * spacingY + dotR * 2f
            val originX = (size.width - gridW) * 0.5f + dotR
            val originY = (size.height - gridH) * 0.5f + dotR
            val hiShift = 0.55.dp.toPx()

            for (row in 0 until rows) {
                for (col in 0 until cols) {
                    val x = originX + col * spacingX
                    val y = originY + row * spacingY
                    drawCircle(color = palette.grilleHighlight, radius = dotR, center = Offset(x, y + hiShift))
                    drawCircle(color = palette.grilleHole, radius = dotR, center = Offset(x, y))
                }
            }
        }
    }
}
