package com.floatcam.pro

import android.app.Activity
import android.app.Application
import android.os.Bundle
import coil.ImageLoader
import coil.ImageLoaderFactory
import coil.decode.VideoFrameDecoder
import coil.disk.DiskCache
import coil.memory.MemoryCache
import com.floatcam.pro.ads.AdManager
import com.floatcam.pro.utils.NotificationHelper
import com.google.android.gms.ads.MobileAds
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch

class FloatCamApp : Application(), ImageLoaderFactory, Application.ActivityLifecycleCallbacks {

    private var activityReferences = 0
    private var isActivityChangingConfigurations = false

    override fun onCreate() {
        super.onCreate()
        NotificationHelper.createNotificationChannel(this)
        registerActivityLifecycleCallbacks(this)

        // Initialize Google Mobile Ads SDK asynchronously in background, then preload ads
        CoroutineScope(Dispatchers.IO).launch {
            MobileAds.initialize(this@FloatCamApp) {
                CoroutineScope(Dispatchers.Main).launch {
                    AdManager.preloadAllAds(this@FloatCamApp)
                }
            }
        }
    }

    override fun onActivityCreated(activity: Activity, savedInstanceState: Bundle?) {}

    override fun onActivityStarted(activity: Activity) {
        if (++activityReferences == 1 && !isActivityChangingConfigurations) {
            AdManager.isAppInForeground = true
            AdManager.showAppOpenAdOnResume(activity)
        }
    }

    override fun onActivityResumed(activity: Activity) {
        AdManager.isAppInForeground = true
    }

    override fun onActivityPaused(activity: Activity) {}

    override fun onActivityStopped(activity: Activity) {
        isActivityChangingConfigurations = activity.isChangingConfigurations
        if (--activityReferences <= 0) {
            activityReferences = 0
            if (!isActivityChangingConfigurations) {
                AdManager.isAppInForeground = false
            }
        }
    }

    override fun onActivitySaveInstanceState(activity: Activity, outState: Bundle) {}

    override fun onActivityDestroyed(activity: Activity) {}

    override fun newImageLoader(): ImageLoader {
        return ImageLoader.Builder(this)
            .components {
                add(VideoFrameDecoder.Factory())
            }
            .memoryCache {
                MemoryCache.Builder(this)
                    .maxSizePercent(0.25)
                    .build()
            }
            .diskCache {
                DiskCache.Builder()
                    .directory(cacheDir.resolve("image_cache"))
                    .maxSizeBytes(100L * 1024 * 1024)
                    .build()
            }
            .crossfade(true)
            .build()
    }
}
