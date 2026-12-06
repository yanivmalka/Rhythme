package com.example.rhythme

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.unit.dp
import com.example.rhythme.ui.theme.Ink
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.sin
import kotlin.random.Random

// The running man of the two-player game, on the practice graph (free play and lessons): no
// coins or prizes here, only the run itself. He jumps onto each press and slips and runs on to the
// next wave when pressed too early. With no press he is carried left with his wave and, near the
// edge, moves on to the next one, a different way each time: a jump, a fall off the wave and a run
// and climb up the next one, or a wave to the player first. He also has moods, to keep the eye on
// him: after a good release a happy move (hop, cheer, dance, wave), with a bigger celebration on a
// streak; after a bad one a complaint (lean back, head shake, hands on hips, stamp, shrug); and now
// and then, standing about, a neutral one (stretch, look around).

private const val P_JUMP_MS = 280L
private const val P_SLIP_MS = 380L
private const val P_RUN_MS = 420L
private const val P_CLIMB_MS = 300L
private const val P_FALL_MS = 340L
private const val IDLE_BEFORE_MOVE_MS = 2500L

internal class RunnerPose(val at: Double, val level: Float, val lift: Float, val tilt: Float, val shape: ManShape, val phase: Float, val headDrop: Float = 0f)

/** One mood move: its shape for [ms], with a little bounce ([lift] dp), a sway ([tilt]° × [sways]) and limbs moving [cycles] times. */
private class Gesture(val shape: ManShape, val ms: Long, val lift: Float = 0f, val tilt: Float = 0f, val sways: Float = 0f, val cycles: Float = 0f, val headDrop: Float = 0f)

private val HAPPY = listOf(
    Gesture(ManShape.AIR, 360, lift = 12f),                    // a hop
    Gesture(ManShape.CHEER, 650, lift = 5f, cycles = 2f),      // hooray, bouncing
    Gesture(ManShape.DANCE, 900, cycles = 3f),                 // a little dance
    Gesture(ManShape.WAVE, 800, cycles = 3f)                   // a wave to the player
)
private val VICTORY = Gesture(ManShape.DANCE, 1400, lift = 6f, cycles = 5f, tilt = 10f, sways = 3f)
private val CLOSE_VICTORY = Gesture(ManShape.CHEER, 700, lift = 14f, cycles = 2f)
private val COMPLAIN = listOf(
    Gesture(ManShape.HIPS, 750, tilt = 9f, sways = 4f),        // hands on hips, shaking his head
    Gesture(ManShape.STOMP, 650, cycles = 3f),                 // stamping his foot
    Gesture(ManShape.SHRUG, 650, headDrop = 0.08f),            // hands thrown out
    Gesture(ManShape.HIPS, 800, headDrop = 0.1f)               // hands on hips, head down
)
private val LEAN = Gesture(ManShape.LEAN_BACK, 480, tilt = -28f, sways = 0.5f) // let go too soon
private val NEUTRAL = listOf(
    Gesture(ManShape.STRETCH, 1000, lift = 2f),                // a stretch
    Gesture(ManShape.STAND, 1000, tilt = 7f, sways = 2f),      // looking around
    Gesture(ManShape.WAVE, 800, cycles = 3f)
)

/** How he gets from a wave about to leave the graph to the next one. */
private enum class Carry { JUMP, FALL, WAVE_THEN_JUMP }

/** Where the man is and what he does; times are on the graph's timeline (SystemClock.uptimeMillis). */
class PracticeRunner(private val rnd: Random = Random) {
    private var jumpAt = 0L   // 0 = waiting on the ground line for the first press
    private var slip = false
    private var fall = false  // this move is a fall off the wave (then the slip, run and climb)
    private var fromAt = 0.0
    private var fromLevel = 1f
    private var landAt = 0L
    private var landLow = false
    private var runTo = 0L
    private var standAt = 0L
    private var gesture: Gesture? = null
    private var gestureAt = 0L
    private var lastEventAt = 0L
    private var plan: Carry? = null

    fun reset() {
        jumpAt = 0L
        gesture = null
        plan = null
    }

