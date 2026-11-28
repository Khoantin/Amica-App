package com.example.androidapp.pages.locationsharing

import android.Manifest
import android.annotation.SuppressLint
import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.pm.PackageManager
import android.content.pm.ServiceInfo
import android.location.Location
import android.os.BatteryManager
import android.os.Build
import android.os.Handler
import android.os.IBinder
import android.os.Looper
import android.os.SystemClock
import androidx.core.app.NotificationCompat
import androidx.core.app.ServiceCompat
import androidx.core.content.ContextCompat
import com.example.androidapp.MainActivity
import com.example.androidapp.R
import com.example.androidapp.data.LocationSharingRepository
import com.google.android.gms.location.LocationCallback
import com.google.android.gms.location.LocationRequest
import com.google.android.gms.location.LocationResult
import com.google.android.gms.location.LocationServices
import com.google.android.gms.location.Priority
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.FirebaseFirestoreException
import com.google.firebase.firestore.ListenerRegistration
import com.google.firebase.firestore.MetadataChanges
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.tasks.await
import kotlinx.coroutines.withTimeoutOrNull

/**
 * Keeps a live share going with the screen off, in other apps and on the
 * weather cover. Its notification looks like a forecast service, is hidden on
 * the lock screen, and opens the cover. It ends the share (deleting it) on
 * Stop and at expiry; it just stops when the share was ended elsewhere or the
 * account changed. It isn't restarted after the process dies: [LiveShares.reconcile]
 * ends a share that was cut off.
 */
class LocationShareService : Service() {

    companion object {
        private const val ACTION_START = "com.example.androidapp.FORECAST_START"
        private const val ACTION_STOP = "com.example.androidapp.FORECAST_STOP"
        const val CHANNEL_ID = "forecast_updates"
        private const val CHANNEL_NAME = "Forecast updates"
        private const val NOTIFICATION_ID = 39502
        private const val CHECK_MILLIS = 15_000L

        private val state = MutableStateFlow<LiveShare?>(null)

        /** The share this service is running in this process; null when it isn't. */
        val running: StateFlow<LiveShare?> = state.asStateFlow()

        /** Call from a visible screen: Android only lets a location service start from the foreground. */
        fun start(context: Context) {
            ContextCompat.startForegroundService(context, Intent(context, LocationShareService::class.java).setAction(ACTION_START))
        }

        /** Ends the share and stops the service. */
        fun stop(context: Context) {
            if (state.value != null) {
                context.startService(Intent(context, LocationShareService::class.java).setAction(ACTION_STOP))
            }
        }
    }

