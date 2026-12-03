package proto.media.fiezta.app.shared.hyflex

import android.content.Context
import proto.media.fiezta.R
import proto.media.hyflex.api.HyflexTheme

fun appHyflexTheme(context: Context): HyflexTheme {
    fun color(id: Int) = context.resources.getColor(id, context.theme)
    return HyflexTheme(
        background = color(R.color.brandBackground),
        surface = color(R.color.brandBackgroundElevated),
        text = color(R.color.primaryText),
        mutedText = color(R.color.secondaryText),
        accent = color(R.color.brandPrimary),
        accentText = color(R.color.primaryText),
        secondaryAccent = color(R.color.brandSecondary),
        statusText = color(R.color.brandAuxAmber),
        iconTint = color(R.color.brandAuxPurple)
    )
}
