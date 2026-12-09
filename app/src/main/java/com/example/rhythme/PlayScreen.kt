package com.example.rhythme

import android.content.SharedPreferences
import android.os.SystemClock
import com.example.rhythme.ui.theme.Ink
import com.example.rhythme.ui.theme.Palette
import androidx.annotation.StringRes
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearOutSlowInEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.ColumnScope
import com.example.rhythme.ui.theme.Miss
import androidx.compose.material.icons.filled.MicOff
import androidx.compose.material.icons.filled.Mic
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.core.content.ContextCompat
import android.os.Build
import android.content.pm.PackageManager
import android.Manifest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.compose.ui.platform.LocalContext
import androidx.compose.material.icons.filled.LockOpen
import androidx.compose.material.icons.filled.SwapVert
import androidx.compose.material.icons.filled.Gesture
import androidx.compose.material.icons.filled.Lock
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.layout.requiredSize
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.wrapContentWidth
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.runtime.snapshotFlow
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.ArrowDropDown
import androidx.compose.material.icons.filled.FastForward
import androidx.compose.material.icons.filled.FastRewind
import androidx.compose.material.icons.filled.Lightbulb
import androidx.compose.material.icons.automirrored.filled.DirectionsRun
import androidx.compose.material.icons.filled.Menu
import androidx.compose.material.icons.filled.MusicNote
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Remove
import androidx.compose.material.icons.filled.Shuffle
import androidx.compose.material.icons.filled.School
import androidx.compose.material.icons.filled.Stop
import androidx.compose.material.icons.filled.TouchApp
import androidx.compose.material.icons.filled.UnfoldMore
import androidx.compose.ui.text.drawText
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material.icons.filled.VolumeMute
import androidx.compose.material.icons.filled.VolumeOff
import androidx.compose.material3.Checkbox
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.FilledIconButton
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.FilterChip
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Slider
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameMillis
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.lerp
import com.example.rhythme.ui.theme.Accent
import com.example.rhythme.ui.theme.ThemeMode
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.res.stringArrayResource
import androidx.compose.material.icons.filled.KeyboardArrowUp
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlin.math.abs
import kotlin.math.floor
import kotlin.math.min
import kotlin.math.roundToInt

// Pitches for the hold tone: C4 major scale up to C5 (names in R.array.pitch_names)
internal val PITCHES_HZ = doubleArrayOf(261.63, 293.66, 329.63, 349.23, 392.00, 440.00, 493.88, 523.25)
internal const val DEFAULT_PITCH = 5 // A4
/** How far the held note and its scale can move by octaves from the 4th (C2..C6 starting notes). */
internal val OCTAVE_RANGE = -2..2
/** Octaves that are easy on the ear (starting notes C3..B4): playing starts in one of them. */
internal val COMFORT_OCTAVES = -1..0
/** How far the octave may move by itself (auto change): never to the shrill or the rumbling ends. */
internal val AUTO_OCTAVE_RANGE = -1..1
/** What a button press does besides its own job: a soft tap sound and a short buzz (see PlayScreen). */
/** Taps for a value changed by a slide come at most this often. */
private const val CHANGE_TICK_GAP_MS = 70L

internal val LocalTap = staticCompositionLocalOf<() -> Unit> { {} }

/** [f], with the press feedback (sound and vibration) first. */
@Composable
internal fun withTap(f: () -> Unit): () -> Unit {
    val tap = LocalTap.current
    return { tap(); f() }
}

/** Notes shorter than this don't fill the pad (too quick to follow): each one is a color change instead. */
internal const val FAST_LIGHT_MS = 350L
/** Held against the end of a slide's range, the "wall" knocks again only this often. */
internal const val LIMIT_REPEAT_MS = 900L
/** Note + rest shorter than this: too quick for the ring that closes in before each press. */
internal const val PRESS_RING_MIN_CYCLE_MS = 700L
/** Imitate mode: a note + rest this short or shorter, and the ring turns once a bar instead of once a note. */
internal const val DEMO_BAR_RING_MS = 700L
/** No press for this long while the music plays: the player is only listening. */
internal const val LISTEN_ONLY_AFTER_MS = 4000L
/** A sung note this close to the right one (cents, any octave) is on it: forgiving, for beginners. */
internal const val PITCH_OK_CENTS = 50
/**
 * Notes or rests shorter than this can't be told apart by the eye (press and pause blur into one
 * flicker): then the light doesn't flash at all, it stays a steady glow.
 */
internal const val LIGHT_BLUR_MS = 150L

private const val GOOD_WINDOW = 0.13f      // +/-13% of target = the 80% accuracy bar in ProgressManager
private const val ONSET_TOLERANCE = 0.2f   // press within 20% of a beat counts as "on the beat"
private const val TEMPO_SETTLE_MS = 500L   // tempo controls apply once they rest this long
private const val CHANGE_MIN_LEAD_MS = 60L  // a change of rhythm starts no sooner than this (no pause beyond it)
private const val ADJUST_REST_MS = 500L    // a finger resting this long mid-drag: the new rhythm plays meanwhile
private const val IDLE_RESET_MS = 10_000L  // idle this long: hint and full beat come back
private const val HOLDS_TO_HIDE_HINT = 2
private const val MIN_HOLD_MS = 60L        // shorter presses are treated as accidental
/** How long playing goes on with no press or change before it stops by itself (seconds, on the slider). */
internal val AUTO_STOP_CHOICES = intArrayOf(15, 20, 30, 45, 60, 90, 120, 180, 240, 300, 420, 600)
internal const val DEFAULT_AUTO_STOP_SEC = 60
/** "1:30" for 90 seconds. */
internal fun formatSeconds(sec: Int): String = "%d:%02d".format(sec / 60, sec % 60)
private const val PANEL_HIDE_MS = 4000L    // the practice panel leaves after this long without a press
private const val ONSET_OK_MS = 40L        // pressing this close to the guide's note counts as "on time"
private const val SHOW_PRACTICE_PANEL = false // the panel that slides in from the top: off for now
/** The press and rest sounds' note can follow the music: [PlaySettings.touchPitch] / restPitch = this. */
const val AUTO_PITCH = -1

// "Live rhythm" palette. The names are kept from the earlier blue look; the values are now gold ring,
// teal hit and soft coral miss (see theme/Color.kt).
private val PadBlue = Color(0xFF1A2030) // the pad's base (surface)
internal val FillBlue: Color get() = com.example.rhythme.ui.theme.Palette.accent.dark // the pad "fills" with this from the bottom (the scheme's color)
private val RingBlue: Color get() = com.example.rhythme.ui.theme.Gold // the ring that fills along the cycle
private val ReleaseGreen: Color get() = com.example.rhythme.ui.theme.Hit
private val OverRed: Color get() = com.example.rhythme.ui.theme.Miss
private val RestGray: Color get() = com.example.rhythme.ui.theme.InkSecondary // the ring while it counts a rest down

/**
 * What successive notes play: the same note every time, or one step after another up and
 * down a scale that starts on the chosen note. [semitones] are counted from that note.
 */
enum class Scale(@StringRes val nameRes: Int, val semitones: IntArray) {
    NONE(R.string.scale_none, intArrayOf(0)),
    MAJOR(R.string.scale_major, intArrayOf(0, 2, 4, 5, 7, 9, 11, 12)),
    MINOR(R.string.scale_minor, intArrayOf(0, 2, 3, 5, 7, 8, 10, 12)),
    PENTATONIC(R.string.scale_pentatonic, intArrayOf(0, 2, 4, 7, 9, 12)),
    BLUES(R.string.scale_blues, intArrayOf(0, 3, 5, 6, 7, 10, 12)),
    HARMONIC_MINOR(R.string.scale_harmonic_minor, intArrayOf(0, 2, 3, 5, 7, 8, 11, 12)),
    /** Ahava Raba (Freygish / Phrygian dominant): the mode of Hasidic nigunim and klezmer; Hijaz in Arabic music. */
    AHAVA_RABA(R.string.scale_ahava_raba, intArrayOf(0, 1, 4, 5, 7, 8, 10, 12)),
    DORIAN(R.string.scale_dorian, intArrayOf(0, 2, 3, 5, 7, 9, 10, 12)),
    MIXOLYDIAN(R.string.scale_mixolydian, intArrayOf(0, 2, 4, 5, 7, 9, 10, 12)),
    /** Hirajoshi: a Japanese pentatonic. */
    JAPANESE(R.string.scale_japanese, intArrayOf(0, 2, 3, 7, 8, 12)),
    WHOLE_TONE(R.string.scale_whole_tone, intArrayOf(0, 2, 4, 6, 8, 10, 12));

    /** Pitch of the [step]-th note: up the scale, back down, and around again. */
    fun hz(baseHz: Double, step: Int): Double {
        if (semitones.size < 2) return baseHz
        val period = 2 * (semitones.size - 1)
        val i = step % period
        val index = if (i < semitones.size) i else period - i
        return baseHz * Math.pow(2.0, semitones[index] / 12.0)
    }
}

/** Demo mode: the sound of the player's own press, to tell it from the guide's tone. */
enum class TouchSound(@StringRes val nameRes: Int) {
    BELL(R.string.touch_sound_bell),
    DOUBLE_BELL(R.string.touch_sound_double_bell),
    CLICK(R.string.touch_sound_click),
    OFF(R.string.touch_sound_off)
}

/**
 * Plays [sound] for a press ([release] = false) or, softer and lower, for letting go.
 * [pitchIndex] is the note chosen for it (see [PITCHES_HZ]); the bell rings an octave above.
 */
fun AudioManager.playTouchSound(sound: TouchSound, pitchIndex: Int, volume: Float = 1f, release: Boolean = false, autoHz: Double? = null) {
    val level = (if (release) 0.14 else 0.3) * volume
    // Auto: a fifth above the note now playing, so the press sound is always in harmony with it
    val base = if (pitchIndex == AUTO_PITCH) autoHz ?: (frequency * 1.5) else PITCHES_HZ[pitchIndex.coerceIn(PITCHES_HZ.indices)]
    val hz = base * if (release) 1.5 else 2.0
    when (sound) {
        TouchSound.BELL -> playChime(doubleArrayOf(hz), level = level)
        TouchSound.DOUBLE_BELL -> playChime(doubleArrayOf(hz, hz * 1.5), gapMs = 70, level = level)
        TouchSound.CLICK -> playClick((if (release) 0.5f else 1f) * volume, accent = if (release) 0 else 2)
        TouchSound.OFF -> Unit
    }
}

/** A low, soft "dong" where a note ends and its rest begins, an octave below the chosen note. */
fun AudioManager.playRestCue(pitchIndex: Int, volume: Float = 1f, autoHz: Double? = null) {
    // Auto: the root of the scale being played (an octave below it), in harmony with every step
    val base = if (pitchIndex == AUTO_PITCH) autoHz ?: frequency else PITCHES_HZ[pitchIndex.coerceIn(PITCHES_HZ.indices)]
    playChime(doubleArrayOf(base / 2), level = 0.3 * volume)
}

/** Where the volume sliders start: the sounds' normal level. */
const val DEFAULT_VOLUME = 80

/**
 * Gain for a volume slider at [percent] (0..100). Hearing is roughly logarithmic, so the gain
 * follows the square of the slider: every step is heard, not only the lowest ones. 80 is the
 * normal level (gain 1), 100 is about 1.6 times louder, 40 a quarter, 0 silent.
 */
fun volumeGain(percent: Int): Float = (percent / DEFAULT_VOLUME.toFloat()).let { it * it }

/** Player choices: shared by all screens and saved across app launches. */
class PlaySettings(private val prefs: SharedPreferences) {
    // What the sound button lets through: the app's notes, the player's own press, both or none
    private val soundModeState = mutableStateOf(enumOr(prefs.getString("sound_mode", null), if (prefs.getBoolean("sound", true)) SoundMode.ALL else SoundMode.OFF))
    private val vibration = mutableStateOf(prefs.getBoolean("vibration", true))
    private val light = mutableStateOf(prefs.getBoolean("light", true))
    private val pitch = mutableIntStateOf(prefs.getInt("pitch", DEFAULT_PITCH).coerceIn(PITCHES_HZ.indices))
    private val note = mutableStateOf(enumOr(prefs.getString("note", null), NoteLength.QUARTER))
    private val voice = mutableStateOf(enumOr(prefs.getString("instrument", null), Instrument.PURE))
    private val name = mutableStateOf(prefs.getString("profile_name", "") ?: "")
    private val meter = mutableStateOf(enumOr(prefs.getString("time_signature", null), TimeSignature.FOUR_FOUR))
    private val click = mutableStateOf(prefs.getBoolean("beat_sound", true))
    private val demo = mutableStateOf(prefs.getBoolean("demo_mode", false))
    private val varyState = mutableStateOf(prefs.getBoolean("rhythm_vary", true))
    private val restCue = mutableStateOf(prefs.getBoolean("rest_sound", true))
    private val restPitchState = mutableIntStateOf(prefs.getInt("rest_pitch", DEFAULT_PITCH).coerceIn(AUTO_PITCH, PITCHES_HZ.lastIndex))
    private val touchPitchState = mutableIntStateOf(prefs.getInt("touch_pitch", DEFAULT_PITCH).coerceIn(AUTO_PITCH, PITCHES_HZ.lastIndex))
    private val scaleAutoState = mutableStateOf(prefs.getBoolean("scale_auto", false))
    private val keyAtTurnsState = mutableStateOf(prefs.getBoolean("key_at_turns", true))
    private val freeMelodyState = mutableStateOf(prefs.getBoolean("free_melody", true))
    private val lightLevelState = mutableIntStateOf(prefs.getInt("light_level", 100).coerceIn(10, 100))
    private val freeStarsState = mutableIntStateOf(prefs.getInt("free_stars", 0))
    private val vibStrength = mutableIntStateOf(prefs.getInt("vibration_strength", 100).coerceIn(10, 100))
    // Which aids fade as the player locks in (the metronome's switch was "beat_fade" before)
    private val fadeFlags = Aid.entries.associateWith { a ->
        mutableStateOf(prefs.getBoolean("fade_${a.key}", a == Aid.METRONOME && prefs.getBoolean("beat_fade", false)))
    }
    private val fadeAutoState = mutableStateOf(prefs.getBoolean("fade_auto", false))
    private val fadePaceState = mutableStateOf(enumOr(prefs.getString("fade_pace", null), FadePace.STEADY))
    private val noteAutoState = mutableStateOf(prefs.getBoolean("note_auto", false))
    private val octaveAutoState = mutableStateOf(prefs.getBoolean("octave_auto", false))
    private val harmonicState = mutableStateOf(prefs.getBoolean("harmonic_moves", false))
    private val autoStopState = mutableIntStateOf(prefs.getInt("auto_stop_sec", DEFAULT_AUTO_STOP_SEC).coerceIn(AUTO_STOP_CHOICES.first(), AUTO_STOP_CHOICES.last()))
    private val runnerState = mutableStateOf(prefs.getBoolean("practice_runner", false))
    private val volumes = mutableMapOf<String, androidx.compose.runtime.MutableIntState>()
    private fun volume(key: String) = volumes.getOrPut(key) { mutableIntStateOf(prefs.getInt(key, DEFAULT_VOLUME).coerceIn(0, 100)) }
    private fun setVolume(key: String, v: Int) { volume(key).intValue = v; prefs.edit().putInt(key, v).apply() }
    private val scaleState = mutableStateOf(enumOr(prefs.getString("scale", null), Scale.NONE))
    private val touch = mutableStateOf(enumOr(prefs.getString("touch_sound", null), TouchSound.BELL))
    private val noRestState = mutableStateOf(prefs.getBoolean("no_rest", false))
    private val rest = mutableStateOf(NoteLength.entries.firstOrNull { it.name == prefs.getString("rest", null) })

    var soundMode: SoundMode get() = soundModeState.value; set(v) { soundModeState.value = v; prefs.edit().putString("sound_mode", v.name).apply() }
    /** Any note sound at all (the two-player game, chimes, the diagram's play-through). */
    var soundEnabled: Boolean get() = soundMode != SoundMode.OFF; set(v) { soundMode = if (v) SoundMode.ALL else SoundMode.OFF }
    /**
     * Each time the app opens, the music it plays is heard: if the app's notes were left off (sound
     * off, or only the player's own), or their volume at zero, they come back on. The player's own
     * sound keeps its last choice.
     */
    fun onAppOpen() {
        if (!soundMode.system) soundMode = if (soundMode.mine) SoundMode.ALL else SoundMode.SYSTEM
        if (toneVolume <= 0) toneVolume = DEFAULT_VOLUME
    }
    var vibrationEnabled: Boolean get() = vibration.value; set(v) { vibration.value = v; prefs.edit().putBoolean("vibration", v).apply() }
    var lightEnabled: Boolean get() = light.value; set(v) { light.value = v; prefs.edit().putBoolean("light", v).apply() }
    var pitchIndex: Int get() = pitch.intValue; set(v) { pitch.intValue = v; prefs.edit().putInt("pitch", v).apply() }
    var freeNote: NoteLength get() = note.value; set(v) { note.value = v; prefs.edit().putString("note", v.name).apply() }
    var instrument: Instrument get() = voice.value; set(v) { voice.value = v; prefs.edit().putString("instrument", v.name).apply() }
    var profileName: String get() = name.value; set(v) { name.value = v; prefs.edit().putString("profile_name", v).apply() }
    var timeSignature: TimeSignature get() = meter.value; set(v) { meter.value = v; prefs.edit().putString("time_signature", v.name).apply() }
    var beatSound: Boolean get() = click.value; set(v) { click.value = v; prefs.edit().putBoolean("beat_sound", v).apply() }
    /** Demo mode: the app plays the rhythm (one cue where each note starts) and the player imitates it. */
    var demoMode: Boolean get() = demo.value; set(v) { demo.value = v; prefs.edit().putBoolean("demo_mode", v).apply() }
    /** Demo mode: the rhythm changes by itself, bar by bar, in musical phrases (RhythmVary.kt). */
    var rhythmVary: Boolean get() = varyState.value; set(v) { varyState.value = v; prefs.edit().putBoolean("rhythm_vary", v).apply() }
    /** A sound where the note ends and the rest begins. */
    var restSound: Boolean get() = restCue.value; set(v) { restCue.value = v; prefs.edit().putBoolean("rest_sound", v).apply() }
    /** The note of the rest sound and of the press sound (indices into [PITCHES_HZ]). */
    var restPitch: Int get() = restPitchState.intValue; set(v) { restPitchState.intValue = v; prefs.edit().putInt("rest_pitch", v).apply() }
    var touchPitch: Int get() = touchPitchState.intValue; set(v) { touchPitchState.intValue = v; prefs.edit().putInt("touch_pitch", v).apply() }
    /** The scale changes by itself every few passes up and down it. */
    private val scaleDiagramState = mutableStateOf(prefs.getBoolean("scale_diagram", true))
    var scaleDiagram: Boolean get() = scaleDiagramState.value; set(v) { scaleDiagramState.value = v; prefs.edit().putBoolean("scale_diagram", v).apply() }
    /** The scale diagram shows one instrument at a time: the guitar (true) or the piano (false). */
    private val diagramGuitarState = mutableStateOf(prefs.getBoolean("diagram_guitar", false))
    var diagramGuitar: Boolean get() = diagramGuitarState.value; set(v) { diagramGuitarState.value = v; prefs.edit().putBoolean("diagram_guitar", v).apply() }
    /** On the piano diagram the sounding key itself lights up and goes down (else a glowing dot). */
    private val diagramLitKeyState = mutableStateOf(prefs.getBoolean("diagram_lit_key", false))
    var diagramLitKey: Boolean get() = diagramLitKeyState.value; set(v) { diagramLitKeyState.value = v; prefs.edit().putBoolean("diagram_lit_key", v).apply() }
    /** Octaves up (+) or down (-) from the 4th octave for the held note and its scale, [OCTAVE_RANGE]. */
    private val octaveState = mutableIntStateOf(prefs.getInt("octave_shift", 0).coerceIn(OCTAVE_RANGE))
    var octaveShift: Int get() = octaveState.intValue; set(v) { octaveState.intValue = v.coerceIn(OCTAVE_RANGE); prefs.edit().putInt("octave_shift", octaveState.intValue).apply() }
    /** The starting note's pitch in Hz: the chosen note in the chosen octave. */
    val baseHz: Double get() = PITCHES_HZ[pitchIndex.coerceIn(PITCHES_HZ.indices)] * Math.pow(2.0, octaveShift.toDouble())
    /** The octave number shown to the player (C4 = middle C). */
    val octaveNumber: Int get() = 4 + octaveShift + if (pitchIndex == PITCHES_HZ.lastIndex) 1 else 0
    var scaleAuto: Boolean get() = scaleAutoState.value; set(v) { scaleAutoState.value = v; prefs.edit().putBoolean("scale_auto", v).apply() }
    /** The automatic changes (scale, note, octave) may come at the end of a way up as well as of a way down. */
    var keyAtTurns: Boolean get() = keyAtTurnsState.value; set(v) { keyAtTurnsState.value = v; prefs.edit().putBoolean("key_at_turns", v).apply() }
    /** A free walk in the scale, up and back a little in phrases like a tune (FreeMelody.kt); the keys change where a phrase rests. */
    var freeMelody: Boolean get() = freeMelodyState.value; set(v) { freeMelodyState.value = v; prefs.edit().putBoolean("free_melody", v).apply() }
    /** How bright the pad's light gets, 10..100 percent. */
    var lightLevel: Int get() = lightLevelState.intValue; set(v) { lightLevelState.intValue = v; prefs.edit().putInt("light_level", v).apply() }
    private val themeModeState = mutableStateOf(ThemeMode.entries.firstOrNull { it.name == prefs.getString("theme_mode", null) } ?: ThemeMode.SYSTEM)
    /** Dark (a dim room), light (daylight) or as the phone is set. */
    var themeMode: ThemeMode get() = themeModeState.value; set(v) { themeModeState.value = v; prefs.edit().putString("theme_mode", v.name).apply() }
    private val accentState = mutableStateOf(Accent.entries.firstOrNull { it.name == prefs.getString("accent", null) } ?: Accent.GOLD)
    /** The app's color scheme. */
    var accent: Accent get() = accentState.value; set(v) { accentState.value = v; prefs.edit().putString("accent", v.name).apply() }
    private val savedAutoState = mutableStateOf(prefs.getString("saved_auto", "") ?: "")
    /** Which of scale / note / octave changed by themselves before the lock shut them (to reopen them the same). */
    var savedAuto: List<Boolean>
        get() = savedAutoState.value.split(',').let { f -> List(3) { f.getOrNull(it) == "1" } }
        set(v) { savedAutoState.value = v.joinToString(",") { if (it) "1" else "0" }; prefs.edit().putString("saved_auto", savedAutoState.value).apply() }
    private val diagramScaleState = mutableFloatStateOf(prefs.getFloat("diagram_scale", 1f).coerceIn(MIN_DIAGRAM_SCALE, MAX_DIAGRAM_SCALE))
    /** How tall the scale diagram is, dragged by its handle (1 = the usual height). */
    var diagramScale: Float get() = diagramScaleState.floatValue; set(v) { diagramScaleState.floatValue = v.coerceIn(MIN_DIAGRAM_SCALE, MAX_DIAGRAM_SCALE); prefs.edit().putFloat("diagram_scale", diagramScaleState.floatValue).apply() }
    private val backgroundPlayState = mutableStateOf(prefs.getBoolean("background_play", false))
    /** Leaving the app doesn't stop the practice: it plays on, with a notification to stop it. */
    var backgroundPlay: Boolean get() = backgroundPlayState.value; set(v) { backgroundPlayState.value = v; prefs.edit().putBoolean("background_play", v).apply() }
    private val micState = mutableStateOf(prefs.getBoolean("mic_input", false))
    /** Play into the microphone (sing, clap, an instrument) instead of pressing the pad. */
    var micInput: Boolean get() = micState.value; set(v) { micState.value = v; prefs.edit().putBoolean("mic_input", v).apply() }
    private val micSensState = mutableIntStateOf(prefs.getInt("mic_sensitivity", 14).coerceIn(6, 30))
    /** How much louder than the room's quiet a sound must be to count (dB): lower = more sensitive. */
    var micSensitivity: Int get() = micSensState.intValue; set(v) { micSensState.intValue = v.coerceIn(6, 30); prefs.edit().putInt("mic_sensitivity", micSensState.intValue).apply() }
    private val micSourceState = mutableStateOf(
        MicSource.entries.firstOrNull { it.name == prefs.getString("mic_source", null) } ?: MicSource.ANY
    )
    /** What kind of sound the microphone takes for a press (clap, voice, an instrument …). */
    internal var micSource: MicSource get() = micSourceState.value; set(v) { micSourceState.value = v; prefs.edit().putString("mic_source", v.name).apply() }
    private val micCalVersion = mutableIntStateOf(0) // bumped on each new calibration, so readers see it
    /** The sound profile for [micSource]: the player's own recording when calibrated, else the usual one. */
    internal val micProfile: SoundProfile?
        get() {
            micCalVersion.intValue
            val src = micSource
            if (src == MicSource.ANY) return null
            return SoundProfile.decode(prefs.getString("mic_cal_${src.name}", ""), src)
        }
    /** Keeps a calibration for the current kind of sound (null: back to the usual one). */
    internal fun saveMicCalibration(p: SoundProfile?) {
        prefs.edit().putString("mic_cal_${micSource.name}", p?.encode() ?: "").apply()
        micCalVersion.intValue++
    }
    private val listenRichState = mutableStateOf(prefs.getBoolean("listen_rich_music", false))
    /** With no press for a few seconds (only listening), the melody plays at its richest. */
    var listenRichMusic: Boolean get() = listenRichState.value; set(v) { listenRichState.value = v; prefs.edit().putBoolean("listen_rich_music", v).apply() }
    private val pitchCheckState = mutableStateOf(prefs.getBoolean("pitch_check", true))
    /** A sung or played note is checked against the note it should be. */
    var pitchCheck: Boolean get() = pitchCheckState.value; set(v) { pitchCheckState.value = v; prefs.edit().putBoolean("pitch_check", v).apply() }
    private val tpSideState = mutableStateOf(prefs.getBoolean("tp_side_by_side", false))
    /** Two players: side by side (both halves upright) instead of face to face. */
    var tpSideBySide: Boolean get() = tpSideState.value; set(v) { tpSideState.value = v; prefs.edit().putBoolean("tp_side_by_side", v).apply() }
    private val styleState = mutableStateOf(ImprovStyle.entries.firstOrNull { it.name == prefs.getString("improv_style", null) } ?: ImprovStyle.FREE)
    /** The improvisation's style (ImprovStyle.kt): how the free tune moves, its scales, chords and drums. */
    var improvStyle: ImprovStyle get() = styleState.value; set(v) { styleState.value = v; prefs.edit().putString("improv_style", v.name).apply() }
    private val melodyArtState = mutableStateOf(
        ArtStyle.entries.firstOrNull { it.name == prefs.getString("melody_art_style", null) }
            ?: if (prefs.getBoolean("melody_art", true)) ArtStyle.LASER_BALL else ArtStyle.OFF
    )
    /** While the app plays by itself, the pad shows the tune drawn as it plays, in this picture (instead of words). */
    var melodyArt: ArtStyle get() = melodyArtState.value; set(v) { melodyArtState.value = v; prefs.edit().putString("melody_art_style", v.name).apply() }
    private val diagramRepeatState = mutableStateOf(prefs.getBoolean("diagram_repeat", false))
    /** The enlarged diagram's play-through goes up and down again and again (until stopped, or the stop-by-itself time). */
    var diagramRepeat: Boolean get() = diagramRepeatState.value; set(v) { diagramRepeatState.value = v; prefs.edit().putBoolean("diagram_repeat", v).apply() }
    private val chordsState = mutableStateOf(prefs.getBoolean("accomp_chords", false))
    /** Chords of the scale under the melody, one a bar (Accompaniment.kt). */
    var accompChords: Boolean get() = chordsState.value; set(v) { chordsState.value = v; prefs.edit().putBoolean("accomp_chords", v).apply() }
    private val drumsState = mutableStateOf(prefs.getBoolean("accomp_drums", false))
    /** A groove of wooden percussion on the metronome's beats (Accompaniment.kt). */
    var accompDrums: Boolean get() = drumsState.value; set(v) { drumsState.value = v; prefs.edit().putBoolean("accomp_drums", v).apply() }
    private val runnerMotionState = mutableStateOf(RunnerMotion.entries.firstOrNull { it.name == prefs.getString("runner_motion", null) } ?: RunnerMotion.SHOW)
    /** What the man does when he plays by himself: the stage show, a walk along the waves, or hanging from them like a rope. */
    var runnerMotion: RunnerMotion get() = runnerMotionState.value; set(v) { runnerMotionState.value = v; prefs.edit().putString("runner_motion", v.name).apply() }
    private val runnerPairState = mutableStateOf(prefs.getBoolean("practice_runner_pair", false))
    /** A second little man joins the first when he plays by himself (auto mode). */
    var runnerPair: Boolean get() = runnerPairState.value; set(v) { runnerPairState.value = v; prefs.edit().putBoolean("practice_runner_pair", v).apply() }
    /** Stars collected in free play, kept across sessions. */
    var freeStars: Int get() = freeStarsState.intValue; set(v) { freeStarsState.intValue = v; prefs.edit().putInt("free_stars", v).apply() }
    /** Vibration strength in percent, 10..100 (motors with amplitude control only). */
    var vibrationStrength: Int get() = vibStrength.intValue; set(v) { vibStrength.intValue = v; prefs.edit().putInt("vibration_strength", v).apply() }
    /** The beat grows quieter as the player locks in, down to silence. Off: the beat always plays. */
    var beatFade: Boolean get() = fadeOn(Aid.METRONOME); set(v) = setFade(Aid.METRONOME, v)
    /** This aid fades while the player keeps the rhythm (see [AidFader]). */
    fun fadeOn(a: Aid): Boolean = fadeFlags.getValue(a).value
    fun setFade(a: Aid, v: Boolean) { fadeFlags.getValue(a).value = v; prefs.edit().putBoolean("fade_${a.key}", v).apply() }
    /** Automatic: every aid fades, one stage after another (light and pulse, metronome, vibration and sound). */
    var fadeAuto: Boolean get() = fadeAutoState.value; set(v) { fadeAutoState.value = v; prefs.edit().putBoolean("fade_auto", v).apply() }
    /** How quickly the aids go into the fog: good holds in a row per stage. */
    var fadePace: FadePace get() = fadePaceState.value; set(v) { fadePaceState.value = v; prefs.edit().putString("fade_pace", v.name).apply() }
    /** The aids that fade now. */
    val fadingAids: Set<Aid> get() = if (fadeAuto) Aid.entries.toSet() else Aid.entries.filter { fadeOn(it) }.toSet()
    /** The starting note / the octave change by themselves every few rounds, like the scale. */
    var noteAuto: Boolean get() = noteAutoState.value; set(v) { noteAutoState.value = v; prefs.edit().putBoolean("note_auto", v).apply() }
    var octaveAuto: Boolean get() = octaveAutoState.value; set(v) { octaveAutoState.value = v; prefs.edit().putBoolean("octave_auto", v).apply() }
    /** Those changes follow musical custom (circle of fifths, relative keys, one octave, a leading tone). */
    var harmonicMoves: Boolean get() = harmonicState.value; set(v) { harmonicState.value = v; prefs.edit().putBoolean("harmonic_moves", v).apply() }
    /** Playing stops by itself after this many seconds without a press or a change. */
    var autoStopSec: Int get() = autoStopState.intValue; set(v) { autoStopState.intValue = v; prefs.edit().putInt("auto_stop_sec", v).apply() }
    /** The running man of the two-player game, on the practice graph. */
    var practiceRunner: Boolean get() = runnerState.value; set(v) { runnerState.value = v; prefs.edit().putBoolean("practice_runner", v).apply() }
    /** Loudness of each kind of sound, 0..100 on the slider; [volumeGain] turns it into a gain. */
    var toneVolume: Int get() = volume("volume_tone").intValue; set(v) = setVolume("volume_tone", v)
    var clickVolume: Int get() = volume("volume_click").intValue; set(v) = setVolume("volume_click", v)
    var restVolume: Int get() = volume("volume_rest").intValue; set(v) = setVolume("volume_rest", v)
    var touchVolume: Int get() = volume("volume_touch").intValue; set(v) = setVolume("volume_touch", v)
    /** Successive notes walk up and down this scale ([Scale.NONE]: always the same note). */
    var scale: Scale get() = scaleState.value; set(v) { scaleState.value = v; prefs.edit().putString("scale", v.name).apply() }
    /** Demo mode: the sound of the player's own press. */
    var touchSound: TouchSound get() = touch.value; set(v) { touch.value = v; prefs.edit().putString("touch_sound", v.name).apply() }
    /** Rest between notes; null = as long as the note itself. */
    var restNote: NoteLength? get() = rest.value; set(v) { rest.value = v; prefs.edit().putString("rest", v?.name).apply() }
    /** No rest at all: the notes follow one another without a pause (legato), like a melody. */
    var noRest: Boolean get() = noRestState.value; set(v) { noRestState.value = v; prefs.edit().putBoolean("no_rest", v).apply() }

