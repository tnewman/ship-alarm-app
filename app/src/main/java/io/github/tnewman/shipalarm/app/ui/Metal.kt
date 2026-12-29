package io.github.tnewman.shipalarm.app.ui

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.lerp

/** Marks the control that has keyboard focus. */
val FocusColor = Color(0xFFFFD54F)

/** Polished steel lit from above. */
fun steel(top: Float, bottom: Float) = Brush.verticalGradient(
    0f to Color(0xFFF2F4F5),
    0.45f to Color(0xFFAAB1B6),
    0.7f to Color(0xFF7D858B),
    1f to Color(0xFFBCC2C6),
    startY = top,
    endY = bottom,
)

/** A slotted screw head; [angle] is the direction of the slot in degrees. */
fun DrawScope.drawScrew(center: Offset, radius: Float, angle: Float) {
    drawCircle(Color(0x80000000), radius * 1.2f, center + Offset(0f, radius * 0.25f))
    drawCircle(steel(center.y - radius, center.y + radius), radius, center)
    rotate(angle, center) {
        drawLine(
            Color(0xFF33383D),
            center - Offset(radius * 0.8f, 0f),
            center + Offset(radius * 0.8f, 0f),
            strokeWidth = radius * 0.3f,
            cap = StrokeCap.Round,
        )
    }
}

/** The soft shadow of a round part, fading out either side of its [radius]. */
fun DrawScope.drawSoftShadow(center: Offset, radius: Float, softness: Float, alpha: Float) {
    val dark = Color.Black.copy(alpha = alpha)
    val outer = radius + softness
    drawCircle(
        Brush.radialGradient(
            0f to dark,
            (radius - softness) / outer to dark,
            1f to Color.Transparent,
            center = center,
            radius = outer,
        ),
        outer,
        center,
    )
}

/** Satin steel turned on a lathe, which reflects light in opposite fans. */
fun machined(center: Offset, light: Color, dark: Color): Brush {
    val middle = lerp(dark, light, 0.45f)
    // Clockwise from 3 o'clock. The light is above and to the left.
    return Brush.sweepGradient(
        0f to middle,
        0.125f to lerp(middle, light, 0.6f),
        0.25f to middle,
        0.375f to dark,
        0.5f to middle,
        0.625f to light,
        0.75f to middle,
        0.875f to dark,
        1f to middle,
        center = center,
    )
}
