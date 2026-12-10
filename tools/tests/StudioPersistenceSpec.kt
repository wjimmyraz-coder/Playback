package com.jimpraise.instru

import android.content.Context
import java.io.File
import org.json.JSONObject

fun main(args: Array<String>) {
    val context = Context(File(args[0]))
    val store = StudioStore(context)
    val old = """
        {"v":1,"id":"old","name":"Prairie","bpm":96,"key":2,"updated":1234,"sr":44100,"tracks":[
            {"id":"i","name":"Playback","type":"INSTRU","volume":0.8,"pan":-0.1,"mute":false,"solo":true,
             "clips":[{"id":"a","source":"../_cache/song.pcm","sourceFrames":16,"start":5,"offset":1,"length":12,"ckey":2,"cbpm":96}]},
            {"id":"v","name":"Vocal","type":"VOCAL","volume":0.75,"pan":0.1,"mute":true,"solo":false,
             "clips":[{"id":"b","source":"media/take.pcm","sourceFrames":16,"start":10,"offset":2,"length":10}]}]}
    """.trimIndent()
    File(store.dir("old"), "project.json").writeText(old)
    val play = File(store.cacheDir(), "song.pcm").apply { writeBytes(ByteArray(64) { it.toByte() }) }
    val raw = File(store.mediaDir("old"), "take.pcm").apply { writeBytes(ByteArray(64) { (it + 1).toByte() }) }
    val dry = raw.readBytes()
    val playback = play.readBytes()
    val before = requireNotNull(store.load("old"))
    check(before.name == "Prairie" && before.bpm == 96 && before.key == 2 && before.totalFrames == 20L)
    check(before.tracks.first().clips.first().key == 2 && before.tracks.first().clips.first().bpm == 96)
    check(before.tracks.last().fx == StudioVocalFxSettings())
    check(before.tempoAnchorAt(5) == (96 to 5L))
    val alternative = before.tracks.first().clips.first().copy(start = 16, bpm = 116)
    val multi = before.copy(tracks = before.tracks.map { if (it.id == "i") it.copy(clips = it.clips + alternative) else it })
    check(multi.tempoAnchorAt(18) == (116 to 16L))
    check(multi.tempoAnchorAt(30) == (96 to 0L))

    val fx = StudioVocalFxSettings(
        effects = mapOf(
            StudioFxType.PITCH to StudioFxSetting(true, StudioFxPreset.STRONG, .8f),
            StudioFxType.DELAY to StudioFxSetting(false, StudioFxPreset.GENTLE, .25f)
        ), automaticKey = false, manualKey = 17
    )
    val edited = before.copy(tracks = before.tracks.map { if (it.id == "v") it.copy(fx = fx) else it })
    store.save(edited)
    check(requireNotNull(StudioStore(context).load("old")) == edited)
    val j = JSONObject(File(store.dir("old"), "project.json").readText())
    check(!j.getJSONArray("tracks").getJSONObject(0).has("vocalFx"))
    check(j.getJSONArray("tracks").getJSONObject(1).has("vocalFx"))
    check(store.list().single().name == before.name)
    store.cleanCache()
    check(raw.readBytes().contentEquals(dry) && play.readBytes().contentEquals(playback))
    println("PASS: v20 opens with FX disabled; v21 FX/mixer/clip metadata persists and opens; dry takes/cache untouched")
}
