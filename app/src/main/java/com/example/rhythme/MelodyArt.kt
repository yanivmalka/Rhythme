package com.example.rhythme

import androidx.annotation.StringRes
import androidx.compose.foundation.Canvas
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.withFrameMillis
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import kotlin.math.PI
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.exp
import kotlin.math.floor
import kotlin.math.sin
import kotlin.math.sqrt

// While the app plays by itself (imitate mode), the pad shows, instead of words, the tune as it
// plays, in a picture the player chooses (the mode menu, the eye):
// - A laser ball (default): a ball of notes in 3D, turning, near notes big and bright, far ones
//   small and dim. Each of the 12 notes owns a slice of the ball, higher notes higher up on it. A
//   note sounds: its points flare and throw spikes out, laser beams shoot to them from the stage's
//   two corners, and a glowing thread across the ball joins the last notes. A floor of light runs
//   toward the viewer on the beat, and the ball swells on each beat.
// - A tunnel: flying forward through rings of the 12 notes; every note sends a ring from the
//   depth with its note lit and a laser to it, stars stream past.
// - A star: a star of light whose rays reach toward each note, the tune's thread around it.
// No ring fills in this mode (PlayScreen): the picture is the whole pad.

enum class ArtStyle(@StringRes val nameRes: Int) {
    OFF(R.string.art_off),
    LASER_BALL(R.string.art_laser_ball),
    TUNNEL(R.string.art_tunnel),
    STAR(R.string.art_star)
}

private class ArtNote(val semi: Int, val at: Long)

/** The colour of a note: one hue for each of the 12 notes, around the colour wheel. */
private fun noteHue(semi: Int): Float = (Math.floorMod(semi, 12) * 30f + 200f) % 360f

private fun hueColor(semi: Int, sat: Float = 0.75f, alpha: Float = 1f): Color =
    Color.hsv(noteHue(semi), sat.coerceIn(0f, 1f), 1f).copy(alpha = alpha.coerceIn(0f, 1f))

/** A point of the ball: where it sits (unit sphere), and its note (the slice it's in). */
private class BallPoint(val x: Float, val y: Float, val z: Float, val pc: Int)

/** Points spread evenly over a sphere (a Fibonacci spiral), each in its note's slice. */
private val BALL: List<BallPoint> by lazy {
    val n = 110
    val golden = (PI * (3 - sqrt(5.0))).toFloat()
    List(n) { i ->
        val y = 1f - 2f * (i + 0.5f) / n
        val rad = sqrt(1f - y * y)
        val th = golden * i
        val x = cos(th) * rad
        val z = sin(th) * rad
        val lon = atan2(z, x) // -π..π
        val pc = (floor((lon + PI.toFloat()) / (2f * PI.toFloat()) * 12f).toInt()).coerceIn(0, 11)
        BallPoint(x, y, z, pc)
    }
}

@Composable
internal fun MelodyArt(note: LiveNote?, beatMs: Long, style: ArtStyle, modifier: Modifier = Modifier) {
    val notes = remember { ArrayList<ArtNote>() }
    val time by produceState(0L) { while (true) withFrameMillis { value = it } }
    LaunchedEffect(note) {
        val n = note ?: return@LaunchedEffect
        notes.add(ArtNote(n.semi, withFrameMillis { it }))
        while (notes.size > 24) notes.removeAt(0)
    }
    Canvas(modifier) {
        val t = time
        if (t == 0L) return@Canvas
        val beat = beatMs.coerceAtLeast(150L)
        val breath = 0.5f + 0.5f * cos((t % beat).toFloat() / beat * 2f * PI.toFloat()) // swells on each beat
        // The dark of a stage
        drawRect(Brush.radialGradient(listOf(Color(0xFF1B1F48), Color(0xFF0A0C1E)), center = center, radius = size.minDimension / 1.6f))
        when (style) {
            ArtStyle.LASER_BALL, ArtStyle.OFF -> drawLaserBall(t, beat, breath, notes)
            ArtStyle.TUNNEL -> drawTunnel(t, beat, notes)
            ArtStyle.STAR -> drawStar(t, breath, notes)
        }
    }
}

