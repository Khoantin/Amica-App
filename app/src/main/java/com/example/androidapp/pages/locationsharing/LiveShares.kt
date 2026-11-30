package com.example.androidapp.pages.locationsharing

import android.content.Context
import com.example.androidapp.data.LocationSharingRepository
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.FirebaseFirestore
import kotlinx.coroutines.tasks.await
import kotlinx.coroutines.withTimeoutOrNull

/** Ending a share from outside the service: a share cut off by the process dying, and sign-out. */
object LiveShares {
    private const val WAIT_MILLIS = 5_000L

    /**
     * A share this phone started but isn't running any more (the process
     * died, or the phone restarted) is ended, so it can't show LIVE on a
     * frozen position. Only that share: one started again on another phone
     * stays. Without a connection the server's sweep ends it within 15 minutes.
     */
    suspend fun reconcile(context: Context) {
        val app = context.applicationContext
        val saved = LiveShareStore.load(app) ?: return
        if (LocationShareService.running.value?.shareId == saved.shareId) return
        LiveShareStore.clear(app)
        LiveShareStore.markCutOff(app)
        if (FirebaseAuth.getInstance().currentUser?.uid != saved.uid) return
        val ref = LocationSharingRepository().shareDocument(saved.uid)
        withTimeoutOrNull(WAIT_MILLIS) {
            runCatching {
                FirebaseFirestore.getInstance().runTransaction { transaction ->
                    if (transaction.get(ref).getString("shareId") == saved.shareId) transaction.delete(ref)
                }.await()
            }
        }
    }

    /** Before signing out, while the delete is still allowed. Waits up to 5 seconds. */
    suspend fun endBeforeSignOut(context: Context) {
        val app = context.applicationContext
        val saved = LiveShareStore.load(app) ?: LocationShareService.running.value
        LiveShareStore.clear(app)
        val uid = FirebaseAuth.getInstance().currentUser?.uid ?: return
        if (saved?.uid != uid) return
        withTimeoutOrNull(WAIT_MILLIS) { runCatching { LocationSharingRepository().end(uid).await() } }
        // The service stops itself when the account signs out.
    }
}
