package proto.media.fiezta.support.webviewex.recovery

import android.content.Context
import android.net.http.SslError
import android.os.Handler
import android.util.Log
import android.webkit.SslErrorHandler
import android.webkit.WebView
import proto.media.fiezta.support.webviewex.ErrorAction
import proto.media.fiezta.support.webviewex.WebViewExListener
import proto.media.fiezta.support.webviewex.WebViewExTexts
import proto.media.fiezta.support.webviewex.error.ErrorPageRenderer
import proto.media.fiezta.support.webviewex.error.ErrorPageStyle
import proto.media.fiezta.support.webviewex.external.ExternalSchemeHandler
import proto.media.fiezta.support.webviewex.navigation.HostName
import proto.media.fiezta.support.webviewex.navigation.NavigationFailure
import proto.media.fiezta.support.webviewex.navigation.NavigationOrigin
import proto.media.fiezta.support.webviewex.navigation.NavigationTracker
import proto.media.fiezta.support.webviewex.navigation.NavigationTransaction
import proto.media.fiezta.support.webviewex.navigation.RecoveryPolicy
import proto.media.fiezta.support.webviewex.navigation.Scheme
import proto.media.fiezta.support.webviewex.navigation.SchemeMemory
import proto.media.fiezta.support.webviewex.navigation.SchemePolicy

internal interface RecoveryHost {
    val view: WebView?
    fun start(
        origin: NavigationOrigin,
        input: String,
        url: String,
        schemeGuessed: Boolean,
        fellBackToHttp: Boolean = false,
        recoveryAttempts: Int = 0
    ): NavigationTransaction
    fun goBack(): Boolean
    fun publishLoading()
}

