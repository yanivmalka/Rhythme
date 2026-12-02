package com.example.rhythme

import androidx.compose.foundation.Canvas
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.DrawScope
import com.example.rhythme.ui.theme.Ink
import com.example.rhythme.ui.theme.Hit
import com.example.rhythme.ui.theme.Miss
import com.example.rhythme.ui.theme.Near
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import kotlin.math.abs
import kotlin.math.ceil
import kotlin.math.floor
import kotlin.math.roundToLong

/** Where "now" sits across the graph: the past before it, the upcoming guide after it. */
const val GRAPH_NOW_AT = 0.6f // where the two-player screen has it: what is coming flows in from the right

/**
 * A stretch of the guide rhythm: from [at] on, notes of [noteMs] alternate with rests of
 * [restMs]. It lasts until the next anchor, or until [until] when the guide was told to stop.
 * Times are SystemClock.uptimeMillis().
 */
data class GuideAnchor(val at: Long, val noteMs: Long, val restMs: Long, val until: Long = Long.MAX_VALUE) {
    val cycleMs: Long get() = noteMs + restMs
    val active: Boolean get() = noteMs > 0

    /** Start of the first guide note at or after [t]. */
    fun nextNoteStart(t: Long): Long =
        if (t <= at) at else at + ((t - at + cycleMs - 1) / cycleMs) * cycleMs

    /** Start of the guide note nearest to [t]. */
    fun nearestNoteStart(t: Long): Long =
        at + ((t - at).toDouble() / cycleMs).roundToLong().coerceAtLeast(0) * cycleMs
}

/**
 * One press on the pad. [to] is null while the finger is still down; [ratio] = held / target once
 * scored. [noteFrom]..[noteTo]: the guide's note it was played against (null: none to compare).
 */
data class PressMark(val from: Long, val to: Long?, val ratio: Float?, val noteFrom: Long? = null, val noteTo: Long? = null)

/** How far off a press or a release was: right, needs improving, or plainly wrong. */
enum class ErrorLevel { GOOD, IMPROVE, WRONG }

/** The press against the note's start: [errMs] + = late. */
fun pressError(errMs: Long, noteMs: Long): ErrorLevel {
    val e = abs(errMs)
    return when {
        e <= 40L -> ErrorLevel.GOOD
        e <= maxOf(100L, noteMs / 5) -> ErrorLevel.IMPROVE
        else -> ErrorLevel.WRONG
    }
}

/** The release against the note's end: [errMs] + = held past it. */
fun releaseError(errMs: Long, noteMs: Long): ErrorLevel {
    val e = abs(errMs)
    return when {
        e <= maxOf(40L, noteMs * 13 / 100) -> ErrorLevel.GOOD
        e <= maxOf(120L, noteMs * 30 / 100) -> ErrorLevel.IMPROVE
        else -> ErrorLevel.WRONG
    }
}

/** Press mistakes in warm colors: orange to fix, coral-red wrong. */
fun pressErrorColor(level: ErrorLevel): Color = when (level) {
    ErrorLevel.GOOD -> Hit
    ErrorLevel.IMPROVE -> Near
    ErrorLevel.WRONG -> Miss
}

/** Release mistakes in cool violets: light violet to fix, deep magenta wrong. */
fun releaseErrorColor(level: ErrorLevel): Color = when (level) {
    ErrorLevel.GOOD -> Hit
    ErrorLevel.IMPROVE -> com.example.rhythme.ui.theme.Palette.pick(Color(0xFFB39DFF), Color(0xFF7C5CD6))
    ErrorLevel.WRONG -> com.example.rhythme.ui.theme.Palette.pick(Color(0xFFE05BD6), Color(0xFFA3228F))
}

/** The beat as tick marks on the time axis: pulse k is at origin + k * pulseMs, and origin is a downbeat. */
class BeatTicks(val origin: Double, val pulseMs: Double, val pulsesPerBar: Int)

/**
 * Live timeline of the rhythm. The guide is a square wave (up = note, down = rest), always there
 * as a soft background: what should be played. The player's presses are painted over it, colored
 * by how close each one was. Everything scrolls with time: [now] is read while drawing, so the
 * graph moves only while the screen's clock runs. [windowMs] is the time shown across the width;
 * the screen shrinks it as the tempo rises, so the spacing looks alike at every tempo.
 */
