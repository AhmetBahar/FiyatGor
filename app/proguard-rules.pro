# FG ProGuard Rules - A6 Optimized + Licensing System

# ============ BASIC ANDROID RULES ============

# Keep Application class
-keep public class * extends android.app.Application

# Keep Activities
-keep public class * extends android.app.Activity
-keep public class * extends androidx.appcompat.app.AppCompatActivity

# Keep Services
-keep public class * extends android.app.Service

# Keep BroadcastReceivers
-keep public class * extends android.content.BroadcastReceiver

# ============ FG SPECIFIC RULES ============

# Keep main application classes
-keep class com.metis.fg.FGApplication { *; }
-keep class com.metis.fg.MainActivity { *; }
-keep class com.metis.fg.AdminActivity { *; }

# Keep managers and utilities
-keep class com.metis.fg.manager.** { *; }
-keep class com.metis.fg.utils.** { *; }

# Keep data models (for JSON serialization)
-keep class com.metis.fg.data.** { *; }

# Keep services
-keep class com.metis.fg.service.** { *; }

# Keep receivers
-keep class com.metis.fg.receiver.** { *; }

# ============ LICENSING SYSTEM RULES ============

# Keep LicenseManager and related classes
-keep class com.metis.fg.LicenseManager { *; }
-keep class com.metis.fg.LicenseStatus { *; }
-keep class com.metis.fg.ActivationResult { *; }
-keep class com.metis.fg.LicenseInfo { *; }

# Keep MainActivity licensing methods
-keepclassmembers class com.metis.fg.MainActivity {
    private void checkLicenseAndProceed();
    private void performAutoActivation();
    private void performManualActivation(*);
    private void checkAndRequestPermissions();
    private void showActivationOptions();
    private void showDeviceKeyDialog(*);
    private void showManualActivationDialog(*);
    private void showInvalidDeviceDialog();
    private void showInvalidLicenseDialog();
    private void showLicenseErrorDialog();
    private void showLicenseInfo();
}

# Keep hardware fingerprinting methods
-keepclassmembers class com.metis.fg.LicenseManager {
    private java.lang.String getCpuInfo();
    private java.lang.String getHardwareSerial();
    private java.lang.String getMacAddress();
    private java.util.Map queryProductData(*);
}

# Keep reflection classes for hardware info
-keep class android.os.Build { *; }
-keep class android.os.Build$VERSION { *; }
-keep class android.provider.Settings { *; }
-keep class android.provider.Settings$Secure { *; }

# Keep network interface classes for MAC address
-keep class java.net.NetworkInterface { *; }
-keep class android.net.wifi.WifiManager { *; }
-keep class android.net.wifi.WifiInfo { *; }
-keep class android.bluetooth.BluetoothAdapter { *; }

# Keep CPU info reading classes
-keep class java.lang.Runtime { *; }
-keep class java.lang.Process { *; }
-keepclassmembers class java.lang.Runtime {
    public java.lang.Process exec(*);
}

# ============ ANDROIDX RULES ============

# Keep ViewBinding classes
-keep class * implements androidx.viewbinding.ViewBinding {
    public static *** inflate(android.view.LayoutInflater);
    public static *** inflate(android.view.LayoutInflater, android.view.ViewGroup, boolean);
    public static *** bind(android.view.View);
}

# Keep Material Design components
-keep class com.google.android.material.** { *; }
-dontwarn com.google.android.material.**

# Keep AndroidX core
-keep class androidx.** { *; }
-dontwarn androidx.**

# ============ SECURITY CRYPTO RULES ============

# Keep androidx.security.crypto classes for license encryption
-keep class androidx.security.crypto.** { *; }
-keep class androidx.security.crypto.EncryptedFile { *; }
-keep class androidx.security.crypto.EncryptedSharedPreferences { *; }
-keep class androidx.security.crypto.MasterKeys { *; }

# ============ COROUTINES RULES ============

# Keep Kotlin coroutines for licensing
-keepnames class kotlinx.coroutines.internal.MainDispatcherFactory {}
-keepnames class kotlinx.coroutines.CoroutineExceptionHandler {}
-keepclassmembernames class kotlinx.** {
    volatile <fields>;
}

# Keep coroutine context classes
-keep class kotlinx.coroutines.** { *; }
-dontwarn kotlinx.coroutines.**

# ============ ML KIT RULES ============

# Keep ML Kit barcode scanning
-keep class com.google.mlkit.** { *; }
-dontwarn com.google.mlkit.**

# Keep Google Play Services (for ML Kit)
-keep class com.google.android.gms.** { *; }
-dontwarn com.google.android.gms.**

# ============ CAMERA RULES ============

# Keep Camera2 API
-keep class android.hardware.camera2.** { *; }

# Keep CameraX
-keep class androidx.camera.** { *; }
-dontwarn androidx.camera.**

# ============ NETWORK RULES ============

# Keep OkHttp for licensing API calls
-keep class okhttp3.** { *; }
-keep interface okhttp3.** { *; }
-dontwarn okhttp3.**

# OkHttp platform classes
-dontwarn okhttp3.internal.platform.ConscryptPlatform
-dontwarn org.conscrypt.ConscryptHostnameVerifier

