package com.example.cycloneconnect.ui.screens

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import android.content.pm.PackageManager
import android.Manifest
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.cycloneconnect.data.sos.SosViewModel

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SosScreen(onBackClick: () -> Unit, vm: SosViewModel = viewModel()) {
    val context = LocalContext.current
    val state by vm.uiState.collectAsState()
    var message by remember { mutableStateOf("") }
    var reviewing by remember { mutableStateOf(false) }
    val permission = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestMultiplePermissions()
    ) { grants ->
        val allowed = grants[Manifest.permission.ACCESS_FINE_LOCATION] == true ||
            grants[Manifest.permission.ACCESS_COARSE_LOCATION] == true
        vm.classify(message, allowed)
    }
    val hasLocation = ContextCompat.checkSelfPermission(context, Manifest.permission.ACCESS_FINE_LOCATION) == PackageManager.PERMISSION_GRANTED ||
        ContextCompat.checkSelfPermission(context, Manifest.permission.ACCESS_COARSE_LOCATION) == PackageManager.PERMISSION_GRANTED

    LaunchedEffect(state.saved) {
        if (state.saved) { message = ""; reviewing = false }
    }
    Scaffold(topBar = {
        TopAppBar(title = { Text("Emergency SOS") }, navigationIcon = {
            IconButton(onClick = onBackClick) { Icon(Icons.AutoMirrored.Filled.ArrowBack, "Back") }
        })
    }) { padding ->
        Column(Modifier.fillMaxSize().padding(padding).verticalScroll(rememberScrollState()).padding(20.dp)) {
            Text("Describe your emergency", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
            Spacer(Modifier.height(8.dp))
            Text("Your message is classified on this device using the supplied fine-tuned DistilBERT model. Saving stores it locally; it does not send or deliver it.")
            Spacer(Modifier.height(14.dp))
            OutlinedTextField(value = message, onValueChange = { message = it; reviewing = false; vm.reset() },
                modifier = Modifier.fillMaxWidth(), minLines = 4, label = { Text("Emergency description") })
            Spacer(Modifier.height(12.dp))
            if (!reviewing) {
                Button(onClick = {
                    if (hasLocation) vm.classify(message, true)
                    else permission.launch(arrayOf(Manifest.permission.ACCESS_FINE_LOCATION, Manifest.permission.ACCESS_COARSE_LOCATION))
                }, enabled = message.isNotBlank() && !state.busy, modifier = Modifier.fillMaxWidth()) {
                    if (state.busy) CircularProgressIndicator(modifier = Modifier.size(20.dp))
                    else Text("Analyse emergency")
                }
            }
            state.error?.let { Text(it, color = MaterialTheme.colorScheme.error, modifier = Modifier.padding(top = 10.dp)) }
            if (state.priority != null) {
                Card(Modifier.fillMaxWidth().padding(top = 14.dp)) {
                    Column(Modifier.padding(16.dp)) {
                        Text("Review before saving", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                        Text("Predicted priority: ${state.priority}", style = MaterialTheme.typography.titleLarge)
                        Text("Location: ${state.fix?.let { "${it.lat}, ${it.lon}" } ?: "Not available"}")
                        Text("Message: $message")
                        Spacer(Modifier.height(12.dp))
                        Button(onClick = { vm.save(message) }, enabled = !state.busy, modifier = Modifier.fillMaxWidth()) {
                            Text("Confirm and save locally")
                        }
                        OutlinedButton(onClick = { vm.reset(); reviewing = false }, modifier = Modifier.fillMaxWidth()) {
                            Text("Edit message")
                        }
                    }
                }
            }
            if (state.saved) Text("SOS saved on this device. Status: QUEUED_OFFLINE. Not delivered.", color = MaterialTheme.colorScheme.primary)
            Spacer(Modifier.height(20.dp))
            Text("Saved SOS requests", style = MaterialTheme.typography.titleMedium)
            Text("Previously saved requests remain in local storage. Delivery and BLE relay are not enabled in this stage.")
        }
    }
}
