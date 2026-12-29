package io.github.tnewman.shipalarm.app.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shadow
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import io.github.tnewman.shipalarm.app.R

/** An engraved name plate, fastened with a screw at each end. */
@Composable
fun LabelPlate(text: String, unit: Dp, modifier: Modifier = Modifier) {
    // Sized from the panel, not the system font scale, so it stays on the plate.
    val fontSize = with(LocalDensity.current) { (unit * 16).toSp() }
    val plate = painterResource(R.drawable.label_plate)
    val screw = screwPainters()
    Box(
        // The controls announce their own names, so screen readers skip the plate.
        modifier.size(unit * 108, unit * 32).clearAndSetSemantics {},
        contentAlignment = Alignment.Center,
    ) {
        Canvas(Modifier.matchParentSize()) {
            drawArtwork(plate, size.height / 32f)
            for (x in listOf(size.height * 0.34f, size.width - size.height * 0.34f)) {
                drawScrew(screw, Offset(x, size.height / 2), size.height * 0.1f, angle = 45f)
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
