
package com.example.cycloneconnect.viewmodel

import androidx.lifecycle.ViewModel
import com.example.cycloneconnect.auth.AuthManager
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

data class AuthUiState(
    val isLoading: Boolean = false,
    val isSuccess: Boolean = false,
    val errorMessage: String? = null,
    val successMessage: String? = null
)

class AuthViewModel : ViewModel() {

    // One AuthManager instance for this ViewModel.
    private val authManager = AuthManager()

    private val _uiState = MutableStateFlow(AuthUiState())
    val uiState: StateFlow<AuthUiState> = _uiState.asStateFlow()

    /**
     * Email and password login.
     */
    fun login(email: String, password: String) {

        if (_uiState.value.isLoading) return

        _uiState.value = AuthUiState(isLoading = true)

        authManager.loginUser(
            email = email,
            password = password
        ) { success, message ->

            _uiState.value = if (success) {
                AuthUiState(isSuccess = true)
            } else {
                AuthUiState(
                    errorMessage = message
                        ?: "Login failed. Please try again."
                )
            }
        }
    }

    /**
     * New account registration.
     */
    fun register(
        name: String,
        email: String,
        password: String
    ) {

        if (_uiState.value.isLoading) return

        _uiState.value = AuthUiState(isLoading = true)

        authManager.registerUser(
            name = name,
            email = email,
            password = password
        ) { success, message ->

            _uiState.value = if (success) {
                AuthUiState(
                    isSuccess = true,
                    successMessage = message
                )
            } else {
                AuthUiState(
                    errorMessage = message
                        ?: "Registration failed. Please try again."
                )
            }
        }
    }

    /**
     * Firebase authentication using a Google ID token.
     */
    fun signInWithGoogle(idToken: String) {

        if (_uiState.value.isLoading) return

        _uiState.value = AuthUiState(isLoading = true)

        authManager.signInWithGoogle(
            idToken = idToken
        ) { success, message ->

            _uiState.value = if (success) {
                AuthUiState(isSuccess = true)
            } else {
                AuthUiState(
                    errorMessage = message
                        ?: "Google Sign-In failed. Please try again."
                )
            }
        }
    }

    /**
     * Reset authentication state when entering
     * or leaving an authentication screen.
     */
    fun resetState() {
        _uiState.value = AuthUiState()
    }

    /**
     * Clear the error without resetting other state.
     */
    fun clearError() {
        _uiState.value = _uiState.value.copy(
            errorMessage = null
        )
    }

    fun reportError(message: String) {
        _uiState.value = AuthUiState(
            errorMessage = message
        )
    }
}
