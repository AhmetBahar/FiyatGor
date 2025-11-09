package com.metis.fg

import android.content.Context
import android.provider.Settings
import android.os.Build
import android.util.Log
import org.json.JSONObject
import okhttp3.*
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.RequestBody.Companion.toRequestBody
import kotlinx.coroutines.*
import java.io.File
import java.security.MessageDigest
import java.util.regex.Pattern

class LicenseManager(private val context: Context) {

    private val httpClient = OkHttpClient.Builder()
        .connectTimeout(10, java.util.concurrent.TimeUnit.SECONDS)
        .readTimeout(15, java.util.concurrent.TimeUnit.SECONDS)
        .build()

    companion object {
        private const val LICENSE_FILE = "license.json"
        private const val TAG = "LicenseManager"

        // Backend URL - Kendi sunucunuza göre değiştirin
        private const val LICENSE_API_BASE = "https://your-license-server.com/api"

        // Offline backup server (test için)
        private const val BACKUP_LICENSE_API = "https://api.metis-fg.com/license"

        // Lisans formatı: MFG-XXXX-XXXX-XXXX
        private val LICENSE_PATTERN = Pattern.compile("^MFG-[A-Z0-9]{4}-[A-Z0-9]{4}-[A-Z0-9]{4}$")
    }

    // Güçlü hardware tabanlı cihaz anahtarı oluştur
    fun generateDeviceKey(): String {
        return try {
            Log.d(TAG, "Basit device key oluşturuluyor...")

            // 1. Android ID (her cihazda benzersiz)
            val androidId = Settings.Secure.getString(context.contentResolver, Settings.Secure.ANDROID_ID) ?: "UNKNOWN"

            // 2. CPU bilgileri (en güvenilir benzersiz bilgi)
            val cpuInfo = getCpuInfoSimple()

            // 3. Temel cihaz bilgileri (garantili)
            val manufacturer = Build.MANUFACTURER ?: "UNKNOWN"
            val model = Build.MODEL ?: "UNKNOWN"
            val hardware = Build.HARDWARE ?: "UNKNOWN"
            val board = Build.BOARD ?: "UNKNOWN"

            // Basit device string
            val deviceString = "AID:$androidId|CPU:$cpuInfo|MFG:$manufacturer|MDL:$model|HW:$hardware|BRD:$board|SDK:${Build.VERSION.SDK_INT}"

            Log.d(TAG, "Device string: ${deviceString.take(80)}...")

            // SHA-256 hash
            val digest = MessageDigest.getInstance("SHA-256")
            val hashBytes = digest.digest(deviceString.toByteArray())

            val deviceKey = hashBytes.joinToString("") { "%02x".format(it) }
                .take(16)
                .uppercase()

            Log.d(TAG, "✅ Device key oluşturuldu: $deviceKey")
            return deviceKey

        } catch (e: Exception) {
            Log.e(TAG, "❌ Device key hatası, fallback kullanılıyor", e)
            createSimpleFallbackKey()
        }
    }

    // Basitleştirilmiş CPU bilgisi alma
    private fun getCpuInfoSimple(): String {
        return try {
            val process = Runtime.getRuntime().exec("cat /proc/cpuinfo")
            val reader = process.inputStream.bufferedReader()
            var cpuImplementer = ""
            var cpuPart = ""
            var hardware = ""

            reader.forEachLine { line ->
                when {
                    line.contains("CPU implementer") -> cpuImplementer = line.substringAfter(":").trim()
                    line.contains("CPU part") -> cpuPart = line.substringAfter(":").trim()
                    line.startsWith("Hardware") -> hardware = line.substringAfter(":").trim()
                }
            }
            reader.close()

            val cpuInfo = "IMPL:$cpuImplementer|PART:$cpuPart|HW:$hardware".take(50)

            if (cpuInfo.length > 10) {
                Log.d(TAG, "✅ CPU bilgisi alındı: $cpuInfo")
                cpuInfo
            } else {
                throw Exception("CPU info yetersiz")
            }

        } catch (e: Exception) {
            Log.w(TAG, "CPU info alınamadı, fallback kullanılıyor: ${e.message}")
            "CPU_FB_${Build.HARDWARE}_${Build.BOARD}".take(30)
        }
    }

