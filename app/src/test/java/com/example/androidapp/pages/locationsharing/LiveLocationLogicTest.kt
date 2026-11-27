package com.example.androidapp.pages.locationsharing

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class LiveLocationLogicTest {
    private val minute = 60_000L
    private fun fix(lat: Double = 53.5, lng: Double = -113.5, speed: Float? = null, at: Long = 0L) =
        LiveFix(lat, lng, 10f, speed, null, at)

    // ---------------- staleness ----------------

    @Test
    fun liveUnderTwoMinutesThenLastSeenThenEnded() {
        fun status(ageMillis: Long, received: Long = 0L, ended: Boolean = false) =
            LiveLocationLogic.status(updatedAtMillis = 10 * minute, nowMillis = 10 * minute + ageMillis, receivedAgoMillis = received, ended = ended)
        assertEquals(ShareStatus.LIVE, status(0))
        assertEquals(ShareStatus.LIVE, status(2 * minute - 1))
        assertEquals(ShareStatus.LAST_SEEN, status(2 * minute))
        assertEquals(ShareStatus.LAST_SEEN, status(15 * minute - 1))
        assertEquals(ShareStatus.ENDED, status(15 * minute))
        assertEquals("removed while watched", ShareStatus.ENDED, status(0, ended = true))
    }

    @Test
    fun aClockBehindTheServerCantKeepAFrozenShareLive() {
        // This phone's clock is 10 minutes slow, so now - updatedAt is negative.
        assertEquals(ShareStatus.LAST_SEEN,
            LiveLocationLogic.status(updatedAtMillis = 20 * minute, nowMillis = 10 * minute, receivedAgoMillis = 3 * minute, ended = false))
        assertEquals(ShareStatus.ENDED,
            LiveLocationLogic.status(updatedAtMillis = 20 * minute, nowMillis = 10 * minute, receivedAgoMillis = 16 * minute, ended = false))
    }

    @Test
    fun aShareTheServerHasntTimedYetIsLive() {
        assertEquals(ShareStatus.LIVE, LiveLocationLogic.status(null, 5 * minute, 0L, ended = false))
    }

    @Test
    fun lastSeenSaysAtLeastOneMinute() {
        assertEquals("Last seen 1 min ago", LiveLocationLogic.lastSeenText(30_000L))
        assertEquals("Last seen 7 min ago", LiveLocationLogic.lastSeenText(7 * minute + 59_000L))
    }

    // ---------------- expiry ----------------

    @Test
    fun expiryFromTheChosenDuration() {
        assertEquals(1_000L + 15 * minute, LiveLocationLogic.expiresAt(1_000L, 15))
        assertNull("until stopped", LiveLocationLogic.expiresAt(1_000L, null))
        assertFalse(LiveLocationLogic.isExpired(null, Long.MAX_VALUE))
        assertFalse(LiveLocationLogic.isExpired(10 * minute, 10 * minute - 1))
        assertTrue(LiveLocationLogic.isExpired(10 * minute, 10 * minute))
        assertEquals(listOf(15, 60, 240, null), LiveLocationLogic.DURATIONS)
    }

    @Test
    fun addTimeStaysWithinFourHoursFromNow() {
        val now = 100 * minute
        assertEquals(now + 30 * minute, LiveLocationLogic.addTime(now + 15 * minute, now, 15))
        assertEquals("capped", now + 240 * minute, LiveLocationLogic.addTime(now + 220 * minute, now, 60))
        assertNull("already 4 hours ahead", LiveLocationLogic.addTime(now + 240 * minute, now, 15))
        assertNull("until stopped", LiveLocationLogic.addTime(null, now, 15))
        assertNull("already over", LiveLocationLogic.addTime(now, now, 15))
    }

    // ---------------- adaptive interval ----------------

    @Test
    fun movingWhenFastOrFarStillAfterThreeStillFixes() {
        val start = fix()
        assertEquals(MotionMode.MOVING to 0, LiveLocationLogic.nextMode(MotionMode.STILL, 5, fix(speed = 1.4f), start))
        // About 22 m north.
        assertEquals(MotionMode.MOVING to 0, LiveLocationLogic.nextMode(MotionMode.STILL, 5, fix(lat = 53.5002), start))
        var mode = MotionMode.MOVING
        var still = 0
        repeat(2) {
            val next = LiveLocationLogic.nextMode(mode, still, fix(speed = 0.1f), start)
            mode = next.first; still = next.second
        }
        assertEquals("two still fixes aren't enough", MotionMode.MOVING, mode)
        assertEquals(MotionMode.STILL, LiveLocationLogic.nextMode(mode, still, fix(speed = 0.1f), start).first)
        assertEquals("first fix, no speed", MotionMode.MOVING, LiveLocationLogic.nextMode(MotionMode.MOVING, 0, fix(), null).first)
    }

    @Test
    fun movingAsksOftenAndPreciselyStillAsksRarelyAndCheaply() {
        val moving = LiveLocationLogic.specFor(MotionMode.MOVING)
        val still = LiveLocationLogic.specFor(MotionMode.STILL)
        assertTrue(moving.highAccuracy)
        assertEquals(10_000L, moving.intervalMillis)
        assertEquals(5_000L, moving.minIntervalMillis)
        assertFalse(still.highAccuracy)
        assertEquals(60_000L, still.intervalMillis)
        assertTrue(still.minDistanceM > moving.minDistanceM)
    }

    @Test
    fun writesAreThrottledAndAHeartbeatKeepsAStillShareLive() {
        assertTrue(LiveLocationLogic.shouldWrite(null, 0L))
        assertFalse(LiveLocationLogic.shouldWrite(1_000L, 5_999L))
        assertTrue(LiveLocationLogic.shouldWrite(1_000L, 6_000L))
        assertFalse(LiveLocationLogic.heartbeatDue(null, 100_000L))
        assertFalse(LiveLocationLogic.heartbeatDue(1_000L, 60_999L))
        assertTrue(LiveLocationLogic.heartbeatDue(1_000L, 61_000L))
        assertTrue("a heartbeat comes well before amber", LiveLocationLogic.HEARTBEAT_MILLIS < LiveLocationLogic.LIVE_MILLIS)
    }

    // ---------------- trail ----------------

    @Test
    fun theTrailKeepsAtMostAHundredPoints() {
        var trail = emptyList<TrailPoint>()
        for (i in 0 until 150) trail = LiveLocationLogic.addToTrail(trail, TrailPoint(53.5 + i * 0.001, -113.5, i * 1_000L))
        assertEquals(100, trail.size)
        assertEquals("the newest are kept", 149_000L, trail.last().atMillis)
        assertEquals(50_000L, trail.first().atMillis)
    }

    @Test
    fun theTrailKeepsOnlyTheLastThirtyMinutes() {
        val trail = listOf(TrailPoint(53.50, -113.5, 0L), TrailPoint(53.51, -113.5, 10 * minute))
        val after = LiveLocationLogic.addToTrail(trail, TrailPoint(53.52, -113.5, 31 * minute))
        assertEquals(listOf(10 * minute, 31 * minute), after.map { it.atMillis })
    }

    @Test
    fun aPointRightOnTopOfTheLastOneIsntAdded() {
        val trail = listOf(TrailPoint(53.5, -113.5, 0L))
        assertEquals(1, LiveLocationLogic.addToTrail(trail, TrailPoint(53.50001, -113.5, 5_000L)).size)
    }

    // ---------------- battery ----------------

    @Test
    fun oneFinalUpdateAtFivePercentWhenNotCharging() {
        assertTrue(LiveLocationLogic.batteryLowNow(5, charging = false, alreadySent = false))
        assertTrue(LiveLocationLogic.batteryLowNow(2, charging = false, alreadySent = false))
        assertFalse(LiveLocationLogic.batteryLowNow(6, charging = false, alreadySent = false))
        assertFalse("charging", LiveLocationLogic.batteryLowNow(3, charging = true, alreadySent = false))
        assertFalse("only once", LiveLocationLogic.batteryLowNow(3, charging = false, alreadySent = true))
        assertFalse("unknown", LiveLocationLogic.batteryLowNow(null, charging = false, alreadySent = false))
    }

    // ---------------- speed ----------------

    @Test
    fun speedBecomesAnActivityLabel() {
        assertEquals("Not moving", LiveLocationLogic.activityLabel(null))
        assertEquals("Not moving", LiveLocationLogic.activityLabel(0.3f))
        assertEquals("Walking · 4 km/h", LiveLocationLogic.activityLabel(1.2f))
        assertEquals("Running or cycling · 14 km/h", LiveLocationLogic.activityLabel(3.9f))
        assertEquals("Driving · 42 km/h", LiveLocationLogic.activityLabel(11.67f))
    }

    @Test
    fun distanceIsRoughlyRight() {
        // 0.001° of latitude is about 111 m.
        assertEquals(111.2, LiveLocationLogic.distanceM(53.5, -113.5, 53.501, -113.5), 0.5)
    }
}
