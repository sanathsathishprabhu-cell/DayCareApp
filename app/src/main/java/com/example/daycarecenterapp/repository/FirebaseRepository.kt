package com.example.daycarecenterapp.repository

import android.net.Uri
import android.util.Log
import com.example.daycarecenterapp.screens.kids.models.Kid
import com.example.daycarecenterapp.data.models.MessageTemplate
import com.google.firebase.Timestamp
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.MetadataChanges
import com.google.firebase.firestore.ListenerRegistration
import com.google.firebase.storage.FirebaseStorage
import java.text.SimpleDateFormat
import java.util.*
import com.google.firebase.firestore.FieldPath
import com.example.daycarecenterapp.util.toE164
import kotlinx.coroutines.tasks.await

private const val TAG_REPO = "FirebaseRepository"

object FirebaseRepository {

    private val firestore: FirebaseFirestore = FirebaseFirestore.getInstance()
    private val storage = FirebaseStorage.getInstance()
    val currentUser = com.google.firebase.auth.FirebaseAuth.getInstance().currentUser

    // ---------- Helpers ----------
    private fun todayDateString(): String {
        val fmt = SimpleDateFormat("yyyy-MM-dd", Locale.getDefault())
        return fmt.format(Date())
    }

    // Top-level collection refs (kept for legacy reads)
    private val topKidsCol get() = firestore.collection("kids")
    private val membersCol get() = firestore.collection("members")
    private val topAttendanceCol get() = firestore.collection("attendance")
    private val messagesCol get() = firestore.collection("messages")
    private val templatesCol get() = firestore.collection("templates") // message templates top-level
    private val backupsCol get() = firestore.collection("backups")
    private val securityLogsCol get() = firestore.collection("securityLogs")
    private val institutionsCol get() = firestore.collection("institutions") // keep institution metadata if needed

    // Institution-scoped helpers
    private fun kidsColFor(instId: String) = institutionsCol.document(instId).collection("kids")
    private fun membersColFor(instId: String) = institutionsCol.document(instId).collection("members")
    private fun attendanceColFor(instId: String) = institutionsCol.document(instId).collection("attendance")
    private fun messagesColFor(instId: String) = institutionsCol.document(instId).collection("messages")

    // ---------- Institution bootstrap (kept) ----------
    fun createInstitutionDebug(
        name: String,
        phone: String?,
        email: String?,
        address: String?,
        adminUid: String,
        adminEmail: String?,
        callback: (Boolean, String?, String?) -> Unit
    ) {
        try {
            Log.d(TAG_REPO, "createInstitutionDebug called: name=$name adminUid=$adminUid")

            if (adminUid.isBlank()) {
                val err = "adminUid is blank"
                Log.e(TAG_REPO, "createInstitutionDebug: $err")
                callback(false, null, err)
                return
            }

            val newId = institutionsCol.document().id
            val instRef = institutionsCol.document(newId)

            val doc: Map<String, Any> = mapOf(
                "id" to newId,
                "name" to name,
                "phone" to (phone ?: ""),
                "email" to (email ?: ""),
                "address" to (address ?: ""),
                "createdAt" to com.google.firebase.Timestamp.now(),
                "createdBy" to adminUid
            )

            instRef.set(doc)
                .addOnSuccessListener {
                    val member: Map<String, Any> = mapOf(
                        "uid" to adminUid,
                        "role" to "admin",
                        "email" to (adminEmail ?: ""),
                        "joinedAt" to com.google.firebase.Timestamp.now(),
                        "instId" to newId
                    )
                    instRef.collection("members").document(adminUid)
                        .set(member)
                        .addOnSuccessListener {
                            createDefaultCategories(newId) { ok ->
                                if (!ok) Log.w(TAG_REPO, "createDefaultCategories had issues for $newId")
                                Log.d(TAG_REPO, "createInstitutionDebug: success -> $newId")
                                callback(true, newId, null)
                            }
                        }
                        .addOnFailureListener { eMember ->
                            val msg = "member write failed: ${eMember.message ?: eMember.toString()}"
                            Log.e(TAG_REPO, "createInstitutionDebug: $msg", eMember)
                            callback(true, newId, msg)
                        }
                }
                .addOnFailureListener { e ->
                    val msg = "inst write failed: ${e.message ?: e.toString()}"
                    Log.e(TAG_REPO, "createInstitutionDebug: $msg", e)
                    callback(false, null, msg)
                }
        } catch (ex: Exception) {
            val msg = "exception: ${ex.message ?: ex.toString()}"
            Log.e(TAG_REPO, "createInstitutionDebug exception: $msg", ex)
            callback(false, null, msg)
        }
    }

