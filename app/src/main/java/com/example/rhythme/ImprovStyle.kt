package com.example.rhythme

import androidx.annotation.StringRes

// The improvisation's style: how the free tune moves (FreeMelody), which scales it plays in, the
// chords under it and the drums' feel (Accompaniment). "Free" is the tune as it always was.
// Choosing a style turns the free tune on, and moves to the style's scale if the scale playing
// isn't one of it; the automatic scale change then stays within the style's scales.

enum class ImprovStyle(
    @StringRes val nameRes: Int,
    /** Chance of a repeated note, of the line turning back, of a leap; the biggest leap (scale steps). */
    val repeat: Float,
    val turn: Float,
    val leap: Float,
    val leapMax: Int,
    /** How many times in a row a note may sound. */
    val repeatsMax: Int,
    /** A phrase's length, in notes. */
    val phrase: IntRange,
    /** Chance a phrase repeats the last one's shape from another note (a sequence). */
    val sequence: Float,
    /** Chance a kept tune comes back. */
    val recall: Float,
    /** Every new tune is played twice in a row (A A B B, like a nigun or a pop verse). */
    val pairs: Boolean,
    /** The style's scales (empty: any). The first is where it goes when chosen. */
    val scales: List<Scale>,
    /** Chords by the scale's degree, most liked first (0 = I, 3 = IV, 4 = V...). */
    val chords: List<Int>,
    /** A fixed round of chords, one a bar (pop's I–V–vi–IV); null: chosen bar by bar. */
    val progression: List<Int>? = null,
    /** Chords as root and fifth only (rock's power chords). */
    val power: Boolean = false,
    /** The drums: busier (a shaker on every half beat, an extra kick), or softer (fewer, quieter, no fill). */
    val busyDrums: Boolean = false,
    val softDrums: Boolean = false
) {
    FREE(R.string.style_free, 0.08f, 0.17f, 0.15f, 3, 1, 6..10, 0.35f, 0.45f, false, emptyList(), listOf(0, 4, 3, 5, 1)),
    // Mostly small steps, long phrases, few leaps; open, bright scales; gentle drums
    CALM(R.string.style_calm, 0.06f, 0.15f, 0.06f, 2, 1, 8..12, 0.3f, 0.5f, false,
        listOf(Scale.PENTATONIC, Scale.MAJOR, Scale.JAPANESE), listOf(0, 3, 5, 4), softDrums = true),
    // Dark scales, turns and odd leaps, short nervous phrases
    SCARY(R.string.style_scary, 0.12f, 0.3f, 0.25f, 4, 2, 5..8, 0.25f, 0.4f, false,
        listOf(Scale.HARMONIC_MINOR, Scale.WHOLE_TONE, Scale.AHAVA_RABA), listOf(0, 1, 5, 4), softDrums = true),
    // Repeated notes and short riffs said again and again, busy drums
    RHYTHMIC(R.string.style_rhythmic, 0.35f, 0.15f, 0.2f, 3, 3, 4..6, 0.55f, 0.6f, false,
        emptyList(), listOf(0, 4, 3), busyDrums = true),
    // A catchy tune said twice, a little repetition, I–V–vi–IV under it
    POP(R.string.style_pop, 0.15f, 0.2f, 0.15f, 3, 2, 8..8, 0.4f, 0.65f, true,
        listOf(Scale.MAJOR, Scale.PENTATONIC, Scale.MINOR), listOf(0, 4, 5, 3), progression = listOf(0, 4, 5, 3)),
    // Pentatonic and blues riffs, power chords, a hard backbeat
    ROCK(R.string.style_rock, 0.25f, 0.2f, 0.25f, 3, 2, 4..8, 0.45f, 0.55f, false,
        listOf(Scale.BLUES, Scale.PENTATONIC, Scale.MIXOLYDIAN), listOf(0, 3, 4), power = true, busyDrums = true),
    // Question and answer, sequences, broken chords (leaps of a third), cadences on V and I
    CLASSICAL(R.string.style_classical, 0.04f, 0.2f, 0.3f, 2, 1, 8..8, 0.6f, 0.45f, true,
        listOf(Scale.MAJOR, Scale.HARMONIC_MINOR), listOf(0, 3, 4, 1, 5), softDrums = true),
    // A nigun: Ahava Raba (freygish) or minor, every tune twice (A A B B), it comes back often;
    // chords of freygish: I (major), iv, ♭VII, ♭II
    HASIDIC(R.string.style_hasidic, 0.1f, 0.25f, 0.12f, 3, 2, 6..8, 0.45f, 0.7f, true,
        listOf(Scale.AHAVA_RABA, Scale.HARMONIC_MINOR, Scale.MINOR, Scale.DORIAN), listOf(0, 3, 6, 1));

    /** A scale for this style: [scale] if it is one of its own, else the style's first. */
    fun scaleFor(scale: Scale): Scale = if (scales.isEmpty() || scale in scales) scale else scales.first()
}
