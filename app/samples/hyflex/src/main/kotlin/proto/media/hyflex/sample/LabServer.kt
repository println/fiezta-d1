package proto.media.hyflex.sample

import android.content.res.AssetManager
import java.io.ByteArrayOutputStream
import java.net.InetAddress
import java.net.ServerSocket
import java.net.Socket
import java.nio.ByteBuffer
import java.nio.ByteOrder
import kotlin.concurrent.thread
import kotlin.math.PI
import kotlin.math.sin

class LabServer(private val assets: AssetManager) {

    private val socket = ServerSocket(0, 16, InetAddress.getByName("127.0.0.1"))
    private val tone: ByteArray by lazy { sineWave(TONE_SECONDS) }
    private val clip: ByteArray by lazy { asset("clip.mp4") }

    val origin: String = "http://127.0.0.1:${socket.localPort}"

    fun start() {
        thread(name = "lab-server", isDaemon = true) {
            while (!socket.isClosed) {
                val client = runCatching { socket.accept() }.getOrNull() ?: break
                thread(name = "lab-client", isDaemon = true) { runCatching { serve(client) } }
            }
        }
    }

    fun stop() = socket.close()

    private fun serve(client: Socket) {
        val reader = client.getInputStream().bufferedReader()
        val path = reader.readLine()?.split(' ')?.getOrNull(1)?.substringBefore('?') ?: return client.close()
        val headers = generateSequence { reader.readLine()?.takeIf { it.isNotEmpty() } }.toList()
        val rangeStart = headers.firstNotNullOfOrNull { RANGE.find(it)?.groupValues?.get(1)?.toInt() }
        when {
            path.startsWith("/hang") -> return
            path.startsWith("/slow") -> Thread.sleep(SLOW_MILLIS)
        }
        client.use {
            when {
                path == "/tone.wav" -> respondMedia(it, "audio/wav", tone, rangeStart)
                path == "/clip.mp4" -> respondMedia(it, "video/mp4", clip, rangeStart)
                path.startsWith("/form") -> respond(it, 200, "text/html; charset=utf-8", asset("form.html"))
                path.startsWith("/spa") -> respond(it, 200, "text/html; charset=utf-8", asset("spa-media.html"))
                path.startsWith("/media") -> respond(it, 200, "text/html; charset=utf-8", asset("media.html"))
                path.startsWith("/status/") -> respond(it, path.removePrefix("/status/").toInt(), "text/html", ByteArray(0))
                else -> respond(it, 200, "text/html; charset=utf-8", asset("lab.html"))
            }
        }
    }

    private fun asset(name: String) = assets.open(name).use { it.readBytes() }

    private fun respondMedia(client: Socket, type: String, body: ByteArray, rangeStart: Int?) {
        if (rangeStart == null) return respond(client, 200, type, body)
        val from = rangeStart.coerceAtMost(body.size)
        val range = "Content-Range: bytes $from-${body.size - 1}/${body.size}\r\n"
        respond(client, 206, type, body.copyOfRange(from, body.size), range)
    }

    private fun respond(client: Socket, status: Int, type: String, body: ByteArray, extraHeaders: String = "") {
        client.getOutputStream().apply {
            write(header(status, type, body.size, extraHeaders).toByteArray())
            write(body)
            flush()
        }
    }

    private fun header(status: Int, type: String, length: Int, extraHeaders: String = "") =
        "HTTP/1.1 $status X\r\nContent-Type: $type\r\nContent-Length: $length\r\n" +
            "Accept-Ranges: bytes\r\n$extraHeaders" +
            "Cache-Control: no-store\r\nConnection: close\r\n\r\n"

    private fun sineWave(seconds: Int): ByteArray {
        val samples = SAMPLE_RATE * seconds
        val pcm = ByteBuffer.allocate(samples * 2).order(ByteOrder.LITTLE_ENDIAN)
        repeat(samples) { pcm.putShort((sin(2 * PI * 440 * it / SAMPLE_RATE) * 3000).toInt().toShort()) }
        val header = ByteBuffer.allocate(44).order(ByteOrder.LITTLE_ENDIAN).apply {
            put("RIFF".toByteArray()); putInt(36 + samples * 2); put("WAVEfmt ".toByteArray())
            putInt(16); putShort(1); putShort(1); putInt(SAMPLE_RATE); putInt(SAMPLE_RATE * 2)
            putShort(2); putShort(16); put("data".toByteArray()); putInt(samples * 2)
        }
        return ByteArrayOutputStream().apply { write(header.array()); write(pcm.array()) }.toByteArray()
    }

    private companion object {
        const val SAMPLE_RATE = 8000
        const val TONE_SECONDS = 60
        const val SLOW_MILLIS = 4000L
        val RANGE = Regex("^Range: bytes=(\\d+)-", RegexOption.IGNORE_CASE)
    }
}
