package proto.media.fiezta.browser.voice

import android.content.Context
import android.os.Handler
import android.os.Looper
import proto.media.fiezta.browser.settings.BrowserSettings
import proto.media.fiezta.support.plugins.activation.PluginSource
import proto.media.fiezta.support.plugins.injection.PluginInjector
import proto.media.fiezta.support.plugins.voice.VoiceDestination
import proto.media.fiezta.support.search.SearchEngineSelector
import proto.media.hyflex.HyflexBrowser
import proto.media.fiezta.browser.BrowserVoice
import proto.media.fiezta.browser.api.VoiceState
import timber.log.Timber

class VoiceSearch(
    private val context: Context,
    private val hyflex: HyflexBrowser,
    private val pluginInjector: PluginInjector,
    private val plugins: PluginSource,
    private val voice: BrowserVoice,
    private val searchEngines: () -> SearchEngineSelector
) {

    private class Request(val id: Long, val query: String, val pluginId: String, val script: String) {
        var generation = 0L
    }

    private val main = Handler(Looper.getMainLooper())
    private val timeout = Runnable { fallBack("no answer from the plugin") }
    private var pending: Request? = null
    private var nextId = 0L
    private var documentGeneration = 0L

    init {
        pluginInjector.voiceSearchProgressListener = ::onProgress
    }

    fun search(query: String) {
        cancel()
        val landing = VoiceDestination(searchEngines()).of(
            stack = plugins.stack(),
            selectedPluginId = BrowserSettings.getVoicePluginId(context),
            query = query,
            contextUrl = hyflex.navigation.url
        )
        Timber.tag(TAG).d("Search \"$query\" -> ${landing.url} by plugin ${landing.pluginId}")
        val pluginId = landing.pluginId
        val script = landing.script
        if (pluginId != null && script != null) {
            pending = Request(++nextId, query, pluginId, script)
            report(VoiceState.PROCESSING)
            main.postDelayed(timeout, TIMEOUT_MILLIS)
        }
        hyflex.navigation.load(landing.url)
    }

    fun onDocumentCommitted() {
        documentGeneration++
        val request = pending ?: return
        request.generation = documentGeneration
        pluginInjector.setVoiceSearchContext(request.id, request.generation, request.query)
        pluginInjector.search(request.pluginId, request.script, request.query)
    }

    private fun onProgress(id: Long, generation: Long, stage: String) {
        val request = pending ?: return
        if (id != request.id || generation != request.generation) return
        Timber.tag(TAG).d("Search ${request.id} $stage")
        when (stage) {
            "result" -> cancel()
            "failed" -> fallBack("the plugin found no result")
        }
    }

    private fun fallBack(reason: String) {
        val request = pending ?: return
        cancel()
        Timber.tag(TAG).w("Search ${request.id} falls back to the search engine: $reason")
        hyflex.navigation.load(searchEngines().fallback.searchUrl(request.query))
    }

    private fun cancel() {
        main.removeCallbacks(timeout)
        if (pending == null) return
        pending = null
        pluginInjector.clearVoiceSearchContext()
        report(VoiceState.IDLE)
    }

    private fun report(state: VoiceState) {
        main.post { voice.report(state) }
    }

    private companion object {
        const val TAG = "VoiceSearch"
        const val TIMEOUT_MILLIS = 30_000L
    }
}
