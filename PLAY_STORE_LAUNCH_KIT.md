# FloatCam Pro — Google Play Store ASO & Launch Kit

Complete checklist and copy-paste metadata optimized for **high Google Play search ranking (ASO)**, **policy compliance**, and **signed release upload**.

---

## 1. High-Ranking App Name & Title Options

Google Play allows **30 characters maximum** in the App Title. Your main keywords should sit directly in the title because Google Play weighs Title keywords highest in search ranking.

| Option | Play Store Title (≤ 30 chars) | Length | Why It Ranks High |
|---|---|---|---|
| **Recommended #1** | `FloatCam: Floating Camera Rec` | 29 chars | Targets exact high-volume searches: *"Floating Camera"*, *"Camera Rec"*, and brand *"FloatCam"*. |
| **Option #2** | `FloatCam Pro: Floating Camera` | 29 chars | Strong brand authority + core keyword *"Floating Camera"*. |
| **Option #3** | `FloatCam: PiP Facecam Recorder` | 30 chars | Best if targeting gamers & YouTubers searching *"Facecam Recorder"* / *"PiP Camera"*. |

- **Launcher Icon Label (`strings.xml` `app_name`):** `FloatCam Pro` *(clean, never cuts off on phone home screen)*.
- **Package ID (`applicationId`):** `com.floatcam.pro` *(Note: if Play Console says `com.floatcam.pro` is already taken globally, change `applicationId` in `app/build.gradle.kts` to e.g. `com.myhousemap.floatcampro`)*.

---

## 2. Short Description (Max 80 Characters)

Copy-paste directly into Play Console (**79 characters**):

```text
Floating camera overlay & facecam video recorder over any app in 4K & 60 FPS.
```

---

## 3. High-Ranking Full Description (ASO Keyword-Optimized)

Targets top-searched keywords naturally: *floating camera, background video recorder, floating facecam, picture in picture camera, overlay camera for gaming, screen recorder facecam, popup camera, 4K video recorder*.

```text
Record crisp 4K videos, snap instant photos, and keep a sleek floating camera window on top of ANY app with FloatCam Pro!

Whether you are a mobile gamer streaming gameplay, a teacher recording lessons, a developer creating app tutorials, or multitasking during video calls — FloatCam Pro puts a customizable, draggable, resizable Picture-in-Picture (PiP) camera right on your screen.

🎥 WHY CREATORS LOVE FLOATCAM PRO
• True Over-Any-App Floating Window: Keeps your front or rear camera active over YouTube, games, Zoom, WhatsApp, Chrome, and your home screen.
• Custom Camera Shapes: Switch effortlessly between Circle Facecam, 1:1 Square, 9:16 Portrait Story, and 16:9 Widescreen Stream frames.
• Pro Video Quality: Record crystal-clear HD 720p, FHD 1080p, or ultra-sharp 4K UHD at smooth 30 FPS or 60 FPS.
• Smart Touch & Lock Controls: Drag anywhere, pinch/drag corner handle to resize, adjust overlay transparency/opacity, and lock window position so accidental taps never interrupt your game.
• Minimize to Edge Bubble: Collapse the camera into a tiny floating pill snapped to the screen edge while continuing to record.
• Instant Pause & Resume: Record long tutorials in a single continuous MP4 saved directly to your Gallery (Movies/FloatCamPro) with zero watermarks.
• Live Controls & Quick Settings Tile: Control recording from the floating HUD, notification actions, or Android Quick Settings tile.
• Dark Obsidian Studio UI: Styled with glowing neon border accents (Electric Blue, Cyber Neon, Amber Gold, Studio Coral) and border thickness control.
• 100% On-Device Privacy: Your camera feed and recordings stay strictly on your device — never uploaded to any cloud server.

🚀 POPULAR USE CASES
✓ Mobile Gaming Facecam (BGMI, PUBG, Free Fire, COD Mobile, Minecraft)
✓ Online Teaching, Whiteboard & Lecture Recording
✓ App Reviews, Software Demos & Tutorial Creation
✓ Dual-Tasking Video Notes Over Documents & Browsers
✓ Hands-Free Quick Photo & Video Capture

🔒 BUILT FOR SECURITY & RELIABILITY
FloatCam Pro runs on Android CameraX and modern Foreground Service architecture with Android Keystore integrity protection and scoped storage — delivering smooth hardware-accelerated capture and clean, uncropped recordings.

Download FloatCam Pro today and level up your multitasking & content creation!
```

---

## 4. Store Graphics Ready to Upload

Generated and sized to Google Play Console's exact pixel specifications:

- **App Icon (512 x 512 px PNG):** `play_store_assets/app_icon_512x512.png`
- **Feature Graphic (1024 x 500 px PNG):** `play_store_assets/feature_graphic_1024x500.png`
- **Screenshots Needed (Take 4–6 screenshots on your phone):**
  1. Studio Control Center showing the circular preview + Launch button
  2. Floating circular camera window hovering over a game/app
  3. 9:16 or 16:9 floating camera HUD controls expanded (Record, Pause, Flip, Lock)
  4. Studio Gallery with recorded clips
  5. Settings screen (4K, 60 FPS, Glowing Border Colors)

