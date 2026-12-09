package com.fajr.together.ui.home

import android.Manifest
import android.content.Intent
import android.graphics.BitmapFactory
import android.net.Uri
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AccountCircle
import androidx.compose.material.icons.filled.AdminPanelSettings
import androidx.compose.material.icons.filled.Alarm
import androidx.compose.material.icons.filled.Apps
import androidx.compose.material.icons.filled.BugReport
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.EmojiEvents
import androidx.compose.material.icons.filled.ExitToApp
import androidx.compose.material.icons.filled.Gavel
import androidx.compose.material.icons.filled.Groups
import androidx.compose.material.icons.filled.LocalFireDepartment
import androidx.compose.material.icons.filled.LocationOn
import androidx.compose.material.icons.filled.Mosque
import androidx.compose.material.icons.filled.MyLocation
import androidx.compose.material.icons.filled.NotificationsActive
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.Stars
import androidx.compose.material.icons.outlined.Bedtime
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.fajr.together.data.AvatarOption
import com.fajr.together.data.GroupMember
import com.fajr.together.data.JoinRequest
import com.fajr.together.data.MathChallenge
import com.fajr.together.data.UserGender
import com.fajr.together.data.WakeStatus
import com.fajr.together.util.AppIconManager
import com.fajr.together.util.AppIconOption
import com.fajr.together.util.LocationHelper

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun HomeScreen(
    viewModel: HomeViewModel,
    onOpenLegal: () -> Unit,
    onEditProfile: () -> Unit,
    onOpenRace: () -> Unit,
    onOpenDiagnostics: () -> Unit,
    onOpenAlarmSettings: () -> Unit
) {
    val state by viewModel.uiState.collectAsState()
    val context = LocalContext.current

    var showZoneDialog by remember { mutableStateOf(false) }
    var showIconPickerDialog by remember { mutableStateOf(false) }
    var showAdminRequestsDialog by remember { mutableStateOf(false) }

    val locationPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (granted) {
            viewModel.updateUserZone(LocationHelper.detectZoneName(context))
        }
    }

    if (state.isIncomingAlarmActive) {
        val challenge = state.activeMathChallenge
        if (challenge != null) {
            MathWakeUpVerificationDialog(
                groupName = state.groupName,
                challenge = challenge,
                answerInput = state.mathAnswerInput,
                errorText = state.mathErrorText,
                onAnswerChange = { viewModel.onMathAnswerChanged(it) },
                onSubmit = { viewModel.submitMathChallenge() }
            )
        } else {
            SimpleWakeUpAlarmDialog(
                groupName = state.groupName,
                onConfirmAwake = { viewModel.dismissAlarmDirectlyWithoutMath() }
            )
        }
    }

    if (showIconPickerDialog) {
        AppIconPickerDialog(
            onDismiss = { showIconPickerDialog = false }
        )
    }

    if (showAdminRequestsDialog) {
        AdminRequestsDialog(
            requests = state.pendingJoinRequests,
            onApprove = { viewModel.approveRequest(it) },
            onReject = { viewModel.rejectRequest(it) },
            onDismiss = { showAdminRequestsDialog = false }
        )
    }

    if (showZoneDialog) {
        ZoneSettingsDialog(
            currentZone = state.userProfile.zone,
            isSplitEnabled = state.isZoneSplitEnabled,
            totalMembers = state.members.size,
            threshold = state.autoSplitThreshold,
            onToggleSplit = { viewModel.toggleZoneSplit(it) },
            onSaveZone = { zone ->
                viewModel.updateUserZone(zone)
                showZoneDialog = false
            },
            onDetectGps = {
                if (LocationHelper.hasCoarseLocationPermission(context)) {
                    viewModel.updateUserZone(LocationHelper.detectZoneName(context))
                } else {
                    locationPermissionLauncher.launch(Manifest.permission.ACCESS_COARSE_LOCATION)
                }
            },
            onDismiss = { showZoneDialog = false }
        )
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            imageVector = Icons.Default.Mosque,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(20.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = "لنصلي الفجر",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold
                        )
                    }
                },
                actions = {
                    if (state.isCurrentUserAdmin) {
                        IconButton(onClick = { showAdminRequestsDialog = true }) {
                            BadgedBox(
                                badge = {
                                    if (state.pendingJoinRequests.isNotEmpty()) {
                                        Badge { Text("${state.pendingJoinRequests.size}") }
                                    }
                                }
                            ) {
                                Icon(
                                    imageVector = Icons.Default.AdminPanelSettings,
                                    contentDescription = "طلبات الانضمام",
                                    tint = MaterialTheme.colorScheme.secondary
                                )
                            }
                        }
                    }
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
                            tint = if (state.isCloudConnected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.error
                        )
                    }
                    IconButton(onClick = onOpenRace) {
                        Icon(
                            imageVector = Icons.Default.EmojiEvents,
                            contentDescription = "سباق المجموعات",
                            tint = MaterialTheme.colorScheme.secondary
                        )
                    }
                    IconButton(onClick = { showIconPickerDialog = true }) {
                        Icon(
                            imageVector = Icons.Default.Apps,
                            contentDescription = "تغيير أيقونة التطبيق"
                        )
                    }
                    IconButton(onClick = onEditProfile) {
                        Icon(
                            imageVector = Icons.Default.AccountCircle,
                            contentDescription = "الملف الشخصي"
                        )
                    }
                    IconButton(onClick = onOpenLegal) {
                        Icon(
                            imageVector = Icons.Default.Gavel,
                            contentDescription = "الهدي والخصوصية"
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
                .padding(horizontal = 16.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            // شريط الزاوية العلوي لإظهار اسم المجموعة ورمزها ومنطقتها بشكل بارز
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.7f),
                    modifier = Modifier
                        .weight(1f, fill = false)
                        .border(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.45f), RoundedCornerShape(12.dp))
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Default.Groups,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.secondary,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = state.groupName,
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.ExtraBold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Surface(
                            shape = RoundedCornerShape(6.dp),
                            color = MaterialTheme.colorScheme.background
                        ) {
                            Text(
                                text = "#${state.groupCode}",
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                            )
                        }
                        Spacer(modifier = Modifier.width(4.dp))
                        IconButton(
                            onClick = {
                                val shareText = "انضم معنا في تطبيق «لنصلي الفجر»!\nاسم المجموعة: ${state.groupName}\nرمز الانضمام: ${state.groupCode}"
                                val intent = Intent(Intent.ACTION_SEND).apply {
                                    type = "text/plain"
                                    putExtra(Intent.EXTRA_TEXT, shareText)
                                }
                                context.startActivity(Intent.createChooser(intent, "مشاركة رمز المجموعة"))
                            },
                            modifier = Modifier.size(24.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Default.Share,
                                contentDescription = "مشاركة رمز المجموعة",
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(14.dp)
                            )
                        }
                    }
                }

                Spacer(modifier = Modifier.width(8.dp))

                Surface(
                    onClick = { showZoneDialog = true },
                    shape = RoundedCornerShape(10.dp),
                    color = MaterialTheme.colorScheme.surface
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 6.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Default.LocationOn,
                            contentDescription = "تحديد المنطقة",
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(14.dp)
                        )
                        Spacer(modifier = Modifier.width(3.dp))
                        Text(
                            text = state.userProfile.zone,
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.SemiBold
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(8.dp))

            UserBalanceCard(
                balance = state.userProfile.prayerBalance,
                streak = state.userProfile.currentStreak,
                isCloudConnected = state.isCloudConnected,
                onTestAlarm = { viewModel.triggerIncomingWakeUpTest() },
                onResetDemo = { viewModel.resetDemo() },
                onSwitchGroup = { viewModel.switchOrLeaveGroup() },
                onOpenDiagnostics = onOpenDiagnostics
            )

            Spacer(modifier = Modifier.height(10.dp))

            if (state.isAutoSplitActive) {
                ZoneFilterBar(
                    zones = state.availableZones,
                    selectedZone = state.selectedZoneFilter,
                    members = state.members,
                    onSelectZone = { viewModel.selectZoneFilter(it) }
                )
                Spacer(modifier = Modifier.height(10.dp))
            }

            val targetLabel = if (state.isAutoSplitActive && state.selectedZoneFilter != "الكل") {
                "أيقظ ${state.selectedZoneFilter}"
            } else {
                "أيقظ المجموعة"
            }

            WakeUpActionButton(
                isAwake = state.isCurrentUserAwake,
                isPrayed = state.isCurrentUserPrayed,
                actionLabel = targetLabel,
                onClick = { viewModel.wakeUpAndAlertGroup() }
            )

            if (state.isCurrentUserAwake && !state.isCurrentUserPrayed) {
                Spacer(modifier = Modifier.height(10.dp))
                Button(
                    onClick = { viewModel.confirmPrayerCompleted() },
                    colors = ButtonDefaults.buttonColors(
                        containerColor = MaterialTheme.colorScheme.primary,
                        contentColor = Color(0xFF003731)
                    ),
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier
                        .fillMaxWidth(0.75f)
                        .height(46.dp)
                ) {
                    Icon(
                        imageVector = Icons.Default.Mosque,
                        contentDescription = null,
                        modifier = Modifier.size(20.dp)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = "أتممت صلاة الفجر (+1 رصيد)",
                        fontWeight = FontWeight.Bold
                    )
                }
            }

            Spacer(modifier = Modifier.height(12.dp))

            val displayedMembers = state.visibleMembers
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                val listTitle = if (state.isAutoSplitActive && state.selectedZoneFilter != "الكل") {
                    "أعضاء ${state.selectedZoneFilter} (${displayedMembers.size})"
                } else {
                    "أعضاء ${state.groupName} (${displayedMembers.size})"
                }
                Text(
                    text = listTitle,
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold
                )
                val readyCount = displayedMembers.count {
                    it.status == WakeStatus.AWAKE || it.status == WakeStatus.PRAYED
                }
                Text(
                    text = "مستيقظون/مصلّون: $readyCount/${displayedMembers.size}",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.primary
                )
            }

            Spacer(modifier = Modifier.height(8.dp))

            LazyColumn(
                verticalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier.weight(1f)
            ) {
                items(displayedMembers, key = { it.id }) { member ->
                    MemberCard(
                        member = member,
                        canRemove = state.isCurrentUserAdmin && member.id != state.userProfile.userId,
                        onRemoveMember = { viewModel.removeMember(member.id) }
                    )
                }
            }
        }
    }
}

