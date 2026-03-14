package com.example.daycarecenterapp.ui.theme.auth

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import androidx.navigation.NavController
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.daycarecenterapp.repository.AuthRepository
import com.example.daycarecenterapp.viewmodels.LoginViewModel
import com.example.daycarecenterapp.navigation.Screen
import com.example.daycarecenterapp.viewmodels.LoginViewModelFactory
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.FirebaseFirestore
import kotlinx.coroutines.launch
import com.example.daycarecenterapp.data.local.SessionManager

@Composable
fun LoginScreen(
    navController: NavController
) {
    val context = LocalContext.current
    val authRepository = AuthRepository(FirebaseAuth.getInstance(), FirebaseFirestore.getInstance())
    val factory = LoginViewModelFactory(authRepository, context.applicationContext)
    val loginViewModel: LoginViewModel = viewModel(factory = factory)

    val uiState by loginViewModel.uiState.collectAsState()
    val scope = rememberCoroutineScope()

    // track previous loading state so we can detect transition loading->not-loading
    var prevLoading by remember { mutableStateOf(false) }

    // Navigate automatically when sign-in finished with no error
    LaunchedEffect(uiState) {
        // detect transition from loading -> not loading and no error
        if (prevLoading && !uiState.loading && uiState.errorMessage.isNullOrBlank()) {
            // read role from session to decide route
            val role = SessionManager.getRole(context)
            when (role) {
                "admin" -> navController.navigate(Screen.AdminDashboard.route) {
                    popUpTo(Screen.Login.route) { inclusive = true }
                }
                "parent" -> navController.navigate(Screen.ParentDashboard.route) {
                    popUpTo(Screen.Login.route) { inclusive = true }
                }
                else -> navController.navigate(Screen.Dashboard.route) {
                    popUpTo(Screen.Login.route) { inclusive = true }
                }
            }
        }
        prevLoading = uiState.loading
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(16.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Text("Sign in", style = MaterialTheme.typography.headlineMedium)
        Spacer(Modifier.height(20.dp))

        var selectedRole by remember { mutableStateOf("admin") } // admin | staff | parent

        Row(horizontalArrangement = Arrangement.Center) {
            listOf("admin", "staff", "parent").forEach { r ->
                val selected = (r == selectedRole)
                Button(
                    onClick = { if (!uiState.loading) selectedRole = r },
                    colors = ButtonDefaults.buttonColors(
                        containerColor = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surface
                    ),
                    modifier = Modifier.padding(horizontal = 6.dp),
                    enabled = !uiState.loading
                ) {
                    Text(r.replaceFirstChar { it.uppercase() })
                }
            }
        }

        Spacer(Modifier.height(20.dp))

        when (selectedRole) {
            "admin" -> {
                var email by remember { mutableStateOf("") }
                var password by remember { mutableStateOf("") }

                OutlinedTextField(
                    value = email,
                    onValueChange = { if (!uiState.loading) email = it },
                    label = { Text("Email") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                    enabled = !uiState.loading
                )
                Spacer(Modifier.height(8.dp))
                OutlinedTextField(
                    value = password,
                    onValueChange = { if (!uiState.loading) password = it },
                    label = { Text("Password") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                    visualTransformation = PasswordVisualTransformation(),
                    enabled = !uiState.loading
                )
                Spacer(Modifier.height(12.dp))

                // show a row with button and optional progress indicator
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Button(
                        onClick = {
                            scope.launch {
                                // this call triggers the ViewModel flow which updates uiState.loading
                                loginViewModel.signInStaffOrAdmin(email.trim(), password.trim(), "admin")
                            }
                        },
                        enabled = !uiState.loading
                    ) {
                        Text("Sign In as Admin")
                    }

                    if (uiState.loading) {
                        Spacer(modifier = Modifier.width(12.dp))
                        CircularProgressIndicator(modifier = Modifier.size(24.dp), strokeWidth = 2.dp)
                    }
                }
            }

            "staff" -> {
                var phone by remember { mutableStateOf("") }
                var staffId by remember { mutableStateOf("") }

                Text("Use staff phone (10 digits) and Staff ID (password)", style = MaterialTheme.typography.bodySmall)
                Spacer(Modifier.height(8.dp))
                OutlinedTextField(
                    value = phone,
                    onValueChange = { input -> if (!uiState.loading) phone = input.filter { it.isDigit() }.take(10) },
                    label = { Text("Phone (10 digits)") },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    modifier = Modifier.fillMaxWidth(),
                    enabled = !uiState.loading
                )
                Spacer(Modifier.height(8.dp))
                OutlinedTextField(
                    value = staffId,
                    onValueChange = { if (!uiState.loading) staffId = it },
                    label = { Text("Staff ID (password)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                    visualTransformation = PasswordVisualTransformation(),
                    enabled = !uiState.loading
                )

                Spacer(Modifier.height(12.dp))
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Button(
                        onClick = {
                            scope.launch {
                                loginViewModel.signInStaffOrAdmin(phone.trim(), staffId.trim(), "staff")
                            }
                        },
                        enabled = !uiState.loading
                    ) { Text("Sign In as Staff") }

                    if (uiState.loading) {
                        Spacer(modifier = Modifier.width(12.dp))
                        CircularProgressIndicator(modifier = Modifier.size(24.dp), strokeWidth = 2.dp)
                    }
                }
            }

            "parent" -> {
                var phone by remember { mutableStateOf("") }
                var kidName by remember { mutableStateOf("") }

                Text("Parent login: phone (10 digits) + Kid's name (UPPERCASE) as password", style = MaterialTheme.typography.bodySmall)
                Spacer(Modifier.height(8.dp))
                OutlinedTextField(
                    value = phone,
                    onValueChange = { input -> if (!uiState.loading) phone = input.filter { it.isDigit() }.take(10) },
                    label = { Text("Phone (10 digits)") },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    modifier = Modifier.fillMaxWidth(),
                    enabled = !uiState.loading
                )
                Spacer(Modifier.height(8.dp))
                OutlinedTextField(
                    value = kidName,
                    onValueChange = { if (!uiState.loading) kidName = it.uppercase() },
                    label = { Text("Kid's name (UPPERCASE) — used as password") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                    visualTransformation = PasswordVisualTransformation(),
                    enabled = !uiState.loading
                )

                Spacer(Modifier.height(12.dp))
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Button(
                        onClick = {
                            scope.launch {
                                loginViewModel.signInParent(phone.trim(), kidName.trim())
                            }
                        },
                        enabled = !uiState.loading
                    ) { Text("Sign In as Parent") }

                    if (uiState.loading) {
                        Spacer(modifier = Modifier.width(12.dp))
                        CircularProgressIndicator(modifier = Modifier.size(24.dp), strokeWidth = 2.dp)
                    }
                }
            }
        }

        Spacer(Modifier.height(12.dp))

        // Error message
        uiState.errorMessage?.let { err ->
            Text(err, color = MaterialTheme.colorScheme.error)
        }
    }
}
