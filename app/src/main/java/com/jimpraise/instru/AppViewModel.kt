package com.jimpraise.instru

import android.app.Application
import android.content.ComponentName
import android.net.Uri
import android.os.Bundle
import android.os.SystemClock
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.core.content.ContextCompat
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import androidx.media3.common.C
import androidx.media3.common.MediaItem
import androidx.media3.common.MediaMetadata
import androidx.media3.common.PlaybackParameters
import androidx.media3.common.Player
import androidx.media3.session.MediaController
import androidx.media3.session.SessionCommand
import androidx.media3.session.SessionToken
import com.google.common.util.concurrent.ListenableFuture
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlin.math.ln
import kotlin.math.pow
import kotlin.math.roundToInt

class AppViewModel(private val app: Application) : AndroidViewModel(app) {
    private val prefs = Prefs(app)
    private val lib = Library(app)

    // ---- Fiarovana ----
    var hasPin by mutableStateOf(prefs.hasPin())
    var locked by mutableStateOf(true)
    var biometricEnabled by mutableStateOf(prefs.biometricEnabled)
    var lockDelaySec by mutableStateOf(prefs.lockDelaySec)
    var blockScreenshots by mutableStateOf(prefs.blockScreenshots)
    var themeMode by mutableStateOf(prefs.theme)
    var skinId by mutableStateOf(prefs.skin)
    var custom by mutableStateOf(prefs.customColors)

    var skipNextLock = false
    private var backgroundedAt = 0L
    private var failed = 0
    private var lockoutUntil = 0L

    // ---- Bibliotheka ----
    var tracks by mutableStateOf<List<Track>>(emptyList())
    var importing by mutableStateOf(false)
    /** Sokajy handraisana ny audio ampidirina amin'ny picker. */
    var importCategory by mutableStateOf(Cat.COMPLETS)
    var message by mutableStateOf<String?>(null)

    // ---- Analyse automatique (BPM + tonalité + waveform) ----
    /** Id rehetra miandry na mbola mandeha analyse. */
    var analyzing by mutableStateOf<Set<String>>(emptySet())
    var analysisTotal by mutableStateOf(0)
    var analysisDone by mutableStateOf(0)
    private val analysisQueue = ArrayDeque<String>()
    private var analysisCurrent: String? = null
    private var analysisJob: Job? = null

    // ---- Player ----
    var currentId by mutableStateOf<String?>(null)
    var isPlaying by mutableStateOf(false)
    var positionMs by mutableStateOf(0L)
    var durationMs by mutableStateOf(0L)
    var repeatMode by mutableStateOf(Player.REPEAT_MODE_OFF)
    var shuffle by mutableStateOf(false)
    var speed by mutableStateOf(1f)
    var semitones by mutableStateOf(0)
    var loopA by mutableStateOf(-1L)
    var loopB by mutableStateOf(-1L)
    var sleepRemaining by mutableStateOf(0)
    var volume by mutableStateOf(prefs.volume)
    var countdown by mutableStateOf(0)
    var countdownSec by mutableStateOf(prefs.countdownSec)
    var fadeInSec by mutableStateOf(prefs.fadeInSec)
    var fadeOutSec by mutableStateOf(prefs.fadeOutSec)
    var autoPlayComplets by mutableStateOf(prefs.autoPlayComplets)
    var autoPlayConcert by mutableStateOf(prefs.autoPlayConcert)
    var nextTitle by mutableStateOf<String?>(null)

    private var fade = 1f
    private var fadingOut = false
    private var fadeJob: Job? = null
    private var countdownJob: Job? = null
    private var queueCat = Cat.COMPLETS

    private var controller: MediaController? = null
    private var controllerFuture: ListenableFuture<MediaController>? = null
    private var sleepJob: Job? = null

    val currentTrack: Track? get() = tracks.firstOrNull { it.id == currentId }