@Composable
private fun SimpleWakeUpAlarmDialog(
    groupName: String,
    onConfirmAwake: () -> Unit
) {
    Dialog(
        onDismissRequest = {},
        properties = DialogProperties(dismissOnBackPress = false, dismissOnClickOutside = false)
    ) {
        Card(
            shape = RoundedCornerShape(20.dp),
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(22.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                Icon(
                    imageVector = Icons.Default.NotificationsActive,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.secondary,
                    modifier = Modifier.size(52.dp)
                )
                Text(
                    text = "حان وقت صلاة الفجر!",
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.Bold
                )
                Text(
                    text = "أحد أعضاء «$groupName» يوقظك الآن للصلاة.",
                    style = MaterialTheme.typography.bodyMedium,
                    textAlign = TextAlign.Center
                )
                Button(
                    onClick = onConfirmAwake,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(52.dp),
                    shape = RoundedCornerShape(12.dp)
                ) {
                    Text(
                        text = "إيقاف المنبه وتأكيد الاستيقاظ",
                        fontWeight = FontWeight.Bold,
                        fontSize = 16.sp
                    )
                }
            }
        }
    }
}

@Composable
private fun AdminRequestsDialog(
    requests: List<JoinRequest>,
    onApprove: (JoinRequest) -> Unit,
    onReject: (String) -> Unit,
    onDismiss: () -> Unit
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Text(
                text = "طلبات الانضمام (${requests.size})",
                fontWeight = FontWeight.Bold
            )
        },
        text = {
            if (requests.isEmpty()) {
                Text("لا توجد طلبات انضمام معلقة حالياً.")
            } else {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    requests.forEach { req ->
                        Card(
                            shape = RoundedCornerShape(12.dp),
                            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.background)
                        ) {
                            Column(modifier = Modifier.padding(12.dp)) {
                                Text(
                                    text = "${AvatarOption.fromId(req.avatarId).symbol} ${req.name}",
                                    fontWeight = FontWeight.Bold
                                )
                                Text(
                                    text = "📍 ${req.zone} • ⭐ ${req.prayerBalance} رصيد",
                                    style = MaterialTheme.typography.labelSmall
                                )
                                Spacer(modifier = Modifier.height(8.dp))
                                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    Button(
                                        onClick = { onApprove(req) },
                                        modifier = Modifier.weight(1f)
                                    ) {
                                        Text("قبول")
                                    }
                                    OutlinedButton(
                                        onClick = { onReject(req.userId) },
                                        modifier = Modifier.weight(1f)
                                    ) {
                                        Text("رفض")
                                    }
                                }
                            }
                        }
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) {
                Text("إغلاق")
            }
        }
    )
}

