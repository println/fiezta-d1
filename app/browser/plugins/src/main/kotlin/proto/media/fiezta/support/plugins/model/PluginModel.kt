package proto.media.fiezta.support.plugins.model

data class PluginManifest(
    val id: String,
    val version: Int,
    val defaultLocale: String,
    val messages: Map<String, String>,
    val domains: List<String> = emptyList(),
    val pages: List<PluginPage> = emptyList(),
    val features: List<FeatureSpec> = emptyList(),
    val core: List<CoreSpec> = emptyList(),
    val voice: VoiceSpec? = null,
    val fallback: Boolean = false
) {

    val name: String get() = messages[NAME_KEY].orEmpty()

    fun page(id: String): PluginPage? = pages.firstOrNull { it.id == id }

    fun siteWidePatterns(): List<String> =
        if (domains.isEmpty()) listOf("*") else domains.flatMap { listOf("https://$it/*", "https://*.$it/*") }

    fun pagePatterns(page: PluginPage): List<String> = page.paths.flatMap { path ->
        if (domains.isEmpty()) listOf("*://*$path") else domains.flatMap { listOf("https://$it$path", "https://*.$it$path") }
    }

    fun corePatterns(core: CoreSpec): List<String> =
        if (core.hosts.isEmpty()) siteWidePatterns() else core.hosts.map { "https://$it/*" }

    companion object {
        const val FILE_NAME = "manifest.json"
        const val MANIFEST_VERSION = 3
        const val NAME_KEY = "name"
        const val SITE_WIDE = "all"
        const val PAGE_SEPARATOR = "+"

        fun messagesFile(locale: String): String = "locales/$locale/messages.json"

        fun pageNameKey(pageId: String): String = "page_$pageId"

        fun featureNameKey(featureId: String): String = "feature_$featureId"
    }
}

data class PluginPage(val id: String, val paths: List<String>)

data class CoreSpec(val hosts: List<String>, val scripts: List<String>)

data class FeatureSpec(
    val id: String,
    val pages: List<String>,
    val script: String,
    val runAt: PageStage?,
    val rerun: Rerun = Rerun.LOAD,
    val requires: Requirement? = null,
    val env: PluginEnv = PluginEnv.BOTH,
    val option: FeatureOption? = null,
    val runsOnWholeSite: Boolean = false
) {
    val isEvent: Boolean get() = runAt == null

    val placement: String get() = pages.ifEmpty { listOf(PluginManifest.SITE_WIDE) }.joinToString(PluginManifest.PAGE_SEPARATOR)
}

data class FeatureOption(val key: String?, val default: Boolean)

data class VoiceSpec(val resource: String?, val script: String?, val searchEngineId: String?)

enum class Rerun { LOAD, URL_CHANGE }

enum class PluginOrigin { DEFAULT, INSTALLED }

data class LoadedManifest(val manifest: PluginManifest, val origin: PluginOrigin)

enum class Requirement { ADBLOCK }

enum class PluginEnv { CAR, PHONE, BOTH }

enum class CarEvent(val jsName: String) {
    LEFT("left"), RIGHT("right"), COMMIT("commit"),
    MEDIA_NEXT("mediaNext"), MEDIA_PREVIOUS("mediaPrevious"),
    MEDIA_SEEK_FORWARD("mediaSeekForward"), MEDIA_SEEK_BACKWARD("mediaSeekBackward"),
    MEDIA_PLAY_PAUSE("mediaPlayPause"),
    MEDIA_TOGGLE_FULLSCREEN("mediaToggleFullscreen"), MEDIA_ENTER_FULLSCREEN("mediaEnterFullscreen"), MEDIA_EXIT_FULLSCREEN("mediaExitFullscreen"),
    SEARCH("search")
}

data class ResolvedFeature(val pluginId: String, val pageId: String, val spec: FeatureSpec)

data class ResolvedCore(val pluginId: String, val script: String)

data class ActivationState(val order: List<String>, val seenDefaults: Set<String>, val removedDefaults: Set<String>)
