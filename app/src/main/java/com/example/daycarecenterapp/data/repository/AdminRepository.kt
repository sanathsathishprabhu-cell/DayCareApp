package com.example.daycarecenterapp.data.repository

import com.google.firebase.functions.FirebaseFunctions
import kotlinx.coroutines.tasks.await

object AdminRepository {
    private val functions = FirebaseFunctions.getInstance("us-central1")

    /**
     * Invite staff: expects server side callable that creates an invite or user & member doc.
     * Input: mapOf("instId" to instId, "email" to email, "role" to role)
     */
    suspend fun inviteStaff(instId: String, email: String, role: String): Result<String> {
        return try {
            val payload = hashMapOf(
                "instId" to instId,
                "email" to email,
                "role" to role
            )
            val res = functions.getHttpsCallable("inviteStaff").call(payload).await()
            val data = res.data as? Map<*, *>
            val message = data?.get("message") as? String ?: "ok"
            Result.success(message)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    /**
     * Reset staff password (callable). Input: instId, uid, newPassword
     */
    suspend fun resetStaffPassword(instId: String, uid: String, newPassword: String): Result<String> {
        return try {
            val payload = hashMapOf(
                "instId" to instId,
                "uid" to uid,
                "newPassword" to newPassword
            )
            val res = functions.getHttpsCallable("resetStaffPassword").call(payload).await()
            val data = res.data as? Map<*, *>
            val message = data?.get("message") as? String ?: "ok"
            Result.success(message)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    /**
     * Delete staff: Input instId, uid
     */
    suspend fun deleteStaff(instId: String, uid: String): Result<String> {
        return try {
            val payload = hashMapOf(
                "instId" to instId,
                "uid" to uid
            )
            val res = functions.getHttpsCallable("deleteStaff").call(payload).await()
            val data = res.data as? Map<*, *>
            val message = data?.get("message") as? String ?: "ok"
            Result.success(message)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }
}
