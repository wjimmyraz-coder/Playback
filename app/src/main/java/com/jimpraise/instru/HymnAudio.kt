package com.jimpraise.instru

import android.content.Context
import android.media.MediaPlayer
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.net.HttpURLConnection
import java.net.URL

/**
 * Audio an'ny hira: alaina (download) indray mandeha dia tehirizina ao anatin'ny stockage pribé an'ny app
 * (files/hymn_audio/<lang>_<laharana>.mp3) ary henoina 100% offline.
 */
object HymnAudio {
    private fun dir(ctx: Context) = File(ctx.filesDir, "hymn_audio").apply { mkdirs() }

    fun file(ctx: Context, h: Hymn) = File(dir(ctx), "${h.lang}_${h.number}.mp3")

    fun has(ctx: Context, h: Hymn) = file(ctx, h).let { it.exists() && it.length() > 10_000 }

    fun delete(ctx: Context, h: Hymn) { stop(); file(ctx, h).delete() }

    /** Rakitra voaraikitra (tsy atao mivantana ny URL tsy mety: .mp3 tsy ilaina, http -> https). */
    private fun candidates(h: Hymn): List<String> =
        h.audio.flatMap { u ->
            if (u.startsWith("http://")) listOf(u, "https://" + u.removePrefix("http://")) else listOf(u)
        }

    /** Alaina ny audio. Mamerina true raha vita (na efa misy). Tsy mitondra Exception. */
    suspend fun download(ctx: Context, h: Hymn): Boolean = withContext(Dispatchers.IO) {
        if (has(ctx, h)) return@withContext true
        val dest = file(ctx, h)
        val tmp = File(dest.path + ".part")
        for (u in candidates(h)) {
            try {
                val c = URL(u).openConnection() as HttpURLConnection
                c.connectTimeout = 15_000
                c.readTimeout = 30_000
                c.instanceFollowRedirects = true
                c.setRequestProperty("User-Agent", "Mozilla/5.0 (Android) JimPraise")
                if (c.responseCode !in 200..299) { c.disconnect(); continue }
                val type = (c.contentType ?: "").lowercase()
                if (type.startsWith("text/html")) { c.disconnect(); continue } // pejy fanamarinana Drive, tsy audio
                c.inputStream.use { ins -> tmp.outputStream().use { ins.copyTo(it) } }
                c.disconnect()
                if (tmp.length() > 10_000 && tmp.renameTo(dest)) return@withContext true
            } catch (e: Exception) {
                // mitsapa amin'ny URL manaraka
            } finally {
                if (tmp.exists() && !dest.exists()) tmp.delete()
            }
        }
        false
    }

    // ---------- Fihainoana (MediaPlayer tokana) ----------
    private var player: MediaPlayer? = null

    /** "lang_laharana" an'ny hira henoina ankehitriny ("" = tsy misy). */
    var playingKey by mutableStateOf("")
        private set

    fun key(h: Hymn) = "${h.lang}_${h.number}"

    fun play(ctx: Context, h: Hymn): Boolean {
        stop()
        val f = file(ctx, h)
        if (!f.exists()) return false
        return try {
            val mp = MediaPlayer()
            mp.setDataSource(f.path)
            mp.setOnCompletionListener { stop() }
            mp.setOnErrorListener { _, _, _ -> stop(); true }
            mp.prepare()
            mp.start()
            player = mp
            playingKey = key(h)
            true
        } catch (e: Exception) {
            stop()
            false
        }
    }

    fun stop() {
        try { player?.release() } catch (e: Exception) { }
        player = null
        playingKey = ""
    }
}
