package com.metis.fg.utils

import android.Manifest
import android.app.Activity
import android.content.Context
import android.content.pm.PackageManager
import android.os.Build
import android.util.Log
import androidx.core.app.ActivityCompat
import androidx.core.content.ContextCompat

/**
 * PermissionManager - Samsung A6 için optimize edilmiş permission handling utility
 */
object PermissionManager {

    // Permission request codes
    const val CAMERA_PERMISSION_REQUEST = 1001
    const val STORAGE_PERMISSION_REQUEST = 1002
    const val LOCATION_PERMISSION_REQUEST = 1003
    const val ALL_PERMISSIONS_REQUEST = 1000

    private const val TAG = "PermissionManager"

    /**
     * Check if camera permission is granted
     */
    fun isCameraPermissionGranted(context: Context): Boolean {
        val granted = ContextCompat.checkSelfPermission(
            context,
            Manifest.permission.CAMERA
        ) == PackageManager.PERMISSION_GRANTED

        Log.d(TAG, "Camera permission: ${if (granted) "✅ Granted" else "❌ Denied"}")
        return granted
    }

    /**
     * Check if storage permission is granted - Samsung A6 uyumlu
     */
    fun isStoragePermissionGranted(context: Context): Boolean {
        // Samsung A6 (API 24-29) için uygun permission check
        val permission = when {
            Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q -> {
                // Android 10+ için READ_EXTERNAL_STORAGE yeterli
                Manifest.permission.READ_EXTERNAL_STORAGE
            }
            else -> {
                // Android 9 ve altı için WRITE_EXTERNAL_STORAGE
                Manifest.permission.WRITE_EXTERNAL_STORAGE
            }
        }

        val granted = ContextCompat.checkSelfPermission(context, permission) == PackageManager.PERMISSION_GRANTED
        Log.d(TAG, "Storage permission ($permission): ${if (granted) "✅ Granted" else "❌ Denied"}")
        return granted
    }

    /**
     * Check if location permission is granted
     */
    fun isLocationPermissionGranted(context: Context): Boolean {
        val granted = ContextCompat.checkSelfPermission(
            context,
            Manifest.permission.ACCESS_FINE_LOCATION
        ) == PackageManager.PERMISSION_GRANTED

        Log.d(TAG, "Location permission: ${if (granted) "✅ Granted" else "❌ Denied"}")
        return granted
    }

    /**
     * Check if vibration permission is granted - Samsung A6 için eklendi
     */
    fun isVibrationPermissionGranted(context: Context): Boolean {
        val granted = ContextCompat.checkSelfPermission(
            context,
            Manifest.permission.VIBRATE
        ) == PackageManager.PERMISSION_GRANTED

        Log.d(TAG, "Vibration permission: ${if (granted) "✅ Granted" else "❌ Denied"}")
        return granted
    }

    /**
     * Check if all critical permissions are granted
     */
    fun areCriticalPermissionsGranted(context: Context): Boolean {
        val camera = isCameraPermissionGranted(context)
        val storage = isStoragePermissionGranted(context)
        val allGranted = camera && storage

        Log.d(TAG, "Critical permissions: ${if (allGranted) "✅ All granted" else "❌ Missing some"}")
        return allGranted
    }

    /**
     * Get list of missing permissions - Samsung A6 uyumlu
     */
    fun getMissingPermissions(context: Context): List<String> {
        val missingPermissions = mutableListOf<String>()

        // Camera permission
        if (!isCameraPermissionGranted(context)) {
            missingPermissions.add(Manifest.permission.CAMERA)
        }

        // Storage permission - Samsung A6 için uygun permission
        if (!isStoragePermissionGranted(context)) {
            val storagePermission = when {
                Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q -> {
                    Manifest.permission.READ_EXTERNAL_STORAGE
                }
                else -> {
                    Manifest.permission.WRITE_EXTERNAL_STORAGE
                }
            }
            missingPermissions.add(storagePermission)
        }

        // Vibration permission (Samsung A6 için önemli)
        if (!isVibrationPermissionGranted(context)) {
            missingPermissions.add(Manifest.permission.VIBRATE)
        }

        Log.d(TAG, "Missing permissions: ${missingPermissions.joinToString(", ")}")
        return missingPermissions
    }

