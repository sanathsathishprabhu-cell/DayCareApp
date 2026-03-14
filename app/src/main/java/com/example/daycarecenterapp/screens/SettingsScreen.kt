package com.example.daycarecenterapp.screens

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.navigation.NavHostController
import com.example.daycarecenterapp.navigation.Screen

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SettingsScreen(navController: NavHostController) {
    var pushNotifications by remember { mutableStateOf(true) }
    var birthdayReminders by remember { mutableStateOf(true) }
    var darkMode by remember { mutableStateOf(false) }
    var fingerprintLogin by remember { mutableStateOf(false) }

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
        SettingsItem("Edit Profile Info") { /* TODO */ }

        Spacer(Modifier.height(8.dp))

        // 🔒 Account Security
        Text("Account Security", style = MaterialTheme.typography.titleMedium)
        SettingsItem("Change Password") { /* TODO */ }
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween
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
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text("Enable Push Notifications", style = MaterialTheme.typography.bodyLarge)
            Switch(
                checked = pushNotifications,
                onCheckedChange = { pushNotifications = it }
            )
        }
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween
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
            horizontalArrangement = Arrangement.SpaceBetween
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
        SettingsItem("Contact Support") { /* TODO */ }

        Spacer(Modifier.height(8.dp))

        // 🚪 Logout
        SettingsItem("Logout") {
            // ✅ Clear backstack and go to Login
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
