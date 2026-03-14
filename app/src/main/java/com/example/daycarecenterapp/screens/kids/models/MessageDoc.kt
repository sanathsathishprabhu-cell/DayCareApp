package com.example.daycarecenterapp.screens.kids.models

import com.google.firebase.Timestamp

data class MessageDoc(
    val id: String = "",
    val type: String = "attendance", // 'attendance' | 'bulk' | 'direct'
    val title: String? = null,
    val content: String = "",
    val createdAt: Timestamp? = null,
    val sentBy: String? = null,
    val recipients: List<String> = emptyList() // list of recipient UIDs
)