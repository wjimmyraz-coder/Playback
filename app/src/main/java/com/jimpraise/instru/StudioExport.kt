package com.jimpraise.instru

import de.sciss.jump3r.mp3.BitStream
import de.sciss.jump3r.mp3.GainAnalysis
import de.sciss.jump3r.mp3.ID3Tag
import de.sciss.jump3r.mp3.Lame
import de.sciss.jump3r.mp3.MPEGMode
import de.sciss.jump3r.mp3.Presets
import de.sciss.jump3r.mp3.Quantize
import de.sciss.jump3r.mp3.QuantizePVT
import de.sciss.jump3r.mp3.Reservoir
import de.sciss.jump3r.mp3.Takehiro
import de.sciss.jump3r.mp3.VBRTag
import de.sciss.jump3r.mp3.Version
import de.sciss.jump3r.mpg.Common
import de.sciss.jump3r.mpg.Interface
import de.sciss.jump3r.mpg.MPGLib
import java.io.File
import java.io.FilterOutputStream
import java.io.IOException
import java.io.OutputStream
import java.io.RandomAccessFile
import java.util.concurrent.CancellationException
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream
import kotlin.math.min
import kotlin.math.roundToInt

/** Streaming export, called on the Studio worker. Never rewrites source media. */
object StudioExport {
    enum class Format(val mime: String, val extension: String) {
        WAV("audio/wav", "wav"),
        MP3("audio/mpeg", "mp3"),
        STEMS_ZIP("application/zip", "zip")
    }

    private const val BLOCK = 2048
    private const val BYTES_PER_FRAME = 4
    private const val MAX_WAV_DATA = 0xffff_ffffL - 36

    fun write(
        projectDir: File,
        project: StudioProject,
        output: OutputStream,
        format: Format,
        cancelled: () -> Boolean = { false },
        onProgress: (Float) -> Unit = {}
    ) {
        require(project.totalFrames > 0) { "Empty Studio project" }
        checkCancellation(cancelled)
        val end = project.totalFrames
        if (format != Format.MP3) {
            require(end <= MAX_WAV_DATA / BYTES_PER_FRAME) { "Timeline is too long for RIFF WAV" }
        }
        val solo = project.tracks.any { it.solo }
        val stems = format == Format.STEMS_ZIP
        fun audible(track: StudioTrack) = !track.mute && (!solo || track.solo)
        val input = project.tracks.filter { it.clips.isNotEmpty() && (stems || audible(it)) }
        val originalFiles = checkedSources(projectDir, input, cancelled)
        // Keep muted instrumentals as key context, but do not render muted FX for a mixdown.
        val prepareInput = if (stems) project else project.copy(tracks = project.tracks.map {
            if (it.type == StudioTrackType.VOCAL && !audible(it)) it.copy(fx = StudioVocalFxSettings()) else it
        })
        val needsFx = input.any { it.type == StudioTrackType.VOCAL && it.fx.active }
        val rendered = if (needsFx) StudioFxCache.prepare(projectDir, prepareInput, cancelled) else prepareInput
        val active = rendered.tracks.filter { it.clips.isNotEmpty() }
        val mixed = active.filter(::audible)
        val files = if (needsFx) checkedSources(projectDir, if (stems) active else mixed, cancelled) else originalFiles
        when (format) {
            Format.WAV -> writeWav(output, files, mixed, end, cancelled, onProgress)
            Format.MP3 -> StudioMp3Encoder().use { encoder ->
                render(files, mixed, end, cancelled, onProgress) { pcm, frames ->
                    encoder.write(output, pcm, frames)
                }
                checkCancellation(cancelled)
                encoder.finish(output)
            }
            Format.STEMS_ZIP -> {
                // A stem is isolated, with its gain/pan and FX, regardless of mute/solo.
                // Full timeline for each stem ensures alignment in an external editor.
                ZipOutputStream(object : FilterOutputStream(output) {
                    override fun write(b: ByteArray, off: Int, len: Int) = out.write(b, off, len)
                    override fun close() = out.flush()
                }).use { zip ->
                    active.forEachIndexed { index, track ->
                        checkCancellation(cancelled)
                        val name = track.name.trim().replace(Regex("[^\\p{L}\\p{N} ._-]"), "_")
                            .trim('.', ' ').take(60).ifEmpty { "Track" }
                        val kind = if (track.type == StudioTrackType.VOCAL) "vocal" else "instru"
                        zip.putNextEntry(ZipEntry("${(index + 1).toString().padStart(2, '0')}_${kind}_$name.wav"))
                        writeWav(zip, files, listOf(track), end, cancelled) { fraction ->
                            onProgress((index + fraction) / active.size)
                        }
                        zip.closeEntry()
                    }
                }
            }
        }
        output.flush()
        onProgress(1f)
    }

