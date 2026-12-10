package com.jimpraise.instru

import android.content.Context
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.util.Random

/*
 * MINI STUDIO — modèle de données (étape 1).
 * Fonctionnalité INDÉPENDANTE: tsy mikasika ny REC, lecteur audio, Dictaphone, Firebase, Notifications, Admin.
 * Ny données rehetra dia ao amin'ny filesDir/ministudio/ ihany (tsy voakasik'ny fiara hafa).
 *
 * Modèle IMMUABLE -> Undo/Redo tsotra (stack de snapshots) ary prise vocale original tsy simba mihitsy
 * (ny clip dia tsy afa-mampiova ny fichier PCM; fotoana/trim ihany no miova).
 */

/** Fréquence interne an'ny studio: ny fichier PCM rehetra dia 44100 Hz, stéréo, 16 bits. */
const val STUDIO_SR = 44100

/** Habetsaky ny bloc ho an'ny peaks waveform (frames isaky ny peak). */
const val STUDIO_PEAK_BLOCK = 512

enum class StudioTrackType { INSTRU, VOCAL }

data class StudioClip(
    val id: String,
    /** Lalana relatif ao amin'ny dossier projet, ohatra "media/m_ab12.pcm". */
    val source: String,
    val sourceFrames: Long,
    /** Toerana eo amin'ny timeline (frames). */
    val start: Long,
    /** Trim: frame voalohany ao amin'ny source. */
    val offset: Long,
    val length: Long,
    /** Anaran'ny playback (avy amin'ny « Envoyer vers Mini Studio »); foana raha clip voalohany. */
    val label: String = "",
    /** Tonalité sy BPM an'ilay clip (efa misy ny transposition/vitesse); -1 / 0 = tsy fantatra. */
    val key: Int = -1,
    val bpm: Int = 0
) {
    val end: Long get() = start + length
}

data class StudioTrack(
    val id: String,
    val name: String,
    val type: StudioTrackType,
    val volume: Float = 1f,   // 0..1.5
    val pan: Float = 0f,      // -1..1
    val mute: Boolean = false,
    val solo: Boolean = false,
    val clips: List<StudioClip> = emptyList(),
    val fx: StudioVocalFxSettings = StudioVocalFxSettings()
)

data class StudioProject(
    val id: String,
    val name: String,
    val tracks: List<StudioTrack> = emptyList(),
    /** 0 = tsy fantatra. */
    val bpm: Int = 0,
    /** 0..11 majeur (C=0), 12..23 mineur, -1 = tsy fantatra (mitovy amin'ny AudioAnalyzer.detectKey). */
    val key: Int = -1,
    val updated: Long = System.currentTimeMillis()
) {
    val totalFrames: Long
        get() = tracks.maxOfOrNull { t -> t.clips.maxOfOrNull { it.end } ?: 0L } ?: 0L

    /** Effective tempo at the playhead, after playback speed is baked in. */
    fun tempoAnchorAt(frame: Long): Pair<Int, Long> {
        val clip = tracks.asSequence().filter { it.type == StudioTrackType.INSTRU }.flatMap { it.clips.asSequence() }
            .filter { it.bpm in 30..300 && frame >= it.start && frame < it.end }.maxByOrNull { it.start }
        return if (clip != null) clip.bpm to clip.start else (bpm.takeIf { it in 30..300 } ?: 120) to 0L
    }
}

object StudioIds {
    private val rnd = Random()
    fun newId(prefix: String): String =
        prefix + java.lang.Long.toString(System.currentTimeMillis(), 36) + java.lang.Integer.toString(rnd.nextInt(36 * 36 * 36), 36)
}

/** Anaran'ny tonalité. */
object StudioKey {
    private val NOTES = arrayOf("C", "C#", "D", "D#", "E", "F", "F#", "G", "G#", "A", "A#", "B")
    fun root(key: Int): Int = if (key < 0) -1 else key % 12
    fun isMinor(key: Int): Boolean = key >= 12
    fun label(key: Int): String {
        if (key < 0) return "—"
        val n = NOTES[key % 12]
        return if (key >= 12) "$n ${tr("minora", "mineur", "minor")}" else "$n ${tr("majora", "majeur", "major")}"
    }
}

