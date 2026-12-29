package io.github.tnewman.shipalarm.app.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.unit.Dp
import io.github.tnewman.shipalarm.app.R

/**
 * A red lamp in a steel bezel. It has no semantics, because the controls already
 * announce their own states.
 */
@Composable
fun IndicatorLight(lit: Boolean, unit: Dp, modifier: Modifier = Modifier) {
    val lamp = painterResource(
        if (lit) R.drawable.indicator_lit else R.drawable.indicator_unlit,
    )
    Canvas(modifier.size(unit * 24)) { drawArtwork(lamp, size.minDimension / 24f) }
}
