package com.example.androidapp.notifications

import android.Manifest
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.SharedPreferences
import android.content.pm.PackageManager
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import com.example.androidapp.MainActivity
import com.example.androidapp.R
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/**
 * Disguise rules for every push: generic WeatherNow text only, never a name,
 * message or location, and hidden on the lock screen.
 */
object PushMessages {
    const val TYPE_ALERT = "emergency_alert"
    const val TYPE_CANCELLED = "emergency_cancelled"
    const val TYPE_CHECK_IN = "check_in_reminder"

    const val TITLE = "WeatherNow"
    const val TEXT = "New weather update"

    const val CHANNEL_UPDATES = "weather_updates"
    const val CHANNEL_UPDATES_NAME = "Weather updates"

    // A channel's importance is fixed, so alerts use a second, high-importance
    // channel. Its name still reads like an ordinary weather app setting.
    const val CHANNEL_ALERTS = "weather_alerts"
    const val CHANNEL_ALERTS_NAME = "Weather alerts"

    /** Unknown types are ignored, so nothing unexpected is ever shown. */
    fun channelFor(type: String?): String? = when (type) {
        TYPE_ALERT, TYPE_CHECK_IN -> CHANNEL_ALERTS
        TYPE_CANCELLED -> CHANNEL_UPDATES
        else -> null
    }
}

object WeatherNotifications {

    // One id, so several updates collapse into a single generic notification.
    private const val NOTIFICATION_ID = 4101
    const val EXTRA_OPEN_UPDATES = "com.example.androidapp.OPEN_UPDATES"
    const val EXTRA_OPEN_FORECAST = "com.example.androidapp.OPEN_FORECAST"

    fun ensureChannels(context: Context) {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O) return
        val manager = context.getSystemService(NotificationManager::class.java)
        listOf(
            NotificationChannel(
                PushMessages.CHANNEL_UPDATES,
                PushMessages.CHANNEL_UPDATES_NAME,
                NotificationManager.IMPORTANCE_DEFAULT
            ),
            NotificationChannel(
                PushMessages.CHANNEL_ALERTS,
                PushMessages.CHANNEL_ALERTS_NAME,
                NotificationManager.IMPORTANCE_HIGH
            )
        ).forEach { channel ->
            channel.lockscreenVisibility = NotificationCompat.VISIBILITY_SECRET
            channel.setShowBadge(false)
            manager.createNotificationChannel(channel)
        }
    }

    fun canPost(context: Context): Boolean =
        (Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU ||
            ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) ==
            PackageManager.PERMISSION_GRANTED) &&
            NotificationManagerCompat.from(context).areNotificationsEnabled()

    fun show(context: Context, type: String?) {
        val channel = PushMessages.channelFor(type) ?: return
        if (!canPost(context)) return
        ensureChannels(context)

        // Opens the app normally: the cover, then the passcode. The extra only
        // asks for the inbox, or the check-in timer, after unlock (see PendingOpenRequest).
        val checkIn = type == PushMessages.TYPE_CHECK_IN
        val intent = Intent(context, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP or
                Intent.FLAG_ACTIVITY_CLEAR_TOP
            putExtra(if (checkIn) EXTRA_OPEN_FORECAST else EXTRA_OPEN_UPDATES, true)
        }
        val pendingIntent = PendingIntent.getActivity(
            context, if (checkIn) 1 else 0, intent,
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
        )

        val notification = NotificationCompat.Builder(context, channel)
            .setSmallIcon(R.drawable.ic_stat_weather)
            .setContentTitle(PushMessages.TITLE)
            .setContentText(PushMessages.TEXT)
            .setVisibility(NotificationCompat.VISIBILITY_SECRET)
            .setPriority(
                if (channel == PushMessages.CHANNEL_ALERTS) NotificationCompat.PRIORITY_HIGH
                else NotificationCompat.PRIORITY_DEFAULT
            )
            .setCategory(NotificationCompat.CATEGORY_STATUS)
            .setAutoCancel(true)
            .setContentIntent(pendingIntent)
            .build()

        try {
            NotificationManagerCompat.from(context).notify(NOTIFICATION_ID, notification)
        } catch (_: SecurityException) {
            // Permission was revoked between the check and the post.
        }
    }
}

/**
 * "Open this after unlock", set when a notification is tapped. It never
 * bypasses the passcode: navigation only acts on it from a dashboard, which is
 * reachable only after unlocking.
 */
open class PendingOpenRequest(private val key: String) {
    private var prefs: SharedPreferences? = null
    private val state = MutableStateFlow(false)
    val requested: StateFlow<Boolean> = state.asStateFlow()

    fun init(context: Context) {
        if (prefs != null) return
        prefs = context.applicationContext.getSharedPreferences("weather_display_state", Context.MODE_PRIVATE).also {
            state.value = it.getBoolean(key, false)
        }
    }

    fun request() {
        prefs?.edit()?.putBoolean(key, true)?.apply()
        state.value = true
    }

    /** Returns true once, then clears the request. */
    fun consume(): Boolean {
        if (!state.value) return false
        clear()
        return true
    }

    fun clear() {
        prefs?.edit()?.remove(key)?.apply()
        state.value = false
    }
}

/** The emergency inbox, from an alert's notification. */
object PendingInboxRequest : PendingOpenRequest("open_updates")

/** The check-in timer, from its reminder. */
object PendingTimerRequest : PendingOpenRequest("open_forecast")
