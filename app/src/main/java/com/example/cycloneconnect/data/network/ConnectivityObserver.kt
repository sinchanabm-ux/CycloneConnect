package com.example.cycloneconnect.data.network

import android.content.Context
import android.net.ConnectivityManager
import android.net.Network
import android.net.NetworkCapabilities
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.flow.distinctUntilChanged

class ConnectivityObserver(context: Context) {

    private val connectivityManager =
        context.applicationContext.getSystemService(
            Context.CONNECTIVITY_SERVICE
        ) as ConnectivityManager

    private fun hasInternet(capabilities: NetworkCapabilities?): Boolean {
        return capabilities?.hasCapability(
            NetworkCapabilities.NET_CAPABILITY_INTERNET
        ) == true &&
                capabilities.hasCapability(
                    NetworkCapabilities.NET_CAPABILITY_VALIDATED
                )
    }

    private fun isCurrentlyOnline(): Boolean {
        val network = connectivityManager.activeNetwork
            ?: return false

        val capabilities =
            connectivityManager.getNetworkCapabilities(network)

        return hasInternet(capabilities)
    }

    @OptIn(ExperimentalCoroutinesApi::class)
    val isOnline: Flow<Boolean> = callbackFlow {

        val networkCallback =
            object : ConnectivityManager.NetworkCallback() {

                override fun onAvailable(network: Network) {
                    trySend(isCurrentlyOnline())
                }

                override fun onCapabilitiesChanged(
                    network: Network,
                    networkCapabilities: NetworkCapabilities
                ) {
                    trySend(hasInternet(networkCapabilities))
                }

                override fun onLost(network: Network) {
                    trySend(isCurrentlyOnline())
                }
            }

        // Get the current connectivity status.
        trySend(isCurrentlyOnline())

        // Listen for network changes.
        connectivityManager.registerDefaultNetworkCallback(
            networkCallback
        )

        // Stop listening when the Flow is no longer collected.
        awaitClose {
            connectivityManager.unregisterNetworkCallback(
                networkCallback
            )
        }

    }.distinctUntilChanged()
}
