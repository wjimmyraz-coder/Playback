package com.jimpraise.instru
import java.io.ByteArrayOutputStream
import java.io.File
import java.io.IOException
import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.util.concurrent.CancellationException
import java.util.zip.ZipInputStream
import kotlin.math.PI
import kotlin.math.sin
private fun makePcm(path: File, n: Int, generator: (Int) -> Pair<Int, Int>) {
    path.parentFile.mkdirs()
    val pcm = ByteBuffer.allocate(n * 4).order(ByteOrder.LITTLE_ENDIAN)
    repeat(n) { i -> val (l, r) = generator(i); pcm.putShort(l.toShort()); pcm.putShort(r.toShort()) }
    path.writeBytes(pcm.array())
}
private fun samples(wav: ByteArray, frame: Int): Pair<Int, Int> {
    val b = ByteBuffer.wrap(wav).order(ByteOrder.LITTLE_ENDIAN)
    return b.getShort(44 + 4 * frame).toInt() to b.getShort(46 + 4 * frame).toInt()
}
fun main(args: Array<String>) {
    val root = File(args[0]); val dir = File(root, "project").apply { mkdirs() }
    makePcm(File(root, "_cache/one.pcm"), 6) { i -> (100 + i * 10) to (200 + i * 10) }
    makePcm(File(dir, "media/two.pcm"), 6) { i -> (1000 + i * 100) to (2000 + i * 100) }
    val tracks = listOf(
        StudioTrack("a", "A", StudioTrackType.INSTRU, pan = -1f, clips = listOf(StudioClip("a1", "../_cache/one.pcm", 6, 2, 1, 3))),
        StudioTrack("b", "../B", StudioTrackType.VOCAL, volume = 0.5f, mute = true, clips = listOf(StudioClip("b1", "media/two.pcm", 6, 1, 0, 3)))
    )
    val original = File(root, "_cache/one.pcm").readBytes()
    val originalVocal = File(dir, "media/two.pcm").readBytes()
    val p = StudioProject("test", "Export test", tracks)
    fun write(project: StudioProject, format: StudioExport.Format) = ByteArrayOutputStream().also {
        StudioExport.write(dir, project, it, format)
    }.toByteArray()
    val wav = write(p, StudioExport.Format.WAV)
    check(wav.size == 64)
    check(String(wav, 0, 4) == "RIFF")
    check(samples(wav, 0) == (0 to 0))
    check(samples(wav, 1) == (0 to 0))
    check(samples(wav, 2) == (110 to 0))
    check(samples(wav, 4) == (130 to 0))
    val solo = write(p.copy(tracks = listOf(tracks[0], tracks[1].copy(mute = false, solo = true))), StudioExport.Format.WAV)
    check(samples(solo, 2) == (550 to 1050))
    ZipInputStream(write(p, StudioExport.Format.STEMS_ZIP).inputStream()).use {
        val a = it.nextEntry
        check(a.name == "01_instru_A.wav")
        check(it.readBytes().contentEquals(wav))
        val b = it.nextEntry
        check(b.name.startsWith("02_vocal_") && '/' !in b.name)
        val stem = it.readBytes()
        check(stem.size == 64 && samples(stem, 1) == (500 to 1000))
        check(samples(stem, 0) == (0 to 0) && samples(stem, 4) == (0 to 0))
        check(it.nextEntry == null)
    }
    val n = 44100
    makePcm(File(dir, "media/tone.pcm"), n) { i -> (10000 * sin(2 * PI * 440 * i / n)).toInt().let { it to it } }
    val mp3p = p.copy(tracks = listOf(tracks[0].copy(pan = 0f, clips = listOf(StudioClip("tone", "media/tone.pcm", n.toLong(), 0, 0, n.toLong())))))
    File(root, "tone.mp3").writeBytes(write(mp3p, StudioExport.Format.MP3))
    val quiet = File(dir, "media/quiet.pcm")
    makePcm(quiet, n) { i -> (260 * sin(2 * PI * 440 * i / n)).toInt().let { it to it } }
    val fx = StudioVocalFxSettings(mapOf(StudioFxType.GATE to StudioFxSetting(true, StudioFxPreset.STRONG, 1f)))
    val clip = StudioClip("quiet", "media/quiet.pcm", n.toLong(), 0, 0, n.toLong())
    val dry = quiet.readBytes()
    val wet = write(p.copy(tracks = listOf(StudioTrack("gate", "Gate", StudioTrackType.VOCAL,
        clips = listOf(clip), fx = fx))), StudioExport.Format.WAV)
    val raw = write(p.copy(tracks = listOf(StudioTrack("instru", "Instru", StudioTrackType.INSTRU,
        clips = listOf(clip), fx = fx))), StudioExport.Format.WAV)
    check(raw.copyOfRange(44, raw.size).contentEquals(dry)) { "Instrumental should remain dry" }
    check(kotlin.math.abs(samples(wet, 40020).first) < kotlin.math.abs(samples(raw, 40020).first) / 3)
    check(quiet.readBytes().contentEquals(dry)) { "FX must not rewrite dry recording" }
    check(runCatching {
        StudioExport.write(dir, p, ByteArrayOutputStream(), StudioExport.Format.WAV, cancelled = { true })
    }.exceptionOrNull() is CancellationException)
    check(runCatching {
        val missing = tracks[0].copy(clips = listOf(tracks[0].clips.first().copy(source = "media/missing.pcm")))
        write(p.copy(tracks = listOf(missing)), StudioExport.Format.WAV)
    }.exceptionOrNull() is IOException)
    check(File(root, "_cache/one.pcm").readBytes().contentEquals(original))
    check(File(dir, "media/two.pcm").readBytes().contentEquals(originalVocal))
    println("PASS: trimmed timeline, pan/mute/solo, share-cache access, aligned WAV stems, vocal-only FX, cancellation, offline MP3 output")
}
