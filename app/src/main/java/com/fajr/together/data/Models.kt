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

data class DiagnosticReport(
    val firebaseInitialized: Boolean = false,
    val databaseUrl: String = "غير متوفر",
    val authSignedIn: Boolean = false,
    val authUid: String = "لا يوجد",
    val authError: String = "",
    val dbSocketConnected: Boolean = false,
    val readTestOk: Boolean = false,
    val readTestDetails: String = "",
    val writeTestOk: Boolean = false,
    val writeTestDetails: String = "",
    val groupCode: String = "",
    val publicGroupsCount: Int = 0
) {
    fun toShareableText(): String = buildString {
        appendLine("=== تقرير تشخيص لنصلي الفجر ===")
        appendLine("1. تهيئة Firebase: ${if (firebaseInitialized) "✅ ناجحة" else "❌ فاشلة"}")
        appendLine("2. رابط قاعدة البيانات: $databaseUrl")
        appendLine("3. المصادقة المجهولة (Auth): ${if (authSignedIn) "✅ مسجّل ($authUid)" else "❌ فاشلة ($authError)"}")
        appendLine("4. اتصال الخادم الحي (.info/connected): ${if (dbSocketConnected) "✅ متصل" else "❌ غير متصل"}")
        appendLine("5. اختبار القراءة (Read): ${if (readTestOk) "✅ ناجح" else "❌ فاشل"} ($readTestDetails)")
        appendLine("6. اختبار الكتابة (Write): ${if (writeTestOk) "✅ ناجح" else "❌ فاشل"} ($writeTestDetails)")
        appendLine("7. رمز المجموعة الحالية: ${groupCode.ifBlank { "لا يوجد" }}")
        appendLine("8. عدد المجموعات العامة المقروءة: $publicGroupsCount")
    }
}
