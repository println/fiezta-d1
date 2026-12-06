package proto.media.daybreak.contract

import proto.media.daybreak.dto.MediaSnapshotDto

interface SlotStore {
    fun load(): MediaSnapshotDto?
    fun save(snapshot: MediaSnapshotDto)
    fun clear()
}
