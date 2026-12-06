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

    var blockScreenshots: Boolean
        get() = sp.getBoolean("secure", true)
        set(v) { sp.edit().putBoolean("secure", v).apply() }
}
