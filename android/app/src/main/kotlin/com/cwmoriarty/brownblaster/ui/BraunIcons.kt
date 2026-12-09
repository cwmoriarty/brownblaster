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
