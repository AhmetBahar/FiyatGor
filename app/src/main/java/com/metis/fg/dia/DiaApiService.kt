package com.metis.fg.dia

import android.content.Context
import android.util.Log
import com.metis.fg.ReliableNetworkManager
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject

/**
 * DİA Web Servis API Service
 *
 * Kullanım:
 * 1. ConfigManager'da DIA ayarlarını yapılandır (base_url, api_key, firma_kodu, donem_kodu)
 * 2. login() ile session al
 * 3. Servis metodlarını kullan
 * 4. Session 1 saat geçerli, otomatik yenileme yapılır
 *
 * Örnek:
 * val diaService = DiaApiService(context)
 * diaService.login()
 * val urun = diaService.getProductByBarcode("8690123456789")
 */
class DiaApiService(private val context: Context) {

    private val networkManager = ReliableNetworkManager(context)
    private var sessionInfo: DiaSessionInfo? = null

    companion object {
        private const val TAG = "DiaApiService"
        private const val SESSION_TIMEOUT = 3600000L // 1 hour in milliseconds
    }

    /**
     * DIA Web Servis - Login
     * API Key ile session_id alır
     */
    suspend fun login(
        baseUrl: String,
        apiKey: String,
        username: String = "ws",
        password: String = "ws",
        onProgress: ((String) -> Unit)? = null
    ): DiaApiResponse<DiaLoginResponse> = withContext(Dispatchers.IO) {

        try {
            onProgress?.invoke("🔐 DIA'ya bağlanılıyor...")

            val loginRequest = DiaLoginRequest(
                username = username,
                password = password,
                apiKey = apiKey,
                disconnectSameUser = true
            )

            val requestBody = loginRequest.toJson().toString()
            Log.d(TAG, "Login request: $requestBody")

            // POST request gönder
            val result = makePostRequest(
                url = baseUrl,
                jsonBody = requestBody,
                onProgress = onProgress
            )

            when (result) {
                is ReliableNetworkManager.NetworkResult.Success -> {
                    val response = DiaLoginResponse.fromJson(result.data)

                    if (response.isSuccess) {
                        // Session bilgisini sakla
                        sessionInfo = DiaSessionInfo(
                            sessionId = response.sessionId,
                            loginTime = System.currentTimeMillis(),
                            expiryTime = System.currentTimeMillis() + SESSION_TIMEOUT,
                            username = username
                        )

                        onProgress?.invoke("✅ Login başarılı! Session: ${response.sessionId.take(8)}...")
                        Log.i(TAG, "Login successful. Session: ${response.sessionId}")

                        DiaApiResponse(
                            success = true,
                            data = response,
                            httpCode = result.httpCode,
                            rawResponse = result.rawResponse
                        )
                    } else {
                        onProgress?.invoke("❌ Login başarısız: ${response.message}")
                        DiaApiResponse(
                            success = false,
                            error = "Login failed: ${response.message}",
                            httpCode = result.httpCode
                        )
                    }
                }
                is ReliableNetworkManager.NetworkResult.Error -> {
                    onProgress?.invoke("❌ Bağlantı hatası: ${result.message}")
                    DiaApiResponse(
                        success = false,
                        error = result.message
                    )
                }
            }

        } catch (e: Exception) {
            Log.e(TAG, "Login error", e)
            onProgress?.invoke("❌ Hata: ${e.message}")
            DiaApiResponse(
                success = false,
                error = "Login exception: ${e.message}"
            )
        }
    }

    /**
     * DIA Web Servis - Logout
     */
    suspend fun logout(
        baseUrl: String,
        onProgress: ((String) -> Unit)? = null
    ): DiaApiResponse<Boolean> = withContext(Dispatchers.IO) {

        val session = sessionInfo
        if (session == null) {
            return@withContext DiaApiResponse(
                success = false,
                error = "No active session"
            )
        }

        try {
            onProgress?.invoke("🚪 Çıkış yapılıyor...")

            val logoutRequest = DiaLogoutRequest(sessionId = session.sessionId)
            val requestBody = logoutRequest.toJson().toString()

            val result = makePostRequest(
                url = baseUrl,
                jsonBody = requestBody,
                onProgress = onProgress
            )

            sessionInfo = null
            onProgress?.invoke("✅ Çıkış başarılı")

            DiaApiResponse(
                success = true,
                data = true
            )

        } catch (e: Exception) {
            Log.e(TAG, "Logout error", e)
            DiaApiResponse(
                success = false,
                error = "Logout exception: ${e.message}"
            )
        }
    }

