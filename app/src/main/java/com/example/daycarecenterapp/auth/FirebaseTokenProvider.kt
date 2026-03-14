package com.example.daycarecenterapp.auth

import com.google.firebase.auth.FirebaseAuth
import kotlinx.coroutines.tasks.await

object FirebaseTokenProvider {
    @Throws(IllegalStateException::class)
    suspend fun getIdToken(): String {
        val user = FirebaseAuth.getInstance().currentUser
            ?: throw IllegalStateException("User not signed in")
        val tokenResult = user.getIdToken(false).await()
        return tokenResult.token ?: throw IllegalStateException("Failed to fetch ID token")
    }
}