    private fun checkedSources(
        projectDir: File,
        tracks: List<StudioTrack>,
        cancelled: () -> Boolean
    ): Map<String, File> {
        val root = projectDir.canonicalFile
        // StudioSend uses a sibling decoded-playback cache shared by saved projects.
        val playbackCache = File(root.parentFile, "_cache").canonicalFile
        val files = HashMap<String, File>()
        val bounds = HashMap<String, Long>()
        for (track in tracks) for (clip in track.clips) {
            checkCancellation(cancelled)
            require(clip.start >= 0 && clip.offset >= 0 && clip.length >= 0 &&
                clip.offset <= clip.sourceFrames && clip.length <= clip.sourceFrames - clip.offset) {
                "Invalid Studio clip bounds"
            }
            val file = files.getOrPut(clip.source) {
                val source = File(root, clip.source).canonicalFile
                val inProject = source.path.startsWith(root.path + File.separator)
                val inPlaybackCache = clip.source.startsWith("../_cache/") &&
                    source.parentFile == playbackCache
                if ((!inProject && !inPlaybackCache) || !source.isFile) {
                    throw IOException("Missing or invalid Studio source: ${clip.label.ifBlank { track.name }}")
                }
                source
            }
            val available = bounds.getOrPut(clip.source) { file.length() / BYTES_PER_FRAME }
            if (clip.offset + clip.length > available) {
                throw IOException("Truncated Studio source: ${clip.label.ifBlank { track.name }}")
            }
        }
        return files
    }

    private fun writeWav(
        output: OutputStream,
        files: Map<String, File>,
        tracks: List<StudioTrack>,
        end: Long,
        cancelled: () -> Boolean,
        onProgress: (Float) -> Unit
    ) {
        val bytes = end * BYTES_PER_FRAME
        output.write("RIFF".toByteArray(Charsets.US_ASCII))
        output.le(bytes + 36, 4)
        output.write("WAVEfmt ".toByteArray(Charsets.US_ASCII))
        output.le(16, 4)
        output.le(1, 2)
        output.le(2, 2)
        output.le(STUDIO_SR.toLong(), 4)
        output.le((STUDIO_SR * BYTES_PER_FRAME).toLong(), 4)
        output.le(BYTES_PER_FRAME.toLong(), 2)
        output.le(16, 2)
        output.write("data".toByteArray(Charsets.US_ASCII))
        output.le(bytes, 4)
        render(files, tracks, end, cancelled, onProgress) { pcm, frames ->
            output.write(pcm, 0, frames * BYTES_PER_FRAME)
        }
    }

    private fun render(
        files: Map<String, File>,
        tracks: List<StudioTrack>,
        end: Long,
        cancelled: () -> Boolean,
        onProgress: (Float) -> Unit,
        sink: (ByteArray, Int) -> Unit
    ) {
        val sourcePcm = ByteArray(BLOCK * BYTES_PER_FRAME)
        val outputPcm = ByteArray(BLOCK * BYTES_PER_FRAME)
        val samples = FloatArray(BLOCK * 2)
        val readers = LinkedHashMap<String, RandomAccessFile>(32, 0.75f, true)
        val gains = tracks.map {
            val volume = it.volume.takeIf(Float::isFinite)?.coerceIn(0f, 1.5f) ?: 1f
            val pan = it.pan.takeIf(Float::isFinite)?.coerceIn(-1f, 1f) ?: 0f
            (volume * min(1f, 1f - pan)) to (volume * min(1f, 1f + pan))
        }
        var position = 0L
        var progressedAt = 0L
        try {
            while (position < end) {
                checkCancellation(cancelled)
                val frames = min(BLOCK.toLong(), end - position).toInt()
                samples.fill(0f)
                tracks.forEachIndexed { index, track ->
                    val (leftGain, rightGain) = gains[index]
                    for (clip in track.clips) {
                        val from = maxOf(position, clip.start)
                        val to = min(position + frames, clip.end)
                        if (to <= from) continue
                        val count = (to - from).toInt()
                        val reader = readers[clip.source] ?: run {
                            if (readers.size >= 24) {
                                val eldest = readers.entries.iterator()
                                val stale = eldest.next().value
                                eldest.remove()
                                stale.close()
                            }
                            RandomAccessFile(files.getValue(clip.source), "r").also {
                                readers[clip.source] = it
                            }
                        }
                        reader.seek((clip.offset + from - clip.start) * BYTES_PER_FRAME)
                        reader.readFully(sourcePcm, 0, count * BYTES_PER_FRAME)
                        var sample = ((from - position) * 2).toInt()
                        var byte = 0
                        repeat(count) {
                            samples[sample++] += readSample(sourcePcm, byte) * (leftGain / 32768f)
                            samples[sample++] += readSample(sourcePcm, byte + 2) * (rightGain / 32768f)
                            byte += BYTES_PER_FRAME
                        }
                    }
                }
                for (i in 0 until frames * 2) {
                    val value = (samples[i].coerceIn(-1f, 32767f / 32768f) * 32768f).roundToInt()
                    outputPcm[i * 2] = value.toByte()
                    outputPcm[i * 2 + 1] = (value shr 8).toByte()
                }
                sink(outputPcm, frames)
                position += frames
                if (position == end || position - progressedAt >= STUDIO_SR / 5) {
                    progressedAt = position
                    onProgress((position.toDouble() / end).toFloat())
                }
            }
        } finally {
            readers.values.forEach { runCatching { it.close() } }
        }
    }

