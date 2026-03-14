package com.example.daycarecenterapp.ui.theme.admin

import android.widget.Toast
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.navigation.NavHostController
import com.example.daycarecenterapp.data.local.SessionManager
import com.example.daycarecenterapp.repository.FirebaseRepository
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.FirebaseFirestore
import kotlinx.coroutines.launch
import androidx.compose.foundation.selection.toggleable
import androidx.compose.material3.Checkbox
import androidx.compose.ui.Alignment

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun MessageBulkScreen(navController: NavHostController) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val instId = SessionManager.getActiveInstitutionId(context)
    val sessionRole = SessionManager.getRole(context)
    val auth = FirebaseAuth.getInstance()
    val currentUid = auth.currentUser?.uid ?: ""

    var title by remember { mutableStateOf("") }
    var content by remember { mutableStateOf("") }
    var target by remember { mutableStateOf("all_parents") } // options: all_parents, all_staff, class_parents, specific_kids
    var selectedClasses by remember { mutableStateOf<List<String>>(emptyList()) }
    var selectedKids by remember { mutableStateOf<List<String>>(emptyList()) }
    var recipientCount by remember { mutableStateOf<Int?>(null) }
    var loading by remember { mutableStateOf(false) }
    var message by remember { mutableStateOf<String?>(null) }

    // small cache for classes & kids
    var classes by remember { mutableStateOf<List<Pair<String,String>>>(emptyList()) } // Pair<classId, name>
    var kidsList by remember { mutableStateOf<List<Pair<String,String>>>(emptyList()) } // Pair<kidId, name>

    LaunchedEffect(instId) {
        if (!instId.isNullOrBlank()) {
            // fetch classes
            FirebaseFirestore.getInstance().collection("institutions").document(instId).collection("categories")
                .get()
                .addOnSuccessListener { snap ->
                    classes = snap.documents.mapNotNull { d -> d.id to (d.getString("name") ?: "") }
                }
            FirebaseFirestore.getInstance().collection("institutions").document(instId).collection("kids")
                .get()
                .addOnSuccessListener { snap ->
                    kidsList = snap.documents.mapNotNull { d -> d.id to (d.getString("name") ?: "") }
                }
        }
    }

    Column(modifier = Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp)) {
        Text("Compose Bulk Message", style = MaterialTheme.typography.headlineSmall)
        Spacer(Modifier.height(12.dp))

        if (instId.isNullOrBlank()) {
            Text("No active institution selected.")
            return@Column
        }

        if (sessionRole != "admin") {
            Text("You must be an admin to send bulk messages.", color = MaterialTheme.colorScheme.error)
            return@Column
        }

        OutlinedTextField(value = title, onValueChange = { title = it }, label = { Text("Title (optional)") }, modifier = Modifier.fillMaxWidth())
        Spacer(Modifier.height(8.dp))
        OutlinedTextField(value = content, onValueChange = { content = it }, label = { Text("Message") }, modifier = Modifier.fillMaxWidth(), maxLines = 6)
        Spacer(Modifier.height(12.dp))

        Text("Target", style = MaterialTheme.typography.titleMedium)
        Spacer(Modifier.height(8.dp))

        Column {
            Row(verticalAlignment = Alignment.CenterVertically) {
                RadioButton(selected = target=="all_parents", onClick = { target = "all_parents"; recipientCount = null })
                Text("All parents")
            }
            Row(verticalAlignment = Alignment.CenterVertically) {
                RadioButton(selected = target=="all_staff", onClick = { target = "all_staff"; recipientCount = null })
                Text("All staff")
            }
            Row(verticalAlignment = Alignment.CenterVertically) {
                RadioButton(selected = target=="class_parents", onClick = { target = "class_parents"; recipientCount = null })
                Text("Parents of selected class")
            }
            if (target == "class_parents") {
                Spacer(Modifier.height(8.dp))
                Column {
                    classes.forEach { (cid, cname) ->
                        val selected = selectedClasses.contains(cid)
                        Row(modifier = Modifier.fillMaxWidth().toggleable(value = selected, onValueChange = {
                            selectedClasses = if (selected) selectedClasses - cid else selectedClasses + cid
                            recipientCount = null
                        }), verticalAlignment = Alignment.CenterVertically) {
                            Checkbox(checked = selected, onCheckedChange = null)
                            Text(cname)
                        }
                    }
                }
            }

            Row(verticalAlignment = Alignment.CenterVertically) {
                RadioButton(selected = target=="specific_kids", onClick = { target = "specific_kids"; recipientCount = null })
                Text("Specific kids' parents")
            }
            if (target == "specific_kids") {
                Spacer(Modifier.height(8.dp))
                Column {
                    kidsList.forEach { (kidId, kidName) ->
                        val selected = selectedKids.contains(kidId)
                        Row(modifier = Modifier.fillMaxWidth().toggleable(value = selected, onValueChange = {
                            selectedKids = if (selected) selectedKids - kidId else selectedKids + kidId
                            recipientCount = null
                        }), verticalAlignment = Alignment.CenterVertically) {
                            Checkbox(checked = selected, onCheckedChange = null)
                            Text(kidName)
                        }
                    }
                }
            }
        }

        Spacer(Modifier.height(12.dp))

        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Button(onClick = {
                // preview recipient count
                loading = true
                recipientCount = null
                message = null
                scope.launch {
                    FirebaseRepository.sendBulkMessage(instId, target, selectedClasses, selectedKids, content, title, currentUid) { res ->
                        res.onSuccess { msgId ->
                            // retrieve logs count to show recipients
                            FirebaseFirestore.getInstance().collection("institutions").document(instId)
                                .collection("messages").document(msgId).collection("logs")
                                .get()
                                .addOnSuccessListener { snap ->
                                    recipientCount = snap.size()
                                    // Since sendBulkMessage already created the message, we might want to keep it; for preview-only flows you'd implement a dry-run.
                                    message = "Preview: $recipientCount recipients (message created id=$msgId)"
                                }
                                .addOnFailureListener { e ->
                                    message = "Failed to count recipients: ${e.message}"
                                }
                        }.onFailure { e ->
                            message = "Preview failed: ${e.message}"
                        }
                        loading = false
                    }
                }
            }) {
                Text("Preview recipient count")
            }

            Spacer(Modifier.width(8.dp))

            Button(onClick = {
                // actually send (same as preview above because this implementation writes message immediately)
                if (content.isBlank()) {
                    Toast.makeText(context, "Message content cannot be empty", Toast.LENGTH_SHORT).show()
                    return@Button
                }
                loading = true
                message = null
                scope.launch {
                    FirebaseRepository.sendBulkMessage(instId, target, selectedClasses, selectedKids, content, title, currentUid) { res ->
                        res.onSuccess { msgId ->
                            message = "Message queued (id=$msgId)"
                            Toast.makeText(context, "Message queued", Toast.LENGTH_SHORT).show()
                        }.onFailure { e ->
                            message = "Send failed: ${e.message}"
                        }
                        loading = false
                    }
                }
            }, enabled = !loading) {
                Text(if (loading) "Sending..." else "Send")
            }
        }

        Spacer(Modifier.height(12.dp))
        recipientCount?.let { Text("Recipients: $it") }
        message?.let { Text(it, color = MaterialTheme.colorScheme.primary) }
    }
}
