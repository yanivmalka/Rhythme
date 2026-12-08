package com.example.rhythme

import kotlin.random.Random

// Imitate mode: the rhythm changes by itself while the scale plays, so it sounds like music and
// not like one even tick. It follows the plain conventions of a melody's rhythm:
// - Phrases of four bars. The first bar is "home": the note the player chose. The second varies
//   it, the third is the busiest, and the fourth comes to rest on a long note (a cadence).
// - The bar is built beat by beat (a dotted quarter in 6/8), with the usual figures: two eighths,
//   a dotted eighth and a sixteenth, four sixteenths, a half note across two beats...
// - A figure is repeated (the second half of a 4/4 bar often answers the first with the same
//   figure), so the ear can follow it.
// - Nothing shorter than a note one can still press and let go at this tempo.
// The player's own articulation is kept: with a rest after the note, every note keeps the same
// share of its time sounding; with no rest, the notes are joined (legato).

/** Shortest note it writes: shorter ones can't really be pressed and let go. */
private const val MIN_NOTE_MS = 140.0

internal class RhythmVary(
    private val ts: TimeSignature,
    bpm: Int,
    private val baseNoteMs: Long,
    private val baseRestMs: Long,
    private val rnd: Random = Random
) {
    private val quarterMs = 60000.0 / bpm
    private val baseCycle = (baseNoteMs + baseRestMs).coerceAtLeast(1L)
    /** The share of each note that sounds, as in the player's own rhythm. */
    private val sounding = if (baseRestMs <= 0L) 1.0 else baseNoteMs.toDouble() / baseCycle
    /** One beat of the bar, in quarters, and how many there are. */
    private val group = if (ts == TimeSignature.SIX_EIGHT) 1.5 else 1.0
    private val groups = (ts.barQuarters / group).toInt().coerceAtLeast(1)
    private var barInPhrase = 0
    /** The player's own note (with its rest), in quarters: the changes stay close to it. */
    private val home = baseCycle / quarterMs
    /**
     * The chosen note fills a bar exactly, in whole notes no longer than a beat: only then can bars
     * be varied and come back to it, with every note whole. (A dotted quarter in 4/4 runs across the
     * bar lines: restarting it on each bar would cut a note short, unmarked; so it is not varied.)
     */
    private val evenBar = home <= group + 1e-6 &&
        kotlin.math.abs(ts.barQuarters / home - Math.round(ts.barQuarters / home)) < 1e-6
    /** The chosen rhythm is already playing: a home bar adds nothing (no restart, no cut note). */
    private var homePlaying = true
    /** After a start or a change by the player, the chosen rhythm is heard a while before it varies. */
    private var warmup = 1
    /** Only notes from half to twice the chosen one: what was chosen (and shown while dragging) stays what is heard. */
    private fun near(q: Double) = q >= home * 0.5 - 1e-6 && q <= home * 2 + 1e-6

    /** The figures for one beat, by how busy the bar is (0 calm .. 2 busy), in quarters. */
    private fun figures(level: Int): List<List<Double>> = if (ts == TimeSignature.SIX_EIGHT) when (level) {
        0 -> listOf(listOf(1.5), listOf(1.0, 0.5))
        1 -> listOf(listOf(1.0, 0.5), listOf(0.5, 0.5, 0.5), listOf(1.5), listOf(0.5, 1.0))
        else -> listOf(listOf(0.5, 0.5, 0.5), listOf(0.75, 0.25, 0.5), listOf(0.5, 0.25, 0.25, 0.5), listOf(1.0, 0.5))
    } else when (level) {
        0 -> listOf(listOf(1.0))
        1 -> listOf(listOf(0.5, 0.5), listOf(1.0), listOf(0.75, 0.25))
        else -> listOf(listOf(0.5, 0.5), listOf(0.25, 0.25, 0.25, 0.25), listOf(0.75, 0.25), listOf(0.25, 0.25, 0.5), listOf(0.5, 0.25, 0.25))
    }

    /** Figures that take two beats (x/4 only): a half note, a dotted quarter and an eighth. */
    private fun longFigures(level: Int): List<List<Double>> = when {
        ts == TimeSignature.SIX_EIGHT -> emptyList()
        level == 0 -> listOf(listOf(2.0))
        level == 1 -> listOf(listOf(1.5, 0.5), listOf(2.0))
        else -> listOf(listOf(1.5, 0.5))
    }

    private fun playable(fig: List<Double>) = fig.all { it * quarterMs * sounding >= MIN_NOTE_MS || it * quarterMs >= MIN_NOTE_MS * 1.6 }

    private fun pick(options: List<List<Double>>): List<Double>? =
        options.filter { playable(it) && it.all(::near) }.randomOrNull(rnd)

    /** A beat of the chosen note itself (when no figure is close enough to it). */
    private fun homeBeat(span: Double): List<Double> {
        val n = Math.round(span / home).toInt()
        return if (n >= 1 && kotlin.math.abs(n * home - span) < 1e-6) List(n) { home } else listOf(span)
    }

    /** A cadence over [span]: the chosen notes, then one long note (two to four of them) to rest on. */
    private fun cadence(span: Double): List<Double> {
        val long = listOf(4.0, 3.0, 2.0).map { it * home }.firstOrNull { l ->
            l <= span + 1e-6 && homeBeat(span - l).let { r -> span - l < 1e-6 || r.size > 1 || kotlin.math.abs(r[0] - home) < 1e-6 }
        } ?: return homeBeat(span)
        return (if (span - long > 1e-6) homeBeat(span - long) else emptyList()) + long
    }

    /** One bar of figures at [level]; a cadence bar ends on its longest note. */
    private fun bar(level: Int, cadence: Boolean): List<Double> {
        val out = ArrayList<Double>()
        val motif = pick(figures(level)) ?: homeBeat(group)
        var k = 0
        val lastBeats = if (cadence) (if (groups >= 4) 2 else 1) else 0
        while (k < groups - lastBeats) {
            val two = if (k + 1 < groups - lastBeats && rnd.nextFloat() < 0.3f) pick(longFigures(level)) else null
            when {
                two != null -> { out += two; k += 2 }
                // Repetition: the beat answers with the bar's motif, now and then something else
                rnd.nextFloat() < 0.6f -> { out += motif; k++ }
                else -> { out += pick(figures(level)) ?: homeBeat(group); k++ }
            }
        }
        if (lastBeats > 0) out += cadence(lastBeats * group) // the long note the phrase comes to rest on
        return out
    }

    /** A bar of the chosen rhythm: from its beat 1 if a varied bar came before, else it simply goes on. */
    private fun homeBar(at: Double): List<GuideAnchor> {
        if (homePlaying) return emptyList()
        homePlaying = true
        return listOf(GuideAnchor(at.toLong(), baseNoteMs, baseRestMs))
    }

    /**
     * The guide for the bar that starts at [at] (its beat 1): stretches of one note each, marked
     * faster (+1) or slower (-1) than the player's own note, so the graph can color them.
     */
    fun nextBar(at: Double): List<GuideAnchor> {
        val n = barInPhrase
        // Not evenly in the bar: the chosen rhythm plays on untouched
        if (!evenBar) return emptyList()
        if (warmup > 0) { warmup--; return homeBar(at) }
        barInPhrase = (barInPhrase + 1) % 4
        if (n == 0) return homeBar(at)
        homePlaying = false
        val level = when (n) {
            1 -> rnd.nextInt(0, 2)
            2 -> rnd.nextInt(1, 3)
            else -> rnd.nextInt(0, 2)
        }
        var t = at
        return bar(level, cadence = n == 3).map { q ->
            val cell = q * quarterMs
            val note = if (sounding >= 1.0) cell.toLong() else (cell * sounding).toLong().coerceAtLeast(60L)
            val rest = (cell.toLong() - note).coerceAtLeast(0L)
            val mark = when {
                cell < baseCycle * 0.9 -> 1
                cell > baseCycle * 1.1 -> -1
                else -> 0
            }
            GuideAnchor(t.toLong(), note, rest, mark = mark).also { t += cell }
        }
    }
}
