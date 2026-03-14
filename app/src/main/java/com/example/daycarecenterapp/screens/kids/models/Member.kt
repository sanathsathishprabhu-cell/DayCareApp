package com.example.daycarecenterapp.screens.kids.models

import com.google.firebase.Timestamp

data class Member(
    val uid: String = "",
    val displayName: String = "",
    val email: String? = null,
    val phone: String = "", // stored as +91XXXXXXXXXX
    val role: String = "parent", // 'admin' | 'staff' | 'parent'
    val photoUrl: String? = null,
    val createdAt: Timestamp? = null,
    val active: Boolean = true
)