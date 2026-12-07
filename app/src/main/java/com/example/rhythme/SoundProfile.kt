package com.example.rhythme

import androidx.annotation.StringRes
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.log10
import kotlin.math.sin
import kotlin.math.sqrt

// What the microphone should take for a press. Each kind of sound has its own color (its spectrum,
// in a few bands from low to high) and its own way of being played:
//   percussive (clap, finger snap, drum): a hit starts the note and the next hit ends it;
//   sustained (voice, instruments): the sound starting is the press, its end the release, and it
//   must have a pitch (so a clap or a knock on the table is not taken for a sung note).
// The built-in colors are rough guesses for the usual sound; calibrating records the player's own
// sound a few times and from then on only a sound like it counts.

/** How many bands the spectrum is cut into, from [BAND_LOW_HZ] to [BAND_HIGH_HZ] (log spaced). */
internal const val BANDS = 12
private const val BAND_LOW_HZ = 90.0
private const val BAND_HIGH_HZ = 10000.0

internal enum class MicSource(
    @StringRes val nameRes: Int,
    /** A hit, not a held sound: one hit starts the note, the next one ends it. */
    val percussive: Boolean,
    /** The usual color: dB per band, relative (only the shape counts); null = any sound. */
    val template: FloatArray?
) {
    ANY(R.string.mic_src_any, false, null),
    CLAP(R.string.mic_src_clap, true, floatArrayOf(-12f, -10f, -8f, -5f, -2f, 1f, 3f, 4f, 4f, 2f, 0f, -3f)),
    SNAP(R.string.mic_src_snap, true, floatArrayOf(-15f, -14f, -12f, -10f, -7f, -4f, 0f, 3f, 5f, 5f, 2f, -2f)),
    DRUM(R.string.mic_src_drum, true, floatArrayOf(5f, 6f, 5f, 3f, 1f, -1f, -3f, -4f, -5f, -6f, -7f, -8f)),
    VOICE(R.string.mic_src_voice, false, floatArrayOf(-2f, 3f, 5f, 5f, 4f, 2f, 0f, -3f, -6f, -9f, -12f, -14f)),
    WHISTLE(R.string.mic_src_whistle, false, floatArrayOf(-14f, -13f, -12f, -10f, -8f, -4f, 2f, 6f, 4f, -2f, -8f, -12f)),
    PIANO(R.string.mic_src_piano, false, floatArrayOf(0f, 3f, 4f, 4f, 3f, 1f, -1f, -3f, -6f, -9f, -12f, -14f)),
    GUITAR(R.string.mic_src_guitar, false, floatArrayOf(-1f, 3f, 4f, 4f, 3f, 2f, 0f, -2f, -5f, -8f, -11f, -13f)),
    FLUTE(R.string.mic_src_flute, false, floatArrayOf(-10f, -6f, -2f, 2f, 4f, 4f, 3f, 0f, -3f, -7f, -10f, -13f)),
    VIOLIN(R.string.mic_src_violin, false, floatArrayOf(-8f, -4f, 0f, 3f, 4f, 4f, 3f, 1f, -1f, -4f, -8f, -12f));

    /** Sustained sounds of this kind have a pitch (a drum or a clap don't). */
    val pitched: Boolean get() = !percussive && this != ANY
}

/**
 * What a sound must look like to count: its color ([shape], dB per band, mean removed) and how
 * alike a sound must be ([minMatch], -1..1). [calibrated]: recorded from the player's own sound.
 */
internal class SoundProfile(val source: MicSource, val shape: FloatArray?, val minMatch: Float, val calibrated: Boolean) {
    fun accepts(bands: FloatArray): Boolean = shape == null || match(bands) >= minMatch
    fun match(bands: FloatArray): Float = if (shape == null) 1f else similarity(shape, bands)

    /** Kept in the settings as "source;calibrated;match;b0,b1,…". */
    fun encode(): String = listOf(source.name, if (calibrated) "1" else "0", minMatch.toString(), shape?.joinToString(",") ?: "").joinToString(";")

