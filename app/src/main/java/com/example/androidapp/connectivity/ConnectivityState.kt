package com.example.androidapp.connectivity

import android.telephony.ServiceState

/** The phone's cell service, as far as calls and texts go. */
enum class CellService {
    /** Registered on a network: calls and texts work. */
    IN_SERVICE,

    /** Only emergency calls (911). Newer Android versions usually report this as [NO_SERVICE]. */
    EMERGENCY_ONLY,

    /** No network, airplane mode, no SIM, or no phone radio at all (most tablets). */
    NO_SERVICE
}

/** What can reach the outside world right now. */
enum class Reach {
    /**
     * Not read yet, just after the app starts. Show no banner and assume
     * nothing: it changes within moments.
     */
    UNKNOWN,

    /** Validated internet: Firebase, maps and push all work. */
    ONLINE,

    /** No internet, but cell service: texts and calls work. */
    OFFLINE_WITH_SIGNAL,

    /** Neither: only a 911 call (which any network carries, even without a SIM). */
    NO_SERVICE
}

/**
 * A snapshot of connectivity. Read it from [Connectivity.state].
 *
 * @property internet a default network that Android has validated (it really reaches
 *   the internet, so a captive portal or a dead Wi-Fi doesn't count). Null until read.
 * @property cell cell service from the phone's service state. Null until the first
 *   reading arrives.
 * @property smsPermission SEND_SMS is granted, so the app can send texts itself.
 */
data class ConnectivityState(
    val internet: Boolean? = null,
    val cell: CellService? = null,
    val smsPermission: Boolean = false
) {
    /** The combined value most screens need. */
    val reach: Reach get() = ConnectivityLogic.reach(internet, cell)

    /**
     * The app itself can send a text now: cell service and SEND_SMS granted.
     * [Reach.OFFLINE_WITH_SIGNAL] without this still means the person can text
     * from their own Messages app.
     */
    val canSendSms: Boolean get() = cell == CellService.IN_SERVICE && smsPermission
}

/** Pure rules, so they can be unit tested without a phone. */
object ConnectivityLogic {

    /** Null means not read yet. Validated internet is enough for ONLINE on its own. */
    fun reach(internet: Boolean?, cell: CellService?): Reach = when {
        internet == true -> Reach.ONLINE
        internet == null || cell == null -> Reach.UNKNOWN
        cell == CellService.IN_SERVICE -> Reach.OFFLINE_WITH_SIGNAL
        else -> Reach.NO_SERVICE
    }

    /** Maps [ServiceState.getState] to [CellService]. Unknown values count as no service. */
    fun cellServiceOf(serviceState: Int): CellService = when (serviceState) {
        ServiceState.STATE_IN_SERVICE -> CellService.IN_SERVICE
        ServiceState.STATE_EMERGENCY_ONLY -> CellService.EMERGENCY_ONLY
        else -> CellService.NO_SERVICE // STATE_OUT_OF_SERVICE, STATE_POWER_OFF
    }
}
