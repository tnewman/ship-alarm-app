package io.github.tnewman.shipalarm.app.ui

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.focusable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.unit.Dp
import io.github.tnewman.shipalarm.app.R
import kotlin.math.hypot

private val HOLD_KEYS = setOf(Key.Spacebar, Key.Enter, Key.NumPadEnter, Key.DirectionCenter)

/**
 * A red momentary push button in a knurled steel collar that reports how long it is held, by finger or
 * key. An accessibility click cannot be held, so it latches the button until the
 * next one.
 */
@Composable
fun PushButton(
    description: String,
    pressed: Boolean,
    onPressedChange: (Boolean) -> Unit,
    unit: Dp,
    modifier: Modifier = Modifier,
) {
    val report by rememberUpdatedState(onPressedChange)
    val travel by animateFloatAsState(
        targetValue = if (pressed) 1f else 0f,
        animationSpec = if (pressed) tween(50) else spring(dampingRatio = 0.9f, stiffness = 1500f),
        label = "button travel",
    )
    val state = stringResource(if (pressed) R.string.button_held else R.string.button_released)
    val action = stringResource(if (pressed) R.string.button_release else R.string.button_hold)

    val collar = painterResource(R.drawable.button_collar)
    var focused by remember { mutableStateOf(false) }
    val input = remember { ButtonInput { report(it) } }
    DisposableEffect(Unit) { onDispose(input::releaseKey) }

    Canvas(
        modifier
            .size(unit * 112)
            .semantics {
                role = Role.Button
                contentDescription = description
                stateDescription = state
                onClick(label = action) {
                    input.click(pressed)
                    true
                }
            }
            .onFocusChanged {
                focused = it.isFocused
                if (!it.isFocused) input.releaseKey()
            }
            .onKeyEvent { input.onKey(it.key, it.type) }
            .focusable()
            .graphicsLayer()
            // The collar never moves, so the cap has a layer of its own.
            .drawBehind { drawArtwork(collar, size.minDimension / 112f) }
            .graphicsLayer()
            .pointerInput(Unit) {
                awaitEachGesture {
                    val down = awaitFirstDown()
                    if (!isOnButton(down.position, size.width.toFloat())) return@awaitEachGesture
                    down.consume()
                    report(true)
                    try {
                        // Held until this finger lifts, wherever it slides to.
                        do {
                            val change = awaitPointerEvent().changes.firstOrNull { it.id == down.id }
                            change?.consume()
                        } while (change?.pressed == true)
                    } finally {
                        report(false) // also runs if the gesture is cancelled
                    }
                }
            }
    ) {
        val r = size.minDimension / 2
        drawCap(r, travel)
        if (focused) drawCircle(FocusColor, r * 0.98f, style = Stroke(r * 0.05f))
    }
}

/** The matte red cap, slightly dished. [travel] is 0 when out and 1 when pushed in. */
private fun DrawScope.drawCap(r: Float, travel: Float) {
    val capRadius = r * 0.65f
    // The cap stands above its base by `height`, which shrinks as it is pushed.
    val height = r * (0.06f - 0.05f * travel)
    val base = center + Offset(0f, r * 0.025f)
    val top = base - Offset(0f, height)
    fun shade(color: Color) = lerp(color, Color.Black, 0.14f * travel)

    val side = shade(Color(0xFF4A0F0C))
    drawCircle(side, capRadius, base)
    drawRect(side, Offset(top.x - capRadius, top.y), Size(capRadius * 2, height))

    // Darker above than below, as the inside of a shallow dish is.
    drawCircle(
        Brush.verticalGradient(
            listOf(shade(Color(0xFF7A1A16)), shade(Color(0xFF992720))),
            startY = top.y - capRadius,
            endY = top.y + capRadius,
        ),
        capRadius,
        top,
    )
    drawCircle(
        Brush.radialGradient(
            0.7f to Color.Transparent,
            1f to Color(0x30000000),
            center = top,
            radius = capRadius,
        ),
        capRadius,
        top,
    )
    // The collar's shadow falls further across the cap as it sinks.
    drawCircle(
        Brush.verticalGradient(
            listOf(Color.Black.copy(alpha = 0.25f + 0.3f * travel), Color.Transparent),
            startY = top.y - capRadius,
            endY = top.y - capRadius * (0.6f - 0.7f * travel),
        ),
        capRadius,
        top,
    )
    // rounded rim
    drawCircle(
        Brush.verticalGradient(
            0f to Color.White.copy(alpha = 0.32f * (1 - travel)),
            0.45f to Color.Transparent,
            1f to Color(0x30FFB0A8),
            startY = top.y - capRadius,
            endY = top.y + capRadius,
        ),
        capRadius - r * 0.012f,
        top,
        style = Stroke(r * 0.022f),
    )
}

/** Whether a touch in a square [width] wide lands on the round button inside it. */
internal fun isOnButton(touch: Offset, width: Float): Boolean {
    val fromCenter = touch - Offset(width / 2, width / 2)
    return hypot(fromCenter.x, fromCenter.y) <= width / 2
}

/** Turns keys and accessibility clicks into the button being held or released. */
internal class ButtonInput(private val report: (Boolean) -> Unit) {
    private var keyDown = false

    /** Reports whether the key is one that works the button. */
    fun onKey(key: Key, type: KeyEventType): Boolean {
        if (key !in HOLD_KEYS) return false
        if (type == KeyEventType.KeyUp) {
            releaseKey()
        } else if (type == KeyEventType.KeyDown && !keyDown) {
            keyDown = true
            report(true)
        }
        return true
    }

    /** For when the key's release will not arrive, such as after losing focus. */
    fun releaseKey() {
        if (keyDown) {
            keyDown = false
            report(false)
        }
    }

    /** A click cannot be held, so it flips whether the button is [pressed]. */
    fun click(pressed: Boolean) = report(!pressed)
}
