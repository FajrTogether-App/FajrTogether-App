package com.fajr.together.data

import android.content.Context
import com.google.firebase.FirebaseApp
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.database.DataSnapshot
import com.google.firebase.database.DatabaseError
import com.google.firebase.database.FirebaseDatabase
import com.google.firebase.database.MutableData
import com.google.firebase.database.Transaction
import com.google.firebase.database.ValueEventListener
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.tasks.await
import kotlinx.coroutines.withTimeoutOrNull
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlin.random.Random

class FajrRepository(context: Context) {

    private val prefs = context.getSharedPreferences("fajr_prefs", Context.MODE_PRIVATE)
    private val isFirebaseAvailable: Boolean = try {
        FirebaseApp.getApps(context).isNotEmpty() || FirebaseApp.initializeApp(context) != null
    } catch (_: Exception) {
        false
    }

    private val localMembersFlow = MutableStateFlow(defaultDemoMembers())
    private val localPublicGroupsFlow = MutableStateFlow(defaultDemoPublicGroups())
    private val localJoinRequestsFlow = MutableStateFlow<List<JoinRequest>>(emptyList())

    fun isCloudConnected(): Boolean = isFirebaseAvailable

    fun getSavedProfile(): UserProfile? {
        val name = prefs.getString("profile_name", null) ?: return null
        val userId = prefs.getString("profile_uid", "local_user_1") ?: "local_user_1"
        val age = prefs.getString("profile_age", "") ?: ""
        val genderName = prefs.getString("profile_gender", UserGender.UNSPECIFIED.name) ?: UserGender.UNSPECIFIED.name
        val avatarId = prefs.getString("profile_avatar", AvatarOption.MOSQUE.id) ?: AvatarOption.MOSQUE.id
        val photoUri = prefs.getString("profile_photo_uri", "") ?: ""
        val zone = prefs.getString("profile_zone", "حي السلام") ?: "حي السلام"
        val balance = prefs.getInt("profile_balance", 12)
        val streak = prefs.getInt("profile_streak", 4)

        return UserProfile(
            userId = userId,
            name = name,
            age = age,
            gender = UserGender.entries.find { it.name == genderName } ?: UserGender.UNSPECIFIED,
            avatarId = avatarId,
            customPhotoUri = photoUri,
            zone = zone,
            prayerBalance = balance,
            currentStreak = streak
        )
    }

    suspend fun saveProfile(profile: UserProfile): UserProfile {
        var uid = profile.userId
        if (isFirebaseAvailable && (uid.isBlank() || uid == "local_user_1" || uid.startsWith("user_"))) {
            try {
                val auth = FirebaseAuth.getInstance()
                val current = auth.currentUser
                if (current != null) {
                    uid = current.uid
                } else {
                    val res = withTimeoutOrNull(2500L) { auth.signInAnonymously().await() }
                    if (res?.user != null) {
                        uid = res.user!!.uid
                    }
                }
            } catch (_: Exception) {
            }
        }
        if (uid.isBlank()) uid = "user_${Random.nextInt(10000, 99999)}"

        val finalProfile = profile.copy(userId = uid)
        prefs.edit()
            .putString("profile_uid", finalProfile.userId)
            .putString("profile_name", finalProfile.name)
            .putString("profile_age", finalProfile.age)
            .putString("profile_gender", finalProfile.gender.name)
            .putString("profile_avatar", finalProfile.avatarId)
            .putString("profile_photo_uri", finalProfile.customPhotoUri)
            .putString("profile_zone", finalProfile.zone)
            .putInt("profile_balance", finalProfile.prayerBalance)
            .putInt("profile_streak", finalProfile.currentStreak)
            .apply()

        val currentGroupCode = getSavedGroupCode()
        if (!currentGroupCode.isNullOrBlank()) {
            syncMemberToGroup(currentGroupCode, finalProfile, WakeStatus.SLEEPING, "", isGroupAdmin(currentGroupCode))
        }
        return finalProfile
    }

    fun getSavedGroupCode(): String? = prefs.getString("group_code", null)

    fun getSavedGroupName(): String = prefs.getString("group_name", "مجموعة الفجر") ?: "مجموعة الفجر"

