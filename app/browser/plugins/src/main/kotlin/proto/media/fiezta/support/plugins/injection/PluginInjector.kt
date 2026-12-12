package proto.media.fiezta.support.plugins.injection

import proto.media.fiezta.support.plugins.activation.PluginSource
import proto.media.fiezta.support.plugins.contract.PluginLog
import proto.media.fiezta.support.plugins.contract.PluginPageListener
import proto.media.fiezta.support.plugins.model.CarEvent
import proto.media.fiezta.support.plugins.model.PageStage
import proto.media.fiezta.support.plugins.model.PageVisibility
import proto.media.fiezta.support.plugins.model.PluginEnv
import proto.media.fiezta.support.plugins.model.Requirement
import proto.media.fiezta.support.plugins.model.Rerun
import proto.media.fiezta.support.plugins.model.ResolvedFeature

class PluginInjector(
    private val evaluate: (String) -> Boolean,
    private val source: PluginSource,
    private val env: PluginEnv,
    private val isRequirementMet: (Requirement, String) -> Boolean,
    private val isFeatureEnabled: (ResolvedFeature) -> Boolean,
    private val onEventsCleared: () -> Unit,
    private val log: PluginLog
) : PluginPageListener {

    private var activeEvents: List<ResolvedFeature> = emptyList()
    private val messagesInjectedThisDocument = mutableSetOf<String>()
    private val coresInjectedThisDocument = mutableSetOf<Pair<String, String>>()
    private var pageBusInjectedThisDocument = false
    private var handlers: Set<String> = emptySet()
    private var voiceSearchContext: VoiceSearchContext? = null
    private val tweaksRunThisLoad = mutableSetOf<ResolvedFeature>()
    private val lastUrlRunForTweak = mutableMapOf<ResolvedFeature, String>()

    fun onPageStage(stage: PageStage, url: String?) {
        when (stage) {
            PageStage.COMMITTED -> beginDocument(url)
            PageStage.ROUTE_CHANGED -> enterRoute(url)
            else -> {
                injectCores(url)
                updateEvents(url)
                runTweaks(url, stage)
            }
        }
    }

    fun onStackChanged(url: String?) {
        injectCores(url)
        updateEvents(url)
    }

    fun onPageVisibilityChanged(visibility: PageVisibility) {
        if (PAGE_VISIBILITY_EVENT !in handlers) return
        evaluate("fiezta.dispatch('$PAGE_VISIBILITY_EVENT', '${visibility.jsName}');")
    }

    fun onViewDestroyed() {
        handlers = emptySet()
        activeEvents = emptyList()
    }

    private fun beginDocument(url: String?) {
        tweaksRunThisLoad.clear()
        lastUrlRunForTweak.clear()
        coresInjectedThisDocument.clear()
        messagesInjectedThisDocument.clear()
        pageBusInjectedThisDocument = false
        handlers = emptySet()
        activeEvents = emptyList()
        injectCores(url)
        updateEvents(url)
        publishVoiceSearchContext()
        runTweaks(url, PageStage.COMMITTED)
    }

    private fun enterRoute(url: String?) {
        injectCores(url)
        updateEvents(url)
        runTweaks(url, PageStage.ROUTE_CHANGED)
        runTweaks(url, PageStage.LOADED)
    }

    fun search(pluginId: String, script: String, query: String) {
        if (activeEvents.isEmpty()) evaluate(source.runtime())
        log.debug("voice script -> $pluginId/$script")
        evaluatePluginScript(pluginId, script)
        evaluate("fiezta.dispatch('${CarEvent.SEARCH.jsName}', ${JsString.quote(query)});")
    }

    fun handles(event: CarEvent): Boolean = event.jsName in handlers

    fun dispatch(event: CarEvent, argument: String? = null, commandId: String? = null): Boolean {
        if (event.jsName !in handlers) return false
        log.debug("[$commandId] event sent: ${event.jsName}")
        evaluate("fiezta.dispatch('${event.jsName}', ${argument?.let(JsString::quote) ?: "undefined"}, ${commandId?.let(JsString::quote) ?: "undefined"});")
        return true
    }

    fun setVoiceSearchContext(id: Long, generation: Long, query: String) {
        voiceSearchContext = VoiceSearchContext(id, generation, query)
        publishVoiceSearchContext()
    }

    fun clearVoiceSearchContext() {
        voiceSearchContext = null
        evaluate("window.__fieztaVoiceSearch = null;")
    }

    override fun onHandlersChanged(events: Set<String>) {
        handlers = events
    }

    override fun onVoiceSearchProgress(id: Long, generation: Long, stage: String) {
        voiceSearchProgressListener?.invoke(id, generation, stage)
    }

    var voiceSearchProgressListener: ((Long, Long, String) -> Unit)? = null

    private fun publishVoiceSearchContext() {
        val context = voiceSearchContext ?: return
        evaluate(
            "window.__fieztaVoiceSearch = { id: ${context.id}, generation: ${context.generation}, " +
                "query: ${JsString.quote(context.query)} };"
        )
    }

    private fun injectCores(url: String?) {
        if (url == null) return
        if (!pageBusInjectedThisDocument) pageBusInjectedThisDocument = evaluate(source.pageBus())
        if (!pageBusInjectedThisDocument) return
        val pending = PluginResolver(source.stack()).coresFor(url)
            .filter { (it.pluginId to it.script) !in coresInjectedThisDocument }
        for (core in pending) {
            log.debug("core -> ${core.pluginId}/${core.script}")
            if (evaluatePluginScript(core.pluginId, core.script)) {
                coresInjectedThisDocument.add(core.pluginId to core.script)
            }
        }
    }

    private fun updateEvents(url: String?) {
        if (env != PluginEnv.CAR || url == null) return
        val resolved = PluginResolver(source.stack()).eventsFor(url).filter { isEnabled(it) }
        if (resolved == activeEvents) return
        if (activeEvents.isNotEmpty()) {
            evaluate("fiezta.reset();")
            onEventsCleared()
        }
        activeEvents = resolved
        handlers = emptySet()
        if (resolved.isEmpty()) {
            log.debug("events -> none")
            return
        }
        evaluate(source.runtime())
        for (feature in resolved) {
            log.debug("events -> ${feature.pluginId}/${feature.pageId}/${feature.spec.id}")
            evaluatePluginScript(feature.pluginId, feature.spec.script)
        }
    }

    private fun runTweaks(url: String?, runAt: PageStage) {
        if (url == null) return
        val tweaks = PluginResolver(source.stack()).tweaksFor(url, env)
        for (tweak in tweaks) {
            if (tweak.spec.runAt != runAt) continue
            if (!isEligible(url, tweak)) continue
            if (evaluatePluginScript(tweak.pluginId, tweak.spec.script)) {
                log.debug("tweak $runAt -> ${tweak.pluginId}/${tweak.pageId}/${tweak.spec.id}")
                markRan(url, tweak)
            }
        }
    }

    private fun isEnabled(feature: ResolvedFeature): Boolean {
        val enabled = isFeatureEnabled(feature)
        if (!enabled) log.debug("feature off -> ${feature.pluginId}/${feature.pageId}/${feature.spec.id}")
        return enabled
    }

    private fun isEligible(url: String, tweak: ResolvedFeature): Boolean {
        val requirement = tweak.spec.requires
        if (requirement != null && !isRequirementMet(requirement, url)) {
            log.debug("requirement $requirement unmet -> ${tweak.pluginId}/${tweak.pageId}/${tweak.spec.id}")
            return false
        }
        if (!isEnabled(tweak)) return false
        return when (tweak.spec.rerun) {
            Rerun.LOAD -> tweak !in tweaksRunThisLoad
            Rerun.URL_CHANGE -> lastUrlRunForTweak[tweak] != url
        }
    }

    private fun markRan(url: String, tweak: ResolvedFeature) {
        when (tweak.spec.rerun) {
            Rerun.LOAD -> tweaksRunThisLoad.add(tweak)
            Rerun.URL_CHANGE -> lastUrlRunForTweak[tweak] = url
        }
    }

    private fun evaluatePluginScript(pluginId: String, script: String): Boolean {
        if (pluginId !in messagesInjectedThisDocument && evaluate(source.messagesScript(pluginId))) {
            messagesInjectedThisDocument.add(pluginId)
        }
        return evaluate(source.script(pluginId, script))
    }

    companion object {
        private const val PAGE_VISIBILITY_EVENT = "renderModeChanged"
    }

    private data class VoiceSearchContext(val id: Long, val generation: Long, val query: String)
}