    private companion object {
        inline fun <reified T : Enum<T>> enumOr(saved: String?, default: T): T =
            enumValues<T>().firstOrNull { it.name == saved } ?: default
    }
}

/**
 * One counted hold: how long it was, against what target, and its score.
 * [onsetMs]: how far the press was from the start of the guide's note; + = late.
 */
data class HoldResult(val heldMs: Long, val targetMs: Long, val accuracy: Float, val onsetMs: Long? = null) {
    val ratio: Float get() = heldMs.toFloat() / targetMs // 1.0 = exactly on target
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun RhythmPlayScreen(
    settings: PlaySettings,
    hapticManager: HapticManager,
    audioManager: AudioManager,
    progressManager: ProgressManager,
    currentLesson: Lesson?,
    onOpenLessons: () -> Unit,
    onOpenMenu: () -> Unit,
    onLessonChange: (Lesson) -> Unit
) {
    val scope = rememberCoroutineScope()
    val context = LocalContext.current

    // Toggles and choices
    var soundEnabled by settings::soundEnabled
    var vibrationEnabled by settings::vibrationEnabled
    var lightEnabled by settings::lightEnabled
    var pitchIndex by settings::pitchIndex
    var freeNote by settings::freeNote
    val targetNote = currentLesson?.targetNoteLength ?: freeNote
    var demoMode by settings::demoMode
    var restChoice by settings::restNote
    val restNote = restChoice ?: targetNote // by default a rest lasts as long as the note
    var noRest by settings::noRest

    // Transport and tempo: controls move pendingBpm; the beat follows playBpm once it settles
    var isPlaying by remember { mutableStateOf(false) }
    val initialBpm = currentLesson?.targetBpm ?: Tempo.DEFAULT
    var pendingBpm by remember { mutableIntStateOf(initialBpm) }
    var playBpm by remember { mutableIntStateOf(initialBpm) }

    // Beat
    var beatTick by remember { mutableIntStateOf(0) }
    var lastBeatAt by remember { mutableLongStateOf(0L) }
    // The aids (light, pulse, metronome, vibration, sound) can fade as the player locks in
    val fader = remember { AidFader() }
    val runner = remember { PracticeRunner() } // the running man on the graph, when it is on
    val runnerClock = remember { mutableLongStateOf(0L) } // his own clock: he moves about while the graph stands still
    val musicLevel = remember { MusicLevel() } // how rich the melody may be (Melody.kt)
    // "Complex music while only listening": with no press for a few seconds the melody plays at
    // its richest (arpeggios, inversions, octave moves); a press brings back the player's own level
    val lastPressAt = remember { longArrayOf(0L) }
    // When to let go: a ring shrinks onto a target inside the pad; its band starts wide and narrows
    // as the player gets it right (ReleaseRing.kt)
    val releaseCoach = remember { ReleaseCoach() }
    val releaseFlash = remember { Animatable(0f) }
    var releaseHit by remember { mutableStateOf(false) }
    var goodRun by remember { mutableIntStateOf(0) } // good releases in a row, for the man's celebrations
    fun beatLevel() = fader.level(Aid.METRONOME)
    // The sound button has four states: the app's notes (guide, rest cue, leading tone) and the
    // player's own press (its note, its bell) can each be on or off
    fun systemSoundOn() = settings.soundMode.system && fader.level(Aid.SOUND) > 0f
    fun mySoundOn() = settings.soundMode.mine && fader.level(Aid.SOUND) > 0f
    fun vibOn() = vibrationEnabled && fader.stage(Aid.VIBRATION) < FADE_STAGES
    fun lightOn() = lightEnabled && fader.stage(Aid.LIGHT) < FADE_STAGES
    // The pad works as a joystick: sliding changes the tempo or the note, and all sound waits meanwhile
    var adjusting by remember { mutableStateOf(false) }
    var beatInBar by remember { mutableIntStateOf(-1) } // pulse index in the bar of the last beat (0 = beat 1)
    val timeSignature = settings.timeSignature
    val ripple = remember { Animatable(1f) }

    // Hold
    var isHolding by remember { mutableStateOf(false) }
    var startTime by remember { mutableLongStateOf(0L) }
    var restStartedAt by remember { mutableLongStateOf(0L) } // when the last hold was released; 0 = no rest to count down
    var restEndsAt by remember { mutableLongStateOf(0L) }    // when the next note is due: the guide's next note while playing
    var pressOnsetError by remember { mutableFloatStateOf(1f) }
    var pressSolo by remember { mutableStateOf(false) } // no audible beat at press: counts toward ★★★
    var pressBarPulse by remember { mutableIntStateOf(0) } // pulse of the bar the hold started on (0 = beat 1)

    // "Press & Hold" hint
    var hintVisible by remember { mutableStateOf(true) }
    var holdsSinceHint by remember { mutableIntStateOf(0) }
    var lastInteractionAt by remember { mutableLongStateOf(SystemClock.uptimeMillis()) }

    // One clock for everything that moves (ring, pad fill, graph, panel). It is read only while
    // drawing, and runs from the last activity until a minute after the graph has emptied.
    val clock = remember { mutableLongStateOf(SystemClock.uptimeMillis()) }
    val now = remember { { clock.longValue } }
    var lastActivityAt by remember { mutableLongStateOf(0L) }
    var stopAt by remember { mutableLongStateOf(0L) } // after Stop the graph keeps scrolling until here, when the drawn wave is gone

    // The rhythm as a timeline: the guide (note, rest, note...) and the player's presses
    val anchors = remember { mutableStateListOf<GuideAnchor>() }
    val presses = remember { mutableStateListOf<PressMark>() }
    var guideRunning by remember { mutableStateOf(false) } // the guide is moving: true while playing
    val micRef = remember { arrayOfNulls<MicInput>(1) }
    var heldHz by remember { mutableStateOf(0.0) } // the note the hold should be (checked against a sung one)
    var lastPitchCents by remember { mutableStateOf<Int?>(null) } // how far the last sung/played note was off
    var guideNoteSerial by remember { mutableIntStateOf(0) } // which guide note is sounding (so an old one's end can't cut a new one)
    val flash = remember { Animatable(0f) } // demo mode: the pad flashes where a note starts
    val touchFlash = remember { Animatable(0f) } // demo mode: the pad's rim lights up at the player's own press

    // Practice panel (slides over the controls while practicing)
    var panelShown by remember { mutableStateOf(false) }
    var panelDismissed by remember { mutableStateOf(false) }

    // This round of playing (from Play to Stop): how many holds counted and how accurate they were
    var sessionHolds by remember { mutableIntStateOf(0) }
    var sessionAccuracy by remember { mutableFloatStateOf(0f) } // sum of the holds' scores, 0..1 each

    // Results and lesson progress
    val lesson by rememberUpdatedState(currentLesson)
    var lastResult by remember { mutableStateOf<HoldResult?>(null) }
    val history = remember { mutableStateListOf<HoldResult>() } // this session's holds
    var lessonProgress by remember {
        mutableStateOf(currentLesson?.let { progressManager.getProgress(it.id) })
    }
    var celebrateStars by remember { mutableIntStateOf(0) } // > 0 shows the celebration

    // Free play: a star for each good hold; good holds in a row reaching the next Fibonacci number
    // (2, 3, 5, 8, 13...) earn that many bonus stars, with a bigger celebration each time
    var freeStreak by remember { mutableIntStateOf(0) }
    var freeLevel by remember { mutableIntStateOf(0) } // milestones reached in this streak
    var bonusStars by remember { mutableIntStateOf(0) }
    var bonusLevel by remember { mutableIntStateOf(0) }
    val bonusBurst = remember { Animatable(0f) }

    // Swiping to another lesson keeps the beat going; only lesson-specific state resets
    LaunchedEffect(currentLesson?.id) {
        currentLesson?.timeSignature?.let { settings.timeSignature = it }
        lastResult = null
        history.clear()
        lessonProgress = currentLesson?.let { progressManager.getProgress(it.id) }
    }

    val targetMs = targetNote.durationMs(playBpm)
    val sliderSign by rememberUpdatedState(if (LocalLayoutDirection.current == LayoutDirection.Rtl) -1f else 1f)
    val currentTargetMs by rememberUpdatedState(targetMs)
    // The note the hold being made is aiming at: the chosen note, or (imitate mode with the rhythm
    // changing by itself) the guide's note that the press met. 0 = the chosen note.
    var holdTargetMs by remember { mutableLongStateOf(0L) }
    fun holdTarget(): Long = if (holdTargetMs > 0L) holdTargetMs else currentTargetMs
    val restMs = if (noRest) 0L else restNote.durationMs(playBpm)
    val currentRestMs by rememberUpdatedState(restMs)

    /** New stretch of the guide from [a].at on; anything planned after that moment is dropped. */
    fun setAnchor(a: GuideAnchor) {
        while (anchors.isNotEmpty() && anchors.last().at >= a.at) anchors.removeAt(anchors.lastIndex)
        anchors.add(a)
        while (anchors.size > 96) anchors.removeAt(0) // a changing rhythm has a stretch per note
    }

    // The graph shows 8 beats (at least two note + rest cycles): a faster tempo zooms in, so the
    // spacing on screen looks alike at every tempo
    val windowMs = maxOf(8 * 60000L / playBpm, 2 * (targetMs + restMs))

    val currentWindowMs by rememberUpdatedState(windowMs)

    /** The stretch of the guide in force at [t] (a change may already be queued after it). */
    fun guideAt(t: Long): GuideAnchor? = anchors.lastOrNull { it.at <= t }?.takeIf { it.active && t < it.until }

    /** The guide's note whose start is nearest to [t] (the one a press at [t] means), or null. */
    fun noteNear(t: Long): GuideAnchor? {
        val g = guideAt(t) ?: return anchors.firstOrNull { it.at > t && it.active }
        val cur = g.at + ((t - g.at) / g.cycleMs) * g.cycleMs
        val queued = anchors.firstOrNull { it.at > t && it.active }
        var next = g.nextNoteStart(t + 1)
        var nextG = g
        if (queued != null && queued.at <= next) { next = queued.at; nextG = queued }
        return if (t - cur <= next - t) g else nextG
    }

    /** Play: the beat, the guide and the graph start together at [t], on beat 1. */
    fun startPlaying(t: Long = SystemClock.uptimeMillis()) {
        // Playing starts in a pleasant octave, neither shrill nor rumbling; the player can still
        // move it up or down once it plays
        if (settings.octaveShift !in COMFORT_OCTAVES) settings.octaveShift = settings.octaveShift.coerceIn(COMFORT_OCTAVES)
        lastActivityAt = t
        stopAt = 0L
        setAnchor(GuideAnchor(t, currentTargetMs, currentRestMs))
        sessionHolds = 0
        sessionAccuracy = 0f
        isPlaying = true
        hintVisible = true
        holdsSinceHint = 0
        fader.reset()
        runner.reset()
        musicLevel.reset()
    }

    /**
     * Stop: the beat, the ring around the pad and the demo's cues stop at once. The graph keeps
     * scrolling until the wave already drawn on it has left the screen, then it rests too.
     */
    fun stopPlaying() {
        // Paused from the notification: the notification stays, with "play on"
        if (BackgroundPlayback.active && !BackgroundPlayback.paused) BackgroundPlayback.stop(context)
        if (!isPlaying) return
        isPlaying = false
        restStartedAt = 0L
        val t = SystemClock.uptimeMillis()
        // A rhythm planned ahead by itself (imitate mode) is dropped: the stretch playing now ends it
        while (anchors.size > 1 && anchors.last().at > t) anchors.removeAt(anchors.lastIndex)
        val a = anchors.lastOrNull()?.takeIf { it.active && it.until == Long.MAX_VALUE } ?: return
        val drawnUntil = t + ((1f - GRAPH_NOW_AT) * currentWindowMs).toLong()
        var end = a.at + ((drawnUntil - a.at) / a.cycleMs) * a.cycleMs // last whole cycle on screen
        if (end <= t) end = drawnUntil
        anchors[anchors.lastIndex] = a.copy(until = end)
        stopAt = end + (GRAPH_NOW_AT * currentWindowMs).toLong()
    }

    // Stop the beat (and its vibrations) when the app leaves the screen (unless it plays on in the background)
    val notifyPermission = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { }
    var screenOn by remember { mutableStateOf(true) }
    fun micAllowed() = ContextCompat.checkSelfPermission(context, Manifest.permission.RECORD_AUDIO) == PackageManager.PERMISSION_GRANTED
    var micGranted by remember { mutableStateOf(micAllowed()) }
    val micPermission = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { ok ->
        micGranted = ok
        if (!ok) {
            settings.micInput = false
            // Refused (maybe for good, long ago): the dialog may not even show again, so say where to allow it
            android.widget.Toast.makeText(context, R.string.mic_denied, android.widget.Toast.LENGTH_LONG).show()
        }
    }
    DisposableEffect(Unit) {
        BackgroundPlayback.stopper = { stopPlaying() }
        BackgroundPlayback.pauser = { stopPlaying() }
        BackgroundPlayback.resumer = { if (!isPlaying) startPlaying() }
        onDispose {
            BackgroundPlayback.stopper = null
            BackgroundPlayback.pauser = null
            BackgroundPlayback.resumer = null
        }
    }
    val lifecycleOwner = LocalLifecycleOwner.current
    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            when (event) {
                // Leaving the app while it plays, with "play in the background" on: it plays on,
                // with a notification to stop it (started now, while the app may still start it)
                Lifecycle.Event.ON_PAUSE -> {
                    screenOn = false // the microphone is let go while away
                    // Not when the screen only turns (the app is rebuilt and comes right back): a
                    // background start then would be stopped before it began, and Android kills the app
                    val turning = (context as? android.app.Activity)?.isChangingConfigurations == true
                    if (isPlaying && settings.backgroundPlay && !turning) BackgroundPlayback.start(context, playBpm)
                }
                Lifecycle.Event.ON_RESUME -> {
                    screenOn = true
                    micGranted = micAllowed() // it may have been allowed in the phone's settings meanwhile
                    if (BackgroundPlayback.active) BackgroundPlayback.stop(context)
                }
                Lifecycle.Event.ON_STOP -> if (!BackgroundPlayback.active) { // everything stops, the graph too
                    isPlaying = false
                    stopAt = 0L
                }
                else -> {}
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    // Each new note takes the next step of the chosen scale (or stays on the one note)
    val scaleStep = remember { intArrayOf(0) }
    // The melody: the plain scale at first, richer (arpeggios, inversions, octave moves) as the
    // player's rhythm settles, plainer again when it slips (Melody.kt)
    val melody = remember { MelodyWalker() }
    var liveNote by remember { mutableStateOf<LiveNote?>(null) } // what the scale diagram lights
    val liveSerial = remember { IntArray(1) }
    /**
     * The diagram lights a note when it is heard, not when it is started: the speaker plays a
     * sound some tens of ms after it begins (its buffer), so the picture waits as long.
     */
    fun showLive(n: LiveNote?) {
        val my = ++liveSerial[0]
        val lag = if (soundEnabled && n != null) audioManager.outputLatencyMs else 0L
        if (lag < 12L) liveNote = n
        else scope.launch { delay(lag); if (liveSerial[0] == my) liveNote = n }
    }
    var showScaleDialog by remember { mutableStateOf(false) }
    var restOpen by remember { mutableStateOf(false) } // the row of rests under the note row
    var graphMenu by remember { mutableStateOf(false) }
    var tempoOpen by remember { mutableStateOf(false) } // the vertical tempo slider
    // Showing the piano or the guitar also plays that instrument; picking one of them as the
    // sound shows it on the diagram
    fun showGuitar(guitar: Boolean) {
        settings.diagramGuitar = guitar
        settings.instrument = if (guitar) Instrument.GUITAR else Instrument.PIANO
    }
    LaunchedEffect(settings.instrument) {
        when (settings.instrument) {
            Instrument.GUITAR -> settings.diagramGuitar = true
            Instrument.PIANO -> settings.diagramGuitar = false
            else -> {}
        }
    }
    // With "change the scale / the note / the octave" on, after a few passes up and down (2 to 4,
    // at random) the next note starts in a new key; with harmonic moves on, a close one (KeyMoves.kt)
    val scalePasses = remember { intArrayOf(kotlin.random.Random.nextInt(2, 5)) }
    val pendingKey = remember { arrayOfNulls<MusicKey>(1) } // planned on the last note before the change
    var pendingLeadHz by remember { mutableStateOf<Double?>(null) } // its leading tone, for the rest before it
    val autoKey = remember { arrayOfNulls<MusicKey>(1) }    // a key set by itself: the walk goes on, no restart
    val octaveDir = remember { intArrayOf(1) }
    fun currentKey() = MusicKey(settings.scale, pitchIndex, settings.octaveShift)
    fun anyAuto() = settings.scaleAuto || settings.noteAuto || settings.octaveAuto
    fun passEnd(): Int {
        val sc = settings.scale
        val period = if (sc.semitones.size < 2) 8 else 2 * (sc.semitones.size - 1) // one note only: rounds of 8
        return period * scalePasses[0]
    }
    // "At the turns": the change may also come at the top, after a way up (the new key then comes
    // down from its own top), not only back at the bottom. Counted in ways up or down (1 to 3).
    val turnHalves = remember { intArrayOf(kotlin.random.Random.nextInt(1, 4)) }
    /** The key changes now (before the next note): the walk has come far enough. */
    val freePhrases = remember { intArrayOf(kotlin.random.Random.nextInt(2, 5)) }
    fun freeOn() = settings.freeMelody && settings.scale.semitones.size >= 2
    fun changeDue(): Boolean =
        if (freeOn()) anyAuto() && melody.freePhraseDone(freePhrases[0]) else (if (settings.keyAtTurns && anyAuto()) melody.atTurn(settings.scale, turnHalves[0]) else null) ?: (scaleStep[0] >= passEnd())
    fun nearChange(): Boolean =
        if (freeOn()) false else (if (settings.keyAtTurns && anyAuto() && settings.scale.semitones.size >= 2) melody.stepsToTurn(settings.scale, turnHalves[0]) <= 4 else null)
            ?: (scaleStep[0] >= passEnd() - 4)
    /** Back to the first note of the scale; nothing planned. */
    fun resetWalk() {
        scaleStep[0] = 0
        melody.reset()
        showLive(null)
        pendingKey[0] = null
        pendingLeadHz = null
    }
    LaunchedEffect(pitchIndex, settings.octaveShift, settings.scale) {
        if (autoKey[0] == currentKey()) { autoKey[0] = null; return@LaunchedEffect } // changed by itself: already walking on
        resetWalk()
        audioManager.frequency = settings.baseHz
    }
    fun onlyListening(): Boolean = isPlaying && !isHolding && SystemClock.uptimeMillis() - lastPressAt[0] >= LISTEN_ONLY_AFTER_MS
    val lastNoteCycle = remember { longArrayOf(0L) }
    fun nextNoteHz(): Double {
        if (changeDue()) {
            val fromTop = if (freeOn()) melody.freeAtTop(settings.scale) else settings.keyAtTurns && anyAuto() && melody.justAtTop(settings.scale)
            val k = pendingKey[0]
            if (k != null && anyAuto() && k != currentKey()) {
                autoKey[0] = k
                settings.scale = k.scale
                pitchIndex = k.pitchIndex
                settings.octaveShift = k.octaveShift
            }
            pendingKey[0] = null
            pendingLeadHz = null
            scaleStep[0] = 0
            scalePasses[0] = kotlin.random.Random.nextInt(2, 5)
            turnHalves[0] = kotlin.random.Random.nextInt(1, 4)
            freePhrases[0] = kotlin.random.Random.nextInt(2, 5)
            melody.reset(fromTop, settings.scale) // the new key starts from its first note, or from its top after a way up
        }
        scaleStep[0]++
        melody.style = settings.improvStyle
        val semi = if (freeOn()) melody.nextFree(settings.scale) else melody.next(
            settings.scale,
            if (settings.listenRichMusic && onlyListening()) MUSIC_LEVELS else musicLevel.level,
            canUp = settings.octaveShift < OCTAVE_RANGE.last,
            canDown = settings.octaveShift > OCTAVE_RANGE.first,
            nearEnd = nearChange()
        )
        // With its length in the music now, so the staff can write it and show a change of rhythm
        showLive(melody.current?.let { n ->
            val g = noteNear(SystemClock.uptimeMillis())
            if (g == null) n else {
                val change = when {
                    g.mark != 0 -> g.mark
                    lastNoteCycle[0] > 0 && g.cycleMs < lastNoteCycle[0] * 0.9 -> 1
                    lastNoteCycle[0] > 0 && g.cycleMs > lastNoteCycle[0] * 1.1 -> -1
                    else -> 0
                }
                lastNoteCycle[0] = g.cycleMs
                n.copy(rhythm = NoteRhythm(g.cycleMs * playBpm / 60000f, change))
            }
        })
        val hz = settings.baseHz * Math.pow(2.0, semi / 12.0)
        // The next note starts a new key: plan it now, so its leading tone can sound in this note's rest
        if (anyAuto() && changeDue() && pendingKey[0] == null) {
            val k = nextKey(currentKey(), settings.scaleAuto, settings.noteAuto, settings.octaveAuto, settings.harmonicMoves, octaveDir).let { k ->
                // A style keeps to its own scales
                val st = settings.improvStyle
                if (st.scales.isEmpty() || k.scale in st.scales) k
                else k.copy(scale = st.scales.filter { it != settings.scale }.randomOrNull() ?: st.scales.first())
            }
            pendingKey[0] = k
            pendingLeadHz = if (settings.harmonicMoves) k.leadingToneHz else null
        }
        return hz
    }
    // A key tapped on the diagram while playing: the melody goes on from that note of the scale
    // (with nothing planned in between: no figure, no key change already on its way)
    fun jumpToNote(index: Int) {
        melody.jumpTo(settings.scale, index)
        if (pendingKey[0] != null) { pendingKey[0] = null; pendingLeadHz = null; scaleStep[0] = 0 }
    }
    // The player picked another scale, note or octave: the scale starts again from its first note,
    // after a short pause (one beat) so the change is clearly heard and seen as a new start
    var beatStartAt by remember { mutableLongStateOf(0L) }
    var beatRestart by remember { mutableIntStateOf(0) }
    fun restartFromTop() {
        resetWalk()
        musicLevel.reset() // a new scale, note or octave is heard plain first
        if (!isPlaying) return
        val t = SystemClock.uptimeMillis()
        val start = t + timeSignature.pulseMs(playBpm).toLong()
        audioManager.stopTone()
        audioManager.stopTone2()
        restStartedAt = 0L
        setAnchor(GuideAnchor(t, 0L, 0L)) // silence until the new start
        setAnchor(GuideAnchor(start, currentTargetMs, currentRestMs))
        beatInBar = -1
        lastBeatAt = 0L
        beatStartAt = start
        beatRestart++
        lastActivityAt = t
    }
    // A long press on a note of a diagram: that note (in its octave) becomes the starting note, and
    // the scale starts again from it. Only the plain notes can start a scale; a sharp says so.
    fun pickRoot(offset: Int): Boolean {
        val abs = PITCH_SEMITONES[pitchIndex.coerceIn(PITCH_SEMITONES.indices)] + 12 * settings.octaveShift + offset
        val pc = Math.floorMod(abs, 12)
        val idx = PITCH_SEMITONES.indexOf(pc).takeIf { it in 0..6 }
        if (idx == null) {
            android.widget.Toast.makeText(context, R.string.sd_root_plain_only, android.widget.Toast.LENGTH_SHORT).show()
            return false
        }
        val oct = Math.floorDiv(abs, 12).coerceIn(OCTAVE_RANGE)
        if (idx == pitchIndex && oct == settings.octaveShift) { restartFromTop(); return true }
        pitchIndex = idx
        settings.octaveShift = oct
        restartFromTop()
        return true
    }

    // A change of tempo or note: everything stops and the score starts over. While a finger drags
    // the value (pad joystick, tempo slider) the graph stands still and shows the new rhythm across
    // its whole width; on release the music starts again on beat 1, after a short "change" sound.
    var previewWindowMs by remember { mutableLongStateOf(0L) } // the graph's width frozen at the drag's start
    val adjustFrom = remember { longArrayOf(0L, 0L) } // tempo and note length when the drag began
    /** The note and rest as set right now (not as of the last composition). */
    fun liveNoteMs() = (lesson?.targetNoteLength ?: settings.freeNote).durationMs(playBpm)
    fun liveRestMs() = if (settings.noRest) 0L else (settings.restNote ?: lesson?.targetNoteLength ?: settings.freeNote).durationMs(playBpm)
    // What the guide was last set up for, so one change starts over once only
    val rhythmSetup = remember { arrayOf<Any>(listOf(playBpm.toLong(), targetMs, restMs, timeSignature)) }
    fun clearScore() {
        lastResult = null
        history.clear()
        sessionHolds = 0
        sessionAccuracy = 0f
        freeStreak = 0
        freeLevel = 0
    }
    /**
     * Rising notes = faster / longer, falling = slower / shorter, from the scale's root. Soft and in
     * a mid register (G3..G4), three notes of the chord: heard, but never jarring.
     */
    fun playChangeSound(dir: Int) {
        if (!settings.soundEnabled) return
        var root = settings.baseHz
        while (root < 196.0) root *= 2.0
        while (root >= 392.0) root /= 2.0
        val up = doubleArrayOf(root, root * 1.25, root * 1.5)
        val notes = when {
            dir > 0 -> up
            dir < 0 -> up.reversedArray()
            else -> doubleArrayOf(root, root * 1.5)
        }
        audioManager.playSoftChime(notes, gapMs = 90, level = 0.14 * volumeGain(settings.toneVolume).coerceAtLeast(0.5f))
    }
    /**
     * Presses and score cleared, then (if [play]) a change sound and the new rhythm, with no pause:
     * the note sounding now is let finish and the new rhythm starts right where it ends; in a rest,
     * it starts where the next note was due (the next cycle). That moment is the new beat 1. After a
     * drag (nothing playing meanwhile) it starts at once.
     */
    fun restartAfterChange(dir: Int, play: Boolean) {
        val t = SystemClock.uptimeMillis()
        val g = if (play && isPlaying && !adjusting) guideAt(t) else null
        // Musically: the end of the note under way, or the next note's place
        val start = g?.let {
            if (t < it.at) it.at else {
                val cycleStart = it.at + ((t - it.at) / it.cycleMs) * it.cycleMs
                val noteEnd = cycleStart + it.noteMs
                if (t < noteEnd && it.restMs > 0) noteEnd else cycleStart + it.cycleMs
            }
        }?.coerceAtLeast(t + CHANGE_MIN_LEAD_MS) ?: (t + CHANGE_MIN_LEAD_MS)
        if (g == null) { // nothing to let finish: the old wave goes
            audioManager.stopTone()
            audioManager.stopTone2()
            anchors.clear()
        } else {
            // The old rhythm plays on up to the start, then gives way
            while (anchors.isNotEmpty() && anchors.last().at > t) anchors.removeAt(anchors.lastIndex)
        }
        presses.clear()
        runner.reset()
        restStartedAt = 0L
        clearScore()
        musicLevel.reset()
        val noteMs = liveNoteMs()
        val rMs = liveRestMs()
        rhythmSetup[0] = listOf(playBpm.toLong(), noteMs, rMs, settings.timeSignature)
        if (!play) return
        playChangeSound(dir)
        if (!isPlaying) startPlaying(start) else {
            setAnchor(GuideAnchor(start, noteMs, rMs))
            lastActivityAt = t
        }
        beatInBar = -1
        lastBeatAt = 0L
        beatStartAt = start
        beatRestart++
    }
    /** A finger starts dragging the tempo or the note: all quiet, the graph holds still. */
    fun beginAdjust() {
        if (adjusting) return
        adjusting = true
        previewWindowMs = currentWindowMs
        adjustFrom[0] = playBpm.toLong()
        adjustFrom[1] = liveNoteMs()
        isHolding = false
        hapticManager.stop()
        restartAfterChange(0, play = false)
        beatInBar = -1
        lastBeatAt = 0L
    }
    /** The finger lifts: the new rhythm plays from beat 1. */
    fun endAdjust() {
        if (!adjusting) return
        adjusting = false
        previewWindowMs = 0L
        val dir = when {
            playBpm.toLong() != adjustFrom[0] -> if (playBpm > adjustFrom[0]) 1 else -1
            liveNoteMs() != adjustFrom[1] -> if (liveNoteMs() > adjustFrom[1]) 1 else -1
            else -> 0
        }
        restartAfterChange(dir, play = true)
    }
    // Fine-tuning by ear and feel: while the finger still drags (pad joystick or tempo slider), once
    // it rests for a moment the new rhythm plays, from beat 1 after the change sound. Any move stops
    // it again, and the next rest starts it over, clean. Letting go keeps what plays.
    var adjustResumed by remember { mutableStateOf(false) }
    var adjustMoves by remember { mutableIntStateOf(0) }
    /** The finger moved (or the value changed) during a drag. */
    fun adjustMoved() {
        if (adjustResumed && !adjusting) {
            adjustResumed = false
            beginAdjust()
        }
        adjustMoves++
    }
    /** The finger lifts: plays from beat 1 now, unless it already plays from a rest. */
    fun adjustDone() {
        if (adjusting) endAdjust()
        adjustResumed = false
    }
    LaunchedEffect(adjusting, adjustMoves) {
        if (!adjusting) return@LaunchedEffect
        delay(ADJUST_REST_MS)
        adjustResumed = true
        endAdjust()
    }
    LaunchedEffect(settings.instrument) { audioManager.instrument = settings.instrument }
    // What the notification shows while playing in the background: the scale and its root, the
    // rhythm, and the note sounding now (read by the service at each redraw)
    val npScale = if (settings.scale == Scale.NONE) "" else
        noteNameFrom(pitchIndex, 0) + settings.octaveNumber + " " + stringResource(settings.scale.nameRes)
    val npNote = stringResource(targetNote.nameRes)
    val npCurrent = liveNote?.semi?.let { noteNameFrom(pitchIndex, it) }
    SideEffect {
        BackgroundPlayback.now = NowPlaying(playBpm, timeSignature.label, npNote, npScale, npCurrent, demoMode)
    }
    // An aid that no longer fades comes back in full
    Aid.entries.forEach { a ->
        val fades = a in settings.fadingAids
        LaunchedEffect(a, fades) { if (!fades) fader.restore(a) }
    }
    val soundLevel = fader.level(Aid.SOUND)
    val vibLevel = fader.level(Aid.VIBRATION)
    LaunchedEffect(settings.vibrationStrength, vibLevel) {
        hapticManager.strength = (settings.vibrationStrength / 100f * vibLevel).coerceAtLeast(0.1f)
    }
    LaunchedEffect(settings.toneVolume, soundLevel) { audioManager.toneLevel = volumeGain(settings.toneVolume) * soundLevel }

    // Tempo applies once the slider / buttons rest; until then the old tempo keeps playing
    LaunchedEffect(pendingBpm) {
        if (pendingBpm != playBpm) {
            delay(TEMPO_SETTLE_MS)
            playBpm = pendingBpm
        }
    }
    LaunchedEffect(playBpm, targetNote) { fader.reset() } // new tempo or note: every aid in full again

    // The accompaniment (each part with its own button): chords of the scale, one a bar, and a
    // groove of wooden percussion, both on the metronome's beats (Accompaniment.kt)
    val chordPicker = remember { ChordPicker() }
    val woodCache = remember { HashMap<WoodHit, FloatArray>() }
    fun wood(hit: WoodHit, level: Float) {
        if (level <= 0f) return
        val base = woodCache.getOrPut(hit) { renderWoodHit(audioManager.outputRate, hit, 1f, hit.ordinal + 3) }
        audioManager.playBuffer(if (level == 1f) base else FloatArray(base.size) { base[it] * level })
    }
    fun accompany(pulse: Int, bar: Int, pulseMs: Double) {
        if (!systemSoundOn()) return
        val level = volumeGain(settings.toneVolume) * fader.level(Aid.SOUND)
        val style = settings.improvStyle
        if (settings.accompDrums) {
            val drums = level * (if (style.softDrums) 0.6f else 1f)
            val hit = grooveAt(timeSignature, pulse, style)
            if (hit != null) wood(hit, drums * (if (hit == WoodHit.LOG && pulse != 0) 0.75f else 1f))
            val half = (pulseMs / 2).toLong()
            val lastPulse = pulse == timeSignature.pulsesPerBar - 1
            if (style.busyDrums && pulseMs >= 200) {
                // A busy style: a shaker on every half beat, and a kick before the 3rd beat of 4/4
                val kick = timeSignature == TimeSignature.FOUR_FOUR && pulse == 1
                scope.launch { delay(half); if (isPlaying && !adjusting) wood(if (kick) WoodHit.LOG else WoodHit.SHAKER, drums * (if (kick) 0.7f else 1f)) }
            } else if (style.softDrums) {
                // A soft style: no fill, no shaker
            } else if (bar % 4 == 0 && lastPulse && pulseMs >= 220) {
                // The end of every 4th bar: a little fill on the wood block
                scope.launch { delay(half); if (isPlaying && !adjusting) wood(WoodHit.BLOCK, drums * 0.8f) }
            } else if (timeSignature != TimeSignature.SIX_EIGHT && pulseMs >= 280) {
                scope.launch { delay(half); if (isPlaying && !adjusting) wood(WoodHit.SHAKER, drums) }
            }
        }
        if (settings.accompChords && pulse == 0) {
            val chord = chordPicker.next(settings.scale, liveNote?.semi, Math.floorMod(bar - 1, 4), style)
            val root = settings.baseHz
            val ms = (pulseMs * timeSignature.pulsesPerBar).toLong()
            scope.launch(Dispatchers.Default) { audioManager.playBuffer(renderChord(audioManager.outputRate, root, chord, ms, level)) }
        }
    }

    // Beat clock: scheduled on absolute times so it never drifts
    LaunchedEffect(isPlaying) { if (!isPlaying) beatInBar = -1 } // next start begins on beat 1
    LaunchedEffect(timeSignature) { beatInBar = -1 }
    LaunchedEffect(isPlaying, playBpm, timeSignature, beatRestart, adjusting) {
        if (!isPlaying || adjusting) return@LaunchedEffect // a change being dragged: the beat waits for the release
        val interval = timeSignature.pulseMs(playBpm)
        val now = SystemClock.uptimeMillis()
        // Continue the pulse across tempo changes instead of restarting it; after a new start from
        // the top of the scale it waits for that start
        val first = when {
            beatStartAt > now -> beatStartAt.toDouble()
            lastBeatAt > 0 && beatInBar >= 0 && lastBeatAt + interval > now -> lastBeatAt + interval
            // A fresh start: on the guide's own grid, so the clicks and the notes are one. (Play by a
            // press puts the guide at the moment of the touch, a little before this runs: then
            // beat 1 is that moment, not a few frames later.)
            else -> guideAt(now)?.let { a ->
                val since = (now - a.at).toDouble()
                val k = kotlin.math.floor(since / interval)
                a.at + (if (since - k * interval < interval * 0.3) k else k + 1) * interval
            } ?: now.toDouble()
        }
        var n = 0
        var bar = 0
        while (true) {
            val at = (first + n * interval).toLong()
            delay(at - SystemClock.uptimeMillis())
            lastBeatAt = at
            beatInBar = (beatInBar + 1) % timeSignature.pulsesPerBar
            val accent = timeSignature.accents[beatInBar]
            beatTick++
            // The metronome button mutes the click; the note button mutes only the held note. While
            // the pad is used as a joystick everything waits.
            if (beatInBar == 0) bar++
            if (adjusting) { n++; continue }
            // Into the fog, stage by stage: quieter, then only beat 1, then beat 1 of every other bar
            val clickStage = fader.stage(Aid.METRONOME)
            val clickHere = when (clickStage) {
                0, 1 -> true
                2 -> beatInBar == 0
                3 -> beatInBar == 0 && bar % 2 == 1
                else -> false
            }
            if (clickHere && settings.beatSound) audioManager.playClick(beatLevel() * volumeGain(settings.clickVolume), accent)
            if (settings.accompChords || settings.accompDrums) accompany(beatInBar, bar, interval)
            if (vibOn() && (fader.stage(Aid.VIBRATION) < 3 || beatInBar == 0)) hapticManager.tick(accent)
            n++
        }
    }

    // Ripple ring on each beat (the circle itself never moves)
    LaunchedEffect(beatTick) {
        if (beatTick > 0) {
            ripple.snapTo(0f)
            val rippleMs = (60000 * 0.8f / playBpm).toInt().coerceIn(150, 900) // follows the tempo
            ripple.animateTo(1f, animationSpec = tween(durationMillis = rippleMs, easing = LinearOutSlowInEasing))
        }
    }

    // Idle for a while: show the hint again and bring the full beat back
    LaunchedEffect(lastInteractionAt, isHolding) {
        if (isHolding) return@LaunchedEffect
        delay(IDLE_RESET_MS)
        hintVisible = true
        holdsSinceHint = 0
        fader.reset()
    }

    // Vibration for a hold, from [from] on: each cycle of the note's length swells from weak to
    // strong and starts over, together with the ring, the fill and the tone (see startHold).
    // In demo mode the motor is left to the guide's cue.
    fun startHoldHaptics(from: Long) {
        if (!vibOn() || demoMode || fader.stage(Aid.VIBRATION) >= 2) return // stage 2 on: only the taps
        hapticManager.startHold(startTime, holdTarget(), playFrom = from)
    }

    // Tempo or note changed during a hold (e.g. by sliding on the pad): the vibration follows
    LaunchedEffect(playBpm, timeSignature, targetNote) {
        if (isHolding) startHoldHaptics(SystemClock.uptimeMillis())
    }

    // A note longer than the bar can't be picked: fall back to the longest one that fits
    LaunchedEffect(timeSignature) {
        if (!timeSignature.fits(freeNote)) freeNote = NoteLength.entries.last { timeSignature.fits(it) }
    }

    // Left playing with no press and no change for a while: stop by itself
    LaunchedEffect(lastActivityAt, isPlaying, isHolding) {
        if (!isPlaying || isHolding) return@LaunchedEffect
        delay(settings.autoStopSec * 1000L)
        if (BackgroundPlayback.active) return@LaunchedEffect // in the background it plays until stopped from the notification
        stopPlaying()
    }

    // The clock ticks once per frame while there is something to show
    LaunchedEffect(isPlaying, isHolding, stopAt) {
        while (isPlaying || isHolding || SystemClock.uptimeMillis() < stopAt) {
            withFrameMillis { }
            clock.longValue = SystemClock.uptimeMillis()
        }
    }

    // With no music the graph stands still, but the running man doesn't: he goes to the edge and
    // waits there (until he sits down, after a while)
    LaunchedEffect(settings.practiceRunner, isPlaying, screenOn) {
        if (!settings.practiceRunner || isPlaying || !screenOn) return@LaunchedEffect
        delay(16)
        while (!runner.settled) {
            withFrameMillis { }
            runnerClock.longValue = SystemClock.uptimeMillis()
        }
        runnerClock.longValue = SystemClock.uptimeMillis()
    }

    // Hold feedback: within each cycle the tone starts soft and swells, then starts over
    LaunchedEffect(isHolding) {
        var lap = 0
        while (isHolding) {
            withFrameMillis { }
            val p = (SystemClock.uptimeMillis() - startTime).toFloat() / holdTarget()
            if (p.toInt() != lap) { // a new cycle: the note sounds again
                lap = p.toInt()
                if (!demoMode) audioManager.strike() else audioManager.strike2()
            }
            val swell = 0.05f + 0.45f * (p - floor(p)) // tone + click stays within range
            // In imitate mode the first voice plays the guide's cues: the hold sounds on the second one
            if (!demoMode) audioManager.updateVolume(swell) else audioManager.updateVolume2(swell * 0.7f)
        }
    }

    // A rest that doesn't fit the bar can't be picked: back to "same as the note"
    LaunchedEffect(timeSignature) {
        restChoice?.let { if (!timeSignature.fits(it)) restChoice = null }
    }

    // While playing, a change to the rhythm is heard and seen right away, on the beat: a new
    // tempo or meter restarts the beat, so the guide restarts with it; a new note, rest or mode
    // starts on the next beat. The wave ahead on the graph is redrawn with the new values.
    val beatSetup = remember { arrayOf<Any>(playBpm to timeSignature) }
    // A tempo dragged while playing is retimed on the spot (retimeLive): this effect leaves it be
    val retimedRhythm = remember { arrayOf<Any?>(null) }
    LaunchedEffect(demoMode, targetMs, restMs, timeSignature) {
        val setup = playBpm to timeSignature
        if (retimedRhythm[0] == listOf(playBpm.toLong(), targetMs, restMs, timeSignature)) {
            retimedRhythm[0] = null
            beatSetup[0] = setup
            return@LaunchedEffect
        }
        val beatRestarted = beatSetup[0] != setup
        beatSetup[0] = setup
        // A new tempo, note, rest or meter (by a button or a chip): the score starts over and, while
        // playing, so does the music, from beat 1 after the change sound. Being dragged: on release.
        val rhythm = listOf(playBpm.toLong(), targetMs, restMs, timeSignature)
        @Suppress("UNCHECKED_CAST") val before = rhythmSetup[0] as List<Any>
        if (rhythm != before) {
            if (adjusting) return@LaunchedEffect
            val dir = when {
                playBpm.toLong() != before[0] -> if (playBpm > before[0] as Long) 1 else -1
                targetMs != before[1] -> if (targetMs > before[1] as Long) 1 else -1
                else -> 0
            }
            restartAfterChange(dir, play = isPlaying)
            return@LaunchedEffect
        }
        if (!isPlaying || adjusting) return@LaunchedEffect
        val t = SystemClock.uptimeMillis()
        lastActivityAt = t
        val nextBeat = (lastBeatAt + timeSignature.pulseMs(playBpm)).toLong()
        val onBeat = !beatRestarted && lastBeatAt > 0 && nextBeat >= t && nextBeat - t < 2000
        setAnchor(GuideAnchor(if (onBeat) nextBeat else t, targetMs, restMs))
    }
    /**
     * A new tempo while playing, from a drag on the pad: the number of waves on the graph stays the
     * same (its width is counted in beats), so nothing stops and no new wave starts after the "now"
     * line. The cycle under way plays out, and the next one comes at the new tempo; the score and
     * the presses stay.
     */
    fun retimeLive() {
        val t = SystemClock.uptimeMillis()
        val g = guideAt(t) ?: return
        val start = if (t < g.at) g.at else g.at + ((t - g.at) / g.cycleMs + 1) * g.cycleMs
        while (anchors.isNotEmpty() && anchors.last().at > t) anchors.removeAt(anchors.lastIndex)
        val noteMs = liveNoteMs()
        val rMs = liveRestMs()
        val rhythm = listOf(playBpm.toLong(), noteMs, rMs, settings.timeSignature)
        rhythmSetup[0] = rhythm
        retimedRhythm[0] = rhythm
        setAnchor(GuideAnchor(start, noteMs, rMs))
        lastActivityAt = t
        beatInBar = -1
        lastBeatAt = 0L
        beatStartAt = start
        beatRestart++
    }
    // Imitate mode: the rhythm changes by itself, in phrases (RhythmVary.kt). Bars are planned far
    // enough ahead that each change comes in from the graph's right edge, in its own color.
    val varyOn = isPlaying && demoMode && settings.rhythmVary && !adjusting
    val varied = remember { booleanArrayOf(false) }
    LaunchedEffect(varyOn, playBpm, timeSignature, targetMs, restMs) {
        if (!varyOn) {
            // Turned off while playing: from the next beat on, the chosen note again
            if (varied[0] && isPlaying && !adjusting && lastBeatAt > 0) {
                val t = SystemClock.uptimeMillis()
                var next = lastBeatAt + timeSignature.pulseMs(playBpm)
                while (next < t) next += timeSignature.pulseMs(playBpm)
                setAnchor(GuideAnchor(next.toLong(), targetMs, restMs))
            }
            varied[0] = false
            return@LaunchedEffect
        }
        val vary = RhythmVary(timeSignature, playBpm, targetMs, restMs)
        val pulse = timeSignature.pulseMs(playBpm)
        val barMs = pulse * timeSignature.pulsesPerBar
        var next = -1.0 // beat 1 of the next bar to plan
        while (true) {
            // The bars are the metronome's: read from the beat every time, so that if the beat starts
            // again (a change, a restart) the plan moves onto its new grid instead of drifting off it
            if (lastBeatAt > 0L && beatInBar >= 0) {
                val barStart = lastBeatAt - beatInBar * pulse
                val off = Math.floorMod((next - barStart).toLong(), barMs.toLong().coerceAtLeast(1L))
                if (next < 0 || (off > 20 && off < barMs - 20)) {
                    next = barStart + barMs
                    while (next < SystemClock.uptimeMillis()) next += barMs
                }
            }
            val ahead = (1f - GRAPH_NOW_AT) * currentWindowMs + barMs
            while (next >= 0 && next < SystemClock.uptimeMillis() + ahead) {
                vary.nextBar(next).forEach { setAnchor(it) }
                varied[0] = true
                next += barMs
            }
            delay(pulse.toLong().coerceAtLeast(50L))
        }
    }
    LaunchedEffect(demoMode) { // each mode starts with a clean slate
        lastResult = null
        history.clear()
        restStartedAt = 0L
    }

    // The guide: note, rest, note... on its own clock while playing, drawn behind the graph. In
    // demo mode the app also plays it: the opposite of the hold feedback, one short cue
    // (vibration, tone, flash) exactly where each note starts, and nothing in between.
    val newestAnchor = anchors.lastOrNull()
    LaunchedEffect(newestAnchor, isPlaying, adjusting) {
        if (newestAnchor == null || !isPlaying || adjusting) { // Stop (or a change being dragged) silences the guide at once
            guideRunning = false
            return@LaunchedEffect
        }
        guideRunning = true
        try {
            while (true) {
                // The next note start: in the stretch in force now, or the first note of the one queued after it
                val t = SystemClock.uptimeMillis()
                val current = guideAt(t)
                val queued = anchors.firstOrNull { it.at > t && it.active }
                var at = current?.nextNoteStart(t + 1) ?: Long.MAX_VALUE
                var g = current
                if (queued != null && queued.at <= at) {
                    at = queued.at
                    g = queued
                }
                if (g == null) break
                delay(at - SystemClock.uptimeMillis())
                val noteMs = g.noteMs
                if (adjusting) continue // the pad is being used as a joystick: the guide is silent meanwhile
                // Optional, in both modes: a sound where the guide's note ends and its rest begins
                if (systemSoundOn() && settings.restSound && g.restMs > 0) scope.launch {
                    delay(noteMs)
                    if (isPlaying && !adjusting) audioManager.playRestCue(settings.restPitch, volumeGain(settings.restVolume) * fader.level(Aid.SOUND), autoHz = settings.baseHz)
                }
                if (demoMode) {
                    if (vibOn()) hapticManager.cue()
                    val hz = nextNoteHz() // the scale walks on (and the diagram with it) even when the sound has faded
                    if (systemSoundOn()) {
                        audioManager.frequency = hz
                        audioManager.startTone(0.4f)
                        // Every instrument sounds for the whole note: a sustained one (pure tone,
                        // violin, organ...) is held to its end, with a hair of silence before the
                        // rest so that the next note is heard as a new one
                        val myNote = ++guideNoteSerial
                        val soundMs = (noteMs - minOf(40L, noteMs / 8)).coerceAtLeast(60L)
                        scope.launch {
                            delay(soundMs)
                            if (guideNoteSerial == myNote) audioManager.stopTone() // a newer note isn't cut short
                        }
                    }
                    // No flash when note and rest are too quick to tell apart: it would only flicker
                    if (lightOn() && noteMs >= LIGHT_BLUR_MS && g.restMs >= LIGHT_BLUR_MS) scope.launch {
                        flash.snapTo(1f)
                        // A quick note: a shorter flash, so one doesn't run into the next
                        flash.animateTo(0f, animationSpec = tween(durationMillis = minOf(350L, noteMs * 6 / 10).coerceAtLeast(60L).toInt()))
                    }
                }
                // Harmonic moves: in the rest before a new key, a soft leading tone that resolves
                // into its first note (read after this note was taken, so the plan made on it counts)
                val lead = pendingLeadHz
                val leadAfter = noteMs + g.restMs / 3
                if (lead != null && systemSoundOn()) scope.launch {
                    delay(leadAfter)
                    if (isPlaying && !adjusting && pendingLeadHz == lead) {
                        audioManager.playSoftChime(doubleArrayOf(lead), level = 0.12 * fader.level(Aid.SOUND))
                    }
                }
            }
        } finally {
            guideRunning = false
        }
    }

    /**
     * How far through a rest we are at [t], 0..1, or -1 when not resting. In demo mode it is the
     * guide's rest; otherwise the rest that starts when the player lets go.
     */
    fun restProgress(t: Long): Float {
        val g = if (demoMode && guideRunning) guideAt(t) else null
        return when {
            g != null -> {
                val pos = if (t >= g.at) (t - g.at) % g.cycleMs else 0L
                if (pos >= g.noteMs) (pos - g.noteMs).toFloat() / g.restMs else -1f
            }
            !isHolding && restStartedAt > 0 && t < restEndsAt -> (t - restStartedAt).toFloat() / (restEndsAt - restStartedAt)
            else -> -1f
        }
    }

    // The practice panel leaves after a few seconds without a press
    LaunchedEffect(lastInteractionAt, isHolding) {
        if (isHolding) return@LaunchedEffect
        delay(PANEL_HIDE_MS)
        panelShown = false
        panelDismissed = false
    }

    // What the panel's big counter shows (reads the clock: evaluated by the panel, not here)
    val readout = remember {
        {
            val t = clock.longValue
            val g = if (demoMode && guideRunning) anchors.lastOrNull { it.at <= t }?.takeIf { it.active } else null
            when {
                isHolding -> {
                    val held = (t - startTime).coerceAtLeast(0)
                    val p = held.toFloat() / holdTarget()
                    when {
                        p > 1f + GOOD_WINDOW -> PanelReadout(held / 100, holdTarget(), R.string.too_long, OverRed)
                        p >= 1f - GOOD_WINDOW -> PanelReadout(held / 100, holdTarget(), R.string.release_now, ReleaseGreen)
                        else -> PanelReadout(held / 100, holdTarget(), R.string.holding, RingBlue)
                    }
                }
                g != null && t >= g.at -> { // demo: where the guide is in its cycle
                    val pos = (t - g.at) % g.cycleMs
                    if (pos < g.noteMs) PanelReadout(pos / 100, g.noteMs, R.string.panel_note, RingBlue)
                    else PanelReadout((pos - g.noteMs) / 100, g.restMs, R.string.panel_rest, RestGray)
                }
                restStartedAt > 0 && t < restEndsAt ->
                    PanelReadout((t - restStartedAt).coerceAtLeast(0) / 100, restEndsAt - restStartedAt, R.string.panel_rest, RestGray)
                else -> PanelReadout(0, currentTargetMs, R.string.press_and_hold, RingBlue)
            }
        }
    }

    /**
     * A note starts: from the pad, or from the microphone ([fromMic]: a sound began). Returns
     * whether this press started the guide (it was stopped).
     */
    fun holdBegin(pressedAt: Long, fromMic: Boolean): Boolean {
        lastPressAt[0] = pressedAt
        holdTargetMs = if (isPlaying && demoMode && settings.rhythmVary) noteNear(pressedAt)?.noteMs ?: 0L else 0L
        val micPress = fromMic
        isHolding = true
        startTime = pressedAt
        lastInteractionAt = pressedAt
        panelShown = true
        // Pressing while stopped starts playing, with this press as beat 1. While
        // playing, the guide keeps its own time and the press shows against it.
        val pressStartedGuide = !isPlaying
        if (pressStartedGuide) startPlaying(pressedAt) else lastActivityAt = pressedAt
        presses.add(PressMark(pressedAt, null, null))
        runner.press(pressedAt, guideAt(pressedAt))
        while (presses.size > 40) presses.removeAt(0)
        pressSolo = !isPlaying || beatLevel() == 0f || !settings.beatSound // no audible beat
        pressBarPulse = if (!pressStartedGuide && isPlaying && lastBeatAt > 0 && beatInBar >= 0) {
            val pulse = timeSignature.pulseMs(playBpm)
            val ahead = ((pressedAt - lastBeatAt) / pulse).roundToInt() // nearest pulse
            (beatInBar + ahead) % timeSignature.pulsesPerBar
        } else 0 // without the beat, a hold starts a bar
        pressOnsetError = if (pressStartedGuide) 0f else if (isPlaying && lastBeatAt > 0) {
            val interval = timeSignature.pulseMs(playBpm).toFloat()
            val phase = ((pressedAt - lastBeatAt) % interval) / interval
            min(phase, 1f - phase)
        } else 1f
        if (demoMode) {
            // The player's own press, told apart from the guide's cue by every
            // sense: a bell (not the tone), two light taps (not one firm one),
            // a gold rim (not the white flash)
            if (mySoundOn() && !micPress) { // with the microphone the player is the sound
                audioManager.playTouchSound(settings.touchSound, settings.touchPitch, volumeGain(settings.touchVolume) * fader.level(Aid.SOUND))
                // ...and the held note too, a fifth above the guide's, swelling each cycle
                audioManager.instrument2 = settings.instrument
                audioManager.frequency2 = audioManager.frequency * 1.5
                audioManager.startTone2(0.05f)
            }
            // Two light taps, then a steady buzz for the whole press (once the
            // vibration has faded to "taps only", just the taps)
            if (vibOn()) {
                if (fader.stage(Aid.VIBRATION) < 2) hapticManager.touchAndHold() else hapticManager.touch()
            }
            if (lightOn()) scope.launch {
                touchFlash.snapTo(1f)
                touchFlash.animateTo(0f, animationSpec = tween(durationMillis = 400))
            }
        } else {
            val hz = nextNoteHz() // the scale and its diagram walk on even when the sound has faded
            if (mySoundOn() && !micPress) { // with the microphone the player is the sound (the app's would be heard back)
                audioManager.frequency = hz
                audioManager.startTone(0.05f) // swells from here
            }
        }
        startHoldHaptics(pressedAt)
        heldHz = audioManager.frequency
        return pressStartedGuide
    }

    /** The note ends (finger lifted, or the sound stopped): it is scored. [pitchCents]: how far a sung or played note was off. */
    fun holdFinish(releaseTime: Long, pressStartedGuide: Boolean, pitchCents: Int?) {
        val heldMs = releaseTime - startTime
        isHolding = false
        audioManager.stopTone()
        audioManager.stopTone2()
        hapticManager.endHold()
        lastInteractionAt = SystemClock.uptimeMillis()
        lastActivityAt = lastInteractionAt
        if (heldMs < MIN_HOLD_MS) {
            if (presses.isNotEmpty()) presses.removeAt(presses.lastIndex)
            return
        }
        // The ring now counts the rest down. While playing it ends where the guide's
        // next note starts, so it is empty exactly when the next press is due.
        if (isPlaying) {
            restStartedAt = releaseTime
            restEndsAt = guideAt(releaseTime)
                ?.nextNoteStart(releaseTime + currentRestMs / 4)
                ?: (releaseTime + currentRestMs)
        }
        // Demo mode: a softer, lower version of the press sound marks the release
        if (demoMode && mySoundOn()) audioManager.playTouchSound(settings.touchSound, settings.touchPitch, volumeGain(settings.touchVolume) * fader.level(Aid.SOUND), release = true)

        // The player gets it: let the hint go after a couple of holds
        holdsSinceHint++
        if (holdsSinceHint >= HOLDS_TO_HIDE_HINT) hintVisible = false

        val accuracy = progressManager.calculateAccuracy(holdTarget(), heldMs)
        // Also how far the press was from where the guide's note started
        // (nothing to compare with when this press itself started the guide)
        val onsetMs = if (pressStartedGuide) null else {
            guideAt(startTime)?.let { startTime - it.nearestNoteStart(startTime) }
        }
        val result = HoldResult(heldMs, holdTarget(), accuracy, onsetMs)
        if (presses.isNotEmpty()) {
            presses[presses.lastIndex] = PressMark(startTime, releaseTime, result.ratio)
        }
        lastResult = result
        val inBand = releaseCoach.onRelease(result.ratio)
        releaseHit = inBand
        scope.launch {
            releaseFlash.snapTo(1f)
            releaseFlash.animateTo(0f, animationSpec = tween(durationMillis = 450))
        }
        goodRun = if (inBand) goodRun + 1 else 0
        runner.release(releaseTime, result.ratio, inBand, goodRun)
        sessionHolds++
        sessionAccuracy += accuracy
        history.add(result)
        if (history.size > HISTORY_SIZE) history.removeAt(0)

        // Optional: on the beat and the right length, fade the click so they carry the rhythm
        // Optional: on the beat and the right length, the chosen aids fade so the
        // player carries the rhythm; losing it brings them back for a while
        if (isPlaying) {
            val good = accuracy >= 0.8f && pressOnsetError <= ONSET_TOLERANCE
            val fading = settings.fadingAids
            if (fading.isNotEmpty()) fader.onHold(good, fading, settings.fadeAuto, settings.fadePace)
            musicLevel.onHold(good) // the melody opens up as the rhythm settles
        }

        if (lesson == null) {
            val good = accuracy >= 0.8f && (onsetMs == null || abs(onsetMs) <= ONSET_OK_MS * 2)
            if (good) {
                freeStreak++
                settings.freeStars = settings.freeStars + 1
                if (freeStreak == fibonacciMilestone(freeLevel)) {
                    freeLevel++
                    bonusStars = freeStreak
                    bonusLevel = freeLevel
                    settings.freeStars = settings.freeStars + freeStreak
                    // The excitement grows with every milestone: a longer, quicker run of
                    // notes, then the buzz, then more stars flying out
                    if (soundEnabled) {
                        val count = (2 + freeLevel).coerceAtMost(9)
                        audioManager.playChime(
                            DoubleArray(count) { Scale.MAJOR.hz(523.25, it) },
                            gapMs = (110 - freeLevel * 8).coerceAtLeast(55),
                            level = (0.18 + 0.02 * freeLevel).coerceAtMost(0.3)
                        )
                    }
                    if (vibrationEnabled && freeLevel >= 3) hapticManager.celebrate()
                    scope.launch {
                        bonusBurst.snapTo(0f)
                        bonusBurst.animateTo(1f, animationSpec = tween(durationMillis = 900 + 120 * freeLevel.coerceAtMost(6)))
                    }
                }
            } else {
                freeStreak = 0
                freeLevel = 0
            }
        }

        lesson?.let { l ->
            val starsBefore = lessonProgress?.stars ?: 0
            val updated = progressManager.recordAttempt(l.id, accuracy, solo = pressSolo)
            lessonProgress = updated
            if (updated.stars > starsBefore) {
                celebrateStars = updated.stars
                audioManager.playChime(doubleArrayOf(523.25, 659.25, 783.99, 1046.50)) // C E G C
                if (vibrationEnabled) hapticManager.celebrate()
            }
        }
        lastPitchCents = pitchCents
    }

    // The microphone as the pad: a sound starting is a press, its end the release (and its pitch is
    // checked against the note it should be). Listens only while on, allowed and on screen.
    var micHolding by remember { mutableStateOf(false) }
    var micStartedGuide by remember { mutableStateOf(false) }
    val onMicStart by rememberUpdatedState { t: Long ->
        if (!isHolding && !adjusting) {
            micStartedGuide = holdBegin(t, fromMic = true)
            micHolding = true
        }
    }
    val onMicEnd by rememberUpdatedState { t: Long, hz: Double? ->
        if (micHolding) {
            micHolding = false
            val cents = if (settings.pitchCheck && hz != null && heldHz > 0.0 && !demoMode) MicInput.centsOff(hz, heldHz) else null
            holdFinish(t, micStartedGuide, cents)
        }
    }
    val micActive = settings.micInput && micGranted && screenOn
    DisposableEffect(micActive) {
        val mic = if (micActive) MicInput(onStart = { onMicStart(it) }, onEnd = { t, hz -> onMicEnd(t, hz) }) else null
        mic?.sensitivityDb = settings.micSensitivity.toFloat()
        mic?.profile = settings.micProfile
        mic?.start()
        micRef[0] = mic
        onDispose {
            mic?.stop()
            micRef[0] = null
            if (micHolding) {
                // The microphone went off mid-sound: that sound isn't a note (left open, it was
                // painted on the graph as one endless press)
                micHolding = false
                isHolding = false
                if (presses.isNotEmpty() && presses.last().to == null) presses.removeAt(presses.lastIndex)
                audioManager.stopTone()
                audioManager.stopTone2()
                hapticManager.endHold()
            }
        }
    }
    // Nothing held: no press may stay open on the graph (it would show as one endless yellow press)
    LaunchedEffect(isHolding) {
        if (!isHolding) {
            for (i in presses.indices.reversed()) if (presses[i].to == null) presses.removeAt(i)
        }
    }
    LaunchedEffect(settings.micSensitivity) { micRef[0]?.sensitivityDb = settings.micSensitivity.toFloat() }
    // Another kind of sound, or a new calibration: the microphone listens for it at once
    val micProfileNow = settings.micProfile
    LaunchedEffect(micProfileNow?.encode(), settings.micSource) { micRef[0]?.profile = micProfileNow }

    // Every button answers its press with a soft tap and a short buzz (as the sound and vibration
    // toggles allow), so a press is felt and heard, not only seen
    val tapFeedback: () -> Unit = remember {
        {
            if (settings.soundEnabled) audioManager.playTap()
            if (settings.vibrationEnabled) hapticManager.vibrate(12, 90)
        }
    }
    // A tempo or note value changed by a slide (pad joystick, tempo slider, graph): the same tap
    // as the buttons, one per step (not faster than a tap can be told apart)
    val lastChangeTick = remember { longArrayOf(0L) }
    val stepFlash = remember { Animatable(0f) }
    fun changeTick() {
        val t = SystemClock.uptimeMillis()
        if (t - lastChangeTick[0] < CHANGE_TICK_GAP_MS) return
        lastChangeTick[0] = t
        tapFeedback()
    }
    /**
     * One step of tempo on a drag: heard (a short note, higher the faster the new tempo), felt (a
     * crisp buzz) and seen (the pad's ring flashes gold), so every change registers without looking.
     */
    fun tempoStepTick(bpm: Int) {
        val t = SystemClock.uptimeMillis()
        if (t - lastChangeTick[0] < CHANGE_TICK_GAP_MS) return
        lastChangeTick[0] = t
        if (settings.soundEnabled) {
            val hz = 440.0 * Math.pow(2.0, ((bpm - Tempo.MIN).toDouble() / (Tempo.MAX - Tempo.MIN)) * 2.0) // A4..A6 over the tempo range
            audioManager.playChime(doubleArrayOf(hz), gapMs = 0, level = 0.12)
        }
        if (settings.vibrationEnabled) hapticManager.vibrate(18, 200)
        scope.launch {
            stepFlash.snapTo(1f)
            stepFlash.animateTo(0f, animationSpec = tween(durationMillis = 250))
        }
    }
    // A slide that has reached the end of what can change (the slowest/fastest tempo, the
    // shortest/longest note): a dull double knock, a double buzz and a red flash of the pad's ring,
    // like hitting a wall. Once per arrival; held against the wall it knocks again only now and then.
    val limitFlash = remember { Animatable(0f) }
    val lastLimitAt = remember { longArrayOf(0L) }
    fun limitHit() {
        val t = SystemClock.uptimeMillis()
        if (t - lastLimitAt[0] < LIMIT_REPEAT_MS) return
        lastLimitAt[0] = t
        if (settings.soundEnabled) audioManager.playChime(doubleArrayOf(130.81, 98.0), gapMs = 80, level = 0.3)
        if (settings.vibrationEnabled) scope.launch {
            hapticManager.vibrate(35, 255)
            delay(90)
            hapticManager.vibrate(35, 255)
        }
        scope.launch {
            limitFlash.snapTo(1f)
            limitFlash.animateTo(0f, animationSpec = tween(durationMillis = 500))
        }
    }
    CompositionLocalProvider(LocalTap provides tapFeedback) {
    Box(Modifier.fillMaxSize()) {
        // The layout follows the room it has: upright on a phone; on a short screen (split screen,
        // a small window) the controls scroll and the pad shrinks so the graph always shows; lying
        // sideways (landscape) the controls stand on one side and the pad and graph on the other.
        BoxWithConstraints(
            modifier = Modifier
                .fillMaxSize()
                .background(MaterialTheme.colorScheme.background)
                .safeDrawingPadding() // keep clear of status and navigation bars
                .padding(16.dp)
        ) {
            val landscape = maxWidth > maxHeight && maxHeight < 600.dp
            val compact = !landscape && maxHeight < 640.dp
            // How big the pad may be: what is left after the graph (and, upright, the controls)
            val padScale = when {
                landscape -> ((maxHeight - 112.dp - 24.dp) / 300.dp).coerceIn(0.45f, 1f)
                compact -> ((maxHeight - 112.dp - 150.dp) / 300.dp).coerceIn(0.4f, 1f)
                else -> 1f
            }
            val controls: @Composable ColumnScope.() -> Unit = {
                // Top bar: menu, the cue toggles, mode, lessons. A long press on a cue toggle opens its
                // level (and its other setting, if it has one), and whether it fades as you lock in.
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(bottom = 14.dp), // room for the mode button's arrow under the row
                    horizontalArrangement = Arrangement.SpaceEvenly,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    IconButton(onClick = withTap(onOpenMenu), modifier = Modifier.size(40.dp)) {
                        Icon(Icons.Filled.Menu, contentDescription = stringResource(R.string.cd_menu), modifier = Modifier.size(24.dp))
                    }

                    CueToggle(
                        label = stringResource(R.string.cd_sound_toggle) + ": " + stringResource(settings.soundMode.labelRes),
                        onToggle = { settings.soundMode = SoundMode.entries[(settings.soundMode.ordinal + 1) % SoundMode.entries.size] },
                        menu = {
                            SoundMode.entries.forEach { m ->
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clickable(onClick = withTap { settings.soundMode = m })
                                        .padding(vertical = 2.dp)
                                ) {
                                    RadioButton(selected = settings.soundMode == m, onClick = withTap { settings.soundMode = m })
                                    Text(stringResource(m.labelRes), fontSize = 14.sp)
                                }
                            }
                            LevelSlider(stringResource(R.string.volume_tone, settings.toneVolume), settings.toneVolume) { settings.toneVolume = it }
                            LevelSlider(stringResource(R.string.volume_rest, settings.restVolume), settings.restVolume) { settings.restVolume = it }
                            LevelSlider(stringResource(R.string.volume_touch, settings.touchVolume), settings.touchVolume) { settings.touchVolume = it }
                            Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(top = 6.dp)) {
                                Column(Modifier.weight(1f)) {
                                    Text(stringResource(R.string.listen_rich), fontSize = 14.sp)
                                    Text(stringResource(R.string.listen_rich_hint), fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                }
                                Switch(checked = settings.listenRichMusic, onCheckedChange = { settings.listenRichMusic = it })
                            }
                            FadeSwitches(settings, Aid.SOUND)
                        }
                    ) {
                        // The note the finger plays: a finger touching, with a note beside it
                        SoundModeIcon(mode = settings.soundMode, level = soundLevel)
                    }

                    CueToggle(
                        label = stringResource(R.string.cd_vibration_toggle),
                        onToggle = { vibrationEnabled = !vibrationEnabled },
                        menu = {
                            if (hapticManager.hasAmplitudeControl) {
                                LevelSlider(stringResource(R.string.vibration_strength_title, settings.vibrationStrength), settings.vibrationStrength, min = 10) {
                                    val v = ((it + 5) / 10) * 10
                                    if (v != settings.vibrationStrength) {
                                        settings.vibrationStrength = v
                                        hapticManager.strength = v / 100f
                                        hapticManager.vibrate(60) // feel it
                                    }
                                }
                            } else {
                                Text(stringResource(R.string.vibration_strength_fixed), fontSize = 14.sp, modifier = Modifier.padding(vertical = 8.dp))
                            }
                            FadeSwitches(settings, Aid.VIBRATION)
                        }
                    ) {
                        Text("⚡", fontSize = 20.sp, modifier = Modifier.alpha(if (vibrationEnabled) 0.35f + 0.65f * vibLevel else 0.3f))
                    }

                    CueToggle(
                        label = stringResource(R.string.cd_light_toggle),
                        onToggle = { lightEnabled = !lightEnabled },
                        menu = {
                            LevelSlider(stringResource(R.string.light_level, settings.lightLevel), settings.lightLevel, min = 10) { settings.lightLevel = it }
                            FadeSwitches(settings, Aid.LIGHT)
                        }
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Lightbulb,
                            contentDescription = null,
                            tint = if (lightEnabled) Color.Yellow.copy(alpha = 0.35f + 0.65f * fader.level(Aid.LIGHT)) else MaterialTheme.colorScheme.surfaceVariant,
                            modifier = Modifier.size(24.dp)
                        )
                    }

                    CueToggle(
                        label = stringResource(R.string.cd_mic),
                        onToggle = {
                            if (!settings.micInput && !micAllowed()) {
                                settings.micInput = true
                                micPermission.launch(Manifest.permission.RECORD_AUDIO)
                            } else {
                                micGranted = micAllowed()
                                settings.micInput = !settings.micInput
                            }
                        },
                        menu = {
                            Text(stringResource(R.string.mic_hint), fontSize = 13.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            if (settings.micInput && !micGranted) {
                                Text(stringResource(R.string.mic_denied), fontSize = 13.sp, color = Miss, modifier = Modifier.padding(top = 4.dp))
                            }
                            MicLevelMeter(micRef, settings.micSensitivity, active = micActive)
                            MicSoundPanel(settings, micRef, active = micActive)
                            Text(stringResource(R.string.mic_sensitivity), fontSize = 14.sp, modifier = Modifier.padding(top = 6.dp))
                            Slider(
                                value = (36 - settings.micSensitivity).toFloat(), // right = more sensitive
                                onValueChange = { settings.micSensitivity = 36 - it.roundToInt() },
                                valueRange = 6f..30f
                            )
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Text(stringResource(R.string.mic_pitch_check), fontSize = 14.sp, modifier = Modifier.weight(1f))
                                Switch(checked = settings.pitchCheck, onCheckedChange = { settings.pitchCheck = it })
                            }
                        }
                    ) {
                        Icon(
                            imageVector = if (settings.micInput) Icons.Filled.Mic else Icons.Filled.MicOff,
                            contentDescription = null,
                            tint = if (micActive) Miss else MaterialTheme.colorScheme.surfaceVariant,
                            modifier = Modifier.size(24.dp)
                        )
                    }

                    CueToggle(
                        label = stringResource(R.string.cd_beat_sound),
                        onToggle = { settings.beatSound = !settings.beatSound },
                        menu = {
                            LevelSlider(stringResource(R.string.volume_click, settings.clickVolume), settings.clickVolume) { settings.clickVolume = it }
                            FadeSwitches(settings, Aid.METRONOME)
                        }
                    ) {
                        Icon(
                            imageVector = MetronomeIcon,
                            contentDescription = null,
                            tint = if (settings.beatSound) MaterialTheme.colorScheme.primary.copy(alpha = 0.35f + 0.65f * beatLevel()) else MaterialTheme.colorScheme.surfaceVariant,
                            modifier = Modifier.size(24.dp)
                        )
                    }

                    ModeButton(demoMode = demoMode, onSelect = { demoMode = it }, vary = settings.rhythmVary, onVary = { settings.rhythmVary = it }, art = settings.melodyArt, onArt = { settings.melodyArt = it })

                    IconButton(onClick = withTap(onOpenLessons), modifier = Modifier.size(40.dp)) {
                        Icon(
                            imageVector = Icons.Filled.School,
                            contentDescription = stringResource(R.string.cd_lessons),
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(24.dp)
                        )
                    }
                }

                // Tempo: value + mark name, meter, and how far the aids have faded
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    // The tempo's dot: a tap opens a vertical slider for any tempo (the text opens it too)
                    Box {
                        TempoDot(bpm = pendingBpm, open = tempoOpen, onClick = withTap { tempoOpen = !tempoOpen })
                        if (tempoOpen) {
                            TempoSliderPopup(
                                bpm = pendingBpm,
                                onDragStart = { beginAdjust() },
                                onChange = {
                                    if (it != playBpm || it != pendingBpm) {
                                        pendingBpm = it
                                        playBpm = it
                                        changeTick()
                                        adjustMoved()
                                    }
                                },
                                onDragEnd = { adjustDone() },
                                onMark = { if (vibrationEnabled) hapticManager.tick(2) },
                                onDismiss = { tempoOpen = false }
                            )
                        }
                    }
                    Text(
                        stringResource(R.string.bpm_label, pendingBpm) + "  ·  " + Tempo.nameFor(pendingBpm),
                        fontSize = 13.sp,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        modifier = Modifier
                            .weight(1f)
                            .clickable(onClick = withTap { tempoOpen = true })
                            .padding(start = 8.dp, top = 6.dp, bottom = 6.dp)
                    )
                    if (currentLesson == null) {
                        Text("★ ${settings.freeStars}", fontSize = 14.sp, color = StarGold, maxLines = 1, modifier = Modifier.padding(end = 4.dp))
                    }
                    TimeSignaturePicker(timeSignature, onSelect = { settings.timeSignature = it })
                    val fading = settings.fadingAids
                    if (isPlaying && fading.isNotEmpty()) {
                        // How deep into the fog, and dots for the good holds toward the next stage
                        val depth = fader.fogDepth(fading)
                        val dots = if (fader.recovering || depth >= 1f) "" else
                            "  " + "●".repeat(fader.runSoFar) + "○".repeat(settings.fadePace.holdsPerStage - fader.runSoFar)
                        Text(
                            when {
                                fader.recovering -> stringResource(R.string.aids_back)
                                depth >= 1f -> stringResource(R.string.aids_off)
                                else -> stringResource(R.string.aids_level, ((1f - depth) * 100).roundToInt())
                            } + dots,
                            fontSize = 13.sp,
                            maxLines = 1,
                            color = if (fader.recovering) com.example.rhythme.ui.theme.Near else ReleaseGreen
                        )
                    }
                }

                // Scale, starting note and octave chips (a tap moves to the next one, a long press opens the
                // choice), then the diagram's own buttons on the same row: piano/guitar, enlarge, hide
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState())
                        .padding(horizontal = 8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    val lockButton: @Composable () -> Unit = {
                        // The lock: shut, the scale, note and octave stay as they are; open, they change by
                        // themselves every few rounds (the ones that were on before the lock, or the scale)
                        val autoOn = settings.scaleAuto || settings.noteAuto || settings.octaveAuto
                        val lockDesc = stringResource(if (autoOn) R.string.cd_lock_auto else R.string.cd_unlock_auto)
                        Box(
                            Modifier
                                .padding(start = 4.dp)
                                .size(30.dp)
                                .clip(CircleShape)
                                .background(if (autoOn) StarGold.copy(alpha = 0.2f) else Color.Transparent)
                                .clickable(onClick = withTap {
                                    if (autoOn) {
                                        settings.savedAuto = listOf(settings.scaleAuto, settings.noteAuto, settings.octaveAuto)
                                        settings.scaleAuto = false
                                        settings.noteAuto = false
                                        settings.octaveAuto = false
                                    } else {
                                        val saved = settings.savedAuto
                                        if (saved.any { it }) {
                                            settings.scaleAuto = saved[0]
                                            settings.noteAuto = saved[1]
                                            settings.octaveAuto = saved[2]
                                        } else settings.scaleAuto = true
                                    }
                                })
                                .semantics { contentDescription = lockDesc },
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                if (autoOn) Icons.Filled.LockOpen else Icons.Filled.Lock,
                                contentDescription = null,
                                tint = if (autoOn) StarGold else Ink.copy(alpha = 0.55f),
                                modifier = Modifier.size(17.dp)
                            )
                        }
                    }
                    // The lock sits on the scale chip's right, whichever way the screen reads
                    val rtl = LocalLayoutDirection.current == LayoutDirection.Rtl
                    if (rtl) lockButton()
                    ScalePicker(
                        settings.scale, settings.scaleAuto, settings.harmonicMoves,
                        free = settings.freeMelody,
                        onFree = { settings.freeMelody = it },
                        onSelect = { settings.scale = it; restartFromTop() },
                        onAuto = { settings.scaleAuto = it },
                        onHarmonic = { settings.harmonicMoves = it },
                        turns = settings.keyAtTurns,
                        onTurns = { settings.keyAtTurns = it }
                    )
                    if (!rtl) lockButton()
                    StartNotePicker(
                        pitchIndex, settings.noteAuto, settings.harmonicMoves,
                        onSelect = { pitchIndex = it; restartFromTop() },
                        onAuto = { settings.noteAuto = it },
                        onHarmonic = { settings.harmonicMoves = it },
                        turns = settings.keyAtTurns,
                        onTurns = { settings.keyAtTurns = it }
                    )
                    OctaveStepper(
                        octave = settings.octaveNumber,
                        canDown = settings.octaveShift > OCTAVE_RANGE.first,
                        canUp = settings.octaveShift < OCTAVE_RANGE.last,
                        onDown = { settings.octaveShift -= 1; restartFromTop() },
                        onUp = { settings.octaveShift += 1; restartFromTop() },
                        auto = settings.octaveAuto,
                        onAuto = { settings.octaveAuto = it },
                        harmonic = settings.harmonicMoves,
                        onHarmonic = { settings.harmonicMoves = it },
                        turns = settings.keyAtTurns,
                        onTurns = { settings.keyAtTurns = it }
                    )
                    // The improvisation's style: choosing one plays the free tune, in a scale of the style
                    StylePicker(settings.improvStyle) { st ->
                        settings.improvStyle = st
                        if (st != ImprovStyle.FREE) {
                            settings.freeMelody = true
                            val sc = st.scaleFor(settings.scale)
                            if (sc != settings.scale && settings.scale != Scale.NONE) settings.scale = sc
                        }
                        restartFromTop()
                    }
                    if (settings.scale != Scale.NONE) {
                        DiagramButtons(
                            visible = settings.scaleDiagram,
                            instrument = settings.instrument,
                            onToggle = { settings.scaleDiagram = !settings.scaleDiagram },
                            onSwitchInstrument = {
                                val all = Instrument.entries
                                settings.instrument = all[(all.indexOf(settings.instrument) + 1) % all.size]
                            },
                            onEnlarge = { showScaleDialog = true }
                        )
                    }
                }

