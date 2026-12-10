package com.jimpraise.instru

import java.io.BufferedOutputStream
import java.io.File
import java.io.FileOutputStream
import java.io.OutputStream
import java.io.RandomAccessFile
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.max
import kotlin.math.min
import kotlin.math.pow
import kotlin.math.roundToInt
import kotlin.math.sqrt

/*
 * MINI STUDIO — DSP hors-ligne (écrit tout seul, tsy misy bibliotheka ivelany, tsy misy licence mila fanamarinana).
 *
 * Fitsipika mitovy amin'ny lecteur (ExoPlayer): vitesse = tempo ; transposition = pitch tsy miova ny tempo.
 *   speed s (tempo x s)  ,  semitones n  ->  r = 2^(n/12)
 *   1) WSOLA (time-stretch) miaraka amin'ny facteur f = s / r   (tsy manova ny pitch)
 *   2) rééchantillonnage amin'ny r                              (pitch x r, faharetana / r)
 *   Faharetana farany = D / s ; pitch farany = x r  -> mitovy amin'ny nafidin'ny mpampiasa.
 *
 * Mandeha amin'ny flux avy amin'ny fichier (RandomAccessFile) -> tsy mihoatra ny ~1 Mo ny RAM na maharitra aza ny hira.
 */
object StudioDsp {

