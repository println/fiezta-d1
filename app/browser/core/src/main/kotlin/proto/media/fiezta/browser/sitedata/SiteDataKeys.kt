package proto.media.fiezta.browser.sitedata

enum class SiteKey(val entryName: String) {
    AD_BLOCK("pref.adblock"),
    DESKTOP("pref.desktop"),
    AUTO_FULLSCREEN("pref.autofullscreen"),
    FULLSCREEN_NATIVE("pref.fullscreen.native"),
    COVER_POSITION("pref.cover.position"),
    MICROPHONE("pref.microphone"),
    COLOR("learned.color")
}

object SiteDataKeys {
    private const val SEPARATOR = '/'
    private const val LEGACY_DESKTOP_PREFIX = "desktop_"
    private const val LEGACY_AD_BLOCK_PREFIX = "adblock_"

    fun of(domain: String, key: SiteKey): String = "$domain$SEPARATOR${key.entryName}"

    fun prefixOf(domain: String): String = "$domain$SEPARATOR"

    fun entryName(storedKey: String): String = storedKey.substringAfter(SEPARATOR)

    fun fromLegacySiteSettings(legacyKey: String): String? = when {
        legacyKey.startsWith(LEGACY_DESKTOP_PREFIX) ->
            of(legacyKey.removePrefix(LEGACY_DESKTOP_PREFIX), SiteKey.DESKTOP)
        legacyKey.startsWith(LEGACY_AD_BLOCK_PREFIX) ->
            of(legacyKey.removePrefix(LEGACY_AD_BLOCK_PREFIX), SiteKey.AD_BLOCK)
        else -> null
    }

    fun fromLegacySiteColor(legacyKey: String): String = of(legacyKey, SiteKey.COLOR)
}
