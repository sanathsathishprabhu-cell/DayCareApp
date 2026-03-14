package com.example.daycarecenterapp.navigation

import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.NavHostController
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import com.example.daycarecenterapp.data.local.SessionManager
import com.example.daycarecenterapp.screens.SettingsScreen
import com.example.daycarecenterapp.screens.addkid.AddKidScreen
import com.example.daycarecenterapp.screens.dashboard.DashboardScreen
import com.example.daycarecenterapp.screens.kids.KidDetailScreen
import com.example.daycarecenterapp.screens.kids.KidsCategoryScreen
import com.example.daycarecenterapp.screens.kids.KidsScreen
import com.example.daycarecenterapp.screens.kids.KidsViewModel
import com.example.daycarecenterapp.ui.theme.admin.dashboard.AdminDashboardScreen
import com.example.daycarecenterapp.ui.theme.admin.InviteStaffScreen
import com.example.daycarecenterapp.ui.theme.admin.MessageBulkScreen
import com.example.daycarecenterapp.ui.admin.reports.ReportsScreen
import com.example.daycarecenterapp.ui.theme.admin.settings.AdminSettingsScreen
import com.example.daycarecenterapp.ui.theme.auth.LoginScreen
import com.example.daycarecenterapp.viewmodels.AuthViewModel
import com.example.daycarecenterapp.screens.parent.ParentDashboardScreen

sealed class Screen(val route: String) {
    object Login : Screen("login")
    object Dashboard : Screen("dashboard")
    object AdminDashboard : Screen("admin_dashboard")
    object ParentDashboard : Screen("parent_dashboard")
    object Kids : Screen("kids")
    object AddKid : Screen("addkid")
    object Settings : Screen("settings")
    object MessageBulk : Screen("message_bulk")
    object InviteStaff : Screen("invite_staff")
    object Reports : Screen("reports")
    object AdminSettings : Screen("admin_settings")
}

@Composable
fun AppNavigation(
    navController: NavHostController,
    modifier: Modifier = Modifier,
    authViewModel: AuthViewModel
) {
    val context = LocalContext.current
    val kidsViewModel: KidsViewModel = viewModel()

    val startDestination = remember {
        val role = SessionManager.getRole(context)
        when {
            !SessionManager.isSignedIn(context) -> Screen.Login.route
            role == "admin" -> Screen.AdminDashboard.route
            role == "parent" -> Screen.ParentDashboard.route
            else -> Screen.Dashboard.route
        }
    }

    // Keep KidsViewModel aware of active institution (SessionManager used by code)
    LaunchedEffect(Unit) {
        val inst =
            SessionManager.getActiveInstitutionId(context)
                ?: KidsViewModel.DEFAULT_INST_ID

        kidsViewModel.setInstitution(inst)
    }

    val sessionRole = SessionManager.getRole(context)

    NavHost(navController = navController, startDestination = startDestination, modifier = modifier) {
        composable(Screen.Login.route) {
            LoginScreen(navController = navController)
        }

        composable(Screen.AdminDashboard.route) {
            if (sessionRole == "admin") {
                AdminDashboardScreen(navController = navController, vm = viewModel())
            } else {
                LaunchedEffect(Unit) { navController.navigate(Screen.Dashboard.route) }
            }
        }

        composable(Screen.ParentDashboard.route) {
            if (sessionRole == "parent") {
                ParentDashboardScreen(navController = navController)
            } else {
                LaunchedEffect(Unit) { navController.navigate(Screen.Dashboard.route) }
            }
        }

        composable(Screen.Dashboard.route) {
            DashboardScreen(navController = navController, viewModel = kidsViewModel, authViewModel = authViewModel)
        }

        composable(Screen.Kids.route) {
            KidsScreen(
                navController = navController,
                viewModel = kidsViewModel
            )
        }

        composable(Screen.AddKid.route) {
            val instId = SessionManager.getActiveInstitutionId(context)
            if (instId.isNullOrBlank()) {
                Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Text("No active institution. Please sign in.", style = MaterialTheme.typography.bodyLarge)
                        Spacer(modifier = Modifier.height(12.dp))
                        Button(onClick = { navController.navigate(Screen.Login.route) }) { Text("Go to Login") }
                    }
                }
            } else {
                AddKidScreen(navController = navController, viewModel = kidsViewModel)
            }
        }

        composable(Screen.Settings.route) {
            if (sessionRole == "admin") AdminSettingsScreen() else SettingsScreen(navController = navController)
        }

        composable(Screen.MessageBulk.route) {
            if (sessionRole == "admin") MessageBulkScreen(navController = navController)
            else Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) { Text("Permission denied — admin only") }
        }

        composable(Screen.InviteStaff.route) {
            if (sessionRole == "admin") InviteStaffScreen(navController = navController)
            else Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) { Text("Permission denied — admin only") }
        }

        composable(Screen.Reports.route) {
            if (sessionRole == "admin") ReportsScreen()
            else Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) { Text("Permission denied — admin only") }
        }

        composable(Screen.AdminSettings.route) {
            if (sessionRole == "admin") AdminSettingsScreen()
            else Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) { Text("Permission denied — admin only") }
        }

        composable("kid_detail/{kidId}") { backStackEntry ->
            KidDetailScreen(navController = navController, backStackEntry = backStackEntry, viewModel = kidsViewModel)
        }

        composable("kids_category/{category}") { backStackEntry ->
            KidsCategoryScreen(
                navController = navController,
                backStackEntry = backStackEntry,
                viewModel = kidsViewModel
            )
        }

    }
}
