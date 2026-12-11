package com.example.cycloneconnect.viewmodel

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.cycloneconnect.data.network.ConnectivityObserver
import com.example.cycloneconnect.data.preferences.SettingsDataStore
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn

data class ConnectivityState(
    val isOnline: Boolean? = null,
    val isForcedOffline: Boolean = false
)

class ConnectivityViewModel(
    application: Application
) : AndroidViewModel(application) {

    private val connectivityObserver =
        ConnectivityObserver(application.applicationContext)

    private val settingsDataStore =
        SettingsDataStore(application.applicationContext)

    val connectivityState: StateFlow<ConnectivityState> =
        combine(
            connectivityObserver.isOnline,
            settingsDataStore.offlineConnectivityPreferences
        ) { networkOnline, preferences ->

            ConnectivityState(
                isOnline = networkOnline && !preferences.forceOfflineMode,
                isForcedOffline = preferences.forceOfflineMode
            )

        }.stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5_000),
            initialValue = ConnectivityState()
        )
}
