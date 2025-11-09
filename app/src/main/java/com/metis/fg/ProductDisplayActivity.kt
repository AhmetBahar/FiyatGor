package com.metis.fg

import android.os.Build
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.util.Log
import android.view.View
import android.view.WindowInsets
import android.view.WindowInsetsController
import android.widget.Toast
import androidx.appcompat.app.AppCompatActivity
import org.json.JSONObject
import java.io.File

class ProductDisplayActivity : AppCompatActivity() {

    private lateinit var productDisplayView: ProductDisplayView
    private var displayDuration = 5000L

    // NEW: Image settings
    private var imageSettings = ImageSettings()

    companion object {
        private const val TAG = "ProductDisplayActivity"
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        // Tam ekran mod - Android sürümüne göre
        //setupFullscreenMode()

        // Action bar'ı gizle
        supportActionBar?.hide()

        // NEW: Image settings'i yükle
        loadImageSettings()

        // ProductDisplayView'i oluştur
        productDisplayView = ProductDisplayView(this)
        setContentView(productDisplayView)

        // Intent'ten ürün verilerini al
        val productData = getProductDataFromIntent()

        // NEW: Image data'yı işle ve ekle
        val processedProductData = processImageData(productData)

        // Tasarlanan layout'u yükle ve ürün verilerini göster
        productDisplayView.loadDesignAndShowProduct(processedProductData)

        // Display süresini settings.json'dan oku
        loadDisplaySettings()

        // Otomatik geri dönüş
        Handler(Looper.getMainLooper()).postDelayed({
            finish()
        }, displayDuration)

        Log.d(TAG, "✅ ProductDisplayActivity started with image support")
    }

    override fun onWindowFocusChanged(hasFocus: Boolean) {
        super.onWindowFocusChanged(hasFocus)
        if (hasFocus) {
            setupFullscreenMode()
        }
    }
    // NEW: Image settings'i yükle
    private fun loadImageSettings() {
        try {
            imageSettings = ImageSettingsManager.loadImageSettings(this)

            // ✅ TOAST DEBUG - Logcat yerine
            /*Toast.makeText(this,
                "📸 Image Settings:\n" +
                        "Type: ${imageSettings.imageType} (${imageSettings.getImageTypeDescription()})\n" +
                        "Show: ${imageSettings.showImages}\n" +
                        "Enabled: ${imageSettings.isImageEnabled()}",
                Toast.LENGTH_LONG).show()*/

            Log.d(TAG, "✅ Image settings loaded: $imageSettings")
        } catch (e: Exception) {
            Log.e(TAG, "❌ Image settings load error: ${e.message}", e)
            Toast.makeText(this, "❌ Image settings error: ${e.message}", Toast.LENGTH_LONG).show()
            imageSettings = ImageSettings() // Default settings (now enabled)
        }
    }

    // NEW: Image data'yı işle
    private fun processImageData(productData: JSONObject): JSONObject {
        try {
            // ✅ TOAST DEBUG
            /*Toast.makeText(this,
                "🔍 Image Processing:\n" +
                        "Settings enabled: ${imageSettings.isImageEnabled()}\n" +
                        "Product keys: ${productData.keys().asSequence().take(3).toList()}",
                Toast.LENGTH_LONG).show()*/

            // Image settings kontrolü
            if (!imageSettings.isImageEnabled()) {
                Toast.makeText(this, "❌ Image display DISABLED in settings!", Toast.LENGTH_LONG).show()
                Log.d(TAG, "📷 Image display disabled in settings")
                productData.put("image_display_enabled", false)
                productData.put("image_disabled_reason", "Görsel gösterimi ayarlarda kapalı")
                return productData
            }

            // IMAGE VERİSİNİ TÜM OLASI YERLERDEN ARA
            var imageBase64 = ""
            var imageStatus = "unknown"

            // 1. Önce root level'da ara
            imageBase64 = productData.optString("image_base64", "")

            // 2. Eğer boşsa field isimlerini kontrol et (case-insensitive)
            if (imageBase64.isEmpty()) {
                productData.keys().forEach { key ->
                    if (key.equals("image_base64", ignoreCase = true)) {
                        imageBase64 = productData.optString(key, "")
                    }
                }
            }

            // 3. Hala boşsa ve imageType=3 (Dosya yolu) ise ImageUrl'yi base64'e çevir
            if (imageBase64.isEmpty() && imageSettings.imageType == 3) {
                val imageUrl = productData.optString("ImageUrl", "")
                if (imageUrl.isNotEmpty()) {
                    Toast.makeText(this, "📁 Image path found: $imageUrl", Toast.LENGTH_SHORT).show()
                    // NOT: Dosya yolu backend'de base64'e çevrilmeli
                    imageStatus = "file_path_mode"
                }
            }

            // ✅ IMAGE DATA TOAST
            /*Toast.makeText(this,
                "📊 Image Data:\n" +
                        "Status: $imageStatus\n" +
                        "Data length: ${imageBase64.length}\n" +
                        "Image type setting: ${imageSettings.imageType}",
                Toast.LENGTH_LONG).show()*/

            Log.d(TAG, "📸 Processing image data:")
            Log.d(TAG, "  - Status: $imageStatus")
            Log.d(TAG, "  - Data length: ${imageBase64.length}")
            Log.d(TAG, "  - Settings: ${imageSettings.getImageTypeDescription()}")

            // Image durumunu belirle
            if (imageBase64.isNotEmpty()) {
                productData.put("image_base64", imageBase64)
                productData.put("image_display_enabled", true)
                productData.put("image_display_status", "✅ Resim hazır")
                productData.put("image_status", "success")

                //Toast.makeText(this, "✅ Image ready! Length: ${imageBase64.length}", Toast.LENGTH_SHORT).show()
            } else {
                productData.put("image_display_enabled", false)
                productData.put("image_display_status", "📷 Resim verisi bulunamadı")
                productData.put("image_status", "no_data")

                Toast.makeText(this, "❌ No image data found", Toast.LENGTH_LONG).show()
            }

            // Debug info ekle
            if (BuildConfig.DEBUG) {
                productData.put("debug_image_settings", imageSettings.toJson())
                productData.put("debug_image_length", imageBase64.length)
            }

        } catch (e: Exception) {
            Log.e(TAG, "❌ Image processing error: ${e.message}", e)
            Toast.makeText(this, "❌ Image processing error: ${e.message}", Toast.LENGTH_LONG).show()
            productData.put("image_display_enabled", false)
            productData.put("image_display_status", "❌ Resim işleme hatası")
            productData.put("image_error", e.message)
        }

        return productData
    }

