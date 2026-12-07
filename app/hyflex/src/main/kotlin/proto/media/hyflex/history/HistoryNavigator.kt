package proto.media.hyflex.history

import android.webkit.WebBackForwardList
import android.webkit.WebView
import proto.media.hyflex.api.BrowserHistory
import proto.media.hyflex.api.HistoryEntry
import proto.media.hyflex.errorpage.ErrorPageRenderer
import timber.log.Timber

internal class HistoryNavigator(
    private val view: () -> WebView?,
    private val beforeVisiting: (url: String) -> Unit,
    private val currentIsErrorPage: () -> Boolean,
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
            Timber.tag(TAG).d("$logPrefix goBack: no entry before ${list.currentIndex}")
            return false
        }
        Timber.tag(TAG).d("$logPrefix goBack: ${list.currentIndex} -> $target")
        if (target == list.currentIndex - 1) {
            list.getItemAtIndex(target)?.url?.let(beforeVisiting)
            // goBack(), unlike goBackOrForward(), skips entries the page added without a user gesture.
            current.goBack()
        } else {
            visit(current, list, target)
        }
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

    private fun errorEntries(list: WebBackForwardList): List<Boolean> = ErrorEntrySkipping.markCurrent(
        list.indices().map { list.getItemAtIndex(it).title?.startsWith(ErrorPageRenderer.TITLE_MARKER) == true },
        list.currentIndex,
        currentIsErrorPage()
    )

    private fun WebBackForwardList.indices() = 0 until size

    private fun logHistory(list: WebBackForwardList) {
        val errors = errorEntries(list)
        val entries = list.indices().joinToString(" | ") { index ->
            val mark = if (ErrorEntrySkipping.isSkippable(errors, index)) "skip " else ""
            "$index:$mark${list.getItemAtIndex(index).url}"
        }
        Timber.tag(TAG).d("$logPrefix history[${list.currentIndex}] $entries")
    }

    private companion object {
        const val TAG = "HyflexView"
    }
}
