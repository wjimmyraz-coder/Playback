package com.jimpraise.instru

import android.content.ContentValues
import android.content.Context
import android.database.sqlite.SQLiteDatabase
import android.database.sqlite.SQLiteOpenHelper
import org.json.JSONArray
import org.json.JSONObject

/**
 * Hira iray ao amin'ny Fihirana FFPM.
 * verses = andininy (soratra tsotra); chorus = fiverenana (azo atao foana).
 */
data class Hymn(
    val id: Long,
    val number: Int,
    val title: String,
    val verses: List<String>,
    val chorus: String,
    val category: String,
    val lang: String,
    val fav: Boolean,
    val sample: Boolean,
    /** Andian-dahatsoratra voalahatra araka ny original: ("v" = andininy, "r" = fiverenana, soratra). */
    val stanzas: List<Pair<String, String>> = emptyList(),
    /** URL audio azo alaina (azo atao foana). */
    val audio: List<String> = emptyList()
) {
    /** Raha tsy misy stanzas (import JSON taloha): andininy + fiverenana aorian'ny voalohany. */
    val parts: List<Pair<String, String>>
        get() = stanzas.ifEmpty {
            buildList {
                verses.forEachIndexed { i, v ->
                    add("v" to v)
                    if (i == 0 && chorus.isNotBlank()) add("r" to chorus)
                }
                if (verses.isEmpty() && chorus.isNotBlank()) add("r" to chorus)
            }
        }
}

/**
 * Base de données SQLite an'ny Fihirana (hymns.db), ao anatin'ny stockage pribé an'ny app.
 *
 * Format JSON azo ampidirina (rakitra .json):
 *   [ { "number": 1, "title": "...", "verses": ["andininy 1", "andininy 2"],
 *       "chorus": "...", "category": "...", "lang": "mg" }, ... ]
 *   na { "hymns": [ ... ] }.  "chorus", "category", "lang" dia tsy voatery (lang = "mg").
 * Rehefa misy fampidirana: ireo hira santionany (sample = 1) dia fafana; ny tiana (fav) dia tazonina.
 */
class HymnDb(ctx: Context) : SQLiteOpenHelper(ctx.applicationContext, "hymns.db", null, 2) {

    private val appCtx = ctx.applicationContext

    override fun onCreate(db: SQLiteDatabase) {
        db.execSQL(
            """CREATE TABLE hymns(
                id INTEGER PRIMARY KEY AUTOINCREMENT,
                book TEXT NOT NULL DEFAULT 'FFPM',
                number INTEGER NOT NULL,
                title TEXT NOT NULL,
                verses TEXT NOT NULL,
                chorus TEXT NOT NULL DEFAULT '',
                category TEXT NOT NULL DEFAULT '',
                lang TEXT NOT NULL DEFAULT 'mg',
                fav INTEGER NOT NULL DEFAULT 0,
                sample INTEGER NOT NULL DEFAULT 0,
                stanzas TEXT NOT NULL DEFAULT '',
                audio TEXT NOT NULL DEFAULT '',
                UNIQUE(book, number, lang)
            )"""
        )
        db.execSQL("CREATE INDEX idx_hymn_number ON hymns(number)")
        importAsset(db)
    }

    override fun onUpgrade(db: SQLiteDatabase, oldVersion: Int, newVersion: Int) {
        if (oldVersion < 2) {
            db.execSQL("ALTER TABLE hymns ADD COLUMN stanzas TEXT NOT NULL DEFAULT ''")
            db.execSQL("ALTER TABLE hymns ADD COLUMN audio TEXT NOT NULL DEFAULT ''")
            importAsset(db) // mamafa ny hira santionany, mitazona ny tiana
        }
    }

    /** Mampiditra ny Fihirana original (assets/hymns/hymns.json). Fafana ny santionany; tazonina ny tiana; tsy misy doublon (UNIQUE lang+laharana). */
    private fun importAsset(db: SQLiteDatabase) {
        val txt = try {
            appCtx.assets.open("hymns/hymns.json").bufferedReader(Charsets.UTF_8).use { it.readText() }
        } catch (e: Exception) {
            return
        }
        val arr = JSONObject(txt).getJSONArray("hymns")
        val favs = HashSet<String>()
        db.rawQuery("SELECT number,lang FROM hymns WHERE fav=1 AND sample=0", null).use {
            while (it.moveToNext()) favs.add("${it.getInt(0)}|${it.getString(1)}")
        }
        db.delete("hymns", "sample=1", null)
        for (i in 0 until arr.length()) {
            val o = arr.getJSONObject(i)
            val number = o.getInt("number")
            val lang = o.getString("lang")
            val st = o.getJSONArray("stanzas")
            val verses = JSONArray()
            var chorus = ""
            for (j in 0 until st.length()) {
                val p = st.getJSONArray(j)
                if (p.getString(0) == "r") { if (chorus.isEmpty()) chorus = p.getString(1) } else verses.put(p.getString(1))
            }
            val cv = ContentValues().apply {
                put("book", "FFPM")
                put("number", number)
                put("title", o.getString("title"))
                put("verses", verses.toString())
                put("chorus", chorus)
                put("category", o.optString("category", ""))
                put("lang", lang)
                put("fav", if ("$number|$lang" in favs) 1 else 0)
                put("sample", 0)
                put("stanzas", st.toString())
                put("audio", o.optJSONArray("audio")?.toString() ?: "")
            }
            db.insertWithOnConflict("hymns", null, cv, SQLiteDatabase.CONFLICT_REPLACE)
        }
    }

