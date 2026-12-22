package proto.media.fiezta.app.config.wiring

import java.io.File
import java.nio.file.Files
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Test

class RollingLogFileTest {

    private val directory: File = Files.createTempDirectory("logs").toFile()

    @Test
    fun `lines go to the current file until it is full`() {
        val log = RollingLogFile(directory, maxBytes = 100, maxFiles = 3)
        log.append("first")
        log.append("second")
        assertEquals("first\nsecond\n", File(directory, "fiezta-0.log").readText())
    }

    @Test
    fun `a full file rolls over and the oldest one is dropped`() {
        val log = RollingLogFile(directory, maxBytes = 5, maxFiles = 2)
        log.append("aaaaa")
        log.append("bbbbb")
        log.append("ccccc")
        assertEquals("ccccc\n", File(directory, "fiezta-0.log").readText())
        assertEquals("bbbbb\n", File(directory, "fiezta-1.log").readText())
        assertFalse(File(directory, "fiezta-2.log").exists())
    }
}
