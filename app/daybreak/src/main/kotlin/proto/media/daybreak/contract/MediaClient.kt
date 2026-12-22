package proto.media.daybreak.contract

import proto.media.daybreak.server.CommandIds
import proto.media.daybreak.dto.MediaEventDto
import proto.media.daybreak.dto.MediaStateDto

interface MediaClient {
    fun onConnected(handle: ClientHandle)
    fun onEvent(event: MediaEventDto)
}

interface ClientHandle {
    val state: MediaStateDto

    fun play(commandId: String = CommandIds.next())
    fun pause(commandId: String = CommandIds.next())
    fun stop(commandId: String = CommandIds.next())
    fun skipToNext(commandId: String = CommandIds.next())
    fun skipToPrevious(commandId: String = CommandIds.next())
    fun fastForward(commandId: String = CommandIds.next())
    fun rewind(commandId: String = CommandIds.next())
    fun seekTo(positionMillis: Long, commandId: String = CommandIds.next())
    fun skipToQueueItem(id: Long, commandId: String = CommandIds.next())
    fun open(uri: String, commandId: String = CommandIds.next())
}
