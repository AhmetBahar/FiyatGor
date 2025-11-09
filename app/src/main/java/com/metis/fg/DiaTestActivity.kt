package com.metis.fg

import android.os.Bundle
import android.widget.*
import androidx.appcompat.app.AppCompatActivity
import androidx.lifecycle.lifecycleScope
import com.metis.fg.dia.DiaApiService
import com.metis.fg.dia.DiaFilter
import com.metis.fg.dia.DiaTestHelper
import com.metis.fg.manager.ConfigManager
import kotlinx.coroutines.launch

/**
 * DİA Web Servis Test Activity
 *
 * Bu activity DİA entegrasyonunu test etmek için kullanılır.
 * Ayarlar -> DIA Test menüsünden erişilebilir.
 */
class DiaTestActivity : AppCompatActivity() {

    private lateinit var configManager: ConfigManager
    private lateinit var diaApiService: DiaApiService
    private lateinit var testHelper: DiaTestHelper

    // UI Components
    private lateinit var etBaseUrl: EditText
    private lateinit var etApiKey: EditText
    private lateinit var etFirmaKodu: EditText
    private lateinit var etDonemKodu: EditText
    private lateinit var etBarcode: EditText
    private lateinit var btnLogin: Button
    private lateinit var btnLogout: Button
    private lateinit var btnSearchBarcode: Button
    private lateinit var btnListProducts: Button
    private lateinit var btnFullTest: Button
    private lateinit var btnSaveSettings: Button
    private lateinit var tvLog: TextView
    private lateinit var tvSessionInfo: TextView
    private lateinit var scrollView: ScrollView

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        // UI'yi kod ile oluştur
        createUI()

        // Initialize
        configManager = ConfigManager.getInstance(this)
        diaApiService = DiaApiService(this)
        testHelper = DiaTestHelper(this)

        // Load test credentials (otomatik doldur)
        loadTestCredentials()

