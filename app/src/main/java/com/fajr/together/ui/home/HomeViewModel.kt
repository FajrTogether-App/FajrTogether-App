package com.fajr.together.ui.home

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.fajr.together.data.DiagnosticReport
import com.fajr.together.data.FajrRepository
import com.fajr.together.data.GroupMember
import com.fajr.together.data.JoinRequest
import com.fajr.together.data.MathChallenge
import com.fajr.together.data.PublicGroupInfo
import com.fajr.together.data.UserProfile
import com.fajr.together.data.WakeStatus
import com.fajr.together.util.AlarmSoundManager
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
    val isCurrentUserAdmin: Boolean = false,
    val userProfile: UserProfile = UserProfile(),
    val groupName: String = "مجموعة الفجر",
    val groupCode: String = "4821",
    val pendingRequestGroupCode: String? = null,
    val pendingRequestGroupName: String = "",
    val publicGroups: List<PublicGroupInfo> = emptyList(),
    val pendingJoinRequests: List<JoinRequest> = emptyList(),
    val isZoneSplitEnabled: Boolean = true,
    val autoSplitThreshold: Int = 5,
    val selectedZoneFilter: String = "الكل",
    val isCurrentUserAwake: Boolean = false,
    val isCurrentUserPrayed: Boolean = false,
    val isIncomingAlarmActive: Boolean = false,
    val lastAlertTimestamp: Long = 0L,
    val activeMathChallenge: MathChallenge? = null,
    val mathAnswerInput: String = "",
    val mathErrorText: String? = null,
    val members: List<GroupMember> = emptyList(),
    val showDiagnostics: Boolean = false,
    val isRunningDiagnostics: Boolean = false,
    val diagnosticReport: DiagnosticReport? = null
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

    private val appContext = application.applicationContext
    private val repository = FajrRepository(application)
    private val _uiState = MutableStateFlow(HomeUiState())
    val uiState: StateFlow<HomeUiState> = _uiState.asStateFlow()

    private var observeMembersJob: Job? = null
    private var observeRequestsJob: Job? = null
    private var observeApprovalJob: Job? = null

    init {
        val savedProfile = repository.getSavedProfile()
        val savedGroupCode = repository.getSavedGroupCode()
        val savedGroupName = repository.getSavedGroupName()
        val pendingCode = repository.getPendingRequestGroupCode()
        val pendingName = repository.getPendingRequestGroupName()
        val cloudReady = repository.isCloudConnected()

        observePublicGroupsList()

        if (savedProfile != null && !savedGroupCode.isNullOrBlank()) {
            val adminFlag = repository.isGroupAdmin(savedGroupCode)
            _uiState.update {
                it.copy(
                    isSetupComplete = true,
                    isCloudConnected = cloudReady,
                    isCurrentUserAdmin = adminFlag,
                    userProfile = savedProfile,
                    groupCode = savedGroupCode,
                    groupName = savedGroupName
                )
            }
            startObservingGroup(savedGroupCode, savedProfile, adminFlag)
        } else {
            _uiState.update {
                it.copy(
                    isSetupComplete = false,
                    isCloudConnected = cloudReady,
                    userProfile = savedProfile ?: UserProfile(),
                    pendingRequestGroupCode = pendingCode,
                    pendingRequestGroupName = pendingName
                )
            }
            if (savedProfile != null && !pendingCode.isNullOrBlank()) {
                watchMyPendingApproval(pendingCode, pendingName, savedProfile)
            }
        }
    }

    fun openAndRunDiagnostics() {
        _uiState.update { it.copy(showDiagnostics = true, isRunningDiagnostics = true) }
        viewModelScope.launch {
            val report = repository.runFullDiagnostics()
            _uiState.update {
                it.copy(
                    isRunningDiagnostics = false,
                    diagnosticReport = report,
                    isCloudConnected = report.authSignedIn
                )
            }
        }
    }

    fun dismissDiagnostics() {
        _uiState.update { it.copy(showDiagnostics = false) }
    }

    private fun observePublicGroupsList() {
        viewModelScope.launch {
            repository.observePublicGroups().collect { list ->
                _uiState.update {
                    it.copy(
                        publicGroups = list,
                        isCloudConnected = repository.isCloudConnected()
                    )
                }
            }
        }
    }

    fun createGroupInstant(
        profile: UserProfile,
        groupName: String,
        isPublic: Boolean,
        requiresApproval: Boolean
    ) {
        viewModelScope.launch {
            val savedProfile = repository.saveProfile(profile)
            val (code, name) = repository.createGroupInstant(groupName, savedProfile, isPublic, requiresApproval)
            _uiState.update {
                it.copy(
                    isSetupComplete = true,
                    isCloudConnected = repository.isCloudConnected(),
                    isCurrentUserAdmin = true,
                    userProfile = savedProfile,
                    groupCode = code,
                    groupName = name,
                    pendingRequestGroupCode = null,
                    pendingRequestGroupName = "",
                    isCurrentUserAwake = false,
                    isCurrentUserPrayed = false
                )
            }
            startObservingGroup(code, savedProfile, isAdmin = true)
        }
    }

    fun joinGroupByCodeInstant(profile: UserProfile, codeInput: String) {
        viewModelScope.launch {
            val savedProfile = repository.saveProfile(profile)
            val (code, name) = repository.joinGroupByCodeInstant(codeInput, savedProfile)
            _uiState.update {
                it.copy(
                    isSetupComplete = true,
                    isCloudConnected = repository.isCloudConnected(),
                    isCurrentUserAdmin = false,
                    userProfile = savedProfile,
                    groupCode = code,
                    groupName = name,
                    pendingRequestGroupCode = null,
                    pendingRequestGroupName = "",
                    isCurrentUserAwake = false,
                    isCurrentUserPrayed = false
                )
            }
            startObservingGroup(code, savedProfile, isAdmin = false)
        }
    }

    fun requestJoinPublicGroup(profile: UserProfile, group: PublicGroupInfo) {
        viewModelScope.launch {
            val savedProfile = repository.saveProfile(profile)
            val joinedImmediately = repository.requestJoinPublicGroup(group, savedProfile)
            if (joinedImmediately) {
                _uiState.update {
                    it.copy(
                        isSetupComplete = true,
                        isCloudConnected = repository.isCloudConnected(),
                        isCurrentUserAdmin = false,
                        userProfile = savedProfile,
                        groupCode = group.groupCode,
                        groupName = group.groupName,
                        pendingRequestGroupCode = null,
                        pendingRequestGroupName = ""
                    )
                }
                startObservingGroup(group.groupCode, savedProfile, isAdmin = false)
            } else {
                _uiState.update {
                    it.copy(
                        userProfile = savedProfile,
                        pendingRequestGroupCode = group.groupCode,
                        pendingRequestGroupName = group.groupName
                    )
                }
                watchMyPendingApproval(group.groupCode, group.groupName, savedProfile)
            }
        }
    }

    fun cancelPendingRequest() {
        observeApprovalJob?.cancel()
        repository.leaveGroup()
        _uiState.update {
            it.copy(
                pendingRequestGroupCode = null,
                pendingRequestGroupName = ""
            )
        }
    }

    private fun watchMyPendingApproval(groupCode: String, groupName: String, profile: UserProfile) {
        observeApprovalJob?.cancel()
        observeApprovalJob = viewModelScope.launch {
            repository.observeMyMembershipApproval(groupCode, profile.userId).collect { approved ->
                if (approved) {
                    repository.completeApprovedJoin(groupCode, groupName)
                    _uiState.update {
                        it.copy(
                            isSetupComplete = true,
                            isCurrentUserAdmin = false,
                            groupCode = groupCode,
                            groupName = groupName.ifBlank { "مجموعة $groupCode" },
                            pendingRequestGroupCode = null,
                            pendingRequestGroupName = ""
                        )
                    }
                    startObservingGroup(groupCode, profile, isAdmin = false)
                }
            }
        }
    }

    fun approveRequest(request: JoinRequest) {
        repository.approveJoinRequest(_uiState.value.groupCode, request)
    }

    fun rejectRequest(userId: String) {
        repository.rejectJoinRequest(_uiState.value.groupCode, userId)
    }

    fun removeMember(memberId: String) {
        repository.removeMemberByAdmin(_uiState.value.groupCode, memberId)
    }

    fun updateProfileOnly(updated: UserProfile) {
        viewModelScope.launch {
            val saved = repository.saveProfile(updated)
            _uiState.update { it.copy(userProfile = saved) }
            startObservingGroup(_uiState.value.groupCode, saved, _uiState.value.isCurrentUserAdmin)
        }
    }

    fun switchOrLeaveGroup() {
        AlarmSoundManager.stopAlarm()
        observeMembersJob?.cancel()
        observeRequestsJob?.cancel()
        observeApprovalJob?.cancel()
        repository.leaveGroup()
        _uiState.update {
            it.copy(
                isSetupComplete = false,
                isCurrentUserAdmin = false,
                pendingJoinRequests = emptyList(),
                isCurrentUserAwake = false,
                isCurrentUserPrayed = false,
                isIncomingAlarmActive = false,
                activeMathChallenge = null
            )
        }
    }

    private fun startObservingGroup(groupCode: String, profile: UserProfile, isAdmin: Boolean) {
        observeMembersJob?.cancel()
        observeMembersJob = viewModelScope.launch {
            repository.observeGroupMembers(groupCode, profile).collect { membersList ->
                val me = membersList.find { it.id == profile.userId }
                val amIRinging = me?.status == WakeStatus.RINGING
                val wasRinging = _uiState.value.isIncomingAlarmActive
                val alarmSettings = AlarmSoundManager.getSettings(appContext)

                if (amIRinging && !wasRinging) {
                    AlarmSoundManager.startAlarm(appContext, alarmSettings)
                } else if (!amIRinging && wasRinging) {
                    AlarmSoundManager.stopAlarm()
                }

                val currentChallenge = _uiState.value.activeMathChallenge

                _uiState.update { state ->
                    state.copy(
                        members = membersList,
                        isCloudConnected = repository.isCloudConnected(),
                        isCurrentUserAdmin = isAdmin || (me?.isAdmin == true),
                        isCurrentUserAwake = me?.status == WakeStatus.AWAKE || me?.status == WakeStatus.PRAYED,
                        isCurrentUserPrayed = me?.status == WakeStatus.PRAYED,
                        isIncomingAlarmActive = amIRinging,
                        activeMathChallenge = if (amIRinging && alarmSettings.mathChallengeEnabled) {
                            currentChallenge ?: generateMathChallenge()
                        } else {
                            null
                        }
                    )
                }
            }
        }

        if (isAdmin) {
            observeRequestsJob?.cancel()
            observeRequestsJob = viewModelScope.launch {
                repository.observeJoinRequests(groupCode).collect { reqs ->
                    _uiState.update { it.copy(pendingJoinRequests = reqs) }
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

    fun wakeUpAndAlertGroup() {
        val now = System.currentTimeMillis()
        if (now - _uiState.value.lastAlertTimestamp < 15_000L) return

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
                    lastAlertTimestamp = now
                )
            }
        }
    }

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

    fun triggerIncomingWakeUpTest() {
        val alarmSettings = AlarmSoundManager.getSettings(appContext)
        AlarmSoundManager.startAlarm(appContext, alarmSettings)
        _uiState.update {
            it.copy(
                isIncomingAlarmActive = true,
                activeMathChallenge = if (alarmSettings.mathChallengeEnabled) generateMathChallenge() else null,
                mathAnswerInput = "",
                mathErrorText = null
            )
        }
    }

    fun dismissAlarmDirectlyWithoutMath() {
        AlarmSoundManager.stopAlarm()
        viewModelScope.launch {
            val state = _uiState.value
            val updatedProfile = repository.confirmWakeUpAfterMath(
                groupCode = state.groupCode,
                currentUser = state.userProfile
            )
            _uiState.update {
                it.copy(
                    userProfile = updatedProfile,
                    isIncomingAlarmActive = false,
                    activeMathChallenge = null,
                    mathAnswerInput = "",
                    mathErrorText = null,
                    isCurrentUserAwake = true
                )
            }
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
            AlarmSoundManager.stopAlarm()
            viewModelScope.launch {
                val updatedProfile = repository.confirmWakeUpAfterMath(
                    groupCode = state.groupCode,
                    currentUser = state.userProfile
                )
                _uiState.update {
                    it.copy(
                        userProfile = updatedProfile,
                        isIncomingAlarmActive = false,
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
        AlarmSoundManager.stopAlarm()
        repository.resetDemoMembers(_uiState.value.userProfile)
        _uiState.update {
            it.copy(
                isCurrentUserAwake = false,
                isCurrentUserPrayed = false,
                isIncomingAlarmActive = false,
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

    override fun onCleared() {
        AlarmSoundManager.stopAlarm()
        super.onCleared()
    }
}
