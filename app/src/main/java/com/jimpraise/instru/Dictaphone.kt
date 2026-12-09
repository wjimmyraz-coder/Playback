package com.jimpraise.instru

import android.content.Context
import android.content.Intent
import android.media.MediaMetadataRetriever
import android.net.Uri
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.core.content.FileProvider
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.zip.ZipEntry
import java.util.zip.ZipInputStream
import java.util.zip.ZipOutputStream

/** Soratra amin'ny 3 fiteny ho an'ny Dictaphone. */
object Dicta {
    val title get() = tr("Dictaphone", "Dictaphone", "Voice recorder")
    val short get() = tr("Dictaphone", "Dictaphone", "Recorder")
    val tileSub get() = tr("Enregistrement · offline", "Enregistrement · hors ligne", "Recording · offline")
    val record get() = tr("Alefaso ny fandraisana", "Enregistrer", "Record")
    val pause get() = tr("Ajanony vetivety", "Pause", "Pause")
    val resume get() = tr("Tohizo", "Reprendre", "Resume")
    val stop get() = tr("Ajanony ary tehirizo", "Arrêter et sauvegarder", "Stop and save")
    val ready get() = tr("Vonona handray feo", "Prêt à enregistrer", "Ready to record")
    val recording get() = tr("Mandray feo...", "Enregistrement en cours...", "Recording...")
    val paused get() = tr("Natsahatra vetivety", "En pause", "Paused")
    val bgHint get() = tr(
        "Mitohy na dia maty aza ny écran (misy notification).",
        "Continue même écran éteint (avec notification).",
        "Keeps recording with the screen off (with a notification)."
    )
    val micNeeded get() = tr(
        "Ilaina ny alalana microphone mba handraisana feo.",
        "L'autorisation du microphone est nécessaire pour enregistrer.",
        "Microphone permission is required to record."
    )
    val micDenied get() = tr(
        "Nolavina ny alalana microphone. Azonao ovaina ao amin'ny réglages Android.",
        "Autorisation du microphone refusée. Vous pouvez la modifier dans les réglages Android.",
        "Microphone permission denied. You can change it in Android settings."
    )
    val lowStorage get() = tr("Tsy ampy ny toerana ao amin'ny findainao.", "Espace de stockage insuffisant.", "Not enough storage space.")
    val startFailed get() = tr("Tsy afaka nanomboka ny fandraisana feo.", "Impossible de démarrer l'enregistrement.", "Could not start recording.")
    val tooShort get() = tr("Fohy loatra ny fandraisana, tsy voatahiry.", "Enregistrement trop court, non sauvegardé.", "Recording too short, not saved.")
    val saved get() = tr("Voatahiry ny fandraisana.", "Enregistrement sauvegardé.", "Recording saved.")
    val format get() = tr("Endrika", "Format", "Format")
    val quality get() = tr("Kalitao", "Qualité", "Quality")
    val qLow get() = tr("Mora", "Économique", "Economy")
    val qStd get() = tr("Mahazatra", "Standard", "Standard")
    val qHigh get() = tr("Avo", "Haute", "High")
    val qNote get() = tr(
        "Ny fiovana dia mihatra amin'ny fandraisana manaraka.",
        "Le changement s'applique au prochain enregistrement.",
        "The change applies to the next recording."
    )
    val myRecordings get() = tr("Ny fandraisako", "Mes enregistrements", "My recordings")
    val search get() = tr("Hikaroka", "Rechercher", "Search")
    val empty get() = tr("Tsy mbola misy fandraisana.", "Aucun enregistrement.", "No recordings yet.")
    val play get() = tr("Henoy", "Écouter", "Play")
    val rename get() = tr("Hanova anarana", "Renommer", "Rename")
    val share get() = tr("Zarao", "Partager", "Share")
    val export get() = tr("Alefaso any amin'ny rakitra", "Exporter", "Export")
    val delete get() = tr("Fafao", "Supprimer", "Delete")
    val cancel get() = tr("Aoka", "Annuler", "Cancel")
    val ok get() = tr("Eny", "OK", "OK")
    val name get() = tr("Anarana", "Nom", "Name")
    val renameFailed get() = tr("Tsy afaka nanova anarana (efa misy na tsy mety).", "Impossible de renommer (nom déjà utilisé ou invalide).", "Cannot rename (name in use or invalid).")
    val deleteTitle get() = tr("Hofafana ve?", "Supprimer cet enregistrement ?", "Delete this recording?")
    val deleteWarn get() = tr("Tsy azo averina intsony izany.", "Cette action est irréversible.", "This cannot be undone.")
    val exported get() = tr("Voatahiry ny rakitra.", "Fichier exporté.", "File exported.")
    val exportFailed get() = tr("Tsy vita ny fanaovana export.", "Échec de l'export.", "Export failed.")
    val playError get() = tr("Tsy afaka namaky ity fandraisana ity.", "Impossible de lire cet enregistrement.", "Cannot play this recording.")
    val backupTitle get() = tr("Sauvegarde sy famerenana", "Sauvegarde et restauration", "Backup and restore")
    val backupDo get() = tr("Manaova sauvegarde", "Sauvegarder", "Back up")
    val backupRestore get() = tr("Hamerina", "Restaurer", "Restore")
    val backupInfo get() = tr(
        "Ny fandraisana rehetra dia atao ao anaty zip iray. Tsy mamafa na manolo na inona na inona ny famerenana: ny fandraisana tsy mbola eo ihany no ampiana.",
        "Tous les enregistrements sont placés dans un fichier zip. La restauration n'écrase ni ne supprime rien : seuls les enregistrements manquants sont ajoutés.",
        "All recordings are put in one zip file. Restoring never overwrites or deletes anything: only missing recordings are added."
    )
    fun backedUp(n: Int) = tr("Sauvegarde vita: $n fandraisana.", "Sauvegarde terminée : $n enregistrement(s).", "Backup done: $n recording(s).")
    fun restored(n: Int) = tr("Naverina: $n fandraisana.", "Restauré : $n enregistrement(s).", "Restored: $n recording(s).")
    val backupFailed get() = tr("Tsy vita ny sauvegarde.", "Échec de la sauvegarde.", "Backup failed.")
    val restoreFailed get() = tr("Tsy vita ny famerenana.", "Échec de la restauration.", "Restore failed.")
    val nothingToBackup get() = tr("Tsy misy fandraisana hotahirizina.", "Aucun enregistrement à sauvegarder.", "No recordings to back up.")
    val offlineNote get() = tr(
        "100 % offline: tsy alefa any amin'ny serveur ny fandraisana.",
        "100 % hors ligne : aucun enregistrement n'est envoyé à un serveur.",
        "100 % offline: recordings are never sent to a server."
    )
    val notifTitle get() = tr("Dictaphone: mandray feo", "Dictaphone : enregistrement", "Dictaphone: recording")
    val notifPaused get() = tr("Natsahatra vetivety", "En pause", "Paused")
    val notifChannel get() = tr("Dictaphone", "Dictaphone", "Dictaphone")
    fun details(r: Rec): String {
        val d = SimpleDateFormat("dd/MM/yyyy HH:mm", Locale.getDefault()).format(Date(r.dateMs))
        return "$d · ${fmtDur(r.durationMs)} · ${fmtSize(r.sizeBytes)}"
    }

