package io.github.tnewman.shipalarm.app.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.unit.Dp

/**
 * A steel plate that groups the controls of one sound, fastened with a screw at
 * the top and another at the bottom.
 */
@Composable
fun ControlPlate(
    unit: Dp,
    modifier: Modifier = Modifier,
    content: @Composable ColumnScope.() -> Unit,
) {
    val screw = screwPainters()
    Box(modifier.width(unit * 120)) {
        // In its own layer so that moving a control does not redraw it.
        Canvas(Modifier.matchParentSize().graphicsLayer()) {
            val u = size.width / 120f
            val corner = CornerRadius(10 * u)
            drawRoundRect(Color(0x66000000), Offset(0f, 4 * u), size, corner)
            drawRoundRect(
                Brush.verticalGradient(listOf(Color(0xFF9CA4AA), Color(0xFF666E74))),
                cornerRadius = corner,
            )
            drawRoundRect(Color(0x66FFFFFF), cornerRadius = corner, style = Stroke(u))
            drawScrew(screw, Offset(center.x, 10 * u), 5 * u, angle = 20f)
            drawScrew(screw, Offset(center.x, size.height - 10 * u), 5 * u, angle = -55f)
        }
        Column(
            // The space above and below is for the screws.
            Modifier.align(Alignment.Center).padding(vertical = unit * 20),
            horizontalAlignment = Alignment.CenterHorizontally,
            content = content,
        )
    }
}
