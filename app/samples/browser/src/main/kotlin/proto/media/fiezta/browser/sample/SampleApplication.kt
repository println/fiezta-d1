package proto.media.fiezta.browser.sample

import android.app.Application
import proto.media.fiezta.browser.bookmarks.BookmarksDatabase

class SampleApplication : Application() {

    override fun onCreate() {
        super.onCreate()
        BookmarksDatabase.configure(this)
    }
}
