package proto.media.fiezta.support.plugins.manifest

import proto.media.fiezta.support.plugins.model.PluginManifest
import proto.media.fiezta.support.plugins.model.PluginOrigin
import proto.media.fiezta.support.plugins.voice.VoiceSearchUrl

object PluginManifestValidator {

    private val ID_PATTERN = Regex("^[a-z0-9][a-z0-9_-]{0,31}$")
    private val ENGLISH_LOCALE = Regex("^en(_[A-Z]{2})?$")
    private val DOMAIN_PATTERN = Regex("^[a-z0-9-]+(\\.[a-z0-9-]+)+$")

    fun errors(manifest: PluginManifest, origin: PluginOrigin): List<String> {
        val errors = mutableListOf<String>()

        if (!ID_PATTERN.matches(manifest.id)) {
            errors += "invalid id: ${manifest.id}"
        }
        if (manifest.version < 1) {
            errors += "version must be >= 1"
        }
        if (manifest.features.isEmpty() && manifest.core.isEmpty()) {
            errors += "manifest must have at least one feature or core"
        }
        if (!ENGLISH_LOCALE.matches(manifest.defaultLocale)) {
            errors += "default_locale must be English (en or en_XX): ${manifest.defaultLocale}"
        }
        errors += missingMessages(manifest)

        manifest.domains.filterNot(DOMAIN_PATTERN::matches).forEach { errors += "invalid domain: $it" }
        if (origin == PluginOrigin.INSTALLED) {
            if (manifest.domains.isEmpty()) errors += "installed plugins must declare domains"
            if (manifest.fallback) errors += "fallback is not allowed for installed plugins"
        }

        errors += voiceErrors(manifest)
        errors += pageErrors(manifest)
        errors += featureErrors(manifest)

        manifest.core.forEachIndexed { index, core ->
            if (core.scripts.isEmpty()) errors += "core $index: scripts must not be empty"
            core.scripts.filterNot(::isValidScriptName).forEach { errors += "core $index: invalid script name: $it" }
            core.hosts.filterNot(DOMAIN_PATTERN::matches).forEach { errors += "core $index: invalid host: $it" }
        }

        return errors
    }

    private fun missingMessages(manifest: PluginManifest): List<String> {
        val required = listOf(PluginManifest.NAME_KEY) +
            manifest.pages.map { PluginManifest.pageNameKey(it.id) } +
            manifest.features.map { PluginManifest.featureNameKey(it.id) }
        return required.distinct()
            .filter { manifest.messages[it].isNullOrBlank() }
            .map { "missing message in ${manifest.defaultLocale}: $it" }
    }

    private fun voiceErrors(manifest: PluginManifest): List<String> {
        val voice = manifest.voice ?: return emptyList()
        val errors = mutableListOf<String>()
        if ((voice.resource == null) == (voice.searchEngineId == null)) {
            errors += "voice must have exactly one of resource or search"
        }
        voice.resource?.let { resource ->
            if (!VoiceSearchUrl.isValidResource(resource)) {
                errors += "voice resource must start with / and hold one ${VoiceSearchUrl.SEARCH_TERMS}: $resource"
            }
            if (PluginDomain.of(manifest) == null) {
                errors += "voice resource needs a single domain"
            }
        }
        voice.script?.let { script ->
            if (!isValidScriptName(script)) errors += "invalid voice script name: $script"
            if (voice.resource == null) errors += "voice script needs a resource"
        }
        voice.searchEngineId?.let { id ->
            if (!ID_PATTERN.matches(id)) errors += "invalid voice search engine: $id"
        }
        return errors
    }

    private fun pageErrors(manifest: PluginManifest): List<String> {
        val errors = mutableListOf<String>()
        manifest.pages.groupBy { it.id }.filterValues { it.size > 1 }.keys.forEach { errors += "duplicate page: $it" }
        manifest.pages.forEach { page ->
            if (!ID_PATTERN.matches(page.id) || page.id == PluginManifest.SITE_WIDE) errors += "invalid page id: ${page.id}"
            if (page.paths.isEmpty()) errors += "page ${page.id}: paths must not be empty"
            page.paths.filterNot { it.startsWith("/") }.forEach { errors += "page ${page.id}: path must start with /: $it" }
        }
        return errors
    }

    private fun featureErrors(manifest: PluginManifest): List<String> {
        val errors = mutableListOf<String>()
        val pageIds = manifest.pages.map { it.id }.toSet()
        manifest.features.forEach { feature ->
            if (!ID_PATTERN.matches(feature.id)) errors += "invalid feature id: ${feature.id}"
            if (!isValidScriptName(feature.script)) errors += "feature ${feature.id}: invalid script name: ${feature.script}"
            feature.pages.filterNot(pageIds::contains).forEach { errors += "feature ${feature.id}: unknown page: $it" }
        }
        manifest.features
            .flatMap { feature -> feature.pages.ifEmpty { listOf(PluginManifest.SITE_WIDE) }.map { it to feature.id } }
            .groupBy { it }.filterValues { it.size > 1 }.keys
            .forEach { (page, feature) -> errors += "feature $feature appears twice on page $page" }
        return errors
    }

    private fun isValidScriptName(script: String): Boolean =
        script.isNotBlank() && !script.contains("..") && !script.startsWith("/") && !script.contains("\\")
}
