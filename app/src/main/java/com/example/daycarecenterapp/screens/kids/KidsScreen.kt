package com.example.daycarecenterapp.screens.kids

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.navigation.NavHostController
import com.example.daycarecenterapp.data.local.SessionManager
import com.example.daycarecenterapp.screens.kids.components.CategoryChips
import com.example.daycarecenterapp.screens.kids.components.KidListItem
import com.example.daycarecenterapp.screens.kids.components.SearchBar
import com.example.daycarecenterapp.screens.kids.models.KidCategory
import androidx.compose.ui.Alignment


@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun KidsScreen(
    navController: NavHostController,
    viewModel: KidsViewModel
) {
    val context = LocalContext.current
    val instId = SessionManager.getActiveInstitutionId(context)

    var searchQuery by remember { mutableStateOf("") }
    var selectedCategory by remember { mutableStateOf<KidCategory?>(null) }
    var attendanceFilter by remember { mutableStateOf("All") }

    // 🔥 Collect ONLY — no listeners here
    val kids by viewModel.kids.collectAsState()
    val presentCount by viewModel.presentCount.collectAsState()
    val absentCount by viewModel.absentCount.collectAsState()

    // Guard
    if (instId.isNullOrBlank()) {
        Box(
            modifier = Modifier.fillMaxSize(),
            contentAlignment = Alignment.Center
        ) {
            Text("No institution selected")
        }
        return
    }

    LaunchedEffect(instId) {
        viewModel.startListening(instId)
    }


    val filteredKids = remember(
        kids,
        searchQuery,
        selectedCategory,
        attendanceFilter
    ) {
        kids.filter { kid ->
            val matchesQuery =
                searchQuery.isBlank() || kid.name.contains(searchQuery, true)

            val matchesCategory =
                selectedCategory?.let { kid.category == it.name } ?: true

            val matchesAttendance =
                when (attendanceFilter) {
                    "Present" -> kid.isPresent
                    "Absent" -> !kid.isPresent
                    else -> true
                }

            matchesQuery && matchesCategory && matchesAttendance
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(16.dp)
    ) {

        // Header
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text("Kids", style = MaterialTheme.typography.headlineMedium)
            Column(horizontalAlignment = Alignment.End) {
                Text("Present: $presentCount")
                Text("Absent: $absentCount")
            }
        }

        Spacer(Modifier.height(12.dp))

        SearchBar(
            query = searchQuery,
            onQueryChange = { searchQuery = it },
            placeholder = "Search kids...",
            modifier = Modifier.fillMaxWidth()
        )

        Spacer(Modifier.height(12.dp))

        CategoryChips(
            selectedCategory = selectedCategory,
            onCategorySelected = { cat ->
                selectedCategory = cat
                navController.navigate("kids_category/${cat.name}")
            }
        )

        Spacer(Modifier.height(12.dp))

        SingleChoiceSegmentedButtonRow {
            listOf("All", "Present", "Absent").forEachIndexed { index, option ->
                SegmentedButton(
                    selected = attendanceFilter == option,
                    onClick = { attendanceFilter = option },
                    shape = SegmentedButtonDefaults.itemShape(index, 3)
                ) {
                    Text(
                        when (option) {
                            "Present" -> "Present ($presentCount)"
                            "Absent" -> "Absent ($absentCount)"
                            else -> "All"
                        }
                    )
                }
            }
        }

        Spacer(Modifier.height(12.dp))

        LazyColumn(
            verticalArrangement = Arrangement.spacedBy(8.dp),
            modifier = Modifier.weight(1f)
        ) {
            items(filteredKids, key = { it.id }) { kid ->
                KidListItem(
                    kid = kid,
                    onInChanged = { kidId, isIn ->
                        viewModel.toggleAttendanceIn(instId, kidId, isIn)
                    },
                    onOutChanged = { kidId, isOut ->
                        viewModel.toggleAttendanceOut(instId, kidId, isOut)
                    },
                    onClick = { kidId ->
                        navController.navigate("kid_detail/$kidId")
                    }
                )
            }
        }

        Spacer(Modifier.height(8.dp))

        Button(
            onClick = { viewModel.refreshKids(instId) },
            modifier = Modifier.fillMaxWidth()
        ) {
            Text("Refresh")
        }
    }
}
