package com.shipalarm.app.ui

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
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.unit.Dp
import com.shipalarm.app.R
import kotlin.math.hypot

private val HOLD_KEYS = setOf(Key.Spacebar, Key.Enter, Key.NumPadEnter, Key.DirectionCenter)

/**
 * A large red momentary button that reports how long it is held, by finger or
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
        animationSpec = if (pressed) tween(50) else spring(dampingRatio = 0.45f, stiffness = 900f),
        label = "button travel",
    )
    val state = stringResource(if (pressed) R.string.button_held else R.string.button_released)
    val action = stringResource(if (pressed) R.string.button_release else R.string.button_hold)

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
        // bezel
        drawCircle(Color(0x66000000), r * 0.98f, center + Offset(0f, r * 0.05f))
        drawCircle(steel(center.y - r, center.y + r), r * 0.96f)
        drawCircle(Color(0xFF5C636A), r * 0.80f, style = Stroke(r * 0.03f))
        drawCircle(
            Brush.verticalGradient(
                listOf(Color(0xFF0C0E10), Color(0xFF3A4046)),
                startY = center.y - r * 0.77f,
                endY = center.y + r * 0.77f,
            ),
            r * 0.77f,
        )

        // The cap stands above its base by `height`, which shrinks as it is pushed.
        val capRadius = r * 0.66f
        val height = r * (0.15f - 0.12f * travel)
        val base = center + Offset(0f, r * 0.06f)
        val top = base - Offset(0f, height)

        drawCircle(
            Color(0x88000000),
            capRadius * 1.03f,
            base + Offset(0f, height * 0.5f),
        )
        val side = Color(0xFF7A0D0B)
        drawCircle(side, capRadius, base)
        drawRect(side, Offset(top.x - capRadius, top.y), Size(capRadius * 2, height))
        drawCircle(
            Brush.radialGradient(
                listOf(
                    lerp(Color(0xFFFF6A5A), Color(0xFFD9372C), travel),
                    lerp(Color(0xFFD9251C), Color(0xFFAC1812), travel),
                    lerp(Color(0xFF9E120E), Color(0xFF7E0D0A), travel),
                ),
                center = top - Offset(capRadius * 0.25f, capRadius * 0.35f),
                radius = capRadius * 1.5f,
            ),
            capRadius,
            top,
        )
        drawCircle(Color(0x40FFFFFF), capRadius * 0.93f, top, style = Stroke(r * 0.02f))
        drawOval(
            Brush.verticalGradient(
                listOf(Color(0x90FFFFFF), Color(0x00FFFFFF)),
                startY = top.y - capRadius * 0.82f,
                endY = top.y - capRadius * 0.25f,
            ),
            topLeft = top - Offset(capRadius * 0.6f, capRadius * 0.82f),
            size = Size(capRadius * 1.2f, capRadius * 0.6f),
        )

        if (focused) drawCircle(FocusColor, r * 0.98f, style = Stroke(r * 0.05f))
    }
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
