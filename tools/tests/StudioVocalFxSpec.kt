package com.jimpraise.instru
import java.io.File
import kotlin.math.*

fun main(args: Array<String>) {
    fun wave(file: File, frames: Int, f: (Int) -> Double) {
        file.outputStream().buffered().use { out ->
            repeat(frames) { i ->
                val x = (f(i).coerceIn(-1.0, 0.99995) * 32768).roundToInt()
                repeat(2) { out.write(x and 255); out.write((x shr 8) and 255) }
            }
        }
    }
    fun samples(f: File): FloatArray {
        val bytes = f.readBytes()
        return FloatArray(bytes.size / 4) {
            ((bytes[4 * it].toInt() and 255) or (bytes[4 * it + 1].toInt() shl 8)).toShort() / 32768f
        }
    }
    fun freq(x: FloatArray, start: Int, end: Int): Double {
        val crossings = (start+1 until end).filter { x[it-1] < 0 && x[it] >= 0 }
        return (crossings.size - 1) * 44100.0 / (crossings.last() - crossings.first())
    }
    fun rms(x: FloatArray, start: Int, end: Int): Double =
        sqrt((start until end).sumOf { x[it].toDouble() * x[it] } / (end - start))
    val dir = File(args[0]); val src = File(dir, "src.pcm"); val dst = File(dir, "dst.pcm")
    val pitch = mapOf(StudioFxType.PITCH to StudioFxSetting(true, StudioFxPreset.STRONG, 1f))
    wave(src, 88200) { .5 * sin(2 * PI * 307 * it / 44100.0) }
    val raw = src.readBytes()
    println(StudioVocalFx.render(src, dst, StudioVocalFxSettings()))
    check(raw.contentEquals(dst.readBytes()))
    check(StudioVocalFx.render(src, dst, StudioVocalFxSettings(pitch), { if (it < 44100) 2 else 4 }) == 88200L)
    val d = samples(dst)
    val a = freq(d, 8000, 37000)
    val b = freq(d, 52000, 81000)
    println("two pitch targets: Dmaj=$a Hz; Emaj=$b Hz")
    check(abs(a - 293.665) < 4)
    check(abs(b - 311.127) < 4)
    check(raw.contentEquals(src.readBytes()))
    StudioVocalFx.render(src, dst, StudioVocalFxSettings(pitch, false, 2), { 0 })
    check(abs(freq(samples(dst), 8000, 81000) - 293.665) < 4)
    StudioVocalFx.render(src, dst, StudioVocalFxSettings(pitch), { -1 })
    check(raw.contentEquals(dst.readBytes()))
    for (type in StudioFxType.entries.filter { it != StudioFxType.PITCH }) {
        val cfg = StudioVocalFxSettings(mapOf(type to StudioFxSetting(true, StudioFxPreset.STRONG, 1f)))
        when (type) {
            StudioFxType.DELAY, StudioFxType.REVERB -> wave(src, 44100) { if (it == 0) .5 else 0.0 }
            StudioFxType.GATE, StudioFxType.DENOISE -> wave(src, 44100) { .004 * sin(2 * PI * 1200 * it / 44100.0) }
            StudioFxType.DEESSER -> wave(src, 44100) { .6 * sin(2 * PI * 7500 * it / 44100.0) }
            else -> wave(src, 44100) { .9 * sin(2 * PI * 200 * it / 44100.0) }
        }
        check(StudioVocalFx.render(src, dst, cfg) == 44100L)
        val input = samples(src); val output = samples(dst)
        val amplitude = rms(output, 4000, 44000)
        val before = rms(input, 4000, 44000)
        if (type == StudioFxType.DELAY || type == StudioFxType.REVERB) {
            check((1000 until 44100).any { abs(output[it]) > .01f })
        } else {
            check(amplitude < 0.97 * before)
        }
        println("$type: rms $before -> $amplitude")
    }
    check(StudioVocalFx.render(src, dst, StudioVocalFxSettings(), cancelled = { true }) == -1L)
    check(runCatching { StudioVocalFx.render(src, src, StudioVocalFxSettings()) }.isFailure)
    println("Vocal FX functional checks passed")
}
