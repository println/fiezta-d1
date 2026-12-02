package proto.media.fiezta.support.webviewex.recovery

import android.content.Context
import android.net.ConnectivityManager
import android.net.Network
import android.net.NetworkCapabilities
import android.net.NetworkRequest
import android.os.Handler
import android.util.Log

internal class NetworkWatch(
    private val context: Context,
    private val handler: Handler,
    private val logPrefix: String
) {

    private var callback: ConnectivityManager.NetworkCallback? = null

    private val manager: ConnectivityManager?
        get() = context.getSystemService(ConnectivityManager::class.java)

    val isOnline: Boolean
        get() = try {
            val manager = manager
            val network = manager?.activeNetwork
            when {
                manager == null -> true
                network == null -> false
                else -> manager.getNetworkCapabilities(network)?.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET) == true
            }
        } catch (e: SecurityException) {
            true
        }

    fun whenAvailable(action: () -> Unit) {
        if (callback != null) return
        val manager = manager ?: return
        val watching = object : ConnectivityManager.NetworkCallback() {
            override fun onAvailable(network: Network) {
                handler.post {
                    stop()
                    action()
                }
            }
        }
        callback = watching
        try {
            manager.registerNetworkCallback(
                NetworkRequest.Builder().addCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET).build(),
                watching
            )
        } catch (e: SecurityException) {
            Log.w(TAG, "$logPrefix Cannot watch the network", e)
            callback = null
        }
    }

    fun stop() {
        val watching = callback ?: return
        callback = null
        try {
            manager?.unregisterNetworkCallback(watching)
        } catch (e: IllegalArgumentException) {
            Log.w(TAG, "$logPrefix Network callback was already gone", e)
        }
    }

    private companion object {
        const val TAG = "WebViewEx"
    }
}
