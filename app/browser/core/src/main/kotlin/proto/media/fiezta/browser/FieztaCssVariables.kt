package proto.media.fiezta.browser

import android.content.Context

internal fun fieztaCssVariables(context: Context): Map<String, String> {
    fun hex(id: Int) = String.format("#%06X", context.getColor(id) and 0xFFFFFF)
    val primary = hex(R.color.brandPrimary)
    val secondary = hex(R.color.brandSecondary)
    return mapOf(
        "--fiezta-primary" to primary,
        "--fiezta-secondary" to secondary,
        "--fiezta-purple" to hex(R.color.brandAuxPurple),
        "--fiezta-amber" to hex(R.color.brandAuxAmber),
        "--fiezta-background" to hex(R.color.brandBackground),
        "--fiezta-background-elevated" to hex(R.color.brandBackgroundElevated),
        "--fiezta-text" to hex(R.color.primaryText),
        "--fiezta-text-secondary" to hex(R.color.secondaryText),
        "--fiezta-gradient" to "linear-gradient(90deg, $primary, ${hex(R.color.brandGradientMid)} 50%, $secondary)"
    )
}
