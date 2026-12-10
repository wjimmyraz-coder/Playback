package com.jimpraise.instru

import android.content.Context
import android.media.AudioAttributes
import android.media.AudioFormat
import android.media.AudioTrack
import android.media.MediaCodec
import android.media.MediaExtractor
import android.media.MediaFormat
import android.net.Uri
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import java.io.BufferedOutputStream
import java.io.File
import java.io.FileOutputStream
import java.io.InputStream
import java.io.OutputStream
import java.io.RandomAccessFile
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.min

/*
 * MINI STUDIO — audio (étape 1).
 * - Importation MP3/WAV (sy format hafa tohanan'ny Android) -> PCM brut 16 bits stéréo 44100 Hz (.pcm)
 * - Peaks waveform (.pk)
 * - Moteur de lecture multipiste (AudioTrack MODE_STREAM) tsy miankina amin'ny ExoPlayer/lecteur an'ny app
 * Tsy misy API payante, tsy misy internet. Ny API Android natif (MediaCodec/AudioTrack) ihany.
 */

object StudioMedia {

    class Imported(val relPath: String, val frames: Long)

    /** Mamadika ny audio ao amin'ny `uri` ho PCM 44.1k stéréo ao amin'ny dossier média an'ny projet. */
    fun importToPcm(ctx: Context, uri: Uri, mediaDir: File, onProgress: (Float) -> Unit = {}): Imported? {
        val id = StudioIds.newId("m")
        val out = File(mediaDir, "$id.pcm")
        return try {
            val frames = decodeUri(ctx, uri, out, onProgress)
            if (frames <= 0L) {
                out.delete()
                null
            } else {
                writePeaks(out, File(mediaDir, "$id.pk"))
                Imported("media/$id.pcm", frames)
            }
        } catch (e: Throwable) {
            out.delete()
            null
        }
    }

    // ------------------------------------------------------------ décodage

    /** Décode un fichier (MP3/WAV/...) vers PCM brut 44.1k stéréo dans `dst`. Retourne le nombre de frames (<=0 = échec). */
    fun decodeToFile(ctx: Context, uri: Uri, dst: File, onProgress: (Float) -> Unit = {}): Long =
        try { decodeUri(ctx, uri, dst, onProgress) } catch (_: Throwable) { -1L }

    /** Resampler linéaire en flux -> 44100 Hz stéréo PCM16 little-endian. */
    private class Sink(private val inRate: Int, os: OutputStream) {
        private val out = BufferedOutputStream(os, 1 shl 16)
        private val step = inRate.toDouble() / STUDIO_SR
        private var started = false
        private var pl = 0f; private var pr = 0f
        private var cl = 0f; private var cr = 0f
        private var pos = 0.0
        var framesOut = 0L
            private set

        private fun emit(l: Float, r: Float) {
            val a = (l.coerceIn(-1f, 1f) * 32767f).toInt()
            val b = (r.coerceIn(-1f, 1f) * 32767f).toInt()
            out.write(a and 0xFF); out.write((a shr 8) and 0xFF)
            out.write(b and 0xFF); out.write((b shr 8) and 0xFF)
            framesOut++
        }

        fun feed(l: Float, r: Float) {
            if (inRate == STUDIO_SR) { emit(l, r); return }
            if (!started) { cl = l; cr = r; started = true; return }
            pl = cl; pr = cr; cl = l; cr = r
            while (pos < 1.0) {
                val f = pos.toFloat()
                emit(pl + (cl - pl) * f, pr + (cr - pr) * f)
                pos += step
            }
            pos -= 1.0
        }

        fun finish() {
            if (inRate != STUDIO_SR && started) {
                // dernier échantillon
                if (pos < 1.0) emit(cl, cr)
            }
            out.flush(); out.close()
        }
    }

    private fun decodeUri(ctx: Context, uri: Uri, dst: File, onProgress: (Float) -> Unit): Long {
        // 1) WAV PCM direct (8/16/24/32 bits, float)
        val wavFrames = try { decodeWav(ctx, uri, dst, onProgress) } catch (e: Throwable) { -1L }
        if (wavFrames > 0L) return wavFrames
        // 2) MediaCodec (MP3, AAC, OGG, FLAC, WAV que le parser maison ne gère pas…)
        return decodeCodec(ctx, uri, dst, onProgress)
    }

