package com.fajr.together.ui.settings

import android.app.Activity
import android.content.Intent
import android.media.RingtoneManager
import android.net.Uri
import android.os.Build
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Alarm
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.MusicNote
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Stop
import androidx.compose.material.icons.filled.VolumeUp
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.fajr.together.util.AlarmSettings
import com.fajr.together.util.AlarmSoundManager
import com.fajr.together.util.AlarmSoundType

@Composable
fun AlarmSettingsDialog(
    onDismiss: () -> Unit
) {
    val context = LocalContext.current
    val initial = remember { AlarmSoundManager.getSettings(context) }

    var selectedType by remember { mutableStateOf(initial.soundType) }
    var customUri by remember { mutableStateOf(initial.customRingtoneUri) }
    var customTitle by remember { mutableStateOf(initial.customRingtoneTitle) }
    var volumeSlider by remember { mutableFloatStateOf(initial.volumePercent.toFloat()) }
    var vibrateEnabled by remember { mutableStateOf(initial.vibrateEnabled) }
    var mathEnabled by remember { mutableStateOf(initial.mathChallengeEnabled) }
    var isPreviewPlaying by remember { mutableStateOf(false) }

    DisposableEffect(Unit) {
        onDispose {
            if (isPreviewPlaying) {
                AlarmSoundManager.stopAlarm()
            }
        }
    }

    val ringtonePickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.StartActivityForResult()
    ) { result ->
        if (result.resultCode == Activity.RESULT_OK) {
            val uri: Uri? = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                result.data?.getParcelableExtra(RingtoneManager.EXTRA_RINGTONE_PICKED_URI, Uri::class.java)
            } else {
                @Suppress("DEPRECATION")
                result.data?.getParcelableExtra(RingtoneManager.EXTRA_RINGTONE_PICKED_URI)
            }
            if (uri != null) {
                customUri = uri.toString()
                val ringtone = RingtoneManager.getRingtone(context, uri)
                customTitle = ringtone?.getTitle(context) ?: "نغمة مخصصة من الهاتف"
            }
        }
    }

    fun currentDraftSettings(): AlarmSettings = AlarmSettings(
        soundType = selectedType,
        customRingtoneUri = customUri,
        customRingtoneTitle = customTitle,
        volumePercent = volumeSlider.toInt(),
        vibrateEnabled = vibrateEnabled,
        mathChallengeEnabled = mathEnabled
    )

    AlertDialog(
        onDismissRequest = {
            AlarmSoundManager.stopAlarm()
            onDismiss()
        },
        title = {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(
                    imageVector = Icons.Default.Alarm,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.secondary
                )
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    text = "إعدادات المنبه ونوع الصوت",
                    fontWeight = FontWeight.Bold
                )
            }
        },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Text(
                    text = "اختر نغمة التنبيه عند إيقاظك من أحد أعضاء المجموعة:",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.8f)
                )

                AlarmSoundType.entries.forEach { option ->
                    val isSelected = customUri.isBlank() && selectedType == option
                    Card(
                        onClick = {
                            customUri = ""
                            customTitle = ""
                            selectedType = option
                        },
                        shape = RoundedCornerShape(12.dp),
                        colors = CardDefaults.cardColors(
                            containerColor = if (isSelected) {
                                MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.6f)
                            } else {
                                MaterialTheme.colorScheme.background
                            }
                        )
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = option.title,
                                    fontWeight = FontWeight.Bold,
                                    style = MaterialTheme.typography.bodyMedium
                                )
                                Text(
                                    text = option.description,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.7f)
                                )
                            }
                            if (isSelected) {
                                Icon(
                                    imageVector = Icons.Default.CheckCircle,
                                    contentDescription = "مختار",
                                    tint = MaterialTheme.colorScheme.primary
                                )
                            }
                        }
                    }
                }

                OutlinedButton(
                    onClick = {
                        val intent = Intent(RingtoneManager.ACTION_RINGTONE_PICKER).apply {
                            putExtra(RingtoneManager.EXTRA_RINGTONE_TYPE, RingtoneManager.TYPE_ALL)
                            putExtra(RingtoneManager.EXTRA_RINGTONE_TITLE, "اختر نغمة من الهاتف (أذان أو منبه)")
                            putExtra(RingtoneManager.EXTRA_RINGTONE_SHOW_SILENT, false)
                            putExtra(RingtoneManager.EXTRA_RINGTONE_SHOW_DEFAULT, true)
                        }
                        ringtonePickerLauncher.launch(intent)
                    },
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Icon(Icons.Default.MusicNote, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = if (customTitle.isNotBlank()) "النغمة المختارة: $customTitle" else "اختيار نغمة أو أذان من الهاتف",
                        style = MaterialTheme.typography.labelMedium
                    )
                }

                if (selectedType != AlarmSoundType.VIBRATE_ONLY || customUri.isNotBlank()) {
                    Column {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Icon(Icons.Default.VolumeUp, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(modifier = Modifier.width(6.dp))
                                Text("مستوى صوت المنبه", style = MaterialTheme.typography.bodySmall)
                            }
                            Text("${volumeSlider.toInt()}%", fontWeight = FontWeight.Bold, style = MaterialTheme.typography.labelMedium)
                        }
                        Slider(
                            value = volumeSlider,
                            onValueChange = { volumeSlider = it },
                            valueRange = 20f..100f
                        )
                    }
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "تشغيل الاهتزاز مع الرنين",
                        style = MaterialTheme.typography.bodySmall,
                        modifier = Modifier.weight(1f)
                    )
                    Switch(checked = vibrateEnabled, onCheckedChange = { vibrateEnabled = it })
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "طلب حل مسألة حسابية لإيقاف المنبه",
                        style = MaterialTheme.typography.bodySmall,
                        modifier = Modifier.weight(1f)
                    )
                    Switch(checked = mathEnabled, onCheckedChange = { mathEnabled = it })
                }

                FilledTonalButton(
                    onClick = {
                        if (isPreviewPlaying) {
                            AlarmSoundManager.stopAlarm()
                            isPreviewPlaying = false
                        } else {
                            AlarmSoundManager.startAlarm(context, currentDraftSettings())
                            isPreviewPlaying = true
                        }
                    },
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Icon(
                        imageVector = if (isPreviewPlaying) Icons.Default.Stop else Icons.Default.PlayArrow,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(if (isPreviewPlaying) "إيقاف التجربة الصوتية" else "معاينة الصوت والاهتزاز الآن")
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    AlarmSoundManager.stopAlarm()
                    AlarmSoundManager.saveSettings(context, currentDraftSettings())
                    Toast.makeText(context, "تم حفظ إعدادات المنبه والصوت", Toast.LENGTH_SHORT).show()
                    onDismiss()
                }
            ) {
                Text("حفظ")
            }
        },
        dismissButton = {
            TextButton(
                onClick = {
                    AlarmSoundManager.stopAlarm()
                    onDismiss()
                }
            ) {
                Text("إلغاء")
            }
        }
    )
}