    /**
     * Get Samsung A6 compatible permissions
     */
    fun getA6CompatiblePermissions(): Array<String> {
        return arrayOf(
            Manifest.permission.CAMERA,
            Manifest.permission.READ_EXTERNAL_STORAGE,
            Manifest.permission.VIBRATE,
            Manifest.permission.INTERNET,
            Manifest.permission.ACCESS_NETWORK_STATE
        )
    }

    /**
     * Request camera permission
     */
    fun requestCameraPermission(activity: Activity) {
        Log.d(TAG, "Requesting camera permission...")
        ActivityCompat.requestPermissions(
            activity,
            arrayOf(Manifest.permission.CAMERA),
            CAMERA_PERMISSION_REQUEST
        )
    }

    /**
     * Request storage permission - Samsung A6 uyumlu
     */
    fun requestStoragePermission(activity: Activity) {
        val permission = when {
            Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q -> {
                Manifest.permission.READ_EXTERNAL_STORAGE
            }
            else -> {
                Manifest.permission.WRITE_EXTERNAL_STORAGE
            }
        }

        Log.d(TAG, "Requesting storage permission: $permission")
        ActivityCompat.requestPermissions(
            activity,
            arrayOf(permission),
            STORAGE_PERMISSION_REQUEST
        )
    }

    /**
     * Request all missing permissions - Samsung A6 optimize
     */
    fun requestMissingPermissions(activity: Activity) {
        val missingPermissions = getMissingPermissions(activity)

        if (missingPermissions.isNotEmpty()) {
            Log.d(TAG, "Requesting ${missingPermissions.size} missing permissions")
            ActivityCompat.requestPermissions(
                activity,
                missingPermissions.toTypedArray(),
                ALL_PERMISSIONS_REQUEST
            )
        } else {
            Log.d(TAG, "✅ All permissions already granted")
        }
    }

    /**
     * Request essential permissions for Samsung A6
     */
    fun requestEssentialPermissionsA6(activity: Activity) {
        val essentialPermissions = arrayOf(
            Manifest.permission.CAMERA,
            Manifest.permission.READ_EXTERNAL_STORAGE,
            Manifest.permission.VIBRATE
        )

        val missingEssential = essentialPermissions.filter { permission ->
            ContextCompat.checkSelfPermission(activity, permission) != PackageManager.PERMISSION_GRANTED
        }

        if (missingEssential.isNotEmpty()) {
            Log.d(TAG, "Requesting essential A6 permissions: ${missingEssential.joinToString(", ")}")
            ActivityCompat.requestPermissions(
                activity,
                missingEssential.toTypedArray(),
                ALL_PERMISSIONS_REQUEST
            )
        }
    }

    /**
     * Check if permission was granted in onRequestPermissionsResult
     */
    fun isPermissionGranted(grantResults: IntArray, index: Int = 0): Boolean {
        val granted = grantResults.isNotEmpty() &&
                index < grantResults.size &&
                grantResults[index] == PackageManager.PERMISSION_GRANTED

        Log.d(TAG, "Permission at index $index: ${if (granted) "✅ Granted" else "❌ Denied"}")
        return granted
    }

    /**
     * Check if any permissions were granted
     */
    fun areAnyPermissionsGranted(grantResults: IntArray): Boolean {
        val anyGranted = grantResults.any { it == PackageManager.PERMISSION_GRANTED }
        Log.d(TAG, "Any permissions granted: ${if (anyGranted) "✅ Yes" else "❌ None"}")
        return anyGranted
    }

    /**
     * Check if all permissions were granted
     */
    fun areAllPermissionsGranted(grantResults: IntArray): Boolean {
        val allGranted = grantResults.isNotEmpty() &&
                grantResults.all { it == PackageManager.PERMISSION_GRANTED }

        Log.d(TAG, "All permissions granted: ${if (allGranted) "✅ Yes" else "❌ No"}")
        return allGranted
    }

    /**
     * Get permission status text for UI - Samsung A6 specific
     */
    fun getPermissionStatusText(context: Context): String {
        val cameraStatus = if (isCameraPermissionGranted(context)) "✅" else "❌"
        val storageStatus = if (isStoragePermissionGranted(context)) "✅" else "❌"
        val vibrationStatus = if (isVibrationPermissionGranted(context)) "✅" else "❌"

        val deviceInfo = "Samsung A6 (API ${Build.VERSION.SDK_INT})"

        return """
            📱 Cihaz: $deviceInfo
            📷 Kamera: $cameraStatus
            📁 Depolama: $storageStatus
            📳 Titreşim: $vibrationStatus
        """.trimIndent()
    }

