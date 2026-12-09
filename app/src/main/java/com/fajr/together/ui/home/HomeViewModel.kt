package com.fajr.together.ui.home

import androidx.lifecycle.ViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update

enum class WakeStatus {
    SLEEPING,
    AWAKE,
    RINGING
}

data class GroupMember(
    val id: String,
    val name: String,
    val zone: String,
    val status: WakeStatus,
    val wakeTime: String = ""
)

data class HomeUiState(
    val groupName: String = "مجموعة الفجر الكبرى",
    val groupCode: String = "FAJR-88",
    val currentUserZone: String = "حي السلام",
    val isZoneSplitEnabled: Boolean = true,
    val autoSplitThreshold: Int = 5,
    val selectedZoneFilter: String = "الكل",
    val isCurrentUserAwake: Boolean = false,
    val isAlertSent: Boolean = false,
    val members: List<GroupMember> = listOf(
        GroupMember("1", "أنت", "حي السلام", WakeStatus.SLEEPING),
        GroupMember("2", "أحمد", "حي السلام", WakeStatus.AWAKE, "05:10"),
        GroupMember("3", "خالد", "حي السلام", WakeStatus.SLEEPING),
        GroupMember("4", "عمر", "حي النور", WakeStatus.SLEEPING),
        GroupMember("5", "يوسف", "حي النور", WakeStatus.SLEEPING),
        GroupMember("6", "بلال", "وسط المدينة", WakeStatus.AWAKE, "05:12"),
        GroupMember("7", "طارق", "وسط المدينة", WakeStatus.SLEEPING)
    )
) {
    // استخراج المناطق المتوفرة تلقائياً من الأعضاء
    val availableZones: List<String>
        get() = listOf("الكل") + members.map { it.zone }.distinct()

    // تفعيل التقسيم التلقائي عند تجاوز العدد الحد المحدد
    val isAutoSplitActive: Boolean
        get() = isZoneSplitEnabled && members.size >= autoSplitThreshold

    // الأعضاء المعروضون حسب المنطقة المختارة
    val visibleMembers: List<GroupMember>
        get() = if (!isAutoSplitActive || selectedZoneFilter == "الكل") {
            members
        } else {
            members.filter { it.zone == selectedZoneFilter }
        }
}

class HomeViewModel : ViewModel() {

    private val _uiState = MutableStateFlow(HomeUiState())
    val uiState: StateFlow<HomeUiState> = _uiState.asStateFlow()

    fun selectZoneFilter(zone: String) {
        _uiState.update { it.copy(selectedZoneFilter = zone) }
    }

    fun toggleZoneSplit(enabled: Boolean) {
        _uiState.update { state ->
            state.copy(
                isZoneSplitEnabled = enabled,
                selectedZoneFilter = if (enabled) state.currentUserZone else "الكل"
            )
        }
    }

    fun updateUserZone(newZone: String) {
        if (newZone.isBlank()) return
        val cleanZone = newZone.trim()
        _uiState.update { state ->
            val updatedMembers = state.members.map { member ->
                if (member.id == "1") member.copy(zone = cleanZone) else member
            }
            state.copy(
                currentUserZone = cleanZone,
                selectedZoneFilter = if (state.isAutoSplitActive) cleanZone else "الكل",
                members = updatedMembers
            )
        }
    }

    // إيقاظ أعضاء المنطقة المختارة (أو كامل المجموعة إذا كان الفلتر على "الكل")
    fun wakeUpAndAlertGroup() {
        _uiState.update { state ->
            val targetZone = if (state.isAutoSplitActive && state.selectedZoneFilter != "الكل") {
                state.selectedZoneFilter
            } else {
                null
            }

            val updatedMembers = state.members.map { member ->
                when {
                    member.id == "1" -> member.copy(status = WakeStatus.AWAKE, wakeTime = "05:15")
                    member.status == WakeStatus.SLEEPING && (targetZone == null || member.zone == targetZone) -> {
                        member.copy(status = WakeStatus.RINGING)
                    }
                    else -> member
                }
            }
            state.copy(
                isCurrentUserAwake = true,
                isAlertSent = true,
                members = updatedMembers
            )
        }
    }

    fun resetDemo() {
        val currentZone = _uiState.value.currentUserZone
        _uiState.value = HomeUiState(currentUserZone = currentZone).let { initial ->
            initial.copy(
                members = initial.members.map {
                    if (it.id == "1") it.copy(zone = currentZone) else it
                }
            )
        }
    }
}
