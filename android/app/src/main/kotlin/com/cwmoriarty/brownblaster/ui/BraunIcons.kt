package com.cwmoriarty.brownblaster.ui

import androidx.compose.foundation.Canvas
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathOperation
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Fill
import androidx.compose.ui.graphics.drawscope.Stroke
import com.cwmoriarty.brownblaster.audio.AppThemeMode
import com.cwmoriarty.brownblaster.audio.KerfWaveFamily
import com.cwmoriarty.brownblaster.audio.OutputRouteKind
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

@Composable
fun BraunPowerGlyph(
    color: Color,
    modifier: Modifier = Modifier,
) {
    Canvas(modifier = modifier) {
        val side = minOf(size.width, size.height)
        val stroke = side * 0.135f
        val r = (side - stroke) * 0.44f
        val cx = size.width * 0.5f
        val cy = size.height * 0.54f
        drawArc(
            color = color,
            startAngle = -52f,
            sweepAngle = 284f,
            useCenter = false,
            topLeft = Offset(cx - r, cy - r),
            size = Size(r * 2f, r * 2f),
            style = Stroke(width = stroke, cap = StrokeCap.Round),
        )
        drawLine(
            color = color,
            start = Offset(cx, cy - r * 1.15f),
            end = Offset(cx, cy - r * 0.10f),
            strokeWidth = stroke,
            cap = StrokeCap.Round,
        )
    }
}

@Composable
fun BraunThemeModeGlyph(
    mode: AppThemeMode,
    color: Color,
    modifier: Modifier = Modifier,
) {
    Canvas(modifier = modifier) {
        val side = minOf(size.width, size.height)
        val cx = size.width * 0.5f
        val cy = size.height * 0.5f
        when (mode) {
            AppThemeMode.SYSTEM -> {
                // circle.lefthalf.filled
                val stroke = side * 0.11f
                val r = (side - stroke) * 0.44f
                drawCircle(
                    color = color,
                    radius = r,
                    center = Offset(cx, cy),
                    style = Stroke(width = stroke),
                )
                drawArc(
                    color = color,
                    startAngle = 90f,
                    sweepAngle = 180f,
                    useCenter = true,
                    topLeft = Offset(cx - r, cy - r),
                    size = Size(r * 2f, r * 2f),
                    style = Fill,
                )
            }
            AppThemeMode.LIGHT -> {
                // sun.max.fill
                val coreR = side * 0.24f
                val innerRay = side * 0.34f
                val outerRay = side * 0.46f
                val stroke = side * 0.10f
                drawCircle(color = color, radius = coreR, center = Offset(cx, cy))
                for (i in 0 until 8) {
                    val rad = (i * 45.0) * PI / 180.0
                    val ux = cos(rad).toFloat()
                    val uy = sin(rad).toFloat()
                    drawLine(
                        color = color,
                        start = Offset(cx + ux * innerRay, cy + uy * innerRay),
                        end = Offset(cx + ux * outerRay, cy + uy * outerRay),
                        strokeWidth = stroke,
                        cap = StrokeCap.Round,
                    )
                }
            }
            AppThemeMode.DARK -> {
                // moon.fill (exact boolean difference of two circles for crisp crescent)
                val r = side * 0.43f
                val outer = Path().apply {
                    addOval(Rect(cx - r, cy - r, cx + r, cy + r))
                }
                val ix = cx + r * 0.48f
                val iy = cy - r * 0.34f
                val ir = r * 0.86f
                val inner = Path().apply {
                    addOval(Rect(ix - ir, iy - ir, ix + ir, iy + ir))
                }
                val moon = Path.combine(PathOperation.Difference, outer, inner)
                drawPath(path = moon, color = color)
            }
        }
    }
}

@Composable
fun BraunResetGlyph(
    color: Color,
    modifier: Modifier = Modifier,
) {
    Canvas(modifier = modifier) {
        val side = minOf(size.width, size.height)
        val stroke = side * 0.15f
        val r = (side - stroke) * 0.38f
        val cx = size.width * 0.52f
        val cy = size.height * 0.54f
        drawArc(
            color = color,
            startAngle = -140f,
            sweepAngle = 290f,
            useCenter = false,
            topLeft = Offset(cx - r, cy - r),
            size = Size(r * 2f, r * 2f),
            style = Stroke(width = stroke, cap = StrokeCap.Round),
        )
        // Crisp counterclockwise arrowhead at top-left (~ -140 deg)
        val rad = -140.0 * PI / 180.0
        val tipX = cx + cos(rad).toFloat() * r
        val tipY = cy + sin(rad).toFloat() * r
        val arm = side * 0.23f
        val arrow = Path().apply {
            moveTo(tipX - arm * 0.22f, tipY - arm * 0.85f)
            lineTo(tipX - arm * 0.15f, tipY + arm * 0.10f)
            lineTo(tipX + arm * 0.85f, tipY + arm * 0.10f)
        }
        drawPath(
            path = arrow,
            color = color,
            style = Stroke(width = stroke, cap = StrokeCap.Round, join = StrokeJoin.Round),
        )
    }
}