    private fun createDefaultCategories(instId: String, callback: (Boolean) -> Unit) {
        try {
            val categories = listOf("Daycare", "Playschool", "Nursery")
            val batch = firestore.batch()
            val col = institutionsCol.document(instId).collection("categories")
            categories.forEach { cat ->
                val id = col.document().id
                batch.set(col.document(id), mapOf("id" to id, "name" to cat, "createdAt" to Timestamp.now()))
            }
            batch.commit()
                .addOnSuccessListener { callback(true) }
                .addOnFailureListener { e ->
                    Log.e(TAG_REPO, "createDefaultCategories failed: ${e.message}", e)
                    callback(false)
                }
        } catch (e: Exception) {
            Log.e(TAG_REPO, "createDefaultCategories exception: ${e.message}", e)
            callback(false)
        }
    }

    // ---------- Members ----------
    /**
     * Invite/Add staff identified by UID (legacy) — kept but writes instId into member doc.
     */
    fun addStaffMember(instId: String, uid: String, email: String?, role: String = "staff", callback: (Boolean) -> Unit) {
        if (instId.isBlank()) {
            callback(false)
            return
        }
        try {
            val memberDoc = mapOf(
                "uid" to uid,
                "role" to role,
                "email" to (email ?: ""),
                "joinedAt" to Timestamp.now(),
                "instId" to instId
            )
            // write to top-level members for legacy
            membersCol.document(uid)
                .set(memberDoc)
                .addOnSuccessListener { callback(true) }
                .addOnFailureListener { e ->
                    Log.e(TAG_REPO, "addStaffMember failed: ${e.message}", e)
                    callback(false)
                }
        } catch (e: Exception) {
            Log.e(TAG_REPO, "addStaffMember exception: ${e.message}", e)
            callback(false)
        }
    }

    // ---------- Kids (institution-scoped collection) ----------
    /**
     * addKid: writes to institutions/{instId}/kids collection and stores institutionId on document.
     */
    fun addKid(instId: String?, kid: Kid, imageUri: Uri?, callback: (Boolean) -> Unit) {
        if (instId.isNullOrBlank()) {
            Log.e(TAG_REPO, "addKid called without instId")
            callback(false)
            return
        }
        try {
            val col = kidsColFor(instId)
            val generatedId = if (kid.id.isBlank()) col.document().id else kid.id
            val baseKid = kid.copy(id = generatedId, institutionId = instId)

            val saveToFirestore: (Kid) -> Unit = { k ->
                kidsColFor(instId).document(k.id)
                    .set(k)
                    .addOnSuccessListener {
                        Log.d(TAG_REPO, "addKid success: ${k.id}")
                        callback(true)
                    }
                    .addOnFailureListener { e ->
                        Log.e(TAG_REPO, "addKid set failed: ${e.message}", e)
                        callback(false)
                    }
            }

            if (imageUri != null) {
                val storagePath = "kids/${generatedId}.jpg"
                val storageRef = storage.reference.child(storagePath)
                storageRef.putFile(imageUri)
                    .addOnSuccessListener {
                        storageRef.downloadUrl
                            .addOnSuccessListener { uri ->
                                val withImage = baseKid.copy(imageUrl = uri.toString())
                                saveToFirestore(withImage)
                            }
                            .addOnFailureListener { e ->
                                Log.e(TAG_REPO, "downloadUrl failed: ${e.message}", e)
                                callback(false)
                            }
                    }
                    .addOnFailureListener { e ->
                        Log.e(TAG_REPO, "upload failed: ${e.message}", e)
                        callback(false)
                    }
            } else {
                saveToFirestore(baseKid)
            }
        } catch (ex: Exception) {
            Log.e(TAG_REPO, "addKid exception: ${ex.message}", ex)
            callback(false)
        }
    }

    /** Get all kids for an institution (one-time read) */
    fun getAllKidsForInstitution(instId: String?, callback: (List<Kid>) -> Unit) {
        if (instId.isNullOrBlank()) {
            Log.w(TAG_REPO, "getAllKidsForInstitution called with null instId")
            callback(emptyList())
            return
        }
        kidsColFor(instId)
            .get()
            .addOnSuccessListener { result ->
                val kids = result.documents.mapNotNull { doc ->
                    try {
                        doc.toObject(Kid::class.java)?.copy(id = doc.id)
                    } catch (e: Exception) {
                        Log.e(TAG_REPO, "parse kid failed ${doc.id}", e)
                        null
                    }
                }
                callback(kids)
            }
            .addOnFailureListener { e ->
                Log.e(TAG_REPO, "getAllKidsForInstitution failed: ${e.message}", e)
                callback(emptyList())
            }
    }

    /** Listen to kids for an institution; returns ListenerRegistration so caller can remove listener */
    fun listenToFirebaseKidsForInstitution(
        instId: String?,
        onChange: (List<Kid>) -> Unit,
        onError: ((Exception) -> Unit)? = null
    ): ListenerRegistration? {
        if (instId.isNullOrBlank()) {
            Log.w(TAG_REPO, "listenToFirebaseKidsForInstitution called with null instId")
            onChange(emptyList())
            return null
        }
        return kidsColFor(instId)
            .addSnapshotListener(MetadataChanges.INCLUDE) { snapshot, error ->
                if (error != null) {
                    Log.e(TAG_REPO, "listen error: ${error.message}", error)
                    onError?.invoke(error)
                    onChange(emptyList())
                    return@addSnapshotListener
                }
                if (snapshot != null) {
                    val kids = snapshot.documents.mapNotNull { doc ->
                        try {
                            doc.toObject(Kid::class.java)?.copy(id = doc.id)
                        } catch (e: Exception) {
                            Log.e(TAG_REPO, "parse kid failed ${doc.id}", e)
                            null
                        }
                    }
                    Log.d(TAG_REPO, "snapshot received ${kids.size}; pendingWrites=${snapshot.metadata.hasPendingWrites()}")
                    onChange(kids)
                } else {
                    onChange(emptyList())
                }
            }
    }

