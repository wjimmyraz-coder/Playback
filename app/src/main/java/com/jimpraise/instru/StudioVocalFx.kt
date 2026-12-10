package com.jimpraise.instru

import java.io.BufferedOutputStream
import java.io.File
import java.io.FileOutputStream
import java.io.RandomAccessFile
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.exp
import kotlin.math.ln
import kotlin.math.max
import kotlin.math.pow
import kotlin.math.roundToInt
import kotlin.math.sin
import kotlin.math.sqrt

enum class StudioFxType { PITCH, REVERB, DELAY, COMPRESSOR, EQ, GATE, DEESSER, LIMITER, DENOISE }
enum class StudioFxPreset { GENTLE, BALANCED, STRONG }
data class StudioFxSetting(
    val enabled: Boolean = false,
    val preset: StudioFxPreset = StudioFxPreset.BALANCED,
    val amount: Float = 0.5f
)
data class StudioVocalFxSettings(
    val effects: Map<StudioFxType, StudioFxSetting> = emptyMap(),
    val automaticKey: Boolean = true,
    val manualKey: Int = 0
) {
    fun setting(type: StudioFxType) = effects[type] ?: StudioFxSetting()
    val active: Boolean get() = effects.values.any { it.enabled && it.amount > 0f }
}

/** Non-destructive 44.1 kHz stereo S16LE vocal processing. No native codecs, network, or Android state. */
object StudioVocalFx {
    private const val RATE = 44100
    private const val HOP = 512
    private const val DOWNSAMPLE = 4
    private const val ANALYSIS = 320
    private const val MIN_LAG = 13
    private const val MAX_LAG = 158
    private val major = intArrayOf(0, 2, 4, 5, 7, 9, 11)
    private val minor = intArrayOf(0, 2, 3, 5, 7, 8, 10)
    private val overlap = FloatArray(HOP) {
        (0.5 - 0.5 * cos(PI * it / HOP)).toFloat()
    }
    private fun db(v: Double) = 10.0.pow(v / 20.0).toFloat()
    private fun alpha(hz: Double) = (1.0 - exp(-2.0 * PI * hz / RATE)).toFloat()

    /** Returns the number of frames written, or -1 on cancellation. Do not publish a cancelled scratch file. */
    fun render(
        src: File, dst: File, settings: StudioVocalFxSettings,
        keyAt: (Long) -> Int = { -1 },
        cancelled: () -> Boolean = { false }
    ): Long {
        require(src.canonicalFile != dst.canonicalFile) { "Vocal rendering must not overwrite the source" }
        var written = 0L
        RandomAccessFile(src, "r").use { file ->
            BufferedOutputStream(FileOutputStream(dst), 65536).use { out ->
                val frames = file.length() / 4
                if (!settings.active) {
                    val bytes = ByteArray(65536)
                    while (written < frames) {
                        if (cancelled()) return -1L
                        val n = minOf((frames - written) * 4, bytes.size.toLong()).toInt()
                        file.readFully(bytes, 0, n)
                        out.write(bytes, 0, n)
                        written += n / 4
                    }
                    return written
                }
                val input = Input(file, frames)
                val pitch = settings.setting(StudioFxType.PITCH)
                val doPitch = pitch.enabled && pitch.amount > 0f
                val designer = if (doPitch) Pitch(input, pitch) else null
                val chain = Chain(settings)
                val result = FloatArray(2)
                var nextGrain: Grain? = null
                fun key(frame: Long): Int = if (settings.automaticKey) keyAt(frame) else settings.manualKey
                while (written < frames) {
                    if (cancelled()) return -1L
                    val count = minOf(HOP.toLong(), frames - written).toInt()
                    val a = nextGrain ?: designer?.grain(written, key(written))
                    // Clamp key lookup to the last actual frame when the end grain runs past the clip.
                    val b = designer?.grain(written + HOP, key((written + HOP).coerceAtMost(frames - 1)))
                    nextGrain = b
                    for (i in 0 until count) {
                        val frame = written + i
                        if (a != null && b != null && (a.ratio != 1.0 || b.ratio != 1.0 ||
                                    a.anchor != a.center.toDouble() || b.anchor != b.center.toDouble())) {
                            val weight = overlap[i]
                            val x = a.anchor + i * a.ratio
                            val y = b.anchor + (i - HOP) * b.ratio
                            result[0] = input.linear(x, 0) * (1f - weight) + input.linear(y, 0) * weight
                            result[1] = input.linear(x, 1) * (1f - weight) + input.linear(y, 1) * weight
                        } else {
                            result[0] = input.sample(frame, 0)
                            result[1] = input.sample(frame, 1)
                        }
                        chain.process(result)
                        writeSample(out, result[0]); writeSample(out, result[1])
                    }
                    written += count
                }
            }
        }
        return if (cancelled()) -1L else written
    }

