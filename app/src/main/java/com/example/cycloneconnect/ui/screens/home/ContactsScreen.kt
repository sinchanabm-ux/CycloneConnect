package com.example.cycloneconnect.ui.screens.home

import android.content.Intent
import android.net.Uri
import com.example.cycloneconnect.ui.theme.highContrastCardBorder
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.Message
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Call
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.cycloneconnect.data.contacts.ContactEntity
import com.example.cycloneconnect.ui.theme.AppTopBar
import com.example.cycloneconnect.viewmodel.ContactsViewModel
import androidx.core.net.toUri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import androidx.compose.ui.text.input.PasswordVisualTransformation
import java.io.ByteArrayOutputStream

@Composable
fun ContactsScreen(
    onBackClick: () -> Unit,
    isOnline: Boolean,
    contactsViewModel: ContactsViewModel = viewModel()
) {
    val context = LocalContext.current
    val uiState by contactsViewModel.uiState.collectAsState()

    var searchQuery by remember { mutableStateOf("") }
    var showAddDialog by remember { mutableStateOf(false) }
    var selectedContact by remember { mutableStateOf<ContactEntity?>(null) }
    var contactToDelete by remember { mutableStateOf<ContactEntity?>(null) }

    var showRestoreDialog by remember { mutableStateOf(false) }
    var restorePassword by remember { mutableStateOf("") }
    var pendingRestorePassword by remember { mutableStateOf<CharArray?>(null) }
    var isRestoringBackup by remember { mutableStateOf(false) }

    var showBackupDialog by remember { mutableStateOf(false) }
    var backupPassword by remember { mutableStateOf("") }
    var backupConfirmPassword by remember { mutableStateOf("") }
    var isCreatingBackup by remember { mutableStateOf(false) }
    var backupMessage by remember { mutableStateOf<String?>(null) }
    var pendingBackupBytes by remember { mutableStateOf<ByteArray?>(null) }

    val scope = rememberCoroutineScope()

    val backupLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("application/octet-stream")
    ) { uri ->
        val bytes = pendingBackupBytes
        pendingBackupBytes = null

        if (uri != null && bytes != null) {
            try {
                val output = context.contentResolver.openOutputStream(uri)
                    ?: throw IllegalStateException("Could not open the selected file.")

                output.use { it.write(bytes) }
                backupMessage = "Encrypted backup saved successfully."
            } catch (e: Exception) {
                backupMessage = "Could not save backup: ${e.localizedMessage ?: "Storage error"}"
            } finally {
                bytes.fill(0)
            }
        } else {
            bytes?.fill(0)
            backupMessage = "Backup export cancelled."
        }
    }

    val restoreLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
        val password = pendingRestorePassword
        pendingRestorePassword = null

        if (uri == null) {
            password?.fill('\u0000')
            backupMessage = "Backup restoration cancelled."
            return@rememberLauncherForActivityResult
        }

        if (password == null) {
            backupMessage = "Restore password is unavailable. Please try again."
            return@rememberLauncherForActivityResult
        }

        scope.launch {
            isRestoringBackup = true

            try {
                val input = context.contentResolver.openInputStream(uri)
                    ?: throw IllegalStateException("Could not open the selected backup.")

                val backupBytes = input.use { stream ->
                    val output = ByteArrayOutputStream()
                    val buffer = ByteArray(8192)
                    var total = 0

                    while (true) {
                        val count = stream.read(buffer)
                        if (count == -1) break

                        total += count
                        require(total <= 10 * 1024 * 1024) {
                            "Backup file is too large."
                        }

                        output.write(buffer, 0, count)
                    }

                    output.toByteArray()
                }

                val importedCount = contactsViewModel.restoreEncryptedBackup(
                    backupBytes = backupBytes,
                    password = password
                )

                backupMessage =
                    "Backup restored successfully. $importedCount new contacts imported."
            } catch (exception: Exception) {
                password.fill('\u0000')
                backupMessage =
                    "Restore failed: ${exception.localizedMessage ?: "Invalid backup or password"}"
            } finally {
                isRestoringBackup = false
            }
        }
    }

    // Automatically synchronize when internet becomes available.
    LaunchedEffect(isOnline) {
        if (isOnline) {
            contactsViewModel.syncContacts()
        }
    }

    val filteredContacts = uiState.contacts.filter {
        it.name.contains(searchQuery, ignoreCase = true) ||
                it.phoneNumber.contains(searchQuery, ignoreCase = true) ||
                it.relationship.contains(searchQuery, ignoreCase = true)
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .navigationBarsPadding()
    ) {

        // Status bar background
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .background(MaterialTheme.colorScheme.surface)
                .statusBarsPadding()
        )

        // Shared app bar
        AppTopBar(
            title = "My Contacts",
            navigationIcon = {
                IconButton(onClick = onBackClick) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                        contentDescription = "Go back"
                    )
                }
            },
            actions = {
                IconButton(
                    onClick = {
                        if (isOnline) {
                            contactsViewModel.syncContacts()
                        }
                    },
                    enabled = isOnline && !uiState.isSyncing
                ) {
                    Icon(
                        imageVector = Icons.Default.Refresh,
                        contentDescription = "Synchronise contacts"
                    )
                }
            }
        )

        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 20.dp)
        ) {

            Spacer(modifier = Modifier.height(16.dp))

            // Connectivity status
            Row(
                verticalAlignment = Alignment.CenterVertically
            ) {
                Surface(
                    shape = CircleShape,
                    border = highContrastCardBorder(),
                    color = if (isOnline)
                        MaterialTheme.colorScheme.primary
                    else
                        MaterialTheme.colorScheme.error,
                    modifier = Modifier.size(9.dp)
                ) {}

                Spacer(modifier = Modifier.width(8.dp))

                Text(
                    text = if (isOnline)
                        "Online · Synchronisation available"
                    else
                        "Offline · Showing locally saved contacts",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            if (uiState.isSyncing) {
                Spacer(modifier = Modifier.height(10.dp))
                LinearProgressIndicator(
                    modifier = Modifier.fillMaxWidth()
                )
            }

            Spacer(modifier = Modifier.height(20.dp))

            // Heading and add button
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Column {
                    Text(
                        text = "Emergency Contacts",
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onBackground
                    )

                    Text(
                        text = "${uiState.contacts.size} saved contacts",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }

                Button(
                    onClick = { showAddDialog = true },
                    shape = RoundedCornerShape(12.dp)
                ) {
                    Icon(
                        imageVector = Icons.Default.Add,
                        contentDescription = null
                    )
                    Spacer(modifier = Modifier.width(4.dp))
                    Text("Add")
                }
            }

            Spacer(modifier = Modifier.height(12.dp))

            OutlinedButton(
                onClick = {
                    backupPassword = ""
                    backupConfirmPassword = ""
                    backupMessage = null
                    showBackupDialog = true
                },
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(12.dp),
                enabled = !isCreatingBackup && pendingBackupBytes == null
            ) {
                Text("Create Encrypted Backup")
            }

            Spacer(modifier = Modifier.height(8.dp))

            OutlinedButton(
                onClick = {
                    restorePassword = ""
                    showRestoreDialog = true
                },
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(12.dp),
                enabled = !isRestoringBackup && pendingRestorePassword == null
            ) {
                Text("Restore Encrypted Backup")
            }

            if (isRestoringBackup) {
                Spacer(modifier = Modifier.height(8.dp))
                LinearProgressIndicator(
                    modifier = Modifier.fillMaxWidth()
                )
            }

            backupMessage?.let { message ->
                Spacer(modifier = Modifier.height(6.dp))
                Text(
                    text = message,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            Spacer(modifier = Modifier.height(16.dp))

            // Search
            OutlinedTextField(
                value = searchQuery,
                onValueChange = { searchQuery = it },
                modifier = Modifier.fillMaxWidth(),
                placeholder = {
                    Text("Search contacts")
                },
                leadingIcon = {
                    Icon(
                        Icons.Default.Search,
                        contentDescription = "Search"
                    )
                },
                singleLine = true,
                shape = RoundedCornerShape(14.dp)
            )

            Spacer(modifier = Modifier.height(16.dp))



            // Error and success messages
            uiState.errorMessage?.let { message ->
                Surface(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(12.dp),
                    border = highContrastCardBorder(),
                    color = MaterialTheme.colorScheme.errorContainer
                ) {
                    Text(
                        text = message,
                        modifier = Modifier.padding(12.dp),
                        color = MaterialTheme.colorScheme.onErrorContainer,
                        style = MaterialTheme.typography.bodyMedium
                    )
                }

                Spacer(modifier = Modifier.height(8.dp))
            }

            uiState.successMessage?.let { message ->
                Surface(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(12.dp),
                    border = highContrastCardBorder(),
                    color = MaterialTheme.colorScheme.primaryContainer
                ) {
                    Text(
                        text = message,
                        modifier = Modifier.padding(12.dp),
                        color = MaterialTheme.colorScheme.onPrimaryContainer,
                        style = MaterialTheme.typography.bodyMedium
                    )
                }

                Spacer(modifier = Modifier.height(8.dp))
            }

            if (uiState.isOfflineRecovery) {
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    colors = CardDefaults.cardColors(
                        containerColor = MaterialTheme.colorScheme.secondaryContainer
                    )
                ) {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Text(
                            "Offline Recovery Session",
                            style = MaterialTheme.typography.titleMedium
                        )

                        Text(
                            "You are viewing locally recovered contacts. " +
                                    "Firebase authentication is not active."
                        )

                        OutlinedButton(
                            onClick = {
                                contactsViewModel.exitOfflineRecoverySession()
                            }
                        ) {
                            Text("Exit Recovery Session")
                        }
                    }
                }

                Spacer(modifier = Modifier.height(12.dp))
            }


            // Contact list
            if (uiState.isLoading) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f),
                    contentAlignment = Alignment.Center
                ) {
                    CircularProgressIndicator()
                }
            } else if (filteredContacts.isEmpty()) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f),
                    contentAlignment = Alignment.Center
                ) {
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Icon(
                            imageVector = Icons.Default.Person,
                            contentDescription = null,
                            modifier = Modifier.size(52.dp),
                            tint = MaterialTheme.colorScheme.onSurfaceVariant
                        )

                        Spacer(modifier = Modifier.height(12.dp))

                        Text(
                            text = if (searchQuery.isNotBlank())
                                "No matching contacts found"
                            else
                                "No contacts added yet",
                            style = MaterialTheme.typography.titleMedium,
                            color = MaterialTheme.colorScheme.onBackground,
                            fontWeight = FontWeight.Bold
                        )

                        Text(
                            text = "Add your emergency contacts to get started.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            } else {
                LazyColumn(
                    modifier = Modifier.weight(1f),
                    contentPadding = PaddingValues(bottom = 20.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    items(
                        items = filteredContacts,
                        key = { it.contactId }
                    ) { contact ->

                        ContactManagementCard(
                            contact = contact,
                            onEdit = {
                                selectedContact = contact
                            },
                            onDelete = {
                                contactToDelete = contact
                            },
                            onCall = {
                                val intent = Intent(
                                    Intent.ACTION_DIAL,
                                    "tel:${Uri.encode(contact.phoneNumber)}".toUri()
                                )
                                context.startActivity(intent)
                            },
                            onMessage = {
                                val intent = Intent(
                                    Intent.ACTION_SENDTO,
                                    "smsto:${Uri.encode(contact.phoneNumber)}".toUri()
                                )
                                context.startActivity(intent)
                            }
                        )
                    }
                }
            }
        }
    }

    // Add contact dialog
    if (showAddDialog) {
        ContactFormDialog(
            title = "Add Contact",
            onDismiss = { showAddDialog = false },
            onSave = { name, phone, relationship ->
                contactsViewModel.addContact(
                    name,
                    phone,
                    relationship
                )
                showAddDialog = false
            }
        )
    }

    // Edit contact dialog
    selectedContact?.let { contact ->
        ContactFormDialog(
            title = "Edit Contact",
            initialName = contact.name,
            initialPhone = contact.phoneNumber,
            initialRelationship = contact.relationship,
            onDismiss = { selectedContact = null },
            onSave = { name, phone, relationship ->
                contactsViewModel.updateContact(
                    contact.copy(
                        name = name,
                        phoneNumber = phone,
                        relationship = relationship
                    )
                )
                selectedContact = null
            }
        )
    }

    // Delete confirmation
    contactToDelete?.let { contact ->
        AlertDialog(
            onDismissRequest = {
                contactToDelete = null
            },
            title = {
                Text("Delete Contact?")
            },
            text = {
                Text("Are you sure you want to delete ${contact.name}?")
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        contactsViewModel.deleteContact(contact.contactId)
                        contactToDelete = null
                    }
                ) {
                    Text(
                        "Delete",
                        color = MaterialTheme.colorScheme.error
                    )
                }
            },
            dismissButton = {
                TextButton(
                    onClick = {
                        contactToDelete = null
                    }
                ) {
                    Text("Cancel")
                }
            }
        )
    }

    if (showBackupDialog) {
        AlertDialog(
            onDismissRequest = {
                if (!isCreatingBackup) {
                    showBackupDialog = false
                    backupPassword = ""
                    backupConfirmPassword = ""
                }
            },
            title = {
                Text("Protect Your Backup")
            },
            text = {
                Column(
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Text(
                        "Choose a password with at least 8 characters. " +
                                "You will need this same password to restore the backup."
                    )

                    OutlinedTextField(
                        value = backupPassword,
                        onValueChange = { backupPassword = it },
                        label = { Text("Backup password") },
                        singleLine = true,
                        visualTransformation =
                            PasswordVisualTransformation(),
                        enabled = !isCreatingBackup,
                        modifier = Modifier.fillMaxWidth()
                    )

                    OutlinedTextField(
                        value = backupConfirmPassword,
                        onValueChange = { backupConfirmPassword = it },
                        label = { Text("Confirm password") },
                        singleLine = true,
                        visualTransformation =
                            PasswordVisualTransformation(),
                        enabled = !isCreatingBackup,
                        modifier = Modifier.fillMaxWidth()
                    )

                    Text(
                        "Keep this password safe. It cannot be recovered if you forget it.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.error
                    )
                }
            },
            confirmButton = {
                Button(
                    enabled = !isCreatingBackup &&
                            backupPassword.length >= 8 &&
                            backupPassword == backupConfirmPassword,
                    onClick = {
                        if (isCreatingBackup) return@Button
                        isCreatingBackup = true

                        val passwordChars = backupPassword.toCharArray()

                        backupPassword = ""
                        backupConfirmPassword = ""
                        showBackupDialog = false

                        scope.launch {
                            try {
                                val encryptedBytes =
                                    contactsViewModel.createEncryptedBackup(passwordChars)

                                pendingBackupBytes = encryptedBytes

                                val timestamp = SimpleDateFormat(
                                    "yyyyMMdd_HHmmss",
                                    Locale.US
                                ).format(Date())

                                backupLauncher.launch(
                                    "CycloneConnect_Backup_$timestamp.ccbackup"
                                )
                            } catch (e: Exception) {
                                passwordChars.fill('\u0000')
                                backupMessage =
                                    "Backup creation failed: ${e.localizedMessage ?: "Unknown error"}"
                            } finally {
                                isCreatingBackup = false
                            }
                        }
                    }
                ) {
                    Text("Create Backup")
                }
            },
            dismissButton = {
                TextButton(
                    enabled = !isCreatingBackup,
                    onClick = {
                        showBackupDialog = false
                        backupPassword = ""
                        backupConfirmPassword = ""
                    }
                ) {
                    Text("Cancel")
                }
            }
        )
    }

    if (showRestoreDialog) {
        AlertDialog(
            onDismissRequest = {
                showRestoreDialog = false
                restorePassword = ""
            },
            title = {
                Text("Restore Contacts")
            },
            text = {
                Column(
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Text(
                        "Enter the password used when creating this encrypted backup."
                    )

                    OutlinedTextField(
                        value = restorePassword,
                        onValueChange = { restorePassword = it },
                        label = { Text("Backup password") },
                        singleLine = true,
                        visualTransformation = PasswordVisualTransformation(),
                        modifier = Modifier.fillMaxWidth()
                    )

                    Text(
                        "Only restore backups belonging to your own account.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.error
                    )
                }
            },
            confirmButton = {
                Button(
                    enabled = restorePassword.length >= 8,
                    onClick = {
                        if (pendingRestorePassword != null) return@Button
                        pendingRestorePassword =
                            restorePassword.toCharArray()

                        restorePassword = ""
                        showRestoreDialog = false

                        restoreLauncher.launch(
                            arrayOf(
                                "application/octet-stream",
                                "*/*"
                            )
                        )
                    }
                ) {
                    Text("Choose Backup File")
                }
            },
            dismissButton = {
                TextButton(
                    onClick = {
                        showRestoreDialog = false
                        restorePassword = ""
                    }
                ) {
                    Text("Cancel")
                }
            }
        )
    }
}

