package com.jimpraise.instru

import android.media.MediaCodec
import android.media.MediaExtractor
import android.media.MediaFormat
import java.io.File
import java.io.RandomAccessFile
import java.nio.ByteBuffer
import java.nio.ByteOrder
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.floor
import kotlin.math.ln
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt
import kotlin.math.sin
import kotlin.math.sqrt

/**
 * Analyse audio tena izy (tsy valeur fictive):
 *  - décodage MP3 (MediaCodec) sy WAV (parser RIFF PCM 8/16/24/32 bits + float)
 *  - BPM: flux spectral -> autocorrélation -> score de peigne (harmoniques) + prior log-gaussien
 *  - Tonalité: chromagramme (pics spectraux, accordage estimé) -> profils Krumhansl-Schmuckler (24 tonalités)
 *  - Waveform: pics d'amplitude (WAVE_BINS valeurs 0..255) sur tout le fichier
 */
object AudioAnalyzer {
    const val WAVE_BINS = 300
    private const val TARGET_SR = 11025
    private const val MAX_ANALYSIS_SEC = 240

    class Result(val key: Int, val bpm: Int, val peaks: ByteArray)

    /** Miverina null raha tsy azo novakiana ny fichier. */
    fun analyze(file: File): Result? {
        val col = try {
            if (file.extension.equals("wav", true)) readWav(file) else readCompressed(file)
        } catch (e: Throwable) {
            null
        } ?: return null
        val mono = col.samples()
        val sr = col.outSr
        val peaks = col.waveform()
        if (mono.size < sr * 5) return Result(-1, 0, peaks) // fohy loatra ho an'ny analyse
        val bpm = try { detectBpm(mono, sr) } catch (e: Throwable) { 0 }
        val key = try { detectKey(mono, sr) } catch (e: Throwable) { -1 }
        return Result(key, bpm, peaks)
    }

    // ------------------------------------------------------------ décodage

    /** Mamory ny mono décimé (~11 kHz) ho an'ny analyse + ny pics ho an'ny waveform. */
    private class Collector(val inSr: Int, val ch: Int) {
        val factor = max(1, (inSr / TARGET_SR.toDouble()).roundToInt())
        val outSr = inSr / factor
        private val maxN = MAX_ANALYSIS_SEC * outSr
        private var buf = FloatArray(1 shl 18)
        private var n = 0
        private var acc = 0f
        private var accCount = 0
        private val blockSize = max(1, inSr / 100) // 10 ms
        private var blockMax = 0f
        private var blockCount = 0
        private var pk = FloatArray(4096)
        private var pkN = 0

        fun add(data: FloatArray, len: Int) {
            var i = 0
            while (i + ch <= len) {
                var m = 0f
                for (c in 0 until ch) m += data[i + c]
                m /= ch
                i += ch
                val a = abs(m)
                if (a > blockMax) blockMax = a
                if (++blockCount == blockSize) pushBlock()
                acc += m
                if (++accCount == factor) {
                    if (n < maxN) {
                        if (n == buf.size) buf = buf.copyOf(buf.size * 2)
                        buf[n++] = acc / factor
                    }
                    acc = 0f
                    accCount = 0
                }
            }
        }

        private fun pushBlock() {
            if (pkN == pk.size) pk = pk.copyOf(pk.size * 2)
            pk[pkN++] = blockMax
            blockMax = 0f
            blockCount = 0
        }

        fun samples(): FloatArray = buf.copyOf(n)

        fun waveform(): ByteArray {
            if (blockCount > 0) pushBlock()
            val out = ByteArray(WAVE_BINS)
            if (pkN == 0) return out
            val tmp = FloatArray(WAVE_BINS)
            var gmax = 1e-6f
            for (b in 0 until WAVE_BINS) {
                val s = (b.toLong() * pkN / WAVE_BINS).toInt()
                val e = max(s + 1, ((b + 1).toLong() * pkN / WAVE_BINS).toInt()).coerceAtMost(pkN)
                var m = 0f
                for (k in s until e) if (pk[k] > m) m = pk[k]
                tmp[b] = m
                if (m > gmax) gmax = m
            }
            for (b in 0 until WAVE_BINS) {
                out[b] = (tmp[b] / gmax * 255f).roundToInt().coerceIn(0, 255).toByte()
            }
            return out
        }
    }