// =====================================================================
//  OPÉRATIONS D'ÉDITION (fonctions pures)
// =====================================================================

object StudioOps {
    fun mapTrack(p: StudioProject, trackId: String, f: (StudioTrack) -> StudioTrack): StudioProject =
        p.copy(tracks = p.tracks.map { if (it.id == trackId) f(it) else it }, updated = System.currentTimeMillis())

    fun addTrack(p: StudioProject, track: StudioTrack): StudioProject =
        p.copy(tracks = p.tracks + track, updated = System.currentTimeMillis())

    fun removeTrack(p: StudioProject, trackId: String): StudioProject =
        p.copy(tracks = p.tracks.filter { it.id != trackId }, updated = System.currentTimeMillis())

    fun addClip(p: StudioProject, trackId: String, clip: StudioClip): StudioProject =
        mapTrack(p, trackId) { it.copy(clips = it.clips + clip) }

    /** Manapaka clip iray amin'ny `at` (frame timeline). Tsy manova ny fichier source. */
    fun splitClip(p: StudioProject, trackId: String, clipId: String, at: Long): StudioProject =
        mapTrack(p, trackId) { t ->
            val c = t.clips.firstOrNull { it.id == clipId }
            if (c == null || at <= c.start + 200 || at >= c.end - 200) t
            else {
                val a = c.copy(length = at - c.start)
                val b = c.copy(
                    id = StudioIds.newId("c"),
                    start = at,
                    offset = c.offset + (at - c.start),
                    length = c.end - at
                )
                t.copy(clips = t.clips.filter { it.id != clipId } + a + b)
            }
        }

    fun deleteClip(p: StudioProject, trackId: String, clipId: String): StudioProject =
        mapTrack(p, trackId) { t -> t.copy(clips = t.clips.filter { it.id != clipId }) }

    /** Dupliquer: napetraka avy hatrany aorian'ny clip tany am-boalohany. */
    fun duplicateClip(p: StudioProject, trackId: String, clipId: String): Pair<StudioProject, String?> {
        var newId: String? = null
        val np = mapTrack(p, trackId) { t ->
            val c = t.clips.firstOrNull { it.id == clipId }
            if (c == null) t else {
                val d = c.copy(id = StudioIds.newId("c"), start = c.end)
                newId = d.id
                t.copy(clips = t.clips + d)
            }
        }
        return np to newId
    }

    fun moveClip(p: StudioProject, trackId: String, clipId: String, newStart: Long): StudioProject =
        mapTrack(p, trackId) { t ->
            t.copy(clips = t.clips.map { if (it.id == clipId) it.copy(start = newStart.coerceAtLeast(0L)) else it })
        }
}

// =====================================================================
//  SESSION: projet courant + Undo/Redo
// =====================================================================

class StudioSession(initial: StudioProject) {
    var project by mutableStateOf(initial)
        private set
    var canUndo by mutableStateOf(false)
        private set
    var canRedo by mutableStateOf(false)
        private set

    private val undoStack = ArrayDeque<StudioProject>()
    private val redoStack = ArrayDeque<StudioProject>()

    private fun refreshFlags() {
        canUndo = undoStack.isNotEmpty()
        canRedo = redoStack.isNotEmpty()
    }

    /** Ampiana ao amin'ny Undo ny toe-javatra ankehitriny (antsoina alohan'ny fanovana tokana). */
    fun checkpoint() {
        undoStack.addLast(project)
        while (undoStack.size > 60) undoStack.removeFirst()
        redoStack.clear()
        refreshFlags()
    }

    /** Fanovana misy Undo. */
    fun edit(f: (StudioProject) -> StudioProject) {
        checkpoint()
        project = f(project)
    }

    /** Fanovana miaraka (slider): tsy manampy Undo; antsoy `checkpoint()` indray mandeha alohan'ny gesture. */
    fun live(f: (StudioProject) -> StudioProject) {
        project = f(project)
    }

