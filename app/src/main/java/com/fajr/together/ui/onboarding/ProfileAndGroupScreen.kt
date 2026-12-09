package com.fajr.together.ui.onboarding

import android.Manifest
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AddCircle
import androidx.compose.material.icons.filled.GroupAdd
import androidx.compose.material.icons.filled.MyLocation
import androidx.compose.material.icons.filled.PhotoCamera
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import android.graphics.BitmapFactory
import com.fajr.together.data.AvatarOption
import com.fajr.together.data.UserGender
import com.fajr.together.data.UserProfile
import com.fajr.together.util.LocationHelper

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ProfileAndGroupScreen(
    existingProfile: UserProfile?,
    isEditingProfileOnly: Boolean = false,
    onCompleteSetup: (profile: UserProfile, isCreatingGroup: Boolean, groupNameOrCode: String) -> Unit,
    onCancelEdit: () -> Unit = {}
) {
    val context = LocalContext.current

    var name by remember { mutableStateOf(existingProfile?.name ?: "") }
    var age by remember { mutableStateOf(existingProfile?.age ?: "") }
    var selectedGender by remember { mutableStateOf(existingProfile?.gender ?: UserGender.MALE) }
    var selectedAvatar by remember {
        mutableStateOf(AvatarOption.fromId(existingProfile?.avatarId ?: AvatarOption.MOSQUE.id))
    }
    var customPhotoUri by remember { mutableStateOf(existingProfile?.customPhotoUri ?: "") }
    var zone by remember { mutableStateOf(existingProfile?.zone ?: "حي السلام") }

    var isCreatingNewGroup by remember { mutableStateOf(true) }
    var groupNameInput by remember { mutableStateOf("مجموعة الفجر") }
    var groupCodeInput by remember { mutableStateOf("") }
    var errorMessage by remember { mutableStateOf<String?>(null) }

    val imagePickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.GetContent()
    ) { uri: Uri? ->
        if (uri != null) {
            customPhotoUri = uri.toString()
        }
    }

    val locationPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (granted) {
            zone = LocationHelper.detectZoneName(context)
        }
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = {
                    Text(
                        text = if (isEditingProfileOnly) "تعديل الملف الشخصي" else "إعداد الحساب والمجموعة",
                        fontWeight = FontWeight.Bold
                    )
                },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = MaterialTheme.colorScheme.background
                )
            )
        }
    ) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .padding(horizontal = 16.dp)
                .verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            // قسم الصورة الشخصية / الأفاتار
            Card(
                shape = RoundedCornerShape(16.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(16.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Text(
                        text = "صورة البروفايل أو الرمز التعبيري",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold
                    )
                    Spacer(modifier = Modifier.height(12.dp))

                    // معاينة الصورة الحالية
                    Box(
                        modifier = Modifier
                            .size(84.dp)
                            .clip(CircleShape)
                            .background(MaterialTheme.colorScheme.primaryContainer)
                            .border(2.dp, MaterialTheme.colorScheme.primary, CircleShape)
                            .clickable { imagePickerLauncher.launch("image/*") },
                        contentAlignment = Alignment.Center
                    ) {
                        val bitmap = remember(customPhotoUri) {
                            if (customPhotoUri.isNotBlank()) {
                                try {
                                    context.contentResolver.openInputStream(Uri.parse(customPhotoUri))?.use {
                                        BitmapFactory.decodeStream(it)?.asImageBitmap()
                                    }
                                } catch (_: Exception) {
                                    null
                                }
                            } else null
                        }

                        if (bitmap != null) {
                            Image(
                                bitmap = bitmap,
                                contentDescription = "صورة البروفايل",
                                contentScale = ContentScale.Crop,
                                modifier = Modifier.fillMaxSize()
                            )
                        } else {
                            Text(
                                text = selectedAvatar.symbol,
                                fontSize = 38.sp
                            )
                        }
                    }

                    Spacer(modifier = Modifier.height(8.dp))

                    TextButton(onClick = { imagePickerLauncher.launch("image/*") }) {
                        Icon(
                            imageVector = Icons.Default.PhotoCamera,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("اختيار صورة من المعرض")
                    }

                    if (customPhotoUri.isNotBlank()) {
                        TextButton(onClick = { customPhotoUri = "" }) {
                            Text("استخدام رمز تعبيري بدلاً من الصورة", style = MaterialTheme.typography.labelSmall)
                        }
                    }

                    Spacer(modifier = Modifier.height(6.dp))

                    // شريط الرموز الجاهزة
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        AvatarOption.entries.forEach { option ->
                            val isSelected = customPhotoUri.isBlank() && selectedAvatar == option
                            FilterChip(
                                selected = isSelected,
                                onClick = {
                                    customPhotoUri = ""
                                    selectedAvatar = option
                                },
                                label = { Text("${option.symbol} ${option.label}") }
                            )
                        }
                    }
                }
            }

            // بيانات المستخدم الأساسية
            Card(
                shape = RoundedCornerShape(16.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Text(
                        text = "معلومات الدخول والتعريف",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold
                    )

                    OutlinedTextField(
                        value = name,
                        onValueChange = {
                            name = it
                            errorMessage = null
                        },
                        label = { Text("اسم المستخدم الظاهر *") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        OutlinedTextField(
                            value = age,
                            onValueChange = { if (it.length <= 3) age = it.filter { ch -> ch.isDigit() } },
                            label = { Text("السن (اختياري)") },
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                            singleLine = true,
                            modifier = Modifier.weight(1f)
                        )

                        Column(modifier = Modifier.weight(1.4f)) {
                            Text(
                                text = "الجنس",
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.7f)
                            )
                            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                listOf(UserGender.MALE, UserGender.FEMALE).forEach { g ->
                                    FilterChip(
                                        selected = selectedGender == g,
                                        onClick = { selectedGender = g },
                                        label = { Text(g.label) }
                                    )
                                }
                            }
                        }
                    }

                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        OutlinedTextField(
                            value = zone,
                            onValueChange = { zone = it },
                            label = { Text("المنطقة / الحي") },
                            singleLine = true,
                            modifier = Modifier.weight(1f)
                        )
                        FilledTonalIconButton(
                            onClick = {
                                if (LocationHelper.hasCoarseLocationPermission(context)) {
                                    zone = LocationHelper.detectZoneName(context)
                                } else {
                                    locationPermissionLauncher.launch(Manifest.permission.ACCESS_COARSE_LOCATION)
                                }
                            }
                        ) {
                            Icon(
                                imageVector = Icons.Default.MyLocation,
                                contentDescription = "تحديد منطقتي"
                            )
                        }
                    }
                }
            }

            // اختيار المجموعة (يظهر عند الإعداد الأول أو تغيير المجموعة)
            if (!isEditingProfileOnly) {
                Card(
                    shape = RoundedCornerShape(16.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Text(
                            text = "المجموعة",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold
                        )

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            FilterChip(
                                selected = isCreatingNewGroup,
                                onClick = { isCreatingNewGroup = true },
                                label = { Text("إنشاء مجموعة جديدة") },
                                leadingIcon = {
                                    Icon(Icons.Default.AddCircle, contentDescription = null, modifier = Modifier.size(18.dp))
                                },
                                modifier = Modifier.weight(1f)
                            )
                            FilterChip(
                                selected = !isCreatingNewGroup,
                                onClick = { isCreatingNewGroup = false },
                                label = { Text("انضمام برمز") },
                                leadingIcon = {
                                    Icon(Icons.Default.GroupAdd, contentDescription = null, modifier = Modifier.size(18.dp))
                                },
                                modifier = Modifier.weight(1f)
                            )
                        }

                        if (isCreatingNewGroup) {
                            OutlinedTextField(
                                value = groupNameInput,
                                onValueChange = { groupNameInput = it },
                                label = { Text("اسم المجموعة (مثلاً: عائلة أحمد / شباب الحي)") },
                                singleLine = true,
                                modifier = Modifier.fillMaxWidth()
                            )
                        } else {
                            OutlinedTextField(
                                value = groupCodeInput,
                                onValueChange = { groupCodeInput = it },
                                label = { Text("أدخل رمز المجموعة (مثلاً: FAJR-4821)") },
                                singleLine = true,
                                modifier = Modifier.fillMaxWidth()
                            )
                        }
                    }
                }
            }

            if (errorMessage != null) {
                Text(
                    text = errorMessage!!,
                    color = MaterialTheme.colorScheme.error,
                    style = MaterialTheme.typography.bodySmall
                )
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                if (isEditingProfileOnly) {
                    OutlinedButton(
                        onClick = onCancelEdit,
                        modifier = Modifier
                            .weight(1f)
                            .height(52.dp),
                        shape = RoundedCornerShape(12.dp)
                    ) {
                        Text("إلغاء")
                    }
                }

                Button(
                    onClick = {
                        if (name.isBlank()) {
                            errorMessage = "يرجى إدخال اسم المستخدم الظاهر للمجموعة"
                            return@Button
                        }
                        if (!isEditingProfileOnly && !isCreatingNewGroup && groupCodeInput.isBlank()) {
                            errorMessage = "يرجى إدخال رمز المجموعة للانضمام"
                            return@Button
                        }

                        val profile = UserProfile(
                            userId = existingProfile?.userId ?: "",
                            name = name.trim(),
                            age = age.trim(),
                            gender = selectedGender,
                            avatarId = selectedAvatar.id,
                            customPhotoUri = customPhotoUri,
                            zone = zone.ifBlank { "حي السلام" },
                            prayerBalance = existingProfile?.prayerBalance ?: 12,
                            currentStreak = existingProfile?.currentStreak ?: 4
                        )
                        val groupArg = if (isCreatingNewGroup) groupNameInput else groupCodeInput
                        onCompleteSetup(profile, isCreatingNewGroup, groupArg)
                    },
                    modifier = Modifier
                        .weight(2f)
                        .height(52.dp),
                    shape = RoundedCornerShape(12.dp)
                ) {
                    Text(
                        text = if (isEditingProfileOnly) "حفظ التعديلات" else "دخول المجموعة",
                        fontWeight = FontWeight.Bold,
                        fontSize = 16.sp
                    )
                }
            }

            Spacer(modifier = Modifier.height(20.dp))
        }
    }
}