    // ---------- Attendance updates (institution-scoped collection) ----------
    fun updateAttendanceIn(instId: String?, kidId: String, isIn: Boolean, uid: String?, callback: (Boolean) -> Unit) {
        if (instId.isNullOrBlank()) {
            Log.e(TAG_REPO, "updateAttendanceIn called without instId")
            callback(false)
            return
        }
        val updates = mutableMapOf<String, Any?>(
            "in" to isIn,
            "isPresent" to isIn,
            "present" to isIn
        )
        if (isIn) {
            updates["inAt"] = Timestamp.now()
            updates["inBy"] = uid
            updates["lastMarkedDate"] = todayDateString()
        } else {
            updates["inAt"] = null
            updates["inBy"] = null
            updates["lastMarkedDate"] = null
        }
        // update kid doc fields in inst-scoped collection
        kidsColFor(instId).document(kidId)
            .update(updates)
            .addOnSuccessListener {
                // also create attendance doc for history in inst-scoped attendance
                val att = mapOf(
                    "kidId" to kidId,
                    "date" to todayDateString(),
                    "inAt" to (if (isIn) Timestamp.now() else null),
                    "inBy" to (if (isIn) uid else null),
                    "institutionId" to instId,
                    "dateTimestamp" to com.google.firebase.Timestamp.now()
                )
                attendanceColFor(instId).add(att)
                Log.d(TAG_REPO, "updateAttendanceIn success -> $kidId : $isIn")
                callback(true)
            }
            .addOnFailureListener { e ->
                Log.e(TAG_REPO, "updateAttendanceIn failed: ${e.message}", e)
                callback(false)
            }
    }

    fun updateAttendanceOut(instId: String?, kidId: String, isOut: Boolean, uid: String?, callback: (Boolean) -> Unit) {
        if (instId.isNullOrBlank()) {
            Log.e(TAG_REPO, "updateAttendanceOut called without instId")
            callback(false)
            return
        }
        val updates = mutableMapOf<String, Any?>("out" to isOut)
        if (isOut) {
            updates["outAt"] = Timestamp.now()
            updates["outBy"] = uid
            updates["isPresent"] = false
            updates["present"] = false
            updates["lastMarkedDate"] = todayDateString()
        } else {
            updates["outAt"] = null
            updates["outBy"] = null
            updates["isPresent"] = true
            updates["present"] = true
            updates["lastMarkedDate"] = null
        }
        kidsColFor(instId).document(kidId)
            .update(updates)
            .addOnSuccessListener {
                // append attendance out entry to inst-scoped attendance
                val att = mapOf(
                    "kidId" to kidId,
                    "date" to todayDateString(),
                    "outAt" to (if (isOut) Timestamp.now() else null),
                    "outBy" to (if (isOut) uid else null),
                    "institutionId" to instId,
                    "dateTimestamp" to com.google.firebase.Timestamp.now()
                )
                attendanceColFor(instId).add(att)
                Log.d(TAG_REPO, "updateAttendanceOut success -> $kidId : $isOut")
                callback(true)
            }
            .addOnFailureListener { e ->
                Log.e(TAG_REPO, "updateAttendanceOut failed: ${e.message}", e)
                callback(false)
            }
    }

    // ---------- Messaging: top-level messages collection (kept) ----------
    /**
     * Log a direct message for a kid: creates a top-level message doc and a log entry inside it.
     * Returns clientLogId via callback.
     */
    fun logMessageForKidWithId(
        instId: String?,
        kidId: String,
        to: String,
        text: String,
        senderUid: String,
        onComplete: (ok: Boolean, clientLogId: String?) -> Unit
    ) {
        if (instId.isNullOrBlank()) {
            Log.e(TAG_REPO, "logMessageForKidWithId called without instId")
            onComplete(false, null)
            return
        }
        try {
            val db = firestore
            val msgRef = messagesColFor(instId).document() // create under institution messages
            val now = Timestamp.now()
            val msgDoc = hashMapOf(
                "id" to msgRef.id,
                "type" to "direct",
                "kidId" to kidId,
                "createdAt" to now,
                "sentBy" to senderUid,
                "instId" to instId
            )
            msgRef.set(msgDoc)
                .addOnSuccessListener {
                    val logRef = msgRef.collection("logs").document()
                    val logDoc = hashMapOf(
                        "senderUid" to senderUid,
                        "to" to to,
                        "text" to text.take(500),
                        "status" to "queued",
                        "createdAt" to now,
                        "kidId" to kidId
                    )
                    logRef.set(logDoc)
                        .addOnSuccessListener { onComplete(true, logRef.id) }
                        .addOnFailureListener { e ->
                            Log.e(TAG_REPO, "log write failed: ${e.message}", e)
                            onComplete(false, null)
                        }
                }
                .addOnFailureListener { e ->
                    Log.e(TAG_REPO, "msg create failed: ${e.message}", e)
                    onComplete(false, null)
                }
        } catch (e: Exception) {
            Log.e(TAG_REPO, "logMessageForKidWithId exception: ${e.message}", e)
            onComplete(false, null)
        }
    }