    private fun readCompressed(file: File): Collector? {
        val ex = MediaExtractor()
        var codec: MediaCodec? = null
        try {
            ex.setDataSource(file.absolutePath)
            var idx = -1
            var fmt: MediaFormat? = null
            for (i in 0 until ex.trackCount) {
                val f = ex.getTrackFormat(i)
                if ((f.getString(MediaFormat.KEY_MIME) ?: "").startsWith("audio/")) {
                    idx = i; fmt = f; break
                }
            }
            if (idx < 0 || fmt == null) return null
            ex.selectTrack(idx)
            codec = MediaCodec.createDecoderByType(fmt.getString(MediaFormat.KEY_MIME)!!)
            codec.configure(fmt, null, null, 0)
            codec.start()

            var sr = fmt.getInteger(MediaFormat.KEY_SAMPLE_RATE)
            var ch = fmt.getInteger(MediaFormat.KEY_CHANNEL_COUNT)
            var col = Collector(sr, ch)
            val info = MediaCodec.BufferInfo()
            var inDone = false
            var outDone = false
            var scratch = FloatArray(1 shl 14)
            while (!outDone) {
                if (!inDone) {
                    val ii = codec.dequeueInputBuffer(10_000)
                    if (ii >= 0) {
                        val ib = codec.getInputBuffer(ii)!!
                        val size = ex.readSampleData(ib, 0)
                        if (size < 0) {
                            codec.queueInputBuffer(ii, 0, 0, 0, MediaCodec.BUFFER_FLAG_END_OF_STREAM)
                            inDone = true
                        } else {
                            codec.queueInputBuffer(ii, 0, size, ex.sampleTime, 0)
                            ex.advance()
                        }
                    }
                }
                val oi = codec.dequeueOutputBuffer(info, 10_000)
                when {
                    oi == MediaCodec.INFO_OUTPUT_FORMAT_CHANGED -> {
                        val nf = codec.outputFormat
                        val nsr = nf.getInteger(MediaFormat.KEY_SAMPLE_RATE)
                        val nch = nf.getInteger(MediaFormat.KEY_CHANNEL_COUNT)
                        if (nsr != sr || nch != ch) {
                            sr = nsr; ch = nch
                            col = Collector(sr, ch)
                        }
                    }
                    oi >= 0 -> {
                        val ob = codec.getOutputBuffer(oi)!!
                        ob.position(info.offset)
                        ob.limit(info.offset + info.size)
                        val sb = ob.order(ByteOrder.nativeOrder()).asShortBuffer()
                        val total = sb.remaining()
                        var pos = 0
                        while (pos < total) {
                            val n = min(scratch.size, total - pos)
                            for (k in 0 until n) scratch[k] = sb.get() / 32768f
                            col.add(scratch, n - (n % ch))
                            pos += n
                        }
                        codec.releaseOutputBuffer(oi, false)
                        if (info.flags and MediaCodec.BUFFER_FLAG_END_OF_STREAM != 0) outDone = true
                    }
                }
            }
            return col
        } finally {
            try { codec?.stop() } catch (_: Throwable) {}
            try { codec?.release() } catch (_: Throwable) {}
            ex.release()
        }
    }

