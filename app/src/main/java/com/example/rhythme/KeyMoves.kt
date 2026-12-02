package com.example.rhythme

import kotlin.random.Random

/** What the notes walk on: a scale, its starting note (index into [PITCHES_HZ], C..B) and the octave shift. */
data class MusicKey(val scale: Scale, val pitchIndex: Int, val octaveShift: Int) {
    /** The starting note's pitch in Hz (as [PlaySettings.baseHz]). */
    val baseHz: Double get() = PITCHES_HZ[pitchIndex.coerceIn(PITCHES_HZ.indices)] * Math.pow(2.0, octaveShift.toDouble())
    /** The note half a step below the starting note: it leans into it (a leading tone). */
    val leadingToneHz: Double get() = baseHz * Math.pow(2.0, -1.0 / 12)
}

/** Semitones above C of the starting notes the player can pick (C D E F G A B). */
private val ROOT_SEMITONES = intArrayOf(0, 2, 4, 5, 7, 9, 11)

private fun rootIndexOf(semitone: Int): Int? = ROOT_SEMITONES.indexOf(((semitone % 12) + 12) % 12).takeIf { it >= 0 }

private fun semitoneOf(pitchIndex: Int): Int = if (pitchIndex >= ROOT_SEMITONES.size) 0 else ROOT_SEMITONES[pitchIndex.coerceAtLeast(0)]

/**
 * The key that comes next when the scale, the starting note and/or the octave change by themselves.
 *
 * Without [harmonic] each one that changes is drawn at random. With [harmonic] the moves follow
 * musical custom, so they sound like one piece going on:
 * - the scale goes to its relative (C major ↔ A minor: the very same notes) when that note can be
 *   picked, else to a close one on the same note (major → pentatonic, minor → blues);
 * - the starting note moves to a neighbour on the circle of fifths (a fifth up, or a fourth up);
 * - the octave moves one step at a time, up and then back down ([octaveDir], turned at the ends);
 * - when the octave doesn't change by itself, the new starting note takes the octave that keeps it
 *   closest to the old one, so the melody doesn't jump.
 */
fun nextKey(
    cur: MusicKey,
    changeScale: Boolean,
    changeNote: Boolean,
    changeOctave: Boolean,
    harmonic: Boolean,
    octaveDir: IntArray,
    rnd: Random = Random
): MusicKey {
    var scale = cur.scale
    var index = if (cur.pitchIndex >= ROOT_SEMITONES.size) 0 else cur.pitchIndex
    var octave = cur.octaveShift
    if (!harmonic) {
        if (changeScale) scale = Scale.entries.filter { it != Scale.NONE && it != cur.scale }.random(rnd)
        if (changeNote) index = ROOT_SEMITONES.indices.filter { it != index }.random(rnd)
        if (changeOctave) octave = OCTAVE_RANGE.filter { it != cur.octaveShift }.random(rnd)
        return MusicKey(scale, index, octave)
    }

    val oldRoot = semitoneOf(cur.pitchIndex)
    var rootMoved = false
    if (changeScale) {
        when (cur.scale) {
            Scale.MAJOR -> rootIndexOf(oldRoot - 3)?.let { index = it; scale = Scale.MINOR; rootMoved = true } ?: run { scale = Scale.PENTATONIC }
            Scale.MINOR -> rootIndexOf(oldRoot + 3)?.let { index = it; scale = Scale.MAJOR; rootMoved = true } ?: run { scale = Scale.BLUES }
            Scale.PENTATONIC -> scale = Scale.MAJOR
            Scale.BLUES -> scale = Scale.MINOR
            Scale.NONE -> scale = Scale.MAJOR
        }
    }
    if (changeNote && !rootMoved) {
        // A fifth up or a fourth up, whichever can be picked (both when possible, at random)
        val options = listOfNotNull(rootIndexOf(oldRoot + 7), rootIndexOf(oldRoot + 5))
        if (options.isNotEmpty()) {
            index = options.random(rnd)
            rootMoved = true
        }
    }
    if (changeOctave) {
        if (octave + octaveDir[0] !in OCTAVE_RANGE) octaveDir[0] = -octaveDir[0]
        octave = (octave + octaveDir[0]).coerceIn(OCTAVE_RANGE)
    } else if (rootMoved) {
        // Voice leading: the octave in which the new note is nearest to the old one
        val oldAbs = oldRoot + 12 * cur.octaveShift
        val newRoot = semitoneOf(index)
        octave = (-1..1).map { cur.octaveShift + it }
            .filter { it in OCTAVE_RANGE }
            .minByOrNull { kotlin.math.abs(newRoot + 12 * it - oldAbs) } ?: cur.octaveShift
    }
    return MusicKey(scale, index, octave)
}
