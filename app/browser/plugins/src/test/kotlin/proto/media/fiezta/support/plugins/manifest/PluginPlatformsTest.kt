package proto.media.fiezta.support.plugins.manifest

import proto.media.fiezta.support.plugins.eventFeature
import proto.media.fiezta.support.plugins.model.FeatureSpec
import proto.media.fiezta.support.plugins.model.PageStage
import proto.media.fiezta.support.plugins.model.PluginEnv
import proto.media.fiezta.support.plugins.testManifest
import org.junit.Assert.assertEquals
import org.junit.Test

class PluginPlatformsTest {

    private fun tweak(env: PluginEnv) = FeatureSpec("tweak", emptyList(), "a.tweak.js", PageStage.COMMITTED, env = env)

    private fun manifest(vararg features: FeatureSpec) = testManifest("id", features = features.toList())

    @Test
    fun eventsRunOnlyInCar() {
        assertEquals(PluginPlatforms(car = true, phone = false), PluginPlatforms.of(manifest(eventFeature("controls"))))
    }

    @Test
    fun phoneTweakRunsOnlyOnPhone() {
        assertEquals(PluginPlatforms(car = false, phone = true), PluginPlatforms.of(manifest(tweak(PluginEnv.PHONE))))
    }

    @Test
    fun bothTweakRunsOnBoth() {
        assertEquals(PluginPlatforms(car = true, phone = true), PluginPlatforms.of(manifest(tweak(PluginEnv.BOTH))))
    }

    @Test
    fun featuresAreCombined() {
        assertEquals(PluginPlatforms(car = true, phone = true), PluginPlatforms.of(manifest(eventFeature("controls"), tweak(PluginEnv.PHONE))))
    }

    @Test
    fun tweakEnvMapsToItsPlatforms() {
        assertEquals(PluginPlatforms(car = true, phone = false), PluginPlatforms.of(PluginEnv.CAR))
        assertEquals(PluginPlatforms(car = false, phone = true), PluginPlatforms.of(PluginEnv.PHONE))
        assertEquals(PluginPlatforms(car = true, phone = true), PluginPlatforms.of(PluginEnv.BOTH))
    }

    @Test
    fun manifestWithoutFeaturesRunsNowhere() {
        assertEquals(PluginPlatforms(car = false, phone = false), PluginPlatforms.of(manifest()))
    }
}