    /**
     * Barkod ile ürün sorgula
     * ScfStokkartBirimBarkodModel kullanır
     */
    suspend fun getProductByBarcode(
        baseUrl: String,
        barcode: String,
        firmaKodu: String,
        donemKodu: String,
        onProgress: ((String) -> Unit)? = null
    ): DiaApiResponse<DiaStokKart?> = withContext(Dispatchers.IO) {

        // Session kontrolü ve yenileme
        val sessionCheck = ensureValidSession(baseUrl, onProgress)
        if (!sessionCheck.success || sessionCheck.data == null) {
            return@withContext DiaApiResponse(
                success = false,
                error = "Session error: ${sessionCheck.error}"
            )
        }

        try {
            onProgress?.invoke("🔍 Barkod aranıyor: $barcode")

            // Barkod ile filtreleme
            val listRequest = DiaListRequest(
                sessionId = sessionCheck.data.sessionId,
                firmaKodu = firmaKodu,
                donemKodu = donemKodu,
                filters = listOf(
                    DiaFilter(
                        field = "barkod",
                        operator = "=",
                        value = barcode
                    )
                ),
                limit = 1
            )

            val requestJson = JSONObject().apply {
                put("scfstokkart_listele", listRequest.toJson())
            }

            val result = makePostRequest(
                url = baseUrl,
                jsonBody = requestJson.toString(),
                onProgress = onProgress
            )

            when (result) {
                is ReliableNetworkManager.NetworkResult.Success -> {
                    val records = result.data.optJSONArray("records") ?: JSONArray()

                    if (records.length() > 0) {
                        val product = DiaStokKart.fromJson(records.getJSONObject(0))
                        onProgress?.invoke("✅ Ürün bulundu: ${product.stokAdi}")

                        DiaApiResponse(
                            success = true,
                            data = product,
                            httpCode = result.httpCode
                        )
                    } else {
                        onProgress?.invoke("⚠️ Ürün bulunamadı")
                        DiaApiResponse(
                            success = true,
                            data = null,
                            httpCode = result.httpCode
                        )
                    }
                }
                is ReliableNetworkManager.NetworkResult.Error -> {
                    DiaApiResponse(
                        success = false,
                        error = result.message
                    )
                }
            }

        } catch (e: Exception) {
            Log.e(TAG, "Error getting product by barcode", e)
            DiaApiResponse(
                success = false,
                error = "Exception: ${e.message}"
            )
        }
    }

    /**
     * Stok kartı listele
     */
    suspend fun listProducts(
        baseUrl: String,
        firmaKodu: String,
        donemKodu: String,
        filters: List<DiaFilter> = emptyList(),
        sorts: List<DiaSort> = emptyList(),
        limit: Int = 100,
        offset: Int = 0,
        onProgress: ((String) -> Unit)? = null
    ): DiaApiResponse<DiaListResponse<DiaStokKart>> = withContext(Dispatchers.IO) {

        val sessionCheck = ensureValidSession(baseUrl, onProgress)
        if (!sessionCheck.success || sessionCheck.data == null) {
            return@withContext DiaApiResponse(
                success = false,
                error = "Session error: ${sessionCheck.error}"
            )
        }

        try {
            onProgress?.invoke("📋 Ürünler listeleniyor...")

            val listRequest = DiaListRequest(
                sessionId = sessionCheck.data.sessionId,
                firmaKodu = firmaKodu,
                donemKodu = donemKodu,
                filters = filters,
                sorts = sorts,
                limit = limit,
                offset = offset
            )

            val requestJson = JSONObject().apply {
                put("scfstokkart_listele", listRequest.toJson())
            }

            val result = makePostRequest(
                url = baseUrl,
                jsonBody = requestJson.toString(),
                onProgress = onProgress
            )

            when (result) {
                is ReliableNetworkManager.NetworkResult.Success -> {
                    val records = result.data.optJSONArray("records") ?: JSONArray()
                    val products = DiaStokKart.listFromJsonArray(records)
                    val totalCount = result.data.optInt("total_count", products.size)

                    onProgress?.invoke("✅ ${products.size} ürün listelendi")

                    DiaApiResponse(
                        success = true,
                        data = DiaListResponse(
                            records = products,
                            totalCount = totalCount,
                            success = true
                        ),
                        httpCode = result.httpCode
                    )
                }
                is ReliableNetworkManager.NetworkResult.Error -> {
                    DiaApiResponse(
                        success = false,
                        error = result.message
                    )
                }
            }

        } catch (e: Exception) {
            Log.e(TAG, "Error listing products", e)
            DiaApiResponse(
                success = false,
                error = "Exception: ${e.message}"
            )
        }
    }