        // Update session info
        updateSessionInfo()
    }

    private fun createUI() {
        val layout = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(32, 32, 32, 32)
        }

        // Title
        layout.addView(TextView(this).apply {
            text = "DİA Web Servis Test"
            textSize = 24f
            setPadding(0, 0, 0, 24)
        })

        // Session Info
        tvSessionInfo = TextView(this).apply {
            text = "Session: Yok"
            textSize = 14f
            setPadding(16, 16, 16, 16)
            setBackgroundColor(0xFFEEEEEE.toInt())
        }
        layout.addView(tvSessionInfo)

        layout.addView(TextView(this).apply {
            text = "\n⚙️ Ayarlar"
            textSize = 18f
            setPadding(0, 24, 0, 8)
        })

        // Base URL
        layout.addView(TextView(this).apply {
            text = "Base URL:"
            textSize = 14f
        })
        etBaseUrl = EditText(this).apply {
            hint = "http://192.168.1.100:8080/dia/webservice"
            setSingleLine()
        }
        layout.addView(etBaseUrl)

        // API Key
        layout.addView(TextView(this).apply {
            text = "API Key:"
            textSize = 14f
            setPadding(0, 16, 0, 0)
        })
        etApiKey = EditText(this).apply {
            hint = "xxxxx-xxxxx-xxxx-xxxx"
            setSingleLine()
        }
        layout.addView(etApiKey)

        // Firma Kodu
        layout.addView(TextView(this).apply {
            text = "Firma Kodu:"
            textSize = 14f
            setPadding(0, 16, 0, 0)
        })
        etFirmaKodu = EditText(this).apply {
            hint = "001"
            setSingleLine()
        }
        layout.addView(etFirmaKodu)

        // Dönem Kodu
        layout.addView(TextView(this).apply {
            text = "Dönem Kodu:"
            textSize = 14f
            setPadding(0, 16, 0, 0)
        })
        etDonemKodu = EditText(this).apply {
            hint = "2024"
            setSingleLine()
        }
        layout.addView(etDonemKodu)

        // Save Settings Button
        btnSaveSettings = Button(this).apply {
            text = "💾 Ayarları Kaydet"
            setOnClickListener { saveSettings() }
        }
        layout.addView(btnSaveSettings)

        layout.addView(TextView(this).apply {
            text = "\n🔧 Test İşlemleri"
            textSize = 18f
            setPadding(0, 24, 0, 8)
        })

        // Login Button
        btnLogin = Button(this).apply {
            text = "🔐 Login"
            setOnClickListener { testLogin() }
        }
        layout.addView(btnLogin)

        // Logout Button
        btnLogout = Button(this).apply {
            text = "🚪 Logout"
            setOnClickListener { testLogout() }
        }
        layout.addView(btnLogout)

        // Barcode Search
        layout.addView(TextView(this).apply {
            text = "Barkod:"
            textSize = 14f
            setPadding(0, 16, 0, 0)
        })
        etBarcode = EditText(this).apply {
            hint = "8690123456789"
            setSingleLine()
        }
        layout.addView(etBarcode)

        btnSearchBarcode = Button(this).apply {
            text = "🔍 Barkod Ara"
            setOnClickListener { testBarcodeSearch() }
        }
        layout.addView(btnSearchBarcode)

        // List Products Button
        btnListProducts = Button(this).apply {
            text = "📋 Ürün Listele (İlk 10)"
            setOnClickListener { testListProducts() }
        }
        layout.addView(btnListProducts)

        // Full Integration Test Button
        btnFullTest = Button(this).apply {
            text = "🚀 FULL TEST (Tüm Entegrasyon)"
            setBackgroundColor(0xFF4CAF50.toInt())
            setTextColor(0xFFFFFFFF.toInt())
            setOnClickListener { runFullIntegrationTest() }
        }
        layout.addView(btnFullTest)

        layout.addView(TextView(this).apply {
            text = "\n📝 Log"
            textSize = 18f
            setPadding(0, 24, 0, 8)
        })

        // Log TextView in ScrollView
        scrollView = ScrollView(this).apply {
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                400
            )
        }

        tvLog = TextView(this).apply {
            text = "Test işlemleri için yukarıdaki butonları kullanın.\n"
            textSize = 12f
            setPadding(16, 16, 16, 16)
            setBackgroundColor(0xFF000000.toInt())
            setTextColor(0xFF00FF00.toInt())
        }
        scrollView.addView(tvLog)
        layout.addView(scrollView)

        // Set content view
        setContentView(ScrollView(this).apply {
            addView(layout)
        })
    }

    private fun loadTestCredentials() {
        // Test credentials otomatik doldur
        etBaseUrl.setText(DiaTestHelper.TEST_BASE_URL)
        etApiKey.setText(DiaTestHelper.TEST_API_KEY)
        etFirmaKodu.setText(DiaTestHelper.TEST_FIRMA_KODU)
        etDonemKodu.setText(DiaTestHelper.TEST_DONEM_KODU)

        log("✅ Test credentials yüklendi")
        log("   URL: ${DiaTestHelper.TEST_BASE_URL}")
        log("   User: ${DiaTestHelper.TEST_USERNAME}")
        log("   API Key: ${DiaTestHelper.TEST_API_KEY.take(20)}...")
    }

    private fun saveSettings() {
        val success = configManager.updateDiaSettings(
            baseUrl = etBaseUrl.text.toString(),
            apiKey = etApiKey.text.toString(),
            firmaKodu = etFirmaKodu.text.toString(),
            donemKodu = etDonemKodu.text.toString(),
            enabled = true
        )

        if (success) {
            log("✅ Ayarlar kaydedildi")
            Toast.makeText(this, "Ayarlar kaydedildi", Toast.LENGTH_SHORT).show()
        } else {
            log("❌ Ayarlar kaydedilemedi")
            Toast.makeText(this, "Hata!", Toast.LENGTH_SHORT).show()
        }
    }

    private fun testLogin() {
        val baseUrl = etBaseUrl.text.toString()
        val apiKey = etApiKey.text.toString()

        if (baseUrl.isEmpty() || apiKey.isEmpty()) {
            log("❌ Base URL ve API Key gerekli!")
            Toast.makeText(this, "Base URL ve API Key gerekli!", Toast.LENGTH_SHORT).show()
            return
        }

        log("🔄 Login başlatılıyor...")
        btnLogin.isEnabled = false

        lifecycleScope.launch {
            val result = diaApiService.login(
                baseUrl = baseUrl,
                apiKey = apiKey,
                username = DiaTestHelper.TEST_USERNAME,
                password = DiaTestHelper.TEST_PASSWORD,
                onProgress = { msg -> log(msg) }
            )

            btnLogin.isEnabled = true

            if (result.success && result.data != null) {
                log("✅ Login başarılı!")
                log("   Session ID: ${result.data.sessionId}")
                log("   Code: ${result.data.code}")

                // Session'ı ConfigManager'a kaydet
                configManager.saveDiaSession(
                    result.data.sessionId,
                    System.currentTimeMillis() + 3600000
                )

                updateSessionInfo()
                Toast.makeText(this@DiaTestActivity, "Login başarılı!", Toast.LENGTH_SHORT).show()
            } else {
                log("❌ Login başarısız: ${result.error}")
                Toast.makeText(this@DiaTestActivity, "Login başarısız!", Toast.LENGTH_SHORT).show()
            }
        }
    }

    private fun testLogout() {
        val baseUrl = etBaseUrl.text.toString()

        if (!diaApiService.hasActiveSession()) {
            log("⚠️ Aktif session yok")
            return
        }

        log("🔄 Logout başlatılıyor...")
        btnLogout.isEnabled = false

        lifecycleScope.launch {
            val result = diaApiService.logout(
                baseUrl = baseUrl,
                onProgress = { msg -> log(msg) }
            )

            btnLogout.isEnabled = true

            if (result.success) {
                log("✅ Logout başarılı!")
                configManager.clearDiaSession()
                updateSessionInfo()
                Toast.makeText(this@DiaTestActivity, "Logout başarılı!", Toast.LENGTH_SHORT).show()
            } else {
                log("❌ Logout başarısız: ${result.error}")
            }
        }
    }

    private fun testBarcodeSearch() {
        val baseUrl = etBaseUrl.text.toString()
        val barcode = etBarcode.text.toString()
        val firmaKodu = etFirmaKodu.text.toString()
        val donemKodu = etDonemKodu.text.toString()

        if (barcode.isEmpty()) {
            log("❌ Barkod gerekli!")
            return
        }

        if (!diaApiService.hasActiveSession()) {
            log("❌ Önce login yapmalısınız!")
            Toast.makeText(this, "Önce login yapın!", Toast.LENGTH_SHORT).show()
            return
        }

        log("🔄 Barkod aranıyor: $barcode")
        btnSearchBarcode.isEnabled = false

        lifecycleScope.launch {
            val result = diaApiService.getProductByBarcode(
                baseUrl = baseUrl,
                barcode = barcode,
                firmaKodu = firmaKodu,
                donemKodu = donemKodu,
                onProgress = { msg -> log(msg) }
            )

            btnSearchBarcode.isEnabled = true

            if (result.success) {
                if (result.data != null) {
                    log("✅ Ürün bulundu!")
                    log("   Kod: ${result.data.stokKodu}")
                    log("   Ad: ${result.data.stokAdi}")
                    log("   Barkod: ${result.data.barkod}")
                    log("   Fiyat: ${result.data.fiyat}")
                    log("   Birim: ${result.data.birim}")
                    Toast.makeText(this@DiaTestActivity, "Ürün: ${result.data.stokAdi}", Toast.LENGTH_SHORT).show()
                } else {
                    log("⚠️ Ürün bulunamadı")
                    Toast.makeText(this@DiaTestActivity, "Ürün bulunamadı", Toast.LENGTH_SHORT).show()
                }
            } else {
                log("❌ Arama başarısız: ${result.error}")
                Toast.makeText(this@DiaTestActivity, "Arama başarısız!", Toast.LENGTH_SHORT).show()
            }
        }
    }

    private fun testListProducts() {
        val baseUrl = etBaseUrl.text.toString()
        val firmaKodu = etFirmaKodu.text.toString()
        val donemKodu = etDonemKodu.text.toString()

        if (!diaApiService.hasActiveSession()) {
            log("❌ Önce login yapmalısınız!")
            Toast.makeText(this, "Önce login yapın!", Toast.LENGTH_SHORT).show()
            return
        }

        log("🔄 Ürünler listeleniyor...")
        btnListProducts.isEnabled = false

        lifecycleScope.launch {
            val result = diaApiService.listProducts(
                baseUrl = baseUrl,
                firmaKodu = firmaKodu,
                donemKodu = donemKodu,
                limit = 10,
                onProgress = { msg -> log(msg) }
            )

            btnListProducts.isEnabled = true

            if (result.success && result.data != null) {
                log("✅ ${result.data.records.size} ürün listelendi")
                result.data.records.forEachIndexed { index, product ->
                    log("   ${index + 1}. ${product.stokKodu} - ${product.stokAdi} (${product.fiyat} TL)")
                }
                Toast.makeText(this@DiaTestActivity, "${result.data.records.size} ürün", Toast.LENGTH_SHORT).show()
            } else {
                log("❌ Listeleme başarısız: ${result.error}")
                Toast.makeText(this@DiaTestActivity, "Listeleme başarısız!", Toast.LENGTH_SHORT).show()
            }
        }
    }

    private fun runFullIntegrationTest() {
        log("🚀 Full Integration Test başlatılıyor...")
        btnFullTest.isEnabled = false

        lifecycleScope.launch {
            testHelper.runFullIntegrationTest { msg ->
                log(msg)
            }

            btnFullTest.isEnabled = true
            updateSessionInfo()
            Toast.makeText(this@DiaTestActivity, "Test tamamlandı!", Toast.LENGTH_SHORT).show()
        }
    }

    private fun log(message: String) {
        runOnUiThread {
            val timestamp = java.text.SimpleDateFormat("HH:mm:ss", java.util.Locale.getDefault())
                .format(java.util.Date())
            tvLog.append("[$timestamp] $message\n")

            // Auto scroll to bottom
            scrollView.post {
                scrollView.fullScroll(ScrollView.FOCUS_DOWN)
            }
        }
    }

    private fun updateSessionInfo() {
        val sessionInfo = diaApiService.getSessionInfo()
        if (sessionInfo != null && !sessionInfo.isExpired) {
            tvSessionInfo.text = "Session: Aktif (${sessionInfo.remainingMinutes} dk kaldı)"
            tvSessionInfo.setBackgroundColor(0xFF4CAF50.toInt())
            tvSessionInfo.setTextColor(0xFFFFFFFF.toInt())
        } else {
            tvSessionInfo.text = "Session: Yok"
            tvSessionInfo.setBackgroundColor(0xFFEEEEEE.toInt())
            tvSessionInfo.setTextColor(0xFF000000.toInt())
        }
    }
}
