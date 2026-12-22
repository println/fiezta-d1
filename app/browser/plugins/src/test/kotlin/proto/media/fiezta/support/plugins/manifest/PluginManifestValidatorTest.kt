package proto.media.fiezta.support.plugins.manifest

import proto.media.fiezta.support.plugins.eventFeature
import proto.media.fiezta.support.plugins.model.CoreSpec
import proto.media.fiezta.support.plugins.model.FeatureSpec
import proto.media.fiezta.support.plugins.model.PluginManifest
import proto.media.fiezta.support.plugins.model.PluginOrigin
import proto.media.fiezta.support.plugins.model.PluginPage
import proto.media.fiezta.support.plugins.testManifest
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class PluginManifestValidatorTest {

    private val video = PluginPage("video", listOf("/watch?*"))

    private fun isValid(manifest: PluginManifest, origin: PluginOrigin = PluginOrigin.DEFAULT) =
        PluginManifestValidator.errors(manifest, origin).isEmpty()

    private fun youtube(
        id: String = "youtube",
        version: Int = 1,
        pages: List<PluginPage> = listOf(video),
        features: List<FeatureSpec> = listOf(eventFeature("controls", listOf("video")))
    ) = testManifest(id, version = version, domains = listOf("youtube.com"), pages = pages, features = features)

    @Test
    fun youtubeShapedManifestIsValid() {
        assertTrue(isValid(youtube(), PluginOrigin.INSTALLED))
    }

    @Test
    fun manifestWithOnlyACoreIsValid() {
        assertTrue(isValid(youtube(pages = emptyList(), features = emptyList()).copy(core = listOf(CoreSpec(emptyList(), listOf("core.js"))))))
    }

    @Test
    fun manifestWithNothingToRunIsInvalid() {
        assertFalse(isValid(youtube(pages = emptyList(), features = emptyList())))
    }

    @Test
    fun invalidIds() {
        listOf("../x", "YouTube", "", "a".repeat(33)).forEach { assertFalse(it, isValid(youtube(id = it))) }
    }

    @Test
    fun invalidVersionZero() {
        assertFalse(isValid(youtube(version = 0)))
    }

    @Test
    fun featureOnAnUnknownPageIsInvalid() {
        assertFalse(isValid(youtube(features = listOf(eventFeature("controls", listOf("shorts"))))))
    }

    @Test
    fun theSameFeatureTwiceOnOnePageIsInvalid() {
        val twice = listOf(eventFeature("controls", listOf("video"), "a.js"), eventFeature("controls", listOf("video"), "b.js"))
        assertFalse(isValid(youtube(features = twice)))
    }

    @Test
    fun theSameFeatureOnTwoPagesIsValid() {
        val shorts = PluginPage("shorts", listOf("/shorts/*"))
        val features = listOf(eventFeature("controls", listOf("video"), "a.js"), eventFeature("controls", listOf("shorts"), "b.js"))
        assertTrue(isValid(youtube(pages = listOf(video, shorts), features = features)))
    }

    @Test
    fun pagePathMustStartWithSlash() {
        assertFalse(isValid(youtube(pages = listOf(PluginPage("video", listOf("watch?*"))))))
    }

    @Test
    fun allIsReservedForTheWholeSite() {
        assertFalse(isValid(youtube(pages = listOf(PluginPage("all", listOf("/x"))), features = listOf(eventFeature("controls", listOf("all"))))))
    }

    @Test
    fun everyNameNeedsAMessageInTheDefaultLocale() {
        val manifest = youtube()
        assertFalse(isValid(manifest.copy(messages = manifest.messages - PluginManifest.pageNameKey("video"))))
        assertFalse(isValid(manifest.copy(messages = manifest.messages - PluginManifest.featureNameKey("controls"))))
        assertFalse(isValid(manifest.copy(messages = manifest.messages - PluginManifest.NAME_KEY)))
    }

    @Test
    fun installedPluginsMustDeclareDomains() {
        val universal = testManifest("generic")
        assertTrue(isValid(universal, PluginOrigin.DEFAULT))
        assertFalse(isValid(universal, PluginOrigin.INSTALLED))
    }

    @Test
    fun scriptNamesCannotEscapeThePluginFolder() {
        listOf("../events.js", "/events.js", "sub\\events.js").forEach {
            assertFalse(it, isValid(youtube(features = listOf(eventFeature("controls", listOf("video"), it)))))
        }
    }
}
