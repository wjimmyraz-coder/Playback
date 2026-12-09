package com.jimpraise.instru

import android.content.Context
import org.json.JSONObject

/** Boky fihirana (rakitra JSON ao amin'ny assets/hymns/). Tsy miova ny angona: araka ny fichier tany am-boalohany. */
enum class HymnBook(val code: String, val asset: String) {
    FFPM("ffpm", "hymns/ffpm.json"),
    FANAMPINY("ff", "hymns/fanampiny.json"),
    ANTEMA("antema", "hymns/antema.json");

    val label: String
        get() = when (this) {
            FFPM -> "FFPM"
            FANAMPINY -> tr("Fanampiny", "Suppléments", "Extra")
            ANTEMA -> tr("Antema", "Antiennes", "Anthems")
        }
}

/** Ampahany iray amin'ny hira: andininy na fiverenany (araka ny filaharan'ny fichier). */
data class HymnPart(val number: Int, val text: String, val isRefrain: Boolean)

class Hymn(
    val book: HymnBook,
    /** Fanalahidy tsy miova, ohatra "ffpm_12" (ampiasaina amin'ny favoris). */
    val key: String,
    /** Laharana original (voatahiry araka ny nosoratana). */
    val numberText: String,
    val number: Int,
    /** Lohateny original (mety ho foana ao amin'ny FFPM). */
    val title: String,
    val parts: List<HymnPart>
) {
    /** Soratra voadio ho an'ny fikarohana (tsy mijery accent / majuscule). */
    val searchTitle: String by lazy(LazyThreadSafetyMode.PUBLICATION) { normText(title) }
    val searchBody: String by lazy(LazyThreadSafetyMode.PUBLICATION) { normText(parts.joinToString(" ") { it.text }) }

    /** Andalana voalohany (hampiasaina ho topimaso rehefa foana ny lohateny). */
    val firstLine: String
        get() = parts.firstOrNull { it.text.isNotBlank() }?.text?.lineSequence()?.firstOrNull { it.isNotBlank() }?.trim().orEmpty()

    /** Soratra feno ho an'ny copier / partager. */
    fun fullText(heading: String): String = buildString {
        append(heading)
        parts.forEach { p ->
            append("\n\n")
            if (p.isRefrain) append(tr("Fiverenany", "Refrain", "Chorus")).append(":\n")
            else if (p.number > 0) append(p.number).append(".\n")
            append(p.text)
        }
    }
}

/** Famakiana ny hira avy ao amin'ny assets: 100% hors connexion. */
object HymnRepo {
    @Volatile private var cache: Map<HymnBook, List<Hymn>>? = null

    fun load(ctx: Context): Map<HymnBook, List<Hymn>> {
        cache?.let { return it }
        synchronized(this) {
            cache?.let { return it }
            val m = HymnBook.values().associateWith { readBook(ctx, it) }
            cache = m
            return m
        }
    }

    fun count(ctx: Context): Int = load(ctx).values.sumOf { it.size }

    fun find(ctx: Context, key: String): Hymn? =
        load(ctx).values.firstNotNullOfOrNull { l -> l.firstOrNull { it.key == key } }

    private fun readBook(ctx: Context, book: HymnBook): List<Hymn> = try {
        val txt = ctx.assets.open(book.asset).bufferedReader(Charsets.UTF_8).use { it.readText() }
        val root = JSONObject(txt)
        val out = ArrayList<Hymn>(root.length())
        val ks = root.keys()
        while (ks.hasNext()) {
            val k = ks.next()
            val o = root.getJSONObject(k)
            val numText = o.optString("laharana", k.substringAfter('_'))
            val arr = o.optJSONArray("hira")
            val parts = ArrayList<HymnPart>()
            if (arr != null) for (i in 0 until arr.length()) {
                val p = arr.getJSONObject(i)
                parts.add(HymnPart(p.optInt("andininy", 0), p.optString("tononkira", ""), p.optBoolean("fiverenany", false)))
            }
            out.add(Hymn(book, k, numText, numText.trim().toIntOrNull() ?: 0, o.optString("lohateny", ""), parts))
        }
        out.sortedWith(compareBy({ it.number }, { it.key }))
    } catch (e: Exception) {
        emptyList()
    }

    /**
     * Fikarohana:
     *  - laharana (ohatra "12", "#12"): hira ao amin'ny [book] voafidy, mitovy tanteraka aloha, avy eo manomboka amin'io laharana io;
     *  - lohateny sy tononkira: ny teny rehetra no tsy maintsy hita (tsy mijery accent/majuscule), lohateny aloha.
     */
    fun search(ctx: Context, book: HymnBook, query: String, limit: Int = 300): List<Hymn> {
        val q = query.trim().removePrefix("#").removePrefix("n°").removePrefix("N°").trim()
        if (q.isEmpty()) return emptyList()
        val data = load(ctx)
        if (q.all { it.isDigit() }) {
            val l = data[book].orEmpty()
            val n = q.toIntOrNull() ?: return emptyList()
            val exact = l.filter { it.number == n }
            val pref = l.filter { it.number != n && it.numberText.trim().startsWith(q) }
            return (exact + pref).take(limit)
        }
        val words = normText(q).split(' ').filter { it.isNotEmpty() }
        if (words.isEmpty() || normText(q).length < 2) return emptyList()
        val inTitle = ArrayList<Hymn>()
        val inBody = ArrayList<Hymn>()
        for (b in HymnBook.values()) for (h in data[b].orEmpty()) {
            if (words.all { h.searchTitle.contains(it) }) inTitle.add(h)
            else if (words.all { (h.searchTitle + " " + h.searchBody).contains(it) }) inBody.add(h)
            if (inTitle.size + inBody.size >= limit * 2) break
        }
        return (inTitle + inBody).take(limit)
    }
}