                if (settings.scale != Scale.NONE && settings.scaleDiagram) {
                    ScaleDiagramCard(
                        settings.scale, pitchIndex, settings.octaveShift, liveNote, guitar = settings.diagramGuitar,
                        staff = settings.instrument != Instrument.PIANO && settings.instrument != Instrument.GUITAR,
                        sizeScale = settings.diagramScale,
                        onResize = { settings.diagramScale = it },
                        audio = if (soundEnabled) audioManager else null,
                        baseHz = settings.baseHz,
                        live = isPlaying,
                        onLiveNoteTap = { jumpToNote(it) },
                        onPickRoot = { pickRoot(it) },
                        litKey = settings.diagramLitKey,
                        onEnlarge = { showScaleDialog = true } // a tap off the notes: the enlarged diagram
                    )
                }
                if (showScaleDialog) {
                    ScaleDiagramDialog(
                        settings.scale, pitchIndex, if (soundEnabled) audioManager else null,
                        guitar = settings.diagramGuitar,
                        onGuitarChange = { showGuitar(it) },
                        staff = settings.instrument != Instrument.PIANO && settings.instrument != Instrument.GUITAR,
                        baseHz = settings.baseHz,
                        octave = settings.octaveNumber,
                        octaveShift = settings.octaveShift,
                        live = isPlaying, // playing: show what plays, bigger
                        liveNote = liveNote,
                        onLiveNoteTap = { jumpToNote(it) },
                        onPickRoot = { pickRoot(it) },
                        litKey = settings.diagramLitKey,
                        onLitKeyChange = { settings.diagramLitKey = it },
                        repeat = settings.diagramRepeat,
                        onRepeatChange = { settings.diagramRepeat = it },
                        maxSec = settings.autoStopSec
                    ) { showScaleDialog = false }
                }

