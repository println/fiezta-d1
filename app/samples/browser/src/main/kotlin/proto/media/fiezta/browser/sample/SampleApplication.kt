package proto.media.fiezta.browser.sample

import android.app.Application
import proto.media.fiezta.browser.bookmarks.BookmarksDatabase
import timber.log.Timber

class SampleApplication : Application() {

    override fun onCreate() {
        super.onCreate()
        Timber.plant(Timber.DebugTree())
        BookmarksDatabase.configure(this)
    }
}
