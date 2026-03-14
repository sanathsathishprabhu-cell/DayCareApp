package com.example.daycarecenterapp.ui.theme.admin.settings

import android.content.Context
import android.os.Environment
import android.widget.Toast
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import com.example.daycarecenterapp.data.local.SessionManager
import com.example.daycarecenterapp.repository.FirebaseRepository
import com.google.android.gms.tasks.Tasks
import com.google.firebase.Timestamp
import com.google.firebase.auth.EmailAuthProvider
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.FirebaseFirestore
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileOutputStream
import java.io.IOException
import java.text.SimpleDateFormat
import java.util.*

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AdminSettingsScreen() {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val instId = SessionManager.getActiveInstitutionId(context)

    var name by remember { mutableStateOf("") }
    var address by remember { mutableStateOf("") }
    var phone by remember { mutableStateOf("") }
    var schoolHours by remember { mutableStateOf("09:00 - 17:00") }
    var templates by remember { mutableStateOf<List<Pair<String, String>>>(emptyList()) }
    var logs by remember { mutableStateOf<List<Pair<String, String>>>(emptyList()) }

    var currentPassword by remember { mutableStateOf("") }
    var newPassword by remember { mutableStateOf("") }
    var confirmPassword by remember { mutableStateOf("") }

    LaunchedEffect(instId) {
        if (!instId.isNullOrBlank()) {
            val instRef = FirebaseFirestore.getInstance()
                .collection("institutions").document(instId)

            instRef.get().addOnSuccessListener { snap ->
                name = snap.getString("name") ?: ""
                address = snap.getString("address") ?: ""
                phone = snap.getString("phone") ?: ""
                schoolHours = snap.getString("schoolHours") ?: "09:00 - 17:00"
            }

            FirebaseRepository.getMessageTemplatesForInstitution(instId) { list ->
                templates = list.mapNotNull { t ->
                    t.id to t.title
                }
            }

            instRef.collection("securityLogs")
                .get()
                .addOnSuccessListener { snap ->
                    logs = snap.documents.mapNotNull { d ->
                        d.id to (d.getString("action") ?: "")
                    }
                }
        }
    }

    Column(modifier = Modifier.fillMaxSize().padding(16.dp)) {

        Text("Admin Settings", style = MaterialTheme.typography.headlineSmall)
        Spacer(Modifier.height(16.dp))

        if (instId.isNullOrBlank()) {
            Text("No active institution selected!")
            return@Column
        }

        // ===== Institution Information =====
        OutlinedTextField(value = name, onValueChange = { name = it },
            label = { Text("Institution Name") }, modifier = Modifier.fillMaxWidth())

        Spacer(Modifier.height(8.dp))

        OutlinedTextField(value = address, onValueChange = { address = it },
            label = { Text("Address") }, modifier = Modifier.fillMaxWidth())

        Spacer(Modifier.height(8.dp))

        OutlinedTextField(
            value = phone,
            onValueChange = { phone = it.filter { c -> c.isDigit() || c == '+' } },
            label = { Text("Phone") },
            modifier = Modifier.fillMaxWidth()
        )

        Spacer(Modifier.height(8.dp))

        OutlinedTextField(
            value = schoolHours,
            onValueChange = { schoolHours = it },
            label = { Text("School Hours") },
            modifier = Modifier.fillMaxWidth()
        )

        Spacer(Modifier.height(12.dp))

        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Button(onClick = {
                val data = mapOf(
                    "name" to name,
                    "address" to address,
                    "phone" to phone,
                    "schoolHours" to schoolHours
                )

                FirebaseFirestore.getInstance()
                    .collection("institutions").document(instId)
                    .set(data, com.google.firebase.firestore.SetOptions.merge())
                    .addOnSuccessListener {
                        Toast.makeText(context, "Saved", Toast.LENGTH_SHORT).show()
                    }
                    .addOnFailureListener {
                        Toast.makeText(context, "Save failed", Toast.LENGTH_SHORT).show()
                    }
            }) {
                Text("Save")
            }

            Button(onClick = {
                scope.launch { exportCsv(context, instId) }
            }) {
                Text("Backup / Export")
            }
        }

        Spacer(Modifier.height(24.dp))

        // ===== Message Templates =====
        Text("Message Templates", style = MaterialTheme.typography.titleMedium)
        Spacer(Modifier.height(8.dp))

        LazyColumn {
            items(templates) { (id, title) ->
                Column(modifier = Modifier.fillMaxWidth().padding(vertical = 6.dp)) {
                    Text(title, style = MaterialTheme.typography.bodyLarge)
                    Text(id, style = MaterialTheme.typography.bodySmall)
                }
                HorizontalDivider()
            }
        }

        Spacer(Modifier.height(24.dp))

        // ===== Change Admin Password =====
        Text("Change Admin Password", style = MaterialTheme.typography.titleMedium)
        Spacer(Modifier.height(8.dp))

        OutlinedTextField(
            value = currentPassword,
            onValueChange = { currentPassword = it },
            label = { Text("Current Password") },
            singleLine = true,
            modifier = Modifier.fillMaxWidth()
        )

        Spacer(Modifier.height(8.dp))

        OutlinedTextField(
            value = newPassword,
            onValueChange = { newPassword = it },
            label = { Text("New Password") },
            singleLine = true,
            modifier = Modifier.fillMaxWidth()
        )

        Spacer(Modifier.height(8.dp))

        OutlinedTextField(
            value = confirmPassword,
            onValueChange = { confirmPassword = it },
            label = { Text("Confirm Password") },
            singleLine = true,
            modifier = Modifier.fillMaxWidth()
        )

        Spacer(Modifier.height(10.dp))

        Button(onClick = {
            scope.launch {
                changePassword(
                    context = context,
                    current = currentPassword,
                    newPass = newPassword,
                    confirm = confirmPassword
                )
            }
        }) {
            Text("Change Password")
        }

        Spacer(Modifier.height(24.dp))

        // ===== Security Logs =====
        Text("Security Logs", style = MaterialTheme.typography.titleMedium)
        Spacer(Modifier.height(8.dp))

        LazyColumn {
            items(logs) { (_, action) ->
                Text(action, modifier = Modifier.padding(vertical = 6.dp))
                HorizontalDivider()
            }
        }
    }
}