    // ---------- Message templates ----------
    fun getMessageTemplatesForInstitution(instId: String?, callback: (List<MessageTemplate>) -> Unit) {
        if (instId.isNullOrBlank()) {
            callback(emptyList())
            return
        }

        templatesCol
            .whereEqualTo("instId", instId)
            .get()
            .addOnSuccessListener { result ->
                val list = result.documents.mapNotNull { doc ->
                    try {
                        doc.toObject(MessageTemplate::class.java)
                    } catch (e: Exception) {
                        Log.e(TAG_REPO, "parse message template failed ${doc.id}: ${e.message}", e)
                        null
                    }
                }
                callback(list)
            }
            .addOnFailureListener { e ->
                Log.e(TAG_REPO, "getMessageTemplatesForInstitution failed: ${e.message}", e)
                callback(emptyList())
            }
    }

    // -----------------------
    // Admin helpers (counts, birthdays)
    // -----------------------

    fun getTotalKidsCountForInstitution(instId: String?, callback: (Int) -> Unit) {
        if (instId.isNullOrBlank()) {
            callback(0); return
        }
        kidsColFor(instId).get()
            .addOnSuccessListener { snap -> callback(snap.size()) }
            .addOnFailureListener { e ->
                Log.e(TAG_REPO, "getTotalKidsCountForInstitution failed: ${e.message}", e)
                callback(0)
            }
    }

    fun getTotalStaffCountForInstitution(instId: String?, callback: (Int) -> Unit) {
        if (instId.isNullOrBlank()) {
            callback(0); return
        }
        // staff count is stored under institution members
        membersColFor(instId).whereEqualTo("role", "staff")
            .get()
            .addOnSuccessListener { snap -> callback(snap.size()) }
            .addOnFailureListener { e ->
                Log.e(TAG_REPO, "getTotalStaffCountForInstitution failed: ${e.message}", e)
                callback(0)
            }
    }

    fun getKidsPresentCountForDate(instId: String?, dateIso: String, callback: (Int) -> Unit) {
        if (instId.isNullOrBlank()) {
            callback(0); return
        }
        try {
            val epoch = com.google.firebase.Timestamp(0, 0)
            attendanceColFor(instId)
                .whereEqualTo("institutionId", instId)
                .whereEqualTo("date", dateIso)
                .whereGreaterThan("inAt", epoch)
                .get()
                .addOnSuccessListener { snap -> callback(snap.size()) }
                .addOnFailureListener { e ->
                    Log.e(TAG_REPO, "getKidsPresentCountForDate failed: ${e.message}", e)
                    callback(0)
                }
        } catch (e: Exception) {
            Log.e(TAG_REPO, "getKidsPresentCountForDate exception: ${e.message}", e)
            callback(0)
        }
    }

    fun getUpcomingBirthdaysForInstitution(instId: String?, daysAhead: Int, callback: (List<Map<String, String?>>) -> Unit) {
        if (instId.isNullOrBlank()) {
            callback(emptyList()); return
        }
        try {
            kidsColFor(instId)
                .get()
                .addOnSuccessListener { snap ->
                    val results = mutableListOf<Map<String, String?>>()
                    val nowCal = Calendar.getInstance()
                    val endCal = Calendar.getInstance().apply { add(Calendar.DAY_OF_YEAR, daysAhead) }

                    val sdfFull = SimpleDateFormat("yyyy-MM-dd", Locale.getDefault())
                    val sdfDayMonth = SimpleDateFormat("dd-MM", Locale.getDefault())

                    for (doc in snap.documents) {
                        val name = doc.getString("name") ?: continue
                        val bdayRaw = doc.getString("birthday") ?: continue
                        val classId = doc.getString("classId")

                        var bdayCal: Calendar? = null
                        try {
                            val parsed = sdfFull.parse(bdayRaw)
                            if (parsed != null) {
                                val cal = Calendar.getInstance()
                                cal.time = parsed
                                cal.set(Calendar.YEAR, nowCal.get(Calendar.YEAR))
                                bdayCal = cal
                            }
                        } catch (_: Exception) { }

                        if (bdayCal == null) {
                            try {
                                val parsed = sdfDayMonth.parse(bdayRaw)
                                if (parsed != null) {
                                    val cal = Calendar.getInstance()
                                    cal.time = parsed
                                    cal.set(Calendar.YEAR, nowCal.get(Calendar.YEAR))
                                    bdayCal = cal
                                }
                            } catch (_: Exception) { }
                        }

                        if (bdayCal != null) {
                            val bdayCompare = Calendar.getInstance().apply {
                                time = bdayCal.time
                                if (before(nowCal)) add(Calendar.YEAR, 1)
                            }
                            if (!bdayCompare.after(endCal)) {
                                val sdfOut = SimpleDateFormat("yyyy-MM-dd", Locale.getDefault())
                                results.add(mapOf("name" to name, "birthday" to sdfOut.format(bdayCompare.time), "classId" to classId))
                            }
                        }
                    }
                    callback(results)
                }
                .addOnFailureListener { e ->
                    Log.e(TAG_REPO, "getUpcomingBirthdaysForInstitution failed: ${e.message}", e)
                    callback(emptyList())
                }
        } catch (e: Exception) {
            Log.e(TAG_REPO, "getUpcomingBirthdaysForInstitution exception: ${e.message}", e)
            callback(emptyList())
        }
    }