    fun isGroupAdmin(groupCode: String): Boolean {
        return prefs.getString("admin_group_code", "") == groupCode
    }

    fun getPendingRequestGroupCode(): String? = prefs.getString("pending_request_group_code", null)

    fun getPendingRequestGroupName(): String = prefs.getString("pending_request_group_name", "") ?: ""

    fun createGroupInstant(
        groupName: String,
        profile: UserProfile,
        isPublic: Boolean = true,
        requiresApproval: Boolean = true
    ): Pair<String, String> {
        val code = "${Random.nextInt(1000, 9999)}"
        val cleanName = groupName.ifBlank { "مجموعة الفجر" }
        prefs.edit()
            .putString("group_code", code)
            .putString("group_name", cleanName)
            .putString("admin_group_code", code)
            .remove("pending_request_group_code")
            .remove("pending_request_group_name")
            .apply()

        if (isFirebaseAvailable) {
            try {
                val db = FirebaseDatabase.getInstance().reference
                db.child("groups").child(code).child("name").setValue(cleanName)
                db.child("groups").child(code).child("adminUid").setValue(profile.userId)

                val publicData = mapOf(
                    "groupCode" to code,
                    "groupName" to cleanName,
                    "zone" to profile.zone,
                    "adminUid" to profile.userId,
                    "adminName" to profile.name,
                    "memberCount" to 1,
                    "totalStars" to profile.prayerBalance,
                    "requiresApproval" to requiresApproval,
                    "isPublic" to isPublic
                )
                db.child("public_groups").child(code).setValue(publicData)
            } catch (_: Exception) {
            }
        } else {
            val current = localPublicGroupsFlow.value.toMutableList()
            current.add(
                0,
                PublicGroupInfo(
                    groupCode = code,
                    groupName = cleanName,
                    zone = profile.zone,
                    adminUid = profile.userId,
                    adminName = profile.name,
                    memberCount = 1,
                    totalStars = profile.prayerBalance,
                    requiresApproval = requiresApproval,
                    isPublic = isPublic
                )
            )
            localPublicGroupsFlow.value = current
        }

        syncMemberToGroup(code, profile, WakeStatus.SLEEPING, "", isAdmin = true)
        return code to cleanName
    }

    suspend fun joinGroupByCodeInstant(groupCode: String, profile: UserProfile): Pair<String, String> {
        val code = groupCode.filter { it.isDigit() }.ifBlank { "4821" }
        var resolvedName = "مجموعة $code"

        if (isFirebaseAvailable) {
            try {
                val db = FirebaseDatabase.getInstance().reference
                val snap = withTimeoutOrNull(1800L) {
                    db.child("groups").child(code).child("name").get().await()
                }
                val remoteName = snap?.getValue(String::class.java)
                if (!remoteName.isNullOrBlank()) {
                    resolvedName = remoteName
                }
            } catch (_: Exception) {
            }
        } else {
            localPublicGroupsFlow.value.find { it.groupCode == code }?.let {
                resolvedName = it.groupName
            }
        }

        prefs.edit()
            .putString("group_code", code)
            .putString("group_name", resolvedName)
            .remove("pending_request_group_code")
            .remove("pending_request_group_name")
            .apply()

        syncMemberToGroup(code, profile, WakeStatus.SLEEPING, "", isAdmin = false)
        incrementPublicGroupStats(code, memberDelta = 1, starsDelta = profile.prayerBalance)
        return code to resolvedName
    }

