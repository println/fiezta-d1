package proto.media.hyflex

object MediaPosition {

    const val LIMIT = 50

    fun clamp(position: Int): Int = position.coerceIn(-LIMIT, LIMIT)

    fun toObjectPosition(position: Int): String = "50% ${LIMIT - clamp(position)}%"
}
