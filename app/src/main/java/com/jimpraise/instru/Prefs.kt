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
}