                // Transport: << - [play/stop] + >> (a long press on play/stop: when it stops by itself)
                TransportRow(
                    isPlaying = isPlaying,
                    bpm = pendingBpm,
                    onPlayStop = { if (isPlaying) stopPlaying() else startPlaying() },
                    onPrevMark = { pendingBpm = Tempo.previousMark(pendingBpm) },
                    onMinus = { pendingBpm = Tempo.clamp(pendingBpm - Tempo.STEP) },
                    onPlus = { pendingBpm = Tempo.clamp(pendingBpm + Tempo.STEP) },
                    onNextMark = { pendingBpm = Tempo.nextMark(pendingBpm) },
                    autoStopSec = settings.autoStopSec,
                    onAutoStop = { settings.autoStopSec = it; lastActivityAt = SystemClock.uptimeMillis() },
                    backgroundPlay = settings.backgroundPlay,
                    onBackgroundPlay = {
                        settings.backgroundPlay = it
                        // The Stop button lives in a notification: ask to show it (Android 13+)
                        if (it && Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
                            ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED
                        ) notifyPermission.launch(Manifest.permission.POST_NOTIFICATIONS)
                    }
                )

                // Target: lesson banner or the note values, and after a line the rest between notes: a
                // tap on it opens the rests underneath; picking one closes them again
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(if (currentLesson != null) 92.dp else 60.dp)
                        .padding(horizontal = 8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Box(Modifier.weight(1f).fillMaxHeight(), contentAlignment = Alignment.CenterStart) {
                        if (currentLesson != null) {
                            LessonPager(
                                current = currentLesson,
                                currentProgress = lessonProgress,
                                progressManager = progressManager,
                                bpm = playBpm,
                                onChange = onLessonChange
                            )
                        } else {
                            NoteValuePicker(selected = freeNote, timeSignature = timeSignature, onSelect = { freeNote = it; lastResult = null; history.clear() })
                        }
                    }
                    // The rhythm's automatic change (imitate mode), inside the note row like the others
                    if (currentLesson == null && demoMode) {
                        AutoMark(settings.rhythmVary, stringResource(R.string.rhythm_vary)) { settings.rhythmVary = it }
                    }
                    Box(
                        Modifier
                            .padding(horizontal = 6.dp)
                            .width(1.5.dp)
                            .height(34.dp)
                            .background(Ink.copy(alpha = 0.4f))
                    )
                    RestChip(
                        selected = restChoice, noRest = noRest, open = restOpen, onClick = withTap { restOpen = !restOpen },
                        // Drag sideways on it: the rest (the silence between notes) gets longer or shorter,
                        // with the music waiting meanwhile, as on the pad's joystick
                        onDragStart = { beginAdjust() },
                        onDragStep = { dir ->
                            // "No rest" first, then "=", then the rests (the shortest first)
                            val options = listOf<NoteLength?>(null, null) + NoteLength.entries.filter { timeSignature.fits(it) }
                            val i = if (noRest) 0 else if (restChoice == null) 1 else options.indexOf(restChoice)
                            val j = (i + dir).coerceIn(0, options.lastIndex)
                            if (j != i) {
                                noRest = j == 0
                                if (j > 0) restChoice = options[j]
                                adjustMoved()
                            }
                        },
                        onDragEnd = { adjustDone() },
                        sign = sliderSign
                    )
                }
                if (restOpen) {
                    RestPicker(
                        selected = restChoice,
                        noRest = noRest,
                        timeSignature = timeSignature,
                        onSelect = { noRest = false; restChoice = it; restOpen = false },
                        onNoRest = { noRest = true; restOpen = false },
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(44.dp)
                            .padding(horizontal = 8.dp)
                    )
                }
            }
            // The app playing by itself with its picture on: the picture is the whole pad, no rings fill
            fun artOn() = demoMode && isPlaying && settings.melodyArt != ArtStyle.OFF
            val pad: @Composable () -> Unit = {
                Box(Modifier.size(300.dp * padScale), contentAlignment = Alignment.Center) {
                Box(Modifier.requiredSize(300.dp).graphicsLayer { scaleX = padScale; scaleY = padScale }, contentAlignment = Alignment.Center) {
                // Hold pad: progress ring (with the beat glow), outer press/release ring, circle
                val lightStage = fader.stage(Aid.LIGHT)
                val lightLevel = settings.lightLevel / 100f * fader.level(Aid.LIGHT)
                // The flashes at a note's start stay bright longer than the glow: they go last
                val flashLevel = settings.lightLevel / 100f * (if (lightStage >= 3) 0.4f else 1f)
                Box(
                    modifier = Modifier
                        .size(300.dp)
                        .pointerInput(Unit) {
                            // Times come from the touch events themselves (ms-exact), not from when this code
                            // runs, which can lag a frame: that matters for short notes like sixteenths.
                            awaitEachGesture {
                                    val down = awaitFirstDown(requireUnconsumed = false)
                                    val pressedAt = down.uptimeMillis
                                    val pressStartedGuide = holdBegin(pressedAt, fromMic = false)

                                    // Follow the finger until it lifts; leaving the pad doesn't cancel. The first
                                    // direction of the slide picks what it changes: up/down = tempo (up = faster),
                                    // sideways = the hold note in free play (toward the longer notes in the picker).
                                    var releasedAt: Long? = null
                                    var last = down.position
                                    var moved = 0f
                                    var sliding = false
                                    var vertical = true // axis of this slide, fixed once it starts
                                    var liveTempo = false // a tempo drag while playing: the music goes on (retimeLive)
                                    var noteChanged = false // a sideways drag stops the music only once the note really changes
                                    var stepAcc = 0f
                                    var nudge = 0f // travel since the last "it moved" (a trembling finger doesn't count)
                                    val nudgePx = 6.dp.toPx()
                                    val slideStartPx = 36.dp.toPx() // this far before the pad turns into a joystick
                                    val stepPx = 40.dp.toPx() // one tempo mark per 40 dp, like the << >> buttons
                                    val noteStepPx = 50.dp.toPx() // one note value per 50 dp
                                    // Next/previous note value that fits the bar (free play only; a lesson fixes the note)
                                    fun stepNote(dir: Int) {
                                        if (lesson != null) { limitHit(); return } // a lesson fixes the note
                                        val options = NoteLength.entries.filter { settings.timeSignature.fits(it) }
                                        val next = options.getOrNull(options.indexOf(freeNote) + dir) ?: run { limitHit(); return }
                                        if (!noteChanged) { noteChanged = true; beginAdjust() } // more or fewer waves: now it stops
                                        freeNote = next
                                        lastResult = null
                                        history.clear()
                                        changeTick()
                                        adjustMoved()
                                    }
                                    // Jump to the next/previous tempo mark and apply it at once (beat + vibration follow live)
                                    fun jumpMark(dir: Int) {
                                        val next = if (dir > 0) Tempo.nextMark(pendingBpm) else Tempo.previousMark(pendingBpm)
                                        if (next != pendingBpm) {
                                            pendingBpm = next
                                            playBpm = next
                                            tempoStepTick(next)
                                            if (liveTempo) retimeLive() else adjustMoved()
                                        } else limitHit() // already the slowest / fastest
                                    }
                                    // Near the pad's border it keeps jumping on its own (faster the longer it stays)
                                    val edgeRadius = 100.dp.toPx()
                                    var edgeDir = 0
                                    var edgeRepeats = 0
                                    try {
                                        while (true) {
                                            val event = if (sliding && edgeDir != 0) {
                                                withTimeoutOrNull((500L - edgeRepeats * 60).coerceAtLeast(250)) { awaitPointerEvent() }
                                            } else awaitPointerEvent()
                                            if (event == null) { // finger resting at the border: auto-repeat
                                                jumpMark(edgeDir)
                                                edgeRepeats++
                                                continue
                                            }
                                            val change = event.changes.firstOrNull { it.id == down.id } ?: break
                                            if (!change.pressed) {
                                                releasedAt = change.uptimeMillis
                                                change.consume()
                                                break
                                            }
                                            val d = change.position - last
                                            last = change.position
                                            moved += d.getDistance()
                                            // A slide only when the finger clearly travels one way: a press that
                                            // wobbles a little stays a note and changes nothing
                                            val total = change.position - down.position
                                            val ax = kotlin.math.abs(total.x)
                                            val ay = kotlin.math.abs(total.y)
                                            if (!sliding && maxOf(ax, ay) > slideStartPx && maxOf(ax, ay) > 1.6f * minOf(ax, ay)) {
                                                sliding = true
                                                vertical = ay >= ax
                                                // Now a joystick, not a note. Up/down while playing: the tempo changes
                                                // on the go (the graph keeps as many waves), only the press is let go.
                                                // Otherwise everything stops, the wave and the score are cleared, and the
                                                // graph shows the new rhythm until the finger lifts (sideways: once the
                                                // note really changes).
                                                if (vertical && !isPlaying) beginAdjust()
                                                else { // the press is let go (never counted), the music plays on for now
                                                    liveTempo = vertical
                                                    isHolding = false
                                                    if (presses.isNotEmpty() && presses.last().to == null) presses.removeAt(presses.lastIndex)
                                                    audioManager.stopTone2()
                                                    if (!demoMode) audioManager.stopTone()
                                                    hapticManager.stop()
                                                }
                                            }
                                            if (sliding && !liveTempo) {
                                                nudge += d.getDistance()
                                                if (nudge >= nudgePx) { nudge = 0f; adjustMoved() }
                                            }
                                            if (sliding && vertical) {
                                                stepAcc -= d.y // up = faster
                                                val steps = (stepAcc / stepPx).toInt()
                                                if (steps != 0) {
                                                    stepAcc -= steps * stepPx
                                                    repeat(kotlin.math.abs(steps)) { jumpMark(if (steps > 0) 1 else -1) }
                                                }
                                                // Finger resting near the top/bottom border keeps jumping tempo marks
                                                val fromCenter = last - Offset(size.width / 2f, size.height / 2f)
                                                val dist = fromCenter.getDistance()
                                                val lean = if (dist > 0f) -fromCenter.y / dist else 0f
                                                val newDir = if (dist >= edgeRadius && kotlin.math.abs(lean) > 0.5f) (if (lean > 0) 1 else -1) else 0
                                                if (newDir != edgeDir) edgeRepeats = 0
                                                edgeDir = newDir
                                            } else if (sliding) {
                                                stepAcc += d.x * sliderSign // toward the longer notes, as laid out in the picker
                                                val steps = (stepAcc / noteStepPx).toInt()
                                                if (steps != 0) {
                                                    stepAcc -= steps * noteStepPx
                                                    repeat(kotlin.math.abs(steps)) { stepNote(if (steps > 0) 1 else -1) }
                                                }
                                            }
                                            change.consume()
                                        }
                                    } catch (e: kotlinx.coroutines.CancellationException) {
                                        isHolding = false // screen went away mid-hold: silence everything
                                        adjusting = false
                                        adjustResumed = false
                                        if (presses.isNotEmpty()) presses.removeAt(presses.lastIndex)
                                        audioManager.stopTone()
                                        audioManager.stopTone2()
                                        hapticManager.stop()
                                        throw e
                                    }
                                    val releaseTime = releasedAt ?: SystemClock.uptimeMillis()
                                    if (sliding) {
                                        isHolding = false
                                        audioManager.stopTone()
                                        audioManager.stopTone2()
                                        hapticManager.endHold()
                                        lastInteractionAt = SystemClock.uptimeMillis()
                                        lastActivityAt = lastInteractionAt
                                        // The joystick is let go: a change sound, then the new tempo or note
                                        // from beat 1 (or it goes on, if it already plays from a rest). A slide
                                        // is never counted as a hold. A tempo drag while playing already plays on.
                                        if (!liveTempo) adjustDone()
                                        return@awaitEachGesture
                                    }
                                    holdFinish(releaseTime, pressStartedGuide, pitchCents = null)
                            }
                        },
                    contentAlignment = Alignment.Center
                ) {
                    // No ring widens outward any more (the beat ripple and the rest ring are gone): the
                    // only moving ring is the outer one closing in, "something is coming". The beat
                    // shows as a still glow of the pad's ring instead (below).

                    // Progress ring, drawn from the clock. While holding it fills toward the target (green =
                    // release now, red = too long) and each further lap paints over it in a shade. After the
                    // release it empties in gray over the rest. In demo mode it follows the app's guide instead.
                    val pulses = targetNote.beats * timeSignature.pulsesPerQuarter
                    Canvas(modifier = Modifier.size(262.dp)) {
                        val t = now()
                        val stroke = 9.dp.toPx()
                        val inset = stroke / 2
                        val arcSize = Size(size.width - stroke, size.height - stroke)

                        var sweep = 0f            // how much of the ring is painted, 0..1
                        var color = RingBlue
                        var under: Color? = null  // the full ring as the previous lap left it
                        var noteFraction = 0f     // progress through the note, for lighting the pulse marks
                        var cap = StrokeCap.Round // a rest's countdown has a flat end, so it visibly reaches zero
                        val g = if (demoMode && guideRunning) guideAt(t) else null
                        when {
                            g != null -> if (t >= g.at) {
                                val pos = (t - g.at) % g.cycleMs
                                if (pos < g.noteMs) {
                                    sweep = pos.toFloat() / g.noteMs
                                    noteFraction = sweep
                                } else {
                                    sweep = 1f - (pos - g.noteMs).toFloat() / g.restMs
                                    color = RestGray
                                    cap = StrokeCap.Butt
                                }
                            }
                            isHolding -> {
                                val look = lapLook((t - startTime).toFloat() / holdTarget(), RingBlue, releaseCoach.window)
                                under = look.under
                                color = look.fill
                                sweep = look.fraction
                                noteFraction = sweep
                            }
                            restStartedAt > 0 && t < restEndsAt -> {
                                sweep = 1f - (t - restStartedAt).toFloat() / (restEndsAt - restStartedAt)
                                color = RestGray
                                cap = StrokeCap.Butt
                            }
                        }
                        // Too fast for the eye to follow a lap per note: the ring turns with the
                        // metronome instead, one whole circle per click (holding, it keeps the hold's color)
                        val pulseNow = timeSignature.pulseMs(playBpm).toLong()
                        // Imitate mode, a fast rhythm (or one that changes by itself): one circle is a
                        // whole bar of the metronome, its beats marked on the ring and lit as it passes
                        val barRing = isPlaying && demoMode && lastBeatAt > 0 && beatInBar >= 0 && t >= lastBeatAt &&
                            (settings.rhythmVary || (g != null && g.cycleMs < DEMO_BAR_RING_MS))
                        if (barRing) {
                            val inBar = (beatInBar + ((t - lastBeatAt).toFloat() / pulseNow).coerceAtMost(1f)) / timeSignature.pulsesPerBar
                            sweep = inBar
                            under = null
                            cap = StrokeCap.Round
                            if (!isHolding) color = RingBlue
                            noteFraction = 0f
                        } else if (isPlaying && lastBeatAt > 0 && targetMs < FAST_LIGHT_MS && pulseNow > targetMs && t >= lastBeatAt) {
                            sweep = ((t - lastBeatAt) % pulseNow).toFloat() / pulseNow
                            under = null
                            cap = StrokeCap.Round
                            if (!isHolding) color = RingBlue
                            noteFraction = 0f
                        }

                        drawArc(
                            color = Ink.copy(alpha = 0.12f),
                            startAngle = 0f, sweepAngle = 360f, useCenter = false,
                            topLeft = Offset(inset, inset), size = arcSize, style = Stroke(stroke)
                        )
                        // The end of the change was reached: the ring flashes red, a little thicker
                        val wall = limitFlash.value
                        if (wall > 0f) drawArc(
                            color = OverRed.copy(alpha = 0.9f * wall),
                            startAngle = 0f, sweepAngle = 360f, useCenter = false,
                            topLeft = Offset(inset, inset), size = arcSize, style = Stroke(stroke * (1f + 0.6f * wall))
                        )
                        // A tempo step on a drag: the ring flashes gold
                        val stepped = stepFlash.value
                        if (stepped > 0f) drawArc(
                            color = StarGold.copy(alpha = 0.85f * stepped),
                            startAngle = 0f, sweepAngle = 360f, useCenter = false,
                            topLeft = Offset(inset, inset), size = arcSize, style = Stroke(stroke * (1f + 0.4f * stepped))
                        )
                        // The beat: the ring lights up for a moment where it is, without moving
                        // (beat 1 of the bar in gold); not while holding, when the fill speaks
                        if (isPlaying && !isHolding) {
                            val glow = (1f - ripple.value) * PULSE_ALPHA[fader.stage(Aid.PULSE)]
                            if (glow > 0f) drawArc(
                                color = (if (beatInBar == 0) StarGold else RingBlue).copy(alpha = 0.55f * glow),
                                startAngle = 0f, sweepAngle = 360f, useCenter = false,
                                topLeft = Offset(inset, inset), size = arcSize, style = Stroke(stroke)
                            )
                        }
                        if (!artOn()) under?.let {
                            drawArc(
                                color = it,
                                startAngle = 0f, sweepAngle = 360f, useCenter = false,
                                topLeft = Offset(inset, inset), size = arcSize, style = Stroke(stroke)
                            )
                        }
                        if (sweep > 0f && !artOn()) drawArc(
                            color = color,
                            startAngle = -90f, sweepAngle = 360f * sweep.coerceIn(0f, 1f), useCenter = false,
                            topLeft = Offset(inset, inset), size = arcSize,
                            style = Stroke(stroke, cap = cap)
                        )
                        // Pulse marks: one per click of the time signature (eighths in 6/8), so the fill moves
                        // with the beat; where a new bar starts, the mark is bigger and gold
                        val radius = (size.width - stroke) / 2
                        val marks: Float = if (barRing) timeSignature.pulsesPerBar.toFloat() else pulses
                        var k = 1
                        while (k < marks && !artOn()) {
                            val angle = Math.toRadians((-90.0 + 360.0 * k / marks))
                            val barStart = !barRing && (pressBarPulse + k) % timeSignature.pulsesPerBar == 0
                            val lit = if (barRing) sweep * marks >= k else noteFraction * pulses >= k // lit as the fill passes (each lap)
                            drawCircle(
                                color = if (barStart) StarGold.copy(alpha = if (lit) 1f else 0.55f)
                                    else Ink.copy(alpha = if (lit) 0.9f else 0.3f),
                                radius = stroke * if (barStart) 0.5f else 0.32f,
                                center = Offset(center.x + radius * kotlin.math.cos(angle).toFloat(), center.y + radius * kotlin.math.sin(angle).toFloat())
                            )
                            k++
                        }
                    }

                    // Main circle: fixed size, never moves. With the light on, the hold fills it like a
                    // clock's hand from the centre on the same cycle as the ring: it grows brighter as it
                    // turns, and once full it starts over in the next lap's shade.
                    Box(
                        modifier = Modifier
                            .size(240.dp)
                            .clip(CircleShape)
                            .background(PadBlue)
                            .drawBehind {
                                if (lightOn() && isHolding && lightStage < 2 && !artOn() && (targetMs < LIGHT_BLUR_MS || restMs < LIGHT_BLUR_MS)) {
                                    // Too quick for the eye to tell note from rest: a steady glow, no flicker
                                    drawRect(lerp(PadBlue, FillBlue, 0.45f * lightLevel))
                                } else if (lightOn() && isHolding && lightStage < 2 && !artOn() && targetMs < FAST_LIGHT_MS) {
                                    // A quick note: no fill to follow, the whole pad changes color at each
                                    // note (two shades in turn) and glows brightest right at its start
                                    val p = (now() - startTime).toFloat() / holdTarget()
                                    val lap = p.toInt()
                                    val pop = (1f - (p - lap) * 3f).coerceAtLeast(0f)
                                    val shade = if (lap % 2 == 0) FillBlue else lapShade(FillBlue)
                                    drawRect(lerp(PadBlue, shade, (0.55f + 0.45f * pop) * lightLevel))
                                } else if (lightOn() && isHolding && lightStage < 2 && !artOn()) {
                                    val look = lapLook((now() - startTime).toFloat() / holdTarget(), FillBlue, releaseCoach.window)
                                    val below = look.under ?: PadBlue
                                    if (look.under != null) drawRect(below)
                                    // Fills like a clock's hand from the centre, clockwise from 12: a quarter,
                                    // a half, three quarters, full (with the ring around it)
                                    val glow = (if (demoMode) 1f else 0.35f + 0.65f * look.fraction) * lightLevel // dim to bright, like the tone
                                    drawArc(
                                        color = lerp(below, look.fill, glow),
                                        startAngle = -90f, sweepAngle = 360f * look.fraction.coerceIn(0f, 1f), useCenter = true,
                                        topLeft = Offset.Zero, size = size
                                    )
                                    // Faint marks at the quarters, so a quarter, a half and three quarters can be seen
                                    val c = center
                                    val r = size.minDimension / 2
                                    for (q in 0 until 4) {
                                        val ang = Math.toRadians(-90.0 + 90.0 * q)
                                        val dir = Offset(kotlin.math.cos(ang).toFloat(), kotlin.math.sin(ang).toFloat())
                                        drawLine(Color.White.copy(alpha = 0.18f * lightLevel), c + dir * (r * 0.82f), c + dir * r, strokeWidth = 2.dp.toPx())
                                    }
                                }
                                val f = flash.value
                                if (f > 0f) drawRect(Color.White.copy(alpha = 0.55f * f * flashLevel)) // demo: a note starts
                                val tf = touchFlash.value
                                if (tf > 0f) drawCircle( // demo: the player's own press
                                    StarGold.copy(alpha = tf * flashLevel),
                                    radius = size.minDimension / 2 - 7.dp.toPx(),
                                    style = Stroke(14.dp.toPx())
                                )
                            },
                        contentAlignment = Alignment.Center
                    ) {
                        // The app playing by itself: instead of words, the tune drawn as it plays (MelodyArt.kt)
                        val art = artOn()
                        if (art) MelodyArt(liveNote, (60000.0 / playBpm).toLong(), settings.melodyArt, Modifier.fillMaxSize().clip(CircleShape))
                        if (isPlaying) BarDots(timeSignature, beatInBar, Modifier.align(Alignment.BottomCenter).padding(bottom = 34.dp).alpha(PULSE_ALPHA[fader.stage(Aid.PULSE)]))
                        if (!art) PadLabel(
                            holdPhase = {
                                if (!isHolding) 0 else {
                                    val p = (clock.longValue - startTime).toFloat() / holdTarget()
                                    if (p > 1f + GOOD_WINDOW) 3 else if (p >= 1f - GOOD_WINDOW) 2 else 1
                                }
                            },
                            hintVisible = hintVisible,
                            demoMode = demoMode,
                            targetSeconds = targetMs / 1000.0
                        )
                    }

                    // When to let go: the ring shrinking onto the target band (fades with the graph's pulse)
                    // It closes in from outside the pad onto its outer ring, so the finger never covers it
                    Canvas(Modifier.requiredSize(340.dp)) {
                        if (artOn()) return@Canvas // the picture alone: no closing rings either
                        val t = now()
                        drawReleaseRing(
                            targetRadius = 131.dp.toPx(),
                            maxGap = 38.dp.toPx(),
                            progress = if (isHolding) (t - startTime).toFloat() / holdTarget() else null,
                            window = releaseCoach.window,
                            noteMs = holdTarget(),
                            flash = releaseFlash.value,
                            flashHit = releaseHit,
                            alpha = PULSE_ALPHA[fader.stage(Aid.PULSE)]
                        )
                        // ...and between notes, the same ring shows the next press coming: it closes in
                        // over the rest and lights up green when it is time to press
                        val g = if (isPlaying && !isHolding && !adjusting) guideAt(t) else null
                        // With no rest (legato), or notes too quick to wait for, no press ring at all
                        if (g != null && t >= g.at && g.restMs > 0 && g.cycleMs >= PRESS_RING_MIN_CYCLE_MS) {
                            val pos = (t - g.at) % g.cycleMs
                            val tol = maxOf(80L, g.noteMs / 5)
                            // Due: the note that started just now (still in time), else the next one
                            val untilMs = if (pos <= tol) -pos else g.cycleMs - pos
                            drawPressRing(
                                untilMs = untilMs,
                                approachMs = minOf(g.restMs.coerceAtLeast(200L), g.cycleMs - tol),
                                nowMs = tol,
                                targetRadius = 131.dp.toPx(),
                                maxGap = 38.dp.toPx(),
                                alpha = PULSE_ALPHA[fader.stage(Aid.PULSE)]
                            )
                        }
                    }

                    // Free play bonus: stars fly out of the pad, more of them at every milestone
                    val burst = bonusBurst.value
                    if (burst > 0f && burst < 1f) {
                        Canvas(Modifier.size(300.dp)) {
                            val n = 5 + 3 * bonusLevel.coerceAtMost(7)
                            val reach = size.minDimension * (0.3f + 0.25f * burst)
                            for (i in 0 until n) {
                                val ang = 2.0 * Math.PI * i / n + bonusLevel
                                val c = Offset(
                                    center.x + reach * kotlin.math.cos(ang).toFloat(),
                                    center.y + reach * kotlin.math.sin(ang).toFloat()
                                )
                                drawStar(c, 7.dp.toPx() * (1f + 0.15f * bonusLevel.coerceAtMost(6)), StarGold.copy(alpha = 1f - burst))
                            }
                        }
                        Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.alpha((1.6f - burst * 1.6f).coerceIn(0f, 1f))) {
                            Text("+$bonusStars ★", color = StarGold, fontSize = (26 + 3 * bonusLevel.coerceAtMost(6)).sp, fontWeight = androidx.compose.ui.text.font.FontWeight.Bold)
                            Text(stringResource(R.string.free_streak, bonusStars), color = Color.White, fontSize = 16.sp)
                        }
                    }
                }
                }
                }
            }
            val graph: @Composable () -> Unit = {
                // Bottom: the live graph, the last result and a gentle tip (fixed height)
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(112.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.Bottom
                ) {
                    // Beat ticks on the graph's time axis: the real beats when the beat plays, else counted from the guide
                    val pulseMs = timeSignature.pulseMs(playBpm)
                    val beatTicks = when {
                        isPlaying && lastBeatAt > 0 && beatInBar >= 0 ->
                            BeatTicks(lastBeatAt - beatInBar * pulseMs, pulseMs, timeSignature.pulsesPerBar)
                        else -> anchors.lastOrNull { it.active }
                            ?.let { BeatTicks(it.at.toDouble(), pulseMs, timeSignature.pulsesPerBar) }
                    }
                    // A long press on the graph: the running man, and whether the pulse fades. The man
                    // also has his own small button at the graph's right end.
                    // The graph itself ([big]: drawn a second time elsewhere, where it only draws the man)
                    val liveGraph: @Composable (Modifier, Boolean) -> Unit = { graphModifier, big ->
                        LiveGraph(
                            now = now,
                            anchors = anchors,
                            presses = presses,
                            // The press being held turns green in the release band and red once past it
                            holdTargetMs = holdTarget(),
                            holdWindow = releaseCoach.window,
                            beats = if (adjusting) BeatTicks(0.0, pulseMs, timeSignature.pulsesPerBar) else beatTicks,
                            // The same width it will have once the finger lifts, so what is seen while
                            // dragging is exactly what then plays (no jump in the waves' size on release)
                            windowMs = windowMs,
                            preview = if (adjusting) GuideAnchor(0L, targetMs, restMs) else null,
                            guideAlpha = PULSE_ALPHA[fader.stage(Aid.PULSE)],
                            futureVisible = PULSE_AHEAD[fader.stage(Aid.PULSE)],
                            myMarker = true,          // the player's finger on the "now" line
                            guideMarker = demoMode,   // imitate: the app's finger too, in violet
                            // His stage show (auto mode): the "now" line goes faint, without its markers
                            quiet = { if (settings.practiceRunner) runner.quiet(now()) else 0f },
                            overlay = if (!settings.practiceRunner) null else { x, high, low ->
                                val t = now()
                                runnerClock.longValue // redrawn by his own clock too
                                if (!big) { // the enlarged graph only draws him: the small one moves him on
                                    runner.stage(SystemClock.uptimeMillis(), t, t - GRAPH_NOW_AT.toDouble() * currentWindowMs, isPlaying, guideAt(t))
                                    // Only listening: after a few seconds he plays by himself (and his mate joins, if on)
                                    runner.duo = settings.runnerPair
                                    runner.motion = settings.runnerMotion
                                    runner.waveAt = { a -> guideAt(a.toLong()) }
                                    runner.beat = beatTicks // the stage show keeps the metronome's time
                                    runner.autoTick(t, guideAt(t), enabled = isPlaying && !isHolding && !adjusting)
                                    runner.carry(t, t - GRAPH_NOW_AT.toDouble() * currentWindowMs, guideAt(t))
                                }
                                with(runner) { draw(t, x, high, low) }
                            },
                            modifier = graphModifier
                        )
                    }
                    Box {
                        liveGraph(
                            Modifier
                                .fillMaxWidth()
                                .height(64.dp)
                                .padding(horizontal = 16.dp)
                                // Pinch, as on any phone: fingers apart sideways = wider waves = slower,
                                // together = faster; apart up/down = a longer note, together = a shorter
                                // one. Like the pad's joystick, the music waits meanwhile and the graph
                                // shows the new wave; it plays again when the fingers lift.
                                .pointerInput(Unit) {
                                    awaitEachGesture {
                                        awaitFirstDown(requireUnconsumed = false)
                                        var started = false
                                        var axis = 0 // 0 undecided, 1 sideways (tempo), 2 up/down (note)
                                        var startDx = 0f
                                        var startDy = 0f
                                        var startBpm = playBpm
                                        var noteAcc = 0f
                                        var lastDy = 0f
                                        val decidePx = 14.dp.toPx()
                                        val noteStepPx = 40.dp.toPx()
                                        try {
                                            while (true) {
                                                val event = awaitPointerEvent()
                                                val fingers = event.changes.filter { it.pressed }
                                                if (fingers.isEmpty()) break
                                                if (fingers.size < 2) continue
                                                val dx = abs(fingers[0].position.x - fingers[1].position.x)
                                                val dy = abs(fingers[0].position.y - fingers[1].position.y)
                                                if (!started) {
                                                    started = true
                                                    startDx = dx.coerceAtLeast(1f)
                                                    startDy = dy
                                                    lastDy = dy
                                                    startBpm = playBpm
                                                    beginAdjust()
                                                }
                                                event.changes.forEach { it.consume() }
                                                if (axis == 0) {
                                                    val mx = abs(dx - startDx)
                                                    val my = abs(dy - startDy)
                                                    if (maxOf(mx, my) > decidePx) axis = if (mx >= my) 1 else 2
                                                }
                                                if (axis == 1) {
                                                    val raw = (startBpm * startDx / dx.coerceAtLeast(1f)).roundToInt()
                                                    if (raw < Tempo.MIN || raw > Tempo.MAX) limitHit()
                                                    val v = raw.coerceIn(Tempo.MIN, Tempo.MAX)
                                                    if (v != playBpm) {
                                                        pendingBpm = v
                                                        playBpm = v
                                                        changeTick()
                                                        adjustMoved()
                                                    }
                                                } else if (axis == 2 && lesson == null) {
                                                    noteAcc += dy - lastDy
                                                    lastDy = dy
                                                    val options = NoteLength.entries.filter { settings.timeSignature.fits(it) }
                                                    while (abs(noteAcc) >= noteStepPx) {
                                                        val dir = if (noteAcc > 0) 1 else -1
                                                        noteAcc -= dir * noteStepPx
                                                        options.getOrNull(options.indexOf(freeNote) + dir)?.let {
                                                            freeNote = it
                                                            changeTick()
                                                            adjustMoved()
                                                        } ?: limitHit()
                                                    }
                                                }
                                            }
                                        } finally {
                                            if (started) adjustDone()
                                        }
                                    }
                                }
                                .combinedClickable(
                                    interactionSource = null,
                                    indication = null,
                                    onLongClickLabel = stringResource(R.string.cd_cue_levels),
                                    onLongClick = { graphMenu = true },
                                    onClick = {}
                                ),
                            false
                        )
                        DropdownMenu(expanded = graphMenu, onDismissRequest = { graphMenu = false }) {
                            Column(
                                Modifier
                                    .width(270.dp)
                                    .padding(horizontal = 16.dp, vertical = 4.dp)
                            ) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Text(stringResource(R.string.runner_title), fontSize = 14.sp, modifier = Modifier.weight(1f))
                                    Switch(checked = settings.practiceRunner, onCheckedChange = { settings.practiceRunner = it })
                                }
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Text(stringResource(R.string.runner_pair), fontSize = 14.sp, modifier = Modifier.weight(1f))
                                    Switch(
                                        checked = settings.runnerPair,
                                        enabled = settings.practiceRunner,
                                        onCheckedChange = { settings.runnerPair = it }
                                    )
                                }
                                // When he plays by himself: the stage show, a walk on the waves, or hanging from them
                                Text(
                                    stringResource(R.string.runner_motion_title), fontSize = 13.sp,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.padding(top = 6.dp)
                                )
                                RunnerMotion.entries.forEach { m ->
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .clickable(enabled = settings.practiceRunner, onClick = withTap { settings.runnerMotion = m })
                                    ) {
                                        RadioButton(
                                            selected = settings.runnerMotion == m,
                                            enabled = settings.practiceRunner,
                                            onClick = withTap { settings.runnerMotion = m }
                                        )
                                        Text(stringResource(m.nameRes), fontSize = 14.sp)
                                    }
                                }
                                FadeSwitches(settings, Aid.PULSE)
                            }
                        }
                        val runnerDesc = stringResource(R.string.runner_title)
                        Box(
                            modifier = Modifier
                                .align(Alignment.TopEnd)
                                .padding(end = 2.dp)
                                .size(30.dp)
                                .clip(CircleShape)
                                .background(if (settings.practiceRunner) StarGold.copy(alpha = 0.25f) else Color.Transparent)
                                .border(1.dp, if (settings.practiceRunner) StarGold else Ink.copy(alpha = 0.3f), CircleShape)
                                // A tap: off → one man → two men (the second one plays along in auto mode) → off
                                .clickable(onClick = withTap {
                                    when {
                                        !settings.practiceRunner -> { settings.practiceRunner = true; settings.runnerPair = false }
                                        !settings.runnerPair -> settings.runnerPair = true
                                        else -> { settings.practiceRunner = false; settings.runnerPair = false }
                                    }
                                })
                                .semantics {
                                    contentDescription = runnerDesc
                                    stateDescription = when {
                                        !settings.practiceRunner -> "off"
                                        settings.runnerPair -> "2"
                                        else -> "1"
                                    }
                                },
                            contentAlignment = Alignment.Center
                        ) {
                            val tint = if (settings.practiceRunner) StarGold else Ink.copy(alpha = 0.5f)
                            if (settings.practiceRunner && settings.runnerPair) {
                                // Two of the same little man, the second smaller and behind
                                Icon(
                                    Icons.AutoMirrored.Filled.DirectionsRun, contentDescription = null, tint = tint.copy(alpha = 0.7f),
                                    modifier = Modifier.size(15.dp).offset(x = (-5).dp, y = 2.dp)
                                )
                                Icon(
                                    Icons.AutoMirrored.Filled.DirectionsRun, contentDescription = null, tint = tint,
                                    modifier = Modifier.size(17.dp).offset(x = 5.dp, y = (-1).dp)
                                )
                            } else {
                                Icon(
                                    Icons.AutoMirrored.Filled.DirectionsRun,
                                    contentDescription = null,
                                    tint = tint,
                                    modifier = Modifier.size(20.dp)
                                )
                            }
                        }
                        // The accompaniment's two buttons, at the graph's other end: chords, and the wooden drums
                        Column(
                            modifier = Modifier.align(Alignment.TopStart).padding(start = 2.dp),
                            verticalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            AccompButton(ChordIcon, stringResource(R.string.accomp_chords), settings.accompChords) { settings.accompChords = it }
                            AccompButton(DrumIcon, stringResource(R.string.accomp_drums), settings.accompDrums) { settings.accompDrums = it }
                        }
                    }
                    val result = lastResult
                    // A sung or played note: on it, or how far above or below
                    val pitchText = lastPitchCents?.let { c ->
                        when {
                            abs(c) <= PITCH_OK_CENTS -> stringResource(R.string.mic_pitch_ok)
                            c > 0 -> stringResource(R.string.mic_pitch_high, c)
                            else -> stringResource(R.string.mic_pitch_low, -c)
                        }
                    }
                    val onsetText = result?.onsetMs?.let { ms ->
                        when {
                            abs(ms) <= ONSET_OK_MS -> stringResource(R.string.onset_on_time)
                            ms > 0 -> stringResource(R.string.onset_late, ms.toInt())
                            else -> stringResource(R.string.onset_early, (-ms).toInt())
                        }
                    }
                    // Once the round is over, the last hold's numbers matter less than the whole round:
                    // show its summary and a word that invites another round
                    val roundOver = !isPlaying && !isHolding && sessionHolds > 0
                    val average = if (sessionHolds > 0) (sessionAccuracy / sessionHolds * 100).roundToInt() else 0
                    Text(
                        text = when {
                            roundOver -> stringResource(R.string.session_summary, sessionHolds, average)
                            result != null -> stringResource(
                                R.string.lesson_result, result.heldMs / 1000.0, (result.ratio * 100).roundToInt()
                            ) + (onsetText?.let { "  ·  $it" } ?: "") + (pitchText?.let { "  ·  $it" } ?: "")
                            demoMode -> stringResource(R.string.hint_demo)
                            currentLesson != null -> stringResource(R.string.hint_lesson)
                            else -> stringResource(R.string.hint_free_play)
                        },
                        fontSize = if (roundOver) 16.sp else 14.sp,
                        maxLines = 1,
                        color = when {
                            roundOver -> MaterialTheme.colorScheme.primary
                            result != null -> scoreColor(result.ratio)
                            else -> MaterialTheme.colorScheme.onSurfaceVariant
                        },
                        modifier = Modifier.padding(top = 4.dp)
                    )
                    val tip = timingTip(history)
                    Text(
                        text = when {
                            roundOver -> stringResource(
                                if (average >= 85) R.string.session_great
                                else if (average >= 60) R.string.session_good
                                else R.string.session_try
                            )
                            else -> tip?.let { stringResource(it) } ?: ""
                        },
                        fontSize = if (roundOver) 14.sp else 12.sp,
                        maxLines = 1,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
            if (landscape) {
                Row(Modifier.fillMaxSize()) {
                    Column(
                        Modifier
                            .weight(1f)
                            .fillMaxHeight()
                            .verticalScroll(rememberScrollState()),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) { controls() }
                    Spacer(Modifier.width(12.dp))
                    Column(
                        Modifier
                            .weight(1f)
                            .fillMaxHeight(),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Spacer(Modifier.weight(1f))
                        pad()
                        Spacer(Modifier.weight(1f))
                        graph()
                    }
                }
            } else {
                Column(
                    modifier = Modifier.fillMaxSize(),
                    verticalArrangement = Arrangement.Top,
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    if (compact) {
                        Column(
                            Modifier
                                .weight(1f, fill = false)
                                .verticalScroll(rememberScrollState()),
                            horizontalAlignment = Alignment.CenterHorizontally
                        ) { controls() }
                    } else controls()
                    Spacer(modifier = Modifier.weight(1f))
                    pad()
                    Spacer(modifier = Modifier.weight(1f))
                    graph()
                }
            }
        }

        // Practice panel: over the controls while practicing, so the time isn't under the finger
        PracticePanel(
            visible = SHOW_PRACTICE_PANEL && panelShown && !panelDismissed,
            onDismiss = { panelDismissed = true },
            bpm = playBpm,
            timeSignature = timeSignature,
            note = targetNote,
            rest = restNote,
            noteMs = targetMs,
            restMs = restMs,
            demoMode = demoMode,
            isPlaying = isPlaying,
            onStop = {
                stopPlaying()
                panelShown = false
            },
            readout = readout,
            modifier = Modifier.align(Alignment.TopCenter)
        )

        // Star earned: full-screen celebration on top
        if (celebrateStars > 0) {
            StarCelebration(stars = celebrateStars, onDone = { celebrateStars = 0 })
        }
    }
    }
}

