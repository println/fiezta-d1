package proto.media.fiezta.browser.permissions

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class MicrophoneAccessTest {

    @Test
    fun storedPermissionAnswersWithoutAsking() {
        assertEquals(true, MicrophoneAccess.storedAnswer(SitePermission.ALLOWED))
        assertEquals(false, MicrophoneAccess.storedAnswer(SitePermission.DENIED))
    }

    @Test
    fun askPermissionNeedsThePrompt() {
        assertNull(MicrophoneAccess.storedAnswer(SitePermission.ASK))
    }

    @Test
    fun alwaysGrantsAndRemembersAllowed() {
        assertTrue(MicrophoneAccess.isGranted(MicrophoneChoice.ALWAYS))
        assertEquals(SitePermission.ALLOWED, MicrophoneAccess.toRemember(MicrophoneChoice.ALWAYS))
    }

    @Test
    fun onceGrantsWithoutRemembering() {
        assertTrue(MicrophoneAccess.isGranted(MicrophoneChoice.ONCE))
        assertNull(MicrophoneAccess.toRemember(MicrophoneChoice.ONCE))
    }

    @Test
    fun denyRefusesAndRemembersDenied() {
        assertFalse(MicrophoneAccess.isGranted(MicrophoneChoice.DENY))
        assertEquals(SitePermission.DENIED, MicrophoneAccess.toRemember(MicrophoneChoice.DENY))
    }

    @Test
    fun noAnswerRefusesWithoutRemembering() {
        assertFalse(MicrophoneAccess.isGranted(null))
        assertNull(MicrophoneAccess.toRemember(null))
    }
}
