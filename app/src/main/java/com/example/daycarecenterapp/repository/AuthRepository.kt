package com.example.daycarecenterapp.repository

import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.Timestamp
import kotlinx.coroutines.tasks.await

class AuthRepository(
    private val auth: FirebaseAuth,
    private val db: FirebaseFirestore
) {
    /**
     * Sign in for admin/staff. For staff we support phone-based login by converting phone->synthetic email.
     * If caller passed a phone number (10 digits) as username, detect and convert: phone -> {phone}@staff.daycare.local
     */
    suspend fun signInStaffOrAdmin(usernameOrEmail: String, password: String): Result<String> {
        return try {
            val identifier = usernameOrEmail.filter { it.isDigit() }
            val loginEmail = if (identifier.length == 10) {
                "${identifier}@staff.daycare.local"
            } else {
                usernameOrEmail // assume email
            }
            val res = auth.signInWithEmailAndPassword(loginEmail, password).await()
            val uid = res.user?.uid ?: return Result.failure(Exception("Sign-in succeeded but uid missing"))
            Result.success(uid)
        } catch (ex: Exception) {
            Result.failure(ex)
        }
    }

    /**
     * Parent sign-in using phone (10 digits) and kidNameUppercase as password.
     * Converts phone -> {phone}@parents.daycare.local
     */
    suspend fun signInParentByPhone(phone10: String, kidNameCaps: String): Result<String> {
        return try {
            val digits = phone10.filter { it.isDigit() }.takeLast(10)
            if (digits.length != 10) return Result.failure(Exception("Phone must be 10 digits"))
            val email = "${digits}@parents.daycare.local"
            val res = auth.signInWithEmailAndPassword(email, kidNameCaps).await()
            val uid = res.user?.uid ?: return Result.failure(Exception("Sign-in succeeded but uid missing"))
            Result.success(uid)
        } catch (ex: Exception) {
            Result.failure(ex)
        }
    }

    // ---------------- New helpers ----------------

    /** Returns currently-signed-in Firebase user or null */
    fun getCurrentUser() = auth.currentUser

    /**
     * Create or update an admin doc at /admins/{uid}
     * Fields: uid, email, name, createdAt (if missing), updatedAt
     */
    suspend fun createOrUpdateAdmin(uid: String, email: String, name: String) {
        val adminsRef = db.collection("admins").document(uid)
        try {
            val snapshot = adminsRef.get().await()
            val now = Timestamp.now()
            val data = hashMapOf(
                "uid" to uid,
                "email" to email,
                "name" to name,
                "updatedAt" to now
            )
            if (!snapshot.exists()) {
                data["createdAt"] = now
                adminsRef.set(data).await()
            } else {
                adminsRef.set(data, com.google.firebase.firestore.SetOptions.merge()).await()
            }
        } catch (e: Exception) {
            // propagate exception to caller
            throw e
        }
    }
}
