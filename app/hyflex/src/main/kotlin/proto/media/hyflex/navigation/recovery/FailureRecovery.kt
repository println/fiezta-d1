package proto.media.hyflex.navigation.recovery

import android.content.Context
import android.net.http.SslError
import android.os.Handler
import android.webkit.SslErrorHandler
import android.webkit.WebView
import proto.media.hyflex.api.ErrorAction
import proto.media.hyflex.api.NavigationListener
import proto.media.hyflex.api.HyflexTheme
import proto.media.hyflex.api.HyflexTexts
import proto.media.hyflex.errorpage.ErrorPageRenderer
import proto.media.hyflex.errorpage.ErrorPageStyle
import proto.media.hyflex.externalapps.ExternalSchemeHandler
import proto.media.hyflex.navigation.HostName
import proto.media.hyflex.navigation.NavigationFailure
import proto.media.hyflex.navigation.NavigationOrigin
import proto.media.hyflex.navigation.NavigationTracker
import proto.media.hyflex.navigation.NavigationTransaction
import proto.media.hyflex.navigation.RecoveryPolicy
import proto.media.hyflex.navigation.Scheme
import proto.media.hyflex.navigation.SchemeMemory
import proto.media.hyflex.navigation.SchemePolicy
import timber.log.Timber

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
    texts: () -> HyflexTexts,
    theme: () -> HyflexTheme,
    style: ErrorPageStyle,
    private val handler: Handler,
    private val tracker: NavigationTracker,
    private val schemeMemory: SchemeMemory,
    private val recoveryPolicy: RecoveryPolicy,
    private val externalHandler: ExternalSchemeHandler,
    private val listeners: List<NavigationListener>,
    private val browser: RecoveryHost,
    private val logPrefix: String
) {

    val errorPage = ErrorPageRenderer(context, texts, theme, style, ::onErrorAction)

    var failure: NavigationFailure? = null
        private set

    private val network = NetworkWatch(context, handler, logPrefix)
    private var failedTransaction: NavigationTransaction? = null
    private var errorDocumentPending = false
    private var pendingReplay: Runnable? = null
    private var responseWatch: Runnable? = null
    private var networkWakeups = 0

    fun onNavigationStarting(origin: NavigationOrigin) {
        cancel()
        if (origin != NavigationOrigin.RECOVERY) networkWakeups = 0
        failure = null
    }

    fun onMainFrameError(url: String, errorCode: Int, description: String) {
        Timber.tag(TAG).w("$logPrefix main frame error code=$errorCode desc=$description")
        if (ABORT_MARKER in description) return
        val transaction = tracker.mainFrameFailure(url) ?: return
        val failure = NavigationFailure.classify(errorCode, description, network.isOnline)
        handle(transaction, failure, url, listOf("code $errorCode", description))
    }

    fun watchForResponse(transaction: NavigationTransaction) {
        responseWatch?.let(handler::removeCallbacks)
        val watch = Runnable { onNoResponse(transaction.id) }
        responseWatch = watch
        handler.postDelayed(watch, NO_RESPONSE_TIMEOUT_MILLIS)
    }

    private fun onNoResponse(transactionId: Long) {
        responseWatch = null
        val waiting = tracker.current?.takeIf { it.id == transactionId && !it.isTerminal && !it.documentCommitted } ?: return
        val transaction = tracker.strictFailure(waiting.requestedUrl) ?: return
        handle(transaction, NavigationFailure.Timeout, waiting.requestedUrl, listOf("no response in ${NO_RESPONSE_TIMEOUT_MILLIS / 1000} s"))
    }

    fun onMainFrameHttpError(url: String, statusCode: Int) {
        val transaction = tracker.current?.takeUnless { it.isTerminal || !it.involves(url) } ?: return
        report(transaction, NavigationFailure.HttpStatus(statusCode), url, listOf("status $statusCode"))
    }

    fun onSslError(handler: SslErrorHandler, error: SslError) {
        Timber.tag(TAG).w("$logPrefix SSL error ${error.primaryError}")
        handler.cancel()
        val transaction = tracker.strictFailure(error.url) ?: return
        handle(transaction, NavigationFailure.SslError, error.url, listOf("ssl error ${error.primaryError}"))
    }

    fun takeErrorDocumentPending(): Boolean = errorDocumentPending.also { errorDocumentPending = false }

    fun cancel() {
        pendingReplay?.let(handler::removeCallbacks)
        pendingReplay = null
        responseWatch?.let(handler::removeCallbacks)
        responseWatch = null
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
            Timber.tag(TAG).d("$logPrefix navigation ${transaction.id} falls back to http")
            listeners.forEach { it.onSchemeFallback(fallback, HostName.of(fallback)) }
            browser.start(transaction.origin, transaction.input, fallback, schemeGuessed = true, fellBackToHttp = true)
            return
        }
        report(transaction, failure, failingUrl, details)
        val recovery = scheduleRecovery(transaction, failure)
        val view = browser.view ?: return
        errorDocumentPending = true
        errorPage.render(view, failingUrl, failure, offersHttpRetry(failingUrl, failure), details + failingUrl, recovery)
    }

    private fun report(transaction: NavigationTransaction, failure: NavigationFailure, failingUrl: String, details: List<String>) {
        failedTransaction = transaction
        this.failure = failure
        Timber.tag(TAG).w("$logPrefix navigation ${transaction.id} failed: ${failure.kind} ${details.joinToString()}")
        browser.publishLoading()
        listeners.forEach { it.onNavigationFailed(transaction, failure) }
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
        Timber.tag(TAG).d("$logPrefix recovery for ${transaction.id}: $decision")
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
        if (browser.view == null || tracker.current?.id != transaction.id) {
            Timber.tag(TAG).d("$logPrefix replay of ${transaction.id} dropped: page gone or navigated away")
            return
        }
        browser.start(
            NavigationOrigin.RECOVERY, transaction.input, transaction.requestedUrl,
            transaction.schemeGuessed, transaction.fellBackToHttp, attempt
        )
    }

    private fun onErrorAction(action: ErrorAction) {
        val failed = failedTransaction ?: return Timber.tag(TAG).d("$logPrefix error action $action without a failed navigation")
        Timber.tag(TAG).d("$logPrefix error action $action for ${failed.id}")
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
        const val TAG = "HyflexView"
        const val ABORT_MARKER = "ERR_ABORTED"
        const val NO_RESPONSE_TIMEOUT_MILLIS = 30_000L
    }
}
