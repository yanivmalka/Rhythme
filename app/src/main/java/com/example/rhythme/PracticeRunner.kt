package com.example.rhythme

import android.os.SystemClock
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.unit.dp
import com.example.rhythme.ui.theme.Gold
import com.example.rhythme.ui.theme.Hit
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
//
// Auto mode: when the player only listens (no press for a few seconds while the music plays) he
// turns another color, with a small still "play" badge over his head, and he plays by himself: a right jump onto
// every note, in time. Nothing is marked on the graph, it is only a show. Optionally a second
// little man joins him then. The mate plays apart, on the older waves: he has his own "now" line,
// dashed, toward the left of the graph, and jumps there on each wave as it passes, a few seconds
// after the first man. Now and then they meet: the first man, carried along, reaches the mate's
// wave (sometimes they help each other there for a moment, a leg up and a cheer) and runs back to
// his own place; or the mate runs ahead to the first man's wave and later jumps back to his line.
//
// At a fast tempo the jumps get a ride or a trick, a few notes at a time: a paper plane, a
// motorbike, a pogo stick, rolled up into a bouncing ball, a cartwheel or a flip.

private const val P_JUMP_MS = 280L
private const val P_SLIP_MS = 380L
private const val P_RUN_MS = 420L
private const val P_CLIMB_MS = 300L
private const val P_FALL_MS = 340L
private const val IDLE_BEFORE_MOVE_MS = 2500L
/** No press for this long while the music plays: he plays by himself. */
private const val AUTO_AFTER_MS = 4000L
/** A guide cycle (note + rest) this short or shorter counts as fast: rides and tricks. */
private const val FAST_CYCLE_MS = 600L

/** The second man's color: violet, apart from the first one and from the score colors. */
private val MateViolet = Color(0xFF9B7BFF)

/** How he jumps at a fast tempo (kept for a few notes, then another one). */
internal enum class Style { PLANE, MOTO, POGO, BALL, CARTWHEEL, FLIP }

/** [flight]: how far through a jump (0..1), or -1 when on his feet. */
internal class RunnerPose(
    val at: Double, val level: Float, val lift: Float, val tilt: Float, val shape: ManShape, val phase: Float,
    val headDrop: Float = 0f, val flight: Float = -1f
)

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
private val BECKON = Gesture(ManShape.WAVE, 700, cycles = 3f)  // "come on, up here!"

/** How he gets from a wave about to leave the graph to the next one. */
private enum class Carry { JUMP, FALL, WAVE_THEN_JUMP }

/** Where the mate's own "now" line is, as a share of the graph's past (0 = left edge, 1 = the now line). */
private const val MATE_LINE = 0.45f
/** A run across the graph (a meeting between the two): slower than a run to the next wave. */
private const val LONG_RUN_MS = 1000L

/** Where the man is and what he does; times are on the graph's timeline (SystemClock.uptimeMillis). */
class PracticeRunner(private val rnd: Random = Random, private val isMate: Boolean = false) {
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
    private var flyMs = P_JUMP_MS
    private var arc = 16f

    // Fast tempo: the ride or trick of the jumps, for a few more notes
    private var style: Style? = null
    private var styleLeft = 0

    // Auto mode
    /** He plays by himself (the player only listens). */
    var auto = false
        private set
    /** A second man joins him in auto mode. */
    var duo = false
    private var lastUserAt = 0L
    private var lastAutoNote = Long.MIN_VALUE
    private var autoReleaseAt = 0L
    private var autoStreak = 0
    private val mate: PracticeRunner by lazy { PracticeRunner(rnd, isMate = true) }
    private var lag = 0L               // how far behind the first man the mate lives (ms of the timeline)
    private var mateLastNote = Long.MIN_VALUE
    private var visiting = false       // the first man lets his wave carry him to the mate's
    private var meetUntil = 0L         // together on one wave, helping each other, until then
    private var runMs = P_RUN_MS

