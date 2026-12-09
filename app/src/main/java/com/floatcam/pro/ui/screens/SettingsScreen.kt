package com.floatcam.pro.ui.screens

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.widget.Toast
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Business
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Email
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.PrivacyTip
import androidx.compose.material.icons.filled.Security
import androidx.compose.material.icons.filled.WorkspacePremium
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
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.floatcam.pro.BuildConfig
import com.floatcam.pro.data.model.*
import com.floatcam.pro.ui.components.AdMobBanner
import com.floatcam.pro.ui.components.ProPerkUnlockDialog
import com.floatcam.pro.ui.components.ProUpgradeDialog
import com.floatcam.pro.ui.theme.*
import com.floatcam.pro.ui.viewmodels.SettingsViewModel

private const val DEVELOPER_NAME = "MHM Designs India"
private const val DEVELOPER_EMAIL = "mhmdesignsindia@gmail.com"

@Composable
fun SettingsScreen(viewModel: SettingsViewModel) {
    val context = LocalContext.current
    val settings by viewModel.settings.collectAsState()
    val proState by viewModel.proState.collectAsState()

    var selectedPerkForUnlock by remember { mutableStateOf<ProPerk?>(null) }
    var pendingBorderColor by remember { mutableStateOf<Long?>(null) }
    var showProDialog by remember { mutableStateOf(false) }
    var showAboutUsDialog by remember { mutableStateOf(false) }
    var showPrivacyDialog by remember { mutableStateOf(false) }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(ObsidianBackground)
            .statusBarsPadding()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 20.dp, vertical = 16.dp)
    ) {
        Text(
            text = "Studio Settings",
            style = MaterialTheme.typography.headlineMedium,
            color = TextPrimary
        )
        Text(
            text = "Customize overlay behavior, video encoding & styling",
            style = MaterialTheme.typography.bodyMedium,
            color = TextSecondary
        )

        Spacer(modifier = Modifier.height(20.dp))

        // FloatCam Pro Membership Card
        Surface(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(20.dp))
                .clickable { showProDialog = true }
                .border(
                    1.dp,
                    if (proState.isProUser) ProGold else ProGold.copy(alpha = 0.4f),
                    RoundedCornerShape(20.dp)
                ),
            color = if (proState.isProUser) ProGold.copy(alpha = 0.12f) else ObsidianSurface
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(16.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Box(
                        modifier = Modifier
                            .size(44.dp)
                            .clip(CircleShape)
                            .background(ProGold.copy(alpha = 0.2f)),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Default.WorkspacePremium,
                            contentDescription = null,
                            tint = ProGold,
                            modifier = Modifier.size(24.dp)
                        )
                    }
                    Spacer(modifier = Modifier.width(14.dp))
                    Column {
                        Text(
                            text = if (proState.isProUser) "FloatCam Pro Active" else "FloatCam Pro Membership",
                            fontWeight = FontWeight.Bold,
                            color = TextPrimary,
                            fontSize = 15.sp
                        )
                        Text(
                            text = if (proState.isProUser) "All 4K & Pro Perks Unlocked • 0 Ads" else "Tap to view Pro perks & unlock features",
                            color = if (proState.isProUser) ProGold else TextSecondary,
                            fontSize = 12.sp
                        )
                    }
                }

                Surface(
                    shape = RoundedCornerShape(10.dp),
                    color = if (proState.isProUser) ProGold else PrimaryBlue.copy(alpha = 0.2f)
                ) {
                    Text(
                        text = if (proState.isProUser) "ACTIVE" else "UPGRADE",
                        fontSize = 10.sp,
                        fontWeight = FontWeight.ExtraBold,
                        color = if (proState.isProUser) Color.Black else PrimaryBlue,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                    )
                }
            }
        }

        Spacer(modifier = Modifier.height(20.dp))

        // 1. Camera & Recording Section
        SettingsSectionHeader(title = "CAMERA & CAPTURE")

        SettingsCard {
            // Resolution
            Column(modifier = Modifier.padding(16.dp)) {
                Text(
                    text = "Default Video Quality",
                    style = MaterialTheme.typography.titleMedium,
                    color = TextPrimary
                )
                Text(
                    text = "Safe fallback to 1080p if device sensor doesn't support 4K",
                    style = MaterialTheme.typography.bodyMedium,
                    color = TextSecondary,
                    fontSize = 12.sp
                )
                Spacer(modifier = Modifier.height(12.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    listOf(VideoResolution.HD_720P, VideoResolution.FHD_1080P, VideoResolution.UHD_4K).forEach { res ->
                        val is4k = (res == VideoResolution.UHD_4K)
                        val isUnlocked = proState.isPerkUnlocked(ProPerk.RESOLUTION_4K)
                        val labelText = if (is4k && !isUnlocked) "${res.label} 👑" else res.label

                        FilterChip(
                            selected = settings.resolution == res,
                            onClick = {
                                if (!is4k || isUnlocked) {
                                    viewModel.updateResolution(res)
                                } else {
                                    selectedPerkForUnlock = ProPerk.RESOLUTION_4K
                                }
                            },
                            label = { Text(labelText) },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = PrimaryBlue.copy(alpha = 0.2f),
                                selectedLabelColor = PrimaryBlue
                            ),
                            border = FilterChipDefaults.filterChipBorder(
                                enabled = true,
                                selected = settings.resolution == res,
                                borderColor = ObsidianBorder,
                                selectedBorderColor = PrimaryBlue
                            )
                        )
                    }
                }
            }

            HorizontalDivider(color = ObsidianBorder)

            // Frame Rate
            Column(modifier = Modifier.padding(16.dp)) {
                Text(
                    text = "Frame Rate Target",
                    style = MaterialTheme.typography.titleMedium,
                    color = TextPrimary
                )
                Spacer(modifier = Modifier.height(10.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    listOf(FrameRate.FPS_30, FrameRate.FPS_60).forEach { fps ->
                        val is60Fps = (fps == FrameRate.FPS_60)
                        val isUnlocked = proState.isPerkUnlocked(ProPerk.FPS_60)
                        val labelText = if (is60Fps && !isUnlocked) "${fps.label} 👑" else fps.label

                        FilterChip(
                            selected = settings.fps == fps,
                            onClick = {
                                if (!is60Fps || isUnlocked) {
                                    viewModel.updateFps(fps)
                                } else {
                                    selectedPerkForUnlock = ProPerk.FPS_60
                                }
                            },
                            label = { Text(labelText) },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = PrimaryBlue.copy(alpha = 0.2f),
                                selectedLabelColor = PrimaryBlue
                            ),
                            border = FilterChipDefaults.filterChipBorder(
                                enabled = true,
                                selected = settings.fps == fps,
                                borderColor = ObsidianBorder,
                                selectedBorderColor = PrimaryBlue
                            )
                        )
                    }
                }
            }

            HorizontalDivider(color = ObsidianBorder)

            // Audio Source
            SettingsSwitchRow(
                title = "Capture Microphone Audio",
                description = "Record system voice alongside video feeds",
                checked = settings.audioEnabled,
                onCheckedChange = { viewModel.updateAudioEnabled(it) }
            )

            HorizontalDivider(color = ObsidianBorder)

            // Mirror Front Camera
            SettingsSwitchRow(
                title = "Mirror Front Camera",
                description = "Horizontally flip preview for natural facecam view",
                checked = settings.mirrorFrontCamera,
                onCheckedChange = { viewModel.updateMirrorFront(it) }
            )
        }

        Spacer(modifier = Modifier.height(24.dp))

        // 2. Overlay Style & Appearance
        SettingsSectionHeader(title = "OVERLAY & STYLING")

        SettingsCard {
            // Glowing Border Color
            Column(modifier = Modifier.padding(16.dp)) {
                Text(
                    text = "Glowing Border Color",
                    style = MaterialTheme.typography.titleMedium,
                    color = TextPrimary
                )
                Text(
                    text = "Highlights overlay boundary against bright backgrounds",
                    style = MaterialTheme.typography.bodyMedium,
                    color = TextSecondary,
                    fontSize = 12.sp
                )
                Spacer(modifier = Modifier.height(12.dp))

                val colorPalette = listOf(
                    0xFF4F8CFF to "Electric Blue",
                    0xFF00F5D4 to "Cyber Neon",
                    0xFFFFB703 to "Amber Gold",
                    0xFFFF4D5A to "Studio Coral",
                    0xFFA855F7 to "Neon Violet",
                    0xFFE2E8F0 to "Stealth Silver"
                )

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    val isThemeUnlocked = proState.isPerkUnlocked(ProPerk.PRO_THEMES)
                    colorPalette.forEach { (colorVal, _) ->
                        val isProColor = (colorVal != 0xFF4F8CFF && colorVal != 0xFFE2E8F0)
                        val isLocked = isProColor && !isThemeUnlocked
                        val isSelected = settings.borderColor == colorVal
                        Box(
                            modifier = Modifier
                                .size(38.dp)
                                .clip(CircleShape)
                                .background(Color(colorVal))
                                .border(
                                    width = if (isSelected) 3.dp else 1.dp,
                                    color = if (isSelected) Color.White else Color.Transparent,
                                    shape = CircleShape
                                )
                                .clickable {
                                    if (!isLocked) {
                                        viewModel.updateBorderColor(colorVal)
                                    } else {
                                        pendingBorderColor = colorVal
                                        selectedPerkForUnlock = ProPerk.PRO_THEMES
                                    }
                                },
                            contentAlignment = Alignment.Center
                        ) {
                            if (isSelected) {
                                Icon(
                                    imageVector = Icons.Default.Check,
                                    contentDescription = null,
                                    tint = Color.Black,
                                    modifier = Modifier.size(18.dp)
                                )
                            } else if (isLocked) {
                                Icon(
                                    imageVector = Icons.Default.Lock,
                                    contentDescription = "Pro Theme",
                                    tint = Color.Black.copy(alpha = 0.7f),
                                    modifier = Modifier.size(14.dp)
                                )
                            }
                        }
                    }
                }
            }

            HorizontalDivider(color = ObsidianBorder)

            // Border Width
            Column(modifier = Modifier.padding(16.dp)) {
                Text(
                    text = "Border Width: ${settings.borderWidthDp}dp",
                    style = MaterialTheme.typography.titleMedium,
                    color = TextPrimary
                )
                Spacer(modifier = Modifier.height(6.dp))
                Slider(
                    value = settings.borderWidthDp.toFloat(),
                    onValueChange = { viewModel.updateBorderWidth(it.toInt()) },
                    valueRange = 1f..5f,
                    steps = 3,
                    colors = SliderDefaults.colors(
                        thumbColor = PrimaryBlue,
                        activeTrackColor = PrimaryBlue
                    )
                )
            }

            HorizontalDivider(color = ObsidianBorder)

            // Auto-hide HUD Timeout
            Column(modifier = Modifier.padding(16.dp)) {
                Text(
                    text = "Auto-Hide Controls Timeout",
                    style = MaterialTheme.typography.titleMedium,
                    color = TextPrimary
                )
                Spacer(modifier = Modifier.height(10.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    listOf(2, 3, 5, 8).forEach { secs ->
                        FilterChip(
                            selected = settings.autoHideHudTimeoutSec == secs,
                            onClick = { viewModel.updateAutoHideHudTimeout(secs) },
                            label = { Text("${secs}s") },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = PrimaryBlue.copy(alpha = 0.2f),
                                selectedLabelColor = PrimaryBlue
                            ),
                            border = FilterChipDefaults.filterChipBorder(
                                enabled = true,
                                selected = settings.autoHideHudTimeoutSec == secs,
                                borderColor = ObsidianBorder,
                                selectedBorderColor = PrimaryBlue
                            )
                        )
                    }
                }
            }

            HorizontalDivider(color = ObsidianBorder)

            // Keep Screen On
            SettingsSwitchRow(
                title = "Keep Screen On While Recording",
                description = "Prevents device display from sleeping during active captures",
                checked = settings.keepScreenOn,
                onCheckedChange = { viewModel.updateKeepScreenOn(it) }
            )
        }

        Spacer(modifier = Modifier.height(24.dp))

        // 3. About Us & Developer Section
        SettingsSectionHeader(title = "ABOUT US & SUPPORT")

        SettingsCard {
            Column(modifier = Modifier.padding(16.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Box(
                        modifier = Modifier
                            .size(46.dp)
                            .clip(RoundedCornerShape(14.dp))
                            .background(PrimaryBlue.copy(alpha = 0.16f))
                            .border(1.dp, PrimaryBlue.copy(alpha = 0.4f), RoundedCornerShape(14.dp)),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Default.Business,
                            contentDescription = null,
                            tint = PrimaryBlue,
                            modifier = Modifier.size(24.dp)
                        )
                    }
                    Spacer(modifier = Modifier.width(12.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "FloatCam Pro",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                            color = TextPrimary
                        )
                        Text(
                            text = "Developed by $DEVELOPER_NAME",
                            style = MaterialTheme.typography.bodyMedium,
                            color = PrimaryBlue,
                            fontWeight = FontWeight.SemiBold,
                            fontSize = 12.sp
                        )
                        Text(
                            text = "Version ${BuildConfig.VERSION_NAME} (Build ${BuildConfig.VERSION_CODE}) • ${BuildConfig.APPLICATION_ID}",
                            style = MaterialTheme.typography.bodyMedium,
                            color = TextMuted,
                            fontSize = 11.sp
                        )
                    }
                }

                Spacer(modifier = Modifier.height(12.dp))

                Text(
                    text = "Crafted by $DEVELOPER_NAME to empower gamers, creators, educators, and multitaskers with ultra-reliable floating camera tools built for speed and privacy.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = TextSecondary,
                    fontSize = 12.sp,
                    lineHeight = 18.sp
                )

                Spacer(modifier = Modifier.height(14.dp))

                // Quick Email Contact Banner
                Surface(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(12.dp))
                        .clickable { openSupportEmail(context) },
                    shape = RoundedCornerShape(12.dp),
                    color = ObsidianSurfaceVariant,
                    border = androidx.compose.foundation.BorderStroke(1.dp, ObsidianBorder)
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 12.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            imageVector = Icons.Default.Email,
                            contentDescription = null,
                            tint = CyberNeon,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(10.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "Developer Support Email",
                                color = TextMuted,
                                fontSize = 10.sp
                            )
                            Text(
                                text = DEVELOPER_EMAIL,
                                color = TextPrimary,
                                fontSize = 13.sp,
                                fontWeight = FontWeight.Medium
                            )
                        }
                        Text(
                            text = "EMAIL",
                            color = PrimaryBlue,
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Bold
                        )
                    }
                }

                Spacer(modifier = Modifier.height(12.dp))

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    OutlinedButton(
                        onClick = { showAboutUsDialog = true },
                        modifier = Modifier.weight(1f),
                        shape = RoundedCornerShape(12.dp),
                        border = androidx.compose.foundation.BorderStroke(1.dp, ObsidianBorder),
                        colors = ButtonDefaults.outlinedButtonColors(contentColor = TextPrimary)
                    ) {
                        Icon(
                            imageVector = Icons.Default.Info,
                            contentDescription = null,
                            tint = PrimaryBlue,
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(text = "About Us", fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
                    }

                    OutlinedButton(
                        onClick = { showPrivacyDialog = true },
                        modifier = Modifier.weight(1f),
                        shape = RoundedCornerShape(12.dp),
                        border = androidx.compose.foundation.BorderStroke(1.dp, ObsidianBorder),
                        colors = ButtonDefaults.outlinedButtonColors(contentColor = TextPrimary)
                    ) {
                        Icon(
                            imageVector = Icons.Default.PrivacyTip,
                            contentDescription = null,
                            tint = CyberNeon,
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(text = "Privacy Policy", fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
                    }
                }
            }
        }

        Spacer(modifier = Modifier.height(20.dp))

        // AdMob Adaptive Banner (Hidden for Pro Members)
        AdMobBanner(isProUser = proState.isProUser)

        Spacer(modifier = Modifier.height(32.dp))
    }

    // About Us Dialog
    if (showAboutUsDialog) {
        AboutUsDialog(
            onDismiss = { showAboutUsDialog = false },
            onContactClick = { openSupportEmail(context) }
        )
    }

    // In-App Privacy Policy Dialog
    if (showPrivacyDialog) {
        PrivacyPolicyDialog(
            onDismiss = { showPrivacyDialog = false },
            onContactClick = { openSupportEmail(context) }
        )
    }

    // Rewarded Perk Unlock Dialog
    selectedPerkForUnlock?.let { perk ->
        ProPerkUnlockDialog(
            perk = perk,
            onDismiss = {
                selectedPerkForUnlock = null
                pendingBorderColor = null
            },
            onUnlockWithAd = { hours ->
                viewModel.unlockPerk(perk, hours)
                when (perk) {
                    ProPerk.RESOLUTION_4K -> viewModel.updateResolution(VideoResolution.UHD_4K)
                    ProPerk.FPS_60 -> viewModel.updateFps(FrameRate.FPS_60)
                    ProPerk.PRO_THEMES -> pendingBorderColor?.let { viewModel.updateBorderColor(it) }
                    else -> {}
                }
            },
            onUpgradeProClick = {
                showProDialog = true
            }
        )
    }

    // Pro Upgrade Dialog
    if (showProDialog) {
        ProUpgradeDialog(
            proState = proState,
            onDismiss = { showProDialog = false },
            onToggleProSimulated = { isPro ->
                viewModel.setProUser(isPro)
            }
        )
    }
}

