package com.metis.fg

import android.os.Bundle
import android.view.View
import android.widget.ArrayAdapter
import android.widget.Toast
import androidx.appcompat.app.AppCompatActivity
import com.metis.fg.databinding.ActivityDatasourceBinding
import kotlinx.coroutines.*
import org.json.JSONObject
import java.io.File

class DataSourceActivity : AppCompatActivity() {

    private lateinit var binding: ActivityDatasourceBinding
    private lateinit var networkManager: ReliableNetworkManager
    private val coroutineScope = CoroutineScope(Dispatchers.Main + SupervisorJob())

    // Son başarılı API test sonuçlarını sakla
    private var lastSuccessfulApiResponse: JSONObject? = null

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        binding = ActivityDatasourceBinding.inflate(layoutInflater)
        setContentView(binding.root)

        // Network manager'ı başlat
        networkManager = ReliableNetworkManager(this)

        setupSpinner()
        setupClickListeners()
        loadCurrentSettings()
    }

    private fun setupSpinner() {
        val authTypes = arrayOf("Yok", "Bearer Token", "API Key", "Basic Auth")
        val adapter = ArrayAdapter(this, android.R.layout.simple_spinner_item, authTypes)
        adapter.setDropDownViewResource(android.R.layout.simple_spinner_dropdown_item)
        binding.spinnerAuthType.adapter = adapter
    }

    private fun setupClickListeners() {
        binding.btnSave.setOnClickListener {
            saveSettings()
        }

        binding.btnTest.setOnClickListener {
            testConnection()
        }
    }

    // TEK DOSYA: settings.json'dan oku
    private fun loadCurrentSettings() {
        try {
            val settingsFile = File(filesDir, "settings.json")  // ← Tek dosya kullan
            if (settingsFile.exists()) {
                val settings = JSONObject(settingsFile.readText())

                // API ayarlarını oku
                binding.editApiUrl.setText(settings.optString("api_url", ""))
                binding.editAuthValue.setText(settings.optString("api_key", "")) // auth_value -> api_key

                // Auth type mapping
                val authType = settings.optString("api_auth_type", "none")
                val spinnerPosition = when (authType) {
                    "bearer" -> 1
                    "apikey" -> 2
                    "basic" -> 3
                    else -> 0
                }
                binding.spinnerAuthType.setSelection(spinnerPosition)

                // Kayıtlı API test sonucunu yükle
                val apiTestResult = settings.optJSONObject("api_test_result")
                if (apiTestResult != null) {
                    lastSuccessfulApiResponse = apiTestResult
                    binding.textFieldsList.text = "📋 Önceki test sonuçları yüklendi. Tekrar test edebilirsiniz."
                }

                // Status göster
                val apiEnabled = settings.optBoolean("api_enabled", false)
                if (apiEnabled) {
                    Toast.makeText(this, "✅ API aktif", Toast.LENGTH_SHORT).show()
                } else {
                    Toast.makeText(this, "⚠️ API devre dışı", Toast.LENGTH_SHORT).show()
                }
            } else {
                Toast.makeText(this, "⚠️ settings.json bulunamadı", Toast.LENGTH_SHORT).show()
            }
        } catch (e: Exception) {
            Toast.makeText(this, "❌ Ayarlar yüklenemedi: ${e.message}", Toast.LENGTH_SHORT).show()
        }
    }

    // TEK DOSYA: settings.json'a kaydet
    private fun saveSettings() {
        try {
            val apiUrl = binding.editApiUrl.text.toString().trim()
            if (apiUrl.isEmpty()) {
                Toast.makeText(this, "API URL boş olamaz", Toast.LENGTH_SHORT).show()
                return
            }

            val authTypePosition = binding.spinnerAuthType.selectedItemPosition
            val authType = when (authTypePosition) {
                1 -> "bearer"
                2 -> "apikey"
                3 -> "basic"
                else -> "none"
            }

            val authValue = binding.editAuthValue.text.toString().trim()

            // Mevcut settings.json'ı oku ve güncelle
            val settingsFile = File(filesDir, "settings.json")
            val settings = if (settingsFile.exists()) {
                JSONObject(settingsFile.readText())
            } else {
                // Dosya yoksa yeni oluştur
                JSONObject().apply {
                    put("password", "metisadmin")
                    put("version", "1.0")
                    put("created", System.currentTimeMillis())
                    put("display_duration", 5000)
                    put("scan_cooldown", 2000)
                    put("display_design", JSONObject().apply {
                        put("canvasWidth", 800)
                        put("canvasHeight", 600)
                        put("gridSize", 20)
                        put("elements", org.json.JSONArray())
                        put("selectedFields", org.json.JSONArray())
                        put("version", "1.0")
                        put("lastSaved", System.currentTimeMillis())
                    })
                }
            }

            // API ayarlarını güncelle
            settings.apply {
                put("api_url", apiUrl)
                put("api_auth_type", authType)
                put("api_key", authValue)  // auth_value -> api_key
                put("api_enabled", true)   // Kaydettiğinde otomatik aktif yap
                put("api_timeout", 10000)
                put("api_retry_count", 2)
                put("api_last_updated", System.currentTimeMillis())

                // Eğer başarılı bir test sonucu varsa, field'ları da kaydet
                lastSuccessfulApiResponse?.let { apiResponse ->
                    put("api_test_result", apiResponse)
                    put("api_test_time", System.currentTimeMillis())
                }
            }

            // Tek dosyaya kaydet
            settingsFile.writeText(settings.toString(4))

            // API field'larını ayrı dosyaya da kaydet (DisplayDesignActivity için - opsiyonel)
            lastSuccessfulApiResponse?.let { apiResponse ->
                val fieldsFile = File(filesDir, "api_fields.json")
                fieldsFile.writeText(apiResponse.toString(4))
            }

            Toast.makeText(this, "✅ API ayarları settings.json'a kaydedildi", Toast.LENGTH_SHORT).show()

        } catch (e: Exception) {
            Toast.makeText(this, "❌ Kaydetme hatası: ${e.message}", Toast.LENGTH_SHORT).show()
        }
    }

    private fun testConnection() {
        val apiUrl = binding.editApiUrl.text.toString().trim()
        if (apiUrl.isEmpty()) {
            Toast.makeText(this, "Önce API URL'sini girin", Toast.LENGTH_SHORT).show()
            return
        }

        // Base URL'den test endpoint'ini oluştur
        val baseUrl = apiUrl.removeSuffix("/")
        val testUrl = "$baseUrl/api/test-connection"  // ← Test için endpoint ekle

        Toast.makeText(this, "🔍 Güvenilir bağlantı testi başlıyor...", Toast.LENGTH_SHORT).show()

        binding.cardTestResult.visibility = View.VISIBLE
        binding.textTestStatus.text = "🔄 Çoklu strateji test ediliyor..."
        binding.textFieldsList.text = "Base URL: $apiUrl\nTest URL: $testUrl\n\n🎯 3 farklı yöntem denenecek..."

        val authTypePosition = binding.spinnerAuthType.selectedItemPosition
        val authType = when (authTypePosition) {
            1 -> "bearer"
            2 -> "apikey"
            3 -> "basic"
            else -> "none"
        }
        val authValue = binding.editAuthValue.text.toString().trim()

        coroutineScope.launch {
            try {
                val result = networkManager.makeApiCall(
                    url = testUrl,  // ← Test URL'sini kullan (base + /api/test-connection)
                    authType = authType,
                    authValue = authValue
                ) { progress ->
                    // Progress callback - UI'yi güncelle
                    runOnUiThread {
                        binding.textFieldsList.text = binding.textFieldsList.text.toString() + "\n$progress"
                    }
                }

                when (result) {
                    is ReliableNetworkManager.NetworkResult.Success -> {
                        handleSuccessResult(result)
                    }
                    is ReliableNetworkManager.NetworkResult.Error -> {
                        handleErrorResult(result.message)
                    }
                }

            } catch (e: Exception) {
                handleErrorResult("Beklenmedik hata: ${e.message}")
            }
        }
    }

    private fun handleSuccessResult(result: ReliableNetworkManager.NetworkResult.Success) {
        binding.textTestStatus.text = "✅ Başarılı! (${result.method} - HTTP ${result.httpCode})"
        binding.textTestStatus.setTextColor(getColor(android.R.color.holo_green_dark))

        val displayText = StringBuilder()
        displayText.append("🎉 TEST BAŞARILI!\n\n")
        displayText.append("📊 Sonuç Detayları:\n")
        displayText.append("• Kullanılan Yöntem: ${result.method}\n")
        displayText.append("• HTTP Status: ${result.httpCode}\n")
        displayText.append("• Response Boyutu: ${result.rawResponse.length} chars\n\n")

        // JSON fields göster ve kaydet
        if (result.data.length() > 0) {
            // sample_record'u bul ve kaydet
            val tableAnalysis = result.data.optJSONObject("table_analysis")
            val sampleRecord = tableAnalysis?.optJSONObject("sample_record")
            val columns = tableAnalysis?.optJSONArray("columns")

            if (sampleRecord != null && columns != null) {
                displayText.append("📋 Veritabanı Alanları:\n")

                // Column bilgilerini topla
                val columnInfo = mutableMapOf<String, String>()
                for (i in 0 until columns.length()) {
                    val column = columns.getJSONObject(i)
                    val name = column.getString("name")
                    val type = column.getString("type")
                    val nullable = column.optBoolean("nullable", true)
                    columnInfo[name] = "$type${if (!nullable) " (Required)" else ""}"
                }

                // Sample record field'larını göster
                val keys = sampleRecord.keys()
                var count = 0
                while (keys.hasNext() && count < 15) {
                    val key = keys.next()
                    val value = sampleRecord.opt(key)
                    val typeInfo = columnInfo[key] ?: "unknown"
                    val valueStr = if (value.toString().length > 40) {
                        "${value.toString().take(40)}..."
                    } else {
                        value.toString()
                    }
                    displayText.append("• $key ($typeInfo): $valueStr\n")
                    count++
                }

                // Sample record'u kaydet (DisplayDesignActivity için)
                lastSuccessfulApiResponse = result.data
                saveTestFields(result.data)

                displayText.append("\n💾 ${sampleRecord.length()} DB alanı kaydedildi!")
                displayText.append("\n🚀 Bu alanlar artık tasarım editöründe kullanılabilir!")

            } else {
                // Fallback - direkt JSON
                displayText.append("📝 Bulunan Fields:\n")
                var count = 0
                val keys = result.data.keys()
                while (keys.hasNext() && count < 20) {
                    val key = keys.next()
                    val value = result.data.opt(key)
                    val valueStr = if (value.toString().length > 60) {
                        "${value.toString().take(60)}..."
                    } else {
                        value.toString()
                    }
                    displayText.append("• $key: $valueStr\n")
                    count++
                }

                lastSuccessfulApiResponse = result.data
                saveTestFields(result.data)

                displayText.append("\n💾 API fields başarıyla kaydedildi!")
            }
        } else {
            displayText.append("⚠️ JSON parse edilemedi, raw data kaydedildi.")
        }

        binding.textFieldsList.text = displayText.toString()
    }

    private fun handleErrorResult(errorMessage: String) {
        binding.textTestStatus.text = "❌ Test Başarısız"
        binding.textTestStatus.setTextColor(getColor(android.R.color.holo_red_dark))

        val displayText = StringBuilder()
        displayText.append("❌ TÜM YÖNTEMLER BAŞARISIZ\n\n")
        displayText.append("Hata Mesajı:\n")
        displayText.append(errorMessage)
        displayText.append("\n\n")
        displayText.append("🔍 Kontrol Edilecekler:\n")
        displayText.append("• Sunucu çalışıyor mu?\n")
        displayText.append("• URL doğru mu?\n")
        displayText.append("• Network bağlantısı var mı?\n")
        displayText.append("• Firewall/proxy engelliyor mu?\n")
        displayText.append("• Auth bilgileri doğru mu?\n\n")
        displayText.append("💡 Terminal'de test edin:\n")
        displayText.append("curl -v ${binding.editApiUrl.text}")

        binding.textFieldsList.text = displayText.toString()
    }

    private fun saveTestFields(jsonResponse: JSONObject) {
        try {
            // Ana kayıt: settings.json içine
            val settingsFile = File(filesDir, "settings.json")
            if (settingsFile.exists()) {
                val settings = JSONObject(settingsFile.readText())
                settings.put("api_test_result", jsonResponse)
                settings.put("api_test_time", System.currentTimeMillis())
                settingsFile.writeText(settings.toString(4))
            }

            // Opsiyonel: Ayrı dosya (DisplayDesignActivity compatibility)
            val fieldsFile = File(filesDir, "api_fields.json")
            fieldsFile.writeText(jsonResponse.toString(4))
        } catch (e: Exception) {
            e.printStackTrace()
        }
    }

    override fun onDestroy() {
        super.onDestroy()
        coroutineScope.cancel()
    }

    companion object {
        /**
         * Diğer Activity'ler için statik API çağrı metodu
         * ReliableNetworkManager'ı kullanır
         */
        suspend fun makeApiCall(
            context: android.content.Context,
            url: String,
            authType: String = "none",
            authValue: String = ""
        ): ReliableNetworkManager.NetworkResult {
            val networkManager = ReliableNetworkManager(context)
            return networkManager.makeApiCall(url, authType, authValue)
        }

        /**
         * Basit API çağrısı - backward compatibility
         */
        suspend fun makeSimpleApiCall(
            url: String,
            authType: String = "none",
            authValue: String = ""
        ): ApiResult {
            // Bu metod deprecated - ReliableNetworkManager kullanın
            return ApiResult.Error("Use ReliableNetworkManager.makeApiCall instead")
        }
    }

    sealed class ApiResult {
        data class Success(val data: JSONObject) : ApiResult()
        data class Error(val message: String) : ApiResult()
    }
}