package com.floatcam.pro.ui.components

import android.app.Activity
import android.view.LayoutInflater
import android.view.View
import android.widget.Toast
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.floatcam.pro.ads.AdManager
import com.floatcam.pro.data.model.ProPerk
import com.floatcam.pro.data.model.ProState
import com.floatcam.pro.databinding.LayoutNativeAdBinding
import com.floatcam.pro.security.SecurityGuard
import com.floatcam.pro.ui.theme.*
import com.google.android.gms.ads.AdListener
import com.google.android.gms.ads.AdLoader
import com.google.android.gms.ads.AdRequest
import com.google.android.gms.ads.AdSize
import com.google.android.gms.ads.AdView
import com.google.android.gms.ads.LoadAdError
import com.google.android.gms.ads.nativead.NativeAd
import com.google.android.gms.ads.nativead.NativeAdOptions

/**
 * Clean Adaptive AdMob Banner with Obsidian Theme container.
 * Automatically hidden if user has Pro membership.
 */
@Composable
fun AdMobBanner(
    isProUser: Boolean,
    modifier: Modifier = Modifier
) {
    if (isProUser) return

    Surface(
        modifier = modifier
            .fillMaxWidth()
            .padding(vertical = 8.dp),
        color = ObsidianSurface,
        shape = RoundedCornerShape(16.dp),
        border = androidx.compose.foundation.BorderStroke(1.dp, ObsidianBorder)
    ) {
        Column(
            modifier = Modifier.padding(8.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 8.dp, vertical = 2.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "SPONSORED",
                    fontSize = 9.sp,
                    fontWeight = FontWeight.Bold,
                    color = TextMuted,
                    letterSpacing = 1.sp
                )
                Text(
                    text = "AdMob",
                    fontSize = 9.sp,
                    color = TextMuted
                )
            }

            Spacer(modifier = Modifier.height(4.dp))

            AndroidView(
                factory = { ctx ->
                    val metrics = ctx.resources.displayMetrics
                    val adWidthDp = ((metrics.widthPixels / metrics.density) - 56f).toInt().coerceAtLeast(300)
                    val adaptiveSize = AdSize.getCurrentOrientationAnchoredAdaptiveBannerAdSize(ctx, adWidthDp)
                    AdView(ctx).apply {
                        setAdSize(adaptiveSize)
                        adUnitId = AdManager.BANNER_AD_UNIT_ID
                        loadAd(AdRequest.Builder().build())
                    }
                },
                modifier = Modifier
                    .fillMaxWidth()
                    .wrapContentHeight()
            )
        }
    }
}

/**
 * High-converting Obsidian-styled Native Ad Card for Studio Gallery feed.
 * Renders zero whitespace until loaded and hides permanently for Pro users.
 */
@Composable
fun NativeAdCard(
    isProUser: Boolean,
    modifier: Modifier = Modifier
) {
    if (isProUser) return

    val context = LocalContext.current
    var nativeAd by remember { mutableStateOf<NativeAd?>(null) }

    DisposableEffect(Unit) {
        val adLoader = AdLoader.Builder(context, AdManager.NATIVE_AD_UNIT_ID)
            .forNativeAd { ad ->
                nativeAd?.destroy()
                nativeAd = ad
            }
            .withAdListener(object : AdListener() {
                override fun onAdFailedToLoad(error: LoadAdError) {
                    // Fail silently with zero layout gap
                }
            })
            .withNativeAdOptions(NativeAdOptions.Builder().build())
            .build()

        adLoader.loadAd(AdRequest.Builder().build())

        onDispose {
            nativeAd?.destroy()
            nativeAd = null
        }
    }

    nativeAd?.let { currentAd ->
        AndroidView(
            factory = { ctx ->
                LayoutNativeAdBinding.inflate(LayoutInflater.from(ctx)).root
            },
            update = { adView ->
                val binding = LayoutNativeAdBinding.bind(adView)
                adView.headlineView = binding.adHeadline
                adView.bodyView = binding.adBody
                adView.callToActionView = binding.adCallToAction
                adView.iconView = binding.adAppIcon
                adView.mediaView = binding.adMedia
                adView.advertiserView = binding.adAdvertiser
                adView.storeView = binding.adStore

                binding.adHeadline.text = currentAd.headline
                binding.adBody.text = currentAd.body ?: ""
                binding.adBody.visibility = if (currentAd.body.isNullOrBlank()) View.GONE else View.VISIBLE

                binding.adAdvertiser.text = currentAd.advertiser ?: "Sponsored"
                binding.adStore.text = currentAd.store ?: ""

                val iconDrawable = currentAd.icon?.drawable
                if (iconDrawable != null) {
                    binding.adAppIcon.setImageDrawable(iconDrawable)
                    binding.adAppIcon.visibility = View.VISIBLE
                } else {
                    binding.adAppIcon.visibility = View.GONE
                }

                val mediaContent = currentAd.mediaContent
                if (mediaContent != null && (mediaContent.hasVideoContent() || currentAd.images.isNotEmpty())) {
                    binding.adMedia.mediaContent = mediaContent
                    binding.adMedia.visibility = View.VISIBLE
                } else {
                    binding.adMedia.visibility = View.GONE
                }

                val cta = currentAd.callToAction
                if (cta != null) {
                    binding.adCallToAction.text = cta
                    binding.adCallToAction.visibility = View.VISIBLE
                } else {
                    binding.adCallToAction.visibility = View.GONE
                }

                adView.setNativeAd(currentAd)
            },
            modifier = modifier
                .fillMaxWidth()
                .padding(vertical = 4.dp)
        )
    }
}