// ------------------------------------------------------------------ The laser ball

/** How brightly a point of the ball is lit by the notes just played (0..1). */
private fun litBy(p: BallPoint, notes: List<ArtNote>, t: Long): Float {
    var lit = 0f
    for (i in (notes.size - 4).coerceAtLeast(0) until notes.size) {
        val n = notes[i]
        if (Math.floorMod(n.semi, 12) != p.pc) continue
        val height = heightOf(n.semi)
        val dy = p.y - height
        lit = maxOf(lit, exp(-(t - n.at) / 650f) * exp(-dy * dy / 0.45f))
    }
    return lit
}

/** Higher notes higher on the ball: the starting note a little under the middle, an octave up near the top. */
private fun heightOf(semi: Int): Float = (semi / 14f - 0.35f).coerceIn(-0.9f, 0.9f)

private fun DrawScope.drawLaserBall(t: Long, beat: Long, breath: Float, notes: List<ArtNote>) {
    val c = center
    val r = size.minDimension / 2f
    val yaw = (t % 14_000L) / 14_000f * 2f * PI.toFloat()
    val tilt = 0.38f + 0.14f * sin(t / 5200f)
    val cy = cos(yaw); val sy = sin(yaw); val ct = cos(tilt); val st = sin(tilt)
    val radius = r * 0.5f * (1f + 0.05f * breath)
    val ballC = c + Offset(0f, -r * 0.08f)
    val cam = 3.2f
    // Turn a point of the unit sphere and look at it from the camera: where on the screen, how near (-1..1), how big
    fun project(x: Float, y: Float, z: Float): Triple<Offset, Float, Float> {
        val x1 = x * cy + z * sy
        val z1 = -x * sy + z * cy
        val y2 = y * ct - z1 * st
        val z2 = y * st + z1 * ct
        val k = cam / (cam - z2)
        return Triple(ballC + Offset(x1, -y2) * (radius * k), z2, k)
    }

    // The floor of light: lines running toward the viewer, one each beat
    val horizon = c.y + r * 0.42f
    val phase = (t % beat).toFloat() / beat
    for (i in 0 until 6) {
        val d = 1f + (i + 1 - phase) * 0.9f
        val y = horizon + r * 0.55f / d
        val a = (0.35f / d).coerceAtMost(0.3f)
        drawLine(Color(0xFF6A7CFF).copy(alpha = a), Offset(c.x - r, y), Offset(c.x + r, y), strokeWidth = 1.5f)
    }
    for (k in -4..4) {
        drawLine(Color(0xFF6A7CFF).copy(alpha = 0.14f), Offset(c.x + k * r * 0.06f, horizon + r * 0.06f), Offset(c.x + k * r * 0.5f, c.y + r), strokeWidth = 1.2f)
    }

    // Its frame: the equator and two meridians, faint, nearer parts brighter
    fun ring(f: (Float) -> Triple<Float, Float, Float>) {
        var prev: Pair<Offset, Float>? = null
        for (s in 0..48) {
            val (x, y, z) = f(s / 48f * 2f * PI.toFloat())
            val (p, depth, _) = project(x, y, z)
            prev?.let { (q, dq) -> drawLine(Color.White.copy(alpha = 0.05f + 0.1f * ((depth + dq) / 2f + 1f) / 2f), q, p, strokeWidth = 1.2f) }
            prev = p to depth
        }
    }
    ring { a -> Triple(cos(a), 0f, sin(a)) }
    ring { a -> Triple(cos(a), sin(a), 0f) }
    ring { a -> Triple(0f, sin(a), cos(a)) }

    // The points, far ones first
    val lit = BALL.map { litBy(it, notes, t) }
    val placed = BALL.indices.map { i -> val p = BALL[i]; i to project(p.x, p.y, p.z) }.sortedBy { it.second.second }
    for ((i, pr) in placed) {
        val (p, depth, k) = pr
        val l = lit[i]
        val near = (depth + 1f) / 2f
        val pt = BALL[i]
        if (l > 0.08f) {
            // A spike out of the ball, and a halo
            val (tip, _, _) = project(pt.x * (1f + 0.45f * l), pt.y * (1f + 0.45f * l), pt.z * (1f + 0.45f * l))
            drawLine(hueColor(pt.pc, 0.5f, 0.8f * l), p, tip, strokeWidth = 2.5f * k, cap = StrokeCap.Round)
            drawCircle(hueColor(pt.pc, 0.8f, 0.3f * l), radius = r * 0.05f * k * l, center = p)
        }
        drawCircle(
            hueColor(pt.pc, 0.55f - 0.3f * l, 0.18f + 0.45f * near + 0.5f * l),
            radius = r * (0.009f + 0.016f * l) * k,
            center = p
        )
    }

    // The thread of the tune across the ball: the last notes joined, older parts fading
    val recent = notes.takeLast(8)
    var prev: Offset? = null
    recent.forEachIndexed { idx, n ->
        val lon = (Math.floorMod(n.semi, 12) + 0.5f) / 12f * 2f * PI.toFloat() - PI.toFloat()
        val h = heightOf(n.semi)
        val rad = sqrt((1f - h * h).coerceAtLeast(0f))
        val (p, _, _) = project(cos(lon) * rad * 1.04f, h * 1.04f, sin(lon) * rad * 1.04f)
        val a = (idx + 1f) / recent.size
        prev?.let { q ->
            drawLine(hueColor(n.semi, 0.6f, 0.2f * a), q, p, strokeWidth = r * 0.03f, cap = StrokeCap.Round)
            drawLine(hueColor(n.semi, 0.3f, 0.8f * a), q, p, strokeWidth = r * 0.008f, cap = StrokeCap.Round)
        }
        prev = p
    }

    // Lasers from the stage's two corners to the brightest points of the note playing now
    val emitters = listOf(c + Offset(-r * 0.78f, r * 0.62f), c + Offset(r * 0.78f, r * 0.62f))
    placed.filter { (i, pr) -> lit[i] > 0.3f && pr.second > -0.35f }
        .sortedByDescending { (i, _) -> lit[i] }
        .take(6)
        .forEachIndexed { n, (i, pr) ->
            val l = lit[i]
            val from = emitters[n % 2]
            val col = BALL[i].pc
            drawLine(hueColor(col, 0.9f, 0.16f * l), from, pr.first, strokeWidth = r * 0.04f, cap = StrokeCap.Round)
            drawLine(hueColor(col, 0.4f, 0.9f * l), from, pr.first, strokeWidth = r * 0.007f, cap = StrokeCap.Round)
            drawCircle(hueColor(col, 0.3f, 0.7f * l), radius = r * 0.02f, center = from)
        }
}

