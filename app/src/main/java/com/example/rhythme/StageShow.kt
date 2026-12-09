package com.example.rhythme

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.drawscope.scale
import com.example.rhythme.ui.theme.Gold
import com.example.rhythme.ui.theme.Hit
import com.example.rhythme.ui.theme.Ink
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.floor
import kotlin.math.sin
import kotlin.random.Random

// The stage show of auto mode. When the player only listens, the graph becomes a stage: the man
// (and his mate, when the pair is on) leaves the waves and performs across the whole width, in time
// with the music: every move lands on a note. Alone he dances across, turns cartwheels, rides a
// bicycle, juggles, glides on a paper plane, bounces on a pogo stick, flips and rolls. With his mate
// they play like children: leapfrog, a hopping dance, a carousel holding hands, one lifting the
// other onto his shoulders, rolls, bicycles, the "airplane" (one lies on his back and holds the
// other up on his feet), juggling to each other and tennis over a little net.
//
// An act lasts a few bars, then the next one, never the same twice in a row. Between acts they run
// to their new places. Positions are shares of the stage's width; heights are in man-heights above
// the floor (the graph's ground line).
//
// Nobody moves across the stage faster than the waves flow over the graph ([maxSpeed]): an act that
// travels slows to it, and a run to a new place takes as long as it needs. Legs step once a note at most.

/** The acts: alone, or for the two together ([duo]). */
internal enum class Act(val duo: Boolean) {
    DANCE(false), CARTWHEELS(false), BIKE(false), JUGGLE(false), PLANE(false), POGO(false), FLIPS(false), ROLL(false),
    LEAPFROG(true), HOP_DANCE(true), CAROUSEL(true), LIFT(true), ROLLS(true), BIKES(true), AIRPLANE(true), JUGGLE_PASS(true), TENNIS(true)
}

private const val BLEND_MS = 550L
private const val LEFT = 0.08f
private const val RIGHT = 0.92f
/** How far past an edge he goes before coming back in at the other one (off the screen by then). */
private const val EDGE_OUT = 0.06f

/** One stage, round like a ring: out at one edge is in at the other. */
private fun wrapAround(sx: Float): Float {
    val span = 1f + 2f * EDGE_OUT
    return ((sx + EDGE_OUT) % span + span) % span - EDGE_OUT
}

/** Where one performer ended up last frame, for the run to the next act. */
private class Spot(var sx: Float, var up: Float)

internal class StageShow(private val rnd: Random = Random) {
    private var act = Act.DANCE
    private var actBeat = 0L          // the note the act began on
    private var actAt = 0L            // and when (for the run to the places)
    private var actSteps = 8
    /**
     * Beats of the music per step of the act. Not always one: half a beat, a beat and a half (three
     * steps over two beats), two, three … so the show moves with the music in different simple
     * ratios, the way a dancer does, instead of ticking along with every note.
     */
    private var ratio = 1.0
    private var seed = 0              // varies the moves within an act, step by step
    private var dir = 1f              // which way an act that travels goes (on and on, round the stage)
    private val startSx = floatArrayOf(0.5f, 0.5f) // where each one was when the act began: it goes on from there
    private var order: List<Act> = emptyList()
    private var orderAt = 0
    private var duo = false
    /** Who is on the stage: the first man ([withLead]), his mate ([withMate]), or both. */
    private var withLead = true
    private var withMate = false
    /** The one performing a solo act (0 = the first man, 1 = the mate). */
    private var me = 0
    private val last = arrayOf(Spot(0.5f, 0f), Spot(-0.05f, 0f))
    private val from = arrayOf(Spot(0.5f, 0f), Spot(-0.05f, 0f))
    private var started = false
    // The show's own count of steps (see drawShow)
    private var refAt = Long.MIN_VALUE
    private var refCycle = 0L
    private var refBeat = 0.0
    /** The fastest anyone may cross the stage: the waves' own speed (shares of the width per ms; 0 = no limit). */
    var maxSpeed = 0f
    private var cycleNow = 500L       // the music's note + rest now (legs step no faster)
    private val lastAt = longArrayOf(Long.MIN_VALUE, Long.MIN_VALUE) // when each one was last placed
    private var actStepMs = 500.0     // one step of the act, for its travel speed

    /** Where the first man is now: share of the width, and height above the floor in man-heights. */
    val leadSx: Float get() = last[0].sx
    val leadUp: Float get() = last[0].up

