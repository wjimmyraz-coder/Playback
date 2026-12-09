package com.jimpraise.instru

import android.content.Context
import android.util.Base64
import java.security.MessageDigest
import java.security.SecureRandom

const val PIN_LEN = 4

/** Fitehirizana ny PIN (hash + salt, tsy voasoratra mazava) sy ny paramètres. */
class Prefs(context: Context) {
    private val sp = context.applicationContext
        .getSharedPreferences("jim_prefs", Context.MODE_PRIVATE)

    fun hasPin(): Boolean = sp.getString("pin_hash", null) != null

    fun setPin(pin: String) {
        val salt = ByteArray(16).also { SecureRandom().nextBytes(it) }
        sp.edit()
            .putString("pin_salt", Base64.encodeToString(salt, Base64.NO_WRAP))
            .putString("pin_hash", hash(salt, pin))
            .apply()
    }

    fun checkPin(pin: String): Boolean {
        val stored = sp.getString("pin_hash", null) ?: return false
        val saltStr = sp.getString("pin_salt", null) ?: return false
        val salt = Base64.decode(saltStr, Base64.NO_WRAP)
        return MessageDigest.isEqual(hash(salt, pin).toByteArray(), stored.toByteArray())
    }

    private fun hash(salt: ByteArray, pin: String): String {
        var cur: ByteArray = salt + pin.toByteArray()
        repeat(10000) { cur = MessageDigest.getInstance("SHA-256").digest(cur) }
        return Base64.encodeToString(cur, Base64.NO_WRAP)
    }

    var biometricEnabled: Boolean
        get() = sp.getBoolean("bio", true)
        set(v) { sp.edit().putBoolean("bio", v).apply() }

    /** Faharetan'ny app tao amin'ny background alohan'ny hihidy indray (segondra). */
    var lockDelaySec: Int
        get() = sp.getInt("lock_delay", 30)
        set(v) { sp.edit().putInt("lock_delay", v).apply() }

    /** 0 = rafitra, 1 = mazava, 2 = maizina */
    var theme: Int
        get() = sp.getInt("theme", 0)
        set(v) { sp.edit().putInt("theme", v).apply() }

    var volume: Float
        get() = sp.getFloat("volume", 1f)
        set(v) { sp.edit().putFloat("volume", v).apply() }

    var countdownSec: Int
        get() = sp.getInt("countdown", 0)
        set(v) { sp.edit().putInt("countdown", v).apply() }

    var fadeInSec: Int
        get() = sp.getInt("fade_in", 0)
        set(v) { sp.edit().putInt("fade_in", v).apply() }

    var fadeOutSec: Int
        get() = sp.getInt("fade_out", 0)
        set(v) { sp.edit().putInt("fade_out", v).apply() }

    /** Playbacks complets: mandeha ho azy ny manaraka (comportement taloha). */
    var autoPlayComplets: Boolean
        get() = sp.getBoolean("auto_complets", true)
        set(v) { sp.edit().putBoolean("auto_complets", v).apply() }

    /** Playbacks concert: par défaut arrêt automatique. */
    var autoPlayConcert: Boolean
        get() = sp.getBoolean("auto_concert", false)
        set(v) { sp.edit().putBoolean("auto_concert", v).apply() }

    /** Langue: "mg" (par défaut), "fr" na "en". Voatahiry ho azy. */
    var language: String
        get() = sp.getString("lang", "mg") ?: "mg"
        set(v) { sp.edit().putString("lang", v).apply() }

    /** Id an'ny hira henoina farany (vaovao aloha), sarahin'ny "|". */
    var recentIds: List<String>
        get() = (sp.getString("recent", "") ?: "").split('|').filter { it.isNotEmpty() }
        set(v) { sp.edit().putString("recent", v.joinToString("|")).apply() }

    /** Playback farany sy ny toerana nijanonana, hanohizana. */
    var lastId: String?
        get() = sp.getString("last_id", null)
        set(v) { sp.edit().putString("last_id", v).apply() }

    var lastPosMs: Long
        get() = sp.getLong("last_pos", 0L)
        set(v) { sp.edit().putLong("last_pos", v).apply() }

    /** Transposition (demi-tons, -12..+12) voafidy isaky ny hira. 0 = original (tsy tehirizina). */
    fun getSemis(id: String): Int = sp.getInt("semi_$id", 0).coerceIn(-12, 12)

