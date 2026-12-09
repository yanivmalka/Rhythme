package com.example.rhythme

import androidx.compose.material.icons.filled.Repeat

import android.os.SystemClock

import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.runtime.Stable
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.border
import androidx.compose.foundation.horizontalScroll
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
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material.icons.filled.VisibilityOff
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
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
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.drawscope.clipRect
import kotlin.math.abs
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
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
// can practice the same scale on the real instrument. The starting note is violet with a ring (its
// own color, so it is never mistaken for the sounding note); the note sounding now is lit gold with
// a soft glow.

private val NOTE_NAMES = arrayOf("C", "C♯", "D", "D♯", "E", "F", "F♯", "G", "G♯", "A", "A♯", "B")

/** Semitones above C for each entry of [PITCHES_HZ] (C D E F G A B C). */
internal val PITCH_SEMITONES = intArrayOf(0, 2, 4, 5, 7, 9, 11, 12)

private val KeyWhite = Color(0xFFF3EEE3)
private val KeyBlack = Color(0xFF10141C)
private val DotInk = Color(0xFF10141C)
/** The starting note's color: apart from gold (sounding now) and teal (the other notes). */
internal val RootViolet = Color(0xFFB794FF)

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

/** Name of the note [semi] semitones above the starting note [pitchIndex] (for the notification). */
internal fun noteNameFrom(pitchIndex: Int, semi: Int): String = noteName(rootOf(pitchIndex) + semi)

/** A note above or below the octave shown, moved into it (the octave's top note stays 12). */
internal fun foldIntoOctave(semi: Int): Int = if (semi in 0..12) semi else Math.floorMod(semi, 12)

/** The notes of the figure playing now, as places in the octave shown (0..11; 12 counts as 0). */
private fun figureClasses(figure: List<Int>): Set<Int> = figure.map { Math.floorMod(it, 12) }.toSet()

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
    modifier: Modifier = Modifier,
    octaveShift: Int = 0,
    figure: List<Int> = emptyList(),
    onNoteTap: ((Int) -> Unit)? = null,
    onNoteLongPress: ((Int) -> Unit)? = null,
    onEmptyTap: (() -> Unit)? = null,
    /** The sounding key itself lights up and goes down, instead of a glowing dot. */
    litKey: Boolean = false
) {
    val measurer = rememberTextMeasurer()
    val gold = Gold
    val hit = Hit
    val inFigure = figureClasses(figure)
    val tapScale by rememberUpdatedState(scale)
    val tapPitch by rememberUpdatedState(pitchIndex)
    val tapMod = noteGestures(onNoteTap, onNoteLongPress, onEmptyTap,
        indexAt = { p, w, h -> pianoKeyAt(tapPitch, p, w, h)?.let { scaleIndexOf(tapScale, it - rootOf(tapPitch)) } },
        offsetAt = { p, w, h -> pianoKeyAt(tapPitch, p, w, h)?.let { it - rootOf(tapPitch) } })
    CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
        Canvas(modifier.then(tapMod)) {
            val root = rootOf(pitchIndex)
            val lay = PianoLayout(pitchIndex, size.width)
            val keyW = lay.keyW
            val h = size.height
            val blackH = h * 0.6f
            val inScale = scale.semitones.map { root + it }.toSet()
            val currentAbs = current?.let { root + foldIntoOctave(it) }
            // Lit key: the sounding key itself lights up and goes down, as if pressed
            val pressDrop = if (litKey) h * 0.025f else 0f

            clipRect { // the half keys at both ends are cut by the edges
                // White keys first, then the black ones on top. The half keys outside the octave
                // are dimmer: they only show where the octave sits on the keyboard.
                val centers = HashMap<Int, Offset>()
                for (s in lay.keys) {
                    if (isBlackKey(s)) continue
                    val x = lay.left(s)
                    val lit = litKey && s == currentAbs
                    val outside = s < lay.lo || s > lay.hi
                    val drop = if (lit) pressDrop else 0f
                    drawRoundRect(
                        color = when {
                            lit -> lerp(KeyWhite, gold, 0.65f)
                            outside -> KeyWhite.copy(alpha = 0.45f)
                            else -> KeyWhite
                        },
                        topLeft = Offset(x + 1f, drop),
                        size = Size(keyW - 2f, h - drop),
                        cornerRadius = androidx.compose.ui.geometry.CornerRadius(4f, 4f)
                    )
                    if (lit) drawRect(
                        Brush.verticalGradient(listOf(Color.Black.copy(alpha = 0.35f), Color.Transparent), startY = drop, endY = drop + h * 0.12f),
                        topLeft = Offset(x + 1f, drop), size = Size(keyW - 2f, h * 0.12f)
                    )
                    centers[s] = Offset(x + keyW / 2, h * 0.8f + drop)
                }
                for (s in lay.keys) {
                    if (!isBlackKey(s)) continue
                    val cx = lay.center(s)
                    val lit = litKey && s == currentAbs
                    val outside = s < lay.lo || s > lay.hi
                    val drop = if (lit) pressDrop else 0f
                    drawRoundRect(
                        color = when {
                            lit -> lerp(KeyBlack, gold, 0.75f)
                            outside -> KeyBlack.copy(alpha = 0.7f)
                            else -> KeyBlack
                        },
                        topLeft = Offset(cx - keyW * 0.3f, drop),
                        size = Size(keyW * 0.6f, blackH - drop),
                        cornerRadius = androidx.compose.ui.geometry.CornerRadius(3f, 3f)
                    )
                    centers[s] = Offset(cx, blackH * 0.72f + drop)
                }
                // The dots fit inside their key, ring and glow included: a white key's dot within its
                // width, a black key's within the black key
                for (s in lay.lo..lay.hi) {
                    if (s !in inScale) continue
                    val c = centers[s] ?: continue
                    val black = isBlackKey(s)
                    val r = if (black) keyW * 0.19f else keyW * 0.28f
                    val room = if (black) keyW * 0.3f else keyW * 0.5f
                    val label = if (showNames) noteName(s) + (4 + octaveShift + Math.floorDiv(s, 12)) else null
                    val sounding = s == currentAbs
                    drawNoteDot(c, r, s % 12 == root % 12, sounding && !litKey, gold, hit, label, measurer,
                        fontSp = (r * 0.95f / density).coerceIn(6f, 13f), inFigure = Math.floorMod(s - root, 12) in inFigure, room = room)
                }
            }
        }
    }
}

