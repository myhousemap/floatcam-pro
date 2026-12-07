package com.floatcam.pro

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import com.floatcam.pro.ads.AdManager
import com.floatcam.pro.security.SecurityGuard
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.Surface
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import com.floatcam.pro.ui.screens.MainScreen
import com.floatcam.pro.ui.screens.OnboardingScreen
import com.floatcam.pro.ui.theme.FloatCamProTheme
import com.floatcam.pro.ui.theme.ObsidianBackground
import com.floatcam.pro.ui.viewmodels.MainViewModel

class MainActivity : ComponentActivity() {

    private val mainViewModel: MainViewModel by viewModels()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()

        // Anti-Tapjacking protection & RASP runtime security evaluation
        window.decorView.filterTouchesWhenObscured = true
        SecurityGuard.evaluateSecurity(this)

        // Preload AdMob Ads smoothly (blocked automatically on bot farms/tampered APKs)
        AdManager.preloadAllAds(this)

        setContent {
            FloatCamProTheme {
                Surface(
                    modifier = Modifier.fillMaxSize(),
                    color = ObsidianBackground
                ) {
                    val isOnboardingCompleted by mainViewModel.isOnboardingCompleted.collectAsState()
                    val permissionState by mainViewModel.permissionState.collectAsState()
                    val isRecordingActive by mainViewModel.isRecordingActive.collectAsState()
                    val proState by mainViewModel.proState.collectAsState()
                    var wasRecordingActive by remember { mutableStateOf(false) }

                    LaunchedEffect(proState.isProUser, isOnboardingCompleted, permissionState.allRequiredGranted) {
                        AdManager.isProUserCached = proState.isProUser
                        AdManager.isOnboardingReadyCached = (isOnboardingCompleted && permissionState.allRequiredGranted)
                    }

                    // Smart frequency-capped interstitial: triggers ONLY after a recording finishes
                    LaunchedEffect(isRecordingActive) {
                        if (wasRecordingActive && !isRecordingActive) {
                            AdManager.onRecordingCompleted(this@MainActivity, proState.isProUser)
                        }
                        wasRecordingActive = isRecordingActive
                    }

                    // If onboarding is done AND all required permissions are granted, show MainScreen.
                    // Otherwise show OnboardingScreen so user can grant permissions.
                    if (isOnboardingCompleted && permissionState.allRequiredGranted) {
                        MainScreen(mainViewModel = mainViewModel)
                    } else {
                        OnboardingScreen(
                            viewModel = mainViewModel,
                            permissionState = permissionState,
                            onComplete = {
                                // Handled via viewModel.completeOnboarding()
                            }
                        )
                    }
                }
            }
        }
    }

    override fun onResume() {
        super.onResume()
        mainViewModel.checkPermissions()
        AdManager.preloadRewardedAd(this)
    }
}
