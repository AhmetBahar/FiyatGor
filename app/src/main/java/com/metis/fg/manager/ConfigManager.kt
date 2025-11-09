package com.metis.fg.manager

import android.content.Context
import android.util.Log
import org.json.JSONObject
import java.io.File

/**
 * ConfigManager - Simple JSON configuration manager for FG
 */
class ConfigManager private constructor(private val context: Context) {

    companion object {
        private var instance: ConfigManager? = null
        private const val SETTINGS_FILE = "settings.json"
        private const val TAG = "ConfigManager"

        fun getInstance(context: Context): ConfigManager {
            if (instance == null) {
                instance = ConfigManager(context.applicationContext)
            }
            return instance!!
        }
    }

    fun reloadConfiguration(): Boolean {
        return try {
            loadConfiguration()
            true
        } catch (e: Exception) {
            Log.e(TAG, "Error reloading configuration", e)
            false
        }
    }

    private var config: JSONObject = JSONObject()

    init {
        loadConfiguration()
    }

    /**
     * Load configuration from settings.json
     */
    public fun loadConfiguration() {
        try {
            val settingsFile = File(context.filesDir, SETTINGS_FILE)
            if (settingsFile.exists()) {
                val jsonString = settingsFile.readText()
                config = JSONObject(jsonString)
                Log.i(TAG, "Configuration loaded successfully")
            } else {
                createDefaultConfiguration()
                Log.i(TAG, "Default configuration created")
            }
        } catch (e: Exception) {
            Log.e(TAG, "Error loading configuration", e)
            createDefaultConfiguration()
        }
    }

    /**
     * Create default configuration
     */
    private fun createDefaultConfiguration() {
        config = JSONObject().apply {
            // App info
            put("app_version", "1.0.0")
            put("created_date", System.currentTimeMillis())
            put("device_model", android.os.Build.MODEL)
            put("android_version", android.os.Build.VERSION.RELEASE)

            // API settings
            put("api_url", "")
            put("api_key", "")

            // DİA Web Servis Settings
            put("dia_enabled", false)
            put("dia_base_url", "")  // DİA sunucu adresi (örn: http://192.168.1.100:8080/dia/webservice)
            put("dia_api_key", "")   // DİA API Key (xxxxx-xxxxx-xxxx-xxxx)
            put("dia_username", "ws")
            put("dia_password", "ws")
            put("dia_firma_kodu", "001")
            put("dia_donem_kodu", "2024")
            put("dia_session_id", "")
            put("dia_session_expiry", 0L)
            put("dia_auto_sync", false)
            put("dia_sync_interval", 60) // dakika

            // Display settings
            put("font_size", 16)
            put("show_price", true)
            put("show_barcode", true)
            put("show_description", false)
            put("background_color", "#FFFFFF")
            put("text_color", "#000000")

            // App settings
            put("auto_start", true)
            put("sound_enabled", true)
            put("screen_timeout", 5)

            // Data
            put("products", "")
            put("product_count", 0)
            put("last_update", "")
        }
        saveConfiguration()
    }

    /**
     * Save configuration to file
     */
    fun saveConfiguration(): Boolean {
        return try {
            val settingsFile = File(context.filesDir, SETTINGS_FILE)
            settingsFile.writeText(config.toString(2)) // Pretty print
            Log.i(TAG, "Configuration saved successfully")
            true
        } catch (e: Exception) {
            Log.e(TAG, "Error saving configuration", e)
            false
        }
    }

    /**
     * Get setting value with type safety
     */
    fun getSetting(key: String, defaultValue: Any): Any {
        return try {
            when (defaultValue) {
                is String -> config.optString(key, defaultValue)
                is Int -> config.optInt(key, defaultValue)
                is Boolean -> config.optBoolean(key, defaultValue)
                is Double -> config.optDouble(key, defaultValue)
                is Long -> config.optLong(key, defaultValue)
                else -> config.opt(key) ?: defaultValue
            }
        } catch (e: Exception) {
            Log.e(TAG, "Error getting setting $key", e)
            defaultValue
        }
    }

    /**
     * Set setting value
     */
    fun setSetting(key: String, value: Any): Boolean {
        return try {
            config.put(key, value)
            saveConfiguration()
        } catch (e: Exception) {
            Log.e(TAG, "Error setting $key", e)
            false
        }
    }

    /**
     * Get multiple settings as map
     */
    fun getSettings(keys: List<String>): Map<String, Any?> {
        val result = mutableMapOf<String, Any?>()
        keys.forEach { key ->
            result[key] = config.opt(key)
        }
        return result
    }

    /**
     * Set multiple settings
     */
    fun setSettings(settings: Map<String, Any>): Boolean {
        return try {
            settings.forEach { (key, value) ->
                config.put(key, value)
            }
            saveConfiguration()
        } catch (e: Exception) {
            Log.e(TAG, "Error setting multiple settings", e)
            false
        }
    }