/** The index in [Scale.semitones] of the note [offset] semitones above the starting note, or null. */
private fun scaleIndexOf(scale: Scale, offset: Int): Int? = scale.semitones.indexOf(offset).takeIf { it >= 0 }

/**
 * The diagrams' touch: a tap on a note of the scale gives its index ([onTap]); a long press on any
 * note, key, fret or line gives how many semitones it is from the starting note ([onLongPress]),
 * with a little buzz so the finger knows it took. [indexAt] / [offsetAt] find them from the point
 * and the diagram's size.
 */
@Composable
private fun noteGestures(
    onTap: ((Int) -> Unit)?,
    onLongPress: ((Int) -> Unit)?,
    onEmpty: (() -> Unit)?,
    indexAt: (Offset, Float, Float) -> Int?,
    offsetAt: (Offset, Float, Float) -> Int?
): Modifier {
    if (onTap == null && onLongPress == null && onEmpty == null) return Modifier
    val empty by rememberUpdatedState(onEmpty)
    val tap by rememberUpdatedState(onTap)
    val long by rememberUpdatedState(onLongPress)
    val index by rememberUpdatedState(indexAt)
    val offset by rememberUpdatedState(offsetAt)
    val haptic = LocalHapticFeedback.current
    return Modifier.pointerInput(Unit) {
        detectTapGestures(
            // On a note: that note; anywhere else on the diagram: [onEmpty] (the enlarged diagram)
            onTap = { p ->
                val i = index(p, size.width.toFloat(), size.height.toFloat())
                val t = tap
                if (i != null && t != null) t(i) else empty?.invoke()
            },
            onLongPress = { p ->
                val l = long ?: return@detectTapGestures
                offset(p, size.width.toFloat(), size.height.toFloat())?.let {
                    haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                    l(it)
                }
            }
        )
    }
}

/**
 * The piano's keys: the octave from the starting note ([lo]..[hi], widened to a white key at each
 * end), and half a white key more on each side, so the black keys at the octave's edges always show
 * whole and the eye finds its place on the keyboard.
 */
private class PianoLayout(pitchIndex: Int, width: Float) {
    val lo: Int
    val hi: Int
    val keys: IntRange
    private val firstWhite: Int
    val keyW: Float
    init {
        val root = rootOf(pitchIndex)
        var l = root
        if (isBlackKey(l)) l -= 1
        var h = root + 12
        if (isBlackKey(h)) h += 1
        lo = l; hi = h
        var a = l - 1
        while (isBlackKey(a)) a--
        var b = h + 1
        while (isBlackKey(b)) b++
        keys = a..b
        firstWhite = a
        val whites = (l..h).count { !isBlackKey(it) }
        keyW = width / (whites + 1) // the octave's white keys and two halves
    }
    /** Index of white key [s] counted from the left half key (which is 0). */
    private fun whiteIndex(s: Int) = (firstWhite until s).count { !isBlackKey(it) }
    fun left(s: Int): Float = (whiteIndex(s) - 0.5f) * keyW
    /** A white key's middle, or for a black key the line between its two white neighbors. */
    fun center(s: Int): Float = if (isBlackKey(s)) left(s + 1) else left(s) + keyW / 2

    fun keyAt(p: Offset, height: Float): Int? {
        if (p.y <= height * 0.6f) {
            for (s in keys) if (isBlackKey(s) && abs(p.x - center(s)) <= keyW * 0.3f) return s
        }
        for (s in keys) if (!isBlackKey(s) && p.x >= left(s) && p.x < left(s) + keyW) return s
        return null
    }
}

