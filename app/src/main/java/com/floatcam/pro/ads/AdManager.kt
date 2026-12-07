package com.floatcam.pro.ads

import android.app.Activity
import android.content.Context
import android.util.Log
import com.floatcam.pro.data.model.ProPerk
import com.floatcam.pro.security.SecurityGuard
import com.floatcam.pro.service.FloatingCameraService
import com.google.android.gms.ads.*
import com.google.android.gms.ads.appopen.AppOpenAd
import com.google.android.gms.ads.interstitial.InterstitialAd
import com.google.android.gms.ads.interstitial.InterstitialAdLoadCallback
import com.google.android.gms.ads.rewarded.RewardedAd
import com.google.android.gms.ads.rewarded.RewardedAdLoadCallback
import com.google.android.gms.ads.rewardedinterstitial.RewardedInterstitialAd
import com.google.android.gms.ads.rewardedinterstitial.RewardedInterstitialAdLoadCallback
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import java.util.Date

object AdManager {
    private const val TAG = "AdManager"

    // Live Production AdMob Ad Unit IDs
    const val BANNER_AD_UNIT_ID = "ca-app-pub-6892084524855806/6054939621"
    const val INTERSTITIAL_AD_UNIT_ID = "ca-app-pub-6892084524855806/1918198153"
    const val REWARDED_AD_UNIT_ID = "ca-app-pub-6892084524855806/3884392651"
    const val REWARDED_INTERSTITIAL_AD_UNIT_ID = "ca-app-pub-6892084524855806/7691775729"
    const val NATIVE_AD_UNIT_ID = "ca-app-pub-6892084524855806/3501249274"
    const val APP_OPEN_AD_UNIT_ID = "ca-app-pub-6892084524855806/8562004264"

    private var rewardedAd: RewardedAd? = null
    private var isRewardedLoading = false

    private var rewardedInterstitialAd: RewardedInterstitialAd? = null
    private var isRewardedInterstitialLoading = false

    private var interstitialAd: InterstitialAd? = null
    private var isInterstitialLoading = false

    private var appOpenAd: AppOpenAd? = null
    private var isAppOpenLoading = false
    private var appOpenLoadTime: Long = 0L

    // State guards to keep ads 100% policy-compliant and non-intrusive
    @Volatile
    var isShowingFullScreenAd: Boolean = false
        private set

    @Volatile
    var isProUserCached: Boolean = false

    @Volatile
    var isOnboardingReadyCached: Boolean = false

    @Volatile
    var isAppInForeground: Boolean = false

    // Frequency Capping for Interstitials
    private var recordingCountSinceLastAd = 0
    private var lastInterstitialShownTimestamp: Long = 0L
    private const val RECORDING_FREQUENCY_CAP = 3 // Max 1 per 3 completed recordings
    private const val MIN_INTERSTITIAL_COOLDOWN_MS = 5 * 60 * 1000L // 5 minutes cooldown

    // Frequency Capping for App Open Ads
    private var hasCompletedInitialColdStart = false
    private var lastAppOpenShownTimestamp: Long = 0L
    private const val MIN_APP_OPEN_COOLDOWN_MS = 10 * 60 * 1000L // 10 minutes cooldown

    private val _isRewardedReady = MutableStateFlow(false)
    val isRewardedReady = _isRewardedReady.asStateFlow()

    fun preloadAllAds(context: Context) {
        if (isProUserCached || !SecurityGuard.isSafeForAds(context)) return
        preloadAppOpenAd(context)
        preloadRewardedAd(context)
        preloadRewardedInterstitialAd(context)
        preloadInterstitialAd(context)
    }

    // MARK: - App Open Ad

    fun preloadAppOpenAd(context: Context) {
        if (isProUserCached || !SecurityGuard.isSafeForAds(context) || isAppOpenLoading || isAppOpenAdAvailable()) return
        isAppOpenLoading = true

        val request = AdRequest.Builder().build()
        AppOpenAd.load(
            context.applicationContext,
            APP_OPEN_AD_UNIT_ID,
            request,
            object : AppOpenAd.AppOpenAdLoadCallback() {
                override fun onAdLoaded(ad: AppOpenAd) {
                    Log.d(TAG, "App Open ad loaded")
                    appOpenAd = ad
                    appOpenLoadTime = Date().time
                    isAppOpenLoading = false
                }

                override fun onAdFailedToLoad(error: LoadAdError) {
                    Log.w(TAG, "App Open ad failed to load: ${error.message}")
                    appOpenAd = null
                    isAppOpenLoading = false
                }
            }
        )
    }

