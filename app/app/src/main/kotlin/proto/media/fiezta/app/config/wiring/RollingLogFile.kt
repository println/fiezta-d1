package proto.media.fiezta.app.config.wiring

import java.io.File

class RollingLogFile(private val directory: File, private val maxBytes: Long, private val maxFiles: Int) {

    private val current = File(directory, fileName(0))

    fun append(line: String) {
        directory.mkdirs()
        if (current.length() >= maxBytes) roll()
        current.appendText(line + "\n")
    }

    private fun roll() {
        File(directory, fileName(maxFiles - 1)).delete()
        for (index in maxFiles - 2 downTo 0) File(directory, fileName(index)).renameTo(File(directory, fileName(index + 1)))
    }

    private fun fileName(index: Int) = "fiezta-$index.log"
}
