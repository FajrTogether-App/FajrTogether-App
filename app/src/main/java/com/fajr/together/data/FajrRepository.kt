package com.fajr.together.data

import android.content.Context
import com.google.firebase.FirebaseApp
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.database.DataSnapshot
import com.google.firebase.database.DatabaseError
import com.google.firebase.database.FirebaseDatabase
import com.google.firebase.database.ValueEventListener
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.tasks.await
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
        if (isFirebaseAvailable && (uid.isBlank() || uid == "local_user_1")) {
            try {
                val auth = FirebaseAuth.getInstance()
                val user = auth.currentUser ?: auth.signInAnonymously().await().user
                if (user != null) {
                    uid = user.uid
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

        // تحديث عضو المستخدم في الوضع المحلي أو السحابي
        val currentGroupCode = getSavedGroupCode()
        if (!currentGroupCode.isNullOrBlank()) {
            syncMemberToGroup(currentGroupCode, finalProfile, WakeStatus.SLEEPING, "")
        }
        return finalProfile
    }

    fun getSavedGroupCode(): String? = prefs.getString("group_code", null)

    fun getSavedGroupName(): String = prefs.getString("group_name", "مجموعة الفجر") ?: "مجموعة الفجر"

    suspend fun createGroup(groupName: String, profile: UserProfile): Pair<String, String> {
        val code = "FAJR-${Random.nextInt(1000, 9999)}"
        val cleanName = groupName.ifBlank { "مجموعة الفجر" }
        prefs.edit()
            .putString("group_code", code)
            .putString("group_name", cleanName)
            .apply()

        if (isFirebaseAvailable) {
            try {
                val db = FirebaseDatabase.getInstance().reference
                db.child("groups").child(code).child("name").setValue(cleanName).await()
            } catch (_: Exception) {
            }
        }
        syncMemberToGroup(code, profile, WakeStatus.SLEEPING, "")
        return code to cleanName
    }

    suspend fun joinGroup(groupCode: String, profile: UserProfile): Pair<String, String> {
        val code = groupCode.trim().uppercase(Locale.US).ifBlank { "FAJR-88" }
        var resolvedName = "مجموعة $code"

        if (isFirebaseAvailable) {
            try {
                val db = FirebaseDatabase.getInstance().reference
                val snap = db.child("groups").child(code).child("name").get().await()
                val remoteName = snap.getValue(String::class.java)
                if (!remoteName.isNullOrBlank()) {
                    resolvedName = remoteName
                }
            } catch (_: Exception) {
            }
        }

        prefs.edit()
            .putString("group_code", code)
            .putString("group_name", resolvedName)
            .apply()

        syncMemberToGroup(code, profile, WakeStatus.SLEEPING, "")
        return code to resolvedName
    }

    fun leaveGroup() {
        prefs.edit()
            .remove("group_code")
            .remove("group_name")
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
                                streak = streak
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

        if (isFirebaseAvailable) {
            try {
                val membersRef = FirebaseDatabase.getInstance().reference
                    .child("groups")
                    .child(groupCode)
                    .child("members")

                val snapshot = membersRef.get().await()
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
                        ).await()
                    } else if (status == WakeStatus.SLEEPING.name && (targetZone == null || zone == targetZone)) {
                        membersRef.child(id).child("status").setValue(WakeStatus.RINGING.name).await()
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
                    ).await()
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
                    ).await()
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

    private suspend fun syncMemberToGroup(
        groupCode: String,
        profile: UserProfile,
        status: WakeStatus,
        wakeTime: String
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
                    "streak" to profile.currentStreak
                )
                FirebaseDatabase.getInstance().reference
                    .child("groups")
                    .child(groupCode)
                    .child("members")
                    .child(profile.userId)
                    .setValue(data)
                    .await()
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
            streak = user.currentStreak
        )
        val others = existing.filter { it.id != user.userId && !it.id.startsWith("local_user") }
        return listOf(me) + others
    }

    private fun defaultDemoMembers(): List<GroupMember> = listOf(
        GroupMember("m2", "أحمد", "28", UserGender.MALE, AvatarOption.CRESCENT.id, "", "حي السلام", WakeStatus.AWAKE, "05:10", 24, 6),
        GroupMember("m3", "خالد", "32", UserGender.MALE, AvatarOption.MOSQUE.id, "", "حي السلام", WakeStatus.SLEEPING, "", 19, 3),
        GroupMember("m4", "عمر", "24", UserGender.MALE, AvatarOption.LANTERN.id, "", "حي النور", WakeStatus.PRAYED, "05:08", 41, 14),
        GroupMember("m5", "يوسف", "35", UserGender.MALE, AvatarOption.BOOK.id, "", "حي النور", WakeStatus.SLEEPING, "", 15, 2),
        GroupMember("m6", "بلال", "29", UserGender.MALE, AvatarOption.SUNRISE.id, "", "وسط المدينة", WakeStatus.AWAKE, "05:12", 33, 9)
    )
}
