package com.jimpraise.instru

import android.content.ComponentName
import android.content.Context
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import androidx.media3.common.C
import androidx.media3.common.MediaItem
import androidx.media3.common.MediaMetadata
import androidx.media3.common.Player
import androidx.media3.common.util.UnstableApi
import androidx.media3.session.MediaController
import androidx.media3.session.SessionCommand
import androidx.media3.session.SessionResult
import com.google.common.util.concurrent.Futures
import com.google.common.util.concurrent.ListenableFuture
import com.google.common.util.concurrent.MoreExecutors

/** Rohy audio marina isaky ny toko (assets/bible/audio.tsv: version, boky, toko, url, url2). */
object BibleAudioIndex {
    private var map: HashMap<String, List<String>>? = null

    private fun load(ctx: Context): HashMap<String, List<String>> {
        map?.let { return it }
        val m = HashMap<String, List<String>>(4096)
        try {
            ctx.assets.open("bible/audio.tsv").bufferedReader(Charsets.UTF_8).useLines { lines ->
                for (l in lines) {
                    val p = l.split('\t')
                    if (p.size < 4) continue
                    val urls = listOf(p[3], p.getOrElse(4) { "" }).filter { it.isNotBlank() }
                    if (urls.isNotEmpty()) m["${p[0]}|${p[1]}|${p[2]}"] = urls
                }
            }
        } catch (_: Exception) { }
        map = m
        return m
    }

    /**
     * Lisitry ny rohy (voalohany, fanampiny) na lisitra foana raha tsy misy audio.
     * Ny Baiboly Malagasy rehetra (MG65 sy DIEM) dia mampiasa ny audio Malagasy avy ao amin'ny audio.tsv.
     */
    fun urls(ctx: Context, verCode: String, book: Int, chapter: Int): List<String> {
        // DIEM: Joela 3 toko fa 4 ny audio MG65 -> tsy mifanaraka, ka tsy atolotra
        if (verCode == "diem" && book == 29) return emptyList()
        val key = if (verCode == "diem") "mg1865" else verCode
        return load(ctx)["$key|$book|$chapter"] ?: emptyList()
    }

    fun has(ctx: Context, verCode: String, book: Int, chapter: Int) = urls(ctx, verCode, book, chapter).isNotEmpty()
}

/** Toerana farany nihainoana (id "version|boky|toko", position, faharetana). Fitahirizana vaovao, tsy mikasika ny Prefs. */
object BibleAudioMemory {
    data class Mem(val id: String?, val posMs: Long, val durMs: Long)

    private fun sp(ctx: Context) = ctx.applicationContext.getSharedPreferences("jim_bible_audio", Context.MODE_PRIVATE)

    fun get(ctx: Context): Mem {
        val p = sp(ctx)
        return Mem(p.getString("id", null), p.getLong("pos", 0L), p.getLong("dur", 0L))
    }

    fun save(ctx: Context, id: String, posMs: Long, durMs: Long) {
        sp(ctx).edit().putString("id", id).putLong("pos", posMs.coerceAtLeast(0L)).putLong("dur", durMs.coerceAtLeast(0L)).apply()
    }
}

const val BIBLE_CMD_STOP = "jim.bible.STOP"
const val BIBLE_CMD_FAILED = "jim.bible.FAILED"
const val BIBLE_EXTRA_URLS = "urls"

/**
 * Mpilalao audio Baiboly: tsy mandeha ao anaty écran intsony fa ao amin'ny BibleAudioService (foreground service
 * + MediaSession). Ity kilasy ity dia mpanjifa (MediaController) manana ny API efa nampiasain'ny BibleScreen.
 * Lisitra (playlist) toko manaraka no alefa mba hitohizan'ny service na dia maty ny écran.
 */
