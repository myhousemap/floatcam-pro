package com.floatcam.pro.security

import android.content.Context
import android.content.pm.ApplicationInfo
import android.content.pm.PackageManager
import android.os.Build
import android.os.Debug
import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import android.util.Base64
import android.view.MotionEvent
import com.floatcam.pro.BuildConfig
import java.io.BufferedReader
import java.io.File
import java.io.FileReader
import java.security.KeyStore
import java.security.MessageDigest
import java.util.concurrent.ConcurrentHashMap
import javax.crypto.KeyGenerator
import javax.crypto.Mac
import javax.crypto.SecretKey

data class SecurityStatus(
    val isDebuggerDetected: Boolean = false,
    val isHookingDetected: Boolean = false,
    val isRootDetected: Boolean = false,
    val isBotEmulatorDetected: Boolean = false,
    val isSignatureValid: Boolean = true,
    val signingSha256: String = ""
) {
    val isHighRiskEnvironment: Boolean
        get() = isDebuggerDetected || isHookingDetected || !isSignatureValid

    val isSafeForMonetization: Boolean
        get() = !isDebuggerDetected && !isHookingDetected && !isBotEmulatorDetected && isSignatureValid
}

/**
 * Runtime Application Self-Protection (RASP), Anti-Bot Guard, and AndroidKeyStore Cryptographic Integrity.
 * Protects FloatCam Pro from reverse engineering, APK cloning, Frida/Xposed hooking,
 * AI/UI click-bots, and local DataStore Pro-perk tampering.
 */
object SecurityGuard {

    private const val ANDROID_KEYSTORE = "AndroidKeyStore"
    private const val HMAC_KEY_ALIAS = "floatcam_pro_integrity_hmac_v1"

    // Rate-limit tracking against automated click-bots
    private val lastActionTimestamps = ConcurrentHashMap<String, Long>()
    private var burstWindowStartMs: Long = 0L
    private var burstActionCount: Int = 0
    private const val MAX_ACTIONS_PER_MINUTE = 15

    /**
     * Optional pinned release SHA-256 fingerprint.
     * Set your Play Store / Upload Key SHA-256 (lowercase hex without colons) before publishing
     * to reject repackaged clones at runtime. Empty skips strict pin comparison while keeping
     * all other tamper checks active.
     */
    private const val PINNED_RELEASE_CERT_SHA256 = ""

    @Volatile
    var cachedStatus: SecurityStatus = SecurityStatus()
        private set

    fun evaluateSecurity(context: Context): SecurityStatus {
        val isDebugBuild = BuildConfig.DEBUG
        val appDebuggableFlag = (context.applicationInfo.flags and ApplicationInfo.FLAG_DEBUGGABLE) != 0

        val debugger = if (isDebugBuild) false else (Debug.isDebuggerConnected() || Debug.waitingForDebugger() || appDebuggableFlag)
        val hooking = detectHookingFrameworks()
        val rooted = isDeviceRooted()
        val emulator = if (isDebugBuild) false else isBotEmulator()
        val certSha = getSigningCertificateSha256(context)
        val sigValid = if (PINNED_RELEASE_CERT_SHA256.isNotBlank() && !isDebugBuild) {
            certSha.equals(PINNED_RELEASE_CERT_SHA256, ignoreCase = true)
        } else {
            certSha.isNotBlank()
        }

        val status = SecurityStatus(
            isDebuggerDetected = debugger,
            isHookingDetected = hooking,
            isRootDetected = rooted,
            isBotEmulatorDetected = emulator,
            isSignatureValid = sigValid,
            signingSha256 = certSha
        )
        cachedStatus = status
        return status
    }

    /**
     * Prevents AdMob ad requests and click-fraud inside bot farms, Frida instrumentation,
     * debuggers, or tampered clones.
     */
    fun isSafeForAds(context: Context): Boolean {
        val status = if (cachedStatus.signingSha256.isBlank()) {
            evaluateSecurity(context)
        } else {
            cachedStatus
        }
        return if (BuildConfig.DEBUG) true else status.isSafeForMonetization
    }

    /**
     * Protects against automated UI clickers / AI click-bots spamming reward or ad buttons.
     */
    @Synchronized
    fun canTriggerAdAction(actionKey: String, minCooldownMs: Long = 1200L): Boolean {
        val now = System.currentTimeMillis()
        val last = lastActionTimestamps[actionKey] ?: 0L
        if (now - last < minCooldownMs) {
            return false
        }

        if (now - burstWindowStartMs > 60_000L) {
            burstWindowStartMs = now
            burstActionCount = 0
        }
        if (burstActionCount >= MAX_ACTIONS_PER_MINUTE) {
            return false
        }

        lastActionTimestamps[actionKey] = now
        burstActionCount++
        return true
    }

