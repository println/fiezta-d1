package proto.media.fiezta.support.plugins.injection

import proto.media.fiezta.support.plugins.eventFeature
import proto.media.fiezta.support.plugins.model.CoreSpec
import proto.media.fiezta.support.plugins.model.FeatureSpec
import proto.media.fiezta.support.plugins.model.PageStage
import proto.media.fiezta.support.plugins.model.PluginEnv
import proto.media.fiezta.support.plugins.model.PluginPage
import proto.media.fiezta.support.plugins.model.ResolvedCore
import proto.media.fiezta.support.plugins.testManifest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class PluginResolverTest {

    private val pages = listOf(
        PluginPage("video", listOf("/watch?*")),
        PluginPage("shorts", listOf("/shorts/*")),
        PluginPage("home", listOf("/", "/?*"))
    )
    private val youtube = testManifest(
        "youtube",
        domains = listOf("youtube.com"),
        pages = pages,
        features = listOf(
            tweak("mobile-site", PluginEnv.BOTH),
            tweak("player-scroll", PluginEnv.CAR),
            FeatureSpec("unmute", listOf("video", "shorts"), "unmute-player.tweak.js", PageStage.LOADED),
            FeatureSpec("ad-skip", listOf("video"), "ad-prune.tweak.js", PageStage.COMMITTED, runsOnWholeSite = true),
            eventFeature("media-controls", listOf("video"), "video/media-controls.js"),
            eventFeature("fullscreen", listOf("video"), "video/fullscreen.js"),
            eventFeature("media-controls", listOf("shorts"), "shorts/media-controls.js"),
            eventFeature("wheel-navigation", listOf("home"), "list/wheel-navigation.js")
        ),
        core = listOf(
            CoreSpec(listOf("m.youtube.com"), listOf("core.common.js", "core.mobile.js")),
            CoreSpec(emptyList(), listOf("core.common.js", "core.desktop.js"))
        )
    )
    private val generic = testManifest("generic", features = listOf(eventFeature("media-controls", script = "media-controls.js")))
    private val resolver = PluginResolver(listOf(youtube, generic))

    private fun tweak(id: String, env: PluginEnv) = FeatureSpec(id, emptyList(), "$id.tweak.js", PageStage.COMMITTED, env = env)

    private fun eventScripts(url: String) = resolver.eventsFor(url).map { it.spec.script }

    @Test
    fun aPageRunsEveryEventFeatureDeclaredOnIt() {
        assertEquals(listOf("video/media-controls.js", "video/fullscreen.js"), eventScripts("https://m.youtube.com/watch?v=1"))
    }

    @Test
    fun theSameFeatureRunsItsOwnScriptOnEachPage() {
        assertEquals(listOf("shorts/media-controls.js"), eventScripts("https://www.youtube.com/shorts/abc"))
    }

    @Test
    fun aPageWithManyPathsMatchesAnyOfThem() {
        assertEquals(listOf("list/wheel-navigation.js"), eventScripts("https://m.youtube.com/"))
        assertEquals(listOf("list/wheel-navigation.js"), eventScripts("https://m.youtube.com/?app=m"))
    }

    @Test
    fun theResolvedFeatureNamesItsPage() {
        assertEquals(listOf("video", "video"), resolver.eventsFor("https://youtube.com/watch?v=1").map { it.pageId })
    }

    @Test
    fun aSitePageWithoutEventsFallsToTheNextPlugin() {
        assertEquals(listOf("media-controls.js"), eventScripts("https://m.youtube.com/feed/library"))
    }

    @Test
    fun anotherSiteFallsToTheUniversalPlugin() {
        assertEquals(listOf("media-controls.js"), eventScripts("https://example.com/"))
    }

    @Test
    fun theDomainCoversSubdomainsOnly() {
        assertTrue(PluginResolver(listOf(youtube)).eventsFor("https://notyoutube.com/watch?v=1").isEmpty())
    }

    @Test
    fun aFeatureWithoutPagesRunsOnTheWholeSite() {
        val tweaks = resolver.tweaksFor("https://m.youtube.com/feed/library", PluginEnv.CAR)
        assertEquals(listOf("mobile-site", "player-scroll"), tweaks.filter { it.pageId == "all" }.map { it.spec.id })
    }

    @Test
    fun aFeatureOnManyPagesIsOneGroupOnAnyOfThem() {
        listOf("https://m.youtube.com/watch?v=1", "https://m.youtube.com/shorts/a").forEach { url ->
            assertEquals("video+shorts", resolver.tweaksFor(url, PluginEnv.PHONE).single { it.spec.id == "unmute" }.pageId)
        }
    }

    @Test
    fun aFeatureShownOnAPageCanRunOnTheWholeSite() {
        val adSkip = resolver.tweaksFor("https://m.youtube.com/", PluginEnv.PHONE).single { it.spec.id == "ad-skip" }
        assertEquals("video", adSkip.pageId)
    }

    @Test
    fun tweaksFollowTheirEnvironment() {
        assertEquals(listOf("mobile-site", "ad-skip"), resolver.tweaksFor("https://m.youtube.com/", PluginEnv.PHONE).map { it.spec.id })
    }

    @Test
    fun coreIsTheFirstMatchingCoreOfEachPlugin() {
        assertEquals(
            listOf(ResolvedCore("youtube", "core.common.js"), ResolvedCore("youtube", "core.mobile.js")),
            resolver.coresFor("https://m.youtube.com/watch?v=1")
        )
        assertEquals(
            listOf(ResolvedCore("youtube", "core.common.js"), ResolvedCore("youtube", "core.desktop.js")),
            resolver.coresFor("https://www.youtube.com/watch?v=1")
        )
        assertEquals(emptyList<ResolvedCore>(), resolver.coresFor("https://example.com/"))
    }
}