    /**
     * Get detailed permission status for debugging
     */
    fun getDetailedPermissionStatus(context: Context): String {
        return """
            🔍 Samsung A6 Permission Durumu:
            
            📷 Kamera: ${if (isCameraPermissionGranted(context)) "✅ Aktif" else "❌ Gerekli"}
            📁 Depolama: ${if (isStoragePermissionGranted(context)) "✅ Aktif" else "❌ Gerekli"}
            📳 Titreşim: ${if (isVibrationPermissionGranted(context)) "✅ Aktif" else "❌ İsteğe bağlı"}
            📍 Konum: ${if (isLocationPermissionGranted(context)) "✅ Aktif" else "❌ İsteğe bağlı"}
            
            📱 Cihaz: ${Build.MANUFACTURER} ${Build.MODEL}
            🤖 Android: ${Build.VERSION.RELEASE} (API ${Build.VERSION.SDK_INT})
            
            ${if (areCriticalPermissionsGranted(context)) "✅ Tüm kritik izinler verildi" else "⚠️ Bazı izinler eksik"}
        """.trimIndent()
    }

    /**
     * Should show rationale for permission
     */
    fun shouldShowRationale(activity: Activity, permission: String): Boolean {
        val shouldShow = ActivityCompat.shouldShowRequestPermissionRationale(activity, permission)
        Log.d(TAG, "Should show rationale for $permission: $shouldShow")
        return shouldShow
    }

    /**
     * Get user-friendly permission name - Samsung A6 Türkçe
     */
    fun getPermissionName(permission: String): String {
        return when (permission) {
            Manifest.permission.CAMERA -> "Kamera"
            Manifest.permission.READ_EXTERNAL_STORAGE -> "Depolama Okuma"
            Manifest.permission.WRITE_EXTERNAL_STORAGE -> "Depolama Yazma"
            Manifest.permission.ACCESS_FINE_LOCATION -> "Hassas Konum"
            Manifest.permission.ACCESS_COARSE_LOCATION -> "Genel Konum"
            Manifest.permission.VIBRATE -> "Titreşim"
            Manifest.permission.WAKE_LOCK -> "Ekranı Açık Tutma"
            Manifest.permission.INTERNET -> "İnternet"
            Manifest.permission.ACCESS_NETWORK_STATE -> "Ağ Durumu"
            else -> permission.substringAfterLast(".")
        }
    }

    /**
     * Get permission description for Samsung A6 users
     */
    fun getPermissionDescription(permission: String): String {
        return when (permission) {
            Manifest.permission.CAMERA -> "QR kod okumak için kamera gerekli"
            Manifest.permission.READ_EXTERNAL_STORAGE -> "Fotoğrafları kaydetmek için depolama gerekli"
            Manifest.permission.WRITE_EXTERNAL_STORAGE -> "Dosya yazmak için depolama izni gerekli"
            Manifest.permission.VIBRATE -> "Barkod okununca titreşim için gerekli"
            Manifest.permission.INTERNET -> "Sunucu bağlantısı için gerekli"
            else -> "Bu özellik için ${getPermissionName(permission)} izni gerekli"
        }
    }

    /**
     * Check Samsung A6 specific compatibility
     */
    fun checkA6Compatibility(context: Context): Boolean {
        val hasCamera = context.packageManager.hasSystemFeature(PackageManager.FEATURE_CAMERA)
        val hasAutofocus = context.packageManager.hasSystemFeature(PackageManager.FEATURE_CAMERA_AUTOFOCUS)
        val apiLevel = Build.VERSION.SDK_INT

        val compatible = hasCamera && apiLevel >= 24 // Samsung A6 minimum API

        Log.d(TAG, """
            Samsung A6 Compatibility Check:
            📷 Camera: $hasCamera
            🎯 Autofocus: $hasAutofocus  
            🤖 API Level: $apiLevel (min: 24)
            ✅ Compatible: $compatible
        """.trimIndent())

        return compatible
    }
}