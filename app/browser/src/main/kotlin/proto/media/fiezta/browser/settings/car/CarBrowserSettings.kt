package proto.media.fiezta.browser.settings.car

import android.content.Context
import android.content.SharedPreferences

object CarBrowserSettings {

    const val KEY_RESUME_ON_FOCUS = "pref_resume_on_focus"
    const val KEY_SAFETY_WARNING = "pref_safety_warning"
    const val KEY_ZOOM = "pref_zoom"
    const val KEY_CAR_TOOLBAR_POSITION = "pref_car_toolbar_position"
    const val KEY_CAR_DRIVER_SIDE = "pref_car_driver_side"
    const val KEY_CAR_STEERING_WHEEL_SIDE = "pref_car_steering_wheel_side"
    const val KEY_CAR_TOOLBAR_AUTO_HIDE = "pref_car_toolbar_auto_hide"
    const val KEY_CAR_BOOKMARKS_BAR = "pref_car_bookmarks_bar"
    const val KEY_CAR_MENU_BUBBLE_X = "pref_car_menu_bubble_x"
    const val KEY_CAR_MENU_BUBBLE_Y = "pref_car_menu_bubble_y"
    const val KEY_CAR_FULLSCREEN_CONTROLS_X = "pref_car_fullscreen_controls_x"
    const val KEY_CAR_FULLSCREEN_CONTROLS_Y = "pref_car_fullscreen_controls_y"
    const val KEY_CAR_FULLSCREEN_CONTROLS_LAYOUT = "pref_car_fullscreen_controls_layout"

    private fun prefs(context: Context): SharedPreferences =
        context.getSharedPreferences("${context.packageName}_preferences", Context.MODE_PRIVATE)

    fun getZoomPercent(context: Context): Int {
        val value = prefs(context).getString(KEY_ZOOM, "100")
        return value?.toIntOrNull() ?: 100
    }

    fun setZoomPercent(context: Context, percent: Int) {
        prefs(context).edit().putString(KEY_ZOOM, percent.toString()).apply()
    }

    fun getCarToolbarPosition(context: Context): String {
        return prefs(context).getString(KEY_CAR_TOOLBAR_POSITION, ToolbarPosition.VALUE_DRIVER_SIDE)!!
    }

    fun setCarToolbarPosition(context: Context, position: String) {
        prefs(context).edit().putString(KEY_CAR_TOOLBAR_POSITION, position).apply()
    }

    fun getCarDriverSide(context: Context): ScreenSide {
        val reportedByCar = ScreenSide.parse(prefs(context).getString(KEY_CAR_DRIVER_SIDE, null))
        return getCarSteeringWheelSide(context).resolve(reportedByCar)
    }

    fun setCarReportedDriverSide(context: Context, side: ScreenSide) {
        prefs(context).edit().putString(KEY_CAR_DRIVER_SIDE, side.value).apply()
    }

    fun getCarSteeringWheelSide(context: Context): SteeringWheelSide {
        return SteeringWheelSide.parse(prefs(context).getString(KEY_CAR_STEERING_WHEEL_SIDE, null))
    }

    fun setCarSteeringWheelSide(context: Context, side: SteeringWheelSide) {
        prefs(context).edit().putString(KEY_CAR_STEERING_WHEEL_SIDE, side.value).apply()
    }

    fun isCarToolbarAutoHide(context: Context): Boolean {
        return prefs(context).getBoolean(KEY_CAR_TOOLBAR_AUTO_HIDE, false)
    }

    fun setCarToolbarAutoHide(context: Context, enabled: Boolean) {
        prefs(context).edit().putBoolean(KEY_CAR_TOOLBAR_AUTO_HIDE, enabled).apply()
    }

    fun isCarBookmarksBarVisible(context: Context): Boolean {
        return prefs(context).getBoolean(KEY_CAR_BOOKMARKS_BAR, false)
    }

    fun setCarBookmarksBarVisible(context: Context, visible: Boolean) {
        prefs(context).edit().putBoolean(KEY_CAR_BOOKMARKS_BAR, visible).apply()
    }

    fun getCarMenuBubblePosition(context: Context): Pair<Float, Float>? {
        val prefs = prefs(context)
        if (!prefs.contains(KEY_CAR_MENU_BUBBLE_X) || !prefs.contains(KEY_CAR_MENU_BUBBLE_Y)) return null
        return Pair(prefs.getFloat(KEY_CAR_MENU_BUBBLE_X, 0f), prefs.getFloat(KEY_CAR_MENU_BUBBLE_Y, 0f))
    }

    fun setCarMenuBubblePosition(context: Context, xFraction: Float, yFraction: Float) {
        prefs(context).edit().putFloat(KEY_CAR_MENU_BUBBLE_X, xFraction).putFloat(KEY_CAR_MENU_BUBBLE_Y, yFraction).apply()
    }

    fun clearCarMenuBubblePosition(context: Context) {
        prefs(context).edit().remove(KEY_CAR_MENU_BUBBLE_X).remove(KEY_CAR_MENU_BUBBLE_Y).apply()
    }

    fun getCarFullscreenControlsPosition(context: Context, layout: String): Pair<Float, Float>? {
        val prefs = prefs(context)
        if (!prefs.contains(KEY_CAR_FULLSCREEN_CONTROLS_X) || !prefs.contains(KEY_CAR_FULLSCREEN_CONTROLS_Y)) return null
        if (prefs.getString(KEY_CAR_FULLSCREEN_CONTROLS_LAYOUT, null) != layout) return null
        return Pair(prefs.getFloat(KEY_CAR_FULLSCREEN_CONTROLS_X, 0f), prefs.getFloat(KEY_CAR_FULLSCREEN_CONTROLS_Y, 0f))
    }

    fun setCarFullscreenControlsPosition(context: Context, layout: String, xFraction: Float, yFraction: Float) {
        prefs(context).edit()
            .putString(KEY_CAR_FULLSCREEN_CONTROLS_LAYOUT, layout)
            .putFloat(KEY_CAR_FULLSCREEN_CONTROLS_X, xFraction)
            .putFloat(KEY_CAR_FULLSCREEN_CONTROLS_Y, yFraction)
            .apply()
    }

    fun clearCarFullscreenControlsPosition(context: Context) {
        prefs(context).edit()
            .remove(KEY_CAR_FULLSCREEN_CONTROLS_LAYOUT)
            .remove(KEY_CAR_FULLSCREEN_CONTROLS_X)
            .remove(KEY_CAR_FULLSCREEN_CONTROLS_Y)
            .apply()
    }

    fun isSafetyWarningEnabled(context: Context): Boolean = prefs(context).getBoolean(KEY_SAFETY_WARNING, false)

    fun isResumeOnFocus(context: Context): Boolean = prefs(context).getBoolean(KEY_RESUME_ON_FOCUS, true)
}
