package com.metis.fg

import android.content.Context
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import kotlinx.coroutines.*
import org.json.JSONObject
import java.io.*
import java.net.*
import javax.net.ssl.HttpsURLConnection

/**
 * Stabil ve güvenilir network manager
 * Hem HttpURLConnection hem OkHttp fallback ile
 */
class ReliableNetworkManager(private val context: Context) {

    companion object {
        private const val CONNECT_TIMEOUT = 15000
        private const val READ_TIMEOUT = 15000
        private const val MAX_RETRIES = 3
        private const val RETRY_DELAY = 2000L
    }

    /**
     * Ana API çağrı metodu - otomatik fallback ile
     */
    suspend fun makeApiCall(
        url: String,
        authType: String = "none",
        authValue: String = "",
        onProgress: ((String) -> Unit)? = null
    ): NetworkResult = withContext(Dispatchers.IO) {

        // Network bağlantısını kontrol et
        if (!isNetworkAvailable()) {
            return@withContext NetworkResult.Error("Network bağlantısı yok")
        }

        onProgress?.invoke("🔍 Network test ediliyor...")

        var lastError: Exception? = null

        // Strateji 1: HttpURLConnection (en stabil)
        try {
            onProgress?.invoke("📡 HttpURLConnection ile test...")
            val result = makeHttpUrlConnectionCall(url, authType, authValue)
            if (result.isSuccess()) {
                onProgress?.invoke("✅ HttpURLConnection başarılı!")
                return@withContext result
            }
        } catch (e: Exception) {
            lastError = e
            onProgress?.invoke("⚠️ HttpURLConnection hatası: ${e.message}")
        }

        // Strateji 2: Raw Socket (backup)
        try {
            onProgress?.invoke("🔌 Raw Socket ile test...")
            val result = makeRawSocketCall(url, authType, authValue)
            if (result.isSuccess()) {
                onProgress?.invoke("✅ Raw Socket başarılı!")
                return@withContext result
            }
        } catch (e: Exception) {
            lastError = e
            onProgress?.invoke("⚠️ Raw Socket hatası: ${e.message}")
        }

        // Strateji 3: OkHttp (son çare)
        try {
            onProgress?.invoke("📚 OkHttp ile test...")
            val result = makeOkHttpCall(url, authType, authValue)
            if (result.isSuccess()) {
                onProgress?.invoke("✅ OkHttp başarılı!")
                return@withContext result
            }
        } catch (e: Exception) {
            lastError = e
            onProgress?.invoke("❌ Tüm yöntemler başarısız")
        }

        NetworkResult.Error("Tüm bağlantı yöntemleri başarısız. Son hata: ${lastError?.message}")
    }

    /**
     * Strateji 1: HttpURLConnection - En stabil yöntem
     */
    private suspend fun makeHttpUrlConnectionCall(
        url: String,
        authType: String,
        authValue: String
    ): NetworkResult = withContext(Dispatchers.IO) {

        var attempt = 0
        while (attempt < MAX_RETRIES) {
            try {
                val urlObj = URL(url)
                val connection = if (urlObj.protocol.equals("https", ignoreCase = true)) {
                    (urlObj.openConnection() as HttpsURLConnection).apply {
                        // HTTPS için additional settings
                        hostnameVerifier = javax.net.ssl.HostnameVerifier { _, _ -> true }
                    }
                } else {
                    urlObj.openConnection() as HttpURLConnection
                }

                connection.apply {
                    requestMethod = "GET"
                    connectTimeout = CONNECT_TIMEOUT
                    readTimeout = READ_TIMEOUT
                    useCaches = false
                    doInput = true

                    // Basic headers
                    setRequestProperty("Accept", "application/json, text/plain, */*")
                    setRequestProperty("User-Agent", "FG-Android/1.0")
                    setRequestProperty("Connection", "close")

                    // Auth header
                    addAuthHeader(this, authType, authValue)
                }

                // Bağlantıyı kur ve response al
                val responseCode = connection.responseCode
                val responseMessage = connection.responseMessage ?: ""

                if (responseCode in 200..299) {
                    val inputStream = connection.inputStream
                    val response = inputStream.bufferedReader().use { it.readText() }
                    connection.disconnect()

                    return@withContext NetworkResult.Success(
                        data = parseJsonSafely(response),
                        rawResponse = response,
                        httpCode = responseCode,
                        method = "HttpURLConnection"
                    )
                } else {
                    val errorStream = connection.errorStream
                    val errorResponse = errorStream?.bufferedReader()?.use { it.readText() } ?: ""
                    connection.disconnect()

                    if (attempt < MAX_RETRIES - 1) {
                        attempt++
                        delay(RETRY_DELAY)
                    } else {
                        return@withContext NetworkResult.Error(
                            "HTTP $responseCode: $responseMessage. Error: $errorResponse"
                        )
                    }
                }

            } catch (e: Exception) {
                if (attempt < MAX_RETRIES - 1) {
                    attempt++
                    delay(RETRY_DELAY)
                } else {
                    throw e
                }
            }
        }

        NetworkResult.Error("HttpURLConnection: Max retry exceeded")
    }