    /**
     * Anti-Tapjacking & bot touch validation: rejects touches obscured by malicious overlays.
     */
    fun isTouchEventHumanSafe(event: MotionEvent?): Boolean {
        if (event == null) return true
        val obscured = (event.flags and MotionEvent.FLAG_WINDOW_IS_OBSCURED) != 0
        val partiallyObscured = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            (event.flags and MotionEvent.FLAG_WINDOW_IS_PARTIALLY_OBSCURED) != 0
        } else {
            false
        }
        return !obscured && !partiallyObscured
    }

    // MARK: - AndroidKeyStore Hardware-Backed HMAC Signing for Pro Perks

    private fun getOrCreateHmacKey(): SecretKey? {
        return runCatching {
            val keyStore = KeyStore.getInstance(ANDROID_KEYSTORE).apply { load(null) }
            (keyStore.getKey(HMAC_KEY_ALIAS, null) as? SecretKey)?.let { return@runCatching it }

            val keyGenerator = KeyGenerator.getInstance(
                KeyProperties.KEY_ALGORITHM_HMAC_SHA256,
                ANDROID_KEYSTORE
            )
            val spec = KeyGenParameterSpec.Builder(
                HMAC_KEY_ALIAS,
                KeyProperties.PURPOSE_SIGN
            ).build()
            keyGenerator.init(spec)
            keyGenerator.generateKey()
        }.getOrNull()
    }

    fun buildProPayloadString(
        isPro: Boolean,
        perk4kUntil: Long,
        perk60FpsUntil: Long,
        perkShapesUntil: Long,
        perkThemesUntil: Long
    ): String {
        return "$isPro|$perk4kUntil|$perk60FpsUntil|$perkShapesUntil|$perkThemesUntil"
    }

    fun signProPayload(payload: String): String {
        return runCatching {
            val key = getOrCreateHmacKey() ?: return ""
            val mac = Mac.getInstance(KeyProperties.KEY_ALGORITHM_HMAC_SHA256).apply {
                init(key)
            }
            val digest = mac.doFinal(payload.toByteArray(Charsets.UTF_8))
            Base64.encodeToString(digest, Base64.NO_WRAP)
        }.getOrDefault("")
    }

    fun verifyProPayload(payload: String, storedSignature: String): Boolean {
        if (storedSignature.isBlank()) return false
        return runCatching {
            val expected = signProPayload(payload)
            if (expected.isBlank()) return@runCatching false
            MessageDigest.isEqual(
                expected.toByteArray(Charsets.UTF_8),
                storedSignature.toByteArray(Charsets.UTF_8)
            )
        }.getOrDefault(false)
    }

    // MARK: - RASP Environment Checks

    private fun detectHookingFrameworks(): Boolean {
        // 1. Check for common instrumentation bridge classes
        val hookClasses = listOf(
            "de.robv.android.xposed.XposedBridge",
            "de.robv.android.xposed.XposedHelpers",
            "com.saurik.substrate.MS"
        )
        for (cls in hookClasses) {
            if (runCatching { Class.forName(cls) }.isSuccess) {
                return true
            }
        }

        // 2. Scan /proc/self/maps for Frida / Xposed / LSPosed / Substrate libraries
        val suspiciousMarkers = listOf("frida", "xposed", "lsposed", "edxposed", "substrate", "cycript")
        return runCatching {
            val mapsFile = File("/proc/self/maps")
            if (!mapsFile.canRead()) return@runCatching false
            BufferedReader(FileReader(mapsFile)).use { reader ->
                var line: String?
                while (reader.readLine().also { line = it } != null) {
                    val lower = line?.lowercase() ?: continue
                    if (suspiciousMarkers.any { lower.contains(it) }) {
                        return@runCatching true
                    }
                }
            }
            false
        }.getOrDefault(false)
    }

    private fun isDeviceRooted(): Boolean {
        val tags = Build.TAGS
        if (tags != null && tags.contains("test-keys")) return true

        val suPaths = listOf(
            "/system/app/Superuser.apk",
            "/sbin/su",
            "/system/bin/su",
            "/system/xbin/su",
            "/data/local/xbin/su",
            "/data/local/bin/su",
            "/system/sd/xbin/su",
            "/system/bin/failsafe/su",
            "/data/local/su",
            "/su/bin/su"
        )
        return suPaths.any { runCatching { File(it).exists() }.getOrDefault(false) }
    }

    private fun isBotEmulator(): Boolean {
        val fingerprint = Build.FINGERPRINT.lowercase()
        val model = Build.MODEL.lowercase()
        val manufacturer = Build.MANUFACTURER.lowercase()
        val brand = Build.BRAND.lowercase()
        val device = Build.DEVICE.lowercase()
        val hardware = Build.HARDWARE.lowercase()
        val product = Build.PRODUCT.lowercase()

        return fingerprint.startsWith("generic") ||
            fingerprint.startsWith("unknown") ||
            model.contains("google_sdk") ||
            model.contains("emulator") ||
            model.contains("android sdk built for x86") ||
            manufacturer.contains("genymotion") ||
            (brand.startsWith("generic") && device.startsWith("generic")) ||
            hardware.contains("goldfish") ||
            hardware.contains("ranchu") ||
            hardware.contains("vbox") ||
            product.contains("sdk_gphone") ||
            product.contains("emulator") ||
            product.contains("nox") ||
            model.contains("bluestacks")
    }

    @Suppress("DEPRECATION")
    fun getSigningCertificateSha256(context: Context): String {
        return runCatching {
            val pm = context.packageManager
            val pkgName = context.packageName
            val certBytes: ByteArray? = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
                val info = pm.getPackageInfo(pkgName, PackageManager.GET_SIGNING_CERTIFICATES)
                val signingInfo = info.signingInfo
                val sigs = if (signingInfo?.hasMultipleSigners() == true) {
                    signingInfo.apkContentsSigners
                } else {
                    signingInfo?.signingCertificateHistory
                }
                sigs?.firstOrNull()?.toByteArray()
            } else {
                val info = pm.getPackageInfo(pkgName, PackageManager.GET_SIGNATURES)
                info.signatures?.firstOrNull()?.toByteArray()
            }

            if (certBytes == null) return@runCatching ""
            val md = MessageDigest.getInstance("SHA-256")
            md.digest(certBytes).joinToString("") { "%02x".format(it) }
        }.getOrDefault("")
    }
}
