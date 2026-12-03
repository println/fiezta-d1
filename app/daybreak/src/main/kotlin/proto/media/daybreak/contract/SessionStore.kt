package proto.media.daybreak.contract

import proto.media.daybreak.dto.MediaSnapshotDto

interface SessionStore {
    fun load(rendererId: String): MediaSnapshotDto?
    fun save(rendererId: String, snapshot: MediaSnapshotDto)
    fun clear(rendererId: String)
}
