package com.jimpraise.instru

import android.content.Intent
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import androidx.media3.common.AudioAttributes
import androidx.media3.common.C
import androidx.media3.common.MediaItem
import androidx.media3.common.PlaybackException
import androidx.media3.common.Player
import androidx.media3.common.util.UnstableApi
import androidx.media3.datasource.DefaultDataSource
import androidx.media3.datasource.DefaultHttpDataSource
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.exoplayer.source.DefaultMediaSourceFactory
import androidx.media3.session.CommandButton
import androidx.media3.session.DefaultMediaNotificationProvider
import androidx.media3.session.MediaSession
import androidx.media3.session.MediaSessionService
import androidx.media3.session.SessionCommand
import androidx.media3.session.SessionResult
import com.google.common.collect.ImmutableList
import com.google.common.util.concurrent.Futures
import com.google.common.util.concurrent.ListenableFuture

/**
 * Audio Baiboly en arrière-plan: foreground service (mediaPlayback) + MediaSession + notification multimédia
 * (Play/Pause, toko aloha/manaraka, Stop). Mitohy rehefa maty ny écran na mampiasa application hafa.
 * Session id manokana ("jim_bible") sy notification id manokana: tsy mifandona amin'ny PlaybackService (playbacks).
 * Mifampiala amin'ny PlaybackService amin'ny alalan'ny audio focus (ny iray mandeha, ny iray mijanona).
 */
@OptIn(UnstableApi::class)
class BibleAudioService : MediaSessionService() {
    private var session: MediaSession? = null
    private var player: ExoPlayer? = null
    private val handler = Handler(Looper.getMainLooper())
    private val attempts = HashMap<String, Int>()

    private val saver = object : Runnable {
        override fun run() {
            saveMemory()
            handler.postDelayed(this, 10_000L)
        }
    }

    private fun stopButton(): CommandButton =
        CommandButton.Builder()
            .setDisplayName(tr("Ajanony", "Arrêter", "Stop"))
            .setIconResId(R.drawable.ic_bible_stop)
            .setSessionCommand(SessionCommand(BIBLE_CMD_STOP, Bundle.EMPTY))
            .build()

    private fun saveMemory() {
        val p = player ?: return
        val it = p.currentMediaItem ?: return
        val d = p.duration
        BibleAudioMemory.save(this, it.mediaId, p.currentPosition, if (d == C.TIME_UNSET) 0L else d)
    }

    private fun doStop() {
        val p = player ?: return
        saveMemory()
        p.stop()
        p.clearMediaItems()
    }

    private inner class Callback : MediaSession.Callback {
        override fun onConnect(
            session: MediaSession,
            controller: MediaSession.ControllerInfo
        ): MediaSession.ConnectionResult {
            val cmds = MediaSession.ConnectionResult.DEFAULT_SESSION_COMMANDS.buildUpon()
                .add(SessionCommand(BIBLE_CMD_STOP, Bundle.EMPTY))
                .add(SessionCommand(BIBLE_CMD_FAILED, Bundle.EMPTY))
                .build()
            return MediaSession.ConnectionResult.AcceptedResultBuilder(session)
                .setAvailableSessionCommands(cmds)
                .setCustomLayout(ImmutableList.of(stopButton()))
                .build()
        }

        override fun onCustomCommand(
            session: MediaSession,
            controller: MediaSession.ControllerInfo,
            customCommand: SessionCommand,
            args: Bundle
        ): ListenableFuture<SessionResult> {
            if (customCommand.customAction == BIBLE_CMD_STOP) {
                doStop()
                return Futures.immediateFuture(SessionResult(SessionResult.RESULT_SUCCESS))
            }
            return Futures.immediateFuture(SessionResult(SessionResult.RESULT_ERROR_NOT_SUPPORTED))
        }
    }

