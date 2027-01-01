package com.example.cycloneconnect.ui.screens.sos

import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FirebaseFirestore

@Composable
fun MyRequestsStatus() {
    val uid = FirebaseAuth.getInstance().currentUser?.uid ?: return
    var requests by remember(uid) { mutableStateOf(emptyList<DocumentSnapshot>()) }
    var failed by remember(uid) { mutableStateOf(false) }

    DisposableEffect(uid) {
        val listener = FirebaseFirestore.getInstance().collection("assistance")
            .whereEqualTo("ownerUid", uid)
            .addSnapshotListener { snapshot, error ->
                failed = error != null
                if (snapshot != null) {
                    requests = snapshot.documents.sortedByDescending { it.getLong("createdAt") ?: 0L }
                }
            }
        onDispose { listener.remove() }
    }

    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text("My Requests", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
        if (failed) Text("Could not load request status.")
        else if (requests.isEmpty()) Text("No requests received by the server yet.")
        requests.forEach { doc ->
            Card(Modifier.fillMaxWidth()) {
                Column(Modifier.padding(12.dp)) {
                    Text(doc.getString("category").orEmpty(), fontWeight = FontWeight.SemiBold)
                    Text(doc.getString("location").orEmpty())
                    Text("Status: ${doc.getString("status") ?: "Pending"}", color = MaterialTheme.colorScheme.primary)
                }
            }
        }
    }
}