    private fun le16(b: ByteArray, o: Int) = (b[o].toInt() and 0xFF) or ((b[o + 1].toInt() and 0xFF) shl 8)
    private fun le32(b: ByteArray, o: Int) = le16(b, o) or (le16(b, o + 2) shl 16)

    private fun readFullyOrLess(ins: InputStream, buf: ByteArray, len: Int): Int {
        var n = 0
        while (n < len) {
            val r = ins.read(buf, n, len - n)
            if (r < 0) break
            n += r
        }
        return n
    }

    private fun skipFully(ins: InputStream, count: Long): Boolean {
        var left = count
        val tmp = ByteArray(8192)
        while (left > 0) {
            val r = ins.read(tmp, 0, min(left, tmp.size.toLong()).toInt())
            if (r < 0) return false
            left -= r
        }
        return true
    }

    /** Parser RIFF/WAVE tsotra. Miverina -1 raha tsy WAV PCM/float azo vakiana. */
    private fun decodeWav(ctx: Context, uri: Uri, dst: File, onProgress: (Float) -> Unit): Long {
        val ins = ctx.contentResolver.openInputStream(uri) ?: return -1L
        return ins.use { raw ->
            val head = ByteArray(12)
            if (readFullyOrLess(raw, head, 12) < 12) return -1L
            if (String(head, 0, 4, Charsets.ISO_8859_1) != "RIFF" || String(head, 8, 4, Charsets.ISO_8859_1) != "WAVE") return -1L
            var channels = 0; var rate = 0; var bits = 0; var isFloat = false; var haveFmt = false
            val ch = ByteArray(8)
            while (true) {
                if (readFullyOrLess(raw, ch, 8) < 8) return -1L
                val id = String(ch, 0, 4, Charsets.ISO_8859_1)
                val size = le32(ch, 4).toLong() and 0xFFFFFFFFL
                if (id == "fmt ") {
                    val fb = ByteArray(min(size, 64L).toInt())
                    if (readFullyOrLess(raw, fb, fb.size) < fb.size) return -1L
                    if (size > fb.size && !skipFully(raw, size - fb.size)) return -1L
                    if (size % 2L == 1L) skipFully(raw, 1)
                    val tag = le16(fb, 0)
                    channels = le16(fb, 2); rate = le32(fb, 4); bits = le16(fb, 14)
                    isFloat = tag == 3 || (tag == 0xFFFE && fb.size >= 26 && le16(fb, 24) == 3)
                    val pcm = tag == 1 || isFloat || (tag == 0xFFFE)
                    if (!pcm || channels < 1 || rate < 8000) return -1L
                    haveFmt = true
                } else if (id == "data") {
                    if (!haveFmt) return -1L
                    val bytesPer = bits / 8
                    if (bytesPer !in 1..4) return -1L
                    val frameBytes = bytesPer * channels
                    var remaining = if (size == 0L || size == 0xFFFFFFFFL) Long.MAX_VALUE else size
                    val totalFrames = if (remaining == Long.MAX_VALUE) 0L else remaining / frameBytes
                    val sink = Sink(rate, FileOutputStream(dst))
                    val buf = ByteArray(frameBytes * 4096)
                    var done = 0L
                    try {
                        while (remaining >= frameBytes) {
                            val want = min(buf.size.toLong(), (remaining / frameBytes) * frameBytes).toInt()
                            val got = readFullyOrLess(raw, buf, want)
                            val fr = got / frameBytes
                            if (fr <= 0) break
                            for (i in 0 until fr) {
                                val o = i * frameBytes
                                val l = sampleAt(buf, o, bytesPer, isFloat)
                                val r = if (channels > 1) sampleAt(buf, o + bytesPer, bytesPer, isFloat) else l
                                sink.feed(l, r)
                            }
                            remaining -= fr.toLong() * frameBytes
                            done += fr
                            if (totalFrames > 0) onProgress((done.toFloat() / totalFrames).coerceIn(0f, 1f))
                            if (got < want) break
                        }
                    } finally {
                        sink.finish()
                    }
                    return sink.framesOut
                } else {
                    if (!skipFully(raw, size + (size and 1L))) return -1L
                }
            }
            -1L
        }
    }

