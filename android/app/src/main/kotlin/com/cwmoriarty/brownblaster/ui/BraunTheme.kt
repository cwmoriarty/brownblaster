package com.cwmoriarty.brownblaster.ui

import android.graphics.BlurMaskFilter
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RectF
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import kotlin.math.abs
import kotlin.math.max

@Immutable
data class BraunColors(
    val isDark: Boolean,
    val chassis: Color,
    val panelTop: Color,
    val panel: Color,
    val panelBottom: Color,
    val panelBevelTop: Color,
    val border: Color,
    val charcoal: Color,
    val mutedLabel: Color,
    val orange: Color,
    val orangeBright: Color,
    val orangeDeep: Color,
    val plaitsGreen: Color,
    val lcdTop: Color,
    val lcdMid: Color,
    val lcdBottom: Color,
    val lcdBorder: Color,
    val lcdSegmentOn: Color,
    val lcdSegmentDim: Color,
    val lcdSegmentGhost: Color,
    val lcdSegmentDropShadow: Color,
    val amberLED: Color,
    val inactiveLED: Color,
    val keyTop: Color,
    val keyMid: Color,
    val keyBottom: Color,
    val keyPressedTop: Color,
    val keyPressedBottom: Color,
    val keyBorder: Color,
    val keyHighlight: Color,
    val trackSlot: Color,
    val wellRecess: Color,
    val wellRimLight: Color,
    val grilleBg: Color,
    val grilleHole: Color,
    val grilleHighlight: Color,
    val thumbCrown: Color,
    val thumbTop: Color,
    val thumbMid: Color,
    val thumbBottom: Color,
    val panelShadow: Color,
    val panelContact: Color,
    val controlShadow: Color,
    val controlContact: Color,
    val keyShadow: Color,
    val keyContact: Color,
    val innerShadow: Color,
)

val LightBraunColors = BraunColors(
    isDark = false,
    chassis = Color(0xFFE2DED5),
    panelTop = Color(0xFFF7F5EE),
    panel = Color(0xFFF4F1EA),
    panelBottom = Color(0xFFEFECE3),
    panelBevelTop = Color(0xE6FFFFFF),
    border = Color(0xFFCECAC0),
    charcoal = Color(0xFF252524),
    mutedLabel = Color(0xFF56534D),
    orange = Color(0xFFE8541E),
    orangeBright = Color(0xFFF97440),
    orangeDeep = Color(0xFFC63C0B),
    plaitsGreen = Color(0xFF2D6A4F),
    lcdTop = Color(0xFFBCC2B6),
    lcdMid = Color(0xFFCBD0C5),
    lcdBottom = Color(0xFFC5CBC0),
    lcdBorder = Color(0xFFAAA69B),
    lcdSegmentOn = Color(0xFF1C201B),
    lcdSegmentDim = Color(0x851C201B),
    lcdSegmentGhost = Color(0x161C201B),
    lcdSegmentDropShadow = Color(0x241C201B),
    amberLED = Color(0xFFE8541E),
    inactiveLED = Color(0xFFC6C2B8),
    keyTop = Color(0xFFFAF8F3),
    keyMid = Color(0xFFEFECE4),
    keyBottom = Color(0xFFE3DFD5),
    keyPressedTop = Color(0xFFDCD8CE),
    keyPressedBottom = Color(0xFFE8E4DB),
    keyBorder = Color(0xFFC4BFB4),
    keyHighlight = Color(0xEBFFFFFF),
    trackSlot = Color(0xFF222324),
    wellRecess = Color(0xFFCFCBC1),
    wellRimLight = Color(0xD9FFFFFF),
    grilleBg = Color(0xFFDDDAD1),
    grilleHole = Color(0xDB272624),
    grilleHighlight = Color(0xB8FFFFFF),
    thumbCrown = Color(0xFF4E5054),
    thumbTop = Color(0xFF3D3F42),
    thumbMid = Color(0xFF2B2C2E),
    thumbBottom = Color(0xFF1E1F21),
    panelShadow = Color(0x1F1A1815),
    panelContact = Color(0x141A1815),
    controlShadow = Color(0x63141310),
    controlContact = Color(0x75141310),
    keyShadow = Color(0x401A1815),
    keyContact = Color(0x3D1A1815),
    innerShadow = Color(0x4D1A1815),
)

val DarkBraunColors = BraunColors(
    isDark = true,
    chassis = Color(0xFF101214),
    panelTop = Color(0xFF22252A),
    panel = Color(0xFF1D1F24),
    panelBottom = Color(0xFF181A1F),
    panelBevelTop = Color(0x1AFFFFFF),
    border = Color(0xFF2E3239),
    charcoal = Color(0xFFEDEAE3),
    mutedLabel = Color(0xFF9C9890),
    orange = Color(0xFFF05D26),
    orangeBright = Color(0xFFFF7B47),
    orangeDeep = Color(0xFFC9400F),
    plaitsGreen = Color(0xFF74C69D),
    lcdTop = Color(0xFF111914),
    lcdMid = Color(0xFF16201A),
    lcdBottom = Color(0xFF19241D),
    lcdBorder = Color(0xFF2B3730),
    lcdSegmentOn = Color(0xFFD9E6D6),
    lcdSegmentDim = Color(0x75D9E6D6),
    lcdSegmentGhost = Color(0x11D9E6D6),
    lcdSegmentDropShadow = Color(0x3395E09D),
    amberLED = Color(0xFFF47438),
    inactiveLED = Color(0xFF2C3037),
    keyTop = Color(0xFF343840),
    keyMid = Color(0xFF2A2D34),
    keyBottom = Color(0xFF22252B),
    keyPressedTop = Color(0xFF1B1D22),
    keyPressedBottom = Color(0xFF24272D),
    keyBorder = Color(0xFF121418),
    keyHighlight = Color(0x24FFFFFF),
    trackSlot = Color(0xFF090A0C),
    wellRecess = Color(0xFF111316),
    wellRimLight = Color(0x14FFFFFF),
    grilleBg = Color(0xFF14161A),
    grilleHole = Color(0xF507080A),
    grilleHighlight = Color(0x14FFFFFF),
    thumbCrown = Color(0xFF555A63),
    thumbTop = Color(0xFF434850),
    thumbMid = Color(0xFF2E3138),
    thumbBottom = Color(0xFF1A1C20),
    panelShadow = Color(0x94000000),
    panelContact = Color(0x70000000),
    controlShadow = Color(0xCC000000),
    controlContact = Color(0xE6000000),
    keyShadow = Color(0xB3000000),
    keyContact = Color(0xBD000000),
    innerShadow = Color(0xC7000000),
)

