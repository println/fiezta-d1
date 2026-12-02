package proto.media.fiezta.support.webviewex.history

import android.util.Log
import android.webkit.WebBackForwardList
import android.webkit.WebView
import proto.media.fiezta.support.webviewex.BrowserHistory
import proto.media.fiezta.support.webviewex.HistoryEntry
import proto.media.fiezta.support.webviewex.error.ErrorPageRenderer

internal class HistoryNavigator(
    private val view: () -> WebView?,
    private val beforeVisiting: (url: String) -> Unit,
    private val logPrefix: String
) {

    val history: BrowserHistory
        get() {
            val list = view()?.copyBackForwardList() ?: return BrowserHistory.EMPTY
            val errors = errorEntries(list)
            val entries = list.indices()
                .filterNot { ErrorEntrySkipping.isSkippable(errors, it) }
                .map { index -> list.getItemAtIndex(index).let { HistoryEntry(index, it.url, it.title) } }
            val position = entries.indexOfLast { it.rawIndex <= list.currentIndex }
            return BrowserHistory(entries, position)
        }

    fun canGoBack(): Boolean = previousIndex() != null

    fun goBack(): Boolean {
        val current = view() ?: return false
        val list = current.copyBackForwardList()
        logHistory(list)
        val target = ErrorEntrySkipping.previousIndex(errorEntries(list), list.currentIndex)
        if (target == null) {
            Log.d(TAG, "$logPrefix goBack: no entry before ${list.currentIndex}")
            return false
        }
        Log.d(TAG, "$logPrefix goBack: ${list.currentIndex} -> $target")
        visit(current, list, target)
        return true
    }

    fun canGoForward(): Boolean = view()?.canGoForward() == true

    fun goForward() {
        val current = view() ?: return
        val list = current.copyBackForwardList()
        list.getItemAtIndex(list.currentIndex + 1)?.url?.let(beforeVisiting)
        current.goForward()
    }

    fun goTo(rawIndex: Int) {
        val current = view() ?: return
        val list = current.copyBackForwardList()
        if (rawIndex < 0 || rawIndex >= list.size) return
        visit(current, list, rawIndex)
    }

    private fun visit(current: WebView, list: WebBackForwardList, index: Int) {
        list.getItemAtIndex(index)?.url?.let(beforeVisiting)
        current.goBackOrForward(index - list.currentIndex)
    }

    private fun previousIndex(): Int? {
        val list = view()?.copyBackForwardList() ?: return null
        return ErrorEntrySkipping.previousIndex(errorEntries(list), list.currentIndex)
    }

    private fun errorEntries(list: WebBackForwardList): List<Boolean> =
        list.indices().map { list.getItemAtIndex(it).title?.startsWith(ErrorPageRenderer.TITLE_MARKER) == true }

    private fun WebBackForwardList.indices() = 0 until size

    private fun logHistory(list: WebBackForwardList) {
        val errors = errorEntries(list)
        val entries = list.indices().joinToString(" | ") { index ->
            val mark = if (ErrorEntrySkipping.isSkippable(errors, index)) "skip " else ""
            "$index:$mark${list.getItemAtIndex(index).url}"
        }
        Log.d(TAG, "$logPrefix history[${list.currentIndex}] $entries")
    }

    private companion object {
        const val TAG = "WebViewEx"
    }
}
