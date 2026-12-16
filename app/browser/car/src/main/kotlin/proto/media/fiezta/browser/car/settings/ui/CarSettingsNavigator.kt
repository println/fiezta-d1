package proto.media.fiezta.browser.car.settings.ui

import android.view.LayoutInflater
import android.view.View
import android.widget.FrameLayout
import android.widget.ImageButton
import android.widget.TextView
import proto.media.fiezta.browser.car.R
import proto.media.fiezta.browser.car.dialog.ui.CarCountdown
import proto.media.fiezta.browser.car.events.CarEvent
import proto.media.fiezta.browser.car.events.CarEventBus
import proto.media.fiezta.browser.car.events.CarEventHandler
import proto.media.fiezta.browser.car.projection.DriverSideMirror

class CarSettingsNavigator(
    private val panelView: CarSettingsPanelLayout,
    private val panelOutsideView: View,
    private val screenView: View,
    private val screenBody: FrameLayout,
    private val screenTitle: TextView,
    private val inflater: LayoutInflater,
    private val mirroredToDriver: () -> Boolean,
    private val events: () -> CarEventBus,
    private val onPanelClosedWhenIdle: () -> Unit
) : CarEventHandler {
    private var currentScreen: CarSettingsScreen? = null
    private val selection = CarSettingsSelection(panelView, panelView.findViewById<ImageButton>(R.id.settings_panel_close))
    private val idleTimer = CarCountdown(panelView.findViewById(R.id.settings_panel_countdown), PANEL_IDLE_TIMEOUT_MILLIS) {
        closeAll()
        onPanelClosedWhenIdle()
    }

    init {
        panelOutsideView.setOnClickListener { closeAll() }
        panelView.onUserActivity = { if (isPanelOpen()) restartIdleCountdown() }
    }

    fun release() {
        idleTimer.cancel()
        events().release(this)
    }

    override fun handle(event: CarEvent, commandId: String) {
        restartIdleCountdown()
        when (event) {
            CarEvent.LEFT -> selection.move(forward = false)
            CarEvent.RIGHT -> selection.move(forward = true)
            CarEvent.COMMIT -> selection.press()
            else -> passOn(event, commandId)
        }
    }

    fun isPanelOpen(): Boolean = panelView.visibility == View.VISIBLE

    fun isScreenOpen(): Boolean = screenView.visibility == View.VISIBLE

    fun isAnyOpen(): Boolean = isPanelOpen() || isScreenOpen()

    fun openPanel() {
        screenView.visibility = View.GONE
        panelView.visibility = View.VISIBLE
        panelOutsideView.visibility = View.VISIBLE
        selection.reset()
        events().take(this)
        restartIdleCountdown()
    }

    fun open(screen: CarSettingsScreen) {
        closeCurrentScreen()
        val screenContent = screen.createView(inflater, screenBody)
        if (mirroredToDriver()) DriverSideMirror.flip(screenContent)
        screenBody.addView(screenContent)
        screenTitle.text = screen.title
        currentScreen = screen
        release()
        panelView.visibility = View.GONE
        screenView.visibility = View.VISIBLE
        panelOutsideView.visibility = View.GONE
        screen.onShown()
    }

    fun setTitle(title: CharSequence) {
        screenTitle.text = title
    }

    fun back(): Boolean {
        if (!isScreenOpen()) {
            return false
        }
        if (currentScreen?.handleBack() == true) {
            return true
        }
        closeCurrentScreen()
        screenView.visibility = View.GONE
        panelView.visibility = View.VISIBLE
        panelOutsideView.visibility = View.VISIBLE
        events().take(this)
        restartIdleCountdown()
        return true
    }

    fun closeAll() {
        release()
        closeCurrentScreen()
        screenView.visibility = View.GONE
        panelView.visibility = View.GONE
        panelOutsideView.visibility = View.GONE
    }

    private fun restartIdleCountdown() = idleTimer.restart()

    private fun passOn(event: CarEvent, commandId: String) {
        events().release(this)
        events().publish(event, commandId = commandId)
        if (isPanelOpen()) events().take(this)
    }

    private fun closeCurrentScreen() {
        currentScreen?.onHidden()
        currentScreen = null
        screenBody.removeAllViews()
    }

    private companion object {
        const val PANEL_IDLE_TIMEOUT_MILLIS = 8000L
    }
}
