package com.example.cycloneconnect.viewmodel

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

data class ContactsUiState(
    val contacts: List<ContactEntity> = emptyList(),
    val isLoading: Boolean = true,
    val isSyncing: Boolean = false,
    val errorMessage: String? = null,
    val successMessage: String? = null
)

class ContactsViewModel(
    application: Application
) : AndroidViewModel(application) {

    private val contactDao =
        ContactDatabase.getInstance(application).contactDao()

    private val repository =
        ContactRepository(contactDao)

    private val auth = FirebaseAuth.getInstance()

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
        if (hasReceivedAuthState && newUid == activeOwnerUid) return

        hasReceivedAuthState = true
        activeOwnerUid = newUid

        activeOwnerUid = newUid
        contactsObservationJob?.cancel()
        contactsObservationJob = null

        // Clear the previous account's contacts immediately.
        _uiState.value = ContactsUiState(
            isLoading = newUid != null,
            errorMessage = if (newUid == null) {
                "Please log in to access your contacts."
            } else {
                null
            }
        )

        if (newUid != null) {
            observeContacts()
        }
    }

    private fun observeContacts() {
        contactsObservationJob = viewModelScope.launch {
            repository.observeContacts()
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

        performOperation("Contact added successfully.") {
            repository.addContact(
                name = name,
                phoneNumber = phoneNumber.filter { it.isDigit() || it == '+' },
                relationship = relationship
            )
        }
    }

    fun updateContact(contact: ContactEntity) {
        if (!validateContact(contact.name, contact.phoneNumber)) return
        performOperation("Contact updated successfully.") {
            repository.updateContact(
                contact.copy(
                    phoneNumber = contact.phoneNumber.filter { it.isDigit() || it == '+' }
                )
            )
        }
    }

    fun deleteContact(contactId: String) {
        performOperation("Contact deleted successfully.") {
            repository.deleteContact(contactId)
        }
    }

    fun syncContacts() {
        if (auth.currentUser == null) {
            showError("Please log in to synchronise contacts.")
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

    private fun validateContact(
        name: String,
        phoneNumber: String
    ): Boolean {

        if (auth.currentUser == null) {
            showError("Please log in to manage contacts.")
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

    private fun showError(message: String) {
        _uiState.value = _uiState.value.copy(
            errorMessage = message,
            successMessage = null
        )
    }

    fun clearMessages() {
        _uiState.value = _uiState.value.copy(
            errorMessage = null,
            successMessage = null
        )
    }

    override fun onCleared() {
        auth.removeAuthStateListener(authStateListener)
        contactsObservationJob?.cancel()
        super.onCleared()
    }
}
