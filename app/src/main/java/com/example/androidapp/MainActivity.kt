package com.example.androidapp

import android.app.Activity
import android.content.Intent
import android.os.Build
import android.os.Bundle
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.annotation.RequiresApi
import androidx.lifecycle.lifecycleScope
import com.example.androidapp.pages.locationsharing.LiveShares
import com.example.androidapp.connectivity.Connectivity
import com.example.androidapp.data.EmergencyDispatcher
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.launch
import com.example.androidapp.ui.theme.AndroidAppTheme
import com.example.androidapp.navigation.AppNavigation
import com.example.androidapp.notifications.PendingInboxRequest
import com.example.androidapp.notifications.PendingTimerRequest
import com.example.androidapp.notifications.WeatherNotifications
import com.example.androidapp.security.PrivacyInactivityTimer
import com.example.androidapp.security.PrivacyInteractionTracking
import com.example.androidapp.repository.SettingsRepository
import com.example.androidapp.ui.theme.AndroidAppTheme
import com.example.androidapp.utils.CoverAppManager

class MainActivity : ComponentActivity() {

    companion object {
        /** On the live-location notification: it always opens the cover, never the sharing screen. */
        const val EXTRA_OPEN_COVER = "open_cover"

        /** Set by a tap on that notification; navigation runs Quick Exit and clears it. */
        val coverRequested = MutableStateFlow(false)
    }

    private var screenshotMonitor: ScreenshotMonitor? = null
    private val inactivityTimer = PrivacyInactivityTimer()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        val settingsRepo = SettingsRepository(this)
        val coverAppType = settingsRepo.getCoverAppType()
        CoverAppManager.updateAppIconAndSplash(this, coverAppType)

        PendingInboxRequest.init(this)
        PendingTimerRequest.init(this)
        WeatherNotifications.ensureChannels(this)
        // Not on recreation: the extra is still on the original intent.
        if (savedInstanceState == null) handleNotificationTap(intent)
        // A live share cut off by the process dying or a restart mustn't stay LIVE.
        lifecycleScope.launch { LiveShares.reconcile(applicationContext) }
        // App-wide internet, cell service and SMS permission, for any screen to read.
        Connectivity.start(this)
        // A queued alert or check-in goes as soon as internet is back.
        EmergencyDispatcher.watchConnectivity(this)

        enableEdgeToEdge()

        setContent {
            AndroidAppTheme {
                PrivacyInteractionTracking(inactivityTimer) {
                    AppNavigation(inactivityTimer = inactivityTimer)
                }
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        handleNotificationTap(intent)
    }

    // A tapped weather notification asks for the inbox or the timer after unlock.
    // The app still opens normally: cover, then passcode.
    private fun handleNotificationTap(intent: Intent?) {
        if (intent?.getBooleanExtra(EXTRA_OPEN_COVER, false) == true) {
            intent.removeExtra(EXTRA_OPEN_COVER)
            coverRequested.value = true
        }
        if (intent?.getBooleanExtra(WeatherNotifications.EXTRA_OPEN_UPDATES, false) == true) {
            intent.removeExtra(WeatherNotifications.EXTRA_OPEN_UPDATES)
            PendingInboxRequest.request()
        }
        if (intent?.getBooleanExtra(WeatherNotifications.EXTRA_OPEN_FORECAST, false) == true) {
            intent.removeExtra(WeatherNotifications.EXTRA_OPEN_FORECAST)
            PendingTimerRequest.request()
        }
    }

    override fun onUserInteraction() {
        super.onUserInteraction()
        inactivityTimer.recordInteraction()
    }

    override fun onStart() {
        super.onStart()
        // The SMS permission can change in Settings while the app is away.
        Connectivity.refresh(this)

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
            val monitor = screenshotMonitor
                ?: ScreenshotMonitor(this).also {
                    screenshotMonitor = it
                }

            monitor.start()
        }
    }

    override fun onStop() {
        inactivityTimer.setMonitoring(false)

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
            screenshotMonitor?.stop()
        }

        super.onStop()
    }

    override fun onDestroy() {
        inactivityTimer.dispose()
        super.onDestroy()
    }

    // Created only on Android 14 and newer.
    @RequiresApi(Build.VERSION_CODES.UPSIDE_DOWN_CAKE)
    private class ScreenshotMonitor(
        private val activity: Activity
    ) {

        private var registered = false

        private val callback = Activity.ScreenCaptureCallback {
            Toast.makeText(
                activity,
                "Screenshot detected.",
                Toast.LENGTH_SHORT
            ).show()
        }

        fun start() {
            if (registered) return

            activity.registerScreenCaptureCallback(
                activity.mainExecutor,
                callback
            )

            registered = true
        }

        fun stop() {
            if (!registered) return

            activity.unregisterScreenCaptureCallback(callback)

            registered = false
        }
    }
}
