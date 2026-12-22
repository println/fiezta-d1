package proto.media.fiezta.support.plugins.injection

import proto.media.fiezta.support.plugins.manifest.UrlMatch
import proto.media.fiezta.support.plugins.model.FeatureSpec
import proto.media.fiezta.support.plugins.model.PluginEnv
import proto.media.fiezta.support.plugins.model.PluginManifest
import proto.media.fiezta.support.plugins.model.ResolvedCore
import proto.media.fiezta.support.plugins.model.ResolvedFeature

class PluginResolver(private val stack: List<PluginManifest>) {

    fun eventsFor(url: String): List<ResolvedFeature> =
        stack.asSequence()
            .map { plugin -> featuresOf(plugin, url).filter { it.spec.isEvent } }
            .firstOrNull { it.isNotEmpty() }
            .orEmpty()

    fun coresFor(url: String): List<ResolvedCore> = stack.flatMap { plugin ->
        val core = plugin.core.firstOrNull { core -> plugin.corePatterns(core).any { UrlMatch.matches(it, url) } }
        core?.scripts.orEmpty().map { ResolvedCore(plugin.id, it) }
    }

    fun tweaksFor(url: String, env: PluginEnv): List<ResolvedFeature> =
        stack.flatMap { plugin -> featuresOf(plugin, url) }
            .filter { !it.spec.isEvent && (it.spec.env == env || it.spec.env == PluginEnv.BOTH) }

    private fun featuresOf(plugin: PluginManifest, url: String): List<ResolvedFeature> =
        plugin.features
            .filter { feature -> patternsOf(plugin, feature).any { UrlMatch.matches(it, url) } }
            .map { ResolvedFeature(plugin.id, it.placement, it) }

    private fun patternsOf(plugin: PluginManifest, feature: FeatureSpec): List<String> =
        if (feature.pages.isEmpty() || feature.runsOnWholeSite) plugin.siteWidePatterns()
        else feature.pages.mapNotNull(plugin::page).flatMap(plugin::pagePatterns)
}