    private fun sampleAt(b: ByteArray, o: Int, bytes: Int, isFloat: Boolean): Float = when (bytes) {
        1 -> ((b[o].toInt() and 0xFF) - 128) / 128f
        2 -> ((b[o].toInt() and 0xFF) or (b[o + 1].toInt() shl 8)).toShort() / 32768f
        3 -> (((b[o].toInt() and 0xFF) shl 8) or ((b[o + 1].toInt() and 0xFF) shl 16) or (b[o + 2].toInt() shl 24)) / 2147483648f
        else -> {
            val v = (b[o].toInt() and 0xFF) or ((b[o + 1].toInt() and 0xFF) shl 8) or
                ((b[o + 2].toInt() and 0xFF) shl 16) or (b[o + 3].toInt() shl 24)
            if (isFloat) java.lang.Float.intBitsToFloat(v) else v / 2147483648f
        }
    }

    private fun decodeCodec(ctx: Context, uri: Uri, dst: File, onProgress: (Float) -> Unit): Long {
        val ex = MediaExtractor()
        var codec: MediaCodec? = null
        try {
            ex.setDataSource(ctx, uri, null)
            var idx = -1
            var fmt: MediaFormat? = null
            for (i in 0 until ex.trackCount) {
                val f = ex.getTrackFormat(i)
                if ((f.getString(MediaFormat.KEY_MIME) ?: "").startsWith("audio/")) { idx = i; fmt = f; break }
            }
            if (idx < 0 || fmt == null) return -1L
            ex.selectTrack(idx)
            val mime = fmt.getString(MediaFormat.KEY_MIME)!!
            val durUs = if (fmt.containsKey(MediaFormat.KEY_DURATION)) fmt.getLong(MediaFormat.KEY_DURATION) else 0L
            codec = MediaCodec.createDecoderByType(mime)
            codec.configure(fmt, null, null, 0)
            codec.start()

            var rate = if (fmt.containsKey(MediaFormat.KEY_SAMPLE_RATE)) fmt.getInteger(MediaFormat.KEY_SAMPLE_RATE) else STUDIO_SR
            var chs = if (fmt.containsKey(MediaFormat.KEY_CHANNEL_COUNT)) fmt.getInteger(MediaFormat.KEY_CHANNEL_COUNT) else 2
            var floatPcm = false
            var sink = Sink(rate, FileOutputStream(dst))
            var sinkRate = rate
            val info = MediaCodec.BufferInfo()
            var inDone = false
            var outDone = false
            try {
                while (!outDone) {
                    if (!inDone) {
                        val ib = codec.dequeueInputBuffer(10_000)
                        if (ib >= 0) {
                            val buf = codec.getInputBuffer(ib)!!
                            val n = ex.readSampleData(buf, 0)
                            if (n < 0) {
                                codec.queueInputBuffer(ib, 0, 0, 0, MediaCodec.BUFFER_FLAG_END_OF_STREAM)
                                inDone = true
                            } else {
                                codec.queueInputBuffer(ib, 0, n, ex.sampleTime, 0)
                                if (durUs > 0) onProgress((ex.sampleTime.toFloat() / durUs).coerceIn(0f, 1f))
                                ex.advance()
                            }
                        }
                    }
                    val ob = codec.dequeueOutputBuffer(info, 10_000)
                    when {
                        ob == MediaCodec.INFO_OUTPUT_FORMAT_CHANGED -> {
                            val of = codec.outputFormat
                            if (of.containsKey(MediaFormat.KEY_SAMPLE_RATE)) rate = of.getInteger(MediaFormat.KEY_SAMPLE_RATE)
                            if (of.containsKey(MediaFormat.KEY_CHANNEL_COUNT)) chs = of.getInteger(MediaFormat.KEY_CHANNEL_COUNT)
                            floatPcm = of.containsKey(MediaFormat.KEY_PCM_ENCODING) &&
                                of.getInteger(MediaFormat.KEY_PCM_ENCODING) == AudioFormat.ENCODING_PCM_FLOAT
                            if (rate != sinkRate && sink.framesOut == 0L) {
                                // ny taux dia niova alohan'ny nisian'ny données: averina amboarina ny sink
                                sink.finish()
                                sink = Sink(rate, FileOutputStream(dst))
                                sinkRate = rate
                            }
                        }
                        ob >= 0 -> {
                            val buf = codec.getOutputBuffer(ob)
                            if (buf != null && info.size > 0) {
                                buf.position(info.offset)
                                buf.limit(info.offset + info.size)
                                val bo = buf.order(java.nio.ByteOrder.LITTLE_ENDIAN)
                                val c = max(1, chs)
                                if (floatPcm) {
                                    val fb = bo.asFloatBuffer()
                                    val fr = fb.remaining() / c
                                    for (i in 0 until fr) {
                                        val l = fb.get()
                                        var r = l
                                        if (c > 1) r = fb.get()
                                        for (k in 2 until c) fb.get()
                                        sink.feed(l, r)
                                    }
                                } else {
                                    val sb = bo.asShortBuffer()
                                    val fr = sb.remaining() / c
                                    for (i in 0 until fr) {
                                        val l = sb.get() / 32768f
                                        var r = l
                                        if (c > 1) r = sb.get() / 32768f
                                        for (k in 2 until c) sb.get()
                                        sink.feed(l, r)
                                    }
                                }
                            }
                            codec.releaseOutputBuffer(ob, false)
                            if (info.flags and MediaCodec.BUFFER_FLAG_END_OF_STREAM != 0) outDone = true
                        }
                    }
                }
            } finally {
                sink.finish()
            }
            return sink.framesOut
        } finally {
            try { codec?.stop() } catch (_: Throwable) {}
            try { codec?.release() } catch (_: Throwable) {}
            try { ex.release() } catch (_: Throwable) {}
        }
    }

