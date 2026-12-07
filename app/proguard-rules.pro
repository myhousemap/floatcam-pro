# ProGuard & R8 Hardening Rules for FloatCam Pro
-keepattributes *Annotation*,Signature,InnerClasses,EnclosingMethod
-dontwarn okio.**

# Strip all verbose debug logs in Release builds
-assumenosideeffects class android.util.Log {
    public static boolean isLoggable(java.lang.String, int);
    public static int v(...);
    public static int i(...);
    public static int w(...);
    public static int d(...);
    public static int e(...);
}

# Keep Data Models & ViewModels cleanly
-keep class com.floatcam.pro.data.model.** { *; }
-keepclassmembers class * extends androidx.lifecycle.ViewModel {
    <init>(...);
}

# ViewBinding for Native Ad Layout & Overlay
-keep class com.floatcam.pro.databinding.** { *; }

# CameraX & Lifecycle Service
-keep class androidx.camera.** { *; }
-keepclassmembers class * implements androidx.camera.core.impl.Config$Option { *; }

# Google Mobile Ads (AdMob) SDK
-keep class com.google.android.gms.ads.** { *; }
-keep class com.google.ads.** { *; }
-keepattributes Exceptions,InnerClasses,Signature,Deprecated,SourceFile,LineNumberTable,*Annotation*,EnclosingMethod

# DataStore & Coroutines
-keepclassmembers class * extends androidx.datastore.preferences.protobuf.GeneratedMessageLite {
    <fields>;
}
-keepnames class kotlinx.coroutines.internal.MainDispatcherFactory
-keepnames class kotlinx.coroutines.CoroutineExceptionHandler
