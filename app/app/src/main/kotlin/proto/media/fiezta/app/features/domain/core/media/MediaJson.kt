package proto.media.fiezta.app.features.domain.core.media

import org.json.JSONArray
import org.json.JSONObject
import proto.media.daybreak.dto.HistoryEntryDto
import proto.media.daybreak.dto.MediaQueueDto
import proto.media.daybreak.dto.MediaSnapshotDto
import proto.media.daybreak.dto.MediaTrackDto

object MediaJson {

    fun slotToJson(slot: MediaSnapshotDto): String = JSONObject()
        .put(URI, slot.uri)
        .put(TRACK, trackToJson(slot.track))
        .put(POSITION, slot.positionMillis)
        .put(DURATION, slot.durationMillis)
        .toString()

    fun slotFromJson(json: String): MediaSnapshotDto {
        val o = JSONObject(json)
        return MediaSnapshotDto(
            uri = o.getString(URI),
            track = trackFromJson(o.getJSONObject(TRACK)),
            positionMillis = o.getLong(POSITION),
            durationMillis = o.getLong(DURATION),
            queue = MediaQueueDto.EMPTY
        )
    }

    fun historyToJson(entries: List<HistoryEntryDto>): String = JSONArray().apply {
        entries.forEach {
            put(JSONObject().put(URI, it.uri).put(TRACK, trackToJson(it.track)).put(DURATION, it.durationMillis).put(PLAYED_AT, it.playedAtMillis))
        }
    }.toString()

    fun historyFromJson(json: String): List<HistoryEntryDto> {
        val array = JSONArray(json)
        return (0 until array.length()).map { i ->
            val o = array.getJSONObject(i)
            HistoryEntryDto(o.getString(URI), trackFromJson(o.getJSONObject(TRACK)), o.getLong(DURATION), o.getLong(PLAYED_AT))
        }
    }

    private fun trackToJson(track: MediaTrackDto) = JSONObject()
        .put(IDENTITY, track.identity)
        .put(TITLE, track.title)
        .put(ARTIST, track.artist)
        .put(ARTWORK, track.artworkUrl)

    private fun trackFromJson(o: JSONObject) =
        MediaTrackDto(o.getString(IDENTITY), o.getString(TITLE), o.getString(ARTIST), o.getString(ARTWORK))

    private const val URI = "uri"
    private const val TRACK = "track"
    private const val POSITION = "positionMillis"
    private const val DURATION = "durationMillis"
    private const val PLAYED_AT = "playedAtMillis"
    private const val IDENTITY = "identity"
    private const val TITLE = "title"
    private const val ARTIST = "artist"
    private const val ARTWORK = "artworkUrl"
}
