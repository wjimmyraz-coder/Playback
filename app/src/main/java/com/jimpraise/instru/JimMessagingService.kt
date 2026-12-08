package com.jimpraise.instru

import android.Manifest
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import com.google.firebase.messaging.FirebaseMessagingService
import com.google.firebase.messaging.RemoteMessage

/**
 * Mandray ny hafatra avy amin'ny administrateur (FCM, topic "all", data-only).
 * Tsy misy alalana na tsiambaratelo ao amin'ny APK: ny administrateur ihany no afaka mandefa avy any ivelany.
 */
class JimMessagingService : FirebaseMessagingService() {

    override fun onMessageReceived(message: RemoteMessage) {
        val prefs = Prefs(this)
        if (!prefs.notifEnabled) return
        val d = message.data
        val title = d["title"]?.take(120).orEmpty()
        val body = d["body"]?.take(2000).orEmpty()
        if (title.isBlank() && body.isBlank()) return
        val type = d["type"]?.takeIf { it in TYPES } ?: "news"
        val url = NoticeStore.safeUrl(d["url"].orEmpty()).orEmpty()
        val id = d["id"]?.takeIf { it.isNotBlank() } ?: message.messageId ?: System.nanoTime().toString()
        val notice = Notice(id, title, body, type, url, System.currentTimeMillis(), false)
        if (!NoticeStore(this).add(notice)) return
        NoticeBus.bump()
        show(notice)
    }

    private fun show(n: Notice) {
        val granted = Build.VERSION.SDK_INT < 33 ||
            ContextCompat.checkSelfPermission(this, Manifest.permission.POST_NOTIFICATIONS) == PackageManager.PERMISSION_GRANTED
        if (!granted) return
        val nm = getSystemService(NotificationManager::class.java)
        if (Build.VERSION.SDK_INT >= 26) {
            nm.createNotificationChannel(
                NotificationChannel(CHANNEL, "Jim Praise Instru", NotificationManager.IMPORTANCE_DEFAULT)
            )
        }
        val open = PendingIntent.getActivity(
            this, 0,
            Intent(this, MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_SINGLE_TOP),
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
        )
        val notif = NotificationCompat.Builder(this, CHANNEL)
            .setSmallIcon(android.R.drawable.ic_dialog_info)
            .setContentTitle(n.title.ifBlank { "Jim Praise Instru" })
            .setContentText(n.body)
            .setStyle(NotificationCompat.BigTextStyle().bigText(n.body))
            .setContentIntent(open)
            .setAutoCancel(true)
            .build()
        try {
            NotificationManagerCompat.from(this).notify(n.id.hashCode(), notif)
        } catch (e: SecurityException) {
        }
    }

    override fun onNewToken(token: String) {
        // Tsy ampiasaina: topic no ampiasaina, tsy tehirizina any amin'ny serveur ny token.
    }

    companion object {
        const val CHANNEL = "jim_admin"
        val TYPES = setOf("update", "important", "news", "admin")
    }
}
