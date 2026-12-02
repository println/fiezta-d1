package proto.media.fiezta.hyflex

import proto.media.fiezta.hyflex.navigation.WindowMode

data class HyflexConfig(
    val name: String,
    val searchUrl: (String) -> String,
    val windowMode: WindowMode = WindowMode.SAME_TAB,
    val allowUniversalFileAccess: Boolean = false
) {
    companion object {
        fun phone(searchUrl: (String) -> String) = HyflexConfig(
            name = "phone",
            searchUrl = searchUrl,
            allowUniversalFileAccess = true
        )
    }
}