    fun fmtDur(ms: Long): String {
        val s = (ms.coerceAtLeast(0L) / 1000).toInt()
        val h = s / 3600
        return if (h > 0) "%d:%02d:%02d".format(h, (s % 3600) / 60, s % 60) else "%02d:%02d".format(s / 60, s % 60)
    }

    fun fmtSize(b: Long): String = when {
        b >= 1_048_576L -> "%.1f Mo".format(Locale.US, b / 1_048_576.0)
        b >= 1024L -> "%d Ko".format(b / 1024L)
        else -> "$b o"
    }
}

enum class RecStatus { IDLE, RECORDING, PAUSED }

/** Fanjakana iombonana (process) ampiasain'ny service sy ny écran. State Compose, ka miova avy hatrany ny UI. */
object DictaState {
    var status by mutableStateOf(RecStatus.IDLE)
    var elapsedMs by mutableStateOf(0L)
    var levels by mutableStateOf(FloatArray(0))
    /** Hafatra mijanona raha misy olana (soratana ao amin'ny snackbar ary esorina). */
    var message by mutableStateOf<String?>(null)
    /** Mitombo isaky ny miova ny lisitry ny fandraisana. */
    var version by mutableStateOf(0)
}

data class Rec(val file: File, val dateMs: Long, val sizeBytes: Long, val durationMs: Long) {
    val fileName: String get() = file.name
    val baseName: String get() = file.nameWithoutExtension
    val ext: String get() = file.extension.lowercase(Locale.ROOT)
}

