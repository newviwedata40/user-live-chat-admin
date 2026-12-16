package com.newviwedata40.userlivechatadmin

import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import com.google.firebase.messaging.FirebaseMessagingService
import com.google.firebase.messaging.RemoteMessage

class ChatFirebaseMessagingService : FirebaseMessagingService() {
    override fun onNewToken(token: String) {
        getSharedPreferences("push", MODE_PRIVATE).edit().putString("fcm_token", token).apply()
        // The admin page receives the latest token whenever it opens.
    }

    override fun onMessageReceived(message: RemoteMessage) {
        val data = message.data
        val count = (data["unread_count"] ?: "1").toIntOrNull()?.coerceAtLeast(1) ?: 1
        val sender = data["sender_label"]?.take(80) ?: "نیا صارف"
        val body = data["message_preview"]?.take(160)?.ifBlank { "آپ کو نیا پیغام موصول ہوا ہے" }
            ?: "آپ کو نیا پیغام موصول ہوا ہے"
        val threadId = data["thread_id"].orEmpty()

        val channelId = "user_chat_messages"
        val manager = getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            manager.createNotificationChannel(
                NotificationChannel(channelId, "چیٹ کے نئے پیغامات", NotificationManager.IMPORTANCE_HIGH).apply {
                    description = "صارفین کے نئے پیغامات کی اطلاع"
                    enableVibration(true)
                }
            )
        }

        val openIntent = Intent(this, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_SINGLE_TOP
            putExtra("thread_id", threadId)
        }
        val pendingIntent = PendingIntent.getActivity(
            this, 9201, openIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        val title = if (count == 1) "$sender کا نیا پیغام" else "$count نئے پیغامات"
        val notification = NotificationCompat.Builder(this, channelId)
            .setSmallIcon(android.R.drawable.ic_dialog_email)
            .setContentTitle(title)
            .setContentText(body)
            .setStyle(NotificationCompat.BigTextStyle().bigText(body))
            .setNumber(count)
            .setGroup("user_live_chat_messages")
            .setAutoCancel(true)
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setContentIntent(pendingIntent)
            .build()
        try {
            NotificationManagerCompat.from(this).notify(9201, notification)
        } catch (_: SecurityException) {
            // Android 13+ permission has not been granted.
        }
    }
}