    // -----------------------
    // Invite staff by phone (inst-scoped members collection)
    // -----------------------
    fun inviteStaffMemberByPhone(
        instId: String?,
        phone10: String,
        displayName: String?,
        staffId: String,
        role: String = "staff",
        callback: (Result<String>) -> Unit
    ) {
        if (instId.isNullOrBlank()) { callback(Result.failure(Exception("No instId"))); return }
        try {
            val normalized = "+91${phone10.filter { it.isDigit() }.takeLast(10)}"
            val docId = normalized
            val member = mapOf(
                "uid" to docId,
                "displayName" to (displayName ?: ""),
                "phone" to normalized,
                "staffId" to staffId,
                "role" to role,
                "joinedAt" to com.google.firebase.Timestamp.now(),
                "email" to "",
                "instId" to instId
            )
            // write as institution member document
            membersColFor(instId).document(docId).set(member)
                .addOnSuccessListener { callback(Result.success(docId)) }
                .addOnFailureListener { e -> callback(Result.failure(e)) }
        } catch (ex: Exception) {
            callback(Result.failure(ex))
        }
    }

    // -----------------------
    // Bulk messaging (suspend)
    // -----------------------
    suspend fun sendBulkMessage(
        instId: String?,
        target: String,
        selectedClasses: List<String>,
        selectedKids: List<String>,
        text: String,
        title: String?,
        senderUid: String,
        callback: (Result<String>) -> Unit
    ) {
        if (instId.isNullOrBlank()) { callback(Result.failure(Exception("No instId"))); return }
        try {
            val db = firestore
            val kidsForTarget = mutableListOf<DocumentSnapshot>()

            when (target) {
                "all_parents" -> {
                    val snap = kidsColFor(instId).get().await()
                    kidsForTarget.addAll(snap.documents)
                }
                "all_staff" -> {
                    // handle staff separately below
                }
                "class_parents" -> {
                    selectedClasses.forEach { cid ->
                        val snap = kidsColFor(instId).whereEqualTo("category", cid).get().await()
                        kidsForTarget.addAll(snap.documents)
                    }
                }
                "specific_kids" -> {
                    selectedKids.forEach { kidId ->
                        val doc = kidsColFor(instId).document(kidId).get().await()
                        if (doc.exists()) kidsForTarget.add(doc)
                    }
                }
            }

            // Create message history doc (inst-scoped)
            val msgRef = messagesColFor(instId).document()
            val now = com.google.firebase.Timestamp.now()
            val msgData = hashMapOf(
                "id" to msgRef.id,
                "type" to "bulk",
                "title" to (title ?: ""),
                "content" to text,
                "createdAt" to now,
                "sentBy" to senderUid,
                "instId" to instId
            )
            msgRef.set(msgData).await()

            // For kid-based recipients (parents)
            var sent = 0
            for (kidDoc in kidsForTarget) {
                val kidId = kidDoc.id
                val kidName = kidDoc.getString("name") ?: ""
                val parentPhone = kidDoc.getString("parentContact") ?: ""
                val logRef = msgRef.collection("logs").document()
                val log = mapOf(
                    "kidId" to kidId,
                    "kidName" to kidName,
                    "to" to parentPhone,
                    "text" to text.take(500),
                    "status" to "queued",
                    "createdAt" to now,
                    "senderUid" to senderUid
                )
                logRef.set(log).await()
                sent++
            }

            // If target == all_staff, create logs for staff recipients
            if (target == "all_staff") {
                val snap = membersColFor(instId).whereEqualTo("role", "staff").get().await()
                for (m in snap.documents) {
                    val staffUid = m.getString("uid") ?: m.id
                    val logRef = msgRef.collection("logs").document()
                    val log = mapOf(
                        "recipientUid" to staffUid,
                        "text" to text.take(500),
                        "status" to "queued",
                        "createdAt" to now,
                        "senderUid" to senderUid
                    )
                    logRef.set(log).await()
                    sent++
                }
            }

            callback(Result.success(msgRef.id))
        } catch (ex: Exception) {
            Log.e(TAG_REPO, "sendBulkMessage failed: ${ex.message}", ex)
            callback(Result.failure(ex))
        }
    }

