package com.jimpraise.instru

import android.content.Context
import android.os.Handler
import android.os.Looper
import android.speech.tts.TextToSpeech
import android.speech.tts.UtteranceProgressListener
import java.util.Locale

/** Mamaky ny toko amin'ny feon'ny finday (Text-to-speech), andininy isan-tokana. */
class BibleSpeaker(ctx: Context) {
    private val main = Handler(Looper.getMainLooper())
    private var tts: TextToSpeech? = null
    private var ready = false
    private var pending: Runnable? = null
    private var gen = 0

    init {
        tts = TextToSpeech(ctx.applicationContext) { status ->
            main.post {
                ready = status == TextToSpeech.SUCCESS
                val p = pending
                pending = null
                p?.run()
            }
        }
    }

    /** rows = (laharan'ny andininy, soratra). Manomboka amin'ny index [start]. */
    fun speak(
        rows: List<Pair<Int, String>>,
        start: Int,
        lang: String,
        onVerse: (Int) -> Unit,
        onFinished: () -> Unit,
        onFailed: () -> Unit
    ) {
        gen++
        val g = gen
        val job = Runnable {
            val t = tts
            if (g != gen) return@Runnable
            if (!ready || t == null) { onFailed(); return@Runnable }
            val loc = when (lang) {
                "mg" -> Locale("mg")
                "fr" -> Locale.FRENCH
                else -> Locale.ENGLISH
            }
            val r = t.setLanguage(loc)
            if (r == TextToSpeech.LANG_MISSING_DATA || r == TextToSpeech.LANG_NOT_SUPPORTED) {
                onFailed(); return@Runnable
            }
            val todo = rows.drop(start.coerceAtLeast(0))
            if (todo.isEmpty()) { onFinished(); return@Runnable }
            val lastId = todo.last().first.toString()
            t.setOnUtteranceProgressListener(object : UtteranceProgressListener() {
                override fun onStart(utteranceId: String?) {
                    main.post { if (g == gen) utteranceId?.toIntOrNull()?.let(onVerse) }
                }
                override fun onDone(utteranceId: String?) {
                    main.post { if (g == gen && utteranceId == lastId) onFinished() }
                }
                @Deprecated("Deprecated in Java")
                override fun onError(utteranceId: String?) {
                    main.post { if (g == gen) onFailed() }
                }
            })
            todo.forEachIndexed { i, (n, text) ->
                t.speak(text, if (i == 0) TextToSpeech.QUEUE_FLUSH else TextToSpeech.QUEUE_ADD, null, n.toString())
            }
        }
        if (ready) job.run() else pending = job
    }

    fun stop() {
        gen++
        pending = null
        tts?.stop()
    }

    fun shutdown() {
        gen++
        pending = null
        tts?.stop()
        tts?.shutdown()
        tts = null
    }
}
