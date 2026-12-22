package com.example.notifications

import android.Manifest
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.BitmapFactory
import android.media.AudioAttributes
import android.media.RingtoneManager
import android.net.Uri
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import com.example.MainActivity
import com.example.R
import java.util.concurrent.atomic.AtomicInteger

class HomeTofyNotificationHelper(private val context: Context) {

    companion object {
        const val CHANNEL_SOUND_VIBRATE = "hometofy_alerts_sound_vibrate"
        const val CHANNEL_SOUND_ONLY = "hometofy_alerts_sound_only"
        const val CHANNEL_VIBRATE_ONLY = "hometofy_alerts_vibrate_only"
        const val CHANNEL_SILENT = "hometofy_alerts_silent"
        private const val DEDUPE_WINDOW_MS = 15_000L
    }

    private val notificationIdCounter = AtomicInteger(1001)
    private val recentNotifications = mutableMapOf<String, Long>()

    init {
        createChannels()
    }

    fun hasNotificationPermission(): Boolean {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            val granted = ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.POST_NOTIFICATIONS,
            ) == PackageManager.PERMISSION_GRANTED
            if (!granted) return false
        }
        return NotificationManagerCompat.from(context).areNotificationsEnabled()
    }

    fun showNotification(
        title: String,
        body: String,
        targetUrl: String?,
        soundEnabled: Boolean,
        vibrationEnabled: Boolean,
        skipDedupe: Boolean = false,
    ): Boolean {
        if (!hasNotificationPermission()) return false

        val cleanTitle = title.trim().ifBlank { context.getString(R.string.app_name) }
        val cleanBody = body.trim().ifBlank { context.getString(R.string.notification_default_body) }
        val now = System.currentTimeMillis()
        val dedupeKey = "$cleanTitle|$cleanBody"

        if (!skipDedupe) {
            synchronized(recentNotifications) {
                recentNotifications.entries.removeAll { now - it.value > DEDUPE_WINDOW_MS }
                val previous = recentNotifications[dedupeKey]
                if (previous != null && now - previous < DEDUPE_WINDOW_MS) {
                    return false
                }
                recentNotifications[dedupeKey] = now
            }
        }

        val channelId = resolveChannelId(soundEnabled, vibrationEnabled)
        val safeUrl = if (!targetUrl.isNullOrBlank() && targetUrl.startsWith("https://")) {
            targetUrl
        } else {
            "https://hometofy.com/"
        }

        val intent = Intent(context, MainActivity::class.java).apply {
            action = Intent.ACTION_VIEW
            data = Uri.parse(safeUrl)
            flags = Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP
        }

        val requestCode = notificationIdCounter.getAndIncrement()
        val pendingIntent = PendingIntent.getActivity(
            context,
            requestCode,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )

        val defaultSound = RingtoneManager.getDefaultUri(RingtoneManager.TYPE_NOTIFICATION)
        val largeIconBitmap = runCatching {
            BitmapFactory.decodeResource(context.resources, R.drawable.img_hometofy_favicon_round)
        }.getOrNull()
        val builder = NotificationCompat.Builder(context, channelId)
            .setSmallIcon(R.drawable.ic_stat_hometofy)
            .setLargeIcon(largeIconBitmap)
            .setContentTitle(cleanTitle)
            .setContentText(cleanBody)
            .setStyle(NotificationCompat.BigTextStyle().bigText(cleanBody))
            .setAutoCancel(true)
            .setContentIntent(pendingIntent)
            .setCategory(NotificationCompat.CATEGORY_SOCIAL)
            .setVisibility(NotificationCompat.VISIBILITY_PRIVATE)
            .setPriority(
                if (soundEnabled || vibrationEnabled) {
                    NotificationCompat.PRIORITY_HIGH
                } else {
                    NotificationCompat.PRIORITY_DEFAULT
                },
            )

        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O) {
            if (soundEnabled) builder.setSound(defaultSound)
            if (vibrationEnabled) builder.setVibrate(longArrayOf(0L, 180L, 90L, 180L))
        }

        return runCatching {
            NotificationManagerCompat.from(context).notify(requestCode, builder.build())
            true
        }.getOrDefault(false)
    }

    private fun resolveChannelId(soundEnabled: Boolean, vibrationEnabled: Boolean): String =
        when {
            soundEnabled && vibrationEnabled -> CHANNEL_SOUND_VIBRATE
            soundEnabled -> CHANNEL_SOUND_ONLY
            vibrationEnabled -> CHANNEL_VIBRATE_ONLY
            else -> CHANNEL_SILENT
        }

    private fun createChannels() {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O) return
        val manager = context.getSystemService(Context.NOTIFICATION_SERVICE) as? NotificationManager
            ?: return
        val defaultSound = RingtoneManager.getDefaultUri(RingtoneManager.TYPE_NOTIFICATION)
        val audioAttrs = AudioAttributes.Builder()
            .setUsage(AudioAttributes.USAGE_NOTIFICATION)
            .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
            .build()
        val pattern = longArrayOf(0L, 180L, 90L, 180L)

        val channels = listOf(
            NotificationChannel(
                CHANNEL_SOUND_VIBRATE,
                context.getString(R.string.notification_channel_name),
                NotificationManager.IMPORTANCE_HIGH,
            ).apply {
                description = context.getString(R.string.notification_channel_desc)
                setSound(defaultSound, audioAttrs)
                enableVibration(true)
                vibrationPattern = pattern
            },
            NotificationChannel(
                CHANNEL_SOUND_ONLY,
                context.getString(R.string.notification_channel_sound_only),
                NotificationManager.IMPORTANCE_HIGH,
            ).apply {
                description = context.getString(R.string.notification_channel_desc)
                setSound(defaultSound, audioAttrs)
                enableVibration(false)
            },
            NotificationChannel(
                CHANNEL_VIBRATE_ONLY,
                context.getString(R.string.notification_channel_vibrate_only),
                NotificationManager.IMPORTANCE_DEFAULT,
            ).apply {
                description = context.getString(R.string.notification_channel_desc)
                setSound(null, null)
                enableVibration(true)
                vibrationPattern = pattern
            },
            NotificationChannel(
                CHANNEL_SILENT,
                context.getString(R.string.notification_channel_silent),
                NotificationManager.IMPORTANCE_LOW,
            ).apply {
                description = context.getString(R.string.notification_channel_desc)
                setSound(null, null)
                enableVibration(false)
            },
        )
        manager.createNotificationChannels(channels)
    }
}
