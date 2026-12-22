package proto.media.fiezta.app.config.wiring

import android.content.Context
import org.json.JSONException
import proto.media.daybreak.contract.HistoryStore
import proto.media.daybreak.contract.SlotStore
import proto.media.daybreak.dto.HistoryEntryDto
import proto.media.daybreak.dto.MediaSnapshotDto
import proto.media.fiezta.app.features.domain.core.media.MediaJson
import timber.log.Timber

class PreferencesSlotStore(context: Context) : SlotStore {

    private val prefs = context.getSharedPreferences(FILE, Context.MODE_PRIVATE)

    override fun load(): MediaSnapshotDto? = prefs.getString(SLOT, null)?.let { readSaved("slot") { MediaJson.slotFromJson(it) } }

    override fun save(snapshot: MediaSnapshotDto) {
        prefs.edit().putString(SLOT, MediaJson.slotToJson(snapshot)).apply()
    }

    override fun clear() {
        prefs.edit().remove(SLOT).apply()
    }
}

// shortcut: the whole history is one JSON string rewritten on every play; move to SQLite if 90 days of plays grow too big.
class PreferencesHistoryStore(context: Context) : HistoryStore {

    private val prefs = context.getSharedPreferences(FILE, Context.MODE_PRIVATE)

    override fun load(): List<HistoryEntryDto> = prefs.getString(HISTORY, null)?.let { readSaved("history") { MediaJson.historyFromJson(it) } }.orEmpty()

    override fun append(entry: HistoryEntryDto) = write(load() + entry)

    override fun removeOlderThan(playedAtMillis: Long) = write(load().filter { it.playedAtMillis >= playedAtMillis })

    private fun write(entries: List<HistoryEntryDto>) {
        prefs.edit().putString(HISTORY, MediaJson.historyToJson(entries)).apply()
    }
}

private fun <T> readSaved(name: String, read: () -> T): T? = try {
    read()
} catch (e: JSONException) {
    Timber.tag("MediaStores").w(e, "Unreadable saved media $name, ignored")
    null
}

private const val FILE = "media"
private const val SLOT = "slot"
private const val HISTORY = "history"
