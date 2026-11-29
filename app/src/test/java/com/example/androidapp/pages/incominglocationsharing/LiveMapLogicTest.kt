package com.example.androidapp.pages.incominglocationsharing

import com.example.androidapp.pages.locationsharing.LiveLocationLogic
import com.example.androidapp.pages.locationsharing.ShareStatus
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class LiveMapLogicTest {
    private val home = Point(53.5461, -113.4938)

    // ---------------- marker interpolation ----------------

    @Test
    fun theMarkerMovesSmoothlyFromTheOldPositionToTheNew() {
        val to = Point(53.5561, -113.4838)
        assertEquals(home, LiveMapLogic.interpolate(home, to, 0f))
        assertEquals(to, LiveMapLogic.interpolate(home, to, 1f))
        val half = LiveMapLogic.interpolate(home, to, 0.5f)
        assertEquals(53.5511, half.lat, 1e-9)
        assertEquals(-113.4888, half.lng, 1e-9)
        assertEquals("clamped", to, LiveMapLogic.interpolate(home, to, 1.7f))
    }

    @Test
    fun acrossTheDateLineItGoesTheShortWay() {
        val mid = LiveMapLogic.interpolate(Point(0.0, 179.0), Point(0.0, -179.0), 0.5f)
        assertEquals(180.0, kotlin.math.abs(mid.lng), 1e-9)
    }

    @Test
    fun bearingTakesTheShortestTurnIncludingAcrossNorth() {
        assertEquals(0f, LiveMapLogic.interpolateBearing(359f, 1f, 0.5f), 1e-4f)
        assertEquals(1f, LiveMapLogic.interpolateBearing(359f, 1f, 1f), 1e-4f)
        assertEquals(359.5f, LiveMapLogic.interpolateBearing(359f, 1f, 0.25f), 1e-4f)
        assertEquals(359.5f, LiveMapLogic.interpolateBearing(1f, 358f, 0.5f), 1e-4f)
        assertEquals(135f, LiveMapLogic.interpolateBearing(90f, 180f, 0.5f), 1e-4f)
        assertEquals("never negative", 355f, LiveMapLogic.interpolateBearing(10f, 340f, 0.5f), 1e-4f)
    }

    // ---------------- geometry ----------------

    @Test
    fun theHeadingConePointsTheWayTheyreGoing() {
        val cone = LiveMapLogic.headingCone(home, bearingDeg = 0f, lengthM = 60.0, spreadDeg = 25f, steps = 6)
        assertEquals(8, cone.size)
        assertEquals(home, cone.first())
        // Facing north: every arc point is north of the centre and about 60 m away.
        for (point in cone.drop(1)) {
            assertTrue(point.lat > home.lat)
            assertEquals(60.0, LiveLocationLogic.distanceM(home.lat, home.lng, point.lat, point.lng), 0.5)
        }
        val middle = cone[4]
        assertEquals("straight ahead", home.lng, middle.lng, 1e-6)
    }

    @Test
    fun showBothFitsBothPositionsWithRoomAround() {
        val me = Point(53.5000, -113.6000)
        val box = LiveMapLogic.boundsFor(listOf(home, me))!!
        assertTrue(box.south <= me.lat && box.north >= home.lat)
        assertTrue(box.west <= me.lng && box.east >= home.lng)
    }

    @Test
    fun showBothDoesntZoomIntoTheStreetWhenYoureTogether() {
        val box = LiveMapLogic.boundsFor(listOf(home, home), minSpanM = 200.0)!!
        val height = LiveLocationLogic.distanceM(box.south, home.lng, box.north, home.lng)
        val width = LiveLocationLogic.distanceM(home.lat, box.west, home.lat, box.east)
        assertEquals(200.0, height, 1.0)
        assertEquals(200.0, width, 1.0)
        assertNull(LiveMapLogic.boundsFor(emptyList()))
    }

    // ---------------- trail ----------------

    @Test
    fun olderTrailSegmentsFadeButNeverDisappear() {
        val alphas = LiveMapLogic.trailAlphas(5, minAlpha = 0.2f)
        assertEquals(5, alphas.size)
        assertEquals(0.2f, alphas.first(), 1e-6f)
        assertEquals(1f, alphas.last(), 1e-6f)
        assertTrue(alphas.zipWithNext().all { (a, b) -> a < b })
        assertEquals(listOf(1f), LiveMapLogic.trailAlphas(1))
        assertTrue(LiveMapLogic.trailAlphas(0).isEmpty())
    }

    // ---------------- avatar, sheet, address ----------------

    @Test
    fun initialsFromTheName() {
        assertEquals("RM", LiveMapLogic.initials("Rahil Mehta"))
        assertEquals("MU", LiveMapLogic.initials("mum"))
        assertEquals("AC", LiveMapLogic.initials("  Ana  de la Cruz "))
        assertEquals("?", LiveMapLogic.initials("   "))
    }

    @Test
    fun yourNameIsTheProfileNameThenTheAccountNameThenTheEmail() {
        assertEquals("rahil", LiveMapLogic.nameFor(" rahil ", "Rahil M", "r@x.com"))
        assertEquals("Rahil M", LiveMapLogic.nameFor("  ", "Rahil M", "r@x.com"))
        assertEquals("rahil.m", LiveMapLogic.nameFor(null, null, "rahil.m@example.com"))
        // Nothing usable: no name, so the avatar shows a person icon and never "YO".
        assertNull(LiveMapLogic.nameFor(null, "", null))
        assertNull(LiveMapLogic.nameFor("", " ", "@example.com"))
    }

    @Test
    fun aLiveMarkerIsColouredWithARingTealForYourOwn() {
        assertEquals(MarkerStyle(MarkerLook.PERSON, ring = true), LiveMapLogic.markerStyle(ShareStatus.LIVE, isMe = false))
        assertEquals(MarkerStyle(MarkerLook.OWN, ring = true), LiveMapLogic.markerStyle(ShareStatus.LIVE, isMe = true))
    }

    @Test
    fun lastSeenIsDimmedWithNoRingAndEndedHasNoMarker() {
        assertEquals(MarkerStyle(MarkerLook.DIMMED, ring = false), LiveMapLogic.markerStyle(ShareStatus.LAST_SEEN, isMe = false))
        assertNull(LiveMapLogic.markerStyle(ShareStatus.ENDED, isMe = false))
        assertNull(LiveMapLogic.markerStyle(ShareStatus.ENDED, isMe = true))
        // Before a share starts, your own marker is still your colour, just without the ring.
        assertEquals(MarkerStyle(MarkerLook.OWN, ring = false), LiveMapLogic.OWN_PREVIEW)
    }

    @Test
    fun noAvatarColourIsGreySoOnlyLastSeenLooksGrey() {
        LiveMapLogic.AVATAR_COLORS.forEach { argb ->
            val channels = listOf((argb shr 16) and 0xFF, (argb shr 8) and 0xFF, argb and 0xFF)
            assertTrue("0x${argb.toString(16)} is grey", channels.max() - channels.min() >= 0x40)
        }
        // Every key gets a colour from the list, the same one each time.
        listOf("", "uid-a", "uid-b", "x".repeat(200)).forEach {
            assertEquals(LiveMapLogic.avatarColorIndex(it), LiveMapLogic.avatarColorIndex(it))
            assertTrue(LiveMapLogic.avatarColorIndex(it) in LiveMapLogic.AVATAR_COLORS.indices)
        }
    }

    @Test
    fun theSheetSettlesOnTheNearestStopOrOneStopInAFling() {
        val anchors = mapOf(SheetStop.FULL to 100f, SheetStop.HALF to 800f, SheetStop.PEEK to 1500f)
        assertEquals(SheetStop.HALF, LiveMapLogic.settle(700f, 0f, anchors))
        assertEquals(SheetStop.PEEK, LiveMapLogic.settle(1300f, 200f, anchors))
        assertEquals("fling up from below half", SheetStop.HALF, LiveMapLogic.settle(1200f, -3000f, anchors))
        assertEquals("fling up from above half", SheetStop.FULL, LiveMapLogic.settle(700f, -3000f, anchors))
        assertEquals("fling down", SheetStop.PEEK, LiveMapLogic.settle(900f, 3000f, anchors))
        assertEquals("fling down at the bottom", SheetStop.PEEK, LiveMapLogic.settle(1500f, 3000f, anchors))
        assertEquals("fling up at the top", SheetStop.FULL, LiveMapLogic.settle(100f, -3000f, anchors))
    }

    @Test
    fun theAddressIsLookedUpOnlyAfterMovingAndNotTooOften() {
        assertTrue("first time", LiveMapLogic.geocodeDue(null, null, home, 0L))
        val far = Point(53.5471, -113.4938)
        assertFalse("too soon", LiveMapLogic.geocodeDue(home, 0L, far, 29_999L))
        assertTrue(LiveMapLogic.geocodeDue(home, 0L, far, 30_000L))
        assertFalse("hasn't moved", LiveMapLogic.geocodeDue(home, 0L, Point(53.54612, -113.4938), 60_000L))
    }

    // ---------------- sheet texts ----------------

    @Test
    fun sheetTexts() {
        assertEquals("Updated just now", LiveMapLogic.updatedText(3_000L))
        assertEquals("Updated 12 s ago", LiveMapLogic.updatedText(12_400L))
        assertEquals("Updated 3 min ago", LiveMapLogic.updatedText(200_000L))
        assertEquals("a clock a little ahead", "Updated just now", LiveMapLogic.updatedText(-5_000L))
        assertEquals("350 m from you", LiveMapLogic.distanceText(347.0))
        assertEquals("2.4 km from you", LiveMapLogic.distanceText(2_412.0))
        assertEquals("38 km from you", LiveMapLogic.distanceText(37_600.0))
        assertEquals("Battery 40%", LiveMapLogic.batteryText(40, charging = false, low = false))
        assertEquals("Battery 40% · charging", LiveMapLogic.batteryText(40, charging = true, low = false))
        assertEquals("Battery 4% · very low", LiveMapLogic.batteryText(4, charging = false, low = true))
        assertNull(LiveMapLogic.batteryText(null, charging = false, low = false))
    }

    @Test
    fun showBothSkipsMyOwnFixWhenItsOnlyApproximate() {
        val me = Point(53.5470, -113.4930)
        assertEquals(listOf(home, me), LiveMapLogic.fitPoints(listOf(home), me, myAccuracyM = 30.0))
        assertEquals("no accuracy given", listOf(home, me), LiveMapLogic.fitPoints(listOf(home), me, myAccuracyM = null))
        assertEquals("worse than 1 km", listOf(home), LiveMapLogic.fitPoints(listOf(home), Point(51.0, -114.0), myAccuracyM = 15_000.0))
        assertEquals(listOf(home), LiveMapLogic.fitPoints(listOf(home), null, myAccuracyM = null))
    }

    @Test
    fun theBoundsAreFromPositionsOnlyNeverTheAccuracyCircle() {
        // A coarse own fix is dropped, so the box is the sharer's 200 m minimum, not all of Alberta.
        val points = LiveMapLogic.fitPoints(listOf(home), Point(51.0, -114.0), myAccuracyM = 15_000.0)
        val box = LiveMapLogic.boundsFor(points)!!
        val height = LiveLocationLogic.distanceM(box.south, home.lng, box.north, home.lng)
        assertEquals(200.0, height, 1.0)
        assertTrue(box.south < home.lat && box.north > home.lat)
    }
}