    private fun writeSample(out: BufferedOutputStream, sample: Float) {
        val n = (sample.coerceIn(-1f, 32767 / 32768f) * 32768f).roundToInt()
        out.write(n and 255); out.write((n shr 8) and 255)
    }

    private class Input(private val file: RandomAccessFile, private val frames: Long) {
        private var first = -16384L
        private var count = 0
        private val data = ByteArray(16384 * 4)
        fun sample(frame: Long, channel: Int): Float {
            if (frame < 0 || frame >= frames) return 0f
            if (frame < first || frame >= first + count) {
                first = (frame - 4096).coerceAtLeast(0)
                count = minOf(data.size / 4L, frames - first).toInt()
                file.seek(first * 4)
                file.readFully(data, 0, count * 4)
            }
            val i = ((frame - first) * 4).toInt() + 2 * channel
            return ((data[i].toInt() and 255) or (data[i + 1].toInt() shl 8)).toShort() / 32768f
        }
        fun linear(frame: Double, channel: Int): Float {
            if (frames == 0L) return 0f
            val p = frame.coerceIn(0.0, (frames - 1).toDouble())
            val f = p.toLong()
            val x = sample(f, channel)
            return if (f + 1 >= frames) x else x + (sample(f + 1, channel) - x) * (p - f).toFloat()
        }
        fun mono(frame: Long): Float = (sample(frame, 0) + sample(frame, 1)) * 0.5f
    }

    private data class Grain(val center: Long, val anchor: Double, val ratio: Double)

    private class Pitch(private val input: Input, private val setting: StudioFxSetting) {
        private val down = FloatArray(ANALYSIS + MAX_LAG)
        private val scores = DoubleArray(MAX_LAG + 1)
        private var previous: Grain? = null
        private var period = 0.0
        private var index = 0

        fun grain(center: Long, key: Int): Grain {
            if (index++ % 2 == 0) period = detect(center)
            val requested = if (key in 0..23 && period > 0.0) {
                val note = 69.0 + 12.0 * ln(RATE / (period * 440.0)) / ln(2.0)
                val strength = setting.amount.coerceIn(0f, 1f) * when (setting.preset) {
                    StudioFxPreset.GENTLE -> 0.55
                    StudioFxPreset.BALANCED -> 0.85
                    StudioFxPreset.STRONG -> 1.00
                }
                val target = target(note, key)
                2.0.pow(((target - note) * strength).coerceIn(-3.0, 3.0) / 12.0)
            } else 1.0
            val last = previous
            val correction = if (abs(requested - 1.0) < 0.001) 1.0 else {
                val smoothing = when (setting.preset) {
                    StudioFxPreset.GENTLE -> 0.32
                    StudioFxPreset.BALANCED -> 0.52
                    StudioFxPreset.STRONG -> 0.8
                }
                if (last == null || last.ratio == 1.0) requested
                else last.ratio + smoothing * (requested - last.ratio)
            }
            // Keep grain phase coherent while moving the source anchor no more than half a vocal period.
            val anchor = if (last != null && last.ratio != 1.0 && correction != 1.0 && period > 0.0) {
                val predicted = last.anchor + (center - last.center) * (last.ratio + correction) * 0.5
                predicted - ((predicted - center) / period).roundToInt() * period
            } else center.toDouble()
            return Grain(center, anchor, correction).also { previous = it }
        }