/** Safidy fandraisana (tehirizina ao amin'ny SharedPreferences manokana; tsy mikasika ny Prefs). */
object DictaSettings {
    private fun sp(ctx: Context) = ctx.applicationContext.getSharedPreferences("jim_dictaphone", Context.MODE_PRIVATE)
    /** 0 = M4A/AAC, 1 = WAV */
    fun format(ctx: Context): Int = sp(ctx).getInt("format", 0).coerceIn(0, 1)
    fun setFormat(ctx: Context, v: Int) { sp(ctx).edit().putInt("format", v.coerceIn(0, 1)).apply() }
    /** 0 = économique, 1 = standard, 2 = haute */
    fun quality(ctx: Context): Int = sp(ctx).getInt("quality", 1).coerceIn(0, 2)
    fun setQuality(ctx: Context, v: Int) { sp(ctx).edit().putInt("quality", v.coerceIn(0, 2)).apply() }
}

/** Fitehirizana ny fandraisana: files/dictaphone/ (stockage pribé an'ny app; tsy miala amin'ny mise à jour). */
object DictaStore {
    private val AUDIO_EXT = setOf("m4a", "wav")
    private val durCache = HashMap<String, Long>()

    fun dir(ctx: Context): File = File(ctx.applicationContext.filesDir, "dictaphone").apply { mkdirs() }

    fun defaultBase(): String =
        "Enregistrement " + SimpleDateFormat("yyyy-MM-dd HH-mm-ss", Locale.US).format(Date())

    fun uniqueFile(dir: File, base: String, ext: String): File {
        var f = File(dir, "$base.$ext")
        var i = 2
        while (f.exists() || File(dir, "$base.$ext.part").exists()) {
            f = File(dir, "$base ($i).$ext")
            i++
        }
        return f
    }

    private fun duration(f: File): Long {
        val key = f.absolutePath + "|" + f.lastModified() + "|" + f.length()
        synchronized(durCache) { durCache[key]?.let { return it } }
        var d = 0L
        try {
            val r = MediaMetadataRetriever()
            try {
                r.setDataSource(f.absolutePath)
                d = r.extractMetadata(MediaMetadataRetriever.METADATA_KEY_DURATION)?.toLongOrNull() ?: 0L
            } finally {
                try { r.release() } catch (_: Exception) {}
            }
        } catch (_: Exception) {}
        synchronized(durCache) { durCache[key] = d }
        return d
    }

    /** Lisitra (vaovao indrindra aloha). Ny rakitra ".part" (mbola mandeha na tapaka) dia tsy asiana eto fa tsy fafana. */
    fun list(ctx: Context): List<Rec> =
        (dir(ctx).listFiles() ?: emptyArray())
            .filter { it.isFile && it.extension.lowercase(Locale.ROOT) in AUDIO_EXT && it.length() > 0 }
            .map { Rec(it, it.lastModified(), it.length(), duration(it)) }
            .sortedByDescending { it.dateMs }

