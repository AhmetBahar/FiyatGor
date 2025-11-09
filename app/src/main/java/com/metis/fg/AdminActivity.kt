// AdminActivity.kt - Complete Store Deployment System
package com.metis.fg

import android.Manifest
import android.app.Activity
import android.app.AlertDialog
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.icu.text.SimpleDateFormat
import android.net.Uri
import android.os.Bundle
import android.os.Environment
import android.os.Handler
import android.os.Looper
import android.provider.MediaStore
import android.text.InputType
import android.util.Log
import android.view.View
import android.widget.*
import androidx.appcompat.app.AppCompatActivity
import androidx.cardview.widget.CardView
import androidx.core.app.ActivityCompat
import androidx.core.content.ContextCompat
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.io.FileOutputStream
import java.io.InputStream
import java.util.Date
import java.util.Locale

class AdminActivity : AppCompatActivity() {

    // Image settings
    private var imageSettings = ImageSettings()

    companion object {
        private const val TAG = "AdminActivity"
        private const val LOGO_PICK_REQUEST = 100
        private const val IMPORT_CONFIG_REQUEST = 1000
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_admin)

        setupClickListeners()
        loadCurrentSettings()
        // checkPermissions() - Artık gereksiz, internal storage kullanıyoruz
    }

    private fun setupClickListeners() {
        findViewById<CardView>(R.id.buttonChangeLogo).setOnClickListener {
            val intent = Intent(Intent.ACTION_PICK, MediaStore.Images.Media.EXTERNAL_CONTENT_URI)
            startActivityForResult(intent, LOGO_PICK_REQUEST)
        }

        findViewById<CardView>(R.id.buttonChangePassword).setOnClickListener {
            showPasswordChangeDialog()
        }

        findViewById<CardView>(R.id.buttonDataSource).setOnClickListener {
            val intent = Intent(this, DataSourceActivity::class.java)
            startActivity(intent)
        }

        findViewById<CardView>(R.id.buttonDisplayDesign).setOnClickListener {
            val intent = Intent(this, DisplayDesignActivity::class.java)
            startActivity(intent)
        }

        findViewById<CardView>(R.id.buttonImport).setOnClickListener {
            Toast.makeText(this, "🔧 İÇE AKTAR butonuna basıldı!", Toast.LENGTH_LONG).show()
            Toast.makeText(this, "🏪 Store config import başlatılıyor...", Toast.LENGTH_SHORT).show()
            showImportConfigDialog()
        }

        findViewById<CardView>(R.id.buttonExport).setOnClickListener {
            exportStoreConfiguration()
        }

        findViewById<CardView>(R.id.buttonTimeoutSettings).setOnClickListener {
            showTimeoutSettingsDialog()
        }

        findViewById<CardView>(R.id.buttonBack).setOnClickListener {
            finish()
        }

        findViewById<CardView>(R.id.buttonDemoMode).setOnClickListener {
            showDemoModeDialog()
        }

        findViewById<CardView>(R.id.buttonImageSettings).setOnClickListener {
            showImageSettingsDialog()
        }

        findViewById<CardView>(R.id.buttonSettings).setOnClickListener {
            val intent = Intent(this, SettingsActivity::class.java)
            startActivity(intent)
        }
    }

    // saveScannerMode kaldırıldı - artık SettingsActivity'de var

    // === NEW IMPORT CONFIG SYSTEM ===
    private fun showImportConfigDialog() {
        val intent = Intent(Intent.ACTION_OPEN_DOCUMENT).apply {
            addCategory(Intent.CATEGORY_OPENABLE)
            type = "application/json"
            putExtra(Intent.EXTRA_TITLE, "store_config.json")
        }
        startActivityForResult(intent, IMPORT_CONFIG_REQUEST)
    }

    private fun handleImportConfigFile(uri: Uri) {
        try {
            Toast.makeText(this, "🏪 handleImportConfigFile çağrıldı", Toast.LENGTH_SHORT).show()

            val inputStream = contentResolver.openInputStream(uri)
            if (inputStream == null) {
                Toast.makeText(this, "❌ Dosya okunamadı!", Toast.LENGTH_SHORT).show()
                return
            }

            // Dosyayı geçici klasöre kopyala
            val tempFile = File(cacheDir, "temp_import_${System.currentTimeMillis()}.json")
            tempFile.outputStream().use { output ->
                inputStream.copyTo(output)
            }
            inputStream.close()

            Toast.makeText(this, "📁 Geçici dosya oluşturuldu: ${tempFile.length()} bytes", Toast.LENGTH_SHORT).show()

            // JSON içeriğini oku
            val content = tempFile.readText()
            Toast.makeText(this, "📁 Dosya okundu: ${content.length} karakter", Toast.LENGTH_SHORT).show()

            val storeConfig = JSONObject(content)

            // JSON anahtarlarını kontrol et
            val keys = storeConfig.keys().asSequence().toList()
            Toast.makeText(this, "🔑 JSON anahtarları: $keys", Toast.LENGTH_LONG).show()

            // Display design kontrolü
            Toast.makeText(this, "🎨 Display design kontrolü başlıyor...", Toast.LENGTH_SHORT).show()

            if (storeConfig.has("display_design")) {
                Toast.makeText(this, "🎯 display_design anahtarı var mı: true", Toast.LENGTH_SHORT).show()

                val displayDesign = storeConfig.getJSONObject("display_design")
                if (displayDesign.has("elements")) {
                    Toast.makeText(this, "🎯 elements anahtarı var mı: true", Toast.LENGTH_SHORT).show()

                    val elements = displayDesign.getJSONArray("elements")
                    Toast.makeText(this, "📊 Elements sayısı: ${elements.length()}", Toast.LENGTH_SHORT).show()

                    // Settings.json'a elements'i ROOT'a yaz (DisplayDesignActivity format)
                    val settingsFile = File(filesDir, "settings.json")
                    val currentSettings = if (settingsFile.exists()) {
                        JSONObject(settingsFile.readText())
                    } else {
                        JSONObject()
                    }

                    // ROOT'a elements yaz
                    currentSettings.put("elements", elements)
                    currentSettings.put("canvasWidth", displayDesign.optInt("canvasWidth", 800))
                    currentSettings.put("canvasHeight", displayDesign.optInt("canvasHeight", 600))
                    currentSettings.put("gridSize", displayDesign.optInt("gridSize", 20))
                    currentSettings.put("selectedFields", displayDesign.optJSONArray("selectedFields") ?: JSONArray())
                    currentSettings.put("version", displayDesign.optString("version", "1.0"))
                    currentSettings.put("lastSaved", System.currentTimeMillis())

                    settingsFile.writeText(currentSettings.toString(4))

                    Toast.makeText(this, "✅ ${elements.length()} element ROOT'a yazıldı", Toast.LENGTH_LONG).show()
                } else {
                    Toast.makeText(this, "🎯 elements anahtarı var mı: false", Toast.LENGTH_SHORT).show()
                }
            } else {
                Toast.makeText(this, "🎯 display_design anahtarı var mı: false", Toast.LENGTH_SHORT).show()
            }

            // Store configuration import işlemi
            importStoreConfiguration(tempFile)

            // Geçici dosyayı sil
            tempFile.delete()

        } catch (e: Exception) {
            Toast.makeText(this, "❌ Import hatası: ${e.message}", Toast.LENGTH_LONG).show()
            Log.e(TAG, "❌ handleImportConfigFile error", e)
        }
    }

    private fun importStoreConfiguration(file: File) {
        try {
            Toast.makeText(this, "🏪 importStoreConfiguration çağrıldı", Toast.LENGTH_SHORT).show()

            val storeConfig = JSONObject(file.readText())
            var importedCount = 0

            // === IMPORT SYSTEM SETTINGS ===
            if (storeConfig.has("system_settings")) {
                val systemSettings = storeConfig.getJSONObject("system_settings")
                val settingsFile = File(filesDir, "settings.json")

                val currentSettings = if (settingsFile.exists()) {
                    JSONObject(settingsFile.readText())
                } else {
                    JSONObject()
                }

                // Merge system settings
                currentSettings.put("password", systemSettings.optString("password", "metisadmin"))
                currentSettings.put("timeout_seconds", systemSettings.optInt("timeout_seconds", 30))
                currentSettings.put("api_url", systemSettings.optString("api_url", ""))
                currentSettings.put("api_enabled", systemSettings.optBoolean("api_enabled", true))
                currentSettings.put("api_timeout", systemSettings.optInt("api_timeout", 10000))
                currentSettings.put("api_retry_count", systemSettings.optInt("api_retry_count", 2))
                currentSettings.put("last_updated", System.currentTimeMillis())

                settingsFile.writeText(currentSettings.toString(4))
                importedCount++
                Log.d(TAG, "✅ System settings imported")
            }

            // === IMPORT API CONFIG ===
            if (storeConfig.has("api_config")) {
                val apiConfig = storeConfig.getJSONObject("api_config")
                val dataSourceFile = File(filesDir, "datasource.json")

                val dataSource = JSONObject()
                dataSource.put("api_url", apiConfig.optString("api_url", ""))
                dataSource.put("auth_type", apiConfig.optString("auth_type", "none"))
                dataSource.put("auth_value", apiConfig.optString("auth_value", ""))
                dataSource.put("last_updated", System.currentTimeMillis())

                if (apiConfig.has("field_mappings")) {
                    val testResult = JSONObject()
                    testResult.put("current_settings", apiConfig.getJSONObject("field_mappings"))
                    testResult.put("success", true)
                    testResult.put("message", "Imported configuration")
                    dataSource.put("api_test_result", testResult)
                }

                dataSourceFile.writeText(dataSource.toString(4))
                importedCount++
                Log.d(TAG, "✅ API config imported")
            }

            // === IMPORT IMAGE SETTINGS ===
            if (storeConfig.has("image_settings")) {
                val importedImageSettings = ImageSettings.fromJson(storeConfig.getJSONObject("image_settings"))
                ImageSettingsManager.saveImageSettings(this, importedImageSettings)
                imageSettings = importedImageSettings
                importedCount++
                Log.d(TAG, "✅ Image settings imported")
            }

            // === IMPORT DEMO SETTINGS ===
            if (storeConfig.has("demo_settings")) {
                val demoSettings = storeConfig.getJSONObject("demo_settings")
                val demoPrefs = getSharedPreferences("demo_settings", Context.MODE_PRIVATE)
                demoPrefs.edit()
                    .putInt("demo_mode", demoSettings.optInt("demo_mode", 0))
                    .putString("demo_mode_title", demoSettings.optString("demo_mode_title", "Kapalı"))
                    .putLong("demo_mode_updated", System.currentTimeMillis())
                    .apply()
                importedCount++
                Log.d(TAG, "✅ Demo settings imported")
            }

            // === SUCCESS MESSAGE ===
            val successMessage = "✅ Mağaza konfigürasyonu başarıyla yüklendi!\n\n" +
                    "📁 İçe aktarılan dosya:\n${file.name}\n\n" +
                    "📊 İçe aktarılan: $importedCount konfigürasyon\n" +
                    "🔄 Display Design değişiklikleri için uygulama yeniden başlatılacak"

            Toast.makeText(this, "✅ ${file.name} başarıyla yüklendi!", Toast.LENGTH_LONG).show()

            AlertDialog.Builder(this)
                .setTitle("🏪 Mağaza Hazır")
                .setMessage(successMessage)
                .setPositiveButton("Yeniden Başlat") { _, _ ->
                    restartApplication()
                }
                .setNegativeButton("Sonra Yeniden Başlat") { _, _ ->
                    Toast.makeText(this, "⚠️ Display Design değişiklikleri için uygulama yeniden başlatın", Toast.LENGTH_LONG).show()
                }
                .setCancelable(false)
                .show()

            loadCurrentSettings()

        } catch (e: Exception) {
            Toast.makeText(this, "❌ Mağaza konfigürasyonu import hatası: ${e.message}", Toast.LENGTH_LONG).show()
            Log.e(TAG, "❌ Store import error", e)
        }
    }

    private fun restartApplication() {
        val intent = Intent(this, MainActivity::class.java)
        intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TASK)
        startActivity(intent)
        finish()
        android.os.Process.killProcess(android.os.Process.myPid())
    }

    // === EXPORT SYSTEM ===
    private fun exportStoreConfiguration() {
        try {
            val storeConfig = JSONObject()

            // === CORE SYSTEM SETTINGS ===
            val systemSettings = JSONObject()
            val settingsFile = File(filesDir, "settings.json")
            if (settingsFile.exists()) {
                val settings = JSONObject(settingsFile.readText())
                systemSettings.put("password", settings.optString("password", "metisadmin"))
                systemSettings.put("timeout_seconds", settings.optInt("timeout_seconds", 30))
                systemSettings.put("api_url", settings.optString("api_url", ""))
                systemSettings.put("api_enabled", settings.optBoolean("api_enabled", true))
                systemSettings.put("api_timeout", settings.optInt("api_timeout", 10000))
                systemSettings.put("api_retry_count", settings.optInt("api_retry_count", 2))
            }
            storeConfig.put("system_settings", systemSettings)

            // === API & DATA SOURCE SETTINGS ===
            val apiConfig = JSONObject()

            // Önce settings.json'dan API URL al
            if (settingsFile.exists()) {
                val settings = JSONObject(settingsFile.readText())
                val settingsApiUrl = settings.optString("api_url", "")
                if (settingsApiUrl.isNotEmpty()) {
                    apiConfig.put("api_url", settingsApiUrl)
                }
            }

            // DataSource'dan diğer ayarları al
            val dataSourceFile = File(filesDir, "datasource.json")
            if (dataSourceFile.exists()) {
                val dataSource = JSONObject(dataSourceFile.readText())

                // API URL yoksa datasource'dan al (fallback)
                if (!apiConfig.has("api_url") || apiConfig.optString("api_url", "").isEmpty()) {
                    apiConfig.put("api_url", dataSource.optString("api_url", ""))
                }

                apiConfig.put("auth_type", dataSource.optString("auth_type", "none"))
                apiConfig.put("auth_value", dataSource.optString("auth_value", ""))

                // API test sonucundan field mappings al
                if (dataSource.has("api_test_result")) {
                    val testResult = dataSource.getJSONObject("api_test_result")
                    if (testResult.has("current_settings")) {
                        apiConfig.put("field_mappings", testResult.getJSONObject("current_settings"))
                    }
                }
            }

            storeConfig.put("api_config", apiConfig)

            // === DISPLAY DESIGN SETTINGS ===
            var designData: JSONObject? = null

            // Önce ayrı design dosyasına bak
            val designFile = File(filesDir, "display_design.json")
            if (designFile.exists()) {
                try {
                    val fileDesign = JSONObject(designFile.readText())
                    val elements = fileDesign.optJSONArray("elements")
                    if (elements != null && elements.length() > 0) {
                        designData = fileDesign
                        Log.d(TAG, "✅ Display design loaded from separate file (${elements.length()} elements)")
                    }
                } catch (e: Exception) {
                    Log.w(TAG, "Display design file read error: ${e.message}")
                }
            }

            // Eğer ayrı dosyadan design alınamadıysa settings'ten al
            if (designData == null && settingsFile.exists()) {
                try {
                    val settings = JSONObject(settingsFile.readText())

                    // DisplayDesignActivity formatından al (root'ta elements)
                    if (settings.has("elements")) {
                        val rootElements = settings.getJSONArray("elements")
                        if (rootElements.length() > 0) {
                            designData = JSONObject().apply {
                                put("canvasWidth", settings.optInt("canvasWidth", 800))
                                put("canvasHeight", settings.optInt("canvasHeight", 600))
                                put("gridSize", settings.optInt("gridSize", 20))
                                put("elements", rootElements)
                                put("selectedFields", settings.optJSONArray("selectedFields") ?: JSONArray())
                                put("version", settings.optString("version", "1.0"))
                                put("lastSaved", settings.optLong("lastSaved", System.currentTimeMillis()))
                            }
                            Log.d(TAG, "✅ Display design loaded from settings root (${rootElements.length()} elements)")
                        }
                    }

                } catch (e: Exception) {
                    Log.w(TAG, "Settings design read error: ${e.message}")
                }
            }

            // Son çare: boş design oluştur
            if (designData == null) {
                designData = createDefaultDesignTemplate()
                Log.d(TAG, "✅ Default design template created")
            }

            storeConfig.put("display_design", designData)

            // === IMAGE SETTINGS ===
            storeConfig.put("image_settings", imageSettings.toJson())

            // === DEMO MODE SETTINGS ===
            val demoSettings = JSONObject()
            val demoPrefs = getSharedPreferences("demo_settings", Context.MODE_PRIVATE)
            demoSettings.put("demo_mode", demoPrefs.getInt("demo_mode", 0))
            demoSettings.put("demo_mode_title", demoPrefs.getString("demo_mode_title", "Kapalı"))
            storeConfig.put("demo_settings", demoSettings)

            // === STORE METADATA ===
            val metadata = JSONObject()
            metadata.put("export_date", System.currentTimeMillis())
            metadata.put("export_version", "2.0")
            metadata.put("exported_by", "Admin Panel")
            storeConfig.put("metadata", metadata)

            // === SAVE TO DOWNLOADS ===
            val downloadsDir = Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_DOWNLOADS)
            if (!downloadsDir.exists()) {
                downloadsDir.mkdirs()
            }

            val timestamp = SimpleDateFormat("yyyyMMdd_HHmmss", Locale.getDefault()).format(Date())
            val exportFile = File(downloadsDir, "metis_store_config_$timestamp.json")
            exportFile.writeText(storeConfig.toString(4))

            Toast.makeText(this, "✅ Mağaza konfigürasyonu oluşturuldu!", Toast.LENGTH_LONG).show()

            AlertDialog.Builder(this)
                .setTitle("🏪 Mağaza Konfigürasyonu Hazır")
                .setMessage("📁 Dosya konumu:\n${exportFile.absolutePath}")
                .setPositiveButton("Dosyayı Aç") { _, _ ->
                    openFileManager(exportFile)
                }
                .setNegativeButton("Tamam", null)
                .show()

            Log.d(TAG, "✅ Store configuration exported: ${exportFile.absolutePath}")

        } catch (e: Exception) {
            Toast.makeText(this, "❌ Export hatası: ${e.message}", Toast.LENGTH_SHORT).show()
            Log.e(TAG, "❌ Store export error", e)
        }
    }

    private fun createDefaultDesignTemplate(): JSONObject {
        return JSONObject().apply {
            put("canvasWidth", 800)
            put("canvasHeight", 600)
            put("gridSize", 20)

            val elements = JSONArray().apply {
                // Product Name
                put(JSONObject().apply {
                    put("type", "TEXT_FIELD")
                    put("x", 50); put("y", 50); put("width", 400); put("height", 40)
                    put("label", "Product Name"); put("fieldName", "ProductName")
                    put("fontSize", 24.0); put("isBold", true)
                })

                // Price
                put(JSONObject().apply {
                    put("type", "TEXT_FIELD")
                    put("x", 50); put("y", 120); put("width", 200); put("height", 30)
                    put("label", "Price"); put("fieldName", "Price")
                    put("fontSize", 20.0); put("isBold", true)
                })
            }

            put("elements", elements)
            put("selectedFields", JSONArray().apply {
                put("ProductName"); put("Price")
            })
            put("version", "1.0")
            put("lastSaved", System.currentTimeMillis())
        }
    }

    // === ACTIVITY RESULT HANDLER ===
    override fun onActivityResult(requestCode: Int, resultCode: Int, data: Intent?) {
        super.onActivityResult(requestCode, resultCode, data)

        // 🔍 DEBUG: Hangi request code geldi?
        Toast.makeText(this, "🔧 onActivityResult: requestCode=$requestCode, resultCode=$resultCode", Toast.LENGTH_LONG).show()

        if (resultCode == Activity.RESULT_OK && data != null) {
            val uri = data.data
            if (uri != null) {
                Toast.makeText(this, "📁 Dosya URI alındı: $uri", Toast.LENGTH_SHORT).show()

                when (requestCode) {
                    LOGO_PICK_REQUEST -> handleLogoSelection(uri)
                    IMPORT_CONFIG_REQUEST -> {
                        Toast.makeText(this, "🏪 IMPORT_CONFIG_REQUEST - Store config import başlıyor", Toast.LENGTH_LONG).show()
                        handleImportConfigFile(uri)
                    }
                    else -> {
                        Toast.makeText(this, "❓ Bilinmeyen request code: $requestCode", Toast.LENGTH_LONG).show()
                    }
                }
            } else {
                Toast.makeText(this, "❌ Dosya URI null!", Toast.LENGTH_SHORT).show()
            }
        } else {
            Toast.makeText(this, "❌ ActivityResult başarısız: resultCode=$resultCode", Toast.LENGTH_SHORT).show()
        }
    }

    private fun handleLogoSelection(uri: Uri) {
        try {
            val inputStream: InputStream = contentResolver.openInputStream(uri)!!
            val bitmap: Bitmap = BitmapFactory.decodeStream(inputStream)

            val logoFile = File(filesDir, "user_logo.png")
            val outputStream = FileOutputStream(logoFile)
            bitmap.compress(Bitmap.CompressFormat.PNG, 100, outputStream)
            outputStream.close()

            Toast.makeText(this, "✅ Logo başarıyla değiştirildi", Toast.LENGTH_SHORT).show()
            loadCurrentSettings()

        } catch (e: Exception) {
            Toast.makeText(this, "❌ Logo kaydetme hatası: ${e.message}", Toast.LENGTH_SHORT).show()
        }
    }

    // === DEMO MODE METHODS ===
    private fun getDemoMode(): DemoMode {
        val prefs = getSharedPreferences("demo_settings", Context.MODE_PRIVATE)
        val modeValue = prefs.getInt("demo_mode", 0)
        return DemoMode.values().find { it.value == modeValue } ?: DemoMode.OFF
    }

    private fun showDemoModeDialog() {
        val demoValues = DemoMode.values()
        val currentDemoMode = getDemoMode()
        var selectedModeIndex = demoValues.indexOf(currentDemoMode)

        val spinner = Spinner(this)
        val demoTitles = demoValues.map { it.title }.toTypedArray()

        val adapter = ArrayAdapter(this, android.R.layout.simple_spinner_dropdown_item, demoTitles)
        spinner.adapter = adapter
        spinner.setSelection(selectedModeIndex)

        val layout = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(50, 40, 50, 10)
            addView(spinner)
        }

        AlertDialog.Builder(this)
            .setTitle("📺 Demo Mod Seçimi")
            .setMessage("Demo modunda hangi barkod okutulursa okutulsun aynı ürün gösterilir.\n\nMevcut mod: ${currentDemoMode.title}")
            .setView(layout)
            .setPositiveButton("Kaydet") { _, _ ->
                val selectedMode = demoValues[spinner.selectedItemPosition]
                saveDemoMode(selectedMode)
            }
            .setNegativeButton("İptal", null)
            .show()
    }

    private fun saveDemoMode(demoMode: DemoMode) {
        try {
            val prefs = getSharedPreferences("demo_settings", Context.MODE_PRIVATE)
            prefs.edit()
                .putInt("demo_mode", demoMode.value)
                .putString("demo_mode_title", demoMode.title)
                .putLong("demo_mode_updated", System.currentTimeMillis())
                .apply()

            Toast.makeText(this, "✅ Demo mode ayarlandı: ${demoMode.title}", Toast.LENGTH_SHORT).show()
            loadCurrentSettings()
            Log.d(TAG, "✅ Demo mode saved: $demoMode")

        } catch (e: Exception) {
            Toast.makeText(this, "❌ Demo mode kaydedilemedi: ${e.message}", Toast.LENGTH_SHORT).show()
            Log.e(TAG, "❌ Demo mode save error", e)
        }
    }

    // === SETTINGS LOADING ===
    private fun loadCurrentSettings() {
        try {
            val settingsFile = File(filesDir, "settings.json")
            if (settingsFile.exists()) {
                val settings = JSONObject(settingsFile.readText())
                findViewById<TextView>(R.id.textCurrentPassword).text = "Mevcut şifre: ${settings.optString("password", "metisadmin")}"

                val timeout = settings.optInt("timeout_seconds", 30)
                findViewById<TextView>(R.id.textTimeoutStatus).text = "Geri dönüş süresi: $timeout saniye"
            }

            // Logo durumunu kontrol et
            val logoFile = File(filesDir, "user_logo.png")
            if (logoFile.exists()) {
                findViewById<TextView>(R.id.textLogoStatus).text = "✅ Özel logo yüklü"
            } else {
                findViewById<TextView>(R.id.textLogoStatus).text = "📷 Varsayılan logo kullanılıyor"
            }

            // Veri kaynağı durumu
            val dataSourceFile = File(filesDir, "settings.json")
            if (dataSourceFile.exists()) {
                val settings = JSONObject(dataSourceFile.readText())
                val apiUrl = settings.optString("api_url", "")
                if (apiUrl.isNotEmpty()) {
                    findViewById<TextView>(R.id.textDataSourceStatus).text = "✅ Veri kaynağı yapılandırılmış"
                } else {
                    findViewById<TextView>(R.id.textDataSourceStatus).text = "⚠️ API URL tanımlanmamış"
                }
            } else {
                findViewById<TextView>(R.id.textDataSourceStatus).text = "⚠️ Ayar dosyası bulunamadı"
            }

            // Tasarım durumu
            val designFile = File(filesDir, "display_design.json")
            if (designFile.exists()) {
                findViewById<TextView>(R.id.textDesignStatus).text = "✅ Özel tasarım mevcut"
            } else {
                findViewById<TextView>(R.id.textDesignStatus).text = "📱 Varsayılan tasarım kullanılıyor"
            }

            // Demo mode status
            val currentDemoMode = getDemoMode()
            val demoStatusText = when (currentDemoMode) {
                DemoMode.OFF -> "📱 Normal API modu (Demo kapalı)"
                DemoMode.CHOCOLATE -> "🍫 Demo: Çikolata ürünü"
                DemoMode.SHOES -> "👟 Demo: Ayakkabı stokları"
                DemoMode.WHOLESALE -> "💰 Demo: Toptancı fiyatları"
            }
            findViewById<TextView>(R.id.textDemoStatus).text = demoStatusText

            // Image settings durumu
            loadImageSettings()
            updateImageStatus()

        } catch (e: Exception) {
            Toast.makeText(this, "Ayarlar yüklenemedi: ${e.message}", Toast.LENGTH_SHORT).show()
            Log.e(TAG, "Settings load error", e)
        }
    }

    private fun loadImageSettings() {
        imageSettings = ImageSettingsManager.loadImageSettings(this)
        Log.d(TAG, "✅ Image settings loaded: $imageSettings")
    }

    private fun updateImageStatus() {
        val statusText = if (imageSettings.isImageEnabled()) {
            "✅ Görsel gösterimi aktif: ${imageSettings.getImageTypeDescription()}"
        } else {
            "📷 Görsel gösterimi kapalı"
        }
        findViewById<TextView>(R.id.textImageStatus).text = statusText
    }

    // === IMAGE SETTINGS DIALOG ===
    private fun showImageSettingsDialog() {
        val dialogView = layoutInflater.inflate(R.layout.dialog_image_settings, null)

        val switchShowImages = dialogView.findViewById<Switch>(R.id.switchShowImages)
        val spinnerImageType = dialogView.findViewById<Spinner>(R.id.spinnerImageType)
        val seekBarQuality = dialogView.findViewById<SeekBar>(R.id.seekBarQuality)
        val seekBarMaxSize = dialogView.findViewById<SeekBar>(R.id.seekBarMaxSize)
        val textQualityValue = dialogView.findViewById<TextView>(R.id.textQualityValue)
        val textMaxSizeValue = dialogView.findViewById<TextView>(R.id.textMaxSizeValue)
        val layoutImageOptions = dialogView.findViewById<LinearLayout>(R.id.layoutImageOptions)

        val imageTypeAdapter = ArrayAdapter.createFromResource(
            this,
            R.array.image_type_entries,
            android.R.layout.simple_spinner_item
        )
        imageTypeAdapter.setDropDownViewResource(android.R.layout.simple_spinner_dropdown_item)
        spinnerImageType.adapter = imageTypeAdapter

        switchShowImages.isChecked = imageSettings.showImages
        spinnerImageType.setSelection(imageSettings.imageType)
        seekBarQuality.progress = imageSettings.imageQuality
        seekBarMaxSize.progress = imageSettings.imageMaxSize
        textQualityValue.text = "${imageSettings.imageQuality}%"
        textMaxSizeValue.text = "${imageSettings.imageMaxSize}px"

        val updateVisibility = { isChecked: Boolean ->
            layoutImageOptions.visibility = if (isChecked) View.VISIBLE else View.GONE
        }
        updateVisibility(imageSettings.showImages)

        switchShowImages.setOnCheckedChangeListener { _, isChecked ->
            updateVisibility(isChecked)
        }

        seekBarQuality.setOnSeekBarChangeListener(object : SeekBar.OnSeekBarChangeListener {
            override fun onProgressChanged(seekBar: SeekBar?, progress: Int, fromUser: Boolean) {
                textQualityValue.text = "${progress}%"
            }
            override fun onStartTrackingTouch(seekBar: SeekBar?) {}
            override fun onStopTrackingTouch(seekBar: SeekBar?) {}
        })

        seekBarMaxSize.setOnSeekBarChangeListener(object : SeekBar.OnSeekBarChangeListener {
            override fun onProgressChanged(seekBar: SeekBar?, progress: Int, fromUser: Boolean) {
                textMaxSizeValue.text = "${progress}px"
            }
            override fun onStartTrackingTouch(seekBar: SeekBar?) {}
            override fun onStopTrackingTouch(seekBar: SeekBar?) {}
        })

        val dialog = AlertDialog.Builder(this)
            .setTitle("🖼️ Görsel Ayarları")
            .setView(dialogView)
            .setPositiveButton("Kaydet") { _, _ ->
                saveImageSettings(
                    switchShowImages.isChecked,
                    spinnerImageType.selectedItemPosition,
                    seekBarQuality.progress,
                    seekBarMaxSize.progress
                )
            }
            .setNegativeButton("İptal", null)
            .setNeutralButton("Test Et") { _, _ ->
                testImageSettings(
                    switchShowImages.isChecked,
                    spinnerImageType.selectedItemPosition,
                    seekBarQuality.progress,
                    seekBarMaxSize.progress
                )
            }
            .create()

        dialog.show()
    }

    private fun saveImageSettings(showImages: Boolean, imageType: Int, quality: Int, maxSize: Int) {
        try {
            imageSettings = ImageSettings(
                imageType = if (showImages) imageType else 0,
                imageQuality = quality,
                imageMaxSize = maxSize,
                showImages = showImages
            )

            ImageSettingsManager.saveImageSettings(this, imageSettings)
            updateImageStatus()
            Toast.makeText(this, "✅ Görsel ayarları kaydedildi", Toast.LENGTH_SHORT).show()

        } catch (e: Exception) {
            Toast.makeText(this, "❌ Görsel ayarları kaydedilemedi: ${e.message}", Toast.LENGTH_SHORT).show()
            Log.e(TAG, "❌ Image settings save error", e)
        }
    }

    private fun testImageSettings(showImages: Boolean, imageType: Int, quality: Int, maxSize: Int) {
        val testSettings = ImageSettings(
            imageType = if (showImages) imageType else 0,
            imageQuality = quality,
            imageMaxSize = maxSize,
            showImages = showImages
        )

        if (testSettings.isImageEnabled()) {
            val message = "✅ Görsel ayarları aktif:\n" +
                    "Format: ${testSettings.getImageTypeDescription()}\n" +
                    "Kalite: ${testSettings.imageQuality}%\n" +
                    "Boyut: ${testSettings.imageMaxSize}px"

            AlertDialog.Builder(this)
                .setTitle("🖼️ Test Sonucu")
                .setMessage(message)
                .setPositiveButton("Tamam", null)
                .show()
        } else {
            Toast.makeText(this, "⚠️ Görsel gösterimi kapalı", Toast.LENGTH_SHORT).show()
        }
    }

    // === PASSWORD & TIMEOUT DIALOGS ===
    private fun showPasswordChangeDialog() {
        val builder = AlertDialog.Builder(this)
        builder.setTitle("🔐 Yeni Şifre")

        val layout = LinearLayout(this)
        layout.orientation = LinearLayout.VERTICAL
        layout.setPadding(50, 50, 50, 50)

        val input = EditText(this)
        input.inputType = InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_VARIATION_PASSWORD
        input.hint = "Yeni şifrenizi girin"
        layout.addView(input)

        builder.setView(layout)

        builder.setPositiveButton("Değiştir") { dialog, _ ->
            val newPassword = input.text.toString()
            if (newPassword.isNotEmpty()) {
                saveNewPassword(newPassword)
            } else {
                Toast.makeText(this, "Şifre boş olamaz", Toast.LENGTH_SHORT).show()
            }
            dialog.dismiss()
        }

        builder.setNegativeButton("İptal") { dialog, _ ->
            dialog.cancel()
        }

        builder.show()
    }

    private fun saveNewPassword(newPassword: String) {
        try {
            val settingsFile = File(filesDir, "settings.json")
            val settings = if (settingsFile.exists()) {
                JSONObject(settingsFile.readText())
            } else {
                JSONObject()
            }

            settings.put("password", newPassword)
            settings.put("last_updated", System.currentTimeMillis())

            settingsFile.writeText(settings.toString(4))
            Toast.makeText(this, "✅ Şifre başarıyla değiştirildi", Toast.LENGTH_SHORT).show()
            loadCurrentSettings()

        } catch (e: Exception) {
            Toast.makeText(this, "❌ Şifre kaydedilemedi: ${e.message}", Toast.LENGTH_SHORT).show()
        }
    }

    private fun showTimeoutSettingsDialog() {
        val builder = AlertDialog.Builder(this)
        builder.setTitle("⏱️ Geri Dönüş Süresi")

        val layout = LinearLayout(this)
        layout.orientation = LinearLayout.VERTICAL
        layout.setPadding(50, 50, 50, 50)

        val label = TextView(this)
        label.text = "Ana ekrana geri dönüş süresi (saniye):"
        label.setPadding(0, 0, 0, 20)
        layout.addView(label)

        val input = EditText(this)
        input.inputType = InputType.TYPE_CLASS_NUMBER
        input.hint = "30"

        try {
            val settingsFile = File(filesDir, "settings.json")
            if (settingsFile.exists()) {
                val settings = JSONObject(settingsFile.readText())
                val currentTimeout = settings.optInt("timeout_seconds", 30)
                input.setText(currentTimeout.toString())
            }
        } catch (e: Exception) {
            input.setText("30")
        }

        layout.addView(input)
        builder.setView(layout)

        builder.setPositiveButton("Kaydet") { dialog, _ ->
            val timeoutStr = input.text.toString()
            val timeout = timeoutStr.toIntOrNull()
            if (timeout != null && timeout >= 5 && timeout <= 300) {
                saveTimeoutSetting(timeout)
            } else {
                Toast.makeText(this, "Geçerli süre giriniz (5-300 saniye)", Toast.LENGTH_SHORT).show()
            }
            dialog.dismiss()
        }

        builder.setNegativeButton("İptal") { dialog, _ ->
            dialog.cancel()
        }

        builder.show()
    }

    private fun saveTimeoutSetting(timeoutSeconds: Int) {
        try {
            val settingsFile = File(filesDir, "settings.json")
            val settings = if (settingsFile.exists()) {
                JSONObject(settingsFile.readText())
            } else {
                JSONObject()
            }

            settings.put("timeout_seconds", timeoutSeconds)
            settings.put("last_updated", System.currentTimeMillis())

            settingsFile.writeText(settings.toString(4))
            Toast.makeText(this, "✅ Geri dönüş süresi kaydedildi: $timeoutSeconds saniye", Toast.LENGTH_SHORT).show()
            loadCurrentSettings()

        } catch (e: Exception) {
            Toast.makeText(this, "❌ Ayar kaydedilemedi: ${e.message}", Toast.LENGTH_SHORT).show()
        }
    }

    // === UTILITY FUNCTIONS ===
    private fun openFileManager(file: File) {
        try {
            val intent = Intent(Intent.ACTION_VIEW)
            intent.setDataAndType(Uri.fromFile(file), "application/json")
            intent.flags = Intent.FLAG_ACTIVITY_NEW_TASK
            startActivity(Intent.createChooser(intent, "Dosyayı açın"))
        } catch (e: Exception) {
            Toast.makeText(this, "📁 Dosya: ${file.absolutePath}", Toast.LENGTH_LONG).show()
        }
    }

    // === ACTIVITY LIFECYCLE ===
    override fun onResume() {
        super.onResume()
        loadCurrentSettings()
    }
}