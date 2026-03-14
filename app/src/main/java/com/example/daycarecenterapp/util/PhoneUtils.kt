package com.example.daycarecenterapp.util

fun isValidIndianPhone10(phone: String): Boolean {
    val digits = phone.filter { it.isDigit() }
    return digits.length == 10
}

fun toE164(phone10: String): String = "+91${phone10.filter { it.isDigit() }}"