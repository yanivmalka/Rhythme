package com.example.rhythme

import android.os.SystemClock
import androidx.annotation.StringRes
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.unit.dp
import com.example.rhythme.ui.theme.Gold
import com.example.rhythme.ui.theme.Hit
import com.example.rhythme.ui.theme.Ink
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.asin
import kotlin.math.cos
import kotlin.math.floor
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
// At a fast tempo the jumps get a ride or a trick, a few notes at a time: a bicycle (up on its back
// wheel when the wave is too short for both wheels), a pogo stick, rolled up into a ball, a
// flic-flac (hands on one wave, feet landing on the next) or a flip. In auto mode he may turn into a
// paper plane that doesn't land at all: it glides back and forth over the graph, enjoying the music.
//
// With no music he leaves the waves: he runs (or walks) to the left edge and waits there, waving,
// looking around, tapping his foot, and in the end sits down. When the music starts he runs to the
// "now" line to meet the first wave there: a press then is his jump onto it (a long leap if he is
// still on his way); with no press, he climbs up onto it.
//
// With no rest between the notes (one long flat wave) there is nothing to jump between: he dances
// on the wave at the "now" line, in time with the notes; at a fast tempo he does tricks instead.
//
// His legs never step faster than the music: at most one step per note (a limb cycle every two
// notes). In auto mode the player may choose, instead of the stage show, that he walks along the
// waves or hangs from them like a rope, hand over hand, swinging across the rests; then he moves
// along the waves no faster than they flow (he may keep his place on the screen, never overtake).

private const val P_JUMP_MS = 280L
private const val P_SLIP_MS = 380L
private const val P_RUN_MS = 420L
private const val P_CLIMB_MS = 300L
private const val P_FALL_MS = 340L
private const val P_DROP_MS = 300L
/** Where he waits with no music, as a share of the graph's width from the left. */
private const val IDLE_AT = 0.07f
/** Running and walking speeds, in graph widths per second. */
private const val RUN_SPEED = 0.9f
private const val WALK_SPEED = 0.3f
/** Waiting this long with no music, he sits down (and the screen stops redrawing him). */
private const val SIT_AFTER_MS = 30000L
/** One back-and-forth of the paper plane across the graph. */
private const val GLIDE_PERIOD_MS = 7000f
/** The plane's gentle rise and fall. */
private const val GLIDE_BOB_MS = 2300f
private const val IDLE_BEFORE_MOVE_MS = 2500L
/** No press for this long while the music plays: he plays by himself. */
private const val AUTO_AFTER_MS = 4000L
/** A guide cycle (note + rest) this short or shorter counts as fast: rides and tricks. */
private const val FAST_CYCLE_MS = 600L

/** The second man's color: violet, apart from the first one and from the score colors. */
private val MateViolet = Color(0xFF9B7BFF)

/** What he does when he plays by himself (auto mode): the stage show, a walk on the waves, or hanging from them. */
enum class RunnerMotion(@StringRes val nameRes: Int) {
    SHOW(R.string.runner_motion_show),
    WALK(R.string.runner_motion_walk),
    HANG(R.string.runner_motion_hang)
}

/** Walking or hanging: where on the screen he keeps (a share of the width), drifting back toward the left one. */
private const val ROPE_KEEP_AT = 0.3f
/** ...meanwhile going along the waves this much slower than they flow (so he drifts back to it). */
private const val ROPE_DRIFT_RATE = 0.8

/** How he jumps at a fast tempo (kept for a few notes, then another one). */
internal enum class Style { PLANE, BIKE, POGO, BALL, FLICFLAC, FLIP }

/** Where he is in the music: on the waves, waiting off them at the left edge, or running to meet them. */
private enum class RunnerStage { PLAY, IDLE, APPROACH }

/** Dance moves on a wave with no rests (slow and medium tempos), a few notes each. */
private enum class DanceMove { STEP, BOUNCE, SWAY, STOMP, HOP, WAVE, TURN }
/** ...and the tricks of a fast tempo. */
private enum class DanceTrick { FLIP, CARTWHEEL, SPIN, POGO, BALL, HANDSTAND }

