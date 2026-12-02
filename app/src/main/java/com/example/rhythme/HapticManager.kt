package com.example.rhythme

import android.content.Context
import android.os.Build
import android.os.SystemClock
import android.os.VibrationEffect
import android.os.Vibrator
import android.os.VibratorManager

class HapticManager(context: Context) {
    private val vibrator: Vibrator = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
        context.getSystemService(VibratorManager::class.java)?.defaultVibrator
            ?: context.getSystemService(Vibrator::class.java)!!
    } else {
        @Suppress("DEPRECATION")
        context.getSystemService(Vibrator::class.java)!!
    }

    /**
     * The player's choice of vibration strength, 0.1..1. It scales every vibration on motors
     * with amplitude control; on/off-only motors always run at their one strength.
     */
    @Volatile var strength = 1f

    private fun scaled(amplitude: Int): Int = (amplitude * strength).toInt().coerceIn(1, 255)

    fun vibrate(durationMs: Long, amplitude: Int = VibrationEffect.DEFAULT_AMPLITUDE) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            // createOneShot throws on 0: valid values are DEFAULT_AMPLITUDE or 1..255
            val safeAmplitude = when {
                !vibrator.hasAmplitudeControl() -> VibrationEffect.DEFAULT_AMPLITUDE
                amplitude == VibrationEffect.DEFAULT_AMPLITUDE -> if (strength < 1f) scaled(255) else amplitude
                else -> scaled(amplitude)
            }
            val effect = VibrationEffect.createOneShot(durationMs, safeAmplitude)
            vibrator.cancel()
            vibrator.vibrate(effect)
        }
    }

    /** False on on/off-only motors (e.g. Galaxy A24): every vibration is full strength there. */
    val hasAmplitudeControl: Boolean =
        Build.VERSION.SDK_INT >= Build.VERSION_CODES.O && vibrator.hasAmplitudeControl()

    private var holdActive = false

    /** Tap on each beat, longer when accented (beat 1 of the bar). Skipped during a hold: the hold pattern owns the motor. */
    fun tick(accent: Int = 0) {
        if (holdActive) return
        vibrate(tickMs(accent), 255)
    }

    private fun tickMs(accent: Int): Long = when (accent) { 2 -> 50L; 1 -> 35L; else -> 25L }

    /** Demo mode: one firm tap where each note of the guide starts. */
    fun cue() {
        if (holdActive) return
        vibrate(60, 255)
    }

    /** Demo mode: the player's own press, two quick light taps, unlike the guide's single firm one. */
    fun touch() {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O || holdActive) return
        vibrator.cancel()
        val amp = if (hasAmplitudeControl) scaled(230) else 255
        vibrator.vibrate(VibrationEffect.createWaveform(longArrayOf(0, 28, 50, 28), intArrayOf(0, amp, 0, amp), -1))
    }

    /**
     * Imitate mode: the player's own press, the same two light taps, then one steady even buzz for
     * as long as the finger stays down (until [endHold]). Steady, unlike the swelling "you lead" hold.
     */
    fun touchAndHold() {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O) return
        val tap = if (hasAmplitudeControl) scaled(230) else 255
        val steady = if (hasAmplitudeControl) scaled(150) else 255
        holdActive = true // the guide's taps don't break into it
        vibrator.cancel()
        vibrator.vibrate(
            VibrationEffect.createWaveform(
                longArrayOf(0, 28, 40, 1000),
                intArrayOf(0, tap, 0, steady),
                3 // the last, steady part repeats until release
            )
        )
    }

    /**
     * Plays a hold as one looping waveform, so timing doesn't depend on the UI thread. Every cycle
     * of [cycleMs] (the note's length) starts weak and ends strong, then starts over: the same
     * cycle as the ring, the pad's fill and the tone. Motors without amplitude control pulse
     * slowly at first and faster toward the end instead.
     * [playFrom] > [startAt] rejoins a hold already in progress (e.g. the tempo changed).
     * All times are SystemClock.uptimeMillis().
     */
    fun startHold(startAt: Long, cycleMs: Long, playFrom: Long = startAt) {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O || cycleMs <= 0) return
        val cycle = if (hasAmplitudeControl) rampCycle(cycleMs) else pulseCycle(cycleMs)
        val timings = mutableListOf<Long>()
        val amplitudes = mutableListOf<Int>()

        // Joining mid-cycle: the rest of the cycle in progress is played once...
        val offset = Math.floorMod(playFrom - startAt, cycleMs)
        if (offset > 0) {
            var at = 0L
            for ((ms, amplitude) in cycle) {
                val end = at + ms
                if (end > offset) {
                    timings += end - maxOf(at, offset)
                    amplitudes += amplitude
                }
                at = end
            }
        }
        // ...then whole cycles repeat until release
        val repeatFrom = timings.size
        for ((ms, amplitude) in cycle) {
            timings += ms
            amplitudes += amplitude
        }

        holdActive = true
        vibrator.cancel()
        vibrator.vibrate(VibrationEffect.createWaveform(timings.toLongArray(), amplitudes.toIntArray(), repeatFrom))
    }

    /** One cycle with amplitude control: a buzz that grows from faint to full, then a breath of silence. */
    private fun rampCycle(cycleMs: Long): List<Pair<Long, Int>> {
        val gap = (cycleMs / 8).coerceIn(10L, 40L).coerceAtMost(cycleMs / 2)
        val buzz = cycleMs - gap
        val steps = (buzz / 20).toInt().coerceIn(1, 60)
        val stepMs = buzz / steps
        val out = ArrayList<Pair<Long, Int>>(steps + 1)
        for (i in 0 until steps) {
            val p = (i + 1f) / steps
            val ms = if (i == steps - 1) buzz - stepMs * (steps - 1) else stepMs // the last step takes the remainder
            out += ms to scaled((70 + 185 * p).toInt()) // clearly felt from the start, full at the end
        }
        if (gap > 0) out += gap to 0
        return out
    }

    /**
     * One cycle on an on/off motor, which has one strength only: "weak to strong" is made with
     * the share of time the motor is on. It starts as short buzzes with pauses and ends as an
     * almost continuous buzz, so it feels as strong as a steady vibration by the end of the cycle.
     */
    private fun pulseCycle(cycleMs: Long): List<Pair<Long, Int>> {
        val out = ArrayList<Pair<Long, Int>>()
        var t = 0L
        while (cycleMs - t >= 60) {
            val p = t.toFloat() / cycleMs
            val on = (35 + 85 * p).toLong().coerceAtMost(cycleMs - t - 15) // 35 ms buzzes growing to 120 ms
            out += on to 255
            t += on
            val gap = (70 - 55 * p).toLong().coerceIn(15L, cycleMs - t)    // 70 ms pauses shrinking to 15 ms
            out += gap to 0
            t += gap
        }
        if (out.isEmpty()) return listOf(cycleMs to 255) // too short for a pattern: one buzz
        val left = cycleMs - t
        if (left > 25) { // fill the tail with a last buzz and a short breath before the cycle starts over
            out += (left - 12) to 255
            out += 12L to 0
        } else if (left > 0) {
            out[out.lastIndex] = (out.last().first + left) to 0
        }
        return out
    }

    /** Ends the hold's vibration. */
    fun endHold() {
        holdActive = false
        vibrator.cancel()
    }

    /** Celebration: three quick taps and a long one, rising like a fanfare. */
    fun celebrate() {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O) return
        holdActive = false
        vibrator.cancel()
        vibrator.vibrate(VibrationEffect.createWaveform(longArrayOf(0, 40, 70, 40, 70, 40, 90, 220), -1))
    }

    fun stop() {
        holdActive = false
        vibrator.cancel()
    }
}
