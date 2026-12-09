package com.fajr.together.data

enum class WakeStatus {
    SLEEPING,
    RINGING,
    AWAKE,
    PRAYED
}

enum class UserGender(val label: String) {
    MALE("ذكر"),
    FEMALE("أنثى"),
    UNSPECIFIED("غير محدد")
}

enum class AvatarOption(val id: String, val label: String, val symbol: String) {
    MOSQUE("mosque", "مسجد", "🕌"),
    CRESCENT("crescent", "هلال", "🌙"),
    LANTERN("lantern", "فانوس", "🏮"),
    BOOK("book", "مصحف", "📖"),
    STAR("star", "نجمة الفجر", "✨"),
    PRAYER("prayer", "دعاء", "🤲"),
    SUNRISE("sunrise", "إشراقة", "🌅"),
    BEADS("beads", "مسبحة", "📿");

    companion object {
        fun fromId(id: String): AvatarOption =
            entries.find { it.id == id } ?: MOSQUE
    }
}

data class UserProfile(
    val userId: String = "local_user_1",
    val name: String = "",
    val age: String = "",
    val gender: UserGender = UserGender.UNSPECIFIED,
    val avatarId: String = AvatarOption.MOSQUE.id,
    val customPhotoUri: String = "",
    val zone: String = "حي السلام",
    val prayerBalance: Int = 0,
    val currentStreak: Int = 0
)

data class GroupMember(
    val id: String = "",
    val name: String = "",
    val age: String = "",
    val gender: UserGender = UserGender.UNSPECIFIED,
    val avatarId: String = AvatarOption.MOSQUE.id,
    val customPhotoUri: String = "",
    val zone: String = "حي السلام",
    val status: WakeStatus = WakeStatus.SLEEPING,
    val wakeTime: String = "",
    val prayerBalance: Int = 0,
    val streak: Int = 0,
    val isAdmin: Boolean = false
)

data class PublicGroupInfo(
    val groupCode: String = "",
    val groupName: String = "",
    val zone: String = "حي السلام",
    val adminUid: String = "",
    val adminName: String = "",
    val memberCount: Int = 1,
    val totalStars: Int = 0,
    val requiresApproval: Boolean = true,
    val isPublic: Boolean = true
) {
    val averageStars: Double
        get() = if (memberCount > 0) totalStars.toDouble() / memberCount else 0.0
}

data class JoinRequest(
    val userId: String = "",
    val name: String = "",
    val age: String = "",
    val gender: UserGender = UserGender.UNSPECIFIED,
    val avatarId: String = AvatarOption.MOSQUE.id,
    val zone: String = "حي السلام",
    val prayerBalance: Int = 0,
    val status: String = "PENDING"
)

data class MathChallenge(
    val num1: Int,
    val num2: Int,
    val operator: String,
    val correctAnswer: Int
) {
    val questionText: String
        get() = "$num1 $operator $num2 = ؟"
}
