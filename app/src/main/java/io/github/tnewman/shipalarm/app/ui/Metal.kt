package io.github.tnewman.shipalarm.app.ui

import androidx.compose.runtime.Composable
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.graphics.painter.Painter
import androidx.compose.ui.res.painterResource
import io.github.tnewman.shipalarm.app.R

/** Marks the control that has keyboard focus. */
val FocusColor = Color(0xFFFFD54F)

/**
 * Draws a drawable centered, one dp of it to a panel unit of [unit] pixels. It
 * may be larger than the control, to make room for a shadow or glow.
 */
fun DrawScope.drawArtwork(painter: Painter, unit: Float) =
    drawCentered(painter, center, painter.intrinsicSize / density * unit)

private fun DrawScope.drawCentered(painter: Painter, center: Offset, size: Size) =
    translate(center.x - size.width / 2, center.y - size.height / 2) {
        with(painter) { draw(size) }
    }

/** The two layers of a slotted screw head. */
class Screw(val head: Painter, val slot: Painter)

@Composable
fun screwPainters() = Screw(
    painterResource(R.drawable.screw_head),
    painterResource(R.drawable.screw_slot),
)

/** A screw head of [radius]; [angle] is the direction of the slot in degrees. */
fun DrawScope.drawScrew(screw: Screw, center: Offset, radius: Float, angle: Float) {
    // The drawables leave half a radius around the head for its shadow.
    val size = Size(radius * 3, radius * 3)
    drawCentered(screw.head, center, size)
    rotate(angle, center) { drawCentered(screw.slot, center, size) }
}