@Composable
private fun SettingsSectionHeader(title: String) {
    Text(
        text = title,
        style = MaterialTheme.typography.labelSmall,
        color = TextSecondary,
        fontWeight = FontWeight.Bold,
        fontSize = 11.sp,
        modifier = Modifier.padding(start = 4.dp, bottom = 8.dp)
    )
}

@Composable
private fun SettingsCard(content: @Composable ColumnScope.() -> Unit) {
    Card(
        modifier = Modifier
            .fillMaxWidth()
            .border(1.dp, ObsidianBorder, RoundedCornerShape(18.dp)),
        shape = RoundedCornerShape(18.dp),
        colors = CardDefaults.cardColors(containerColor = ObsidianSurface),
        content = content
    )
}

@Composable
private fun SettingsSwitchRow(
    title: String,
    description: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(16.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = title,
                style = MaterialTheme.typography.titleMedium,
                color = TextPrimary
            )
            Spacer(modifier = Modifier.height(2.dp))
            Text(
                text = description,
                style = MaterialTheme.typography.bodyMedium,
                color = TextSecondary,
                fontSize = 12.sp
            )
        }
        Switch(
            checked = checked,
            onCheckedChange = onCheckedChange,
            colors = SwitchDefaults.colors(
                checkedThumbColor = Color.White,
                checkedTrackColor = PrimaryBlue,
                uncheckedTrackColor = ObsidianSurfaceVariant
            )
        )
    }
}

