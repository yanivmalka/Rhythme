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
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import kotlin.math.abs
import kotlin.math.ceil
import kotlin.math.floor
import kotlin.math.roundToLong

/** Where "now" sits across the graph: the past before it, the upcoming guide after it. */
/** Notes of a change of rhythm (imitate mode): faster than the player's own note, and slower. */
val FasterWave = Color(0xFFFF9F43)
val SlowerWave = Color(0xFF6FA8FF)

const val GRAPH_NOW_AT = 0.6f // where the two-player screen has it: what is coming flows in from the right

/** In the fog, the wave that has passed "now" stays, faint: enough to see what went wrong. */
private const val PAST_IN_FOG = 0.4f

/**
 * A stretch of the guide rhythm: from [at] on, notes of [noteMs] alternate with rests of
 * [restMs]. It lasts until the next anchor, or until [until] when the guide was told to stop.
 * Times are SystemClock.uptimeMillis().
 */
/**
 * [mark]: a change of rhythm made by the app (imitate mode, RhythmVary.kt): +1 faster than the
 * player's own note, -1 slower, 0 none. The graph paints such notes in their own color as they come.
 */
data class GuideAnchor(val at: Long, val noteMs: Long, val restMs: Long, val until: Long = Long.MAX_VALUE, val mark: Int = 0) {
    val cycleMs: Long get() = noteMs + restMs
    val active: Boolean get() = noteMs > 0

    /** Start of the first guide note at or after [t]. */
    fun nextNoteStart(t: Long): Long =
        if (t <= at) at else at + ((t - at + cycleMs - 1) / cycleMs) * cycleMs

    /** Start of the guide note nearest to [t]. */
    fun nearestNoteStart(t: Long): Long =
        at + ((t - at).toDouble() / cycleMs).roundToLong().coerceAtLeast(0) * cycleMs
}

