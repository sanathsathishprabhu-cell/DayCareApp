package com.example.daycarecenterapp.screens.parent

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Person
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.navigation.NavHostController
import com.example.daycarecenterapp.data.local.SessionManager
import com.example.daycarecenterapp.navigation.Screen
import com.example.daycarecenterapp.repository.FirebaseRepository
import com.example.daycarecenterapp.screens.kids.models.Kid

@Composable
fun ParentDashboardScreen(navController: NavHostController) {
    val context = LocalContext.current
    val instId = SessionManager.getActiveInstitutionId(context) ?: "kidzeeyeyyadi"
    val parentUid = SessionManager.getUid(context) ?: ""
    val displayName = SessionManager.getDisplayName(context) ?: "Parent"

    var myKids by remember { mutableStateOf<List<Kid>>(emptyList()) }
    var messages by remember { mutableStateOf<List<Pair<String, String>>>(emptyList()) }
    var loading by remember { mutableStateOf(true) }

    LaunchedEffect(instId, parentUid) {
        loading = true
        FirebaseRepository.getKidsByParentUid(instId, parentUid) { kids ->
            myKids = kids
            loading = false
        }
        FirebaseRepository.getRecentMessagesForParent(instId) { msgs ->
            messages = msgs
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        // Header
        Text(
            text = "Welcome, $displayName",
            style = MaterialTheme.typography.headlineSmall,
            fontWeight = FontWeight.Bold
        )
        Text(
            text = "Parent Dashboard",
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )

        Divider()

        if (loading) {
            Box(modifier = Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
                CircularProgressIndicator()
            }
        } else if (myKids.isEmpty()) {
            // No kids linked yet
            Card(
                modifier = Modifier.fillMaxWidth(),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant)
            ) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Icon(
                        imageVector = Icons.Filled.Person,
                        contentDescription = null,
                        modifier = Modifier.size(48.dp),
                        tint = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Spacer(Modifier.height(8.dp))
                    Text(
                        "No child registered yet.",
                        style = MaterialTheme.typography.bodyLarge
                    )
                    Text(
                        "Please contact the daycare to link your account.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        } else {
            // My Children section
            Text("My Child(ren)", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
            myKids.forEach { kid ->
                KidStatusCard(kid = kid)
            }
        }

        Divider()

        // Recent Messages section
        Text("Recent Messages", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
        if (messages.isEmpty()) {
            Text(
                "No messages yet.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        } else {
            messages.forEach { (title, date) ->
                MessageItem(title = title, date = date)
            }
        }

        Spacer(Modifier.height(16.dp))

        // Settings button
        OutlinedButton(
            onClick = { navController.navigate(Screen.Settings.route) },
            modifier = Modifier.fillMaxWidth()
        ) {
            Text("Settings")
        }
    }
}

@Composable
private fun KidStatusCard(kid: Kid) {
    val today = remember {
        if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.O) {
            java.time.LocalDate.now().toString()
        } else {
            java.text.SimpleDateFormat("yyyy-MM-dd", java.util.Locale.getDefault()).format(java.util.Date())
        }
    }
    val attendanceToday = kid.lastMarkedDate == today

    val attendanceColor = when {
        attendanceToday && kid.isIn && !kid.isOut -> Color(0xFF4CAF50)  // Green - checked in
        attendanceToday && kid.isOut -> Color(0xFF9E9E9E)               // Grey - checked out
        attendanceToday && kid.isPresent -> Color(0xFF4CAF50)           // Green - present
        else -> Color(0xFFF44336)                                        // Red - absent
    }

    val attendanceLabel = when {
        attendanceToday && kid.isIn && !kid.isOut -> "Checked In ✓"
        attendanceToday && kid.isOut -> "Checked Out"
        attendanceToday && kid.isPresent -> "Present"
        else -> "Absent / Not Marked"
    }

    Card(
        modifier = Modifier.fillMaxWidth(),
        elevation = CardDefaults.cardElevation(defaultElevation = 2.dp)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(
                imageVector = Icons.Filled.CheckCircle,
                contentDescription = null,
                tint = attendanceColor,
                modifier = Modifier.size(40.dp)
            )
            Spacer(Modifier.width(16.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = kid.name,
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold
                )
                Text(
                    text = "Category: ${kid.category}",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                if (kid.birthday.isNotBlank()) {
                    Text(
                        text = "Birthday: ${kid.birthday}",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
            Spacer(Modifier.width(8.dp))
            Surface(
                color = attendanceColor.copy(alpha = 0.15f),
                shape = MaterialTheme.shapes.small
            ) {
                Text(
                    text = attendanceLabel,
                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                    style = MaterialTheme.typography.labelSmall,
                    color = attendanceColor,
                    fontWeight = FontWeight.SemiBold
                )
            }
        }
    }
}

@Composable
private fun MessageItem(title: String, date: String) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant)
    ) {
        Column(modifier = Modifier.padding(12.dp)) {
            Text(title, style = MaterialTheme.typography.bodyMedium)
            if (date.isNotBlank()) {
                Text(
                    date,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }
}
