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
        val rec = try {
            AudioRecord(MediaRecorder.AudioSource.UNPROCESSED.takeIf { android.os.Build.VERSION.SDK_INT >= 24 } ?: MediaRecorder.AudioSource.MIC,
                rate, AudioFormat.CHANNEL_IN_MONO, AudioFormat.ENCODING_PCM_16BIT, maxOf(minBuf, hop * 8))
                .takeIf { it.state == AudioRecord.STATE_INITIALIZED }
                ?: AudioRecord(MediaRecorder.AudioSource.MIC, rate, AudioFormat.CHANNEL_IN_MONO, AudioFormat.ENCODING_PCM_16BIT, maxOf(minBuf, hop * 8))
        } catch (e: Exception) {
            Log.e("RhythmeMic", "Microphone unavailable", e)
            running = false
            return
        }
        if (rec.state != AudioRecord.STATE_INITIALIZED) { rec.release(); running = false; return }
        rec.startRecording()
        val buf = ShortArray(hop)
        val window = FloatArray(2048) // the last ~46 ms, for the pitch
        var floorDb = -60.0
        var on = false
        var aboveSteps = 0
        var belowSteps = 0
        var startAt = 0L
        val pitches = ArrayList<Double>()
        val latency = (hop * 1000L / rate) // what one read lags behind the sound
        try {
            while (running) {
                val n = rec.read(buf, 0, hop)
                if (n <= 0) continue
                val now = SystemClock.uptimeMillis() - latency
                System.arraycopy(window, n, window, 0, window.size - n)
                var sum = 0.0
                for (i in 0 until n) {
                    val v = buf[i] / 32768f
                    window[window.size - n + i] = v
                    sum += v * v
                }
                val db = 10 * log10(sum / n + 1e-12)
                val sens = sensitivityDb
                if (!on) {
                    if (db > floorDb + sens) {
                        if (++aboveSteps >= 2) { // two steps in a row: a sound, not a click of noise
                            on = true
                            belowSteps = 0
                            startAt = now - latency // it began one step ago
                            pitches.clear()
                            main.post { onStart(startAt) }
                        }
                    } else {
                        aboveSteps = 0
                        floorDb += (db - floorDb) * 0.05 // the room's quiet, learned slowly
                    }
                } else {
                    pitchOf(window, rate)?.let { pitches.add(it) }
                    if (db < floorDb + sens * 0.5) {
                        if (++belowSteps >= 4) { // ~50 ms of quiet: it has ended
                            on = false
                            aboveSteps = 0
                            val endAt = now - belowSteps * latency
                            val hz = if (pitches.size >= 3) pitches.sorted()[pitches.size / 2] else null
                            main.post { onEnd(endAt, hz) }
                        }
                    } else belowSteps = 0
                }
            }
        } finally {
            if (on) {
                val t = SystemClock.uptimeMillis()
                main.post { onEnd(t, null) }
            }
            rec.stop()
            rec.release()
        }
    }

    companion object {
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