# Keep OkHttp logging interceptor
-keep class okhttp3.logging.** { *; }

# Keep Gson
-keep class com.google.gson.** { *; }
-dontwarn com.google.gson.**

# Keep data classes for JSON serialization
-keepattributes Signature
-keepattributes *Annotation*
-keep class * {
    @com.google.gson.annotations.SerializedName <fields>;
}

# ============ JSON PROCESSING RULES ============

# Keep JSON classes for license data
-keep class org.json.** { *; }
-keepclassmembers class * {
    @org.json.** *;
}

# Keep JSONObject and JSONArray methods used in licensing
-keepclassmembers class org.json.JSONObject {
    public *;
}
-keepclassmembers class org.json.JSONArray {
    public *;
}

# ============ NANOHTTPD RULES ============

# Keep NanoHTTPD (if used)
-keep class fi.iki.elonen.** { *; }
-dontwarn fi.iki.elonen.**

# ============ KOTLIN RULES ============

# Keep Kotlin metadata
-keep class kotlin.Metadata { *; }

# Keep Kotlin standard library
-keep class kotlin.** { *; }
-keep class kotlin.coroutines.** { *; }

# ============ REFLECTION RULES ============

# Keep classes used via reflection
-keepclassmembers class * {
    @android.webkit.JavascriptInterface <methods>;
}

# Keep native methods
-keepclasseswithmembernames class * {
    native <methods>;
}

# Keep setters in Views
-keepclassmembers public class * extends android.view.View {
    void set*(***);
    *** get*();
}

# ============ SERIALIZATION RULES ============

# Keep Serializable classes
-keepnames class * implements java.io.Serializable

-keepclassmembers class * implements java.io.Serializable {
    static final long serialVersionUID;
    private static final java.io.ObjectStreamField[] serialPersistentFields;
    !static !transient <fields>;
    private void writeObject(java.io.ObjectOutputStream);
    private void readObject(java.io.ObjectInputStream);
    java.lang.Object writeReplace();
    java.lang.Object readResolve();
}

# Keep Parcelable classes
-keep class * implements android.os.Parcelable {
    public static final android.os.Parcelable$Creator *;
}

# ============ SAMSUNG A6 SPECIFIC RULES ============

# Samsung specific classes
-keep class com.samsung.** { *; }
-dontwarn com.samsung.**

# Samsung Knox support (if available)
-keep class com.sec.enterprise.** { *; }
-dontwarn com.sec.enterprise.**

# Samsung hardware classes
-keep class android.os.SystemProperties { *; }

# ============ PERFORMANCE OPTIMIZATIONS ============

# Enable optimization for Samsung A6
-optimizations !code/simplification/arithmetic,!code/simplification/cast,!field/*,!class/merging/*
-optimizationpasses 3

# Allow access modification
-allowaccessmodification

# Remove debug logging in release builds
-assumenosideeffects class android.util.Log {
    public static boolean isLoggable(java.lang.String, int);
    public static int v(...);
    public static int d(...);
}

# FG Specific: Remove debug logging
-assumenosideeffects class com.metis.fg.utils.Logger {
    public static void v(...);
    public static void d(...);
}

# Remove licensing debug logs in release
-assumenosideeffects class com.metis.fg.LicenseManager {
    private static final java.lang.String TAG = "LicenseManager";
}

# ============ ERROR SUPPRESSION ============

# Suppress warnings for missing classes
-dontwarn org.apache.**
-dontwarn java.lang.management.**
-dontwarn javax.management.**
-dontwarn org.conscrypt.**
-dontwarn org.bouncycastle.**
-dontwarn org.openjsse.**
-dontwarn java.lang.invoke.**

# ============ KEEP ATTRIBUTES FOR DEBUGGING ============

# Keep line numbers for crash reports
-keepattributes SourceFile,LineNumberTable

# Rename source file attribute
-renamesourcefileattribute SourceFile

# Keep annotations for licensing system
-keepattributes *Annotation*

# ============ DATABASE RULES ============

# JTDS Driver için ProGuard kuralları
-keep class net.sourceforge.jtds.jdbc.** { *; }
-keep class net.sourceforge.jtds.util.** { *; }
-dontwarn net.sourceforge.jtds.**

# JDBC Driver kayıt için
-keepclassmembers class * {
    public static void main(java.lang.String[]);
}

# SQL sürücüleri için
-keep class * implements java.sql.Driver

# ============ ADDITIONAL LICENSING SECURITY ============

# Protect license validation methods from tampering
-keepclassmembers class com.metis.fg.LicenseManager {
    private boolean verifyLicenseSignature(*);
    private java.lang.String calculateDeviceFingerprint(*);
    private boolean validateActivationCode(*);
}

# Keep enum classes used in licensing
-keepclassmembers enum com.metis.fg.LicenseStatus {
    public static **[] values();
    public static ** valueOf(java.lang.String);
}

-keepclassmembers enum com.metis.fg.ActivationResult {
    public static **[] values();
    public static ** valueOf(java.lang.String);
}

# ============ FINAL SECURITY RULES ============

# Additional security for licensing system
-keep class java.security.MessageDigest { *; }
-keep class javax.crypto.** { *; }
-dontwarn javax.crypto.**