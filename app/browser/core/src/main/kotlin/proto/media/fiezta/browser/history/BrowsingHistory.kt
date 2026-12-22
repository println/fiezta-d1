package proto.media.fiezta.browser.history

import android.content.ContentValues
import android.content.Context
import android.database.sqlite.SQLiteDatabase
import android.database.sqlite.SQLiteOpenHelper

class BrowsingHistory private constructor(context: Context) :
    SQLiteOpenHelper(context.applicationContext, DATABASE, null, VERSION) {

    override fun onCreate(db: SQLiteDatabase) {
        db.execSQL("CREATE TABLE $TABLE (url TEXT NOT NULL, title TEXT, visited_at INTEGER NOT NULL)")
        db.execSQL("CREATE INDEX ${TABLE}_visited_at ON $TABLE (visited_at)")
    }

    override fun onUpgrade(db: SQLiteDatabase, oldVersion: Int, newVersion: Int) = Unit

    fun record(url: String, title: String?, visitedAtMillis: Long = System.currentTimeMillis()) {
        val visit = ContentValues().apply {
            put("url", url)
            put("title", title)
            put("visited_at", visitedAtMillis)
        }
        writableDatabase.insert(TABLE, null, visit)
    }

    fun updateLatestTitle(url: String, title: String) {
        writableDatabase.execSQL(
            "UPDATE $TABLE SET title = ? WHERE rowid = (SELECT rowid FROM $TABLE WHERE url = ? ORDER BY visited_at DESC LIMIT 1)",
            arrayOf(title, url)
        )
    }

    fun recent(limit: Int): List<Visit> =
        readableDatabase.query(TABLE, arrayOf("url", "title", "visited_at"), null, null, null, null, "visited_at DESC", limit.toString())
            .use { cursor ->
                generateSequence { if (cursor.moveToNext()) Visit(cursor.getString(0), cursor.getString(1), cursor.getLong(2)) else null }
                    .toList()
            }

    fun remove(url: String) {
        writableDatabase.delete(TABLE, "url = ?", arrayOf(url))
    }

    fun clear() {
        writableDatabase.delete(TABLE, null, null)
    }

    data class Visit(val url: String, val title: String?, val visitedAtMillis: Long)

    companion object {
        private const val DATABASE = "browsing_history.db"
        private const val VERSION = 1
        private const val TABLE = "visits"

        @Volatile
        private var instance: BrowsingHistory? = null

        fun of(context: Context): BrowsingHistory =
            instance ?: synchronized(this) { instance ?: BrowsingHistory(context).also { instance = it } }
    }
}