/**
 * Label inside the pad: a fading hint, and the target time at rest. The running time is not shown
 * here (it would be under the finger): it is on the practice panel at the top.
 * [holdPhase]: 0 = not holding, 1 = holding, 2 = in the release window, 3 = held too long.
 */
@Composable
private fun PadLabel(holdPhase: () -> Int, hintVisible: Boolean, demoMode: Boolean, targetSeconds: Double) {
    val phase by remember { derivedStateOf(holdPhase) } // follows the clock, recomposes only on a change
    val text = when {
        phase == 2 -> stringResource(R.string.release_now)
        phase == 1 && hintVisible -> stringResource(R.string.holding)
        phase == 0 && hintVisible -> stringResource(if (demoMode) R.string.imitate_hint else R.string.press_and_hold)
        else -> null
    }
    var shownText by remember { mutableStateOf(text ?: "") }
    if (text != null) shownText = text
    val textAlpha by animateFloatAsState(if (text != null) 1f else 0f, tween(600), label = "labelAlpha")
    val targetAlpha by animateFloatAsState(if (phase == 0) 0.75f else 0f, tween(300), label = "targetAlpha")

    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Text(shownText, color = Color.White, fontSize = 22.sp, modifier = Modifier.alpha(textAlpha))
        Text(
            stringResource(R.string.hold_for, targetSeconds),
            color = Color.White,
            fontSize = 20.sp,
            modifier = Modifier.padding(top = 8.dp).alpha(targetAlpha)
        )
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun TransportRow(
    isPlaying: Boolean,
    bpm: Int,
    onPlayStop: () -> Unit,
    onPrevMark: () -> Unit,
    onMinus: () -> Unit,
    onPlus: () -> Unit,
    onNextMark: () -> Unit,
    autoStopSec: Int,
    onAutoStop: (Int) -> Unit,
    backgroundPlay: Boolean,
    onBackgroundPlay: (Boolean) -> Unit
) {
    // Rewind/forward icons follow the slider direction, which flips in RTL
    val mirror = if (LocalLayoutDirection.current == LayoutDirection.Rtl) -1f else 1f
    val tint = MaterialTheme.colorScheme.onSurface
    var menu by remember { mutableStateOf(false) }
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceEvenly,
        verticalAlignment = Alignment.CenterVertically
    ) {
        IconButton(onClick = withTap(onPrevMark)) {
            Icon(Icons.Filled.FastRewind, stringResource(R.string.cd_tempo_prev), tint = tint,
                modifier = Modifier.graphicsLayer { scaleX = mirror })
        }
        IconButton(onClick = withTap(onMinus)) {
            Icon(Icons.Filled.Remove, stringResource(R.string.cd_tempo_minus), tint = tint)
        }
        // While stopped, the button breathes at the chosen tempo: an invitation that also shows the
        // pace. A long press sets how long playing goes on with no press before it stops by itself.
        val playLabel = stringResource(if (isPlaying) R.string.cd_stop else R.string.cd_play)
        Box {
            Box(
                modifier = Modifier
                    .size(56.dp)
                    .beatPulse(bpm, enabled = !isPlaying)
                    .clip(CircleShape)
                    .background(MaterialTheme.colorScheme.primary)
                    .combinedClickable(
                        onLongClickLabel = stringResource(R.string.auto_stop_short),
                        onLongClick = { menu = true },
                        onClick = withTap(onPlayStop)
                    )
                    .semantics { contentDescription = playLabel },
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    if (isPlaying) Icons.Filled.Stop else Icons.Filled.PlayArrow,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.onPrimary,
                    modifier = Modifier.size(32.dp)
                )
            }
            DropdownMenu(expanded = menu, onDismissRequest = { menu = false }) {
                Column(
                    Modifier
                        .width(270.dp)
                        .padding(horizontal = 16.dp, vertical = 4.dp)
                ) {
                    AutoStopSlider(autoStopSec, onAutoStop)
                    // Leaving the app doesn't stop it: a notification with Stop, like a timer
                    Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(top = 4.dp)) {
                        Text(stringResource(R.string.bg_play_title), fontSize = 14.sp, modifier = Modifier.weight(1f))
                        Switch(checked = backgroundPlay, onCheckedChange = onBackgroundPlay)
                    }
                }
            }
        }
        IconButton(onClick = withTap(onPlus)) {
            Icon(Icons.Filled.Add, stringResource(R.string.cd_tempo_plus), tint = tint)
        }
        IconButton(onClick = withTap(onNextMark)) {
            Icon(Icons.Filled.FastForward, stringResource(R.string.cd_tempo_next), tint = tint,
                modifier = Modifier.graphicsLayer { scaleX = mirror })
        }
    }
}

