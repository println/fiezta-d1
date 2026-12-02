package proto.media.fiezta.support.webviewex.history

internal object ErrorEntrySkipping {

    fun isSkippable(isErrorEntry: List<Boolean>, index: Int): Boolean =
        isErrorEntry[index] || isErrorEntry.getOrElse(index + 1) { false }

    fun previousIndex(isErrorEntry: List<Boolean>, currentIndex: Int): Int? =
        (currentIndex - 1 downTo 0).firstOrNull { !isSkippable(isErrorEntry, it) }
}
