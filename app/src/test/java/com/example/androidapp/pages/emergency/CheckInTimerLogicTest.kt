package com.example.androidapp.pages.emergency

import com.example.androidapp.data.EmergencyPendingRequest
import kotlinx.coroutines.awaitCancellation
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeoutOrNull
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

class CheckInTimerLogicTest {
    private val minute = 60_000L
    private val ends = 100 * minute
    private val fire = ends + 2 * minute
    private val timer = LocalTimer("u1", "t1", ServerClock(0, 0, 0, 1), endsAtMillis = ends)
    private fun server(state: String, endsAt: Long = ends, id: String = "t1") = ServerTimer(id, state, endsAt)
    private fun found(state: String, endsAt: Long = ends, cancelled: Boolean = false, id: String = "t1") =
        ServerAnswer.Found(server(state, endsAt, id), cancelled)

    // ---------------- durations ----------------

    @Test
    fun customTimesAreTenMinutesToTwelveHours() {
        assertEquals(10, CheckInTimerLogic.customMinutes("", "10"))
        assertEquals(90, CheckInTimerLogic.customMinutes("1", "30"))
        assertEquals(90, CheckInTimerLogic.customMinutes("", "90"))
        assertEquals(720, CheckInTimerLogic.customMinutes("12", " 0 "))
        listOf("" to "", "0" to "9", "" to "2", "12" to "1", "-1" to "90", "a" to "10", "1" to "x", "1.5" to "0", "99999999999" to "0")
            .forEach { (h, m) -> assertNull("$h h $m", CheckInTimerLogic.customMinutes(h, m)) }
    }

    @Test
    fun presetsAndExtensionsAreAllowed() {
        assertEquals(listOf(15, 30, 60), CheckInTimerLogic.PRESETS)
        assertEquals(listOf(15, 30, 60), CheckInTimerLogic.EXTENSIONS)
        assertTrue(CheckInTimerLogic.PRESETS.all { it in CheckInTimerLogic.MIN_MINUTES..CheckInTimerLogic.MAX_MINUTES })
    }

    @Test
    fun theTestTimerExistsOnlyInDebugBuilds() {
        val file = "java/com/example/androidapp/pages/emergency/CheckInTestTimer.kt"
        assertTrue(File("src/release/$file").readText().contains("val CHECK_IN_TEST_MINUTES: Int? = null"))
        assertTrue(File("src/debug/$file").readText().contains("val CHECK_IN_TEST_MINUTES: Int? = 2"))
        assertFalse(File("src/main/$file").exists())
        assertNull("not as a custom time either", CheckInTimerLogic.customMinutes("", "2"))
    }

    @Test
    fun noMoreThanTwelveHoursLeft() {
        val now = 1_000_000L
        assertTrue(CheckInTimerLogic.canExtend(now + 705 * minute, 15, now))
        assertFalse(CheckInTimerLogic.canExtend(now + 705 * minute + 1, 15, now))
        assertTrue("in the grace period it counts from now", CheckInTimerLogic.canExtend(now - minute, 60, now))
    }

    @Test
    fun timeLeftIsReadable() {
        assertEquals("1 h 05 min", CheckInTimerLogic.timeLeft(65 * minute))
        assertEquals("12 min", CheckInTimerLogic.timeLeft(12 * minute))
        assertEquals("9:59", CheckInTimerLogic.timeLeft(10 * minute - 1_000))
        assertEquals("0:01", CheckInTimerLogic.timeLeft(1))
        assertEquals("0:00", CheckInTimerLogic.timeLeft(-5_000))
    }

    // ---------------- the server's time ----------------

    private val clock = ServerClock(serverMillis = 1_000_000, elapsedMillis = 5_000, wallMillis = 900_000, bootCount = 7)

    @Test
    fun changingThePhonesClockDoesntMoveTheTimer() =
        assertEquals(1_060_000, clock.now(elapsedMillis = 65_000, wallMillis = 5, bootCount = 7))

