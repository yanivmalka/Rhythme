package com.example.rhythme

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.unit.dp
import com.example.rhythme.ui.theme.Hit
import com.example.rhythme.ui.theme.Miss
import kotlin.math.abs

// When to let go: while the pad is held, a ring outside the pad shrinks at a steady pace toward a
// target circle (the pad's outer ring), and touches it exactly when the note's time is up. Around the target
// is a band: letting go while the ring is inside it counts as a success. At first the band is wide,
// so a beginner succeeds from the start; it narrows as the player gets it right, down to a thin
// line that asks for real precision, and widens again a little when they get stuck.

private const val WINDOW_START = 0.25f // ± share of the note's length, at first and at the widest
private const val WINDOW_MIN = 0.06f   // at the narrowest
private const val HITS_TO_NARROW = 3
private const val MISSES_TO_WIDEN = 2

/** How forgiving the release band is now ([window]: ± share of the note); learns from each release. */
class ReleaseCoach {
    var window by mutableFloatStateOf(WINDOW_START)
        private set
    private var hits = 0
    private var misses = 0

    /** A release after [ratio] of the note's length; true when it was inside the band. */
    fun onRelease(ratio: Float): Boolean {
        val hit = abs(ratio - 1f) <= window
        if (hit) {
            misses = 0
            if (++hits >= HITS_TO_NARROW) {
                hits = 0
                window = maxOf(WINDOW_MIN, window * 0.8f)
            }
        } else {
            hits = 0
            if (++misses >= MISSES_TO_WIDEN) {
                misses = 0
                window = minOf(WINDOW_START, window * 1.25f)
            }
        }
        return hit
    }
}

/**
 * Draws the release ring in a circle the size of the pad. [progress] = held / target (null: not
 * holding). [noteMs]: the note's length, for the distance the ring travels (a fast note starts
 * closer to the target, so the eye can follow it). [flash] 0..1 after a release, [flashHit] how
 * it went. [alpha]: the whole thing fades with the pulse on the graph.
 */
fun DrawScope.drawReleaseRing(
    progress: Float?, window: Float, noteMs: Long, flash: Float, flashHit: Boolean, alpha: Float,
    targetRadius: Float? = null, maxGap: Float? = null
) {
    if (alpha <= 0f || (progress == null && flash <= 0f)) return
    val c = center
    // By default the target is inside the pad; the play screen puts it on the pad's outer ring, so
    // the ring closes in from outside, where the finger doesn't hide it
    val target = targetRadius ?: 58.dp.toPx()
    val gap = (noteMs * 0.12f).dp.toPx().coerceIn(minOf(26.dp.toPx(), maxGap ?: Float.MAX_VALUE), maxGap ?: 56.dp.toPx())
    val half = (gap * window).coerceAtLeast(1.5.dp.toPx())
    val p = progress
    val r = if (p == null) null else (target + gap * (1f - p)).coerceAtLeast(8.dp.toPx())
    val inBand = p != null && abs(p - 1f) <= window
    val late = p != null && p > 1f + window

    // The band around the target: soft; green while the ring is in it; after a release it flashes
    // green (inside) or red (outside)
    val bandColor = when {
        flash > 0f && p == null -> (if (flashHit) Hit else Miss).copy(alpha = 0.6f * flash)
        inBand -> Hit.copy(alpha = 0.45f)
        else -> Color.White.copy(alpha = 0.16f)
    }
    drawCircle(bandColor.copy(alpha = bandColor.alpha * alpha), radius = target, center = c, style = Stroke(width = 2 * half))
    // The target line itself
    drawCircle(Color.White.copy(alpha = 0.55f * alpha), radius = target, center = c, style = Stroke(width = 1.dp.toPx()))
    // The shrinking ring
    if (r != null) {
        val ringColor = when {
            late -> Miss
            inBand -> Hit
            else -> Color.White
        }
        drawCircle(ringColor.copy(alpha = 0.9f * alpha), radius = r, center = c, style = Stroke(width = 3.dp.toPx()))
    }
}

/**
 * When to press: between notes, a ring outside the pad closes in at a steady pace onto the pad's
 * outer ring ([targetRadius]) and touches it when the next note is due, so the wait itself shows
 * the press coming. Right at that moment (±[nowMs]) it lights up green and pulses: press now.
 * [untilMs] is the time left to the next note (negative: it is already due), [approachMs] how
 * long the ring takes to close in.
 */
fun DrawScope.drawPressRing(untilMs: Long, approachMs: Long, nowMs: Long, targetRadius: Float, maxGap: Float, alpha: Float) {
    if (alpha <= 0f || approachMs <= 0L || untilMs > approachMs || untilMs < -nowMs) return
    val c = center
    val p = 1f - untilMs.toFloat() / approachMs // 0 when it appears, 1 when the note is due
    val now = abs(untilMs) <= nowMs
    if (now) {
        // Press now: a green ring on the target that pulses outward
        val f = ((untilMs + nowMs).toFloat() / (2 * nowMs)).coerceIn(0f, 1f) // 1 → 0 across the moment
        drawCircle(Hit.copy(alpha = 0.55f * alpha), radius = targetRadius, center = c, style = Stroke(width = 10.dp.toPx()))
        drawCircle(Hit.copy(alpha = 0.8f * f * alpha), radius = targetRadius + maxGap * (1f - f) * 0.6f, center = c, style = Stroke(width = 3.dp.toPx()))
        return
    }
    val r = targetRadius + maxGap * (1f - p.coerceIn(0f, 1f))
    // Faint at first, clearer as the press comes
    drawCircle(Color.White.copy(alpha = (0.25f + 0.6f * p) * alpha), radius = r, center = c, style = Stroke(width = 3.dp.toPx()))
}
