package com.example.rhythme

import androidx.compose.foundation.Canvas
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
    figure: List<Int> = emptyList()
) {
    val measurer = rememberTextMeasurer()
    val gold = Gold
    val hit = Hit
    val ink = Ink
    val root = PITCH_SEMITONES[pitchIndex.coerceIn(PITCH_SEMITONES.indices)]
    val inFigure = figure.map { Math.floorMod(it, 12) }.toSet()
    CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) { // music reads left to right
        Canvas(modifier) {
            val rootMidi = 60 + 12 * octaveShift + root
            val semis = (scale.semitones.filter { it in 0..11 } + 12).distinct().sorted()
            val notes = semis.map { rootMidi + it }
            // Bass clef when most of the scale is below middle C
            val bass = notes.average() < 57
            val bottomLine = if (bass) staffStep(43) else staffStep(64) // G2 / E4
            val topLine = bottomLine + 8
            val lowest = minOf(bottomLine, staffStep(notes.first()))
            val highest = maxOf(topLine, staffStep(notes.last()))
            // Fit the staff and any ledger lines into the height
            val namesH = if (showNames) size.height * 0.18f else 0f
            val half = (size.height - namesH) / (highest - lowest + 3).toFloat() // one letter step
            val gap = half * 2
            fun y(step: Int) = (size.height - namesH) - (step - lowest + 1.5f) * half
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
            val startX = gap * 3.6f
            val step = (size.width - startX - gap) / notes.size
            val r = half * 0.95f
            notes.forEachIndexed { i, midi ->
                val st = staffStep(midi)
                val cx = startX + step * (i + 0.5f)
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
                drawStaffNote(Offset(cx, cy), r, isRoot, isCurrent, gold, hit, inFigure = Math.floorMod(semi, 12) in inFigure)
                if (showNames) {
                    val name = LETTER_NAMES[LETTER[Math.floorMod(midi, 12)]] + (if (SHARP[Math.floorMod(midi, 12)]) "#" else "") + (Math.floorDiv(midi, 12) - 1)
                    val t = measurer.measure(name, TextStyle(color = ink.copy(alpha = 0.75f), fontSize = (namesH * 0.55f / density).coerceIn(8f, 14f).sp))
                    drawText(t, topLeft = Offset(cx - t.size.width / 2f, size.height - namesH + (namesH - t.size.height) / 2f))
                }
            }
        }
    }
}

/** A note head, in the diagrams' colors: violet start note, gold sounding note (with a glow), teal others. */
private fun DrawScope.drawStaffNote(c: Offset, r: Float, isRoot: Boolean, isCurrent: Boolean, gold: Color, hit: Color, inFigure: Boolean) {
    if (isCurrent) drawCircle(gold.copy(alpha = 0.35f), radius = r * 1.9f, center = c)
    if (inFigure && !isCurrent) drawCircle(gold, radius = r * 1.35f, center = c, style = Stroke(width = (r * 0.22f).coerceAtLeast(2f)))
    drawOval(
        if (isCurrent) gold else if (isRoot) RootViolet else hit,
        topLeft = Offset(c.x - r * 1.25f, c.y - r),
        size = androidx.compose.ui.geometry.Size(r * 2.5f, r * 2f)
    )
    if (isRoot) drawCircle(RootViolet, radius = r * 1.55f, center = c, style = Stroke(width = (r * 0.2f).coerceAtLeast(1.8f)))
}