    @Test
    fun afterARebootThePhonesClockIsUsedWithItsKnownError() {
        assertEquals(1_060_000, clock.now(elapsedMillis = 100, wallMillis = 960_000, bootCount = 8))
        assertEquals("already up longer than before", 1_060_000, clock.now(90_000, 960_000, bootCount = 8))
        assertEquals("boot count unreadable", 1_060_000, clock.now(100, 960_000, bootCount = -1))
    }

    // The case from manual test 5: frozen for 5:07, on the same boot.
    private val frozen = 307_000L

    @Test
    fun aRealRebootCountsTheTimeItWasOff() {
        // Started, off for 5:07, and 40 seconds into the next boot.
        val now = clock.now(elapsedMillis = 40_000, wallMillis = 900_000 + frozen, bootCount = 8)
        assertEquals(1_000_000 + frozen, now)
        assertTrue("there's only the phone's clock to go by", clock.agrees(40_000, 900_000 + frozen, bootCount = 8))
        assertTrue("overdue, so its text alarm goes off at once",
            CheckInTimerLogic.alarms(timer, fire + frozen).getValue(CheckInAlarm.TEXTS) <= fire + frozen)
    }

    @Test
    fun aFrozenPhoneIsNoticed() {
        assertFalse(clock.agrees(elapsedMillis = 65_000, wallMillis = 960_000 + frozen, bootCount = 7))
        assertEquals("which is why it's wrong about the time", 1_060_000, clock.now(65_000, 960_000 + frozen, bootCount = 7))
    }

    @Test
    fun aChangedClockIsNoticedBothWays() {
        fun agrees(drift: Long) = clock.agrees(65_000, 960_000 + drift, bootCount = 7)
        assertTrue(agrees(0))
        assertTrue(agrees(60_000))
        assertTrue(agrees(-60_000))
        assertFalse(agrees(60_001))
        assertFalse(agrees(-60_001))
    }

    @Test
    fun movingTheClockForwardCantSendTextsEarly() {
        val local = LocalTimer("u1", "t1", clock, endsAtMillis = 1_000_000 + 10 * minute)
        val now = clock.now(elapsedMillis = 65_000, wallMillis = 900_000 + 3_600_000, bootCount = 7)
        assertEquals(TextDecision.Wait(local.endsAtMillis), CheckInTimerLogic.decideTexts(local, "u1", ServerAnswer.Unreachable, now))
        assertEquals(local.fireAtMillis, CheckInTimerLogic.alarms(local, now)[CheckInAlarm.TEXTS])
    }

    @Test
    fun theEndTimeShownNeverDrifts() {
        // Ended 2 minutes after the start, so 4:56, not 5:01.
        assertEquals(900_000 + 2 * minute, clock.wallTime(1_000_000 + 2 * minute))
        assertEquals(900_000, clock.wallTime(1_000_000))
    }

    // ---------------- what the screen shows ----------------

    private fun view(local: LocalTimer? = timer, server: ServerTimer? = null, check: ServerCheck, agree: Boolean = true) =
        CheckInTimerLogic.view(local, server, check, agree)

    @Test
    fun noCountdownUntilTheServerHasAnswered() {
        assertEquals(TimerView.RUNNING_UNCHECKED, view(check = ServerCheck.CHECKING))
        assertEquals(TimerView.RUNNING_UNREACHABLE, view(check = ServerCheck.UNREACHABLE))
        assertEquals(TimerView.RUNNING, view(server = server(CheckInState.ACTIVE), check = ServerCheck.ANSWERED))
    }

    @Test
    fun noCountdownWhenThePhonesClocksDisagree() {
        assertEquals(TimerView.RUNNING_NO_COUNTDOWN,
            view(server = server(CheckInState.ACTIVE), check = ServerCheck.ANSWERED, agree = false))
        assertEquals("a frozen phone that can't ask", TimerView.RUNNING_UNREACHABLE, view(check = ServerCheck.UNREACHABLE, agree = false))
    }

