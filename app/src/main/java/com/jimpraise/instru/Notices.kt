package com.jimpraise.instru

import android.content.Context
import android.os.Handler
import android.os.Looper
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import org.json.JSONArray
import org.json.JSONObject
import java.io.File

/** Karazana hafatra: "update", "important", "news", "admin". */
data class Notice(
    val id: String,
    val title: String,
    val body: String,
    val type: String,
    val url: String,
    val ts: Long,
    val read: Boolean
)

/** Mampandre ny UI rehefa tonga hafatra vaovao avy amin'ny service (state Compose). */
object NoticeBus {
    var version by mutableStateOf(0)
        private set

    fun bump() {
        Handler(Looper.getMainLooper()).post { version++ }
    }
}

/** Historique ao amin'ny appareil ihany (tsy alefa any amin'ny serveur). Hatramin'ny 100 hafatra. */
class NoticeStore(ctx: Context) {
    private val file = File(ctx.applicationContext.filesDir, "notices.json")

    @Synchronized
    fun load(): List<Notice> = try {
        if (!file.exists()) emptyList() else {
            val arr = JSONArray(file.readText())
            (0 until arr.length()).map {
                val o = arr.getJSONObject(it)
                Notice(
                    id = o.getString("id"),
                    title = o.optString("title"),
                    body = o.optString("body"),
                    type = o.optString("type", "news"),
                    url = o.optString("url"),
                    ts = o.optLong("ts"),
                    read = o.optBoolean("read")
                )
            }
        }
    } catch (e: Exception) {
        emptyList()
    }

    @Synchronized
    fun save(list: List<Notice>) {
        val arr = JSONArray()
        list.take(MAX).forEach {
            arr.put(
                JSONObject().put("id", it.id).put("title", it.title).put("body", it.body)
                    .put("type", it.type).put("url", it.url).put("ts", it.ts).put("read", it.read)
            )
        }
        val tmp = File(file.parentFile, "notices.json.tmp")
        tmp.writeText(arr.toString())
        tmp.renameTo(file)
    }

    /** Ampio (tsy misy doublon araka ny id). Averina true raha vaovao. */
    @Synchronized
    fun add(n: Notice): Boolean {
        val cur = load()
        if (cur.any { it.id == n.id }) return false
        save(listOf(n) + cur)
        return true
    }

    companion object {
        const val MAX = 100
        const val TOPIC = "all"

        /** Ny rohy https ihany no ekena (tsy http, tsy intent:, tsy javascript:). */
        fun safeUrl(u: String): String? {
            val s = u.trim()
            return if (s.startsWith("https://") && s.length > 10 && !s.contains(' ')) s else null
        }
    }
}