    // Basit fallback key
    private fun createSimpleFallbackKey(): String {
        return try {
            val androidId = Settings.Secure.getString(context.contentResolver, Settings.Secure.ANDROID_ID) ?: "FALLBACK"
            val model = Build.MODEL
            val hardware = Build.HARDWARE

            val fallbackString = "${androidId}_${model}_${hardware}"
            val digest = MessageDigest.getInstance("SHA-256")
            val hashBytes = digest.digest(fallbackString.toByteArray())

            hashBytes.joinToString("") { "%02x".format(it) }.take(16).uppercase()
        } catch (e: Exception) {
            Log.e(TAG, "Fallback key bile oluşturulamadı", e)
            "EMG${System.currentTimeMillis().toString().takeLast(12)}"
        }
    }
    // CPU bilgilerini /proc/cpuinfo'dan oku
    private fun getCpuInfo(): String {
        return try {
            val process = Runtime.getRuntime().exec("cat /proc/cpuinfo")
            val reader = process.inputStream.bufferedReader()
            val cpuInfo = StringBuilder()

            reader.forEachLine { line ->
                when {
                    line.startsWith("Processor") -> cpuInfo.append("PROC:${line.substringAfter(":").trim()}|")
                    line.startsWith("Hardware") -> cpuInfo.append("HW:${line.substringAfter(":").trim()}|")
                    line.startsWith("Revision") -> cpuInfo.append("REV:${line.substringAfter(":").trim()}|")
                    line.startsWith("Serial") -> cpuInfo.append("SER:${line.substringAfter(":").trim()}|")
                    line.contains("CPU implementer") -> cpuInfo.append("IMPL:${line.substringAfter(":").trim()}|")
                    line.contains("CPU architecture") -> cpuInfo.append("ARCH:${line.substringAfter(":").trim()}|")
                    line.contains("CPU part") -> cpuInfo.append("PART:${line.substringAfter(":").trim()}|")
                }
            }
            reader.close()

            // CPU info çok uzunsa kısalt
            val result = cpuInfo.toString().take(100)
            Log.d(TAG, "CPU Info: $result")
            result

        } catch (e: Exception) {
            Log.w(TAG, "CPU info okunamadı: ${e.message}")
            "CPU_UNKNOWN"
        }
    }