    /**
     * Strateji 2: Raw Socket - Düşük seviye TCP bağlantısı
     */
    private suspend fun makeRawSocketCall(
        url: String,
        authType: String,
        authValue: String
    ): NetworkResult = withContext(Dispatchers.IO) {

        try {
            val urlObj = URL(url)
            val host = urlObj.host
            val port = if (urlObj.port == -1) {
                if (urlObj.protocol.equals("https", ignoreCase = true)) 443 else 80
            } else urlObj.port
            val path = if (urlObj.path.isEmpty()) "/" else urlObj.path +
                    if (urlObj.query != null) "?${urlObj.query}" else ""

            val socket = Socket()
            socket.connect(InetSocketAddress(host, port), CONNECT_TIMEOUT)
            socket.soTimeout = READ_TIMEOUT

            val output = PrintWriter(socket.getOutputStream(), true)
            val input = BufferedReader(InputStreamReader(socket.getInputStream()))

            // HTTP request oluştur
            val httpRequest = buildString {
                append("GET $path HTTP/1.1\r\n")
                append("Host: $host\r\n")
                append("Accept: application/json, text/plain, */*\r\n")
                append("User-Agent: FG-Android/1.0\r\n")
                append("Connection: close\r\n")

                // Auth header ekle
                when (authType) {
                    "bearer" -> if (authValue.isNotEmpty()) {
                        append("Authorization: Bearer $authValue\r\n")
                    }
                    "apikey" -> if (authValue.isNotEmpty()) {
                        append("X-API-Key: $authValue\r\n")
                    }
                    "basic" -> if (authValue.isNotEmpty()) {
                        append("Authorization: Basic $authValue\r\n")
                    }
                }

                append("\r\n") // Empty line to end headers
            }

            // Request gönder
            output.print(httpRequest)
            output.flush()

            // Response oku
            val statusLine = input.readLine()
            val httpCode = statusLine?.split(" ")?.getOrNull(1)?.toIntOrNull() ?: 0

            // Headers'ı atla
            var headerLine = input.readLine()
            while (headerLine != null && headerLine.isNotEmpty()) {
                headerLine = input.readLine()
            }

            // Body'yi oku - basitleştirilmiş versiyon
            val lines = mutableListOf<String>()
            var bodyLine = input.readLine()
            while (bodyLine != null) {
                lines.add(bodyLine)
                bodyLine = input.readLine()
            }

            val finalResponseBody = lines.joinToString("\n")

            socket.close()

            if (httpCode in 200..299) {
                return@withContext NetworkResult.Success(
                    data = parseJsonSafely(finalResponseBody),
                    rawResponse = finalResponseBody,
                    httpCode = httpCode,
                    method = "RawSocket"
                )
            } else {
                return@withContext NetworkResult.Error(
                    "Raw Socket - HTTP $httpCode: $finalResponseBody"
                )
            }

        } catch (e: Exception) {
            throw NetworkException("Raw Socket failed: ${e.message}", e)
        }
    }