    override fun onCreate() {
        super.onCreate()
        setMediaNotificationProvider(
            DefaultMediaNotificationProvider.Builder(this)
                .setNotificationId(NOTIFICATION_ID)
                .setChannelId("jim_bible_audio")
                .setChannelName(R.string.bible_audio_channel)
                .build()
        )

        val p = ExoPlayer.Builder(this)
            .setMediaSourceFactory(
                DefaultMediaSourceFactory(
                    DefaultDataSource.Factory(
                        this,
                        DefaultHttpDataSource.Factory()
                            .setConnectTimeoutMs(30_000)
                            .setReadTimeoutMs(30_000)
                            .setAllowCrossProtocolRedirects(true)
                            .setUserAgent("Mozilla/5.0 (Linux; Android) JimPraise")
                    )
                )
            )
            .setAudioAttributes(
                AudioAttributes.Builder().setContentType(C.AUDIO_CONTENT_TYPE_SPEECH).setUsage(C.USAGE_MEDIA).build(),
                true
            )
            .setHandleAudioBecomingNoisy(true)
            .setWakeMode(C.WAKE_MODE_NETWORK)
            .build()
        p.pauseAtEndOfMediaItems = !Prefs(this).bibleAutoNext
        p.addListener(object : Player.Listener {
            override fun onMediaItemTransition(mediaItem: MediaItem?, reason: Int) {
                p.pauseAtEndOfMediaItems = !Prefs(this@BibleAudioService).bibleAutoNext
                saveMemory()
            }

            override fun onPlaybackStateChanged(state: Int) {
                if (state == Player.STATE_READY) p.currentMediaItem?.let { attempts.remove(it.mediaId) }
            }

            override fun onIsPlayingChanged(isPlaying: Boolean) {
                handler.removeCallbacks(saver)
                if (isPlaying) handler.postDelayed(saver, 10_000L) else saveMemory()
            }

            override fun onPlayerError(error: PlaybackException) {
                val item = p.currentMediaItem ?: return
                val urls = item.mediaMetadata.extras?.getStringArrayList(BIBLE_EXTRA_URLS)
                    ?: listOfNotNull(item.localConfiguration?.uri?.toString())
                // Isaky ny rohy: andramo indroa alohan'ny hisintonana amin'ny manaraka
                val seq = ArrayList<String>()
                urls.forEach { seq.add(it); seq.add(it) }
                val n = (attempts[item.mediaId] ?: 0) + 1
                if (n < seq.size) {
                    attempts[item.mediaId] = n
                    val idx = p.currentMediaItemIndex
                    val pos = p.currentPosition
                    handler.postDelayed({
                        if (player == null) return@postDelayed
                        p.replaceMediaItem(idx, item.buildUpon().setUri(seq[n]).build())
                        p.seekTo(idx, pos)
                        p.prepare()
                        p.play()
                    }, 1_500L)
                } else {
                    attempts.remove(item.mediaId)
                    session?.broadcastCustomCommand(SessionCommand(BIBLE_CMD_FAILED, Bundle.EMPTY), Bundle.EMPTY)
                }
            }
        })
        player = p

        val openApp = android.app.PendingIntent.getActivity(
            this, 1,
            Intent(this, MainActivity::class.java),
            android.app.PendingIntent.FLAG_IMMUTABLE or android.app.PendingIntent.FLAG_UPDATE_CURRENT
        )
        val s = MediaSession.Builder(this, p)
            .setId("jim_bible")
            .setSessionActivity(openApp)
            .setCallback(Callback())
            .build()
        s.setCustomLayout(ImmutableList.of(stopButton()))
        session = s
    }

    override fun onGetSession(controllerInfo: MediaSession.ControllerInfo): MediaSession? = session

    override fun onTaskRemoved(rootIntent: Intent?) {
        val p = player
        if (p == null || !p.playWhenReady || p.mediaItemCount == 0) stopSelf()
    }

    override fun onDestroy() {
        handler.removeCallbacksAndMessages(null)
        saveMemory()
        session?.run {
            player.release()
            release()
        }
        session = null
        player = null
        super.onDestroy()
    }

    private companion object { const val NOTIFICATION_ID = 2002 }
}
