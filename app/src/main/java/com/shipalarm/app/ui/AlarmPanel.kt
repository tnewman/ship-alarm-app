package com.shipalarm.app.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalLocale
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.toUpperCase
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.min
import com.shipalarm.app.R
import com.shipalarm.app.audio.Sound

// Size of the three columns, including margins, in panel units.
private const val PANEL_WIDTH = 372f
private const val PANEL_HEIGHT = 432f

/** A gray steel panel with a column of controls for each sound. */
@Composable
fun AlarmPanel(
    switchedOn: Set<Sound>,
    held: Set<Sound>,
    onSwitch: (Sound, Boolean) -> Unit,
    onHold: (Sound, Boolean) -> Unit,
    modifier: Modifier = Modifier,
) {
    Box(modifier.fillMaxSize()) {
        SteelBackground()
        BoxWithConstraints(
            Modifier.fillMaxSize().safeDrawingPadding(),
            contentAlignment = Alignment.Center,
        ) {
            // one panel unit: as large as fits in both directions
            val unit = min(min(maxWidth / PANEL_WIDTH, maxHeight / PANEL_HEIGHT), 1.8.dp)
            Row(horizontalArrangement = Arrangement.spacedBy(unit * 8)) {
                for (sound in Sound.entries) {
                    val name = stringResource(sound.label)
                    val plate = name.toUpperCase(LocalLocale.current)
                    Column(
                        Modifier.padding(vertical = unit * 8),
                        horizontalAlignment = Alignment.CenterHorizontally,
                    ) {
                        LabelPlate(plate, unit)
                        Spacer(Modifier.height(unit * 10))
                        PushButton(
                            description = stringResource(R.string.button_description, name),
                            pressed = sound in held,
                            onPressedChange = { onHold(sound, it) },
                            unit = unit,
                        )
                        Spacer(Modifier.height(unit * 40))
                        LabelPlate(plate, unit)
                        Spacer(Modifier.height(unit * 8))
                        ToggleSwitch(
                            description = stringResource(R.string.switch_description, name),
                            on = sound in switchedOn,
                            onChange = { onSwitch(sound, it) },
                            unit = unit,
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun SteelBackground() {
    // In its own layer so that moving a control does not redraw it.
    Canvas(Modifier.fillMaxSize().graphicsLayer()) {
        drawRect(
            Brush.verticalGradient(listOf(Color(0xFF858D93), Color(0xFF6E767C), Color(0xFF545B61)))
        )
        // faint brush marks
        val spacing = 3.dp.toPx()
        var y = 0f
        var i = 0
        while (y < size.height) {
            val alpha = 0.012f * (1 + i * 7 % 5)
            val color = if (i % 3 == 0) Color.White else Color.Black
            drawLine(color.copy(alpha = alpha), Offset(0f, y), Offset(size.width, y), 1.dp.toPx())
            y += spacing
            i++
        }
        val inset = 22.dp.toPx()
        val radius = 7.dp.toPx()
        // Kept clear of the status bar and the screen's rounded corners.
        val top = inset * 2.5f
        val bottom = size.height - inset * 2.5f
        drawScrew(Offset(inset, top), radius, angle = 30f)
        drawScrew(Offset(size.width - inset, top), radius, angle = -65f)
        drawScrew(Offset(inset, bottom), radius, angle = 80f)
        drawScrew(Offset(size.width - inset, bottom), radius, angle = -10f)
    }
}

@Preview(name = "Portrait", widthDp = 412, heightDp = 915)
@Preview(name = "Landscape", widthDp = 915, heightDp = 412)
@Composable
private fun AlarmPanelPreview() {
    AlarmPanel(
        switchedOn = setOf(Sound.ALARM),
        held = setOf(Sound.THUNK),
        onSwitch = { _, _ -> },
        onHold = { _, _ -> },
    )
}