/** The key (in semitones, as [PianoDiagram] counts them) under [p]. */
private fun pianoKeyAt(pitchIndex: Int, p: Offset, width: Float, height: Float): Int? =
    if (width <= 0f) null else PianoLayout(pitchIndex, width).keyAt(p, height)

/**
 * Plays the scale slowly by itself, from any of its notes: up to the top, then (when it started
 * above the first note) back down to the first, so it always ends at home. [litStep] is the note
 * sounding now, -1 when silent.
 */
@Stable
internal class ScalePreview {
    var litStep by mutableIntStateOf(-1)
        internal set
    var playing by mutableStateOf(false)
        internal set
    internal var from by mutableIntStateOf(0)
    internal var run by mutableIntStateOf(0)

    /** Starts (or starts again) from the [index]-th note of the scale. */
    fun play(index: Int = 0) { from = index; playing = true; run++ }
    fun stop() { playing = false }
}

/**
 * A [ScalePreview] that plays through [audio] (null: lights the notes, silent); [enabled] false stops it.
 * [upAndDown]: up to the top and back down to the first note (the enlarged diagram); [repeat]: again
 * and again, until stopped or for [maxMs] at most (the "stop by itself" time).
 */
@Composable
internal fun rememberScalePreview(
    scale: Scale,
    baseHz: Double,
    audio: AudioManager?,
    enabled: Boolean,
    upAndDown: Boolean = false,
    repeat: Boolean = false,
    maxMs: Long = 0L
): ScalePreview {
    val preview = remember { ScalePreview() }
    val again by rememberUpdatedState(repeat) // switched on or off while it plays: from the next round
    LaunchedEffect(preview.run, preview.playing, enabled, scale, baseHz) {
        if (!preview.playing || !enabled || scale.semitones.isEmpty()) { preview.playing = false; preview.litStep = -1; return@LaunchedEffect }
        val myRun = preview.run // a newer tap starts its own run: this one's ending must not stop it
        val top = scale.semitones.size - 1
        val start = preview.from.coerceIn(0, top)
        val began = SystemClock.uptimeMillis()
        // The first round from the tapped note up, then down; the next rounds up from the bottom
        var order = (start..top).toList() + if (start > 0 || upAndDown) (top - 1 downTo 0).toList() else emptyList()
        try {
            while (true) {
                for (i in order) {
                    preview.litStep = i
                    if (audio != null) {
                        audio.frequency = scale.hz(baseHz, i)
                        audio.startTone(0.4f)
                    }
                    delay(650)
                    audio?.stopTone()
                    delay(150)
                }
                if (!again || top == 0) break
                if (maxMs > 0 && SystemClock.uptimeMillis() - began >= maxMs) break
                order = (1..top).toList() + (top - 1 downTo 0).toList() // the bottom note already sounded
            }
        } finally {
            if (preview.run == myRun) {
                audio?.stopTone()
                preview.litStep = -1
                preview.playing = false
            }
        }
    }
    return preview
}

/**
 * One note: a teal dot; the starting note a violet dot inside a violet ring; the sounding note gold
 * with a glow (the starting note while it sounds: gold inside its violet ring).
 */
private fun DrawScope.drawNoteDot(
    c: Offset,
    r: Float,
    isRoot: Boolean,
    isCurrent: Boolean,
    gold: Color,
    hit: Color,
    label: String?,
    measurer: TextMeasurer,
    fontSp: Float = r * 0.9f / (density / 1f) * 1.2f,
    inFigure: Boolean = false,
    /** How far from the center the dot may reach, glow and rings included (a piano key's half width). */
    room: Float = Float.MAX_VALUE
) {
    if (isCurrent) drawCircle(gold.copy(alpha = 0.35f), radius = minOf(r * 1.9f, room), center = c)
    // A note of the figure playing now (arpeggio, inversion …): a gold ring, so the whole shape shows
    if (inFigure && !isCurrent) drawCircle(gold, radius = minOf(r * 1.3f, room * 0.92f), center = c, style = Stroke(width = (r * 0.22f).coerceAtLeast(2f)))
    drawCircle(if (isCurrent) gold else if (isRoot) RootViolet else hit, radius = r, center = c)
    if (isRoot) drawCircle(RootViolet, radius = minOf(r * 1.5f, room * 0.9f), center = c, style = Stroke(width = (r * 0.2f).coerceAtLeast(1.8f)))
    if (label != null) {
        val layout = measurer.measure(label, TextStyle(color = DotInk, fontSize = fontSp.coerceIn(7f, 16f).sp, fontWeight = FontWeight.Bold))
        drawText(layout, topLeft = Offset(c.x - layout.size.width / 2f, c.y - layout.size.height / 2f))
    }
}

// ------------------------------------------------------------------ Guitar