    fun setSemis(id: String, v: Int) {
        val e = sp.edit()
        if (v == 0) e.remove("semi_$id") else e.putInt("semi_$id", v.coerceIn(-12, 12))
        e.apply()
    }

    /** Nanaiky handray notifications (FCM) ve ny mpampiasa? Default: tsia, mila fanekena. */
    var notifEnabled: Boolean
        get() = sp.getBoolean("notif_on", false)
        set(v) { sp.edit().putBoolean("notif_on", v).apply() }

    /** Adiresy HTTPS an'ny Espace administrateur (tsy tsiambaratelo; ny fiarovana dia ao amin'ny serveur). */
    var adminUrl: String
        get() = sp.getString("admin_url", "") ?: ""
        set(v) { sp.edit().putString("admin_url", v).apply() }

    /** Audio Baiboly: mitohy automatique amin'ny toko manaraka (default: eny, toy ny taloha). */
    var bibleAutoNext: Boolean
        get() = sp.getBoolean("bible_auto_next", true)
        set(v) { sp.edit().putBoolean("bible_auto_next", v).apply() }

    var blockScreenshots: Boolean
        get() = sp.getBoolean("secure", true)
        set(v) { sp.edit().putBoolean("secure", v).apply() }

    /** Thème visuel (0 = défaut Material, 1..9 = thèmes, 10 = personnalisé). */
    var skin: Int
        get() = sp.getInt("skin", Skins.FIRST_RUN_ID)
        set(v) { sp.edit().putInt("skin", v).apply() }

    /** Loko personnalisés: [fond, boutons, bordures, icônes, texte] (ARGB). */
    var customColors: List<Int>
        get() = listOf("c_bg", "c_btn", "c_border", "c_icon", "c_text").mapIndexed { i, k ->
            sp.getInt(k, Skins.customDefaults[i])
        }
        set(v) {
            val e = sp.edit()
            listOf("c_bg", "c_btn", "c_border", "c_icon", "c_text").forEachIndexed { i, k -> e.putInt(k, v[i]) }
            e.apply()
        }

    /** Baiboly: fiteny voafidy ("" = araka ny fiteny ao amin'ny app). */
    var bibleLang: String
        get() = sp.getString("bible_lang", "") ?: ""
        set(v) { sp.edit().putString("bible_lang", v).apply() }

    /** Boky (1..66) sy toko farany novakiana. */
    /** Code an'ny version Baiboly voafidy ("" = mbola tsy voafidy; jereo BibleScreen). */
    var bibleVersion: String
        get() = sp.getString("bible_version", "") ?: ""
        set(v) { sp.edit().putString("bible_version", v).apply() }

    fun bibleVersionFor(lang: String): String = sp.getString("bible_version_$lang", "") ?: ""
    fun setBibleVersionFor(lang: String, code: String) { sp.edit().putString("bible_version_$lang", code).apply() }

    var bibleBook: Int
        get() = sp.getInt("bible_book", 1).coerceIn(1, 66)
        set(v) { sp.edit().putInt("bible_book", v).apply() }

    var bibleChapter: Int
        get() = sp.getInt("bible_chapter", 1).coerceAtLeast(1)
        set(v) { sp.edit().putInt("bible_chapter", v).apply() }

    var bibleTextScale: Float
        get() = sp.getFloat("bible_scale", 1f).coerceIn(0.8f, 1.8f)
        set(v) { sp.edit().putFloat("bible_scale", v.coerceIn(0.8f, 1.8f)).apply() }

    /** Andininy tiana: "boky:toko:andininy". */
    var bibleMarks: Set<String>
        get() = (sp.getString("bible_marks", "") ?: "").split('|').filter { it.isNotEmpty() }.toSet()
        set(v) { sp.edit().putString("bible_marks", v.joinToString("|")).apply() }

