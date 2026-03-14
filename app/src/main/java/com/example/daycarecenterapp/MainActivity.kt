package com.example.daycarecenterapp

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.viewModels
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Menu
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import com.example.daycarecenterapp.navigation.AppNavigation
import com.example.daycarecenterapp.navigation.Screen
import com.example.daycarecenterapp.ui.theme.DayCareCenterAppTheme
import com.example.daycarecenterapp.viewmodels.AuthViewModel
import com.example.daycarecenterapp.data.local.SessionManager
import com.example.daycarecenterapp.repository.FirebaseRepository
import kotlinx.coroutines.launch

class MainActivity : ComponentActivity() {
    private val authViewModel: AuthViewModel by viewModels()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        SessionManager.init(this) // 🔥 REQUIRED — FIXES EVERYTHING

        setContent {
            DayCareCenterAppTheme {
                MainScreen(authViewModel = authViewModel)
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun MainScreen(authViewModel: AuthViewModel) {
    val navController = rememberNavController()
    val navBackStackEntry by navController.currentBackStackEntryAsState()
    val currentRoute = navBackStackEntry?.destination?.route
    val drawerState = rememberDrawerState(initialValue = DrawerValue.Closed)
    val scope = rememberCoroutineScope()

    val context = LocalContext.current
    // hasSession = signed in && activeInstitutionId is non-blank
    val hasSession = SessionManager.isSignedIn(context) && !SessionManager.getActiveInstitutionId(context).isNullOrBlank()
    val sessionRole = SessionManager.getRole(context) // "admin" | "staff" | "parent"

    // Drawer items differ by role: admin gets AdminSettings & Reports, others get shared Settings
    val adminItems = listOf(
        "Dashboard" to Screen.AdminDashboard.route,
        "Kids" to Screen.Kids.route,
        "Add Kid" to Screen.AddKid.route,
        "Messages" to Screen.MessageBulk.route,
        "Invite Staff" to Screen.InviteStaff.route,
        "Reports" to Screen.Reports.route,
        "Settings" to Screen.AdminSettings.route
    )

    val staffItems = listOf(
        "Dashboard" to Screen.Dashboard.route,
        "Kids" to Screen.Kids.route,
        "Messages" to Screen.MessageBulk.route,
        "Settings" to Screen.Settings.route
    )

    val parentItems = listOf(
        "My Dashboard" to Screen.ParentDashboard.route,
        "Settings" to Screen.Settings.route
    )

    val drawerItems = when (sessionRole) {
        "admin" -> adminItems
        "parent" -> parentItems
        else -> staffItems
    }
    val DEFAULT_INST_NAME = "kidzeeyeyyadi"
    val user = com.google.firebase.auth.FirebaseAuth.getInstance().currentUser
    if (user != null) {
        if (SessionManager.getActiveInstitutionId(context).isNullOrBlank()) {
            FirebaseRepository.getOrCreateInstitutionByName(DEFAULT_INST_NAME, user.uid, user.email) { ok, instId ->
                if (ok && instId != null) {
                    SessionManager.setSession(context, user.uid, user.displayName, user.email, instId, SessionManager.getRole(context) ?: "admin")
                }
            }
        }
    }

    ModalNavigationDrawer(
        drawerState = drawerState,
        drawerContent = {
            // Only render real drawer content when there is a valid session.
            if (hasSession) {
                ModalDrawerSheet {
                    Text(
                        text = "DayCare Center",
                        style = MaterialTheme.typography.titleLarge,
                        modifier = Modifier.padding(16.dp)
                    )
                    Divider()
                    drawerItems.forEach { (label, route) ->
                        TextButton(onClick = {
                            navController.navigate(route) {
                                launchSingleTop = true
                                // avoid building up duplicate backstack entries
                                popUpTo(navController.graph.startDestinationId)
                            }
                            scope.launch { drawerState.close() }
                        }) {
                            Text(label)
                        }
                    }
                    Spacer(modifier = Modifier.weight(1f))
                    TextButton(onClick = {
                        scope.launch {
                            // sign out + clear session + navigate to login
                            com.google.firebase.auth.FirebaseAuth.getInstance().signOut()
                            SessionManager.clearSession(context)
                            // navigate to login and clear backstack
                            navController.navigate(Screen.Login.route) {
                                popUpTo(navController.graph.startDestinationId) { inclusive = true }
                                launchSingleTop = true
                            }
                            drawerState.close()
                        }
                    }) {
                        Text("Sign out")
                    }
                }
            } else {
                // Empty drawer sheet when no session — keeps UI stable but not interactive.
                ModalDrawerSheet {
                    Spacer(modifier = Modifier.weight(1f))
                }
            }
        }
    ) {
        Scaffold(
            topBar = {
                // Show top bar only when user has a valid session (signed in + active institution).
                if (hasSession) {
                    CenterAlignedTopAppBar(
                        title = {
                            TextButton(onClick = {
                                // navigate to the appropriate dashboard based on role
                                val target = if (sessionRole == "admin") Screen.AdminDashboard.route else Screen.Dashboard.route
                                navController.navigate(target) {
                                    launchSingleTop = true
                                    popUpTo(target) { inclusive = true }
                                }
                            }) {
                                Text("DayCare App", style = MaterialTheme.typography.titleLarge)
                            }
                        },
                        navigationIcon = {
                            IconButton(onClick = {
                                scope.launch { drawerState.open() }
                            }) {
                                Icon(Icons.Filled.Menu, contentDescription = "Menu")
                            }
                        }
                    )
                }
            }
        ) { innerPadding ->
            AppNavigation(
                navController = navController,
                modifier = Modifier.padding(innerPadding),
                authViewModel = authViewModel
            )
        }
    }
}