    @Test
    fun whatTheServerSaysReplacesTheCountdown() {
        // After a reboot or a freeze: the saved copy still says running, then the server answers.
        ServerCheck.entries.forEach { check ->
            listOf(true, false).forEach { agree ->
                listOf(CheckInState.FIRED, CheckInState.FIRED_NO_RECIPIENTS, CheckInState.OWNER_INACTIVE, CheckInState.MISSED).forEach {
                    val synced = CheckInTimerLogic.synced(timer, server(it))
                    assertEquals("$it $check", TimerView.ENDED, view(synced, server(it), check, agree))
                }
            }
        }
        val checkedIn = CheckInTimerLogic.synced(timer, server(CheckInState.CHECKED_IN))
        assertEquals("checked in elsewhere", TimerView.START_FORM,
            view(checkedIn, server(CheckInState.CHECKED_IN), ServerCheck.ANSWERED))
        assertEquals("deleted", TimerView.START_FORM, view(CheckInTimerLogic.synced(timer, null), null, ServerCheck.ANSWERED))
    }

    @Test
    fun anUnconfirmedCheckInAlwaysShows() = ServerCheck.entries.forEach {
        assertEquals(TimerView.CHECK_IN_PENDING, view(timer.copy(checkedIn = true), server(CheckInState.ACTIVE), it))
    }

    @Test
    fun withNoTimerOnThisPhone() {
        assertEquals(TimerView.CHECKING, view(null, check = ServerCheck.CHECKING))
        assertEquals(TimerView.UNREACHABLE, view(null, check = ServerCheck.UNREACHABLE))
        assertEquals(TimerView.START_FORM, view(null, check = ServerCheck.ANSWERED))
        assertEquals("a start that isn't confirmed isn't a timer", TimerView.CHECKING,
            view(timer.copy(endsAtMillis = 0), check = ServerCheck.CHECKING))
    }

    @Test
    fun aTimerFromAnotherPhoneIsShownToo() {
        val other = server(CheckInState.ACTIVE, id = "t2")
        assertEquals(TimerView.RUNNING, view(null, other, ServerCheck.ANSWERED))
        assertEquals("even over an old one here", TimerView.RUNNING, view(timer.copy(state = CheckInState.FIRED), other, ServerCheck.ANSWERED))
        assertEquals(TimerView.RUNNING_UNREACHABLE, view(null, other, ServerCheck.UNREACHABLE))
    }

    // ---------------- rescheduling ----------------

    @Test
    fun alarmsAreSetEvenIfAskingTheServerFails() {
        val log = mutableListOf<String>()
        val failed = runCatching {
            runBlocking { CheckInTimerLogic.rescheduleAround({ log += "schedule" }) { log += "ask"; error("offline") } }
        }
        assertTrue(failed.isFailure)
        assertEquals(listOf("schedule", "ask", "schedule"), log)
    }

    @Test
    fun alarmsAreSetBeforeACheckThatNeverEnds() {
        var scheduled = 0
        runBlocking {
            withTimeoutOrNull(50) { CheckInTimerLogic.rescheduleAround({ scheduled++ }) { awaitCancellation() } }
        }
        assertEquals(2, scheduled)
    }

    @Test
    fun aFiredTimersTextsAreDueNowEvenIfThisPhoneThinksOtherwise() {
        val slow = fire - 5 * minute
        val fired = timer.copy(state = CheckInState.FIRED)
        assertEquals(slow, CheckInTimerLogic.alarms(fired, slow)[CheckInAlarm.TEXTS])
        assertEquals(TextDecision.Send, CheckInTimerLogic.decideTexts(fired, "u1", found(CheckInState.FIRED), slow))
        assertEquals("but a running one waits", fire, CheckInTimerLogic.alarms(timer, slow)[CheckInAlarm.TEXTS])
    }

    // ---------------- alarms ----------------

    @Test
    fun aNewTimerSetsAllThreeAlarms() = assertEquals(
        mapOf(CheckInAlarm.FIRST_REMINDER to ends - 5 * minute, CheckInAlarm.FINAL_REMINDER to ends, CheckInAlarm.TEXTS to fire),
        CheckInTimerLogic.alarms(timer, ends - 30 * minute))

    @Test
    fun aTwoMinuteTimerHasNoFiveMinuteReminder() = assertEquals(
        setOf(CheckInAlarm.FINAL_REMINDER, CheckInAlarm.TEXTS), CheckInTimerLogic.alarms(timer, ends - 2 * minute).keys)

