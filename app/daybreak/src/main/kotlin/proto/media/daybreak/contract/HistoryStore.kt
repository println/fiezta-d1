package proto.media.daybreak.contract

import proto.media.daybreak.dto.HistoryEntryDto

interface HistoryStore {
    fun load(): List<HistoryEntryDto>
    fun append(entry: HistoryEntryDto)
    fun removeOlderThan(playedAtMillis: Long)
}
