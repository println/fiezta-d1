package proto.media.fiezta.app.shared.hyflex

import android.content.Context
import proto.media.fiezta.R
import proto.media.hyflex.api.ErrorAction
import proto.media.hyflex.api.HyflexTexts
import proto.media.hyflex.navigation.NavigationFailure

class AppHyflexTexts(private val context: Context) : HyflexTexts {

    override fun title(failure: NavigationFailure): String = context.getString(R.string.error_page_title)

    override fun message(failure: NavigationFailure): String = when (failure) {
        NavigationFailure.Offline -> context.getString(R.string.error_msg_offline)
        NavigationFailure.DnsFailure -> context.getString(R.string.error_msg_dns)
        NavigationFailure.ConnectionRefused -> context.getString(R.string.error_msg_connection)
        NavigationFailure.Timeout -> context.getString(R.string.error_msg_timeout)
        NavigationFailure.SslError -> context.getString(R.string.error_page_ssl)
        NavigationFailure.CleartextBlocked -> context.getString(R.string.error_msg_cleartext)
        is NavigationFailure.HttpStatus -> context.getString(R.string.error_msg_http, failure.code)
        NavigationFailure.UnsupportedScheme -> context.getString(R.string.error_msg_scheme)
        NavigationFailure.AppNotInstalled -> context.getString(R.string.error_msg_app_missing)
        NavigationFailure.BlockedByContentFilter -> context.getString(R.string.error_msg_blocked)
        NavigationFailure.Unknown -> context.getString(R.string.error_msg_unknown)
    }

    override fun actionLabel(action: ErrorAction): String = context.getString(
        when (action) {
            ErrorAction.RETRY -> R.string.error_page_retry
            ErrorAction.RETRY_HTTP -> R.string.error_action_retry_http
            ErrorAction.GO_BACK -> R.string.error_action_back
            ErrorAction.OPEN_EXTERNALLY -> R.string.error_action_open_external
            ErrorAction.CANCEL_RECOVERY -> R.string.error_action_cancel_recovery
        }
    )

    override fun detailsLabel(): String = context.getString(R.string.error_details)

    override fun recovering(attempt: Int, seconds: Int): String = context.getString(R.string.error_recovering, attempt, seconds)

    override fun reconnecting(): String = context.getString(R.string.error_reconnecting)

    override fun waitingForNetwork(): String = context.getString(R.string.error_waiting_network)

    override fun microphoneQuestion(host: String): String = context.getString(R.string.microphone_prompt_title, host)

    override fun allowLabel(): String = context.getString(R.string.microphone_prompt_allow)

    override fun cancelLabel(): String = context.getString(R.string.car_prompt_cancel)
}