/* ============================================================
   EXPORT CSV — Kids + Last 30 Days Attendance
   ============================================================ */
suspend fun exportCsv(context: Context, instId: String) {
    val db = FirebaseFirestore.getInstance()

    try {
        val kidsSnap = Tasks.await(
            db.collection("institutions").document(instId)
                .collection("kids").get()
        )
        val kids = kidsSnap.documents

        val thirtyDaysAgo = Timestamp(Date(System.currentTimeMillis() - 30L * 24 * 60 * 60 * 1000))

        val attendanceSnap = Tasks.await(
            db.collection("institutions").document(instId)
                .collection("attendance")
                .whereGreaterThanOrEqualTo("dateTimestamp", thirtyDaysAgo)
                .get()
        )
        val attendance = attendanceSnap.documents

        withContext(Dispatchers.IO) {
            val sdf = SimpleDateFormat("yyyy-MM-dd_HH-mm", Locale.getDefault())
            val fileName = "daycare_backup_${sdf.format(Date())}.csv"

            val documentsDir = context.getExternalFilesDir(Environment.DIRECTORY_DOCUMENTS)
            val file = File(documentsDir, fileName)

            val fos = FileOutputStream(file)

            // --- Kids Header ---
            fos.write("### KIDS LIST ###\n".toByteArray())
            fos.write("KID_ID,KID_NAME,CLASS,DOB,PARENT_NAME,PARENT_PHONE,PARENT_EMAIL\n".toByteArray())

            kids.forEach { d ->
                val line = listOf(
                    d.id,
                    d.getString("name") ?: "",
                    d.getString("category") ?: "",
                    d.getString("birthday") ?: "",
                    d.getString("parentName") ?: "",
                    d.getString("parentContact") ?: "",
                    d.getString("parentEmail") ?: ""
                ).joinToString(",") + "\n"
                fos.write(line.toByteArray())
            }

            // --- Attendance Header ---
            fos.write("\n### ATTENDANCE HISTORY ###\n".toByteArray())
            fos.write("KID_ID,KID_NAME,DATE,IN_AT,OUT_AT,MARKED_BY\n".toByteArray())

            attendance.forEach { d ->
                val line = listOf(
                    d.getString("kidId") ?: "",
                    d.getString("kidName") ?: "",
                    d.getString("date") ?: "",
                    d.get("inAt")?.toString() ?: "",
                    d.get("outAt")?.toString() ?: "",
                    d.getString("markedBy") ?: ""
                ).joinToString(",") + "\n"
                fos.write(line.toByteArray())
            }

            fos.flush()
            fos.close()

            withContext(Dispatchers.Main) {
                Toast.makeText(context, "Backup saved to ${file.absolutePath}", Toast.LENGTH_LONG).show()
            }
        }
    } catch (e: Exception) {
        Toast.makeText(context, "Export failed: ${e.message}", Toast.LENGTH_LONG).show()
    }
}

/* ============================================================
   CHANGE PASSWORD
   ============================================================ */
fun changePassword(context: Context, current: String, newPass: String, confirm: String) {
    val user = FirebaseAuth.getInstance().currentUser

    if (user == null) {
        Toast.makeText(context, "Not logged in", Toast.LENGTH_SHORT).show()
        return
    }

    if (newPass != confirm) {
        Toast.makeText(context, "Passwords do not match", Toast.LENGTH_SHORT).show()
        return
    }

    if (current.isBlank() || newPass.isBlank()) {
        Toast.makeText(context, "Fill all fields", Toast.LENGTH_SHORT).show()
        return
    }

    val credential = EmailAuthProvider.getCredential(user.email!!, current)

    user.reauthenticate(credential)
        .addOnSuccessListener {
            user.updatePassword(newPass)
                .addOnSuccessListener {
                    Toast.makeText(context, "Password Updated", Toast.LENGTH_SHORT).show()
                }
                .addOnFailureListener {
                    Toast.makeText(context, "Update failed: ${it.message}", Toast.LENGTH_SHORT).show()
                }
        }
        .addOnFailureListener {
            Toast.makeText(context, "Wrong current password", Toast.LENGTH_SHORT).show()
        }
}
