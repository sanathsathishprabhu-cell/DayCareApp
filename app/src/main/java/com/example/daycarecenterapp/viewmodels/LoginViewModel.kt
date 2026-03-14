package com.example.daycarecenterapp.viewmodels

import android.content.Context
import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.daycarecenterapp.data.local.SessionManager
import com.example.daycarecenterapp.repository.AuthRepository
import com.example.daycarecenterapp.repository.FirebaseRepository
import com.google.firebase.auth.FirebaseUser
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

private const val TAG = "LoginViewModel"

data class LoginUiState(val loading: Boolean = false, val errorMessage: String? = null)

class LoginViewModel(
    private val authRepository: AuthRepository,
    private val appContext: Context
) : ViewModel() {

    companion object {
        const val DEFAULT_INST_ID = "kidzeeyeyyadi"
        const val SPECIAL_ADMIN_EMAIL = "sanathsathishprabhu@gmail.com"
        const val SPECIAL_ADMIN_NAME = "Sanath Prabhu"
        const val SPECIAL_ADMIN_INST_NAME = "Sanath's Daycare" // friendly default
    }

    private val _uiState = MutableStateFlow(LoginUiState())
    val uiState: StateFlow<LoginUiState> = _uiState

    fun signInStaffOrAdmin(email: String, password: String, role: String) = runCatching {
        _uiState.value = LoginUiState(loading = true, errorMessage = null)
        viewModelScope.launch {
            val res = authRepository.signInStaffOrAdmin(email, password)
            res.onSuccess { uid ->
                // Set temporary session (will be updated after institution creation)
                SessionManager.setSession(appContext, uid, email, email, DEFAULT_INST_ID, role)
                _uiState.value = LoginUiState(loading = false, errorMessage = null)

                // SPECIAL ADMIN FLOW
                if (role == "admin" && email.equals(SPECIAL_ADMIN_EMAIL, ignoreCase = true)) {
                    // 1) Ensure /admins/{uid} exists (create/update) — do this first
                    viewModelScope.launch(Dispatchers.IO) {
                        try {
                            authRepository.createOrUpdateAdmin(uid, email, SPECIAL_ADMIN_NAME)
                        } catch (e: Exception) {
                            Log.e(TAG, "createOrUpdateAdmin failed: ${e.message}", e)
                        }
                        // 2) Ensure institution exists for this admin, then update session
                        try {
                            FirebaseRepository.getOrCreateInstitutionByName(SPECIAL_ADMIN_INST_NAME, uid, email) { ok, instId ->
                                if (ok && instId != null) {
                                    // write nicer displayName into session so UI shows Sanath Prabhu
                                    SessionManager.setSession(appContext, uid, SPECIAL_ADMIN_NAME, email, instId, "admin")
                                } else {
                                    Log.w(TAG, "getOrCreateInstitutionByName returned ok=$ok instId=$instId")
                                }
                            }
                        } catch (e: Exception) {
                            Log.e(TAG, "ensureAdminHasInstitutionIfMissing failed: ${e.message}", e)
                        }
                    }
                }
            }.onFailure { e ->
                _uiState.value = LoginUiState(loading = false, errorMessage = e.message ?: "Login failed")
            }
        }
        Result.success(Unit)
    }

    fun signInParent(phone10: String, kidNameCaps: String) = runCatching {
        _uiState.value = LoginUiState(loading = true, errorMessage = null)
        viewModelScope.launch {
            val res = authRepository.signInParentByPhone(phone10, kidNameCaps)
            res.onSuccess { uid ->
                // Store session for parent. For parent we don't have email; use synthetic email value in member doc.
                SessionManager.setSession(appContext, uid, phone10, "${phone10}@parents.daycare.local", DEFAULT_INST_ID, "parent")
                _uiState.value = LoginUiState(loading = false, errorMessage = null)
            }.onFailure { e ->
                _uiState.value = LoginUiState(loading = false, errorMessage = e.message ?: "Parent login failed")
            }
        }
        Result.success(Unit)
    }

    /** Return currently signed-in FirebaseUser (or null) */
    fun getCurrentUser(): FirebaseUser? = authRepository.getCurrentUser()

    // (You can keep these helper functions if you prefer the separated helpers)
    fun ensureAdminRecord(uid: String, email: String, name: String) {
        viewModelScope.launch {
            try {
                withContext(Dispatchers.IO) {
                    authRepository.createOrUpdateAdmin(uid, email, name)
                }
            } catch (e: Exception) {
                Log.e(TAG, "ensureAdminRecord failed: ${e.message}", e)
            }
        }
    }

    fun ensureAdminHasInstitutionIfMissing(adminUid: String, adminEmail: String?, instName: String = SPECIAL_ADMIN_INST_NAME) {
        viewModelScope.launch {
            try {
                FirebaseRepository.getOrCreateInstitutionByName(instName, adminUid, adminEmail) { ok, instId ->
                    if (ok && instId != null) {
                        val displayName = SessionManager.getDisplayName(appContext) ?: adminEmail ?: "Admin"
                        SessionManager.setSession(appContext, adminUid, displayName, adminEmail ?: "", instId, "admin")
                    } else {
                        Log.w(TAG, "ensureAdminHasInstitutionIfMissing: failed to get/create inst for $adminUid")
                    }
                }
            } catch (e: Exception) {
                Log.e(TAG, "ensureAdminHasInstitutionIfMissing exception: ${e.message}", e)
            }
        }
    }
}