    private fun isAppOpenAdAvailable(): Boolean {
        if (appOpenAd == null) return false
        val numHours = 4L
        val dateDifference = Date().time - appOpenLoadTime
        val isFresh = dateDifference < (3600000L * numHours)
        if (!isFresh) {
            appOpenAd = null
            return false
        }
        return true
    }

    fun showAppOpenAdOnResume(activity: Activity) {
        // Never interrupt first cold launch (let user reach camera immediately)
        if (!hasCompletedInitialColdStart) {
            hasCompletedInitialColdStart = true
            preloadAllAds(activity)
            return
        }

        // Strict non-irritation & AdMob policy checks
        if (isProUserCached || !isOnboardingReadyCached || isShowingFullScreenAd || !SecurityGuard.isSafeForAds(activity)) return
        if (FloatingCameraService.isServiceRunning.value || FloatingCameraService.isRecordingActive.value) return

        val now = System.currentTimeMillis()
        if (now - lastAppOpenShownTimestamp < MIN_APP_OPEN_COOLDOWN_MS) return

        if (!isAppOpenAdAvailable()) {
            preloadAppOpenAd(activity)
            return
        }

        val ad = appOpenAd ?: return
        isShowingFullScreenAd = true
        ad.fullScreenContentCallback = object : FullScreenContentCallback() {
            override fun onAdDismissedFullScreenContent() {
                appOpenAd = null
                isShowingFullScreenAd = false
                lastAppOpenShownTimestamp = System.currentTimeMillis()
                preloadAppOpenAd(activity)
            }

            override fun onAdFailedToShowFullScreenContent(error: AdError) {
                appOpenAd = null
                isShowingFullScreenAd = false
                preloadAppOpenAd(activity)
            }

            override fun onAdShowedFullScreenContent() {
                Log.d(TAG, "App Open ad shown")
            }
        }
        ad.show(activity)
    }

    // MARK: - Rewarded & Rewarded Interstitial Waterfall

    fun preloadRewardedAd(context: Context) {
        if (rewardedAd != null || isRewardedLoading || !SecurityGuard.isSafeForAds(context)) return
        isRewardedLoading = true

        val adRequest = AdRequest.Builder().build()
        RewardedAd.load(
            context.applicationContext,
            REWARDED_AD_UNIT_ID,
            adRequest,
            object : RewardedAdLoadCallback() {
                override fun onAdLoaded(ad: RewardedAd) {
                    Log.d(TAG, "Rewarded ad loaded")
                    rewardedAd = ad
                    isRewardedLoading = false
                    _isRewardedReady.value = true
                }

                override fun onAdFailedToLoad(error: LoadAdError) {
                    Log.w(TAG, "Rewarded ad failed to load: ${error.message}")
                    rewardedAd = null
                    isRewardedLoading = false
                    _isRewardedReady.value = (rewardedInterstitialAd != null)
                }
            }
        )
    }

    fun preloadRewardedInterstitialAd(context: Context) {
        if (rewardedInterstitialAd != null || isRewardedInterstitialLoading || !SecurityGuard.isSafeForAds(context)) return
        isRewardedInterstitialLoading = true

        val adRequest = AdRequest.Builder().build()
        RewardedInterstitialAd.load(
            context.applicationContext,
            REWARDED_INTERSTITIAL_AD_UNIT_ID,
            adRequest,
            object : RewardedInterstitialAdLoadCallback() {
                override fun onAdLoaded(ad: RewardedInterstitialAd) {
                    Log.d(TAG, "Rewarded Interstitial ad loaded")
                    rewardedInterstitialAd = ad
                    isRewardedInterstitialLoading = false
                    _isRewardedReady.value = true
                }

                override fun onAdFailedToLoad(error: LoadAdError) {
                    Log.w(TAG, "Rewarded Interstitial ad failed to load: ${error.message}")
                    rewardedInterstitialAd = null
                    isRewardedInterstitialLoading = false
                    _isRewardedReady.value = (rewardedAd != null)
                }
            }
        )
    }

