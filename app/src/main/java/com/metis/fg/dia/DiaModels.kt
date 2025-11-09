package com.metis.fg.dia

import org.json.JSONArray
import org.json.JSONObject

/**
 * DİA Web Servis API - Data Models
 * https://doc.dia.com.tr
 */

/**
 * Login Request
 */
data class DiaLoginRequest(
    val username: String = "ws",
    val password: String = "ws",
    val apiKey: String,
    val disconnectSameUser: Boolean = true
) {
    fun toJson(): JSONObject {
        return JSONObject().apply {
            put("login", JSONObject().apply {
                put("username", username)
                put("password", password)
                put("disconnect_same_user", disconnectSameUser.toString())
                put("params", JSONObject().apply {
                    put("apikey", apiKey)
                })
            })
        }
    }
}

/**
 * Login Response
 */
data class DiaLoginResponse(
    val code: String,
    val sessionId: String,
    val message: String = ""
) {
    val isSuccess: Boolean
        get() = code == "200" && sessionId.isNotEmpty()

    companion object {
        fun fromJson(json: JSONObject): DiaLoginResponse {
            return DiaLoginResponse(
                code = json.optString("code", ""),
                sessionId = json.optString("msg", ""),
                message = json.optString("message", "")
            )
        }
    }
}

/**
 * Logout Request
 */
data class DiaLogoutRequest(
    val sessionId: String
) {
    fun toJson(): JSONObject {
        return JSONObject().apply {
            put("logout", JSONObject().apply {
                put("session_id", sessionId)
            })
        }
    }
}

/**
 * List Request - Listeleme servisi için
 */
data class DiaListRequest(
    val sessionId: String,
    val firmaKodu: String,
    val donemKodu: String,
    val filters: List<DiaFilter> = emptyList(),
    val sorts: List<DiaSort> = emptyList(),
    val limit: Int = 100,
    val offset: Int = 0,
    val params: Map<String, Any> = emptyMap()
) {
    fun toJson(): JSONObject {
        return JSONObject().apply {
            put("session_id", sessionId)
            put("firma_kodu", firmaKodu)
            put("donem_kodu", donemKodu)

            if (filters.isNotEmpty()) {
                put("filters", JSONArray().apply {
                    filters.forEach { filter ->
                        put(filter.toJson())
                    }
                })
            }

            if (sorts.isNotEmpty()) {
                put("sorts", JSONArray().apply {
                    sorts.forEach { sort ->
                        put(sort.toJson())
                    }
                })
            }

            put("limit", limit)
            put("offset", offset)

            if (params.isNotEmpty()) {
                put("params", JSONObject(params))
            }
        }
    }
}

/**
 * Filter - Filtreleme için
 */
data class DiaFilter(
    val field: String,
    val operator: String, // "=", "!=", "IN", "NOT IN", "LIKE", ">", "<", ">=", "<="
    val value: String
) {
    fun toJson(): JSONObject {
        return JSONObject().apply {
            put("field", field)
            put("operator", operator)
            put("value", value)
        }
    }
}

/**
 * Sort - Sıralama için
 */
data class DiaSort(
    val field: String,
    val sortType: String = "ASC" // "ASC" veya "DESC"
) {
    fun toJson(): JSONObject {
        return JSONObject().apply {
            put("field", field)
            put("sorttype", sortType)
        }
    }
}

/**
 * Stok Kartı - ScfStokkartModel
 */
data class DiaStokKart(
    val id: String = "",
    val stokKodu: String = "",
    val stokAdi: String = "",
    val barkod: String = "",
    val birim: String = "",
    val fiyat: Double = 0.0,
    val kdvOrani: Double = 0.0,
    val stokGrubu: String = "",
    val aciklama: String = "",
    val aktif: Boolean = true,
    val rawData: JSONObject = JSONObject()
) {
    companion object {
        fun fromJson(json: JSONObject): DiaStokKart {
            return DiaStokKart(
                id = json.optString("id", ""),
                stokKodu = json.optString("stokkodu", json.optString("stok_kodu", "")),
                stokAdi = json.optString("stokadi", json.optString("stok_adi", "")),
                barkod = json.optString("barkod", ""),
                birim = json.optString("birim", ""),
                fiyat = json.optDouble("fiyat", 0.0),
                kdvOrani = json.optDouble("kdvorani", json.optDouble("kdv_orani", 0.0)),
                stokGrubu = json.optString("stokgrubu", json.optString("stok_grubu", "")),
                aciklama = json.optString("aciklama", ""),
                aktif = json.optBoolean("aktif", true),
                rawData = json
            )
        }

        fun listFromJsonArray(jsonArray: JSONArray): List<DiaStokKart> {
            val list = mutableListOf<DiaStokKart>()
            for (i in 0 until jsonArray.length()) {
                list.add(fromJson(jsonArray.getJSONObject(i)))
            }
            return list
        }
    }
}

/**
 * Fiyat Kartı - ScfFiyatkartModel
 */
data class DiaFiyatKart(
    val id: String = "",
    val stokId: String = "",
    val fiyatTipi: String = "",
    val fiyat: Double = 0.0,
    val paraBirimi: String = "TRY",
    val gecerlilikTarihi: String = "",
    val rawData: JSONObject = JSONObject()
) {
    companion object {
        fun fromJson(json: JSONObject): DiaFiyatKart {
            return DiaFiyatKart(
                id = json.optString("id", ""),
                stokId = json.optString("stok_id", ""),
                fiyatTipi = json.optString("fiyat_tipi", ""),
                fiyat = json.optDouble("fiyat", 0.0),
                paraBirimi = json.optString("para_birimi", "TRY"),
                gecerlilikTarihi = json.optString("gecerlilik_tarihi", ""),
                rawData = json
            )
        }
    }
}

/**
 * API Response Wrapper
 */
data class DiaApiResponse<T>(
    val success: Boolean,
    val data: T? = null,
    val error: String? = null,
    val httpCode: Int = 0,
    val rawResponse: String = ""
)

/**
 * List Response
 */
data class DiaListResponse<T>(
    val records: List<T>,
    val totalCount: Int,
    val success: Boolean,
    val error: String? = null
)

/**
 * Session Info
 */
data class DiaSessionInfo(
    val sessionId: String,
    val loginTime: Long,
    val expiryTime: Long, // 1 hour = 3600000 ms
    val username: String,
    val firmaKodu: String = "",
    val donemKodu: String = ""
) {
    val isExpired: Boolean
        get() = System.currentTimeMillis() > expiryTime

    val remainingMinutes: Long
        get() = ((expiryTime - System.currentTimeMillis()) / 60000).coerceAtLeast(0)
}