    /** Rééchantillonneur linéaire en flux: `step` frames d'entrée ho an'ny frame iray fivoahana. */
    class RatioSink(private val step: Double, os: OutputStream) {
        private val out = BufferedOutputStream(os, 1 shl 16)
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
            if (step == 1.0) { emit(l, r); return }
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
            if (step != 1.0 && started && pos < 1.0) emit(cl, cr)
            out.flush(); out.close()
        }
    }

    private fun s16(b: ByteArray, o: Int): Float = ((b[o].toInt() and 0xFF) or (b[o + 1].toInt() shl 8)).toShort() / 32768f

    /**
     * Mamoaka `dst` (PCM 44.1k stéréo 16 bits) avy amin'ny `src` miaraka amin'ny vitesse `speed` sy transposition `semis`.
     * Miverina frames; -1 raha nofoanana (`cancelled`).
     */
    fun render(
        src: File, dst: File, speed: Float, semis: Int,
        cancelled: () -> Boolean = { false }, onProgress: (Float) -> Unit = {}
    ): Long {
        val r = 2.0.pow(semis / 12.0)
        val f = speed.toDouble() / r
        val total = src.length() / 4
        val sink = RatioSink(r, FileOutputStream(dst))
        try {
            RandomAccessFile(src, "r").use { raf ->
                if (abs(f - 1.0) < 0.002) passThrough(raf, total, sink, cancelled, onProgress)
                else wsola(raf, total, f, sink, cancelled, onProgress)
            }
        } finally {
            sink.finish()
        }
        return if (cancelled()) -1L else sink.framesOut
    }

    private fun passThrough(raf: RandomAccessFile, total: Long, sink: RatioSink, cancelled: () -> Boolean, onProgress: (Float) -> Unit) {
        val buf = ByteArray(4096 * 4)
        var done = 0L
        while (true) {
            if (cancelled()) return
            val got = raf.read(buf)
            if (got < 4) break
            var o = 0
            while (o + 3 < got) { sink.feed(s16(buf, o), s16(buf, o + 2)); o += 4 }
            done += got / 4
            onProgress((done.toFloat() / max(1L, total)).coerceIn(0f, 1f))
        }
    }

    /**
     * WSOLA stéréo: fenêtre N=2048, hop de synthèse N/2, recherche ±TOL par corrélation normalisée (mono).
     * `f` = facteur de vitesse (f<1 ralentit, f>1 accélère) sans changer la hauteur.
     */
    private fun wsola(raf: RandomAccessFile, total: Long, f: Double, sink: RatioSink, cancelled: () -> Boolean, onProgress: (Float) -> Unit) {
        val n = 2048
        val hs = n / 2
        val tol = 320                       // ~7 ms
        val ha = hs * f                     // hop d'analyse (double)
        val win = FloatArray(n) { (0.5 - 0.5 * cos(2.0 * PI * it / n)).toFloat() }

        val regionLen = n + 2 * tol
        val rawBuf = ByteArray(regionLen * 4)
        val rl = FloatArray(regionLen); val rr = FloatArray(regionLen); val rm = FloatArray(regionLen)
        val prevTail = FloatArray(hs)       // suite naturelle du segment précédent (mono)
        var havePrev = false
        val accL = FloatArray(n); val accR = FloatArray(n)

        fun readRegion(startFrame: Long) {
            java.util.Arrays.fill(rawBuf, 0)
            val from = max(0L, startFrame)
            val skip = (from - startFrame).toInt()          // frames zéro avant le début du fichier
            if (from < total) {
                raf.seek(from * 4)
                val want = min((regionLen - skip).toLong(), total - from).toInt()
                if (want > 0) {
                    var read = 0
                    while (read < want * 4) {
                        val g = raf.read(rawBuf, skip * 4 + read, want * 4 - read)
                        if (g < 0) break
                        read += g
                    }
                }
            }
            for (i in 0 until regionLen) {
                val o = i * 4
                rl[i] = s16(rawBuf, o); rr[i] = s16(rawBuf, o + 2); rm[i] = (rl[i] + rr[i]) * 0.5f
            }
        }

        var k = 0L
        var chosenIdx: Int
        while (true) {
            if (cancelled()) return
            val aPos = (k * ha).roundToInt().toLong()
            if (aPos >= total) break
            readRegion(aPos - tol)

            if (!havePrev) {
                chosenIdx = tol                                  // premier segment: position naturelle exacte
            } else {
                // corrélation normalisée sur la zone de recouvrement, pas de 2 candidats / 2 échantillons
                var best = Float.NEGATIVE_INFINITY
                var bestJ = tol
                var j = 0
                val span = 2 * tol
                while (j <= span) {
                    var num = 0f
                    var en = 1e-6f
                    var i = 0
                    while (i < hs) {
                        val x = rm[j + i]
                        num += x * prevTail[i]
                        en += x * x
                        i += 2
                    }
                    val sc = num / sqrt(en)
                    if (sc > best) { best = sc; bestJ = j }
                    j += 2
                }
                // affinage ±1 autour du meilleur
                for (jj in intArrayOf(bestJ - 1, bestJ + 1)) {
                    if (jj < 0 || jj > span) continue
                    var num = 0f; var en = 1e-6f; var i = 0
                    while (i < hs) { val x = rm[jj + i]; num += x * prevTail[i]; en += x * x; i += 2 }
                    val sc = num / sqrt(en)
                    if (sc > best) { best = sc; bestJ = jj }
                }
                chosenIdx = bestJ
            }

            // overlap-add (fenêtre de Hann)
            for (i in 0 until n) {
                val w = win[i]
                accL[i] += rl[chosenIdx + i] * w
                accR[i] += rr[chosenIdx + i] * w
            }
            // mémorise la suite naturelle du segment choisi
            for (i in 0 until hs) prevTail[i] = rm[chosenIdx + hs + i]
            havePrev = true

            // la première moitié est finalisée -> envoyer, puis décaler
            for (i in 0 until hs) sink.feed(accL[i], accR[i])
            System.arraycopy(accL, hs, accL, 0, hs); java.util.Arrays.fill(accL, hs, n, 0f)
            System.arraycopy(accR, hs, accR, 0, hs); java.util.Arrays.fill(accR, hs, n, 0f)

            k++
            if (k % 64L == 0L) onProgress((aPos.toFloat() / max(1L, total)).coerceIn(0f, 1f))
        }
        // queue
        for (i in 0 until hs) sink.feed(accL[i], accR[i])
    }
}
