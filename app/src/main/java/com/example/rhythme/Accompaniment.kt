package com.example.rhythme

import kotlin.math.PI
import kotlin.math.exp
import kotlin.math.sin
import kotlin.random.Random

// The accompaniment, each part with its own button (off by default):
// - Chords: on beat 1 of every bar, a soft chord of the scale under the melody, an octave and more
//   below it, with a bass note under it. The chord is one that holds the note playing now (so it
//   never clashes), mostly the home chord (I), the dominant (V) and the subdominant (IV), now and
//   then the relative (vi) or ii; the 4th bar of a phrase leans on V, and a bar after it comes home.
// - Drums: a groove of wooden percussion keeping the metronome's time: a low log drum on the
//   strong beats, a wood block on the back beats, a light shaker between the beats when the tempo
//   leaves room for it, and a short fill at the end of every 4th bar.
// The sounds are rendered here (off the main thread) and mixed in by the AudioManager.

/** The scale's notes in one octave (the top root dropped), semitones from the starting note. */
private fun Scale.octaveNotes(): IntArray =
    if (semitones.size >= 2 && semitones.last() == 12) semitones.copyOf(semitones.size - 1) else semitones

class ChordPicker(private val rnd: Random = Random) {
    private var last = -1
    private var same = 0

    /**
     * The chord of this bar: semitones from the starting note (root first, then the others above it),
     * holding [melodySemi] (the note playing now) when one fits. [barInPhrase]: 0..3.
     */
    fun next(scale: Scale, melodySemi: Int?, barInPhrase: Int, style: ImprovStyle = ImprovStyle.FREE): IntArray {
        val notes = scale.octaveNotes()
        val n = notes.size
        if (n < 3) return intArrayOf(0, 7) // one note only: an open fifth on it
        fun tone(d: Int, k: Int): Int { val i = d + 2 * k; return notes[i % n] + 12 * (i / n) }
        // A power chord (rock): the root, its fifth and its octave; else the scale's triad
        fun chord(d: Int): IntArray {
            val r = tone(d, 0)
            return if (style.power) intArrayOf(r, r + 7, r + 12) else intArrayOf(r, tone(d, 1), tone(d, 2))
        }
        // A style with a fixed round of chords (pop): one a bar, whatever the tune does
        style.progression?.takeIf { n >= 7 }?.let { prog ->
            val d = prog[Math.floorMod(barInPhrase, prog.size)]
            last = d
            return chord(d)
        }
        // The style's degrees for a 7-note scale; a smaller one uses its own steps
        val degrees = if (n >= 7) style.chords.filter { it < n } else listOf(0, n / 2, n - 2, 1).distinct().filter { it in 0 until n }
        val pc = melodySemi?.let { Math.floorMod(it, 12) }
        fun holds(d: Int) = pc == null || chord(d).any { Math.floorMod(it, 12) == pc }
        val cadence = n >= 7 && barInPhrase == 3
        val home = barInPhrase == 0
        var best = 0
        var bestScore = Float.NEGATIVE_INFINITY
        for ((rank, d) in degrees.withIndex()) {
            var score = 4f - rank * 0.7f + rnd.nextFloat() * 1.2f
            if (holds(d)) score += 6f
            if (cadence && d == 4) score += 3f
            if (home && d == 0) score += 2.5f
            if (d == last && same >= 1) score -= 4f // not the same chord bar after bar after bar
            if (score > bestScore) { bestScore = score; best = d }
        }
        same = if (best == last) same + 1 else 0
        last = best
        return chord(best)
    }

    fun reset() { last = -1; same = 0 }
}

