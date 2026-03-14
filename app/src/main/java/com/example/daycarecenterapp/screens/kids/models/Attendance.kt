package com.example.daycarecenterapp.screens.kids.models

import com.google.firebase.Timestamp

data class Attendance(
    val id: String = "",
    val kidId: String = "",
    val date: String = "", // YYYY-MM-DD
    val inAt: Timestamp? = null,
    val outAt: Timestamp? = null,
    val markedBy: String? = null // staff uid
)