package com.fajr.together.ui.home

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.fajr.together.data.FajrRepository
import com.fajr.together.data.GroupMember
import com.fajr.together.data.MathChallenge
import com.fajr.together.data.UserProfile
import com.fajr.together.data.WakeStatus
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlin.random.Random

data class HomeUiState(
    val isSetupComplete: Boolean = false,
    val isCloudConnected: Boolean = false,
    val userProfile: UserProfile = UserProfile(),
    val groupName: String = "مجموعة الفجر",
    val groupCode: String = "FAJR-88",
    val isZoneSplitEnabled: Boolean = true,
    val autoSplitThreshold: Int = 5,
    val selectedZoneFilter: String = "الكل",
    val isCurrentUserAwake: Boolean = false,
    val isCurrentUserPrayed: Boolean = false,
    val isAlertSent: Boolean = false,
    val activeMathChallenge: MathChallenge? = null,
    val mathAnswerInput: String = "",
    val mathErrorText: String? = null,
    val members: List<GroupMember> = emptyList()
) {
    val availableZones: List<String>
        get() = listOf("الكل") + members.map { it.zone }.distinct()

    val isAutoSplitActive: Boolean
        get() = isZoneSplitEnabled && members.size >= autoSplitThreshold

    val visibleMembers: List<GroupMember>
        get() = if (!isAutoSplitActive || selectedZoneFilter == "الكل") {
            members
        } else {
            members.filter { it.zone == selectedZoneFilter }
        }
}

class HomeViewModel(application: Application) : AndroidViewModel(application) {

    private val repository = FajrRepository(application)
    private val _uiState = MutableStateFlow(HomeUiState())
    val uiState: StateFlow<HomeUiState> = _uiState.asStateFlow()

    private var observeJob: Job? = null

    init {
        val savedProfile = repository.getSavedProfile()
        val savedGroupCode = repository.getSavedGroupCode()
        val savedGroupName = repository.getSavedGroupName()
        val cloudReady = repository.isCloudConnected()

        if (savedProfile != null && !savedGroupCode.isNullOrBlank()) {
            _uiState.update {
                it.copy(
                    isSetupComplete = true,
                    isCloudConnected = cloudReady,
                    userProfile = savedProfile,
                    groupCode = savedGroupCode,
                    groupName = savedGroupName
                )
            }
            startObservingGroup(savedGroupCode, savedProfile)
        } else {
            _uiState.update {
                it.copy(
                    isSetupComplete = false,
                    isCloudConnected = cloudReady,
                    userProfile = savedProfile ?: UserProfile()
                )
            }
        }
    }

    fun completeOnboarding(profile: UserProfile, isCreatingGroup: Boolean, groupNameOrCode: String) {
        viewModelScope.launch {
            val savedProfile = repository.saveProfile(profile)
            val (code, name) = if (isCreatingGroup) {
                repository.createGroup(groupNameOrCode, savedProfile)
            } else {
                repository.joinGroup(groupNameOrCode, savedProfile)
            }
            _uiState.update {
                it.copy(
                    isSetupComplete = true,
                    userProfile = savedProfile,
                    groupCode = code,
                    groupName = name,
                    isCurrentUserAwake = false,
                    isCurrentUserPrayed = false,
                    isAlertSent = false
                )
            }
            startObservingGroup(code, savedProfile)
        }
    }

    fun updateProfileOnly(updated: UserProfile) {
        viewModelScope.launch {
            val saved = repository.saveProfile(updated)
            _uiState.update { it.copy(userProfile = saved) }
            startObservingGroup(_uiState.value.groupCode, saved)
        }
    }

    fun switchOrLeaveGroup() {
        observeJob?.cancel()
        repository.leaveGroup()
        _uiState.update {
            it.copy(
                isSetupComplete = false,
                isCurrentUserAwake = false,
                isCurrentUserPrayed = false,
                isAlertSent = false,
                activeMathChallenge = null
            )
        }
    }

