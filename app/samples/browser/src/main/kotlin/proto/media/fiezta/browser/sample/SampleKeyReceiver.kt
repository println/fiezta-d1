package proto.media.fiezta.browser.sample

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.os.Build
import android.view.KeyEvent
import proto.media.fiezta.browser.keys.KeyInput

class SampleKeyReceiver(private val input: () -> KeyInput) : BroadcastReceiver() {

    override fun onReceive(context: Context, intent: Intent) {
        val keyCode = KeyEvent.keyCodeFromString(intent.getStringExtra(EXTRA_KEY) ?: return)
        if (keyCode != KeyEvent.KEYCODE_UNKNOWN) input().sendKey(keyCode)
    }

    fun register(context: Context) {
        val filter = IntentFilter(ACTION_SEND_KEY)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            context.registerReceiver(this, filter, Context.RECEIVER_EXPORTED)
        } else {
            context.registerReceiver(this, filter)
        }
    }

    fun unregister(context: Context) = context.unregisterReceiver(this)

    private companion object {
        const val ACTION_SEND_KEY = "proto.media.fiezta.browser.sample.SEND_KEY"
        const val EXTRA_KEY = "key"
    }
}
