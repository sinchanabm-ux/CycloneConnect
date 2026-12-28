package com.example.cycloneconnect.viewmodel

import android.annotation.SuppressLint
import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.cycloneconnect.data.contacts.ContactDatabase
import com.example.cycloneconnect.data.contacts.ContactEntity
import com.example.cycloneconnect.data.contacts.ContactRepository
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.FirebaseAuth.AuthStateListener
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import android.content.Context
import com.example.cycloneconnect.data.contacts.ContactBackupCrypto
import androidx.core.content.edit

data class ContactsUiState(
    val contacts: List<ContactEntity> = emptyList(),
    val isLoading: Boolean = true,
    val isSyncing: Boolean = false,
    val errorMessage: String? = null,
    val successMessage: String? = null,
    val isOfflineRecovery: Boolean = false
)

class ContactsViewModel(
    application: Application
) : AndroidViewModel(application) {

    private val contactDao =
        ContactDatabase.getInstance(application).contactDao()

    private val repository =
        ContactRepository(contactDao)

    private val auth = FirebaseAuth.getInstance()

    private val recoveryPreferences =
        application.getSharedPreferences(
            "offline_contact_recovery",
            Context.MODE_PRIVATE
        )

    private var offlineRecoveryUid: String? =
        recoveryPreferences.getString("owner_uid", null)

    private var offlineRecoverySessionActive = false

    private val _uiState =
        MutableStateFlow(ContactsUiState())

    val uiState: StateFlow<ContactsUiState> =
        _uiState.asStateFlow()

    private var activeOwnerUid: String? = null
    private var contactsObservationJob: Job? = null

    private var hasReceivedAuthState = false

    private val authStateListener = AuthStateListener { firebaseAuth ->
        handleAuthenticationChange(firebaseAuth.currentUser?.uid)
    }

    init {
        auth.addAuthStateListener(authStateListener)
    }

    private fun handleAuthenticationChange(newUid: String?) {
        // Firebase authentication always takes priority.
        if (newUid != null) {
            offlineRecoverySessionActive = false
        }

        val effectiveUid = newUid ?: if (offlineRecoverySessionActive) {
            offlineRecoveryUid
        } else {
            null
        }

        val isOfflineSession =
            newUid == null &&
                    offlineRecoverySessionActive &&
                    effectiveUid != null

        // Return only if both the account and session type are unchanged.
        if (
            hasReceivedAuthState &&
            effectiveUid == activeOwnerUid &&
            _uiState.value.isOfflineRecovery == isOfflineSession
        ) {
            return
        }

        hasReceivedAuthState = true
        activeOwnerUid = effectiveUid

        contactsObservationJob?.cancel()
        contactsObservationJob = null

        _uiState.value = ContactsUiState(
            contacts = emptyList(),
            isLoading = effectiveUid != null,
            isOfflineRecovery = isOfflineSession,
            errorMessage = if (effectiveUid == null) {
                "Please log in or restore an encrypted contacts backup."
            } else {
                null
            }
        )

        if (effectiveUid != null) {
            observeContacts(effectiveUid)
        }
    }

    private fun observeContacts(ownerUid: String) {
        contactsObservationJob = viewModelScope.launch {
            repository.observeContacts(ownerUid)
                .catch { exception ->
                    _uiState.value = _uiState.value.copy(
                        isLoading = false,
                        errorMessage = exception.localizedMessage
                            ?: "Unable to load contacts."
                    )
                }
                .collect { contacts ->
                    _uiState.value = _uiState.value.copy(
                        contacts = contacts,
                        isLoading = false,
                        errorMessage = null
                    )
                }
        }
    }

    fun addContact(
        name: String,
        phoneNumber: String,
        relationship: String = ""
    ) {
        if (!validateContact(name, phoneNumber)) return

        val expectedUid = auth.currentUser?.uid ?: return

        performOperation("Contact added successfully.") {
            repository.addContact(
                name = name,
                phoneNumber = phoneNumber.filter {
                    it.isDigit() || it == '+'
                },
                relationship = relationship,
                expectedUid = expectedUid
            )
        }
    }

    fun updateContact(contact: ContactEntity) {
        val authenticatedUid = auth.currentUser?.uid

        if (authenticatedUid == null || authenticatedUid != activeOwnerUid) {
            showError("Please log in with the correct account to update contacts.")
            return
        }

        if (contact.ownerUid != authenticatedUid) {
            showError("You cannot update another account's contact.")
            return
        }

        if (!validateContact(contact.name, contact.phoneNumber)) return

        performOperation("Contact updated successfully.") {
            repository.updateContact(
                contact.copy(
                    phoneNumber = contact.phoneNumber.filter {
                        it.isDigit() || it == '+'
                    }
                )
            )
        }
    }

    fun deleteContact(contactId: String) {
        val expectedUid = auth.currentUser?.uid

        if (expectedUid == null || expectedUid != activeOwnerUid) {
            showError("Please log in with the correct account to delete contacts.")
            return
        }

        performOperation("Contact deleted successfully.") {
            repository.deleteContact(
                contactId = contactId,
                expectedUid = expectedUid
            )
        }
    }

    fun syncContacts() {
        val authenticatedUid = auth.currentUser?.uid

        if (authenticatedUid == null) {
            showError("Please log in to synchronise contacts.")
            return
        }

        if (authenticatedUid != activeOwnerUid) {
            showError("Account is changing. Please wait before synchronising.")
            return
        }

        viewModelScope.launch {
            _uiState.value = _uiState.value.copy(
                isSyncing = true,
                errorMessage = null,
                successMessage = null
            )

            try {
                repository.syncContacts()

                _uiState.value = _uiState.value.copy(
                    isSyncing = false,
                    successMessage = "Contacts synchronised successfully."
                )
            } catch (exception: CancellationException) {
                throw exception
            } catch (exception: Exception) {
                _uiState.value = _uiState.value.copy(
                    isSyncing = false,
                    errorMessage = exception.localizedMessage
                        ?: "Contact synchronisation failed."
                )
            }
        }
    }

    fun exitOfflineRecoverySession() {
        if (!offlineRecoverySessionActive) return

        offlineRecoverySessionActive = false
        offlineRecoveryUid = null

        recoveryPreferences.edit {
            remove("owner_uid")
        }

        handleAuthenticationChange(auth.currentUser?.uid)
    }

    private fun validateContact(
        name: String,
        phoneNumber: String
    ): Boolean {

        val authenticatedUid = auth.currentUser?.uid

        if (authenticatedUid == null) {
            showError("Please log in to manage contacts.")
            return false
        }

        if (authenticatedUid != activeOwnerUid) {
            showError("Account is changing. Please wait and try again.")
            return false
        }

        if (name.isBlank()) {
            showError("Please enter a contact name.")
            return false
        }

        if (phoneNumber.count { it.isDigit() } < 10) {
            showError("Please enter a valid phone number with at least 10 digits.")
            return false
        }

        return true
    }

    private fun performOperation(
        successMessage: String,
        operation: suspend () -> Unit
    ) {
        viewModelScope.launch {
            try {
                operation()

                _uiState.value = _uiState.value.copy(
                    successMessage = successMessage,
                    errorMessage = null
                )
            } catch (exception: CancellationException) {
                throw exception
            } catch (exception: Exception) {
                showError(
                    exception.localizedMessage ?: "Something went wrong."
                )
            }
        }
    }

    suspend fun createEncryptedBackup(password: CharArray): ByteArray {
        return withContext(kotlinx.coroutines.Dispatchers.IO) {
            repository.createEncryptedBackup(password)
        }
    }

    suspend fun restoreEncryptedBackup(
        backupBytes: ByteArray,
        password: CharArray
    ): Int {
        return withContext(kotlinx.coroutines.Dispatchers.IO) {
            try {
                val payload = ContactBackupCrypto.decrypt(
                    backupBytes = backupBytes,
                    password = password
                )

                val currentUid = auth.currentUser?.uid

                require(currentUid == null || currentUid == payload.ownerUid) {
                    "This backup belongs to a different account. Log out before restoring it."
                }

                val importedCount = repository.restoreBackupContacts(payload)

                // Remember the recovered account for offline access.
                recoveryPreferences.edit {
                    putString("owner_uid", payload.ownerUid)
                }

                offlineRecoveryUid = payload.ownerUid
                offlineRecoverySessionActive = currentUid == null

                if (currentUid == null) {
                    handleAuthenticationChange(null)
                }

                importedCount
            } finally {
                password.fill('\u0000')
                backupBytes.fill(0)
            }
        }
    }

    private fun showError(message: String) {
        _uiState.value = _uiState.value.copy(
            errorMessage = message,
            successMessage = null
        )
    }

    @SuppressLint("EmptySuperCall")
    override fun onCleared() {
        auth.removeAuthStateListener(authStateListener)
        contactsObservationJob?.cancel()
        super.onCleared()
    }
}
