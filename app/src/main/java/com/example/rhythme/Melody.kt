package com.example.rhythme

import androidx.annotation.StringRes
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.setValue
import kotlin.random.Random

// The melody the practice plays, note by note. It always starts as the plain scale, step by step,
// so the player can get to know it. As the player's rhythm settles (MusicLevel) the melody opens up,
// one musical technique at a time, the way players really play a scale:
//   level 1: now and then an arpeggio (the chord's notes one after another)
//   level 2: also inversions (one chord note an octave lower, played first)
//   level 3: also octave moves (past the top, echo, peak, low close), about once per pass
// When the rhythm slips the music steps back down gently (MusicLevel), so the melody never
// distracts from the rhythm, which is what the app teaches.

/** A technique heard in the melody: its name is shown by the scale diagram while it plays. */
enum class Technique(@StringRes val nameRes: Int) {
    ARPEGGIO(R.string.tech_arpeggio),
    INVERSION(R.string.tech_inversion),
    PAST_TOP(R.string.tech_past_top),
    ECHO(R.string.tech_echo),
    PEAK(R.string.tech_peak),
    LOW_CLOSE(R.string.tech_low_close)
}

/**
 * The note playing now, for the scale diagram: [semi] semitones from the starting note (may be
 * below it or past the octave), the [technique] it belongs to and the notes of that figure.
 */
/**
 * The note sounding now. [rhythm]: how long it lasts in the music being played, for the staff to
 * write it with its value (null: unknown, e.g. a preview).
 */
data class LiveNote(val semi: Int, val technique: Technique?, val figure: List<Int>, val rhythm: NoteRhythm? = null)

/**
 * A note's length in quarters (note + its rest), and whether the rhythm just changed with it:
 * +1 faster (shorter than the note before / the chosen note), -1 slower, 0 the same.
 */
data class NoteRhythm(val quarters: Float, val change: Int)

const val MUSIC_LEVELS = 3

private const val GOOD_TO_RISE = 4     // good holds in a row open the music one level
private const val MISSES_TO_LOSE = 4   // misses in a row: the rhythm is lost, back to the plain scale
private const val RECENT = 4           // two misses among the last four step down one level

/**
 * How rich the melody may be, 0 (plain scale) .. [MUSIC_LEVELS]. Forgiving: one miss changes
 * nothing; a couple of close misses step down one level; only losing the rhythm altogether
 * (several misses in a row) goes back to the plain scale. Good holds climb back up, one level at
 * a time. Kept apart from the fading aids, and gentler than them.
 */
class MusicLevel {
    var level by mutableIntStateOf(0)
        private set
    private var goodRun = 0
    private var missRun = 0
    private var steppedDown = false
    private val recent = ArrayDeque<Boolean>()

    fun reset() {
        level = 0
        goodRun = 0
        missRun = 0
        steppedDown = false
        recent.clear()
    }

    fun onHold(good: Boolean) {
        recent.addLast(good)
        while (recent.size > RECENT) recent.removeFirst()
        if (good) {
            missRun = 0
            steppedDown = false
            if (++goodRun >= GOOD_TO_RISE) {
                goodRun = 0
                if (level < MUSIC_LEVELS) level++
            }
            return
        }
        goodRun = 0
        missRun++
        when {
            missRun >= MISSES_TO_LOSE -> { level = 0; recent.clear() }
            !steppedDown && recent.count { !it } >= 2 && level > 0 -> { level--; steppedDown = true }
        }
    }
}

/**
 * Walks the scale up and down and, by the level, weaves techniques into the walk. [next] gives the
 * next note in semitones from the starting note; [current] tells the diagram what is playing.
 */
class MelodyWalker(private val rnd: Random = Random) {
    private var walk = 0                       // the plain walk's step (as Scale.indexAt counts)
    private val queue = ArrayDeque<Pair<Int, Technique>>()
    private var figure: List<Int> = emptyList()
    private var plainSince = 0                 // plain notes since the last figure
    private var octaveUsedInPass = false
    private var lastPass = 0
    private val lastPlain = ArrayDeque<Int>()  // the last few plain notes, for the echo