/** "Stop by itself after 1:00": from 15 seconds to 10 minutes. */
@Composable
internal fun AutoStopSlider(seconds: Int, onChange: (Int) -> Unit) {
    val index = AUTO_STOP_CHOICES.indexOfFirst { it >= seconds }.let { if (it < 0) AUTO_STOP_CHOICES.lastIndex else it }
    Text(stringResource(R.string.auto_stop_title, formatSeconds(seconds)), fontSize = 14.sp, modifier = Modifier.padding(top = 6.dp))
    Slider(
        value = index.toFloat(),
        onValueChange = { onChange(AUTO_STOP_CHOICES[it.roundToInt().coerceIn(AUTO_STOP_CHOICES.indices)]) },
        valueRange = 0f..AUTO_STOP_CHOICES.lastIndex.toFloat(),
        steps = AUTO_STOP_CHOICES.size - 2
    )
    Text(stringResource(R.string.auto_stop_hint), fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
}

/**
 * In a cue's long-press menu: whether this aid fades while the player keeps the rhythm, and the
 * automatic mode (every aid, one stage after another), which then covers this one too.
 */
@Composable
internal fun ColumnScope.FadeSwitches(settings: PlaySettings, aid: Aid) {
    Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(top = 4.dp)) {
        Text(stringResource(R.string.fade_this), fontSize = 14.sp, modifier = Modifier.weight(1f))
        Switch(
            checked = settings.fadeAuto || settings.fadeOn(aid),
            enabled = !settings.fadeAuto,
            onCheckedChange = { settings.setFade(aid, it) }
        )
    }
    Row(verticalAlignment = Alignment.CenterVertically) {
        Text(stringResource(R.string.fade_auto_title), fontSize = 14.sp, modifier = Modifier.weight(1f))
        Switch(checked = settings.fadeAuto, onCheckedChange = { settings.fadeAuto = it })
    }
    FadePaceChips(settings)
}