    /**
     * Strateji 3: OkHttp - Modern library (fallback)
     */
    private suspend fun makeOkHttpCall(
        url: String,
        authType: String,
        authValue: String
    ): NetworkResult = withContext(Dispatchers.IO) {

        try {
            // Minimal OkHttp configuration
            val client = okhttp3.OkHttpClient.Builder()
                .connectTimeout(CONNECT_TIMEOUT.toLong(), java.util.concurrent.TimeUnit.MILLISECONDS)
                .readTimeout(READ_TIMEOUT.toLong(), java.util.concurrent.TimeUnit.MILLISECONDS)
                .retryOnConnectionFailure(false) // Manuel retry yapıyoruz
                .protocols(listOf(okhttp3.Protocol.HTTP_1_1)) // HTTP/2 disable
                .build()

            val requestBuilder = okhttp3.Request.Builder()
                .url(url)
                .get()
                .addHeader("Accept", "application/json, text/plain, */*")
                .addHeader("User-Agent", "FG-Android/1.0")

            // Auth header ekle
            when (authType) {
                "bearer" -> if (authValue.isNotEmpty()) {
                    requestBuilder.addHeader("Authorization", "Bearer $authValue")
                }
                "apikey" -> if (authValue.isNotEmpty()) {
                    requestBuilder.addHeader("X-API-Key", authValue)
                }
                "basic" -> if (authValue.isNotEmpty()) {
                    requestBuilder.addHeader("Authorization", "Basic $authValue")
                }
            }

            val response = client.newCall(requestBuilder.build()).execute()
            val responseBody = response.body?.string() ?: ""
            val responseCode = response.code

            response.close()

            if (responseCode in 200..299) {
                return@withContext NetworkResult.Success(
                    data = parseJsonSafely(responseBody),
                    rawResponse = responseBody,
                    httpCode = responseCode,
                    method = "OkHttp"
                )
            } else {
                return@withContext NetworkResult.Error(
                    "OkHttp - HTTP $responseCode: $responseBody"
                )
            }

        } catch (e: Exception) {
            throw NetworkException("OkHttp failed: ${e.message}", e)
        }
    }

    /**
     * Network bağlantısını kontrol et
     */
    private fun isNetworkAvailable(): Boolean {
        val connectivityManager = context.getSystemService(Context.CONNECTIVITY_SERVICE) as ConnectivityManager
        val network = connectivityManager.activeNetwork ?: return false
        val networkCapabilities = connectivityManager.getNetworkCapabilities(network) ?: return false

        return networkCapabilities.hasTransport(NetworkCapabilities.TRANSPORT_WIFI) ||
                networkCapabilities.hasTransport(NetworkCapabilities.TRANSPORT_CELLULAR) ||
                networkCapabilities.hasTransport(NetworkCapabilities.TRANSPORT_ETHERNET)
    }

    /**
     * Auth header ekleme helper
     */
    private fun addAuthHeader(connection: HttpURLConnection, authType: String, authValue: String) {
        when (authType) {
            "bearer" -> if (authValue.isNotEmpty()) {
                connection.setRequestProperty("Authorization", "Bearer $authValue")
            }
            "apikey" -> if (authValue.isNotEmpty()) {
                connection.setRequestProperty("X-API-Key", authValue)
            }
            "basic" -> if (authValue.isNotEmpty()) {
                connection.setRequestProperty("Authorization", "Basic $authValue")
            }
        }
    }

    /**
     * JSON parse - güvenli
     */
    private fun parseJsonSafely(response: String): JSONObject {
        return try {
            JSONObject(response)
        } catch (e: Exception) {
            JSONObject().put("raw_data", response)
        }
    }

    /**
     * Network sonuçları
     */
    sealed class NetworkResult {
        data class Success(
            val data: JSONObject,
            val rawResponse: String,
            val httpCode: Int,
            val method: String
        ) : NetworkResult()

        data class Error(val message: String) : NetworkResult()

        // Global extension function
        fun isSuccess(): Boolean = when (this) {
            is Success -> httpCode in 200..299
            is Error -> false
        }
    }

    /**
     * Custom exception
     */
    class NetworkException(message: String, cause: Throwable? = null) : Exception(message, cause)
}