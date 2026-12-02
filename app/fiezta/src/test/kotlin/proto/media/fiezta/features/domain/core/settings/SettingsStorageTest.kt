package proto.media.fiezta.features.domain.core.settings

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class SettingsStorageTest {

    @Test
    fun `phone, car and bare hosts are the same site`() {
        assertEquals("youtube.com", SettingsStorage.domainKey("m.youtube.com"))
        assertEquals("youtube.com", SettingsStorage.domainKey("www.youtube.com"))
        assertEquals("youtube.com", SettingsStorage.domainKey("YouTube.com"))
    }

    @Test
    fun `null, empty and blank hosts have no site`() {
        assertNull(SettingsStorage.domainKey(null))
        assertNull(SettingsStorage.domainKey(""))
        assertNull(SettingsStorage.domainKey("   "))
    }

    @Test
    fun `any subdomain of a site shares its key`() {
        assertEquals("youtube.com", SettingsStorage.domainKey("music.youtube.com"))
        assertEquals("youtube.com", SettingsStorage.domainKey("www.m.youtube.com"))
        assertEquals("plex.tv", SettingsStorage.domainKey("app.plex.tv"))
    }

    @Test
    fun `multi-label public suffixes are not mistaken for the domain`() {
        assertEquals("globo.com.br", SettingsStorage.domainKey("g1.globo.com.br"))
        assertEquals("globo.com.br", SettingsStorage.domainKey("www.globo.com.br"))
        assertEquals("bbc.co.uk", SettingsStorage.domainKey("www.bbc.co.uk"))
    }

    @Test
    fun `hosts without a registrable domain keep their own key`() {
        assertEquals("localhost", SettingsStorage.domainKey("localhost"))
        assertEquals("192.168.0.1", SettingsStorage.domainKey("192.168.0.1"))
    }
}
