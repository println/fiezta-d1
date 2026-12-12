package proto.media.daybreak.server

import proto.media.daybreak.dto.HistoryEntryDto
import proto.media.daybreak.dto.MediaSnapshotDto
import proto.media.daybreak.dto.MediaStateDto
import proto.media.daybreak.dto.MediaTrackDto

internal interface SessionHost {
    val slot: MediaSnapshotDto?
    val history: List<HistoryEntryDto>
    fun remember(snapshot: MediaSnapshotDto, commandId: String)
    fun played(uri: String, track: MediaTrackDto, durationMillis: Long)
    fun publish(state: MediaStateDto, commandId: String)
}