    // ------------------------------------------------------------ peaks waveform

    /** Peak (0..255) isaky ny STUDIO_PEAK_BLOCK frames. */
    fun writePeaks(pcm: File, pk: File) {
        val frames = pcm.length() / 4
        val n = ((frames + STUDIO_PEAK_BLOCK - 1) / STUDIO_PEAK_BLOCK).toInt()
        val peaks = ByteArray(n)
        RandomAccessFile(pcm, "r").use { raf ->
            val buf = ByteArray(STUDIO_PEAK_BLOCK * 4)
            for (i in 0 until n) {
                val got = raf.read(buf, 0, buf.size)
                if (got <= 0) break
                var m = 0
                var o = 0
                while (o + 1 < got) {
                    val v = abs(((buf[o].toInt() and 0xFF) or (buf[o + 1].toInt() shl 8)).toShort().toInt())
                    if (v > m) m = v
                    o += 2
                }
                peaks[i] = (m * 255 / 32768).coerceIn(0, 255).toByte()
            }
        }
        pk.writeBytes(peaks)
    }

    fun readPeaks(pk: File): ByteArray? = try { if (pk.exists()) pk.readBytes() else null } catch (_: Throwable) { null }

    /** Peaks avy amin'ny source "media/xxx.pcm" -> "media/xxx.pk"; averina atao raha tsy hita. */
    fun peaksFor(projectDir: File, source: String): ByteArray? {
        val pcm = File(projectDir, source)
        if (!pcm.exists()) return null
        val pk = File(pcm.parentFile, pcm.nameWithoutExtension + ".pk")
        if (!pk.exists()) try { writePeaks(pcm, pk) } catch (_: Throwable) { return null }
        return readPeaks(pk)
    }

    // ------------------------------------------------------------ analyse tonalité / BPM (réutilise AudioAnalyzer sans le modifier)

    class Analysis(val key: Int, val bpm: Int)

