package proto.media.hyflex.history

internal object ErrorEntrySkipping {

    fun markCurrent(isErrorEntry: List<Boolean>, currentIndex: Int, currentIsErrorPage: Boolean): List<Boolean> =
        isErrorEntry.mapIndexed { index, isError -> isError || (index == currentIndex && currentIsErrorPage) }

    fun isSkippable(isErrorEntry: List<Boolean>, index: Int): Boolean =
        isErrorEntry[index] || isErrorEntry.getOrElse(index + 1) { false }

    fun previousIndex(isErrorEntry: List<Boolean>, currentIndex: Int): Int? =
        (currentIndex - 1 downTo 0).firstOrNull { !isSkippable(isErrorEntry, it) }
}
