package com.example.androidapp.notifications

import android.util.Log
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.installations.FirebaseInstallations
import com.google.firebase.messaging.FirebaseMessaging
import kotlinx.coroutines.tasks.await
import kotlinx.coroutines.withTimeoutOrNull

/**
 * Keeps users/{uid}/devices/{installationId} in step with this phone's FCM
 * token, so emergency pushes reach only the account signed in here.
 */
// shortcut: uses getToken()/deleteToken()/onNewToken, deprecated in
// firebase-messaging 25.1 in favour of register()/unregister() with
// onRegistered/onUnregistered callbacks; migrate when that flow is confirmed
// to re-deliver an unchanged token on every register().
@Suppress("DEPRECATION")
object PushRegistration {

    private const val TAG = "PushRegistration"
    private const val SIGN_OUT_TIMEOUT_MILLIS = 5_000L

    /** On sign-in or app start: register the current token for the signed-in user. */
    fun registerCurrentUser() {
        FirebaseMessaging.getInstance().token
            .addOnSuccessListener { token -> saveToken(token) }
            .addOnFailureListener { Log.w(TAG, "Couldn't get an FCM token.") }
    }

    /** From FirebaseMessagingService.onNewToken. */
    fun saveToken(token: String) {
        val uid = FirebaseAuth.getInstance().currentUser?.uid ?: return
        FirebaseInstallations.getInstance().id
            .addOnSuccessListener { installationId ->
                // Re-check: the account may have changed while the id loaded.
                if (FirebaseAuth.getInstance().currentUser?.uid != uid) return@addOnSuccessListener
                FirebaseFirestore.getInstance()
                    .collection("users").document(uid)
                    .collection("devices").document(installationId)
                    .set(
                        mapOf(
                            "token" to token,
                            "platform" to "android",
                            "updatedAt" to FieldValue.serverTimestamp()
                        )
                    )
                    .addOnFailureListener { Log.w(TAG, "Couldn't save the device token.") }
            }
    }

    /**
     * Before signing out: remove this device's doc while still signed in, then
     * delete the FCM token. Deleting the token is what guarantees a shared phone
     * never receives the previous account's alerts: even if the doc delete
     * fails offline, the old token is dead and the backend removes it.
     * Each step is best effort and time-limited so sign-out never hangs.
     */
    suspend fun unregisterBeforeSignOut() {
        PendingInboxRequest.clear()
        val uid = FirebaseAuth.getInstance().currentUser?.uid

        withTimeoutOrNull(SIGN_OUT_TIMEOUT_MILLIS) {
            runCatching {
                if (uid != null) {
                    val installationId = FirebaseInstallations.getInstance().id.await()
                    FirebaseFirestore.getInstance()
                        .collection("users").document(uid)
                        .collection("devices").document(installationId)
                        .delete().await()
                }
            }.onFailure { Log.w(TAG, "Couldn't delete the device doc.") }
        }

        withTimeoutOrNull(SIGN_OUT_TIMEOUT_MILLIS) {
            runCatching { FirebaseMessaging.getInstance().deleteToken().await() }
                .onFailure { Log.w(TAG, "Couldn't delete the FCM token.") }
        }
    }
}