/**
 * Rewarded Ad Modal: Lets users watch an ad to unlock a Pro perk for 24 hours
 * or upgrade directly to Pro.
 */
@Composable
fun ProPerkUnlockDialog(
    perk: ProPerk,
    onDismiss: () -> Unit,
    onUnlockWithAd: (hoursUnlocked: Int) -> Unit,
    onUpgradeProClick: () -> Unit
) {
    val context = LocalContext.current
    val activity = context as? Activity

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Surface(
            modifier = Modifier
                .fillMaxWidth(0.92f)
                .clip(RoundedCornerShape(28.dp))
                .border(1.5.dp, Brush.linearGradient(listOf(ProGold, PrimaryBlue)), RoundedCornerShape(28.dp)),
            color = ObsidianSurface
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(24.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                // Header Icon
                Box(
                    modifier = Modifier
                        .size(64.dp)
                        .clip(CircleShape)
                        .background(ProGold.copy(alpha = 0.15f))
                        .border(1.dp, ProGold.copy(alpha = 0.5f), CircleShape),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Default.Stars,
                        contentDescription = null,
                        tint = ProGold,
                        modifier = Modifier.size(36.dp)
                    )
                }

                Spacer(modifier = Modifier.height(16.dp))

                // Badge
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = ProGold.copy(alpha = 0.2f),
                    border = androidx.compose.foundation.BorderStroke(1.dp, ProGold.copy(alpha = 0.4f))
                ) {
                    Text(
                        text = perk.badge,
                        color = ProGold,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                    )
                }

                Spacer(modifier = Modifier.height(12.dp))

                Text(
                    text = "Unlock ${perk.title}",
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.Bold,
                    color = TextPrimary,
                    textAlign = TextAlign.Center
                )

                Spacer(modifier = Modifier.height(8.dp))

                Text(
                    text = perk.subtitle,
                    style = MaterialTheme.typography.bodyMedium,
                    color = TextSecondary,
                    textAlign = TextAlign.Center,
                    lineHeight = 20.sp
                )

                Spacer(modifier = Modifier.height(24.dp))

                // Primary Button: Watch Sponsor Video (Unlock Free for 24h)
                Button(
                    onClick = {
                        if (!SecurityGuard.canTriggerAdAction("rewarded_${perk.name}")) return@Button
                        if (activity != null) {
                            AdManager.showRewardedAd(
                                activity = activity,
                                perk = perk,
                                onRewardEarned = { _, hours ->
                                    Toast.makeText(
                                        context,
                                        "🎉 ${perk.title} unlocked for $hours ${if (hours == 1) "Hour" else "Hours"}!",
                                        Toast.LENGTH_SHORT
                                    ).show()
                                    onUnlockWithAd(hours)
                                    onDismiss()
                                },
                                onAdDismissed = {}
                            )
                        } else {
                            onUnlockWithAd(24)
                            onDismiss()
                        }
                    },
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(52.dp),
                    shape = RoundedCornerShape(16.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = PrimaryBlue)
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.Center
                    ) {
                        Icon(
                            imageVector = Icons.Default.PlayCircle,
                            contentDescription = null,
                            tint = Color.White,
                            modifier = Modifier.size(20.dp)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = "Watch Ad to Unlock for 24h",
                            fontWeight = FontWeight.Bold,
                            fontSize = 14.sp
                        )
                    }
                }

                Spacer(modifier = Modifier.height(12.dp))

                // Secondary Button: Upgrade to Pro
                OutlinedButton(
                    onClick = {
                        onDismiss()
                        onUpgradeProClick()
                    },
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(48.dp),
                    shape = RoundedCornerShape(16.dp),
                    border = androidx.compose.foundation.BorderStroke(1.dp, ProGold.copy(alpha = 0.6f)),
                    colors = ButtonDefaults.outlinedButtonColors(contentColor = ProGold)
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.Center
                    ) {
                        Icon(
                            imageVector = Icons.Default.WorkspacePremium,
                            contentDescription = null,
                            tint = ProGold,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = "Get FloatCam Pro (All Unlocked)",
                            fontWeight = FontWeight.SemiBold,
                            fontSize = 13.sp
                        )
                    }
                }

                Spacer(modifier = Modifier.height(8.dp))

                TextButton(
                    onClick = onDismiss,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = "Not Now",
                        color = TextMuted,
                        fontSize = 13.sp
                    )
                }
            }
        }
    }
}