/** The pace of the fog: gentle (6 good holds a stage), steady (4) or brave (2). */
@Composable
internal fun FadePaceChips(settings: PlaySettings) {
    Text(stringResource(R.string.fade_pace_title), fontSize = 14.sp, modifier = Modifier.padding(top = 6.dp))
    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        FadePace.entries.forEach { p ->
            FilterChip(
                selected = settings.fadePace == p,
                onClick = withTap { settings.fadePace = p },
                label = { Text(stringResource(p.nameRes), fontSize = 13.sp) }
            )
        }
    }
}

/** The pulse on the graph at each fog stage: how strong the wave is, and how far ahead it shows. */
private val PULSE_ALPHA = floatArrayOf(1f, 0.8f, 0.65f, 0.5f, 0f)
private val PULSE_AHEAD = floatArrayOf(1f, 1f, 0.5f, 0.15f, 0f)

/** What the sound button lets through. */
enum class SoundMode(@StringRes val labelRes: Int) {
    ALL(R.string.sound_mode_all),
    SYSTEM(R.string.sound_mode_system),
    MINE(R.string.sound_mode_mine),
    OFF(R.string.sound_mode_off);

    /** The app's notes: the guide, the rest cue, the leading tone. */
    val system: Boolean get() = this == ALL || this == SYSTEM
    /** The player's own press: its note and its bell. */
    val mine: Boolean get() = this == ALL || this == MINE
}

/**
 * The sound button in two parts: a note (the app's notes) and a finger touching (the player's own
 * press). Each part is lit when its sound is on; both off: struck through. While the sound fades:
 * dimmer.
 */
@Composable
private fun SoundModeIcon(mode: SoundMode, level: Float) {
    val on = MaterialTheme.colorScheme.primary.copy(alpha = 0.35f + 0.65f * level)
    val off = MaterialTheme.colorScheme.surfaceVariant
    Box(
        Modifier
            .size(32.dp)
            .drawBehind {
                if (mode == SoundMode.OFF) drawLine(
                    off, Offset(size.width * 0.08f, size.height * 0.92f), Offset(size.width * 0.92f, size.height * 0.08f),
                    strokeWidth = 2.dp.toPx(), cap = StrokeCap.Round
                )
            }
    ) {
        Text(
            "♪",
            color = if (mode.system) on else off,
            fontSize = 17.sp,
            fontWeight = androidx.compose.ui.text.font.FontWeight.Bold,
            modifier = Modifier.align(Alignment.TopStart)
        )
        Icon(
            Icons.Filled.TouchApp,
            contentDescription = null,
            tint = if (mode.mine) on else off,
            modifier = Modifier.size(20.dp).align(Alignment.BottomEnd)
        )
    }
}

/** The [level]-th milestone of a streak: the Fibonacci numbers from the third on, 2, 3, 5, 8, 13... */
private fun fibonacciMilestone(level: Int): Int {
    var a = 1
    var b = 2
    repeat(level) { val c = a + b; a = b; b = c }
    return b
}

/** A five-pointed star at [c]. */
private fun androidx.compose.ui.graphics.drawscope.DrawScope.drawStar(c: Offset, r: Float, color: Color) {
    val path = androidx.compose.ui.graphics.Path()
    for (i in 0 until 10) {
        val rr = if (i % 2 == 0) r else r * 0.45f
        val ang = -Math.PI / 2 + i * Math.PI / 5
        val x = c.x + rr * kotlin.math.cos(ang).toFloat()
        val y = c.y + rr * kotlin.math.sin(ang).toFloat()
        if (i == 0) path.moveTo(x, y) else path.lineTo(x, y)
    }
    path.close()
    drawPath(path, color)
}

/** Color of the next lap of the ring: a lighter shade of a dark color, a darker shade of a light one. */
private fun lapShade(c: Color): Color =
    if (c.luminance() > 0.5f) lerp(c, Color.Black, 0.35f) else lerp(c, Color.White, 0.45f)

/**
 * Mode button: the finger (you lead) or the eye (imitate the app). The small arrow under the
 * icon shows that it opens a choice; the menu names both options.
 */
@Composable
private fun ModeButton(demoMode: Boolean, onSelect: (Boolean) -> Unit, vary: Boolean, onVary: (Boolean) -> Unit, art: ArtStyle, onArt: (ArtStyle) -> Unit) {
    var open by remember { mutableStateOf(false) }
    val label = stringResource(R.string.cd_mode_toggle)
    Box {
        Box(
            modifier = Modifier
                .size(40.dp)
                .clip(CircleShape)
                .clickable(onClick = withTap { open = true })
                .semantics { contentDescription = label },
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = if (demoMode) Icons.Filled.Visibility else Icons.Filled.TouchApp,
                contentDescription = null,
                tint = if (demoMode) StarGold else MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(24.dp)
            )
        }
        // Under the button, in the room the row leaves below it
        Icon(
            imageVector = Icons.Filled.ArrowDropDown,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier
                .size(18.dp)
                .align(Alignment.BottomCenter)
                .offset(y = 15.dp)
        )
        DropdownMenu(expanded = open, onDismissRequest = { open = false }) {
            listOf(false to R.string.mode_follow_long, true to R.string.mode_demo_long).forEach { (demo, nameRes) ->
                DropdownMenuItem(
                    leadingIcon = {
                        Icon(
                            if (demo) Icons.Filled.Visibility else Icons.Filled.TouchApp,
                            contentDescription = null,
                            tint = if (demo == demoMode) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    },
                    text = { Text(stringResource(nameRes), color = if (demo == demoMode) MaterialTheme.colorScheme.primary else Color.Unspecified) },
                    onClick = withTap { open = false; onSelect(demo) }
                )
            }
            // Imitate mode only: the app changes the rhythm by itself as it plays
            HorizontalDivider()
            DropdownMenuItem(
                leadingIcon = { Checkbox(checked = vary, onCheckedChange = null) },
                text = { Text(stringResource(R.string.rhythm_vary)) },
                onClick = withTap { onVary(!vary) }
            )
            // Imitate mode: the pad shows the tune drawn as it plays, instead of words: which picture
            HorizontalDivider()
            Text(stringResource(R.string.melody_art), fontSize = 13.sp, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.padding(horizontal = 12.dp, vertical = 4.dp))
            ArtStyle.entries.forEach { st ->
                DropdownMenuItem(
                    leadingIcon = { RadioButton(selected = st == art, onClick = null) },
                    text = { Text(stringResource(st.nameRes)) },
                    onClick = withTap { onArt(st) }
                )
            }
        }
    }
}

/** How a hold looks at [progress] (held / target): what to paint over what, and how far. */
private class LapLook(val under: Color?, val fill: Color, val fraction: Float)

/**
 * First lap: [neutral] filling up, green in the release window. Past the target every lap
 * starts over, painting a shade of the lap before (green just after the target, then red).
 */
private fun lapLook(progress: Float, neutral: Color, window: Float = GOOD_WINDOW): LapLook {
    val state = when {
        progress > 1f + window -> OverRed
        progress >= 1f - window -> ReleaseGreen
        else -> neutral
    }
    val laps = if (progress > 1f) progress.toInt() else 0 // completed laps beyond the first fill
    if (laps == 0) return LapLook(null, state, progress.coerceIn(0f, 1f))
    // Held past the target and its allowed error: red at once, and red it stays (lap after lap
    // in two shades of red), not a new color that could pass for "fine"
    if (state == OverRed) {
        val dark = laps % 2 == 1
        val shade = lapShade(OverRed)
        return LapLook(if (dark) OverRed else shade, if (dark) shade else OverRed, progress - laps)
    }
    var under = state
    repeat(laps - 1) { under = lapShade(under) }
    return LapLook(under, lapShade(under), progress - laps)
}

/** "Rest:" row: "=" (as long as the note) and the rests that fit the bar. Scrolls sideways on narrow screens. */
@Composable
private fun RestPicker(
    selected: NoteLength?,
    noRest: Boolean,
    timeSignature: TimeSignature,
    onSelect: (NoteLength?) -> Unit,
    onNoRest: () -> Unit,
    modifier: Modifier = Modifier
) {
    Row(modifier.horizontalScroll(rememberScrollState()), verticalAlignment = Alignment.CenterVertically) {
        Text(
            stringResource(R.string.rest_label),
            fontSize = 13.sp,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(end = 8.dp)
        )
        // No rest at all: the notes run into each other, like a melody
        PickerChip(noRest, stringResource(R.string.rest_none), onClick = withTap { onNoRest() }) { color ->
            Text("0", color = color, fontSize = 20.sp)
        }
        PickerChip(!noRest && selected == null, stringResource(R.string.rest_equal), onClick = withTap { onSelect(null) }) { color ->
            Text("=", color = color, fontSize = 22.sp)
        }
        NoteLength.entries.filter { timeSignature.fits(it) }.forEach { note ->
            PickerChip(!noRest && note == selected, stringResource(R.string.rest_of, stringResource(note.nameRes)), onClick = withTap { onSelect(note) }) { color ->
                RestGlyph(note, color, height = 26.dp)
            }
        }
    }
}

/** Round chip for the rest picker. */
@Composable
private fun PickerChip(isSelected: Boolean, name: String, onClick: () -> Unit, content: @Composable (Color) -> Unit) {
    Box(
        modifier = Modifier
            .padding(horizontal = 2.dp)
            .size(38.dp)
            .background(
                if (isSelected) MaterialTheme.colorScheme.primary.copy(alpha = 0.25f) else Color.Transparent,
                CircleShape
            )
            .border(
                width = if (isSelected) 2.dp else 1.dp,
                color = if (isSelected) MaterialTheme.colorScheme.primary else Ink.copy(alpha = 0.15f),
                shape = CircleShape
            )
            .clickable(onClick = withTap(onClick))
            .semantics { contentDescription = name },
        contentAlignment = Alignment.Center
    ) {
        content(if (isSelected) Ink else Ink.copy(alpha = 0.7f))
    }
}

/**
 * The rest between notes, as one chip at the end of the note row: "=" (as long as the note) or the
 * rest chosen. A tap opens the row of rests under it.
 */
@Composable
private fun RestChip(
    selected: NoteLength?, noRest: Boolean, open: Boolean, onClick: () -> Unit,
    onDragStart: () -> Unit = {}, onDragStep: (Int) -> Unit = {}, onDragEnd: () -> Unit = {}, sign: Float = 1f
) {
    val name = stringResource(R.string.rest_label)
    val tap = LocalTap.current
    Box(
        modifier = Modifier
            .size(42.dp)
            .pointerInput(sign) {
                val stepPx = 34.dp.toPx()
                var acc = 0f
                detectHorizontalDragGestures(
                    onDragStart = { acc = 0f; onDragStart() },
                    onDragEnd = { onDragEnd() },
                    onDragCancel = { onDragEnd() }
                ) { change, dx ->
                    change.consume()
                    acc += dx * sign
                    while (kotlin.math.abs(acc) >= stepPx) {
                        val dir = if (acc > 0) 1 else -1
                        acc -= dir * stepPx
                        tap()
                        onDragStep(dir)
                    }
                }
            }
            .background(
                if (open) MaterialTheme.colorScheme.primary.copy(alpha = 0.25f) else RestGray.copy(alpha = 0.15f),
                CircleShape
            )
            .border(
                width = if (open) 2.dp else 1.dp,
                color = if (open) MaterialTheme.colorScheme.primary else RestGray.copy(alpha = 0.6f),
                shape = CircleShape
            )
            .clickable(onClick = withTap(onClick))
            .semantics { contentDescription = name },
        contentAlignment = Alignment.Center
    ) {
        if (noRest) Text("0", color = Ink, fontSize = 20.sp)
        else if (selected == null) Text("=", color = Ink, fontSize = 22.sp)
        else RestGlyph(selected, Ink, height = 28.dp)
        Icon(
            if (open) Icons.Filled.KeyboardArrowUp else Icons.Filled.KeyboardArrowDown,
            contentDescription = null,
            tint = Ink.copy(alpha = 0.6f),
            modifier = Modifier.size(14.dp).align(Alignment.BottomCenter).offset(y = 4.dp)
        )
    }
}

@Composable
private fun NoteValuePicker(selected: NoteLength, timeSignature: TimeSignature, onSelect: (NoteLength) -> Unit) {
    Row(Modifier.horizontalScroll(rememberScrollState()), verticalAlignment = Alignment.CenterVertically) {
        Text(
            stringResource(R.string.hold_note_label),
            fontSize = 13.sp,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(end = 8.dp)
        )
        NoteLength.entries.filter { timeSignature.fits(it) }.forEach { note ->
            val isSelected = note == selected
            val name = stringResource(note.nameRes)
            Box(
                modifier = Modifier
                    .padding(horizontal = 2.dp)
                    .size(42.dp)
                    .background(
                        if (isSelected) MaterialTheme.colorScheme.primary.copy(alpha = 0.25f) else Color.Transparent,
                        CircleShape
                    )
                    .border(
                        width = if (isSelected) 2.dp else 1.dp,
                        color = if (isSelected) MaterialTheme.colorScheme.primary else Ink.copy(alpha = 0.15f),
                        shape = CircleShape
                    )
                    .clickable(onClick = withTap { onSelect(note) })
                    .semantics { contentDescription = name },
                contentAlignment = Alignment.Center
            ) {
                NoteGlyph(note, if (isSelected) Ink else Ink.copy(alpha = 0.7f), height = 28.dp)
            }
        }
    }
}

/**
 * Lesson banner as a pager: swipe to the neighbouring lesson, which slides in live.
 * The lesson switches as soon as the swipe passes halfway, without stopping the beat.
 */
@Composable
private fun LessonPager(
    current: Lesson,
    currentProgress: LessonProgress?,
    progressManager: ProgressManager,
    bpm: Int,
    onChange: (Lesson) -> Unit
) {
    val lessons = LessonCurriculum.lessons
    val pagerState = rememberPagerState(
        initialPage = lessons.indexOfFirst { it.id == current.id }.coerceAtLeast(0)
    ) { lessons.size }
    val currentId by rememberUpdatedState(current.id)
    val change by rememberUpdatedState(onChange)
    LaunchedEffect(pagerState) {
        snapshotFlow { pagerState.currentPage }.collect { page ->
            if (lessons[page].id != currentId) change(lessons[page])
        }
    }

    Column {
        HorizontalPager(state = pagerState, modifier = Modifier.weight(1f)) { page ->
            val lesson = lessons[page]
            val progress = if (lesson.id == current.id && currentProgress != null) currentProgress
                else remember(lesson.id) { progressManager.getProgress(lesson.id) }
            LessonBanner(lesson, progress, lesson.targetNoteLength.durationMs(bpm))
        }
        // Page dots
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(top = 2.dp),
            horizontalArrangement = Arrangement.Center
        ) {
            lessons.indices.forEach { i ->
                Box(
                    modifier = Modifier
                        .padding(horizontal = 3.dp)
                        .size(if (i == pagerState.currentPage) 7.dp else 5.dp)
                        .background(
                            Ink.copy(alpha = if (i == pagerState.currentPage) 0.9f else 0.3f),
                            CircleShape
                        )
                )
            }
        }
    }
}

