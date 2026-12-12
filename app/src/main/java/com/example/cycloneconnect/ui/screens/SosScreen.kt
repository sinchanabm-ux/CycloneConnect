package com.example.cycloneconnect.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.cycloneconnect.data.sos.SosDatabase
import com.example.cycloneconnect.data.sos.SosRequest
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/**
 * SOS draft screen. Database work is performed off the main thread and
 * failures are shown in the UI rather than crashing the application.
 * No priority is fabricated and no request is represented as delivered.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SosScreen(onBackClick: () -> Unit) {
    val context = LocalContext.current.applicationContext
    val scope = rememberCoroutineScope()

    var message by remember { mutableStateOf("") }
    var saving by remember { mutableStateOf(false) }
    var loading by remember { mutableStateOf(true) }
    var feedback by remember { mutableStateOf<String?>(null) }
    val requests = remember { mutableStateListOf<SosRequest>() }

    // Do not open the Room database during initial composition. Load it
    // asynchronously and keep any database exception inside this screen.
    LaunchedEffect(Unit) {
        try {
            withContext(Dispatchers.IO) {
                val dao = SosDatabase.getInstance(context).sosRequestDao()
                dao.observeAll().collect { latest ->
                    requests.clear()
                    requests.addAll(latest)
                    loading = false
                }
            }
        } catch (error: Exception) {
            loading = false
            feedback = "Local SOS storage is unavailable: " +
                (error.localizedMessage ?: error.javaClass.simpleName)
        }
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Emergency SOS") },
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
    ) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .verticalScroll(rememberScrollState())
                .padding(20.dp),
            verticalArrangement = Arrangement.Top
        ) {
            Text(
                text = "Describe your emergency",
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.Bold
            )
            Spacer(Modifier.height(8.dp))
            Text(
                text = "Describe what happened and what help you need. " +
                    "Priority classification will be added when the trained " +
                    "DistilBERT model is integrated. No priority is guessed.",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Spacer(Modifier.height(16.dp))
            OutlinedTextField(
                value = message,
                onValueChange = {
                    message = it
                    feedback = null
                },
                modifier = Modifier.fillMaxWidth(),
                minLines = 4,
                label = { Text("Emergency description") },
                placeholder = {
                    Text("Example: Floodwater has entered my home and I need rescue.")
                }
            )
            Spacer(Modifier.height(12.dp))
            Button(
                onClick = {
                    if (message.isBlank()) {
                        feedback = "Please describe your emergency first."
                    } else {
                        saving = true
                        val draft = SosRequest(message = message.trim())
                        scope.launch {
                            try {
                                withContext(Dispatchers.IO) {
                                    SosDatabase.getInstance(context)
                                        .sosRequestDao()
                                        .insert(draft)
                                }
                                message = ""
                                feedback = "Draft saved on this device. It has NOT been sent."
                            } catch (error: Exception) {
                                feedback = "Could not save draft: " +
                                    (error.localizedMessage ?: error.javaClass.simpleName)
                            } finally {
                                saving = false
                            }
                        }
                    }
                },
                enabled = message.isNotBlank() && !saving,
                modifier = Modifier.fillMaxWidth()
            ) {
                if (saving) {
                    CircularProgressIndicator()
                } else {
                    Text("Save SOS draft locally")
                }
            }

            feedback?.let {
                Spacer(Modifier.height(10.dp))
                Text(it, color = MaterialTheme.colorScheme.error)
            }

            Spacer(Modifier.height(24.dp))
            Text(
                text = "Saved on this device",
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold
            )
            Spacer(Modifier.height(8.dp))

            when {
                loading -> CircularProgressIndicator()
                requests.isEmpty() -> Text(
                    text = "No SOS drafts saved yet.",
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                else -> requests.forEach { request ->
                    Card(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 5.dp),
                        colors = CardDefaults.cardColors()
                    ) {
                        Column(Modifier.padding(14.dp)) {
                            Text(
                                text = request.message,
                                style = MaterialTheme.typography.bodyLarge
                            )
                            Spacer(Modifier.height(6.dp))
                            Text(
                                text = "Status: Draft — awaiting model integration",
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.secondary
                            )
                            Text(
                                text = "Priority: Not classified",
                                style = MaterialTheme.typography.labelMedium
                            )
                            Text(
                                text = "Delivery: Not sent",
                                style = MaterialTheme.typography.labelMedium
                            )
                        }
                    }
                }
            }
        }
    }
}