@OptIn(UnstableApi::class)
class BibleAudioPlayer(
    ctx: Context,
    private val onEnded: () -> Unit,
    private val onFailed: () -> Unit,
    private val onChapterChanged: (book: Int, chapter: Int) -> Unit = { _, _ -> },
    private val onStopped: () -> Unit = {}
) {
    private val app = ctx.applicationContext
    private var future: ListenableFuture<MediaController>? = null
    private var controller: MediaController? = null
    private val pending = ArrayList<(MediaController) -> Unit>()
    private var released = false

    private val controllerListener = object : MediaController.Listener {
        override fun onCustomCommand(
            controller: MediaController,
            command: SessionCommand,
            args: Bundle
        ): ListenableFuture<SessionResult> {
            if (command.customAction == BIBLE_CMD_FAILED) onFailed()
            return Futures.immediateFuture(SessionResult(SessionResult.RESULT_SUCCESS))
        }
    }

    private val playerListener = object : Player.Listener {
        override fun onPlaybackStateChanged(state: Int) {
            if (state == Player.STATE_ENDED) onEnded()
        }

        override fun onMediaItemTransition(mediaItem: MediaItem?, reason: Int) {
            if (mediaItem == null) return
            if (reason != Player.MEDIA_ITEM_TRANSITION_REASON_AUTO && reason != Player.MEDIA_ITEM_TRANSITION_REASON_SEEK) return
            val p = mediaItem.mediaId.split('|')
            val b = p.getOrNull(1)?.toIntOrNull()
            val c = p.getOrNull(2)?.toIntOrNull()
            if (b != null && c != null) onChapterChanged(b, c)
        }

        override fun onPlayWhenReadyChanged(playWhenReady: Boolean, reason: Int) {
            // Lecture automatique tsy mandeha: mijanona rehefa tapitra ny toko
            if (!playWhenReady && reason == Player.PLAY_WHEN_READY_CHANGE_REASON_END_OF_MEDIA_ITEM) onStopped()
        }
    }

    private fun ensureConnected() {
        if (future != null || released) return
        val token = androidx.media3.session.SessionToken(app, ComponentName(app, BibleAudioService::class.java))
        val f = MediaController.Builder(app, token).setListener(controllerListener).buildAsync()
        future = f
        f.addListener({
            try {
                val c = f.get()
                if (released) {
                    MediaController.releaseFuture(f)
                    return@addListener
                }
                c.addListener(playerListener)
                controller = c
                val todo = ArrayList(pending)
                pending.clear()
                todo.forEach { it(c) }
            } catch (_: Exception) {
                future = null
                pending.clear()
                if (!released) onFailed()
            }
        }, MoreExecutors.directExecutor())
    }

    private fun whenReady(block: (MediaController) -> Unit) {
        val c = controller
        if (c != null) block(c) else { pending.add(block); ensureConnected() }
    }

    private fun item(verCode: String, b: Int, c: Int, urls: List<String>, title: String): MediaItem =
        MediaItem.Builder()
            .setMediaId("$verCode|$b|$c")
            .setUri(urls[0])
            .setMediaMetadata(
                MediaMetadata.Builder()
                    .setTitle(title)
                    .setArtist("Jim Praise Instru")
                    .setExtras(Bundle().apply { putStringArrayList(BIBLE_EXTRA_URLS, ArrayList(urls)) })
                    .build()
            )
            .build()

    /** Toko ankehitriny + ny manaraka (hatramin'ny MAX), mba hitohizan'ny service irery. */
    private fun buildPlaylist(verCode: String, book: Int, chapter: Int, titleOf: (Int, Int) -> String): List<MediaItem> {
        val out = ArrayList<MediaItem>()
        var b = book
        var c = chapter
        while (out.size < MAX_ITEMS && b <= 66) {
            val urls = BibleAudioIndex.urls(app, verCode, b, c)
            if (urls.isEmpty()) {
                if (out.isEmpty()) return out
                if (c == 1) break
                b++; c = 1
                continue
            }
            out.add(item(verCode, b, c, urls, titleOf(b, c)))
            c++
        }
        return out
    }

    fun play(verCode: String, book: Int, chapter: Int, titleOf: (Int, Int) -> String) {
        val items = buildPlaylist(verCode, book, chapter, titleOf)
        if (items.isEmpty()) { onFailed(); return }
        val id = items[0].mediaId
        val mem = BibleAudioMemory.get(app)
        val start = if (mem.id == id && mem.posMs > 3_000L && (mem.durMs <= 0L || mem.posMs < mem.durMs - 5_000L)) mem.posMs else 0L
        whenReady { c ->
            // Efa mandeha ilay toko (ohatra avy amin'ny fiovan'ny toko automatique): aza averina manomboka
            if (c.currentMediaItem?.mediaId == id && c.mediaItemCount > 0 && c.playbackState != Player.STATE_IDLE) {
                if (!c.playWhenReady) c.play()
            } else {
                c.setMediaItems(items, 0, start)
                c.prepare()
                c.play()
            }
        }
    }

    fun stop() {
        pending.clear()
        val c = controller ?: return
        c.currentMediaItem?.let {
            val d = c.duration
            BibleAudioMemory.save(app, it.mediaId, c.currentPosition, if (d == C.TIME_UNSET) 0L else d)
        }
        c.stop()
        c.clearMediaItems()
    }

    /**
     * Mampiala ny écran amin'ny service fotsiny. TSY manajanona ny audio: ny service (foreground + MediaSession)
     * no tompon'ny lecture, ka mitohy ny audio rehefa miala amin'ny pejy Baiboly, rehefa maty ny écran na rehefa
     * simbaina ny activity. Ny fijanonana dia amin'ny stop() (bouton écran na notification) ihany.
     */
    fun release() {
        if (released) return
        pending.clear()
        released = true
        val f = future
        controller?.removeListener(playerListener)
        controller = null
        future = null
        // Aza avela hovoaka avy hatrany ny controller mba ho tonga ny baiko stop
        if (f != null) Handler(Looper.getMainLooper()).postDelayed({ MediaController.releaseFuture(f) }, 800)
    }

    private companion object { const val MAX_ITEMS = 30 }
}