    /**
     * Who is on the stage from [now] on. One who joins comes from where he is now ([leadFrom] /
     * [mateFrom]: share of the width and height above the floor); a new act begins for the new cast.
     */
    fun cast(now: Long, lead: Boolean, mate: Boolean, leadFrom: Pair<Float, Float>?, mateFrom: Pair<Float, Float>?) {
        if (lead && !withLead) leadFrom?.let { last[0].sx = it.first; last[0].up = it.second }
        if (mate && !withMate) mateFrom?.let { last[1].sx = it.first; last[1].up = it.second }
        if (!started) {
            leadFrom?.let { last[0].sx = it.first; last[0].up = it.second }
            mateFrom?.let { last[1].sx = it.first; last[1].up = it.second }
        }
        val changed = lead != withLead || mate != withMate || !started
        withLead = lead
        withMate = mate
        duo = lead && mate
        me = if (lead) 0 else 1
        if (changed) { order = emptyList(); orderAt = 0; started = false; actAt = now }
    }

    /** Nobody on the stage any more: the next cast starts a new act. */
    fun clear() { withLead = false; withMate = false; started = false }

    private fun nextAct(): Act {
        val pool = Act.entries.filter { it.duo == duo }
        if (orderAt >= order.size) {
            order = pool.shuffled(rnd).let { if (it.first() == act && it.size > 1) it.drop(1) + it.first() else it }
            orderAt = 0
        }
        return order[orderAt++]
    }

    private fun startAct(beat: Long, now: Long, cycleMs: Long) {
        act = nextAct()
        actBeat = beat
        actAt = now
        ratio = pickRatio(cycleMs)
        seed = rnd.nextInt()
        // About 4 to 9 seconds an act, in whole steps (so an act doesn't always end with a bar)
        val stepMs = (ratio * cycleMs).toLong().coerceAtLeast(1L)
        actStepMs = stepMs.toDouble()
        actSteps = ((rnd.nextLong(4000L, 9000L) / stepMs).toInt()).coerceIn(3, 14)
        if (act == Act.LEAPFROG || act == Act.TENNIS || act == Act.CAROUSEL) actSteps = actSteps.coerceAtLeast(6)
        // No turning back at the edges any more: an act goes one way, out at one edge and in at the other
        dir = if (rnd.nextFloat() < 0.5f) -1f else 1f
        for (i in 0..1) { from[i].sx = last[i].sx; from[i].up = last[i].up; startSx[i] = last[i].sx }
        started = true
    }

    /**
     * The act's ratio to the beat: a simple one (1/2, 1, 3/2, 2, 3, 4) whose step stays readable
     * (about a third of a second to a second and a half), rarely the same as the last act's.
     */
    private fun pickRatio(cycleMs: Long): Double {
        val choices = listOf(0.5 to 1, 1.0 to 4, 1.5 to 2, 2.0 to 3, 3.0 to 1, 4.0 to 1)
            .filter { (r, _) -> r * cycleMs in 320.0..1500.0 }
            .ifEmpty { listOf((if (cycleMs < 320) 2.0 else 1.0) to 1) }
        val pool = choices.flatMap { (r, w) -> List(if (r == ratio && choices.size > 1) 1 else w * 2) { r } }
        return pool[rnd.nextInt(pool.size)]
    }

    /**
     * On across the stage from where [who] was when the act began: [v] steps into the act, a crossing
     * every [per] steps (or slower: never faster than the waves flow), [way] the direction. Not
     * wrapped yet: [Ctx.place] brings him back in at the other edge.
     */
    private fun travel(v: Float, per: Float, who: Int = me, way: Float = dir): Pair<Float, Float> {
        val speed = (RIGHT - LEFT) / per / actStepMs // shares of the width per ms, as the act would go
        val slow = if (maxSpeed > 0f && speed > maxSpeed) (maxSpeed / speed).toFloat() else 1f
        return (startSx[who] + way * (RIGHT - LEFT) * v / per * slow) to way
    }

