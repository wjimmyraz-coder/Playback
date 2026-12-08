package com.jimpraise.instru

import android.content.Context
import org.json.JSONArray
import org.json.JSONObject
import java.io.File

/** Setlist: lisitry ny hira voalahatra (id an'ny Track). Tsy manova na mamafa ny audio ao amin'ny bibliotheka. */
data class Setlist(
    val id: String,
    val name: String,
    val trackIds: List<String> = emptyList()
)

/** Fitehirizana ny setlists amin'ny rakitra misaraka (setlists.json): tsy mikasika ny library.json efa misy. */
class SetlistStore(ctx: Context) {
    private val file = File(ctx.filesDir, "setlists.json")

    fun load(): List<Setlist> = try {
        if (!file.exists()) {
            emptyList()
        } else {
            val arr = JSONArray(file.readText())
            (0 until arr.length()).map { i ->
                val o = arr.getJSONObject(i)
                val ids = o.optJSONArray("tracks") ?: JSONArray()
                Setlist(
                    id = o.getString("id"),
                    name = o.getString("name"),
                    trackIds = (0 until ids.length()).map { ids.getString(it) }
                )
            }
        }
    } catch (e: Exception) {
        emptyList()
    }

    fun save(list: List<Setlist>) {
        val arr = JSONArray()
        list.forEach { s ->
            arr.put(
                JSONObject()
                    .put("id", s.id)
                    .put("name", s.name)
                    .put("tracks", JSONArray(s.trackIds))
            )
        }
        file.writeText(arr.toString())
    }
}
