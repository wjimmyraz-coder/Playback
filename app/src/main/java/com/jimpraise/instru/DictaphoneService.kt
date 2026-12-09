package com.jimpraise.instru

import android.Manifest
import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.content.pm.ServiceInfo
import android.media.AudioFormat
import android.media.AudioRecord
import android.media.MediaRecorder
import android.os.Build
import android.os.Handler
import android.os.IBinder
import android.os.Looper
import android.os.PowerManager
import android.os.SystemClock
import androidx.core.app.NotificationCompat
import androidx.core.app.ServiceCompat
import androidx.core.content.ContextCompat
import java.io.File
import java.io.RandomAccessFile
import java.nio.ByteBuffer
import java.nio.ByteOrder
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.sqrt

/**
 * Service foreground (type microphone) an'ny Dictaphone: mitohy ny enregistrement na maty aza ny écran.
 * Tsy miankina amin'ny BibleAudioService sy PlaybackService (notification id sy channel hafa, tsy mangataka audio focus
 * mba tsy hanapaka ny playback raha mihira miaraka amin'ny playback ny mpampiasa).
 * Soratana ao amin'ny "<anarana>.<ext>.part" ny rakitra, ary averina anarana rehefa tapitra (tsy misy rakitra tapaka lasa lisitra).
 */
class DictaphoneService : Service() {

    companion object {
        const val ACTION_START = "jim.dicta.START"
        const val ACTION_PAUSE = "jim.dicta.PAUSE"
        const val ACTION_RESUME = "jim.dicta.RESUME"
        const val ACTION_STOP = "jim.dicta.STOP"
        private const val CHANNEL = "jim_dictaphone"
        private const val NOTIF_ID = 4711
        private const val MAX_LEVELS = 72

        fun hasMicPermission(ctx: Context) =
            ContextCompat.checkSelfPermission(ctx, Manifest.permission.RECORD_AUDIO) == PackageManager.PERMISSION_GRANTED

        /** Antsoina avy amin'ny UI (app eo alohan'ny sary) rehefa azo ny alalana microphone. */
        fun start(ctx: Context) {
            // Tsy atomboka ny service foreground-microphone raha tsy nahazo alalana (Android 14 mandà izany)
            if (!hasMicPermission(ctx)) { DictaState.message = Dicta.micNeeded; return }
            ContextCompat.startForegroundService(ctx, Intent(ctx, DictaphoneService::class.java).setAction(ACTION_START))
        }

        fun send(ctx: Context, action: String) {
            try { ctx.startService(Intent(ctx, DictaphoneService::class.java).setAction(action)) } catch (_: Exception) {}
        }
    }

    private val main = Handler(Looper.getMainLooper())

    private var recorder: MediaRecorder? = null
    private var audioRecord: AudioRecord? = null
    private var wavThread: Thread? = null
    @Volatile private var wavRun = false
    @Volatile private var wavPaused = false
    @Volatile private var wavPeak = 0f
    @Volatile private var wavBytes = 0L
    private var raf: RandomAccessFile? = null
    private var wavRate = 44100

    private var part: File? = null
    private var finalFile: File? = null
    private var isWav = false
    private var accumulatedMs = 0L
    private var segmentStart = 0L
    private var wakeLock: PowerManager.WakeLock? = null
    private val ring = ArrayDeque<Float>()

    private val ticker = object : Runnable {
        override fun run() {
            if (DictaState.status == RecStatus.RECORDING) {
                DictaState.elapsedMs = accumulatedMs + (SystemClock.elapsedRealtime() - segmentStart)
                val raw = if (isWav) wavPeak else try { (recorder?.maxAmplitude ?: 0) / 32767f } catch (_: Exception) { 0f }
                pushLevel(sqrt(raw.coerceIn(0f, 1f)))
                main.postDelayed(this, 80L)
            }
        }
    }