    private val auth = FirebaseAuth.getInstance()
    private val repository = LocationSharingRepository()
    private val handler = Handler(Looper.getMainLooper())
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main)
    private val client by lazy { LocationServices.getFusedLocationProviderClient(this) }

    private var share: LiveShare? = null
    private var stopping = false
    private var shareListener: ListenerRegistration? = null

    private var mode = MotionMode.MOVING
    private var stillCount = 0
    private var lastFix: LiveFix? = null
    private var lastGood: LiveFix? = null
    private var lastWriteElapsed: Long? = null
    private var trail = emptyList<TrailPoint>()
    private var lowBatterySent = false

    private val callback = object : LocationCallback() {
        override fun onLocationResult(result: LocationResult) {
            result.lastLocation?.let { onFix(it) }
        }
    }

    private val authListener = FirebaseAuth.AuthStateListener { firebaseAuth ->
        val current = share ?: return@AuthStateListener
        // Signing out deletes the share first (LiveShares.endBeforeSignOut); here it only stops.
        if (firebaseAuth.currentUser?.uid != current.uid) finish(delete = false)
    }

    // Expiry and the heartbeat. A Handler, not an alarm: the service is running.
    private val check = object : Runnable {
        override fun run() {
            val current = share ?: return
            if (LiveLocationLogic.isExpired(current.expiresAtMillis, System.currentTimeMillis())) {
                finish(delete = true)
                return
            }
            val fix = lastFix
            if (fix != null && LiveLocationLogic.heartbeatDue(lastWriteElapsed, SystemClock.elapsedRealtime())) write(fix)
            handler.postDelayed(this, CHECK_MILLIS)
        }
    }

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onCreate() {
        super.onCreate()
        createChannel()
        auth.addAuthStateListener(authListener)
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        // Always in the foreground first: Android requires it within seconds of the start.
        if (!enterForeground()) {
            finish(delete = false)
            return START_NOT_STICKY
        }
        if (intent?.action == ACTION_STOP) {
            finish(delete = true)
            return START_NOT_STICKY
        }
        val saved = LiveShareStore.load(this)
        val uid = auth.currentUser?.uid
        when {
            saved == null || saved.uid != uid -> finish(delete = false)
            LiveLocationLogic.isExpired(saved.expiresAtMillis, System.currentTimeMillis()) -> {
                share = saved
                finish(delete = true)
            }
            saved.shareId != share?.shareId -> begin(saved)
        }
        // Not restarted by Android: a share cut off by the process dying is ended on the next start.
        return START_NOT_STICKY
    }

    private fun begin(next: LiveShare) {
        stopUpdates()
        share = next
        state.value = next
        stopping = false
        mode = MotionMode.MOVING
        stillCount = 0
        lastFix = null
        lastGood = null
        lastWriteElapsed = null
        trail = emptyList()
        lowBatterySent = false
        listenToShare(next)
        requestUpdates()
        handler.removeCallbacks(check)
        handler.postDelayed(check, CHECK_MILLIS)
    }

    // ---------------- positions ----------------

    @SuppressLint("MissingPermission")
    private fun requestUpdates() {
        if (!hasLocationPermission()) {
            finish(delete = true)
            return
        }
        val spec = LiveLocationLogic.specFor(mode)
        val request = LocationRequest.Builder(
            if (spec.highAccuracy) Priority.PRIORITY_HIGH_ACCURACY else Priority.PRIORITY_BALANCED_POWER_ACCURACY,
            spec.intervalMillis
        ).setMinUpdateIntervalMillis(spec.minIntervalMillis).setMinUpdateDistanceMeters(spec.minDistanceM).build()
        try {
            client.removeLocationUpdates(callback)
            client.requestLocationUpdates(request, callback, Looper.getMainLooper())
                .addOnFailureListener { finish(delete = true) }
        } catch (_: SecurityException) {
            finish(delete = true)
        }
    }

    private fun onFix(location: Location) {
        if (share == null || stopping) return
        val fix = LiveFix(
            lat = location.latitude, lng = location.longitude, accuracyM = location.accuracy,
            speedMps = location.speed.takeIf { location.hasSpeed() },
            bearingDeg = location.bearing.takeIf { location.hasBearing() },
            fixAtMillis = location.time
        )
        // A coarse fix (wifi or cell, often km off) doesn't replace a recent good one;
        // the heartbeat keeps the share live at the good position, with fresh battery.
        if (!LiveLocationLogic.acceptFix(fix, lastGood)) return
        if (LiveLocationLogic.isGood(fix)) lastGood = fix
        val (nextMode, nextStill) = LiveLocationLogic.nextMode(mode, stillCount, fix, lastFix)
        stillCount = nextStill
        lastFix = fix
        trail = LiveLocationLogic.addToTrail(trail, TrailPoint(fix.lat, fix.lng, fix.fixAtMillis))
        if (nextMode != mode) {
            mode = nextMode
            requestUpdates()
        }
        if (LiveLocationLogic.shouldWrite(lastWriteElapsed, SystemClock.elapsedRealtime())) write(fix)
    }

    private fun write(fix: LiveFix) {
        val current = share ?: return
        val (percent, charging) = battery()
        val low = LiveLocationLogic.batteryLowNow(percent, charging, lowBatterySent)
        if (low) lowBatterySent = true
        lastWriteElapsed = SystemClock.elapsedRealtime()
        repository.writePosition(current.uid, current.shareId, fix, percent, charging, low, trail)
            .addOnFailureListener { error ->
                // Refused: it expired, ended or was replaced. Anything else (offline) is queued.
                if (share === current &&
                    (error as? FirebaseFirestoreException)?.code == FirebaseFirestoreException.Code.PERMISSION_DENIED) {
                    finish(delete = false)
                }
            }
    }

    private fun battery(): Pair<Int?, Boolean> {
        val status = registerReceiver(null, IntentFilter(Intent.ACTION_BATTERY_CHANGED)) ?: return null to false
        val level = status.getIntExtra(BatteryManager.EXTRA_LEVEL, -1)
        val scale = status.getIntExtra(BatteryManager.EXTRA_SCALE, -1)
        val plugged = status.getIntExtra(BatteryManager.EXTRA_PLUGGED, 0) != 0
        val percent = if (level >= 0 && scale > 0) (level * 100 / scale).coerceIn(0, 100) else null
        return percent to plugged
    }

    // ---------------- the share on the server ----------------

    private fun listenToShare(current: LiveShare) {
        shareListener?.remove()
        shareListener = repository.shareDocument(current.uid)
            .addSnapshotListener(MetadataChanges.INCLUDE) { snapshot, error ->
                if (share !== current) return@addSnapshotListener
                if (error != null) {
                    // Signed out, or the share is gone and can't be read.
                    if (error.code == FirebaseFirestoreException.Code.PERMISSION_DENIED) finish(delete = false)
                    return@addSnapshotListener
                }
                if (snapshot == null || snapshot.metadata.isFromCache) return@addSnapshotListener
                when {
                    // Stopped on another screen, or ended by the server.
                    !snapshot.exists() -> finish(delete = false)
                    // Started again elsewhere: that one isn't ours to touch.
                    snapshot.getString("shareId") != current.shareId -> finish(delete = false)
                    else -> {
                        val expires = snapshot.getTimestamp("expiresAt")?.toDate()?.time
                        if (expires != current.expiresAtMillis) {
                            val extended = current.copy(expiresAtMillis = expires)
                            share = extended
                            state.value = extended
                            LiveShareStore.save(this, extended)
                            listenToShare(extended)
                        }
                    }
                }
            }
    }

    private fun finish(delete: Boolean) {
        if (stopping) return
        stopping = true
        val ending = share
        stopUpdates()
        share = null
        state.value = null
        if (ending != null && LiveShareStore.load(this)?.shareId == ending.shareId) LiveShareStore.clear(this)
        if (delete && ending != null && auth.currentUser?.uid == ending.uid) {
            // Kept running until the delete has been handed to Firestore, or 5 seconds.
            scope.launch {
                withTimeoutOrNull(5_000L) { runCatching { repository.end(ending.uid).await() } }
                stopNow()
            }
        } else stopNow()
    }

    private fun stopNow() {
        ServiceCompat.stopForeground(this, ServiceCompat.STOP_FOREGROUND_REMOVE)
        stopSelf()
    }

    private fun stopUpdates() {
        handler.removeCallbacks(check)
        runCatching { client.removeLocationUpdates(callback) }
        shareListener?.remove()
        shareListener = null
    }

    override fun onDestroy() {
        stopUpdates()
        state.value = null
        auth.removeAuthStateListener(authListener)
        super.onDestroy()
    }

    // ---------------- the disguised notification ----------------

    private fun enterForeground(): Boolean = try {
        ServiceCompat.startForeground(this, NOTIFICATION_ID, notification(),
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) ServiceInfo.FOREGROUND_SERVICE_TYPE_LOCATION else 0)
        true
    } catch (_: Exception) {
        // No location permission, or started from the background.
        false
    }

    private fun createChannel() {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O) return
        val channel = NotificationChannel(CHANNEL_ID, CHANNEL_NAME, NotificationManager.IMPORTANCE_LOW).apply {
            setShowBadge(false)
            setSound(null, null)
            enableVibration(false)
            lockscreenVisibility = Notification.VISIBILITY_SECRET
        }
        getSystemService(NotificationManager::class.java).createNotificationChannel(channel)
    }

    private fun notification(): Notification {
        val open = PendingIntent.getActivity(
            this, NOTIFICATION_ID,
            Intent(this, MainActivity::class.java)
                .putExtra(MainActivity.EXTRA_OPEN_COVER, true)
                .addFlags(Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        return NotificationCompat.Builder(this, CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_stat_weather)
            .setContentTitle("WeatherNow")
            .setContentText("Updating local forecast")
            .setContentIntent(open)
            .setOngoing(true)
            .setOnlyAlertOnce(true)
            .setSilent(true)
            .setShowWhen(false)
            .setCategory(NotificationCompat.CATEGORY_SERVICE)
            .setVisibility(NotificationCompat.VISIBILITY_SECRET)
            .setPriority(NotificationCompat.PRIORITY_LOW)
            .build()
    }

    private fun hasLocationPermission(): Boolean =
        ContextCompat.checkSelfPermission(this, Manifest.permission.ACCESS_FINE_LOCATION) == PackageManager.PERMISSION_GRANTED ||
                ContextCompat.checkSelfPermission(this, Manifest.permission.ACCESS_COARSE_LOCATION) == PackageManager.PERMISSION_GRANTED
}