    companion object {
        fun preset(source: MicSource) = SoundProfile(source, source.template?.let { centered(it) }, 0.35f, false)

        fun decode(s: String?, source: MicSource): SoundProfile {
            if (s.isNullOrEmpty()) return preset(source)
            return try {
                val p = s.split(";")
                if (p[0] != source.name || p[1] != "1") return preset(source)
                val shape = p[3].split(",").map { it.toFloat() }.toFloatArray()
                if (shape.size != BANDS) preset(source) else SoundProfile(source, shape, p[2].toFloat(), true)
            } catch (e: Exception) {
                preset(source)
            }
        }

        /**
         * From the bands of a few takes of the same sound: their mean color, and a bar for "alike"
         * a little under how alike the takes were to it (so the same sound passes, another doesn't).
         */
        fun fromTakes(source: MicSource, takes: List<FloatArray>): SoundProfile {
            val mean = FloatArray(BANDS)
            for (t in takes) { val c = centered(t); for (i in 0 until BANDS) mean[i] += c[i] / takes.size }
            val shape = centered(mean)
            val worst = takes.minOf { similarity(shape, it) }
            val bar = (worst - 0.15f).coerceIn(0.3f, 0.85f)
            return SoundProfile(source, shape, bar, true)
        }

        fun centered(x: FloatArray): FloatArray {
            val m = x.average().toFloat()
            return FloatArray(x.size) { x[it] - m }
        }

        /** How alike two colors are: the correlation of their shapes, -1..1. */
        fun similarity(a: FloatArray, b: FloatArray): Float {
            val ca = centered(a)
            val cb = centered(b)
            var ab = 0f; var aa = 0f; var bb = 0f
            for (i in ca.indices) { ab += ca[i] * cb[i]; aa += ca[i] * ca[i]; bb += cb[i] * cb[i] }
            return if (aa <= 1e-6f || bb <= 1e-6f) 0f else (ab / sqrt(aa * bb))
        }
    }
}

/** The color of a moment of sound: dB in [BANDS] log-spaced bands of a 1024-point spectrum. */
internal object Spectrum {
    private const val N = 1024
    private val hann = FloatArray(N) { (0.5 - 0.5 * cos(2 * PI * it / (N - 1))).toFloat() }

    fun bands(x: FloatArray, rate: Int): FloatArray {
        val re = FloatArray(N)
        val im = FloatArray(N)
        val off = x.size - N
        for (i in 0 until N) re[i] = (if (off + i >= 0) x[off + i] else 0f) * hann[i]
        fft(re, im)
        val out = FloatArray(BANDS)
        val binHz = rate.toDouble() / N
        val ratio = Math.pow(BAND_HIGH_HZ / BAND_LOW_HZ, 1.0 / BANDS)
        for (b in 0 until BANDS) {
            val lo = BAND_LOW_HZ * Math.pow(ratio, b.toDouble())
            val hi = lo * ratio
            var k0 = (lo / binHz).toInt().coerceIn(1, N / 2 - 1)
            val k1 = (hi / binHz).toInt().coerceIn(k0, N / 2 - 1)
            var e = 0.0
            var n = 0
            while (k0 <= k1) { e += re[k0] * re[k0] + im[k0] * im[k0]; n++; k0++ }
            out[b] = (10 * log10(e / maxOf(n, 1) + 1e-12)).toFloat()
        }
        return out
    }

    /** In-place radix-2 FFT. */
    private fun fft(re: FloatArray, im: FloatArray) {
        val n = re.size
        var j = 0
        for (i in 1 until n) {
            var bit = n shr 1
            while (j and bit != 0) { j = j xor bit; bit = bit shr 1 }
            j = j xor bit
            if (i < j) {
                val tr = re[i]; re[i] = re[j]; re[j] = tr
                val ti = im[i]; im[i] = im[j]; im[j] = ti
            }
        }
        var len = 2
        while (len <= n) {
            val ang = -2 * PI / len
            val wr = cos(ang).toFloat()
            val wi = sin(ang).toFloat()
            var i = 0
            while (i < n) {
                var cr = 1f
                var ci = 0f
                for (k in 0 until len / 2) {
                    val ar = re[i + k + len / 2] * cr - im[i + k + len / 2] * ci
                    val ai = re[i + k + len / 2] * ci + im[i + k + len / 2] * cr
                    re[i + k + len / 2] = re[i + k] - ar
                    im[i + k + len / 2] = im[i + k] - ai
                    re[i + k] += ar
                    im[i + k] += ai
                    val ncr = cr * wr - ci * wi
                    ci = cr * wi + ci * wr
                    cr = ncr
                }
                i += len
            }
            len = len shl 1
        }
    }
}
