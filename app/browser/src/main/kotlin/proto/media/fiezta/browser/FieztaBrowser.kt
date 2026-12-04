package proto.media.fiezta.browser

import android.content.Context
import android.net.Uri
import proto.media.fiezta.support.plugins.activation.PluginSource
import proto.media.fiezta.support.plugins.injection.PluginInjector
import proto.media.fiezta.support.plugins.model.PluginEnv
import proto.media.fiezta.support.plugins.model.Requirement
import proto.media.fiezta.support.search.SearchEngineCatalog
import proto.media.fiezta.support.search.SearchEngineSelector
import proto.media.hyflex.HyflexBrowser
import proto.media.hyflex.api.HyflexPolicy
import proto.media.hyflex.api.HyflexProfile
import proto.media.hyflex.api.HyflexTexts
import proto.media.hyflex.api.HyflexTheme
import proto.media.hyflex.api.NavigationListener
import proto.media.hyflex.api.PageListener
import proto.media.hyflex.pagescripts.DocumentStage

class FieztaBrowser(
    context: Context,
    env: PluginEnv,
    profile: HyflexProfile,
    plugins: PluginSource,
    val preferences: BrowserPreferences,
    val policy: HyflexPolicy,
    texts: HyflexTexts,
    theme: HyflexTheme
) {
    private val appContext = context.applicationContext

    val searchEngines: SearchEngineSelector by lazy { SearchEngineCatalog.load(AssetSearchEngineFiles(appContext)) }

    val hyflex = HyflexBrowser(appContext, profile).apply {
        this.policy = this@FieztaBrowser.policy
        this.texts = texts
        this.theme = theme
        searchUrl = { query -> searchEngines.fallback.searchUrl(query) }
    }

    val pluginInjector = PluginInjector(
        evaluate = hyflex.scripts::evaluate,
        source = plugins,
        env = env,
        isRequirementMet = { requirement, url ->
            when (requirement) {
                Requirement.ADBLOCK -> SettingsStorage.isAdBlockEnabledForHost(appContext, Uri.parse(url).host)
            }
        },
        isOptionEnabled = { pluginId, script, option ->
            val (key, default) = plugins.effectiveOptionKey(pluginId, script, option)
            preferences.isPluginOptionEnabled(key, default)
        },
        onEventsCleared = {},
        log = AndroidPluginLog("PluginInjector")
    )

    private var currentDocumentId = ""
    private var lastVisit = ""

    init {
        SiteDataDefaults.seedOnce(appContext)
        hyflex.page.addListener(object : PageListener {
            override fun onDocumentStage(stage: DocumentStage, documentId: String, url: String?) {
                currentDocumentId = documentId
                pluginInjector.onPageStage(stage.toPageStage(), url)
            }
        })
        hyflex.navigation.addListener(object : NavigationListener {
            override fun onPageFinished(url: String?, isErrorDocument: Boolean) {
                if (isErrorDocument || url == null || url == BLANK_PAGE) return
                BrowserStorageUtils.recordHost(appContext, url)
                recordVisit(url)
                hyflex.page.flushCookies()
            }
        })
    }

    private fun recordVisit(url: String) {
        val visit = "$currentDocumentId $url"
        if (visit == lastVisit) return
        lastVisit = visit
        BrowsingHistory.of(appContext).record(url, hyflex.navigation.title)
    }

    private companion object {
        const val BLANK_PAGE = "about:blank"
    }
}

interface BrowserPreferences {
    fun isPluginOptionEnabled(key: String, default: Boolean): Boolean
}
