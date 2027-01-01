package com.example.cycloneconnect.ui.screens.sidemenu.settings

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material.icons.filled.VisibilityOff
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.unit.dp
import com.example.cycloneconnect.ui.theme.AppTopBar
import com.google.firebase.auth.EmailAuthProvider
import com.google.firebase.auth.FirebaseAuth
import kotlinx.coroutines.launch
import kotlinx.coroutines.tasks.await
import com.example.cycloneconnect.ui.theme.highContrastCardBorder
import androidx.compose.ui.platform.LocalContext
import com.example.cycloneconnect.auth.GoogleAuthManager
import com.example.cycloneconnect.data.account.AccountDeletionRepository
import androidx.credentials.exceptions.GetCredentialCancellationException

@Composable
fun AccountSecuritySettingsScreen(
    onBackClick: () -> Unit,
    openDeleteAccount: Boolean = false,
    onAccountDeleted: () -> Unit
) {
    val auth = remember { FirebaseAuth.getInstance() }
    val context = LocalContext.current
    val user = auth.currentUser

    val email = user?.email ?: "Not available"

    val hasPasswordProvider = user?.providerData?.any {
        it.providerId == EmailAuthProvider.PROVIDER_ID
    } == true

    val hasGoogleProvider = user?.providerData?.any {
        it.providerId == "google.com"
    } == true

    var currentPassword by remember { mutableStateOf("") }
    var newPassword by remember { mutableStateOf("") }
    var confirmPassword by remember { mutableStateOf("") }

    var showCurrentPassword by remember { mutableStateOf(false) }
    var showNewPassword by remember { mutableStateOf(false) }
    var showConfirmPassword by remember { mutableStateOf(false) }

    var isLoading by remember { mutableStateOf(false) }
    var errorMessage by remember { mutableStateOf<String?>(null) }
    var successMessage by remember { mutableStateOf<String?>(null) }
    var showDeleteDialog by remember { mutableStateOf(false) }
    var deletePassword by remember { mutableStateOf("") }
    var deleteError by remember { mutableStateOf<String?>(null) }
    var isDeletingAccount by remember { mutableStateOf(false) }

    val coroutineScope = rememberCoroutineScope()

    LaunchedEffect(openDeleteAccount) {
        if (openDeleteAccount) {
            showDeleteDialog = true
        }
    }

    val passwordsValid =
        currentPassword.isNotBlank() &&
                newPassword.length >= 8 &&
                confirmPassword == newPassword &&
                newPassword != currentPassword

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .navigationBarsPadding()
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .background(MaterialTheme.colorScheme.surface)
                .statusBarsPadding()
        ) {
            AppTopBar(
                title = "Password & Security",
                navigationIcon = {
                    IconButton(onClick = onBackClick) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                            contentDescription = "Go back"
                        )
                    }
                }
            )
        }

        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp, vertical = 20.dp),
            verticalArrangement = Arrangement.spacedBy(18.dp)
        ) {

            Text(
                text = "Manage your account security.",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )

            // ACCOUNT INFORMATION
            Text(
                text = "ACCOUNT INFORMATION",
                style = MaterialTheme.typography.labelLarge,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.primary
            )

            Card(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(16.dp),
                border = highContrastCardBorder(),
                colors = CardDefaults.cardColors(
                    containerColor = MaterialTheme.colorScheme.surface
                )
            ) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Text(
                        text = "Registered email",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )

                    Text(
                        text = email,
                        style = MaterialTheme.typography.bodyLarge,
                        fontWeight = FontWeight.Medium,
                        color = MaterialTheme.colorScheme.onSurface
                    )

                    HorizontalDivider(
                        color = MaterialTheme.colorScheme.outlineVariant
                    )

                    Text(
                        text = "Sign-in method",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )

                    Text(
                        text = when {
                            hasPasswordProvider && hasGoogleProvider ->
                                "Email & Google"

                            hasGoogleProvider ->
                                "Google Sign-In"

                            hasPasswordProvider ->
                                "Email & Password"

                            else ->
                                "Other authentication provider"
                        },
                        style = MaterialTheme.typography.bodyLarge,
                        fontWeight = FontWeight.Medium,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                }
            }

            // CHANGE PASSWORD
            Text(
                text = "CHANGE PASSWORD",
                style = MaterialTheme.typography.labelLarge,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.primary
            )

            if (hasPasswordProvider) {

                Text(
                    text = "Enter your current password and choose a new one.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )

                PasswordInputField(
                    value = currentPassword,
                    onValueChange = {
                        currentPassword = it
                        errorMessage = null
                        successMessage = null
                    },
                    label = "Current password",
                    visible = showCurrentPassword,
                    onVisibilityChange = {
                        showCurrentPassword = !showCurrentPassword
                    }
                )

                PasswordInputField(
                    value = newPassword,
                    onValueChange = {
                        newPassword = it
                        errorMessage = null
                        successMessage = null
                    },
                    label = "New password",
                    visible = showNewPassword,
                    onVisibilityChange = {
                        showNewPassword = !showNewPassword
                    }
                )

                PasswordInputField(
                    value = confirmPassword,
                    onValueChange = {
                        confirmPassword = it
                        errorMessage = null
                        successMessage = null
                    },
                    label = "Confirm new password",
                    visible = showConfirmPassword,
                    onVisibilityChange = {
                        showConfirmPassword = !showConfirmPassword
                    }
                )

                Text(
                    text = "Your new password must contain at least 8 characters.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )

                errorMessage?.let {
                    MessageCard(
                        message = it,
                        isError = true
                    )
                }

                successMessage?.let {
                    MessageCard(
                        message = it,
                        isError = false
                    )
                }

                Button(
                    onClick = {
                        coroutineScope.launch {
                            isLoading = true
                            errorMessage = null
                            successMessage = null

                            try {
                                val currentUser = auth.currentUser
                                    ?: throw IllegalStateException(
                                        "No signed-in user found."
                                    )

                                val userEmail = currentUser.email
                                    ?: throw IllegalStateException(
                                        "Your account email is unavailable."
                                    )

                                if (newPassword.length < 8) {
                                    throw IllegalArgumentException(
                                        "Your new password must contain at least 8 characters."
                                    )
                                }

                                if (newPassword != confirmPassword) {
                                    throw IllegalArgumentException(
                                        "The new passwords do not match."
                                    )
                                }

                                if (newPassword == currentPassword) {
                                    throw IllegalArgumentException(
                                        "Your new password must be different from your current password."
                                    )
                                }

                                val credential =
                                    EmailAuthProvider.getCredential(
                                        userEmail,
                                        currentPassword
                                    )

                                currentUser
                                    .reauthenticate(credential)
                                    .await()

                                currentUser
                                    .updatePassword(newPassword)
                                    .await()

                                currentPassword = ""
                                newPassword = ""
                                confirmPassword = ""

                                successMessage =
                                    "Your password has been changed successfully."

                            } catch (exception: Exception) {
                                errorMessage =
                                    exception.localizedMessage
                                        ?: "Unable to change your password. Please try again."
                            } finally {
                                isLoading = false
                            }
                        }
                    },
                    enabled = passwordsValid && !isLoading,
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(12.dp)
                ) {
                    if (isLoading) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(20.dp),
                            strokeWidth = 2.dp,
                            color = MaterialTheme.colorScheme.onPrimary
                        )
                    } else {
                        Text("Change Password")
                    }
                }

            } else if (hasGoogleProvider) {

                Card(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(16.dp),
                    border = highContrastCardBorder(),
                    colors = CardDefaults.cardColors(
                        containerColor = MaterialTheme.colorScheme.secondaryContainer
                    )
                ) {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Text(
                            text = "Google account",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onSecondaryContainer
                        )

                        Text(
                            text = "Your account uses Google Sign-In. Your password is managed by Google and cannot be changed here.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSecondaryContainer
                        )
                    }
                }

            } else {

                Text(
                    text = "Password management is unavailable for this sign-in method.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            if (user != null) {
                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)

                Text(
                    text = "DELETE ACCOUNT",
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.error
                )
                Text(
                    text = "Permanently delete your CycloneConnect account with its contacts, uploaded volunteer and assistance records, and all SOS records on this phone. You will need to verify your identity before deletion.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Button(
                    onClick = {
                        deletePassword = ""
                        deleteError = null
                        showDeleteDialog = true
                    },
                    enabled = !isDeletingAccount,
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(12.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = MaterialTheme.colorScheme.error,
                        contentColor = MaterialTheme.colorScheme.onError
                    )
                ) {
                    Text("Delete Account")
                }

                if (showDeleteDialog) {
                    AlertDialog(
                        onDismissRequest = {
                            if (!isDeletingAccount) showDeleteDialog = false
                        },
                        title = { Text("Delete your account?") },
                        text = {
                            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                                Text(
                                    "This permanently deletes your Firebase account and its saved cloud contacts, plus local contacts belonging to this account. This action cannot be undone."
                                )
                                if (hasPasswordProvider) {
                                    OutlinedTextField(
                                        value = deletePassword,
                                        onValueChange = { deletePassword = it; deleteError = null },
                                        modifier = Modifier.fillMaxWidth(),
                                        label = { Text("Current password") },
                                        singleLine = true,
                                        visualTransformation = PasswordVisualTransformation(),
                                        enabled = !isDeletingAccount
                                    )
                                } else if (hasGoogleProvider) {
                                    Text("You will be asked to verify this account with Google.")
                                }
                                deleteError?.let {
                                    Text(it, color = MaterialTheme.colorScheme.error,
                                        style = MaterialTheme.typography.bodySmall)
                                }
                                if (isDeletingAccount) {
                                    Row(verticalAlignment = androidx.compose.ui.Alignment.CenterVertically) {
                                        CircularProgressIndicator(modifier = Modifier.size(18.dp), strokeWidth = 2.dp)
                                        Spacer(modifier = Modifier.width(10.dp))
                                        Text("Deleting account…")
                                    }
                                }
                            }
                        },
                        confirmButton = {
                            TextButton(
                                enabled = !isDeletingAccount && (!hasPasswordProvider || deletePassword.isNotBlank()),
                                onClick = {
                                    coroutineScope.launch {
                                        isDeletingAccount = true
                                        deleteError = null
                                        try {
                                            val deletion = AccountDeletionRepository(context)
                                            if (hasPasswordProvider) {
                                                deletion.deleteAccountWithPassword(deletePassword)
                                            } else if (hasGoogleProvider) {
                                                val token = GoogleAuthManager().getGoogleIdToken(context)
                                                deletion.deleteAccountWithGoogle(token)
                                            } else {
                                                error("This sign-in provider is not supported for account deletion.")
                                            }
                                            showDeleteDialog = false
                                            onAccountDeleted()
                                        } catch (_: GetCredentialCancellationException) {
                                            // User canceled Google verification.
                                            // Keep the confirmation dialog open without showing an error.
                                            deleteError = null

                                        } catch (exception: Exception) {
                                            deleteError = when {
                                                exception.message?.contains("cancelled", ignoreCase = true) == true ||
                                                        exception.message?.contains("canceled", ignoreCase = true) == true -> {
                                                    null
                                                }

                                                else -> "Account deletion could not be completed. Please try again."
                                            }
                                        } finally {
                                            isDeletingAccount = false
                                            deletePassword = ""
                                        }
                                    }
                                }
                            ) { Text("Permanently delete", color = MaterialTheme.colorScheme.error) }
                        },
                        dismissButton = {
                            TextButton(
                                enabled = !isDeletingAccount,
                                onClick = { showDeleteDialog = false }
                            ) { Text("Cancel") }
                        }
                    )
                }
            }
        }
    }
}

