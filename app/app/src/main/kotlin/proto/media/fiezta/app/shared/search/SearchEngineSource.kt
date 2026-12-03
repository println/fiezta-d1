package proto.media.fiezta.app.shared.search

import android.content.Context
import proto.media.fiezta.support.search.SearchEngineCatalog
import proto.media.fiezta.support.search.SearchEngineSelector
import proto.media.fiezta.browser.AssetSearchEngineFiles

class SearchEngineSource(context: Context) {

    private val files = AssetSearchEngineFiles(context)

    private val selector: SearchEngineSelector by lazy { load() }

    fun selector(): SearchEngineSelector = selector

    private fun load(): SearchEngineSelector = SearchEngineCatalog.load(files)
}
