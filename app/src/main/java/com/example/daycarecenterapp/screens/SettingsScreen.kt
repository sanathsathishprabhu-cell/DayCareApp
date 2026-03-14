package com.example.daycarecenterapp.screens

import android.content.Intent
import android.net.Uri
import android.widget.Toast
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import androidx.navigation.NavHostController
import com.example.daycarecenterapp.data.local.SessionManager
import com.example.daycarecenterapp.navigation.Screen
import com.google.firebase.auth.EmailAuthProvider
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.UserProfileChangeRequest
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.SetOptions

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SettingsScreen(navController: NavHostController) {
    val context = LocalContext.current
    val auth = FirebaseAuth.getInstance()

    var pushNotifications by remember { mutableStateOf(true) }
    var birthdayReminders by remember { mutableStateOf(true) }
    var darkMode by remember { mutableStateOf(false) }
    var fingerprintLogin by remember { mutableStateOf(false) }

    // Dialog states
    var showEditProfileDialog by remember { mutableStateOf(false) }
    var showChangePasswordDialog by remember { mutableStateOf(false) }

    // Edit Profile dialog state
    val currentDisplayName = SessionManager.getDisplayName(context) ?: ""
    var newDisplayName by remember { mutableStateOf(currentDisplayName) }
    var profileSaving by remember { mutableStateOf(false) }
    var profileError by remember { mutableStateOf<String?>(null) }

    // Change Password dialog state
    var currentPassword by remember { mutableStateOf("") }
    var newPassword by remember { mutableStateOf("") }
    var confirmPassword by remember { mutableStateOf("") }
    var passwordSaving by remember { mutableStateOf(false) }
    var passwordError by remember { mutableStateOf<String?>(null) }

    // Edit Profile Dialog
    if (showEditProfileDialog) {
        AlertDialog(
            onDismissRequest = { showEditProfileDialog = false },
            title = { Text("Edit Profile") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = newDisplayName,
                        onValueChange = { newDisplayName = it },
                        label = { Text("Display Name") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth(),
                        enabled = !profileSaving
                    )
                    profileError?.let { Text(it, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall) }
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        if (newDisplayName.isBlank()) {
                            profileError = "Name cannot be empty."
                            return@Button
                        }
                        profileSaving = true
                        profileError = null
                        val user = auth.currentUser
                        val profileUpdates = UserProfileChangeRequest.Builder()
                            .setDisplayName(newDisplayName.trim())
                            .build()
                        user?.updateProfile(profileUpdates)?.addOnSuccessListener {
                            val uid = user.uid
                            val instId = SessionManager.getActiveInstitutionId(context)
                            val role = SessionManager.getRole(context) ?: "staff"
                            val email = SessionManager.getEmail(context) ?: ""
                            SessionManager.setSession(context, uid, newDisplayName.trim(), email, instId ?: "", role)
                            // also update Firestore user doc (best-effort, non-blocking)
                            FirebaseFirestore.getInstance().collection("users").document(uid)
                                .set(mapOf("displayName" to newDisplayName.trim()), SetOptions.merge())
                                .addOnFailureListener { e ->
                                    android.util.Log.w("SettingsScreen", "Firestore displayName update failed: ${e.message}")
                                }
                            profileSaving = false
                            showEditProfileDialog = false
                            Toast.makeText(context, "Profile updated!", Toast.LENGTH_SHORT).show()
                        }?.addOnFailureListener { e ->
                            profileError = e.message ?: "Failed to update profile"
                            profileSaving = false
                        }
                    },
                    enabled = !profileSaving
                ) { Text("Save") }
            },
            dismissButton = {
                TextButton(onClick = { showEditProfileDialog = false }) { Text("Cancel") }
            }
        )
    }

    // Change Password Dialog
    if (showChangePasswordDialog) {
        AlertDialog(
            onDismissRequest = { showChangePasswordDialog = false },
            title = { Text("Change Password") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = currentPassword,
                        onValueChange = { currentPassword = it },
                        label = { Text("Current Password") },
                        singleLine = true,
                        visualTransformation = PasswordVisualTransformation(),
                        modifier = Modifier.fillMaxWidth(),
                        enabled = !passwordSaving
                    )
                    OutlinedTextField(
                        value = newPassword,
                        onValueChange = { newPassword = it },
                        label = { Text("New Password") },
                        singleLine = true,
                        visualTransformation = PasswordVisualTransformation(),
                        modifier = Modifier.fillMaxWidth(),
                        enabled = !passwordSaving
                    )
                    OutlinedTextField(
                        value = confirmPassword,
                        onValueChange = { confirmPassword = it },
                        label = { Text("Confirm New Password") },
                        singleLine = true,
                        visualTransformation = PasswordVisualTransformation(),
                        modifier = Modifier.fillMaxWidth(),
                        enabled = !passwordSaving
                    )
                    passwordError?.let { Text(it, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall) }
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        when {
                            currentPassword.isBlank() -> { passwordError = "Enter your current password."; return@Button }
                            newPassword.length < 6 -> { passwordError = "New password must be at least 6 characters."; return@Button }
                            newPassword != confirmPassword -> { passwordError = "Passwords do not match."; return@Button }
                        }
                        passwordSaving = true
                        passwordError = null
                        val user = auth.currentUser ?: run {
                            passwordError = "Not signed in."
                            passwordSaving = false
                            return@Button
                        }
                        val email = user.email ?: run {
                            passwordError = "No email associated with this account."
                            passwordSaving = false
                            return@Button
                        }
                        val credential = EmailAuthProvider.getCredential(email, currentPassword)
                        user.reauthenticate(credential).addOnSuccessListener {
                            user.updatePassword(newPassword).addOnSuccessListener {
                                passwordSaving = false
                                currentPassword = ""
                                newPassword = ""
                                confirmPassword = ""
                                showChangePasswordDialog = false
                                Toast.makeText(context, "Password changed successfully!", Toast.LENGTH_SHORT).show()
                            }.addOnFailureListener { e ->
                                passwordError = e.message ?: "Failed to change password"
                                passwordSaving = false
                            }
                        }.addOnFailureListener { e ->
                            passwordError = "Re-authentication failed: ${e.message}"
                            passwordSaving = false
                        }
                    },
                    enabled = !passwordSaving
                ) { Text("Change") }
            },
            dismissButton = {
                TextButton(onClick = { showChangePasswordDialog = false }) { Text("Cancel") }
            }
        )
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(16.dp)
            .verticalScroll(rememberScrollState()),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        Text("Settings", style = MaterialTheme.typography.headlineSmall)

        Divider()

        // 👤 Profile Settings
        Text("Profile", style = MaterialTheme.typography.titleMedium)
        SettingsItem("Edit Profile Info") {
            newDisplayName = currentDisplayName
            profileError = null
            showEditProfileDialog = true
        }

        Spacer(Modifier.height(8.dp))

        // 🔒 Account Security
        Text("Account Security", style = MaterialTheme.typography.titleMedium)
        SettingsItem("Change Password") {
            currentPassword = ""
            newPassword = ""
            confirmPassword = ""
            passwordError = null
            showChangePasswordDialog = true
        }
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text("Enable Fingerprint Login", style = MaterialTheme.typography.bodyLarge)
            Switch(
                checked = fingerprintLogin,
                onCheckedChange = { fingerprintLogin = it }
            )
        }

        Spacer(Modifier.height(8.dp))

        // 🔔 Notifications
        Text("Notifications", style = MaterialTheme.typography.titleMedium)
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text("Enable Push Notifications", style = MaterialTheme.typography.bodyLarge)
            Switch(
                checked = pushNotifications,
                onCheckedChange = { pushNotifications = it }
            )
        }
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text("Birthday Reminders", style = MaterialTheme.typography.bodyLarge)
            Switch(
                checked = birthdayReminders,
                onCheckedChange = { birthdayReminders = it }
            )
        }

        Spacer(Modifier.height(8.dp))

        // 🎨 Preferences
        Text("Preferences", style = MaterialTheme.typography.titleMedium)
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text("Dark Mode", style = MaterialTheme.typography.bodyLarge)
            Switch(
                checked = darkMode,
                onCheckedChange = { darkMode = it }
            )
        }

        Spacer(Modifier.height(8.dp))

        // ℹ️ About & Support
        Text("About & Support", style = MaterialTheme.typography.titleMedium)
        SettingsItem("App Version 1.0.0") { }
        SettingsItem("Contact Support") {
            val intent = Intent(Intent.ACTION_SENDTO).apply {
                data = Uri.parse("mailto:support@daycare.local")
                putExtra(Intent.EXTRA_SUBJECT, "DayCare App Support Request")
            }
            if (intent.resolveActivity(context.packageManager) != null) {
                context.startActivity(intent)
            } else {
                Toast.makeText(context, "Email: support@daycare.local", Toast.LENGTH_LONG).show()
            }
        }

        Spacer(Modifier.height(8.dp))

        // 🚪 Logout
        SettingsItem("Logout") {
            FirebaseAuth.getInstance().signOut()
            SessionManager.clearSession(context)
            navController.navigate(Screen.Login.route) {
                popUpTo(0) { inclusive = true }
            }
        }
    }
}

@Composable
fun SettingsItem(title: String, onClick: () -> Unit) {
    TextButton(
        onClick = onClick,
        modifier = Modifier.fillMaxWidth()
    ) {
        Text(title, style = MaterialTheme.typography.bodyLarge)
    }
}

