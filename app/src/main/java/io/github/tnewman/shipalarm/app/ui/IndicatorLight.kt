package io.github.tnewman.shipalarm.app.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.Dp

/**
 * A red lamp in a steel bezel. It has no semantics, because the controls already
 * announce their own states.
 */
@Composable
fun IndicatorLight(lit: Boolean, unit: Dp, modifier: Modifier = Modifier) {
    Canvas(modifier.size(unit * 24)) {
        val r = size.minDimension / 2
        drawCircle(Color(0x66000000), r, center + Offset(0f, r * 0.12f))
        drawCircle(steel(center.y - r, center.y + r), r)
        drawCircle(Color(0xFF15181B), r * 0.74f)

        val lens = r * 0.64f
        val colors = if (lit) {
            listOf(Color(0xFFFFE0D8), Color(0xFFFF2A1A), Color(0xFFD10F06))
        } else {
            listOf(Color(0xFF6B2A27), Color(0xFF3D0C0A), Color(0xFF220605))
        }
        val hotSpot = center - Offset(lens * 0.25f, lens * 0.3f)
        drawCircle(Brush.radialGradient(colors, hotSpot, lens * 1.4f), lens)

        // The glow spills over the bezel and onto the plate.
        if (lit) {
            val glow = r * 2f
            drawCircle(
                Brush.radialGradient(
                    0f to Color(0x80FF3020),
                    0.4f to Color(0x60FF3020),
                    1f to Color(0x00FF3020),
                    center = center,
                    radius = glow,
                ),
                glow,
            )
        }
    }
}
