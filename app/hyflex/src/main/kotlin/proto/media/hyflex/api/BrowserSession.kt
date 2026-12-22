package proto.media.hyflex.api

import proto.media.hyflex.navigation.NavigationFailure

data class BrowserSession(
    val url: String?,
    val host: String?,
    val title: String?,
    val isSecure: Boolean,
    val isLoading: Boolean,
    val failure: NavigationFailure?,
    val isErrorDocument: Boolean
)