    private fun readWav(file: File): Collector? {
        RandomAccessFile(file, "r").use { f ->
            val hdr = ByteArray(12)
            f.readFully(hdr)
            if (String(hdr, 0, 4) != "RIFF" || String(hdr, 8, 4) != "WAVE") return null
            var fmtTag = 1; var ch = 2; var sr = 44100; var bits = 16
            var dataPos = -1L; var dataLen = 0L
            while (f.filePointer + 8 <= f.length()) {
                val ch8 = ByteArray(8)
                f.readFully(ch8)
                val id = String(ch8, 0, 4)
                val sz = ByteBuffer.wrap(ch8, 4, 4).order(ByteOrder.LITTLE_ENDIAN).int.toLong() and 0xFFFFFFFFL
                if (id == "fmt ") {
                    val b = ByteArray(min(sz, 40L).toInt())
                    f.readFully(b)
                    val bb = ByteBuffer.wrap(b).order(ByteOrder.LITTLE_ENDIAN)
                    fmtTag = bb.short.toInt() and 0xFFFF
                    ch = bb.short.toInt()
                    sr = bb.int
                    bb.int; bb.short
                    bits = bb.short.toInt()
                    if (fmtTag == 0xFFFE && b.size >= 26) fmtTag = (b[24].toInt() and 0xFF) // sous-format
                    f.seek(f.filePointer + (sz - b.size) + (sz and 1L))
                } else if (id == "data") {
                    dataPos = f.filePointer
                    dataLen = if (sz == 0L || dataPos + sz > f.length()) f.length() - dataPos else sz
                    break
                } else {
                    f.seek(f.filePointer + sz + (sz and 1L))
                }
            }
            if (dataPos < 0 || ch < 1 || sr < 8000) return null
            val bytesPer = bits / 8
            if (bytesPer !in 1..4) return null
            val isFloat = fmtTag == 3
            val col = Collector(sr, ch)
            f.seek(dataPos)
            val chunk = ByteArray(bytesPer * ch * 4096)
            val out = FloatArray(ch * 4096)
            var left = dataLen
            while (left > 0) {
                val want = min(chunk.size.toLong(), left).toInt()
                val got = f.read(chunk, 0, want)
                if (got <= 0) break
                val samples = got / bytesPer
                val frames = samples / ch
                for (k in 0 until frames * ch) {
                    val o = k * bytesPer
                    out[k] = when {
                        isFloat && bytesPer == 4 ->
                            java.lang.Float.intBitsToFloat(
                                (chunk[o].toInt() and 0xFF) or ((chunk[o + 1].toInt() and 0xFF) shl 8) or
                                    ((chunk[o + 2].toInt() and 0xFF) shl 16) or ((chunk[o + 3].toInt() and 0xFF) shl 24)
                            )
                        bytesPer == 1 -> ((chunk[o].toInt() and 0xFF) - 128) / 128f
                        bytesPer == 2 -> ((chunk[o].toInt() and 0xFF) or (chunk[o + 1].toInt() shl 8)) / 32768f
                        bytesPer == 3 -> ((chunk[o].toInt() and 0xFF shl 8) or
                            ((chunk[o + 1].toInt() and 0xFF) shl 16) or (chunk[o + 2].toInt() shl 24)) / 2147483648f
                        else -> ((chunk[o].toInt() and 0xFF) or ((chunk[o + 1].toInt() and 0xFF) shl 8) or
                            ((chunk[o + 2].toInt() and 0xFF) shl 16) or (chunk[o + 3].toInt() shl 24)) / 2147483648f
                    }
                }
                col.add(out, frames * ch)
                left -= got
            }
            return col
        }
    }

    // ------------------------------------------------------------ FFT

    private class Fft(val n: Int) {
        private val cosT = FloatArray(n / 2) { cos(2 * PI * it / n).toFloat() }
        private val sinT = FloatArray(n / 2) { -sin(2 * PI * it / n).toFloat() }
        private val rev = IntArray(n).also { r ->
            val bitsN = Integer.numberOfTrailingZeros(n)
            for (i in 0 until n) r[i] = Integer.reverse(i) ushr (32 - bitsN)
        }

        fun transform(re: FloatArray, im: FloatArray) {
            for (i in 0 until n) {
                val j = rev[i]
                if (j > i) {
                    val tr = re[i]; re[i] = re[j]; re[j] = tr
                    val ti = im[i]; im[i] = im[j]; im[j] = ti
                }
            }
            var size = 2
            while (size <= n) {
                val half = size / 2
                val step = n / size
                var i = 0
                while (i < n) {
                    var k = 0
                    for (j in i until i + half) {
                        val wr = cosT[k]; val wi = sinT[k]
                        val xr = re[j + half] * wr - im[j + half] * wi
                        val xi = re[j + half] * wi + im[j + half] * wr
                        re[j + half] = re[j] - xr; im[j + half] = im[j] - xi
                        re[j] += xr; im[j] += xi
                        k += step
                    }
                    i += size
                }
                size *= 2
            }
        }
    }

