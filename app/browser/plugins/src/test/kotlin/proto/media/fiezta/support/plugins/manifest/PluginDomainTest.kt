package proto.media.fiezta.support.plugins.manifest

import proto.media.fiezta.support.plugins.testManifest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class PluginDomainTest {

    @Test
    fun aSingleDomainIsThePluginDomain() {
        assertEquals("youtube.com", PluginDomain.of(testManifest("plugin", domains = listOf("youtube.com"))))
    }

    @Test
    fun twoDomainsHaveNoSingleDomain() {
        assertNull(PluginDomain.of(testManifest("plugin", domains = listOf("youtube.com", "vimeo.com"))))
    }

    @Test
    fun aPluginWithoutDomainsHasNoDomain() {
        assertNull(PluginDomain.of(testManifest("plugin")))
    }
}