/** One press on the pad. [to] is null while the finger is still down; [ratio] = held / target once scored. */
data class PressMark(val from: Long, val to: Long?, val ratio: Float?)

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
    preview: GuideAnchor? = null,
    /** A marker on the "now" line that moves like the player's finger: down on the wave while pressing. */
    myMarker: Boolean = false,
    /** A second marker, in another color, that moves like the app's own finger playing the guide. */
    guideMarker: Boolean = false,
    /** The note's length and the allowed error (± share): the press being held is colored by them as it goes. */
    holdTargetMs: Long = 0L,
    holdWindow: Float = 0.13f,
    /**
     * 0..1, read while drawing: the running man's stage show is on (auto mode). The "now" line
     * fades to a faint one and its markers go away, so the stage is his.
     */
    quiet: () -> Float = { 0f }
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
        // In the fog (even when the wave ahead is gone) what has passed "now" still shows, faintly
        val fogged = guideAlpha < 1f || futureVisible < 1f
        val pastAlpha = if (fogged) PAST_IN_FOG else guideAlpha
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

        // Beat ticks under the time axis; the first beat of each bar is longer and gold
        if (beats != null && beats.pulseMs > 1.0) {
            var k = ceil((tMin - beats.origin) / beats.pulseMs).toLong()
            while (true) {
                val t = beats.origin + k * beats.pulseMs
                if (t > gMax) break
                val barStart = Math.floorMod(k, beats.pulsesPerBar.toLong()) == 0L
                drawLine(
                    if (barStart) StarGold.copy(alpha = 0.75f * guideAlpha) else Ink.copy(alpha = 0.4f * guideAlpha),
                    Offset(x(t), low),
                    Offset(x(t), low + (if (barStart) 8.dp else 4.dp).toPx()),
                    strokeWidth = thin
                )
                k++
            }
        }

        // The guide, pass 1: its notes as a soft background, then (pass 2, over the presses) its outline.
        // Drawn in two parts: what has passed "now" and what is coming, each with its own strength.
        val guideStroke = 1.5.dp.toPx()
        fun drawGuidePart(outline: Boolean, lo: Double, hi: Double, alpha: Float) {
            if (alpha <= 0f || hi <= lo) return
            anchors.forEachIndexed { i, a ->
                if (!a.active) return@forEachIndexed
                // A change of rhythm has its own color, warm = faster, cool = slower
                val tint = when {
                    a.mark > 0 -> FasterWave
                    a.mark < 0 -> SlowerWave
                    else -> Ink
                }
                val guideFill = tint.copy(alpha = (if (a.mark != 0) 0.22f else 0.10f) * alpha)
                val guideColor = tint.copy(alpha = (if (a.mark != 0) 0.85f else 0.55f) * alpha)
                val segStart = maxOf(a.at.toDouble(), lo)
                val segEnd = minOf(anchors.getOrNull(i + 1)?.at?.toDouble() ?: hi, a.until.toDouble(), hi)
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
        fun drawGuide(outline: Boolean) {
            if (still) { drawGuidePart(outline, tMin, gMax, 1f); return }
            // With the wave gone, a note shows only once it has fully passed the "now" line: not
            // bit by bit while it crosses, which would give the answer away mid-note
            var pastEnd = t0
            if (guideAlpha <= 0f) {
                val g = anchors.lastOrNull { it.at <= t0 }?.takeIf { it.active && t0 < it.until }
                if (g != null) {
                    val pos = (t0 - g.at) % g.cycleMs
                    if (pos < g.noteMs) pastEnd = t0 - pos
                }
            }
            drawGuidePart(outline, tMin, pastEnd, pastAlpha)
            drawGuidePart(outline, t0, gMax, guideAlpha)
        }
        drawGuide(outline = false)

        // The player's presses, painted over the background
        for (p in presses) {
            val to = (p.to?.toDouble() ?: t0).coerceAtMost(tMax)
            val from = p.from.toDouble().coerceAtLeast(tMin)
            if (to <= from) continue
            val xa = x(from)
            val xb = x(to)
            // Still held: green in the release band, red once past it (not only when let go)
            val live = if (p.to == null && holdTargetMs > 0) {
                val r = ((t0 - p.from) / holdTargetMs).toFloat()
                when {
                    r > 1f + holdWindow -> com.example.rhythme.ui.theme.Miss
                    r >= 1f - holdWindow -> com.example.rhythme.ui.theme.Hit
                    else -> FillBlue
                }
            } else FillBlue
            drawRect(
                (p.ratio?.let { scoreColor(it) } ?: live).copy(alpha = 0.7f),
                topLeft = Offset(minOf(xa, xb), high),
                size = Size(abs(xb - xa), low - high)
            )
        }

        drawGuide(outline = true)

        if (still) return@Canvas // no "now", no fog, no runner: just the new rhythm

        // "Now" (faint while the running man's show is on)
        val q = quiet().coerceIn(0f, 1f)
        drawLine(Ink.copy(alpha = 0.7f - 0.55f * q), Offset(x(t0), 0f), Offset(x(t0), h), strokeWidth = thin)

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

        // The markers on the "now" line: a triangle whose tip touches the wave while the finger is
        // down and lifts off it when the finger is up. The player's is gold and filled; the app's
        // (imitate mode) is a violet outline, so where they meet the player is with the app.
        val mx = x(t0)
        val mw = 6.dp.toPx()
        val lifted = high - 12.dp.toPx()
        fun marker(tipY: Float, color: Color, filled: Boolean) {
            val tri = androidx.compose.ui.graphics.Path().apply {
                moveTo(mx - mw, tipY - 1.6f * mw)
                lineTo(mx + mw, tipY - 1.6f * mw)
                lineTo(mx, tipY)
                close()
            }
            if (q >= 1f) return
            val color = color.copy(alpha = color.alpha * (1f - q))
            if (filled) drawPath(tri, color)
            else drawPath(tri, color, style = androidx.compose.ui.graphics.drawscope.Stroke(width = 2.dp.toPx()))
        }
        if (guideMarker && futureVisible >= 1f && guideAlpha > 0f) {
            // Like the two-player screen: on the wave through a note; when it ends the finger lifts
            // quickly, then comes down faster and faster to touch the next wave just as it starts
            val g = anchors.lastOrNull { it.at <= t0 }?.takeIf { it.active && t0 < it.until }
            if (g != null) {
                val pos = (t0 - g.at) % g.cycleMs
                val y = if (pos < g.noteMs) high else {
                    val f = ((pos - g.noteMs).toFloat() / g.restMs.coerceAtLeast(1L)).coerceIn(0f, 1f)
                    val lift = 0.3f
                    if (f < lift) {
                        val u = f / lift
                        high - (high - lifted) * (1f - (1f - u) * (1f - u) * (1f - u))
                    } else {
                        val v = (f - lift) / (1f - lift)
                        val a = 3.5f
                        lifted + (high - lifted) * ((kotlin.math.exp(a * v) - 1f) / (kotlin.math.exp(a) - 1f))
                    }
                }
                marker(y, com.example.rhythme.RootViolet, filled = false)
            }
        }
        if (myMarker) {
            // Down onto the wave in a moment when pressed, up again when let go
            val last = presses.lastOrNull()
            val down = when {
                last == null -> 0f
                last.to == null -> ((t0 - last.from) / 70.0).toFloat().coerceIn(0f, 1f)
                else -> 1f - ((t0 - last.to) / 120.0).toFloat().coerceIn(0f, 1f)
            }
            marker(lifted + (high - lifted) * down, StarGold, filled = true)
        }

        overlay?.invoke(this, ::x, high, low)
    }
}
