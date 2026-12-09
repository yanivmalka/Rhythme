package com.example.rhythme

import kotlin.random.Random

// A free walk in the scale: not only up to the top and down again, but going up and back a little,
// turning midway, the way a tune moves. It keeps the common rules of melody writing:
// - Mostly steps to the next note of the scale; now and then a leap (a third or a fourth), and after
//   a leap a step back the other way (the gap is filled).
// - The line turns now and then before reaching the end (a partial run up and back), and turns at
//   the ends of the scale.
// - A note is sometimes repeated, never more than twice.
// - It moves in phrases of 6 to 10 notes. A phrase comes to rest on a stable note: the root (low or
//   high) or the fifth; the last notes steer toward it by step.
// - A new phrase often repeats the shape of the one before from another note (a sequence), so the
//   ear recognises it.
// - A tune that came out well (a phrase that came home to the root) is kept for a while and played
//   again soon, note for note when it can start from the same note, else from where the line is:
//   the ear meets it again and it becomes the piece's own tune, even across a change of key.
// - The improvisation's style (ImprovStyle) sets how often notes repeat, turn and leap, the
//   phrases' length, how often shapes and tunes come back, and whether each tune is said twice.
// The key may change only where a phrase comes to rest (PlayScreen: changeDue).

/** A phrase kept to be played again: where it began (index into the scale) and its moves. */
private class Motif(val start: Int, val moves: List<Int>, val born: Int) { var uses = 0 }

internal class FreeMelody(private val rnd: Random = Random) {
    /** Index into the scale's notes (0 = root … top = the octave above). */
    var idx = 0
        private set
    private var dir = 1
    private var afterLeap = 0          // the last move was a leap this way: next a step back
    private var repeats = 0
    private var phraseNote = 0
    private var phraseLen = 8
    private var target = 0             // where the phrase comes to rest
    private var shape: List<Int> = emptyList()      // the moves of the last phrase
    private val moves = ArrayList<Int>()            // the moves of this phrase
    private var sequence: List<Int>? = null         // this phrase repeats this shape
    /** The note just played ended a phrase (it rests on a stable note). */
    var phraseEnded = false
        private set
    /** Phrases finished in this key. */
    var phrases = 0
        private set
    private var started = false
    // Tunes kept to come back (they survive a change of key: the moves are steps of the scale)
    private val motifs = ArrayList<Motif>()
    private var phraseCount = 0       // phrases ever played (the motifs' clock)
    private var phraseStart = 0       // where this phrase began
    private var recalling: Motif? = null
    /** The style of the improvisation (set by the screen). */
    var style = ImprovStyle.FREE
    private var pairNext = false      // the phrase just ended is said again (a style in pairs)
    private var pairing = false       // this phrase is that second time

    fun reset(startIdx: Int) {
        idx = startIdx
        dir = if (startIdx == 0) 1 else -1
        afterLeap = 0
        repeats = 0
        phraseNote = 0
        phrases = 0
        phraseEnded = false
        shape = emptyList()
        moves.clear()
        sequence = null
        started = false
    }

    /** The player tapped a note: the tune goes on from there, in a new phrase. */
    fun jumpTo(index: Int) {
        idx = index
        phraseNote = 0
        moves.clear()
        sequence = null
        started = true
    }

    /** Stable notes to end a phrase on: the root, low and high, and the fifth if the scale has one. */
    private fun stableTargets(scale: Scale): List<Int> {
        val top = scale.semitones.size - 1
        val fifth = scale.semitones.indexOf(7)
        return listOfNotNull(0, top, fifth.takeIf { it > 0 })
    }

    /** The moves of [m] from [from] stay inside the scale (0..[top]). */
    private fun fits(m: List<Int>, from: Int, top: Int): Boolean {
        var p = from
        return m.all { p += it; p in 0..top }
    }

