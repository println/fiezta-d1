package proto.media.fiezta.support.plugins.manifest

import proto.media.fiezta.support.plugins.model.InvalidPluginException
import proto.media.fiezta.support.plugins.model.PageStage
import proto.media.fiezta.support.plugins.model.PluginManifest
import proto.media.fiezta.support.plugins.model.PluginOrigin
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

class PluginManifestJsonTest {

    private val manifest = """
        {
          "manifest_version": 3, "id": "youtube", "version": 3, "default_locale": "en",
          "domains": ["youtube.com"],
          "pages": [{ "id": "video", "paths": ["/watch?*"] }],
          "features": [
            { "id": "mobile-site", "script": "mobile-site.tweak.js", "runAt": "start" },
            { "id": "controls", "pages": ["video"], "script": "video/controls.js", "env": "car" }
          ]
        }
    """.trimIndent()

    private val messages = """
        { "name": { "message": "YouTube" }, "page_video": { "message": "Video" },
          "feature_mobile-site": { "message": "Mobile site" }, "feature_controls": { "message": "Controls" } }
    """.trimIndent()

    private fun parse(text: String = manifest, files: Map<String, String> = mapOf("locales/en/messages.json" to messages, "locales/pt_BR/messages.json" to messages)) =
        PluginManifestJson.parse(text, PluginOrigin.DEFAULT) { files[it] ?: throw java.io.FileNotFoundException(it) }

    @Test
    fun namesComeFromTheDefaultLocale() {
        assertEquals("YouTube", parse().name)
    }

    @Test
    fun aFeatureWithoutRunAtIsAnEvent() {
        val features = parse().features.associateBy { it.id }
        assertTrue(features.getValue("controls").isEvent)
        assertEquals(PageStage.COMMITTED, features.getValue("mobile-site").runAt)
    }

    @Test
    fun aFeatureWithoutPagesRunsOnTheWholeSite() {
        assertEquals("all", parse().features.first { it.id == "mobile-site" }.placement)
    }

    @Test
    fun pageAddressIsTheDomainJoinedToThePath() {
        val youtube = parse()
        assertEquals(
            listOf("https://youtube.com/watch?*", "https://*.youtube.com/watch?*"),
            youtube.pagePatterns(youtube.pages.single())
        )
    }

    @Test
    fun withoutDomainsTheWholeSiteIsEverySite() {
        val generic = parse(manifest.replace("\"domains\": [\"youtube.com\"],", "").replace("\"pages\": [{ \"id\": \"video\", \"paths\": [\"/watch?*\"] }],", "").replace("\"pages\": [\"video\"], ", ""))
        assertEquals(listOf("*"), generic.siteWidePatterns())
    }

    @Test(expected = InvalidPluginException::class)
    fun anOlderManifestVersionIsRefused() {
        parse(manifest.replace("\"manifest_version\": 3", "\"manifest_version\": 2"))
    }

    @Test(expected = InvalidPluginException::class)
    fun theDefaultLocaleMustExist() {
        parse(files = emptyMap())
    }

    @Test(expected = InvalidPluginException::class)
    fun aMissingNameInTheDefaultLocaleIsRefused() {
        parse(files = mapOf("locales/en/messages.json" to messages.replace("\"name\": { \"message\": \"YouTube\" },", ""), "locales/pt_BR/messages.json" to messages))
    }

    @Test
    fun anyEnglishCanBeTheDefault() {
        val british = manifest.replace("\"default_locale\": \"en\"", "\"default_locale\": \"en_GB\"")
        assertEquals("YouTube", parse(text = british, files = mapOf("locales/en_GB/messages.json" to messages)).name)
    }

    @Test
    fun portugueseIsOptional() {
        assertEquals("YouTube", parse(files = mapOf("locales/en/messages.json" to messages)).name)
    }

    @Test(expected = InvalidPluginException::class)
    fun aPluginWithoutEnglishIsRefused() {
        parse(
            text = manifest.replace("\"default_locale\": \"en\"", "\"default_locale\": \"pt_BR\""),
            files = mapOf("locales/pt_BR/messages.json" to messages)
        )
    }

    @Test
    fun theBuiltInPluginsLoad() {
        val assets = File("../browser-core/src/main/assets/plugins")
        listOf("youtube", "generic").forEach { id ->
            val plugin = PluginManifestJson.parse(File(assets, "$id/manifest.json").readText(), PluginOrigin.DEFAULT) {
                File(assets, "$id/$it").readText()
            }
            assertEquals(id, plugin.id)
            plugin.features.forEach { assertTrue("$id/${it.script}", File(assets, "$id/${it.script}").exists()) }
        }
    }

    @Test
    fun theMessagesFolderSurvivesAapt() {
        assertFalse(PluginManifest.messagesFile("en").split('/').any { it.startsWith("_") })
    }

    @Test
    fun anUnknownPageNameStaysNull() {
        assertNull(parse().page("shorts"))
    }
}
