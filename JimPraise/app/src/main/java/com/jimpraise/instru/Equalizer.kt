package com.jimpraise.instru

import android.content.Context
import android.media.audiofx.BassBoost
import android.media.audiofx.Equalizer
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import kotlin.math.abs
import kotlin.math.ln
import kotlin.math.roundToInt

/** Réglage égaliseur (tehirizina ao amin'ny Prefs). Gains amin'ny millibel (mB), 100 mB = 1 dB. */
data class EqSettings(
    val enabled: Boolean,
    val preset: String,
    val bands: List<Int>,   // 10 bandes virtuelles
    val tone: List<Int>,    // bass, medium, treble
    val bassBoost: Int      // 0..1000
)

object EqPresets {
    val names = listOf("Normal", "Gospel", "Live", "Vocal", "Bass Boost", "Personnalisé")
    // 31, 62, 125, 250, 500, 1k, 2k, 4k, 8k, 16k  (dB)
    private val db = mapOf(
        "Normal" to listOf(0, 0, 0, 0, 0, 0, 0, 0, 0, 0),
        "Gospel" to listOf(2, 3, 2, 1, 0, 1, 2, 3, 2, 1),
        "Live" to listOf(3, 2, 1, 0, 0, 1, 2, 3, 3, 2),
        "Vocal" to listOf(-2, -2, -1, 0, 2, 4, 4, 2, 0, -1),
        "Bass Boost" to listOf(6, 5, 4, 2, 0, 0, 0, 0, 0, 0)
    )
    fun bands(name: String): List<Int>? = db[name]?.map { it * 100 }
}

object JimEq {
    val FREQS = intArrayOf(31, 62, 125, 250, 500, 1000, 2000, 4000, 8000, 16000)
    const val MAX_POS = 600   // +6 dB: sorohy ny saturation audio
    const val MIN_NEG = -1200 // -12 dB
    const val MAX_BASS = 800  // BassBoost max 80 %

    private var eq: Equalizer? = null
    private var bass: BassBoost? = null
    private var session = 0

    /** Fampahafantarana ho an'ny UI (vakina avy amin'ny effet tena misy). */
    var status by mutableStateOf("")
        private set

    fun load(ctx: Context): EqSettings {
        val p = Prefs(ctx)
        return EqSettings(p.eqEnabled, p.eqPreset, p.eqBands, p.eqTone, p.eqBass)
    }

    fun save(ctx: Context, s: EqSettings) {
        val p = Prefs(ctx)
        p.eqEnabled = s.enabled; p.eqPreset = s.preset; p.eqBands = s.bands; p.eqTone = s.tone; p.eqBass = s.bassBoost
        apply(ctx)
    }

    @Synchronized
    fun attach(ctx: Context, sessionId: Int) {
        release()
        session = sessionId
        if (sessionId == 0) return
        try { eq = Equalizer(0, sessionId) } catch (e: Throwable) { eq = null }
        try { bass = BassBoost(0, sessionId) } catch (e: Throwable) { bass = null }
        apply(ctx)
    }

    @Synchronized
    fun release() {
        try { eq?.release() } catch (_: Throwable) {}
        try { bass?.release() } catch (_: Throwable) {}
        eq = null; bass = null; session = 0
        status = tr("Tsy mbola mandeha ny playback", "Lecture non démarrée", "Playback not started")
    }

    private fun groupOf(i: Int) = when { i <= 3 -> 0; i <= 6 -> 1; else -> 2 }

    /** Courbe finale 10 bandes (mB) = bandes + tone, voafaritra. */
    fun curve(s: EqSettings): List<Int> =
        s.bands.mapIndexed { i, g -> (g + s.tone[groupOf(i)]).coerceIn(MIN_NEG, MAX_POS) }

    private fun gainAt(curve: List<Int>, hz: Double): Int {
        val x = ln(hz)
        val xs = FREQS.map { ln(it.toDouble()) }
        if (x <= xs.first()) return curve.first()
        if (x >= xs.last()) return curve.last()
        for (i in 0 until xs.size - 1) {
            if (x in xs[i]..xs[i + 1]) {
                val t = (x - xs[i]) / (xs[i + 1] - xs[i])
                return (curve[i] + t * (curve[i + 1] - curve[i])).roundToInt()
            }
        }
        return 0
    }

    @Synchronized
    fun apply(ctx: Context) {
        val s = load(ctx)
        val e = eq
        if (e == null && bass == null) {
            status = if (session == 0) tr("Tsy mbola mandeha ny playback: tehirizina ny réglage, ampiharina rehefa mihaino", "Lecture non démarrée : réglage enregistré, appliqué à la prochaine lecture", "Playback not started: setting saved, applied on next playback") else tr("Tsy tohanan'ity appareil ity ny égaliseur", "Égaliseur non pris en charge par cet appareil", "Equalizer not supported on this device")
            return
        }
        try {
            e?.let { q ->
                val range = q.bandLevelRange
                val lo = range[0].toInt(); val hi = range[1].toInt()
                val c = curve(s)
                for (b in 0 until q.numberOfBands) {
                    val hz = q.getCenterFreq(b.toShort()) / 1000.0
                    val g = gainAt(c, hz).coerceIn(lo, minOf(hi, MAX_POS))
                    q.setBandLevel(b.toShort(), g.toShort())
                }
                q.enabled = s.enabled
            }
            bass?.let { b ->
                if (b.strengthSupported) b.setStrength(s.bassBoost.coerceIn(0, MAX_BASS).toShort())
                b.enabled = s.enabled && s.bassBoost > 0
            }
            status = readBack()
        } catch (t: Throwable) {
            status = tr("Erreur égaliseur: ", "Erreur égaliseur : ", "Equalizer error: ") + (t.message ?: "")
        }
    }