    private fun checkCancellation(cancelled: () -> Boolean) {
        if (cancelled() || Thread.currentThread().isInterrupted) throw CancellationException("Studio export cancelled")
    }

    private fun OutputStream.le(value: Long, bytes: Int) {
        for (i in 0 until bytes) write((value ushr (8 * i)).toInt() and 0xff)
    }

    internal fun readSample(pcm: ByteArray, index: Int): Int =
        ((pcm[index].toInt() and 0xff) or (pcm[index + 1].toInt() shl 8)).toShort().toInt()
}

/** Jump3r LAME core: no Android codecs, desktop javax.sound, network or native binaries required. */
private class StudioMp3Encoder : java.io.Closeable {
    private val lame = Lame()
    private val flags = lame.lame_init()
    private val left = IntArray(2048)
    private val right = IntArray(2048)
    private val encoded = ByteArray(16384)

    init {
        val gain = GainAnalysis()
        val bits = BitStream()
        val presets = Presets()
        val qupvt = QuantizePVT()
        val quantize = Quantize()
        val tags = VBRTag()
        val version = Version()
        val id3 = ID3Tag()
        val reservoir = Reservoir()
        val takehiro = Takehiro()
        val mpg = MPGLib()
        val inter = Interface()
        val common = Common()
        lame.setModules(gain, bits, presets, qupvt, quantize, tags, version, id3, mpg)
        bits.setModules(gain, mpg, version, tags)
        id3.setModules(bits, version)
        presets.setModules(lame)
        quantize.setModules(bits, reservoir, qupvt, takehiro)
        qupvt.setModules(takehiro, reservoir, lame.enc.psy)
        reservoir.setModules(bits)
        takehiro.setModules(qupvt)
        tags.setModules(lame, bits, version)
        mpg.setModules(inter, common)
        inter.setModules(tags, common)
        flags.num_channels = 2
        flags.in_samplerate = STUDIO_SR
        flags.out_samplerate = STUDIO_SR
        flags.brate = 192
        flags.mode = MPEGMode.JOINT_STEREO
        flags.quality = 3
        flags.bWriteVbrTag = false
        flags.findReplayGain = false
        flags.decode_on_the_fly = false
        id3.id3tag_init(flags)
        flags.write_id3tag_automatic = false
        val result = lame.lame_init_params(flags)
        if (result != 0) {
            lame.lame_close(flags)
            throw IOException("MP3 encoder initialization failed ($result)")
        }
    }

    fun write(output: OutputStream, pcm: ByteArray, frames: Int) {
        for (i in 0 until frames) {
            left[i] = StudioExport.readSample(pcm, i * 4) shl 16
            right[i] = StudioExport.readSample(pcm, i * 4 + 2) shl 16
        }
        val bytes = lame.lame_encode_buffer_int(flags, left, right, frames, encoded, 0, encoded.size)
        if (bytes < 0) throw IOException("MP3 encoding failed ($bytes)")
        output.write(encoded, 0, bytes)
    }

    fun finish(output: OutputStream) {
        val bytes = lame.lame_encode_flush(flags, encoded, 0, encoded.size)
        if (bytes < 0) throw IOException("MP3 finalization failed ($bytes)")
        output.write(encoded, 0, bytes)
    }

    override fun close() {
        lame.lame_close(flags)
    }
}
