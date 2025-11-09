package com.metis.fg.dia

import android.content.Context
import android.util.Log
import com.metis.fg.manager.ConfigManager
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/**
 * DİA Test Helper - Entegrasyonu test etmek için
 */
class DiaTestHelper(private val context: Context) {

    companion object {
        private const val TAG = "DiaTestHelper"

        // Test credentials - Gerçek bilgiler
        const val TEST_BASE_URL = "https://entropi.ws.dia.com.tr/api/v3/"
        const val TEST_USERNAME = "wsuser"
        const val TEST_PASSWORD = "bahaT4121"
        const val TEST_API_KEY = "3eb5f0bc-c785-4951-a48f-11dfa4fc836f"
        const val TEST_FIRMA_KODU = "001"
        const val TEST_DONEM_KODU = "2024"
    }

    private val configManager = ConfigManager.getInstance(context)
    private val diaApiService = DiaApiService(context)

    /**
     * Test ayarlarını ConfigManager'a kaydet
     */
    fun saveTestSettings(): Boolean {
        Log.i(TAG, "Saving test settings to ConfigManager")

        val success = configManager.updateDiaSettings(
            baseUrl = TEST_BASE_URL,
            apiKey = TEST_API_KEY,
            firmaKodu = TEST_FIRMA_KODU,
            donemKodu = TEST_DONEM_KODU,
            enabled = true
        )

        // Username ve password'u de kaydet
        if (success) {
            configManager.setSetting("dia_username", TEST_USERNAME)
            configManager.setSetting("dia_password", TEST_PASSWORD)
        }

        return success
    }

    /**
     * Tam login testi
     */
    suspend fun testLogin(onProgress: ((String) -> Unit)? = null): DiaApiResponse<DiaLoginResponse> {
        return withContext(Dispatchers.IO) {
            onProgress?.invoke("🔐 Login test başlatılıyor...")
            onProgress?.invoke("   URL: $TEST_BASE_URL")
            onProgress?.invoke("   User: $TEST_USERNAME")
            onProgress?.invoke("   API Key: ${TEST_API_KEY.take(20)}...")

            val result = diaApiService.login(
                baseUrl = TEST_BASE_URL,
                apiKey = TEST_API_KEY,
                username = TEST_USERNAME,
                password = TEST_PASSWORD,
                onProgress = onProgress
            )

            if (result.success && result.data != null) {
                // Session'ı kaydet
                configManager.saveDiaSession(
                    result.data.sessionId,
                    System.currentTimeMillis() + 3600000 // 1 saat
                )
                onProgress?.invoke("✅ Session kaydedildi: ${result.data.sessionId.take(16)}...")
            }

            result
        }
    }

    /**
     * Barkod ile ürün arama testi
     */
    suspend fun testBarcodeSearch(
        barcode: String,
        onProgress: ((String) -> Unit)? = null
    ): DiaApiResponse<DiaStokKart?> {
        return withContext(Dispatchers.IO) {
            onProgress?.invoke("🔍 Barkod arama testi: $barcode")

            diaApiService.getProductByBarcode(
                baseUrl = TEST_BASE_URL,
                barcode = barcode,
                firmaKodu = TEST_FIRMA_KODU,
                donemKodu = TEST_DONEM_KODU,
                onProgress = onProgress
            )
        }
    }

    /**
     * Ürün listeleme testi
     */
    suspend fun testListProducts(
        limit: Int = 10,
        onProgress: ((String) -> Unit)? = null
    ): DiaApiResponse<DiaListResponse<DiaStokKart>> {
        return withContext(Dispatchers.IO) {
            onProgress?.invoke("📋 Ürün listeleme testi (limit: $limit)")

            diaApiService.listProducts(
                baseUrl = TEST_BASE_URL,
                firmaKodu = TEST_FIRMA_KODU,
                donemKodu = TEST_DONEM_KODU,
                limit = limit,
                onProgress = onProgress
            )
        }
    }

    /**
     * Logout testi
     */
    suspend fun testLogout(onProgress: ((String) -> Unit)? = null): DiaApiResponse<Boolean> {
        return withContext(Dispatchers.IO) {
            val result = diaApiService.logout(
                baseUrl = TEST_BASE_URL,
                onProgress = onProgress
            )

            if (result.success) {
                configManager.clearDiaSession()
            }

            result
        }
    }

