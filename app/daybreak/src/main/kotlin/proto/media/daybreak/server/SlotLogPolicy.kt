package proto.media.daybreak.server

import kotlin.math.abs
import proto.media.daybreak.dto.MediaSnapshotDto

internal object SlotLogPolicy {

    private const val POSITION_STEP_MILLIS = 30_000L
    private const val BACKWARD_JUMP_MILLIS = 5_000L

    fun isWorthLogging(previous: MediaSnapshotDto?, next: MediaSnapshotDto): Boolean {
        if (previous == null || previous.uri != next.uri) return true
        val moved = next.positionMillis - previous.positionMillis
        return moved <= -BACKWARD_JUMP_MILLIS || abs(moved) >= POSITION_STEP_MILLIS
    }
}
