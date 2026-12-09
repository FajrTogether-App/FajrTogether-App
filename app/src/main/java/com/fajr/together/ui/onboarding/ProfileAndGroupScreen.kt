package com.fajr.together.ui.onboarding

import android.Manifest
import android.graphics.BitmapFactory
import android.net.Uri
import android.widget.Toast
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
import androidx.compose.material.icons.filled.Alarm
import androidx.compose.material.icons.filled.BugReport
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.EmojiEvents
import androidx.compose.material.icons.filled.GroupAdd
import androidx.compose.material.icons.filled.HourglassTop
import androidx.compose.material.icons.filled.LocationOn
import androidx.compose.material.icons.filled.MyLocation
import androidx.compose.material.icons.filled.PhotoCamera
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.fajr.together.data.AvatarOption
import com.fajr.together.data.PublicGroupInfo
import com.fajr.together.data.UserGender
import com.fajr.together.data.UserProfile
import com.fajr.together.util.LocationHelper

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ProfileAndGroupScreen(
    existingProfile: UserProfile?,
    publicGroups: List<PublicGroupInfo> = emptyList(),
    pendingGroupCode: String? = null,
    pendingGroupName: String = "",
    isEditingProfileOnly: Boolean = false,
    onOpenDiagnostics: () -> Unit = {},
    onOpenAlarmSettings: () -> Unit = {},
    onCreateGroup: (profile: UserProfile, groupName: String, isPublic: Boolean, requiresApproval: Boolean) -> Unit = { _, _, _, _ -> },
    onJoinByCode: (profile: UserProfile, code: String) -> Unit = { _, _ -> },
    onRequestJoinPublicGroup: (profile: UserProfile, group: PublicGroupInfo) -> Unit = { _, _ -> },
    onCancelPendingRequest: () -> Unit = {},
    onUpdateProfileOnly: (profile: UserProfile) -> Unit = {},
    onCancelEdit: () -> Unit = {}
) {
    val context = LocalContext.current
    val clipboardManager = LocalClipboardManager.current

    var name by remember { mutableStateOf(existingProfile?.name ?: "") }
    var age by remember { mutableStateOf(existingProfile?.age ?: "") }
    var selectedGender by remember { mutableStateOf(existingProfile?.gender ?: UserGender.MALE) }
    var selectedAvatar by remember {
        mutableStateOf(AvatarOption.fromId(existingProfile?.avatarId ?: AvatarOption.MOSQUE.id))
    }
    var customPhotoUri by remember { mutableStateOf(existingProfile?.customPhotoUri ?: "") }
    var zone by remember { mutableStateOf(existingProfile?.zone ?: "حي السلام") }

    var selectedTab by remember { mutableIntStateOf(0) }
    var groupNameInput by remember { mutableStateOf("مجموعة الفجر") }
    var isPublicGroup by remember { mutableStateOf(true) }
    var requiresApproval by remember { mutableStateOf(true) }
    var groupCodeInput by remember { mutableStateOf("") }
    var searchQuery by remember { mutableStateOf("") }
    var filterByMyZone by remember { mutableStateOf(false) }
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

    fun buildCurrentProfile(): UserProfile = UserProfile(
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

    Scaffold(
        topBar = {
            TopAppBar(
                title = {
                    Text(
                        text = if (isEditingProfileOnly) "تعديل الملف الشخصي" else "الدخول السريع والمجموعات",
                        fontWeight = FontWeight.Bold
                    )
                },
                actions = {
                    IconButton(onClick = onOpenAlarmSettings) {
                        Icon(
                            imageVector = Icons.Default.Alarm,
                            contentDescription = "إعدادات المنبه والصوت",
                            tint = MaterialTheme.colorScheme.primary
                        )
                    }
                    IconButton(onClick = onOpenDiagnostics) {
                        Icon(
                            imageVector = Icons.Default.BugReport,
                            contentDescription = "تشخيص الاتصال",
                            tint = MaterialTheme.colorScheme.secondary
                        )
                    }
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
            if (!pendingGroupCode.isNullOrBlank() && !isEditingProfileOnly) {
                Card(
                    shape = RoundedCornerShape(16.dp),
                    colors = CardDefaults.cardColors(
                        containerColor = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.55f)
                    )
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(
                                imageVector = Icons.Default.HourglassTop,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.secondary
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                text = "طلب انضمامك قيد المراجعة",
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold
                            )
                        }
                        Text(
                            text = "تم إرسال طلبك إلى مدير «${pendingGroupName.ifBlank { "مجموعة $pendingGroupCode" }}» (رمز: $pendingGroupCode). ستدخل تلقائياً فور موافقته.",
                            style = MaterialTheme.typography.bodySmall
                        )
                        TextButton(onClick = onCancelPendingRequest) {
                            Text("إلغاء الطلب واختيار مجموعة أخرى")
                        }
                    }
                }
            }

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
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(68.dp)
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
                                Text(text = selectedAvatar.symbol, fontSize = 30.sp)
                            }
                        }

                        Column(modifier = Modifier.weight(1f)) {
                            OutlinedTextField(
                                value = name,
                                onValueChange = {
                                    name = it
                                    errorMessage = null
                                },
                                label = { Text("الاسم الظاهر للمجموعة *") },
                                singleLine = true,
                                modifier = Modifier.fillMaxWidth()
                            )
                            TextButton(
                                onClick = { imagePickerLauncher.launch("image/*") },
                                contentPadding = PaddingValues(0.dp)
                            ) {
                                Icon(Icons.Default.PhotoCamera, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(modifier = Modifier.width(4.dp))
                                Text("تغيير الصورة أو الرمز", style = MaterialTheme.typography.labelSmall)
                            }
                        }
                    }

                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        AvatarOption.entries.forEach { option ->
                            FilterChip(
                                selected = customPhotoUri.isBlank() && selectedAvatar == option,
                                onClick = {
                                    customPhotoUri = ""
                                    selectedAvatar = option
                                },
                                label = { Text("${option.symbol} ${option.label}", style = MaterialTheme.typography.labelSmall) }
                            )
                        }
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        OutlinedTextField(
                            value = age,
                            onValueChange = { if (it.length <= 3) age = it.filter { ch -> ch.isDigit() } },
                            label = { Text("السن") },
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                            singleLine = true,
                            modifier = Modifier.weight(0.8f)
                        )
                        Row(
                            modifier = Modifier.weight(1.4f),
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            listOf(UserGender.MALE, UserGender.FEMALE).forEach { g ->
                                FilterChip(
                                    selected = selectedGender == g,
                                    onClick = { selectedGender = g },
                                    label = { Text(g.label) }
                                )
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
                            Icon(Icons.Default.MyLocation, contentDescription = "تحديد منطقتي")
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

            if (isEditingProfileOnly) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    OutlinedButton(
                        onClick = onCancelEdit,
                        modifier = Modifier
                            .weight(1f)
                            .height(50.dp),
                        shape = RoundedCornerShape(12.dp)
                    ) {
                        Text("إلغاء")
                    }
                    Button(
                        onClick = {
                            if (name.isBlank()) {
                                errorMessage = "يرجى إدخال اسم المستخدم"
                                return@Button
                            }
                            onUpdateProfileOnly(buildCurrentProfile())
                        },
                        modifier = Modifier
                            .weight(2f)
                            .height(50.dp),
                        shape = RoundedCornerShape(12.dp)
                    ) {
                        Text("حفظ التعديلات", fontWeight = FontWeight.Bold)
                    }
                }
            } else {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    FilterChip(
                        selected = selectedTab == 0,
                        onClick = { selectedTab = 0 },
                        label = { Text("إنشاء مجموعة") },
                        leadingIcon = { Icon(Icons.Default.AddCircle, contentDescription = null, modifier = Modifier.size(18.dp)) }
                    )
                    FilterChip(
                        selected = selectedTab == 1,
                        onClick = { selectedTab = 1 },
                        label = { Text("مجموعات المنطقة والسباق") },
                        leadingIcon = { Icon(Icons.Default.Search, contentDescription = null, modifier = Modifier.size(18.dp)) }
                    )
                    FilterChip(
                        selected = selectedTab == 2,
                        onClick = { selectedTab = 2 },
                        label = { Text("دخول برمز") },
                        leadingIcon = { Icon(Icons.Default.GroupAdd, contentDescription = null, modifier = Modifier.size(18.dp)) }
                    )
                }

                when (selectedTab) {
                    0 -> {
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
                                OutlinedTextField(
                                    value = groupNameInput,
                                    onValueChange = { groupNameInput = it },
                                    label = { Text("اسم المجموعة الجديدة") },
                                    singleLine = true,
                                    modifier = Modifier.fillMaxWidth()
                                )

                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text(
                                        text = "إظهار المجموعة في البحث وسباق النجوم",
                                        style = MaterialTheme.typography.bodySmall,
                                        modifier = Modifier.weight(1f)
                                    )
                                    Switch(checked = isPublicGroup, onCheckedChange = { isPublicGroup = it })
                                }

                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text(
                                        text = "اشتراط موافقة المدير لقبول الأعضاء الجدد",
                                        style = MaterialTheme.typography.bodySmall,
                                        modifier = Modifier.weight(1f)
                                    )
                                    Switch(checked = requiresApproval, onCheckedChange = { requiresApproval = it })
                                }

                                Button(
                                    onClick = {
                                        if (name.isBlank()) {
                                            errorMessage = "يرجى إدخال اسمك أولاً في الأعلى"
                                            return@Button
                                        }
                                        onCreateGroup(buildCurrentProfile(), groupNameInput, isPublicGroup, requiresApproval)
                                    },
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(52.dp),
                                    shape = RoundedCornerShape(12.dp)
                                ) {
                                    Text("إنشاء والدخول الفوري", fontWeight = FontWeight.Bold, fontSize = 16.sp)
                                }
                            }
                        }
                    }

                    1 -> {
                        Card(
                            shape = RoundedCornerShape(16.dp),
                            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
                        ) {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(16.dp),
                                verticalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                OutlinedTextField(
                                    value = searchQuery,
                                    onValueChange = { searchQuery = it },
                                    label = { Text("ابحث باسم المجموعة أو الحي...") },
                                    leadingIcon = { Icon(Icons.Default.Search, contentDescription = null) },
                                    singleLine = true,
                                    modifier = Modifier.fillMaxWidth()
                                )

                                FilterChip(
                                    selected = filterByMyZone,
                                    onClick = { filterByMyZone = !filterByMyZone },
                                    label = { Text("مجموعات منطقتي فقط (${zone.ifBlank { "الكل" }})") },
                                    leadingIcon = { Icon(Icons.Default.LocationOn, contentDescription = null, modifier = Modifier.size(16.dp)) }
                                )

                                val rankedGroups = publicGroups
                                    .sortedByDescending { it.totalStars }
                                    .mapIndexed { index, g -> (index + 1) to g }
                                    .filter { (_, g) ->
                                        val matchesQuery = searchQuery.isBlank() ||
                                            g.groupName.contains(searchQuery, ignoreCase = true) ||
                                            g.zone.contains(searchQuery, ignoreCase = true)
                                        val matchesZone = !filterByMyZone || g.zone.contains(zone, ignoreCase = true)
                                        matchesQuery && matchesZone
                                    }

                                if (rankedGroups.isEmpty()) {
                                    Text(
                                        text = "لا توجد مجموعات مطابقة حالياً. أنشئ مجموعة أو اضغط زر التشخيص في الأعلى للتحقق من الاتصال.",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.7f)
                                    )
                                } else {
                                    rankedGroups.forEach { (rank, grp) ->
                                        val isPendingThis = pendingGroupCode == grp.groupCode
                                        Surface(
                                            shape = RoundedCornerShape(12.dp),
                                            color = MaterialTheme.colorScheme.background,
                                            modifier = Modifier.fillMaxWidth()
                                        ) {
                                            Row(
                                                modifier = Modifier
                                                    .fillMaxWidth()
                                                    .padding(12.dp),
                                                verticalAlignment = Alignment.CenterVertically,
                                                horizontalArrangement = Arrangement.SpaceBetween
                                            ) {
                                                Column(modifier = Modifier.weight(1f)) {
                                                    Row(verticalAlignment = Alignment.CenterVertically) {
                                                        Icon(
                                                            imageVector = Icons.Default.EmojiEvents,
                                                            contentDescription = null,
                                                            tint = MaterialTheme.colorScheme.secondary,
                                                            modifier = Modifier.size(16.dp)
                                                        )
                                                        Spacer(modifier = Modifier.width(4.dp))
                                                        Text(
                                                            text = "#$rank • ${grp.groupName}",
                                                            fontWeight = FontWeight.Bold,
                                                            style = MaterialTheme.typography.bodyMedium
                                                        )
                                                    }
                                                    Text(
                                                        text = "📍 ${grp.zone} • 👥 ${grp.memberCount} • ⭐ ${grp.totalStars}",
                                                        style = MaterialTheme.typography.labelSmall,
                                                        color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.75f)
                                                    )
                                                    Text(
                                                        text = if (grp.requiresApproval) "🔒 يتطلب موافقة المدير" else "✅ انضمام مباشر",
                                                        style = MaterialTheme.typography.labelSmall,
                                                        color = MaterialTheme.colorScheme.primary
                                                    )
                                                }

                                                Button(
                                                    onClick = {
                                                        if (name.isBlank()) {
                                                            errorMessage = "يرجى كتابة اسمك في الأعلى قبل طلب الانضمام"
                                                            return@Button
                                                        }
                                                        onRequestJoinPublicGroup(buildCurrentProfile(), grp)
                                                        Toast.makeText(
                                                            context,
                                                            if (grp.requiresApproval) "تم إرسال طلب الانضمام للمدير" else "تم الانضمام للمجموعة",
                                                            Toast.LENGTH_SHORT
                                                        ).show()
                                                    },
                                                    enabled = !isPendingThis,
                                                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                                                    shape = RoundedCornerShape(10.dp)
                                                ) {
                                                    Text(
                                                        text = when {
                                                            isPendingThis -> "قيد الانتظار"
                                                            grp.requiresApproval -> "طلب انضمام"
                                                            else -> "انضم الآن"
                                                        },
                                                        style = MaterialTheme.typography.labelMedium,
                                                        fontWeight = FontWeight.Bold
                                                    )
                                                }
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }

                    2 -> {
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
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    OutlinedTextField(
                                        value = groupCodeInput,
                                        onValueChange = { if (it.length <= 4) groupCodeInput = it.filter { ch -> ch.isDigit() } },
                                        label = { Text("رمز المجموعة (4 أرقام)") },
                                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                                        singleLine = true,
                                        modifier = Modifier.weight(1f)
                                    )
                                    OutlinedButton(
                                        onClick = {
                                            val clip = clipboardManager.getText()?.text ?: ""
                                            val digits = clip.filter { it.isDigit() }.take(4)
                                            if (digits.isNotBlank()) {
                                                groupCodeInput = digits
                                            } else {
                                                Toast.makeText(context, "لا يوجد رمز رقمي في الحافظة", Toast.LENGTH_SHORT).show()
                                            }
                                        }
                                    ) {
                                        Text("لصق")
                                    }
                                }

                                Button(
                                    onClick = {
                                        if (name.isBlank()) {
                                            errorMessage = "يرجى إدخال اسمك أولاً في الأعلى"
                                            return@Button
                                        }
                                        if (groupCodeInput.length < 4) {
                                            errorMessage = "يرجى إدخال رمز المجموعة المكون من 4 أرقام"
                                            return@Button
                                        }
                                        onJoinByCode(buildCurrentProfile(), groupCodeInput)
                                    },
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(52.dp),
                                    shape = RoundedCornerShape(12.dp)
                                ) {
                                    Icon(Icons.Default.CheckCircle, contentDescription = null)
                                    Spacer(modifier = Modifier.width(8.dp))
                                    Text("دخول المجموعة فوراً", fontWeight = FontWeight.Bold, fontSize = 16.sp)
                                }
                            }
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(20.dp))
        }
    }
}
