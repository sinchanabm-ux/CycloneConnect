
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

    private fun hasInternet(
        capabilities: NetworkCapabilities?
    ): Boolean {
        return capabilities?.hasCapability(
            NetworkCapabilities.NET_CAPABILITY_INTERNET
        ) == true &&
                capabilities.hasCapability(
                    NetworkCapabilities.NET_CAPABILITY_VALIDATED
                )
    }

    private fun getNetworkStatus(network: Network?): Boolean {
        if (network == null) return false

        return hasInternet(
            connectivityManager.getNetworkCapabilities(network)
        )
    }

    @OptIn(ExperimentalCoroutinesApi::class)
    val isOnline: Flow<Boolean> = callbackFlow {

        var currentDefaultNetwork: Network? = null

        val networkCallback =
            object : ConnectivityManager.NetworkCallback() {

                override fun onAvailable(network: Network) {
                    currentDefaultNetwork = network
                    trySend(getNetworkStatus(network))
                }

                override fun onCapabilitiesChanged(
                    network: Network,
                    networkCapabilities: NetworkCapabilities
                ) {
                    if (network == currentDefaultNetwork) {
                        trySend(hasInternet(networkCapabilities))
                    }
                }

                override fun onLost(network: Network) {
                    // Ignore loss notifications for an older network.
                    if (network != currentDefaultNetwork) return

                    // The current default network has been lost.
                    currentDefaultNetwork = null

                    // Check whether another network has taken over.
                    val replacementNetwork =
                        connectivityManager.activeNetwork

                    if (replacementNetwork != null &&
                        replacementNetwork != network
                    ) {
                        currentDefaultNetwork = replacementNetwork
                        trySend(getNetworkStatus(replacementNetwork))
                    } else {
                        trySend(false)
                    }
                }
            }

        connectivityManager.registerDefaultNetworkCallback(
            networkCallback
        )

        // Read the initial network state.
        val initialNetwork = connectivityManager.activeNetwork
        currentDefaultNetwork = initialNetwork
        trySend(getNetworkStatus(initialNetwork))

        awaitClose {
            connectivityManager.unregisterNetworkCallback(
                networkCallback
            )
        }
    }.distinctUntilChanged()
}
