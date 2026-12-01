package com.example.rhythme

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.OpenInFull
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Stop
import androidx.compose.material.icons.filled.SwapHoriz
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.TextMeasurer
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.example.rhythme.ui.theme.Gold
import com.example.rhythme.ui.theme.Hit
import com.example.rhythme.ui.theme.InkSecondary
import com.example.rhythme.ui.theme.Track
import kotlinx.coroutines.delay

// Scale diagrams: where the notes of the chosen scale are on a piano and on a guitar, so the player
// can practice the same scale on the real instrument. The starting note is a gold circle with a ring;
// the note that is sounding now is lit gold with a soft glow.

private val NOTE_NAMES = arrayOf("C", "C♯", "D", "D♯", "E", "F", "F♯", "G", "G♯", "A", "A♯", "B")

/** Semitones above C for each entry of [PITCHES_HZ] (C D E F G A B C). */
private val PITCH_SEMITONES = intArrayOf(0, 2, 4, 5, 7, 9, 11, 12)

private val KeyWhite = Color(0xFFF3EEE3)
private val KeyBlack = Color(0xFF10141C)
private val DotInk = Color(0xFF10141C)

/** Index into [Scale.semitones] of the [step]-th note: up the scale, back down, and around again. */
internal fun Scale.indexAt(step: Int): Int {
    if (semitones.size < 2 || step < 0) return 0
    val period = 2 * (semitones.size - 1)
    val i = step % period
    return if (i < semitones.size) i else period - i
}

private fun isBlackKey(semitone: Int) = ((semitone % 12) + 12) % 12 in intArrayOf(1, 3, 6, 8, 10)

private fun noteName(semitone: Int) = NOTE_NAMES[((semitone % 12) + 12) % 12]

private fun rootOf(pitchIndex: Int) = PITCH_SEMITONES[pitchIndex.coerceIn(PITCH_SEMITONES.indices)]

// ------------------------------------------------------------------ Piano

/**
 * A keyboard from the starting note up one octave. [current] is the sounding note, counted in
 * semitones from the starting note (or null when none).
 */
@Composable
internal fun PianoDiagram(
    scale: Scale,
    pitchIndex: Int,
    current: Int?,
    showNames: Boolean,
    modifier: Modifier = Modifier
) {
    val measurer = rememberTextMeasurer()
    val gold = Gold
    val hit = Hit
    CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
        Canvas(modifier) {
            val root = rootOf(pitchIndex)
            var lo = root
            if (isBlackKey(lo)) lo -= 1
            var hi = root + 12
            if (isBlackKey(hi)) hi += 1
            val whites = (lo..hi).count { !isBlackKey(it) }
            val keyW = size.width / whites
            val h = size.height
            val inScale = scale.semitones.map { root + it }.toSet()
            val currentAbs = current?.let { root + it }

            // White keys first, then the black ones on top
            val centers = HashMap<Int, Offset>()
            var w = 0
            for (s in lo..hi) {
                if (isBlackKey(s)) continue
                val x = w * keyW
                drawRoundRect(
                    color = KeyWhite,
                    topLeft = Offset(x + 1f, 0f),
                    size = Size(keyW - 2f, h),
                    cornerRadius = androidx.compose.ui.geometry.CornerRadius(4f, 4f)
                )
                centers[s] = Offset(x + keyW / 2, h * 0.78f)
                w++
            }
            w = 0
            val blackH = h * 0.6f
            for (s in lo..hi) {
                if (!isBlackKey(s)) { w++; continue }
                val cx = w * keyW
                drawRoundRect(
                    color = KeyBlack,
                    topLeft = Offset(cx - keyW * 0.3f, 0f),
                    size = Size(keyW * 0.6f, blackH),
                    cornerRadius = androidx.compose.ui.geometry.CornerRadius(3f, 3f)
                )
                centers[s] = Offset(cx, blackH * 0.72f)
            }
            val r = keyW * 0.36f
            for (s in lo..hi) {
                if (s !in inScale) continue
                val c = centers[s] ?: continue
                val label = if (showNames) noteName(s) else null
                drawNoteDot(c, r, s % 12 == root % 12, s == currentAbs, gold, hit, label, measurer)
            }
        }
    }
}

