package proto.media.fiezta.features.domain.car.browser

import android.view.KeyEvent
import android.view.View
import proto.media.fiezta.R

class CarExternalLinkPrompt(
    private val prompt: View,
    private val onOpen: (url: String) -> Unit,
    private val onDismissed: () -> Unit
) {

    private val openButton = prompt.findViewById<View>(R.id.external_link_prompt_open)
    private val cancelButton = prompt.findViewById<View>(R.id.external_link_prompt_cancel)
    private var pendingUrl: String? = null

    init {
        cancelButton.setOnClickListener { dismiss() }
        openButton.setOnClickListener {
            val url = pendingUrl
            dismiss()
            url?.let(onOpen)
        }
        val backDismisses = View.OnKeyListener { _, keyCode, event ->
            if (keyCode != KeyEvent.KEYCODE_BACK) return@OnKeyListener false
            if (event.action == KeyEvent.ACTION_UP) dismiss()
            true
        }
        listOf(openButton, cancelButton).forEach { button ->
            button.setOnKeyListener(backDismisses)
            button.setOnFocusChangeListener { focused, hasFocus -> focused.isActivated = hasFocus }
        }
    }

    private val isShown: Boolean
        get() = prompt.visibility == View.VISIBLE

    fun show(url: String) {
        pendingUrl = url
        prompt.visibility = View.VISIBLE
        prompt.bringToFront()
        cancelButton.isActivated = false
        openButton.isActivated = true
        openButton.requestFocus()
    }

    fun dismiss() {
        if (!isShown) return
        pendingUrl = null
        prompt.visibility = View.GONE
        onDismissed()
    }
}
