package io.github.tnewman.shipalarm.app.ui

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
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathOperation
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.lerp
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
import io.github.tnewman.shipalarm.app.R
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.sin
import kotlin.math.sqrt
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.launch

private const val SWING = 1.0f // radians either side of straight out
private const val LEVER_LENGTH = 46f // panel units
private const val LIGHT_ANGLE = -1.9f // radians, clockwise from 3 o'clock

/** A bat-handle toggle switch: up is on, down is off. Tap it or drag the handle. */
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

    // Snaps over, with hardly any wobble.
    LaunchedEffect(on, dragging) {
        if (!dragging) {
            lever.animateTo(
                if (on) 1f else -1f,
                spring(dampingRatio = 0.75f, stiffness = 900f),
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
            // Only the handle moves, so it has a layer of its own.
            .drawBehind {
                val u = size.width / 108f
                drawMount(u)
                val style = TextStyle(
                    color = Color(0xFFF1EEE2),
                    fontSize = (11 * u).toSp(),
                    fontWeight = FontWeight.Bold,
                    letterSpacing = (1 * u).toSp(),
                )
                for ((text, y) in listOf(onText to 10 * u, offText to 146 * u)) {
                    val layout = measurer.measure(text, style)
                    drawText(
                        layout,
                        topLeft = Offset(
                            center.x - layout.size.width / 2f,
                            y - layout.size.height / 2f,
                        ),
                    )
                }
            }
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
        drawHandle(u, lever.value)

        if (focused) {
            val outset = Offset(4 * u, 4 * u)
            drawRoundRect(
                FocusColor, Offset(22 * u, 22 * u) - outset, Size(72 * u, 120 * u),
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

/** The mounting plate, with the nut and threaded bushing the handle comes out of. */
private fun DrawScope.drawMount(u: Float) {
    val topLeft = Offset(22 * u, 22 * u)
    val plate = Size(64 * u, 112 * u)
    val corner = CornerRadius(6 * u)
    for (spread in 1..3) {
        drawRoundRect(
            Color(0x1A000000),
            topLeft + Offset(-spread * 0.5f * u, (2 - spread * 0.5f) * u),
            Size(plate.width + spread * u, plate.height + spread * u),
            corner,
        )
    }
    drawRoundRect(
        Brush.verticalGradient(listOf(Color(0xFF8B9399), Color(0xFF687076))),
        topLeft, plate, corner,
    )
    drawRoundRect(
        Brush.verticalGradient(
            listOf(Color(0x66FFFFFF), Color(0x40000000)),
            startY = topLeft.y,
            endY = topLeft.y + plate.height,
        ),
        topLeft, plate, corner,
        style = Stroke(0.8f * u),
    )
    drawScrew(Offset(center.x, 30 * u), 3.2f * u, angle = 20f)
    drawScrew(Offset(center.x, 126 * u), 3.2f * u, angle = -55f)

    drawSoftShadow(center + Offset(u, 2.5f * u), 17 * u, 3 * u, alpha = 0.45f)
    drawHexNut(center, 18 * u)

    // threaded bushing
    drawSoftShadow(center + Offset(0.5f * u, u), 11.5f * u, 1.5f * u, alpha = 0.5f)
    drawCircle(machined(center, Color(0xFFE1E5E8), Color(0xFF5A6066)), 11.5f * u)
    for (radius in listOf(10f, 8.6f, 7.2f)) {
        drawCircle(Color(0x70000000), radius * u, style = Stroke(0.5f * u))
        drawCircle(Color(0x40FFFFFF), (radius - 0.5f) * u, style = Stroke(0.4f * u))
    }
    drawCircle(Color(0xFF121416), 5.8f * u)
}

/** A thin nut: a flat face with six bevels, each lit according to where it faces. */
private fun DrawScope.drawHexNut(center: Offset, radius: Float) {
    fun corner(i: Int, distance: Float): Offset {
        val a = Math.PI.toFloat() / 3 * i
        return center + Offset(distance * cos(a), distance * sin(a))
    }

    val face = Path()
    repeat(6) { i ->
        val bevel = Path().apply {
            moveTo(corner(i, radius))
            lineTo(corner(i + 1, radius))
            lineTo(corner(i + 1, radius * 0.84f))
            lineTo(corner(i, radius * 0.84f))
            close()
        }
        // 1 faces the light, from above and a little left; -1 faces away.
        val facing = cos(Math.PI.toFloat() / 3 * (i + 0.5f) - LIGHT_ANGLE)
        drawPath(bevel, lerp(Color(0xFF3B4045), Color(0xFFD8DCDF), (facing + 1) / 2))
        if (i == 0) face.moveTo(corner(i, radius * 0.84f)) else face.lineTo(corner(i, radius * 0.84f))
    }
    face.close()
    drawPath(face, machined(center, Color(0xFFBDC3C7), Color(0xFF686F75)))
}

private fun Path.moveTo(point: Offset) = moveTo(point.x, point.y)

private fun Path.lineTo(point: Offset) = lineTo(point.x, point.y)

/**
 * The handle seen from the front, at [position] from -1 (down) to 1 (up): it
 * looks shorter and its end larger while it points towards the viewer.
 */
private fun DrawScope.drawHandle(u: Float, position: Float) {
    val angle = position * SWING
    val outward = cos(angle)
    val tip = center - Offset(0f, LEVER_LENGTH * u * sin(angle))
    val rootRadius = 4.2f * u
    val tipRadius = (7f + 1.5f * outward) * u

    // The further the end stands out from the plate, the further its shadow.
    val drop = (4f + 8f * outward) * u
    val shadow = taperedRod(
        center + Offset(u, 2 * u), rootRadius,
        tip + Offset(drop * 0.5f, drop), tipRadius,
    )
    for (spread in 1..4) {
        drawPath(shadow, Color(0x12000000), style = Stroke(spread * 1.8f * u, join = StrokeJoin.Round))
    }
    drawPath(shadow, Color(0x38000000))

    drawPath(taperedRod(center, rootRadius, tip, tipRadius), Color(0xFF2E3236), style = Stroke(1.2f * u))
    // Narrower and lighter layers, shifted towards the light, round it off.
    val layers = 12
    for (layer in 0 until layers) {
        val inward = layer / layers.toFloat()
        val width = 1 - inward
        val shift = Offset(-0.4f * inward, -0.15f * inward)
        val color = if (inward < 0.7f) {
            lerp(Color(0xFF4C5257), Color(0xFFB9C0C5), inward / 0.7f)
        } else {
            lerp(Color(0xFFB9C0C5), Color(0xFFF4F6F7), (inward - 0.7f) / 0.3f)
        }
        drawPath(
            taperedRod(
                center + shift * rootRadius, rootRadius * width,
                tip + shift * tipRadius, tipRadius * width,
            ),
            color,
        )
    }
}

/** The outline of a rod between two round ends, one above the other. */
private fun taperedRod(from: Offset, fromRadius: Float, to: Offset, toRadius: Float): Path {
    val rod = Path().apply { addOval(Rect(to, toRadius)) }
    val length = (to - from).getDistance()
    // Seen end on, the far end hides the rest.
    if (length <= abs(toRadius - fromRadius)) return rod

    val along = (to - from) / length
    val across = Offset(-along.y, along.x)
    val lean = (toRadius - fromRadius) / length
    val side = sqrt(1 - lean * lean)
    val left = across * side - along * lean
    val right = -across * side - along * lean
    val shaft = Path().apply {
        moveTo(from + left * fromRadius)
        lineTo(to + left * toRadius)
        lineTo(to + right * toRadius)
        lineTo(from + right * fromRadius)
        close()
    }
    val root = Path().apply { addOval(Rect(from, fromRadius)) }
    return Path.combine(PathOperation.Union, Path.combine(PathOperation.Union, rod, shaft), root)
}
