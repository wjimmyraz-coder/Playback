package com.jimpraise.instru

import android.content.Context
import android.content.pm.PackageManager
import java.io.File

/**
 * Fiarovana ny données: soratana amin'ny fomba atomique (tmp -> rename) ary tehirizina ny dikan-taloha (.bak).
 * Raha simba ny rakitra voalohany dia tehirizina ao amin'ny ".corrupt-<ts>" (tsy fafana) ary averina ny .bak.
 */
object SafeFile {
    @Synchronized
    fun write(file: File, text: String) {
        val tmp = File(file.parentFile, file.name + ".tmp")
        val bak = File(file.parentFile, file.name + ".bak")
        tmp.writeText(text)
        if (file.exists() && file.length() > 0) {
            try { file.copyTo(bak, overwrite = true) } catch (_: Exception) {}
        }
        if (!tmp.renameTo(file)) {
            // fallback (sasany rafitra tsy mamela rename amin'ny rakitra efa misy)
            file.writeText(text)
            tmp.delete()
        }
    }

    /** null = tsy misy rakitra mihitsy (voalohany); raha misy kosa dia tsy mamerina foana raha mbola azo vakiana ny .bak. */
    @Synchronized
    fun <T> read(file: File, parse: (String) -> T): T? {
        val bak = File(file.parentFile, file.name + ".bak")
        if (!file.exists() && !bak.exists()) return null
        if (file.exists()) {
            try {
                return parse(file.readText())
            } catch (_: Exception) {
                try {
                    file.copyTo(File(file.parentFile, file.name + ".corrupt-" + System.currentTimeMillis()), overwrite = false)
                } catch (_: Exception) {}
            }
        }
        if (bak.exists()) {
            try {
                val v = parse(bak.readText())
                try { bak.copyTo(file, overwrite = true) } catch (_: Exception) {}
                return v
            } catch (_: Exception) {}
        }
        return null
    }
}

/**
 * Migration sy snapshot isaky ny mise à jour. TSY MAFY na mamerina na mamafa angona.
 * - tehirizina ao amin'ny filesDir/_safety/v<versionCode>/ ny rakitra kely (json + réglages) alohan'ny fampiasana ny dikan-dalana vaovao
 * - mitahiry ny telo farany ihany (tsy ampiana ny audio: lehibe loatra)
 * - ny "data_version" dia ho an'ny fiovana ho avy amin'ny endrika (migration tsikelikely, tsy destructive)
 */
object DataMigration {
    private const val CURRENT_DATA_VERSION = 2
    private val SMALL_FILES = listOf("library.json", "library.json.bak", "setlists.json", "setlists.json.bak", "notices.json")

    @Suppress("DEPRECATION")
    private fun versionCode(ctx: Context): Long = try {
        val i = ctx.packageManager.getPackageInfo(ctx.packageName, 0)
        if (android.os.Build.VERSION.SDK_INT >= 28) i.longVersionCode else i.versionCode.toLong()
    } catch (e: PackageManager.NameNotFoundException) { 0L }

    fun run(ctx: Context) {
        try {
            val app = ctx.applicationContext
            val meta = app.getSharedPreferences("jim_meta", Context.MODE_PRIVATE)
            val vc = versionCode(app)
            val lastVc = meta.getLong("last_version_code", -1L)
            if (lastVc != vc) {
                snapshot(app, vc)
                meta.edit().putLong("last_version_code", vc).apply()
            }
            var dv = meta.getInt("data_version", 0)
            while (dv < CURRENT_DATA_VERSION) {
                // v0 -> v1: tsy misy fanovana endrika; fametrahana ny marika fotsiny.
                // v1 -> v2: esorina ny angona Fihirana ihany (araka ny fangatahan'ny tompony). Ny snapshot dia efa natao tety ambony.
                // Ny fiovana ho avy dia atao eto, tsikelikely, tsy mamafa angona hafa.
                if (dv == 1) removeHymnData(app)
                dv++
                meta.edit().putInt("data_version", dv).apply()
            }
        } catch (_: Exception) {
            // tsy tokony hanakana ny fandefasana ny application ny snapshot
        }
    }

    /** Esorina ny données Fihirana ihany: hymns.db, audio Fihirana voaray ary ny réglages Fihirana. TSY mikasika ny hafa. */
    private fun removeHymnData(ctx: Context) {
        try { ctx.deleteDatabase("hymns.db") } catch (_: Exception) {}
        try { File(ctx.filesDir, "hymn_audio").deleteRecursively() } catch (_: Exception) {}
        try {
            ctx.getSharedPreferences("jim_prefs", Context.MODE_PRIVATE).edit()
                .remove("hymn_lang").remove("hymn_scale").remove("hymn_theme").remove("hymn_fg").remove("hymn_bg")
                .apply()
        } catch (_: Exception) {}
    }

    private fun snapshot(ctx: Context, vc: Long) {
        val root = File(ctx.filesDir, "_safety").apply { mkdirs() }
        val dir = File(root, "v$vc").apply { mkdirs() }
        SMALL_FILES.forEach { n ->
            val f = File(ctx.filesDir, n)
            if (f.exists()) try { f.copyTo(File(dir, n), overwrite = true) } catch (_: Exception) {}
        }
        val prefs = File(ctx.applicationInfo.dataDir, "shared_prefs/jim_prefs.xml")
        if (prefs.exists()) try { prefs.copyTo(File(dir, "jim_prefs.xml"), overwrite = true) } catch (_: Exception) {}
        root.listFiles { f -> f.isDirectory && f.name.startsWith("v") }
            ?.sortedByDescending { it.name.drop(1).toLongOrNull() ?: 0L }
            ?.drop(3)?.forEach { it.deleteRecursively() }
    }
}
