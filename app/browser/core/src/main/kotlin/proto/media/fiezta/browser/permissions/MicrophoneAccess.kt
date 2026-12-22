package proto.media.fiezta.browser.permissions

object MicrophoneAccess {

    fun storedAnswer(permission: SitePermission): Boolean? = when (permission) {
        SitePermission.ALLOWED -> true
        SitePermission.DENIED -> false
        SitePermission.ASK -> null
    }

    fun isGranted(choice: MicrophoneChoice?): Boolean = choice == MicrophoneChoice.ALWAYS || choice == MicrophoneChoice.ONCE

    fun toRemember(choice: MicrophoneChoice?): SitePermission? = when (choice) {
        MicrophoneChoice.ALWAYS -> SitePermission.ALLOWED
        MicrophoneChoice.DENY -> SitePermission.DENIED
        MicrophoneChoice.ONCE, null -> null
    }
}