    fun requestJoinPublicGroup(group: PublicGroupInfo, profile: UserProfile): Boolean {
        if (!group.requiresApproval) {
            prefs.edit()
                .putString("group_code", group.groupCode)
                .putString("group_name", group.groupName)
                .remove("pending_request_group_code")
                .remove("pending_request_group_name")
                .apply()
            syncMemberToGroup(group.groupCode, profile, WakeStatus.SLEEPING, "", isAdmin = false)
            incrementPublicGroupStats(group.groupCode, memberDelta = 1, starsDelta = profile.prayerBalance)
            return true
        }

        prefs.edit()
            .putString("pending_request_group_code", group.groupCode)
            .putString("pending_request_group_name", group.groupName)
            .apply()

        if (isFirebaseAvailable) {
            try {
                val reqData = mapOf(
                    "userId" to profile.userId,
                    "name" to profile.name,
                    "age" to profile.age,
                    "gender" to profile.gender.name,
                    "avatarId" to profile.avatarId,
                    "zone" to profile.zone,
                    "prayerBalance" to profile.prayerBalance,
                    "status" to "PENDING"
                )
                FirebaseDatabase.getInstance().reference
                    .child("join_requests")
                    .child(group.groupCode)
                    .child(profile.userId)
                    .setValue(reqData)
            } catch (_: Exception) {
            }
        } else {
            val list = localJoinRequestsFlow.value.toMutableList()
            if (list.none { it.userId == profile.userId }) {
                list.add(
                    JoinRequest(
                        userId = profile.userId,
                        name = profile.name,
                        age = profile.age,
                        gender = profile.gender,
                        avatarId = profile.avatarId,
                        zone = profile.zone,
                        prayerBalance = profile.prayerBalance,
                        status = "PENDING"
                    )
                )
                localJoinRequestsFlow.value = list
            }
        }
        return false
    }

    fun observeJoinRequests(groupCode: String): Flow<List<JoinRequest>> {
        if (!isFirebaseAvailable) {
            return localJoinRequestsFlow
        }
        return callbackFlow {
            val ref = FirebaseDatabase.getInstance().reference
                .child("join_requests")
                .child(groupCode)

            val listener = object : ValueEventListener {
                override fun onDataChange(snapshot: DataSnapshot) {
                    val list = mutableListOf<JoinRequest>()
                    for (child in snapshot.children) {
                        val status = child.child("status").getValue(String::class.java) ?: "PENDING"
                        if (status == "PENDING") {
                            list.add(
                                JoinRequest(
                                    userId = child.key ?: "",
                                    name = child.child("name").getValue(String::class.java) ?: "مستخدم",
                                    age = child.child("age").getValue(String::class.java) ?: "",
                                    gender = UserGender.entries.find {
                                        it.name == (child.child("gender").getValue(String::class.java) ?: "")
                                    } ?: UserGender.UNSPECIFIED,
                                    avatarId = child.child("avatarId").getValue(String::class.java) ?: AvatarOption.MOSQUE.id,
                                    zone = child.child("zone").getValue(String::class.java) ?: "حي السلام",
                                    prayerBalance = child.child("prayerBalance").getValue(Int::class.java) ?: 0,
                                    status = status
                                )
                            )
                        }
                    }
                    trySend(list)
                }

                override fun onCancelled(error: DatabaseError) {
                    trySend(emptyList())
                }
            }
            ref.addValueEventListener(listener)
            awaitClose { ref.removeEventListener(listener) }
        }
    }

    fun observeMyMembershipApproval(groupCode: String, userId: String): Flow<Boolean> {
        if (!isFirebaseAvailable) {
            return MutableStateFlow(false)
        }
        return callbackFlow {
            val ref = FirebaseDatabase.getInstance().reference
                .child("groups")
                .child(groupCode)
                .child("members")
                .child(userId)

            val listener = object : ValueEventListener {
                override fun onDataChange(snapshot: DataSnapshot) {
                    trySend(snapshot.exists())
                }

                override fun onCancelled(error: DatabaseError) {
                    trySend(false)
                }
            }
            ref.addValueEventListener(listener)
            awaitClose { ref.removeEventListener(listener) }
        }
    }

    fun completeApprovedJoin(groupCode: String, groupName: String) {
        prefs.edit()
            .putString("group_code", groupCode)
            .putString("group_name", groupName.ifBlank { "مجموعة $groupCode" })
            .remove("pending_request_group_code")
            .remove("pending_request_group_name")
            .apply()
    }

