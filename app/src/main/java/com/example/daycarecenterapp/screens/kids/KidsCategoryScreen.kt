package com.example.daycarecenterapp.screens.kids

import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.NavBackStackEntry
import androidx.navigation.NavHostController
import com.example.daycarecenterapp.navigation.Screen
import com.example.daycarecenterapp.screens.kids.components.KidListItem
import com.example.daycarecenterapp.screens.kids.components.SearchBar
import com.example.daycarecenterapp.screens.kids.models.Kid
import com.example.daycarecenterapp.screens.kids.models.KidCategory
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp
import androidx.compose.ui.platform.LocalContext
import com.example.daycarecenterapp.data.local.SessionManager

@Composable
fun KidsCategoryScreen(
    navController: NavHostController,
    backStackEntry: NavBackStackEntry,
    viewModel: KidsViewModel
){
    val context = LocalContext.current
    val instId = SessionManager.getActiveInstitutionId(context)

    // if no institution selected, show friendly UI
    if (instId.isNullOrBlank()) {
        Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Text("No institution selected. Please sign in or select an institution.", style = MaterialTheme.typography.bodyLarge)
                Spacer(modifier = Modifier.height(12.dp))
                Button(onClick = { navController.navigate(Screen.Login.route) }) {
                    Text("Go to Login")
                }
            }
        }
        return
    }



    val categoryName = backStackEntry.arguments?.getString("category") ?: KidCategory.DAYCARE.name
    val category = try { KidCategory.valueOf(categoryName) } catch (e: Exception) { KidCategory.DAYCARE }

    var searchQuery by remember { mutableStateOf("") }

    // Collect kids + stats (these flows will be driven by startListening)
    // Collect kids for this category
    val kids by viewModel.kidsByCategory(category).collectAsState(initial = emptyList())

    // Derive stats locally (ViewModel-safe)
    val presentCount = remember(kids) {
        kids.count { it.isPresent }
    }

    val absentCount = remember(kids) {
        kids.count { !it.isPresent }
    }


    // Apply search filtering
    val filteredKids: List<Kid> = remember(searchQuery, kids) {
        if (searchQuery.isBlank()) kids
        else kids.filter { it.name.contains(searchQuery, ignoreCase = true) }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(16.dp)
    ) {
        // Title
        Text(
            text = "${category.displayName} Kids",
            style = MaterialTheme.typography.headlineMedium,
            modifier = Modifier.padding(bottom = 16.dp)
        )

        // Present / Absent cards side by side
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(bottom = 16.dp),
            horizontalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            StatCard(
                label = "Present",
                count = presentCount,
                color = Color(0xFF4CAF50),
                modifier = Modifier.weight(1f)
            )
            StatCard(
                label = "Absent",
                count = absentCount,
                color = Color(0xFFF44336),
                modifier = Modifier.weight(1f)
            )
        }

        // Search bar
        SearchBar(
            query = searchQuery,
            onQueryChange = { searchQuery = it },
            placeholder = "Search ${category.displayName} kids…",
            modifier = Modifier.fillMaxWidth()
        )

        Spacer(modifier = Modifier.height(12.dp))

        // LABEL + Category pills row
        Text(
            text = "Switch category",
            style = MaterialTheme.typography.bodyMedium.copy(
                fontWeight = FontWeight.SemiBold,
                fontSize = 14.sp
            ),
            modifier = Modifier.padding(bottom = 8.dp)
        )

        val otherCategories = remember(category) {
            KidCategory.values().filter { it != category }
        }

        val scrollState = rememberScrollState()
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(scrollState),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Spacer(modifier = Modifier.width(4.dp))
            otherCategories.forEach { cat ->
                OutlinedButton(
                    onClick = {
                        // navigate to the selected category screen
                        navController.navigate("kids_category/${cat.name}") {
                            launchSingleTop = true
                            restoreState = true
                        }
                    },
                    shape = RoundedCornerShape(50),
                    modifier = Modifier
                        .height(40.dp)
                ) {
                    Text(text = cat.displayName, color = MaterialTheme.colorScheme.onSurface)
                }
            }
            Spacer(modifier = Modifier.width(4.dp))
        }

        Spacer(modifier = Modifier.height(16.dp))

        // Kids list
        LazyColumn(
            verticalArrangement = Arrangement.spacedBy(8.dp),
            modifier = Modifier.fillMaxSize()
        ) {
            items(items = filteredKids, key = { it.id }) { kid ->
                KidListItem(
                    kid = kid,
                    onInChanged = { kidId, isIn ->
                        // pass instId into viewmodel toggle method
                        viewModel.toggleAttendanceIn(instId, kidId, isIn)
                    },
                    onOutChanged = { kidId, isOut ->
                        viewModel.toggleAttendanceOut(instId, kidId, isOut)
                    },
                    onClick = { kidId ->
                        // Navigate to the kid detail screen
                        navController.navigate("kid_detail/$kidId") {
                            launchSingleTop = true
                        }
                    }
                )
            }

        }
    }
}

@Composable
fun StatCard(label: String, count: Int, color: Color, modifier: Modifier = Modifier) {
    Card(
        colors = CardDefaults.cardColors(containerColor = color.copy(alpha = 0.08f)),
        modifier = modifier
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Text(text = label, style = MaterialTheme.typography.bodyMedium, color = color)
            Text(text = count.toString(), style = MaterialTheme.typography.headlineMedium, color = color)
        }
    }
}