    /**
     * Tam entegrasyon testi - Tüm adımları test et
     */
    suspend fun runFullIntegrationTest(onProgress: ((String) -> Unit)? = null): TestReport {
        val report = TestReport()

        onProgress?.invoke("═══════════════════════════════════════")
        onProgress?.invoke("🚀 DİA Full Integration Test Başlatıldı")
        onProgress?.invoke("═══════════════════════════════════════\n")

        // 1. Login
        onProgress?.invoke("📍 Test 1: Login")
        val loginResult = testLogin(onProgress)
        report.loginSuccess = loginResult.success
        report.loginMessage = if (loginResult.success) {
            "✅ Login başarılı"
        } else {
            "❌ Login başarısız: ${loginResult.error}"
        }
        onProgress?.invoke("")

        if (!loginResult.success) {
            onProgress?.invoke("❌ Login başarısız, test sonlandırılıyor")
            return report
        }

        // 2. Ürün Listeleme
        onProgress?.invoke("📍 Test 2: Ürün Listeleme")
        val listResult = testListProducts(5, onProgress)
        report.listSuccess = listResult.success
        report.listMessage = if (listResult.success && listResult.data != null) {
            "✅ ${listResult.data.records.size} ürün listelendi"
        } else {
            "❌ Listeleme başarısız: ${listResult.error}"
        }
        onProgress?.invoke("")

        // 3. Barkod Arama (ilk ürünün barkodu ile)
        if (listResult.success && listResult.data != null && listResult.data.records.isNotEmpty()) {
            val firstProduct = listResult.data.records.first()
            if (firstProduct.barkod.isNotEmpty()) {
                onProgress?.invoke("📍 Test 3: Barkod Arama")
                val barcodeResult = testBarcodeSearch(firstProduct.barkod, onProgress)
                report.barcodeSuccess = barcodeResult.success
                report.barcodeMessage = if (barcodeResult.success && barcodeResult.data != null) {
                    "✅ Barkod ile ürün bulundu: ${barcodeResult.data.stokAdi}"
                } else {
                    "❌ Barkod arama başarısız: ${barcodeResult.error}"
                }
                onProgress?.invoke("")
            }
        }

        // 4. Logout
        onProgress?.invoke("📍 Test 4: Logout")
        val logoutResult = testLogout(onProgress)
        report.logoutSuccess = logoutResult.success
        report.logoutMessage = if (logoutResult.success) {
            "✅ Logout başarılı"
        } else {
            "❌ Logout başarısız: ${logoutResult.error}"
        }

        onProgress?.invoke("\n═══════════════════════════════════════")
        onProgress?.invoke("📊 Test Raporu:")
        onProgress?.invoke("═══════════════════════════════════════")
        onProgress?.invoke(report.loginMessage)
        onProgress?.invoke(report.listMessage)
        onProgress?.invoke(report.barcodeMessage)
        onProgress?.invoke(report.logoutMessage)
        onProgress?.invoke("\nSonuç: ${if (report.isAllSuccess) "✅ TÜM TESTLER BAŞARILI" else "❌ BAZI TESTLER BAŞARISIZ"}")
        onProgress?.invoke("═══════════════════════════════════════")

        return report
    }

    /**
     * Session durumunu kontrol et
     */
    fun checkSessionStatus(): String {
        val sessionInfo = diaApiService.getSessionInfo()
        return if (sessionInfo != null && !sessionInfo.isExpired) {
            "✅ Aktif session var (${sessionInfo.remainingMinutes} dk kaldı)"
        } else {
            "❌ Session yok veya süresi dolmuş"
        }
    }

    /**
     * Ayarları yazdır
     */
    fun printSettings(): String {
        val settings = configManager.getDiaSettings()
        return """
        DİA Ayarları:
        ━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━
        Enabled: ${settings["enabled"]}
        Base URL: ${settings["base_url"]}
        API Key: ${(settings["api_key"] as? String)?.take(20)}...
        Username: ${settings["username"]}
        Firma: ${settings["firma_kodu"]}
        Dönem: ${settings["donem_kodu"]}
        Auto Sync: ${settings["auto_sync"]}
        ━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━
        """.trimIndent()
    }

    /**
     * Test raporu
     */
    data class TestReport(
        var loginSuccess: Boolean = false,
        var loginMessage: String = "",
        var listSuccess: Boolean = false,
        var listMessage: String = "",
        var barcodeSuccess: Boolean = false,
        var barcodeMessage: String = "",
        var logoutSuccess: Boolean = false,
        var logoutMessage: String = ""
    ) {
        val isAllSuccess: Boolean
            get() = loginSuccess && listSuccess && logoutSuccess
    }
}