    fun approveJoinRequest(groupCode: String, request: JoinRequest) {
        if (isFirebaseAvailable) {
            try {
                val db = FirebaseDatabase.getInstance().reference
                val memberData = mapOf(
                    "name" to request.name,
                    "age" to request.age,
                    "gender" to request.gender.name,
                    "avatarId" to request.avatarId,
                    "zone" to request.zone,
                    "status" to WakeStatus.SLEEPING.name,
                    "wakeTime" to "",
                    "prayerBalance" to request.prayerBalance,
                    "streak" to 0,
                    "isAdmin" to false
                )
                db.child("groups").child(groupCode).child("members").child(request.userId).setValue(memberData)
                db.child("join_requests").child(groupCode).child(request.userId).removeValue()
                incrementPublicGroupStats(groupCode, memberDelta = 1, starsDelta = request.prayerBalance)
            } catch (_: Exception) {
            }
        } else {
            localJoinRequestsFlow.value = localJoinRequestsFlow.value.filterNot { it.userId == request.userId }
            val updatedMembers = localMembersFlow.value.toMutableList()
            updatedMembers.add(
                GroupMember(
                    id = request.userId,
                    name = request.name,
                    age = request.age,
                    gender = request.gender,
                    avatarId = request.avatarId,
                    zone = request.zone,
                    status = WakeStatus.SLEEPING,
                    prayerBalance = request.prayerBalance
                )
            )
            localMembersFlow.value = updatedMembers
        }
    }

    fun rejectJoinRequest(groupCode: String, userId: String) {
        if (isFirebaseAvailable) {
            try {
                FirebaseDatabase.getInstance().reference
                    .child("join_requests")
                    .child(groupCode)
                    .child(userId)
                    .removeValue()
            } catch (_: Exception) {
            }
        } else {
            localJoinRequestsFlow.value = localJoinRequestsFlow.value.filterNot { it.userId == userId }
        }
    }

    fun removeMemberByAdmin(groupCode: String, memberId: String) {
        if (isFirebaseAvailable) {
            try {
                FirebaseDatabase.getInstance().reference
                    .child("groups")
                    .child(groupCode)
                    .child("members")
                    .child(memberId)
                    .removeValue()
                incrementPublicGroupStats(groupCode, memberDelta = -1, starsDelta = 0)
            } catch (_: Exception) {
            }
        } else {
            localMembersFlow.value = localMembersFlow.value.filterNot { it.id == memberId }
        }
    }

    fun observePublicGroups(): Flow<List<PublicGroupInfo>> {
        if (!isFirebaseAvailable) {
            return localPublicGroupsFlow
        }
        return callbackFlow {
            val ref = FirebaseDatabase.getInstance().reference.child("public_groups")
            val listener = object : ValueEventListener {
                override fun onDataChange(snapshot: DataSnapshot) {
                    val list = mutableListOf<PublicGroupInfo>()
                    for (child in snapshot.children) {
                        val isPublic = child.child("isPublic").getValue(Boolean::class.java) ?: true
                        if (isPublic) {
                            list.add(
                                PublicGroupInfo(
                                    groupCode = child.child("groupCode").getValue(String::class.java) ?: (child.key ?: ""),
                                    groupName = child.child("groupName").getValue(String::class.java) ?: "مجموعة الفجر",
                                    zone = child.child("zone").getValue(String::class.java) ?: "غير محدد",
                                    adminUid = child.child("adminUid").getValue(String::class.java) ?: "",
                                    adminName = child.child("adminName").getValue(String::class.java) ?: "المدير",
                                    memberCount = child.child("memberCount").getValue(Int::class.java) ?: 1,
                                    totalStars = child.child("totalStars").getValue(Int::class.java) ?: 0,
                                    requiresApproval = child.child("requiresApproval").getValue(Boolean::class.java) ?: true,
                                    isPublic = true
                                )
                            )
                        }
                    }
                    if (list.isEmpty()) {
                        trySend(defaultDemoPublicGroups())
                    } else {
                        trySend(list)
                    }
                }

                override fun onCancelled(error: DatabaseError) {
                    trySend(defaultDemoPublicGroups())
                }
            }
            ref.addValueEventListener(listener)
            awaitClose { ref.removeEventListener(listener) }
        }
    }

    fun leaveGroup() {
        prefs.edit()
            .remove("group_code")
            .remove("group_name")
            .remove("admin_group_code")
            .remove("pending_request_group_code")
            .remove("pending_request_group_name")
            .apply()
    }