/** One note: teal dot; the starting note a gold dot inside a ring; the sounding note gold with a glow. */
private fun DrawScope.drawNoteDot(
    c: Offset,
    r: Float,
    isRoot: Boolean,
    isCurrent: Boolean,
    gold: Color,
    hit: Color,
    label: String?,
    measurer: TextMeasurer,
    fontSp: Float = r * 0.9f / (density / 1f) * 1.2f
) {
    if (isCurrent) drawCircle(gold.copy(alpha = 0.35f), radius = r * 1.9f, center = c)
    drawCircle(if (isRoot || isCurrent) gold else hit, radius = r, center = c)
    if (isRoot) drawCircle(gold, radius = r * 1.5f, center = c, style = Stroke(width = (r * 0.18f).coerceAtLeast(1.5f)))
    if (label != null) {
        val layout = measurer.measure(label, TextStyle(color = DotInk, fontSize = fontSp.coerceIn(7f, 16f).sp, fontWeight = FontWeight.Bold))
        drawText(layout, topLeft = Offset(c.x - layout.size.width / 2f, c.y - layout.size.height / 2f))
    }
}

// ------------------------------------------------------------------ Guitar

private val OPEN_STRINGS = intArrayOf(0, 5, 10, 15, 19, 24) // pitch of each open string above the low E
private val STRING_NAMES = arrayOf("E", "A", "D", "G", "B", "e")

private class FretNote(val string: Int, val fret: Int, val pitch: Int, val finger: Int)

/** [firstFret]..[lastFret] are the frets drawn (open strings sit left of the nut when firstFret is 1). */
private class GuitarPosition(val firstFret: Int, val lastFret: Int, val rootPitch: Int, val notes: List<FretNote>)

/**
 * One hand position that holds every note of the scale, from the starting note on the low E string
 * up one octave. It tries a 4-fret window first (one finger per fret), then 5 and 6 frets (a
 * stretch), each placed as close as it can to "index finger one fret below the starting note".
 * Each note goes on the lowest string that reaches it inside the window, so the way up moves
 * across the strings. (Before, the window was always 4 frets from one below the root, so notes a
 * minor third or a minor sixth up — minor and blues scales — fell outside it and were not shown.)
 */
private fun guitarPosition(scale: Scale, pitchIndex: Int): GuitarPosition {
    val rootPc = rootOf(pitchIndex) % 12
    val rootFret = ((rootPc - 4) % 12 + 12) % 12 // the starting note on the low E string
    val targets = scale.semitones.map { rootFret + it }.distinct().sorted()

    fun place(lo: Int, hi: Int): List<FretNote>? {
        val out = ArrayList<FretNote>()
        var s = 0
        for (pitch in targets) {
            var placed = false
            while (s < OPEN_STRINGS.size) {
                val f = pitch - OPEN_STRINGS[s]
                if (f < lo) return null // the next string would be lower still: no way to reach it here
                if (f <= hi) { out.add(FretNote(s, f, pitch, 0)); placed = true; break }
                s++
            }
            if (!placed) return null
        }
        return out
    }

    for (width in 4..6) {
        val starts = (rootFret - width + 1..rootFret).filter { it >= 0 }.sortedBy { kotlin.math.abs(it - (rootFret - 1)) }
        for (lo in starts) {
            val hi = lo + width - 1
            val notes = place(lo, hi) ?: continue
            val first = lo.coerceAtLeast(1)
            val last = maxOf(hi, first + 3)
            val withFingers = notes.map { n ->
                FretNote(n.string, n.fret, n.pitch, if (n.fret == 0) 0 else (n.fret - first + 1).coerceIn(1, 4))
            }
            return GuitarPosition(first, last, rootFret, withFingers)
        }
    }
    // Never expected; still show every note, each on the lowest string that has it
    val notes = targets.map { p ->
        val s = OPEN_STRINGS.indices.last { OPEN_STRINGS[it] <= p }
        FretNote(s, p - OPEN_STRINGS[s], p, 0)
    }
    val fretted = notes.map { it.fret }.filter { it > 0 }
    val first = (fretted.minOrNull() ?: 1).coerceAtLeast(1)
    val last = maxOf(fretted.maxOrNull() ?: first, first + 3)
    return GuitarPosition(first, last, rootFret, notes)
}