    @Test
    fun pastRemindersArentSetButALateTextAlarmIs() = assertEquals(
        mapOf(CheckInAlarm.TEXTS to fire), CheckInTimerLogic.alarms(timer, fire + 5 * minute))

    @Test
    fun remindersAlreadyShownArentSetAgain() {
        assertEquals(setOf(CheckInAlarm.FINAL_REMINDER, CheckInAlarm.TEXTS),
            CheckInTimerLogic.alarms(timer.copy(remindersShown = 1), 0).keys)
        assertEquals(setOf(CheckInAlarm.TEXTS), CheckInTimerLogic.alarms(timer.copy(remindersShown = 2), 0).keys)
    }

    @Test
    fun noAlarmsWithoutARunningTimer() {
        listOf(timer.copy(checkedIn = true), timer.copy(endsAtMillis = 0), timer.copy(state = CheckInState.OWNER_INACTIVE),
            timer.copy(state = CheckInState.MISSED)).forEach { assertTrue("$it", CheckInTimerLogic.alarms(it, 0).isEmpty()) }
    }

    @Test
    fun noTextAlarmOnceDecidedOrOnAnotherPhone() {
        assertFalse(CheckInAlarm.TEXTS in CheckInTimerLogic.alarms(timer.copy(textsDone = true), 0))
        assertFalse(CheckInAlarm.TEXTS in CheckInTimerLogic.alarms(timer.copy(ownsTexts = false), 0))
    }

    @Test
    fun aPhoneSwitchedOnAfterFiringStillDecidesAboutTexts() {
        listOf(CheckInState.FIRED, CheckInState.FIRED_NO_RECIPIENTS).forEach {
            assertEquals(setOf(CheckInAlarm.TEXTS), CheckInTimerLogic.alarms(timer.copy(state = it), fire + minute).keys)
        }
    }

    // ---------------- reminders ----------------

    @Test
    fun eachReminderShowsOnceWhicheverAsksFirst() {
        fun show(now: Long, shown: Int = 0) = CheckInTimerLogic.reminderToShow(timer.copy(remindersShown = shown), now)
        assertEquals(0, show(ends - 6 * minute))
        assertEquals(1, show(ends - 5 * minute))
        assertEquals("the push, after the alarm showed it", 0, show(ends - 4 * minute, shown = 1))
        assertEquals(2, show(ends, shown = 1))
        assertEquals("a little early on this phone's estimate", 2, show(ends - 20_000, shown = 1))
        assertEquals(0, show(ends + minute, shown = 2))
        assertEquals("too late to matter", 0, show(fire, shown = 1))
    }

    @Test
    fun noReminderAfterACheckInOrWhenItHasEnded() {
        assertEquals(0, CheckInTimerLogic.reminderToShow(timer.copy(checkedIn = true), ends))
        assertEquals(0, CheckInTimerLogic.reminderToShow(timer.copy(state = CheckInState.FIRED), ends))
        assertEquals(0, CheckInTimerLogic.reminderToShow(timer.copy(endsAtMillis = 0), ends))
    }

    // ---------------- phone and server ----------------

    private fun decide(answer: ServerAnswer, now: Long = fire, local: LocalTimer = timer, uid: String? = "u1") =
        CheckInTimerLogic.decideTexts(local, uid, answer, now)

    @Test
    fun textsGoWhenTheServerSaysItsDueOrFired() {
        assertEquals(TextDecision.Send, decide(found(CheckInState.ACTIVE)))
        assertEquals(TextDecision.Send, decide(found(CheckInState.FIRED)))
        assertEquals("nobody could be alerted in the app", TextDecision.Send, decide(found(CheckInState.FIRED_NO_RECIPIENTS)))
        assertEquals("switched on hours later, alert still active", TextDecision.Send, decide(found(CheckInState.FIRED), fire + 300 * minute))
    }

    @Test
    fun noTextsWhenTheServerKnowsBetter() {
        listOf(found(CheckInState.CHECKED_IN), found(CheckInState.FIRED, cancelled = true), found(CheckInState.OWNER_INACTIVE),
            found(CheckInState.MISSED), found("something new"), found(CheckInState.ACTIVE, id = "t2"), ServerAnswer.NoTimer)
            .forEach { assertEquals("$it", TextDecision.DontSend, decide(it)) }
    }

