package com.example.rhythme

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalHapticFeedback
import kotlin.math.abs
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.sp
import androidx.compose.ui.res.stringResource
import com.example.rhythme.ui.theme.Gold
import com.example.rhythme.ui.theme.Hit
import com.example.rhythme.ui.theme.Ink

// For instruments with no picture of their own (violin, flute, organ …): the scale written on a
// staff, one octave up from its root. Treble clef, or bass clef when the scale sits low. The
// colors are the diagrams': the starting note violet, the sounding note gold, the rest teal.

/** Letter (0 = C … 6 = B) and sharp of each semitone, as the diagrams name them (with sharps). */
private val LETTER = intArrayOf(0, 0, 1, 1, 2, 3, 3, 4, 4, 5, 5, 6)
private val SHARP = booleanArrayOf(false, true, false, true, false, false, true, false, true, false, true, false)
private val LETTER_NAMES = arrayOf("C", "D", "E", "F", "G", "A", "B")

/** A note's height on the staff in letter steps (C4 = 28): octave × 7 + letter. */
private fun staffStep(midi: Int): Int = (Math.floorDiv(midi, 12) - 1) * 7 + LETTER[Math.floorMod(midi, 12)]

@Composable
internal fun StaffDiagram(
    scale: Scale,
    pitchIndex: Int,
    current: Int?,
    showNames: Boolean,
    modifier: Modifier = Modifier,
    octaveShift: Int = 0,
    figure: List<Int> = emptyList(),
    /** The sounding note's length: it is written with its value (stem, flags, dot), and a change of rhythm is colored. */
    rhythm: NoteRhythm? = null,
    onNoteTap: ((Int) -> Unit)? = null,
    onNoteLongPress: ((Int) -> Unit)? = null,
    onEmptyTap: (() -> Unit)? = null
) {
    val measurer = rememberTextMeasurer()
    val fasterTag = stringResource(R.string.staff_faster)
    val slowerTag = stringResource(R.string.staff_slower)
    val gold = Gold
    val hit = Hit
    val ink = Ink
    val inFigure = figure.map { Math.floorMod(it, 12) }.toSet()
    val args = rememberUpdatedState(StaffArgs(scale, pitchIndex, octaveShift, showNames))
    val tapMod = staffGestures(onNoteTap, onNoteLongPress, onEmptyTap, args)
    CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) { // music reads left to right
        Canvas(modifier.then(tapMod)) {
            val geo = StaffGeometry(StaffArgs(scale, pitchIndex, octaveShift, showNames), size.width, size.height)
            val rootMidi = geo.rootMidi
            val notes = geo.notes
            val bass = geo.bass
            val bottomLine = geo.bottomLine
            val topLine = geo.topLine
            val namesH = geo.namesH
            val half = geo.half
            val gap = geo.gap
            fun y(step: Int) = geo.y(step)
            val lineW = (half * 0.12f).coerceAtLeast(1.2f)
            val lineColor = ink.copy(alpha = 0.55f)
            for (k in 0..4) {
                val ly = y(bottomLine + 2 * k)
                drawLine(lineColor, Offset(0f, ly), Offset(size.width, ly), lineW)
            }
            // The clef
            val clef = if (bass) "𝄢" else "𝄞"
            val clefLayout = measurer.measure(clef, TextStyle(color = ink.copy(alpha = 0.8f), fontSize = (gap * (if (bass) 3.2f else 4.6f) / density).sp))
            val clefY = if (bass) y(topLine) - gap * 0.35f else y(bottomLine + 4) - clefLayout.size.height * 0.55f
            drawText(clefLayout, topLeft = Offset(gap * 0.3f, clefY))
            val r = geo.r
            notes.forEachIndexed { i, midi ->
                val st = staffStep(midi)
                val cx = geo.cx(i)
                val cy = y(st)
                // Ledger lines above or below the staff
                var l = bottomLine - 2
                while (l >= st) { drawLine(lineColor, Offset(cx - r * 1.7f, y(l)), Offset(cx + r * 1.7f, y(l)), lineW); l -= 2 }
                l = topLine + 2
                while (l <= st) { drawLine(lineColor, Offset(cx - r * 1.7f, y(l)), Offset(cx + r * 1.7f, y(l)), lineW); l += 2 }
                val semi = midi - rootMidi
                val isRoot = Math.floorMod(semi, 12) == 0
                val isCurrent = current != null && foldIntoOctave(current) == semi
                if (SHARP[Math.floorMod(midi, 12)]) {
                    val sharp = measurer.measure("♯", TextStyle(color = ink, fontSize = (gap * 1.5f / density).sp, fontWeight = FontWeight.Bold))
                    drawText(sharp, topLeft = Offset(cx - r * 1.4f - sharp.size.width, cy - sharp.size.height / 2f))
                }
                val value = if (isCurrent) rhythm?.let { noteValueOf(it.quarters) } else null
                // A change of rhythm: the sounding note in the graph's colors (warm faster, cool slower)
                val tint = when (rhythm?.change ?: 0) { 1 -> FasterWave; -1 -> SlowerWave; else -> gold }
                drawStaffNote(Offset(cx, cy), r, isRoot, isCurrent, if (isCurrent) tint else gold, hit,
                    inFigure = Math.floorMod(semi, 12) in inFigure, hollow = value?.hollow == true)
                if (value != null) {
                    val stemUp = st < bottomLine + 4 // below the middle line: the stem goes up
                    drawNoteValue(Offset(cx, cy), r, half, value, stemUp, tint)
                    if (rhythm != null && rhythm.change != 0) {
                        val tag = measurer.measure(
                            (if (rhythm.change > 0) "▲ " else "▼ ") + (if (rhythm.change > 0) fasterTag else slowerTag),
                            TextStyle(color = tint, fontSize = (gap * 0.9f / density).coerceIn(8f, 13f).sp, fontWeight = FontWeight.Bold)
                        )
                        val tx = (cx - tag.size.width / 2f).coerceAtMost(size.width - tag.size.width).coerceAtLeast(0f)
                        drawText(tag, topLeft = Offset(tx, 0f))
                    }
                }
                if (showNames) {
                    val name = LETTER_NAMES[LETTER[Math.floorMod(midi, 12)]] + (if (SHARP[Math.floorMod(midi, 12)]) "#" else "") + (Math.floorDiv(midi, 12) - 1)
                    val t = measurer.measure(name, TextStyle(color = ink.copy(alpha = 0.75f), fontSize = (namesH * 0.55f / density).coerceIn(8f, 14f).sp))
                    drawText(t, topLeft = Offset(cx - t.size.width / 2f, size.height - namesH + (namesH - t.size.height) / 2f))
                }
            }
        }
    }
}

