package com.example.rhythme

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.unit.dp
import com.example.rhythme.ui.theme.Ink
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.sin

// The running man of the two-player game, on the practice graph (free play and lessons): no
// coins or prizes here, only the run itself. He jumps onto each press, hops on a good note, leans
// back when let go too soon, and slips and runs on to the next wave when pressed too early. With
// no press he is carried left with his wave and, before it leaves the graph, slides down its end
// and runs to one of the next waves (the next one, or two or three on, at random), as in the game.

private const val P_JUMP_MS = 280L
private const val P_HOP_MS = 360L
private const val P_LEAN_MS = 480L
private const val P_SLIP_MS = 380L
private const val P_RUN_MS = 420L
private const val P_CLIMB_MS = 300L

internal class RunnerPose(val at: Double, val level: Float, val lift: Float, val tilt: Float, val shape: ManShape, val phase: Float)

/** Where the man is and what he does; times are on the graph's timeline (SystemClock.uptimeMillis). */
class PracticeRunner {
    private var jumpAt = 0L   // 0 = waiting on the ground line for the first press
    private var slip = false
    private var fromAt = 0.0
    private var fromLevel = 1f
    private var landAt = 0L
    private var landLow = false
    private var runTo = 0L
    private var standAt = 0L
    private var hopAt = 0L
    private var leanAt = 0L
    private var runMs = P_RUN_MS // a longer way takes longer

    fun reset() {
        jumpAt = 0L
        hopAt = 0L
        leanAt = 0L
    }

    /** A press at [t]; [guide] is the stretch of the guide in force then (null: none). */
    fun press(t: Long, guide: GuideAnchor?) {
        val (at, level) = where(t)
        fromAt = at
        fromLevel = level
        jumpAt = t
        hopAt = 0L
        leanAt = 0L
        if (guide == null) { // no guide to land on: he jumps where the press is
            slip = false
            landAt = t
            landLow = false
            runTo = 0L
            return
        }
        val nearest = guide.nearestNoteStart(t)
        val tolerance = maxOf(80L, guide.noteMs / 5)
        if (t < nearest - tolerance) {
            // Too early: lands short of the wave, slips, then runs to it and climbs it
            slip = true
            landAt = t
            landLow = true
            runTo = nearest
            runMs = P_RUN_MS
            standAt = nearest + guide.noteMs / 4
        } else {
            slip = false
            landAt = maxOf(t, nearest) + guide.noteMs / 3
            landLow = false
            runTo = 0L
        }
    }

    /** The press was let go after [ratio] of the note's length. */
    fun release(t: Long, ratio: Float) {
        when {
            abs(ratio - 1f) <= 0.13f -> hopAt = t
            ratio < 0.87f -> leanAt = t
        }
    }

    /**
     * No press for a while ([holding] = a finger is down now): when the wave he stands on is about
     * to leave the graph ([leftEdge] is the time at the graph's left edge), he slides down its end
     * and runs to one of the next waves of the [guide], at random, and climbs it. Before the first
     * press he runs from the ground line to a wave ahead the same way.
     */
    fun carry(now: Long, leftEdge: Double, guide: GuideAnchor?, holding: Boolean = false) {
        if (guide == null || !guide.active || holding || now < guide.at) return
        val first = jumpAt == 0L
        if (!first && now - jumpAt < P_JUMP_MS + P_SLIP_MS + runMs + P_CLIMB_MS) return
        val p = if (first) RunnerPose(now.toDouble(), 1f, 0f, 0f, ManShape.STAND, 0f) else pose(now)
        if (p.shape != ManShape.STAND) return
        val at = p.at
        if (!first && at > leftEdge + (now - leftEdge) * 0.25) return // still well on screen
        // The wave under him, and one of the next ones ahead of the "now" line
        val under = if (at >= guide.at) guide.at + ((at.toLong() - guide.at) / guide.cycleMs) * guide.cycleMs else guide.at
        val waveEnd = under + guide.noteMs
        val ahead = guide.nextNoteStart(now)
        val target = ahead + kotlin.random.Random.nextInt(3) * guide.cycleMs
        fromAt = at
        fromLevel = p.level
        jumpAt = now
        slip = true
        landAt = if (first || p.level > 0.5f) at.toLong() else maxOf(waveEnd, at.toLong() + 1) // slide off its end
        landLow = true
        runTo = target
        runMs = ((runTo - landAt) / 2).coerceIn(P_RUN_MS, 1500L)
        standAt = target + guide.noteMs / 4
        hopAt = 0L
        leanAt = 0L
    }

    private fun where(t: Long): Pair<Double, Float> = pose(t).let { it.at to it.level }

    private fun pose(now: Long): RunnerPose {
        if (jumpAt == 0L) return RunnerPose(now.toDouble(), 1f, 0f, 0f, ManShape.STAND, 0f)
        var e = now - jumpAt
        val landLevel = if (landLow) 1f else 0f
        if (e < P_JUMP_MS) {
            val f = e.toFloat() / P_JUMP_MS
            return RunnerPose(fromAt + (landAt - fromAt) * f, fromLevel + (landLevel - fromLevel) * f, 16f * 4f * f * (1f - f), 0f, ManShape.AIR, 0f)
        }
        e -= P_JUMP_MS
        var base = RunnerPose(landAt.toDouble(), landLevel, 0f, 0f, ManShape.STAND, 0f)
        if (slip) {
            if (e < P_SLIP_MS) return RunnerPose(landAt.toDouble(), 1f, 0f, -30f * sin(PI.toFloat() * e / P_SLIP_MS), ManShape.SLIP, 0f)
            e -= P_SLIP_MS
            if (runTo > 0L) {
                if (e < runMs) {
                    val f = e.toDouble() / runMs
                    return RunnerPose(landAt + (runTo - landAt) * f, 1f, 0f, 8f, ManShape.RUN, e / 75f)
                }
                e -= runMs
                if (e < P_CLIMB_MS) return RunnerPose(runTo.toDouble(), 1f - e.toFloat() / P_CLIMB_MS, 0f, 6f, ManShape.CLIMB, e / 80f)
                base = RunnerPose(standAt.toDouble(), 0f, 0f, 0f, ManShape.STAND, 0f)
            }
        }
        val hop = now - hopAt
        val lean = now - leanAt
        return when {
            hopAt > 0L && hop < P_HOP_MS -> RunnerPose(base.at, base.level, 12f * sin(PI.toFloat() * hop / P_HOP_MS), 0f, ManShape.AIR, 0f)
            leanAt > 0L && lean < P_LEAN_MS -> RunnerPose(base.at, base.level, 0f, -28f * sin(PI.toFloat() * lean / P_LEAN_MS), ManShape.LEAN_BACK, 0f)
            else -> base
        }
    }

    /** Draws him on the graph: [x] turns a time into a position, [high]/[low] are the wave's top and the ground. */
    fun DrawScope.draw(now: Long, x: (Double) -> Float, high: Float, low: Float) {
        val p = pose(now)
        val h = 20.dp.toPx()
        val foot = Offset(x(p.at), high + (low - high) * p.level - p.lift.dp.toPx())
        if (foot.x < -h || foot.x > size.width + h) return
        val (arms, legs) = manLimbs(p.shape, p.phase)
        drawFigure(foot, h, Ink, p.tilt, arms, legs)
    }
}