    /**
     * Draws the show at [now] on a floor at [floorY]; [h] is a man's height. [guide] keeps it in
     * time (null: no music, which doesn't happen in auto mode).
     */
    fun DrawScope.drawShow(now: Long, guide: GuideAnchor?, floorY: Float, h: Float, lead: Color, mate: Color) {
        val g = guide ?: return
        val cycle = g.cycleMs.coerceAtLeast(1L)
        cycleNow = cycle
        // One count of steps that runs on and on: the clock it gets restarts at every bar (and at a
        // change of tempo), and the show must not jump or stand still there. The count is kept on
        // the clicks' grid, and only rebased (continuing from where it was) when the tempo changes.
        if (refCycle != cycle || refAt == Long.MIN_VALUE) {
            val grid = g.at + Math.floorDiv(now - g.at, cycle) * cycle // the last click
            refBeat = if (refAt == Long.MIN_VALUE) 0.0 else kotlin.math.round(refBeat + (grid - refAt).toDouble() / refCycle)
            refAt = grid
            refCycle = cycle
        }
        val u = (refBeat + (now - refAt).toDouble() / cycle).coerceAtLeast(0.0)
        val beat = u.toLong()
        if (!withLead && !withMate) return
        if (!started) startAct(beat, now, cycle)
        if (u >= actBeat + actSteps * ratio) startAct(beat, now, cycle)
        val v = ((u - actBeat) / ratio).toFloat().coerceAtLeast(0f) // steps into the act
        val i = floor(v).toInt()
        val f = v - i
        val blend = ((now - actAt).toFloat() / BLEND_MS).coerceIn(0f, 1f)
        val ctx = Ctx(this, size.width, floorY, h, lead, mate, blend, now)
        when (act) {
            Act.DANCE -> ctx.dance(v, f)
            Act.CARTWHEELS -> ctx.cartwheels(v, f)
            Act.BIKE -> ctx.bike(v, i, f)
            Act.JUGGLE -> ctx.juggle(v)
            Act.PLANE -> ctx.plane(v)
            Act.POGO -> ctx.pogo(v, f)
            Act.FLIPS -> ctx.flips(v, i, f)
            Act.ROLL -> ctx.roll(v, f)
            Act.LEAPFROG -> ctx.leapfrog(i, f)
            Act.HOP_DANCE -> ctx.hopDance(v, i, f)
            Act.CAROUSEL -> ctx.carousel(v)
            Act.LIFT -> ctx.lift(i, f)
            Act.ROLLS -> ctx.rolls(v, f)
            Act.BIKES -> ctx.bikes(v, i, f)
            Act.AIRPLANE -> ctx.airplane(v, i, f)
            Act.JUGGLE_PASS -> ctx.jugglePass(v)
            Act.TENNIS -> ctx.tennis(i, f)
        }
    }

    // ------------------------------------------------------------------ drawing helpers

