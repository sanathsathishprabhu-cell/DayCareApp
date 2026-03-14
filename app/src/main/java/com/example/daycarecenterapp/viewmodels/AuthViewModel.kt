package com.example.daycarecenterapp.viewmodels

import android.content.Context
import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.daycarecenterapp.data.local.SessionManager
import com.example.daycarecenterapp.repository.FirebaseRepository
import com.google.firebase.Timestamp
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.SetOptions
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.tasks.await

sealed class UserRole {
    object Admin : UserRole()
    object Staff : UserRole()
    object Parent : UserRole()
}

class AuthViewModel : ViewModel() {
    companion object {
        const val DEFAULT_INST_ID = "kidzeeyeyyadi"
    }

    private val auth: FirebaseAuth = FirebaseAuth.getInstance()
    private val db: FirebaseFirestore = FirebaseFirestore.getInstance()

    private val _role = MutableStateFlow<UserRole?>(null)
    val role: StateFlow<UserRole?> = _role

    private val _loading = MutableStateFlow(false)
    val loading: StateFlow<Boolean> = _loading

    private val _error = MutableStateFlow<String?>(null)
    val error: StateFlow<String?> = _error

    private val TAG = "AuthViewModel"

    // ---- Helper: wrap FirebaseRepository.createInstitutionDebug into suspend ----
    private suspend fun createInstitutionClientSuspend(
        name: String,
        phone: String?,
        email: String?,
        address: String?,
        adminUid: String,
        adminEmail: String?
    ): Pair<String?, String?> {
        val d = CompletableDeferred<Pair<String?, String?>>()
        try {
            FirebaseRepository.createInstitutionDebug(
                name = name,
                phone = phone,
                email = email,
                address = address,
                adminUid = adminUid,
                adminEmail = adminEmail
            ) { ok, instId, err ->
                if (ok) d.complete(Pair(instId, null))
                else d.complete(Pair(null, err))
            }
        } catch (ex: Exception) {
            d.complete(Pair(null, ex.message ?: "createInstitution exception"))
        }
        return d.await()
    }

    /**
     * Create a new admin user + institution using Firestore-only approach.
     * onComplete(ok: Boolean, errorMessage: String?)
     */
    fun signUpAdmin(
        context: Context,
        adminEmail: String,
        adminPassword: String,
        displayName: String?,
        institutionName: String,
        instPhone: String?,
        instEmail: String?,
        instAddress: String?,
        onComplete: (Boolean, String?) -> Unit
    ) {
        if (_loading.value) return
        _loading.value = true
        _error.value = null

        viewModelScope.launch {
            try {
                // 1) Create Firebase Auth user
                val authResult = try {
                    auth.createUserWithEmailAndPassword(adminEmail.trim(), adminPassword).await()
                } catch (e: Exception) {
                    onComplete(false, e.message ?: "Failed to create auth user")
                    _loading.value = false
                    return@launch
                }

                val user = authResult.user
                val uid = user?.uid
                if (uid.isNullOrBlank()) {
                    onComplete(false, "Auth created but uid missing")
                    _loading.value = false
                    return@launch
                }

                // set display name if provided
                try {
                    val profileUpdates = com.google.firebase.auth.UserProfileChangeRequest.Builder()
                        .setDisplayName(displayName)
                        .build()
                    user.updateProfile(profileUpdates).await()
                } catch (ignore: Exception) {
                    // non-fatal
                }

                // 2) Create institution & member docs using client-side Firestore helper
                val (createdInstId, createErr) = createInstitutionClientSuspend(
                    name = institutionName.trim(),
                    phone = instPhone?.trim(),
                    email = instEmail ?: adminEmail.trim(),
                    address = instAddress?.trim(),
                    adminUid = uid,
                    adminEmail = adminEmail.trim()
                )

                if (createdInstId.isNullOrBlank()) {
                    // cleanup: delete created auth user to avoid orphaned account
                    try {
                        auth.currentUser?.delete()
                    } catch (ignored: Exception) {}
                    onComplete(false, createErr ?: "Failed to create institution")
                    _loading.value = false
                    return@launch
                }

                // 3) update users/{uid} doc (merge) with instId & role
                try {
                    val now = Timestamp.now()
                    val userMap = hashMapOf<String, Any?>(
                        "instId" to createdInstId,
                        "role" to "admin",
                        "displayName" to (displayName ?: ""),
                        "email" to adminEmail.trim(),
                        "createdAt" to now
                    )
                    db.collection("users").document(uid).set(userMap, SetOptions.merge()).await()
                } catch (e: Exception) {
                    Log.w(TAG, "Failed to update users/{uid}: ${e.message}")
                }

                // 4) Persist session & update role
                SessionManager.setSession(
                    context,
                    uid,
                    displayName,
                    adminEmail.trim(),
                    createdInstId,
                    "admin"
                )
                _role.value = UserRole.Admin
                onComplete(true, null)
            } catch (ex: Exception) {
                Log.e(TAG, "signUpAdmin failed: ${ex.message}", ex)
                onComplete(false, ex.message ?: "Sign up failed")
            } finally {
                _loading.value = false
            }
        }
    }