    private fun setupFullscreenMode() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            window.setDecorFitsSystemWindows(false)
            window.insetsController?.let { controller ->
                controller.hide(WindowInsets.Type.statusBars() or WindowInsets.Type.navigationBars())
                controller.systemBarsBehavior = WindowInsetsController.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
            }
        } else {
            @Suppress("DEPRECATION")
            window.decorView.systemUiVisibility = (
                    View.SYSTEM_UI_FLAG_FULLSCREEN or
                            View.SYSTEM_UI_FLAG_HIDE_NAVIGATION or
                            View.SYSTEM_UI_FLAG_IMMERSIVE_STICKY
                    )
        }
    }

    private fun getProductDataFromIntent(): JSONObject {
        val productJson = JSONObject()

        try {
            // JSON string kontrolü
            val jsonString = intent.getStringExtra("productJson")
            if (jsonString != null) {
                //Toast.makeText(this, "✅ JSON string bulundu: ${jsonString.length} chars", Toast.LENGTH_SHORT).show()

                val parsedJson = JSONObject(jsonString)

                val imageBase64 = parsedJson.optString("image_base64", "")
               /* Toast.makeText(this,
                    "📸 JSON içinde image: ${imageBase64.length} chars\n" +
                            "Keys: ${parsedJson.keys().asSequence().take(5).toList()}",
                    Toast.LENGTH_LONG).show()*/

                return parsedJson
            } else {
                Toast.makeText(this, "⚠️ JSON string yok, extras kontrol ediliyor", Toast.LENGTH_SHORT).show()
            }

            // Intent extras kontrolü
            intent.extras?.let { bundle ->
                Toast.makeText(this, "📦 Intent extras: ${bundle.size()} items", Toast.LENGTH_SHORT).show()

                for (key in bundle.keySet()) {
                    when (val value = bundle.get(key)) {
                        is String -> productJson.put(key, value)
                        is Int -> productJson.put(key, value)
                        is Long -> productJson.put(key, value)
                        is Double -> productJson.put(key, value)
                        is Boolean -> productJson.put(key, value)
                        else -> productJson.put(key, value.toString())
                    }
                }
            } ?: run {
                Toast.makeText(this, "❌ Intent extras null!", Toast.LENGTH_LONG).show()
            }

            // Test data ekleme
            if (productJson.length() == 0) {
                Toast.makeText(this, "⚠️ Hiç veri yok - test verisi ekleniyor", Toast.LENGTH_LONG).show()
                productJson.apply {
                    put("test_name", "Test Ürün")
                    put("test_price", "₺50.00")
                    put("test_description", "Test açıklama")
                    put("barcode", "TEST123")
                    put("debug_info", "Test verisi - gerçek backend verisi gelmedi")
                }
            } else {
                Toast.makeText(this, "✅ Final data: ${productJson.length()} fields ready", Toast.LENGTH_SHORT).show()
            }

        } catch (e: Exception) {
            Toast.makeText(this, "❌ Intent error: ${e.message}", Toast.LENGTH_LONG).show()
            productJson.put("error_message", "Intent okuma hatası: ${e.message}")
        }

        return productJson
    }

    // NEW: Test için basit image oluştur
    private fun getTestImageBase64(): String {
        return try {
            // Basit test image (64x64 blue square) Base64
            "/9j/4AAQSkZJRgABAQEAYABgAAD//gA7Q1JFQVRPUjogZ2QtanBlZyB2MS4wICh1c2luZyBJSkcgSlBFRyB2NjIpLCBxdWFsaXR5ID0gODAK/9sAQwAGBAUGBQQGBgUGBwcGCAoQCgoJCQoUDg8MEBcUGBgXFBYWGh0lHxobIxwWFiAsICMmJykqKRkfLTAtKDAlKCko/9sAQwEHBwcKCAoTCgoTKBoWGigoKCgoKCgoKCgoKCgoKCgoKCgoKCgoKCgoKCgoKCgoKCgoKCgoKCgoKCgoKCgoKCgo/8AAEQgAQABAAwEiAAIRAQMRAf/EAB8AAAEFAQEBAQEBAAAAAAAAAAABAgMEBQYHCAkKC//EALUQAAIBAwMCBAMFBQQEAAABfQECAwAEEQUSITFBBhNRYQcicRQygZGhCCNCscEVUtHwJDNicoIJChYXGBkaJSYnKCkqNDU2Nzg5OkNERUZHSElKU1RVVldYWVpjZGVmZ2hpanN0dXZ3eHl6g4SFhoeIiYqSk5SVlpeYmZqio6Slpqeoqaqys7S1tre4ubrCw8TFxsfIycrS09TV1tfY2drh4uPk5ebn6Onq8fLz9PX29/j5+v/EAB8BAAMBAQEBAQEBAQEAAAAAAAABAgMEBQYHCAkKC//EALURAAIBAgQEAwQHBQQEAAECdwABAgMRBAUhMQYSQVEHYXETIjKBkRRCobHwCRPR4fEVYnKCCQoWFxgZGiUmJygpKjQ1Njc4OTpDREVGR0hJSlNUVVZXWFlaY2RlZmdoaWpzdHV2d3h5eoOEhYaHiImKkpOUlZaXmJmaoqOkpaanqKmqsrO0tba3uLm6wsPExcbHyMnK0tPU1dbX2Nna4eLj5OXm5+jp6vHy8/T19vf4+fr/2gAMAwEAAhEDEQA/APf6KKKACiiigAooooAKKKKACiiigAooooAKKKKACiiigAooooAKKKKACiiigAooooAKKKKACiiigAooooAKKKKACiiigAooooAKKKKACiiigAooooAKKKKACiiigAooooAKKKKACiiigAooooAKKKKACiiigAooooAKKKKACiiigAooooAKKKKACiiigAooooAKKKKACiiigAooooAKKKKACiiigD/2Q=="
        } catch (e: Exception) {
            Log.e(TAG, "❌ Test image creation error", e)
            ""
        }
    }

    private fun loadDisplaySettings() {
        try {
            val settingsFile = File(filesDir, "settings.json")
            if (settingsFile.exists()) {
                val settings = JSONObject(settingsFile.readText())
                // display_duration veya timeout_seconds field'ını ara
                var durationSeconds = settings.optInt("display_duration_seconds", -1)
                if (durationSeconds == -1) {
                    // Fallback: timeout_seconds
                    durationSeconds = settings.optInt("timeout_seconds", 5)
                }
                displayDuration = (durationSeconds * 1000).toLong()

                // Display süresini sınırla (1-30 saniye arası)
                displayDuration = displayDuration.coerceIn(1000L, 30000L)

                Log.d(TAG, "✅ Display duration loaded: ${displayDuration}ms")
            } else {
                Log.d(TAG, "📄 No settings file, using default duration: ${displayDuration}ms")
            }
        } catch (e: Exception) {
            Log.e(TAG, "❌ Display settings load error: ${e.message}", e)
            displayDuration = 5000L
        }
    }

    override fun onBackPressed() {
        Log.d(TAG, "🔙 Back pressed, finishing activity")
        super.onBackPressed()
        finish()
    }

    override fun onResume() {
        super.onResume()
        // Tekrar full screen yap (sistem UI geri gelirse)
        setupFullscreenMode()
        Log.d(TAG, "🔄 Activity resumed, fullscreen mode restored")
    }

    override fun onDestroy() {
        super.onDestroy()

        // NEW: Image resources cleanup
        productDisplayView.cleanup()

        Log.d(TAG, "🗑️ ProductDisplayActivity destroyed")
    }

    // Test için debug metodu - NEW: Image info eklendi
    private fun addDebugInfo(): JSONObject {
        return JSONObject().apply {
            put("debug_info", "ProductDisplayActivity başarıyla çalışıyor")
            put("device_model", Build.MODEL)
            put("android_version", Build.VERSION.RELEASE)
            put("display_duration", displayDuration)
            put("timestamp", System.currentTimeMillis())

            // NEW: Image debug info
            put("image_settings_enabled", imageSettings.isImageEnabled())
            put("image_type", imageSettings.imageType)
            put("image_type_description", imageSettings.getImageTypeDescription())
            put("image_quality", imageSettings.imageQuality)
            put("image_max_size", imageSettings.imageMaxSize)
        }
    }
}