internal class FailureRecovery(
    context: Context,
    texts: WebViewExTexts,
    style: ErrorPageStyle,
    private val handler: Handler,
    private val tracker: NavigationTracker,
    private val schemeMemory: SchemeMemory,
    private val recoveryPolicy: RecoveryPolicy,
    private val externalHandler: ExternalSchemeHandler,
    private val listeners: List<WebViewExListener>,
    private val browser: RecoveryHost,
    private val logPrefix: String
) {

    val errorPage = ErrorPageRenderer(context, texts, style, ::onErrorAction)

    var failure: NavigationFailure? = null
        private set

    private val network = NetworkWatch(context, handler, logPrefix)
    private var failedTransaction: NavigationTransaction? = null
    private var errorDocumentPending = false
    private var pendingReplay: Runnable? = null
    private var networkWakeups = 0

    fun onNavigationStarting(origin: NavigationOrigin) {
        cancel()
        if (origin != NavigationOrigin.RECOVERY) networkWakeups = 0
        failure = null
    }

    fun onMainFrameError(url: String, errorCode: Int, description: String) {
        Log.w(TAG, "$logPrefix main frame error url=$url code=$errorCode desc=$description")
        if (ABORT_MARKER in description) return
        val transaction = tracker.mainFrameFailure(url) ?: return
        val failure = NavigationFailure.classify(errorCode, description, network.isOnline)
        handle(transaction, failure, url, listOf("code $errorCode", description))
    }

    fun onSslError(handler: SslErrorHandler, error: SslError) {
        Log.w(TAG, "$logPrefix SSL error ${error.primaryError} on ${error.url}")
        handler.cancel()
        val transaction = tracker.strictFailure(error.url) ?: return
        handle(transaction, NavigationFailure.SslError, error.url, listOf("ssl error ${error.primaryError}"))
    }

    fun takeErrorDocumentPending(): Boolean = errorDocumentPending.also { errorDocumentPending = false }

    fun cancel() {
        pendingReplay?.let(handler::removeCallbacks)
        pendingReplay = null
        network.stop()
    }

    fun reset() {
        cancel()
        errorDocumentPending = false
        failure = null
        failedTransaction = null
        errorPage.invalidate()
    }

    private fun handle(transaction: NavigationTransaction, failure: NavigationFailure, failingUrl: String, details: List<String>) {
        val fallback = SchemePolicy.fallbackUrl(transaction, failure, schemeMemory.isPinnedToHttps(HostName.of(failingUrl)))
        if (fallback != null) {
            listeners.forEach { it.onSchemeFallback(fallback, HostName.of(fallback)) }
            browser.start(transaction.origin, transaction.input, fallback, schemeGuessed = true, fellBackToHttp = true)
            return
        }
        failedTransaction = transaction
        this.failure = failure
        Log.w(TAG, "$logPrefix navigation ${transaction.id} failed on $failingUrl: ${failure.kind} ${details.joinToString()}")
        browser.publishLoading()
        listeners.forEach { it.onNavigationFailed(transaction, failure) }
        val recovery = scheduleRecovery(transaction, failure)
        val view = browser.view ?: return
        errorDocumentPending = true
        errorPage.render(view, failingUrl, failure, offersHttpRetry(failingUrl, failure), details + failingUrl, recovery)
    }

    private fun offersHttpRetry(url: String, failure: NavigationFailure): Boolean =
        Scheme.of(url) == Scheme.HTTPS && (failure.isConnectionLevel || failure == NavigationFailure.Timeout)

    private fun scheduleRecovery(transaction: NavigationTransaction, failure: NavigationFailure): ErrorPageRenderer.Recovery? {
        val context = RecoveryPolicy.Context(
            requestedUrlStillCurrent = tracker.current?.id == transaction.id,
            viewAlive = browser.view != null,
            online = network.isOnline,
            networkWakeups = networkWakeups
        )
        val decision = recoveryPolicy.decide(failure, transaction, context)
        Log.d(TAG, "$logPrefix recovery for ${transaction.id}: $decision")
        return when (decision) {
            is RecoveryPolicy.Decision.RetryAfter -> {
                val replay = Runnable { replay(transaction, decision.attempt) }
                pendingReplay = replay
                handler.postDelayed(replay, decision.millis)
                ErrorPageRenderer.Recovery(decision.attempt, (decision.millis / 1000).toInt(), waitingForNetwork = false)
            }
            RecoveryPolicy.Decision.WaitForNetwork -> {
                network.whenAvailable {
                    networkWakeups++
                    replay(transaction, 0)
                }
                ErrorPageRenderer.Recovery(transaction.recoveryAttempts, 0, waitingForNetwork = true)
            }
            is RecoveryPolicy.Decision.GiveUp -> null
        }
    }

    private fun replay(transaction: NavigationTransaction, attempt: Int) {
        pendingReplay = null
        if (browser.view == null || tracker.current?.id != transaction.id) return
        browser.start(
            NavigationOrigin.RECOVERY, transaction.input, transaction.requestedUrl,
            transaction.schemeGuessed, transaction.fellBackToHttp, attempt
        )
    }

    private fun onErrorAction(action: ErrorAction) {
        val failed = failedTransaction ?: return
        when (action) {
            ErrorAction.RETRY -> browser.start(
                NavigationOrigin.RETRY, failed.input, failed.requestedUrl,
                failed.schemeGuessed, failed.fellBackToHttp
            )
            ErrorAction.RETRY_HTTP -> browser.start(
                NavigationOrigin.RETRY, failed.input,
                Scheme.HTTP.prefix + failed.requestedUrl.removePrefix(Scheme.HTTPS.prefix),
                schemeGuessed = true, fellBackToHttp = true
            )
            ErrorAction.GO_BACK -> browser.goBack()
            ErrorAction.OPEN_EXTERNALLY -> externalHandler.openInSystemBrowser(failed.requestedUrl)
            ErrorAction.CANCEL_RECOVERY -> {
                cancel()
                val current = failure ?: return
                browser.view?.let { errorPage.updateRecovery(it, null, offersHttpRetry(failed.requestedUrl, current)) }
            }
        }
    }

    private companion object {
        const val TAG = "WebViewEx"
        const val ABORT_MARKER = "ERR_ABORTED"
    }
}
