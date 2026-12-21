package proto.media.hyflex.pagescripts

import android.os.Handler
import android.os.Looper
import android.webkit.JavascriptInterface
import proto.media.hyflex.media.playback.MediaElementEvent
import proto.media.hyflex.media.nowplaying.MediaStateReading
import timber.log.Timber

internal class DocumentBridge(
    private val deliver: (String, DocumentStage, String?) -> Unit,
    private val deliverMedia: (String, MediaElementEvent, Double) -> Unit,
    private val deliverMediaState: (MediaStateReading) -> Unit
) {

    private val handler = Handler(Looper.getMainLooper())

    @JavascriptInterface
    fun onStage(documentId: String, stage: String, url: String?) {
        val parsed = DocumentStage.fromJs(stage) ?: return Timber.tag(TAG).d("unknown document stage $stage")
        handler.post { deliver(documentId, parsed, url) }
    }

    @JavascriptInterface
    fun onMediaEvent(documentId: String, event: String, positionSeconds: Double) {
        val parsed = MediaElementEvent.fromJs(event) ?: return Timber.tag(TAG).d("unknown media event $event")
        handler.post { deliverMedia(documentId, parsed, positionSeconds) }
    }

    @JavascriptInterface
    fun onMediaState(
        documentId: String, presence: String, playback: String, positionSeconds: Double, durationSeconds: Double,
        title: String?, artist: String?, album: String?, artworkUrl: String?, actions: String?, nextSample: Double
    ) {
        val reading = MediaStateReading(
            documentId, presence, playback, positionSeconds, durationSeconds, title, artist, album, artworkUrl, actions, nextSample
        )
        handler.post { deliverMediaState(reading) }
    }

    companion object {
        const val NAME = "hyflexdoc"
        private const val TAG = "DocumentBridge"
    }
}