    fun getOrCreateInstitutionByName(
        name: String,
        adminUid: String,
        adminEmail: String?,
        callback: (ok: Boolean, instId: String?) -> Unit
    ) {
        try {
            val q = institutionsCol.whereEqualTo("name", name).get()
            q.addOnSuccessListener { snap ->
                if (!snap.isEmpty) {
                    callback(true, snap.documents.first().id)
                    return@addOnSuccessListener
                }
                // create new
                val newId = institutionsCol.document().id
                val instRef = institutionsCol.document(newId)
                val doc = mapOf(
                    "id" to newId,
                    "name" to name,
                    "createdAt" to Timestamp.now(),
                    "createdBy" to adminUid
                )
                instRef.set(doc)
                    .addOnSuccessListener {
                        val member = mapOf(
                            "uid" to adminUid,
                            "role" to "admin",
                            "email" to (adminEmail ?: ""),
                            "joinedAt" to Timestamp.now(),
                            "instId" to newId
                        )
                        instRef.collection("members").document(adminUid).set(member)
                            .addOnSuccessListener { callback(true, newId) }
                            .addOnFailureListener { _ -> callback(true, newId) } // still return id
                    }
                    .addOnFailureListener { e -> callback(false, null) }
            }.addOnFailureListener { e -> callback(false, null) }
        } catch (e: Exception) { callback(false, null) }
    }

    // internal helper (keeps inst-scoped messages under messages collection)
    private fun createBulkMessageAndLogs(
        senderUid: String,
        title: String?,
        content: String,
        recipientUids: List<String>,
        instId: String?,
        callback: (Result<String>) -> Unit
    ) {
        try {
            val msgDocRef = if (instId.isNullOrBlank()) messagesCol.document() else messagesColFor(instId).document()
            val now = Timestamp.now()
            val msgData = hashMapOf(
                "id" to msgDocRef.id,
                "type" to "bulk",
                "title" to (title ?: ""),
                "content" to content,
                "createdAt" to now,
                "sentBy" to senderUid,
                "recipients" to recipientUids,
                "instId" to instId
            )
            msgDocRef.set(msgData)
                .addOnSuccessListener {
                    val logsColRef = msgDocRef.collection("logs")
                    val batch = firestore.batch()
                    recipientUids.forEach { ruid ->
                        val logRef = logsColRef.document()
                        val logDoc = hashMapOf(
                            "recipientUid" to ruid,
                            "status" to "queued",
                            "createdAt" to now,
                            "previewText" to if (content.length > 120) content.take(117) + "..." else content
                        )
                        batch.set(logRef, logDoc)
                    }
                    batch.commit()
                        .addOnSuccessListener { callback(Result.success(msgDocRef.id)) }
                        .addOnFailureListener { e -> callback(Result.failure(e)) }
                }
                .addOnFailureListener { e -> callback(Result.failure(e)) }
        } catch (e: Exception) {
            callback(Result.failure(e))
        }
    }

    // -----------------------
    // Additional convenience readers
    // -----------------------

    fun getInstitution(instId: String?, callback: (DocumentSnapshot?) -> Unit) {
        if (instId.isNullOrBlank()) { callback(null); return }
        institutionsCol.document(instId).get()
            .addOnSuccessListener { snap -> callback(snap) }
            .addOnFailureListener { e ->
                Log.e(TAG_REPO, "getInstitution failed: ${e.message}", e)
                callback(null)
            }
    }

    fun updateInstitution(instId: String?, data: Map<String, Any>, callback: (Boolean) -> Unit) {
        if (instId.isNullOrBlank()) { callback(false); return }
        institutionsCol.document(instId).set(data, com.google.firebase.firestore.SetOptions.merge())
            .addOnSuccessListener { callback(true) }
            .addOnFailureListener { e ->
                Log.e(TAG_REPO, "updateInstitution failed: ${e.message}", e)
                callback(false)
            }
    }

    fun getCategoriesForInstitution(instId: String?, callback: (List<Pair<String, String>>) -> Unit) {
        if (instId.isNullOrBlank()) { callback(emptyList()); return }
        institutionsCol.document(instId).collection("categories")
            .get()
            .addOnSuccessListener { snap ->
                val list = snap.documents.mapNotNull { d -> d.id to (d.getString("name") ?: "") }
                callback(list)
            }
            .addOnFailureListener { e ->
                Log.e(TAG_REPO, "getCategoriesForInstitution failed: ${e.message}", e)
                callback(emptyList())
            }
    }

    fun getSimpleKidsListForInstitution(instId: String?, callback: (List<Pair<String, String>>) -> Unit) {
        if (instId.isNullOrBlank()) { callback(emptyList()); return }
        kidsColFor(instId)
            .get()
            .addOnSuccessListener { snap ->
                val list = snap.documents.mapNotNull { d -> d.id to (d.getString("name") ?: "") }
                callback(list)
            }
            .addOnFailureListener { e ->
                Log.e(TAG_REPO, "getSimpleKidsListForInstitution failed: ${e.message}", e)
                callback(emptyList())
            }
    }

