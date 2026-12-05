package proto.media.fiezta.support.plugins.activation

import java.util.Locale

object PluginLocales {

    fun candidates(locale: Locale, defaultLocale: String): List<String> =
        listOfNotNull(
            locale.country.takeIf { it.isNotEmpty() }?.let { "${locale.language}_$it" },
            locale.language.takeIf { it.isNotEmpty() },
            defaultLocale
        ).distinct()
}
