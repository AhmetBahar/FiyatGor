package com.metis.fg

import android.os.Bundle
import android.util.Log
import android.widget.Toast
import androidx.appcompat.app.AppCompatActivity
import com.metis.fg.databinding.ActivitySettingsBinding
import org.json.JSONObject
import java.io.File

class SettingsActivity : AppCompatActivity() {

    // Samsung A6 için type-safe DataBinding
    private lateinit var binding: ActivitySettingsBinding

    // Default settings
    private var displayDuration = 5000L // 5 seconds
    private var scanCooldown = 2000L // 2 seconds
    private var backendUrl = "http://192.168.1.100:5000"
    private var autoReturnEnabled = true
    private var vibrationEnabled = true
    private var soundEnabled = false
    private var scannerType = "camera" // "camera" or "hardware"

    companion object {
        private const val TAG = "SettingsActivity"
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        // Samsung A6 için ViewBinding - DataBinding yerine daha güvenli
        binding = ActivitySettingsBinding.inflate(layoutInflater)
        setContentView(binding.root)

        setupViews()
        loadSettings()
        updateUI()
    }

    private fun setupViews() {
        // Toolbar
        setSupportActionBar(binding.toolbar)
        supportActionBar?.setDisplayHomeAsUpEnabled(true)
        supportActionBar?.title = "⚙️ Ayarlar"

        // Save button
        binding.buttonSaveSettings.setOnClickListener {
            saveSettings()
        }

        // Test connection button
        binding.buttonTestConnection.setOnClickListener {
            testBackendConnection()
        }

        // Reset to defaults
        binding.buttonResetDefaults.setOnClickListener {
            resetToDefaults()
        }

        // Predefined duration buttons
        binding.button3Seconds.setOnClickListener {
            binding.editDisplayDuration.setText("3")
        }
        binding.button5Seconds.setOnClickListener {
            binding.editDisplayDuration.setText("5")
        }
        binding.button10Seconds.setOnClickListener {
            binding.editDisplayDuration.setText("10")
        }

        // Predefined cooldown buttons
        binding.button1SecondCooldown.setOnClickListener {
            binding.editScanCooldown.setText("1")
        }
        binding.button2SecondsCooldown.setOnClickListener {
            binding.editScanCooldown.setText("2")
        }
        binding.button5SecondsCooldown.setOnClickListener {
            binding.editScanCooldown.setText("5")
        }
    }

    private fun loadSettings() {
        try {
            val settingsFile = File(filesDir, "app_settings.json")
            if (settingsFile.exists()) {
                val settings = JSONObject(settingsFile.readText())

                displayDuration = settings.optLong("display_duration_ms", 5000L)
                scanCooldown = settings.optLong("scan_cooldown_ms", 2000L)
                backendUrl = settings.optString("backend_url", "http://192.168.1.100:5000")
                autoReturnEnabled = settings.optBoolean("auto_return_enabled", true)
                vibrationEnabled = settings.optBoolean("vibration_enabled", true)
                soundEnabled = settings.optBoolean("sound_enabled", false)
                scannerType = settings.optString("scanner_type", "camera")

                Log.d(TAG, "✅ Settings loaded")
            } else {
                Log.d(TAG, "📄 Using default settings")
            }
        } catch (e: Exception) {
            Log.e(TAG, "❌ Settings load error", e)
            Toast.makeText(this, "⚠️ Ayar yükleme hatası: ${e.message}", Toast.LENGTH_SHORT).show()
        }
    }

    private fun updateUI() {
        // Display duration
        binding.editDisplayDuration.setText((displayDuration / 1000).toString())

        // Scan cooldown
        binding.editScanCooldown.setText((scanCooldown / 1000).toString())

        // Backend URL
        binding.editBackendUrl.setText(backendUrl)

        // Switches
        binding.switchAutoReturn.isChecked = autoReturnEnabled
        binding.switchVibration.isChecked = vibrationEnabled
        binding.switchSound.isChecked = soundEnabled

        // Scanner type
        when (scannerType) {
            "camera" -> binding.radioCamera.isChecked = true
            "hardware" -> binding.radioHardwareScanner.isChecked = true
        }

        // Update info texts
        updateInfoTexts()
    }