val LocalBraunColors = staticCompositionLocalOf { LightBraunColors }

@Composable
fun BraunTheme(
    darkTheme: Boolean,
    content: @Composable () -> Unit,
) {
    val palette = if (darkTheme) DarkBraunColors else LightBraunColors
    val m3Scheme = if (darkTheme) {
        darkColorScheme(
            primary = palette.orange,
            background = palette.chassis,
            surface = palette.panel,
            onSurface = palette.charcoal,
            onBackground = palette.charcoal,
        )
    } else {
        lightColorScheme(
            primary = palette.orange,
            background = palette.chassis,
            surface = palette.panel,
            onSurface = palette.charcoal,
            onBackground = palette.charcoal,
        )
    }

    CompositionLocalProvider(LocalBraunColors provides palette) {
        MaterialTheme(
            colorScheme = m3Scheme,
            content = content,
        )
    }
}

/**
 * Overhead-left directional cast shadow matching CoreGraphics shadow blur/offset fidelity.
 */
fun Modifier.braunDropShadow(
    color: Color,
    blurRadius: Dp,
    offsetX: Dp = 0.dp,
    offsetY: Dp = 0.dp,
    cornerRadius: Dp = 0.dp,
    isCircle: Boolean = false,
): Modifier = drawBehind {
    if (color.alpha <= 0.001f || size.width <= 0f || size.height <= 0f) return@drawBehind
    val blurPx = blurRadius.toPx()
    val dx = offsetX.toPx()
    val dy = offsetY.toPx()
    val radiusPx = cornerRadius.toPx()

    drawIntoCanvas { canvas ->
        val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            this.color = color.toArgb()
            if (blurPx > 0.5f) {
                maskFilter = BlurMaskFilter(blurPx, BlurMaskFilter.Blur.NORMAL)
            }
        }
        val native = canvas.nativeCanvas
        if (isCircle) {
            val r = minOf(size.width, size.height) * 0.5f
            native.drawCircle(size.width * 0.5f + dx, size.height * 0.5f + dy, r, paint)
        } else {
            val rect = RectF(dx, dy, size.width + dx, size.height + dy)
            native.drawRoundRect(rect, radiusPx, radiusPx, paint)
        }
    }
}

/**
 * Recessed inner bevel shadow clipped strictly inside the shape bounds.
 */
fun Modifier.braunInnerShadow(
    color: Color,
    blurRadius: Dp,
    offsetX: Dp = 0.dp,
    offsetY: Dp = 0.dp,
    cornerRadius: Dp = 0.dp,
    isCircle: Boolean = false,
): Modifier = drawWithContent {
    drawContent()
    if (color.alpha <= 0.001f || size.width <= 0f || size.height <= 0f) return@drawWithContent
    val blurPx = blurRadius.toPx()
    val dx = offsetX.toPx()
    val dy = offsetY.toPx()
    val radiusPx = cornerRadius.toPx()

    drawIntoCanvas { canvas ->
        val native = canvas.nativeCanvas
        val clipPath = Path().apply {
            if (isCircle) {
                val r = minOf(size.width, size.height) * 0.5f
                addCircle(size.width * 0.5f, size.height * 0.5f, r, Path.Direction.CW)
            } else {
                addRoundRect(RectF(0f, 0f, size.width, size.height), radiusPx, radiusPx, Path.Direction.CW)
            }
        }

        val expand = blurPx * 2.5f + max(abs(dx), abs(dy)) + 6f
        val shadowPath = Path().apply {
            fillType = Path.FillType.EVEN_ODD
            addRect(-expand, -expand, size.width + expand, size.height + expand, Path.Direction.CW)
            if (isCircle) {
                val r = minOf(size.width, size.height) * 0.5f
                addCircle(size.width * 0.5f + dx, size.height * 0.5f + dy, r, Path.Direction.CW)
            } else {
                addRoundRect(
                    RectF(dx, dy, size.width + dx, size.height + dy),
                    radiusPx,
                    radiusPx,
                    Path.Direction.CW,
                )
            }
        }

        val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            this.color = color.toArgb()
            if (blurPx > 0.5f) {
                maskFilter = BlurMaskFilter(blurPx, BlurMaskFilter.Blur.NORMAL)
            }
        }

        native.save()
        native.clipPath(clipPath)
        native.drawPath(shadowPath, paint)
        native.restore()
    }
}
