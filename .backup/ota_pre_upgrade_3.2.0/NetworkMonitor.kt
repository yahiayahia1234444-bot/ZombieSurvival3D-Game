package com.example.data

import android.content.Context
import android.net.ConnectivityManager
import android.net.Network
import android.net.NetworkCapabilities
import android.net.NetworkRequest

/**
 * Lightweight ConnectivityManager observer that notifies the automatic OTA engine
 * whenever network connectivity becomes available after being offline.
 */
class NetworkMonitor(
    context: Context,
    private val onNetworkRestored: () -> Unit
) {
    private val cm = context.applicationContext.getSystemService(Context.CONNECTIVITY_SERVICE) as? ConnectivityManager
    private var registered = false
    private var hadOfflinePeriod = false

    private val callback = object : ConnectivityManager.NetworkCallback() {
        override fun onAvailable(network: Network) {
            if (hadOfflinePeriod) {
                hadOfflinePeriod = false
                onNetworkRestored()
            }
        }

        override fun onLost(network: Network) {
            hadOfflinePeriod = true
        }
    }

    fun start() {
        val manager = cm ?: return
        if (registered) return
        runCatching {
            val active = manager.activeNetwork
            val caps = active?.let { manager.getNetworkCapabilities(it) }
            val connected = caps?.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET) == true
            hadOfflinePeriod = !connected

            val request = NetworkRequest.Builder()
                .addCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET)
                .build()
            manager.registerNetworkCallback(request, callback)
            registered = true
        }
    }

    fun stop() {
        val manager = cm ?: return
        if (!registered) return
        runCatching { manager.unregisterNetworkCallback(callback) }
        registered = false
    }
}