@Composable
private fun ContactManagementCard(
    contact: ContactEntity,
    onEdit: () -> Unit,
    onDelete: () -> Unit,
    onCall: () -> Unit,
    onMessage: () -> Unit
) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(16.dp),
        border = highContrastCardBorder(),
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.surface
        ),
        elevation = CardDefaults.cardElevation(
            defaultElevation = 2.dp
        )
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(14.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {

            Surface(
                modifier = Modifier.size(48.dp),
                shape = CircleShape,
                border = highContrastCardBorder(),
                color = MaterialTheme.colorScheme.primaryContainer
            ) {
                Box(
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Default.Person,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onPrimaryContainer,
                        modifier = Modifier.size(26.dp)
                    )
                }
            }

            Spacer(modifier = Modifier.width(12.dp))

            Column(
                modifier = Modifier.weight(1f)
            ) {
                Text(
                    text = contact.name,
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onSurface
                )

                Text(
                    text = contact.phoneNumber,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )

                if (contact.relationship.isNotBlank()) {
                    Text(
                        text = contact.relationship,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.primary
                    )
                }
            }

            Column(
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Row {
                    IconButton(onClick = onCall) {
                        Icon(
                            Icons.Default.Call,
                            contentDescription = "Call contact",
                            tint = MaterialTheme.colorScheme.primary
                        )
                    }

                    IconButton(onClick = onMessage) {
                        Icon(
                            Icons.AutoMirrored.Filled.Message,
                            contentDescription = "Message contact",
                            tint = MaterialTheme.colorScheme.primary
                        )
                    }
                }

                Row {
                    IconButton(onClick = onEdit) {
                        Icon(
                            Icons.Default.Edit,
                            contentDescription = "Edit contact"
                        )
                    }

                    IconButton(onClick = onDelete) {
                        Icon(
                            Icons.Default.Delete,
                            contentDescription = "Delete contact",
                            tint = MaterialTheme.colorScheme.error
                        )
                    }
                }
            }
        }
    }
}