@Composable
private fun LessonBanner(lesson: Lesson, progress: LessonProgress, targetMs: Long) {
    Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxSize()) {
        NoteGlyph(lesson.targetNoteLength, MaterialTheme.colorScheme.onSurface, height = 40.dp)
        Spacer(Modifier.width(12.dp))
        Column(modifier = Modifier.weight(1f)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(stringResource(lesson.titleRes), fontSize = 17.sp, color = MaterialTheme.colorScheme.onSurface)
                lesson.timeSignature?.let { MeterBadge(it) }
                Spacer(Modifier.width(8.dp))
                StarsRow(progress.stars, size = 16.dp)
            }
            Text(
                stringResource(R.string.lesson_target, targetMs / 1000.0),
                fontSize = 13.sp,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            // Live progress toward the next star: rule + dots for the current streak
            val streak = progress.nextStarStreak
            Text(
                if (streak == null) stringResource(R.string.stars_all)
                else stringResource(
                    when (progress.stars) {
                        0 -> R.string.star_next_1
                        1 -> R.string.star_next_2
                        else -> R.string.star_next_3
                    }
                ) + "  " + "●".repeat(streak.coerceAtMost(LessonProgress.STREAK_FOR_STAR)) +
                    "○".repeat((LessonProgress.STREAK_FOR_STAR - streak).coerceAtLeast(0)),
                fontSize = 12.sp,
                color = StarGold,
                maxLines = 1
            )
        }
    }
}

private const val HISTORY_SIZE = 15

/** Same color for equally early and late holds: 93% and 107% of the target look the same. */
internal fun scoreColor(ratio: Float): Color {
    val off = kotlin.math.abs(ratio - 1f)
    return when {
        off <= GOOD_WINDOW -> com.example.rhythme.ui.theme.Hit
        off <= 0.3f -> com.example.rhythme.ui.theme.Near
        else -> OverRed
    }
}

/**
 * A tip only when the last holds clearly lean one way; otherwise nothing (no nagging).
 * Pressing early or late against the guide comes first, then holding too long or too short.
 */
private fun timingTip(history: List<HoldResult>): Int? {
    val recent = history.takeLast(6)
    if (recent.size < 5) return null
    val onsets = recent.mapNotNull { it.onsetMs }
    if (onsets.size >= 5) {
        val meanOnset = onsets.average()
        if (meanOnset > 60 && onsets.count { it > ONSET_OK_MS } >= 4) return R.string.tip_late
        if (meanOnset < -60 && onsets.count { it < -ONSET_OK_MS } >= 4) return R.string.tip_early
    }
    val mean = recent.map { it.ratio - 1f }.average()
    val late = recent.count { it.ratio > 1f + 0.03f }
    val early = recent.count { it.ratio < 1f - 0.03f }
    return when {
        mean > 0.05 && late >= 4 -> R.string.tip_long
        mean < -0.05 && early >= 4 -> R.string.tip_short
        else -> null
    }
}

/**
 * A cue toggle of the top bar: a tap turns it on or off; a long press opens its [menu] (the
 * level, and the other setting it has, if any).
 */
@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun CueToggle(
    label: String,
    onToggle: () -> Unit,
    menu: @Composable ColumnScope.() -> Unit,
    icon: @Composable () -> Unit
) {
    var open by remember { mutableStateOf(false) }
    val more = stringResource(R.string.cd_cue_levels)
    Box {
        Box(
            modifier = Modifier
                .size(40.dp)
                .clip(CircleShape)
                .combinedClickable(onLongClickLabel = more, onLongClick = withTap { open = true }, onClick = withTap(onToggle))
                .semantics { contentDescription = label },
            contentAlignment = Alignment.Center
        ) { icon() }
        DropdownMenu(expanded = open, onDismissRequest = { open = false }) {
            Column(
                Modifier
                    .width(270.dp)
                    .padding(horizontal = 16.dp, vertical = 4.dp)
            ) { menu() }
        }
    }
}

/** A titled 0..100 slider for a cue's level. */
@Composable
private fun LevelSlider(title: String, value: Int, min: Int = 0, onChange: (Int) -> Unit) {
    Text(title, fontSize = 14.sp, modifier = Modifier.padding(top = 6.dp))
    Slider(
        value = value.toFloat(),
        onValueChange = { onChange(it.roundToInt()) },
        valueRange = min.toFloat()..100f
    )
}

/**
 * A chip of the play screen: a tap moves to the next choice, a long press opens the whole list
 * ([menu]). [cycleLabel] says what a tap does, for screen readers.
 */
@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun CycleChip(
    text: String,
    label: String,
    onNext: () -> Unit,
    startPadding: androidx.compose.ui.unit.Dp = 8.dp,
    fontSize: androidx.compose.ui.unit.TextUnit = 14.sp,
    auto: Boolean? = null,
    autoLabel: String = "",
    onAuto: (Boolean) -> Unit = {},
    menu: @Composable ColumnScope.(close: () -> Unit) -> Unit
) {
    var open by remember { mutableStateOf(false) }
    val more = stringResource(R.string.cd_chip_list)
    Box(Modifier.padding(start = startPadding)) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier
                .clip(RoundedCornerShape(8.dp))
                .border(1.dp, Ink.copy(alpha = 0.3f), RoundedCornerShape(8.dp))
        ) {
            Text(
                text,
                fontSize = fontSize,
                maxLines = 1,
                color = MaterialTheme.colorScheme.onSurface,
                modifier = Modifier
                    .combinedClickable(onLongClickLabel = more, onLongClick = withTap { open = true }, onClick = withTap(onNext))
                    .semantics { contentDescription = "$label: $text" }
                    .padding(start = 9.dp, end = if (auto != null) 3.dp else 9.dp, top = 4.dp, bottom = 4.dp)
            )
            if (auto != null) AutoMark(auto, autoLabel, onAuto)
        }
        DropdownMenu(expanded = open, onDismissRequest = { open = false }) {
            menu(this) { open = false }
        }
    }
}

/** A small round on/off button on the graph (the accompaniment's chords, its drums). */
@Composable
private fun AccompButton(icon: androidx.compose.ui.graphics.vector.ImageVector, label: String, on: Boolean, onChange: (Boolean) -> Unit) {
    Box(
        modifier = Modifier
            .size(28.dp)
            .clip(CircleShape)
            .background(if (on) StarGold.copy(alpha = 0.25f) else Color.Transparent)
            .border(1.dp, if (on) StarGold else Ink.copy(alpha = 0.3f), CircleShape)
            .clickable(onClick = withTap { onChange(!on) })
            .semantics {
                contentDescription = label
                stateDescription = if (on) "on" else "off"
            },
        contentAlignment = Alignment.Center
    ) {
        Icon(icon, contentDescription = null, tint = if (on) StarGold else Ink.copy(alpha = 0.5f), modifier = Modifier.size(17.dp))
    }
}

/**
 * The automatic change of a control, inside the control itself: "↻", gold when on, faint when off.
 * A tap opens its small menu (on / off), so it is never switched by a stray touch.
 */
@Composable
private fun AutoMark(on: Boolean, label: String, onChange: (Boolean) -> Unit) {
    var open by remember { mutableStateOf(false) }
    Box {
        Text(
            "↻",
            fontSize = 15.sp,
            fontWeight = if (on) FontWeight.Bold else FontWeight.Normal,
            color = if (on) StarGold else Ink.copy(alpha = 0.35f),
            modifier = Modifier
                .clickable(onClick = withTap { open = true })
                .semantics {
                    contentDescription = label
                    stateDescription = if (on) "on" else "off"
                }
                .padding(start = 4.dp, end = 7.dp, top = 3.dp, bottom = 3.dp)
        )
        DropdownMenu(expanded = open, onDismissRequest = { open = false }) {
            MenuSwitch(label, on, Icons.Filled.Shuffle) { onChange(it); open = false }
        }
    }
}

/** A switch line in a chip's menu (change by itself, harmonic moves). */
@Composable
private fun MenuSwitch(text: String, checked: Boolean, icon: androidx.compose.ui.graphics.vector.ImageVector? = null, onChange: (Boolean) -> Unit) {
    DropdownMenuItem(
        leadingIcon = {
            if (icon != null) Icon(icon, contentDescription = null, tint = if (checked) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant)
        },
        text = { Text(text, color = if (checked) MaterialTheme.colorScheme.primary else Color.Unspecified) },
        trailingIcon = { Switch(checked = checked, onCheckedChange = null) },
        onClick = withTap { onChange(!checked) }
    )
}

/** The scale the notes walk: a tap moves to the next scale, a long press opens the list and its switches. */
@Composable
private fun ScalePicker(
    selected: Scale,
    auto: Boolean,
    harmonic: Boolean,
    free: Boolean,
    onFree: (Boolean) -> Unit,
    onSelect: (Scale) -> Unit,
    onAuto: (Boolean) -> Unit,
    onHarmonic: (Boolean) -> Unit,
    turns: Boolean,
    onTurns: (Boolean) -> Unit
) {
    CycleChip(
        text = if (selected == Scale.NONE) "♪" else "♪ " + stringResource(selected.nameRes),
        label = stringResource(R.string.scale_title),
        onNext = { onSelect(Scale.entries[(selected.ordinal + 1) % Scale.entries.size]) },
        startPadding = 4.dp,
        auto = auto,
        autoLabel = stringResource(R.string.scale_auto),
        onAuto = onAuto
    ) { close ->
        Scale.entries.forEach { sc ->
            DropdownMenuItem(
                text = { Text(stringResource(sc.nameRes), color = if (sc == selected) MaterialTheme.colorScheme.primary else Color.Unspecified) },
                onClick = withTap { close(); onSelect(sc) }
            )
        }
        MenuSwitch(stringResource(R.string.free_melody), free, Icons.Filled.Gesture, onFree)
        MenuSwitch(stringResource(R.string.scale_auto), auto, Icons.Filled.Shuffle, onAuto)
        MenuSwitch(stringResource(R.string.harmonic_title), harmonic, Icons.Filled.MusicNote, onHarmonic)
        MenuSwitch(stringResource(R.string.key_at_turns), turns, Icons.Filled.SwapVert, onTurns)
    }
}

/** The improvisation's style: a tap moves to the next style, a long press opens the list. */
@Composable
private fun StylePicker(selected: ImprovStyle, onSelect: (ImprovStyle) -> Unit) {
    CycleChip(
        text = "🎭 " + stringResource(selected.nameRes),
        label = stringResource(R.string.style_title),
        onNext = { onSelect(ImprovStyle.entries[(selected.ordinal + 1) % ImprovStyle.entries.size]) }
    ) { close ->
        ImprovStyle.entries.forEach { st ->
            DropdownMenuItem(
                text = { Text(stringResource(st.nameRes), color = if (st == selected) MaterialTheme.colorScheme.primary else Color.Unspecified) },
                onClick = withTap { close(); onSelect(st) }
            )
        }
    }
}

/** The starting note: a tap moves to the next note (C, D … B, C), a long press opens the list. */
@Composable
private fun StartNotePicker(
    selected: Int,
    auto: Boolean,
    harmonic: Boolean,
    onSelect: (Int) -> Unit,
    onAuto: (Boolean) -> Unit,
    onHarmonic: (Boolean) -> Unit,
    turns: Boolean,
    onTurns: (Boolean) -> Unit
) {
    val names = stringArrayResource(R.array.pitch_names)
    val count = PITCHES_HZ.size - 1 // C..B; the high C of the settings list is the octave chip's job
    CycleChip(
        text = names.getOrElse(selected) { "" },
        label = stringResource(R.string.start_note_title),
        onNext = { onSelect((selected.coerceIn(0, count - 1) + 1) % count) },
        auto = auto,
        autoLabel = stringResource(R.string.note_auto),
        onAuto = onAuto
    ) { close ->
        names.take(count).forEachIndexed { i, name ->
            DropdownMenuItem(
                text = { Text(name, fontSize = 18.sp, color = if (i == selected) MaterialTheme.colorScheme.primary else Color.Unspecified) },
                onClick = withTap { close(); onSelect(i) }
            )
        }
        MenuSwitch(stringResource(R.string.note_auto), auto, Icons.Filled.Shuffle, onAuto)
        MenuSwitch(stringResource(R.string.harmonic_title), harmonic, Icons.Filled.MusicNote, onHarmonic)
        MenuSwitch(stringResource(R.string.key_at_turns), turns, Icons.Filled.SwapVert, onTurns)
    }
}

/**
 * The octave: "▾ 4 ▴" — the arrows move the starting note and its scale an octave down or up. A
 * long press on the number: change the octave by itself, harmonic moves.
 */
@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun OctaveStepper(
    octave: Int,
    canDown: Boolean,
    canUp: Boolean,
    onDown: () -> Unit,
    onUp: () -> Unit,
    auto: Boolean,
    onAuto: (Boolean) -> Unit,
    harmonic: Boolean,
    onHarmonic: (Boolean) -> Unit,
    turns: Boolean,
    onTurns: (Boolean) -> Unit
) {
    val label = stringResource(R.string.octave_title)
    val off = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.25f)
    var open by remember { mutableStateOf(false) }
    val more = stringResource(R.string.cd_chip_list)
    Box(Modifier.padding(start = 8.dp)) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier
                .border(1.dp, Ink.copy(alpha = 0.3f), RoundedCornerShape(8.dp))
                .semantics { contentDescription = label }
        ) {
            Icon(
                Icons.Filled.KeyboardArrowDown,
                contentDescription = stringResource(R.string.octave_down),
                tint = if (canDown) MaterialTheme.colorScheme.onSurface else off,
                modifier = Modifier
                    .clickable(enabled = canDown, onClick = withTap(onDown))
                    .padding(horizontal = 4.dp, vertical = 2.dp)
                    .size(20.dp)
            )
            Text(
                stringResource(R.string.octave_value, octave),
                fontSize = 14.sp,
                maxLines = 1,
                color = MaterialTheme.colorScheme.onSurface,
                modifier = Modifier.combinedClickable(onLongClickLabel = more, onLongClick = withTap { open = true }, onClick = withTap { open = true })
            )
            // The automatic change of the octave, inside the octave control like in the others
            AutoMark(auto, stringResource(R.string.octave_auto), onAuto)
            Icon(
                Icons.Filled.KeyboardArrowUp,
                contentDescription = stringResource(R.string.octave_up),
                tint = if (canUp) MaterialTheme.colorScheme.onSurface else off,
                modifier = Modifier
                    .clickable(enabled = canUp, onClick = withTap(onUp))
                    .padding(horizontal = 4.dp, vertical = 2.dp)
                    .size(20.dp)
            )
        }
        DropdownMenu(expanded = open, onDismissRequest = { open = false }) {
            MenuSwitch(stringResource(R.string.octave_auto), auto, Icons.Filled.Shuffle, onAuto)
            MenuSwitch(stringResource(R.string.harmonic_title), harmonic, Icons.Filled.MusicNote, onHarmonic)
            MenuSwitch(stringResource(R.string.key_at_turns), turns, Icons.Filled.SwapVert, onTurns)
        }
    }
}

/** "4/4"-style chip: a tap moves to the next meter (2/4, 3/4, 4/4, 6/8), a long press opens the list. */
@Composable
private fun TimeSignaturePicker(selected: TimeSignature, onSelect: (TimeSignature) -> Unit) {
    Box(Modifier.padding(end = 8.dp)) {
        CycleChip(
            text = selected.label,
            label = stringResource(R.string.cd_time_signature),
            onNext = { onSelect(TimeSignature.entries[(selected.ordinal + 1) % TimeSignature.entries.size]) },
            fontSize = 15.sp
        ) { close ->
            TimeSignature.entries.forEach { ts ->
                DropdownMenuItem(
                    text = { Text(ts.label, fontSize = 18.sp, color = if (ts == selected) MaterialTheme.colorScheme.primary else Color.Unspecified) },
                    onClick = withTap { close(); onSelect(ts) }
                )
            }
        }
    }
}

/** One dot per pulse of the bar; the current one lights up, beat 1 is bigger. */
@Composable
private fun BarDots(timeSignature: TimeSignature, current: Int, modifier: Modifier = Modifier) {
    Row(modifier, horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
        repeat(timeSignature.pulsesPerBar) { i ->
            val accent = timeSignature.accents[i]
            Box(
                Modifier
                    .size(if (accent == 2) 12.dp else if (accent == 1) 10.dp else 8.dp)
                    .background(Color.White.copy(alpha = if (i == current) 1f else 0.3f), CircleShape)
            )
        }
    }
}

/** Small "3/4" badge for lessons tied to a time signature. */
@Composable
fun MeterBadge(timeSignature: TimeSignature, color: Color = Ink) {
    Text(
        timeSignature.label,
        fontSize = 12.sp,
        color = color.copy(alpha = 0.85f),
        modifier = Modifier
            .padding(start = 8.dp)
            .border(1.dp, color.copy(alpha = 0.35f), RoundedCornerShape(6.dp))
            .padding(horizontal = 6.dp, vertical = 1.dp)
    )
}

/** The tempo's dot: gold, with up/down arrows; a tap opens the vertical tempo slider. */
@Composable
private fun TempoDot(bpm: Int, open: Boolean, onClick: () -> Unit) {
    val desc = stringResource(R.string.cd_tempo_slider)
    Box(
        modifier = Modifier
            .size(34.dp)
            .clip(CircleShape)
            .background(if (open) StarGold else StarGold.copy(alpha = 0.22f))
            .border(1.5.dp, StarGold, CircleShape)
            .clickable(onClick = withTap(onClick))
            .semantics { contentDescription = "$desc, $bpm" },
        contentAlignment = Alignment.Center
    ) {
        Icon(
            Icons.Filled.UnfoldMore,
            contentDescription = null,
            tint = if (open) Color.Black else StarGold,
            modifier = Modifier.size(22.dp)
        )
    }
}

/**
 * A vertical tempo slider in a small window: any tempo from [Tempo.MIN] to [Tempo.MAX], fast at the
 * top. The tempo marks are drawn along it; near one the value snaps onto it, and on arrival its
 * name flashes (and [onMark] fires). A finger on the track is a change: [onDragStart] when it
 * touches, [onDragEnd] when it lifts.
 */
@Composable
private fun TempoSliderPopup(
    bpm: Int,
    onDragStart: () -> Unit,
    onChange: (Int) -> Unit,
    onDragEnd: () -> Unit,
    onMark: () -> Unit,
    onDismiss: () -> Unit
) {
    val start by rememberUpdatedState(onDragStart)
    val change by rememberUpdatedState(onChange)
    val end by rememberUpdatedState(onDragEnd)
    val mark by rememberUpdatedState(onMark)
    val onMarkNow = Tempo.marks.firstOrNull { it.first == bpm }?.second
    val blink = remember { Animatable(1f) }
    LaunchedEffect(onMarkNow) {
        if (onMarkNow == null) { blink.snapTo(1f); return@LaunchedEffect }
        mark()
        repeat(3) {
            blink.animateTo(0.15f, tween(110))
            blink.animateTo(1f, tween(110))
        }
    }
    val density = androidx.compose.ui.platform.LocalDensity.current
    androidx.compose.ui.window.Popup(
        alignment = Alignment.TopStart,
        offset = with(density) { androidx.compose.ui.unit.IntOffset(0, 40.dp.roundToPx()) },
        onDismissRequest = onDismiss,
        properties = androidx.compose.ui.window.PopupProperties(focusable = true)
    ) {
        androidx.compose.material3.Surface(
            shape = RoundedCornerShape(24.dp),
            color = MaterialTheme.colorScheme.surfaceContainerHigh,
            shadowElevation = 10.dp,
            tonalElevation = 6.dp
        ) {
            Column(
                modifier = Modifier
                    .width(210.dp)
                    .padding(horizontal = 16.dp, vertical = 12.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Text(
                    "$bpm BPM",
                    fontSize = 30.sp,
                    fontWeight = androidx.compose.ui.text.font.FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onSurface
                )
                Text(
                    Tempo.nameFor(bpm),
                    fontSize = 20.sp,
                    fontWeight = if (onMarkNow != null) androidx.compose.ui.text.font.FontWeight.Bold else null,
                    color = if (onMarkNow != null) StarGold else MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.graphicsLayer {
                        alpha = blink.value
                        val grow = if (onMarkNow != null) 1f + 0.12f * blink.value else 1f
                        scaleX = grow
                        scaleY = grow
                    }
                )
                val measurer = androidx.compose.ui.text.rememberTextMeasurer()
                val labelColor = MaterialTheme.colorScheme.onSurfaceVariant
                val trackColor = Ink.copy(alpha = 0.25f)
                val fillColor = MaterialTheme.colorScheme.primary
                Canvas(
                    modifier = Modifier
                        .padding(top = 10.dp)
                        .fillMaxWidth()
                        .height(280.dp)
                        .pointerInput(Unit) {
                            val pad = 14.dp.toPx()
                            fun valueAt(y: Float): Int {
                                val f = 1f - ((y - pad) / (size.height - 2 * pad)).coerceIn(0f, 1f)
                                val v = (Tempo.MIN + f * (Tempo.MAX - Tempo.MIN)).roundToInt()
                                // Close to a tempo mark: onto it
                                return Tempo.marks.firstOrNull { abs(it.first - v) <= 2 }?.first ?: Tempo.clamp(v)
                            }
                            awaitEachGesture {
                                val down = awaitFirstDown(requireUnconsumed = false)
                                down.consume()
                                start()
                                change(valueAt(down.position.y))
                                try {
                                    while (true) {
                                        val ev = awaitPointerEvent()
                                        val c = ev.changes.firstOrNull { it.id == down.id } ?: break
                                        if (!c.pressed) { c.consume(); break }
                                        change(valueAt(c.position.y))
                                        c.consume()
                                    }
                                } finally {
                                    end()
                                }
                            }
                        }
                ) {
                    val pad = 14.dp.toPx()
                    val trackX = size.width * 0.28f
                    fun yOf(v: Int) = pad + (1f - (v - Tempo.MIN).toFloat() / (Tempo.MAX - Tempo.MIN)) * (size.height - 2 * pad)
                    val thick = 6.dp.toPx()
                    drawLine(trackColor, Offset(trackX, pad), Offset(trackX, size.height - pad), strokeWidth = thick, cap = StrokeCap.Round)
                    drawLine(fillColor, Offset(trackX, size.height - pad), Offset(trackX, yOf(bpm)), strokeWidth = thick, cap = StrokeCap.Round)
                    // The tempo marks, with their names
                    for ((v, name) in Tempo.marks) {
                        val y = yOf(v)
                        val here = v == bpm
                        drawLine(
                            if (here) StarGold else labelColor.copy(alpha = 0.6f),
                            Offset(trackX - 9.dp.toPx(), y), Offset(trackX + 9.dp.toPx(), y),
                            strokeWidth = (if (here) 2.5.dp else 1.dp).toPx()
                        )
                        val text = measurer.measure(
                            "$name $v",
                            androidx.compose.ui.text.TextStyle(
                                fontSize = if (here) 14.sp else 12.sp,
                                color = if (here) StarGold else labelColor,
                                fontWeight = if (here) androidx.compose.ui.text.font.FontWeight.Bold else null
                            )
                        )
                        drawText(text, topLeft = Offset(trackX + 16.dp.toPx(), y - text.size.height / 2f))
                    }
                    // The thumb
                    drawCircle(StarGold, radius = 12.dp.toPx(), center = Offset(trackX, yOf(bpm)))
                    drawCircle(Color.White, radius = 4.dp.toPx(), center = Offset(trackX, yOf(bpm)))
                }
                Text(
                    stringResource(R.string.tempo_slider_hint),
                    fontSize = 11.sp,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(top = 6.dp)
                )
            }
        }
    }
}

/**
 * What the microphone hears right now, as a bar: past the gold mark a sound counts as a press.
 * Lets the player see that the microphone listens, and set the sensitivity by it.
 */
@Composable
private fun MicLevelMeter(micRef: Array<MicInput?>, sensitivity: Int, active: Boolean) {
    var level by remember { mutableFloatStateOf(0f) }
    var mark by remember { mutableFloatStateOf(0f) }
    var failed by remember { mutableStateOf(false) }
    LaunchedEffect(active) {
        while (active) {
            val m = micRef[0]
            if (m != null) {
                // -90 dB .. -10 dB across the bar
                fun share(db: Float) = ((db + 90f) / 80f).coerceIn(0f, 1f)
                level = share(m.levelDb)
                mark = share(m.floorLevelDb + sensitivity)
                failed = m.failed
            }
            delay(60)
        }
        level = 0f
    }
    Column(Modifier.padding(top = 6.dp)) {
        Text(
            stringResource(if (!active) R.string.mic_level_off else if (failed) R.string.mic_failed else R.string.mic_level),
            fontSize = 13.sp,
            color = if (failed) Miss else MaterialTheme.colorScheme.onSurfaceVariant
        )
        Box(
            Modifier
                .padding(top = 4.dp)
                .fillMaxWidth()
                .height(10.dp)
                .background(Ink.copy(alpha = 0.1f), RoundedCornerShape(5.dp))
        ) {
            Box(
                Modifier
                    .fillMaxWidth(level)
                    .fillMaxHeight()
                    .background(if (level >= mark && active) ReleaseGreen else Ink.copy(alpha = 0.45f), RoundedCornerShape(5.dp))
            )
            if (active) Box(
                Modifier
                    .fillMaxWidth(mark)
                    .fillMaxHeight()
                    .wrapContentWidth(Alignment.End)
                    .width(2.dp)
                    .background(StarGold)
            )
        }
    }
}
