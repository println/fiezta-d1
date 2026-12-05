package proto.media.fiezta.support.plugins.manifest

import proto.media.fiezta.support.plugins.model.FeatureSpec
import proto.media.fiezta.support.plugins.model.PluginEnv
import proto.media.fiezta.support.plugins.model.PluginManifest

data class PluginPlatforms(val car: Boolean, val phone: Boolean) {

    companion object {
        private val CAR_ONLY = PluginPlatforms(car = true, phone = false)

        fun of(manifest: PluginManifest): PluginPlatforms {
            val platforms = manifest.features.map(::of)
            return PluginPlatforms(car = platforms.any { it.car }, phone = platforms.any { it.phone })
        }

        fun of(feature: FeatureSpec): PluginPlatforms = if (feature.isEvent) CAR_ONLY else of(feature.env)

        fun of(env: PluginEnv): PluginPlatforms = PluginPlatforms(
            car = env == PluginEnv.CAR || env == PluginEnv.BOTH,
            phone = env == PluginEnv.PHONE || env == PluginEnv.BOTH
        )
    }
}