/**
 * Full Pro Membership Showcase Dialog.
 */
@Composable
fun ProUpgradeDialog(
    proState: ProState,
    onDismiss: () -> Unit,
    onToggleProSimulated: (Boolean) -> Unit
) {
    val context = LocalContext.current

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Surface(
            modifier = Modifier
                .fillMaxWidth(0.92f)
                .clip(RoundedCornerShape(28.dp))
                .border(1.5.dp, Brush.linearGradient(listOf(ProGold, CyberNeon)), RoundedCornerShape(28.dp)),
            color = ObsidianSurface
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(24.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                // Header with Crown
                Box(
                    modifier = Modifier
                        .size(56.dp)
                        .clip(CircleShape)
                        .background(ProGold.copy(alpha = 0.2f)),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Default.WorkspacePremium,
                        contentDescription = null,
                        tint = ProGold,
                        modifier = Modifier.size(32.dp)
                    )
                }

                Spacer(modifier = Modifier.height(12.dp))

                Text(
                    text = "FloatCam Pro Studio",
                    style = MaterialTheme.typography.headlineSmall,
                    fontWeight = FontWeight.Bold,
                    color = TextPrimary
                )

                Text(
                    text = "Unlock the ultimate floating recording workstation",
                    style = MaterialTheme.typography.bodySmall,
                    color = TextSecondary,
                    textAlign = TextAlign.Center
                )

                Spacer(modifier = Modifier.height(16.dp))

                // Feature Checklist
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(ObsidianBackground, RoundedCornerShape(16.dp))
                        .padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    ProFeatureRow("✨ 4K UHD & 60 FPS Ultra-Smooth Mode")
                    ProFeatureRow("📐 All Geometric Masks (9:16, 16:9, & Shapes)")
                    ProFeatureRow("🌈 Cyber Neon & Animated Glow Borders")
                    ProFeatureRow("⏱️ Unlimited Continuous Recording Duration")
                    ProFeatureRow("🚫 100% Ad-Free Studio Experience")
                }

                Spacer(modifier = Modifier.height(16.dp))

                // Pricing Tier Card
                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = ProGold.copy(alpha = 0.1f),
                    border = androidx.compose.foundation.BorderStroke(1.dp, ProGold.copy(alpha = 0.4f)),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(16.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column {
                            Text(
                                text = "Pro Yearly Access",
                                fontWeight = FontWeight.Bold,
                                color = TextPrimary,
                                fontSize = 15.sp
                            )
                            Text(
                                text = "Best Value • 7 Days Free Trial",
                                color = ProGold,
                                fontSize = 12.sp
                            )
                        }
                        Text(
                            text = "$14.99/yr",
                            fontWeight = FontWeight.ExtraBold,
                            color = TextPrimary,
                            fontSize = 18.sp
                        )
                    }
                }

                Spacer(modifier = Modifier.height(16.dp))

                // Simulation / Activate Button
                Button(
                    onClick = {
                        val newStatus = !proState.isProUser
                        onToggleProSimulated(newStatus)
                        Toast.makeText(
                            context,
                            if (newStatus) "👑 FloatCam Pro Activated!" else "Switched back to Free Tier",
                            Toast.LENGTH_SHORT
                        ).show()
                        onDismiss()
                    },
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(50.dp),
                    shape = RoundedCornerShape(16.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = if (proState.isProUser) ObsidianSurfaceVariant else ProGold)
                ) {
                    Text(
                        text = if (proState.isProUser) "Deactivate Pro Mode" else "Activate Pro Membership",
                        color = if (proState.isProUser) TextPrimary else Color.Black,
                        fontWeight = FontWeight.Bold,
                        fontSize = 15.sp
                    )
                }

                Spacer(modifier = Modifier.height(8.dp))

                TextButton(onClick = onDismiss) {
                    Text(text = "Close", color = TextSecondary)
                }
            }
        }
    }
}

@Composable
private fun ProFeatureRow(text: String) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Icon(
            imageVector = Icons.Default.CheckCircle,
            contentDescription = null,
            tint = SuccessGreen,
            modifier = Modifier.size(16.dp)
        )
        Spacer(modifier = Modifier.width(8.dp))
        Text(
            text = text,
            color = TextPrimary,
            fontSize = 12.sp,
            fontWeight = FontWeight.Medium
        )
    }
}