        private fun detect(center: Long): Double {
            val start = center - ANALYSIS * DOWNSAMPLE / 2L
            var energy = 0.0
            for (i in down.indices) {
                val at = start + i * DOWNSAMPLE
                var sum = 0f
                for (j in 0 until DOWNSAMPLE) sum += input.mono(at + j)
                val x = sum / DOWNSAMPLE
                down[i] = x
                if (i < ANALYSIS) energy += x * x
            }
            if (energy / ANALYSIS < 0.00006) return 0.0
            var running = 0.0
            scores[0] = 1.0
            for (lag in 1..MAX_LAG) {
                var error = 0.0
                for (i in 0 until ANALYSIS) {
                    val d = down[i] - down[i + lag]
                    error += d * d
                }
                running += error
                scores[lag] = if (running <= 1e-12) 1.0 else error * lag / running
            }
            var lag = MIN_LAG
            while (lag < MAX_LAG && scores[lag] >= 0.19) lag++
            if (lag == MAX_LAG) return 0.0
            while (lag < MAX_LAG - 1 && scores[lag + 1] < scores[lag]) lag++
            val a = scores[lag - 1]; val b = scores[lag]; val c = scores[lag + 1]
            val denom = a - 2 * b + c
            val adjust = if (abs(denom) > 1e-9) (0.5 * (a - c) / denom).coerceIn(-0.5, 0.5) else 0.0
            return (lag + adjust) * DOWNSAMPLE
        }
    }

    private fun target(midi: Double, key: Int): Int {
        val notes = if (key >= 12) minor else major
        val root = key % 12
        val center = midi.roundToInt()
        return (center - 3..center + 3)
            .filter { Math.floorMod(it - root, 12) in notes }
            .minByOrNull { abs(midi - it) } ?: center
    }

    private class Chain(private val settings: StudioVocalFxSettings) {
        private fun amount(type: StudioFxType): Float {
            val s = settings.setting(type)
            return if (!s.enabled) 0f else (s.amount * when (s.preset) {
                StudioFxPreset.GENTLE -> 0.65f
                StudioFxPreset.BALANCED -> 1f
                StudioFxPreset.STRONG -> 1.3f
            }).coerceIn(0f, 1f)
        }

        private val noise = amount(StudioFxType.DENOISE)
        private val gate = amount(StudioFxType.GATE)
        private val eq = amount(StudioFxType.EQ)
        private val deess = amount(StudioFxType.DEESSER)
        private val comp = amount(StudioFxType.COMPRESSOR)
        private val delay = amount(StudioFxType.DELAY)
        private val reverb = amount(StudioFxType.REVERB)
        private val limiter = amount(StudioFxType.LIMITER)
        private val dTap = if (delay > 0f) Echo((RATE * (0.105 + 0.285 * delay)).toInt(), 0.21f + 0.33f * delay) else null
        private val reflections = if (reverb > 0f) listOf(43, 61, 79, 109).mapIndexed { i, ms ->
            Echo(RATE * ms / 1000, 0.46f + 0.28f * reverb - i * 0.025f)
        } else emptyList()

        private val low = FloatArray(2)
        private val high = FloatArray(2)
        private val essLow = FloatArray(2)
        private val noiseLo = FloatArray(2)
        private val lastInput = FloatArray(2)
        private var noiseEnv = 0f
        private var gateEnv = 0f
        private var gateGain = 1f
        private var compEnv = 0f
        private var essEnv = 0f
        private var limitGain = 1f
        private val lowA = alpha(180.0)
        private val highA = alpha(2900.0)
        private val essA = alpha(4800.0)
        private val noiseA = alpha(3000.0)
        private val hp = exp(-2 * PI * 70 / RATE).toFloat()
        private val hpState = FloatArray(2)
        private val compThreshold = db(-8.0 - 16.0 * comp)
        private val gateThreshold = db(-65.0 + 29.0 * gate)
        private val essThreshold = db(-19.0 - 18.0 * deess)
        private val ceiling = db(-0.5 - 5.5 * limiter)