    private val listener = object : Player.Listener {
        override fun onIsPlayingChanged(isPlaying: Boolean) {
            this@AppViewModel.isPlaying = isPlaying
        }

        override fun onMediaItemTransition(mediaItem: MediaItem?, reason: Int) {
            currentId = mediaItem?.mediaId?.takeIf { it.isNotEmpty() }
            loopA = -1L
            loopB = -1L
            positionMs = 0L
            tracks.firstOrNull { it.id == currentId }?.let {
                if (!it.analyzed || !lib.hasPeaks(it)) enqueueAnalysis(listOf(it.id), front = true)
                if (it.category != queueCat) {
                    queueCat = it.category
                    pushAutoPlay()
                }
            }
        }

        override fun onRepeatModeChanged(repeatMode: Int) {
            this@AppViewModel.repeatMode = repeatMode
        }

        override fun onShuffleModeEnabledChanged(shuffleModeEnabled: Boolean) {
            shuffle = shuffleModeEnabled
        }

        override fun onPlaybackParametersChanged(playbackParameters: PlaybackParameters) {
            speed = playbackParameters.speed
            semitones = (12.0 * ln(playbackParameters.pitch.toDouble()) / ln(2.0)).roundToInt()
        }
    }

    init {
        tracks = lib.load()
        connect()
        // analyse ny playback rehetra efa misy (40 taloha) izay tsy mbola nohadihadiana
        viewModelScope.launch {
            val need = withContext(Dispatchers.IO) {
                tracks.filter { !it.analyzed || !lib.hasPeaks(it) }.map { it.id }
            }
            enqueueAnalysis(need, front = false)
        }
        viewModelScope.launch {
            while (true) {
                delay(250)
                tick()
            }
        }
    }

    private fun connect() {
        val token = SessionToken(app, ComponentName(app, PlaybackService::class.java))
        val future = MediaController.Builder(app, token).buildAsync()
        controllerFuture = future
        future.addListener({
            try {
                val c = future.get()
                controller = c
                c.addListener(listener)
                isPlaying = c.isPlaying
                currentId = c.currentMediaItem?.mediaId?.takeIf { it.isNotEmpty() }
                repeatMode = c.repeatMode
                shuffle = c.shuffleModeEnabled
                speed = c.playbackParameters.speed
                semitones = (12.0 * ln(c.playbackParameters.pitch.toDouble()) / ln(2.0)).roundToInt()
                applyVolume()
                pushAutoPlay()
            } catch (e: Exception) {
                message = "Lecteur indisponible"
            }
        }, ContextCompat.getMainExecutor(app))
    }

    private fun tick() {
        val c = controller ?: return
        positionMs = c.currentPosition
        val d = c.duration
        durationMs = if (d > 0) d else (currentTrack?.durationMs ?: 0L)
        val ni = c.nextMediaItemIndex
        nextTitle = if (ni != C.INDEX_UNSET && ni < c.mediaItemCount) {
            c.getMediaItemAt(ni).mediaMetadata.title?.toString()
        } else null
        if (loopA >= 0 && loopB > loopA && c.isPlaying && positionMs >= loopB) {
            c.seekTo(loopA)
        }
    }

    // ================= Fiarovana =================

    fun onBackgrounded() {
        backgroundedAt = SystemClock.elapsedRealtime()
    }

    fun onForegrounded() {
        if (skipNextLock) {
            skipNextLock = false
            return
        }
        val away = SystemClock.elapsedRealtime() - backgroundedAt
        if (hasPin && !locked && away >= lockDelaySec * 1000L) locked = true
    }

    fun lockNow() {
        if (hasPin) locked = true
    }

    fun createPin(pin: String) {
        prefs.setPin(pin)
        hasPin = true
        locked = false
    }

    /** Miverina null raha tafita, raha tsy izany dia hafatra diso. */
    fun tryUnlock(pin: String): String? {
        val now = SystemClock.elapsedRealtime()
        if (now < lockoutUntil) {
            return "Miandrasa ${((lockoutUntil - now) / 1000) + 1} segondra"
        }
        return if (prefs.checkPin(pin)) {
            failed = 0
            locked = false
            null
        } else {
            failed++
            if (failed >= 5) {
                failed = 0
                lockoutUntil = now + 30_000
                "Diso indrindra. Miandrasa 30 segondra."
            } else {
                "PIN diso (${5 - failed} fanandramana sisa)"
            }
        }
    }

    fun unlockWithBiometric() {
        failed = 0
        locked = false
    }

    fun changePin(old: String, new: String): Boolean {
        if (!prefs.checkPin(old)) return false
        prefs.setPin(new)
        return true
    }

    fun updateBiometric(v: Boolean) {
        biometricEnabled = v
        prefs.biometricEnabled = v
    }

    fun updateLockDelay(sec: Int) {
        lockDelaySec = sec
        prefs.lockDelaySec = sec
    }

    fun updateTheme(mode: Int) {
        themeMode = mode
        prefs.theme = mode
    }