    // ---- Égaliseur ----
    var eqEnabled: Boolean
        get() = sp.getBoolean("eq_on", false)
        set(v) { sp.edit().putBoolean("eq_on", v).apply() }
    var eqPreset: String
        get() = sp.getString("eq_preset", "Normal") ?: "Normal"
        set(v) { sp.edit().putString("eq_preset", v).apply() }
    var eqBands: List<Int>
        get() = (sp.getString("eq_bands", "") ?: "").split(',').mapNotNull { it.toIntOrNull() }
            .let { if (it.size == 10) it else List(10) { 0 } }
        set(v) { sp.edit().putString("eq_bands", v.joinToString(",")).apply() }
    var eqTone: List<Int>
        get() = (sp.getString("eq_tone", "") ?: "").split(',').mapNotNull { it.toIntOrNull() }
            .let { if (it.size == 3) it else listOf(0, 0, 0) }
        set(v) { sp.edit().putString("eq_tone", v.joinToString(",")).apply() }
    var eqBass: Int
        get() = sp.getInt("eq_bass", 0).coerceIn(0, 1000)
        set(v) { sp.edit().putInt("eq_bass", v.coerceIn(0, 1000)).apply() }

    // ---- Baiboly: thème de lecture, loko, surlignage ----
    /** 0 = Nuit (bleu nuit/doré, défaut), 1 = Clair, 2 = Sombre, 3 = Sépia. */
    var bibleTheme: Int
        get() = sp.getInt("bible_theme", 0).coerceIn(0, 3)
        set(v) { sp.edit().putInt("bible_theme", v.coerceIn(0, 3)).apply() }
    /** Loko soratra / fond manokana (ARGB); 0 = araka ny thème. */
    var bibleFg: Int
        get() = sp.getInt("bible_fg", 0)
        set(v) { sp.edit().putInt("bible_fg", v).apply() }
    var bibleBg: Int
        get() = sp.getInt("bible_bg", 0)
        set(v) { sp.edit().putInt("bible_bg", v).apply() }
    /** Surlignage: "boky:toko:andininy=loko" misaraka amin'ny '|'. */
    var bibleHighlights: Map<String, Int>
        get() = (sp.getString("bible_hl", "") ?: "").split('|').mapNotNull {
            val p = it.split('='); if (p.size == 2) p[1].toIntOrNull()?.let { c -> p[0] to c } else null
        }.toMap()
        set(v) { sp.edit().putString("bible_hl", v.entries.joinToString("|") { "${it.key}=${it.value}" }).apply() }

    // ---- Fihirana FFPM (fanalahidy "ffpm_*": tsy mikasika ny "hymn_*" taloha) ----
    var ffpmBook: String
        get() = sp.getString("ffpm_book", "ffpm") ?: "ffpm"
        set(v) { sp.edit().putString("ffpm_book", v).apply() }

    var ffpmTextScale: Float
        get() = sp.getFloat("ffpm_scale", 1f).coerceIn(0.8f, 2.0f)
        set(v) { sp.edit().putFloat("ffpm_scale", v.coerceIn(0.8f, 2.0f)).apply() }

    var ffpmTheme: Int
        get() = sp.getInt("ffpm_theme", 0).coerceIn(0, 3)
        set(v) { sp.edit().putInt("ffpm_theme", v.coerceIn(0, 3)).apply() }

    var ffpmFg: Int
        get() = sp.getInt("ffpm_fg", 0)
        set(v) { sp.edit().putInt("ffpm_fg", v).apply() }

    var ffpmBg: Int
        get() = sp.getInt("ffpm_bg", 0)
        set(v) { sp.edit().putInt("ffpm_bg", v).apply() }

    /** Hafainganam-pandehan'ny défilement automatique (pixels isan'ny segondra). */
    var ffpmScrollSpeed: Float
        get() = sp.getFloat("ffpm_speed", 40f).coerceIn(10f, 200f)
        set(v) { sp.edit().putFloat("ffpm_speed", v.coerceIn(10f, 200f)).apply() }

    /** Hira tiana: fanalahidy toa ny "ffpm_12" misaraka amin'ny '|'. */
    var ffpmFavorites: Set<String>
        get() = (sp.getString("ffpm_favs", "") ?: "").split('|').filter { it.isNotEmpty() }.toSet()
        set(v) { sp.edit().putString("ffpm_favs", v.joinToString("|")).apply() }

    /** Hira vakiana farany (fanalahidy) mba hanohizana. */
    var ffpmLast: String
        get() = sp.getString("ffpm_last", "") ?: ""
        set(v) { sp.edit().putString("ffpm_last", v).apply() }
}
