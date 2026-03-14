package com.example.daycarecenterapp.screens.dashboard

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.navigation.NavHostController
import com.example.daycarecenterapp.screens.kids.KidsViewModel
import com.example.daycarecenterapp.screens.kids.models.Kid
import com.example.daycarecenterapp.viewmodels.AuthViewModel
import com.example.daycarecenterapp.viewmodels.UserRole
import java.text.SimpleDateFormat
import java.util.*

@Composable
fun DashboardScreen(
    navController: NavHostController,
    viewModel: KidsViewModel,
    authViewModel: AuthViewModel
) {
    val totalKids by viewModel.totalKids.collectAsState(initial = 0)
    val present by viewModel.presentCount.collectAsState(initial = 0)
    val absent by viewModel.absentCount.collectAsState(initial = 0)
    val kids by viewModel.kids.collectAsState(initial = emptyList())

    val role by authViewModel.role.collectAsState(initial = null)

    val todayText = remember {
        SimpleDateFormat("EEEE, MMM d", Locale.getDefault()).format(Date())
    }

    val upcomingBirthdays = remember(kids) {
        getUpcomingBirthdays(kids)
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(Color(0xFF101010))
            .padding(16.dp)
    ) {

        /* ---------- Header ---------- */

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column {
                Text(
                    text = "DayCare Dashboard",
                    fontSize = 22.sp,
                    fontWeight = FontWeight.Bold,
                    color = Color.White
                )
                Text(
                    text = todayText,
                    color = Color.Gray,
                    fontSize = 14.sp
                )
            }

            role?.let { RoleBadge(it) }
        }

        Spacer(modifier = Modifier.height(16.dp))

        /* ---------- Stats ---------- */

        val stats = listOf(
            Triple("👶 Total Kids", totalKids.toString(), Color(0xFF3F51B5)),
            Triple("✅ Present", present.toString(), Color(0xFF4CAF50)),
            Triple("❌ Absent", absent.toString(), Color(0xFFF44336))
        )

        LazyRow(
            horizontalArrangement = Arrangement.spacedBy(16.dp),
            modifier = Modifier.padding(bottom = 24.dp)
        ) {
            items(stats) { item: Triple<String, String, Color> ->
                val (title, value, color) = item
                StatCard(title, value, color)
            }
        }

        /* ---------- Birthdays ---------- */

        Text(
            text = "🎂 Upcoming Birthdays",
            fontWeight = FontWeight.SemiBold,
            fontSize = 18.sp,
            color = Color.White,
            modifier = Modifier.padding(bottom = 12.dp)
        )

        if (upcomingBirthdays.isEmpty()) {
            Text("No birthdays in the next 7 days", color = Color.Gray)
        } else {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                upcomingBirthdays.forEach { kid ->
                    BirthdayCard(
                        name = kid.name,
                        date = kid.birthday ?: "N/A"
                    )
                }
            }
        }
    }
}

/* ---------- Helpers ---------- */

private fun getUpcomingBirthdays(kids: List<Kid>): List<Kid> {
    val sdf = SimpleDateFormat("yyyy-MM-dd", Locale.getDefault())
    val today = Calendar.getInstance()

    return kids.filter { kid ->
        val raw = kid.birthday ?: return@filter false
        val date = try { sdf.parse(raw) } catch (_: Exception) { null } ?: return@filter false

        val cal = Calendar.getInstance().apply {
            time = date
            set(Calendar.YEAR, today.get(Calendar.YEAR))
        }

        val diff =
            ((cal.timeInMillis - today.timeInMillis) / (1000 * 60 * 60 * 24)).toInt()

        diff in 0..7
    }
}

/* ---------- UI Components ---------- */

@Composable
fun RoleBadge(role: UserRole) {
    val (text, color) = when (role) {
        is UserRole.Admin -> "ADMIN" to Color(0xFFB388FF)
        is UserRole.Staff -> "STAFF" to Color(0xFF4CAF50)
    }

    Box(
        modifier = Modifier
            .background(color, RoundedCornerShape(16.dp))
            .padding(horizontal = 12.dp, vertical = 6.dp)
    ) {
        Text(text, color = Color.White, fontSize = 12.sp, fontWeight = FontWeight.Bold)
    }
}

@Composable
fun StatCard(title: String, value: String, bgColor: Color) {
    Card(
        modifier = Modifier
            .width(180.dp)
            .height(100.dp),
        colors = CardDefaults.cardColors(containerColor = bgColor),
        shape = RoundedCornerShape(16.dp),
        elevation = CardDefaults.cardElevation(6.dp)
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.SpaceBetween
        ) {
            Text(title, color = Color.White, fontSize = 14.sp)
            Text(value, color = Color.White, fontSize = 28.sp, fontWeight = FontWeight.Bold)
        }
    }
}

@Composable
fun BirthdayCard(name: String, date: String) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(containerColor = Color(0xFF2A2A2A)),
        shape = RoundedCornerShape(12.dp)
    ) {
        Row(
            modifier = Modifier.padding(16.dp),
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text(name, color = Color.White, fontSize = 16.sp)
            Text(date, color = Color.Gray, fontSize = 14.sp)
        }
    }
}
