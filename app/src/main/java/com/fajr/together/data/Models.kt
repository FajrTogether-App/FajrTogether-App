package com.fajr.together.data

enum class WakeStatus {
    SLEEPING,   // نائم
    RINGING,    // يتم إيقاظه الآن (تظهر له المسألة الحسابية)
    AWAKE,      // استيقظ وتجاوز المسألة الحسابية
    PRAYED      // أتمّ صلاة الفجر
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
    val streak: Int = 0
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
