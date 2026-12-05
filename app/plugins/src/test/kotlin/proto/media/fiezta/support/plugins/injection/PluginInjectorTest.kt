package proto.media.fiezta.support.plugins.injection

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import proto.media.fiezta.support.plugins.activation.PluginSource
import proto.media.fiezta.support.plugins.contract.PluginFiles
import proto.media.fiezta.support.plugins.contract.PluginLog
import proto.media.fiezta.support.plugins.contract.PluginStateStore
import proto.media.fiezta.support.plugins.model.ActivationState
import proto.media.fiezta.support.plugins.model.PageStage
import proto.media.fiezta.support.plugins.model.PluginEnv
import java.io.File

class PluginInjectorTest {

    private val manifest = """
        {
          "manifest_version": 3, "id": "site", "version": 1, "default_locale": "en",
          "domains": ["site.com"],
          "core": [
            { "hosts": ["m.site.com"], "scripts": ["core.common.js", "core.mobile.js"] },
            { "hosts": ["www.site.com"], "scripts": ["core.common.js", "core.desktop.js"] }
          ],
          "features": [
            { "id": "controls", "script": "watch.events.js", "env": "car" },
            { "id": "tweak", "script": "a.tweak.js", "runAt": "start" }
          ]
        }
    """.trimIndent()

    private val messages = """
        { "name": { "message": "Site" }, "feature_controls": { "message": "Controls" }, "feature_tweak": { "message": "Tweak" } }
    """.trimIndent()

    private inner class FakeFiles : PluginFiles {
        override fun defaultIds() = listOf("site")
        override fun readDefault(pluginId: String, file: String) = when (file) {
            "manifest.json" -> manifest
            "locales/en/messages.json", "locales/pt_BR/messages.json" -> messages
            else -> if (file.startsWith("locales/")) throw java.io.FileNotFoundException(file) else "script:$file"
        }
        override fun readRuntime() = "runtime"
        override fun readPageBus() = "bus"
        override fun verifiedInstalledManifests(): Map<String, String> = emptyMap()
        override fun readInstalled(pluginId: String, file: String) = ""
        override fun install(pluginId: String, version: Int, from: File) = Unit
        override fun removeInstalled(pluginId: String) = false
    }

    private class MemoryStore : PluginStateStore {
        private var state = ActivationState(emptyList(), emptySet(), emptySet())
        override fun read() = state
        override fun write(state: ActivationState) {
            this.state = state
        }
    }

    private val allEvaluated = mutableListOf<String>()
    private val evaluated get() = allEvaluated.filterNot { it.startsWith(I18N) }

    private fun injector(env: PluginEnv, disabled: Set<String> = emptySet()): PluginInjector {
        val source = PluginSource(FakeFiles(), MemoryStore(), PluginLog.SILENT) { it() }
        return PluginInjector(
            evaluate = { allEvaluated += it; true },
            source = source,
            env = env,
            isRequirementMet = { _, _ -> true },
            isFeatureEnabled = { it.spec.id !in disabled },
            onEventsCleared = {},
            log = PluginLog.SILENT
        )
    }

    @Test
    fun busAndCoreComeBeforeTweaksAndEvents() {
        injector(PluginEnv.CAR).onPageStage(PageStage.COMMITTED, "https://m.site.com/watch?v=1")

        assertEquals(
            listOf("bus", "script:core.common.js", "script:core.mobile.js", "runtime", "script:watch.events.js", "script:a.tweak.js"),
            evaluated
        )
    }

    @Test
    fun coreRunsOncePerDocumentAndBusIsNotEvaluatedAgain() {
        val injector = injector(PluginEnv.CAR)
        injector.onPageStage(PageStage.COMMITTED, "https://m.site.com/watch?v=1")
        injector.onPageStage(PageStage.LOADED, "https://m.site.com/watch?v=1")
        injector.onPageStage(PageStage.ROUTE_CHANGED, "https://m.site.com/watch?v=2")

        assertEquals(1, evaluated.count { it == "script:core.mobile.js" })
        assertEquals(1, evaluated.count { it == "bus" })
    }

    @Test
    fun coreReachesThePhoneToo() {
        injector(PluginEnv.PHONE).onPageStage(PageStage.COMMITTED, "https://www.site.com/watch?v=1")

        assertEquals(listOf("bus", "script:core.common.js", "script:core.desktop.js", "script:a.tweak.js"), evaluated)
    }

    @Test
    fun aRouteThatStartsMatchingACoreInjectsItInTheSameDocument() {
        val injector = injector(PluginEnv.PHONE)
        injector.onPageStage(PageStage.COMMITTED, "https://other.com/")
        injector.onPageStage(PageStage.ROUTE_CHANGED, "https://m.site.com/")

        assertEquals(listOf("bus", "script:core.common.js", "script:core.mobile.js"), evaluated.filter { it.startsWith("bus") || it.contains("core") })
    }

    @Test
    fun thePageBusReachesAPageWithNoCoreSoItsScriptsCanSubscribe() {
        injector(PluginEnv.PHONE).onPageStage(PageStage.COMMITTED, "https://music.site.com/")

        assertEquals(listOf("bus", "script:a.tweak.js"), evaluated)
    }

    @Test
    fun aNewDocumentInjectsTheCoreAgain() {
        val injector = injector(PluginEnv.PHONE)
        injector.onPageStage(PageStage.COMMITTED, "https://m.site.com/")
        injector.onPageStage(PageStage.COMMITTED, "https://m.site.com/")

        assertEquals(2, evaluated.count { it == "script:core.mobile.js" })
    }

    @Test
    fun aDisabledFeatureDoesNotRun() {
        injector(PluginEnv.CAR, disabled = setOf("controls", "tweak")).onPageStage(PageStage.COMMITTED, "https://m.site.com/watch?v=1")

        assertEquals(listOf("bus", "script:core.common.js", "script:core.mobile.js"), evaluated)
    }

    @Test
    fun theMessagesOfAPluginReachThePageOncePerDocument() {
        injector(PluginEnv.CAR).onPageStage(PageStage.COMMITTED, "https://m.site.com/watch?v=1")

        val i18n = allEvaluated.filter { it.startsWith(I18N) }
        assertEquals(1, i18n.size)
        assertTrue(i18n.single().contains("Controls"))
    }

    private companion object {
        const val I18N = "window.fieztaI18n"
    }
}