    private inner class Ctx(
        val d: DrawScope, val w: Float, val floorY: Float, val h: Float,
        val leadColor: Color, val mateColor: Color, val blend: Float, val now: Long
    ) {
        val stroke = h * 0.1f
        fun color(who: Int) = if (who == 0) leadColor else mateColor
        fun bounce(f: Float) = sin(PI.toFloat() * f)
        /** A choice among [n] for step [i] of this act: the same move is not done every time. */
        fun pick(i: Int, n: Int): Int = Math.floorMod((seed xor (i * 0x9E3779B1.toInt())) * 31 + i, n)

        /**
         * Where performer [who] really is: on his way to the act's place while the act begins (a
         * run along the floor), then the place itself. Returns the foot point and records it.
         */
        fun place(who: Int, sx: Float, up: Float): Triple<Offset, Boolean, Float> {
            var x = sx
            var y = up
            var running = false
            var facing = 1f
            if (blend < 1f) {
                val e = blend * blend * (3f - 2f * blend)
                x = from[who].sx + (sx - from[who].sx) * e
                y = from[who].up + (up - from[who].up) * e
                running = abs(sx - from[who].sx) > 0.03f
                facing = if (sx >= from[who].sx) 1f else -1f
            }
            // Never faster across the stage than the waves flow: he runs on until he gets there
            val prevAt = lastAt[who]
            if (prevAt != Long.MIN_VALUE && maxSpeed > 0f) {
                val step = maxSpeed * (now - prevAt).coerceIn(0L, 200L)
                val ring = 1f + 2f * EDGE_OUT
                var dx = wrapAround(x) - last[who].sx
                if (dx > ring / 2f) dx -= ring
                if (dx < -ring / 2f) dx += ring
                if (abs(dx) > step + 0.002f) {
                    x = last[who].sx + (if (dx > 0f) step else -step)
                    running = true
                    facing = if (dx > 0f) 1f else -1f
                } else x = last[who].sx + dx
            }
            lastAt[who] = now
            x = wrapAround(x)
            last[who].sx = x
            last[who].up = y
            return Triple(Offset(x * w, floorY - y * h), running, facing)
        }

        /** A man at [sx], [up] man-heights off the floor, in [shape]; or running there while an act begins. */
        fun man(
            who: Int, sx: Float, up: Float, shape: ManShape, phase: Float = 0f, tilt: Float = 0f,
            facing: Float = 1f, spin: Float = 0f, arms: FloatArray? = null, legs: FloatArray? = null, size: Float = 1f
        ): Offset {
            val (foot, running, runFacing) = place(who, sx, up)
            val hh = h * size
            if (running) {
                val (a, l) = manLimbs(ManShape.RUN, (now % 1_000_000L) / maxOf(75f, 2f * cycleNow)) // a step a note at most
                figure(foot, hh, color(who), 10f, a, l, runFacing, 0f)
                return foot
            }
            val (a0, l0) = manLimbs(shape, phase)
            figure(foot, hh, color(who), tilt, arms ?: a0, legs ?: l0, facing, spin)
            return foot
        }

        fun figure(foot: Offset, hh: Float, c: Color, tilt: Float, arms: FloatArray, legs: FloatArray, facing: Float, spin: Float) {
            val body: DrawScope.() -> Unit = {
                if (spin != 0f) rotate(spin, pivot = foot + Offset(0f, -hh * 0.45f)) { drawFigure(foot, hh, c, tilt, arms, legs) }
                else drawFigure(foot, hh, c, tilt, arms, legs)
            }
            if (facing < 0f) d.scale(-1f, 1f, pivot = foot) { body() } else d.body()
        }

        fun ball(c: Offset, r: Float, color: Color) = d.drawCircle(color, r, c)

        /** Rolled up into a ball, spinning. */
        fun rolled(who: Int, sx: Float, up: Float, rolling: Float) {
            val (foot, running, _) = place(who, sx, up)
            if (running) { man(who, sx, up, ManShape.RUN); return }
            val r = h * 0.42f
            val c = foot + Offset(0f, -r)
            d.drawCircle(color(who), r, c)
            d.rotate(rolling * 360f, pivot = c) {
                drawLine(Color.White.copy(alpha = 0.7f), c - Offset(r * 0.7f, 0f), c + Offset(r * 0.7f, 0f), stroke * 0.8f, StrokeCap.Round)
                drawCircle(Color.White.copy(alpha = 0.8f), r * 0.16f, c + Offset(0f, -r * 0.45f))
            }
        }

        /** A rider on a bicycle; [lean] lifts the front wheel (a wheelie). */
        fun bicycle(who: Int, sx: Float, up: Float, facing: Float, lean: Float) {
            val (foot, running, _) = place(who, sx, up)
            if (running) { man(who, sx, up, ManShape.RUN); return }
            val c = color(who)
            val draw: DrawScope.() -> Unit = {
                val wr = h * 0.2f
                val wheelBase = h * 0.72f
                val rear = foot + Offset(-wheelBase / 2f, -wr)
                rotate(lean, pivot = foot + Offset(-wheelBase / 2f, 0f)) {
                    val front = rear + Offset(wheelBase, 0f)
                    val bb = rear + Offset(wheelBase * 0.45f, 0f)
                    val seat = rear + Offset(wheelBase * 0.3f, -h * 0.36f)
                    val head = front + Offset(-wheelBase * 0.12f, -h * 0.36f)
                    val bar = head + Offset(-wheelBase * 0.04f, -h * 0.08f)
                    val turn = (now % 700L) / 700f * 2f * PI.toFloat()
                    for (wc in listOf(rear, front)) {
                        drawCircle(c, wr, wc, style = Stroke(stroke * 0.8f))
                        val dd = Offset(cos(turn) * wr, sin(turn) * wr)
                        drawLine(c.copy(alpha = 0.5f), wc - dd, wc + dd, stroke * 0.4f)
                    }
                    val fs = stroke * 0.8f
                    drawLine(c, rear, bb, fs, StrokeCap.Round)
                    drawLine(c, bb, seat, fs, StrokeCap.Round)
                    drawLine(c, rear, seat, fs, StrokeCap.Round)
                    drawLine(c, seat, head, fs, StrokeCap.Round)
                    drawLine(c, bb, head, fs, StrokeCap.Round)
                    drawLine(c, head, front, fs, StrokeCap.Round)
                    drawLine(c, head, bar, fs, StrokeCap.Round)
                    val crank = Offset(cos(turn) * wr * 0.55f, sin(turn) * wr * 0.55f)
                    val p1 = bb + crank
                    val p2 = bb - crank
                    val ref = seat + Offset(0f, h * 0.42f)
                    val legs = floatArrayOf((p1.x - ref.x) / h, (p1.y - ref.y) / h, (p2.x - ref.x) / h, (p2.y - ref.y) / h)
                    val arms = floatArrayOf((bar.x - ref.x) / h, (bar.y - ref.y) / h, (bar.x - ref.x) / h + 0.04f, (bar.y - ref.y) / h)
                    drawFigure(ref, h, c, 0f, arms, legs)
                }
            }
            if (facing < 0f) d.scale(-1f, 1f, pivot = foot) { draw() } else d.draw()
        }

        /** Sitting on a paper plane. */
        fun paperPlane(who: Int, sx: Float, up: Float, facing: Float, pitch: Float) {
            val (foot, running, _) = place(who, sx, up)
            if (running) { man(who, sx, up, ManShape.AIR); return }
            val c = color(who)
            val draw: DrawScope.() -> Unit = {
                val pw = h * 0.9f
                val base = foot + Offset(0f, -h * 0.05f)
                val plane = Path().apply {
                    moveTo(base.x + pw * 0.6f, base.y - h * 0.08f)
                    lineTo(base.x - pw * 0.5f, base.y - h * 0.22f)
                    lineTo(base.x - pw * 0.25f, base.y + h * 0.02f)
                    lineTo(base.x - pw * 0.5f, base.y + h * 0.16f)
                    close()
                }
                rotate(pitch, pivot = base) {
                    drawPath(plane, c.copy(alpha = 0.35f))
                    drawPath(plane, c, style = Stroke(stroke * 0.7f))
                    val (arms, legs) = manLimbs(ManShape.CROUCH, 0f)
                    drawFigure(base + Offset(0f, -h * 0.12f), h, c, 0f, arms, legs)
                }
            }
            if (facing < 0f) d.scale(-1f, 1f, pivot = foot) { draw() } else d.draw()
        }

        // ------------------------------------------------------------------ solo acts

        fun dance(v: Float, f: Float) {
            val (x, facing) = travel(v, 6f)
            val step = floor(v).toInt()
            val twirl = pick(step, 4) == 0 // now and then a turn on the spot, not on a fixed count
            val face = if (twirl && f in 0.25f..0.75f) -facing else facing
            val hop = 0.16f + 0.06f * pick(step + 7, 3) // some steps higher than others
            man(me, x, (if (twirl) 0.35f else hop) * bounce(f), if (twirl) ManShape.CHEER else ManShape.DANCE, v / 2f,
                facing = face, tilt = if (twirl) 0f else 6f * sin(PI.toFloat() * v))
        }

        fun cartwheels(v: Float, f: Float) {
            val (x, facing) = travel(v, 7f)
            val step = floor(v).toInt()
            when (pick(step, 4)) {
                0 -> man(me, x, 0.45f * bounce(f), ManShape.AIR, facing = facing) // a leap instead
                1 -> man(me, x, 0.3f * bounce(f), ManShape.SHRUG, facing = facing, spin = -360f * f) // the other way round
                else -> man(me, x, 0.26f * bounce(f), ManShape.SHRUG, facing = facing, spin = 360f * f)
            }
        }

        fun bike(v: Float, i: Int, f: Float) {
            val (x, facing) = travel(v, 5f)
            val trick = pick(i, 5) // a hop, a wheelie, or just riding, in no fixed order
            val hop = trick == 0
            bicycle(me, x, if (hop) 0.45f * bounce(f) else 0f, facing, if (trick == 1) -28f * bounce(f) else if (hop) -15f * bounce(f) else 0f)
        }

        fun juggle(v: Float) {
            val cx = 0.5f + 0.1f * sin(PI.toFloat() * v / 8f)
            val s = sin(PI.toFloat() * v)
            val arms = floatArrayOf(-0.3f, -0.55f - 0.08f * s, 0.3f, -0.55f + 0.08f * s)
            val foot = man(me, cx, 0f, ManShape.STAND, arms = arms)
            if (blend < 1f) return
            jugglingBalls(foot, 0f, 3, v, Gold)
        }

        /** [n] balls in a cascade over a juggler standing at [foot]: each note one throw. */
        fun jugglingBalls(foot: Offset, offset: Float, n: Int, v: Float, color: Color) {
            val r = h * 0.09f
            for (j in 0 until n) {
                val q = ((v + offset + j) % n) / n // where this ball is in its round
                val (dx, dy) = if (q < 0.5f) {
                    val t = q / 0.5f
                    (-0.3f + 0.6f * t) to (0.6f + 1.0f * 4f * t * (1f - t)) // the high arc across
                } else {
                    val t = (q - 0.5f) / 0.5f
                    (0.3f - 0.6f * t) to (0.55f + 0.15f * 4f * t * (1f - t)) // back low, hand to hand
                }
                ball(Offset(foot.x + dx * h, foot.y - dy * h), r, color)
            }
        }

        fun plane(v: Float) {
            val (x, facing) = travel(v, 9f)
            val bob = sin(v / 2f * PI.toFloat())
            paperPlane(me, x, 1.1f + 0.45f * bob, facing, 12f * cos(v / 2f * PI.toFloat()))
        }

        fun pogo(v: Float, f: Float) {
            val (x, facing) = travel(v, 8f)
            val b = bounce(f)
            val (foot, running, _) = place(me, x, (0.5f + 0.2f * pick(floor(v).toInt(), 3)) * b) // bounces of different heights
            if (running) { man(me, x, 0f, ManShape.RUN); return }
            val c = color(me)
            val stick = h * 0.5f
            val squeeze = if (b < 0.15f) 0.75f else 1f
            val top = foot + Offset(0f, -stick * squeeze)
            d.drawLine(c, foot, top, stroke, StrokeCap.Round)
            for (k in 0 until 4) {
                val y0 = foot.y - stick * squeeze * (0.15f + 0.5f * k / 4f)
                val y1 = foot.y - stick * squeeze * (0.15f + 0.5f * (k + 0.5f) / 4f)
                d.drawLine(c, Offset(foot.x - h * 0.1f, y0), Offset(foot.x + h * 0.1f, y1), stroke * 0.6f)
            }
            d.drawLine(c, top + Offset(-h * 0.18f, h * 0.12f), top + Offset(h * 0.18f, h * 0.12f), stroke, StrokeCap.Round)
            val (a, l) = manLimbs(if (b > 0.6f) ManShape.CHEER else ManShape.STAND, 0f)
            figure(top + Offset(0f, h * 0.1f), h, c, 0f, a, l, facing, 0f)
        }

        fun flips(v: Float, i: Int, f: Float) {
            // A step to a new spot, then a back flip there; again and again across the stage
            val spot = i / 2
            val (x0, facing) = travel(spot.toFloat(), 6f)
            val (x1, _) = travel((spot + 1).toFloat(), 6f)
            if (i % 2 == 0) {
                man(me, x0 + (x1 - x0) * f, 0.1f * bounce(f), ManShape.RUN, phase = v * 2f, facing = facing)
            } else {
                val shape = if (f < 0.15f || f > 0.9f) ManShape.CROUCH else ManShape.AIR
                when (pick(spot, 3)) { // a back flip, a front flip, or a jump with a cheer
                    0 -> man(me, x1, 0.9f * bounce(f), shape, facing = facing, spin = 360f * f * facing)
                    1 -> man(me, x1, 0.7f * bounce(f), if (f in 0.2f..0.8f) ManShape.CHEER else ManShape.CROUCH, facing = facing)
                    else -> man(me, x1, 0.9f * bounce(f), shape, facing = facing, spin = -360f * f * facing)
                }
            }
        }

        fun roll(v: Float, f: Float) {
            val (x, _) = travel(v, 6f)
            rolled(me, x, (0.25f + 0.15f * pick(floor(v).toInt(), 3)) * bounce(f), v)
        }

        // ------------------------------------------------------------------ duo acts

        fun leapfrog(i: Int, f: Float) {
            val gap = 0.075f
            val start = startSx[0]
            fun c(k: Int) = start + dir * gap * k // on and on, round the stage
            val leaper = if (i % 2 == 0) 0 else 1
            val croucher = 1 - leaper
            val lx = c(i - 1) + (c(i + 1) - c(i - 1)) * f
            // The one bending down, hands on knees; the other leaps over him, hands on his back
            man(croucher, c(i), 0f, ManShape.CROUCH, facing = dir, tilt = 35f)
            man(leaper, lx, 0.95f * bounce(f), if (f in 0.3f..0.7f) ManShape.SHRUG else ManShape.AIR, facing = dir)
        }

        fun hopDance(v: Float, i: Int, f: Float) {
            val mid = 0.5f + 0.25f * sin(PI.toFloat() * v / 8f)
            val swap = i % 4 == 3 // every fourth note they jump past each other
            val a = if (swap) mid - 0.07f + 0.14f * f else mid - 0.07f
            val b = if (swap) mid + 0.07f - 0.14f * f else mid + 0.07f
            val pass = (i / 4) % 2 == 1 // after a swap they stand the other way round
            val ax = if (pass) 2 * mid - a else a
            val bx = if (pass) 2 * mid - b else b
            val hopA = if (swap) 0.8f * bounce(f) else if (i % 2 == 0) 0.4f * bounce(f) else 0f
            val hopB = if (swap) 0.4f * bounce(f) else if (i % 2 == 1) 0.4f * bounce(f) else 0f
            man(1, bx, hopB, ManShape.DANCE, v / 2f + 0.5f, facing = if (bx > ax) -1f else 1f)
            man(0, ax, hopA, ManShape.DANCE, v / 2f, facing = if (ax < bx) 1f else -1f)
        }

        fun carousel(v: Float) {
            val c = 0.5f
            val rPx = h * 1.6f
            val th = v / 2f * 2f * PI.toFloat() // a turn every two notes
            val ax = c + rPx * cos(th) / w
            val bx = c - rPx * cos(th) / w
            val za = sin(th)
            val lift = if (blend >= 1f) 0.25f + 0.1f * abs(sin(th * 2f)) else 0f // flying out as they spin
            val sa = 1f + 0.15f * za
            val sb = 1f - 0.15f * za
            // Holding hands: a line between their hands, at shoulder height
            fun drawPair(first: Int) {
                val order = if (first == 0) listOf(0, 1) else listOf(1, 0)
                for (who in order) {
                    val x = if (who == 0) ax else bx
                    val s = if (who == 0) sa else sb
                    val out = if (x >= c) 1f else -1f
                    val arms = floatArrayOf(-0.42f * out, -0.72f, -0.42f * out, -0.7f) // both hands in, to the other
                    man(who, x, lift, ManShape.STAND, arms = arms, legs = floatArrayOf(0.25f * out, -0.05f, 0.1f * out, 0f), tilt = 16f * out, size = s)
                }
            }
            drawPair(if (za >= 0f) 1 else 0) // the one behind first
            if (blend >= 1f) {
                val ya = floorY - lift * h - 0.7f * h * sa
                val yb = floorY - lift * h - 0.7f * h * sb
                d.drawLine(Gold.copy(alpha = 0.6f), Offset(ax * w - 0.3f * h * (if (ax >= c) 1f else -1f), ya), Offset(bx * w - 0.3f * h * (if (bx >= c) 1f else -1f), yb), stroke * 0.6f, StrokeCap.Round)
            }
        }

        fun lift(i: Int, f: Float) {
            // Four notes a lift: run up, jump onto the shoulders, cheer up there, jump down forward
            val round = i / 4
            val k = i % 4
            val base = if (round % 2 == 0) 1 else 0
            val top = 1 - base
            val bx = 0.5f + 0.18f * sin(PI.toFloat() * round / 2f) * dir
            val start = bx - 0.12f * dir
            val shoulders = 0.95f
            when (k) {
                0 -> {
                    man(base, bx, 0f, ManShape.CROUCH, facing = dir)
                    man(top, start + (bx - 0.04f * dir - start) * f, 0f, ManShape.RUN, phase = f * 3f, facing = dir)
                }
                1 -> {
                    man(base, bx, 0f, if (f < 0.5f) ManShape.CROUCH else ManShape.HIPS, facing = dir)
                    man(top, bx - 0.04f * dir * (1f - f), shoulders * f + 0.5f * bounce(f), ManShape.AIR, facing = dir)
                }
                2 -> {
                    man(base, bx, 0f, ManShape.HIPS, facing = dir, tilt = 3f * sin(2f * PI.toFloat() * f))
                    man(top, bx, shoulders, ManShape.CHEER, facing = dir, tilt = 5f * sin(2f * PI.toFloat() * f))
                }
                else -> {
                    man(base, bx, 0f, ManShape.CHEER, facing = dir)
                    man(top, bx + 0.1f * dir * f, shoulders * (1f - f) + 0.4f * bounce(f), ManShape.AIR, facing = dir, spin = if (round % 2 == 1) 360f * f * dir else 0f)
                }
            }
        }

        fun rolls(v: Float, f: Float) {
            val (a, _) = travel(v, 6f)
            val (b, _) = travel(v, 6f, 1, -dir)
            rolled(1, b, 0.35f * abs(sin(PI.toFloat() * (v + 0.5f))), -v)
            rolled(0, a, 0.5f * bounce(f), v)
        }

        fun bikes(v: Float, i: Int, f: Float) {
            val (a, fa) = travel(v, 6f)
            val (b, fb) = travel(v - 0.9f, 6f, 0) // following him, a little behind
            bicycle(1, b, if (i % 4 == 2) 0.4f * bounce(f) else 0f, fb, if (i % 4 == 0) -25f * bounce(f) else 0f)
            bicycle(0, a, if (i % 4 == 3) 0.4f * bounce(f) else 0f, fa, if (i % 4 == 1) -25f * bounce(f) else 0f)
        }

        fun airplane(v: Float, i: Int, f: Float) {
            // The base lies on his back, legs up; the flyer balances on his feet, arms out like wings
            val bx = 0.5f + 0.12f * sin(PI.toFloat() * v / 8f)
            val baseFoot = man(1, bx - 0.02f, 0.06f, ManShape.STAND,
                arms = floatArrayOf(-0.42f, -0.76f, -0.42f, -0.68f), legs = floatArrayOf(-0.45f, -0.42f, -0.45f, -0.36f), tilt = 90f)
            if (blend < 1f) { man(0, bx + 0.03f, 0f, ManShape.STAND); return }
            val tip = baseFoot + Offset(0.42f * h, -0.47f * h)
            val pop = if (i % 4 == 3) 0.7f * bounce(f) else 0.06f * sin(2f * PI.toFloat() * v)
            val flyerFoot = Offset(tip.x - 0.45f * h, tip.y - 0.06f * h - pop * h)
            last[0].sx = flyerFoot.x / w
            last[0].up = (floorY - flyerFoot.y) / h
            val wing = 0.12f * sin(2f * PI.toFloat() * v)
            figure(flyerFoot, h, color(0), 90f, floatArrayOf(-0.35f, -0.62f + wing, 0.35f, -0.62f - wing), floatArrayOf(-0.03f, 0f, 0.03f, 0f), 1f, 0f)
        }

        fun jugglePass(v: Float) {
            val mid = 0.5f + 0.08f * sin(PI.toFloat() * v / 8f)
            val gapPx = h * 2.6f
            val ax = mid - gapPx / 2f / w
            val bx = mid + gapPx / 2f / w
            val s = sin(PI.toFloat() * v)
            val fa = man(0, ax, 0f, ManShape.STAND, arms = floatArrayOf(-0.1f, -0.6f, 0.35f, -0.62f - 0.1f * s))
            val fb = man(1, bx, 0f, ManShape.STAND, arms = floatArrayOf(-0.1f, -0.6f, 0.35f, -0.62f + 0.1f * s), facing = -1f)
            if (blend < 1f) return
            // Three balls, one thrown each note, from one to the other and back
            for (j in 0 until 3) {
                val q = ((v + j * 2f / 3f) % 2f)
                val toB = q < 1f
                val t = if (toB) q else q - 1f
                val p0 = if (toB) fa else fb
                val p1 = if (toB) fb else fa
                val x = p0.x + (p1.x - p0.x) * t + (if (toB) 0.3f else -0.3f) * h * (1f - 2f * t)
                val y = p0.y - 0.62f * h - 1.1f * h * 4f * t * (1f - t)
                ball(Offset(x, y), h * 0.09f, if (j == 0) Gold else if (j == 1) Color.White else Hit)
            }
        }

        fun tennis(i: Int, f: Float) {
            val ax = LEFT + 0.05f
            val bx = RIGHT - 0.05f
            val toB = i % 2 == 0
            val hitter = if (toB) 0 else 1
            // The hitter swings as the note starts; the other gets ready, stepping in
            val swing = if (f < 0.25f) f / 0.25f else 1f
            fun player(who: Int, x: Float, facing: Float): Offset {
                val hitting = who == hitter
                val arm = if (hitting) floatArrayOf(-0.2f, -0.55f, 0.1f + 0.3f * swing, -0.9f + 0.35f * swing)
                else floatArrayOf(-0.2f, -0.55f, 0.32f, -0.6f - 0.15f * f)
                val ready = if (!hitting && f > 0.6f) 0.08f * sin(PI.toFloat() * (f - 0.6f) / 0.4f) else 0f
                val foot = man(who, x + (if (!hitting) -0.02f * facing * f else 0f), ready, if (hitting) ManShape.STAND else ManShape.CROUCH,
                    arms = arm, facing = facing)
                if (blend >= 1f) { // the racket in the right hand
                    val hand = Offset(foot.x + arm[2] * h * facing, foot.y + arm[3] * h)
                    val tipDir = Offset(0.12f * h * facing, -0.12f * h)
                    d.drawLine(Ink.copy(alpha = 0.8f), hand, hand + tipDir, stroke * 0.5f)
                    d.drawCircle(Ink.copy(alpha = 0.8f), h * 0.1f, hand + tipDir * 1.8f, style = Stroke(stroke * 0.5f))
                }
                return foot
            }
            val fa = player(0, ax, 1f)
            val fb = player(1, bx, -1f)
            if (blend < 1f) return
            // The net, and the ball: over the net, one bounce on the far side, up to the racket
            val netX = (fa.x + fb.x) / 2f
            d.drawLine(Ink.copy(alpha = 0.6f), Offset(netX, floorY), Offset(netX, floorY - 0.45f * h), stroke * 0.6f)
            val p0 = if (toB) fa else fb
            val p1 = if (toB) fb else fa
            val bounceAt = 0.7f
            val bounceX = p0.x + (p1.x - p0.x) * bounceAt
            val start = Offset(p0.x + (p1.x - p0.x) * 0.06f, p0.y - 1.0f * h)
            val end = Offset(p1.x - (p1.x - p0.x) * 0.06f, p1.y - 0.95f * h)
            val pos = if (f < bounceAt) {
                val t = f / bounceAt
                Offset(start.x + (bounceX - start.x) * t, start.y + (floorY - start.y) * t - 1.3f * h * 4f * t * (1f - t) * 0.6f)
            } else {
                val t = (f - bounceAt) / (1f - bounceAt)
                Offset(bounceX + (end.x - bounceX) * t, floorY + (end.y - floorY) * t - 0.4f * h * 4f * t * (1f - t))
            }
            ball(Offset(pos.x, minOf(pos.y, floorY - h * 0.07f)), h * 0.08f, Color(0xFFD8F05A))
        }
    }
}