    private fun hann(n: Int) = FloatArray(n) { (0.5 - 0.5 * cos(2 * PI * it / n)).toFloat() }

    // ------------------------------------------------------------ BPM

    fun detectBpm(x: FloatArray, sr: Int): Int {
        val n = 1024
        val hop = 128
        val fft = Fft(n)
        val win = hann(n)
        val frames = (x.size - n) / hop
        if (frames < 200) return 0
        val re = FloatArray(n); val im = FloatArray(n)
        val bins = n / 2
        val loBin = (60.0 * n / sr).toInt().coerceAtLeast(1)
        val hiBin = min(bins - 1, (4500.0 * n / sr).toInt())
        val prev = FloatArray(bins)
        val flux = FloatArray(frames)
        for (f in 0 until frames) {
            val o = f * hop
            for (i in 0 until n) { re[i] = x[o + i] * win[i]; im[i] = 0f }
            fft.transform(re, im)
            var s = 0f
            for (b in loBin..hiBin) {
                val mag = ln(1f + 100f * sqrt(re[b] * re[b] + im[b] * im[b]) / n * 2f)
                val d = mag - prev[b]
                if (d > 0) s += d
                prev[b] = mag
            }
            flux[f] = s
        }
        val fps = sr.toDouble() / hop
        // retrait de la moyenne locale (~0.5 s) puis demi-rectification
        val w = (fps * 0.5).toInt() or 1
        val env = FloatArray(frames)
        val half = w / 2
        for (i in 0 until frames) {
            val s = max(0, i - half); val e = min(frames - 1, i + half)
            // moyenne glissante simple (O(w) mais w petit)
            var m = 0.0
            for (k in s..e) m += flux[k]
            m /= (e - s + 1)
            env[i] = max(0f, (flux[i] - m).toFloat())
        }
        // autocorrélation jusqu'au lag max (BPM min 50) x 4 harmoniques
        val maxLag = (fps * 60.0 / 50.0 * 4.5).toInt()
        val ac = DoubleArray(maxLag + 2)
        for (lag in 0..maxLag + 1) {
            var s = 0.0
            var k = 0
            while (k + lag < frames) { s += env[k].toDouble() * env[k + lag]; k++ }
            ac[lag] = s / (frames - lag)
        }
        if (ac[0] <= 1e-9) return 0
        fun acAt(l: Double): Double {
            val i = floor(l).toInt()
            if (i + 1 >= ac.size) return 0.0
            val fr = l - i
            return ac[i] * (1 - fr) + ac[i + 1] * fr
        }
        var best = 0.0
        var bestBpm = 0.0
        var bpm = 60.0
        val scores = DoubleArray(((200 - 60) / 0.25).toInt() + 1)
        var si = 0
        while (bpm <= 200.0) {
            val lag = fps * 60.0 / bpm
            var sc = 0.0
            // harmoniques de pulsation: 1x, 2x, 3x, 4x (poids décroissants) + demi-temps
            sc += acAt(lag) + 0.7 * acAt(lag * 2) + 0.5 * acAt(lag * 3) + 0.35 * acAt(lag * 4)
            // prior log-gaussien centré ~ 100 BPM (σ = 0.8 octave)
            val oct = ln(bpm / 100.0) / ln(2.0)
            sc *= exp(-0.5 * (oct / 0.8) * (oct / 0.8))
            scores[si++] = sc
            if (sc > best) { best = sc; bestBpm = bpm }
            bpm += 0.25
        }
        if (best <= 0.0) return 0
        // affinage parabolique
        val bi = ((bestBpm - 60.0) / 0.25).roundToInt().coerceIn(1, scores.size - 2)
        val a = scores[bi - 1]; val b = scores[bi]; val c = scores[bi + 1]
        val den = a - 2 * b + c
        val off = if (abs(den) > 1e-12) 0.5 * (a - c) / den else 0.0
        var res = bestBpm + off.coerceIn(-1.0, 1.0) * 0.25
        // correction d'octave: si le double/moitié est nettement plus plausible
        res = res.coerceIn(55.0, 200.0)
        return res.roundToInt()
    }

    private fun exp(v: Double) = Math.exp(v)