@Composable
private fun UserBalanceCard(
    balance: Int,
    streak: Int,
    isCloudConnected: Boolean,
    onTestAlarm: () -> Unit,
    onResetDemo: () -> Unit,
    onSwitchGroup: () -> Unit,
    onOpenDiagnostics: () -> Unit
) {
    Card(
        shape = RoundedCornerShape(14.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(
                    imageVector = Icons.Default.Stars,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.secondary,
                    modifier = Modifier.size(22.dp)
                )
                Spacer(modifier = Modifier.width(6.dp))
                Column {
                    Text(
                        text = "رصيدك: $balance صلاة",
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.Bold
                    )
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            imageVector = Icons.Default.LocalFireDepartment,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.secondary,
                            modifier = Modifier.size(14.dp)
                        )
                        Text(
                            text = "سلسلة $streak أيام • ${if (isCloudConnected) "متصل بالسحابة" else "غير متصل"}",
                            style = MaterialTheme.typography.labelSmall,
                            color = if (isCloudConnected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.error
                        )
                    }
                }
            }

            Row(verticalAlignment = Alignment.CenterVertically) {
                TextButton(
                    onClick = onTestAlarm,
                    contentPadding = PaddingValues(horizontal = 8.dp, vertical = 4.dp)
                ) {
                    Text(
                        text = "اختبر المنبه",
                        style = MaterialTheme.typography.labelSmall
                    )
                }
                IconButton(onClick = onResetDemo, modifier = Modifier.size(32.dp)) {
                    Icon(
                        imageVector = Icons.Default.Refresh,
                        contentDescription = "إعادة التجربة",
                        modifier = Modifier.size(18.dp)
                    )
                }
                IconButton(onClick = onSwitchGroup, modifier = Modifier.size(32.dp)) {
                    Icon(
                        imageVector = Icons.Default.ExitToApp,
                        contentDescription = "تغيير المجموعة",
                        modifier = Modifier.size(18.dp)
                    )
                }
            }
        }
    }
}