    // Hardware Serial numarasını al (API 26+ için dikkat)
    private fun getHardwareSerial(): String {
        return try {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                // API 26+ için READ_PHONE_STATE izni gerekli
                try {
                    Build.getSerial()
                } catch (e: SecurityException) {
                    // İzin yoksa ANDROID_ID kullan
                    Log.w(TAG, "Serial okuma izni yok, ANDROID_ID kullanılıyor")
                    Settings.Secure.getString(context.contentResolver, Settings.Secure.ANDROID_ID)
                }
            } else {
                // API 25 ve altı için BUILD.SERIAL direkt kullanılabilir
                @Suppress("DEPRECATION")
                Build.SERIAL ?: "UNKNOWN"
            }
        } catch (e: Exception) {
            Log.w(TAG, "Hardware serial okunamadı: ${e.message}")
            "SERIAL_UNKNOWN"
        }
    }

    // MAC Address al (WiFi veya Bluetooth)
    private fun getMacAddress(): String {
        return try {
            // API 23+ için MAC adresi randomize edilir, ama yine de bir benzersizlik sağlar
            val wifiManager = context.applicationContext.getSystemService(Context.WIFI_SERVICE) as? android.net.wifi.WifiManager

            if (wifiManager != null) {
                val wifiInfo = wifiManager.connectionInfo
                val macAddress = wifiInfo?.macAddress

                if (!macAddress.isNullOrEmpty() && macAddress != "02:00:00:00:00:00") {
                    Log.d(TAG, "WiFi MAC: ${macAddress.take(8)}...")
                    return macAddress
                }
            }

            // WiFi MAC alınamazsa, Bluetooth MAC dene
            try {
                val bluetoothAdapter = android.bluetooth.BluetoothAdapter.getDefaultAdapter()
                val btMac = bluetoothAdapter?.address
                if (!btMac.isNullOrEmpty() && btMac != "02:00:00:00:00:00") {
                    Log.d(TAG, "Bluetooth MAC: ${btMac.take(8)}...")
                    return btMac
                }
            } catch (e: Exception) {
                Log.w(TAG, "Bluetooth MAC okunamadı: ${e.message}")
            }

            // Her ikisi de başarısızsa, NetworkInterface'den dene
            val networkInterfaces = java.util.Collections.list(java.net.NetworkInterface.getNetworkInterfaces())
            for (netInterface in networkInterfaces) {
                if (netInterface.name.equals("wlan0", ignoreCase = true)) {
                    val macBytes = netInterface.hardwareAddress
                    if (macBytes != null && macBytes.isNotEmpty()) {
                        val mac = macBytes.joinToString(":") { "%02x".format(it) }
                        if (mac != "02:00:00:00:00:00") {
                            Log.d(TAG, "Network MAC: ${mac.take(8)}...")
                            return mac
                        }
                    }
                }
            }

            "MAC_UNKNOWN"

        } catch (e: Exception) {
            Log.w(TAG, "MAC address okunamadı: ${e.message}")
            "MAC_ERROR"
        }
    }

    // HYBRID: Lisans durumunu kontrol et (Online + Offline)
    suspend fun checkLicenseStatus(): LicenseStatus {
        return withContext(Dispatchers.IO) {
            try {
                val licenseFile = File(context.filesDir, LICENSE_FILE)

                if (!licenseFile.exists()) {
                    Log.d(TAG, "Lisans dosyası bulunamadı")
                    return@withContext LicenseStatus.NOT_ACTIVATED
                }

                val licenseData = JSONObject(licenseFile.readText())
                val deviceKey = generateDeviceKey()
                val savedDeviceKey = licenseData.optString("device_key", "")

                // Cihaz değişti mi kontrol et
                if (savedDeviceKey != deviceKey) {
                    Log.w(TAG, "Cihaz anahtarı uyuşmuyor - lisans geçersiz")
                    return@withContext LicenseStatus.INVALID_DEVICE
                }

                val activationCode = licenseData.optString("activation_code", "")
                val activatedTime = licenseData.optLong("activated_time", 0)

                if (activationCode.isEmpty()) {
                    return@withContext LicenseStatus.NOT_ACTIVATED
                }

                // Offline format kontrolü
                if (!isValidLicenseFormat(activationCode)) {
                    Log.w(TAG, "Lisans format kontrolü başarısız: $activationCode")
                    return@withContext LicenseStatus.INVALID
                }

                // Online doğrulama dene (7 günde bir)
                val lastVerified = licenseData.optLong("last_verified", 0)
                val now = System.currentTimeMillis()
                val verificationInterval = 7 * 24 * 60 * 60 * 1000L // 7 gün

                if (now - lastVerified > verificationInterval) {
                    Log.d(TAG, "Online doğrulama zamanı geldi")

                    val onlineValid = verifyLicenseOnline(activationCode, deviceKey)
                    if (onlineValid) {
                        // Online doğrulama başarılı - timestamp güncelle
                        licenseData.put("last_verified", now)
                        licenseData.put("last_verification_method", "online")
                        licenseFile.writeText(licenseData.toString(4))
                        Log.d(TAG, "Online doğrulama başarılı")
                        return@withContext LicenseStatus.VALID
                    } else {
                        // Online doğrulama başarısız - offline fallback
                        Log.w(TAG, "Online doğrulama başarısız, offline moda geçiliyor")
                        licenseData.put("last_verification_method", "offline_fallback")
                        licenseFile.writeText(licenseData.toString(4))
                    }
                }

                // Offline validasyon (her zaman çalışır)
                val isActive = licenseData.optBoolean("is_active", true)
                if (!isActive) {
                    Log.w(TAG, "Lisans deaktif durumda")
                    return@withContext LicenseStatus.INVALID
                }

                Log.d(TAG, "Offline lisans kontrolü başarılı")
                return@withContext LicenseStatus.VALID

            } catch (e: Exception) {
                Log.e(TAG, "Lisans kontrol hatası", e)
                return@withContext LicenseStatus.ERROR
            }
        }
    }

    // HYBRID: Otomatik aktivasyon (Online önce, offline fallback)
    suspend fun autoActivate(): ActivationResult {
        return withContext(Dispatchers.IO) {
            try {
                val deviceKey = generateDeviceKey()

                // Önce mevcut lisansı kontrol et
                val licenseStatus = checkLicenseStatus()
                if (licenseStatus == LicenseStatus.VALID) {
                    Log.d(TAG, "Mevcut lisans zaten geçerli")
                    return@withContext ActivationResult.DEVICE_ALREADY_REGISTERED
                }

                // Online otomatik aktivasyon dene
                Log.d(TAG, "Online otomatik aktivasyon deneniyor...")
                val onlineResult = tryOnlineAutoActivation(deviceKey)

                if (onlineResult == ActivationResult.SUCCESS ||
                    onlineResult == ActivationResult.DEVICE_ALREADY_REGISTERED) {
                    return@withContext onlineResult
                }

                // Online başarısızsa offline kontrol
                Log.d(TAG, "Online aktivasyon başarısız, offline kontrolü yapılıyor")
                return@withContext ActivationResult.ACTIVATION_FAILED

            } catch (e: Exception) {
                Log.e(TAG, "Otomatik aktivasyon hatası", e)
                return@withContext ActivationResult.NETWORK_ERROR
            }
        }
    }

    // Online otomatik aktivasyon denemesi
    private suspend fun tryOnlineAutoActivation(deviceKey: String): ActivationResult {
        return try {
            val requestJson = JSONObject().apply {
                put("device_key", deviceKey)
                put("device_info", getDeviceInfo())
                put("auto_activation", true)
            }

            val requestBody = requestJson.toString()
                .toRequestBody("application/json".toMediaType())

            // Önce ana server'ı dene
            var apiUrl = LICENSE_API_BASE
            var request = Request.Builder()
                .url("$apiUrl/activate")
                .post(requestBody)
                .addHeader("Content-Type", "application/json")
                .build()

            var response = try {
                httpClient.newCall(request).execute()
            } catch (e: Exception) {
                Log.w(TAG, "Ana server bağlantı hatası: ${e.message}")
                // Backup server'ı dene
                apiUrl = BACKUP_LICENSE_API
                request = Request.Builder()
                    .url("$apiUrl/activate")
                    .post(requestBody)
                    .addHeader("Content-Type", "application/json")
                    .build()
                httpClient.newCall(request).execute()
            }

            val responseBody = response.body?.string() ?: ""

            if (response.isSuccessful) {
                val responseJson = JSONObject(responseBody)
                val success = responseJson.optBoolean("success", false)

                if (success) {
                    val activationCode = responseJson.optString("activation_code", "")
                    saveLicenseData(activationCode, deviceKey, "online_auto")
                    Log.d(TAG, "Online otomatik aktivasyon başarılı: $activationCode")
                    return ActivationResult.SUCCESS
                } else {
                    val errorCode = responseJson.optString("error_code", "")
                    Log.w(TAG, "Online otomatik aktivasyon başarısız: $errorCode")

                    return when (errorCode) {
                        "DEVICE_ALREADY_REGISTERED" -> ActivationResult.DEVICE_ALREADY_REGISTERED
                        "DEVICE_BLOCKED" -> ActivationResult.DEVICE_BLOCKED
                        else -> ActivationResult.ACTIVATION_FAILED
                    }
                }
            } else {
                Log.e(TAG, "HTTP hatası: ${response.code}")
                return ActivationResult.NETWORK_ERROR
            }

        } catch (e: Exception) {
            Log.e(TAG, "Online aktivasyon hatası", e)
            ActivationResult.NETWORK_ERROR
        }
    }

    // HYBRID: Manuel aktivasyon kodu ile aktivasyon (Online + Offline)
    suspend fun activateWithCode(activationCode: String): ActivationResult {
        return withContext(Dispatchers.IO) {
            try {
                Log.d(TAG, "Manuel aktivasyon başlatıldı: $activationCode")

                val deviceKey = generateDeviceKey()

                // Önce format kontrolü
                if (!isValidLicenseFormat(activationCode)) {
                    Log.w(TAG, "Geçersiz lisans formatı: $activationCode")
                    return@withContext ActivationResult.INVALID_CODE
                }

                // Online doğrulama dene
                Log.d(TAG, "Online manuel aktivasyon deneniyor...")
                val onlineResult = tryOnlineManualActivation(activationCode, deviceKey)

                if (onlineResult == ActivationResult.SUCCESS) {
                    return@withContext onlineResult
                }

                // Online başarısızsa offline aktivasyon
                Log.d(TAG, "Online aktivasyon başarısız, offline aktivasyon deneniyor")

                val offlineValid = validateLicenseOffline(activationCode, deviceKey)
                if (offlineValid) {
                    saveLicenseData(activationCode, deviceKey, "offline_manual")
                    Log.d(TAG, "Offline manuel aktivasyon başarılı")
                    return@withContext ActivationResult.SUCCESS
                } else {
                    Log.w(TAG, "Offline aktivasyon başarısız")
                    return@withContext when (onlineResult) {
                        ActivationResult.INVALID_CODE -> ActivationResult.INVALID_CODE
                        ActivationResult.DEVICE_MISMATCH -> ActivationResult.DEVICE_MISMATCH
                        ActivationResult.CODE_EXPIRED -> ActivationResult.CODE_EXPIRED
                        else -> ActivationResult.ACTIVATION_FAILED
                    }
                }

            } catch (e: Exception) {
                Log.e(TAG, "Manuel aktivasyon hatası", e)
                return@withContext ActivationResult.ACTIVATION_FAILED
            }
        }
    }

    // Online manuel aktivasyon denemesi
    private suspend fun tryOnlineManualActivation(activationCode: String, deviceKey: String): ActivationResult {
        return try {
            val requestJson = JSONObject().apply {
                put("activation_code", activationCode)
                put("device_key", deviceKey)
                put("device_info", getDeviceInfo())
                put("auto_activation", false)
            }

            val requestBody = requestJson.toString()
                .toRequestBody("application/json".toMediaType())

            // Önce ana server'ı dene
            var apiUrl = LICENSE_API_BASE
            var request = Request.Builder()
                .url("$apiUrl/activate")
                .post(requestBody)
                .addHeader("Content-Type", "application/json")
                .build()

            var response = try {
                httpClient.newCall(request).execute()
            } catch (e: Exception) {
                Log.w(TAG, "Ana server bağlantı hatası: ${e.message}")
                // Backup server'ı dene
                apiUrl = BACKUP_LICENSE_API
                request = Request.Builder()
                    .url("$apiUrl/activate")
                    .post(requestBody)
                    .addHeader("Content-Type", "application/json")
                    .build()
                httpClient.newCall(request).execute()
            }

            val responseBody = response.body?.string() ?: ""

            if (response.isSuccessful) {
                val responseJson = JSONObject(responseBody)
                val success = responseJson.optBoolean("success", false)

                if (success) {
                    saveLicenseData(activationCode, deviceKey, "online_manual")
                    Log.d(TAG, "Online manuel aktivasyon başarılı")
                    return ActivationResult.SUCCESS
                } else {
                    val errorCode = responseJson.optString("error_code", "")
                    return when (errorCode) {
                        "INVALID_CODE" -> ActivationResult.INVALID_CODE
                        "CODE_EXPIRED" -> ActivationResult.CODE_EXPIRED
                        "DEVICE_MISMATCH" -> ActivationResult.DEVICE_MISMATCH
                        else -> ActivationResult.ACTIVATION_FAILED
                    }
                }
            } else {
                return ActivationResult.NETWORK_ERROR
            }

        } catch (e: Exception) {
            Log.e(TAG, "Online manuel aktivasyon hatası", e)
            ActivationResult.NETWORK_ERROR
        }
    }

    // Online lisans doğrulaması
    private suspend fun verifyLicenseOnline(activationCode: String, deviceKey: String): Boolean {
        return try {
            val requestJson = JSONObject().apply {
                put("activation_code", activationCode)
                put("device_key", deviceKey)
            }

            val requestBody = requestJson.toString()
                .toRequestBody("application/json".toMediaType())

            // Önce ana server'ı dene
            var apiUrl = LICENSE_API_BASE
            var request = Request.Builder()
                .url("$apiUrl/verify")
                .post(requestBody)
                .addHeader("Content-Type", "application/json")
                .build()

            var response = try {
                httpClient.newCall(request).execute()
            } catch (e: Exception) {
                Log.w(TAG, "Ana server doğrulama hatası: ${e.message}")
                // Backup server'ı dene
                apiUrl = BACKUP_LICENSE_API
                request = Request.Builder()
                    .url("$apiUrl/verify")
                    .post(requestBody)
                    .addHeader("Content-Type", "application/json")
                    .build()
                httpClient.newCall(request).execute()
            }

            if (response.isSuccessful) {
                val responseBody = response.body?.string() ?: ""
                val responseJson = JSONObject(responseBody)
                responseJson.optBoolean("valid", false)
            } else {
                false
            }
        } catch (e: Exception) {
            Log.e(TAG, "Online doğrulama hatası", e)
            false
        }
    }

    // Offline lisans formatı kontrolü
    private fun isValidLicenseFormat(licenseCode: String): Boolean {
        return LICENSE_PATTERN.matcher(licenseCode).matches()
    }

    // Offline lisans doğrulaması (Basit format kontrolü)
    private fun validateLicenseOffline(licenseCode: String, deviceKey: String): Boolean {
        return try {
            // Format kontrolü - tüm MFG formatındaki kodları kabul et
            isValidLicenseFormat(licenseCode)
        } catch (e: Exception) {
            Log.e(TAG, "Offline doğrulama hatası", e)
            false
        }
    }

    // Lisans verilerini kaydet
    private fun saveLicenseData(activationCode: String, deviceKey: String, activationMethod: String = "unknown") {
        try {
            val licenseFile = File(context.filesDir, LICENSE_FILE)

            val licenseData = JSONObject().apply {
                put("device_key", deviceKey)
                put("activation_code", activationCode)
                put("activated_time", System.currentTimeMillis())
                put("last_verified", System.currentTimeMillis())
                put("is_active", true)
                put("license_type", "permanent")
                put("activation_method", activationMethod)
                put("app_version", getAppVersion())
            }

            licenseFile.writeText(licenseData.toString(4))
            Log.d(TAG, "Lisans verileri kaydedildi ($activationMethod)")

        } catch (e: Exception) {
            Log.e(TAG, "Lisans kaydetme hatası", e)
        }
    }

    // Cihaz bilgilerini al
    private fun getDeviceInfo(): JSONObject {
        return JSONObject().apply {
            put("manufacturer", Build.MANUFACTURER)
            put("model", Build.MODEL)
            put("android_version", Build.VERSION.RELEASE)
            put("api_level", Build.VERSION.SDK_INT)
        }
    }

    // Uygulama versiyonunu al
    private fun getAppVersion(): String {
        return try {
            val packageInfo = context.packageManager.getPackageInfo(context.packageName, 0)
            packageInfo.versionName ?: "unknown"
        } catch (e: Exception) {
            "unknown"
        }
    }

    // Lisans bilgilerini al
    fun getLicenseInfo(): LicenseInfo? {
        return try {
            val licenseFile = File(context.filesDir, LICENSE_FILE)
            if (!licenseFile.exists()) return null

            val licenseData = JSONObject(licenseFile.readText())

            LicenseInfo(
                deviceKey = licenseData.optString("device_key"),
                activationCode = licenseData.optString("activation_code"),
                activatedTime = licenseData.optLong("activated_time"),
                lastVerified = licenseData.optLong("last_verified"),
                activationMethod = licenseData.optString("activation_method", "unknown"),
                licenseType = licenseData.optString("license_type", "permanent")
            )
        } catch (e: Exception) {
            Log.e(TAG, "Lisans bilgisi okuma hatası", e)
            null
        }
    }

    // Lisansı temizle
    fun clearLicense() {
        try {
            val licenseFile = File(context.filesDir, LICENSE_FILE)
            if (licenseFile.exists()) {
                licenseFile.delete()
                Log.d(TAG, "Lisans temizlendi")
            }
        } catch (e: Exception) {
            Log.e(TAG, "Lisans temizleme hatası", e)
        }
    }
}

