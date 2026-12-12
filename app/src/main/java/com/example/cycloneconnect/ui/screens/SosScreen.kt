package com.example.cycloneconnect.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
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
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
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
import kotlinx.coroutines.launch

/**
 * First-stage SOS screen.
 *
 * It intentionally does not invent a priority. Real model inference and the
 * final SOS confirmation step will be connected in the model-integration
 * patch. Until then, messages can only be saved as local drafts.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SosScreen(onBackClick: () -> Unit) {
    val context = LocalContext.current
    val dao = remember { SosDatabase.getInstance(context).sosRequestDao() }
    val requests by dao.observeAll().collectAsState(initial = emptyList())
    val scope = rememberCoroutineScope()
    var message by remember { mutableStateOf("") }
    var saving by remember { mutableStateOf(false) }
    var feedback by remember { mutableStateOf<String?>(null) }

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
                .padding(20.dp)
        ) {
            Text(
                "Describe your emergency",
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.Bold
            )
            Spacer(Modifier.height(8.dp))
            Text(
                "Enter what happened and what help you need. The trained " +
                    "DistilBERT model will be connected in the next integration " +
                    "stage. This version does not guess or assign a priority.",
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
                        scope.launch {
                            try {
                                dao.insert(SosRequest(message = message.trim()))
                                message = ""
                                feedback = "Draft saved on this device. It has NOT been sent."
                            } catch (error: Exception) {
                                feedback = "Could not save draft: ${error.localizedMessage ?: "Unknown error"}"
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
                Text(it, color = MaterialTheme.colorScheme.primary)
            }

            Spacer(Modifier.height(24.dp))
            Text(
                "Saved on this device",
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold
            )
            Spacer(Modifier.height(8.dp))
            if (requests.isEmpty()) {
                Text(
                    "No SOS drafts saved yet.",
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            } else {
                requests.forEach { request ->
                    Card(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 5.dp),
                        colors = CardDefaults.cardColors()
                    ) {
                        Column(Modifier.padding(14.dp)) {
                            Text(request.message, style = MaterialTheme.typography.bodyLarge)
                            Spacer(Modifier.height(6.dp))
                            Text(
                                "Status: Draft — awaiting trained model integration",
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.secondary
                            )
                            Text(
                                "Priority: Not classified",
                                style = MaterialTheme.typography.labelMedium
                            )
                            Text(
                                "Delivery: Not sent",
                                style = MaterialTheme.typography.labelMedium
                            )
                        }
                    }
                }
            }
        }
    }
}
