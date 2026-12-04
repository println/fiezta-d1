package proto.media.fiezta.browser.phone.siteinfo.ui

import android.content.res.Resources
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.ImageButton
import android.widget.TextView
import androidx.recyclerview.widget.RecyclerView
import proto.media.fiezta.browser.phone.R

class SiteStorageAdapter : RecyclerView.Adapter<SiteStorageAdapter.SiteViewHolder>() {

    class SiteEntry(val host: String, val cookieCount: Int, val hasWebStorage: Boolean)

    fun interface EntryCallback {
        fun onEntry(entry: SiteEntry)
    }

    private var entries: List<SiteEntry> = emptyList()
    private var deleteCallback: EntryCallback? = null
    private var openCallback: EntryCallback? = null

    fun setDeleteCallback(deleteCallback: EntryCallback?) {
        this.deleteCallback = deleteCallback
    }

    fun setOpenCallback(openCallback: EntryCallback?) {
        this.openCallback = openCallback
    }

    fun setEntries(entries: List<SiteEntry>) {
        this.entries = entries
        notifyDataSetChanged()
    }

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): SiteViewHolder {
        val view = LayoutInflater.from(parent.context)
            .inflate(R.layout.item_site_storage, parent, false)
        return SiteViewHolder(view)
    }

    override fun onBindViewHolder(holder: SiteViewHolder, position: Int) {
        val entry = entries[position]
        holder.host.text = entry.host
        holder.count.text = summaryOf(entry, holder.count.resources)
        holder.itemView.setOnClickListener { openCallback?.onEntry(entry) }
        holder.delete.setOnClickListener { deleteCallback?.onEntry(entry) }
    }

    override fun getItemCount(): Int = entries.size

    private fun summaryOf(entry: SiteEntry, resources: Resources): String {
        val parts = listOfNotNull(
            resources.getString(R.string.storage_cookies_count, entry.cookieCount).takeIf { entry.cookieCount > 0 },
            resources.getString(R.string.storage_web_storage).takeIf { entry.hasWebStorage }
        )
        return if (parts.isEmpty()) resources.getString(R.string.storage_no_data) else parts.joinToString(" · ")
    }

    class SiteViewHolder(itemView: View) : RecyclerView.ViewHolder(itemView) {
        val host: TextView = itemView.findViewById(R.id.site_storage_host)
        val count: TextView = itemView.findViewById(R.id.site_storage_count)
        val delete: ImageButton = itemView.findViewById(R.id.site_storage_delete)
    }
}
