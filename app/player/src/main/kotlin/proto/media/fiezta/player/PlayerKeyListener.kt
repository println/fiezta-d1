package proto.media.fiezta.player

import android.view.KeyEvent

fun interface PlayerKeyListener {
    fun onKey(event: KeyEvent, commandId: String): Boolean
}