@Composable
fun BraunOutputRouteGlyph(
    kind: OutputRouteKind,
    isTablet: Boolean,
    color: Color,
    modifier: Modifier = Modifier,
) {
    Canvas(modifier = modifier) {
        val side = minOf(size.width, size.height)
        val cx = size.width * 0.5f
        val cy = size.height * 0.5f
        val stroke = maxOf(1.2f, side * 0.095f)

        when (kind) {
            OutputRouteKind.PHONE -> {
                val w = if (isTablet) side * 0.72f else side * 0.52f
                val h = side * 0.84f
                val left = cx - w * 0.5f
                val top = cy - h * 0.5f
                drawRoundRect(
                    color = color,
                    topLeft = Offset(left, top),
                    size = Size(w, h),
                    cornerRadius = CornerRadius(side * 0.12f, side * 0.12f),
                    style = Stroke(width = stroke),
                )
                // Home indicator / earpiece bar
                val barW = w * 0.36f
                drawLine(
                    color = color,
                    start = Offset(cx - barW * 0.5f, top + h - stroke * 1.6f),
                    end = Offset(cx + barW * 0.5f, top + h - stroke * 1.6f),
                    strokeWidth = stroke * 0.9f,
                    cap = StrokeCap.Round,
                )
            }
            OutputRouteKind.BLUETOOTH -> {
                // Classic geometric Bluetooth rune matching reference mockup
                val halfH = side * 0.42f
                val halfW = side * 0.24f
                val path = Path().apply {
                    moveTo(cx - halfW * 0.85f, cy - halfH * 0.44f)
                    lineTo(cx + halfW, cy + halfH * 0.46f)
                    lineTo(cx, cy + halfH)
                    lineTo(cx, cy - halfH)
                    lineTo(cx + halfW, cy - halfH * 0.46f)
                    lineTo(cx - halfW * 0.85f, cy + halfH * 0.44f)
                }
                drawPath(
                    path = path,
                    color = color,
                    style = Stroke(width = stroke, cap = StrokeCap.Round, join = StrokeJoin.Round),
                )
            }
            OutputRouteKind.CAST -> {
                // Standard Cast TV frame with 3 concentric bottom-left arcs
                val w = side * 0.86f
                val h = side * 0.68f
                val left = cx - w * 0.5f
                val top = cy - h * 0.5f
                val right = left + w
                val bottom = top + h
                val cr = side * 0.10f

                val frame = Path().apply {
                    moveTo(left, top + h * 0.32f)
                    lineTo(left, top + cr)
                    quadraticTo(left, top, left + cr, top)
                    lineTo(right - cr, top)
                    quadraticTo(right, top, right, top + cr)
                    lineTo(right, bottom - cr)
                    quadraticTo(right, bottom, right - cr, bottom)
                    lineTo(left + w * 0.46f, bottom)
                }
                drawPath(
                    path = frame,
                    color = color,
                    style = Stroke(width = stroke, cap = StrokeCap.Round, join = StrokeJoin.Round),
                )

                val waveOrigin = Offset(left + stroke * 0.35f, bottom - stroke * 0.35f)
                drawCircle(color = color, radius = stroke * 0.75f, center = waveOrigin)
                for (rFactor in listOf(0.24f, 0.42f)) {
                    val r = h * rFactor
                    drawArc(
                        color = color,
                        startAngle = -90f,
                        sweepAngle = 90f,
                        useCenter = false,
                        topLeft = Offset(waveOrigin.x - r, waveOrigin.y - r),
                        size = Size(r * 2f, r * 2f),
                        style = Stroke(width = stroke * 0.92f, cap = StrokeCap.Round),
                    )
                }
            }
        }
    }
}

