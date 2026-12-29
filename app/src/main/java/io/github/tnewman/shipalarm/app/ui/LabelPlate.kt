package io.github.tnewman.shipalarm.app.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shadow
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp

/** An engraved name plate, fastened with a screw at each end. */
@Composable
fun LabelPlate(text: String, unit: Dp, modifier: Modifier = Modifier) {
    // Sized from the panel, not the system font scale, so it stays on the plate.
    val fontSize = with(LocalDensity.current) { (unit * 16).toSp() }
    Box(
        // The controls announce their own names, so screen readers skip the plate.
        modifier.size(unit * 108, unit * 32).clearAndSetSemantics {},
        contentAlignment = Alignment.Center,
    ) {
        Canvas(Modifier.matchParentSize()) {
            val corner = CornerRadius(size.height * 0.15f)
            drawRoundRect(
                Color(0x66000000), topLeft = Offset(0f, size.height * 0.08f), cornerRadius = corner
            )
            drawRoundRect(
                Brush.verticalGradient(listOf(Color(0xFF2E3338), Color(0xFF15181B))),
                cornerRadius = corner,
            )
            val inset = size.height * 0.09f
            drawRoundRect(
                Color(0xFF8C949A),
                topLeft = Offset(inset, inset),
                size = Size(size.width - 2 * inset, size.height - 2 * inset),
                cornerRadius = corner,
                style = Stroke(size.height * 0.03f),
            )
            for (x in listOf(size.height * 0.34f, size.width - size.height * 0.34f)) {
                drawScrew(Offset(x, size.height / 2), size.height * 0.1f, angle = 45f)
            }
        }
        BasicText(
            text,
            style = TextStyle(
                color = Color(0xFFF1EEE2),
                fontSize = fontSize,
                fontWeight = FontWeight.Bold,
                fontFamily = FontFamily.SansSerif,
                letterSpacing = fontSize * 0.1f,
                shadow = Shadow(Color.Black, Offset(0f, -2f)),
            ),
        )
    }
}
