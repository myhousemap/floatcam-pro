package com.floatcam.pro.ads

import android.app.Activity
import android.content.Context
import android.util.Log
import com.floatcam.pro.data.model.ProPerk
import com.google.android.gms.ads.*
import com.google.android.gms.ads.interstitial.InterstitialAd
import com.google.android.gms.ads.interstitial.InterstitialAdLoadCallback
import com.google.android.gms.ads.rewarded.RewardedAd
import com.google.android.gms.ads.rewarded.RewardedAdLoadCallback
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow

object AdManager {
    private const val TAG = "AdManager"

    // Official Google AdMob Test Ad Unit IDs (Guaranteed safe for testing)
    const val TEST_BANNER_ID = "ca-app-pub-3940256099942544/6300978111"
    const val TEST_INTERSTITIAL_ID = "ca-app-pub-3940256099942544/1033173712"
    const val TEST_REWARDED_ID = "ca-app-pub-3940256099942544/5224354917"

    private var rewardedAd: RewardedAd? = null
    private var isRewardedLoading = false

    private var interstitialAd: InterstitialAd? = null
    private var isInterstitialLoading = false

    // Smart Frequency Capping for Interstitials
    private var recordingCountSinceLastAd = 0
    private var lastInterstitialShownTimestamp: Long = 0L
    private const val RECORDING_FREQUENCY_CAP = 3 // Max 1 per 3 completed recordings
    private const val MIN_COOLDOWN_MS = 5 * 60 * 1000L // 5 minutes minimum cooldown

    private val _isRewardedReady = MutableStateFlow(false)
    val isRewardedReady = _isRewardedReady.asStateFlow()

    fun preloadRewardedAd(context: Context) {
        if (rewardedAd != null || isRewardedLoading) return
        isRewardedLoading = true

        val adRequest = AdRequest.Builder().build()
        RewardedAd.load(
            context.applicationContext,
            TEST_REWARDED_ID,
            adRequest,
            object : RewardedAdLoadCallback() {
                override fun onAdLoaded(ad: RewardedAd) {
                    Log.d(TAG, "Rewarded ad successfully loaded")
                    rewardedAd = ad
                    isRewardedLoading = false
                    _isRewardedReady.value = true
                }

                override fun onAdFailedToLoad(error: LoadAdError) {
                    Log.w(TAG, "Rewarded ad failed to load: ${error.message}")
                    rewardedAd = null
                    isRewardedLoading = false
                    _isRewardedReady.value = false
                }
            }
        )
    }

    fun showRewardedAd(
        activity: Activity,
        perk: ProPerk,
        onRewardEarned: (ProPerk) -> Unit,
        onAdDismissed: () -> Unit = {}
    ) {
        val currentAd = rewardedAd
        if (currentAd != null) {
            currentAd.fullScreenContentCallback = object : FullScreenContentCallback() {
                override fun onAdDismissedFullScreenContent() {
                    Log.d(TAG, "Rewarded ad dismissed")
                    rewardedAd = null
                    _isRewardedReady.value = false
                    preloadRewardedAd(activity)
                    onAdDismissed()
                }

                override fun onAdFailedToShowFullScreenContent(error: AdError) {
                    Log.w(TAG, "Rewarded ad failed to show: ${error.message}")
                    rewardedAd = null
                    _isRewardedReady.value = false
                    preloadRewardedAd(activity)
                    // Graceful fallback: grant reward if display fails
                    onRewardEarned(perk)
                    onAdDismissed()
                }
            }

            currentAd.show(activity) { rewardItem ->
                Log.d(TAG, "User earned reward: ${rewardItem.type} (${rewardItem.amount})")
                onRewardEarned(perk)
            }
        } else {
            Log.d(TAG, "Rewarded ad not loaded yet, triggering preload and immediate unlock fallback")
            preloadRewardedAd(activity)
            // If ad is offline or loading, unlock for positive user experience
            onRewardEarned(perk)
            onAdDismissed()
        }
    }

    fun preloadInterstitialAd(context: Context) {
        if (interstitialAd != null || isInterstitialLoading) return
        isInterstitialLoading = true

        val adRequest = AdRequest.Builder().build()
        InterstitialAd.load(
            context.applicationContext,
            TEST_INTERSTITIAL_ID,
            adRequest,
            object : InterstitialAdLoadCallback() {
                override fun onAdLoaded(ad: InterstitialAd) {
                    Log.d(TAG, "Interstitial ad successfully loaded")
                    interstitialAd = ad
                    isInterstitialLoading = false
                }

                override fun onAdFailedToLoad(error: LoadAdError) {
                    Log.w(TAG, "Interstitial ad failed to load: ${error.message}")
                    interstitialAd = null
                    isInterstitialLoading = false
                }
            }
        )
    }

    fun onRecordingCompleted(activity: Activity, isProUser: Boolean) {
        if (isProUser) return
        recordingCountSinceLastAd++

        val now = System.currentTimeMillis()
        val timeSinceLast = now - lastInterstitialShownTimestamp

        if (recordingCountSinceLastAd >= RECORDING_FREQUENCY_CAP && timeSinceLast >= MIN_COOLDOWN_MS) {
            val ad = interstitialAd
            if (ad != null) {
                ad.fullScreenContentCallback = object : FullScreenContentCallback() {
                    override fun onAdDismissedFullScreenContent() {
                        interstitialAd = null
                        lastInterstitialShownTimestamp = System.currentTimeMillis()
                        recordingCountSinceLastAd = 0
                        preloadInterstitialAd(activity)
                    }

                    override fun onAdFailedToShowFullScreenContent(error: AdError) {
                        interstitialAd = null
                        preloadInterstitialAd(activity)
                    }
                }
                ad.show(activity)
            } else {
                preloadInterstitialAd(activity)
            }
        }
    }
}
