package com.jimpraise.instru

import android.content.Context
import org.json.JSONObject
import java.text.Normalizer

/** Boky iray amin'ny Baiboly (1..66) miaraka amin'ny anarany amin'ny fiteny telo. */
data class BibleBook(val num: Int, val mg: String, val fr: String, val en: String) {
    fun nameIn(l: Lang): String = when (l) {
        Lang.MG -> mg
        Lang.FR -> fr
        Lang.EN -> en
    }

    val isOld: Boolean get() = num <= 39
}

object BibleBooks {
    private val raw = listOf(
        "Genesisy|Genèse|Genesis", "Eksodosy|Exode|Exodus", "Levitikosy|Lévitique|Leviticus",
        "Nomery|Nombres|Numbers", "Deoteronomia|Deutéronome|Deuteronomy", "Josoa|Josué|Joshua",
        "Mpitsara|Juges|Judges", "Rota|Ruth|Ruth", "1 Samoela|1 Samuel|1 Samuel",
        "2 Samoela|2 Samuel|2 Samuel", "1 Mpanjaka|1 Rois|1 Kings", "2 Mpanjaka|2 Rois|2 Kings",
        "1 Tantara|1 Chroniques|1 Chronicles", "2 Tantara|2 Chroniques|2 Chronicles",
        "Ezra|Esdras|Ezra", "Nehemia|Néhémie|Nehemiah", "Estera|Esther|Esther", "Joba|Job|Job",
        "Salamo|Psaumes|Psalms", "Ohabolana|Proverbes|Proverbs", "Mpitoriteny|Ecclésiaste|Ecclesiastes",
        "Tonon-kira|Cantique des Cantiques|Song of Solomon", "Isaia|Ésaïe|Isaiah",
        "Jeremia|Jérémie|Jeremiah", "Fitomaniana|Lamentations|Lamentations",
        "Ezekiela|Ézéchiel|Ezekiel", "Daniela|Daniel|Daniel", "Hosea|Osée|Hosea", "Joela|Joël|Joel",
        "Amosa|Amos|Amos", "Obadia|Abdias|Obadiah", "Jona|Jonas|Jonah", "Mika|Michée|Micah",
        "Nahoma|Nahum|Nahum", "Habakoka|Habacuc|Habakkuk", "Zefania|Sophonie|Zephaniah",
        "Hagay|Aggée|Haggai", "Zakaria|Zacharie|Zechariah", "Malakia|Malachie|Malachi",
        "Matio|Matthieu|Matthew", "Marka|Marc|Mark", "Lioka|Luc|Luke", "Jaona|Jean|John",
        "Asan'ny Apostoly|Actes|Acts", "Romana|Romains|Romans",
        "1 Korintiana|1 Corinthiens|1 Corinthians", "2 Korintiana|2 Corinthiens|2 Corinthians",
        "Galatiana|Galates|Galatians", "Efesiana|Éphésiens|Ephesians",
        "Filipiana|Philippiens|Philippians", "Kolosiana|Colossiens|Colossians",
        "1 Tesalonianina|1 Thessaloniciens|1 Thessalonians",
        "2 Tesalonianina|2 Thessaloniciens|2 Thessalonians", "1 Timoty|1 Timothée|1 Timothy",
        "2 Timoty|2 Timothée|2 Timothy", "Titosy|Tite|Titus", "Filemona|Philémon|Philemon",
        "Hebreo|Hébreux|Hebrews", "Jakoba|Jacques|James", "1 Petera|1 Pierre|1 Peter",
        "2 Petera|2 Pierre|2 Peter", "1 Jaona|1 Jean|1 John", "2 Jaona|2 Jean|2 John",
        "3 Jaona|3 Jean|3 John", "Joda|Jude|Jude", "Apokalypsy|Apocalypse|Revelation"
    )

    val all: List<BibleBook> = raw.mapIndexed { i, s ->
        val p = s.split('|')
        BibleBook(i + 1, p[0], p[1], p[2])
    }

    fun get(num: Int): BibleBook = all[(num - 1).coerceIn(0, all.size - 1)]
}

/** Votoatin'ny boky iray: toko -> andininy (index 0 = andininy 1; "" = tsy misy). */
class BibleBookData(val chapters: List<List<String>>, val titles: Map<Int, String>)

data class BibleHit(val book: Int, val chapter: Int, val verse: Int, val text: String)

private val DIACRITICS = Regex("\\p{Mn}+")

fun normText(s: String): String =
    Normalizer.normalize(s.lowercase(), Normalizer.Form.NFD)
        .replace(DIACRITICS, "")
        .replace('’', '\'')