@Composable
private fun ContactFormDialog(
    title: String,
    initialName: String = "",
    initialPhone: String = "",
    initialRelationship: String = "",
    onDismiss: () -> Unit,
    onSave: (String, String, String) -> Unit
) {
    var name by remember(initialName) {
        mutableStateOf(initialName)
    }

    var phone by remember(initialPhone) {
        mutableStateOf(initialPhone)
    }

    var relationship by remember(initialRelationship) {
        mutableStateOf(initialRelationship)
    }

    val valid = name.isNotBlank() && phone.count { it.isDigit() } >= 10

    AlertDialog(
        onDismissRequest = onDismiss,
        shape = RoundedCornerShape(24.dp),
        containerColor = MaterialTheme.colorScheme.surface,
        titleContentColor = MaterialTheme.colorScheme.onSurface,
        textContentColor = MaterialTheme.colorScheme.onSurfaceVariant,
        tonalElevation = 6.dp,

        title = {
            Text(
                text = title,
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.Bold
            )
        },

        text = {
            Column(
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                Text(
                    text = "Enter the details of your emergency contact.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )

                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it.take(50) },
                    label = { Text("Full name") },
                    placeholder = { Text("Ex: John Doe") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(12.dp),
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

                OutlinedTextField(
                    value = phone,
                    onValueChange = { input -> phone = input.filterIndexed { index, ch -> ch.isDigit() || (ch == '+' && index == 0) }.take(20) },
                    label = { Text("Phone number") },
                    placeholder = { Text("Ex: 9876543210, do not include country codes") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(12.dp),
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

                OutlinedTextField(
                    value = relationship,
                    onValueChange = { relationship = it.take(50) },
                    label = { Text("Relationship (optional)") },
                    placeholder = { Text("Ex: Family, Friend") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(12.dp),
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
        },

        confirmButton = {
            Button(
                onClick = {
                    onSave(
                        name.trim(),
                        phone.trim(),
                        relationship.trim()
                    )
                },
                enabled = valid,
                shape = RoundedCornerShape(10.dp)
            ) {
                Text("Save Contact")
            }
        },

        dismissButton = {
            TextButton(
                onClick = onDismiss
            ) {
                Text("Cancel")
            }
        }
    )
}