@Composable
fun BraunLoopGlyph(
    color: Color,
    modifier: Modifier = Modifier,
) {
    Canvas(modifier = modifier) {
        val w = size.width
        val h = size.height
        val stroke = maxOf(1.25f, minOf(w, h) * 0.13f)
        val topY = h * 0.28f
        val botY = h * 0.72f
        val leftX = w * 0.14f
        val rightX = w * 0.86f
        val arrow = minOf(w, h) * 0.17f

        // Upper right-going loop path
        val upper = Path().apply {
            moveTo(leftX, h * 0.46f)
            lineTo(leftX, topY + arrow * 0.5f)
            quadraticTo(leftX, topY, leftX + arrow * 0.7f, topY)
            lineTo(rightX - arrow * 0.2f, topY)
        }
        drawPath(upper, color, style = Stroke(stroke, cap = StrokeCap.Round, join = StrokeJoin.Round))
        val upperHead = Path().apply {
            moveTo(rightX - arrow * 1.1f, topY - arrow * 0.8f)
            lineTo(rightX, topY)
            lineTo(rightX - arrow * 1.1f, topY + arrow * 0.8f)
        }
        drawPath(upperHead, color, style = Stroke(stroke, cap = StrokeCap.Round, join = StrokeJoin.Round))

        // Lower left-going loop path
        val lower = Path().apply {
            moveTo(rightX, h * 0.54f)
            lineTo(rightX, botY - arrow * 0.5f)
            quadraticTo(rightX, botY, rightX - arrow * 0.7f, botY)
            lineTo(leftX + arrow * 0.2f, botY)
        }
        drawPath(lower, color, style = Stroke(stroke, cap = StrokeCap.Round, join = StrokeJoin.Round))
        val lowerHead = Path().apply {
            moveTo(leftX + arrow * 1.1f, botY - arrow * 0.8f)
            lineTo(leftX, botY)
            lineTo(leftX + arrow * 1.1f, botY + arrow * 0.8f)
        }
        drawPath(lowerHead, color, style = Stroke(stroke, cap = StrokeCap.Round, join = StrokeJoin.Round))
    }
}

@Composable
fun BraunExitGlyph(
    color: Color,
    modifier: Modifier = Modifier,
) {
    Canvas(modifier = modifier) {
        val w = size.width
        val h = size.height
        val stroke = maxOf(1.3f, minOf(w, h) * 0.14f)
        val topY = h * 0.30f
        val botY = h * 0.76f
        val leftX = w * 0.18f
        val rightX = w * 0.80f
        val r = (botY - topY) * 0.5f
        val arrow = minOf(w, h) * 0.19f

        val path = Path().apply {
            moveTo(leftX + arrow * 0.2f, topY)
            lineTo(rightX - r, topY)
            arcTo(
                rect = Rect(rightX - r * 2f, topY, rightX, botY),
                startAngleDegrees = -90f,
                sweepAngleDegrees = 180f,
                forceMoveTo = false,
            )
            lineTo(w * 0.34f, botY)
        }
        drawPath(path, color, style = Stroke(stroke, cap = StrokeCap.Round, join = StrokeJoin.Round))

        val head = Path().apply {
            moveTo(leftX + arrow * 1.15f, topY - arrow * 0.9f)
            lineTo(leftX, topY)
            lineTo(leftX + arrow * 1.15f, topY + arrow * 0.9f)
        }
        drawPath(head, color, style = Stroke(stroke, cap = StrokeCap.Round, join = StrokeJoin.Round))
    }
}