    private fun updateInfoTexts() {
        binding.textDisplayInfo.text = "Ürün bilgileri ${displayDuration / 1000} saniye gösterilecek"
        binding.textCooldownInfo.text = "Yeni okuma için ${scanCooldown / 1000} saniye beklenecek"
        binding.textBackendInfo.text = "API Base URL: $backendUrl"
    }

    private fun saveSettings() {
        try {
            // Get values from UI
            val newDisplayDuration = binding.editDisplayDuration.text.toString().toLongOrNull()?.times(1000) ?: 5000L
            val newScanCooldown = binding.editScanCooldown.text.toString().toLongOrNull()?.times(1000) ?: 2000L
            val newBackendUrl = binding.editBackendUrl.text.toString().trim().takeIf { it.isNotEmpty() } ?: backendUrl
            val newAutoReturn = binding.switchAutoReturn.isChecked
            val newVibration = binding.switchVibration.isChecked
            val newSound = binding.switchSound.isChecked
            val newScannerType = if (binding.radioCamera.isChecked) "camera" else "hardware"

            // Validation - Samsung A6 için uyarlanmış limitler
            if (newDisplayDuration < 1000L || newDisplayDuration > 60000L) {
                Toast.makeText(this, "⚠️ Gösterim süresi 1-60 saniye arasında olmalı", Toast.LENGTH_SHORT).show()
                return
            }

            if (newScanCooldown < 500L || newScanCooldown > 10000L) {
                Toast.makeText(this, "⚠️ Bekleme süresi 0.5-10 saniye arasında olmalı", Toast.LENGTH_SHORT).show()
                return
            }

            if (!newBackendUrl.startsWith("http")) {
                Toast.makeText(this, "⚠️ Backend URL http:// veya https:// ile başlamalı", Toast.LENGTH_SHORT).show()
                return
            }

            // Update values
            displayDuration = newDisplayDuration
            scanCooldown = newScanCooldown
            backendUrl = newBackendUrl
            autoReturnEnabled = newAutoReturn
            vibrationEnabled = newVibration
            soundEnabled = newSound
            scannerType = newScannerType

            // Save to file
            val settings = JSONObject().apply {
                put("display_duration_ms", displayDuration)
                put("scan_cooldown_ms", scanCooldown)
                put("backend_url", backendUrl)
                put("auto_return_enabled", autoReturnEnabled)
                put("vibration_enabled", vibrationEnabled)
                put("sound_enabled", soundEnabled)
                put("scanner_type", scannerType)
                put("last_updated", System.currentTimeMillis())
                put("version", "1.0")
                put("device_info", "Samsung A6 Optimized") // Samsung A6 marker
            }

            val settingsFile = File(filesDir, "app_settings.json")
            settingsFile.writeText(settings.toString(4))

            updateInfoTexts()
            Toast.makeText(this, "✅ Ayarlar kaydedildi", Toast.LENGTH_SHORT).show()

            Log.d(TAG, "✅ Settings saved: Display=${displayDuration}ms, Cooldown=${scanCooldown}ms")

        } catch (e: Exception) {
            Log.e(TAG, "❌ Settings save error", e)
            Toast.makeText(this, "❌ Kaydetme hatası: ${e.message}", Toast.LENGTH_SHORT).show()
        }
    }

