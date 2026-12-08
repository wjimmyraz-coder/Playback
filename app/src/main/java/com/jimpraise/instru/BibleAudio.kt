package com.jimpraise.instru

import android.content.Context
import androidx.media3.common.AudioAttributes
import androidx.media3.common.C
import androidx.media3.common.MediaItem
import androidx.media3.common.PlaybackException
import androidx.media3.common.Player
import androidx.media3.common.util.UnstableApi
import androidx.media3.datasource.DefaultDataSource
import androidx.media3.datasource.DefaultHttpDataSource
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.exoplayer.source.DefaultMediaSourceFactory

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

/** Mpilalao audio ho an'ny toko. Raha tsy mandeha ny rohy voalohany dia manandrana ny manaraka. */
@OptIn(UnstableApi::class)
class BibleAudioPlayer(ctx: Context, private val onEnded: () -> Unit, private val onFailed: () -> Unit) {
    // Fotoana lava kokoa (server miadana) + mamela redirect HTTP->HTTPS
    private val player: ExoPlayer = ExoPlayer.Builder(ctx.applicationContext)
        .setMediaSourceFactory(
            DefaultMediaSourceFactory(
                DefaultDataSource.Factory(
                    ctx.applicationContext,
                    DefaultHttpDataSource.Factory()
                        .setConnectTimeoutMs(30_000)
                        .setReadTimeoutMs(30_000)
                        .setAllowCrossProtocolRedirects(true)
                        .setUserAgent("Mozilla/5.0 (Linux; Android) JimPraise")
                )
            )
        )
        .build().apply {
        setAudioAttributes(
            AudioAttributes.Builder().setContentType(C.AUDIO_CONTENT_TYPE_SPEECH).setUsage(C.USAGE_MEDIA).build(),
            true
        )
        setHandleAudioBecomingNoisy(true)
        setWakeMode(C.WAKE_MODE_NETWORK)
    }
    private var urls: List<String> = emptyList()
    private var idx = 0
    private var tries = 0

    init {
        player.addListener(object : Player.Listener {
            override fun onPlaybackStateChanged(state: Int) {
                if (state == Player.STATE_ENDED) onEnded()
            }
            override fun onPlayerError(error: PlaybackException) {
                // Averina indray ny rohy iray mandra-pandefa ny manaraka (indroa ny tsirairay)
                if (tries < 1) { tries++; start() }
                else if (idx + 1 < urls.size) { idx++; tries = 0; start() }
                else onFailed()
            }
        })
    }

    private fun start() {
        player.setMediaItem(MediaItem.fromUri(urls[idx]))
        player.prepare()
        player.playWhenReady = true
    }

    fun play(list: List<String>) {
        if (list.isEmpty()) { onFailed(); return }
        urls = list; idx = 0; tries = 0
        start()
    }

    fun stop() {
        player.stop()
        player.clearMediaItems()
        urls = emptyList()
    }

    fun release() { player.release() }
}
