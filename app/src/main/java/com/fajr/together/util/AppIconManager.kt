package com.fajr.together.util

import android.content.ComponentName
import android.content.Context
import android.content.pm.PackageManager
import com.fajr.together.R

enum class AppIconOption(
    val aliasClassName: String,
    val title: String,
    val description: String,
    val previewRes: Int
) {
    CRESCENT(
        aliasClassName = "com.fajr.together.LauncherCrescent",
        title = "الهلال الذهبي",
        description = "الأيقونة الافتراضية الكلاسيكية",
        previewRes = R.drawable.ic_launcher_crescent
    ),
    MOSQUE(
        aliasClassName = "com.fajr.together.LauncherMosque",
        title = "المسجد المبارك",
        description = "قبة المسجد بألوان الفجر",
        previewRes = R.drawable.ic_launcher_mosque
    ),
    SUNRISE(
        aliasClassName = "com.fajr.together.LauncherSunrise",
        title = "شروق الفجر",
        description = "إشراقة الصباح الذهبية",
        previewRes = R.drawable.ic_launcher_sunrise
    ),
    NIGHT(
        aliasClassName = "com.fajr.together.LauncherNight",
        title = "السكون الليلي",
        description = "تصميم داكن بسيط ومريح",
        previewRes = R.drawable.ic_launcher_night
    )
}

object AppIconManager {
    private const val PREFS_NAME = "fajr_prefs"
    private const val KEY_SELECTED_ICON = "selected_app_icon"

    fun getSelectedIcon(context: Context): AppIconOption {
        val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        val savedName = prefs.getString(KEY_SELECTED_ICON, AppIconOption.CRESCENT.name)
        return AppIconOption.entries.find { it.name == savedName } ?: AppIconOption.CRESCENT
    }

    fun setAppIcon(context: Context, option: AppIconOption) {
        val pm = context.packageManager
        AppIconOption.entries.forEach { item ->
            val state = if (item == option) {
                PackageManager.COMPONENT_ENABLED_STATE_ENABLED
            } else {
                PackageManager.COMPONENT_ENABLED_STATE_DISABLED
            }
            pm.setComponentEnabledSetting(
                ComponentName(context, item.aliasClassName),
                state,
                PackageManager.DONT_KILL_APP
            )
        }
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .edit()
            .putString(KEY_SELECTED_ICON, option.name)
            .apply()
    }
}
