package com.example.rhythme

import androidx.annotation.StringRes
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue

/**
 * The cues that help the player keep the rhythm. Each one can fade away while the player keeps
 * the rhythm well (like the fog in the two-player game), so the player learns to carry it alone.
 * [stage]: the order of the automatic mode — first the light and the pulse on the graph, then the
 * metronome, last the vibration and the sound.
 *
 * Every aid fades through [FADE_STAGES] stages, each one its own way:
 * - light: dimmer → no glow while holding, only the flash at a note's start → a faint flash → none
 * - pulse (the graph): fainter → fog hides the far half of what's coming → only the next note
 *   shows → the wave is gone (your own presses still draw)
 * - metronome: quieter → only beat 1 of each bar → beat 1 every other bar, softly → silent
 * - vibration: weaker → no buzz while holding, only the taps → only beat 1 and the note starts → none
 * - note sound: 60% → 40% → 20% → silent
 */
enum class Aid(val key: String, @StringRes val nameRes: Int, val stage: Int) {
    LIGHT("light", R.string.aid_light, 0),
    PULSE("pulse", R.string.aid_pulse, 0),
    METRONOME("metronome", R.string.aid_metronome, 1),
    VIBRATION("vibration", R.string.aid_vibration, 2),
    SOUND("sound", R.string.aid_sound, 2)
}

/** Stages from full (0) to gone. */
const val FADE_STAGES = 4

/** How many good holds in a row take an aid one stage further into the fog. */
enum class FadePace(@StringRes val nameRes: Int, val holdsPerStage: Int) {
    GENTLE(R.string.fade_pace_gentle, 6),
    STEADY(R.string.fade_pace_steady, 4),
    BRAVE(R.string.fade_pace_brave, 2)
}

private const val RECENT_HOLDS = 5
private const val MISSES_FOR_HELP = 3 // this many misses among the last five holds bring the aids back at once
private const val RECOVERY_GOOD = 2   // good holds with the aids back, then the fading picks up (a stage gentler)

/** Strength of a sound / vibration / light at each stage (the stages' own tricks come on top). */
private val STAGE_LEVEL = floatArrayOf(1f, 0.6f, 0.4f, 0.2f, 0f)

/**
 * How far each aid has faded. Adaptive: a run of good holds (by [FadePace]) takes the aids one
 * stage further; a miss starts the run over. When the player loses the rhythm (3 misses out of
 * the last 5 holds) every aid comes back at once for a short recovery, and after a couple of good
 * holds the aids return to where they had faded to, one stage gentler — without having to earn
 * the whole way again.
 */
class AidFader {
    private val stages = Aid.entries.associateWith { mutableIntStateOf(0) }
    private val recent = ArrayDeque<Boolean>()
    private var saved: Map<Aid, Int>? = null
    private var recoveryGood = 0
    private var run = 0

    /** The aids are back in full for a moment, to help the player find the rhythm again. */
    var recovering by mutableStateOf(false)
        private set

    /** Good holds so far toward the next stage (for the little progress dots). */
    var runSoFar by mutableIntStateOf(0)
        private set

    /** 0 = full … [FADE_STAGES] = gone. */
    fun stage(a: Aid): Int = stages.getValue(a).intValue

    /** Strength 1..0 at the aid's stage. */
    fun level(a: Aid): Float = STAGE_LEVEL[stage(a)]

    /** How far the [fading] aids have gone into the fog, 0..1. */
    fun fogDepth(fading: Set<Aid>): Float =
        if (fading.isEmpty()) 0f else fading.sumOf { stage(it) }.toFloat() / (fading.size * FADE_STAGES)

    val anyFaded: Boolean get() = Aid.entries.any { stage(it) > 0 }

    /** Everything back in full, and the count starts over (new tempo, idle, Play). */
    fun reset() {
        Aid.entries.forEach { set(it, 0) }
        recent.clear()
        saved = null
        recoveryGood = 0
        setRun(0)
        recovering = false
    }

    /** An aid the player no longer wants to fade comes back in full. */
    fun restore(a: Aid) {
        set(a, 0)
        saved = saved?.plus(a to 0)
    }

    /**
     * One counted hold. [good]: on the beat and the right length. [fading]: the aids that may fade;
     * [auto]: they fade one group after another instead of all together.
     */
    fun onHold(good: Boolean, fading: Set<Aid>, auto: Boolean, pace: FadePace) {
        recent.addLast(good)
        while (recent.size > RECENT_HOLDS) recent.removeFirst()
        if (recovering) {
            if (!good) { recoveryGood = 0; return }
            if (++recoveryGood >= RECOVERY_GOOD) {
                saved?.forEach { (a, v) -> set(a, if (a in fading) v - 1 else 0) }
                saved = null
                recovering = false
                recent.clear()
                setRun(0)
            }
            return
        }
        if (good) {
            setRun(run + 1)
            if (run >= pace.holdsPerStage) {
                setRun(0)
                deeper(fading, auto)
            }
            return
        }
        setRun(0) // a miss: the run toward the next stage starts over
        if (anyFaded && recent.count { !it } >= MISSES_FOR_HELP) {
            saved = Aid.entries.associateWith { stage(it) }
            Aid.entries.forEach { set(it, 0) }
            recovering = true
            recoveryGood = 0
        }
    }

    private fun deeper(fading: Set<Aid>, auto: Boolean) {
        if (auto) {
            // The first group that still has a stage to go
            val group = fading.filter { stage(it) < FADE_STAGES }.minOfOrNull { it.stage } ?: return
            fading.filter { it.stage == group }.forEach { set(it, stage(it) + 1) }
        } else {
            fading.forEach { set(it, stage(it) + 1) }
        }
    }

    private fun setRun(v: Int) { run = v; runSoFar = v }

    private fun set(a: Aid, v: Int) {
        stages.getValue(a).intValue = v.coerceIn(0, FADE_STAGES)
    }
}
