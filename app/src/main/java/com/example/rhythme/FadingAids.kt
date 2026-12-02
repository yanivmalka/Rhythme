package com.example.rhythme

import androidx.annotation.StringRes
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import kotlin.math.roundToInt

/**
 * The cues that help the player keep the rhythm. Each one can fade away while the player keeps
 * the rhythm well (like the fog in the two-player game), so the player learns to carry it alone.
 * [stage]: the order of the automatic mode — first the light and the pulse on the graph, then the
 * metronome, last the vibration and the sound.
 */
enum class Aid(val key: String, @StringRes val nameRes: Int, val stage: Int) {
    LIGHT("light", R.string.aid_light, 0),
    PULSE("pulse", R.string.aid_pulse, 0),
    METRONOME("metronome", R.string.aid_metronome, 1),
    VIBRATION("vibration", R.string.aid_vibration, 2),
    SOUND("sound", R.string.aid_sound, 2)
}

private const val FADE_STEP = 0.2f    // chosen aids: five good holds in a row and they are gone
private const val AUTO_STEP = 0.25f   // automatic: four good holds take one stage away
private const val RECENT_HOLDS = 5
private const val MISSES_FOR_HELP = 3 // this many misses among the last five holds bring the aids back at once
private const val RECOVERY_GOOD = 2   // good holds with the aids back, then the fading picks up where it was

/**
 * How strong each aid is now, 1 = full, 0 = gone. Adaptive: good holds fade the aids; when the
 * player loses the rhythm (3 misses out of the last 5 holds) every aid comes back at once for a
 * short recovery, and after a couple of good holds the aids return to where they had faded to
 * (one step back up), without having to earn the whole streak again.
 */
class AidFader {
    private val levels = Aid.entries.associateWith { mutableFloatStateOf(1f) }
    private val recent = ArrayDeque<Boolean>()
    private var saved: Map<Aid, Float>? = null
    private var recoveryGood = 0

    /** The aids are back in full for a moment, to help the player find the rhythm again. */
    var recovering by mutableStateOf(false)
        private set

    fun level(a: Aid): Float = levels.getValue(a).floatValue

    /** Average strength of the [fading] aids, for the little status line (1 when none fades). */
    fun average(fading: Set<Aid>): Float = if (fading.isEmpty()) 1f else fading.map { level(it) }.average().toFloat()

    val anyFaded: Boolean get() = Aid.entries.any { level(it) < 1f }

    /** Everything back in full, and the count starts over (new tempo, idle, Play). */
    fun reset() {
        Aid.entries.forEach { set(it, 1f) }
        recent.clear()
        saved = null
        recoveryGood = 0
        recovering = false
    }

    /** An aid the player no longer wants to fade comes back in full. */
    fun restore(a: Aid) {
        set(a, 1f)
        saved = saved?.plus(a to 1f)
    }

    /**
     * One counted hold. [good]: on the beat and the right length. [fading]: the aids that may fade;
     * [auto]: they fade one stage after another instead of all together.
     */
    fun onHold(good: Boolean, fading: Set<Aid>, auto: Boolean) {
        recent.addLast(good)
        while (recent.size > RECENT_HOLDS) recent.removeFirst()
        if (recovering) {
            if (!good) { recoveryGood = 0; return }
            if (++recoveryGood >= RECOVERY_GOOD) {
                // Back to where the fading was, one step gentler
                saved?.forEach { (a, v) -> set(a, if (a in fading) v + FADE_STEP else 1f) }
                saved = null
                recovering = false
                recent.clear()
            }
            return
        }
        if (good) {
            fadeStep(fading, auto)
            return
        }
        if (anyFaded && recent.count { !it } >= MISSES_FOR_HELP) {
            saved = Aid.entries.associateWith { level(it) }
            Aid.entries.forEach { set(it, 1f) }
            recovering = true
            recoveryGood = 0
        }
    }

    private fun fadeStep(fading: Set<Aid>, auto: Boolean) {
        if (auto) {
            // The first stage that still has something left, of the aids that may fade
            val stage = fading.filter { level(it) > 0f }.minOfOrNull { it.stage } ?: return
            fading.filter { it.stage == stage }.forEach { set(it, level(it) - AUTO_STEP) }
        } else {
            fading.forEach { set(it, level(it) - FADE_STEP) }
        }
    }

    private fun set(a: Aid, v: Float) {
        // Whole steps of 5%, so a level reaches exactly 0 and 1
        levels.getValue(a).floatValue = (v.coerceIn(0f, 1f) * 20).roundToInt() / 20f
    }
}