    fun observeGroupMembers(groupCode: String, currentUser: UserProfile): Flow<List<GroupMember>> {
        if (!isFirebaseAvailable) {
            localMembersFlow.value = buildLocalListWithCurrentUser(currentUser, localMembersFlow.value)
            return localMembersFlow
        }

        return callbackFlow {
            val ref = FirebaseDatabase.getInstance().reference
                .child("groups")
                .child(groupCode)
                .child("members")

            val listener = object : ValueEventListener {
                override fun onDataChange(snapshot: DataSnapshot) {
                    val list = mutableListOf<GroupMember>()
                    for (child in snapshot.children) {
                        val id = child.key ?: continue
                        val name = child.child("name").getValue(String::class.java) ?: "عضو"
                        val age = child.child("age").getValue(String::class.java) ?: ""
                        val genderStr = child.child("gender").getValue(String::class.java) ?: UserGender.UNSPECIFIED.name
                        val avatarId = child.child("avatarId").getValue(String::class.java) ?: AvatarOption.MOSQUE.id
                        val zone = child.child("zone").getValue(String::class.java) ?: "غير محدد"
                        val statusStr = child.child("status").getValue(String::class.java) ?: WakeStatus.SLEEPING.name
                        val wakeTime = child.child("wakeTime").getValue(String::class.java) ?: ""
                        val balance = child.child("prayerBalance").getValue(Int::class.java) ?: 0
                        val streak = child.child("streak").getValue(Int::class.java) ?: 0
                        val isAdmin = child.child("isAdmin").getValue(Boolean::class.java) ?: false

                        list.add(
                            GroupMember(
                                id = id,
                                name = if (id == currentUser.userId) "${currentUser.name} (أنت)" else name,
                                age = age,
                                gender = UserGender.entries.find { it.name == genderStr } ?: UserGender.UNSPECIFIED,
                                avatarId = avatarId,
                                customPhotoUri = if (id == currentUser.userId) currentUser.customPhotoUri else "",
                                zone = zone,
                                status = WakeStatus.entries.find { it.name == statusStr } ?: WakeStatus.SLEEPING,
                                wakeTime = wakeTime,
                                prayerBalance = balance,
                                streak = streak,
                                isAdmin = isAdmin
                            )
                        )
                    }
                    if (list.isEmpty()) {
                        trySend(buildLocalListWithCurrentUser(currentUser, defaultDemoMembers()))
                    } else {
                        trySend(list)
                    }
                }

                override fun onCancelled(error: DatabaseError) {
                    trySend(buildLocalListWithCurrentUser(currentUser, localMembersFlow.value))
                }
            }

            ref.addValueEventListener(listener)
            awaitClose { ref.removeEventListener(listener) }
        }
    }

    suspend fun wakeUpAndAlertGroup(
        groupCode: String,
        currentUser: UserProfile,
        targetZone: String?
    ): UserProfile {
        val nowTime = SimpleDateFormat("HH:mm", Locale.US).format(Date())
        val updatedBalance = currentUser.prayerBalance + 1
        val updatedStreak = currentUser.currentStreak + 1
        val updatedProfile = currentUser.copy(
            prayerBalance = updatedBalance,
            currentStreak = updatedStreak
        )
        saveProfile(updatedProfile)
        incrementPublicGroupStats(groupCode, memberDelta = 0, starsDelta = 1)

        if (isFirebaseAvailable) {
            try {
                val membersRef = FirebaseDatabase.getInstance().reference
                    .child("groups")
                    .child(groupCode)
                    .child("members")

                val snapshot = withTimeoutOrNull(2000L) { membersRef.get().await() }
                if (snapshot != null) {
                    for (child in snapshot.children) {
                        val id = child.key ?: continue
                        val zone = child.child("zone").getValue(String::class.java) ?: ""
                        val status = child.child("status").getValue(String::class.java) ?: WakeStatus.SLEEPING.name

                        if (id == currentUser.userId) {
                            membersRef.child(id).updateChildren(
                                mapOf(
                                    "status" to WakeStatus.AWAKE.name,
                                    "wakeTime" to nowTime,
                                    "prayerBalance" to updatedBalance,
                                    "streak" to updatedStreak
                                )
                            )
                        } else if (status == WakeStatus.SLEEPING.name && (targetZone == null || zone == targetZone)) {
                            membersRef.child(id).child("status").setValue(WakeStatus.RINGING.name)
                        }
                    }
                }
            } catch (_: Exception) {
            }
        } else {
            localMembersFlow.value = buildLocalListWithCurrentUser(updatedProfile, localMembersFlow.value).map { m ->
                when {
                    m.id == updatedProfile.userId -> m.copy(
                        status = WakeStatus.AWAKE,
                        wakeTime = nowTime,
                        prayerBalance = updatedBalance,
                        streak = updatedStreak
                    )
                    m.status == WakeStatus.SLEEPING && (targetZone == null || m.zone == targetZone) ->
                        m.copy(status = WakeStatus.RINGING)
                    else -> m
                }
            }
        }
        return updatedProfile
    }