@Composable
private fun MathWakeUpVerificationDialog(
    groupName: String,
    challenge: MathChallenge,
    answerInput: String,
    errorText: String?,
    onAnswerChange: (String) -> Unit,
    onSubmit: () -> Unit
) {
    Dialog(
        onDismissRequest = {},
        properties = DialogProperties(dismissOnBackPress = false, dismissOnClickOutside = false)
    ) {
        Card(
            shape = RoundedCornerShape(20.dp),
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(20.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Icon(
                    imageVector = Icons.Default.NotificationsActive,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.secondary,
                    modifier = Modifier.size(44.dp)
                )
                Text(
                    text = "حان وقت صلاة الفجر!",
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.Bold
                )
                Text(
                    text = "أحد أعضاء «$groupName» يوقظك الآن.\nحلّ المسألة الحسابية لإيقاف المنبه وتأكيد استيقاظك:",
                    style = MaterialTheme.typography.bodyMedium,
                    textAlign = TextAlign.Center,
                    color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.85f)
                )

                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.5f)
                ) {
                    Text(
                        text = challenge.questionText,
                        style = MaterialTheme.typography.headlineMedium,
                        fontWeight = FontWeight.ExtraBold,
                        color = MaterialTheme.colorScheme.secondary,
                        modifier = Modifier.padding(horizontal = 24.dp, vertical = 10.dp)
                    )
                }

                OutlinedTextField(
                    value = answerInput,
                    onValueChange = onAnswerChange,
                    label = { Text("اكتب الناتج هنا") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    singleLine = true,
                    isError = errorText != null,
                    modifier = Modifier.fillMaxWidth()
                )

                if (errorText != null) {
                    Text(
                        text = errorText,
                        color = MaterialTheme.colorScheme.error,
                        style = MaterialTheme.typography.bodySmall,
                        textAlign = TextAlign.Center
                    )
                }

                Button(
                    onClick = onSubmit,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(50.dp),
                    shape = RoundedCornerShape(12.dp)
                ) {
                    Text(
                        text = "تأكيد الاستيقاظ وإيقاف الرنين",
                        fontWeight = FontWeight.Bold
                    )
                }
            }
        }
    }
}

