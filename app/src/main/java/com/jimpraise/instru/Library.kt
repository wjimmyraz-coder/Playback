package com.jimpraise.instru

import android.content.Context
import android.media.MediaMetadataRetriever
import android.net.Uri
import android.provider.OpenableColumns
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.util.UUID

/** Sokajy: 0 = Playbacks complets, 1 = Playbacks concert. */
object Cat {
    const val COMPLETS = 0
    const val CONCERT = 1
    fun label(c: Int) = if (c == CONCERT) "Playbacks concert" else "Playbacks complets"
}

data class Track(
    val id: String,
    val title: String,
    val ext: String,
    val durationMs: Long,
    val favorite: Boolean = false,
    val addedAt: Long = System.currentTimeMillis(),
    val category: Int = Cat.COMPLETS,
    /** Id an'ilay original raha copie avy any amin'ny Playbacks complets. */
    val sourceId: String? = null,
    /** Tonalité: -1 = tsy voafaritra, 0..11 = majeur, 12..23 = mineur (+ ny root). */
    val key: Int = -1,
    /** BPM: 0 = tsy voafaritra. */
    val bpm: Int = 0,
    /** Efa natao ny analyse automatique (na tsy nahomby) -> tsy averina isaky ny lecture. */
    val analyzed: Boolean = false,
    /** Novaina tanana ny tonalité / BPM -> tsy soloin'ny analyse automatique. */
    val keyManual: Boolean = false,
    val bpmManual: Boolean = false
)

object Keys {
    private val names = arrayOf("C", "C#", "D", "Eb", "E", "F", "F#", "G", "Ab", "A", "Bb", "B")
    fun label(k: Int): String =
        if (k < 0 || k > 23) "Tsy voafaritra" else names[k % 12] + if (k >= 12) " mineur" else " majeur"

    fun note(k: Int): String = if (k < 0 || k > 23) "—" else names[k % 12]
    fun mode(k: Int): String = if (k < 0 || k > 23) "Tsy voafaritra" else if (k >= 12) "mineur" else "majeur"

    fun shifted(k: Int, semitones: Int): Int =
        if (k < 0) -1 else (k / 12) * 12 + (((k % 12) + semitones) % 12 + 12) % 12
}

/** Bibliotheka: ny audio dia ampidirina (copy) ao anatin'ny stockage pribé an'ny app. */
class Library(private val ctx: Context) {
    private val dir = File(ctx.filesDir, "audio").apply { mkdirs() }
    private val index = File(ctx.filesDir, "library.json")
    private val waveDir = File(ctx.filesDir, "wave").apply { mkdirs() }

    private fun waveOf(id: String) = File(waveDir, "$id.wf")
    fun hasPeaks(t: Track) = waveOf(t.id).let { it.exists() && it.length() == AudioAnalyzer.WAVE_BINS.toLong() }
    fun readPeaks(t: Track): ByteArray? = try {
        waveOf(t.id).takeIf { it.exists() }?.readBytes()
    } catch (e: Exception) { null }
    fun savePeaks(id: String, peaks: ByteArray) {
        try { waveOf(id).writeBytes(peaks) } catch (_: Exception) {}
    }

    fun fileOf(t: Track): File = File(dir, "${t.id}.${t.ext}")

