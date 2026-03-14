package com.example.daycarecenterapp.viewmodels

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.daycarecenterapp.repository.FirebaseRepository
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
import java.util.*

// UI models
data class BirthdayItem(
    val name: String,
    val birthday: String,
    val className: String?
)

data class AdminDashboardState(
    val totalKids: Int = 0,
    val kidsPresent: Int = 0,
    val kidsAbsent: Int = 0,
    val totalStaff: Int = 0,
    val upcomingBirthdays: List<BirthdayItem> = emptyList()
)

class AdminDashboardViewModel : ViewModel() {

    private val _uiState = MutableStateFlow(AdminDashboardState())
    val uiState: StateFlow<AdminDashboardState> = _uiState

    /**
     * Load dashboard counts for a specific institution.
     * instId MUST be non-null and valid.
     */
    fun loadCounts(instId: String) {
        if (instId.isBlank()) return

        viewModelScope.launch {
            // 1️⃣ Total kids
            FirebaseRepository.getTotalKidsCountForInstitution(instId) { totalKids ->

                // 2️⃣ Kids present today
                val today = todayDateString()
                FirebaseRepository.getKidsPresentCountForDate(instId, today) { presentCount ->

                    // 3️⃣ Total staff
                    FirebaseRepository.getTotalStaffCountForInstitution(instId) { totalStaff ->

                        // 4️⃣ Upcoming birthdays (next 7 days)
                        FirebaseRepository.getUpcomingBirthdaysForInstitution(instId, 7) { rawList ->
                            val birthdays = rawList.map {
                                BirthdayItem(
                                    name = it["name"] ?: "",
                                    birthday = it["birthday"] ?: "",
                                    className = it["classId"]
                                )
                            }

                            val absent = (totalKids - presentCount).coerceAtLeast(0)

                            _uiState.value = AdminDashboardState(
                                totalKids = totalKids,
                                kidsPresent = presentCount,
                                kidsAbsent = absent,
                                totalStaff = totalStaff,
                                upcomingBirthdays = birthdays
                            )
                        }
                    }
                }
            }
        }
    }

    private fun todayDateString(): String {
        val fmt = SimpleDateFormat("yyyy-MM-dd", Locale.getDefault())
        return fmt.format(Date())
    }
}