private val OPEN_STRINGS = intArrayOf(0, 5, 10, 15, 19, 24) // pitch of each open string above the low E
private val STRING_NAMES = arrayOf("E", "A", "D", "G", "B", "e")

private class FretNote(val string: Int, val fret: Int, val pitch: Int, val finger: Int)

/**
 * [firstFret]..[lastFret] are the frets drawn (open strings sit left of the nut when firstFret is 1).
 * [octaveMoved]: +1 / -1 when the chosen octave is out of the guitar's reach and the position shown
 * is an octave higher / lower.
 */
private class GuitarPosition(val firstFret: Int, val lastFret: Int, val rootPitch: Int, val notes: List<FretNote>, val octaveMoved: Int = 0)

/** Highest fret the diagram uses. */
private const val MAX_FRET = 20

/**
 * One hand position that holds every note of the scale, from the starting note in the chosen
 * octave up one octave. Guitar music is written an octave above how it sounds, so written C4 is the
 * 8th fret of the low E string (or the 3rd of the A string). It tries a 4-fret window first (one
 * finger per fret), then 5 and 6 frets (a stretch), each time the lowest one on the neck that
 * holds the whole octave: a higher octave moves the hand up the neck. Each note goes on the lowest
 * string that reaches it inside the window, so the way up moves across the strings. An octave the
 * guitar can't play in one position moves one octave toward it.
 */
