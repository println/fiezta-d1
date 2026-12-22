package proto.media.daybreak.dto

data class MediaSnapshotDto(
    val uri: String,
    val track: MediaTrackDto,
    val positionMillis: Long,
    val durationMillis: Long,
    val queue: MediaQueueDto
) {
    val interrupted: Boolean
        get() = durationMillis <= 0L || positionMillis < durationMillis
}