@Composable
fun BraunWaveFamilyGlyph(
    family: KerfWaveFamily,
    color: Color,
    modifier: Modifier = Modifier,
) {
    Canvas(modifier = modifier) {
        val w = size.width
        val h = size.height
        val side = minOf(w, h)
        val stroke = maxOf(1.25f, side * 0.11f)

        when (family) {
            KerfWaveFamily.MASK -> {
                // Split rectangular mask window (matching SF Symbol square.split.2x1)
                val padX = w * 0.12f
                val padY = h * 0.16f
                val rw = w - padX * 2f
                val rh = h - padY * 2f
                drawRoundRect(
                    color = color,
                    topLeft = Offset(padX, padY),
                    size = Size(rw, rh),
                    cornerRadius = CornerRadius(side * 0.14f, side * 0.14f),
                    style = Stroke(width = stroke),
                )
                drawLine(
                    color = color,
                    start = Offset(w * 0.5f, padY),
                    end = Offset(w * 0.5f, padY + rh),
                    strokeWidth = stroke,
                )
                // Subtle masked hatch bar on right half
                drawRoundRect(
                    color = color.copy(alpha = 0.25f),
                    topLeft = Offset(w * 0.5f + stroke * 0.5f, padY + stroke * 0.5f),
                    size = Size(rw * 0.5f - stroke, rh - stroke),
                    cornerRadius = CornerRadius(side * 0.08f, side * 0.08f),
                )
            }
            KerfWaveFamily.BEND -> {
                // Sculpted warped waveform path
                val cy = h * 0.5f
                val path = Path().apply {
                    moveTo(w * 0.08f, cy)
                    cubicTo(w * 0.22f, h * 0.10f, w * 0.36f, h * 0.12f, w * 0.48f, cy)
                    cubicTo(w * 0.60f, h * 0.88f, w * 0.78f, h * 0.86f, w * 0.92f, cy)
                }
                drawPath(path, color, style = Stroke(width = stroke * 1.08f, cap = StrokeCap.Round, join = StrokeJoin.Round))
            }
            KerfWaveFamily.EIGHT_BIT -> {
                // Crisp quantized stairstep waveform
                val path = Path().apply {
                    moveTo(w * 0.10f, h * 0.78f)
                    lineTo(w * 0.32f, h * 0.78f)
                    lineTo(w * 0.32f, h * 0.58f)
                    lineTo(w * 0.54f, h * 0.58f)
                    lineTo(w * 0.54f, h * 0.38f)
                    lineTo(w * 0.74f, h * 0.38f)
                    lineTo(w * 0.74f, h * 0.20f)
                    lineTo(w * 0.90f, h * 0.20f)
                }
                drawPath(path, color, style = Stroke(width = stroke * 1.05f, cap = StrokeCap.Round, join = StrokeJoin.Round))
            }
            KerfWaveFamily.HAIR -> {
                // 3 sleek flowing parallel strands (matching iOS "wind" Plaits Hair icon)
                val top = Path().apply {
                    moveTo(w * 0.10f, h * 0.32f)
                    cubicTo(w * 0.32f, h * 0.20f, w * 0.54f, h * 0.42f, w * 0.76f, h * 0.28f)
                    quadraticTo(w * 0.88f, h * 0.21f, w * 0.82f, h * 0.14f)
                }
                val mid = Path().apply {
                    moveTo(w * 0.08f, h * 0.54f)
                    cubicTo(w * 0.34f, h * 0.42f, w * 0.62f, h * 0.64f, w * 0.90f, h * 0.48f)
                }
                val bot = Path().apply {
                    moveTo(w * 0.16f, h * 0.74f)
                    cubicTo(w * 0.38f, h * 0.64f, w * 0.60f, h * 0.84f, w * 0.78f, h * 0.74f)
                    quadraticTo(w * 0.88f, h * 0.69f, w * 0.82f, h * 0.84f)
                }
                val st = Stroke(width = stroke * 0.98f, cap = StrokeCap.Round, join = StrokeJoin.Round)
                drawPath(top, color, style = st)
                drawPath(mid, color, style = st)
                drawPath(bot, color, style = st)
            }
        }
    }
}

@Composable
fun BraunMinusGlyph(
    color: Color,
    modifier: Modifier = Modifier,
) {
    Canvas(modifier = modifier) {
        val stroke = maxOf(1.4f, minOf(size.width, size.height) * 0.16f)
        drawLine(
            color = color,
            start = Offset(size.width * 0.18f, size.height * 0.5f),
            end = Offset(size.width * 0.82f, size.height * 0.5f),
            strokeWidth = stroke,
            cap = StrokeCap.Round,
        )
    }
}

@Composable
fun BraunPlusGlyph(
    color: Color,
    modifier: Modifier = Modifier,
) {
    Canvas(modifier = modifier) {
        val stroke = maxOf(1.4f, minOf(size.width, size.height) * 0.16f)
        drawLine(
            color = color,
            start = Offset(size.width * 0.18f, size.height * 0.5f),
            end = Offset(size.width * 0.82f, size.height * 0.5f),
            strokeWidth = stroke,
            cap = StrokeCap.Round,
        )
        drawLine(
            color = color,
            start = Offset(size.width * 0.5f, size.height * 0.18f),
            end = Offset(size.width * 0.5f, size.height * 0.82f),
            strokeWidth = stroke,
            cap = StrokeCap.Round,
        )
    }
}

