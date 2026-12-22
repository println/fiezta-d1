package proto.media.fiezta.support.plugins

import proto.media.fiezta.support.plugins.model.CoreSpec
import proto.media.fiezta.support.plugins.model.FeatureSpec
import proto.media.fiezta.support.plugins.model.PluginManifest
import proto.media.fiezta.support.plugins.model.PluginPage
import proto.media.fiezta.support.plugins.model.VoiceSpec

fun testManifest(
    id: String,
    name: String = id,
    version: Int = 1,
    domains: List<String> = emptyList(),
    pages: List<PluginPage> = emptyList(),
    features: List<FeatureSpec> = listOf(eventFeature("controls", script = "$id.events.js")),
    core: List<CoreSpec> = emptyList(),
    voice: VoiceSpec? = null,
    fallback: Boolean = false
) = PluginManifest(
    id = id,
    version = version,
    defaultLocale = "en",
    messages = messagesFor(name, pages, features),
    domains = domains,
    pages = pages,
    features = features,
    core = core,
    voice = voice,
    fallback = fallback
)

fun eventFeature(id: String, pages: List<String> = emptyList(), script: String = "$id.js") =
    FeatureSpec(id = id, pages = pages, script = script, runAt = null)

private fun messagesFor(name: String, pages: List<PluginPage>, features: List<FeatureSpec>): Map<String, String> =
    mapOf(PluginManifest.NAME_KEY to name) +
        pages.associate { PluginManifest.pageNameKey(it.id) to it.id } +
        features.associate { PluginManifest.featureNameKey(it.id) to it.id }