    fun load(): List<Track> = try {
        if (!index.exists()) {
            emptyList()
        } else {
            val arr = JSONArray(index.readText())
            (0 until arr.length()).map { i ->
                val o = arr.getJSONObject(i)
                Track(
                    id = o.getString("id"),
                    title = o.getString("title"),
                    ext = o.getString("ext"),
                    durationMs = o.optLong("dur"),
                    favorite = o.optBoolean("fav"),
                    addedAt = o.optLong("added"),
                    category = o.optInt("cat", Cat.COMPLETS),
                    sourceId = if (o.has("src")) o.getString("src") else null,
                    key = o.optInt("key", -1),
                    bpm = o.optInt("bpm", 0),
                    analyzed = o.optBoolean("ana", false),
                    // soatoavina: ny valeur efa napetraka taloha (talohan'ny analyse auto) dia navoaka tanana
                    keyManual = if (o.has("kman")) o.optBoolean("kman") else (o.optInt("key", -1) >= 0 && !o.has("ana")),
                    bpmManual = if (o.has("bman")) o.optBoolean("bman") else (o.optInt("bpm", 0) > 0 && !o.has("ana"))
                )
            }.filter { fileOf(it).exists() }
        }
    } catch (e: Exception) {
        emptyList()
    }

    fun save(list: List<Track>) {
        val arr = JSONArray()
        list.forEach {
            arr.put(
                JSONObject()
                    .put("id", it.id)
                    .put("title", it.title)
                    .put("ext", it.ext)
                    .put("dur", it.durationMs)
                    .put("fav", it.favorite)
                    .put("added", it.addedAt)
                    .put("cat", it.category)
                    .put("key", it.key)
                    .put("bpm", it.bpm)
                    .put("ana", it.analyzed)
                    .put("kman", it.keyManual)
                    .put("bman", it.bpmManual)
                    .apply { it.sourceId?.let { src -> put("src", src) } }
            )
        }
        index.writeText(arr.toString())
    }

    fun importUri(uri: Uri, category: Int = Cat.COMPLETS): Track? {
        val name = displayName(uri) ?: "audio"
        val mime = ctx.contentResolver.getType(uri) ?: ""
        val ext = when {
            name.endsWith(".mp3", true) -> "mp3"
            name.endsWith(".wav", true) -> "wav"
            mime.contains("mpeg") || mime.contains("mp3") -> "mp3"
            mime.contains("wav") || mime.contains("wave") -> "wav"
            else -> return null
        }
        val id = UUID.randomUUID().toString()
        val draft = Track(id, name.substringBeforeLast('.', name), ext, 0L, category = category)
        val out = fileOf(draft)
        try {
            val input = ctx.contentResolver.openInputStream(uri) ?: return null
            input.use { ins -> out.outputStream().use { ins.copyTo(it) } }
        } catch (e: Exception) {
            out.delete()
            return null
        }
        var dur = 0L
        try {
            val r = MediaMetadataRetriever()
            r.setDataSource(out.absolutePath)
            dur = r.extractMetadata(MediaMetadataRetriever.METADATA_KEY_DURATION)?.toLongOrNull() ?: 0L
            r.release()
        } catch (_: Exception) {
        }
        return draft.copy(durationMs = dur)
    }

    /** Copie tena izy: fichier vaovao misaraka amin'ny original (fafana tsy mifandray). */
    fun copyAs(src: Track, category: Int): Track? {
        val copy = src.copy(
            id = UUID.randomUUID().toString(),
            favorite = false,
            addedAt = System.currentTimeMillis(),
            category = category,
            sourceId = src.id
        )
        val out = fileOf(copy)
        return try {
            fileOf(src).copyTo(out, overwrite = false)
            try { if (waveOf(src.id).exists()) waveOf(src.id).copyTo(waveOf(copy.id), overwrite = true) } catch (_: Exception) {}
            copy
        } catch (e: Exception) {
            out.delete()
            null
        }
    }

    private fun displayName(uri: Uri): String? = try {
        ctx.contentResolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)
            ?.use { c -> if (c.moveToFirst()) c.getString(0) else null }
    } catch (e: Exception) {
        null
    }

    fun delete(t: Track) {
        fileOf(t).delete()
        waveOf(t.id).delete()
    }

    fun deleteAll() {
        dir.listFiles()?.forEach { it.delete() }
        waveDir.listFiles()?.forEach { it.delete() }
    }

    fun totalSize(): Long = dir.listFiles()?.sumOf { it.length() } ?: 0L
}
