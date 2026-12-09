package com.fajr.together

import android.content.Context
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.unit.LayoutDirection
import com.fajr.together.ui.home.HomeScreen
import com.fajr.together.ui.legal.LegalScreen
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
                        else -> {
                            HomeScreen(
                                onOpenLegal = { showLegalScreen = true }
                            )
                        }
                    }
                }
            }
        }
    }
}
