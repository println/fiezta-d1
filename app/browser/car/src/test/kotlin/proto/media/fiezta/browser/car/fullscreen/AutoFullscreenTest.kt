package proto.media.fiezta.browser.car.fullscreen

import org.junit.Assert.assertEquals
import org.junit.Test

class AutoFullscreenTest {

    private var enabled = true
    private var requests = 0
    private val timers = mutableListOf<() -> Unit>()
    private val auto = AutoFullscreen(
        isEnabled = { enabled },
        currentUrl = { "https://site/watch" },
        request = { requests++ },
        scheduleAfter = { _, action -> timers.add(action) },
        log = {},
        onChanged = {}
    )

    private fun advance() {
        auto.onMedia("a", true, 1_000)
        auto.onMedia("a", true, 2_000)
    }

    private fun expireTimers() {
        val due = timers.toList()
        timers.clear()
        due.forEach { it() }
    }

    @Test
    fun mediaAdvancingWithoutForegroundDoesNotRequest() {
        advance()

        assertEquals(0, requests)
        assertEquals(AutoFullscreenState.WAITING, auto.state)
    }

    @Test
    fun foregroundArrivingAfterTheMediaRequestsOnce() {
        advance()
        auto.onPresence(true)
        auto.onMedia("a", true, 3_000)

        assertEquals(1, requests)
        assertEquals(AutoFullscreenState.REQUESTED, auto.state)
    }

    @Test
    fun mediaArrivingAfterTheForegroundRequests() {
        auto.onPresence(true)
        advance()

        assertEquals(1, requests)
    }

    @Test
    fun fullscreenConfirmsTheRequest() {
        auto.onPresence(true)
        advance()
        auto.onDisplay(true)
        expireTimers()

        assertEquals(AutoFullscreenState.ENTERED, auto.state)
    }

    @Test
    fun anUnconfirmedRequestExpiresAndTriesAgain() {
        auto.onPresence(true)
        advance()
        expireTimers()
        auto.onMedia("a", true, 3_000)
        auto.onMedia("a", true, 4_000)

        assertEquals(2, requests)
    }

    @Test
    fun tenFailuresOnThePageGiveUp() {
        auto.onPresence(true)
        repeat(10) { i ->
            auto.onMedia("a", true, i * 2_000L)
            auto.onMedia("a", true, i * 2_000L + 1_000)
            expireTimers()
        }

        assertEquals(AutoFullscreenState.GAVE_UP, auto.state)
    }

    @Test
    fun leavingFullscreenAfterTheUserActsDeclinesTheTrack() {
        auto.onPresence(true)
        advance()
        auto.onDisplay(true)
        auto.onUserAction()
        auto.onDisplay(false)
        auto.onMedia("a", true, 5_000)
        auto.onMedia("a", true, 6_000)

        assertEquals(1, requests)
    }

    @Test
    fun puttingTheVideoBackInFullscreenEndsTheDecline() {
        auto.onPresence(true)
        advance()
        auto.onDisplay(true)
        auto.onUserAction()
        auto.onDisplay(false)
        auto.onUserAction()
        auto.onDisplay(true)
        auto.onPresence(false)
        auto.onDisplay(false)
        auto.onPresence(true)
        auto.onMedia("a", true, 5_000)
        auto.onMedia("a", true, 6_000)

        assertEquals(2, requests)
    }

    @Test
    fun aTouchBeforeAnotherScreenTakesTheCarDoesNotDeclineTheVideo() {
        auto.onPresence(true)
        advance()
        auto.onDisplay(true)
        auto.onUserAction()
        auto.onFocusLost()
        auto.onDisplay(false)
        auto.onMedia("a", true, 5_000)
        auto.onMedia("a", true, 6_000)

        assertEquals(2, requests)
    }

    @Test
    fun fullscreenLostToAnotherScreenComesBackWithTheBrowser() {
        auto.onPresence(true)
        advance()
        auto.onDisplay(true)
        auto.onPresence(false)
        auto.onDisplay(false)
        auto.onPresence(true)
        auto.onMedia("a", true, 5_000)
        auto.onMedia("a", true, 6_000)

        assertEquals(2, requests)
    }

    @Test
    fun aTouchBeforeTheBrowserLosesTheScreenIsNotADecline() {
        auto.onPresence(true)
        advance()
        auto.onDisplay(true)
        auto.onUserAction()
        auto.onPresence(false)
        auto.onDisplay(false)
        auto.onPresence(true)
        auto.onMedia("a", true, 5_000)
        auto.onMedia("a", true, 6_000)

        assertEquals(2, requests)
    }

    @Test
    fun theUserActionIsConsumedByEnteringFullscreen() {
        auto.onPresence(true)
        advance()
        auto.onUserAction()
        auto.onDisplay(true)
        auto.onDisplay(false)
        auto.onMedia("a", true, 5_000)
        auto.onMedia("a", true, 6_000)

        assertEquals(2, requests)
    }

    @Test
    fun offForTheSiteNeverRequests() {
        enabled = false
        auto.onPresence(true)
        advance()

        assertEquals(0, requests)
        assertEquals(AutoFullscreenState.OFF, auto.state)
    }
}