    fun undo() {
        val prev = undoStack.removeLastOrNull() ?: return
        redoStack.addLast(project)
        project = prev
        refreshFlags()
    }

    fun redo() {
        val next = redoStack.removeLastOrNull() ?: return
        undoStack.addLast(project)
        project = next
        refreshFlags()
    }
}

// =====================================================================
//  STOCKAGE (JSON + dossier média) — filesDir/ministudio/<id>/
// =====================================================================

class StudioStore(ctx: Context) {
    private val root = File(ctx.applicationContext.filesDir, "ministudio").apply { mkdirs() }

    fun dir(id: String): File = File(root, id).apply { mkdirs() }
    fun mediaDir(id: String): File = File(dir(id), "media").apply { mkdirs() }

    class Summary(val id: String, val name: String, val updated: Long, val tracks: Int, val key: Int, val bpm: Int)

    fun list(): List<Summary> {
        val out = ArrayList<Summary>()
        root.listFiles()?.forEach { d ->
            val f = File(d, "project.json")
            if (d.isDirectory && f.exists()) {
                try {
                    val j = JSONObject(f.readText())
                    out.add(
                        Summary(
                            j.getString("id"), j.optString("name", d.name), j.optLong("updated"),
                            j.optJSONArray("tracks")?.length() ?: 0, j.optInt("key", -1), j.optInt("bpm", 0)
                        )
                    )
                } catch (_: Exception) {
                }
            }
        }
        return out.sortedByDescending { it.updated }
    }

    /** Sauvegarde atomique (écrit .tmp puis renomme) -> tsy simba ny projet raha tapaka ny courant. */
    @Synchronized
    fun save(p: StudioProject) {
        val d = dir(p.id)
        val tmp = File(d, "project.json.tmp")
        tmp.writeText(toJson(p).toString())
        val dst = File(d, "project.json")
        if (!tmp.renameTo(dst)) {
            dst.writeText(tmp.readText())
            tmp.delete()
        }
    }

    fun load(id: String): StudioProject? = try {
        val f = File(File(root, id), "project.json")
        if (f.exists()) fromJson(JSONObject(f.readText())) else null
    } catch (_: Exception) {
        null
    }

    fun create(name: String): StudioProject {
        val p = StudioProject(StudioIds.newId("p"), name)
        save(p)
        return p
    }

    /** Cache partagé ho an'ny playbacks nalefa avy amin'ny Bibliothèque (ampiasain'ny tetikasa maromaro; tsy averina dikaina). */
    fun cacheDir(): File = File(root, "_cache").apply { mkdirs() }

    fun delete(id: String) {
        File(root, id).deleteRecursively()
        if (!StudioSend.running) cleanCache()
    }

    /** Mamafa ny fichier cache izay tsy ampiasain'ny tetikasa mbola misy (tsy mikasika ny fichier originaux). */
    fun cleanCache() {
        try {
            val used = HashSet<String>()
            root.listFiles()?.forEach { d ->
                val f = File(d, "project.json")
                if (d.isDirectory && d.name != "_cache" && f.exists()) {
                    try {
                        val tr = JSONObject(f.readText()).optJSONArray("tracks") ?: JSONArray()
                        for (i in 0 until tr.length()) {
                            val cl = tr.getJSONObject(i).optJSONArray("clips") ?: continue
                            for (k in 0 until cl.length()) {
                                val src = cl.getJSONObject(k).optString("source")
                                if (src.startsWith("../_cache/")) used.add(src.removePrefix("../_cache/").substringBeforeLast('.'))
                            }
                        }
                    } catch (_: Exception) { return }   // raha misy projet tsy vakiana, aza mamafa na inona na inona
                }
            }
            cacheDir().listFiles()?.forEach { f ->
                val base = f.name.substringBeforeLast('.')
                if (!f.name.endsWith(".part") && base !in used) f.delete()
                else if (f.name.endsWith(".part") && System.currentTimeMillis() - f.lastModified() > 3600_000L) f.delete()
            }
        } catch (_: Throwable) {
        }
    }