    /**
     * Shows Rewarded Ad first; automatically falls back to Rewarded Interstitial if Rewarded isn't filled,
     * maximizing fill rate and revenue. Returns unlocked hours (24h when watched, 1h preview fallback if offline).
     */
    fun showRewardedAd(
        activity: Activity,
        perk: ProPerk,
        onRewardEarned: (perk: ProPerk, hoursUnlocked: Int) -> Unit,
        onAdDismissed: () -> Unit = {}
    ) {
        if (!SecurityGuard.isSafeForAds(activity)) {
            onAdDismissed()
            return
        }
        val primaryAd = rewardedAd
        if (primaryAd != null) {
            isShowingFullScreenAd = true
            primaryAd.fullScreenContentCallback = object : FullScreenContentCallback() {
                override fun onAdDismissedFullScreenContent() {
                    rewardedAd = null
                    isShowingFullScreenAd = false
                    _isRewardedReady.value = (rewardedInterstitialAd != null)
                    preloadRewardedAd(activity)
                    onAdDismissed()
                }

                override fun onAdFailedToShowFullScreenContent(error: AdError) {
                    Log.w(TAG, "Rewarded ad failed to show: ${error.message}")
                    rewardedAd = null
                    isShowingFullScreenAd = false
                    preloadRewardedAd(activity)
                    onRewardEarned(perk, 1)
                    onAdDismissed()
                }
            }

            primaryAd.show(activity) { rewardItem ->
                Log.d(TAG, "User earned Rewarded reward: ${rewardItem.type} (${rewardItem.amount})")
                onRewardEarned(perk, 24)
            }
            return
        }

        // Waterfall fallback to Rewarded Interstitial Ad
        val fallbackAd = rewardedInterstitialAd
        if (fallbackAd != null) {
            isShowingFullScreenAd = true
            fallbackAd.fullScreenContentCallback = object : FullScreenContentCallback() {
                override fun onAdDismissedFullScreenContent() {
                    rewardedInterstitialAd = null
                    isShowingFullScreenAd = false
                    _isRewardedReady.value = (rewardedAd != null)
                    preloadRewardedInterstitialAd(activity)
                    onAdDismissed()
                }

                override fun onAdFailedToShowFullScreenContent(error: AdError) {
                    Log.w(TAG, "Rewarded Interstitial failed to show: ${error.message}")
                    rewardedInterstitialAd = null
                    isShowingFullScreenAd = false
                    preloadRewardedInterstitialAd(activity)
                    onRewardEarned(perk, 1)
                    onAdDismissed()
                }
            }

            fallbackAd.show(activity) { rewardItem ->
                Log.d(TAG, "User earned RewardedInterstitial reward: ${rewardItem.type} (${rewardItem.amount})")
                onRewardEarned(perk, 24)
            }
            return
        }

        // Neither ad is cached yet (e.g. offline or fresh ad unit warm-up): trigger preload + grant 1h preview
        Log.d(TAG, "No rewarded ad cached yet; preloading both and granting 1h preview")
        preloadRewardedAd(activity)
        preloadRewardedInterstitialAd(activity)
        onRewardEarned(perk, 1)
        onAdDismissed()
    }

    // MARK: - Post-Recording Interstitial Ad

    fun preloadInterstitialAd(context: Context) {
        if (isProUserCached || !SecurityGuard.isSafeForAds(context) || interstitialAd != null || isInterstitialLoading) return
        isInterstitialLoading = true

        val adRequest = AdRequest.Builder().build()
        InterstitialAd.load(
            context.applicationContext,
            INTERSTITIAL_AD_UNIT_ID,
            adRequest,
            object : InterstitialAdLoadCallback() {
                override fun onAdLoaded(ad: InterstitialAd) {
                    Log.d(TAG, "Interstitial ad loaded")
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
        if (isProUser || isProUserCached || isShowingFullScreenAd || !isAppInForeground || !SecurityGuard.isSafeForAds(activity)) return
        recordingCountSinceLastAd++

        val now = System.currentTimeMillis()
        val timeSinceLast = now - lastInterstitialShownTimestamp

        if (recordingCountSinceLastAd >= RECORDING_FREQUENCY_CAP && timeSinceLast >= MIN_INTERSTITIAL_COOLDOWN_MS) {
            val ad = interstitialAd
            if (ad != null) {
                isShowingFullScreenAd = true
                ad.fullScreenContentCallback = object : FullScreenContentCallback() {
                    override fun onAdDismissedFullScreenContent() {
                        interstitialAd = null
                        isShowingFullScreenAd = false
                        lastInterstitialShownTimestamp = System.currentTimeMillis()
                        recordingCountSinceLastAd = 0
                        preloadInterstitialAd(activity)
                    }

                    override fun onAdFailedToShowFullScreenContent(error: AdError) {
                        interstitialAd = null
                        isShowingFullScreenAd = false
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