@Composable
private fun AppIconPickerDialog(onDismiss: () -> Unit) {
    val context = LocalContext.current
    var currentOption by remember { mutableStateOf(AppIconManager.getSelectedIcon(context)) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Text(
                text = "اختر أيقونة التطبيق",
                fontWeight = FontWeight.Bold
            )
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(
                    text = "اختر الشكل المفضل لأيقونة «لنصلي الفجر» على الشاشة الرئيسية لهاتفك:",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.8f)
                )
                AppIconOption.entries.forEach { option ->
                    val selected = option == currentOption
                    Card(
                        onClick = {
                            currentOption = option
                            AppIconManager.setAppIcon(context, option)
                            Toast.makeText(
                                context,
                                "تم تغيير الأيقونة إلى: ${option.title}",
                                Toast.LENGTH_SHORT
                            ).show()
                            onDismiss()
                        },
                        shape = RoundedCornerShape(12.dp),
                        colors = CardDefaults.cardColors(
                            containerColor = if (selected) {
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
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Image(
                                painter = painterResource(id = option.previewRes),
                                contentDescription = option.title,
                                modifier = Modifier
                                    .size(44.dp)
                                    .clip(RoundedCornerShape(10.dp))
                            )
                            Spacer(modifier = Modifier.width(12.dp))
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
                            if (selected) {
                                Icon(
                                    imageVector = Icons.Default.CheckCircle,
                                    contentDescription = "مفعّل",
                                    tint = MaterialTheme.colorScheme.primary
                                )
                            }
                        }
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) {
                Text("إغلاق")
            }
        }
    )
}

@Composable
private fun ZoneFilterBar(
    zones: List<String>,
    selectedZone: String,
    members: List<GroupMember>,
    onSelectZone: (String) -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .horizontalScroll(rememberScrollState()),
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        zones.forEach { zone ->
            val count = if (zone == "الكل") members.size else members.count { it.zone == zone }
            FilterChip(
                selected = selectedZone == zone,
                onClick = { onSelectZone(zone) },
                label = {
                    Text(
                        text = "$zone ($count)",
                        style = MaterialTheme.typography.labelMedium
                    )
                },
                leadingIcon = if (zone != "الكل") {
                    {
                        Icon(
                            imageVector = Icons.Default.LocationOn,
                            contentDescription = null,
                            modifier = Modifier.size(16.dp)
                        )
                    }
                } else null
            )
        }
    }
}

@Composable
private fun ZoneSettingsDialog(
    currentZone: String,
    isSplitEnabled: Boolean,
    totalMembers: Int,
    threshold: Int,
    onToggleSplit: (Boolean) -> Unit,
    onSaveZone: (String) -> Unit,
    onDetectGps: () -> Unit,
    onDismiss: () -> Unit
) {
    var zoneText by remember(currentZone) { mutableStateOf(currentZone) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Text(
                text = "الموقع وتقسيم المناطق",
                fontWeight = FontWeight.Bold
            )
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Text(
                    text = "عند وصول أعضاء المجموعة إلى $threshold أشخاص أو أكثر، تُقسم المجموعة تلقائياً إلى مناطق حسب الحي أو المدينة.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.8f)
                )

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "تقسيم تلقائي حسب المنطقة ($totalMembers أعضاء)",
                        style = MaterialTheme.typography.bodyMedium,
                        modifier = Modifier.weight(1f)
                    )
                    Switch(
                        checked = isSplitEnabled,
                        onCheckedChange = onToggleSplit
                    )
                }

                OutlinedTextField(
                    value = zoneText,
                    onValueChange = { zoneText = it },
                    label = { Text("اسم منطقتك / الحي") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )

                OutlinedButton(
                    onClick = onDetectGps,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Icon(
                        imageVector = Icons.Default.MyLocation,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text("تحديد منطقتي تلقائياً (موقع تقريبي)")
                }
            }
        },
        confirmButton = {
            Button(onClick = { onSaveZone(zoneText) }) {
                Text("حفظ")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("إلغاء")
            }
        }
    )
}