private fun guitarPosition(scale: Scale, pitchIndex: Int, octaveShift: Int): GuitarPosition {
    var root = PITCH_SEMITONES[pitchIndex.coerceIn(PITCH_SEMITONES.indices)] + 12 * octaveShift + 8 // above the low E (written E3)
    var moved = 0
    while (root < 0) { root += 12; moved++ }

    fun place(targets: List<Int>, lo: Int, hi: Int): List<FretNote>? {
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

    fun search(r: Int): GuitarPosition? {
        val targets = scale.semitones.map { r + it }.distinct().sorted()
        for (width in 4..6) {
            for (lo in 0..(MAX_FRET - width + 1)) {
                val hi = lo + width - 1
                val notes = place(targets, lo, hi) ?: continue
                val first = lo.coerceAtLeast(1)
                val last = maxOf(hi, first + 3)
                val withFingers = notes.map { n ->
                    FretNote(n.string, n.fret, n.pitch, if (n.fret == 0) 0 else (n.fret - first + 1).coerceIn(1, 4))
                }
                return GuitarPosition(first, last, r, withFingers, moved)
            }
        }
        return null
    }

    var found = search(root)
    while (found == null && root >= 12) { // too high for one position: an octave down
        root -= 12
        moved--
        found = search(root)
    }
    found?.let { return GuitarPosition(it.firstFret, it.lastFret, it.rootPitch, it.notes, moved) }
    // Never expected; still show every note, each on the lowest string that has it
    val notes = scale.semitones.map { root + it }.map { p ->
        val s = OPEN_STRINGS.indices.last { OPEN_STRINGS[it] <= p }
        FretNote(s, p - OPEN_STRINGS[s], p, 0)
    }
    val fretted = notes.map { it.fret }.filter { it > 0 }
    val first = (fretted.minOrNull() ?: 1).coerceAtLeast(1)
    val last = maxOf(fretted.maxOrNull() ?: first, first + 3)
    return GuitarPosition(first, last, root, notes, moved)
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
    modifier: Modifier = Modifier,
    octaveShift: Int = 0,
    figure: List<Int> = emptyList(),
    onNoteTap: ((Int) -> Unit)? = null,
    onNoteLongPress: ((Int) -> Unit)? = null,
    onEmptyTap: (() -> Unit)? = null
) {
    val measurer = rememberTextMeasurer()
    val gold = Gold
    val hit = Hit
    val inFigure = figureClasses(figure)
    val faint = Track
    val ink = InkSecondary
    val pos = remember(scale, pitchIndex, octaveShift) { guitarPosition(scale, pitchIndex, octaveShift) }
    val tapScale by rememberUpdatedState(scale)
    val tapPos by rememberUpdatedState(pos)
    // A tap: the note of the scale nearest the finger (on its dot); a long press: any string and fret
    val tapMod = noteGestures(onNoteTap, onNoteLongPress, onEmptyTap,
        indexAt = { p, w, h ->
            val g = GuitarGeometry(tapPos, w, h)
            val r = minOf(g.rowH, g.fw) * 0.75f
            tapPos.notes.minByOrNull { n -> (Offset(g.xOf(n.fret), g.yOf(n.string)) - p).getDistance() }
                ?.takeIf { n -> (Offset(g.xOf(n.fret), g.yOf(n.string)) - p).getDistance() <= r }
                ?.let { n -> scaleIndexOf(tapScale, n.pitch - tapPos.rootPitch) }
        },
        offsetAt = { p, w, h ->
            val g = GuitarGeometry(tapPos, w, h)
            val string = (5 - ((p.y - g.topPad) / g.rowH).toInt()).coerceIn(0, 5)
            val fret = if (p.x < g.x0) 0 else (tapPos.firstFret + ((p.x - g.x0) / g.fw).toInt()).coerceAtMost(tapPos.lastFret)
            OPEN_STRINGS[string] + fret - tapPos.rootPitch
        })
    CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
        Canvas(modifier.then(tapMod)) {
            val geo = GuitarGeometry(pos, size.width, size.height)
            val labelW = geo.labelW
            val topPad = geo.topPad
            val rowH = geo.rowH
            val x0 = geo.x0
            val fretCount = geo.fretCount
            val fw = geo.fw
            fun yOf(s: Int) = geo.yOf(s)
            fun xOf(f: Int) = geo.xOf(f)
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
            // The inlay dots of a real neck (3, 5, 7, 9, a double one at 12, then 15, 17 …), between
            // the strings, so the position is found on the guitar at a glance
            for (i in 0 until fretCount) {
                val f = pos.firstFret + i
                val fx = x0 + (i + 0.5f) * fw
                val dotR = minOf(rowH, fw) * 0.13f
                val inlay = faint.copy(alpha = 0.5f)
                when (f % 12) {
                    3, 5, 7, 9 -> if (f > 0) drawCircle(inlay, dotR, Offset(fx, (yOf(2) + yOf(3)) / 2f))
                    0 -> if (f > 0) {
                        drawCircle(inlay, dotR, Offset(fx, (yOf(1) + yOf(2)) / 2f))
                        drawCircle(inlay, dotR, Offset(fx, (yOf(3) + yOf(4)) / 2f))
                    }
                }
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

            val currentPitch = current?.let { pos.rootPitch + foldIntoOctave(it) }
            for (n in pos.notes) {
                val c = Offset(xOf(n.fret), yOf(n.string))
                val isRoot = n.pitch % 12 == pos.rootPitch % 12
                val label = if (showNames) noteName(4 + n.pitch) else n.finger.toString()
                drawNoteDot(c, r, isRoot, n.pitch == currentPitch, gold, hit, label, measurer, fontSp = small, inFigure = Math.floorMod(n.pitch - pos.rootPitch, 12) in inFigure)
            }
        }
    }
}

/** "W" for a whole step, "H" for a half step (and their sums for the wider gaps of some scales). */
private fun stepName(semis: Int): String = when (semis) {
    1 -> "H"
    2 -> "W"
    3 -> "W+H"
    4 -> "W+W"
    else -> semis.toString()
}

/**
 * The scale's pattern of whole and half steps (W W H W W W H for major), between its note names.
 * Half steps stand out in gold; the note sounding now ([current], semitones from the root) is lit.
 */
@Composable
internal fun StepPattern(scale: Scale, pitchIndex: Int, current: Int?, modifier: Modifier = Modifier) {
    if (scale.semitones.size < 2) return
    val root = rootOf(pitchIndex)
    val now = current?.let { foldIntoOctave(it) }
    CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) { // music reads left to right
        Column(modifier, verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Row(
                Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(3.dp)
            ) {
                scale.semitones.forEachIndexed { i, semi ->
                    val lit = now != null && (now == semi || (semi == 12 && now == 0) || (semi == 0 && now == 12))
                    Text(
                        noteName(root + semi),
                        fontSize = 15.sp,
                        fontWeight = FontWeight.Bold,
                        color = if (lit) DotInk else MaterialTheme.colorScheme.onSurface,
                        modifier = Modifier
                            .clip(RoundedCornerShape(8.dp))
                            .background(if (lit) Gold else if (semi % 12 == 0) RootViolet.copy(alpha = 0.25f) else Color.Transparent)
                            .padding(horizontal = 5.dp, vertical = 2.dp)
                    )
                    if (i < scale.semitones.size - 1) {
                        val gap = scale.semitones[i + 1] - semi
                        Text(
                            stepName(gap),
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Bold,
                            color = if (gap == 1) Gold else InkSecondary,
                            modifier = Modifier
                                .border(1.dp, (if (gap == 1) Gold else InkSecondary).copy(alpha = 0.6f), RoundedCornerShape(10.dp))
                                .padding(horizontal = 5.dp, vertical = 1.dp)
                        )
                    }
                }
            }
        }
    }
    Text(stringResource(R.string.sd_steps_legend), fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
}

/** Where the guitar diagram puts its strings and frets, for drawing and for the finger. */
private class GuitarGeometry(val pos: GuitarPosition, width: Float, height: Float) {
    val labelW = width * 0.07f
    val topPad = height * 0.14f
    val rowH = (height - topPad) / 6f
    val x0 = labelW + (width - labelW) * 0.14f // room left of the nut for open strings
    val fretCount = pos.lastFret - pos.firstFret + 1
    val fw = (width - x0 - 4f) / fretCount
    fun yOf(s: Int) = topPad + (5 - s) * rowH + rowH / 2f
    fun xOf(f: Int) = if (f == 0) x0 - fw * 0.38f else x0 + (f - pos.firstFret + 0.5f) * fw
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
 * The small diagram under the chips row: one instrument at a time (piano or guitar). A handle
 * under it drags it taller or shorter ([sizeScale], 1 = the usual height); made big enough it
 * shows the note names too.
 */
@Composable
internal fun ScaleDiagramCard(
    scale: Scale,
    pitchIndex: Int,
    octaveShift: Int,
    note: LiveNote?,
    guitar: Boolean,
    modifier: Modifier = Modifier,
    staff: Boolean = false,
    sizeScale: Float = 1f,
    onResize: ((Float) -> Unit)? = null,
    audio: AudioManager? = null,
    baseHz: Double = PITCHES_HZ[pitchIndex.coerceIn(PITCHES_HZ.indices)],
    live: Boolean = false,
    onLiveNoteTap: ((Int) -> Unit)? = null,
    onPickRoot: ((Int) -> Boolean)? = null,
    litKey: Boolean = false,
    /** A tap on the diagram off its notes: the enlarged diagram. */
    onEnlarge: (() -> Unit)? = null
) {
    // A key tapped on the piano: while the practice plays, the practice goes on from that note;
    // stopped, the scale plays slowly from it
    val preview = rememberScalePreview(scale, baseHz, audio, enabled = !live)
    val onTap: (Int) -> Unit = { i -> if (live) onLiveNoteTap?.invoke(i) else preview.play(i) }
    // A long press: that note becomes the starting note, and the scale plays from it
    val onLong: ((Int) -> Unit)? = onPickRoot?.let { pick -> { off: Int -> if (pick(off) && !live) preview.play(0) } }
    val previewing = !live && preview.litStep >= 0
    val current = if (previewing) scale.semitones[preview.litStep.coerceIn(scale.semitones.indices)] else note?.semi
    val figure = if (previewing) emptyList() else note?.figure ?: emptyList()
    val names = sizeScale >= 1.8f
    Column(modifier.fillMaxWidth().padding(horizontal = 8.dp)) {
        Box(Modifier.fillMaxWidth()) {
            if (staff) { // an instrument with no picture of its own: the notes on a staff
                StaffDiagram(scale, pitchIndex, current, showNames = names, octaveShift = octaveShift, figure = figure, rhythm = if (live && !previewing) note?.rhythm else null, modifier = Modifier.fillMaxWidth().padding(top = 4.dp).height(84.dp * sizeScale), onNoteTap = onTap, onNoteLongPress = onLong, onEmptyTap = onEnlarge)
            } else if (guitar) {
                GuitarDiagram(scale, pitchIndex, current, showNames = names, octaveShift = octaveShift, figure = figure, modifier = Modifier.fillMaxWidth().padding(top = 4.dp).height(84.dp * sizeScale), onNoteTap = onTap, onNoteLongPress = onLong, onEmptyTap = onEnlarge)
            } else {
                PianoDiagram(scale, pitchIndex, current, showNames = names, octaveShift = octaveShift, figure = figure, modifier = Modifier.fillMaxWidth().padding(top = 4.dp).height(72.dp * sizeScale), onNoteTap = onTap, onNoteLongPress = onLong, onEmptyTap = onEnlarge, litKey = litKey)
            }
            // The technique heard now, so a player at a real instrument can copy it
            if (!previewing) note?.technique?.let { TechniqueTag(it, Modifier.align(Alignment.TopEnd)) }
        }
        if (onResize != null) {
            // The handle: drag down for a bigger diagram, up for a smaller one
            val latest by rememberUpdatedState(sizeScale)
            val desc = stringResource(R.string.sd_resize)
            Box(
                Modifier
                    .fillMaxWidth()
                    .height(18.dp)
                    .pointerInput(Unit) {
                        val base = 80.dp.toPx()
                        var value = latest
                        detectVerticalDragGestures(onDragStart = { value = latest }) { change, dy ->
                            change.consume()
                            value = (value + dy / base).coerceIn(MIN_DIAGRAM_SCALE, MAX_DIAGRAM_SCALE)
                            onResize(value)
                        }
                    }
                    .semantics { contentDescription = desc },
                contentAlignment = Alignment.Center
            ) {
                Box(
                    Modifier
                        .size(width = 40.dp, height = 4.dp)
                        .clip(RoundedCornerShape(50))
                        .background(Gold.copy(alpha = 0.5f))
                )
            }
        }
    }
}

internal const val MIN_DIAGRAM_SCALE = 0.7f
internal const val MAX_DIAGRAM_SCALE = 2.6f

/** The name of the technique playing now, in a small gold tag. */
@Composable
internal fun TechniqueTag(t: Technique, modifier: Modifier = Modifier) {
    Text(
        stringResource(t.nameRes),
        fontSize = 12.sp,
        fontWeight = FontWeight.Bold,
        color = DotInk,
        modifier = modifier
            .clip(RoundedCornerShape(10.dp))
            .background(Gold)
            .padding(horizontal = 8.dp, vertical = 2.dp)
    )
}

/**
 * The diagram's own buttons, at the end of the chips row (to save a row): piano/guitar, enlarge,
 * and hide/show.
 */
@Composable
internal fun DiagramButtons(
    visible: Boolean,
    instrument: Instrument,
    onToggle: () -> Unit,
    onSwitchInstrument: () -> Unit,
    onEnlarge: () -> Unit
) {
    Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(start = 8.dp)) {
        if (visible) InstrumentSwitch(instrument, onSwitchInstrument)
        IconButton(onClick = withTap(onEnlarge), modifier = Modifier.size(34.dp)) {
            Icon(Icons.Filled.OpenInFull, contentDescription = stringResource(R.string.sd_enlarge), tint = Gold, modifier = Modifier.size(18.dp))
        }
        IconButton(onClick = withTap(onToggle), modifier = Modifier.size(34.dp)) {
            Icon(
                if (visible) Icons.Filled.VisibilityOff else Icons.Filled.Visibility,
                contentDescription = stringResource(if (visible) R.string.sd_hide else R.string.sd_show),
                tint = Gold,
                modifier = Modifier.size(18.dp)
            )
        }
    }
}

/**
 * Small pill: the instrument playing now and a swap arrow; each tap moves on to the next
 * instrument, all of them in turn. Piano and guitar also show on the diagram; the others keep the
 * last diagram until they get one of their own.
 */
@Composable
private fun InstrumentSwitch(instrument: Instrument, onSwitch: () -> Unit) {
    val all = Instrument.entries
    val next = all[(all.indexOf(instrument) + 1) % all.size]
    val desc = stringResource(R.string.sd_switch_to, stringResource(next.nameRes))
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier
            .clip(RoundedCornerShape(50))
            .border(1.dp, Gold.copy(alpha = 0.6f), RoundedCornerShape(50))
            .clickable(onClick = withTap(onSwitch))
            .semantics { contentDescription = desc }
            .padding(horizontal = 8.dp, vertical = 4.dp)
    ) {
        Text(stringResource(instrument.nameRes), fontSize = 12.sp, maxLines = 1, color = MaterialTheme.colorScheme.onSurface)
        Icon(Icons.Filled.SwapHoriz, contentDescription = null, tint = Gold, modifier = Modifier.padding(start = 4.dp).size(16.dp))
    }
}