/** Renders a soft chord: [chord] in semitones from [rootHz], voiced an octave or two below it, for [ms]. */
fun renderChord(rate: Int, rootHz: Double, chord: IntArray, ms: Long, level: Float): FloatArray {
    if (chord.isEmpty() || level <= 0f) return FloatArray(0)
    // Down to a warm register: the chord's root between about 110 and 220 Hz, the bass under it
    var base = rootHz * Math.pow(2.0, chord[0] / 12.0)
    while (base > 220.0) base /= 2
    while (base < 110.0) base *= 2
    val freqs = chord.map { base * Math.pow(2.0, (it - chord[0]) / 12.0) }
    val bass = base / 2
    val len = (ms.coerceIn(250L, 3000L) * rate / 1000).toInt()
    val out = FloatArray(len)
    val attack = 0.02
    val fadeOut = (rate * 0.12).toInt().coerceAtMost(len / 3) // no click at its end
    for (i in 0 until len) {
        val t = i.toDouble() / rate
        val env = minOf(1.0, t / attack) * exp(-t * 1.6)
        var s = 0.0
        for (f in freqs) s += sin(2 * PI * f * t) + 0.25 * sin(4 * PI * f * t) * exp(-t * 4)
        s = s * 0.33 + 0.7 * sin(2 * PI * bass * t) * exp(-t * 2.2)
        val tail = if (i > len - fadeOut) (len - i).toDouble() / fadeOut else 1.0
        out[i] = (s * env * tail * 0.16 * level).toFloat()
    }
    return out
}

/** The wooden percussion of the groove. */
enum class WoodHit { LOG, BLOCK, TICK, SHAKER }

/** Renders one hit of the wooden percussion, at [level]. */
fun renderWoodHit(rate: Int, hit: WoodHit, level: Float, seed: Int = 1): FloatArray {
    val ms = when (hit) { WoodHit.LOG -> 260; WoodHit.BLOCK -> 120; WoodHit.TICK -> 70; WoodHit.SHAKER -> 60 }
    val rnd = java.util.Random(seed.toLong())
    return FloatArray(ms * rate / 1000) { i ->
        val t = i.toDouble() / rate
        val noise = rnd.nextDouble() * 2 - 1
        val s = when (hit) {
            // A low log drum: a round knock whose pitch settles from above
            WoodHit.LOG -> {
                val f = 95.0 * (1 + 0.5 * exp(-t * 40))
                sin(2 * PI * f * t) * exp(-t * 14) + noise * 0.08 * exp(-t * 300)
            }
            // A wood block: two hollow tones and a dry tick of the stick
            WoodHit.BLOCK -> sin(2 * PI * 820 * t) * exp(-t * 38) * 0.7 + sin(2 * PI * 1340 * t) * exp(-t * 55) * 0.35 + noise * 0.15 * exp(-t * 400)
            // A small high block, lighter
            WoodHit.TICK -> sin(2 * PI * 1250 * t) * exp(-t * 60) * 0.5 + noise * 0.1 * exp(-t * 500)
            // A shaker of seeds: a short rustle
            WoodHit.SHAKER -> noise * 0.22 * minOf(1.0, t / 0.006) * exp(-t * 70)
        }
        (s * level * 0.5).toFloat()
    }
}

/** The groove for one pulse of the bar: what sounds on it, and whether a shaker comes between it and the next. */
fun grooveAt(ts: TimeSignature, pulse: Int, style: ImprovStyle = ImprovStyle.FREE): WoodHit? = when {
    // A soft style: the low drum only on the bar's first beat, the rest light ticks
    style.softDrums -> if (pulse == 0) WoodHit.LOG else WoodHit.TICK
    else -> grooveOf(ts, pulse)
}

private fun grooveOf(ts: TimeSignature, pulse: Int): WoodHit? = when (ts) {
    TimeSignature.TWO_FOUR -> if (pulse == 0) WoodHit.LOG else WoodHit.BLOCK
    TimeSignature.THREE_FOUR -> if (pulse == 0) WoodHit.LOG else WoodHit.TICK
    TimeSignature.FOUR_FOUR -> if (pulse % 2 == 0) WoodHit.LOG else WoodHit.BLOCK
    TimeSignature.SIX_EIGHT -> if (pulse == 0 || pulse == 3) WoodHit.LOG else WoodHit.TICK
}
