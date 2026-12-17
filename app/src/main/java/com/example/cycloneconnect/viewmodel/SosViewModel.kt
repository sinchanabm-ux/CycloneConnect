package com.example.cycloneconnect.viewmodel

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.cycloneconnect.data.location.GpsFix
import com.example.cycloneconnect.data.location.getCurrentFix
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.Job
import kotlinx.coroutines.withContext
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.isActive
import kotlinx.coroutines.flow.first
import com.example.cycloneconnect.data.preferences.SettingsDataStore
import com.example.cycloneconnect.data.sos.DistilBertPriorityClassifier
import com.example.cycloneconnect.data.sos.SosDatabase
import com.example.cycloneconnect.data.sos.SosRequest
import com.example.cycloneconnect.data.sos.SosSyncScheduler

data class SosUiState(
    val busy: Boolean = false,
    val priority: String? = null,
    val fix: GpsFix? = null,
    val error: String? = null,
    val saved: Boolean = false
)

class SosViewModel(app: Application) : AndroidViewModel(app) {
    private val state = MutableStateFlow(SosUiState())
    val uiState: StateFlow<SosUiState> = state.asStateFlow()

    private val database by lazy { SosDatabase.getInstance(getApplication()) }
    private val classifier by lazy { DistilBertPriorityClassifier(app) }

    private val settings = SettingsDataStore(app.applicationContext)
    private var classifyJob: Job? = null
    private var classifiedMessage: String? = null

    private val requestsState = MutableStateFlow<List<SosRequest>>(emptyList())
    val requests: StateFlow<List<SosRequest>> = requestsState.asStateFlow()

    init {
        // Retry any previously queued requests after app startup. WorkManager
        // waits until a network connection is available.
        SosSyncScheduler.enqueue(app.applicationContext)
        viewModelScope.launch {
            database.sosRequestDao().observeAll().collect { rows ->
                requestsState.value = rows
            }
        }
    }

    fun retryBackendSync() {
        SosSyncScheduler.enqueue(getApplication())
    }

    fun classify(message: String, hasPermission: Boolean) {
        val requestedMessage = message.trim()
        if (requestedMessage.isBlank()) {
            state.value = state.value.copy(error = "Enter an emergency description.")
            return
        }
        classifyJob?.cancel()
        classifiedMessage = null
        classifyJob = viewModelScope.launch {
            state.value = SosUiState(busy = true)
            try {
                val priority = withContext(Dispatchers.Default) {
                    classifier.classify(requestedMessage)
                }
                val prefs = settings.locationSafetyPreferences.first()
                val mayAttachLocation = prefs.shareLocationWithSOS

                val fix = if (hasPermission && mayAttachLocation) {
                    withContext(Dispatchers.IO) { getCurrentFix(getApplication()) }
                } else null

                if (!kotlin.coroutines.coroutineContext.isActive) return@launch
                classifiedMessage = requestedMessage
                state.value = SosUiState(
                    priority = priority,
                    fix = fix,
                    error = when {
                        !mayAttachLocation -> "Location sharing is turned off in Settings; this SOS will be saved without GPS."
                        !hasPermission -> "Location permission not granted; you can still review and save without GPS."
                        else -> null
                    }
                )
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                state.value = SosUiState(
                    error = "Priority inference failed: ${e.localizedMessage ?: e.javaClass.simpleName}"
                )
            }
        }
    }

    fun save(message: String) {
        val current = state.value
        val priority = current.priority ?: return
        if (classifiedMessage != message.trim()) {
            state.value = current.copy(
                error = "The message changed after analysis. Analyse it again before saving."
            )
            return
        }
        if (message.isBlank()) {
            state.value = current.copy(error = "Emergency message is empty.")
            return
        }
        viewModelScope.launch {
            state.value = current.copy(busy = true, error = null)
            try {
                withContext(Dispatchers.IO) {
                    database.sosRequestDao().insert(
                        SosRequest(
                            message = message.trim(),
                            predictedPriority = priority,
                            latitude = current.fix?.lat,
                            longitude = current.fix?.lon,
                            status = "QUEUED_OFFLINE"
                        )
                    )
                }
                // The request remains in Room until the backend acknowledges receipt.
                // WorkManager uploads it when a network is available and retries failures.
                SosSyncScheduler.enqueue(getApplication())
                state.value = SosUiState(saved = true)
            } catch (e: Exception) {
                state.value = current.copy(
                    busy = false,
                    error = "Could not save SOS locally: ${e.localizedMessage ?: e.javaClass.simpleName}"
                )
            }
        }
    }

    /** Allows an explicitly unclassified SOS to be queued if the model asset is unavailable. */
    fun saveUnclassified(message: String) {
        val cleanMessage = message.trim()
        if (cleanMessage.isBlank()) {
            state.value = state.value.copy(error = "Enter an emergency description.")
            return
        }
        viewModelScope.launch {
            state.value = SosUiState(busy = true, error = null)
            try {
                withContext(Dispatchers.IO) {
                    database.sosRequestDao().insert(
                        SosRequest(
                            message = cleanMessage,
                            predictedPriority = "Unclassified",
                            status = "QUEUED_OFFLINE"
                        )
                    )
                }
                SosSyncScheduler.enqueue(getApplication())
                state.value = SosUiState(saved = true)
            } catch (e: Exception) {
                state.value = SosUiState(
                    error = "Could not save SOS locally: ${e.localizedMessage ?: e.javaClass.simpleName}"
                )
            }
        }
    }

    fun reset() {
        classifyJob?.cancel()
        classifyJob = null
        classifiedMessage = null
        state.value = SosUiState()
    }
}
