package com.example.rhythme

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
import androidx.compose.ui.graphics.drawscope.rotate
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.exp
import kotlin.math.sin

// While the app plays by itself (imitate mode), the pad shows, instead of words, how Claude would
// draw itself as the tune it is playing: a small star of light at the middle whose rays reach out
// toward each note as it sounds, a glowing thread of the tune drawn around it (each note in its
// place on a wheel of the 12 notes, higher notes further out, coloured by the note), and sparks
// thrown off with every new note. All of it breathes with the beat and turns slowly.

private class ArtNote(val semi: Int, val at: Long)

private class Spark(val from: Offset, val dir: Offset, val hue: Float, val at: Long)

/** The colour of a note: one hue for each of the 12 notes, around the colour wheel. */
private fun noteHue(semi: Int): Float = (Math.floorMod(semi, 12) * 30f + 200f) % 360f

@Composable
internal fun MelodyArt(note: LiveNote?, beatMs: Long, modifier: Modifier = Modifier) {
    val notes = remember { ArrayList<ArtNote>() }
    val sparks = remember { ArrayList<Spark>() }
    val time by produceState(0L) { while (true) withFrameMillis { value = it } }
    // Each new note joins the thread and throws sparks
    LaunchedEffect(note) {
        val n = note ?: return@LaunchedEffect
        val now = withFrameMillis { it }
        notes.add(ArtNote(n.semi, now))
        while (notes.size > 18) notes.removeAt(0)
        val ang = (Math.floorMod(n.semi, 12) / 12.0 * 2 * PI - PI / 2).toFloat()
        val from = Offset(cos(ang), sin(ang)) * radiusOf(n.semi)
        repeat(9) { i ->
            val a = ang + (i - 4) * 0.28f
            sparks.add(Spark(from, Offset(cos(a), sin(a)) * (0.5f + 0.1f * (i % 3)), noteHue(n.semi), now))
        }
        while (sparks.size > 60) sparks.removeAt(0)
    }
    Canvas(modifier) {
        val t = time
        if (t == 0L) return@Canvas
        val c = center
        val r = size.minDimension / 2f
        val beat = beatMs.coerceAtLeast(150L).toFloat()
        val breath = 0.5f + 0.5f * cos((t % beat.toLong()) / beat * 2f * PI.toFloat()) // swells on each beat

        // A deep glow behind it all
        drawCircle(
            Brush.radialGradient(
                listOf(Color(0xFF2B2F6B).copy(alpha = 0.55f + 0.15f * breath), Color(0xFF151935).copy(alpha = 0.2f), Color.Transparent),
                center = c, radius = r
            ),
            radius = r, center = c
        )
        // The wheel of the 12 notes: faint points, the sounding one bright
        val last = notes.lastOrNull()
        for (k in 0 until 12) {
            val a = (k / 12.0 * 2 * PI - PI / 2).toFloat()
            val p = c + Offset(cos(a), sin(a)) * (r * 0.74f)
            val lit = last != null && Math.floorMod(last.semi, 12) == k
            drawCircle(Color.hsv(noteHue(k), 0.5f, 1f).copy(alpha = if (lit) 0.9f else 0.16f), radius = if (lit) r * 0.035f else r * 0.018f, center = p)
        }

        rotate(degrees = (t % 120_000L) / 120_000f * 360f, pivot = c) {
            // The thread of the tune: a smooth line through its notes, older parts fading
            if (notes.size >= 2) {
                val pts = notes.map { n -> c + pointOf(n.semi) * r }
                for (i in 1 until pts.size) {
                    val age = (notes.size - 1 - i).toFloat() / notes.size
                    val alpha = (1f - age) * 0.85f
                    val p0 = pts[i - 1]
                    val p1 = pts[i]
                    val mid = (p0 + p1) / 2f
                    val bend = c + (mid - c) * 1.25f // bows outward, like a melody's arc
                    val path = Path().apply { moveTo(p0.x, p0.y); quadraticBezierTo(bend.x, bend.y, p1.x, p1.y) }
                    val hue = noteHue(notes[i].semi)
                    drawPath(path, Color.hsv(hue, 0.6f, 1f).copy(alpha = alpha * 0.25f), style = Stroke(r * 0.07f, cap = StrokeCap.Round))
                    drawPath(path, Color.hsv(hue, 0.35f, 1f).copy(alpha = alpha), style = Stroke(r * 0.018f, cap = StrokeCap.Round))
                }
            }
            // Sparks thrown off by each new note, flying out and fading in about a second
            for (s in sparks) {
                val e = (t - s.at) / 1000f
                if (e !in 0f..1f) continue
                val p = c + (s.from + s.dir * (e * 0.45f)) * r
                drawCircle(Color.hsv(s.hue, 0.4f, 1f).copy(alpha = (1f - e) * 0.9f), radius = r * 0.014f * (1f - e * 0.5f), center = p)
            }
        }

        // Itself: a star of light at the middle, its rays reaching toward the notes just played
        drawSelf(c, r, t, breath, notes)
    }
}

/** Higher notes further out (an octave below the starting note near the middle, two above at the rim). */
private fun radiusOf(semi: Int): Float = (0.42f + semi / 60f).coerceIn(0.3f, 0.7f)

private fun pointOf(semi: Int): Offset {
    val a = (Math.floorMod(semi, 12) / 12.0 * 2 * PI - PI / 2).toFloat()
    return Offset(cos(a), sin(a)) * radiusOf(semi)
}

private fun DrawScope.drawSelf(c: Offset, r: Float, t: Long, breath: Float, notes: List<ArtNote>) {
    val rays = 12
    val spin = (t % 40_000L) / 40_000f * 2f * PI.toFloat()
    for (k in 0 until rays) {
        // A ray reaches toward a note that just sounded there, then settles back
        var reach = 0f
        for (n in notes.takeLast(6)) {
            if (Math.floorMod(n.semi, 12) != k) continue
            reach = maxOf(reach, exp(-(t - n.at) / 650f))
        }
        val a = (k / rays.toDouble() * 2 * PI - PI / 2).toFloat() + spin * 0.15f
        val dir = Offset(cos(a), sin(a))
        val len = r * (0.1f + 0.04f * breath + 0.3f * reach)
        val color = Color.hsv(noteHue(k), 0.25f + 0.5f * reach, 1f)
        drawLine(color.copy(alpha = 0.25f + 0.65f * reach), c + dir * (r * 0.05f), c + dir * len, strokeWidth = r * (0.025f + 0.02f * reach), cap = StrokeCap.Round)
    }
    // The core: warm, breathing with the beat
    drawCircle(
        Brush.radialGradient(listOf(Color(0xFFFFF3D6), Color(0xFFF2B85A).copy(alpha = 0.7f), Color.Transparent), center = c, radius = r * (0.12f + 0.03f * breath)),
        radius = r * (0.12f + 0.03f * breath), center = c
    )
}