    fun sanitize(name: String): String =
        name.replace(Regex("[\\\\/:*?\"<>|\\p{Cntrl}]"), " ").replace(Regex("\\s+"), " ").trim().trim('.').take(80)

    fun rename(ctx: Context, r: Rec, newBase: String): Boolean {
        val base = sanitize(newBase)
        if (base.isEmpty()) return false
        val target = File(dir(ctx), "$base.${r.ext}")
        if (target.name == r.file.name) return true
        if (target.exists()) return false
        val ok = r.file.renameTo(target)
        if (ok) DictaState.version++
        return ok
    }

    fun delete(r: Rec): Boolean {
        val ok = r.file.delete()
        if (ok) DictaState.version++
        return ok
    }

    fun mime(r: Rec) = if (r.ext == "wav") "audio/wav" else "audio/mp4"

    fun shareIntent(ctx: Context, r: Rec): Intent {
        val uri = FileProvider.getUriForFile(ctx, "${ctx.packageName}.files", r.file)
        val send = Intent(Intent.ACTION_SEND).apply {
            type = mime(r)
            putExtra(Intent.EXTRA_STREAM, uri)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        return Intent.createChooser(send, Dicta.share)
    }

    fun exportTo(ctx: Context, r: Rec, dest: Uri): Boolean = try {
        ctx.contentResolver.openOutputStream(dest, "w")!!.use { out -> r.file.inputStream().use { it.copyTo(out) } }
        true
    } catch (_: Exception) { false }

    /** Sauvegarde: zip misy ny fandraisana rehetra ("dictaphone/<anarana>"). Mamerina ny isa, na -1 raha tsy nahomby. */
    fun backupTo(ctx: Context, dest: Uri): Int {
        val items = list(ctx)
        return try {
            ctx.contentResolver.openOutputStream(dest, "w")!!.use { os ->
                ZipOutputStream(os.buffered()).use { zip ->
                    items.forEach { r ->
                        zip.putNextEntry(ZipEntry("dictaphone/" + r.fileName))
                        r.file.inputStream().use { it.copyTo(zip) }
                        zip.closeEntry()
                    }
                }
            }
            items.size
        } catch (_: Exception) { -1 }
    }

    /**
     * Famerenana: tsy manoratra eo ambonin'ny rakitra misy, tsy mamafa na inona na inona.
     * Raha efa misy ny anarana ary mitovy habe dia lasa; raha hafa habe dia tahirizina amin'ny anarana vaovao.
     * Mamerina ny isan'ny nampiana, na -1 raha tsy nahomby.
     */
    fun restoreFrom(ctx: Context, src: Uri): Int {
        val d = dir(ctx)
        var added = 0
        return try {
            ctx.contentResolver.openInputStream(src)!!.use { ins ->
                ZipInputStream(ins.buffered()).use { zip ->
                    while (true) {
                        val e = zip.nextEntry ?: break
                        if (e.isDirectory) continue
                        // Fiarovana: ny anaran'ny rakitra ihany (tsy azo mivoaka ny dossier), ary extension azo ekena ihany
                        val leaf = File(e.name).name
                        val ext = leaf.substringAfterLast('.', "").lowercase(Locale.ROOT)
                        if (ext !in AUDIO_EXT) continue
                        val base = sanitize(leaf.substringBeforeLast('.'))
                        if (base.isEmpty()) continue
                        val tmp = File(d, "restore-" + System.nanoTime() + ".tmp")
                        try {
                            tmp.outputStream().use { zip.copyTo(it) }
                            val existing = File(d, "$base.$ext")
                            if (existing.exists() && existing.length() == tmp.length()) {
                                tmp.delete()
                            } else {
                                val target = if (existing.exists()) uniqueFile(d, base, ext) else existing
                                if (tmp.renameTo(target)) added++ else tmp.delete()
                            }
                        } finally {
                            if (tmp.exists()) tmp.delete()
                        }
                    }
                }
            }
            if (added > 0) DictaState.version++
            added
        } catch (_: Exception) {
            if (added > 0) DictaState.version++
            -1
        }
    }
}