/**
 * The guitar neck from the side: the six strings are horizontal lines (high e on top), the frets are
 * vertical. [current] is the sounding note in semitones from the starting note. With [showNames] the
 * circles carry note names, otherwise finger numbers.
 */
@Composable
internal fun GuitarDiagram(
    scale: Scale,
    pitchIndex: Int,
    current: Int?,
    showNames: Boolean,
    modifier: Modifier = Modifier
) {
    val measurer = rememberTextMeasurer()
    val gold = Gold
    val hit = Hit
    val faint = Track
    val ink = InkSecondary
    val pos = remember(scale, pitchIndex) { guitarPosition(scale, pitchIndex) }
    CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
        Canvas(modifier) {
            val labelW = size.width * 0.07f
            val topPad = size.height * 0.14f
            val rowH = (size.height - topPad) / 6f
            val x0 = labelW + (size.width - labelW) * 0.14f // room left of the nut for open strings
            val fretCount = pos.lastFret - pos.firstFret + 1
            val fw = (size.width - x0 - 4f) / fretCount
            fun yOf(s: Int) = topPad + (5 - s) * rowH + rowH / 2f
            fun xOf(f: Int) = if (f == 0) x0 - fw * 0.38f else x0 + (f - pos.firstFret + 0.5f) * fw
            val small = (rowH * 0.55f / (density)).coerceIn(6f, 12f)
            val tiny = TextStyle(color = ink, fontSize = small.sp)

            // Frets (vertical) and strings (horizontal)
            for (k in 0..fretCount) {
                val x = x0 + k * fw
                val nut = k == 0 && pos.firstFret == 1
                drawLine(if (nut) ink else faint, Offset(x, topPad + rowH / 2f), Offset(x, topPad + rowH * 5.5f), strokeWidth = if (nut) 5f else 2f)
            }
            for (s in 0 until 6) {
                drawLine(ink.copy(alpha = 0.8f), Offset(x0, yOf(s)), Offset(x0 + fretCount * fw, yOf(s)), strokeWidth = 1.5f + (5 - s) * 0.5f)
                val t = measurer.measure(STRING_NAMES[s], tiny)
                drawText(t, topLeft = Offset(labelW / 2f - t.size.width / 2f, yOf(s) - t.size.height / 2f))
            }
            // Fret numbers on top
            for (i in 0 until fretCount) {
                val t = measurer.measure((pos.firstFret + i).toString(), tiny)
                drawText(t, topLeft = Offset(x0 + (i + 0.5f) * fw - t.size.width / 2f, 0f))
            }

            // The way up: arrows from each note to the next one on another string
            val ascending = pos.notes.sortedBy { it.pitch }
            val r = minOf(rowH, fw) * 0.36f
            for (i in 0 until ascending.size - 1) {
                val a = ascending[i]
                val b = ascending[i + 1]
                if (a.string == b.string) continue
                val from = Offset(xOf(a.fret), yOf(a.string))
                val to = Offset(xOf(b.fret), yOf(b.string))
                drawArrow(from, to, r * 1.1f, ink)
            }

            val currentPitch = current?.let { pos.rootPitch + it }
            for (n in pos.notes) {
                val c = Offset(xOf(n.fret), yOf(n.string))
                val isRoot = n.pitch % 12 == pos.rootPitch % 12
                val label = if (showNames) noteName(4 + n.pitch) else n.finger.toString()
                drawNoteDot(c, r, isRoot, n.pitch == currentPitch, gold, hit, label, measurer, fontSp = small)
            }
        }
    }
}