// Basit enum'lar
enum class LicenseStatus {
    VALID,
    NOT_ACTIVATED,
    INVALID_DEVICE,
    INVALID,
    ERROR
}

enum class ActivationResult {
    SUCCESS,
    INVALID_CODE,
    CODE_EXPIRED,
    DEVICE_MISMATCH,
    DEVICE_ALREADY_REGISTERED,
    DEVICE_BLOCKED,
    ACTIVATION_FAILED,
    NETWORK_ERROR
}

// Güncellenmiş lisans bilgisi
data class LicenseInfo(
    val deviceKey: String,
    val activationCode: String,
    val activatedTime: Long,
    val lastVerified: Long,
    val activationMethod: String,
    val licenseType: String
) {
    fun getActivatedDateString(): String {
        return java.text.SimpleDateFormat("dd/MM/yyyy HH:mm", java.util.Locale.getDefault())
            .format(java.util.Date(activatedTime))
    }

    fun getLastVerifiedString(): String {
        return java.text.SimpleDateFormat("dd/MM/yyyy HH:mm", java.util.Locale.getDefault())
            .format(java.util.Date(lastVerified))
    }

    fun getActivationMethodDisplay(): String {
        return when (activationMethod) {
            "online_auto" -> "🌐 Online Otomatik"
            "online_manual" -> "🌐 Online Manuel"
            "offline_manual" -> "📱 Offline Manuel"
            "offline_fallback" -> "📱 Offline Fallback"
            else -> "❓ Bilinmeyen"
        }
    }
}