/** [flight]: how far through a jump (0..1), or -1 when on his feet. */
/** [spin]: a turn of the whole body about its middle (flips, handstands), in degrees; [facing]: -1 = to the left. */
internal class RunnerPose(
    val at: Double, val level: Float, val lift: Float, val tilt: Float, val shape: ManShape, val phase: Float,
    val headDrop: Float = 0f, val flight: Float = -1f, val spin: Float = 0f, val facing: Float = 1f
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
/** Waiting at the edge for the music. The first one is always a wave to the player. */
private val WAITING = listOf(
    Gesture(ManShape.WAVE, 1100, cycles = 4f),                 // hello!
    Gesture(ManShape.STAND, 1400, tilt = 8f, sways = 2f),      // looking around: where is the music?
    Gesture(ManShape.STRETCH, 1200, lift = 2f),                // a stretch
    Gesture(ManShape.STOMP, 1100, cycles = 4f),                // tapping his foot
    Gesture(ManShape.AIR, 900, lift = 8f, cycles = 3f),        // hopping on the spot to keep warm
    Gesture(ManShape.HIPS, 1100, tilt = 6f, sways = 2f)        // hands on hips: well?
)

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
    // The stage show of auto mode (StageShow.kt): off the waves, across the whole width
    private val show = StageShow(rnd)
    private var showOn = false         // the first man is on the stage
    private var mateOnStage = false    // the mate is on the stage
    private var segmentEnd = 0L        // when the cast changes again (who is on the stage, who on the waves)
    private var quietOn = false        // auto mode: the "now" line is faint
    private var quietFrom = 0L
    private var lastGuide: GuideAnchor? = null
    /** The metronome's clicks: the stage show keeps time with them (set every frame by the screen). */
    var beat: BeatTicks? = null
    private var lag = 0L               // how far behind the first man the mate lives (ms of the timeline)
    private var mateLastNote = Long.MIN_VALUE
    private var visiting = false       // the first man lets his wave carry him to the mate's
    private var meetUntil = 0L         // together on one wave, helping each other, until then
    private var runMs = P_RUN_MS
    private var slipMs = P_SLIP_MS     // 0: straight to the climb (no press met the wave)
    private var handAt = 0.0           // flic-flac: where his hands come down

    // Off the waves (waiting at the edge, running to the "now" line): where he is on the screen
    private var stage = RunnerStage.PLAY
    private var span = 4000.0          // ms of the timeline from the left edge to the "now" line
    private var sx = GRAPH_NOW_AT      // share of the graph's width
    private var sLevel = 1f
    private var sLift = 0f
    private var sTilt = 0f
    private var sShape = ManShape.STAND
    private var sPhase = 0f
    private var sHead = 0f
    private var sFacing = 1f
    private var stageAt = 0L
    private var fromSx = 0f
    private var fromSLevel = 1f
    private var approachMs = 0L
    private var idleMove: Gesture? = null
    private var idleMoveAt = 0L
    private var idleNextAt = 0L
    /** Sat down after a long wait: nothing moves, the screen may stop redrawing him. */
    var settled = false
        private set

    // A wave with no rests: he dances on it at the "now" line
    private var danceGuide: GuideAnchor? = null
    private var dancing = false
    private var danceLag = 0.0         // how far left of the line he was when the dance began (he trots back)
    private var danceSince = 0L
    private var danceOrder = DanceMove.entries.shuffled(rnd)
    private var trickOrder = DanceTrick.entries.shuffled(rnd)

    // The paper plane of auto mode, gliding over the graph
    private var glideAt = 0L
    private var glideFromSx = 0.5f
    private var glideFromLevel = 0f
    private var lastStyle: Style? = null

    // Auto mode without the stage show: walking along the waves, or hanging from them
    /** Set by the screen every frame. */
    var motion = RunnerMotion.SHOW
    /** The stretch of the guide at a point of the timeline (the screen's waves), set by the screen. */
    var waveAt: ((Double) -> GuideAnchor?)? = null
    private var ropeOn = false
    private var ropeAt = 0.0           // where he is on the timeline
    private var ropeRate = ROPE_DRIFT_RATE
    private var ropeLast = 0L
    /** A note + rest of the music: his legs step no faster than one step a note. */
    private var paceMs = 0L

    /** A limb cycle's progress after [e] ms: [base] ms a cycle, never quicker than two notes. */
    private fun pace(e: Long, base: Float): Float = e / maxOf(base, 2f * paceMs)

    // For the bicycle: the length of a note's wave on the screen
    private var noteMs = 0L
    private var wavePx = 0f

    private fun atOf(frac: Float, now: Long): Double = now - (GRAPH_NOW_AT - frac) / GRAPH_NOW_AT * span
    private fun fracOf(at: Double, now: Long): Float = (GRAPH_NOW_AT - (now - at) / span * GRAPH_NOW_AT).toFloat()
    private fun gliding() = style == Style.PLANE && glideAt != 0L

    /**
     * Called every frame, before the others: [real] is the clock (it runs on while the graph stands
     * still), [now] the graph's time, [leftEdge] the time at its left edge, [playing] whether the
     * music plays. Off the waves he lives in screen positions, so he can move about with the graph still.
     */
    fun stage(real: Long, now: Long, leftEdge: Double, playing: Boolean, guide: GuideAnchor?) {
        span = (now - leftEdge).coerceAtLeast(1.0)
        if (guide != null) { noteMs = guide.noteMs; paceMs = guide.cycleMs }
        if (!playing && stage != RunnerStage.IDLE) {
            // The music stopped: off the wave and to the left edge
            val p = pose(now)
            sx = fracOf(p.at, now).coerceIn(-0.1f, 1.1f)
            fromSx = sx
            fromSLevel = p.level.coerceIn(-0.5f, 1f)
            sLevel = fromSLevel
            stage = RunnerStage.IDLE
            stageAt = real
            idleMove = null
            idleNextAt = 0L
            settled = false
            auto = false
            endShow(real)
            style = null
            styleLeft = 0
            glideAt = 0L
            dancing = false
            gesture = null
        } else if (playing && stage == RunnerStage.IDLE) {
            // The music starts: he runs to the "now" line, to get there just as a note does
            stage = RunnerStage.APPROACH
            stageAt = real
            fromSx = sx
            fromSLevel = 1f
            settled = false
            val dist = abs(GRAPH_NOW_AT - sx)
            val runMs = (dist / RUN_SPEED * 1000f).toLong().coerceAtLeast(250L)
            val meet = guide?.nextNoteStart(real + runMs * 3 / 4) ?: (real + runMs)
            approachMs = (meet - real - 40).coerceIn(250L, 2500L)
        }
        when (stage) {
            RunnerStage.IDLE -> idleTick(real)
            RunnerStage.APPROACH -> if (real - stageAt >= approachMs) {
                // At the line, on the ground: a press now jumps him onto the wave; without one he climbs it
                stage = RunnerStage.PLAY
                jumpAt = 0L
                gesture = null
                sx = GRAPH_NOW_AT
            } else approachTick(real)
            RunnerStage.PLAY -> {}
        }
        // A wave with no rests: dancing (once he is up on it)
        danceGuide = guide?.takeIf { it.restMs == 0L && stage == RunnerStage.PLAY }
        val dancingNow = danceGuide != null && jumpAt != 0L && !busy(now) && !gliding() && !ropeOn
        if (dancingNow && !dancing) {
            val b = pose(now)
            danceLag = (now - b.at).coerceIn(0.0, span)
            danceSince = now
            danceOrder = DanceMove.entries.shuffled(rnd)
            trickOrder = DanceTrick.entries.shuffled(rnd)
        }
        dancing = dancingNow
        if (dancing) danceGuide?.let { g ->
            val fast = g.cycleMs <= FAST_CYCLE_MS
            style = if (!fast) null else when (trickAt(now, g)) {
                DanceTrick.POGO -> Style.POGO
                DanceTrick.BALL -> Style.BALL
                else -> null
            }
        }
    }

    private fun idleTick(real: Long) {
        val e = real - stageAt
        sLift = 0f; sTilt = 0f; sPhase = 0f; sHead = 0f; sFacing = 1f; sShape = ManShape.STAND
        // Down off the wave first
        val dropMs = if (fromSLevel < 0.98f) P_DROP_MS else 0L
        if (e < dropMs) {
            val f = e.toFloat() / dropMs
            sx = fromSx
            sLevel = fromSLevel + (1f - fromSLevel) * f * f
            sLift = 8f * sin(PI.toFloat() * f)
            sShape = ManShape.AIR
            sTilt = -12f
            return
        }
        sLevel = 1f
        // Then along the ground to the edge: a run from far, a walk from near
        val dist = abs(fromSx - IDLE_AT)
        val running = dist > 0.3f
        val goMs = (dist / (if (running) RUN_SPEED else WALK_SPEED) * 1000f).toLong()
        val e2 = e - dropMs
        if (e2 < goMs) {
            val f = e2.toFloat() / goMs
            sx = fromSx + (IDLE_AT - fromSx) * f
            sShape = ManShape.RUN
            sPhase = e2 / (if (running) 75f else 150f)
            sFacing = if (IDLE_AT < fromSx) -1f else 1f
            sTilt = if (running) 10f else 3f
            return
        }
        sx = IDLE_AT
        // Waiting for the music, facing where it comes from
        if (e2 - goMs > SIT_AFTER_MS) {
            sShape = ManShape.CROUCH
            settled = true
            return
        }
        if (idleNextAt == 0L) idleNextAt = real
        if (real >= idleNextAt) {
            val g = if (idleMove == null) WAITING[0] else WAITING.filter { it !== idleMove }.random(rnd)
            idleMove = g
            idleMoveAt = real
            idleNextAt = real + g.ms + rnd.nextLong(800L, 2200L)
        }
        val g = idleMove ?: return
        val ge = real - idleMoveAt
        if (ge >= g.ms) return
        val f = ge.toFloat() / g.ms
        sShape = g.shape
        sLift = if (g.lift == 0f) 0f else g.lift * abs(sin(PI.toFloat() * f * maxOf(1f, g.cycles)))
        sTilt = if (g.sways == 0f) g.tilt else g.tilt * sin(2f * PI.toFloat() * f * g.sways)
        sPhase = f * g.cycles
        sHead = g.headDrop
    }

    private fun approachTick(real: Long) {
        val e = real - stageAt
        val f = (e.toFloat() / approachMs).coerceIn(0f, 1f)
        sx = fromSx + (GRAPH_NOW_AT - fromSx) * f
        sLevel = 1f
        sLift = 0f
        sHead = 0f
        sShape = ManShape.RUN
        val speed = abs(GRAPH_NOW_AT - fromSx) * 1000f / approachMs // widths per second
        sPhase = pace(e, if (speed > 0.5f) 75f else 130f)
        sTilt = if (speed > 0.5f) 10f else 4f
        sFacing = if (GRAPH_NOW_AT >= fromSx) 1f else -1f
    }

    /** With no press meeting the wave at the "now" line, he climbs up onto it there. */
    private fun climbOnto(t: Long) {
        fromAt = t.toDouble()
        fromLevel = 1f
        jumpAt = t
        fall = false
        slip = true
        slipMs = 0L
        flyMs = 0L
        landAt = t
        landLow = true
        runTo = t
        runMs = 0L
        standAt = t
        gesture = null
        plan = null
        lastEventAt = t
    }

    private fun moveAt(now: Long, g: GuideAnchor): DanceMove {
        val k = ((now - g.at).coerceAtLeast(0L) / g.cycleMs)
        return danceOrder[((k / 4) % danceOrder.size).toInt()]
    }
    private fun trickAt(now: Long, g: GuideAnchor): DanceTrick {
        val k = ((now - g.at).coerceAtLeast(0L) / g.cycleMs)
        return trickOrder[((k / 4) % trickOrder.size).toInt()]
    }

    /** Dancing on a wave with no rests, at the "now" line, in time with the notes. */
    private fun dancePose(now: Long, g: GuideAnchor): RunnerPose {
        val since = now - danceSince
        if (since < 450 && danceLag > 1.0) { // first a trot back to the line
            val f = since / 450f
            return RunnerPose(now - danceLag * (1f - f), 0f, 0f, 8f, ManShape.RUN, pace(since, 75f))
        }
        val at = now.toDouble()
        val u = ((now - g.at).coerceAtLeast(0L).toDouble() / g.cycleMs)
        val k = u.toLong()               // which note
        val f = (u - k).toFloat()        // how far through it
        val uf = u.toFloat()
        val bounce = abs(sin(PI.toFloat() * f))
        if (g.cycleMs > FAST_CYCLE_MS) {
            return when (moveAt(now, g)) {
                DanceMove.STEP -> RunnerPose(at, 0f, 2f * bounce, 0f, ManShape.DANCE, uf / 2f)
                DanceMove.BOUNCE -> RunnerPose(at, 0f, 6f * bounce, 0f, ManShape.CHEER, 0f)
                DanceMove.SWAY -> RunnerPose(at, 0f, 1f * bounce, 12f * sin(PI.toFloat() * uf), ManShape.DANCE, 0.25f)
                DanceMove.STOMP -> RunnerPose(at, 0f, 0f, 3f * sin(PI.toFloat() * uf), ManShape.STOMP, uf)
                DanceMove.HOP -> RunnerPose(at, 0f, 9f * bounce, 0f, ManShape.AIR, 0f)
                DanceMove.WAVE -> RunnerPose(at, 0f, 1.5f * bounce, 0f, ManShape.WAVE, uf)
                DanceMove.TURN -> RunnerPose(at, 0f, 3f * bounce, 0f, ManShape.DANCE, uf / 2f, facing = if (k % 2 == 0L) 1f else -1f)
            }
        }
        // Fast: tricks, most of them over two notes
        val v = ((k % 2) + f) / 2f
        return when (trickAt(now, g)) {
            DanceTrick.FLIP -> RunnerPose(at, 0f, 16f * sin(PI.toFloat() * v), 0f, ManShape.CROUCH, 0f, flight = v, spin = 360f * v)
            DanceTrick.CARTWHEEL -> RunnerPose(at, 0f, 5.2f * sin(PI.toFloat() * v), 0f, ManShape.SHRUG, 0f, flight = v, spin = 360f * v)
            DanceTrick.SPIN -> RunnerPose(at, 0f, 4f * bounce, 0f, ManShape.STRETCH, 0f, facing = if (floor(v * 4f).toInt() % 2 == 0) 1f else -1f)
            DanceTrick.POGO -> RunnerPose(at, 0f, 12f * bounce, 0f, ManShape.STAND, 0f, flight = if (bounce > 0.1f) f else -1f)
            DanceTrick.BALL -> RunnerPose(at, 0f, 10f * bounce, 0f, ManShape.CROUCH, 0f, flight = if (bounce > 0.1f) f else -1f)
            DanceTrick.HANDSTAND -> RunnerPose(at, 0f, 5.2f + bounce, 8f * sin(PI.toFloat() * uf), ManShape.STRETCH, 0f, spin = 180f)
        }
    }

    /** The plane of auto mode: back and forth over the graph, rising and falling, never landing. */
    private fun glidePose(now: Long): RunnerPose {
        val e = (now - glideAt).toFloat()
        val w = 2f * PI.toFloat() / GLIDE_PERIOD_MS
        val phi = asin(((glideFromSx - 0.5f) / 0.38f).coerceIn(-1f, 1f))
        val fx = 0.5f + 0.38f * sin(w * e + phi)
        val vx = cos(w * e + phi)
        val bob = 2f * PI.toFloat() * e / GLIDE_BOB_MS
        val fy = 0.12f + 0.2f * sin(bob)
        val blend = (e / 700f).coerceIn(0f, 1f) // from where he took off into the glide
        val x = glideFromSx + (fx - glideFromSx) * blend
        val level = glideFromLevel + (fy - glideFromLevel) * blend
        return RunnerPose(atOf(x, now), level, 0f, 12f * cos(bob), ManShape.CROUCH, 0f, flight = 0.5f, facing = if (vx >= 0f) 1f else -1f)
    }

    fun reset(t: Long = SystemClock.uptimeMillis()) {
        jumpAt = 0L
        glideAt = 0L
        dancing = false
        ropeOn = false
        slipMs = P_SLIP_MS
        gesture = null
        plan = null
        style = null
        styleLeft = 0
        auto = false
        showOn = false
        mateOnStage = false
        quietOn = false
        show.clear()
        lastUserAt = t
        lastAutoNote = Long.MIN_VALUE
        autoReleaseAt = 0L
        autoStreak = 0
        if (!isMate) mate.reset(t)
    }

    /** A press of the player at [t]; [guide] is the stretch of the guide in force then (null: none). */
    fun press(t: Long, guide: GuideAnchor?) {
        lastUserAt = t
        val from = where(t) // from wherever he is: the edge, on his way, the plane, the stage...
        auto = false
        endShow(t)
        autoReleaseAt = 0L
        stage = RunnerStage.PLAY
        settled = false
        if (style == Style.PLANE) { style = null; styleLeft = 0 } // the plane is only for auto mode
        glideAt = 0L
        jump(t, guide, from)
    }

    private fun jump(t: Long, guide: GuideAnchor?, from: Pair<Double, Float>? = null, arcScale: Float = 1f) {
        val (at, level) = from ?: where(t)
        fromAt = at
        fromLevel = level
        jumpAt = t
        fall = false
        gesture = null
        plan = null
        lastEventAt = t
        slipMs = P_SLIP_MS
        pickStyle(guide)
        if (style == Style.PLANE) { // auto mode: off into a glide, no landing
            glideAt = t
            glideFromSx = fracOf(at, t)
            glideFromLevel = level
            slip = false
            landAt = t
            runTo = 0L
            flyMs = 0L
            return
        }
        glideAt = 0L
        runMs = P_RUN_MS
        flyMs = if (guide == null) P_JUMP_MS else minOf(P_JUMP_MS, maxOf(140L, guide.cycleMs / 2))
        arc = 16f * arcScale * when (style) {
            Style.POGO -> 1.5f
            Style.PLANE, Style.BIKE -> 0.6f
            Style.FLIP -> 1.3f
            Style.FLICFLAC -> 0.2f // the body turns about its middle, close over the waves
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
        // From far (the edge of the screen, or on his way to the line): a long, high leap
        if (landAt - fromAt > span * 0.35) {
            flyMs = 520L
            arc = 34f
        }
        // Flic-flac: the hands come down at the end of the wave he leaves, the feet on the next
        if (style == Style.FLICFLAC) {
            val k = floor((fromAt - guide.at) / guide.cycleMs)
            val end = guide.at + k * guide.cycleMs + guide.noteMs
            handAt = if (end > fromAt && end < landAt) end - guide.noteMs * 0.12 else (fromAt + landAt) / 2
            handAt = if (landAt > fromAt) handAt.coerceIn(fromAt, landAt.toDouble()) else fromAt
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
            // The paper plane only in auto mode (it doesn't land, so it can't follow presses)
            val next = Style.entries.filter { it != style && it != lastStyle && (it != Style.PLANE || auto) }.random(rnd)
            lastStyle = style
            style = next
            styleLeft = if (next == Style.PLANE) rnd.nextInt(10, 19) else rnd.nextInt(5, 10)
        }
        if (style != Style.PLANE) styleLeft--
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
        slipMs = P_SLIP_MS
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
        jumpAt == 0L || now - jumpAt < flyMs + slipMs + runMs + P_CLIMB_MS + P_FALL_MS

    /**
     * Auto mode, called every frame: [enabled] while the music plays and the finger is off the pad.
     * After a few seconds with no press he takes over and jumps onto every note of the [guide].
     */
    fun autoTick(now: Long, guide: GuideAnchor?, enabled: Boolean) {
        if (stage != RunnerStage.PLAY) { // not on the waves yet
            lastUserAt = now
            auto = false
            return
        }
        if (!enabled || guide == null) {
            if (!enabled) lastUserAt = now // the few seconds count from when it resumes
            auto = false
            if (showOn || ropeOn) leadOffStage(now)
            endShow(now)
            if (gliding()) { // the plane comes down where it is
                glideAt = 0L
                style = null
                styleLeft = 0
                val (at, level) = where(now)
                jumpAt = now; fromAt = at; fromLevel = level.coerceAtMost(1f); fall = true; slip = false
                landAt = at.toLong(); landLow = true; runTo = 0L; slipMs = P_SLIP_MS; gesture = null
            }
            return
        }
        if (!auto && now - lastUserAt >= AUTO_AFTER_MS) {
            auto = true
            autoStreak = 0
            visiting = false
            meetUntil = 0L
            if (duo) mate.jumpAt = 0L
            quietOn = true
            quietFrom = now
            // The stage show begins: everyone on the stage first, from wherever they are (or he
            // starts walking along the waves, or hanging from them, from where he is)
            if (motion == RunnerMotion.SHOW) recast(now, true, duo) else startRope(now)
        }
        if (!auto) return
        lastGuide = guide
        if (motion != RunnerMotion.SHOW) {
            // Walking or hanging (also when the choice changed in the middle of a show)
            if (!ropeOn) startRope(now)
            if (showOn || mateOnStage) { showOn = false; mateOnStage = false; show.clear() }
            ropeTick(now)
            return
        }
        if (ropeOn) { recast(now, true, duo); ropeOn = false } // back to the show, from where he is
        if (now >= segmentEnd) planSegment(now)
        val n = guide.nearestNoteStart(now)
        val legato = guide.restMs == 0L
        if (!showOn) leadOnWaves(now, guide, n, legato) // on the stage he keeps the show's time (StageShow.kt)
        if (duo && !legato && !mateOnStage) mateTick(now, guide)
    }

    /** Auto mode, walking or hanging: from where he is, along the waves. */
    private fun startRope(now: Long) {
        val p = pose(now)
        val lo = atOf(0.12f, now)
        val hi = atOf(GRAPH_NOW_AT, now)
        ropeAt = p.at.coerceIn(lo, hi)
        ropeLast = now
        ropeRate = ROPE_DRIFT_RATE
        ropeOn = true
        glideAt = 0L
        style = null
        styleLeft = 0
        dancing = false
        visiting = false
        gesture = null
    }

    /**
     * Along the waves, never faster than they flow: at most as fast as they (then he keeps his place
     * on the screen), mostly a little slower, so he drifts back toward [ROPE_KEEP_AT] and keeps there.
     */
    private fun ropeTick(now: Long) {
        val dt = (now - ropeLast).coerceIn(0L, 120L)
        ropeLast = now
        ropeRate = if (fracOf(ropeAt, now) <= ROPE_KEEP_AT) 1.0 else ROPE_DRIFT_RATE
        ropeAt += dt * ropeRate
    }

    /** Auto mode, the first man on the waves: a jump onto every note, a plane now and then. */
    private fun leadOnWaves(now: Long, guide: GuideAnchor, n: Long, legato: Boolean) {
        if (n >= guide.at && now >= n && now - n < 150 && n != lastAutoNote) {
            lastAutoNote = n
            if (legato) {
                // No rests: he dances on the wave by himself (no jumps)
                if (gliding()) { glideAt = 0L; style = null; styleLeft = 0; jump(now, guide) }
                autoReleaseAt = 0L
            } else if (gliding()) {
                // The plane glides on for a while, then comes down onto a wave
                if (guide.cycleMs > FAST_CYCLE_MS || --styleLeft <= 0) {
                    val from = where(now)
                    glideAt = 0L
                    lastStyle = Style.PLANE
                    style = null
                    styleLeft = 0
                    jump(now, guide, from)
                    autoReleaseAt = n + guide.noteMs
                }
            } else {
                if (duo && !mateOnStage && !visiting && lag > guide.cycleMs && rnd.nextFloat() < 0.07f) {
                    visiting = true // this time he stays on his wave and lets it carry him to the mate
                }
                if (!visiting) {
                    jump(now, guide)
                    autoReleaseAt = if (gliding()) 0L else n + guide.noteMs
                }
            }
        }
        if (autoReleaseAt > 0L && now >= autoReleaseAt) {
            autoReleaseAt = 0L
            autoStreak++
            if (rnd.nextFloat() < 0.45f || isMilestone(autoStreak)) release(now, 1f, true, autoStreak)
        }
    }

    /**
     * Auto mode: the whole show is on the stage, free of the "now" line (and of the mate's dashed
     * line): the first man, and his mate when the pair is on, perform across the whole width and
     * never go back to the waves at the line until the player presses again.
     */
    private fun planSegment(now: Long) {
        recast(now, true, duo)
    }

    /** Puts [lead] / [mate] on the stage (true) or the waves (false); whoever joins the stage runs in from where he is. */
    private fun recast(now: Long, lead: Boolean, withMate: Boolean) {
        val m = withMate && duo
        var leadFrom: Pair<Float, Float>? = null
        var mateFrom: Pair<Float, Float>? = null
        if (lead && !showOn) {
            val p = pose(now)
            leadFrom = fracOf(p.at, now).coerceIn(-0.05f, 1.05f) to ((1f - p.level) * stageHigh + p.lift / 20f).coerceAtLeast(0f)
            glideAt = 0L
            style = null
            styleLeft = 0
            dancing = false
            visiting = false
            gesture = null
        }
        if (!lead && showOn) leadOffStage(now)
        if (m && !mateOnStage) {
            val p = mate.pose(now - lag)
            mateFrom = fracOf(p.at, now).coerceIn(-0.05f, 1.05f) to ((1f - p.level) * stageHigh + p.lift / 17f).coerceAtLeast(0f)
            visiting = false
        }
        if (!m && mateOnStage) mate.jumpAt = 0L // back at his dashed line, up onto the next wave
        showOn = lead
        mateOnStage = m
        if (lead || m) show.cast(now, lead, m, leadFrom, mateFrom) else show.clear()
        segmentEnd = now + rnd.nextLong(6000L, 12000L)
    }

    /** Off the stage: down where he is, then on with the waves. */
    private fun leadOffStage(now: Long) {
        val (at, level) = where(now)
        showOn = false
        jumpAt = now; fromAt = at; fromLevel = level; fall = true; slip = false; style = null; styleLeft = 0
        landAt = at.toLong(); landLow = true; runTo = 0L; slipMs = P_SLIP_MS; gesture = null; glideAt = 0L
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
        if (auto && duo && !mateOnStage && !ropeOn) mate.carry(now - lag, leftEdge, guide)
        if (showOn || ropeOn) return
        if (stage != RunnerStage.PLAY || dancing || gliding()) return
        if (visiting) return // carried along on purpose
        if (jumpAt == 0L) {
            // On the ground at the "now" line: a note has come and no press met it, so he climbs up onto it
            if (guide != null && now >= guide.at) {
                val pos = (now - guide.at) % guide.cycleMs
                val tol = minOf(guide.noteMs / 3, 160L)
                if (pos in tol until guide.noteMs) climbOnto(now)
            }
            return
        }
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

    /** The wave's height above the ground, in man-heights (to turn the stage's heights into levels). */
    private var stageHigh = 1f

    /** Auto mode is over: everyone off the stage, the "now" line comes back. */
    private fun endShow(t: Long) {
        ropeOn = false
        showOn = false
        mateOnStage = false
        show.clear()
        if (quietOn) { quietOn = false; quietFrom = t }
    }

    /**
     * How quiet the graph's "now" line should be, 0..1: 1 while the show is on (its line faint, no
     * markers on it), fading in and out over a moment.
     */
    fun quiet(t: Long): Float {
        val e = (t - quietFrom).coerceAtLeast(0L) / 600f
        return if (quietOn) e.coerceIn(0f, 1f) else (1f - e).coerceIn(0f, 1f).let { if (quietFrom == 0L) 0f else it }
    }

    private fun pose(now: Long): RunnerPose {
        if (stage != RunnerStage.PLAY) return RunnerPose(atOf(sx, now), sLevel, sLift, sTilt, sShape, sPhase, sHead, facing = sFacing)
        if (showOn) return RunnerPose(atOf(show.leadSx, now), 1f, show.leadUp * 20f, 0f, ManShape.AIR, 0f)
        if (ropeOn) {
            // Where he is for what comes next (off the waves, a press): on top of the wave, or under it
            val level = if (motion == RunnerMotion.HANG) (1.12f / stageHigh.coerceAtLeast(1.2f)).coerceAtMost(1f) else 0f
            return RunnerPose(ropeAt, level, 0f, 0f, ManShape.STAND, 0f)
        }
        if (gliding()) return glidePose(now)
        if (dancing) danceGuide?.let { dg ->
            // A mood (after a release) on the spot, else the dance
            val g = gesture
            val ge = now - gestureAt
            if (g != null && ge in 0 until g.ms && now - danceSince >= 450) {
                val f = ge.toFloat() / g.ms
                val lift = if (g.lift == 0f) 0f else g.lift * abs(sin(PI.toFloat() * f * maxOf(1f, g.cycles)))
                val tilt = if (g.sways == 0f) g.tilt else g.tilt * sin(2f * PI.toFloat() * f * g.sways)
                return RunnerPose(now.toDouble(), 0f, lift, tilt, g.shape, f * g.cycles, g.headDrop)
            }
            return dancePose(now, dg)
        }
        if (jumpAt == 0L) return RunnerPose(now.toDouble(), 1f, 0f, 0f, ManShape.STAND, 0f)
        var e = now - jumpAt
        val landLevel = if (landLow) 1f else 0f
        val fly = if (fall) P_FALL_MS else flyMs
        if (e < fly) {
            val f = e.toFloat() / fly
            // A jump arcs high; a fall is a small hop off the edge and down
            val a = if (fall) 6f else arc
            val tilt = if (fall) -20f * f else 0f
            val level = fromLevel + (landLevel - fromLevel) * f * f
            if (!fall && style == Style.FLICFLAC) {
                // Over onto his hands at the end of this wave, then over onto his feet on the next;
                // lifted just enough that the hands touch the wave when he is upside down
                val at = if (f < 0.5f) fromAt + (handAt - fromAt) * (f / 0.5f) else handAt + (landAt - handAt) * ((f - 0.5f) / 0.5f)
                return RunnerPose(at, fromLevel + (landLevel - fromLevel) * f, 5.2f * sin(PI.toFloat() * f), 0f, ManShape.STRETCH, 0f, flight = f, spin = 360f * f)
            }
            if (!fall && style == Style.FLIP) {
                return RunnerPose(fromAt + (landAt - fromAt) * f, level, a * 4f * f * (1f - f), 0f, ManShape.CROUCH, 0f, flight = f, spin = 360f * f)
            }
            return RunnerPose(fromAt + (landAt - fromAt) * f, level, a * 4f * f * (1f - f), tilt, ManShape.AIR, 0f, flight = f)
        }
        e -= fly
        var base = RunnerPose(landAt.toDouble(), landLevel, 0f, 0f, ManShape.STAND, 0f)
        if (slip) {
            if (e < slipMs) return RunnerPose(landAt.toDouble(), 1f, 0f, -30f * sin(PI.toFloat() * e / slipMs), ManShape.SLIP, 0f)
            e -= slipMs
            if (runTo > 0L) {
                if (e < runMs) {
                    val f = e.toDouble() / runMs
                    return RunnerPose(landAt + (runTo - landAt) * f, 1f, 0f, 8f, ManShape.RUN, pace(e, 75f))
                }
                e -= runMs
                if (e < P_CLIMB_MS) return RunnerPose(runTo.toDouble(), 1f - e.toFloat() / P_CLIMB_MS, 0f, 6f, ManShape.CLIMB, pace(e, 80f))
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
        wavePx = if (noteMs > 0) x(now.toDouble() + noteMs) - x(now.toDouble()) else 0f
        val p = pose(now)
        val h = 20.dp.toPx()
        val foot = Offset(x(p.at), high + (low - high) * p.level - p.lift.dp.toPx())
        val color = if (auto) Hit else Ink
        stageHigh = if (low > high) 1f * ((low - high) / h) else 0f
        if (ropeOn) {
            // Walking or hanging: his mate (when the pair is on) a little behind him, on the same waves
            if (duo) drawRope(ropeAt - span / GRAPH_NOW_AT * 0.12, x, high, low, 17.dp.toPx(), MateViolet)
            drawRope(ropeAt, x, high, low, h, color)
            return
        }
        show.maxSpeed = (GRAPH_NOW_AT / span).toFloat() // on the stage too, no faster than the waves flow
        if (auto && duo && !mateOnStage) {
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
        if (showOn || mateOnStage) {
            // The stage keeps the metronome's time (its clicks), not the waves'
            val clock = beat?.takeIf { it.pulseMs > 1.0 }?.let { GuideAnchor(it.origin.toLong(), it.pulseMs.toLong(), 0L) } ?: lastGuide
            with(show) { drawShow(now, clock, low, h, Hit, MateViolet) }
        }
        // His color alone tells that he plays by himself (green): no badge
        if (!showOn) drawOne(p, foot, h, color, now)
    }

    /**
     * One man walking along the waves, or hanging from them, at [at] on the timeline. His legs (or
     * hands) step once a note at most; a rest he hops over (walking) or swings across (hanging).
     */
    private fun DrawScope.drawRope(at: Double, x: (Double) -> Float, high: Float, low: Float, h: Float, color: Color) {
        val fx = x(at)
        if (fx < -h * 2 || fx > size.width + h * 2) return
        val g = waveAt?.invoke(at)
        if (g == null || at < g.at) { // no wave here: on the ground, waiting for it
            val (a, l) = manLimbs(ManShape.STAND, 0f)
            drawFigure(Offset(fx, low), h, color, 0f, a, l)
            return
        }
        val cyc = g.cycleMs.toDouble().coerceAtLeast(1.0)
        val pos = (at - g.at) % cyc
        val stride = ((at - g.at) / cyc * 0.5).toFloat() // one step a note: a limb cycle every two notes
        val onNote = g.restMs == 0L || pos < g.noteMs
        val f = if (onNote) 0f else ((pos - g.noteMs) / g.restMs.coerceAtLeast(1L)).toFloat().coerceIn(0f, 1f)
        val restPx = abs(x(at + g.restMs) - x(at))
        if (motion == RunnerMotion.WALK) {
            if (onNote) {
                val (a, l) = manLimbs(ManShape.RUN, stride)
                drawFigure(Offset(fx, high), h, color, 4f, a, l)
            } else {
                // Over the rest in one hop, from this wave onto the next
                val lift = minOf(h * 0.9f, restPx * 0.45f + h * 0.15f)
                val (a, l) = manLimbs(ManShape.AIR, 0f)
                drawFigure(Offset(fx, high - lift * 4f * f * (1f - f)), h, color, 0f, a, l)
            }
            return
        }
        // Hanging under the wave's top like on a rope: hands on it, the body below
        val footY = minOf(high + 1.12f * h, low)
        val handY = (high - footY) / h
        if (onNote) {
            val s = sin(stride * 2f * PI.toFloat())
            val arms = floatArrayOf(0.17f * s, handY, -0.17f * s, handY) // hand over hand
            val legs = floatArrayOf(-0.06f + 0.05f * s, 0f, 0.06f + 0.05f * s, -0.05f) // dangling
            drawFigure(Offset(fx, footY), h, color, 5f * s, arms, legs)
        } else {
            // Across the rest in one swing, reaching for the next wave
            val dip = h * 0.25f * sin(PI.toFloat() * f)
            val arms = floatArrayOf(0.3f, handY + 0.08f, 0.22f, handY + 0.02f)
            val legs = floatArrayOf(-0.16f, -0.06f, -0.06f, 0f)
            drawFigure(Offset(fx, footY + dip), h, color, -16f + 32f * f, arms, legs)
        }
    }

    /** The mate, in his own time [mt] (behind the first man's). */
    private fun DrawScope.drawMate(mt: Long, x: (Double) -> Float, high: Float, low: Float) {
        val p = pose(mt)
        val h = 17.dp.toPx()
        val foot = Offset(x(p.at), high + (low - high) * p.level - p.lift.dp.toPx())
        drawOne(p, foot, h, MateViolet, mt)
    }

    /** One man in his pose, with the ride or trick of a fast tempo (turned round when he faces left). */
    private fun DrawScope.drawOne(p: RunnerPose, foot0: Offset, h: Float, color: Color, now: Long) {
        if (foot0.x < -h * 2 || foot0.x > size.width + h * 2) return
        if (p.facing < 0f) scale(-1f, 1f, pivot = foot0) { drawBody(p, foot0, h, color, now) }
        else drawBody(p, foot0, h, color, now)
    }

    private fun DrawScope.drawBody(p: RunnerPose, foot0: Offset, h: Float, color: Color, now: Long) {
        var foot = foot0
        var shape = p.shape
        val tilt = p.tilt
        val stroke = h * 0.1f
        when (style) {
            Style.BALL -> { // rolled up into a ball (always the same size) that bounces from wave to wave
                val r = h * 0.48f
                val c = foot + Offset(0f, -r)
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
                val pitch = if (gliding()) tilt else if (p.flight >= 0f) -12f + 24f * p.flight else 0f
                rotate(pitch, pivot = base) {
                    drawPath(plane, color.copy(alpha = 0.35f))
                    drawPath(plane, color, style = Stroke(stroke * 0.7f))
                    val (arms, legs) = manLimbs(ManShape.CROUCH, 0f)
                    drawFigure(base + Offset(0f, -h * 0.12f), h, color, 0f, arms, legs) // arms out: enjoying the ride
                }
                return
            }
            Style.BIKE -> { // on a bicycle, pedalling
                val wr = h * 0.2f
                val wheelBase = h * 0.72f
                val bikeLen = wheelBase + 2 * wr
                // A wave too short for both wheels: up on the back wheel. In the air, a little wheelie too.
                var lean = if (wavePx > 1f && wavePx < bikeLen * 1.1f) -32f else 0f
                if (p.flight >= 0f) lean = minOf(lean, -22f * sin(PI.toFloat() * p.flight))
                val rear = foot + Offset(-wheelBase / 2f, -wr)
                rotate(lean, pivot = foot + Offset(-wheelBase / 2f, 0f)) {
                    val front = rear + Offset(wheelBase, 0f)
                    val bb = rear + Offset(wheelBase * 0.45f, 0f)          // the pedals' axle
                    val seat = rear + Offset(wheelBase * 0.3f, -h * 0.36f)
                    val head = front + Offset(-wheelBase * 0.12f, -h * 0.36f)
                    val bar = head + Offset(-wheelBase * 0.04f, -h * 0.08f)
                    val turn = (now % 700L) / 700f * 2f * PI.toFloat()
                    for (c in listOf(rear, front)) {
                        drawCircle(color, wr, c, style = Stroke(stroke * 0.8f))
                        val d = Offset(cos(turn) * wr, sin(turn) * wr)
                        drawLine(color.copy(alpha = 0.5f), c - d, c + d, stroke * 0.4f)
                        drawLine(color.copy(alpha = 0.5f), c - Offset(-d.y, d.x), c + Offset(-d.y, d.x), stroke * 0.4f)
                    }
                    val fs = stroke * 0.8f
                    drawLine(color, rear, bb, fs, StrokeCap.Round)
                    drawLine(color, bb, seat, fs, StrokeCap.Round)
                    drawLine(color, rear, seat, fs, StrokeCap.Round)
                    drawLine(color, seat, head, fs, StrokeCap.Round)
                    drawLine(color, bb, head, fs, StrokeCap.Round)
                    drawLine(color, head, front, fs, StrokeCap.Round)
                    drawLine(color, head, bar, fs, StrokeCap.Round)
                    // The rider: hips on the seat, feet on the pedals, hands on the bar
                    val crank = Offset(cos(turn) * wr * 0.55f, sin(turn) * wr * 0.55f)
                    val p1 = bb + crank
                    val p2 = bb - crank
                    val ref = seat + Offset(0f, h * 0.42f) // drawFigure's hip sits 0.42 h above its feet point
                    val legs = floatArrayOf((p1.x - ref.x) / h, (p1.y - ref.y) / h, (p2.x - ref.x) / h, (p2.y - ref.y) / h)
                    val arms = floatArrayOf((bar.x - ref.x) / h, (bar.y - ref.y) / h, (bar.x - ref.x) / h + 0.04f, (bar.y - ref.y) / h)
                    drawFigure(ref, h, color, 0f, arms, legs)
                }
                return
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
            else -> {}
        }
        val (arms, legs) = manLimbs(shape, p.phase)
        if (p.spin != 0f) {
            // Turns about his middle, not his feet (flips, flic-flacs, cartwheels, handstands)
            val mid = foot + Offset(0f, -h * 0.45f)
            rotate(p.spin, pivot = mid) { drawFigure(foot, h, color, tilt, arms, legs, headDrop = p.headDrop) }
        } else {
            drawFigure(foot, h, color, tilt, arms, legs, headDrop = p.headDrop)
        }
    }
}