    private fun testBackendConnection() {
        binding.buttonTestConnection.isEnabled = false
        binding.buttonTestConnection.text = "🔄 Test ediliyor..."

        // Samsung A6 için optimize edilmiş connection test
        Thread {
            try {
                val url = java.net.URL("$backendUrl/api/debug")
                val connection = url.openConnection() as java.net.HttpURLConnection
                connection.requestMethod = "GET"
                connection.connectTimeout = 8000  // Samsung A6 için biraz daha uzun timeout
                connection.readTimeout = 8000
                connection.setRequestProperty("User-Agent", "FG-Samsung-A6/1.0")

                val responseCode = connection.responseCode
                val responseMessage = connection.responseMessage

                runOnUiThread {
                    when (responseCode) {
                        200 -> {
                            Toast.makeText(this, "✅ Backend bağlantısı başarılı", Toast.LENGTH_SHORT).show()
                            Log.d(TAG, "✅ Backend connection successful")
                        }
                        in 200..299 -> {
                            Toast.makeText(this, "✅ Backend yanıt verdi (${responseCode}): $responseMessage", Toast.LENGTH_LONG).show()
                        }
                        in 400..499 -> {
                            Toast.makeText(this, "⚠️ İstek hatası (${responseCode}): $responseMessage", Toast.LENGTH_LONG).show()
                        }
                        in 500..599 -> {
                            Toast.makeText(this, "❌ Sunucu hatası (${responseCode}): $responseMessage", Toast.LENGTH_LONG).show()
                        }
                        else -> {
                            Toast.makeText(this, "⚠️ Bilinmeyen yanıt (${responseCode}): $responseMessage", Toast.LENGTH_LONG).show()
                        }
                    }
                }

            } catch (e: java.net.ConnectException) {
                runOnUiThread {
                    Toast.makeText(this, "❌ Sunucuya bağlanılamadı. IP adresini kontrol edin.", Toast.LENGTH_LONG).show()
                }
                Log.e(TAG, "Connection refused", e)
            } catch (e: java.net.SocketTimeoutException) {
                runOnUiThread {
                    Toast.makeText(this, "⏱️ Bağlantı zaman aşımı. Ağ yavaş olabilir.", Toast.LENGTH_LONG).show()
                }
                Log.e(TAG, "Connection timeout", e)
            } catch (e: java.net.UnknownHostException) {
                runOnUiThread {
                    Toast.makeText(this, "🌐 DNS hatası. URL'yi kontrol edin.", Toast.LENGTH_LONG).show()
                }
                Log.e(TAG, "Unknown host", e)
            } catch (e: Exception) {
                runOnUiThread {
                    Toast.makeText(this, "❌ Bağlantı hatası: ${e.message}", Toast.LENGTH_LONG).show()
                }
                Log.e(TAG, "Backend connection test failed", e)
            } finally {
                runOnUiThread {
                    binding.buttonTestConnection.isEnabled = true
                    binding.buttonTestConnection.text = "🔗 Bağlantıyı Test Et"
                }
            }
        }.start()
    }

    private fun resetToDefaults() {
        androidx.appcompat.app.AlertDialog.Builder(this)
            .setTitle("⚠️ Varsayılan Ayarlara Dön")
            .setMessage("Tüm ayarlar varsayılan değerlere sıfırlanacak. Emin misiniz?")
            .setPositiveButton("Sıfırla") { _, _ ->
                // Samsung A6 için optimize edilmiş varsayılan değerler
                displayDuration = 5000L
                scanCooldown = 2000L
                backendUrl = "http://192.168.1.100:5000"
                autoReturnEnabled = true
                vibrationEnabled = true
                soundEnabled = false
                scannerType = "camera"

                updateUI()
                Toast.makeText(this, "🔄 Varsayılan ayarlar yüklendi", Toast.LENGTH_SHORT).show()
                Log.d(TAG, "✅ Settings reset to defaults")
            }
            .setNegativeButton("İptal", null)
            .show()
    }

    override fun onSupportNavigateUp(): Boolean {
        finish()
        return true
    }

    override fun onBackPressed() {
        super.onBackPressed()
        Log.d(TAG, "✅ Settings activity closed")
    }
}