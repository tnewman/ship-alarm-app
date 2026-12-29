package com.shipalarm.app.ui

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.spring
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.Orientation
import androidx.compose.foundation.gestures.draggable
import androidx.compose.foundation.gestures.rememberDraggableState
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsFocusedAsState
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.selection.toggleable
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.Dp
import com.shipalarm.app.R
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.sin
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.launch

private const val SWING = 1.0f // radians either side of straight out
private const val LEVER_LENGTH = 46f // panel units

/** A metal lever switch: up is on, down is off. Tap it or drag the lever. */
@Composable
fun ToggleSwitch(
    description: String,
    on: Boolean,
    onChange: (Boolean) -> Unit,
    unit: Dp,
    modifier: Modifier = Modifier,
) {
    // -1 is down and 1 is up.
    val lever = remember { Animatable(if (on) 1f else -1f) }
    var dragging by remember { mutableStateOf(false) }
    // Where the finger has the lever, and the side last reported while dragging.
    val drag = remember { LeverDrag() }
    val scope = rememberCoroutineScope()
    val isOn by rememberUpdatedState(on)
    // How far the finger moves to take the lever from the middle to either end.
    val halfTravel = with(LocalDensity.current) { (unit * LEVER_LENGTH * sin(SWING)).toPx() }

    // The spring overshoots a little, like a real lever.
    LaunchedEffect(on, dragging) {
        if (!dragging) {
            lever.animateTo(
                if (on) 1f else -1f,
                spring(dampingRatio = 0.55f, stiffness = 600f),
            )
        }
    }
    val measurer = rememberTextMeasurer()
    val onText = stringResource(R.string.switch_on)
    val offText = stringResource(R.string.switch_off)
    val interactions = remember { MutableInteractionSource() }
    val focused by interactions.collectIsFocusedAsState()

    Canvas(
        modifier
            .size(unit * 108, unit * 156)
            .graphicsLayer()
            .semantics { contentDescription = description }
            .draggable(
                orientation = Orientation.Vertical,
                state = rememberDraggableState { delta ->
                    // Up the screen is negative.
                    val side = drag.move(-delta / halfTravel)
                    scope.launch(start = CoroutineStart.UNDISPATCHED) {
                        lever.snapTo(drag.position)
                    }
                    if (side != null) onChange(side)
                },
                onDragStarted = {
                    drag.grab(lever.value, isOn)
                    dragging = true
                },
                onDragStopped = { dragging = false },
            )
            .toggleable(
                value = on,
                interactionSource = interactions,
                indication = null,
                role = Role.Switch,
                onValueChange = onChange,
            )
    ) {
        val u = size.width / 108f

        // mounting plate
        val plateTopLeft = Offset(22 * u, 22 * u)
        val plateSize = Size(64 * u, 112 * u)
        val corner = CornerRadius(10 * u)
        drawRoundRect(Color(0x66000000), plateTopLeft + Offset(0f, 3 * u), plateSize, corner)
        drawRoundRect(
            Brush.verticalGradient(listOf(Color(0xFF9AA1A7), Color(0xFF5B6268))),
            plateTopLeft, plateSize, corner,
        )
        drawRoundRect(Color(0x55FFFFFF), plateTopLeft, plateSize, corner, style = Stroke(u))
        drawScrew(Offset(center.x, 32 * u), 4 * u, angle = 20f)
        drawScrew(Offset(center.x, 124 * u), 4 * u, angle = -55f)

        val style = TextStyle(
            color = Color(0xFFF1EEE2), fontSize = (12 * u).toSp(), fontWeight = FontWeight.Bold
        )
        for ((text, y) in listOf(onText to 10 * u, offText to 146 * u)) {
            val layout = measurer.measure(text, style)
            drawText(
                layout,
                topLeft = Offset(center.x - layout.size.width / 2f, y - layout.size.height / 2f),
            )
        }

        drawHexNut(center, 22 * u)
        drawCircle(Color(0xFF15181B), 13 * u, center)

        // The lever seen from the front: it looks shorter and its tip larger
        // while it points towards the viewer.
        val position = lever.value
        val angle = position * SWING
        val tip = center - Offset(0f, LEVER_LENGTH * u * sin(angle))
        val tipRadius = (12f + 3f * cos(angle)) * u
        drawLever(center, 7 * u, tip, tipRadius * 0.7f)
        // shadow, then the knob
        drawCircle(Color(0x55000000), tipRadius, tip + Offset(0f, 5 * u * (1 - abs(position))))
        drawCircle(
            Brush.radialGradient(
                listOf(Color.White, Color(0xFFB7BDC2), Color(0xFF62696F)),
                center = tip - Offset(tipRadius * 0.35f, tipRadius * 0.4f),
                radius = tipRadius * 1.6f,
            ),
            tipRadius,
            tip,
        )

        if (focused) {
            val outset = Offset(4 * u, 4 * u)
            drawRoundRect(
                FocusColor, plateTopLeft - outset, Size(72 * u, 120 * u),
                CornerRadius(14 * u), style = Stroke(2.5f * u),
            )
        }
    }
}

/** A lever being dragged: -1 is fully down and 1 fully up. */
internal class LeverDrag {
    var position = 0f
        private set
    private var on = false

    fun grab(position: Float, on: Boolean) {
        this.position = position.coerceIn(-1f, 1f)
        this.on = on
    }

    /** Moves the lever, and returns the new side if it has crossed the middle. */
    fun move(distance: Float): Boolean? {
        position = (position + distance).coerceIn(-1f, 1f)
        val side = if (position == 0f) on else position > 0f
        if (side == on) return null
        on = side
        return side
    }
}

private fun DrawScope.drawHexNut(center: Offset, radius: Float) {
    val path = Path()
    repeat(6) { i ->
        val a = Math.PI.toFloat() / 3 * i
        val x = center.x + radius * cos(a)
        val y = center.y + radius * sin(a)
        if (i == 0) path.moveTo(x, y) else path.lineTo(x, y)
    }
    path.close()
    drawPath(path, steel(center.y - radius, center.y + radius))
    drawPath(path, Color(0xFF454B51), style = Stroke(radius * 0.06f))
}

/** The shaft of the lever, tapering from the pivot out to the knob. */
private fun DrawScope.drawLever(from: Offset, fromRadius: Float, to: Offset, toRadius: Float) {
    val path = Path().apply {
        moveTo(from.x - fromRadius, from.y)
        lineTo(to.x - toRadius, to.y)
        lineTo(to.x + toRadius, to.y)
        lineTo(from.x + fromRadius, from.y)
        close()
    }
    val shading = Brush.horizontalGradient(
        listOf(Color(0xFF6D747A), Color(0xFFF4F6F7), Color(0xFF737A80)),
        startX = from.x - toRadius,
        endX = from.x + toRadius,
    )
    drawCircle(shading, fromRadius, from)
    drawPath(path, shading)
}