private fun openSupportEmail(context: Context) {
    val intent = Intent(Intent.ACTION_SENDTO).apply {
        data = Uri.parse("mailto:$DEVELOPER_EMAIL")
        putExtra(Intent.EXTRA_SUBJECT, "FloatCam Pro Support (${BuildConfig.VERSION_NAME})")
    }
    try {
        context.startActivity(intent)
    } catch (e: Exception) {
        val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager
        clipboard?.setPrimaryClip(ClipData.newPlainText("Developer Email", DEVELOPER_EMAIL))
        Toast.makeText(context, "Email copied: $DEVELOPER_EMAIL", Toast.LENGTH_LONG).show()
    }
}

@Composable
private fun AboutUsDialog(
    onDismiss: () -> Unit,
    onContactClick: () -> Unit
) {
    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Surface(
            modifier = Modifier
                .fillMaxWidth(0.92f)
                .clip(RoundedCornerShape(28.dp))
                .border(1.5.dp, Brush.linearGradient(listOf(PrimaryBlue, CyberNeon)), RoundedCornerShape(28.dp)),
            color = ObsidianSurface
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(24.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Box(
                    modifier = Modifier
                        .size(64.dp)
                        .clip(CircleShape)
                        .background(PrimaryBlue.copy(alpha = 0.16f))
                        .border(1.dp, PrimaryBlue.copy(alpha = 0.5f), CircleShape),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Default.Business,
                        contentDescription = null,
                        tint = PrimaryBlue,
                        modifier = Modifier.size(34.dp)
                    )
                }

                Spacer(modifier = Modifier.height(14.dp))

                Text(
                    text = DEVELOPER_NAME,
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.Bold,
                    color = TextPrimary,
                    textAlign = TextAlign.Center
                )

                Text(
                    text = "Mobile Creator Studio & Utility Apps",
                    color = CyberNeon,
                    fontSize = 12.sp,
                    fontWeight = FontWeight.SemiBold
                )

                Spacer(modifier = Modifier.height(14.dp))

                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(ObsidianBackground, RoundedCornerShape(16.dp))
                        .padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Text(
                        text = "About FloatCam Pro",
                        color = TextPrimary,
                        fontWeight = FontWeight.Bold,
                        fontSize = 13.sp
                    )
                    Text(
                        text = "FloatCam Pro is engineered by $DEVELOPER_NAME to deliver lag-free 4K/60FPS floating camera overlays over games, live streams, online classes, and productivity apps.",
                        color = TextSecondary,
                        fontSize = 12.sp,
                        lineHeight = 18.sp
                    )
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            imageVector = Icons.Default.Security,
                            contentDescription = null,
                            tint = SuccessGreen,
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = "100% On-Device Camera & Gallery Processing",
                            color = TextPrimary,
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Medium
                        )
                    }
                    Text(
                        text = "App Version: ${BuildConfig.VERSION_NAME} (Build ${BuildConfig.VERSION_CODE})\nPackage: ${BuildConfig.APPLICATION_ID}\nSupport: $DEVELOPER_EMAIL",
                        color = TextMuted,
                        fontSize = 11.sp,
                        lineHeight = 16.sp
                    )
                }

                Spacer(modifier = Modifier.height(18.dp))

                Button(
                    onClick = onContactClick,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(48.dp),
                    shape = RoundedCornerShape(14.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = PrimaryBlue)
                ) {
                    Icon(
                        imageVector = Icons.Default.Email,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(text = "Contact $DEVELOPER_NAME", fontWeight = FontWeight.Bold)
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
private fun PrivacyPolicyDialog(
    onDismiss: () -> Unit,
    onContactClick: () -> Unit
) {
    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Surface(
            modifier = Modifier
                .fillMaxWidth(0.92f)
                .clip(RoundedCornerShape(28.dp))
                .border(1.dp, ObsidianBorder, RoundedCornerShape(28.dp)),
            color = ObsidianSurface
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(22.dp)
            ) {
                Text(
                    text = "Privacy Policy",
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.Bold,
                    color = TextPrimary
                )
                Text(
                    text = "$DEVELOPER_NAME • $DEVELOPER_EMAIL",
                    color = PrimaryBlue,
                    fontSize = 12.sp,
                    fontWeight = FontWeight.SemiBold
                )

                Spacer(modifier = Modifier.height(12.dp))

                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(max = 340.dp)
                        .verticalScroll(rememberScrollState())
                        .background(ObsidianBackground, RoundedCornerShape(16.dp))
                        .padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Text(
                        text = "1. On-Device Camera & Media Privacy",
                        color = TextPrimary,
                        fontWeight = FontWeight.Bold,
                        fontSize = 13.sp
                    )
                    Text(
                        text = "All camera previews, photos, and videos stay 100% locally on your device. FloatCam Pro never uploads your camera feed, microphone audio, or recordings to any cloud server.",
                        color = TextSecondary,
                        fontSize = 12.sp,
                        lineHeight = 17.sp
                    )
                    Text(
                        text = "2. App Permissions",
                        color = TextPrimary,
                        fontWeight = FontWeight.Bold,
                        fontSize = 13.sp
                    )
                    Text(
                        text = "• Camera & Microphone: Used solely for live preview and video recording.\n• Display Over Other Apps: Keeps your floating camera visible over games and apps.\n• Media Storage: Saves captured files to Movies/FloatCamPro and Pictures/FloatCamPro.",
                        color = TextSecondary,
                        fontSize = 12.sp,
                        lineHeight = 17.sp
                    )
                    Text(
                        text = "3. Advertising (Google AdMob)",
                        color = TextPrimary,
                        fontWeight = FontWeight.Bold,
                        fontSize = 13.sp
                    )
                    Text(
                        text = "Free users see non-intrusive ads served via Google AdMob, which may process the Android Advertising ID and diagnostics per Google's Privacy Policy. You can opt out in Android Settings > Google > Ads.",
                        color = TextSecondary,
                        fontSize = 12.sp,
                        lineHeight = 17.sp
                    )
                    Text(
                        text = "4. Contact Developer",
                        color = TextPrimary,
                        fontWeight = FontWeight.Bold,
                        fontSize = 13.sp
                    )
                    Text(
                        text = "For questions or support, email $DEVELOPER_NAME at $DEVELOPER_EMAIL.",
                        color = TextSecondary,
                        fontSize = 12.sp,
                        lineHeight = 17.sp
                    )
                }

                Spacer(modifier = Modifier.height(14.dp))

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    OutlinedButton(
                        onClick = onContactClick,
                        modifier = Modifier.weight(1f),
                        shape = RoundedCornerShape(12.dp),
                        border = androidx.compose.foundation.BorderStroke(1.dp, PrimaryBlue.copy(alpha = 0.5f)),
                        colors = ButtonDefaults.outlinedButtonColors(contentColor = PrimaryBlue)
                    ) {
                        Text(text = "Email Support", fontWeight = FontWeight.Bold, fontSize = 12.sp)
                    }

                    Button(
                        onClick = onDismiss,
                        modifier = Modifier.weight(1f),
                        shape = RoundedCornerShape(12.dp),
                        colors = ButtonDefaults.buttonColors(containerColor = PrimaryBlue)
                    ) {
                        Text(text = "Done", fontWeight = FontWeight.Bold, fontSize = 12.sp)
                    }
                }
            }
        }
    }
}