    @Test
    fun anExtensionFromAnotherPhoneMovesTheAlarm() =
        assertEquals(TextDecision.Wait(ends + 15 * minute), decide(found(CheckInState.ACTIVE, ends + 15 * minute)))

    @Test
    fun withoutTheServerItTextsForUpToAnHour() {
        assertEquals(TextDecision.Send, decide(ServerAnswer.Unreachable))
        assertEquals(TextDecision.Send, decide(ServerAnswer.Unreachable, fire + 60 * minute))
        assertEquals(TextDecision.DontSend, decide(ServerAnswer.Unreachable, fire + 60 * minute + 1))
        assertEquals("never early", TextDecision.Wait(ends), decide(ServerAnswer.Unreachable, fire - 1))
    }

    @Test
    fun aCheckInHereStopsTheTextsWhateverTheServerSays() {
        val safe = timer.copy(checkedIn = true)
        listOf(ServerAnswer.Unreachable, found(CheckInState.ACTIVE), found(CheckInState.FIRED))
            .forEach { assertEquals(TextDecision.DontSend, decide(it, local = safe)) }
    }

    @Test
    fun noTextsForAnotherAccountPhoneOrTwice() {
        assertEquals(TextDecision.DontSend, decide(ServerAnswer.Unreachable, uid = null))
        assertEquals(TextDecision.DontSend, decide(found(CheckInState.FIRED), uid = "u2"))
        assertEquals(TextDecision.DontSend, decide(found(CheckInState.FIRED), local = timer.copy(ownsTexts = false)))
        assertEquals(TextDecision.DontSend, decide(found(CheckInState.FIRED), local = timer.copy(textsDone = true)))
        assertEquals("start not confirmed", TextDecision.DontSend, decide(ServerAnswer.Unreachable, local = timer.copy(endsAtMillis = 0)))
    }

    // ---------------- keeping up with the server ----------------

    @Test
    fun syncFollowsTheServer() {
        val moved = CheckInTimerLogic.synced(timer.copy(remindersShown = 2), server(CheckInState.ACTIVE, ends + 15 * minute))!!
        assertEquals(ends + 15 * minute, moved.endsAtMillis)
        assertEquals("reminded again", 0, moved.remindersShown)
        assertEquals(1, CheckInTimerLogic.synced(timer.copy(remindersShown = 1), server(CheckInState.ACTIVE))!!.remindersShown)
        val fired = CheckInTimerLogic.synced(timer, ServerTimer("t1", CheckInState.FIRED, ends, "u1_t1"))!!
        assertEquals(CheckInState.FIRED, fired.state)
        assertEquals("u1_t1", fired.eventId)
    }

    @Test
    fun syncForgetsATimerThatIsOver() {
        assertNull("checked in on another phone", CheckInTimerLogic.synced(timer, server(CheckInState.CHECKED_IN)))
        assertNull("deleted after a day", CheckInTimerLogic.synced(timer, null))
        assertNull("replaced", CheckInTimerLogic.synced(timer, server(CheckInState.ACTIVE, id = "t2")))
    }

    @Test
    fun aStartThatGotThroughIsPickedUpLater() {
        val unconfirmed = timer.copy(endsAtMillis = 0)
        assertEquals(unconfirmed, CheckInTimerLogic.synced(unconfirmed, null))
        val confirmed = CheckInTimerLogic.synced(unconfirmed, server(CheckInState.ACTIVE))!!
        assertEquals(ends, confirmed.endsAtMillis)
        assertTrue(confirmed.ownsTexts)
    }

    @Test
    fun thePhonesCopyLastsADay() {
        assertFalse(CheckInTimerLogic.expired(timer, fire + 24 * 60 * minute - 1))
        assertTrue(CheckInTimerLogic.expired(timer, fire + 24 * 60 * minute))
        assertFalse(CheckInTimerLogic.expired(timer.copy(endsAtMillis = 0), Long.MAX_VALUE))
    }

    // ---------------- the Send screen's current alert ----------------

    private val button = EmergencyPendingRequest("u1", "r1", listOf("a"), listOf("a"))