    var current: LiveNote? = null
        private set

    /** Where the plain walk began in this key: 0 = the root going up, the top = coming down from it. */
    private var startWalk = 0
    /** The free walk (FreeMelody.kt): up and back a little, in phrases, like a tune. */
    private val free = FreeMelody(rnd)
    /** The improvisation's style, for the free walk. */
    var style: ImprovStyle get() = free.style; set(v) { free.style = v }

    /** Back to the start; [fromTop]: from the top of [scale] going down (a key that changed at the top). */
    fun reset(fromTop: Boolean = false, scale: Scale? = null) {
        walk = if (fromTop && scale != null && scale.semitones.size >= 2) scale.semitones.size - 1 else 0
        startWalk = walk
        free.reset(walk)
        queue.clear()
        figure = emptyList()
        plainSince = 0
        octaveUsedInPass = false
        lastPass = 0
        lastPlain.clear()
        current = null
    }

    /**
     * The player tapped a note of the scale on the diagram: the walk goes on from it, the [index]-th
     * note of the scale, upward (the top note turns back down). Any figure under way is dropped.
     */
    fun jumpTo(scale: Scale, index: Int) {
        if (scale.semitones.isEmpty()) return
        val top = scale.semitones.size - 1
        walk = (walk / scale.period()) * scale.period() + index.coerceIn(0, top)
        free.jumpTo(index.coerceIn(0, top))
        queue.clear()
        figure = emptyList()
        plainSince = 0
        lastPlain.clear()
    }

    private fun Scale.half(): Int = (semitones.size - 1).coerceAtLeast(1)

    /** The free walk's next note (no figures there: the tune itself is the variety). */
    fun nextFree(scale: Scale): Int {
        if (scale.semitones.size < 2) {
            current = LiveNote(0, null, emptyList())
            return 0
        }
        queue.clear()
        figure = emptyList()
        val semi = scale.semitones[free.next(scale).coerceIn(scale.semitones.indices)]
        current = LiveNote(semi, null, emptyList())
        return semi
    }

    /** Free walk: the note just played ended a phrase, after at least [phrases] phrases in this key. */
    fun freePhraseDone(phrases: Int): Boolean = free.phraseEnded && free.phrases >= phrases

    /** Free walk: the phrase ended on the high root (the next key starts from its top). */
    fun freeAtTop(scale: Scale): Boolean = scale.semitones.size >= 2 && free.idx == scale.semitones.size - 1

    /**
     * Just at a turn of the walk (its top or bottom note has sounded, no figure under way), after at
     * least [halves] ways up or down in this key. Null when the scale has no turns (one note).
     */
    fun atTurn(scale: Scale, halves: Int): Boolean? {
        if (scale.semitones.size < 2) return null
        val done = walk - startWalk
        return queue.isEmpty() && done >= halves * scale.half() + 1 && (done - 1) % scale.half() == 0
    }

    /** Plain notes left to the next turn that may change the key (for "near the end"). */
    fun stepsToTurn(scale: Scale, halves: Int): Int {
        val target = halves * scale.half() + 1
        val done = walk - startWalk
        return if (done < target) target - done else Math.floorMod(1 - done, scale.half())
    }

    /** The note just sounded was the top of the scale (the walk turns down there). */
    fun justAtTop(scale: Scale): Boolean = scale.semitones.size >= 2 && walk > 0 && scale.indexAt(walk - 1) == scale.semitones.size - 1

    /** Semitones of the [step]-th note of the plain walk, up the scale, back down and around. */
    private fun Scale.at(step: Int): Int = semitones[indexAt(step)]

    private fun Scale.period(): Int = if (semitones.size < 2) 1 else 2 * (semitones.size - 1)

    private fun goingUp(scale: Scale, step: Int): Boolean = (step % scale.period()) < scale.semitones.size - 1