    private fun readRows(sql: String, args: Array<String>): List<Hymn> =
        readableDatabase.rawQuery(sql, args).use { c ->
            val out = ArrayList<Hymn>()
            while (c.moveToNext()) {
                val arr = try { JSONArray(c.getString(3)) } catch (e: Exception) { JSONArray() }
                val stz = try {
                    val a = JSONArray(c.getString(9))
                    List(a.length()) { k -> a.getJSONArray(k).let { it.getString(0) to it.getString(1) } }
                } catch (e: Exception) { emptyList() }
                val aud = try {
                    val a = JSONArray(c.getString(10))
                    List(a.length()) { k -> a.getString(k) }
                } catch (e: Exception) { emptyList() }
                out.add(
                    Hymn(
                        id = c.getLong(0),
                        number = c.getInt(1),
                        title = c.getString(2),
                        verses = List(arr.length()) { arr.optString(it) },
                        chorus = c.getString(4),
                        category = c.getString(5),
                        lang = c.getString(6),
                        fav = c.getInt(7) == 1,
                        sample = c.getInt(8) == 1,
                        stanzas = stz,
                        audio = aud
                    )
                )
            }
            out
        }

    fun list(query: String, favOnly: Boolean, lang: String? = null): List<Hymn> {
        val sql = StringBuilder(
            "SELECT id,number,title,verses,chorus,category,lang,fav,sample,stanzas,audio FROM hymns WHERE 1=1"
        )
        val args = ArrayList<String>()
        if (lang != null) { sql.append(" AND lang=?"); args.add(lang) }
        if (favOnly) sql.append(" AND fav=1")
        val q = query.trim()
        if (q.isNotEmpty()) {
            if (q.all { it.isDigit() }) {
                sql.append(" AND CAST(number AS TEXT) LIKE ?")
                args.add("$q%")
            } else {
                sql.append(" AND (title LIKE ? OR verses LIKE ? OR chorus LIKE ?)")
                repeat(3) { args.add("%$q%") }
            }
        }
        sql.append(" ORDER BY number, lang")
        return readRows(sql.toString(), args.toTypedArray())
    }

    fun setFav(id: Long, fav: Boolean) {
        writableDatabase.execSQL("UPDATE hymns SET fav=? WHERE id=?", arrayOf<Any>(if (fav) 1 else 0, id))
    }

    fun hasSamples(): Boolean =
        readableDatabase.rawQuery("SELECT COUNT(*) FROM hymns WHERE sample=1", null).use {
            it.moveToFirst() && it.getInt(0) > 0
        }

    /** Mampiditra rakitra JSON (jereo ny format etsy ambony). Mamoaka Exception raha tsy mety ny rakitra. */
    fun importJson(text: String): Int {
        val t = text.trim().removePrefix("\uFEFF")
        val arr = if (t.startsWith("[")) JSONArray(t) else JSONObject(t).getJSONArray("hymns")
        if (arr.length() == 0) throw IllegalArgumentException("empty")
        val db = writableDatabase
        db.beginTransaction()
        try {
            val favs = HashSet<String>()
            db.rawQuery("SELECT number,lang FROM hymns WHERE fav=1 AND sample=0", null).use {
                while (it.moveToNext()) favs.add("${it.getInt(0)}|${it.getString(1)}")
            }
            db.delete("hymns", "sample=1", null)
            var n = 0
            for (i in 0 until arr.length()) {
                val o = arr.getJSONObject(i)
                val number = o.getInt("number")
                val lang = o.optString("lang", "mg").ifEmpty { "mg" }
                val vs = o.optJSONArray("verses") ?: JSONArray()
                val clean = JSONArray()
                for (j in 0 until vs.length()) clean.put(vs.getString(j))
                val cv = ContentValues().apply {
                    put("book", "FFPM")
                    put("number", number)
                    put("title", o.getString("title"))
                    put("verses", clean.toString())
                    put("chorus", o.optString("chorus", ""))
                    put("category", o.optString("category", ""))
                    put("lang", lang)
                    put("fav", if ("$number|$lang" in favs) 1 else 0)
                    put("sample", 0)
                    put("stanzas", "")
                    put("audio", "")
                }
                db.insertWithOnConflict("hymns", null, cv, SQLiteDatabase.CONFLICT_REPLACE)
                n++
            }
            db.setTransactionSuccessful()
            return n
        } finally {
            db.endTransaction()
        }
    }
}
