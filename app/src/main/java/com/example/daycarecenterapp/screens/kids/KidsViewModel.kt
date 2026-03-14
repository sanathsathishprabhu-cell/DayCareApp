package com.example.daycarecenterapp.screens.kids

import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.daycarecenterapp.data.local.SessionManager
import com.example.daycarecenterapp.repository.FirebaseRepository
import com.example.daycarecenterapp.screens.kids.models.Kid
import com.example.daycarecenterapp.screens.kids.models.KidCategory
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.ListenerRegistration
import kotlinx.coroutines.flow.*
import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
import java.util.*

class KidsViewModel : ViewModel() {

    companion object {
        const val DEFAULT_INST_ID = "kidzeeyeyyadi"
    }

    private val TAG = "KidsViewModel"

    private val _kids = MutableStateFlow<List<Kid>>(emptyList())
    val kids: StateFlow<List<Kid>> = _kids.asStateFlow()

    private val dateFormat = SimpleDateFormat("yyyy-MM-dd", Locale.getDefault())

    private var listenerRegistration: ListenerRegistration? = null
    private var currentInstId: String? = null

    /* ---------- Derived stats ---------- */

    val totalKids: StateFlow<Int> =
        kids.map { it.size }.stateIn(viewModelScope, SharingStarted.Eagerly, 0)

    val presentCount: StateFlow<Int> =
        kids.map { it.count { k -> k.isPresent } }
            .stateIn(viewModelScope, SharingStarted.Eagerly, 0)

    val absentCount: StateFlow<Int> =
        kids.map { it.count { k -> !k.isPresent } }
            .stateIn(viewModelScope, SharingStarted.Eagerly, 0)

    /* ---------- Institution ---------- */

    fun setInstitution(instId: String?) {
        startListening(resolveInstId(instId))
    }

    private fun resolveInstId(instId: String?): String {
        return when {
            !instId.isNullOrBlank() -> instId
            !SessionManager.getActiveInstitutionIdDirect().isNullOrBlank() ->
                SessionManager.getActiveInstitutionIdDirect()!!
            else -> DEFAULT_INST_ID
        }
    }

    /* ---------- Firestore listener ---------- */

    fun startListening(instId: String?) {
        if (instId.isNullOrBlank()) {
            Log.e(TAG, "❌ startListening called with blank instId")
            _kids.value = emptyList()
            return
        }

        if (instId == currentInstId && listenerRegistration != null) return

        listenerRegistration?.remove()
        currentInstId = instId

        Log.d(TAG, "🔥 LISTENING TO INSTITUTION: $instId")

        listenerRegistration =
            FirebaseRepository.listenToFirebaseKidsForInstitution(
                instId,
                onChange = { list ->
                    Log.d(TAG, "🔥 SNAPSHOT kids=${list.size}")
                    _kids.value = normalizeAttendanceForToday(list)
                },
                onError = { e ->
                    Log.e(TAG, "Kids listener error", e)
                    _kids.value = emptyList()
                }
            )
    }


    override fun onCleared() {
        listenerRegistration?.remove()
        super.onCleared()
    }

    /* ---------- Attendance ---------- */

    fun toggleAttendanceIn(instId: String?, kidId: String, isIn: Boolean) {
        val tenant = resolveInstId(instId)
        val uid = FirebaseAuth.getInstance().currentUser?.uid ?: return
        val today = dateFormat.format(Date())

        _kids.value = _kids.value.map {
            if (it.id == kidId)
                it.copy(isPresent = isIn, isIn = isIn, isOut = !isIn, lastMarkedDate = today)
            else it
        }

        viewModelScope.launch {
            FirebaseRepository.updateAttendanceIn(tenant, kidId, isIn, uid) {}
        }
    }

    fun toggleAttendanceOut(instId: String?, kidId: String, isOut: Boolean) {
        val tenant = resolveInstId(instId)
        val uid = FirebaseAuth.getInstance().currentUser?.uid ?: return
        val today = dateFormat.format(Date())

        _kids.value = _kids.value.map {
            if (it.id == kidId)
                it.copy(isPresent = !isOut, isOut = isOut, isIn = !isOut, lastMarkedDate = today)
            else it
        }

        viewModelScope.launch {
            FirebaseRepository.updateAttendanceOut(tenant, kidId, isOut, uid) {}
        }
    }

    /* ---------- Helpers ---------- */

    fun kidsByCategory(category: KidCategory): StateFlow<List<Kid>> =
        kids.map { it.filter { k -> k.category.equals(category.name, true) } }
            .stateIn(viewModelScope, SharingStarted.Eagerly, emptyList())

    fun refreshKids(instId: String?) {
        FirebaseRepository.getAllKidsForInstitution(resolveInstId(instId)) {
            _kids.value = normalizeAttendanceForToday(it)
        }
    }

    private fun normalizeAttendanceForToday(list: List<Kid>): List<Kid> {
        val today = dateFormat.format(Date())
        return list.map { kid ->
            if (kid.lastMarkedDate == today) kid
            else kid.copy(isPresent = false, isIn = false, isOut = false, lastMarkedDate = null)
        }
    }
}