        fun process(out: FloatArray) {
            if (noise > 0f) {
                // Voice-focused denoise: remove rumble, then suppress quiet broadband/hiss.
                val level = max(abs(out[0]), abs(out[1]))
                noiseEnv += (level - noiseEnv) * if (level > noiseEnv) 0.014f else 0.00045f
                val keep = (noiseEnv / (0.011f + 0.019f * noise)).coerceIn(0f, 1f)
                for (c in 0..1) {
                    val x = out[c]
                    val h = hp * (hpState[c] + x - lastInput[c])
                    hpState[c] = h; lastInput[c] = x
                    noiseLo[c] += noiseA * (h - noiseLo[c])
                    out[c] = (noiseLo[c] + (h - noiseLo[c]) * (1f - noise * (1f - keep))) *
                            (1f - 0.8f * noise * (1f - keep) * (1f - keep))
                }
            }
            if (gate > 0f) {
                val peak = max(abs(out[0]), abs(out[1]))
                gateEnv += (peak - gateEnv) * if (peak > gateEnv) 0.045f else 0.0007f
                val target = if (gateEnv >= gateThreshold) 1f else 1f - 0.99f * gate
                gateGain += (target - gateGain) * if (target > gateGain) 0.025f else 0.0006f
                out[0] *= gateGain; out[1] *= gateGain
            }
            if (eq > 0f) {
                // Presence tilt: reduce lows and add high-mid/high content; linked across channels.
                for (c in 0..1) {
                    val x = out[c]
                    low[c] += (x - low[c]) * lowA
                    high[c] += (x - high[c]) * highA
                    out[c] = x - low[c] * (0.4f * eq) + (x - high[c]) * (0.48f * eq)
                }
            }
            if (deess > 0f) {
                val l = out[0]; val r = out[1]
                essLow[0] += essA * (l - essLow[0]); essLow[1] += essA * (r - essLow[1])
                val lHigh = l - essLow[0]; val rHigh = r - essLow[1]
                val level = max(abs(lHigh), abs(rHigh))
                essEnv += (level - essEnv) * if (level > essEnv) 0.04f else 0.0011f
                val cut = if (essEnv > essThreshold) deess * (1 - essThreshold / essEnv).coerceIn(0f, 0.93f) else 0f
                out[0] = l - lHigh * cut; out[1] = r - rHigh * cut
            }
            if (comp > 0f) {
                val peak = max(abs(out[0]), abs(out[1]))
                compEnv += (peak - compEnv) * if (peak > compEnv) 0.006f else 0.00022f
                val ratio = 1.30 + 3.2 * comp
                val gain = if (compEnv > compThreshold)
                    (compThreshold / compEnv).toDouble().pow(1.0 - 1.0 / ratio).toFloat() else 1f
                val makeup = 1f + 0.14f * comp
                out[0] *= gain * makeup; out[1] *= gain * makeup
            }
            if (dTap != null || reflections.isNotEmpty()) {
                val l = out[0]; val r = out[1]
                if (dTap != null) {
                    dTap.feed(l, r)
                    out[0] += dTap.wetL * (0.38f * delay); out[1] += dTap.wetR * (0.38f * delay)
                }
                if (reflections.isNotEmpty()) {
                    val mix = 0.17f * reverb
                    for (tap in reflections) {
                        tap.feed(l, r)
                        out[0] += (tap.wetL * 0.8f + tap.wetR * 0.2f) * mix
                        out[1] += (tap.wetR * 0.8f + tap.wetL * 0.2f) * mix
                    }
                }
            }
            if (limiter > 0f) {
                val peak = max(abs(out[0]), abs(out[1]))
                val goal = if (peak > ceiling) ceiling / peak else 1f
                limitGain = if (goal < limitGain) goal else limitGain + 0.0005f * (goal - limitGain)
                out[0] *= limitGain; out[1] *= limitGain
            }
        }
    }

    private class Echo(frames: Int, private val feedback: Float) {
        private val l = FloatArray(frames)
        private val r = FloatArray(frames)
        private var i = 0
        var wetL = 0f
            private set
        var wetR = 0f
            private set
        fun feed(left: Float, right: Float) {
            wetL = l[i]; wetR = r[i]
            l[i] = left + wetL * feedback
            r[i] = right + wetR * feedback
            if (++i == l.size) i = 0
        }
    }
}
