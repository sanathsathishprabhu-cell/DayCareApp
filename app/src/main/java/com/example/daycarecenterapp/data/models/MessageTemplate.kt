package com.example.daycarecenterapp.data.models

data class MessageTemplate(
    val id: String = "",
    val title: String = "",         // optional human-friendly title
    val text: String = "",          // template body e.g. "Hi {ParentName}, {KidName} is absent on {Date}."
    val placeholders: List<String> = emptyList(), // ordered placeholder names, e.g. ["ParentName","KidName","Date"]
    val perKid: List<String> = emptyList()
    // subset of placeholders that are per-kid e.g. ["KidName"]
)
