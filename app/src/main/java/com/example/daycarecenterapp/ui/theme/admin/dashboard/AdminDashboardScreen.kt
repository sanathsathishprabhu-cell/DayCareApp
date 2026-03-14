package com.example.daycarecenterapp.ui.theme.admin.dashboard

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import androidx.navigation.NavController
import com.example.daycarecenterapp.viewmodels.AdminDashboardViewModel
import com.example.daycarecenterapp.data.local.SessionManager
import androidx.compose.ui.platform.LocalContext
import com.example.daycarecenterapp.navigation.Screen 

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AdminDashboardScreen(
    navController: NavController,
    vm: AdminDashboardViewModel
) {
    val state by vm.uiState.collectAsState()
    val context = LocalContext.current
    val instId = SessionManager.getActiveInstitutionId(context)

    LaunchedEffect(instId) {
        instId?.let { vm.loadCounts(it) }
    }

    Scaffold(
        topBar = {
            TopAppBar(title = { Text("Admin Dashboard") })
        },
        floatingActionButton = {
            FloatingActionButton(
                onClick = { navController.navigate(Screen.AddKid.route) }
            ) {
                Text("+")
            }
        }
    ) { padding ->
        Column(
            modifier = Modifier
                .padding(padding)
                .fillMaxSize()
                .padding(16.dp)
        ) {

            /** ---------- STAT CARDS (2 x 2 GRID) ---------- */
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    StatCard(
                        title = "Total Kids",
                        value = state.totalKids.toString(),
                        bgColor = Color(0xFF1976D2), // Blue
                        modifier = Modifier.weight(1f)
                    )

                    StatCard(
                        title = "Present",
                        value = state.kidsPresent.toString(),
                        bgColor = Color(0xFF2E7D32), // Green
                        modifier = Modifier.weight(1f)
                    )
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    StatCard(
                        title = "Absent",
                        value = state.kidsAbsent.toString(),
                        bgColor = Color(0xFFC62828), // Red
                        modifier = Modifier.weight(1f)
                    )

                    StatCard(
                        title = "Staff",
                        value = state.totalStaff.toString(),
                        bgColor = Color(0xFF6A1B9A), // Purple
                        modifier = Modifier.weight(1f)
                    )
                }
            }

            Spacer(Modifier.height(24.dp))

            /** ---------- UPCOMING BIRTHDAYS ---------- */
            Text(
                text = "Upcoming Birthdays",
                style = MaterialTheme.typography.titleMedium
            )
            Spacer(Modifier.height(8.dp))

            if (state.upcomingBirthdays.isEmpty()) {
                Text(
                    text = "No upcoming birthdays",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            } else {
                LazyColumn(
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    items(state.upcomingBirthdays) { item ->
                        Card(
                            modifier = Modifier.fillMaxWidth(),
                            elevation = CardDefaults.cardElevation(defaultElevation = 2.dp)
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(12.dp),
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Column {
                                    Text(
                                        text = item.name,
                                        style = MaterialTheme.typography.bodyLarge
                                    )
                                    Text(
                                        text = item.birthday,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                                Text(
                                    text = item.className ?: "",
                                    style = MaterialTheme.typography.bodySmall
                                )
                            }
                        }
                    }
                }
            }

            Spacer(Modifier.height(24.dp))

            /** ---------- ADMIN ACTION BUTTONS ---------- */
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Button(
                    modifier = Modifier.weight(1f),
                    onClick = { navController.navigate(Screen.AdminSettings.route) }
                ) { Text("Settings") }

                Button(
                    modifier = Modifier.weight(1f),
                    onClick = { navController.navigate(Screen.Reports.route) }
                ) { Text("Reports") }

                Button(
                    modifier = Modifier.weight(1f),
                    onClick = { navController.navigate(Screen.MessageBulk.route) }
                ) { Text("Messages") }
            }
        }
    }
}

@Composable
fun StatCard(
    title: String,
    value: String,
    bgColor: Color,
    modifier: Modifier = Modifier
) {
    Card(
        modifier = modifier.height(110.dp),
        elevation = CardDefaults.cardElevation(defaultElevation = 4.dp),
        colors = CardDefaults.cardColors(containerColor = bgColor)
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(16.dp),
            verticalArrangement = Arrangement.SpaceBetween
        ) {
            Text(
                text = title,
                style = MaterialTheme.typography.bodyMedium,
                color = Color.White.copy(alpha = 0.9f)
            )
            Text(
                text = value,
                style = MaterialTheme.typography.headlineLarge,
                color = Color.White
            )
        }
    }
}