private class StaffArgs(val scale: Scale, val pitchIndex: Int, val octaveShift: Int, val showNames: Boolean)

/** Where the staff puts its lines and notes, for drawing and for the finger. */
private class StaffGeometry(a: StaffArgs, val width: Float, val height: Float) {
    val rootMidi = 60 + 12 * a.octaveShift + PITCH_SEMITONES[a.pitchIndex.coerceIn(PITCH_SEMITONES.indices)]
    val semis = (a.scale.semitones.filter { it in 0..11 } + 12).distinct().sorted()
    val notes = semis.map { rootMidi + it }
    // Bass clef when most of the scale is below middle C
    val bass = notes.average() < 57
    val bottomLine = if (bass) staffStep(43) else staffStep(64) // G2 / E4
    val topLine = bottomLine + 8
    val lowest = minOf(bottomLine, staffStep(notes.first()))
    val highest = maxOf(topLine, staffStep(notes.last()))
    // Fit the staff and any ledger lines into the height
    val namesH = if (a.showNames) height * 0.18f else 0f
    val half = (height - namesH) / (highest - lowest + 3).toFloat() // one letter step
    val gap = half * 2
    val r = half * 0.95f
    private val startX = gap * 3.6f
    private val step = (width - startX - gap) / notes.size
    fun y(st: Int) = (height - namesH) - (st - lowest + 1.5f) * half
    fun cx(i: Int) = startX + step * (i + 0.5f)

    /** The step (line or space) at height [py]. */
    fun stepAt(py: Float): Int = Math.round(lowest - 1.5f + ((height - namesH) - py) / half)
}

/** The plain note (no sharp) of a staff step, as a MIDI number. */
private val STEP_SEMI = intArrayOf(0, 2, 4, 5, 7, 9, 11)
private fun midiOfStep(st: Int): Int = (Math.floorDiv(st, 7) + 1) * 12 + STEP_SEMI[Math.floorMod(st, 7)]

/**
 * A tap on a note head: its index in the scale; a long press on a note head: that note, anywhere
 * else on the staff: the plain note of that line or space. Both as the diagrams' touch gives them.
 */