    /**
     * The next note. [level] from [MusicLevel]; [canUp] / [canDown]: an octave higher / lower is
     * still in range; [nearEnd]: the last notes before the key changes or the pass ends.
     */
    fun next(scale: Scale, level: Int, canUp: Boolean, canDown: Boolean, nearEnd: Boolean): Int {
        queue.removeFirstOrNull()?.let { (semi, tech) ->
            current = LiveNote(semi, tech, figure)
            if (queue.isEmpty()) plainSince = 0
            return semi
        }
        if (scale.semitones.size < 2) {
            current = LiveNote(0, null, emptyList())
            return 0
        }
        val pass = walk / scale.period()
        if (pass != lastPass) { lastPass = pass; octaveUsedInPass = false }
        val top = scale.semitones.size - 1
        val idx = scale.indexAt(walk)
        val up = goingUp(scale, walk)

        if (level > 0 && plainSince >= 2) {
            val planned = plan(scale, level, idx, top, up, canUp, canDown, nearEnd)
            if (planned != null) {
                figure = planned.map { it.first }
                queue.addAll(planned)
                return next(scale, 0, canUp, canDown, nearEnd)
            }
        }
        val semi = scale.at(walk++)
        plainSince++
        lastPlain.addLast(semi)
        while (lastPlain.size > 3) lastPlain.removeFirst()
        figure = emptyList()
        current = LiveNote(semi, null, emptyList())
        return semi
    }

    private fun plan(
        scale: Scale, level: Int, idx: Int, top: Int, up: Boolean,
        canUp: Boolean, canDown: Boolean, nearEnd: Boolean
    ): List<Pair<Int, Technique>>? {
        // Level 3: an octave move, about once per pass, chosen among the ones that fit right now
        if (level >= 3 && !octaveUsedInPass && rnd.nextFloat() < 0.3f) {
            val moves = ArrayList<() -> List<Pair<Int, Technique>>>()
            // Past the top: at the octave, instead of turning back, on into the next octave and back
            if (idx == top && canUp && scale.semitones.size >= 4) moves += {
                val s = scale.semitones
                walk += 1 // the top note is the figure's first; then the walk goes down as usual
                listOf(12, 12 + s[1], 12 + s[2], 12 + s[1], 12).map { it to Technique.PAST_TOP }
            }
            // Echo: the last few notes again, an octave up (or down at the top of the range)
            if (lastPlain.size >= 3 && (canUp || canDown)) moves += {
                val shift = if (canUp) 12 else -12
                lastPlain.map { (it + shift) to Technique.ECHO }
            }
            // Peak: near the end, a flight an octave up for a moment, then down again
            if (nearEnd && canUp) moves += {
                val a = scale.at(walk) + 12
                val b = scale.at(walk + 1) + 12
                walk += 2
                listOf(a to Technique.PEAK, b to Technique.PEAK)
            }
            // Low close: near the end, on the starting note, sound it an octave below
            if (nearEnd && idx == 0 && canDown) moves += {
                walk += 1
                listOf(-12 to Technique.LOW_CLOSE)
            }
            if (moves.isNotEmpty()) {
                octaveUsedInPass = true
                return moves.random(rnd)()
            }
        }
        // A chord on this step: every other note of the walk, while it goes one way (no turn inside)
        val chordFits = if (up) idx + 4 <= top else idx - 4 >= 0
        if (!chordFits) return null
        // Level 2: an inversion of the chord on this step: its top note an octave away, played first
        if (level >= 2 && rnd.nextFloat() < 0.18f) {
            val a = scale.at(walk)
            val b = scale.at(walk + 2)
            val c = scale.at(walk + 4)
            walk += 3 // then the walk goes on from the chord's middle
            val first = if (up) c - 12 else c + 12
            return listOf(first, a, b).map { it to Technique.INVERSION }
        }
        // Level 1: an arpeggio, every other step of the walk (the chord's notes)
        if (rnd.nextFloat() < 0.22f) {
            val notes = listOf(scale.at(walk), scale.at(walk + 2), scale.at(walk + 4))
            walk += 5
            return notes.map { it to Technique.ARPEGGIO }
        }
        return null
    }
}
