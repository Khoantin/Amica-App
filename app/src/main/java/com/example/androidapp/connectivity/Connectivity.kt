package com.example.androidapp.connectivity

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import android.net.ConnectivityManager
import android.net.Network
import android.net.NetworkCapabilities
import android.os.Build
import android.telephony.PhoneStateListener
import android.telephony.ServiceState
import android.telephony.TelephonyCallback
import android.telephony.TelephonyManager
import android.util.Log
import androidx.annotation.RequiresApi
import androidx.core.content.ContextCompat
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update

/**
 * App-wide connectivity: internet, cell service and SMS permission, plus the
 * combined [Reach].
 *
 * `MainActivity` starts it, so screens only read it:
 *
 * ```
 * // In a composable
 * val connectivity by Connectivity.state.collectAsState()
 * when (connectivity.reach) {
 *     Reach.UNKNOWN -> { /* just started: show no banner */ }
 *     Reach.ONLINE -> { /* normal */ }
 *     Reach.OFFLINE_WITH_SIGNAL -> { /* offer texts and calls; if !connectivity.canSendSms, the person texts from Messages */ }
 *     Reach.NO_SERVICE -> { /* only 911: show the call button and offline content */ }
 * }
 *
 * // In a ViewModel or plain code
 * Connectivity.state.value.internet
 * ```
 *
 * Notes:
 * - It only observes. It never asks for a permission or changes a setting.
 * - No extra permissions: the default network callback needs ACCESS_NETWORK_STATE
 *   (already declared), and service-state updates need no permission. The
 *   location fields that Android strips from them without location access
 *   aren't used.
 * - It starts as [Reach.UNKNOWN] and settles within moments: internet is read
 *   straight away, and cell service arrives with the first callback. Treat
 *   UNKNOWN as "say nothing yet", never as offline.
 * - Cell service is for the default SIM. "Emergency only" is reported only by
 *   some Android versions; most say no service instead. Both mean 911 only.
 * - The SMS permission is re-checked on every resume, because it can change in
 *   Settings while the app runs.
 */
object Connectivity {
    private const val TAG = "Connectivity"

    private val _state = MutableStateFlow(ConnectivityState())
    val state: StateFlow<ConnectivityState> = _state.asStateFlow()

    private var started = false

    /** Starts the observers once, for the life of the process. Call on the main thread. */
    fun start(context: Context) {
        if (started) return
        started = true
        val app = context.applicationContext
        watchInternet(app)
        watchCellService(app)
        refresh(app)
    }

    /** Re-reads what has no callback: the SMS permission. */
    fun refresh(context: Context) {
        val granted = ContextCompat.checkSelfPermission(context, Manifest.permission.SEND_SMS) ==
            PackageManager.PERMISSION_GRANTED
        _state.update { it.copy(smsPermission = granted) }
    }

    private fun watchInternet(context: Context) {
        val manager = context.getSystemService(ConnectivityManager::class.java) ?: return
        fun validated(capabilities: NetworkCapabilities?) =
            capabilities != null &&
                capabilities.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET) &&
                capabilities.hasCapability(NetworkCapabilities.NET_CAPABILITY_VALIDATED)

        // The callback doesn't fire when there's no network at all, so read the current one first.
        val current = manager.activeNetwork?.let { manager.getNetworkCapabilities(it) }
        _state.update { it.copy(internet = validated(current)) }

        try {
            manager.registerDefaultNetworkCallback(object : ConnectivityManager.NetworkCallback() {
                override fun onCapabilitiesChanged(network: Network, capabilities: NetworkCapabilities) {
                    _state.update { it.copy(internet = validated(capabilities)) }
                }

                override fun onLost(network: Network) {
                    _state.update { it.copy(internet = false) }
                }
            })
        } catch (e: RuntimeException) {
            // Too many callbacks registered, or a restricted profile: keep the first reading.
            Log.w(TAG, "Couldn't watch the network", e)
        }
    }

    private fun watchCellService(context: Context) {
        // No phone radio (most tablets): no service, known straight away.
        val telephony = context.getSystemService(TelephonyManager::class.java)
            ?.takeIf { context.packageManager.hasSystemFeature(PackageManager.FEATURE_TELEPHONY) }
        if (telephony == null) {
            _state.update { it.copy(cell = CellService.NO_SERVICE) }
            return
        }
        try {
            // Both deliver the current state straight away, then every change.
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                telephony.registerTelephonyCallback(context.mainExecutor, ServiceStateCallback())
            } else {
                listenLegacy(telephony)
            }
        } catch (e: RuntimeException) {
            // Without updates, say no service rather than stay UNKNOWN for good.
            Log.w(TAG, "Couldn't watch cell service", e)
            _state.update { it.copy(cell = CellService.NO_SERVICE) }
        }
    }

    private fun onServiceState(serviceState: ServiceState) {
        _state.update { it.copy(cell = ConnectivityLogic.cellServiceOf(serviceState.state)) }
    }

    @RequiresApi(Build.VERSION_CODES.S)
    private class ServiceStateCallback : TelephonyCallback(), TelephonyCallback.ServiceStateListener {
        override fun onServiceStateChanged(serviceState: ServiceState) = onServiceState(serviceState)
    }

    // API 24-30. The listener runs on the thread that created it, so start() is called on the main thread.
    @Suppress("DEPRECATION")
    private fun listenLegacy(telephony: TelephonyManager) {
        telephony.listen(object : PhoneStateListener() {
            @Deprecated("Deprecated in Java")
            override fun onServiceStateChanged(serviceState: ServiceState?) {
                serviceState?.let(::onServiceState)
            }
        }, PhoneStateListener.LISTEN_SERVICE_STATE)
    }
}
