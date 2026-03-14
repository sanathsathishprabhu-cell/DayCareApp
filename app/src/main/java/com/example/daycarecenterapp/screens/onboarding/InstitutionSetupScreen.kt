package com.example.daycarecenterapp.screens.onboarding

import android.util.Log
import android.widget.Toast
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.navigation.NavHostController
import com.example.daycarecenterapp.data.local.SessionManager
import com.example.daycarecenterapp.navigation.Screen
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.functions.FirebaseFunctions
import kotlinx.coroutines.launch
import kotlinx.coroutines.tasks.await

private const val TAG = "InstitutionSetup"

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun InstitutionSetupScreen(navController: NavHostController) {
    val ctx = LocalContext.current
    val scope = rememberCoroutineScope()
    val auth = FirebaseAuth.getInstance()
    val user = auth.currentUser
    val uid = user?.uid

    var instName by remember { mutableStateOf("") }
    var phone by remember { mutableStateOf("") }
    var email by remember { mutableStateOf(user?.email ?: "") }
    var address by remember { mutableStateOf("") }
    var loading by remember { mutableStateOf(false) }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(16.dp)
    ) {
        Text("Create your Institution", style = MaterialTheme.typography.headlineSmall)
        Spacer(Modifier.height(12.dp))

        OutlinedTextField(
            value = instName,
            onValueChange = { instName = it },
            label = { Text("Institution name (used as ID)") },
            modifier = Modifier.fillMaxWidth()
        )
        Spacer(Modifier.height(8.dp))
        OutlinedTextField(
            value = phone,
            onValueChange = { phone = it },
            label = { Text("Phone") },
            modifier = Modifier.fillMaxWidth()
        )
        Spacer(Modifier.height(8.dp))
        OutlinedTextField(
            value = email,
            onValueChange = { email = it },
            label = { Text("Email") },
            modifier = Modifier.fillMaxWidth()
        )
        Spacer(Modifier.height(8.dp))
        OutlinedTextField(
            value = address,
            onValueChange = { address = it },
            label = { Text("Address") },
            modifier = Modifier.fillMaxWidth()
        )

        Spacer(Modifier.height(16.dp))

        Button(
            onClick = {
                if (uid == null) {
                    Toast.makeText(ctx, "Not signed in", Toast.LENGTH_SHORT).show()
                    return@Button
                }
                if (instName.isBlank()) {
                    Toast.makeText(ctx, "Enter institution name", Toast.LENGTH_SHORT).show()
                    return@Button
                }

                loading = true
                scope.launch {
                    // 🔒 Ensure ID token is valid before call
                    val currentUser = FirebaseAuth.getInstance().currentUser
                    if (currentUser == null) {
                        loading = false
                        Toast.makeText(ctx, "Not signed in — please log in again", Toast.LENGTH_LONG).show()
                        return@launch
                    }

                    try {
                        // force refresh token so context.auth.uid is recognized by the cloud function
                        currentUser.getIdToken(true).await()
                        Log.d(TAG, "Refreshed ID token for ${currentUser.uid}")
                    } catch (e: Exception) {
                        loading = false
                        Log.e(TAG, "Failed to refresh ID token: ${e.message}", e)
                        Toast.makeText(ctx, "Auth error: please sign out and in again", Toast.LENGTH_LONG).show()
                        return@launch
                    }

                    // ✅ Call cloud function
                    val (createdInstId, err) = createInstitutionWithAdminRemoteFallbackWithError(
                        instId = instName.trim(),
                        name = instName.trim(),
                        phone = phone.trim(),
                        email = email.trim(),
                        address = address.trim()
                    )

                    loading = false

                    if (createdInstId != null) {
                        SessionManager.setSession(ctx, uid, user?.displayName, email.trim(), createdInstId, "admin")
                        Toast.makeText(ctx, "Institution created: $createdInstId", Toast.LENGTH_SHORT).show()
                        navController.navigate("category_setup") {
                            launchSingleTop = true
                            popUpTo(Screen.Login.route) { inclusive = true }
                        }
                    } else {
                        val display = err ?: "Failed to create institution (unknown error)"
                        Toast.makeText(ctx, display, Toast.LENGTH_LONG).show()
                        Log.e(TAG, "createInstitution failed: $display")
                    }
                }
            },
            modifier = Modifier.fillMaxWidth(),
            enabled = !loading
        ) {
            Text(if (loading) "Creating..." else "Create Institution & Continue")
        }
    }
}

/**
 * Pure backend helper — no Android UI context.
 * Returns Pair(instIdOrNull, errorMessageOrNull).
 */
suspend fun createInstitutionWithAdminRemoteFallbackWithError(
    instId: String,
    name: String,
    phone: String,
    email: String,
    address: String
): Pair<String?, String?> {
    val functions = FirebaseFunctions.getInstance("us-central1")

    try {
        val payload = mapOf(
            "instId" to instId,
            "name" to name,
            "phone" to phone,
            "email" to email,
            "address" to address
        )

        val result = functions
            .getHttpsCallable("createInstitutionWithAdmin")
            .call(payload)
            .await()

        val data = result.data as? Map<*, *>
        val ok = (data?.get("ok") as? Boolean) ?: false
        val returnedInstId = data?.get("instId") as? String

        return if (ok && !returnedInstId.isNullOrBlank()) {
            Pair(returnedInstId, null)
        } else {
            Pair(null, "Callable returned invalid data: ${data.toString()}")
        }
    } catch (e: Exception) {
        Log.e(TAG, "createInstitution callable failed: ${e.message}", e)
        return Pair(null, e.message)
    }
}
