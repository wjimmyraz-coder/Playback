package com.jimpraise.instru

import android.annotation.SuppressLint
import android.content.Context
import android.media.AudioDeviceInfo
import android.media.AudioFormat
import android.media.AudioManager
import android.media.AudioRecord
import android.media.MediaRecorder
import android.media.ToneGenerator
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import java.io.File
import java.io.FileOutputStream
import kotlin.math.abs
import kotlin.math.roundToInt
import kotlinx.coroutines.delay

/** Dedicated studio input. Never reads the app's main REC/Dictaphone state. */
class StudioRecorder(context: Context) {
    private val manager = context.applicationContext.getSystemService(AudioManager::class.java)
    var recording by mutableStateOf(false)
        private set
    var level by mutableStateOf(0f)
        private set
    var frames by mutableStateOf(0L)
        private set
    var inputName by mutableStateOf<String?>(null)
        private set
    var failure by mutableStateOf<String?>(null)
        private set

    @Volatile private var capture = false
    private var input: AudioRecord? = null
    private var worker: Thread? = null

    @SuppressLint("MissingPermission")
    private fun open(rate: Int): AudioRecord? {
        val n = AudioRecord.getMinBufferSize(rate, AudioFormat.CHANNEL_IN_MONO, AudioFormat.ENCODING_PCM_16BIT)
        if (n <= 0) return null
        return try {
            val r = AudioRecord.Builder().setAudioSource(MediaRecorder.AudioSource.MIC)
                .setAudioFormat(AudioFormat.Builder().setEncoding(AudioFormat.ENCODING_PCM_16BIT)
                    .setSampleRate(rate).setChannelMask(AudioFormat.CHANNEL_IN_MONO).build())
                .setBufferSizeInBytes(maxOf(n * 2, 8192)).build()
            if (r.state != AudioRecord.STATE_INITIALIZED) {
                r.release()
                null
            } else r
        } catch (_: Exception) { null }
    }

    @SuppressLint("MissingPermission")
    @Synchronized fun start(dst: File): Boolean {
        if (worker?.isAlive == true || dst.exists()) return false
        failure = null
        frames = 0L
        level = 0f
        inputName = null
        val usb = manager?.getDevices(AudioManager.GET_DEVICES_INPUTS)?.firstOrNull {
            it.type == AudioDeviceInfo.TYPE_USB_DEVICE ||
                it.type == AudioDeviceInfo.TYPE_USB_HEADSET ||
                it.type == AudioDeviceInfo.TYPE_USB_ACCESSORY
        }
        val rates = if (usb != null) intArrayOf(48000, 44100) else intArrayOf(44100, 48000)
        var selected: AudioRecord? = null
        for (rate in rates) {
            val candidate = open(rate) ?: continue
            try {
                if (usb != null) candidate.setPreferredDevice(usb)
                candidate.startRecording()
                if (candidate.recordingState == AudioRecord.RECORDSTATE_RECORDING) {
                    selected = candidate
                    break
                }
            } catch (_: Exception) {}
            candidate.release()
        }
        val r = selected ?: run { failure = "audio-input"; return false }
        input = r
        capture = true
        recording = true
        worker = Thread({
            var total = 0L
            var previous = 0
            var havePrevious = false
            var phase = 0
            var created = false
            try {
                created = dst.createNewFile()
                check(created)
                FileOutputStream(dst).buffered().use { out ->
                    val samples = ShortArray(1024)
                    val stereo = ByteArray(samples.size * 4 + 8)
                    val rate = r.sampleRate
                    var checkedRoute = false
                    while (capture) {
                        val n = r.read(samples, 0, samples.size, AudioRecord.READ_BLOCKING)
                        if (n < 0) {
                            if (capture) failure = "audio-read"
                            break
                        }
                        if (n == 0) continue
                        if (!checkedRoute) {
                            inputName = r.routedDevice?.productName?.toString()
                            checkedRoute = true
                        }
                        var bytes = 0
                        var peak = 0
                        for (i in 0 until n) {
                            val current = samples[i].toInt()
                            peak = maxOf(peak, abs(current))
                            if (!havePrevious) {
                                previous = current
                                havePrevious = true
                            }
                            phase += STUDIO_SR
                            if (phase >= rate) {
                                phase -= rate
                                val value = if (rate == STUDIO_SR) current else
                                    (current + (previous - current) * (phase.toFloat() / STUDIO_SR)).roundToInt()
                                val lo = value.toByte()
                                val hi = (value shr 8).toByte()
                                stereo[bytes++] = lo
                                stereo[bytes++] = hi
                                stereo[bytes++] = lo
                                stereo[bytes++] = hi
                            }
                            previous = current
                        }
                        out.write(stereo, 0, bytes)
                        total += bytes / 4
                        frames = total
                        level = peak / 32768f
                    }
                }
            } catch (_: Exception) {
                failure = "audio-write"
            } finally {
                capture = false
                try { r.stop() } catch (_: Exception) {}
                try { r.release() } catch (_: Exception) {}
                if (created && total == 0L) dst.delete()
                frames = total
                level = 0f
                recording = false
            }
        }, "MiniStudioCapture").apply { start() }
        return true
    }

    /** Stops input, then waits for the PCM stream to close. Call from a worker thread. */
    @Synchronized fun stop(): Long {
        capture = false
        if (worker?.isAlive == true) {
            try { input?.stop() } catch (_: Exception) {}
            try { worker?.join(2500) } catch (_: InterruptedException) { Thread.currentThread().interrupt() }
        }
        if (worker?.isAlive == true) return 0L
        input = null
        worker = null
        return frames
    }

    /** Compose disposal must not hold the main thread waiting for the recorder. */
    fun release() {
        capture = false
        if (worker?.isAlive == true) Thread({ stop() }, "MiniStudioCaptureClose").start()
    }
}

object StudioCountIn {
    suspend fun run(bpm: Int, onBeat: (Int) -> Unit) {
        val beatMs = 60_000L / bpm.takeIf { it in 30..300 }.let { it ?: 120 }
        val tone = try { ToneGenerator(AudioManager.STREAM_MUSIC, 35) } catch (_: Exception) { null }
        try {
            for (n in 4 downTo 1) {
                onBeat(n)
                tone?.startTone(if (n == 4) ToneGenerator.TONE_PROP_ACK else ToneGenerator.TONE_PROP_BEEP, 55)
                delay(beatMs)
            }
        } finally {
            tone?.release()
            onBeat(0)
        }
    }
}
