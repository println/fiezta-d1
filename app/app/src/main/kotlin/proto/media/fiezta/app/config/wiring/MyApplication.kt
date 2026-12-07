package proto.media.fiezta.app.config.wiring

import android.app.Application
import android.os.Handler
import android.os.Looper
import android.os.SystemClock
import proto.media.daybreak.server.MediaServer
import proto.media.fiezta.BuildConfig
import proto.media.fiezta.app.features.domain.car.browser.CarBrowserHolder
import proto.media.fiezta.browser.FieztaBrowser
import proto.media.fiezta.browser.bookmarks.BookmarksDatabase
import proto.media.fiezta.browser.sitedata.SiteDataStore
import proto.media.fiezta.player.PlayerService
import timber.log.Timber

class MyApplication : Application() {

    private val main = Handler(Looper.getMainLooper())

    override fun onCreate() {
        super.onCreate()
        Timber.plant(if (BuildConfig.DEBUG) Timber.DebugTree() else WarningsOnlyTree())
        SiteDataStore.migrateLegacyFiles(this)
        BookmarksDatabase.configure(this)
        PlayerService.addKeyListener(PlayerKeyRouter { CarBrowserHolder.current }::onKey)
        val mediaServer = createMediaServer()
        connectCarRenderer(BrowserMediaRenderer(mediaServer) { BrowserMediaPlayback(CarBrowserHolder.obtain(this).media) })
        mediaServer.connect(PlayerMediaClient(this) { query -> CarBrowserHolder.obtain(this).voiceSearch.search(query) })
        Thread.setDefaultUncaughtExceptionHandler(MyExceptionHandler())
    }

    private fun createMediaServer() = MediaServer(
        clock = SystemClock::elapsedRealtime,
        scheduleAt = { atMillis, action -> main.postDelayed(action, atMillis - SystemClock.elapsedRealtime()) },
        slotStore = PreferencesSlotStore(this),
        historyStore = PreferencesHistoryStore(this),
        log = AndroidMediaLog,
        wallClock = System::currentTimeMillis
    )

    private fun connectCarRenderer(renderer: BrowserMediaRenderer) {
        CarBrowserHolder.listener = object : CarBrowserHolder.Listener {
            override fun onCreated(browser: FieztaBrowser) = renderer.attach(BrowserMediaPlayback(browser.media))

            override fun onReleased() = renderer.detach()
        }
    }
}