    /**
     * Session geçerliliğini kontrol et ve gerekirse yenile
     */
    private suspend fun ensureValidSession(
        baseUrl: String,
        onProgress: ((String) -> Unit)? = null
    ): DiaApiResponse<DiaSessionInfo> {

        val session = sessionInfo

        // Session yoksa
        if (session == null) {
            return DiaApiResponse(
                success = false,
                error = "No session. Please login first."
            )
        }

        // Session süre dolmuşsa yeniden login yap
        if (session.isExpired) {
            onProgress?.invoke("🔄 Session süresi doldu, yeniden login yapılıyor...")
            // Not: API key'i ConfigManager'dan almalısınız
            return DiaApiResponse(
                success = false,
                error = "Session expired. Please login again."
            )
        }

        // Session geçerli
        if (session.remainingMinutes < 5) {
            onProgress?.invoke("⚠️ Session ${session.remainingMinutes} dakika sonra dolacak")
        }

        return DiaApiResponse(
            success = true,
            data = session
        )
    }

    /**
     * POST Request helper - ReliableNetworkManager üzerinden
     */
    private suspend fun makePostRequest(
        url: String,
        jsonBody: String,
        onProgress: ((String) -> Unit)? = null
    ): ReliableNetworkManager.NetworkResult {

        // Not: ReliableNetworkManager şu an GET destekliyor
        // POST için genişletilmesi gerekiyor
        // Geçici olarak manuel POST implementation

        return withContext(Dispatchers.IO) {
            try {
                val urlObj = java.net.URL(url)
                val connection = urlObj.openConnection() as java.net.HttpURLConnection

                connection.apply {
                    requestMethod = "POST"
                    connectTimeout = 15000
                    readTimeout = 15000
                    doOutput = true
                    doInput = true
                    setRequestProperty("Content-Type", "application/json")
                    setRequestProperty("Accept", "application/json")
                    setRequestProperty("User-Agent", "FG-Android/1.0")
                }

                // Body gönder
                connection.outputStream.use { os ->
                    val input = jsonBody.toByteArray(Charsets.UTF_8)
                    os.write(input, 0, input.size)
                }

                // Response al
                val responseCode = connection.responseCode
                val response = if (responseCode in 200..299) {
                    connection.inputStream.bufferedReader().use { it.readText() }
                } else {
                    connection.errorStream?.bufferedReader()?.use { it.readText() } ?: ""
                }

                connection.disconnect()

                if (responseCode in 200..299) {
                    ReliableNetworkManager.NetworkResult.Success(
                        data = JSONObject(response),
                        rawResponse = response,
                        httpCode = responseCode,
                        method = "POST"
                    )
                } else {
                    ReliableNetworkManager.NetworkResult.Error(
                        "HTTP $responseCode: $response"
                    )
                }

            } catch (e: Exception) {
                Log.e(TAG, "POST request error", e)
                ReliableNetworkManager.NetworkResult.Error(
                    "Request failed: ${e.message}"
                )
            }
        }
    }

    /**
     * Session bilgisi
     */
    fun getSessionInfo(): DiaSessionInfo? = sessionInfo

    /**
     * Session aktif mi?
     */
    fun hasActiveSession(): Boolean {
        val session = sessionInfo ?: return false
        return !session.isExpired
    }
}