    companion object {
        fun toJson(p: StudioProject): JSONObject = JSONObject().apply {
            put("v", 1)
            put("id", p.id)
            put("name", p.name)
            put("bpm", p.bpm)
            put("key", p.key)
            put("updated", p.updated)
            put("sr", STUDIO_SR)
            put("tracks", JSONArray().apply {
                p.tracks.forEach { t ->
                    put(JSONObject().apply {
                        put("id", t.id); put("name", t.name); put("type", t.type.name)
                        put("volume", t.volume.toDouble()); put("pan", t.pan.toDouble())
                        put("mute", t.mute); put("solo", t.solo)
                        if (t.type == StudioTrackType.VOCAL) put("vocalFx", JSONObject().apply {
                            put("automaticKey", t.fx.automaticKey); put("manualKey", t.fx.manualKey)
                            put("effects", JSONObject().apply {
                                t.fx.effects.forEach { (type, config) ->
                                    put(type.name, JSONObject().apply {
                                        put("enabled", config.enabled)
                                        put("preset", config.preset.name)
                                        put("amount", config.amount.toDouble())
                                    })
                                }
                            })
                        })
                        put("clips", JSONArray().apply {
                            t.clips.forEach { c ->
                                put(JSONObject().apply {
                                    put("id", c.id); put("source", c.source); put("sourceFrames", c.sourceFrames)
                                    put("start", c.start); put("offset", c.offset); put("length", c.length)
                                    if (c.label.isNotEmpty()) put("label", c.label)
                                    if (c.key >= 0) put("ckey", c.key)
                                    if (c.bpm > 0) put("cbpm", c.bpm)
                                })
                            }
                        })
                    })
                }
            })
        }

        private fun readVocalFx(j: JSONObject?): StudioVocalFxSettings {
            if (j == null) return StudioVocalFxSettings()
            val effects = j.optJSONObject("effects")
            val restored = StudioFxType.values().mapNotNull { type ->
                val saved = effects?.optJSONObject(type.name) ?: return@mapNotNull null
                val preset = runCatching { StudioFxPreset.valueOf(saved.optString("preset")) }
                    .getOrDefault(StudioFxPreset.BALANCED)
                val amount = saved.optDouble("amount", 0.5).toFloat().let {
                    if (it.isFinite()) it.coerceIn(0f, 1f) else 0.5f
                }
                type to StudioFxSetting(saved.optBoolean("enabled"), preset, amount)
            }.toMap()
            return StudioVocalFxSettings(restored, j.optBoolean("automaticKey", true),
                j.optInt("manualKey", 0).coerceIn(0, 23))
        }

        fun fromJson(j: JSONObject): StudioProject {
            val tracks = ArrayList<StudioTrack>()
            val ta = j.optJSONArray("tracks") ?: JSONArray()
            for (i in 0 until ta.length()) {
                val t = ta.getJSONObject(i)
                val clips = ArrayList<StudioClip>()
                val ca = t.optJSONArray("clips") ?: JSONArray()
                for (k in 0 until ca.length()) {
                    val c = ca.getJSONObject(k)
                    clips.add(
                        StudioClip(
                            c.getString("id"), c.getString("source"), c.getLong("sourceFrames"),
                            c.getLong("start"), c.getLong("offset"), c.getLong("length"),
                            c.optString("label", ""), c.optInt("ckey", -1), c.optInt("cbpm", 0)
                        )
                    )
                }
                tracks.add(
                    StudioTrack(
                        t.getString("id"), t.optString("name", "Piste"),
                        try { StudioTrackType.valueOf(t.optString("type", "VOCAL")) } catch (_: Exception) { StudioTrackType.VOCAL },
                        t.optDouble("volume", 1.0).toFloat(), t.optDouble("pan", 0.0).toFloat(),
                        t.optBoolean("mute", false), t.optBoolean("solo", false), clips,
                        readVocalFx(t.optJSONObject("vocalFx"))
                    )
                )
            }
            return StudioProject(
                j.getString("id"), j.optString("name", "Projet"), tracks,
                j.optInt("bpm", 0), j.optInt("key", -1), j.optLong("updated", System.currentTimeMillis())
            )
        }
    }
}