// ------------------------------------------------------------------ The tunnel

private fun DrawScope.drawTunnel(t: Long, beat: Long, notes: List<ArtNote>) {
    val c = center
    val r = size.minDimension / 2f
    val spin = (t % 30_000L) / 30_000f * 2f * PI.toFloat()
    val travel = beat * 3f // a ring takes three beats from the depth to the viewer
    // Stars streaming past
    for (i in 0 until 50) {
        val ang = i * 2.399f
        val z = 1f - (((t / travel) + i * 0.137f) % 1f) // 1 far .. 0 near
        val d = r * (0.08f + 0.95f * (1f - z) * (1f - z))
        val back = (1f - z - 0.06f).coerceAtLeast(0f) // a moment ago: the streak's tail
        val d0 = r * (0.08f + 0.95f * back * back)
        val dir = Offset(cos(ang), sin(ang))
        drawLine(Color.White.copy(alpha = 0.5f * (1f - z)), c + dir * d0, c + dir * d, strokeWidth = 1.5f + 2f * (1f - z))
    }
    // A faint ring on every beat, for depth
    val beats = 4
    for (b in 0 until beats) {
        val z = 1f - (((t % beat).toFloat() / beat + b) / beats)
        val rr = r * 0.9f / (1f + z * 6f)
        drawCircle(Color(0xFF6A7CFF).copy(alpha = 0.25f * (1f - z)), radius = rr, center = c, style = Stroke(1.5f))
    }
    // A ring for each note, its own note lit, a laser from the viewer to it
    for (n in notes) {
        val age = (t - n.at) / travel
        if (age !in 0f..1f) continue
        val z = 1f - age // 1 far .. 0 here
        val rr = r * 0.9f / (1f + z * 6f)
        val near = 1f - z
        for (k in 0 until 12) {
            val a = k / 12f * 2f * PI.toFloat() + spin
            val p = c + Offset(cos(a), sin(a)) * rr
            val mine = Math.floorMod(n.semi, 12) == k
            drawCircle(hueColor(k, if (mine) 0.4f else 0.6f, if (mine) 0.95f else 0.15f + 0.3f * near), radius = (if (mine) 0.05f else 0.012f) * r * (0.3f + near), center = p)
            if (mine) {
                val from = c + Offset(0f, r * 0.95f)
                val fade = (1f - age * 1.2f).coerceAtLeast(0f)
                drawLine(hueColor(k, 0.9f, 0.18f * fade), from, p, strokeWidth = r * 0.05f, cap = StrokeCap.Round)
                drawLine(hueColor(k, 0.3f, 0.9f * fade), from, p, strokeWidth = r * 0.009f, cap = StrokeCap.Round)
            }
        }
        drawCircle(hueColor(n.semi, 0.6f, 0.35f * near), radius = rr, center = c, style = Stroke(2f + 3f * near))
    }
}

