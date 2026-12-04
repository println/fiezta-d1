package proto.media.fiezta.browser.phone.permissions.ui

import android.app.AlertDialog
import android.content.Context
import proto.media.fiezta.browser.permissions.MicrophoneChoice
import proto.media.fiezta.browser.permissions.MicrophonePrompt
import proto.media.fiezta.browser.phone.R

class PhoneMicrophonePrompt(private val context: Context) : MicrophonePrompt {

    override fun ask(host: String, answer: (MicrophoneChoice?) -> Unit) {
        val choices = MicrophoneChoice.values()
        var chosen: MicrophoneChoice? = null
        AlertDialog.Builder(context, R.style.DialogStyle)
            .setTitle(context.getString(R.string.browser_microphone_question, host))
            .setItems(choices.map { context.getString(labelOf(it)) }.toTypedArray()) { _, index -> chosen = choices[index] }
            .setOnDismissListener { answer(chosen) }
            .show()
    }

    private fun labelOf(choice: MicrophoneChoice): Int = when (choice) {
        MicrophoneChoice.ALWAYS -> R.string.microphone_prompt_allow_always
        MicrophoneChoice.ONCE -> R.string.microphone_prompt_allow_once
        MicrophoneChoice.DENY -> R.string.microphone_prompt_deny
    }
}
