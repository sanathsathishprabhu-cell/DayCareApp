package com.example.daycarecenterapp.data.local

import android.content.Context
import android.content.SharedPreferences

data class Session(
    val uid: String?,
    val displayName: String?,
    val email: String?,
    val activeInstitutionId: String?,
    val role: String?
)

object SessionManager {
    private const val PREFS = "daycare_session_prefs"
    private const val KEY_UID = "uid"
    private const val KEY_DISPLAY_NAME = "display_name"
    private const val KEY_EMAIL = "email"
    private const val KEY_ACTIVE_INST = "active_institution_id"
    private const val KEY_ROLE = "role" // "admin" or "staff"

    // optional app context for direct access
    private var appContext: Context? = null

    /** Call once at app startup (e.g. MainActivity.onCreate or Application.onCreate) */
    fun init(context: Context) {
        appContext = context.applicationContext
    }

    private fun prefs(context: Context): SharedPreferences =
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)

    fun setSession(
        context: Context,
        uid: String,
        displayName: String?,
        email: String?,
        institutionId: String,
        role: String
    ) {
        prefs(context).edit().apply {
            putString(KEY_UID, uid)
            putString(KEY_DISPLAY_NAME, displayName)
            putString(KEY_EMAIL, email)
            putString(KEY_ACTIVE_INST, institutionId)
            putString(KEY_ROLE, role)
            apply()
        }
    }

    fun clearSession(context: Context) {
        prefs(context).edit().clear().apply()
    }

    fun getUid(context: Context): String? = prefs(context).getString(KEY_UID, null)
    fun getDisplayName(context: Context): String? = prefs(context).getString(KEY_DISPLAY_NAME, null)
    fun getEmail(context: Context): String? = prefs(context).getString(KEY_EMAIL, null)
    fun getActiveInstitutionId(context: Context): String? =
        prefs(context).getString(KEY_ACTIVE_INST, null)

    fun getRole(context: Context): String? = prefs(context).getString(KEY_ROLE, null)

    // convenience: return all session fields at once
    fun getSession(context: Context): Session {
        return Session(
            uid = getUid(context),
            displayName = getDisplayName(context),
            email = getEmail(context),
            activeInstitutionId = getActiveInstitutionId(context),
            role = getRole(context)
        )
    }

    // convenience: nullable getter alias
    fun getActiveInstitutionIdOrNull(context: Context): String? = getActiveInstitutionId(context)

    // NEW: direct getter using stored app context (may be null if not initialized)
    fun getActiveInstitutionIdDirect(): String? {
        val c = appContext ?: return null
        return getActiveInstitutionId(c)
    }

    // convenience boolean
    fun isSignedIn(context: Context) = getUid(context) != null
}
