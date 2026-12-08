package proto.media.fiezta.browser.sitedata

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class SiteDataKeysTest {

    @Test
    fun `the site comes first, then the category and the name`() {
        assertEquals("youtube.com/pref.autofullscreen", SiteDataKeys.of("youtube.com", SiteKey.AUTO_FULLSCREEN))
        assertEquals("youtube.com/pref.fullscreen.native", SiteDataKeys.of("youtube.com", SiteKey.FULLSCREEN_NATIVE))
        assertEquals("youtube.com/pref.cover.position", SiteDataKeys.of("youtube.com", SiteKey.COVER_POSITION))
        assertEquals("youtube.com/learned.color", SiteDataKeys.of("youtube.com", SiteKey.COLOR))
    }

    @Test
    fun `every key of a site starts with its prefix and no other site's`() {
        val key = SiteDataKeys.of("youtube.com", SiteKey.DESKTOP)

        assertTrue(key.startsWith(SiteDataKeys.prefixOf("youtube.com")))
        assertFalse(key.startsWith(SiteDataKeys.prefixOf("tube.com")))
        assertFalse(SiteDataKeys.of("notyoutube.com", SiteKey.DESKTOP).startsWith(SiteDataKeys.prefixOf("youtube.com")))
    }

    @Test
    fun `the entry name drops the site`() {
        assertEquals("pref.adblock", SiteDataKeys.entryName("bbc.co.uk/pref.adblock"))
    }

    @Test
    fun `legacy site settings keep their meaning`() {
        assertEquals("youtube.com/pref.desktop", SiteDataKeys.fromLegacySiteSettings("desktop_youtube.com"))
        assertEquals("youtube.com/pref.adblock", SiteDataKeys.fromLegacySiteSettings("adblock_youtube.com"))
        assertNull(SiteDataKeys.fromLegacySiteSettings("something_else"))
    }

    @Test
    fun `a legacy site colour becomes a learned colour`() {
        assertEquals("twitch.tv/learned.color", SiteDataKeys.fromLegacySiteColor("twitch.tv"))
    }
}