    fun getAttendanceForLastDays(instId: String?, days: Int, callback: (List<DocumentSnapshot>) -> Unit) {
        if (instId.isNullOrBlank()) { callback(emptyList()); return }
        try {
            val since = com.google.firebase.Timestamp(Date(System.currentTimeMillis() - days.toLong() * 24 * 60 * 60 * 1000))
            attendanceColFor(instId)
                .whereEqualTo("institutionId", instId)
                .whereGreaterThanOrEqualTo("dateTimestamp", since)
                .orderBy("dateTimestamp", com.google.firebase.firestore.Query.Direction.DESCENDING)
                .get()
                .addOnSuccessListener { snap -> callback(snap.documents) }
                .addOnFailureListener { e ->
                    Log.e(TAG_REPO, "getAttendanceForLastDays failed: ${e.message}", e)
                    callback(emptyList())
                }
        } catch (e: Exception) {
            Log.e(TAG_REPO, "getAttendanceForLastDays exception: ${e.message}", e)
            callback(emptyList())
        }
    }

    fun getKidsAndAttendanceForLastDays(instId: String?, days: Int, callback: (Pair<List<DocumentSnapshot>, List<DocumentSnapshot>>) -> Unit) {
        if (instId.isNullOrBlank()) { callback(Pair(emptyList(), emptyList())); return }
        try {
            val since = com.google.firebase.Timestamp(Date(System.currentTimeMillis() - days.toLong() * 24 * 60 * 60 * 1000))
            kidsColFor(instId).get()
                .addOnSuccessListener { kidsSnap ->
                    attendanceColFor(instId).whereGreaterThanOrEqualTo("dateTimestamp", since).get()
                        .addOnSuccessListener { attSnap ->
                            callback(Pair(kidsSnap.documents, attSnap.documents))
                        }
                        .addOnFailureListener { e ->
                            Log.e(TAG_REPO, "attendance fetch failed: ${e.message}", e)
                            callback(Pair(kidsSnap.documents, emptyList()))
                        }
                }
                .addOnFailureListener { e ->
                    Log.e(TAG_REPO, "kids fetch failed: ${e.message}", e)
                    callback(Pair(emptyList(), emptyList()))
                }
        } catch (e: Exception) {
            Log.e(TAG_REPO, "getKidsAndAttendanceForLastDays exception: ${e.message}", e)
            callback(Pair(emptyList(), emptyList()))
        }
    }
    /**
     * Create parent "member" document (phone-based doc id) and add kid to institutions/{instId}/kids.
     * NOTE: This does NOT create a Firebase Auth user. Use the Cloud Function approach to create Auth users.
     *
     * Callback returns Result.success(kidId) or Result.failure(Exception)
     */
    fun createParentAccountAndAddKid(
        instIdInput: String?,
        kid: Kid,
        parentPhone10: String,
        parentName: String?,
        parentEmail: String?,
        imageUri: android.net.Uri?,
        callback: (Result<String>) -> Unit
    ) {
        if (instIdInput.isNullOrBlank()) {
            callback(Result.failure(Exception("No institution id")))
            return
        }

        try {
            val instId = instIdInput
            val normalized = "+91${parentPhone10.filter { it.isDigit() }.takeLast(10)}"
            val memberDocId = normalized // use phone as member id (consistent with inviteStaffMemberByPhone)

            // Build member map
            val member = hashMapOf(
                "uid" to memberDocId,
                "displayName" to (parentName ?: ""),
                "phone" to normalized,
                "role" to "parent",
                "joinedAt" to com.google.firebase.Timestamp.now(),
                "email" to (parentEmail ?: ""),
                "instId" to instId
            )

            // first, write member doc to inst-scoped members collection
            val membersRef = institutionsCol.document(instId).collection("members").document(memberDocId)
            membersRef.set(member)
                .addOnSuccessListener {
                    // now upload image if present, then add kid document
                    val doSaveKid: (String?) -> Unit = { imageUrl ->
                        try {
                            val col = kidsColFor(instId)
                            val generatedId = if (kid.id.isBlank()) col.document().id else kid.id
                            // Construct kid payload, include parentContact and parentUid for parent linking
                            val kidDoc = hashMapOf(
                                "id" to generatedId,
                                "name" to kid.name,
                                "category" to (kid.category ?: ""),
                                "parentName" to (parentName ?: kid.parentName ?: ""),
                                "parentContact" to parentPhone10,
                                "parentEmail" to (parentEmail ?: kid.parentEmail ?: ""),
                                "parentUid" to memberDocId, // important for parent-specific rules
                                "birthday" to (kid.birthday ?: ""),
                                "notes" to (kid.notes ?: ""),
                                "imageUrl" to (imageUrl ?: kid.imageUrl ?: ""),
                                "isPresent" to (kid.isPresent ?: false),
                                "institutionId" to instId
                            )
                            col.document(generatedId)
                                .set(kidDoc)
                                .addOnSuccessListener {
                                    callback(Result.success(generatedId))
                                }
                                .addOnFailureListener { e ->
                                    callback(Result.failure(e))
                                }
                        } catch (e: Exception) {
                            callback(Result.failure(e))
                        }
                    }

                    if (imageUri != null) {
                        // upload image then save kid with image url
                        val generatedKidId = if (kid.id.isBlank()) institutionsCol.document(instId).collection("kids").document().id else kid.id
                        val storagePath = "kids/${generatedKidId}.jpg"
                        val storageRef = storage.reference.child(storagePath)
                        storageRef.putFile(imageUri)
                            .addOnSuccessListener {
                                storageRef.downloadUrl
                                    .addOnSuccessListener { uri ->
                                        doSaveKid(uri.toString())
                                    }
                                    .addOnFailureListener { e -> callback(Result.failure(e)) }
                            }
                            .addOnFailureListener { e -> callback(Result.failure(e)) }
                    } else {
                        doSaveKid(null)
                    }
                }
                .addOnFailureListener { e ->
                    callback(Result.failure(e))
                }
        } catch (ex: Exception) {
            callback(Result.failure(ex))
        }
    }
    /**
     * Create staff member account (Firestore only).
     * - Does NOT create Firebase Auth user (client-side cannot safely do that).
     * - Creates institution member entry.
     * - Returns Result.success(uid) where uid = "+91<phone10>".
     */
    fun createStaffAccountAndMember(
        instId: String?,
        phone10: String,
        displayName: String?,
        staffId: String,
        role: String = "staff",
        callback: (Result<String>) -> Unit
    ) {
        if (instId.isNullOrBlank()) {
            callback(Result.failure(Exception("No institution id")))
            return
        }

        try {
            val normalizedPhone = "+91${phone10.filter { it.isDigit() }.takeLast(10)}"
            val memberUid = normalizedPhone      // consistent with your parent implementation
            val staffEmail = "${phone10}@staff.daycare.local"

            val memberDoc = hashMapOf(
                "uid" to memberUid,
                "displayName" to (displayName ?: ""),
                "phone" to normalizedPhone,
                "email" to staffEmail,
                "staffId" to staffId,     // password equivalent
                "role" to role,           // "staff"
                "joinedAt" to com.google.firebase.Timestamp.now(),
                "instId" to instId
            )

            // Write inside institution members collection
            institutionsCol.document(instId)
                .collection("members")
                .document(memberUid)
                .set(memberDoc)
                .addOnSuccessListener {
                    callback(Result.success(memberUid))  // return uid
                }
                .addOnFailureListener { e ->
                    callback(Result.failure(e))
                }

        } catch (e: Exception) {
            callback(Result.failure(e))
        }
    }


