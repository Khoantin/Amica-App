package com.example.androidapp.notifications

import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.messaging.FirebaseMessagingService
import com.google.firebase.messaging.RemoteMessage

/** Receives data-only emergency pushes and shows them as a generic weather update. */
class WeatherUpdateMessagingService : FirebaseMessagingService() {

    // Deprecated in firebase-messaging 25.1; see the shortcut note in PushRegistration.
    @Deprecated("Superseded by onRegistered in firebase-messaging 25.1")
    @Suppress("DEPRECATION")
    override fun onNewToken(token: String) {
        PushRegistration.saveToken(token)
    }

    override fun onMessageReceived(message: RemoteMessage) {
        // A signed-out phone has no token, so this is only a safety net.
        if (FirebaseAuth.getInstance().currentUser == null) return
        val type = message.data["type"]
        // The phone reminds by itself too; each reminder shows once.
        if (type == PushMessages.TYPE_CHECK_IN) CheckInTimers.onReminderPush(applicationContext)
        else WeatherNotifications.show(applicationContext, type)
    }
}