    /** Mamaky ny soatra avy amin'ny effet mihitsy mba hamarinana fa tena mihetsika. */
    private fun readBack(): String {
        val e = eq ?: return ""
        val on = e.enabled
        val lv = (0 until e.numberOfBands).joinToString(" ") { b ->
            "%.0f".format(e.getBandLevel(b.toShort()) / 100.0)
        }
        return (if (on) "ON" else "OFF") + " · ${e.numberOfBands} " + tr("bandes hardware", "bandes matérielles", "hardware bands") + " · dB: $lv"
    }
}

private fun freqLabel(hz: Int) = if (hz >= 1000) "${hz / 1000}k" else "$hz"

@Composable
fun EqualizerScreen(vm: AppViewModel) {
    val ctx = LocalContext.current
    var s by remember { mutableStateOf(JimEq.load(ctx)) }
    fun update(n: EqSettings) { s = n; JimEq.save(ctx, n) }
    fun custom(n: EqSettings) = update(n.copy(preset = "Personnalisé"))

    Column(
        Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        JimCard(Modifier.fillMaxWidth()) {
            Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        tr("Égaliseur audio", "Égaliseur audio", "Audio equalizer"),
                        style = MaterialTheme.typography.titleMedium, modifier = Modifier.weight(1f)
                    )
                    Switch(checked = s.enabled, onCheckedChange = { update(s.copy(enabled = it)) })
                }
                Text(
                    JimEq.status,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }

        JimCard(Modifier.fillMaxWidth()) {
            Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("Presets", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.primary)
                EqPresets.names.chunked(3).forEach { row ->
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        row.forEach { name ->
                            val sel = name == s.preset
                            val m = Modifier.weight(1f)
                            if (sel) JimButton(onClick = {}, modifier = m) { Text(name, maxLines = 1) }
                            else JimOutlinedButton(onClick = {
                                val b = EqPresets.bands(name)
                                if (b != null) update(s.copy(preset = name, bands = b, tone = listOf(0, 0, 0), bassBoost = if (name == "Bass Boost") 600 else 0))
                                else update(s.copy(preset = name))
                            }, modifier = m) { Text(name, maxLines = 1) }
                        }
                    }
                }
            }
        }

        JimCard(Modifier.fillMaxWidth()) {
            Column(Modifier.padding(16.dp)) {
                Text("Bass · Medium · Treble", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.primary)
                listOf("Bass", "Medium", "Treble").forEachIndexed { i, label ->
                    GainRow(label, s.tone[i]) { v -> custom(s.copy(tone = s.tone.toMutableList().also { it[i] = v })) }
                }
                Text("Bass boost", Modifier.padding(top = 8.dp), style = MaterialTheme.typography.bodyMedium)
                Slider(
                    value = s.bassBoost / JimEq.MAX_BASS.toFloat(),
                    onValueChange = { custom(s.copy(bassBoost = (it * JimEq.MAX_BASS).roundToInt())) }
                )
            }
        }

        JimCard(Modifier.fillMaxWidth()) {
            Column(Modifier.padding(16.dp)) {
                Text(
                    tr("Égaliseur 10 bandes", "Égaliseur 10 bandes", "10-band equalizer"),
                    style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.primary
                )
                Text(
                    tr(
                        "Ny bandes hardware dia tsy mitovy amin'ny appareil rehetra; ampifanarahana ho azy ny 10 bandes ireto.",
                        "Le nombre de bandes matérielles varie selon l'appareil ; les 10 bandes sont adaptées automatiquement.",
                        "Hardware band count varies by device; the 10 bands are mapped automatically."
                    ),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                JimEq.FREQS.forEachIndexed { i, hz ->
                    GainRow(freqLabel(hz) + " Hz", s.bands[i]) { v -> custom(s.copy(bands = s.bands.toMutableList().also { it[i] = v })) }
                }
            }
        }

        JimButton(
            onClick = { update(EqSettings(s.enabled, "Normal", List(10) { 0 }, listOf(0, 0, 0), 0)) },
            modifier = Modifier.fillMaxWidth()
        ) { Text("Reset") }
        androidx.compose.foundation.layout.Spacer(Modifier.padding(40.dp))
    }
}

@Composable
private fun GainRow(label: String, mB: Int, onChange: (Int) -> Unit) {
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        Text(label, Modifier.width(76.dp), style = MaterialTheme.typography.bodySmall)
        Slider(
            value = mB.toFloat(),
            onValueChange = { onChange((it / 100f).roundToInt() * 100) },
            valueRange = JimEq.MIN_NEG.toFloat()..JimEq.MAX_POS.toFloat(),
            modifier = Modifier.weight(1f).widthIn(min = 120.dp)
        )
        Text(
            (if (mB > 0) "+" else "") + (mB / 100) + " dB",
            Modifier.width(56.dp), style = MaterialTheme.typography.bodySmall
        )
    }
}
