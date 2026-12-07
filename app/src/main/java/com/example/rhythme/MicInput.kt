package com.example.rhythme

import android.annotation.SuppressLint
import android.media.AudioFormat
import android.media.AudioRecord
import android.media.MediaRecorder
import android.os.Handler
import android.os.Looper
import android.os.Process
import android.os.SystemClock
import android.util.Log
import kotlin.math.abs
import kotlin.math.log10
import kotlin.math.ln
import kotlin.math.roundToInt
import kotlin.math.sqrt

/**
 * Playing into the microphone instead of pressing the pad: singing, clapping, or a real instrument.
 * A sound starting counts as a press and its end as the release, timed from the audio itself. While
 * it sounds its pitch is measured, so the note can be checked against the one that should be played.
 *
 * The level that counts as "a sound" follows the room: it sits [sensitivityDb] above the quiet
 * between notes (the noise floor), which it keeps learning.
 */
class MicInput(
    /** A sound began at this time (SystemClock.uptimeMillis). */
    private val onStart: (Long) -> Unit,
    /** It ended at this time; [hz] is its pitch (median while it sounded), or null for an unpitched sound (a clap). */
    private val onEnd: (Long, Double?) -> Unit
) {
    @Volatile var sensitivityDb = 14f
    /** What counts as a press (SoundProfile.kt); null: any sound loud enough. */
    @Volatile internal var profile: SoundProfile? = null
    /**
     * Calibrating: each sound heard is handed here (its bands and how far above the room's quiet it
     * was, dB) on the main thread, and nothing is pressed meanwhile.
     */
    @Volatile internal var capture: ((FloatArray, Float) -> Unit)? = null
    /** The last sound heard: whether it counted, and how alike it was to the profile (for the menu). */
    @Volatile var lastAccepted = false
        private set
    @Volatile var lastMatch = 0f
        private set
    @Volatile var lastHeardAt = 0L
        private set
    /** The level heard now and the room's quiet (dB), for the level meter in the menu. */
    @Volatile var levelDb = -90f
        private set
    @Volatile var floorLevelDb = -60f
        private set
    /** The microphone could not be opened or stopped giving sound. */
    @Volatile var failed = false
        private set
    @Volatile private var running = false
    private var thread: Thread? = null
    private val main = Handler(Looper.getMainLooper())

    @SuppressLint("MissingPermission") // started only once RECORD_AUDIO is granted
    fun start() {
        if (running) return
        running = true
        thread = Thread({ loop() }, "RhythmeMic").apply { start() }
    }

    fun stop() {
        running = false
        thread?.join(300)
        thread = null
    }

    @SuppressLint("MissingPermission")
    private fun loop() {
        Process.setThreadPriority(Process.THREAD_PRIORITY_URGENT_AUDIO)
        val rate = 44100
        val hop = 512 // ~12 ms per step: fine enough for the start of a sixteenth
        val minBuf = AudioRecord.getMinBufferSize(rate, AudioFormat.CHANNEL_IN_MONO, AudioFormat.ENCODING_PCM_16BIT)
        // VOICE_RECOGNITION: little processing (no noise suppression eating the notes) and, unlike
        // UNPROCESSED, every phone has it: some open UNPROCESSED without complaint and then give silence
        val rec = listOf(MediaRecorder.AudioSource.VOICE_RECOGNITION, MediaRecorder.AudioSource.MIC).firstNotNullOfOrNull { src ->
            try {
                AudioRecord(src, rate, AudioFormat.CHANNEL_IN_MONO, AudioFormat.ENCODING_PCM_16BIT, maxOf(minBuf, hop * 8))
                    .let { r -> if (r.state == AudioRecord.STATE_INITIALIZED) r else { r.release(); null } }
            } catch (e: Exception) {
                Log.e("RhythmeMic", "Microphone source $src unavailable", e)
                null
            }
        }
        if (rec == null) { failed = true; running = false; return }
        rec.startRecording()
        val buf = ShortArray(hop)
        val window = FloatArray(2048) // the last ~46 ms, for the pitch
        var floorDb = 0.0
        var calibrating = CALIBRATE_STEPS // the first moments only learn the room's quiet
        var onSteps = 0
        var errors = 0
        var on = false
        var aboveSteps = 0
        var belowSteps = 0
        var startAt = 0L
        var silent = false        // a sound that doesn't count (or a hit already counted): wait for its end
        var pendingSteps = -1     // a held sound waiting to show a pitch (-1: not waiting)
        var hitHeld = false       // percussive: a hit started a note, the next hit ends it
        var hitAt = 0L
        val pitches = ArrayList<Double>()
        val latency = (hop * 1000L / rate) // what one read lags behind the sound
        try {
            while (running) {
                val n = rec.read(buf, 0, hop)
                if (n <= 0) {
                    if (n < 0 && ++errors > 50) { failed = true; break } // the microphone is gone
                    Thread.sleep(10)
                    continue
                }
                errors = 0
                val now = SystemClock.uptimeMillis() - latency
                System.arraycopy(window, n, window, 0, window.size - n)
                var sum = 0.0
                for (i in 0 until n) {
                    val v = buf[i] / 32768f
                    window[window.size - n + i] = v
                    sum += v * v
                }
                val db = 10 * log10(sum / n + 1e-12)
                levelDb = db.toFloat()
                val sens = sensitivityDb
                if (calibrating > 0) {
                    floorDb = if (calibrating == CALIBRATE_STEPS) db else floorDb + (db - floorDb) * 0.2
                    calibrating--
                    floorLevelDb = floorDb.toFloat()
                    continue
                }
                floorLevelDb = floorDb.toFloat()
                val prof = profile
                val cap = capture
                // A percussive note left open too long: the closing hit was missed
                if (hitHeld && (cap != null || now - hitAt > MAX_HIT_NOTE_MS)) {
                    hitHeld = false
                    val t = now
                    if (cap == null) main.post { onEnd(t, null) }
                }
                if (!on) {
                    if (db > floorDb + sens) {
                        if (++aboveSteps >= 2) { // two steps in a row: a sound, not a click of noise
                            on = true
                            onSteps = 0
                            belowSteps = 0
                            startAt = now - latency // it began one step ago
                            pitches.clear()
                            pendingSteps = -1
                            val bands = if (cap != null || prof?.shape != null) Spectrum.bands(window, rate) else null
                            val match = if (bands != null && prof != null) prof.match(bands) else 1f
                            val ok = prof == null || bands == null || prof.accepts(bands)
                            lastMatch = match
                            lastHeardAt = now
                            when {
                                cap != null -> { // calibrating: hand it over, press nothing
                                    silent = true
                                    lastAccepted = true
                                    val above = (db - floorDb).toFloat()
                                    val b = bands!!
                                    main.post { cap(b, above) }
                                }
                                !ok -> { silent = true; lastAccepted = false }
                                prof != null && prof.source.percussive -> {
                                    // A hit: the first one starts the note, the next one ends it
                                    silent = true
                                    lastAccepted = true
                                    val t = startAt
                                    if (!hitHeld) { hitHeld = true; hitAt = t; main.post { onStart(t) } }
                                    else { hitHeld = false; main.post { onEnd(t, null) } }
                                }
                                prof != null && prof.source.pitched -> { silent = false; pendingSteps = 0 } // a pitch must show first
                                else -> {
                                    silent = false
                                    lastAccepted = true
                                    val t = startAt
                                    main.post { onStart(t) }
                                }
                            }
                        }
                    } else {
                        aboveSteps = 0
                        floorDb += (db - floorDb) * 0.05 // the room's quiet, learned slowly
                    }
                } else {
                    val pitch = if (!silent) pitchOf(window, rate) else null
                    pitch?.let { pitches.add(it) }
                    if (pendingSteps >= 0) {
                        if (pitch != null) { // it has a pitch: a played or sung note after all
                            pendingSteps = -1
                            lastAccepted = true
                            val t = startAt
                            main.post { onStart(t) }
                        } else if (++pendingSteps >= PITCH_WAIT_STEPS) { // no pitch: not a note
                            pendingSteps = -1
                            silent = true
                            lastAccepted = false
                        }
                    }
                    onSteps++
                    // A "sound" that never ends is the room (a fan, the app's own music from the
                    // speaker): it was taken for a note. Let it go and learn it as the new quiet.
                    val stuck = onSteps * hop * 1000L / rate > MAX_SOUND_MS
                    if (stuck) floorDb = db
                    if (stuck || db < floorDb + sens * 0.5) {
                        if (stuck || ++belowSteps >= (if (silent) 2 else 4)) { // ~50 ms of quiet: it has ended
                            on = false
                            aboveSteps = 0
                            val wasSilent = silent || pendingSteps >= 0
                            silent = false
                            pendingSteps = -1
                            if (!wasSilent) {
                                val endAt = now - belowSteps * latency
                                val hz = if (pitches.size >= 3) pitches.sorted()[pitches.size / 2] else null
                                main.post { onEnd(endAt, hz) }
                            }
                        }
                    } else belowSteps = 0
                }
            }
        } finally {
            if ((on && !silent && pendingSteps < 0) || hitHeld) {
                val t = SystemClock.uptimeMillis()
                main.post { onEnd(t, null) }
            }
            rec.stop()
            rec.release()
        }
    }

    companion object {
        /** About 0.3 s of listening to the room before anything counts. */
        private const val CALIBRATE_STEPS = 25
        /** No sung or played note lasts this long: past it, the "sound" is the room. */
        private const val MAX_SOUND_MS = 6000L
        /** A held sound has this many steps (~70 ms) to show a pitch, or it isn't a note. */
        private const val PITCH_WAIT_STEPS = 6
        /** A note started by a hit (a clap) that no second hit ended by then is let go. */
        private const val MAX_HIT_NOTE_MS = 5000L
        /**
         * The pitch of [x] (autocorrelation with the YIN normalization), 70..1200 Hz, or null when the
         * sound has no clear pitch.
         */
        fun pitchOf(x: FloatArray, rate: Int): Double? {
            val minLag = rate / 1200
            val maxLag = minOf(rate / 70, x.size / 2)
            val w = x.size - maxLag
            val d = FloatArray(maxLag + 1)
            for (lag in 1..maxLag) {
                var s = 0f
                for (i in 0 until w) { val diff = x[i] - x[i + lag]; s += diff * diff }
                d[lag] = s
            }
            // Cumulative mean normalized difference; the first dip under the threshold is the period
            var running = 0f
            var best = -1
            for (lag in 1..maxLag) {
                running += d[lag]
                val nd = if (running > 0f) d[lag] * lag / running else 1f
                d[lag] = nd
            }
            for (lag in minLag..maxLag) {
                if (d[lag] < 0.15f) {
                    var l = lag
                    while (l + 1 <= maxLag && d[l + 1] < d[l]) l++
                    best = l
                    break
                }
            }
            if (best <= 0) return null
            // Parabolic interpolation for a finer period
            val a = d[best - 1]
            val b = d[best]
            val c = if (best + 1 <= maxLag) d[best + 1] else b
            val denom = a - 2 * b + c
            val shift = if (abs(denom) > 1e-6f) 0.5f * (a - c) / denom else 0f
            return rate / (best + shift).toDouble()
        }

        /**
         * How far [sung] is from [wanted], in cents, ignoring the octave (a man singing a woman's note
         * an octave down is on the note): -600..600.
         */
        fun centsOff(sung: Double, wanted: Double): Int {
            var c = 1200 * ln(sung / wanted) / ln(2.0)
            c -= 1200 * (c / 1200).roundToInt()
            return c.roundToInt()
        }

        @Suppress("unused")
        private fun rms(x: FloatArray) = sqrt(x.sumOf { (it * it).toDouble() } / x.size)
    }
}