    /** Thème visuel: voatahiry ho azy, miova avy hatrany ny application manontolo. */
    fun updateSkin(id: Int) {
        skinId = id
        prefs.skin = id
    }

    fun updateCustom(index: Int, argb: Int) {
        val list = custom.toMutableList()
        list[index] = argb
        custom = list
        prefs.customColors = list
    }

    fun resetCustom() {
        custom = Skins.customDefaults
        prefs.customColors = Skins.customDefaults
    }

    fun updateBlockScreenshots(v: Boolean) {
        blockScreenshots = v
        prefs.blockScreenshots = v
    }

    // ================= Bibliotheka =================

    fun importUris(uris: List<Uri>) {
        viewModelScope.launch {
            importing = true
            val cat = importCategory
            val added = withContext(Dispatchers.IO) { uris.mapNotNull { lib.importUri(it, cat) } }
            tracks = tracks + added
            persist()
            importing = false
            enqueueAnalysis(added.map { it.id }, front = true)
            message = if (added.size == uris.size) "${added.size} audio nampidirina"
            else "${added.size}/${uris.size} nampidirina (MP3 sy WAV ihany)"
        }
    }

    /** Copie (tsy afindra) ny playbacks voafantina any amin'ny Playbacks concert, tsy misy doublon. */
    fun copyToConcert(ids: Set<String>) {
        if (importing || ids.isEmpty()) return
        importing = true
        viewModelScope.launch {
            val concert = tracks.filter { it.category == Cat.CONCERT }
            val sources = tracks.filter { it.category == Cat.COMPLETS && it.id in ids }
            fun isDup(t: Track) = concert.any {
                it.sourceId == t.id ||
                    (it.title.equals(t.title, true) && it.ext == t.ext && it.durationMs == t.durationMs)
            }
            val toCopy = sources.filter { !isDup(it) }
            val added = withContext(Dispatchers.IO) { toCopy.mapNotNull { lib.copyAs(it, Cat.CONCERT) } }
            tracks = tracks + added
            persist()
            importing = false
            val dup = sources.size - toCopy.size
            message = when {
                added.isEmpty() && dup > 0 -> "Efa ao amin'ny Playbacks concert rehetra ($dup doublon)"
                dup > 0 -> "${added.size} nakopia · $dup efa ao (doublon tsy nampidirina)"
                else -> "${added.size} nakopia tany amin'ny Playbacks concert"
            }
        }
    }

    private fun persist() {
        val snapshot = tracks
        viewModelScope.launch(Dispatchers.IO) { lib.save(snapshot) }
    }

    fun toggleFavorite(t: Track) {
        tracks = tracks.map { if (it.id == t.id) it.copy(favorite = !it.favorite) else it }
        persist()
    }

    fun rename(t: Track, title: String) {
        val clean = title.trim()
        if (clean.isEmpty()) return
        tracks = tracks.map { if (it.id == t.id) it.copy(title = clean) else it }
        persist()
    }

    fun delete(t: Track) {
        controller?.let { c ->
            for (i in c.mediaItemCount - 1 downTo 0) {
                if (c.getMediaItemAt(i).mediaId == t.id) c.removeMediaItem(i)
            }
            if (c.mediaItemCount == 0) currentId = null
        }
        tracks = tracks.filter { it.id != t.id }
        persist()
        viewModelScope.launch(Dispatchers.IO) { lib.delete(t) }
    }

    fun deleteAll() {
        controller?.clearMediaItems()
        currentId = null
        tracks = emptyList()
        persist()
        viewModelScope.launch(Dispatchers.IO) { lib.deleteAll() }
    }

    fun storageBytes(): Long = lib.totalSize()

    // ================= Player =================

    private fun pitchFor(semi: Int): Float = 2.0.pow(semi / 12.0).toFloat()

    private fun loadQueue(list: List<Track>, index: Int): Boolean {
        val c = controller ?: run {
            message = "Lecteur tsy vonona"
            return false
        }
        val items = list.map { t ->
            MediaItem.Builder()
                .setMediaId(t.id)
                .setUri(Uri.fromFile(lib.fileOf(t)))
                .setMediaMetadata(
                    MediaMetadata.Builder()
                        .setTitle(t.title)
                        .setArtist("Jim Praise Instru")
                        .build()
                )
                .build()
        }
        cancelCountdown()
        fadeJob?.cancel()
        fadingOut = false
        fade = 1f
        applyVolume()
        c.pause()
        queueCat = list.getOrNull(index)?.category ?: Cat.COMPLETS
        pushAutoPlay()
        c.setMediaItems(items, index, 0L)
        c.prepare()
        return true
    }