    private fun newPhrase(scale: Scale, mayRecall: Boolean = true) {
        phraseNote = 0
        phraseStart = idx
        recalling = null
        pairing = false
        val top = scale.semitones.size - 1
        // A style in pairs: the tune just played, once more, note for note (A A B B)
        if (pairNext && mayRecall) {
            pairNext = false
            val s = shape
            if (s.size >= 3 && fits(s, idx, top) && (idx + s.sum()) in stableTargets(scale)) {
                pairing = true
                sequence = s
                phraseLen = s.size
                target = idx + s.sum()
                moves.clear()
                return
            }
        }
        // A kept tune comes back soon: not right after itself, at most twice, within a few phrases
        motifs.removeAll { phraseCount - it.born > 8 || it.uses >= 2 }
        val stable = stableTargets(scale)
        // ...and, played from here, it still comes to rest on a stable note
        val back = motifs.filter { m -> phraseCount - m.born >= 2 && fits(m.moves, idx, top) && (idx + m.moves.sum()) in stable }
        if (mayRecall && back.isNotEmpty() && rnd.nextFloat() < style.recall) {
            val m = back.firstOrNull { it.start == idx } ?: back.random(rnd) // note for note when it can
            m.uses++
            recalling = m
            sequence = m.moves
            phraseLen = m.moves.size
            var p = idx
            m.moves.forEach { p += it }
            target = p
            moves.clear()
            return
        }
        phraseLen = rnd.nextInt(style.phrase.first, style.phrase.last + 1)
        val targets = stableTargets(scale)
        // Rest on the root most of the time, on the fifth now and then (a half close)
        target = if (rnd.nextFloat() < 0.3f && targets.size > 2) targets[2]
        else targets.take(2).minByOrNull { kotlin.math.abs(it - idx) + rnd.nextInt(0, 3) } ?: 0
        // A sequence: the last phrase's shape again, from here, if it stays in the scale
        sequence = shape.takeIf { it.isNotEmpty() && rnd.nextFloat() < style.sequence }?.takeIf { s ->
            var p = idx
            s.all { p += it; p in 0..(scale.semitones.size - 1) }
        }
        if (sequence != null) phraseLen = sequence!!.size + 1
        moves.clear()
    }

    /** The next note: its index into the scale's notes. */
    fun next(scale: Scale): Int {
        val top = scale.semitones.size - 1
        if (top < 1) return 0
        phraseEnded = false
        if (!started) { started = true; newPhrase(scale, mayRecall = false); phraseNote = 1; return idx }
        if (phraseNote == 0) newPhrase(scale)
        val left = phraseLen - phraseNote // notes still to come in this phrase, this one included
        val seq = sequence
        val move = when {
            seq != null && phraseNote in seq.indices -> seq[phraseNote] // the shape again, move by move
            left <= 1 -> target - idx // the phrase lands on its resting note
            left <= 3 -> { // steer toward it, by step (or stay a moment when already there)
                val d = target - idx
                when {
                    kotlin.math.abs(d) <= 1 && left == 3 -> if (d == 0) (if (idx < top) 1 else -1) else 0
                    d == 0 -> if (idx > 0) -1 else 1
                    kotlin.math.abs(d) > left + 1 -> d.coerceIn(-2, 2) // far: a leap helps it arrive
                    else -> if (d > 0) 1 else -1
                }
            }
            afterLeap != 0 -> -afterLeap // the gap is filled: a step back
            else -> {
                val r = rnd.nextFloat()
                val st = style
                when {
                    r < st.repeat && repeats < st.repeatsMax -> 0                          // a repeated note
                    r < st.repeat + st.turn -> -dir                                         // the line turns back (a partial run)
                    r < st.repeat + st.turn + st.leap -> dir * rnd.nextInt(2, st.leapMax + 1) // a leap
                    else -> dir                                                             // a step on
                }
            }
        }
        var to = idx + move
        // At the ends of the scale the line turns
        if (to > top) to = if (idx == top) top - 1 else top
        if (to < 0) to = if (idx == 0) 1 else 0
        to = to.coerceIn(0, top)
        val d = to - idx
        repeats = if (d == 0) repeats + 1 else 0
        afterLeap = if (kotlin.math.abs(d) >= 2 && seq == null) (if (d > 0) 1 else -1) else 0
        if (d != 0) dir = if (d > 0) 1 else -1
        if (to == top) dir = -1
        if (to == 0) dir = 1
        moves.add(d)
        idx = to
        phraseNote++
        if (phraseNote >= phraseLen) {
            phraseEnded = true
            phrases++
            phraseCount++
            shape = moves.toList()
            // A phrase that came home to the root sounds like a tune: kept, to come back soon
            if (recalling == null && (idx == 0 || idx == top) && shape.size >= 4 && motifs.none { it.moves == shape }) {
                motifs.add(Motif(phraseStart, shape, phraseCount))
                while (motifs.size > 3) motifs.removeAt(0)
            }
            // A style in pairs: a new tune is said twice (not its second time, not a returning one)
            pairNext = style.pairs && !pairing && recalling == null
            recalling = null
            phraseNote = 0
        }
        return idx
    }
}