private fun DrawScope.drawArrow(from: Offset, to: Offset, gap: Float, color: Color) {
    val dx = to.x - from.x
    val dy = to.y - from.y
    val len = kotlin.math.sqrt(dx * dx + dy * dy)
    if (len < gap * 2.5f) return
    val ux = dx / len
    val uy = dy / len
    val a = Offset(from.x + ux * gap, from.y + uy * gap)
    val b = Offset(to.x - ux * gap, to.y - uy * gap)
    val c = color.copy(alpha = 0.75f)
    drawLine(c, a, b, strokeWidth = 2f)
    val head = gap * 0.7f
    // Two short strokes at 150 degrees from the line's direction make the arrowhead
    val cos = 0.866f
    val sin = 0.5f
    val lx = -(ux * cos - uy * sin)
    val ly = -(ux * sin + uy * cos)
    val rx = -(ux * cos + uy * sin)
    val ry = -(-ux * sin + uy * cos)
    drawLine(c, b, Offset(b.x + lx * head, b.y + ly * head), strokeWidth = 2f)
    drawLine(c, b, Offset(b.x + rx * head, b.y + ry * head), strokeWidth = 2f)
}

// ------------------------------------------------------------------ Small card (in the game)

/**
 * The small diagram under the scale row: one instrument at a time (piano or guitar), with a small
 * button that switches between them, and enlarge / hide buttons.
 */
@Composable
internal fun ScaleDiagramCard(
    scale: Scale,
    pitchIndex: Int,
    step: Int,
    visible: Boolean,
    guitar: Boolean,
    onToggle: () -> Unit,
    onSwitchInstrument: () -> Unit,
    onEnlarge: () -> Unit,
    modifier: Modifier = Modifier
) {
    val current = if (step >= 0) scale.semitones[scale.indexAt(step)] else null
    Column(modifier.fillMaxWidth().padding(horizontal = 8.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            InstrumentSwitch(guitar, onSwitchInstrument)
            Spacer(Modifier.weight(1f))
            if (visible) {
                IconButton(onClick = onEnlarge, modifier = Modifier.size(32.dp)) {
                    Icon(Icons.Filled.OpenInFull, contentDescription = stringResource(R.string.sd_enlarge), modifier = Modifier.size(16.dp))
                }
            }
            Text(
                stringResource(if (visible) R.string.sd_hide else R.string.sd_show),
                fontSize = 12.sp,
                color = Gold,
                modifier = Modifier
                    .padding(start = 6.dp)
                    .clickableNoRipple(onToggle)
                    .padding(6.dp)
            )
        }
        if (visible) {
            if (guitar) {
                GuitarDiagram(scale, pitchIndex, current, showNames = false, modifier = Modifier.fillMaxWidth().padding(top = 2.dp).height(84.dp))
            } else {
                PianoDiagram(scale, pitchIndex, current, showNames = false, modifier = Modifier.fillMaxWidth().padding(top = 2.dp).height(72.dp))
            }
        }
    }
}

/** Small pill: the instrument shown now and a swap arrow; a tap shows the other one. */
@Composable
private fun InstrumentSwitch(guitar: Boolean, onSwitch: () -> Unit) {
    val other = stringResource(if (guitar) R.string.sd_piano else R.string.sd_guitar)
    val desc = stringResource(R.string.sd_switch_to, other)
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier
            .clip(RoundedCornerShape(50))
            .border(1.dp, Gold.copy(alpha = 0.6f), RoundedCornerShape(50))
            .clickable(onClick = onSwitch)
            .semantics { contentDescription = desc }
            .padding(horizontal = 10.dp, vertical = 4.dp)
    ) {
        Text(stringResource(if (guitar) R.string.sd_guitar else R.string.sd_piano), fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurface)
        Icon(Icons.Filled.SwapHoriz, contentDescription = null, tint = Gold, modifier = Modifier.padding(start = 4.dp).size(16.dp))
    }
}

private fun Modifier.clickableNoRipple(onClick: () -> Unit): Modifier = this.then(
    Modifier.clickable(
        interactionSource = null,
        indication = null,
        onClick = onClick
    )
)