---

## 5. Category, Tags & AdMob Setup

- **Category:** `Photography` or `Video Players & Editors` *(Recommended: **Video Players & Editors** or **Photography** — Video Players & Editors often has lower competition for "floating camera" keywords)*
- **Tags (Pick up to 5):** `Camera`, `Video recorder`, `Screen recorder`, `Photography`, `Video editor`
- **AdMob `app-ads.txt`:** Upload `play_store_assets/app-ads.txt` to the root of your developer website (`https://yourdomain.com/app-ads.txt`):
  ```text
  google.com, pub-6892084524855806, DIRECT, f08c47fec0942fa0
  ```
- **Privacy Policy:** Host `play_store_assets/PRIVACY_POLICY.md` on a public URL (e.g., GitHub Pages or Google Sites) and paste that URL into Google Play Console → App Content → Privacy Policy.

---

## 6. Play Console Declarations (Exact Answers)

### A. Ads Declaration
- **Does your app contain ads?** → **Yes** (Google AdMob)

### B. Data Safety Form
- **Does your app collect or share any required user data types?** → **Yes** (due to Google AdMob SDK)
  - **Device or other IDs (Advertising ID):** Collected & Shared with Google AdMob for *Advertising or marketing*, *Analytics*, and *Fraud prevention / Security*. Encrypted in transit (HTTPS enforced via `network_security_config.xml`).
  - **Photos/Videos & Audio:** Stored **only locally on user's device** (not collected/transmitted to developer servers → check **No** for collecting user photos/videos/audio off-device).

### C. Special App Access (`SYSTEM_ALERT_WINDOW`)
Google Play reviews `SYSTEM_ALERT_WINDOW` ("Display over other apps"). During review, provide a short 20-second screen recording showing:
1. Launching FloatCam Pro
2. Granting Display Over Other Apps permission
3. Tapping "Launch Floating Camera" and dragging/recording over another app.

---

## 7. Security Protections Built Into Release APK/AAB

- **R8 Code Obfuscation & Resource Shrinking (`isMinifyEnabled = true`, `isShrinkResources = true`):** Scrambles class/method names and strips all debug logs (`android.util.Log`).
- **RASP Anti-Bot & Anti-Hacker Engine (`SecurityGuard.kt`):**
  - **Frida / Xposed / LSPosed / Magisk Hook Detection:** Scans `/proc/self/maps` & bridge classes.
  - **Debugger & Clone Signature Verification:** Detects debuggers and verifies APK signing certificate SHA-256.
  - **Bot-Farm & Emulator Shield:** Blocks AdMob requests inside automated click-farm emulators (`BlueStacks`, `Nox`, `Genymotion`, `Goldfish`, `Ranchu`) to safeguard your AdMob account from invalid traffic bans.
  - **Anti-Tapjacking & Click-Bot Rate Limiting:** `filterTouchesWhenObscured = true` + burst/cooldown limits on reward/ad actions.
  - **Hardware-Backed AndroidKeyStore HMAC-SHA256:** Signs Pro perks in DataStore so rooted devices cannot edit preferences to pirate Pro features.
  - **HTTPS-Only Network Config & Backup Blocked:** `cleartextTrafficPermitted="false"` and `allowBackup="false"`.

---

## 8. Generate Private Release Keystore & Build Signed `.aab`

> Never commit `.jks` keystores or passwords to GitHub (`.gitignore` already blocks them).

### Step 1: Create your Release Keystore once (run in PowerShell)
```powershell
keytool -genkey -v -keystore floatcam-release.jks -keyalg RSA -keysize 2048 -validity 10000 -alias floatcam_key
```

### Step 2: Create `keystore.properties` in the project root
```properties
storeFile=floatcam-release.jks
storePassword=YOUR_STORE_PASSWORD
keyAlias=floatcam_key
keyPassword=YOUR_KEY_PASSWORD
```

### Step 3: Build the Google Play Upload Bundle (`.aab`)
```powershell
.\gradlew.bat bundleRelease
```
Your Play Store upload file will be generated at:  
`app\build\outputs\bundle\release\app-release.aab`

### Step 4: Optional — Pin Your Release Certificate SHA-256
Get your SHA-256 fingerprint:
```powershell
keytool -list -v -keystore floatcam-release.jks -alias floatcam_key
```
Copy the SHA-256 hex (without colons, lowercase) into `PINNED_RELEASE_CERT_SHA256` inside `app/src/main/java/com/floatcam/pro/security/SecurityGuard.kt` *(Note: if you enroll in Google Play App Signing, use the **Play App Signing** certificate SHA-256 from Play Console → Setup → App integrity, NOT just the upload key!)*.
