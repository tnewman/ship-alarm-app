package com.shipalarm.app.ui

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.rotate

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