    /**
     * Check if setting exists
     */
    fun hasSetting(key: String): Boolean {
        return config.has(key)
    }

    /**
     * Remove setting
     */
    fun removeSetting(key: String): Boolean {
        return try {
            config.remove(key)
            saveConfiguration()
        } catch (e: Exception) {
            Log.e(TAG, "Error removing setting $key", e)
            false
        }
    }

    /**
     * Get all configuration as JSON
     */
    fun getAllConfiguration(): JSONObject {
        return JSONObject(config.toString())
    }

    /**
     * Import configuration from JSON string
     */
    fun importConfiguration(jsonString: String): Boolean {
        return try {
            config = JSONObject(jsonString)
            saveConfiguration()
        } catch (e: Exception) {
            Log.e(TAG, "Error importing configuration", e)
            false
        }
    }

    /**
     * Export configuration as JSON string
     */
    fun exportConfiguration(): String {
        return config.toString(2)
    }

    /**
     * Reset to default configuration
     */
    fun resetToDefaults(): Boolean {
        return try {
            val settingsFile = File(context.filesDir, SETTINGS_FILE)
            if (settingsFile.exists()) {
                settingsFile.delete()
            }
            createDefaultConfiguration()
            Log.i(TAG, "Configuration reset to defaults")
            true
        } catch (e: Exception) {
            Log.e(TAG, "Error resetting configuration", e)
            false
        }
    }

    // ==================== DİA Web Servis Helper Methods ====================

    /**
     * DİA ayarlarını al
     */
    fun getDiaSettings(): Map<String, Any> {
        return mapOf(
            "enabled" to config.optBoolean("dia_enabled", false),
            "base_url" to config.optString("dia_base_url", ""),
            "api_key" to config.optString("dia_api_key", ""),
            "username" to config.optString("dia_username", "ws"),
            "password" to config.optString("dia_password", "ws"),
            "firma_kodu" to config.optString("dia_firma_kodu", "001"),
            "donem_kodu" to config.optString("dia_donem_kodu", "2024"),
            "session_id" to config.optString("dia_session_id", ""),
            "session_expiry" to config.optLong("dia_session_expiry", 0L),
            "auto_sync" to config.optBoolean("dia_auto_sync", false),
            "sync_interval" to config.optInt("dia_sync_interval", 60)
        )
    }

    /**
     * DİA ayarlarını güncelle
     */
    fun updateDiaSettings(
        baseUrl: String? = null,
        apiKey: String? = null,
        firmaKodu: String? = null,
        donemKodu: String? = null,
        enabled: Boolean? = null
    ): Boolean {
        return try {
            baseUrl?.let { config.put("dia_base_url", it) }
            apiKey?.let { config.put("dia_api_key", it) }
            firmaKodu?.let { config.put("dia_firma_kodu", it) }
            donemKodu?.let { config.put("dia_donem_kodu", it) }
            enabled?.let { config.put("dia_enabled", it) }
            saveConfiguration()
        } catch (e: Exception) {
            Log.e(TAG, "Error updating DIA settings", e)
            false
        }
    }

    /**
     * DİA session bilgisini kaydet
     */
    fun saveDiaSession(sessionId: String, expiryTime: Long): Boolean {
        return try {
            config.put("dia_session_id", sessionId)
            config.put("dia_session_expiry", expiryTime)
            saveConfiguration()
        } catch (e: Exception) {
            Log.e(TAG, "Error saving DIA session", e)
            false
        }
    }

    /**
     * DİA session temizle
     */
    fun clearDiaSession(): Boolean {
        return try {
            config.put("dia_session_id", "")
            config.put("dia_session_expiry", 0L)
            saveConfiguration()
        } catch (e: Exception) {
            Log.e(TAG, "Error clearing DIA session", e)
            false
        }
    }

    /**
     * DİA aktif mi?
     */
    fun isDiaEnabled(): Boolean {
        return config.optBoolean("dia_enabled", false) &&
                config.optString("dia_base_url", "").isNotEmpty() &&
                config.optString("dia_api_key", "").isNotEmpty()
    }

    /**
     * Get configuration file info
     */
    fun getConfigurationInfo(): String {
        return try {
            val settingsFile = File(context.filesDir, SETTINGS_FILE)
            if (settingsFile.exists()) {
                val lastModified = java.text.SimpleDateFormat("dd.MM.yyyy HH:mm", java.util.Locale.getDefault())
                    .format(java.util.Date(settingsFile.lastModified()))
                val size = settingsFile.length()

                """
                📄 Configuration File Info:
                📁 File: ${settingsFile.name}
                📏 Size: ${size} bytes
                📅 Last Modified: $lastModified
                📊 Settings Count: ${config.length()}
                📱 Device: ${android.os.Build.MODEL}
                🤖 Android: ${android.os.Build.VERSION.RELEASE}
                """.trimIndent()
            } else {
                "❌ Configuration file not found"
            }
        } catch (e: Exception) {
            "❌ Error getting configuration info: ${e.message}"
        }
    }
}