// ------------------------------------------------------------------ The star

private fun DrawScope.drawStar(t: Long, breath: Float, notes: List<ArtNote>) {
    val c = center
    val r = size.minDimension / 2f
    // The tune's thread on a wheel of the 12 notes (higher notes further out)
    if (notes.size >= 2) {
        val pts = notes.map { n ->
            val a = (Math.floorMod(n.semi, 12) / 12.0 * 2 * PI - PI / 2).toFloat() + (t % 120_000L) / 120_000f * 2f * PI.toFloat()
            c + Offset(cos(a), sin(a)) * (r * (0.42f + n.semi / 60f).coerceIn(0.3f, 0.75f))
        }
        for (i in 1 until pts.size) {
            val alpha = i.toFloat() / pts.size
            val path = Path().apply {
                val mid = (pts[i - 1] + pts[i]) / 2f
                val bend = c + (mid - c) * 1.25f
                moveTo(pts[i - 1].x, pts[i - 1].y); quadraticBezierTo(bend.x, bend.y, pts[i].x, pts[i].y)
            }
            drawPath(path, hueColor(notes[i].semi, 0.6f, alpha * 0.25f), style = Stroke(r * 0.07f, cap = StrokeCap.Round))
            drawPath(path, hueColor(notes[i].semi, 0.35f, alpha), style = Stroke(r * 0.018f, cap = StrokeCap.Round))
        }
    }
    // Rays reaching toward the notes just played
    for (k in 0 until 12) {
        var reach = 0f
        for (n in notes.takeLast(6)) if (Math.floorMod(n.semi, 12) == k) reach = maxOf(reach, exp(-(t - n.at) / 650f))
        val a = (k / 12.0 * 2 * PI - PI / 2).toFloat()
        val dir = Offset(cos(a), sin(a))
        drawLine(hueColor(k, 0.25f + 0.5f * reach, 0.25f + 0.65f * reach), c + dir * (r * 0.05f), c + dir * (r * (0.1f + 0.04f * breath + 0.3f * reach)), strokeWidth = r * (0.025f + 0.02f * reach), cap = StrokeCap.Round)
    }
    drawCircle(
        Brush.radialGradient(listOf(Color(0xFFFFF3D6), Color(0xFFF2B85A).copy(alpha = 0.7f), Color.Transparent), center = c, radius = r * (0.12f + 0.03f * breath)),
        radius = r * (0.12f + 0.03f * breath), center = c
    )
}