    fun reset(t: Long = SystemClock.uptimeMillis()) {
        jumpAt = 0L
        gesture = null
        plan = null
        style = null
        styleLeft = 0
        auto = false
        lastUserAt = t
        lastAutoNote = Long.MIN_VALUE
        autoReleaseAt = 0L
        autoStreak = 0
        if (!isMate) mate.reset(t)
    }

    /** A press of the player at [t]; [guide] is the stretch of the guide in force then (null: none). */
    fun press(t: Long, guide: GuideAnchor?) {
        lastUserAt = t
        auto = false
        autoReleaseAt = 0L
        jump(t, guide)
    }

    private fun jump(t: Long, guide: GuideAnchor?, arcScale: Float = 1f) {
        val (at, level) = where(t)
        fromAt = at
        fromLevel = level
        jumpAt = t
        fall = false
        gesture = null
        plan = null
        lastEventAt = t
        pickStyle(guide)
        runMs = P_RUN_MS
        flyMs = if (guide == null) P_JUMP_MS else minOf(P_JUMP_MS, maxOf(140L, guide.cycleMs / 2))
        arc = 16f * arcScale * when (style) {
            Style.POGO -> 1.5f
            Style.PLANE, Style.MOTO -> 0.6f
            Style.CARTWHEEL, Style.FLIP -> 1.3f
            else -> 1f
        }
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

    /** At a fast tempo every jump has a ride or a trick, the same one for 5 to 9 notes. */
    private fun pickStyle(guide: GuideAnchor?) {
        if (guide == null || guide.cycleMs > FAST_CYCLE_MS) {
            style = null
            styleLeft = 0
            return
        }
        if (style == null || styleLeft <= 0) {
            style = Style.entries.filter { it != style }.random(rnd)
            styleLeft = rnd.nextInt(5, 10)
        }
        styleLeft--
    }

    /** A miss on purpose (auto mode, for the show): lands short of the note at [note], slips, runs and climbs. */
    private fun missOnto(now: Long, note: Long, guide: GuideAnchor) {
        val (at, level) = where(now)
        fromAt = at
        fromLevel = level
        jumpAt = now
        fall = false
        gesture = null
        plan = null
        lastEventAt = now
        flyMs = minOf(P_JUMP_MS, maxOf(140L, guide.cycleMs / 2))
        arc = 10f
        runMs = P_RUN_MS
        slip = true
        landLow = true
        landAt = note - minOf(guide.restMs / 2, 200L)
        runTo = note
        standAt = note + guide.noteMs / 4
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
        jumpAt == 0L || now - jumpAt < flyMs + P_SLIP_MS + runMs + P_CLIMB_MS + P_FALL_MS

    /**
     * Auto mode, called every frame: [enabled] while the music plays and the finger is off the pad.
     * After a few seconds with no press he takes over and jumps onto every note of the [guide].
     */
    fun autoTick(now: Long, guide: GuideAnchor?, enabled: Boolean) {
        if (!enabled || guide == null) {
            if (!enabled) lastUserAt = now // the few seconds count from when it resumes
            auto = false
            return
        }
        if (!auto && now - lastUserAt >= AUTO_AFTER_MS) {
            auto = true
            autoStreak = 0
            visiting = false
            meetUntil = 0L
            if (duo) mate.jumpAt = 0L
        }
        if (!auto) return
        val n = guide.nearestNoteStart(now)
        if (n >= guide.at && now >= n && now - n < 150 && n != lastAutoNote) {
            lastAutoNote = n
            if (duo && !visiting && lag > guide.cycleMs && rnd.nextFloat() < 0.07f) {
                visiting = true // this time he stays on his wave and lets it carry him to the mate
            }
            if (!visiting) {
                jump(now, guide)
                autoReleaseAt = n + guide.noteMs
            }
        }
        if (autoReleaseAt > 0L && now >= autoReleaseAt) {
            autoReleaseAt = 0L
            autoStreak++
            if (rnd.nextFloat() < 0.45f || isMilestone(autoStreak)) release(now, 1f, true, autoStreak)
        }
        if (duo) mateTick(now, guide)
    }

    /**
     * The mate, living [lag] behind: he jumps on each wave as it passes his dashed line. Now and then
     * he runs ahead to the first man's wave; when the first man comes visiting, they meet.
     */
    private fun mateTick(now: Long, guide: GuideAnchor) {
        val mt = now - lag
        val (leadAt, _) = where(now)
        if (visiting && meetUntil == 0L && !busy(now) && leadAt <= mt + guide.noteMs / 2 && rnd.nextBoolean()) {
            // Together on one wave for a moment: the mate gives him a leg up, both cheer
            meetUntil = now + 1400
            start(Gesture(ManShape.AIR, 500, lift = 22f), now)
            mate.start(Gesture(ManShape.CHEER, 1200, lift = 4f, cycles = 3f), mt)
        }
        if (visiting && !busy(now) && leadAt <= mt + guide.noteMs / 2 && (meetUntil == 0L || now >= meetUntil)) {
            // Then apart again: he drops off, and runs back to his own place
            visiting = false
            meetUntil = 0L
            fromAt = leadAt
            fromLevel = 0f
            jumpAt = now
            fall = true
            slip = true
            landAt = leadAt.toLong()
            landLow = true
            runTo = guide.nextNoteStart(now)
            standAt = runTo + guide.noteMs / 4
            runMs = LONG_RUN_MS
            gesture = null
            lastEventAt = now
            mate.start(if (rnd.nextBoolean()) Gesture(ManShape.SHRUG, 650) else BECKON, mt)
            return
        }
        if (mt < guide.at) return
        val n = guide.nearestNoteStart(mt)
        if (mt >= n && mt - n < 150 && n != mateLastNote) {
            mateLastNote = n
            val r = rnd.nextFloat()
            when {
                r < 0.06f && !visiting -> { // off to the first man's wave, running
                    mate.runTo(mt, guide.nextNoteStart(now), guide)
                    start(BECKON, now)
                }
                r < 0.18f -> mate.missOnto(mt, n, guide) // he misses, slips, and climbs on
                else -> {
                    mate.jump(mt, guide)
                    if (rnd.nextFloat() < 0.3f) mate.start(HAPPY.random(rnd), mt + mate.flyMs + guide.noteMs / 2)
                }
            }
        }
    }

    /** A hop down off his wave and a long run along the ground to the wave at [target], then up it. */
    private fun runTo(t: Long, target: Long, guide: GuideAnchor) {
        val (at, level) = where(t)
        fromAt = at
        fromLevel = level
        jumpAt = t
        fall = true
        slip = true
        landAt = at.toLong()
        landLow = true
        runTo = target
        standAt = target + guide.noteMs / 4
        runMs = LONG_RUN_MS
        gesture = null
        plan = null
        lastEventAt = t
    }

    /**
     * Called every frame. With no press for a while, when the wave he stands on is about to leave
     * the graph ([leftEdge] is the time at the graph's left edge), he moves on to the next wave of
     * the [guide], a different way each time. Standing about for long, he does a neutral move.
     */
    fun carry(now: Long, leftEdge: Double, guide: GuideAnchor?) {
        lag = ((now - leftEdge) * (1f - MATE_LINE)).toLong()
        if (auto && duo) mate.carry(now - lag, leftEdge, guide)
        if (visiting) return // carried along on purpose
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
                    flyMs = P_JUMP_MS
                    arc = 16f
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
        val fly = if (fall) P_FALL_MS else flyMs
        if (e < fly) {
            val f = e.toFloat() / fly
            // A jump arcs high; a fall is a small hop off the edge and down
            val a = if (fall) 6f else arc
            val tilt = if (fall) -20f * f else 0f
            return RunnerPose(fromAt + (landAt - fromAt) * f, fromLevel + (landLevel - fromLevel) * f * f, a * 4f * f * (1f - f), tilt, ManShape.AIR, 0f, flight = f)
        }
        e -= fly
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
        val g = gesture ?: return base
        val ge = now - gestureAt
        if (ge < 0 || ge >= g.ms) return base
        val f = ge.toFloat() / g.ms
        val lift = if (g.lift == 0f) 0f else g.lift * abs(sin(PI.toFloat() * f * maxOf(1f, g.cycles)))
        val tilt = if (g.sways == 0f) g.tilt else g.tilt * sin(2f * PI.toFloat() * f * g.sways)
        return RunnerPose(base.at, base.level, lift, tilt, g.shape, f * g.cycles, g.headDrop)
    }

    /** Draws him (and in auto mode his mate) on the graph: [x] turns a time into a position, [high]/[low] are the wave's top and the ground. */
    fun DrawScope.draw(now: Long, x: (Double) -> Float, high: Float, low: Float) {
        val p = pose(now)
        val h = 20.dp.toPx()
        val foot = Offset(x(p.at), high + (low - high) * p.level - p.lift.dp.toPx())
        val color = if (auto) Hit else Ink
        if (auto && duo) {
            // The mate's own "now" line, dashed, and the mate on it (drawn first, behind)
            val lx = x((now - lag).toDouble())
            val dash = 4.dp.toPx()
            var y = high - 6.dp.toPx()
            while (y < low) {
                drawLine(MateViolet.copy(alpha = 0.55f), Offset(lx, y), Offset(lx, minOf(y + dash, low)), 1.2.dp.toPx())
                y += dash * 2
            }
            with(mate) { drawMate(now - lag, x, high, low) }
        }
        drawOne(p, foot, h, color, now)
        if (auto) drawAutoRope(foot, h, now, Gold)
    }

    /** The mate, in his own time [mt] (behind the first man's). */
    private fun DrawScope.drawMate(mt: Long, x: (Double) -> Float, high: Float, low: Float) {
        val p = pose(mt)
        val h = 17.dp.toPx()
        val foot = Offset(x(p.at), high + (low - high) * p.level - p.lift.dp.toPx())
        drawOne(p, foot, h, MateViolet, mt)
        drawAutoRope(foot, h, mt + 300, MateViolet)
    }

    /** One man in his pose, with the ride or trick of a fast tempo. */
    private fun DrawScope.drawOne(p: RunnerPose, foot0: Offset, h: Float, color: Color, now: Long) {
        if (foot0.x < -h * 2 || foot0.x > size.width + h * 2) return
        var foot = foot0
        var shape = p.shape
        var tilt = p.tilt
        val stroke = h * 0.1f
        when (style) {
            Style.BALL -> { // rolled up into a ball that bounces from wave to wave
                val r = h * 0.38f
                val squash = if (p.flight < 0f && p.flight > -0.5f) 1f else 1f
                val c = foot + Offset(0f, -r * squash)
                drawCircle(color, r, c)
                val spin = ((now % 500L) / 500f) * 360f * (if (p.flight >= 0f) 2f else 0.4f)
                rotate(spin, pivot = c) {
                    drawLine(Color.White.copy(alpha = 0.7f), c - Offset(r * 0.7f, 0f), c + Offset(r * 0.7f, 0f), stroke * 0.8f, StrokeCap.Round)
                    drawCircle(Color.White.copy(alpha = 0.8f), r * 0.16f, c + Offset(0f, -r * 0.45f)) // his head peeking out
                }
                return
            }
            Style.PLANE -> { // sits on a paper plane
                val w = h * 0.9f
                val base = foot + Offset(0f, -h * 0.05f)
                val plane = Path().apply {
                    moveTo(base.x + w * 0.6f, base.y - h * 0.08f)
                    lineTo(base.x - w * 0.5f, base.y - h * 0.22f)
                    lineTo(base.x - w * 0.25f, base.y + h * 0.02f)
                    lineTo(base.x - w * 0.5f, base.y + h * 0.16f)
                    close()
                }
                rotate(if (p.flight >= 0f) -12f + 24f * p.flight else 0f, pivot = base) {
                    drawPath(plane, color.copy(alpha = 0.35f))
                    drawPath(plane, color, style = Stroke(stroke * 0.7f))
                }
                foot = base + Offset(0f, -h * 0.12f)
                shape = ManShape.CROUCH
            }
            Style.MOTO -> { // on a little motorbike: two wheels, leaning forward
                val wr = h * 0.2f
                val ground = foot
                drawCircle(color, wr, ground + Offset(-h * 0.36f, -wr), style = Stroke(stroke))
                drawCircle(color, wr, ground + Offset(h * 0.36f, -wr), style = Stroke(stroke))
                drawLine(color, ground + Offset(-h * 0.36f, -wr), ground + Offset(0f, -wr * 2.2f), stroke, StrokeCap.Round)
                drawLine(color, ground + Offset(0f, -wr * 2.2f), ground + Offset(h * 0.36f, -wr), stroke, StrokeCap.Round)
                drawLine(color, ground + Offset(h * 0.3f, -wr * 3.2f), ground + Offset(h * 0.36f, -wr), stroke, StrokeCap.Round) // fork
                foot = ground + Offset(0f, -wr * 2.2f)
                shape = ManShape.CROUCH
                tilt += 14f
                if (p.flight >= 0f) tilt -= 20f * sin(PI.toFloat() * p.flight) // a wheelie in the air
            }
            Style.POGO -> { // bounces on a pogo stick
                val stick = h * 0.5f
                val squeeze = if (p.flight < 0f) 0.75f else 1f
                val bottom = foot
                val top = bottom + Offset(0f, -stick * squeeze)
                drawLine(color, bottom, top, stroke, StrokeCap.Round)
                // the spring
                val coils = 4
                for (i in 0 until coils) {
                    val y0 = bottom.y - stick * squeeze * (0.15f + 0.5f * i / coils)
                    val y1 = bottom.y - stick * squeeze * (0.15f + 0.5f * (i + 0.5f) / coils)
                    drawLine(color, Offset(bottom.x - h * 0.1f, y0), Offset(bottom.x + h * 0.1f, y1), stroke * 0.6f)
                }
                drawLine(color, top + Offset(-h * 0.18f, h * 0.12f), top + Offset(h * 0.18f, h * 0.12f), stroke, StrokeCap.Round) // footrests
                foot = top + Offset(0f, h * 0.1f)
                shape = ManShape.STAND
            }
            Style.CARTWHEEL -> if (p.flight >= 0f) {
                tilt += 360f * p.flight
                shape = ManShape.SHRUG // arms and legs out like a star
            }
            Style.FLIP -> if (p.flight >= 0f) {
                tilt -= 360f * p.flight
                shape = ManShape.CROUCH // tucked
            }
            null -> {}
        }
        val (arms, legs) = manLimbs(shape, p.phase)
        if ((style == Style.CARTWHEEL || style == Style.FLIP) && p.flight >= 0f) {
            // Turn about his middle, not his feet
            val mid = foot + Offset(0f, -h * 0.45f)
            rotate(tilt, pivot = mid) { drawFigure(foot, h, color, 0f, arms, legs, headDrop = p.headDrop) }
        } else {
            drawFigure(foot, h, color, tilt, arms, legs, headDrop = p.headDrop)
        }
    }

    /**
     * Auto mode's sign: a small still badge over his head (a "play" triangle in a circle). It
     * doesn't move, so the eye isn't pulled to it; his color already tells him apart.
     */
    @Suppress("UNUSED_PARAMETER")
    private fun DrawScope.drawAutoRope(foot: Offset, h: Float, now: Long, color: Color) {
        val c = foot + Offset(0f, -h * 1.32f)
        val r = h * 0.2f
        drawCircle(color, r, c)
        val tri = Path().apply {
            moveTo(c.x - r * 0.35f, c.y - r * 0.5f)
            lineTo(c.x + r * 0.55f, c.y)
            lineTo(c.x - r * 0.35f, c.y + r * 0.5f)
            close()
        }
        drawPath(tri, Color.White)
    }
}