@Composable
private fun staffGestures(onTap: ((Int) -> Unit)?, onLongPress: ((Int) -> Unit)?, onEmpty: (() -> Unit)?, args: androidx.compose.runtime.State<StaffArgs>): Modifier {
    if (onTap == null && onLongPress == null && onEmpty == null) return Modifier
    val empty = rememberUpdatedState(onEmpty)
    val tap = rememberUpdatedState(onTap)
    val long = rememberUpdatedState(onLongPress)
    val haptic = LocalHapticFeedback.current
    fun noteAt(g: StaffGeometry, p: Offset): Int? {
        val i = g.notes.indices.minByOrNull { abs(g.cx(it) - p.x) } ?: return null
        val c = Offset(g.cx(i), g.y(staffStep(g.notes[i])))
        return if ((c - p).getDistance() <= g.r * 2.6f) i else null
    }
    return Modifier.pointerInput(Unit) {
        detectTapGestures(
            onTap = { p ->
                val g = StaffGeometry(args.value, size.width.toFloat(), size.height.toFloat())
                val i = noteAt(g, p)
                val t = tap.value
                if (i == null || t == null) { empty.value?.invoke(); return@detectTapGestures } // off the notes: enlarge
                val idx = args.value.scale.semitones.indexOf(g.semis[i])
                if (idx >= 0) t(idx)
            },
            onLongPress = { p ->
                val l = long.value ?: return@detectTapGestures
                val g = StaffGeometry(args.value, size.width.toFloat(), size.height.toFloat())
                val midi = noteAt(g, p)?.let { g.notes[it] } ?: midiOfStep(g.stepAt(p.y))
                haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                l(midi - g.rootMidi)
            }
        )
    }
}

/** A note value as written: [quarters] of a quarter note, open head or not, flags, a dot. */
internal class NoteValue(val quarters: Float, val hollow: Boolean, val stem: Boolean, val flags: Int, val dotted: Boolean)

private val NOTE_VALUES = listOf(
    NoteValue(4f, hollow = true, stem = false, flags = 0, dotted = false),
    NoteValue(3f, hollow = true, stem = true, flags = 0, dotted = true),
    NoteValue(2f, hollow = true, stem = true, flags = 0, dotted = false),
    NoteValue(1.5f, hollow = false, stem = true, flags = 0, dotted = true),
    NoteValue(1f, hollow = false, stem = true, flags = 0, dotted = false),
    NoteValue(0.75f, hollow = false, stem = true, flags = 1, dotted = true),
    NoteValue(0.5f, hollow = false, stem = true, flags = 1, dotted = false),
    NoteValue(0.25f, hollow = false, stem = true, flags = 2, dotted = false)
)

/** The written value nearest a length of [quarters]. */
internal fun noteValueOf(quarters: Float): NoteValue =
    NOTE_VALUES.minByOrNull { abs(kotlin.math.ln(it.quarters / quarters.coerceAtLeast(0.05f))) }!!

/** Stem, flags and dot of a note at [c] ([r]: head radius, [half]: a letter step). */
private fun DrawScope.drawNoteValue(c: Offset, r: Float, half: Float, v: NoteValue, up: Boolean, color: Color) {
    val w = (r * 0.22f).coerceAtLeast(1.6f)
    if (v.stem) {
        val sx = if (up) c.x + r * 1.15f else c.x - r * 1.15f
        val len = half * 6f
        val tipY = if (up) c.y - len else c.y + len
        drawLine(color, Offset(sx, c.y), Offset(sx, tipY), w)
        for (k in 0 until v.flags) {
            val fy = tipY + (if (up) 1f else -1f) * k * half * 1.6f
            val path = androidx.compose.ui.graphics.Path().apply {
                moveTo(sx, fy)
                quadraticTo(sx + r * 1.6f, fy + (if (up) 1f else -1f) * half * 1.2f, sx + r * 1.1f, fy + (if (up) 1f else -1f) * half * 3f)
            }
            drawPath(path, color, style = Stroke(width = w * 1.3f))
        }
    }
    if (v.dotted) drawCircle(color, radius = r * 0.32f, center = Offset(c.x + r * 2.1f, c.y - r * 0.3f))
}

/** A note head, in the diagrams' colors: violet start note, gold sounding note (with a glow), teal others. */
private fun DrawScope.drawStaffNote(c: Offset, r: Float, isRoot: Boolean, isCurrent: Boolean, gold: Color, hit: Color, inFigure: Boolean, hollow: Boolean = false) {
    if (isCurrent) drawCircle(gold.copy(alpha = 0.35f), radius = r * 1.9f, center = c)
    if (inFigure && !isCurrent) drawCircle(gold, radius = r * 1.35f, center = c, style = Stroke(width = (r * 0.22f).coerceAtLeast(2f)))
    drawOval(
        if (isCurrent) gold else if (isRoot) RootViolet else hit,
        topLeft = Offset(c.x - r * 1.25f, c.y - r),
        size = androidx.compose.ui.geometry.Size(r * 2.5f, r * 2f),
        style = if (hollow) Stroke(width = (r * 0.4f).coerceAtLeast(2f)) else androidx.compose.ui.graphics.drawscope.Fill
    )
    if (isRoot) drawCircle(RootViolet, radius = r * 1.55f, center = c, style = Stroke(width = (r * 0.2f).coerceAtLeast(1.8f)))
}
