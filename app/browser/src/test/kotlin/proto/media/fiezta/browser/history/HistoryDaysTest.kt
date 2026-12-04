package proto.media.fiezta.browser.history

import org.junit.Assert.assertEquals
import org.junit.Test
import java.util.TimeZone

class HistoryDaysTest {

    private val utc = TimeZone.getTimeZone("UTC")
    private val day = 24 * 60 * 60 * 1000L

    private fun visit(url: String, at: Long) = BrowsingHistory.Visit(url, null, at)

    @Test
    fun groupsVisitsByCalendarDayKeepingOrder() {
        val visits = listOf(visit("c", 2 * day + 10), visit("b", day + 500), visit("a", day + 1))

        val days = HistoryDays.group(visits, utc)

        assertEquals(listOf(2 * day, day), days.map { it.startMillis })
        assertEquals(listOf("b", "a"), days[1].visits.map { it.url })
    }

    @Test
    fun visitsJustBeforeAndAfterMidnightLandOnDifferentDays() {
        val days = HistoryDays.group(listOf(visit("after", day), visit("before", day - 1)), utc)

        assertEquals(2, days.size)
    }
}