    @Test
    fun anUnfinishedAlertIsNeverReplaced() {
        fun allowed(current: EmergencyPendingRequest?) = CheckInTimerLogic.canTakeOver(current, "t1")
        assertFalse("unconfirmed, maybe retrying", allowed(button))
        assertFalse("texts not started", allowed(button.confirmed("active", 1)))
        assertFalse("being cancelled", allowed(button.confirmed("active", 1).copy(textsStarted = true, cancellationPending = true)))
        assertTrue(allowed(button.confirmed("active", 1).copy(textsStarted = true)))
        assertTrue(allowed(button.copy(smsContactIds = emptyList()).confirmed("cancelled", 1)))
        assertTrue(allowed(null))
        assertTrue("its own", allowed(button.copy(requestId = "t1")))
    }

    @Test
    fun aFiredTimerIsNeverRetryable() {
        val texted = timer.copy(textsStarted = true)
        val textsOnly = CheckInTimerLogic.sentRequest(texted, listOf("s1"), null, null)!!
        assertEquals(EmergencyPendingRequest.STATE_SMS_ONLY, textsOnly.state)
        val confirmed = CheckInTimerLogic.sentRequest(texted, listOf("s1"), listOf("a", "b"), "active")!!
        assertEquals("active", confirmed.state)
        assertEquals(2, confirmed.count)
        assertEquals("u1_t1", confirmed.eventId)
        listOf(textsOnly, confirmed).forEach {
            assertTrue(it.completed && it.textsStarted && it.isConsistent())
            assertEquals(AlertTrigger.CHECK_IN, it.trigger)
        }
        assertNotNull("in the app only", CheckInTimerLogic.sentRequest(timer, emptyList(), listOf("a"), "cancelled"))
        assertNull("nothing to show", CheckInTimerLogic.sentRequest(timer, emptyList(), null, null))
    }

    @Test
    fun theSpokenCancelPhraseOnlyStopsHiddenAlerts() {
        assertTrue(AlertTrigger.isHidden(AlertTrigger.COVER_GESTURE))
        assertTrue(AlertTrigger.isHidden(AlertTrigger.VOICE_DURESS))
        assertFalse(AlertTrigger.isHidden(AlertTrigger.CHECK_IN))
        assertFalse(AlertTrigger.isHidden(AlertTrigger.BUTTON))
    }

    // ---------------- wording ----------------

    @Test
    fun theTextMatchesTheServers() {
        assertEquals("I set a check-in timer and didn't check in as planned. Note: walking home\nPlease check on me.",
            CheckInTimerLogic.alertMessage(" walking home ", " Please check on me. "))
        assertEquals("I set a check-in timer and didn't check in as planned.\nPlease check on me. I need help.",
            CheckInTimerLogic.alertMessage("", null))
    }

    @Test
    fun aLongMessageIsShortenedWithoutSplittingAnEmoji() {
        val text = CheckInTimerLogic.alertMessage("n".repeat(200), "😀".repeat(500))
        assertTrue(text.length in 998..1000)
        assertTrue(text.contains("n".repeat(200)))
        assertFalse(text.last().isHighSurrogate())
    }

    @Test
    fun signingOutWarnsOnlyAboutThisAccountsRunningTimer() {
        fun warning(timer: LocalTimer?, uid: String? = "u1") = CheckInTimerLogic.signOutWarning(timer, uid)
        assertTrue(warning(timer)!!.contains("doesn't stop"))
        assertTrue(warning(timer.copy(checkedIn = true))!!.contains("isn't confirmed"))
        listOf(null, timer.copy(state = CheckInState.FIRED), timer.copy(endsAtMillis = 0)).forEach { assertNull("$it", warning(it)) }
        assertNull(warning(timer, uid = "u2"))
    }

    @Test
    fun refusalsAreExplained() {
        listOf("no_in_app_contact", "already_active", "busy", "changed", "too_long")
            .forEach { assertNotNull(it, CheckInTimerLogic.refusalMessage(it)) }
        assertNull(CheckInTimerLogic.refusalMessage("else"))
        assertNull(CheckInTimerLogic.refusalMessage(null))
    }
}
