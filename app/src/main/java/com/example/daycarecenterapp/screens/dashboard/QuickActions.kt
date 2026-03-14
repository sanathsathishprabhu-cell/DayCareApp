package com.example.daycarecenterapp.screens.dashboard

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.height
import androidx.compose.material3.Button
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.navigation.NavController
import com.example.daycarecenterapp.navigation.Screen

@Composable
fun QuickActions(navController: NavController) {
    Column {
        Button(onClick = { navController.navigate(Screen.Kids.route) }) {
            Text("View Kids")
        }
        Spacer(modifier = Modifier.height(8.dp))
        Button(onClick = { navController.navigate(Screen.AddKid.route) }) {
            Text("Add New Kid")
        }
    }
}