    /** Décime le PCM en mono 11025 Hz (jusqu'à 240 s) puis appelle AudioAnalyzer.detectKey/detectBpm (inchangés). */
    fun analyze(pcm: File): Analysis {
        val sr = 11025
        val factor = STUDIO_SR / sr // 4
        val maxOut = 240 * sr
        val x = FloatArray(min(maxOut.toLong(), pcm.length() / 4 / factor + 1).toInt())
        var n = 0
        RandomAccessFile(pcm, "r").use { raf ->
            val buf = ByteArray(4096 * 4 * factor)
            var acc = 0f
            var cnt = 0
            while (n < x.size) {
                val got = raf.read(buf)
                if (got < 4) break
                var o = 0
                while (o + 3 < got && n < x.size) {
                    val l = ((buf[o].toInt() and 0xFF) or (buf[o + 1].toInt() shl 8)).toShort() / 32768f
                    val r = ((buf[o + 2].toInt() and 0xFF) or (buf[o + 3].toInt() shl 8)).toShort() / 32768f
                    acc += (l + r) * 0.5f
                    cnt++
                    if (cnt == factor) { x[n++] = acc / factor; acc = 0f; cnt = 0 }
                    o += 4
                }
            }
        }
        if (n < sr * 5) return Analysis(-1, 0)
        val mono = x.copyOf(n)
        val key = try { AudioAnalyzer.detectKey(mono, sr) } catch (_: Throwable) { -1 }
        val bpm = try { AudioAnalyzer.detectBpm(mono, sr) } catch (_: Throwable) { 0 }
        return Analysis(key, bpm)
    }
}

// =====================================================================
//  MOTEUR DE LECTURE MULTIPISTE
// =====================================================================

class StudioEngine(private val projectDir: File) {

    /** Projet lu par le thread audio. Ovaina avy amin'ny UI (volume/pan/mute/solo miasa en direct). */
    @Volatile
    var project: StudioProject = StudioProject("", "")

    var playing by mutableStateOf(false)
        private set

    /** Toerana lecture ankehitriny (frames). */
    var position by mutableStateOf(0L)
        private set

    @Volatile var loopEnabled = false
    @Volatile var metronome = false
    @Volatile var recordingMode = false

    var levels by mutableStateOf<Map<String, Float>>(emptyMap())
        private set

    @Volatile private var running = false
    @Volatile private var output: AudioTrack? = null
    private var thread: Thread? = null

    fun play() {
        if (playing || thread?.isAlive == true) return
        val total = project.totalFrames
        if (total <= 0L && !recordingMode) return
        if (!recordingMode && position >= total - 256) position = 0L
        running = true
        playing = true
        val startPos = position
        thread = Thread({ runLoop(startPos) }, "MiniStudioEngine").apply {
            priority = Thread.MAX_PRIORITY
            start()
        }
    }

    fun pause() {
        running = false
        try { output?.pause() } catch (_: Exception) {}
        try { thread?.join(350) } catch (_: InterruptedException) { Thread.currentThread().interrupt() }
        if (thread?.isAlive != true) thread = null
        playing = false
        levels = emptyMap()
    }

    fun stop() {
        pause()
        position = 0L
    }

    fun seek(frame: Long) {
        val was = playing
        if (was) pause()
        position = frame.coerceIn(0L, max(0L, project.totalFrames))
        if (was) play()
    }

    fun release() {
        pause()
    }

    private fun runLoop(startPos: Long) {
        val block = 2048
        val minBuf = AudioTrack.getMinBufferSize(STUDIO_SR, AudioFormat.CHANNEL_OUT_STEREO, AudioFormat.ENCODING_PCM_16BIT)
        val at = try {
            AudioTrack.Builder()
                .setAudioAttributes(
                    AudioAttributes.Builder()
                        .setUsage(AudioAttributes.USAGE_MEDIA)
                        .setContentType(AudioAttributes.CONTENT_TYPE_MUSIC)
                        .build()
                )
                .setAudioFormat(
                    AudioFormat.Builder()
                        .setEncoding(AudioFormat.ENCODING_PCM_16BIT)
                        .setSampleRate(STUDIO_SR)
                        .setChannelMask(AudioFormat.CHANNEL_OUT_STEREO)
                        .build()
                )
                .setBufferSizeInBytes(max(minBuf, block * 4 * 3))
                .setTransferMode(AudioTrack.MODE_STREAM)
                .build()
        } catch (e: Throwable) {
            running = false
            playing = false
            return
        }

        val readers = HashMap<String, RandomAccessFile>()
        val mix = FloatArray(block * 2)
        val out = ShortArray(block * 2)
        val raw = ByteArray(block * 4)
        output = at
        var pos = startPos
        var meterCountdown = 0
        var endedNaturally = false
        try {
            at.play()
            while (running) {
                val proj = project
                val total = proj.totalFrames
                val looping = loopEnabled && !recordingMode && total > 0L
                if (!recordingMode && pos >= total) {
                    if (looping) pos = 0L else { endedNaturally = true; break }
                }
                val frames = if (recordingMode) block else min(block.toLong(), total - pos).toInt()
                val meter = if (meterCountdown-- <= 0) HashMap<String, Float>() else null
                render(proj, pos, frames, mix, raw, readers, meter)
                if (meter != null) {
                    levels = meter.toMap()
                    meterCountdown = 1
                }
                if (metronome) addMetronome(mix, pos, frames, proj.tempoAnchorAt(pos))
                for (i in 0 until frames * 2) {
                    val v = mix[i]
                    out[i] = v.coerceIn(-1f, 1f).times(32767f).toInt().toShort()
                }
                var sent = 0
                while (running && sent < frames * 2) {
                    val got = at.write(out, sent, frames * 2 - sent)
                    if (got <= 0) break
                    sent += got
                }
                if (sent != frames * 2) break
                pos += frames
                val head = startPos + (at.playbackHeadPosition.toLong() and 0xFFFF_FFFFL)
                position = when {
                    looping -> head % total
                    recordingMode -> head
                    else -> head.coerceAtMost(total)
                }
            }
            if (endedNaturally) {
                at.stop() // vide le buffer avant d'arrêter
                position = 0L
            } else {
                at.pause(); at.flush()
            }
        } catch (_: Throwable) {
        } finally {
            output = null
            try { at.release() } catch (_: Throwable) {}
            levels = emptyMap()
            readers.values.forEach { try { it.close() } catch (_: Throwable) {} }
            running = false
            playing = false
        }
    }

