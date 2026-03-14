package com.example.daycarecenterapp.repository

import android.util.Log
import com.google.firebase.Timestamp
import com.google.firebase.firestore.FirebaseFirestore
import kotlinx.coroutines.tasks.await
import java.util.*

object InstitutionRepository {
    private val db = FirebaseFirestore.getInstance()
    private const val TAG = "InstitutionRepo"

    data class Institution(
        val id: String,
        val name: String,
        val phone: String? = null,
        val email: String? = null,
        val address: String? = null,
        val createdAt: Timestamp = Timestamp.now(),
        val createdBy: String? = null
    )

    suspend fun createInstitutionWithAdmin(
        instName: String,
        instPhone: String?,
        instEmail: String?,
        instAddress: String?,
        adminUid: String,
        adminEmail: String?
    ): Result<String> {
        return try {
            val instId = instName.trim().ifBlank { UUID.randomUUID().toString() } // you can override or use generated id
            val instDocRef = db.collection("institutions").document(instId)

            val instData = mapOf(
                "id" to instId,
                "name" to instName.trim(),
                "phone" to (instPhone?.trim()),
                "email" to (instEmail?.trim()),
                "address" to (instAddress?.trim()),
                "createdAt" to Timestamp.now(),
                "createdBy" to adminUid
            )

            // create institution doc
            instDocRef.set(instData).await()

            // create member doc (admin) under institutions/{instId}/members/{adminUid}
            val memberRef = instDocRef.collection("members").document(adminUid)
            val memberData = mapOf(
                "uid" to adminUid,
                "role" to "admin",
                "email" to adminEmail,
                "joinedAt" to Timestamp.now()
            )
            memberRef.set(memberData).await()

            Result.success(instId)
        } catch (e: Exception) {
            Log.e(TAG, "createInstitutionWithAdmin failed: ${e.message}", e)
            Result.failure(e)
        }
    }

    suspend fun addCategory(instId: String, categoryName: String): Result<String> {
        return try {
            val collection = db.collection("institutions").document(instId).collection("categories")
            val id = collection.document().id
            val data = mapOf(
                "id" to id,
                "name" to categoryName.trim(),
                "createdAt" to Timestamp.now()
            )
            collection.document(id).set(data).await()
            Result.success(id)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun getCategories(instId: String): Result<List<Map<String, Any?>>> {
        return try {
            val snap = db.collection("institutions").document(instId).collection("categories").get().await()
            val list = snap.documents.map { it.data ?: mapOf<String, Any?>() }
            Result.success(list)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }
}
