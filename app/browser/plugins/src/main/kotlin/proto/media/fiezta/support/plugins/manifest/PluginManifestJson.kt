package proto.media.fiezta.support.plugins.manifest

import proto.media.fiezta.support.plugins.model.CoreSpec
import proto.media.fiezta.support.plugins.model.FeatureOption
import proto.media.fiezta.support.plugins.model.FeatureSpec
import proto.media.fiezta.support.plugins.model.InvalidPluginException
import proto.media.fiezta.support.plugins.model.PageStage
import proto.media.fiezta.support.plugins.model.PluginEnv
import proto.media.fiezta.support.plugins.model.PluginManifest
import proto.media.fiezta.support.plugins.model.PluginOrigin
import proto.media.fiezta.support.plugins.model.PluginPage
import proto.media.fiezta.support.plugins.model.Requirement
import proto.media.fiezta.support.plugins.model.Rerun
import proto.media.fiezta.support.plugins.model.VoiceSpec
import org.json.JSONArray
import org.json.JSONException
import org.json.JSONObject

object PluginManifestJson {

    fun parse(text: String, origin: PluginOrigin, readFile: (String) -> String): PluginManifest {
        val manifest = try {
            parseUnchecked(text, readFile)
        } catch (e: JSONException) {
            throw InvalidPluginException("malformed manifest: ${e.message}")
        }
        val errors = PluginManifestValidator.errors(manifest, origin)
        if (errors.isNotEmpty()) {
            throw InvalidPluginException(errors.joinToString("; "))
        }
        return manifest
    }

    fun parseMessages(text: String): Map<String, String> = try {
        val json = JSONObject(text)
        json.keys().asSequence().associateWith { json.getJSONObject(it).getString("message") }
    } catch (e: JSONException) {
        throw InvalidPluginException("malformed messages: ${e.message}")
    }

    private fun parseUnchecked(text: String, readFile: (String) -> String): PluginManifest {
        val json = JSONObject(text)
        val manifestVersion = json.optInt("manifest_version", 0)
        if (manifestVersion != PluginManifest.MANIFEST_VERSION) {
            throw InvalidPluginException("manifest_version ${PluginManifest.MANIFEST_VERSION} is required, found $manifestVersion")
        }
        if (!json.has("id") || !json.has("version") || !json.has("default_locale")) {
            throw InvalidPluginException("manifest missing a required field")
        }
        val defaultLocale = json.getString("default_locale")
        return PluginManifest(
            id = json.getString("id"),
            version = json.getInt("version"),
            defaultLocale = defaultLocale,
            messages = readMessages(defaultLocale, readFile),
            domains = optStrings(json, "domains"),
            pages = optObjects(json, "pages").map(::parsePage),
            features = optObjects(json, "features").map(::parseFeature),
            core = optObjects(json, "core").map(::parseCore),
            voice = if (json.has("voice")) parseVoice(json.getJSONObject("voice")) else null,
            fallback = json.optBoolean("fallback", false)
        )
    }

    private fun readMessages(locale: String, readFile: (String) -> String): Map<String, String> {
        val file = PluginManifest.messagesFile(locale)
        val text = try {
            readFile(file)
        } catch (e: Exception) {
            throw InvalidPluginException("missing $file")
        }
        return parseMessages(text)
    }

    private fun parsePage(json: JSONObject): PluginPage =
        PluginPage(id = json.getString("id"), paths = jsonStrings(json.getJSONArray("paths")))

    private fun parseCore(json: JSONObject): CoreSpec =
        CoreSpec(hosts = optStrings(json, "hosts"), scripts = jsonStrings(json.getJSONArray("scripts")))

    private fun parseVoice(json: JSONObject): VoiceSpec = VoiceSpec(
        resource = if (json.has("resource")) json.getString("resource") else null,
        script = if (json.has("script")) json.getString("script") else null,
        searchEngineId = if (json.has("search")) json.getString("search") else null
    )

    private fun parseFeature(json: JSONObject): FeatureSpec {
        if (!json.has("id") || !json.has("script")) {
            throw InvalidPluginException("feature missing id or script")
        }
        return FeatureSpec(
            id = json.getString("id"),
            pages = optStrings(json, "pages"),
            script = json.getString("script"),
            runAt = if (json.has("runAt")) parseRunAt(json.getString("runAt")) else null,
            rerun = if (json.has("rerun")) parseRerun(json.getString("rerun")) else Rerun.LOAD,
            requires = if (json.has("requires")) parseRequirement(json.getString("requires")) else null,
            env = if (json.has("env")) parseEnv(json.getString("env")) else PluginEnv.BOTH,
            option = if (json.has("option")) parseOption(json.getJSONObject("option")) else null,
            runsOnWholeSite = parseRunsOn(json.optString("runsOn", "page"))
        )
    }

    private fun parseRunAt(value: String): PageStage = when (value) {
        "start" -> PageStage.COMMITTED
        "ready" -> PageStage.LOADED
        else -> PageStage.fromJs(value) ?: throw InvalidPluginException("invalid runAt: $value")
    }

    private fun parseRunsOn(value: String): Boolean = when (value) {
        "page" -> false
        "site" -> true
        else -> throw InvalidPluginException("invalid runsOn: $value")
    }

    private fun parseRerun(value: String): Rerun = when (value) {
        "load" -> Rerun.LOAD
        "urlChange" -> Rerun.URL_CHANGE
        else -> throw InvalidPluginException("invalid rerun: $value")
    }

    private fun parseRequirement(value: String): Requirement = when (value) {
        "adblock" -> Requirement.ADBLOCK
        else -> throw InvalidPluginException("invalid requires: $value")
    }

    private fun parseEnv(value: String): PluginEnv = when (value) {
        "car" -> PluginEnv.CAR
        "phone" -> PluginEnv.PHONE
        "both" -> PluginEnv.BOTH
        else -> throw InvalidPluginException("invalid env: $value")
    }

    private fun parseOption(json: JSONObject): FeatureOption = FeatureOption(
        key = if (json.has("key")) json.getString("key") else null,
        default = json.optBoolean("default", true)
    )

    private fun optObjects(json: JSONObject, name: String): List<JSONObject> =
        if (json.has(name)) json.getJSONArray(name).let { array -> (0 until array.length()).map { array.getJSONObject(it) } } else emptyList()

    private fun optStrings(json: JSONObject, name: String): List<String> =
        if (json.has(name)) jsonStrings(json.getJSONArray(name)) else emptyList()

    private fun jsonStrings(array: JSONArray): List<String> =
        (0 until array.length()).map { array.getString(it) }
}