@Composable
fun BraunTrashGlyph(
    color: Color,
    modifier: Modifier = Modifier,
) {
    Canvas(modifier = modifier) {
        val w = size.width
        val h = size.height
        val stroke = maxOf(1.2f, minOf(w, h) * 0.11f)
        // Lid bar + top handle
        drawLine(color, Offset(w * 0.16f, h * 0.26f), Offset(w * 0.84f, h * 0.26f), strokeWidth = stroke, cap = StrokeCap.Round)
        drawLine(color, Offset(w * 0.38f, h * 0.14f), Offset(w * 0.62f, h * 0.14f), strokeWidth = stroke, cap = StrokeCap.Round)
        // Tapered body
        val body = Path().apply {
            moveTo(w * 0.24f, h * 0.28f)
            lineTo(w * 0.30f, h * 0.86f)
            lineTo(w * 0.70f, h * 0.86f)
            lineTo(w * 0.76f, h * 0.28f)
        }
        drawPath(body, color, style = Stroke(stroke, cap = StrokeCap.Round, join = StrokeJoin.Round))
        drawLine(color, Offset(w * 0.43f, h * 0.42f), Offset(w * 0.45f, h * 0.72f), strokeWidth = stroke * 0.85f, cap = StrokeCap.Round)
        drawLine(color, Offset(w * 0.57f, h * 0.42f), Offset(w * 0.55f, h * 0.72f), strokeWidth = stroke * 0.85f, cap = StrokeCap.Round)
    }
}

@Composable
fun BraunSlidersGlyph(
    color: Color,
    modifier: Modifier = Modifier,
) {
    Canvas(modifier = modifier) {
        val w = size.width
        val h = size.height
        val stroke = maxOf(1.25f, minOf(w, h) * 0.115f)
        val ys = floatArrayOf(h * 0.24f, h * 0.50f, h * 0.76f)
        val knobs = floatArrayOf(w * 0.34f, w * 0.68f, w * 0.44f)
        val kr = minOf(w, h) * 0.11f
        for (i in 0 until 3) {
            drawLine(color, Offset(w * 0.12f, ys[i]), Offset(w * 0.88f, ys[i]), strokeWidth = stroke, cap = StrokeCap.Round)
            drawCircle(color, radius = kr, center = Offset(knobs[i], ys[i]))
        }
    }
}

@Composable
fun BraunMidiWavesGlyph(
    color: Color,
    modifier: Modifier = Modifier,
) {
    Canvas(modifier = modifier) {
        val w = size.width
        val h = size.height
        val cx = w * 0.5f
        val cy = h * 0.5f
        val stroke = maxOf(1.15f, minOf(w, h) * 0.12f)
        drawCircle(color, radius = stroke * 0.85f, center = Offset(cx, cy))
        for (rFactor in listOf(0.24f, 0.40f)) {
            val r = minOf(w, h) * rFactor
            drawArc(
                color = color,
                startAngle = -45f,
                sweepAngle = 90f,
                useCenter = false,
                topLeft = Offset(cx - r, cy - r),
                size = Size(r * 2f, r * 2f),
                style = Stroke(width = stroke, cap = StrokeCap.Round),
            )
            drawArc(
                color = color,
                startAngle = 135f,
                sweepAngle = 90f,
                useCenter = false,
                topLeft = Offset(cx - r, cy - r),
                size = Size(r * 2f, r * 2f),
                style = Stroke(width = stroke, cap = StrokeCap.Round),
            )
        }
    }
}

@Composable
fun BraunChevronGlyph(
    pointLeft: Boolean,
    color: Color,
    modifier: Modifier = Modifier,
) {
    Canvas(modifier = modifier) {
        val w = size.width
        val h = size.height
        val stroke = maxOf(1.3f, minOf(w, h) * 0.16f)
        val path = Path().apply {
            if (pointLeft) {
                moveTo(w * 0.66f, h * 0.18f)
                lineTo(w * 0.30f, h * 0.50f)
                lineTo(w * 0.66f, h * 0.82f)
            } else {
                moveTo(w * 0.34f, h * 0.18f)
                lineTo(w * 0.70f, h * 0.50f)
                lineTo(w * 0.34f, h * 0.82f)
            }
        }
        drawPath(path, color, style = Stroke(width = stroke, cap = StrokeCap.Round, join = StrokeJoin.Round))
    }
}