    /**
     * Signs in and loads the user's membership info into SessionManager.
     *
     * onComplete(onOk: Boolean, needsSetup: Boolean)
     *  - onOk == true => sign-in succeeded and session was set (or will be set after setup)
     *  - needsSetup == true => caller should navigate to InstitutionSetup screen (user has no instId yet)
     *
     * NOTE: If membership not found, we now fallback to DEFAULT_INST_ID and mark needsSetup = false.
     */
    fun signInAndLoadSession(
        context: Context,
        email: String,
        password: String,
        onComplete: (Boolean, Boolean) -> Unit
    ) {
        if (_loading.value) return
        _loading.value = true
        _error.value = null

        viewModelScope.launch {
            try {
                val result = auth.signInWithEmailAndPassword(email.trim(), password).await()
                val user = result.user
                val uid = user?.uid
                if (uid == null) {
                    _error.value = "Sign-in succeeded but uid is missing"
                    onComplete(false, false)
                    _loading.value = false
                    return@launch
                }

                // Ensure users/{uid} doc exists (best-effort)
                try {
                    createUserDocumentIfMissing(uid, user.displayName, user.email)
                } catch (e: Exception) {
                    Log.w(TAG, "createUserDocumentIfMissing non-fatal: ${e.message}")
                }

                // Try to read membership from users/{uid}
                var instId: String? = null
                var roleStr: String? = null

                try {
                    val userDocSnap = db.collection("users").document(uid).get().await()
                    Log.d(TAG, "users/$uid snapshot exists=${userDocSnap.exists()}, data=${userDocSnap.data}")
                    if (userDocSnap.exists()) {
                        val membership = userDocSnap.get("membership") as? Map<*, *>
                        if (membership != null) {
                            instId = membership["instId"] as? String
                            roleStr = membership["role"] as? String
                        } else {
                            instId = userDocSnap.getString("instId")
                            roleStr = userDocSnap.getString("role")
                        }
                    }
                } catch (e: Exception) {
                    Log.w(TAG, "users/{uid} lookup failed: ${e.message}")
                }

                // If no instId found, fallback to DEFAULT_INST_ID (do not force a setup flow)
                val finalInst = if (instId.isNullOrBlank()) DEFAULT_INST_ID else instId
                val displayName = user.displayName
                val emailToStore = user.email ?: email.trim()
                val roleNormalized = roleStr ?: "staff"

                SessionManager.setSession(
                    context,
                    uid,
                    displayName,
                    emailToStore,
                    finalInst,
                    roleNormalized
                )

                _role.value = when (roleNormalized.lowercase().trim()) {
                    "admin" -> UserRole.Admin
                    "parent" -> UserRole.Parent
                    else -> UserRole.Staff
                }

                onComplete(true, false)
            } catch (ex: Exception) {
                _error.value = ex.message ?: "Sign-in failed"
                onComplete(false, false)
            } finally {
                _loading.value = false
            }
        }
    }

    /**
     * Sign out and reset local role state.
     */
    fun signOut() {
        auth.signOut()
        _role.value = null
    }

    /**
     * Create a Firestore users/{uid} document if it doesn't exist.
     * Default role is 'staff'.
     */
    private suspend fun createUserDocumentIfMissing(uid: String, displayName: String?, email: String?) {
        val docRef = db.collection("users").document(uid)
        try {
            val snap = docRef.get().await()
            Log.d(TAG, "createUserDocumentIfMissing: users/$uid exists=${snap.exists()}, data=${snap.data}")
            if (!snap.exists()) {
                val map = hashMapOf<String, Any?>(
                    "displayName" to displayName,
                    "email" to email,
                    "role" to "staff",
                    "createdAt" to Timestamp.now()
                )
                docRef.set(map).await()
                Log.d(TAG, "users/$uid created (default profile)")
            } else {
                val updates = mutableMapOf<String, Any?>()
                if (snap.getString("displayName").isNullOrBlank() && !displayName.isNullOrBlank()) {
                    updates["displayName"] = displayName
                }
                if (snap.getString("email").isNullOrBlank() && !email.isNullOrBlank()) {
                    updates["email"] = email
                }
                if (snap.getString("role").isNullOrBlank()) {
                    updates["role"] = "staff"
                }
                if (updates.isNotEmpty()) {
                    docRef.set(updates, SetOptions.merge()).await()
                    Log.d(TAG, "users/$uid merged missing fields: $updates")
                }
            }
        } catch (e: Exception) {
            Log.w(TAG, "createUserDocumentIfMissing failed: ${e.message}", e)
            // Non-fatal
        }
    }
}
