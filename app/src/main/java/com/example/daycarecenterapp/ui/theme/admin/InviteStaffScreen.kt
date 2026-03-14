package com.example.daycarecenterapp.ui.theme.admin

import android.widget.Toast
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.navigation.NavHostController
import com.example.daycarecenterapp.data.local.SessionManager
import com.example.daycarecenterapp.repository.FirebaseRepository
import kotlinx.coroutines.launch
import androidx.compose.ui.text.input.KeyboardType

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun InviteStaffScreen(navController: NavHostController) {
    val scope = rememberCoroutineScope()
    val context = LocalContext.current

    var phone by remember { mutableStateOf("") } // 10 digits
    var staffName by remember { mutableStateOf("") }
    var staffId by remember { mutableStateOf("") }
    var role by remember { mutableStateOf("staff") }
    var loading by remember { mutableStateOf(false) }
    var message by remember { mutableStateOf<String?>(null) }

    data class MemberRow(val uid: String, val phone:String, val role: String, val email: String?)
    var members by remember { mutableStateOf<List<MemberRow>>(emptyList()) }

    val instId = SessionManager.getActiveInstitutionId(context) ?: "kidzeeyeyyadi"
    val sessionRole = SessionManager.getRole(context)

    LaunchedEffect(Unit) {
        // load minimal members list
        try {
            val instRef = com.google.firebase.firestore.FirebaseFirestore.getInstance()
            instRef.collection("institutions").document(instId).collection("members")
                .get()
                .addOnSuccessListener { snap ->
                    members = snap.documents.mapNotNull { d ->
                        MemberRow(uid = d.id, phone = d.getString("phone") ?: "", role = d.getString("role") ?: "staff", email = d.getString("email"))
                    }
                }
        } catch (_: Exception) {}
    }

    Column(modifier = Modifier.fillMaxSize().padding(16.dp)) {
        Text("Invite / Add Staff", style = MaterialTheme.typography.headlineSmall)
        Spacer(Modifier.height(12.dp))

        if (sessionRole != "admin") {
            Text("You must be an admin to invite staff.", color = MaterialTheme.colorScheme.error)
            Spacer(Modifier.height(8.dp))
            return@Column
        }

        OutlinedTextField(
            value = phone,
            onValueChange = { input -> phone = input.filter { it.isDigit() }.take(10) },
            label = { Text("Staff phone (10 digits)") },
            singleLine = true,
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
            modifier = Modifier.fillMaxWidth()
        )
        Spacer(Modifier.height(8.dp))
        OutlinedTextField(
            value = staffId,
            onValueChange = { staffId = it.trim() },
            label = { Text("Staff ID (login) — min 7 chars") },
            singleLine = true,
            modifier = Modifier.fillMaxWidth()
        )
        Spacer(Modifier.height(8.dp))
        OutlinedTextField(
            value = staffName,
            onValueChange = { staffName = it },
            label = { Text("Staff display name (optional)") },
            singleLine = true,
            modifier = Modifier.fillMaxWidth()
        )

        Spacer(Modifier.height(8.dp))
        Row(verticalAlignment = Alignment.CenterVertically) {
            RadioButton(selected = role == "staff", onClick = { role = "staff" })
            Text("Staff", modifier = Modifier.padding(end = 12.dp))
            RadioButton(selected = role == "admin", onClick = { role = "admin" })
            Text("Admin")
        }

        Spacer(Modifier.height(12.dp))

        Button(onClick = {
            // validation
            if (phone.length != 10) {
                message = "Enter a 10-digit phone number"
                return@Button
            }
            if (staffId.length <= 6) {
                message = "Staff ID should be at least 7 characters"
                return@Button
            }

            loading = true
            message = null
            scope.launch {
                FirebaseRepository.createStaffAccountAndMember(
                    instId = instId,
                    phone10 = phone,
                    displayName = staffName,
                    staffId = staffId,
                    role = role
                ) { res ->
                    res.onSuccess { uid ->
                        message = "Staff created (uid=$uid). Login: ${phone}@staff.daycare.local / password = $staffId"
                        members = listOf(MemberRow(uid = uid, phone = "+91$phone", role = role, email = "${phone}@staff.daycare.local")) + members
                        Toast.makeText(context, "Staff added", Toast.LENGTH_SHORT).show()
                    }.onFailure { e ->
                        message = "Invite failed: ${e.message}"
                    }
                    loading = false
                }
            }
        }, enabled = !loading, modifier = Modifier.fillMaxWidth()) {
            Text(if (loading) "Inviting..." else "Create staff account & Invite")
        }

        Spacer(Modifier.height(16.dp))
        Text("Institution members", style = MaterialTheme.typography.titleMedium)
        Spacer(Modifier.height(8.dp))

        LazyColumn {
            items(members) { m ->
                Row(modifier = Modifier.fillMaxWidth().padding(vertical = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(text = m.phone, style = MaterialTheme.typography.bodyLarge)
                        Text(text = "Role: ${m.role}", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        if (!m.email.isNullOrBlank()) Text(text = "Login: ${m.email}", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
                Divider()
            }
        }

        Spacer(Modifier.height(12.dp))
        message?.let { Text(it, color = MaterialTheme.colorScheme.primary) }
    }
}