// ------------------------------------------------------------------ Large screen (after a round, or from the card)

/**
 * The large diagram with note names (or finger numbers) and a slow play-through of the scale.
 * [audio] is null when sound is off.
 */
@Composable
internal fun ScaleDiagramDialog(
    scale: Scale,
    pitchIndex: Int,
    audio: AudioManager?,
    guitar: Boolean = false,
    onGuitarChange: (Boolean) -> Unit = {},
    baseHz: Double = PITCHES_HZ[pitchIndex.coerceIn(PITCHES_HZ.indices)],
    octave: Int? = null,
    onDismiss: () -> Unit
) {
    Dialog(onDismissRequest = onDismiss, properties = DialogProperties(usePlatformDefaultWidth = false)) {
        Surface(
            shape = RoundedCornerShape(28.dp),
            color = MaterialTheme.colorScheme.surface,
            modifier = Modifier.fillMaxWidth(0.96f)
        ) {
            var names by remember { mutableStateOf(true) }
            var playing by remember { mutableStateOf(false) }
            var litStep by remember { mutableStateOf(-1) }
            val steps = scale.semitones.size

            // The slow play-through: one note about every 0.8 s, up the scale once
            LaunchedEffect(playing) {
                if (!playing) return@LaunchedEffect
                for (i in 0 until steps) {
                    litStep = i
                    if (audio != null) {
                        audio.frequency = scale.hz(baseHz, i)
                        audio.startTone(0.4f)
                    }
                    delay(650)
                    audio?.stopTone()
                    delay(150)
                }
                litStep = -1
                playing = false
            }
            DisposableEffect(Unit) { onDispose { audio?.stopTone() } }

            Column(
                Modifier
                    .verticalScroll(rememberScrollState())
                    .padding(20.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        noteName(rootOf(pitchIndex)) + (octave?.toString() ?: "") + " " + stringResource(scale.nameRes),
                        fontSize = 22.sp,
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier.weight(1f)
                    )
                    IconButton(onClick = onDismiss) {
                        Icon(Icons.Filled.Close, contentDescription = stringResource(R.string.sd_close))
                    }
                }
                if (scale == Scale.NONE) {
                    Text(stringResource(R.string.sd_none), color = MaterialTheme.colorScheme.onSurfaceVariant)
                } else {
                    val current = if (litStep >= 0) scale.semitones[litStep.coerceIn(0, steps - 1)] else null
                    Text(stringResource(R.string.sd_root_hint), fontSize = 13.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    // One instrument at a time, the same one the small card shows
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        FilterChip(selected = !guitar, onClick = { onGuitarChange(false) }, label = { Text(stringResource(R.string.sd_piano)) })
                        FilterChip(selected = guitar, onClick = { onGuitarChange(true) }, label = { Text(stringResource(R.string.sd_guitar)) })
                    }
                    if (guitar) {
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            FilterChip(selected = names, onClick = { names = true }, label = { Text(stringResource(R.string.sd_names)) })
                            FilterChip(selected = !names, onClick = { names = false }, label = { Text(stringResource(R.string.sd_fingers)) })
                        }
                        GuitarDiagram(scale, pitchIndex, current, showNames = names, modifier = Modifier.fillMaxWidth().height(190.dp))
                        Text(stringResource(R.string.sd_guitar_hint), fontSize = 13.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    } else {
                        PianoDiagram(scale, pitchIndex, current, showNames = true, modifier = Modifier.fillMaxWidth().height(130.dp))
                    }
                    Button(onClick = { playing = !playing }, modifier = Modifier.fillMaxWidth().height(52.dp)) {
                        Icon(if (playing) Icons.Filled.Stop else Icons.Filled.PlayArrow, contentDescription = null)
                        Text(stringResource(if (playing) R.string.sd_stop else R.string.sd_play), modifier = Modifier.padding(start = 8.dp))
                    }
                }
                OutlinedButton(onClick = onDismiss, modifier = Modifier.fillMaxWidth().height(48.dp)) {
                    Text(stringResource(R.string.sd_close))
                }
            }
        }
    }
}