    suspend fun markPrayerCompleted(groupCode: String, currentUser: UserProfile): UserProfile {
        val updatedBalance = currentUser.prayerBalance + 1
        val updatedProfile = currentUser.copy(prayerBalance = updatedBalance)
        saveProfile(updatedProfile)
        incrementPublicGroupStats(groupCode, memberDelta = 0, starsDelta = 1)

        if (isFirebaseAvailable) {
            try {
                FirebaseDatabase.getInstance().reference
                    .child("groups")
                    .child(groupCode)
                    .child("members")
                    .child(currentUser.userId)
                    .updateChildren(
                        mapOf(
                            "status" to WakeStatus.PRAYED.name,
                            "prayerBalance" to updatedBalance
                        )
                    )
            } catch (_: Exception) {
            }
        } else {
            localMembersFlow.value = buildLocalListWithCurrentUser(updatedProfile, localMembersFlow.value).map { m ->
                if (m.id == updatedProfile.userId) {
                    m.copy(status = WakeStatus.PRAYED, prayerBalance = updatedBalance)
                } else m
            }
        }
        return updatedProfile
    }

    suspend fun confirmWakeUpAfterMath(groupCode: String, currentUser: UserProfile): UserProfile {
        val nowTime = SimpleDateFormat("HH:mm", Locale.US).format(Date())
        val updatedBalance = currentUser.prayerBalance + 1
        val updatedStreak = currentUser.currentStreak + 1
        val updatedProfile = currentUser.copy(
            prayerBalance = updatedBalance,
            currentStreak = updatedStreak
        )
        saveProfile(updatedProfile)
        incrementPublicGroupStats(groupCode, memberDelta = 0, starsDelta = 1)

        if (isFirebaseAvailable) {
            try {
                FirebaseDatabase.getInstance().reference
                    .child("groups")
                    .child(groupCode)
                    .child("members")
                    .child(currentUser.userId)
                    .updateChildren(
                        mapOf(
                            "status" to WakeStatus.AWAKE.name,
                            "wakeTime" to nowTime,
                            "prayerBalance" to updatedBalance,
                            "streak" to updatedStreak
                        )
                    )
            } catch (_: Exception) {
            }
        } else {
            localMembersFlow.value = buildLocalListWithCurrentUser(updatedProfile, localMembersFlow.value).map { m ->
                if (m.id == updatedProfile.userId) {
                    m.copy(
                        status = WakeStatus.AWAKE,
                        wakeTime = nowTime,
                        prayerBalance = updatedBalance,
                        streak = updatedStreak
                    )
                } else m
            }
        }
        return updatedProfile
    }

    fun resetDemoMembers(currentUser: UserProfile) {
        localMembersFlow.value = buildLocalListWithCurrentUser(currentUser, defaultDemoMembers())
    }