    private fun pushLevel(v: Float) {
        ring.addLast(v)
        while (ring.size > MAX_LEVELS) ring.removeFirst()
        DictaState.levels = ring.toFloatArray()
    }

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        when (intent?.action) {
            ACTION_START -> startRecording()
            ACTION_PAUSE -> pauseRecording()
            ACTION_RESUME -> resumeRecording()
            ACTION_STOP -> stopRecording(true)
            else -> if (DictaState.status == RecStatus.IDLE) stopSelf()
        }
        return START_NOT_STICKY
    }

    override fun onDestroy() {
        // Raha simbaina ny service mandritra ny fandraisana: mitahiry ny misy fa tsy very
        if (DictaState.status != RecStatus.IDLE) stopRecording(false)
        main.removeCallbacksAndMessages(null)
        releaseWakeLock()
        super.onDestroy()
    }

    // ------------------------------------------------------------------ notification

    private fun ensureChannel() {
        val nm = getSystemService(NotificationManager::class.java)
        if (nm.getNotificationChannel(CHANNEL) == null) {
            nm.createNotificationChannel(
                NotificationChannel(CHANNEL, Dicta.notifChannel, NotificationManager.IMPORTANCE_LOW).apply { setShowBadge(false) }
            )
        }
    }

    private fun actionIntent(action: String, req: Int): PendingIntent =
        PendingIntent.getService(
            this, req, Intent(this, DictaphoneService::class.java).setAction(action),
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
        )

    private fun buildNotification(): Notification {
        ensureChannel()
        val open = PendingIntent.getActivity(
            this, 0, Intent(this, MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP),
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
        )
        val recording = DictaState.status == RecStatus.RECORDING
        val b = NotificationCompat.Builder(this, CHANNEL)
            .setSmallIcon(R.drawable.ic_dicta_mic)
            .setContentTitle(Dicta.notifTitle)
            .setContentIntent(open)
            .setOngoing(true)
            .setOnlyAlertOnce(true)
            .setSilent(true)
            .setCategory(NotificationCompat.CATEGORY_SERVICE)
            .setVisibility(NotificationCompat.VISIBILITY_PUBLIC)
        if (recording) {
            b.setUsesChronometer(true).setShowWhen(true)
                .setWhen(System.currentTimeMillis() - DictaState.elapsedMs)
                .setContentText(Dicta.recording)
                .addAction(android.R.drawable.ic_media_pause, Dicta.pause, actionIntent(ACTION_PAUSE, 1))
        } else {
            b.setUsesChronometer(false).setShowWhen(false)
                .setContentText(Dicta.notifPaused + " · " + Dicta.fmtDur(DictaState.elapsedMs))
                .addAction(android.R.drawable.ic_media_play, Dicta.resume, actionIntent(ACTION_RESUME, 2))
        }
        b.addAction(android.R.drawable.checkbox_on_background, Dicta.stop, actionIntent(ACTION_STOP, 3))
        return b.build()
    }

    private fun promote(): Boolean {
        return try {
            val type = if (Build.VERSION.SDK_INT >= 29) ServiceInfo.FOREGROUND_SERVICE_TYPE_MICROPHONE else 0
            ServiceCompat.startForeground(this, NOTIF_ID, buildNotification(), type)
            true
        } catch (_: Exception) {
            false
        }
    }

    private fun refreshNotification() {
        try { getSystemService(NotificationManager::class.java).notify(NOTIF_ID, buildNotification()) } catch (_: Exception) {}
    }

    // ------------------------------------------------------------------ fandraisana

    private fun fail(msg: String) {
        DictaState.message = msg
        DictaState.status = RecStatus.IDLE
        DictaState.elapsedMs = 0L
        DictaState.levels = FloatArray(0)
        ring.clear()
        cleanupRecorders()
        part?.delete()
        part = null
        releaseWakeLock()
        ServiceCompat.stopForeground(this, ServiceCompat.STOP_FOREGROUND_REMOVE)
        stopSelf()
    }

    private fun startRecording() {
        if (DictaState.status != RecStatus.IDLE) { promote(); return }
        if (!hasMicPermission(this)) { fail(Dicta.micNeeded); return }
        // Tsy maintsy antsoina haingana ny startForeground
        DictaState.elapsedMs = 0L
        DictaState.status = RecStatus.RECORDING
        if (!promote()) { fail(Dicta.startFailed); return }

        val dir = DictaStore.dir(this)
        if (dir.usableSpace < 20L * 1024 * 1024) { fail(Dicta.lowStorage); return }

        val fmt = DictaSettings.format(this)
        val q = DictaSettings.quality(this)
        isWav = fmt == 1
        val ext = if (isWav) "wav" else "m4a"
        val target = DictaStore.uniqueFile(dir, DictaStore.defaultBase(), ext)
        finalFile = target
        val tmp = File(dir, target.name + ".part")
        part = tmp
        try {
            if (isWav) startWav(tmp, q) else startM4a(tmp, q)
        } catch (_: Exception) {
            fail(Dicta.startFailed)
            return
        }
        acquireWakeLock()
        ring.clear()
        DictaState.levels = FloatArray(0)
        accumulatedMs = 0L
        segmentStart = SystemClock.elapsedRealtime()
        main.removeCallbacks(ticker)
        main.post(ticker)
        refreshNotification()
    }

    private fun startM4a(out: File, q: Int) {
        val (rate, bitrate) = when (q) {
            0 -> 22050 to 48_000
            2 -> 48000 to 192_000
            else -> 44100 to 96_000
        }
        val mr = if (Build.VERSION.SDK_INT >= 31) MediaRecorder(this) else @Suppress("DEPRECATION") MediaRecorder()
        try {
            mr.setAudioSource(MediaRecorder.AudioSource.MIC)
            mr.setOutputFormat(MediaRecorder.OutputFormat.MPEG_4)
            mr.setAudioEncoder(MediaRecorder.AudioEncoder.AAC)
            mr.setAudioChannels(1)
            mr.setAudioSamplingRate(rate)
            mr.setAudioEncodingBitRate(bitrate)
            mr.setOutputFile(out.absolutePath)
            mr.prepare()
            mr.start()
        } catch (e: Exception) {
            try { mr.release() } catch (_: Exception) {}
            throw e
        }
        recorder = mr
    }

    private fun startWav(out: File, q: Int) {
        var rate = when (q) { 0 -> 16000; 2 -> 48000; else -> 44100 }
        var min = AudioRecord.getMinBufferSize(rate, AudioFormat.CHANNEL_IN_MONO, AudioFormat.ENCODING_PCM_16BIT)
        if (min <= 0) {
            rate = 44100
            min = AudioRecord.getMinBufferSize(rate, AudioFormat.CHANNEL_IN_MONO, AudioFormat.ENCODING_PCM_16BIT)
        }
        if (min <= 0) throw IllegalStateException("AudioRecord unsupported")
        val size = max(min * 2, 8192)
        val ar = AudioRecord(MediaRecorder.AudioSource.MIC, rate, AudioFormat.CHANNEL_IN_MONO, AudioFormat.ENCODING_PCM_16BIT, size)
        if (ar.state != AudioRecord.STATE_INITIALIZED) {
            try { ar.release() } catch (_: Exception) {}
            throw IllegalStateException("AudioRecord not initialized")
        }
        val file = RandomAccessFile(out, "rw")
        try {
            file.setLength(0)
            file.write(wavHeader(0L, rate))
            ar.startRecording()
        } catch (e: Exception) {
            try { ar.release() } catch (_: Exception) {}
            try { file.close() } catch (_: Exception) {}
            throw e
        }
        wavRate = rate
        raf = file
        audioRecord = ar
        wavBytes = 0L
        wavPeak = 0f
        wavPaused = false
        wavRun = true
        wavThread = Thread {
            val shorts = ShortArray(size / 2)
            val bytes = ByteArray(shorts.size * 2)
            val sb = ByteBuffer.wrap(bytes).order(ByteOrder.LITTLE_ENDIAN).asShortBuffer()
            var wasPaused = false
            try {
                while (wavRun) {
                    if (wavPaused) {
                        if (!wasPaused) { try { ar.stop() } catch (_: Exception) {}; wasPaused = true; wavPeak = 0f }
                        Thread.sleep(40)
                        continue
                    }
                    if (wasPaused) { try { ar.startRecording() } catch (_: Exception) {}; wasPaused = false }
                    val n = ar.read(shorts, 0, shorts.size)
                    if (n > 0) {
                        var peak = 0
                        for (i in 0 until n) { val a = abs(shorts[i].toInt()); if (a > peak) peak = a }
                        wavPeak = peak / 32767f
                        sb.clear()
                        sb.put(shorts, 0, n)
                        file.write(bytes, 0, n * 2)
                        wavBytes += n * 2L
                    } else if (n < 0) {
                        break
                    }
                }
            } catch (_: Exception) {
            }
        }.also { it.start() }
    }

    private fun wavHeader(dataLen: Long, rate: Int): ByteArray {
        val bb = ByteBuffer.allocate(44).order(ByteOrder.LITTLE_ENDIAN)
        bb.put("RIFF".toByteArray()); bb.putInt((36 + dataLen).toInt())
        bb.put("WAVE".toByteArray()); bb.put("fmt ".toByteArray())
        bb.putInt(16); bb.putShort(1); bb.putShort(1)
        bb.putInt(rate); bb.putInt(rate * 2); bb.putShort(2); bb.putShort(16)
        bb.put("data".toByteArray()); bb.putInt(dataLen.toInt())
        return bb.array()
    }

    private fun pauseRecording() {
        if (DictaState.status != RecStatus.RECORDING) return
        accumulatedMs += SystemClock.elapsedRealtime() - segmentStart
        DictaState.elapsedMs = accumulatedMs
        try {
            if (isWav) wavPaused = true else recorder?.pause()
        } catch (_: Exception) {}
        DictaState.status = RecStatus.PAUSED
        main.removeCallbacks(ticker)
        refreshNotification()
    }

    private fun resumeRecording() {
        if (DictaState.status != RecStatus.PAUSED) return
        try {
            if (isWav) wavPaused = false else recorder?.resume()
        } catch (_: Exception) {
            stopRecording(true)
            return
        }
        segmentStart = SystemClock.elapsedRealtime()
        DictaState.status = RecStatus.RECORDING
        main.removeCallbacks(ticker)
        main.post(ticker)
        refreshNotification()
    }

    private fun cleanupRecorders() {
        try { recorder?.release() } catch (_: Exception) {}
        recorder = null
        wavRun = false
        try { wavThread?.join(1500) } catch (_: Exception) {}
        wavThread = null
        try { audioRecord?.stop() } catch (_: Exception) {}
        try { audioRecord?.release() } catch (_: Exception) {}
        audioRecord = null
        try { raf?.close() } catch (_: Exception) {}
        raf = null
    }

    /** Mamarana, mamerina anarana ny .part, ary manidy ny service. [notify] = asehoy ny hafatra. */
    private fun stopRecording(notify: Boolean) {
        if (DictaState.status == RecStatus.IDLE) { stopSelf(); return }
        main.removeCallbacks(ticker)
        val wasRecording = DictaState.status == RecStatus.RECORDING
        if (wasRecording) accumulatedMs += SystemClock.elapsedRealtime() - segmentStart
        val tmp = part
        val target = finalFile
        var ok = true
        if (isWav) {
            wavRun = false
            try { wavThread?.join(1500) } catch (_: Exception) {}
            try {
                raf?.let { f ->
                    f.seek(0)
                    f.write(wavHeader(wavBytes, wavRate))
                    f.fd.sync()
                }
            } catch (_: Exception) { ok = false }
            ok = ok && wavBytes > 0
        } else {
            try {
                recorder?.stop()
            } catch (_: Exception) {
                ok = false // fohy loatra / tsy misy angona
            }
        }
        cleanupRecorders()

        var saved = false
        if (ok && tmp != null && target != null && tmp.exists() && tmp.length() > 0) {
            saved = tmp.renameTo(target) || try { tmp.copyTo(target, overwrite = false); tmp.delete(); true } catch (_: Exception) { false }
        }
        if (!saved) tmp?.delete()

        part = null
        finalFile = null
        DictaState.status = RecStatus.IDLE
        DictaState.elapsedMs = 0L
        DictaState.levels = FloatArray(0)
        ring.clear()
        if (saved) DictaState.version++
        if (notify) DictaState.message = if (saved) Dicta.saved else Dicta.tooShort
        releaseWakeLock()
        ServiceCompat.stopForeground(this, ServiceCompat.STOP_FOREGROUND_REMOVE)
        stopSelf()
    }

    private fun acquireWakeLock() {
        try {
            val pm = getSystemService(Context.POWER_SERVICE) as PowerManager
            wakeLock = pm.newWakeLock(PowerManager.PARTIAL_WAKE_LOCK, "jimpraise:dictaphone").apply {
                setReferenceCounted(false)
                acquire(6 * 60 * 60 * 1000L)
            }
        } catch (_: Exception) {}
    }

    private fun releaseWakeLock() {
        try { wakeLock?.let { if (it.isHeld) it.release() } } catch (_: Exception) {}
        wakeLock = null
    }
}
