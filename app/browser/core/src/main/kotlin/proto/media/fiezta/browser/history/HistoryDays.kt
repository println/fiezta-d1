package proto.media.fiezta.browser.history

import java.util.Calendar
import java.util.TimeZone

object HistoryDays {

    data class Day(val startMillis: Long, val visits: List<BrowsingHistory.Visit>)

    fun group(visits: List<BrowsingHistory.Visit>, timeZone: TimeZone = TimeZone.getDefault()): List<Day> =
        visits.groupBy { startOfDay(it.visitedAtMillis, timeZone) }
            .map { (start, dayVisits) -> Day(start, dayVisits) }

    fun startOfDay(millis: Long, timeZone: TimeZone = TimeZone.getDefault()): Long =
        Calendar.getInstance(timeZone).apply {
            timeInMillis = millis
            set(Calendar.HOUR_OF_DAY, 0)
            set(Calendar.MINUTE, 0)
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
        }.timeInMillis
}
