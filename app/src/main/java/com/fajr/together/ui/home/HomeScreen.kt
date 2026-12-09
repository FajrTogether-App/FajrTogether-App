package com.fajr.together.ui.home

import android.Manifest
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Gavel
import androidx.compose.material.icons.filled.LocationOn
import androidx.compose.material.icons.filled.MyLocation
import androidx.compose.material.icons.filled.NotificationsActive
import androidx.compose.material.icons.filled.Refresh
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
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.viewmodel.compose.viewModel
import com.fajr.together.util.LocationHelper

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun HomeScreen(
    onOpenLegal: () -> Unit,
    viewModel: HomeViewModel = viewModel()
) {
    val state by viewModel.uiState.collectAsState()
    val context = LocalContext.current
    var showZoneDialog by remember { mutableStateOf(false) }

    val locationPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (granted) {
            val detected = LocationHelper.detectZoneName(context)
            viewModel.updateUserZone(detected)
        }
    }

    if (showZoneDialog) {
        ZoneSettingsDialog(
            currentZone = state.currentUserZone,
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
                    Column {
                        Text(
                            text = state.groupName,
                            style = MaterialTheme.typography.titleLarge,
                            fontWeight = FontWeight.Bold
                        )
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text(
                                text = "رمز: ${state.groupCode}",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.primary
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Surface(
                                onClick = { showZoneDialog = true },
                                shape = RoundedCornerShape(8.dp),
                                color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.5f)
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.LocationOn,
                                        contentDescription = "تحديد المنطقة",
                                        tint = MaterialTheme.colorScheme.primary,
                                        modifier = Modifier.size(14.dp)
                                    )
                                    Spacer(modifier = Modifier.width(4.dp))
                                    Text(
                                        text = state.currentUserZone,
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onBackground
                                    )
                                }
                            }
                        }
                    }
                },
                actions = {
                    IconButton(onClick = { showZoneDialog = true }) {
                        Icon(
                            imageVector = Icons.Default.MyLocation,
                            contentDescription = "إعدادات الموقع والمناطق"
                        )
                    }
                    IconButton(onClick = { viewModel.resetDemo() }) {
                        Icon(
                            imageVector = Icons.Default.Refresh,
                            contentDescription = "إعادة التجربة"
                        )
                    }
                    IconButton(onClick = onOpenLegal) {
                        Icon(
                            imageVector = Icons.Default.Gavel,
                            contentDescription = "الأسس القانونية والخصوصية"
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
            Spacer(modifier = Modifier.height(10.dp))

            // شريط المناطق يظهر تلقائياً عند زيادة عدد الأعضاء عن الحد
            if (state.isAutoSplitActive) {
                ZoneFilterBar(
                    zones = state.availableZones,
                    selectedZone = state.selectedZoneFilter,
                    members = state.members,
                    onSelectZone = { viewModel.selectZoneFilter(it) }
                )
                Spacer(modifier = Modifier.height(12.dp))
            }

            val targetLabel = if (state.isAutoSplitActive && state.selectedZoneFilter != "الكل") {
                "أيقظ ${state.selectedZoneFilter}"
            } else {
                "أيقظ المجموعة"
            }

            WakeUpActionButton(
                isAwake = state.isCurrentUserAwake,
                actionLabel = targetLabel,
                onClick = { viewModel.wakeUpAndAlertGroup() }
            )

            Spacer(modifier = Modifier.height(10.dp))

            Text(
                text = when {
                    state.isAlertSent && state.isAutoSplitActive && state.selectedZoneFilter != "الكل" ->
                        "تم إرسال الرنين لأعضاء منطقة (${state.selectedZoneFilter})"
                    state.isAlertSent ->
                        "تم إرسال الرنين لإيقاظ النائمين في مجموعتك"
                    state.isAutoSplitActive ->
                        "المجموعة مقسمة تلقائياً إلى ${state.availableZones.size - 1} مناطق لزيادة العدد (${state.members.size} أعضاء)"
                    else ->
                        "اضغط الزر فور استيقاظك لإرسال تنبيه لبقية المجموعة"
                },
                style = MaterialTheme.typography.bodySmall,
                textAlign = TextAlign.Center,
                color = MaterialTheme.colorScheme.onBackground.copy(alpha = 0.8f)
            )

            Spacer(modifier = Modifier.height(16.dp))

            val displayedMembers = state.visibleMembers
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                val listTitle = if (state.isAutoSplitActive && state.selectedZoneFilter != "الكل") {
                    "أعضاء ${state.selectedZoneFilter} (${displayedMembers.size})"
                } else {
                    "كل الأعضاء (${displayedMembers.size})"
                }
                Text(
                    text = listTitle,
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.SemiBold
                )
                val awakeCount = displayedMembers.count { it.status == WakeStatus.AWAKE }
                Text(
                    text = "مستيقظون: $awakeCount/${displayedMembers.size}",
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.primary
                )
            }

            Spacer(modifier = Modifier.height(10.dp))

            LazyColumn(
                verticalArrangement = Arrangement.spacedBy(10.dp),
                modifier = Modifier.weight(1f)
            ) {
                items(displayedMembers, key = { it.id }) { member ->
                    MemberCard(member = member)
                }
            }

            TextButton(onClick = onOpenLegal) {
                Text(
                    text = "سياسة الخصوصية وشروط الاستخدام",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.primary
                )
            }
        }
    }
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
    actionLabel: String,
    onClick: () -> Unit
) {
    val buttonColor = if (isAwake) {
        MaterialTheme.colorScheme.primary
    } else {
        MaterialTheme.colorScheme.secondary
    }

    Surface(
        onClick = onClick,
        enabled = !isAwake,
        shape = CircleShape,
        color = buttonColor,
        modifier = Modifier.size(168.dp),
        shadowElevation = 8.dp
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(16.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center
        ) {
            Icon(
                imageVector = if (isAwake) Icons.Default.CheckCircle else Icons.Default.NotificationsActive,
                contentDescription = null,
                modifier = Modifier.size(40.dp),
                tint = Color(0xFF0F171A)
            )
            Spacer(modifier = Modifier.height(8.dp))
            Text(
                text = if (isAwake) "تقبل الله طاعتك" else "أنا مستيقظ\n$actionLabel",
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold,
                textAlign = TextAlign.Center,
                color = Color(0xFF0F171A),
                lineHeight = 22.sp
            )
        }
    }
}

@Composable
private fun MemberCard(member: GroupMember) {
    val (statusText, statusColor, icon) = when (member.status) {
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
                .padding(horizontal = 16.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(
                    modifier = Modifier
                        .size(40.dp)
                        .clip(CircleShape)
                        .background(statusColor.copy(alpha = 0.15f)),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = member.name.take(1),
                        fontWeight = FontWeight.Bold,
                        color = statusColor
                    )
                }
                Spacer(modifier = Modifier.width(12.dp))
                Column {
                    Text(
                        text = member.name,
                        style = MaterialTheme.typography.bodyLarge,
                        fontWeight = FontWeight.Medium
                    )
                    Text(
                        text = member.zone,
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.primary.copy(alpha = 0.85f)
                    )
                }
            }

            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    text = statusText,
                    style = MaterialTheme.typography.bodySmall,
                    color = statusColor,
                    fontWeight = FontWeight.SemiBold
                )
                Spacer(modifier = Modifier.width(6.dp))
                Icon(
                    imageVector = icon,
                    contentDescription = statusText,
                    tint = statusColor,
                    modifier = Modifier.size(20.dp)
                )
            }
        }
    }
}