    /**
     * Fetch all kids for a given institution where parentUid matches the provided uid.
     * Used by ParentDashboardScreen to show a parent their own child(ren).
     */
    fun getKidsByParentUid(
        instId: String,
        parentUid: String,
        callback: (List<Kid>) -> Unit
    ) {
        if (instId.isBlank() || parentUid.isBlank()) {
            callback(emptyList())
            return
        }
        kidsColFor(instId)
            .whereEqualTo("parentUid", parentUid)
            .get()
            .addOnSuccessListener { snap ->
                val list = snap.documents.mapNotNull { doc ->
                    try {
                        val k = doc.toObject(Kid::class.java) ?: return@mapNotNull null
                        k.copy(id = doc.id)
                    } catch (e: Exception) {
                        Log.w(TAG_REPO, "getKidsByParentUid: parse error ${e.message}")
                        null
                    }
                }
                callback(list)
            }
            .addOnFailureListener { e ->
                Log.e(TAG_REPO, "getKidsByParentUid failed: ${e.message}")
                callback(emptyList())
            }
    }

    /**
     * Returns up to 20 most-recent institution-wide messages for display on the parent dashboard.
     */
    fun getRecentMessagesForParent(
        instId: String,
        callback: (List<Pair<String, String>>) -> Unit
    ) {
        if (instId.isBlank()) {
            callback(emptyList())
            return
        }
        messagesColFor(instId)
            .orderBy("createdAt", com.google.firebase.firestore.Query.Direction.DESCENDING)
            .limit(20)
            .get()
            .addOnSuccessListener { snap ->
                val list = snap.documents.mapNotNull { doc ->
                    val title = doc.getString("title") ?: doc.getString("content") ?: ""
                    val createdAt = doc.getTimestamp("createdAt")
                    val dateFmt = if (createdAt != null) {
                        java.text.SimpleDateFormat("dd MMM yyyy, hh:mm a", java.util.Locale.getDefault())
                            .format(createdAt.toDate())
                    } else ""
                    if (title.isNotBlank()) Pair(title, dateFmt) else null
                }
                callback(list)
            }
            .addOnFailureListener { e ->
                Log.e(TAG_REPO, "getRecentMessagesForParent failed: ${e.message}")
                callback(emptyList())
            }
    }

    // End of object
}