@Composable
private fun PasswordInputField(
    value: String,
    onValueChange: (String) -> Unit,
    label: String,
    visible: Boolean,
    onVisibilityChange: () -> Unit
) {
    OutlinedTextField(
        value = value,
        onValueChange = onValueChange,
        modifier = Modifier.fillMaxWidth(),
        label = { Text(label) },
        singleLine = true,
        shape = RoundedCornerShape(12.dp),
        visualTransformation = if (visible) {
            VisualTransformation.None
        } else {
            PasswordVisualTransformation()
        },
        trailingIcon = {
            IconButton(onClick = onVisibilityChange) {
                Icon(
                    imageVector = if (visible) {
                        Icons.Default.VisibilityOff
                    } else {
                        Icons.Default.Visibility
                    },
                    contentDescription = if (visible) {
                        "Hide password"
                    } else {
                        "Show password"
                    }
                )
            }
        },
        colors = OutlinedTextFieldDefaults.colors(
            focusedBorderColor = MaterialTheme.colorScheme.primary,
            unfocusedBorderColor = MaterialTheme.colorScheme.outline,
            focusedLabelColor = MaterialTheme.colorScheme.primary,
            unfocusedLabelColor = MaterialTheme.colorScheme.onSurfaceVariant,
            cursorColor = MaterialTheme.colorScheme.primary,
            focusedTextColor = MaterialTheme.colorScheme.onSurface,
            unfocusedTextColor = MaterialTheme.colorScheme.onSurface
        )
    )
}

@Composable
private fun MessageCard(
    message: String,
    isError: Boolean
) {
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(12.dp),
        color = if (isError) {
            MaterialTheme.colorScheme.errorContainer
        } else {
            MaterialTheme.colorScheme.primaryContainer
        }
    ) {
        Text(
            text = message,
            modifier = Modifier.padding(12.dp),
            style = MaterialTheme.typography.bodyMedium,
            color = if (isError) {
                MaterialTheme.colorScheme.onErrorContainer
            } else {
                MaterialTheme.colorScheme.onPrimaryContainer
            }
        )
    }
}