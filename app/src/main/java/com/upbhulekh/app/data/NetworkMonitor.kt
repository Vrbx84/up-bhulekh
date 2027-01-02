package com.upbhulekh.app.data

import android.content.Context
import android.net.ConnectivityManager
import android.net.Network
import android.net.NetworkCapabilities
import android.net.NetworkRequest
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.State
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.ui.platform.LocalContext

/**
 * Lightweight live connectivity observer using ConnectivityManager callbacks.
 * Never polls; unregisters cleanly when the Composable leaves composition.
 */
object NetworkMonitor {
    fun isOnlineNow(context: Context): Boolean {
        val cm = context.getSystemService(Context.CONNECTIVITY_SERVICE) as? ConnectivityManager
            ?: return true
        val network = cm.activeNetwork ?: return false
        val caps = cm.getNetworkCapabilities(network) ?: return false
        return caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET) &&
            caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_VALIDATED)
    }

    @Composable
    fun rememberIsOnline(): State<Boolean> {
        val context = LocalContext.current.applicationContext
        val online = remember(context) { mutableStateOf(runCatching { isOnlineNow(context) }.getOrDefault(true)) }

        DisposableEffect(context) {
            val mainHandler = android.os.Handler(android.os.Looper.getMainLooper())
            var disposed = false
            val cm = context.getSystemService(Context.CONNECTIVITY_SERVICE) as? ConnectivityManager
            if (cm == null) {
                return@DisposableEffect onDispose {}
            }
            fun postOnline(value: Boolean) {
                mainHandler.post {
                    if (!disposed) online.value = value
                }
            }
            val callback = object : ConnectivityManager.NetworkCallback() {
                override fun onAvailable(network: Network) {
                    postOnline(runCatching { isOnlineNow(context) }.getOrDefault(true))
                }

                override fun onCapabilitiesChanged(network: Network, networkCapabilities: NetworkCapabilities) {
                    val active = runCatching { cm.activeNetwork }.getOrNull()
                    if (active != null && network != active) return
                    postOnline(
                        networkCapabilities.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET) &&
                            networkCapabilities.hasCapability(NetworkCapabilities.NET_CAPABILITY_VALIDATED)
                    )
                }

                override fun onLost(network: Network) {
                    postOnline(runCatching { isOnlineNow(context) }.getOrDefault(false))
                }

                override fun onUnavailable() {
                    postOnline(false)
                }
            }
            val registered = runCatching {
                cm.registerDefaultNetworkCallback(callback)
                true
            }.getOrElse {
                runCatching {
                    val req = NetworkRequest.Builder()
                        .addCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET)
                        .build()
                    cm.registerNetworkCallback(req, callback)
                    true
                }.getOrDefault(false)
            }

            onDispose {
                disposed = true
                mainHandler.removeCallbacksAndMessages(null)
                if (registered) {
                    runCatching { cm.unregisterNetworkCallback(callback) }
                }
            }
        }
        return online
    }
}