    private fun incrementPublicGroupStats(groupCode: String, memberDelta: Int, starsDelta: Int) {
        if (!isFirebaseAvailable) return
        try {
            val ref = FirebaseDatabase.getInstance().reference
                .child("public_groups")
                .child(groupCode)

            ref.runTransaction(object : Transaction.Handler {
                override fun doTransaction(currentData: MutableData): Transaction.Result {
                    if (currentData.value == null) return Transaction.success(currentData)
                    val curMembers = currentData.child("memberCount").getValue(Int::class.java) ?: 1
                    val curStars = currentData.child("totalStars").getValue(Int::class.java) ?: 0
                    currentData.child("memberCount").value = (curMembers + memberDelta).coerceAtLeast(1)
                    currentData.child("totalStars").value = (curStars + starsDelta).coerceAtLeast(0)
                    return Transaction.success(currentData)
                }

                override fun onComplete(error: DatabaseError?, committed: Boolean, snapshot: DataSnapshot?) {}
            })
        } catch (_: Exception) {
        }
    }

    private fun syncMemberToGroup(
        groupCode: String,
        profile: UserProfile,
        status: WakeStatus,
        wakeTime: String,
        isAdmin: Boolean
    ) {
        if (isFirebaseAvailable) {
            try {
                val data = mapOf(
                    "name" to profile.name,
                    "age" to profile.age,
                    "gender" to profile.gender.name,
                    "avatarId" to profile.avatarId,
                    "zone" to profile.zone,
                    "status" to status.name,
                    "wakeTime" to wakeTime,
                    "prayerBalance" to profile.prayerBalance,
                    "streak" to profile.currentStreak,
                    "isAdmin" to isAdmin
                )
                FirebaseDatabase.getInstance().reference
                    .child("groups")
                    .child(groupCode)
                    .child("members")
                    .child(profile.userId)
                    .setValue(data)
            } catch (_: Exception) {
            }
        } else {
            localMembersFlow.value = buildLocalListWithCurrentUser(profile, localMembersFlow.value)
        }
    }

    private fun buildLocalListWithCurrentUser(
        user: UserProfile,
        existing: List<GroupMember>
    ): List<GroupMember> {
        val code = getSavedGroupCode() ?: ""
        val me = GroupMember(
            id = user.userId,
            name = "${user.name.ifBlank { "أنت" }} (أنت)",
            age = user.age,
            gender = user.gender,
            avatarId = user.avatarId,
            customPhotoUri = user.customPhotoUri,
            zone = user.zone,
            status = WakeStatus.SLEEPING,
            prayerBalance = user.prayerBalance,
            streak = user.currentStreak,
            isAdmin = isGroupAdmin(code)
        )
        val others = existing.filter { it.id != user.userId && !it.id.startsWith("local_user") }
        return listOf(me) + others
    }

    private fun defaultDemoMembers(): List<GroupMember> = listOf(
        GroupMember("m2", "أحمد", "28", UserGender.MALE, AvatarOption.CRESCENT.id, "", "حي السلام", WakeStatus.AWAKE, "05:10", 24, 6, true),
        GroupMember("m3", "خالد", "32", UserGender.MALE, AvatarOption.MOSQUE.id, "", "حي السلام", WakeStatus.SLEEPING, "", 19, 3, false),
        GroupMember("m4", "عمر", "24", UserGender.MALE, AvatarOption.LANTERN.id, "", "حي النور", WakeStatus.PRAYED, "05:08", 41, 14, false),
        GroupMember("m5", "يوسف", "35", UserGender.MALE, AvatarOption.BOOK.id, "", "حي النور", WakeStatus.SLEEPING, "", 15, 2, false),
        GroupMember("m6", "بلال", "29", UserGender.MALE, AvatarOption.SUNRISE.id, "", "وسط المدينة", WakeStatus.AWAKE, "05:12", 33, 9, false)
    )

    private fun defaultDemoPublicGroups(): List<PublicGroupInfo> = listOf(
        PublicGroupInfo("4821", "شباب مسجد النور", "حي السلام", "m2", "أحمد", 18, 420, true, true),
        PublicGroupInfo("7310", "فرسان الفجر", "حي النور", "m4", "عمر", 24, 585, false, true),
        PublicGroupInfo("1904", "أهل الخير والتقوى", "وسط المدينة", "m6", "بلال", 12, 290, true, true),
        PublicGroupInfo("6520", "عائلة الهدى", "حي السلام", "m3", "خالد", 8, 175, true, true)
    )
}
