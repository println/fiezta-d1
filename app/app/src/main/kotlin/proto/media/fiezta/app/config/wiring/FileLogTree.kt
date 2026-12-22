package proto.media.fiezta.app.config.wiring

import android.os.Process
import android.util.Log
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.concurrent.Executors
import timber.log.Timber

class FileLogTree(private val file: RollingLogFile) : Timber.Tree() {

    private val writer = Executors.newSingleThreadExecutor { Thread(it, "file-log").apply { isDaemon = true } }
    private val time = SimpleDateFormat("MM-dd HH:mm:ss.SSS", Locale.US)

    override fun log(priority: Int, tag: String?, message: String, t: Throwable?) {
        val line = "${time.format(Date())} ${LEVELS[priority] ?: "?"}/${tag ?: "-"}(${Process.myPid()}): $message" +
            (t?.let { "\n" + Log.getStackTraceString(it) } ?: "")
        writer.execute { runCatching { file.append(line) } }
    }

    private companion object {
        val LEVELS = mapOf(Log.VERBOSE to "V", Log.DEBUG to "D", Log.INFO to "I", Log.WARN to "W", Log.ERROR to "E", Log.ASSERT to "A")
    }
}