    private fun startObservingGroup(groupCode: String, profile: UserProfile) {
        observeJob?.cancel()
        observeJob = viewModelScope.launch {
            repository.observeGroupMembers(groupCode, profile).collect { membersList ->
                val me = membersList.find { it.id == profile.userId }
                val amIRinging = me?.status == WakeStatus.RINGING
                val currentChallenge = _uiState.value.activeMathChallenge

                _uiState.update { state ->
                    state.copy(
                        members = membersList,
                        isCurrentUserAwake = me?.status == WakeStatus.AWAKE || me?.status == WakeStatus.PRAYED,
                        isCurrentUserPrayed = me?.status == WakeStatus.PRAYED,
                        activeMathChallenge = if (amIRinging && currentChallenge == null) {
                            generateMathChallenge()
                        } else if (!amIRinging) {
                            null
                        } else {
                            currentChallenge
                        }
                    )
                }
            }
        }
    }

    fun selectZoneFilter(zone: String) {
        _uiState.update { it.copy(selectedZoneFilter = zone) }
    }

    fun toggleZoneSplit(enabled: Boolean) {
        _uiState.update { state ->
            state.copy(
                isZoneSplitEnabled = enabled,
                selectedZoneFilter = if (enabled) state.userProfile.zone else "الكل"
            )
        }
    }

    fun updateUserZone(newZone: String) {
        if (newZone.isBlank()) return
        val updated = _uiState.value.userProfile.copy(zone = newZone.trim())
        updateProfileOnly(updated)
    }

    // زر الاستيقاظ وإرسال التنبيه للمجموعة (أو المنطقة المحددة)
    fun wakeUpAndAlertGroup() {
        viewModelScope.launch {
            val state = _uiState.value
            val targetZone = if (state.isAutoSplitActive && state.selectedZoneFilter != "الكل") {
                state.selectedZoneFilter
            } else {
                null
            }
            val updatedProfile = repository.wakeUpAndAlertGroup(
                groupCode = state.groupCode,
                currentUser = state.userProfile,
                targetZone = targetZone
            )
            _uiState.update {
                it.copy(
                    userProfile = updatedProfile,
                    isCurrentUserAwake = true,
                    isAlertSent = true
                )
            }
        }
    }

    // زر "أتممت الصلاة" لتأكيد إتمام صلاة الفجر وزيادة الرصيد
    fun confirmPrayerCompleted() {
        viewModelScope.launch {
            val state = _uiState.value
            val updatedProfile = repository.markPrayerCompleted(
                groupCode = state.groupCode,
                currentUser = state.userProfile
            )
            _uiState.update {
                it.copy(
                    userProfile = updatedProfile,
                    isCurrentUserPrayed = true
                )
            }
        }
    }

    // محاكاة استلام تنبيه إيقاظ مع مسألة حسابية للاختبار الفوري على الهاتف
    fun triggerIncomingWakeUpTest() {
        _uiState.update {
            it.copy(
                activeMathChallenge = generateMathChallenge(),
                mathAnswerInput = "",
                mathErrorText = null
            )
        }
    }

    fun onMathAnswerChanged(value: String) {
        _uiState.update {
            it.copy(
                mathAnswerInput = value.filter { ch -> ch.isDigit() },
                mathErrorText = null
            )
        }
    }

    fun submitMathChallenge() {
        val state = _uiState.value
        val challenge = state.activeMathChallenge ?: return
        val userAnswer = state.mathAnswerInput.toIntOrNull()

        if (userAnswer == challenge.correctAnswer) {
            viewModelScope.launch {
                val updatedProfile = repository.confirmWakeUpAfterMath(
                    groupCode = state.groupCode,
                    currentUser = state.userProfile
                )
                _uiState.update {
                    it.copy(
                        userProfile = updatedProfile,
                        activeMathChallenge = null,
                        mathAnswerInput = "",
                        mathErrorText = null,
                        isCurrentUserAwake = true
                    )
                }
            }
        } else {
            _uiState.update {
                it.copy(
                    mathErrorText = "إجابة غير صحيحة! ركّز وأعد الحساب لإيقاف الرنين",
                    mathAnswerInput = ""
                )
            }
        }
    }

    fun resetDemo() {
        repository.resetDemoMembers(_uiState.value.userProfile)
        _uiState.update {
            it.copy(
                isCurrentUserAwake = false,
                isCurrentUserPrayed = false,
                isAlertSent = false,
                activeMathChallenge = null
            )
        }
    }

    private fun generateMathChallenge(): MathChallenge {
        val a = Random.nextInt(12, 39)
        val b = Random.nextInt(11, 29)
        return MathChallenge(
            num1 = a,
            num2 = b,
            operator = "+",
            correctAnswer = a + b
        )
    }
}