@Composable
fun LiveGraph(
    now: () -> Long,
    anchors: List<GuideAnchor>,
    presses: List<PressMark>,
    beats: BeatTicks?,
    windowMs: Long,
    modifier: Modifier = Modifier,
    /** How much of the guide (the wave and the beat ticks) shows: it fades like fog as the player locks in. */
    guideAlpha: Float = 1f,
    /** How much of what is coming the guide shows (1 = all): the fog creeps in from the right. */
    futureVisible: Float = 1f,
    /** Drawn last, over everything (the running man): gets the time-to-x mapping, the wave's top and the ground. */
    overlay: (DrawScope.(x: (Double) -> Float, high: Float, low: Float) -> Unit)? = null,
    /**
     * While the tempo or the note is being changed: nothing moves, the old wave and the presses are
     * gone, and this rhythm fills the whole width from the left edge (its [GuideAnchor.at] is
     * ignored), resized live as the value changes. [beats] should then count from 0.
     */
    preview: GuideAnchor? = null
) {
    Canvas(modifier) {
        val w = size.width
        val h = size.height
        val pxPerMs = w / windowMs.coerceAtLeast(1)
        val nowX = w * GRAPH_NOW_AT
        val still = preview != null
        // Still: time 0 at the left edge
        val t0 = if (still) nowX / pxPerMs.toDouble() else now().toDouble()
        val anchors = if (preview != null) listOf(preview.copy(at = 0L, until = Long.MAX_VALUE)) else anchors
        val presses = if (still) emptyList() else presses
        val futureVisible = if (still) 1f else futureVisible
        val guideAlpha = if (still) 1f else guideAlpha
        val tMin = t0 - nowX / pxPerMs
        val tMax = t0 + (w - nowX) / pxPerMs
        val gMax = t0 + (tMax - t0) * futureVisible.coerceIn(0f, 1f) // the guide ends where the fog starts
        // Time runs left to right in every language, as on the two-player screen: what comes
        // flows in from the right toward the "now" line
        fun x(t: Double): Float = nowX + ((t - t0) * pxPerMs).toFloat()

        val low = h * 0.80f   // rest level, also the time axis
        val high = h * 0.18f  // note level
        val axis = Ink.copy(alpha = 0.28f)
        val thin = 1.dp.toPx()

        // Axes: time along the bottom, level at the start edge with a tick for "rest" and "note"
        drawLine(axis, Offset(0f, low), Offset(w, low), strokeWidth = thin)
        val edge = 0f
        val inward = 1f
        drawLine(axis, Offset(edge, high - 4.dp.toPx()), Offset(edge, low), strokeWidth = thin)
        drawLine(axis, Offset(edge, high), Offset(edge + inward * 5.dp.toPx(), high), strokeWidth = thin)

        // In the fog only what is coming fades: the wave that has passed (left of "now") stays
        // clear, so the player can see against it what to improve
        fun alphaAt(t: Double) = if (t <= t0) 1f else guideAlpha

        // Beat ticks under the time axis; the first beat of each bar is longer and gold
        if (beats != null && beats.pulseMs > 1.0) {
            var k = ceil((tMin - beats.origin) / beats.pulseMs).toLong()
            while (true) {
                val t = beats.origin + k * beats.pulseMs
                if (t > gMax && t > t0) break
                val barStart = Math.floorMod(k, beats.pulsesPerBar.toLong()) == 0L
                val al = alphaAt(t)
                drawLine(
                    if (barStart) StarGold.copy(alpha = 0.75f * al) else Ink.copy(alpha = 0.4f * al),
                    Offset(x(t), low),
                    Offset(x(t), low + (if (barStart) 8.dp else 4.dp).toPx()),
                    strokeWidth = thin
                )
                k++
            }
        }

        // The guide, pass 1: its notes as a soft background, then (pass 2, over the presses) its
        // outline. Drawn in two parts: the past in full, what is coming as far as the fog lets it.
        val guideStroke = 1.5.dp.toPx()
        fun drawGuide(outline: Boolean, from: Double, until: Double, alpha: Float) {
            if (alpha <= 0f || until <= from) return
            val guideFill = Ink.copy(alpha = 0.10f * alpha)
            val guideColor = Ink.copy(alpha = 0.55f * alpha)
            anchors.forEachIndexed { i, a ->
                if (!a.active) return@forEachIndexed
                val segStart = maxOf(a.at.toDouble(), from)
                val segEnd = minOf(anchors.getOrNull(i + 1)?.at?.toDouble() ?: until, a.until.toDouble(), until)
                if (segEnd <= segStart) return@forEachIndexed
                var k = floor((segStart - a.at) / a.cycleMs).toLong()
                while (true) {
                    val noteStart = a.at.toDouble() + k * a.cycleMs
                    if (noteStart >= segEnd) break
                    val noteEnd = noteStart + a.noteMs
                    val s = maxOf(noteStart, segStart)
                    val e = minOf(noteEnd, segEnd)
                    if (e > s) {
                        if (!outline) {
                            drawRect(guideFill, topLeft = Offset(minOf(x(s), x(e)), high), size = Size(abs(x(e) - x(s)), low - high))
                        } else {
                            drawLine(guideColor, Offset(x(s), high), Offset(x(e), high), strokeWidth = guideStroke)
                            if (noteStart >= segStart) {
                                drawLine(guideColor, Offset(x(noteStart), low), Offset(x(noteStart), high), strokeWidth = guideStroke)
                            }
                            if (noteEnd <= segEnd) {
                                drawLine(guideColor, Offset(x(noteEnd), high), Offset(x(noteEnd), low), strokeWidth = guideStroke)
                            }
                        }
                    }
                    k++
                }
            }
        }
        fun drawGuideBoth(outline: Boolean) {
            drawGuide(outline, tMin, minOf(t0, tMax), 1f)
            drawGuide(outline, t0, gMax, guideAlpha)
        }
        drawGuideBoth(outline = false)

        // The player's presses, painted over the background. Once scored, the press and the release
        // are judged apart, each in its own colors (see [pressErrorColor], [releaseErrorColor]):
        // the stretch between the guide's note edge and the finger's is painted in that color, and
        // the finger's edge gets a thick mark, so it shows which end to fix and how badly.
        val edgeStroke = 3.dp.toPx()
        for (p in presses) {
            val to = (p.to?.toDouble() ?: t0).coerceAtMost(tMax)
            val from = p.from.toDouble().coerceAtLeast(tMin)
            if (to <= from) continue
            val xa = x(from)
            val xb = x(to)
            val judged = p.to != null && p.noteFrom != null && p.noteTo != null
            val body = when {
                !judged -> (p.ratio?.let { scoreColor(it) } ?: FillBlue).copy(alpha = 0.7f)
                else -> Hit.copy(alpha = 0.45f)
            }
            drawRect(body, topLeft = Offset(minOf(xa, xb), high), size = Size(abs(xb - xa), low - high))
            if (!judged) continue
            val noteFrom = p.noteFrom!!
            val noteTo = p.noteTo!!
            val pTo = p.to!!
            val noteMs = (noteTo - noteFrom).coerceAtLeast(1L)
            fun zone(c: Color, a: Long, b: Long) {
                val s = maxOf(minOf(a, b).toDouble(), tMin)
                val e = minOf(maxOf(a, b).toDouble(), tMax)
                if (e > s) drawRect(c.copy(alpha = 0.6f), topLeft = Offset(x(s), high), size = Size(x(e) - x(s), low - high))
            }
            val pressErr = pressError(p.from - noteFrom, noteMs)
            val releaseErr = releaseError(pTo - noteTo, noteMs)
            val pc = pressErrorColor(pressErr)
            val rc = releaseErrorColor(releaseErr)
            if (pressErr != ErrorLevel.GOOD) zone(pc, p.from, noteFrom)
            if (releaseErr != ErrorLevel.GOOD) zone(rc, pTo, noteTo)
            if (p.from.toDouble() >= tMin) drawLine(pc, Offset(xa, high), Offset(xa, low), strokeWidth = edgeStroke)
            if (pTo.toDouble() <= tMax) drawLine(rc, Offset(xb, high), Offset(xb, low), strokeWidth = edgeStroke)
        }

        drawGuideBoth(outline = true)

        if (still) return@Canvas // no "now", no fog, no runner: just the new rhythm

        // "Now"
        drawLine(Ink.copy(alpha = 0.7f), Offset(x(t0), 0f), Offset(x(t0), h), strokeWidth = thin)

        // The fog itself: a soft haze from where the guide stops to the right edge
        if (futureVisible < 1f && guideAlpha > 0f) {
            val fx = x(gMax)
            val band = 28.dp.toPx()
            drawRect(
                Brush.horizontalGradient(listOf(Color.Transparent, Ink.copy(alpha = 0.12f)), startX = fx - band, endX = fx + band),
                topLeft = Offset(fx - band, 0f),
                size = Size(w - fx + band, h)
            )
        }

        overlay?.invoke(this, ::x, high, low)
    }
}