    private fun render(
        proj: StudioProject, pos: Long, n: Int, mix: FloatArray, raw: ByteArray,
        readers: HashMap<String, RandomAccessFile>,
        meter: MutableMap<String, Float>?
    ) {
        java.util.Arrays.fill(mix, 0f)
        val anySolo = proj.tracks.any { it.solo }
        for (t in proj.tracks) {
            var peak = 0f
            if (t.mute || (anySolo && !t.solo)) continue
            val gL = t.volume * min(1f, 1f - t.pan)
            val gR = t.volume * min(1f, 1f + t.pan)
            for (c in t.clips) {
                val a = max(pos, c.start)
                val b = min(pos + n, c.end)
                if (b <= a) continue
                val cnt = (b - a).toInt()
                val srcFrame = c.offset + (a - c.start)
                if (srcFrame + cnt > c.sourceFrames) continue
                val raf = try {
                    readers.getOrPut(c.source) { RandomAccessFile(File(projectDir, c.source), "r") }
                } catch (_: java.io.IOException) { continue }
                try {
                    raf.seek(srcFrame * 4)
                    raf.readFully(raw, 0, cnt * 4)
                } catch (_: java.io.IOException) { continue }
                val frames = cnt
                var o = ((a - pos).toInt()) * 2
                var p = 0
                for (i in 0 until frames) {
                    val l = ((raw[p].toInt() and 0xFF) or (raw[p + 1].toInt() shl 8)).toShort() / 32768f
                    val r = ((raw[p + 2].toInt() and 0xFF) or (raw[p + 3].toInt() shl 8)).toShort() / 32768f
                    val left = l * gL
                    val right = r * gR
                    mix[o] += left
                    mix[o + 1] += right
                    if (meter != null) peak = max(peak, max(abs(left), abs(right)))
                    o += 2
                    p += 4
                }
            }
            if (meter != null) meter[t.id] = peak.coerceIn(0f, 1f)
        }
    }

    private fun addMetronome(mix: FloatArray, position: Long, frames: Int, tempo: Pair<Int, Long>) {
        val (bpm, anchor) = tempo
        val beat = STUDIO_SR * 60L / bpm
        val decay = STUDIO_SR / 27
        for (i in 0 until frames) {
            val at = position + i - anchor
            val offset = at % beat
            if (offset >= decay) continue
            val frequency = if ((at / beat) % 4L == 0L) 1440.0 else 960.0
            val value = (kotlin.math.sin(offset * 2.0 * Math.PI * frequency / STUDIO_SR) *
                (1.0 - offset.toDouble() / decay) * 0.19).toFloat()
            mix[i * 2] += value
            mix[i * 2 + 1] += value
        }
    }
}
