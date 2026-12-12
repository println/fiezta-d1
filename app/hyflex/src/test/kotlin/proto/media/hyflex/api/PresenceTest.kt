package proto.media.hyflex.api

import org.junit.Assert.assertEquals
import org.junit.Test

class PresenceTest {

    @Test
    fun aDetachedBrowserIsInTheBackgroundEvenWithFocus() {
        assertEquals(Presence.BACKGROUND, Presence.of(attached = false, focused = true))
    }

    @Test
    fun anAttachedBrowserWithoutFocusIsOnlyOnScreen() {
        assertEquals(Presence.ON_SCREEN, Presence.of(attached = true, focused = false))
    }

    @Test
    fun anAttachedBrowserWithFocusIsInTheForeground() {
        assertEquals(Presence.FOREGROUND, Presence.of(attached = true, focused = true))
    }
}
