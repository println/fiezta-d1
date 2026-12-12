package proto.media.daybreak.contract

import proto.media.daybreak.dto.MediaCommandDto

interface MediaRenderer {
    val id: String
    fun execute(command: MediaCommandDto, commandId: String)
}
