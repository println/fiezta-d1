package proto.media.fiezta.app.config.wiring

import android.app.Application
import android.app.UiModeManager
import android.content.SharedPreferences
import android.content.res.Configuration
import android.os.Build
import android.preference.PreferenceManager
import android.os.Handler
import android.os.Looper
import android.os.SystemClock
import proto.media.daybreak.server.MediaServer
import proto.media.fiezta.BuildConfig
import proto.media.fiezta.browser.FieztaBrowser
import proto.media.fiezta.browser.FieztaBrowsers
import proto.media.fiezta.browser.BrowserInstance
import proto.media.fiezta.player.PlayerService
import timber.log.Timber

class MyApplication : Application() {

    private val main = Handler(Looper.getMainLooper())

    override fun onCreate() {
        super.onCreate()
        plantLogTrees()
        FieztaBrowsers.init(this)
        PlayerService.addKeyListener(PlayerKeyRouter { FieztaBrowsers.car.current }::onKey)
        val mediaServer = createMediaServer()
        connectCarRenderer(BrowserMediaRenderer(mediaServer) { BrowserMediaPlayback(FieztaBrowsers.car.obtain(this).media) })
        mediaServer.connect(PlayerMediaClient(this) { query -> FieztaBrowsers.car.obtain(this).voiceSearch.search(query) })
        Thread.setDefaultUncaughtExceptionHandler(MyExceptionHandler())
    }

    private fun plantLogTrees() {
        if (!BuildConfig.DEBUG) return Timber.plant(WarningsOnlyTree())
        Timber.plant(Timber.DebugTree())
        getExternalFilesDir(LOG_DIRECTORY)?.let { Timber.plant(FileLogTree(RollingLogFile(it, LOG_FILE_BYTES, LOG_FILES))) }
        val inCar = getSystemService(UiModeManager::class.java)?.currentModeType == Configuration.UI_MODE_TYPE_CAR
        PreferenceManager.getDefaultSharedPreferences(this).registerOnSharedPreferenceChangeListener(logPreferenceChange)
        Timber.tag("Session").i(
            "process start: version=${BuildConfig.VERSION_NAME}, code=${BuildConfig.VERSION_CODE}, device=${Build.MANUFACTURER} ${Build.MODEL}, " +
                "android=${Build.VERSION.RELEASE}, carMode=$inCar"
        )
    }

    private val logPreferenceChange = SharedPreferences.OnSharedPreferenceChangeListener { prefs, key ->
        val value = prefs.all[key]
        Timber.tag("Settings").d("preference changed: $key=${if (value is Boolean || value is Number) value else "(text)"}")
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
        FieztaBrowsers.car.addListener(object : BrowserInstance.Listener {
            override fun onCreated(browser: FieztaBrowser) = renderer.attach(BrowserMediaPlayback(browser.media))

            override fun onReleased() = renderer.detach()
        })
    }

    private companion object {
        const val LOG_DIRECTORY = "logs"
        const val LOG_FILE_BYTES = 2L * 1024 * 1024
        const val LOG_FILES = 10
    }
}
