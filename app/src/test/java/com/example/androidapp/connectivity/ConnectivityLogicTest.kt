package com.example.androidapp.connectivity

import android.telephony.ServiceState
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ConnectivityLogicTest {

    @Test
    fun internetMeansOnlineWhateverTheCellServiceIs() {
        CellService.entries.forEach { cell ->
            assertEquals(Reach.ONLINE, ConnectivityLogic.reach(internet = true, cell = cell))
        }
    }

    @Test
    fun noInternetWithCellServiceMeansTextsWork() {
        assertEquals(Reach.OFFLINE_WITH_SIGNAL, ConnectivityLogic.reach(internet = false, cell = CellService.IN_SERVICE))
    }

    @Test
    fun emergencyOnlyOrNoServiceMeansOnly911() {
        assertEquals(Reach.NO_SERVICE, ConnectivityLogic.reach(internet = false, cell = CellService.EMERGENCY_ONLY))
        assertEquals(Reach.NO_SERVICE, ConnectivityLogic.reach(internet = false, cell = CellService.NO_SERVICE))
    }

    @Test
    fun serviceStatesMapToCellService() {
        assertEquals(CellService.IN_SERVICE, ConnectivityLogic.cellServiceOf(ServiceState.STATE_IN_SERVICE))
        assertEquals(CellService.EMERGENCY_ONLY, ConnectivityLogic.cellServiceOf(ServiceState.STATE_EMERGENCY_ONLY))
        assertEquals(CellService.NO_SERVICE, ConnectivityLogic.cellServiceOf(ServiceState.STATE_OUT_OF_SERVICE))
        // Airplane mode.
        assertEquals(CellService.NO_SERVICE, ConnectivityLogic.cellServiceOf(ServiceState.STATE_POWER_OFF))
        // Anything a future Android adds counts as no service, never as texts working.
        assertEquals(CellService.NO_SERVICE, ConnectivityLogic.cellServiceOf(99))
    }

    @Test
    fun theAppCanTextOnlyWithServiceAndThePermission() {
        assertTrue(ConnectivityState(cell = CellService.IN_SERVICE, smsPermission = true).canSendSms)
        assertFalse(ConnectivityState(cell = CellService.IN_SERVICE, smsPermission = false).canSendSms)
        assertFalse(ConnectivityState(cell = CellService.EMERGENCY_ONLY, smsPermission = true).canSendSms)
        assertFalse(ConnectivityState(cell = CellService.NO_SERVICE, smsPermission = true).canSendSms)
        // Wi-Fi without cell: online, but the app can't send a text.
        val wifiOnly = ConnectivityState(internet = true, cell = CellService.NO_SERVICE, smsPermission = true)
        assertEquals(Reach.ONLINE, wifiOnly.reach)
        assertFalse(wifiOnly.canSendSms)
    }

    @Test
    fun theStartingStateIsUnknownNotOffline() {
        val start = ConnectivityState()
        assertEquals(Reach.UNKNOWN, start.reach)
        assertFalse(start.canSendSms)
    }

    @Test
    fun itStaysUnknownUntilBothReadingsAreInUnlessThereIsInternet() {
        // Cell not read yet.
        assertEquals(Reach.UNKNOWN, ConnectivityLogic.reach(internet = false, cell = null))
        // Internet not read yet, whatever the cell says.
        CellService.entries.forEach { assertEquals(Reach.UNKNOWN, ConnectivityLogic.reach(internet = null, cell = it)) }
        // Validated internet doesn't need to wait for the cell reading.
        assertEquals(Reach.ONLINE, ConnectivityLogic.reach(internet = true, cell = null))
        // Once both are in, it settles.
        assertEquals(Reach.NO_SERVICE, ConnectivityLogic.reach(internet = false, cell = CellService.NO_SERVICE))
    }
}
