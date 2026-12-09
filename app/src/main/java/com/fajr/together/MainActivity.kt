package com.fajr.together

import android.content.Context
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.unit.LayoutDirection
import androidx.lifecycle.viewmodel.compose.viewModel
import com.fajr.together.ui.diagnostics.DiagnosticsDialog
import com.fajr.together.ui.home.HomeScreen
import com.fajr.together.ui.home.HomeViewModel
import com.fajr.together.ui.legal.LegalScreen
import com.fajr.together.ui.onboarding.ProfileAndGroupScreen
import com.fajr.together.ui.race.GroupRaceScreen
import com.fajr.together.ui.settings.AlarmSettingsDialog
import com.fajr.together.ui.theme.FajrTogetherTheme

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent {
            CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Rtl) {
                FajrTogetherTheme {
                    val context = LocalContext.current
                    val prefs = remember {
                        context.getSharedPreferences("fajr_prefs", Context.MODE_PRIVATE)
                    }
                    var hasAcceptedLegal by remember {
                        mutableStateOf(prefs.getBoolean("legal_accepted", false))
                    }
                    var showLegalScreen by remember { mutableStateOf(false) }
                    var showRaceScreen by remember { mutableStateOf(false) }
                    var showAlarmSettings by remember { mutableStateOf(false) }
                    var isEditingProfile by remember { mutableStateOf(false) }

                    val homeViewModel: HomeViewModel = viewModel()
                    val homeState by homeViewModel.uiState.collectAsState()

                    if (homeState.showDiagnostics) {
                        DiagnosticsDialog(
                            report = homeState.diagnosticReport,
                            isRunning = homeState.isRunningDiagnostics,
                            onRunDiagnostics = { homeViewModel.openAndRunDiagnostics() },
                            onDismiss = { homeViewModel.dismissDiagnostics() }
                        )
                    }

                    if (showAlarmSettings) {
                        AlarmSettingsDialog(
                            onDismiss = { showAlarmSettings = false }
                        )
                    }

                    when {
                        !hasAcceptedLegal -> {
                            LegalScreen(
                                onBack = {},
                                isFirstLaunchConsent = true,
                                onAcceptConsent = {
                                    prefs.edit().putBoolean("legal_accepted", true).apply()
                                    hasAcceptedLegal = true
                                }
                            )
                        }
                        showLegalScreen -> {
                            LegalScreen(
                                onBack = { showLegalScreen = false },
                                isFirstLaunchConsent = false
                            )
                        }
                        showRaceScreen -> {
                            GroupRaceScreen(
                                groups = homeState.publicGroups,
                                currentGroupCode = homeState.groupCode,
                                userZone = homeState.userProfile.zone,
                                onBack = { showRaceScreen = false }
                            )
                        }
                        !homeState.isSetupComplete -> {
                            ProfileAndGroupScreen(
                                existingProfile = homeState.userProfile,
                                publicGroups = homeState.publicGroups,
                                pendingGroupCode = homeState.pendingRequestGroupCode,
                                pendingGroupName = homeState.pendingRequestGroupName,
                                isEditingProfileOnly = false,
                                onOpenDiagnostics = { homeViewModel.openAndRunDiagnostics() },
                                onOpenAlarmSettings = { showAlarmSettings = true },
                                onCreateGroup = { profile, groupName, isPublic, requiresApproval ->
                                    homeViewModel.createGroupInstant(profile, groupName, isPublic, requiresApproval)
                                },
                                onJoinByCode = { profile, code ->
                                    homeViewModel.joinGroupByCodeInstant(profile, code)
                                },
                                onRequestJoinPublicGroup = { profile, group ->
                                    homeViewModel.requestJoinPublicGroup(profile, group)
                                },
                                onCancelPendingRequest = {
                                    homeViewModel.cancelPendingRequest()
                                }
                            )
                        }
                        isEditingProfile -> {
                            ProfileAndGroupScreen(
                                existingProfile = homeState.userProfile,
                                isEditingProfileOnly = true,
                                onOpenDiagnostics = { homeViewModel.openAndRunDiagnostics() },
                                onOpenAlarmSettings = { showAlarmSettings = true },
                                onUpdateProfileOnly = { profile ->
                                    homeViewModel.updateProfileOnly(profile)
                                    isEditingProfile = false
                                },
                                onCancelEdit = { isEditingProfile = false }
                            )
                        }
                        else -> {
                            HomeScreen(
                                viewModel = homeViewModel,
                                onOpenLegal = { showLegalScreen = true },
                                onEditProfile = { isEditingProfile = true },
                                onOpenRace = { showRaceScreen = true },
                                onOpenDiagnostics = { homeViewModel.openAndRunDiagnostics() },
                                onOpenAlarmSettings = { showAlarmSettings = true }
                            )
                        }
                    }
                }
            }
        }
    }
}