    // ------------------------------------------------------------ Tonalité

    private val MAJOR = doubleArrayOf(6.35, 2.23, 3.48, 2.33, 4.38, 4.09, 2.52, 5.19, 2.39, 3.66, 2.29, 2.88)
    private val MINOR = doubleArrayOf(6.33, 2.68, 3.52, 5.38, 2.60, 3.53, 2.54, 4.75, 3.98, 2.69, 3.34, 3.17)

    /** 0..11 = majeur (C=0), 12..23 = mineur, -1 = tsy fantatra. */
    fun detectKey(x: FloatArray, sr: Int): Int {
        val n = 4096
        val hop = 2048
        val fft = Fft(n)
        val win = hann(n)
        val frames = (x.size - n) / hop
        if (frames < 8) return -1
        val re = FloatArray(n); val im = FloatArray(n)
        val half = n / 2
        val mag = FloatArray(half)
        val binHz = sr.toDouble() / n
        val lo = (100.0 / binHz).toInt()
        val hi = min(half - 2, (2000.0 / binHz).toInt())

        // 1) estimation de l'accordage (déviation fractionnaire pondérée, moyenne circulaire)
        val peaksF = ArrayList<FloatArray>() // [midi, poids] par pic, tous frames
        for (f in 0 until frames) {
            val o = f * hop
            for (i in 0 until n) { re[i] = x[o + i] * win[i]; im[i] = 0f }
            fft.transform(re, im)
            for (b in lo - 1..hi + 1) mag[b] = sqrt(re[b] * re[b] + im[b] * im[b])
            var fsum = 0f
            val loc = ArrayList<FloatArray>()
            for (b in lo..hi) {
                val m = mag[b]
                if (m > mag[b - 1] && m >= mag[b + 1] && m > 1e-4f) {
                    // interpolation parabolique de la fréquence
                    val a = mag[b - 1]; val c = mag[b + 1]
                    val d = a - 2 * m + c
                    val p = if (abs(d) > 1e-9f) 0.5f * (a - c) / d else 0f
                    val freq = (b + p) * binHz
                    val midi = 69.0 + 12.0 * ln(freq / 440.0) / ln(2.0)
                    val wgt = sqrt(m)
                    loc.add(floatArrayOf(midi.toFloat(), wgt))
                    fsum += wgt
                }
            }
            if (fsum <= 0f) continue
            for (p in loc) { p[1] = p[1] / fsum; peaksF.add(p) } // normalisation par frame
        }
        if (peaksF.isEmpty()) return -1
        var cs = 0.0; var sn = 0.0
        for (p in peaksF) {
            val frac = (p[0] - Math.round(p[0])).toDouble() // -0.5..0.5 demi-ton
            cs += p[1] * cos(2 * PI * frac); sn += p[1] * sin(2 * PI * frac)
        }
        val tuning = Math.atan2(sn, cs) / (2 * PI) // en demi-tons, -0.5..0.5

        // 2) chromagramme
        val chroma = DoubleArray(12)
        for (p in peaksF) {
            val m = p[0] - tuning
            val r = Math.round(m).toInt()
            if (abs(m - r) > 0.35) continue // pic entre deux notes: ignoré
            chroma[((r % 12) + 12) % 12] += p[1].toDouble()
        }
        val tot = chroma.sum()
        if (tot <= 0.0) return -1

        // 3) corrélation avec les 24 profils
        var bestK = -1
        var bestR = -2.0
        for (k in 0 until 24) {
            val prof = if (k < 12) MAJOR else MINOR
            val root = k % 12
            val r = corr(chroma, prof, root)
            if (r > bestR) { bestR = r; bestK = k }
        }
        return bestK
    }

    private fun corr(c: DoubleArray, prof: DoubleArray, root: Int): Double {
        val mc = c.average(); val mp = prof.average()
        var num = 0.0; var dc = 0.0; var dp = 0.0
        for (i in 0 until 12) {
            val a = c[(i + root) % 12] - mc
            val b = prof[i] - mp
            num += a * b; dc += a * a; dp += b * b
        }
        return if (dc <= 0 || dp <= 0) -2.0 else num / sqrt(dc * dp)
    }
}
