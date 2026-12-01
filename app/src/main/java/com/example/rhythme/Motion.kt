package com.example.rhythme

import android.provider.Settings
import androidx.compose.animation.core.LinearOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalContext

// "Live rhythm" motion: soft and short. Screen changes fade in 200 ms (ease-out), and elements
// breathe in time with the beat. Everything here is skipped when the phone's animations are off.

/** Duration of a screen change, in milliseconds. */
const val SCREEN_FADE_MS = 200

/** Peak scale of a beat pulse. */
private const val PULSE_PEAK = 1.03f

/** True when the person turned animations off (Settings > Accessibility > Remove animations). */
@Composable
fun rememberReduceMotion(): Boolean {
    val context = LocalContext.current
    return remember {
        Settings.Global.getFloat(context.contentResolver, Settings.Global.ANIMATOR_DURATION_SCALE, 1f) == 0f
    }
}

/**
 * Pulses to 1.03x and back once per beat at [bpm]: a quick swell on the beat, then a slow ease back.
 * Does nothing when [enabled] is false or when animations are off.
 */
@Composable
fun Modifier.beatPulse(bpm: Int, enabled: Boolean = true): Modifier {
    if (!enabled || bpm <= 0 || rememberReduceMotion()) return this
    val beatMs = (60000 / bpm).coerceAtLeast(200)
    val transition = rememberInfiniteTransition(label = "beat")
    val scale = transition.animateFloat(
        initialValue = 1f,
        targetValue = PULSE_PEAK,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = beatMs / 2, easing = LinearOutSlowInEasing),
            repeatMode = RepeatMode.Reverse,
        ),
        label = "beatScale",
    )
    return this.graphicsLayer {
        val s = scale.value // read in the draw phase: no recomposition per frame
        scaleX = s
        scaleY = s
    }
}
