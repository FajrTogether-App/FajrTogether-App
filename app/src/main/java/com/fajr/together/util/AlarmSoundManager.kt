package com.fajr.together.util

import android.content.Context
import android.media.AudioAttributes
import android.media.AudioManager
import android.media.MediaPlayer
import android.media.RingtoneManager
import android.media.ToneGenerator
import android.net.Uri
import android.os.Build
import android.os.VibrationEffect
import android.os.Vibrator
import android.os.VibratorManager

enum class AlarmSoundType(
    val id: String,
    val title: String,
    val description: String,
    val ringtoneType: Int
) {
    SYSTEM_ALARM(
        id = "system_alarm",
        title = "منبه الفجر القوي",
        description = "نغمة المنبه الافتراضية المرتفعة للاستيقاظ السريع",
        ringtoneType = RingtoneManager.TYPE_ALARM
    ),
    GENTLE_RINGTONE(
        id = "gentle_ringtone",
        title = "رنين هادئ متدرج",
        description = "نغمة رنين الهاتف اللطيفة",
        ringtoneType = RingtoneManager.TYPE_RINGTONE
    ),
    FAJR_CHIME(
        id = "fajr_chime",
        title = "تنبيه نغمات الفجر",
        description = "نغمات تنبيهية متكررة واضحة",
        ringtoneType = RingtoneManager.TYPE_NOTIFICATION
    ),
    VIBRATE_ONLY(
        id = "vibrate_only",
        title = "اهتزاز صامت فقط",
        description = "إيقاظ بالاهتزاز القوي بدون صوت",
        ringtoneType = -1
    )
}

data class AlarmSettings(
    val soundType: AlarmSoundType = AlarmSoundType.SYSTEM_ALARM,
    val customRingtoneUri: String = "",
    val customRingtoneTitle: String = "",
    val volumePercent: Int = 90,
    val vibrateEnabled: Boolean = true,
    val mathChallengeEnabled: Boolean = true
)

object AlarmSoundManager {
    private const val PREFS_NAME = "fajr_prefs"
    private const val KEY_SOUND_TYPE = "alarm_sound_type"
    private const val KEY_CUSTOM_URI = "alarm_custom_uri"
    private const val KEY_CUSTOM_TITLE = "alarm_custom_title"
    private const val KEY_VOLUME = "alarm_volume_percent"
    private const val KEY_VIBRATE = "alarm_vibrate_enabled"
    private const val KEY_MATH_ENABLED = "alarm_math_enabled"

    private var mediaPlayer: MediaPlayer? = null
    private var toneGenerator: ToneGenerator? = null
    private var activeVibrator: Vibrator? = null

    fun getSettings(context: Context): AlarmSettings {
        val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        val typeId = prefs.getString(KEY_SOUND_TYPE, AlarmSoundType.SYSTEM_ALARM.id)
        val soundType = AlarmSoundType.entries.find { it.id == typeId } ?: AlarmSoundType.SYSTEM_ALARM
        return AlarmSettings(
            soundType = soundType,
            customRingtoneUri = prefs.getString(KEY_CUSTOM_URI, "") ?: "",
            customRingtoneTitle = prefs.getString(KEY_CUSTOM_TITLE, "") ?: "",
            volumePercent = prefs.getInt(KEY_VOLUME, 90).coerceIn(20, 100),
            vibrateEnabled = prefs.getBoolean(KEY_VIBRATE, true),
            mathChallengeEnabled = prefs.getBoolean(KEY_MATH_ENABLED, true)
        )
    }

    fun saveSettings(context: Context, settings: AlarmSettings) {
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .edit()
            .putString(KEY_SOUND_TYPE, settings.soundType.id)
            .putString(KEY_CUSTOM_URI, settings.customRingtoneUri)
            .putString(KEY_CUSTOM_TITLE, settings.customRingtoneTitle)
            .putInt(KEY_VOLUME, settings.volumePercent)
            .putBoolean(KEY_VIBRATE, settings.vibrateEnabled)
            .putBoolean(KEY_MATH_ENABLED, settings.mathChallengeEnabled)
            .apply()
    }

    fun startAlarm(context: Context, overrideSettings: AlarmSettings? = null) {
        stopAlarm()
        val settings = overrideSettings ?: getSettings(context)

        if (settings.vibrateEnabled || settings.soundType == AlarmSoundType.VIBRATE_ONLY) {
            startVibration(context)
        }

        if (settings.soundType == AlarmSoundType.VIBRATE_ONLY) {
            return
        }

        val volumeFloat = (settings.volumePercent / 100f).coerceIn(0.2f, 1.0f)

        try {
            val targetUri: Uri? = if (settings.customRingtoneUri.isNotBlank()) {
                Uri.parse(settings.customRingtoneUri)
            } else {
                RingtoneManager.getDefaultUri(settings.soundType.ringtoneType)
                    ?: RingtoneManager.getDefaultUri(RingtoneManager.TYPE_ALARM)
                    ?: RingtoneManager.getDefaultUri(RingtoneManager.TYPE_RINGTONE)
            }

            if (targetUri != null) {
                val player = MediaPlayer().apply {
                    setAudioAttributes(
                        AudioAttributes.Builder()
                            .setUsage(AudioAttributes.USAGE_ALARM)
                            .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                            .build()
                    )
                    setDataSource(context.applicationContext, targetUri)
                    isLooping = true
                    setVolume(volumeFloat, volumeFloat)
                    prepare()
                    start()
                }
                mediaPlayer = player
            } else {
                startFallbackTone(settings.volumePercent)
            }
        } catch (_: Exception) {
            startFallbackTone(settings.volumePercent)
        }
    }

    private fun startFallbackTone(volumePercent: Int) {
        try {
            val tg = ToneGenerator(AudioManager.STREAM_ALARM, volumePercent.coerceIn(30, 100))
            tg.startTone(ToneGenerator.TONE_CDMA_ALERT_CALL_GUARD, 3000)
            toneGenerator = tg
        } catch (_: Exception) {
        }
    }

    private fun startVibration(context: Context) {
        try {
            val vibrator = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                val vm = context.getSystemService(Context.VIBRATOR_MANAGER_SERVICE) as? VibratorManager
                vm?.defaultVibrator
            } else {
                @Suppress("DEPRECATION")
                context.getSystemService(Context.VIBRATOR_SERVICE) as? Vibrator
            }
            activeVibrator = vibrator
            val pattern = longArrayOf(0L, 600L, 400L, 600L, 800L)
            vibrator?.vibrate(VibrationEffect.createWaveform(pattern, 0))
        } catch (_: Exception) {
        }
    }

    fun stopAlarm() {
        try {
            mediaPlayer?.let {
                if (it.isPlaying) it.stop()
                it.release()
            }
        } catch (_: Exception) {
        }
        mediaPlayer = null

        try {
            toneGenerator?.stopTone()
            toneGenerator?.release()
        } catch (_: Exception) {
        }
        toneGenerator = null

        try {
            activeVibrator?.cancel()
        } catch (_: Exception) {
        }
        activeVibrator = null
    }
}
