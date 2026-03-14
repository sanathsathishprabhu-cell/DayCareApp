package com.example.daycarecenterapp.screens.kids.models

import com.google.firebase.Timestamp
import com.google.firebase.firestore.IgnoreExtraProperties
import com.google.firebase.firestore.PropertyName

@IgnoreExtraProperties
data class Kid(

    // ❌ REMOVED @DocumentId
    // id will be set manually using doc.id
    val id: String = "",

    val name: String = "",
    val category: String = "",
    val parentName: String = "",
    val parentContact: String = "",
    val parentEmail: String = "",
    val parentUid: String = "",          // 🔥 REQUIRED (was missing)
    val birthday: String = "",
    val notes: String = "",
    val imageUrl: String = "",

    // Backwards-compatible present flag
    @get:PropertyName("present")
    @set:PropertyName("present")
    var isPresent: Boolean = false,

    // explicit IN / OUT fields
    @get:PropertyName("in")
    @set:PropertyName("in")
    var isIn: Boolean = false,

    @get:PropertyName("out")
    @set:PropertyName("out")
    var isOut: Boolean = false,

    // Attendance metadata
    val inAt: Timestamp? = null,
    val outAt: Timestamp? = null,
    val inBy: String? = null,
    val outBy: String? = null,

    val lastMarkedDate: String? = null,

    // Tenant
    val institutionId: String = ""
)

enum class KidCategory(val displayName: String) {
    DAYCARE("Daycare"),
    PLAYSCHOOL("PlaySchool"),
    LKG("LKG"),
    UKG("UKG")
}
