package proto.media.hyflex.history

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class ErrorEntrySkippingTest {

    @Test
    fun errorEntryIsSkipped() {
        assertTrue(ErrorEntrySkipping.isSkippable(listOf(false, true), 1))
    }

    @Test
    fun entryThatFailedIntoAnErrorPageIsSkipped() {
        assertTrue(ErrorEntrySkipping.isSkippable(listOf(false, true), 0))
    }

    @Test
    fun lastPageEntryIsKept() {
        assertFalse(ErrorEntrySkipping.isSkippable(listOf(false, false), 1))
    }

    @Test
    fun backJumpsOverTheFailedPageAndItsErrorPage() {
        assertEquals(0, ErrorEntrySkipping.previousIndex(listOf(false, false, true, false), 3))
    }

    @Test
    fun backFromAnErrorPageWhoseTitleIsNotInTheHistoryYetSkipsTheFailedPage() {
        val entries = ErrorEntrySkipping.markCurrent(listOf(false, false, false), currentIndex = 2, currentIsErrorPage = true)
        assertEquals(0, ErrorEntrySkipping.previousIndex(entries, 2))
    }

    @Test
    fun currentPageThatIsNotAnErrorIsNotMarked() {
        assertEquals(listOf(false, false), ErrorEntrySkipping.markCurrent(listOf(false, false), 1, currentIsErrorPage = false))
    }

    @Test
    fun noPreviousEntryWhenOnlyErrorsAreBehind() {
        assertNull(ErrorEntrySkipping.previousIndex(listOf(false, true, false), 2))
    }
}