    fun play(list: List<Track>, index: Int) {
        if (loadQueue(list, index)) startSmooth()
    }

    /** Mode Concert: manomana ny lisitry ny concert nefa tsy mandeha (raha tsy concert no mandeha). */
    fun prepareConcert(list: List<Track>) {
        if (list.isEmpty()) return
        if (currentTrack?.category == Cat.CONCERT && (controller?.mediaItemCount ?: 0) > 0) return
        loadQueue(list, 0)
    }

    private fun applyVolume() {
        controller?.volume = (volume * fade).coerceIn(0f, 1f)
    }

    fun changeVolume(v: Float) {
        volume = v.coerceIn(0f, 1f)
        prefs.volume = volume
        applyVolume()
    }

    private fun pushAutoPlay() {
        val c = controller ?: return
        val auto = if (queueCat == Cat.CONCERT) autoPlayConcert else autoPlayComplets
        c.sendCustomCommand(
            SessionCommand(CMD_PAUSE_AT_END, Bundle.EMPTY),
            Bundle().apply { putBoolean(ARG_PAUSE, !auto) }
        )
    }

    private fun ramp(from: Float, to: Float, sec: Int, then: (() -> Unit)? = null) {
        fadeJob?.cancel()
        fadeJob = viewModelScope.launch {
            val total = sec * 1000L
            val start = SystemClock.elapsedRealtime()
            while (true) {
                val e = SystemClock.elapsedRealtime() - start
                if (e >= total) break
                fade = from + (to - from) * (e.toFloat() / total)
                applyVolume()
                delay(40)
            }
            fade = to
            applyVolume()
            then?.invoke()
        }
    }

    private fun beginPlay() {
        val c = controller ?: return
        fadingOut = false
        fadeJob?.cancel()
        if (fadeInSec > 0) {
            fade = 0f
            applyVolume()
            c.play()
            ramp(0f, 1f, fadeInSec)
        } else {
            fade = 1f
            applyVolume()
            c.play()
        }
    }

    private fun startSmooth() {
        val c = controller ?: return
        cancelCountdown()
        val atStart = c.currentPosition < 500 ||
            (c.duration > 0 && c.currentPosition >= c.duration - 500) // arrêt auto: hira manaraka no hanomboka
        if (countdownSec > 0 && atStart) {
            countdownJob = viewModelScope.launch {
                for (i in countdownSec downTo 1) {
                    countdown = i
                    delay(1000)
                }
                countdown = 0
                beginPlay()
            }
        } else {
            beginPlay()
        }
    }

    fun cancelCountdown() {
        countdownJob?.cancel()
        countdownJob = null
        countdown = 0
    }

    private fun pauseNow() {
        fadeJob?.cancel()
        fadingOut = false
        controller?.pause()
        fade = 1f
        applyVolume()
    }

    fun togglePlay() {
        val c = controller ?: return
        if (countdown > 0) {
            cancelCountdown()
            return
        }
        if (c.isPlaying) {
            if (fadingOut || fadeOutSec <= 0) {
                pauseNow() // tsindry faharoa = arrêt immédiat
            } else {
                fadingOut = true
                ramp(fade, 0f, fadeOutSec) { pauseNow() }
            }
        } else {
            startSmooth()
        }
    }

    /** Arrêt immédiat: mijanona ary miverina amin'ny fiandohan'ny hira. */
    fun stop() {
        cancelCountdown()
        pauseNow()
        controller?.seekTo(0L)
        positionMs = 0L
    }

    fun updateCountdown(sec: Int) {
        countdownSec = sec
        prefs.countdownSec = sec
    }

    fun updateFadeIn(sec: Int) {
        fadeInSec = sec
        prefs.fadeInSec = sec
    }

    fun updateFadeOut(sec: Int) {
        fadeOutSec = sec
        prefs.fadeOutSec = sec
    }

    fun updateAutoPlay(category: Int, v: Boolean) {
        if (category == Cat.CONCERT) {
            autoPlayConcert = v
            prefs.autoPlayConcert = v
        } else {
            autoPlayComplets = v
            prefs.autoPlayComplets = v
        }
        pushAutoPlay()
    }

