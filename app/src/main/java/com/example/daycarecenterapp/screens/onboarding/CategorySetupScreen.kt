package com.example.daycarecenterapp.screens.onboarding

import android.widget.Toast
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.navigation.NavBackStackEntry
import androidx.navigation.NavHostController
import com.example.daycarecenterapp.repository.InstitutionRepository
import kotlinx.coroutines.launch
import androidx.compose.ui.platform.LocalContext
import androidx.compose.runtime.rememberCoroutineScope

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CategorySetupScreen(navController: NavHostController, backStackEntry: NavBackStackEntry) {
    val instId = backStackEntry.arguments?.getString("instId") ?: return
    var newCategory by remember { mutableStateOf("") }
    var categories by remember { mutableStateOf<List<Map<String, Any?>>>(emptyList()) }
    var loading by remember { mutableStateOf(false) }
    val context = LocalContext.current            // <-- read once here
    val scope = rememberCoroutineScope()

    LaunchedEffect(instId) {
        scope.launch {
            val res = InstitutionRepository.getCategories(instId)
            if (res.isSuccess) categories = res.getOrNull() ?: emptyList()
        }
    }

    Column(modifier = Modifier.fillMaxSize().padding(16.dp)) {
        Text("Set up categories", style = MaterialTheme.typography.headlineSmall)
        Spacer(Modifier.height(12.dp))

        OutlinedTextField(value = newCategory, onValueChange = { newCategory = it }, label = { Text("New category") }, modifier = Modifier.fillMaxWidth())
        Spacer(Modifier.height(8.dp))
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Button(onClick = {
                if (newCategory.isBlank()) return@Button
                loading = true
                scope.launch {
                    val added = InstitutionRepository.addCategory(instId, newCategory.trim())
                    loading = false
                    if (added.isSuccess) {
                        newCategory = ""
                        // refresh
                        val r = InstitutionRepository.getCategories(instId)
                        if (r.isSuccess) categories = r.getOrNull() ?: emptyList()
                        Toast.makeText(context, "Category added", Toast.LENGTH_SHORT).show()
                    } else {
                        Toast.makeText(context, "Failed: ${added.exceptionOrNull()?.message}", Toast.LENGTH_LONG).show()
                    }
                }
            }, enabled = !loading) {
                Text("Add")
            }
            Button(onClick = {
                // done -> go to dashboard
                navController.navigate("dashboard") {
                    popUpTo("login") { inclusive = true }
                }
            }) {
                Text("Done")
            }
        }

        Spacer(Modifier.height(16.dp))

        LazyColumn(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            items(categories) { c ->
                Text(c["name"]?.toString() ?: "(unknown)")
            }
        }
    }
}
