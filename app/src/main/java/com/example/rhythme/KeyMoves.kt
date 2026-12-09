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
 * - the scale goes to a close relative, at random: the very same notes from another starting note
 *   (C major ↔ A minor ↔ D dorian, G mixolydian → C major, A harmonic minor ↔ E Ahava Raba) when
 *   that note can be picked, or a near scale on the same note (major → mixolydian / pentatonic,
 *   minor → harmonic minor / dorian / blues / Japanese);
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
    val next = pickKey(cur, changeScale, changeNote, changeOctave, harmonic, octaveDir, rnd)
    return if (sounds(next) != sounds(cur)) next else moveOn(next, rnd)
}

/** The pitches a key sounds (pitch classes, plus the octave): what the ear hears change. */
private fun sounds(k: MusicKey): Pair<Set<Int>, Int> {
    val root = semitoneOf(k.pitchIndex)
    return k.scale.semitones.map { Math.floorMod(root + it, 12) }.toSet() to k.octaveShift
}

/**
 * A change that would sound the very same notes (C major to A minor, A harmonic minor to E Ahava
 * Raba, in the same octave) isn't heard as a change: the new key also moves on a fifth or a
 * fourth (keeping its scale), to the nearest octave, so the notes really change.
 */
private fun moveOn(k: MusicKey, rnd: Random): MusicKey {
    val root = semitoneOf(k.pitchIndex)
    val options = listOfNotNull(rootIndexOf(root + 7), rootIndexOf(root + 5)).filter { it != k.pitchIndex }
    if (options.isEmpty()) {
        val octave = AUTO_OCTAVE_RANGE.filter { it != k.octaveShift }.minByOrNull { kotlin.math.abs(it - k.octaveShift) } ?: k.octaveShift
        return k.copy(octaveShift = octave)
    }
    val index = options.random(rnd)
    val oldAbs = root + 12 * k.octaveShift
    val octave = (-1..1).map { k.octaveShift + it }
        .filter { it in AUTO_OCTAVE_RANGE }
        .minByOrNull { kotlin.math.abs(semitoneOf(index) + 12 * it - oldAbs) } ?: k.octaveShift
    return MusicKey(k.scale, index, octave)
}

private fun pickKey(
    cur: MusicKey,
    changeScale: Boolean,
    changeNote: Boolean,
    changeOctave: Boolean,
    harmonic: Boolean,
    octaveDir: IntArray,
    rnd: Random
): MusicKey {
    var scale = cur.scale
    var index = if (cur.pitchIndex >= ROOT_SEMITONES.size) 0 else cur.pitchIndex
    var octave = cur.octaveShift
    if (!harmonic) {
        if (changeScale) scale = Scale.entries.filter { it != Scale.NONE && it != cur.scale }.random(rnd)
        if (changeNote) index = ROOT_SEMITONES.indices.filter { it != index }.random(rnd)
        if (changeOctave) octave = AUTO_OCTAVE_RANGE.filter { it != cur.octaveShift }.random(rnd)
        return MusicKey(scale, index, octave)
    }

    val oldRoot = semitoneOf(cur.pitchIndex)
    var rootMoved = false
    if (changeScale) {
        // Close relatives: the same notes from another starting note (C major = A minor = D dorian =
        // G mixolydian; A harmonic minor = E Ahava Raba), or a near scale on the same note
        fun on(shift: Int, s: Scale): Pair<Int, Scale>? = rootIndexOf(oldRoot + shift)?.let { it to s }
        val same = if (cur.pitchIndex >= ROOT_SEMITONES.size) 0 else cur.pitchIndex
        fun here(s: Scale) = same to s
        val options: List<Pair<Int, Scale>> = when (cur.scale) {
            Scale.MAJOR -> listOfNotNull(on(-3, Scale.MINOR), on(2, Scale.DORIAN), here(Scale.MIXOLYDIAN), here(Scale.PENTATONIC))
            Scale.MINOR -> listOfNotNull(on(3, Scale.MAJOR), here(Scale.HARMONIC_MINOR), here(Scale.DORIAN), here(Scale.BLUES), here(Scale.JAPANESE))
            Scale.PENTATONIC -> listOf(here(Scale.MAJOR))
            Scale.BLUES -> listOf(here(Scale.MINOR))
            Scale.HARMONIC_MINOR -> listOfNotNull(here(Scale.MINOR), on(7, Scale.AHAVA_RABA))
            Scale.AHAVA_RABA -> listOfNotNull(on(5, Scale.HARMONIC_MINOR)).ifEmpty { listOf(here(Scale.HARMONIC_MINOR)) }
            Scale.DORIAN -> listOfNotNull(here(Scale.MINOR), on(-2, Scale.MAJOR))
            Scale.MIXOLYDIAN -> listOfNotNull(here(Scale.MAJOR), on(5, Scale.MAJOR))
            Scale.JAPANESE -> listOf(here(Scale.MINOR))
            Scale.WHOLE_TONE -> listOf(here(Scale.MAJOR))
            Scale.NONE -> listOf(here(Scale.MAJOR))
        }
        val (i, s) = options.random(rnd)
        if (i != same) { index = i; rootMoved = true }
        scale = s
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
        if (octave + octaveDir[0] !in AUTO_OCTAVE_RANGE) octaveDir[0] = -octaveDir[0]
        octave = (octave + octaveDir[0]).coerceIn(AUTO_OCTAVE_RANGE)
    } else if (rootMoved) {
        // Voice leading: the octave in which the new note is nearest to the old one
        val oldAbs = oldRoot + 12 * cur.octaveShift
        val newRoot = semitoneOf(index)
        octave = (-1..1).map { cur.octaveShift + it }
            .filter { it in AUTO_OCTAVE_RANGE }
            .minByOrNull { kotlin.math.abs(newRoot + 12 * it - oldAbs) } ?: cur.octaveShift
    }
    return MusicKey(scale, index, octave)
}