// ------------------------------------------------------------------ Large screen (after a round, or from the card)

/**
 * The large diagram with note names (or finger numbers). Stopped, it can play the scale slowly
 * itself. While the practice plays ([liveStep] not null) it plays nothing of its own: it shows what
 * the practice is playing, bigger, over the other controls. [audio] is null when sound is off.
 */
@Composable
internal fun ScaleDiagramDialog(
    scale: Scale,
    pitchIndex: Int,
    audio: AudioManager?,
    guitar: Boolean = false,
    onGuitarChange: (Boolean) -> Unit = {},
    staff: Boolean = false,
    baseHz: Double = PITCHES_HZ[pitchIndex.coerceIn(PITCHES_HZ.indices)],
    octave: Int? = null,
    octaveShift: Int = 0,
    live: Boolean = false,
    liveNote: LiveNote? = null,
    onLiveNoteTap: ((Int) -> Unit)? = null,
    onPickRoot: ((Int) -> Boolean)? = null,
    litKey: Boolean = false,
    onLitKeyChange: ((Boolean) -> Unit)? = null,
    /** The slow play-through goes up and down again and again (until stopped, or [maxSec]). */
    repeat: Boolean = false,
    onRepeatChange: (Boolean) -> Unit = {},
    maxSec: Int = 0,
    onDismiss: () -> Unit
) {
    Dialog(onDismissRequest = onDismiss, properties = DialogProperties(usePlatformDefaultWidth = false)) {
        Surface(
            shape = RoundedCornerShape(28.dp),
            color = MaterialTheme.colorScheme.surface,
            modifier = Modifier.fillMaxWidth(0.96f)
        ) {
            var names by remember { mutableStateOf(true) }
            // The slow play-through, about one note every 0.8 s, from the first note or from a
            // tapped key (only when the practice isn't playing: never two rhythms over the same
            // scale; while it plays, a tapped key moves the practice itself to that note)
            val preview = rememberScalePreview(scale, baseHz, audio, enabled = !live, upAndDown = true, repeat = repeat, maxMs = maxSec * 1000L)
            val playing = preview.playing
            val litStep = preview.litStep
            val steps = scale.semitones.size
            val onTap: (Int) -> Unit = { i -> if (live) onLiveNoteTap?.invoke(i) else preview.play(i) }
            val onLong: ((Int) -> Unit)? = onPickRoot?.let { pick -> { off: Int -> if (pick(off) && !live) preview.play(0) } }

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
                    IconButton(onClick = withTap(onDismiss)) {
                        Icon(Icons.Filled.Close, contentDescription = stringResource(R.string.sd_close))
                    }
                }
                if (scale == Scale.NONE) {
                    Text(stringResource(R.string.sd_none), color = MaterialTheme.colorScheme.onSurfaceVariant)
                } else {
                    val current = when {
                        live -> liveNote?.semi
                        litStep >= 0 -> scale.semitones[litStep.coerceIn(0, steps - 1)]
                        else -> null
                    }
                    Text(
                        stringResource(if (live) R.string.sd_live_hint else R.string.sd_root_hint),
                        fontSize = 13.sp,
                        color = if (live) Gold else MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    val figure = if (live) liveNote?.figure ?: emptyList() else emptyList()
                    // One picture at a time, the same one the small card shows; the technique playing
                    // now sits at the end of this row, so it never pushes the diagram down
                    var onStaff by remember(staff) { mutableStateOf(staff) }
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
                        FilterChip(selected = !guitar && !onStaff, onClick = withTap { onStaff = false; onGuitarChange(false) }, label = { Text(stringResource(R.string.sd_piano)) })
                        FilterChip(selected = guitar && !onStaff, onClick = withTap { onStaff = false; onGuitarChange(true) }, label = { Text(stringResource(R.string.sd_guitar)) })
                        FilterChip(selected = onStaff, onClick = withTap { onStaff = true }, label = { Text(stringResource(R.string.sd_staff)) })
                        Spacer(Modifier.weight(1f))
                        if (live) liveNote?.technique?.let { TechniqueTag(it) }
                    }
                    if (onStaff) {
                        StaffDiagram(scale, pitchIndex, current, showNames = true, octaveShift = octaveShift, figure = figure, rhythm = if (live) liveNote?.rhythm else null, modifier = Modifier.fillMaxWidth().height(if (live) 200.dp else 170.dp), onNoteTap = onTap, onNoteLongPress = onLong)
                    } else if (guitar) {
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            FilterChip(selected = names, onClick = withTap { names = true }, label = { Text(stringResource(R.string.sd_names)) })
                            FilterChip(selected = !names, onClick = withTap { names = false }, label = { Text(stringResource(R.string.sd_fingers)) })
                        }
                        GuitarDiagram(scale, pitchIndex, current, showNames = names, octaveShift = octaveShift, figure = figure, modifier = Modifier.fillMaxWidth().height(if (live) 230.dp else 190.dp), onNoteTap = onTap, onNoteLongPress = onLong)
                        val moved = remember(scale, pitchIndex, octaveShift) { guitarPosition(scale, pitchIndex, octaveShift).octaveMoved }
                        if (moved != 0) {
                            Text(
                                stringResource(if (moved > 0) R.string.sd_guitar_higher else R.string.sd_guitar_lower),
                                fontSize = 13.sp,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Text(stringResource(R.string.sd_guitar_hint), fontSize = 13.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    } else {
                        // How the sounding key shows: a glowing dot, or the key itself lit and pressed
                        if (onLitKeyChange != null) {
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                FilterChip(selected = !litKey, onClick = withTap { onLitKeyChange(false) }, label = { Text(stringResource(R.string.sd_lit_dot)) })
                                FilterChip(selected = litKey, onClick = withTap { onLitKeyChange(true) }, label = { Text(stringResource(R.string.sd_lit_key)) })
                            }
                        }
                        PianoDiagram(scale, pitchIndex, current, showNames = true, octaveShift = octaveShift, figure = figure, modifier = Modifier.fillMaxWidth().height(if (live) 170.dp else 130.dp), onNoteTap = onTap, onNoteLongPress = onLong, litKey = litKey)
                    }
                    // Whole and half steps: the scale's pattern, the same in every key
                    StepPattern(scale, pitchIndex, current, Modifier.fillMaxWidth())
                    if (!live) {
                        // Up and down; with "repeat", again and again until stopped (or the stop-by-itself time)
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            Button(onClick = withTap { if (playing) preview.stop() else preview.play(0) }, modifier = Modifier.weight(1f).height(52.dp)) {
                                Icon(if (playing) Icons.Filled.Stop else Icons.Filled.PlayArrow, contentDescription = null)
                                Text(stringResource(if (playing) R.string.sd_stop else R.string.sd_play_updown), modifier = Modifier.padding(start = 8.dp))
                            }
                            FilterChip(
                                selected = repeat,
                                onClick = withTap { onRepeatChange(!repeat) },
                                label = { Text(stringResource(R.string.sd_repeat)) },
                                leadingIcon = { Icon(Icons.Filled.Repeat, contentDescription = null, modifier = Modifier.size(18.dp)) }
                            )
                        }
                        if (repeat && maxSec > 0) {
                            Text(stringResource(R.string.sd_repeat_hint, formatSeconds(maxSec)), fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                    }
                }
                OutlinedButton(onClick = withTap(onDismiss), modifier = Modifier.fillMaxWidth().height(48.dp)) {
                    Text(stringResource(R.string.sd_close))
                }
            }
        }
    }
}