/** "Jaona 3:16", "1 Jean 2", "Psalms 23.1" -> (boky, toko, andininy; 0 = tsy voafaritra). */
fun parseBibleRef(q: String): Triple<Int, Int, Int>? {
    val m = Regex("^(.+?)\\s+(\\d+)(?:\\s*[:.,]\\s*(\\d+))?$").matchEntire(q.trim()) ?: return null
    val name = normText(m.groupValues[1]).replace(" ", "")
    if (name.isEmpty()) return null
    val ch = m.groupValues[2].toInt()
    val v = m.groupValues[3].toIntOrNull() ?: 0
    fun keys(b: BibleBook) = listOf(b.mg, b.fr, b.en).map { normText(it).replace(" ", "") }
    val book = BibleBooks.all.firstOrNull { b -> keys(b).any { it == name } }
        ?: BibleBooks.all.firstOrNull { b -> name.length >= 3 && keys(b).any { it.startsWith(name) } }
        ?: return null
    return Triple(book.num, ch, v)
}

/** Version Baiboly iray (code = anaran'ny lahatahiry ao amin'ny assets/bible/<code>/). */
data class BibleVersion(val code: String, val name: String, val short: String, val lang: String)

/** Lisitry ny versions avy ao amin'ny assets/bible/versions.json (natao tamin'ny tools/gen_assets.py). */
object BibleVersions {
    @Volatile private var cached: List<BibleVersion>? = null

    fun all(ctx: Context): List<BibleVersion> {
        cached?.let { return it }
        val list = try {
            val txt = ctx.assets.open("bible/versions.json").bufferedReader(Charsets.UTF_8).use { it.readText() }
            val a = org.json.JSONArray(txt)
            List(a.length()) { i ->
                val o = a.getJSONObject(i)
                BibleVersion(o.getString("code"), o.getString("name"), o.getString("short"), o.getString("lang"))
            }
        } catch (e: Exception) {
            emptyList()
        }
        cached = list
        return list
    }

    fun forLang(ctx: Context, lang: Lang): List<BibleVersion> = all(ctx).filter { it.lang == lang.code }

    fun byCode(ctx: Context, code: String): BibleVersion? = all(ctx).firstOrNull { it.code == code }
}

/** Mamaky ny Baiboly avy ao amin'ny assets/bible/<version>/NN.json. */
object BibleRepo {
    private val cache = object : LinkedHashMap<String, BibleBookData>(16, 0.75f, true) {
        override fun removeEldestEntry(eldest: MutableMap.MutableEntry<String, BibleBookData>?): Boolean =
            size > 8
    }

    private fun read(ctx: Context, ver: String, num: Int): BibleBookData? = try {
        val txt = ctx.assets.open("bible/$ver/%02d.json".format(num))
            .bufferedReader(Charsets.UTF_8).use { it.readText() }
        val o = JSONObject(txt)
        val c = o.getJSONArray("c")
        val chapters = List(c.length()) { i ->
            val a = c.getJSONArray(i)
            List(a.length()) { j -> a.getString(j) }
        }
        val titles = HashMap<Int, String>()
        o.optJSONObject("t")?.let { t ->
            val keysIt = t.keys()
            while (keysIt.hasNext()) {
                val k = keysIt.next()
                titles[k.toInt()] = t.getString(k)
            }
        }
        BibleBookData(chapters, titles)
    } catch (e: Exception) {
        null
    }

    fun book(ctx: Context, ver: String, num: Int): BibleBookData? {
        val key = "$ver:$num"
        synchronized(cache) { cache[key]?.let { return it } }
        val d = read(ctx, ver, num) ?: return null
        synchronized(cache) { cache[key] = d }
        return d
    }

    /** Fikarohana: ny teny rehetra ao amin'ny query no tsy maintsy hita (tsy mijery accent/majuscule). */
    fun search(ctx: Context, ver: String, query: String, limit: Int = 120): List<BibleHit> {
        val words = normText(query).split(' ').filter { it.length >= 2 }
        if (words.isEmpty()) return emptyList()
        val out = ArrayList<BibleHit>()
        for (b in 1..66) {
            val d = book(ctx, ver, b) ?: continue
            for (ci in d.chapters.indices) {
                val vs = d.chapters[ci]
                for (vi in vs.indices) {
                    val t = vs[vi]
                    if (t.isEmpty()) continue
                    val n = normText(t)
                    if (words.all { n.contains(it) }) {
                        out.add(BibleHit(b, ci + 1, vi + 1, t))
                        if (out.size >= limit) return out
                    }
                }
            }
        }
        return out
    }
}
