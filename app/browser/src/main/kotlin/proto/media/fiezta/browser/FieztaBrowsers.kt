package proto.media.fiezta.browser

import android.content.Context
import proto.media.fiezta.browser.api.BrowserStateListener
import proto.media.fiezta.browser.bookmarks.BookmarksDatabase
import proto.media.fiezta.browser.car.page.CarPageExtensions
import proto.media.fiezta.browser.sitedata.SiteDataStore
import timber.log.Timber

object FieztaBrowsers {

    val car: BrowserInstance = BrowserInstance("car") { context ->
        FieztaBrowser.createCar(context).also { browser ->
            browser.install(CarPageExtensions.create(context, browser))
            browser.addListener(object : BrowserStateListener {
                override fun onEnvironmentEnded() = car.release()
            })
        }
    }

    val phone = BrowserInstance("phone", FieztaBrowser::createPhone)

    fun init(context: Context) {
        SiteDataStore.migrateLegacyFiles(context)
        BookmarksDatabase.configure(context)
    }
}

class BrowserInstance internal constructor(private val name: String, private val create: (Context) -> FieztaBrowser) {

    interface Listener {
        fun onCreated(browser: FieztaBrowser) = Unit
        fun onReleased() = Unit
    }

    var current: FieztaBrowser? = null
        private set

    private val listeners = mutableListOf<Listener>()

    fun addListener(listener: Listener) {
        listeners.add(listener)
    }

    fun obtain(context: Context): FieztaBrowser =
        current ?: create(context.applicationContext).also { created ->
            current = created
            Timber.tag(TAG).d("$name browser created")
            listeners.forEach { it.onCreated(created) }
        }

    fun release() {
        val released = current ?: return
        Timber.tag(TAG).d("$name browser released")
        current = null
        listeners.forEach { it.onReleased() }
        released.destroy()
    }

    private companion object {
        const val TAG = "FieztaBrowsers"
    }
}