@Composable
private fun WakeUpActionButton(
    isAwake: Boolean,
    isPrayed: Boolean,
    actionLabel: String,
    onClick: () -> Unit
) {
    val buttonColor = when {
        isPrayed -> Color(0xFF81C784)
        isAwake -> MaterialTheme.colorScheme.primary
        else -> MaterialTheme.colorScheme.secondary
    }

    val buttonText = when {
        isPrayed -> "تقبل الله\nصلاتك 🕌"
        isAwake -> "تم إرسال التنبيه\nللمجموعة"
        else -> "أنا مستيقظ\n$actionLabel"
    }

    Surface(
        onClick = onClick,
        enabled = !isAwake,
        shape = CircleShape,
        color = buttonColor,
        modifier = Modifier.size(152.dp),
        shadowElevation = 8.dp
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(14.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center
        ) {
            Icon(
                imageVector = when {
                    isPrayed -> Icons.Default.Mosque
                    isAwake -> Icons.Default.CheckCircle
                    else -> Icons.Default.NotificationsActive
                },
                contentDescription = null,
                modifier = Modifier.size(36.dp),
                tint = Color(0xFF0F171A)
            )
            Spacer(modifier = Modifier.height(6.dp))
            Text(
                text = buttonText,
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.Bold,
                textAlign = TextAlign.Center,
                color = Color(0xFF0F171A),
                lineHeight = 20.sp
            )
        }
    }
}

@Composable
private fun MemberCard(
    member: GroupMember,
    canRemove: Boolean = false,
    onRemoveMember: () -> Unit = {}
) {
    val context = LocalContext.current
    val (statusText, statusColor, icon) = when (member.status) {
        WakeStatus.PRAYED -> Triple(
            "أتمّ الصلاة 🕌",
            Color(0xFF81C784),
            Icons.Default.Mosque
        )
        WakeStatus.AWAKE -> Triple(
            "مستيقظ (${member.wakeTime})",
            MaterialTheme.colorScheme.primary,
            Icons.Default.CheckCircle
        )
        WakeStatus.RINGING -> Triple(
            "يرن هاتفه الآن...",
            MaterialTheme.colorScheme.secondary,
            Icons.Default.NotificationsActive
        )
        WakeStatus.SLEEPING -> Triple(
            "لم يستيقظ بعد",
            MaterialTheme.colorScheme.onSurface.copy(alpha = 0.5f),
            Icons.Outlined.Bedtime
        )
    }

    val avatar = AvatarOption.fromId(member.avatarId)
    val subDetails = buildList {
        if (member.isAdmin) add("👑 المدير")
        add(member.zone)
        if (member.age.isNotBlank()) add("${member.age} سنة")
        if (member.gender != UserGender.UNSPECIFIED) add(member.gender.label)
    }.joinToString(" • ")

    Card(
        shape = RoundedCornerShape(14.dp),
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.surface
        ),
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.weight(1f)
            ) {
                Box(
                    modifier = Modifier
                        .size(44.dp)
                        .clip(CircleShape)
                        .background(statusColor.copy(alpha = 0.18f)),
                    contentAlignment = Alignment.Center
                ) {
                    val bitmap = remember(member.customPhotoUri) {
                        if (member.customPhotoUri.isNotBlank()) {
                            try {
                                context.contentResolver.openInputStream(Uri.parse(member.customPhotoUri))?.use {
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
                            contentDescription = member.name,
                            contentScale = ContentScale.Crop,
                            modifier = Modifier.fillMaxSize()
                        )
                    } else {
                        Text(
                            text = avatar.symbol,
                            fontSize = 20.sp
                        )
                    }
                }
                Spacer(modifier = Modifier.width(10.dp))
                Column {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(
                            text = member.name,
                            style = MaterialTheme.typography.bodyMedium,
                            fontWeight = FontWeight.Bold
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Surface(
                            shape = RoundedCornerShape(6.dp),
                            color = MaterialTheme.colorScheme.secondary.copy(alpha = 0.15f)
                        ) {
                            Text(
                                text = "⭐ ${member.prayerBalance}",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.secondary,
                                modifier = Modifier.padding(horizontal = 5.dp, vertical = 1.dp)
                            )
                        }
                    }
                    Text(
                        text = subDetails,
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.65f)
                    )
                }
            }

            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    text = statusText,
                    style = MaterialTheme.typography.labelSmall,
                    color = statusColor,
                    fontWeight = FontWeight.SemiBold
                )
                Spacer(modifier = Modifier.width(4.dp))
                Icon(
                    imageVector = icon,
                    contentDescription = statusText,
                    tint = statusColor,
                    modifier = Modifier.size(18.dp)
                )
                if (canRemove) {
                    IconButton(onClick = onRemoveMember, modifier = Modifier.size(28.dp)) {
                        Icon(
                            imageVector = Icons.Default.Delete,
                            contentDescription = "إزالة العضو",
                            tint = MaterialTheme.colorScheme.error.copy(alpha = 0.7f),
                            modifier = Modifier.size(16.dp)
                        )
                    }
                }
            }
        }
    }
}