    /** Fanitsiana tanana: ny valeur novaina dia voamarika "manuel" ka tsy soloin'ny analyse auto. */
    fun updateTrackInfo(t: Track, key: Int, bpm: Int) {
        tracks = tracks.map {
            if (it.id == t.id) it.copy(
                key = key,
                bpm = bpm,
                keyManual = it.keyManual || key != it.key,
                bpmManual = it.bpmManual || bpm != it.bpm
            ) else it
        }
        persist()
    }

    /** Averina ny analyse (manala ny marika manuel) raha diso ny valiny na tsy nahomby. */
    fun reanalyze(t: Track) {
        tracks = tracks.map { if (it.id == t.id) it.copy(keyManual = false, bpmManual = false, analyzed = false) else it }
        persist()
        enqueueAnalysis(listOf(t.id), front = true)
    }

    fun readPeaks(t: Track): ByteArray? = lib.readPeaks(t)

    private fun refreshAnalyzing() {
        analyzing = analysisQueue.toSet() + listOfNotNull(analysisCurrent)
    }

    private fun enqueueAnalysis(ids: List<String>, front: Boolean) {
        val fresh = ids.filter { it != analysisCurrent && it !in analysisQueue }
        if (fresh.isEmpty()) return
        if (analysisQueue.isEmpty() && analysisCurrent == null) {
            analysisTotal = 0
            analysisDone = 0
        }
        analysisTotal += fresh.size
        if (front) fresh.reversed().forEach { analysisQueue.addFirst(it) } else fresh.forEach { analysisQueue.addLast(it) }
        refreshAnalyzing()
        if (analysisJob?.isActive == true) return
        analysisJob = viewModelScope.launch {
            while (analysisQueue.isNotEmpty()) {
                val id = analysisQueue.removeFirst()
                analysisCurrent = id
                refreshAnalyzing()
                val track = tracks.firstOrNull { it.id == id }
                if (track != null) {
                    val res = withContext(Dispatchers.Default) {
                        try { AudioAnalyzer.analyze(lib.fileOf(track)) } catch (e: Throwable) { null }
                    }
                    if (res != null) withContext(Dispatchers.IO) { lib.savePeaks(id, res.peaks) }
                    tracks = tracks.map {
                        if (it.id != id) it else it.copy(
                            key = if (it.keyManual || res == null) it.key else res.key,
                            bpm = if (it.bpmManual || res == null) it.bpm else res.bpm,
                            analyzed = true
                        )
                    }
                    persist()
                }
                analysisDone++
                analysisCurrent = null
                refreshAnalyzing()
            }
        }
    }

    fun next() {
        controller?.seekToNext()
    }

    fun prev() {
        controller?.seekToPrevious()
    }

    fun seekTo(ms: Long) {
        controller?.seekTo(ms)
        positionMs = ms
    }

    fun toggleShuffle() {
        controller?.let { it.shuffleModeEnabled = !it.shuffleModeEnabled }
    }

    fun cycleRepeat() {
        val c = controller ?: return
        c.repeatMode = when (c.repeatMode) {
            Player.REPEAT_MODE_OFF -> Player.REPEAT_MODE_ALL
            Player.REPEAT_MODE_ALL -> Player.REPEAT_MODE_ONE
            else -> Player.REPEAT_MODE_OFF
        }
    }

    fun changeSpeed(s: Float) {
        val v = (s * 20f).roundToInt() / 20f
        speed = v
        controller?.setPlaybackParameters(PlaybackParameters(v, pitchFor(semitones)))
    }

    fun changeSemitones(n: Int) {
        val v = n.coerceIn(-12, 12)
        semitones = v
        controller?.setPlaybackParameters(PlaybackParameters(speed, pitchFor(v)))
    }

    fun markA() {
        loopA = positionMs
        if (loopB <= loopA) loopB = -1L
    }

    fun markB() {
        if (loopA >= 0 && positionMs > loopA) {
            loopB = positionMs
        } else {
            message = "Alaharo aloha ny point A"
        }
    }

    fun clearLoop() {
        loopA = -1L
        loopB = -1L
    }

    fun setSleep(minutes: Int) {
        sleepJob?.cancel()
        if (minutes <= 0) {
            sleepRemaining = 0
            return
        }
        sleepRemaining = minutes * 60
        sleepJob = viewModelScope.launch {
            while (sleepRemaining > 0) {
                delay(1000)
                sleepRemaining--
            }
            controller?.pause()
            message = "Minuteur vita: namaha ny lecture"
        }
    }

    override fun onCleared() {
        controller?.removeListener(listener)
        controllerFuture?.let { MediaController.releaseFuture(it) }
        super.onCleared()
    }
}
