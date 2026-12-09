package proto.media.fiezta.browser.phone.history.ui

import android.app.AlertDialog
import android.content.Context
import android.graphics.drawable.GradientDrawable
import android.os.Bundle
import android.text.format.DateUtils
import android.view.KeyEvent
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.EditText
import android.widget.TextView
import androidx.appcompat.widget.Toolbar
import androidx.core.widget.doAfterTextChanged
import androidx.fragment.app.Fragment
import androidx.recyclerview.widget.LinearLayoutManager
import androidx.recyclerview.widget.RecyclerView
import proto.media.fiezta.browser.history.BrowsingHistory
import proto.media.fiezta.browser.history.HistoryDays
import proto.media.fiezta.browser.bookmarks.BookmarkMonogram
import proto.media.hyflex.navigation.HostName
import java.text.DateFormat
import java.util.Date
import proto.media.fiezta.browser.phone.R
import timber.log.Timber

class HistoryFragment : Fragment() {

    interface Callback {
        fun onHistoryVisitSelected(url: String)
        fun onHistoryClose()
    }

    private sealed class Row {
        class DayHeader(val label: String) : Row()
        class Entry(val visit: BrowsingHistory.Visit) : Row()
    }

    private lateinit var callback: Callback
    private lateinit var history: BrowsingHistory
    private lateinit var emptyView: View
    private lateinit var clearView: View
    private val adapter = RowsAdapter()
    private var query = ""

    override fun onAttach(context: Context) {
        super.onAttach(context)
        callback = parentFragment as? Callback
            ?: throw IllegalStateException("$parentFragment should implement ${Callback::class.java.simpleName}")
    }

    override fun onCreateView(inflater: LayoutInflater, container: ViewGroup?, savedInstanceState: Bundle?): View =
        inflater.inflate(R.layout.fragment_history, container, false)

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)
        history = BrowsingHistory.of(requireContext())
        view.findViewById<Toolbar>(R.id.history_toolbar).setNavigationOnClickListener { callback.onHistoryClose() }
        view.isFocusableInTouchMode = true
        view.requestFocus()
        view.setOnKeyListener { _, keyCode, event ->
            val isBackRelease = event.action == KeyEvent.ACTION_UP && keyCode == KeyEvent.KEYCODE_BACK
            if (isBackRelease) callback.onHistoryClose()
            isBackRelease
        }
        emptyView = view.findViewById(R.id.history_empty)
        clearView = view.findViewById(R.id.history_clear)
        clearView.setOnClickListener { confirmClear() }
        view.findViewById<EditText>(R.id.history_search).doAfterTextChanged {
            query = it?.toString().orEmpty().trim()
            refresh()
        }
        view.findViewById<RecyclerView>(R.id.history_list).apply {
            layoutManager = LinearLayoutManager(context)
            adapter = this@HistoryFragment.adapter
        }
        refresh()
    }

    private fun refresh() {
        val visits = history.recent(MAX_VISITS).distinctBy { it.url }.filter(::matchesQuery)
        val rows = HistoryDays.group(visits).flatMap { day ->
            listOf<Row>(Row.DayHeader(dayLabel(day.startMillis))) + day.visits.map { Row.Entry(it) }
        }
        adapter.submit(rows)
        emptyView.visibility = if (rows.isEmpty()) View.VISIBLE else View.GONE
        clearView.isEnabled = rows.isNotEmpty()
        clearView.alpha = if (rows.isNotEmpty()) 1f else DISABLED_ALPHA
    }

    private fun matchesQuery(visit: BrowsingHistory.Visit): Boolean =
        query.isEmpty() || visit.url.contains(query, ignoreCase = true) || visit.title.orEmpty().contains(query, ignoreCase = true)

    private fun dayLabel(startMillis: Long): String {
        val date = DateFormat.getDateInstance(DateFormat.MEDIUM).format(Date(startMillis))
        val today = HistoryDays.startOfDay(System.currentTimeMillis())
        return when (startMillis) {
            today -> getString(R.string.browser_history_today, date)
            HistoryDays.startOfDay(today - DateUtils.HOUR_IN_MILLIS) -> getString(R.string.browser_history_yesterday, date)
            else -> date
        }
    }

    private fun confirmClear() {
        AlertDialog.Builder(requireContext(), R.style.DialogStyle)
            .setTitle(R.string.browser_history_clear_question)
            .setPositiveButton(R.string.storage_delete_confirm) { _, _ ->
                Timber.tag(TAG).d("history cleared")
                history.clear()
                refresh()
            }
            .setNegativeButton(android.R.string.cancel, null)
            .show()
    }

    private fun remove(visit: BrowsingHistory.Visit) {
        Timber.tag(TAG).d("history visit removed")
        history.remove(visit.url)
        refresh()
    }

    private inner class RowsAdapter : RecyclerView.Adapter<RecyclerView.ViewHolder>() {

        private var rows: List<Row> = emptyList()

        fun submit(newRows: List<Row>) {
            rows = newRows
            notifyDataSetChanged()
        }

        override fun getItemCount(): Int = rows.size

        override fun getItemViewType(position: Int): Int = if (rows[position] is Row.DayHeader) TYPE_DAY else TYPE_ENTRY

        override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): RecyclerView.ViewHolder {
            val inflater = LayoutInflater.from(parent.context)
            return if (viewType == TYPE_DAY) DayViewHolder(inflater.inflate(R.layout.item_history_day, parent, false))
            else VisitViewHolder(inflater.inflate(R.layout.item_history, parent, false))
        }

        override fun onBindViewHolder(holder: RecyclerView.ViewHolder, position: Int) {
            when (val row = rows[position]) {
                is Row.DayHeader -> (holder as DayViewHolder).label.text = row.label
                is Row.Entry -> (holder as VisitViewHolder).bind(row.visit)
            }
        }
    }

    private class DayViewHolder(itemView: View) : RecyclerView.ViewHolder(itemView) {
        val label: TextView = itemView as TextView
    }

    private inner class VisitViewHolder(itemView: View) : RecyclerView.ViewHolder(itemView) {
        private val monogram: TextView = itemView.findViewById(R.id.history_monogram)
        private val title: TextView = itemView.findViewById(R.id.history_title)
        private val host: TextView = itemView.findViewById(R.id.history_host)
        private val removeButton: View = itemView.findViewById(R.id.history_remove)

        fun bind(visit: BrowsingHistory.Visit) {
            title.text = visit.title?.takeIf { it.isNotBlank() } ?: visit.url
            host.text = HostName.of(visit.url) ?: visit.url
            bindMonogram(visit)
            removeButton.setOnClickListener { remove(visit) }
            itemView.setOnClickListener { callback.onHistoryVisitSelected(visit.url) }
        }

        private fun bindMonogram(visit: BrowsingHistory.Visit) {
            val initials = BookmarkMonogram.of(null, visit.url)
            val palette = resources.getIntArray(R.array.car_favorite_monogram_palette)
            monogram.text = initials.take(1)
            monogram.background = GradientDrawable().apply {
                shape = GradientDrawable.OVAL
                setColor(palette[BookmarkMonogram.paletteIndex(initials, palette.size)])
            }
        }
    }

    private companion object {
        const val TAG = "HistoryFragment"
        const val MAX_VISITS = 1000
        const val TYPE_DAY = 0
        const val TYPE_ENTRY = 1
        const val DISABLED_ALPHA = 0.38f
    }
}