    /** A press at [t]; [guide] is the stretch of the guide in force then (null: none). */
    fun press(t: Long, guide: GuideAnchor?) {
        val (at, level) = where(t)
        fromAt = at
        fromLevel = level
        jumpAt = t
        fall = false
        gesture = null
        plan = null
        lastEventAt = t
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
            standAt = nearest + guide.noteMs / 4
        } else {
            slip = false
            landAt = maxOf(t, nearest) + guide.noteMs / 3
            landLow = false
            runTo = 0L
        }
    }

    /**
     * The press was let go after [ratio] of the note's length; [good]: inside the release band.
     * [streak]: good releases in a row so far (a milestone of it gets a celebration).
     */
    fun release(t: Long, ratio: Float, good: Boolean, streak: Int) {
        lastEventAt = t
        val g = when {
            good && streak >= 3 && isMilestone(streak) -> if (streak >= 8) VICTORY else CLOSE_VICTORY
            good -> HAPPY.random(rnd)
            ratio < 1f && rnd.nextBoolean() -> LEAN
            else -> COMPLAIN.random(rnd)
        }
        start(g, t)
    }

    private fun isMilestone(n: Int): Boolean { // 3, 5, 8, 13, 21 …
        var a = 3
        var b = 5
        while (a < n) { val c = a + b; a = b; b = c }
        return a == n
    }

    private fun start(g: Gesture, t: Long) {
        gesture = g
        gestureAt = t
    }

    private fun busy(now: Long): Boolean =
        jumpAt == 0L || now - jumpAt < P_JUMP_MS + P_SLIP_MS + P_RUN_MS + P_CLIMB_MS + P_FALL_MS

    /**
     * Called every frame. With no press for a while, when the wave he stands on is about to leave
     * the graph ([leftEdge] is the time at the graph's left edge), he moves on to the next wave of
     * the [guide], a different way each time. Standing about for long, he does a neutral move.
     */
    fun carry(now: Long, leftEdge: Double, guide: GuideAnchor?) {
        if (busy(now) || guide == null) return
        val (at, _) = where(now)
        val span = now - leftEdge
        val g = gesture
        val gestureOn = g != null && now - gestureAt < g.ms

        // Near the edge: pick how to move on (once per wave)
        if (at <= leftEdge + span * 0.3) {
            val p = plan ?: run {
                val r = rnd.nextFloat()
                val c = if (r < 0.45f) Carry.JUMP else if (r < 0.8f) Carry.FALL else Carry.WAVE_THEN_JUMP
                plan = c
                if (c == Carry.WAVE_THEN_JUMP) start(Gesture(ManShape.WAVE, 600, cycles = 2f), now)
                c
            }
            when (p) {
                Carry.FALL -> if (at <= leftEdge + span * 0.2 && !gestureOn) {
                    // Off the wave and down to the ground, then a run to the next wave and up it
                    val next = guide.nextNoteStart(at.toLong() + 1)
                    fromAt = at
                    fromLevel = 0f
                    jumpAt = now
                    fall = true
                    slip = true
                    landAt = at.toLong()
                    landLow = true
                    runTo = next
                    standAt = next + guide.noteMs / 4
                    gesture = null
                    plan = null
                    lastEventAt = now
                }
                else -> if (at <= leftEdge + span * 0.12 && !gestureOn) {
                    val next = guide.nextNoteStart(now - guide.cycleMs / 2)
                    fromAt = at
                    fromLevel = 0f
                    jumpAt = now
                    fall = false
                    slip = false
                    landAt = next + guide.noteMs / 4
                    landLow = false
                    runTo = 0L
                    gesture = null
                    plan = null
                    lastEventAt = now
                }
            }
            return
        }
        // Standing about: now and then a neutral move, to stay lively
        if (!gestureOn && now - lastEventAt > IDLE_BEFORE_MOVE_MS && rnd.nextFloat() < 0.01f) {
            start(NEUTRAL.random(rnd), now)
            lastEventAt = now
        }
    }

    private fun where(t: Long): Pair<Double, Float> = pose(t).let { it.at to it.level }

    private fun pose(now: Long): RunnerPose {
        if (jumpAt == 0L) return RunnerPose(now.toDouble(), 1f, 0f, 0f, ManShape.STAND, 0f)
        var e = now - jumpAt
        val landLevel = if (landLow) 1f else 0f
        val flyMs = if (fall) P_FALL_MS else P_JUMP_MS
        if (e < flyMs) {
            val f = e.toFloat() / flyMs
            // A jump arcs high; a fall is a small hop off the edge and down
            val arc = if (fall) 6f else 16f
            val tilt = if (fall) -20f * f else 0f
            return RunnerPose(fromAt + (landAt - fromAt) * f, fromLevel + (landLevel - fromLevel) * f * f, arc * 4f * f * (1f - f), tilt, ManShape.AIR, 0f)
        }
        e -= flyMs
        var base = RunnerPose(landAt.toDouble(), landLevel, 0f, 0f, ManShape.STAND, 0f)
        if (slip) {
            if (e < P_SLIP_MS) return RunnerPose(landAt.toDouble(), 1f, 0f, -30f * sin(PI.toFloat() * e / P_SLIP_MS), ManShape.SLIP, 0f)
            e -= P_SLIP_MS
            if (runTo > 0L) {
                if (e < P_RUN_MS) {
                    val f = e.toDouble() / P_RUN_MS
                    return RunnerPose(landAt + (runTo - landAt) * f, 1f, 0f, 8f, ManShape.RUN, e / 75f)
                }
                e -= P_RUN_MS
                if (e < P_CLIMB_MS) return RunnerPose(runTo.toDouble(), 1f - e.toFloat() / P_CLIMB_MS, 0f, 6f, ManShape.CLIMB, e / 80f)
                base = RunnerPose(standAt.toDouble(), 0f, 0f, 0f, ManShape.STAND, 0f)
            }
        }
        val g = gesture ?: return base
        val ge = now - gestureAt
        if (ge < 0 || ge >= g.ms) return base
        val f = ge.toFloat() / g.ms
        val lift = if (g.lift == 0f) 0f else g.lift * abs(sin(PI.toFloat() * f * maxOf(1f, g.cycles)))
        val tilt = if (g.sways == 0f) g.tilt else g.tilt * sin(2f * PI.toFloat() * f * g.sways)
        return RunnerPose(base.at, base.level, lift, tilt, g.shape, f * g.cycles, g.headDrop)
    }

    /** Draws him on the graph: [x] turns a time into a position, [high]/[low] are the wave's top and the ground. */
    fun DrawScope.draw(now: Long, x: (Double) -> Float, high: Float, low: Float) {
        val p = pose(now)
        val h = 20.dp.toPx()
        val foot = Offset(x(p.at), high + (low - high) * p.level - p.lift.dp.toPx())
        if (foot.x < -h || foot.x > size.width + h) return
        val (arms, legs) = manLimbs(p.shape, p.phase)
        drawFigure(foot, h, Ink, p.tilt, arms, legs, headDrop = p.headDrop)
    }
}
