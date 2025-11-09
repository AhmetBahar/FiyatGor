package com.metis.fg

import android.content.Context
import android.graphics.*
import android.util.AttributeSet
import android.util.Log
import android.view.View
import org.json.JSONObject
import android.util.Base64
import org.json.JSONArray

/**
 * TAM EKRAN ProductDisplayView - YENİ: Demo Mode Destekli
 * Demo modlarında özel tasarımları gösterir
 * Normal modda settings.json template'ini kullanır
 */
class ProductDisplayView @JvmOverloads constructor(
    context: Context,
    attrs: AttributeSet? = null,
    defStyleAttr: Int = 0
) : View(context, attrs, defStyleAttr) {

    private var productData: JSONObject? = null
    private var designData: JSONObject? = null
    private var debugInfo = mutableListOf<String>()
    private var showDebug = false // Debug kapalı
    private var displayDurationSeconds = 5

    // YENİ: Demo mode detection
    private var isDemoMode = false
    private var demoType = ""

    // YENİ: Demo mode'a göre dinamik canvas boyutları
    private val normalCanvasSettings = CanvasSettings()
    private var currentCanvasWidth = 800
    private var currentCanvasHeight = 600

    // Demo canvas boyutları
    private val demoCanvasWidth = 1200
    private val demoCanvasHeight = 900

    // Perfect scaling - uniform scale
    private var uniformScale = 1f
    private var scaledCanvasWidth = 0f
    private var scaledCanvasHeight = 0f
    private var offsetX = 0f
    private var offsetY = 0f

    // Paint objeler
    private val backgroundPaint = Paint().apply {
        color = Color.WHITE
        style = Paint.Style.FILL
    }

    private val borderPaint = Paint().apply {
        color = Color.BLACK
        style = Paint.Style.STROKE
        strokeWidth = 4f
    }

    private val logoPaint = Paint(Paint.ANTI_ALIAS_FLAG)

    // Text paint için better antialiasing
    private val textPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        isSubpixelText = true
        isLinearText = true
    }

    // Shape rendering için paint objects
    private val shapePaint = Paint(Paint.ANTI_ALIAS_FLAG)
    private val shapeStrokePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
    }

    // Image display için eklenen alanlar
    private var imageSettings: ImageSettings? = null
    private var productImageBitmap: Bitmap? = null
    private val imagePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        isFilterBitmap = true
    }

    // Fixed image cache
    private val fixedImageCache = mutableMapOf<String, Bitmap?>()

    companion object {
        private const val TAG = "ProductDisplayView"
    }

    // Debug helper functions
    private fun addDebug(message: String) {
        if (showDebug) {
            debugInfo.add(message)
            if (debugInfo.size > 12) debugInfo.removeAt(0)
        }
    }

    private fun clearDebug() {
        debugInfo.clear()
    }

    fun loadDesignAndShowProduct(product: JSONObject?) {
        clearDebug()
        this.productData = product

        addDebug("🔄 LOADING PRODUCT...")

        // YENİ: Demo mode detection
        detectDemoMode(product)

        loadImageSettings()
        addDebug("📸 Image settings: ${imageSettings?.isImageEnabled()}")

        processProductImage(product)
        addDebug("🖼️  Image processing done")

        // YENİ: Demo mode'a göre design yükle
        if (isDemoMode) {
            loadDemoDesign(demoType)
            addDebug("🎮 Demo design loaded: $demoType")
        } else {
            loadDesignSettings()
            addDebug("🎨 Standard design loaded")
        }

        if (product != null) {
            val fields = product.keys().asSequence().toList()
            addDebug("📋 Fields: ${fields.take(5).joinToString(", ")}")

            val imageDataLength = product.optString("image_base64", "").length
            val imageStatus = product.optString("image_status", "unknown")
            val imageDisplayEnabled = product.optBoolean("image_display_enabled", false)

            addDebug("📊 Image status: $imageStatus")
            addDebug("📏 Image data: ${imageDataLength} chars")
            addDebug("✅ Display enabled: $imageDisplayEnabled")
        }

        // Perfect scaling hesapla
        calculatePerfectScaling()
        invalidate()
    }

    // YENİ: Demo mode detection
    private fun detectDemoMode(product: JSONObject?) {
        if (product == null) {
            isDemoMode = false
            demoType = ""
            // Normal canvas settings
            currentCanvasWidth = normalCanvasSettings.Width
            currentCanvasHeight = normalCanvasSettings.Height
            return
        }

        isDemoMode = product.optBoolean("demo_mode", false)
        if (isDemoMode) {
            demoType = product.optString("demo_type", "0")
            addDebug("🎮 Demo detected: $demoType")
            Log.d(TAG, "🎮 Demo mode detected: type=$demoType")

            // YENİ: Demo için büyük canvas boyutları
            currentCanvasWidth = demoCanvasWidth
            currentCanvasHeight = demoCanvasHeight
            addDebug("📐 Demo canvas: ${demoCanvasWidth}x${demoCanvasHeight}")
        } else {
            demoType = ""
            addDebug("📱 Normal mode")
            // Normal canvas settings
            currentCanvasWidth = normalCanvasSettings.Width
            currentCanvasHeight = normalCanvasSettings.Height
        }
    }

    // YENİ: Demo-specific design loading
    private fun loadDemoDesign(demoType: String) {
        try {
            designData = when (demoType) {
                "1" -> createChocolateDemoDesign()
                "2" -> createShoesDemoDesign()
                "3" -> createWholesaleDemoDesign()
                else -> createDefaultDemoDesign()
            }

            // Demo için background ve border ayarları
            backgroundPaint.color = Color.parseColor("#F8F9FA")
            borderPaint.alpha = 0 // Demo'da border yok

            Log.d(TAG, "✅ Demo design created for type: $demoType")

        } catch (e: Exception) {
            Log.e(TAG, "❌ Demo design creation error: ${e.message}", e)
            useDefaultDesign()
        }
    }

    // YENİ: Çikolata demo tasarımı - 1200x900 koordinatları
    private fun createChocolateDemoDesign(): JSONObject {
        val elements = JSONArray()

        // Başlık - üstte ortalı, büyük
        elements.put(JSONObject().apply {
            put("type", "TEXT_FIELD")
            put("fieldName", "name")
            put("x", 75)  // 50*1.5
            put("y", 75)  // 50*1.5
            put("width", 1050) // 700*1.5
            put("height", 150) // 80*1.5
            put("fontSize", 54.0) // 36*1.5
            put("isBold", true)
            put("textColor", Color.parseColor("#2C3E50"))
            put("backgroundColor", Color.parseColor("#ECF0F1"))
            put("alignment", "CENTER")
            put("cornerRadius", 22.0) // 15*1.5
            put("padding", 22) // 15*1.5
            put("zIndex", 1)
        })

        // YENİ: Çikolata resmi - sol üstte
        elements.put(JSONObject().apply {
            put("type", "IMAGE")
            put("x", 75)
            put("y", 220)
            put("width", 300)
            put("height", 200)
            put("backgroundColor", Color.parseColor("#F5F5F5"))
            put("cornerRadius", 15.0)
            put("borderColor", Color.parseColor("#8D6E63"))
            put("borderWidth", 3.0)
            put("zIndex", 2)
        })

        // Fiyat - sağ üstte
        elements.put(JSONObject().apply {
            put("type", "TEXT_FIELD")
            put("fieldName", "price")
            put("x", 400)
            put("y", 220)
            put("width", 350)
            put("height", 90)
            put("fontSize", 48.0)
            put("isBold", true)
            put("textColor", Color.parseColor("#E74C3C"))
            put("backgroundColor", Color.parseColor("#FADBD8"))
            put("alignment", "CENTER")
            put("cornerRadius", 18.0)
            put("padding", 15)
            put("zIndex", 1)
        })

        // Marka - sağ orta
        elements.put(JSONObject().apply {
            put("type", "TEXT_FIELD")
            put("fieldName", "brand")
            put("x", 400)
            put("y", 330)
            put("width", 350)
            put("height", 90)
            put("fontSize", 36.0)
            put("textColor", Color.parseColor("#7D3C98"))
            put("backgroundColor", Color.parseColor("#F4ECF7"))
            put("alignment", "CENTER")
            put("cornerRadius", 18.0)
            put("padding", 15)
            put("zIndex", 1)
        })

        // Açıklama - alt geniş
        elements.put(JSONObject().apply {
            put("type", "TEXT_FIELD")
            put("fieldName", "description")
            put("x", 75)
            put("y", 450)
            put("width", 1050)
            put("height", 90)
            put("fontSize", 30.0)
            put("textColor", Color.parseColor("#34495E"))
            put("backgroundColor", Color.parseColor("#EBF5FB"))
            put("alignment", "CENTER")
            put("cornerRadius", 15.0)
            put("padding", 18)
            put("zIndex", 1)
        })

        // Stok durumu
        elements.put(JSONObject().apply {
            put("type", "TEXT_FIELD")
            put("fieldName", "stock")
            put("x", 75)
            put("y", 570)
            put("width", 1050)
            put("height", 75)
            put("fontSize", 27.0)
            put("isBold", true)
            put("textColor", Color.parseColor("#27AE60"))
            put("backgroundColor", Color.parseColor("#EAFAF1"))
            put("alignment", "CENTER")
            put("cornerRadius", 12.0)
            put("padding", 15)
            put("zIndex", 1)
        })


        return JSONObject().apply {
            put("elements", elements)
            put("background_color", "#FEF9E7")
            put("show_border", false)
            put("demo_type", "chocolate")
        }
    }

    // YENİ: Ayakkabı demo tasarımı - 1200x900 koordinatları + Mağaza detayları
    private fun createShoesDemoDesign(): JSONObject {
        val elements = JSONArray()

        // Ürün adı (büyük başlık)
        elements.put(JSONObject().apply {
            put("type", "TEXT_FIELD")
            put("fieldName", "name")
            put("x", 30)
            put("y", 30)
            put("width", 1140)
            put("height", 80) // Daha düşük
            put("fontSize", 42.0) // Daha küçük
            put("isBold", true)
            put("textColor", Color.WHITE)
            put("backgroundColor", Color.parseColor("#1565C0"))
            put("alignment", "CENTER")
            put("cornerRadius", 15.0)
            put("padding", 15)
            put("zIndex", 1)
        })

        // YENİ: Ayakkabı resmi - sol üstte
        elements.put(JSONObject().apply {
            put("type", "IMAGE")
            put("x", 30)
            put("y", 100)
            put("width", 300)
            put("height", 200)
            put("backgroundColor", Color.parseColor("#F5F5F5"))
            put("cornerRadius", 15.0)
            put("borderColor", Color.parseColor("#1565C0"))
            put("borderWidth", 3.0)
            put("zIndex", 2)
        })

        // Fiyat ve Marka - sağ üstte
        elements.put(JSONObject().apply {
            put("type", "TEXT_FIELD")
            put("fieldName", "price")
            put("x", 360)
            put("y", 130)
            put("width", 250)
            put("height", 70)
            put("fontSize", 32.0)
            put("isBold", true)
            put("textColor", Color.parseColor("#E65100"))
            put("backgroundColor", Color.parseColor("#FFF3E0"))
            put("alignment", "CENTER")
            put("cornerRadius", 12.0)
            put("padding", 10)
            put("zIndex", 1)
        })

        elements.put(JSONObject().apply {
            put("type", "TEXT_FIELD")
            put("fieldName", "brand")
            put("x", 630)
            put("y", 130)
            put("width", 250)
            put("height", 70)
            put("fontSize", 28.0)
            put("isBold", true)
            put("textColor", Color.parseColor("#4A148C"))
            put("backgroundColor", Color.parseColor("#F3E5F5"))
            put("alignment", "CENTER")
            put("cornerRadius", 12.0)
            put("padding", 10)
            put("zIndex", 1)
        })

        elements.put(JSONObject().apply {
            put("type", "TEXT_FIELD")
            put("fieldName", "category")
            put("x", 900)
            put("y", 130)
            put("width", 270)
            put("height", 70)
            put("fontSize", 24.0)
            put("textColor", Color.parseColor("#2E7D32"))
            put("backgroundColor", Color.parseColor("#E8F5E8"))
            put("alignment", "CENTER")
            put("cornerRadius", 12.0)
            put("padding", 10)
            put("zIndex", 1)
        })

        // Özet bilgiler - sağ alta
        elements.put(JSONObject().apply {
            put("type", "TEXT_FIELD")
            put("fieldName", "total_stock")
            put("x", 360)
            put("y", 210)
            put("width", 250)
            put("height", 60)
            put("fontSize", 22.0)
            put("isBold", true)
            put("textColor", Color.parseColor("#1B5E20"))
            put("backgroundColor", Color.parseColor("#E8F5E8"))
            put("alignment", "CENTER")
            put("cornerRadius", 12.0)
            put("padding", 8)
            put("zIndex", 1)
        })

        elements.put(JSONObject().apply {
            put("type", "TEXT_FIELD")
            put("fieldName", "most_available")
            put("x", 630)
            put("y", 210)
            put("width", 540)
            put("height", 60)
            put("fontSize", 18.0)
            put("textColor", Color.parseColor("#4A148C"))
            put("backgroundColor", Color.parseColor("#F3E5F5"))
            put("alignment", "CENTER")
            put("cornerRadius", 12.0)
            put("padding", 8)
            put("zIndex", 1)
        })

        // MAĞAZA STOK DETAYLARI başlığı
        elements.put(JSONObject().apply {
            put("type", "FREE_TEXT")
            put("freeTextContent", "🏪 MAĞAZA STOK DETAYLARI")
            put("x", 30)
            put("y", 290)
            put("width", 1140)
            put("height", 70)
            put("fontSize", 28.0)
            put("isBold", true)
            put("textColor", Color.WHITE)
            put("backgroundColor", Color.parseColor("#FF6B00"))
            put("alignment", "CENTER")
            put("cornerRadius", 12.0)
            put("padding", 8)
            put("zIndex", 1)
        })

        // MAĞAZA DETAYLARI - 3 sütunlu grid
        val stores = listOf(
            Triple("Kadıköy Mağaza", 360, Color.parseColor("#1565C0")),
            Triple("Ataşehir Mağaza", 650, Color.parseColor("#6A1B9A")),
            Triple("Üsküdar Mağaza", 940, Color.parseColor("#2E7D32"))
        )

        stores.forEach { (storeName, xPos, storeColor) ->
            // Mağaza başlığı
            elements.put(JSONObject().apply {
                put("type", "FREE_TEXT")
                put("freeTextContent", storeName)
                put("x", xPos)
                put("y", 360)
                put("width", 270)
                put("height", 50)
                put("fontSize", 20.0)
                put("isBold", true)
                put("textColor", Color.WHITE)
                put("backgroundColor", storeColor)
                put("alignment", "CENTER")
                put("cornerRadius", 8.0)
                put("padding", 6)
                put("zIndex", 1)
            })

            // Beden stokları bu mağaza için
            val sizes = listOf("39", "40", "41", "42")
            sizes.forEachIndexed { index, size ->
                val yPos = 420 + (index * 50)
                val fieldName = when (storeName) {
                    "Kadıköy Mağaza" -> "store_kadikoy_${size}_black"
                    "Ataşehir Mağaza" -> "store_atasehir_${size}_black"
                    else -> "store_maltepe_${size}_black" // Üsküdar -> Maltepe (data'da bu var)
                }

                elements.put(JSONObject().apply {
                    put("type", "TEXT_FIELD")
                    put("fieldName", fieldName)
                    put("x", xPos)
                    put("y", yPos)
                    put("width", 270)
                    put("height", 50)
                    put("fontSize", 16.0)
                    put("isBold", true)
                    put("textColor", Color.parseColor("#333333"))
                    put("backgroundColor", Color.parseColor("#F8F9FA"))
                    put("alignment", "CENTER")
                    put("cornerRadius", 6.0)
                    put("padding", 6)
                    put("zIndex", 1)
                })

                // Size label
                elements.put(JSONObject().apply {
                    put("type", "FREE_TEXT")
                    put("freeTextContent", "${size} numara:")
                    put("x", xPos - 120)
                    put("y", yPos)
                    put("width", 100)
                    put("height", 50)
                    put("fontSize", 14.0)
                    put("textColor", Color.parseColor("#666666"))
                    put("backgroundColor", Color.parseColor("#FAFAFA"))
                    put("alignment", "RIGHT")
                    put("cornerRadius", 6.0)
                    put("padding", 4)
                    put("zIndex", 1)
                })
            }
        }

        // GENEL ÖNERİLER - alt
        elements.put(JSONObject().apply {
            put("type", "FREE_TEXT")
            put("freeTextContent", "💡 En çok stok: 40 numara tüm mağazalarda mevcut")
            put("x", 30)
            put("y", 650)
            put("width", 1140)
            put("height", 60)
            put("fontSize", 20.0)
            put("isBold", true)
            put("textColor", Color.parseColor("#1B5E20"))
            put("backgroundColor", Color.parseColor("#C8E6C9"))
            put("alignment", "CENTER")
            put("cornerRadius", 10.0)
            put("padding", 8)
            put("zIndex", 1)
        })

        elements.put(JSONObject().apply {
            put("type", "FREE_TEXT")
            put("freeTextContent", "⚠️ 41 numara tüm mağazalarda tükendi - sipariş gerekli")
            put("x", 30)
            put("y", 720)
            put("width", 1140)
            put("height", 60)
            put("fontSize", 18.0)
            put("textColor", Color.parseColor("#C62828"))
            put("backgroundColor", Color.parseColor("#FFEBEE"))
            put("alignment", "CENTER")
            put("cornerRadius", 10.0)
            put("padding", 8)
            put("zIndex", 1)
        })

        return JSONObject().apply {
            put("elements", elements)
            put("background_color", "#F8F9FA")
            put("show_border", false)
            put("demo_type", "shoes")
        }
    }

    // YENİ: Toptancı demo tasarımı - 1200x900 koordinatları + Resim + Daha yüksek text alanları
    private fun createWholesaleDemoDesign(): JSONObject {
        val elements = JSONArray()

        // Başlık bölümü - ürün adı
        elements.put(JSONObject().apply {
            put("type", "TEXT_FIELD")
            put("fieldName", "name")
            put("x", 30)
            put("y", 30)
            put("width", 840) // Daha dar - resim için yer açtık
            put("height", 100) // Biraz daha yüksek
            put("fontSize", 36.0) // Biraz küçük
            put("isBold", true)
            put("textColor", Color.WHITE)
            put("backgroundColor", Color.parseColor("#C62828"))
            put("alignment", "CENTER")
            put("cornerRadius", 15.0)
            put("padding", 15)
            put("zIndex", 1)
        })

        // YENİ: Telefon resmi - sağ üstte
        elements.put(JSONObject().apply {
            put("type", "IMAGE")
            put("x", 900)
            put("y", 30)
            put("width", 270)
            put("height", 200)
            put("backgroundColor", Color.parseColor("#F5F5F5"))
            put("cornerRadius", 15.0)
            put("borderColor", Color.parseColor("#C62828"))
            put("borderWidth", 3.0)
            put("zIndex", 2)
        })

        // Model ve renk bilgileri - yükseklik artırıldı
        elements.put(JSONObject().apply {
            put("type", "TEXT_FIELD")
            put("fieldName", "model")
            put("x", 30)
            put("y", 130)
            put("width", 275)
            put("height", 60) // 50 -> 60
            put("fontSize", 22.0) // Biraz küçük
            put("textColor", Color.parseColor("#1565C0"))
            put("backgroundColor", Color.parseColor("#E3F2FD"))
            put("alignment", "CENTER")
            put("cornerRadius", 12.0)
            put("padding", 10)
            put("zIndex", 1)
        })

        elements.put(JSONObject().apply {
            put("type", "TEXT_FIELD")
            put("fieldName", "color")
            put("x", 325)
            put("y", 130)
            put("width", 275)
            put("height", 60) // 50 -> 60
            put("fontSize", 22.0)
            put("textColor", Color.parseColor("#6A1B9A"))
            put("backgroundColor", Color.parseColor("#F3E5F5"))
            put("alignment", "CENTER")
            put("cornerRadius", 12.0)
            put("padding", 10)
            put("zIndex", 1)
        })

        elements.put(JSONObject().apply {
            put("type", "TEXT_FIELD")
            put("fieldName", "storage")
            put("x", 620)
            put("y", 130)
            put("width", 250)
            put("height", 60) // 50 -> 60
            put("fontSize", 22.0)
            put("textColor", Color.parseColor("#2E7D32"))
            put("backgroundColor", Color.parseColor("#E8F5E8"))
            put("alignment", "CENTER")
            put("cornerRadius", 12.0)
            put("padding", 10)
            put("zIndex", 1)
        })

        // FİYAT BÖLÜMÜ başlığı
        elements.put(JSONObject().apply {
            put("type", "FREE_TEXT")
            put("freeTextContent", "💰 FİYAT BİLGİLERİ")
            put("x", 30)
            put("y", 200)
            put("width", 1140)
            put("height", 70) // 45 -> 50
            put("fontSize", 28.0)
            put("isBold", true)
            put("textColor", Color.WHITE)
            put("backgroundColor", Color.parseColor("#F57C00"))
            put("alignment", "CENTER")
            put("cornerRadius", 12.0)
            put("padding", 8)
            put("zIndex", 1)
        })

        // Fiyat bilgileri - 3'lü grid - yükseklik artırıldı
        elements.put(JSONObject().apply {
            put("type", "TEXT_FIELD")
            put("fieldName", "retail_price")
            put("x", 30)
            put("y", 280)
            put("width", 360)
            put("height", 70) // 60 -> 70
            put("fontSize", 26.0) // 20 -> 26
            put("isBold", true)
            put("textColor", Color.parseColor("#1565C0"))
            put("backgroundColor", Color.parseColor("#E3F2FD"))
            put("alignment", "CENTER")
            put("cornerRadius", 12.0)
            put("padding", 12)
            put("zIndex", 1)
        })

        elements.put(JSONObject().apply {
            put("type", "FREE_TEXT")
            put("freeTextContent", "Perakende Fiyat")
            put("x", 30)
            put("y", 360)
            put("width", 360)
            put("height", 50) // 30 -> 35
            put("fontSize", 18.0) // 14 -> 18
            put("textColor", Color.parseColor("#666666"))
            put("backgroundColor", Color.parseColor("#F5F5F5"))
            put("alignment", "CENTER")
            put("cornerRadius", 8.0)
            put("padding", 6)
            put("zIndex", 1)
        })

        elements.put(JSONObject().apply {
            put("type", "TEXT_FIELD")
            put("fieldName", "dealer_price")
            put("x", 420)
            put("y", 280)
            put("width", 360)
            put("height", 70) // 60 -> 70
            put("fontSize", 26.0)
            put("isBold", true)
            put("textColor", Color.parseColor("#E65100"))
            put("backgroundColor", Color.parseColor("#FFF3E0"))
            put("alignment", "CENTER")
            put("cornerRadius", 12.0)
            put("padding", 12)
            put("zIndex", 1)
        })

        elements.put(JSONObject().apply {
            put("type", "FREE_TEXT")
            put("freeTextContent", "Bayi Fiyat")
            put("x", 420)
            put("y", 360)
            put("width", 360)
            put("height", 50) // 30 -> 35
            put("fontSize", 18.0)
            put("textColor", Color.parseColor("#666666"))
            put("backgroundColor", Color.parseColor("#F5F5F5"))
            put("alignment", "CENTER")
            put("cornerRadius", 8.0)
            put("padding", 6)
            put("zIndex", 1)
        })

        elements.put(JSONObject().apply {
            put("type", "TEXT_FIELD")
            put("fieldName", "campaign_price")
            put("x", 810)
            put("y", 280)
            put("width", 360)
            put("height", 70) // 60 -> 70
            put("fontSize", 26.0)
            put("isBold", true)
            put("textColor", Color.parseColor("#C62828"))
            put("backgroundColor", Color.parseColor("#FFEBEE"))
            put("alignment", "CENTER")
            put("cornerRadius", 12.0)
            put("padding", 12)
            put("zIndex", 1)
        })

        elements.put(JSONObject().apply {
            put("type", "FREE_TEXT")
            put("freeTextContent", "Kampanya Fiyat")
            put("x", 810)
            put("y", 360)
            put("width", 360)
            put("height", 50) // 30 -> 35
            put("fontSize", 18.0)
            put("textColor", Color.parseColor("#666666"))
            put("backgroundColor", Color.parseColor("#F5F5F5"))
            put("alignment", "CENTER")
            put("cornerRadius", 8.0)
            put("padding", 6)
            put("zIndex", 1)
        })

        // SİPARİŞ BÖLÜMÜ
        elements.put(JSONObject().apply {
            put("type", "FREE_TEXT")
            put("freeTextContent", "📦 SİPARİŞ BİLGİLERİ")
            put("x", 30)
            put("y", 420)
            put("width", 555)
            put("height", 70) // 40 -> 50
            put("fontSize", 26.0) // 20 -> 26
            put("isBold", true)
            put("textColor", Color.WHITE)
            put("backgroundColor", Color.parseColor("#4A148C"))
            put("alignment", "CENTER")
            put("cornerRadius", 12.0)
            put("padding", 8)
            put("zIndex", 1)
        })

        elements.put(JSONObject().apply {
            put("type", "TEXT_FIELD")
            put("fieldName", "min_order")
            put("x", 30)
            put("y", 490)
            put("width", 270)
            put("height", 55) // 45 -> 55
            put("fontSize", 20.0) // 16 -> 20
            put("isBold", true)
            put("textColor", Color.parseColor("#4A148C"))
            put("backgroundColor", Color.parseColor("#F3E5F5"))
            put("alignment", "CENTER")
            put("cornerRadius", 10.0)
            put("padding", 8)
            put("zIndex", 1)
        })

        elements.put(JSONObject().apply {
            put("type", "TEXT_FIELD")
            put("fieldName", "stock_available")
            put("x", 315)
            put("y", 490)
            put("width", 270)
            put("height", 55) // 45 -> 55
            put("fontSize", 20.0)
            put("isBold", true)
            put("textColor", Color.parseColor("#2E7D32"))
            put("backgroundColor", Color.parseColor("#E8F5E8"))
            put("alignment", "CENTER")
            put("cornerRadius", 10.0)
            put("padding", 8)
            put("zIndex", 1)
        })

        // ÖDEME BÖLÜMÜ
        elements.put(JSONObject().apply {
            put("type", "FREE_TEXT")
            put("freeTextContent", "💳 ÖDEME SEÇENEKLERİ")
            put("x", 615)
            put("y", 420)
            put("width", 555)
            put("height", 70) // 40 -> 50
            put("fontSize", 26.0)
            put("isBold", true)
            put("textColor", Color.WHITE)
            put("backgroundColor", Color.parseColor("#2E7D32"))
            put("alignment", "CENTER")
            put("cornerRadius", 12.0)
            put("padding", 8)
            put("zIndex", 1)
        })

        elements.put(JSONObject().apply {
            put("type", "TEXT_FIELD")
            put("fieldName", "payment_cash")
            put("x", 615)
            put("y", 490)
            put("width", 555)
            put("height", 55) // 35 -> 55
            put("fontSize", 18.0) // 15 -> 18
            put("textColor", Color.parseColor("#2E7D32"))
            put("backgroundColor", Color.parseColor("#E8F5E8"))
            put("alignment", "CENTER")
            put("cornerRadius", 10.0)
            put("padding", 8)
            put("zIndex", 1)
        })

        // Kampanya süresi - yükseklik artırıldı
        elements.put(JSONObject().apply {
            put("type", "TEXT_FIELD")
            put("fieldName", "campaign_end")
            put("x", 30)
            put("y", 570)
            put("width", 1140)
            put("height", 60) // 50 -> 60
            put("fontSize", 24.0) // 18 -> 24
            put("isBold", true)
            put("textColor", Color.parseColor("#C62828"))
            put("backgroundColor", Color.parseColor("#FFEBEE"))
            put("alignment", "CENTER")
            put("cornerRadius", 12.0)
            put("padding", 12)
            put("zIndex", 1)
        })

        // YENİ: Teslimat bilgisi - en alt
        elements.put(JSONObject().apply {
            put("type", "TEXT_FIELD")
            put("fieldName", "delivery")
            put("x", 30)
            put("y", 730)
            put("width", 1140)
            put("height", 50)
            put("fontSize", 20.0)
            put("isBold", true)
            put("textColor", Color.parseColor("#1565C0"))
            put("backgroundColor", Color.parseColor("#E3F2FD"))
            put("alignment", "CENTER")
            put("cornerRadius", 12.0)
            put("padding", 10)
            put("zIndex", 1)
        })

        return JSONObject().apply {
            put("elements", elements)
            put("background_color", "#FFF8E1")
            put("show_border", false)
            put("demo_type", "wholesale")
        }
    }

    // YENİ: Default demo design - 1200x900 koordinatları
    private fun createDefaultDemoDesign(): JSONObject {
        val elements = JSONArray()

        // Basit layout
        elements.put(JSONObject().apply {
            put("type", "TEXT_FIELD")
            put("fieldName", "name")
            put("x", 75)  // 50*1.5
            put("y", 150) // 100*1.5
            put("width", 1050) // 700*1.5
            put("height", 120) // 80*1.5
            put("fontSize", 48.0) // 32*1.5
            put("isBold", true)
            put("textColor", Color.parseColor("#2C3E50"))
            put("backgroundColor", Color.parseColor("#ECF0F1"))
            put("alignment", "CENTER")
            put("cornerRadius", 22.0) // 15*1.5
            put("padding", 22) // 15*1.5
            put("zIndex", 1)
        })

        elements.put(JSONObject().apply {
            put("type", "TEXT_FIELD")
            put("fieldName", "price")
            put("x", 75)  // 50*1.5
            put("y", 330) // 220*1.5
            put("width", 1050) // 700*1.5
            put("height", 105) // 70*1.5
            put("fontSize", 42.0) // 28*1.5
            put("isBold", true)
            put("textColor", Color.parseColor("#E74C3C"))
            put("backgroundColor", Color.parseColor("#FADBD8"))
            put("alignment", "CENTER")
            put("cornerRadius", 18.0) // 12*1.5
            put("padding", 15) // 10*1.5
            put("zIndex", 1)
        })

        return JSONObject().apply {
            put("elements", elements)
            put("background_color", "#FFFFFF")
            put("show_border", false)
            put("demo_type", "default")
        }
    }

    // Perfect scaling hesaplama
    private fun calculatePerfectScaling() {
        val screenWidth = width.toFloat()
        val screenHeight = height.toFloat()

        if (screenWidth <= 0 || screenHeight <= 0) {
            uniformScale = 1f
            scaledCanvasWidth = currentCanvasWidth.toFloat()
            scaledCanvasHeight = currentCanvasHeight.toFloat()
            offsetX = 0f
            offsetY = 0f
            return
        }

        // Uniform scaling - canvas tamamen ekrana sığacak şekilde
        val scaleX = screenWidth / currentCanvasWidth.toFloat()
        val scaleY = screenHeight / currentCanvasHeight.toFloat()
        uniformScale = minOf(scaleX, scaleY)

        // Scaled canvas boyutları
        scaledCanvasWidth = currentCanvasWidth * uniformScale
        scaledCanvasHeight = currentCanvasHeight * uniformScale

        // Merkezleme offsetleri
        offsetX = (screenWidth - scaledCanvasWidth) / 2f
        offsetY = (screenHeight - scaledCanvasHeight) / 2f

        addDebug("Scale: ${String.format("%.3f", uniformScale)}")
        addDebug("Canvas: ${scaledCanvasWidth.toInt()}×${scaledCanvasHeight.toInt()}")
        addDebug("Offset: ${offsetX.toInt()},${offsetY.toInt()}")
        addDebug("Screen: ${screenWidth.toInt()}×${screenHeight.toInt()}")
    }

    private fun loadImageSettings() {
        try {
            imageSettings = ImageSettingsManager.loadImageSettings(context)
            addDebug("Image settings: ${imageSettings?.isImageEnabled()}")
            Log.d(TAG, "✅ Image settings loaded: $imageSettings")
        } catch (e: Exception) {
            Log.e(TAG, "❌ Image settings load error: ${e.message}", e)
            imageSettings = ImageSettings()
            addDebug("Image settings error")
        }
    }

    private fun processProductImage(product: JSONObject?) {
        try {
            productImageBitmap?.recycle()
            productImageBitmap = null

            addDebug("🔍 Processing image...")

            val settings = imageSettings
            if (settings == null || !settings.isImageEnabled()) {
                addDebug("❌ Image DISABLED in settings!")
                Log.d(TAG, "📷 Image display disabled")
                return
            }

            if (product == null) {
                addDebug("❌ No product data")
                return
            }

            // IMAGE VERİSİNİ TÜM OLASI YERLERDEN ARA
            var imageBase64 = ""

            // 1. Root level'da ara
            imageBase64 = product.optString("image_base64", "")

            // 2. Case-insensitive ara
            if (imageBase64.isEmpty()) {
                product.keys().forEach { key ->
                    if (key.equals("image_base64", ignoreCase = true)) {
                        imageBase64 = product.optString(key, "")
                    }
                }
            }

            val imageStatus = product.optString("image_status", "unknown")
            val imageDisplayEnabled = product.optBoolean("image_display_enabled", false)

            addDebug("🔍 Status: $imageStatus")
            addDebug("🔍 Enabled: $imageDisplayEnabled")
            addDebug("🔍 Data: ${imageBase64.length} chars")

            if (imageBase64.isEmpty()) {
                addDebug("❌ No image data")
                return
            }

            addDebug("🔄 Converting base64...")

            // Base64 string temizleme
            val cleanedBase64 = imageBase64
                .replace("\\n", "")
                .replace("\\r", "")
                .replace(" ", "")
                .trim()

            productImageBitmap = base64ToBitmap(cleanedBase64)

            if (productImageBitmap != null) {
                addDebug("✅ Image loaded: ${productImageBitmap!!.width}x${productImageBitmap!!.height}")
                Log.d(TAG, "✅ Product image loaded successfully")
            } else {
                addDebug("❌ Image decode FAILED!")
                Log.w(TAG, "⚠️ Failed to decode image data")
            }

        } catch (e: Exception) {
            addDebug("❌ Image error: ${e.message}")
            Log.e(TAG, "❌ Image processing error: ${e.message}", e)
            productImageBitmap?.recycle()
            productImageBitmap = null
        }
    }

    private fun cleanBase64String(base64String: String): String {
        var cleaned = base64String.trim()

        // Data URL formatındaysa prefix'i kaldır
        if (cleaned.startsWith("data:")) {
            val commaIndex = cleaned.indexOf(",")
            if (commaIndex != -1 && commaIndex < cleaned.length - 1) {
                cleaned = cleaned.substring(commaIndex + 1)
            }
        }

        // Whitespace'leri kaldır
        cleaned = cleaned.replace("\\s".toRegex(), "")

        return cleaned
    }

    fun base64ToBitmap(base64String: String): Bitmap? {
        return try {
            if (base64String.isEmpty()) {
                Log.w(TAG, "Base64 string is empty")
                return null
            }

            // Base64 string'in başında data URL prefix'i varsa temizle
            val cleanBase64 = cleanBase64String(base64String)

            if (cleanBase64.isEmpty()) {
                Log.w(TAG, "Cleaned base64 string is empty")
                return null
            }

            // Base64'ü byte array'e çevir
            val decodedBytes = Base64.decode(cleanBase64, Base64.DEFAULT)

            if (decodedBytes.isEmpty()) {
                Log.w(TAG, "Decoded bytes array is empty")
                return null
            }

            // Byte array'den Bitmap oluştur
            val bitmap = BitmapFactory.decodeByteArray(decodedBytes, 0, decodedBytes.size)

            if (bitmap != null) {
                Log.d(TAG, "✅ Bitmap created successfully: ${bitmap.width}x${bitmap.height}")
            } else {
                Log.w(TAG, "❌ Failed to create bitmap from decoded bytes")
            }

            bitmap

        } catch (e: IllegalArgumentException) {
            Log.e(TAG, "❌ Invalid base64 string: ${e.message}")
            null
        } catch (e: OutOfMemoryError) {
            Log.e(TAG, "❌ Out of memory while creating bitmap: ${e.message}")
            null
        } catch (e: Exception) {
            Log.e(TAG, "❌ Error converting base64 to bitmap: ${e.message}", e)
            null
        }
    }

    fun clearDisplay() {
        this.productData = null
        this.designData = null
        this.isDemoMode = false
        this.demoType = ""

        // YENİ: Canvas boyutlarını normal değerlere döndür
        currentCanvasWidth = normalCanvasSettings.Width
        currentCanvasHeight = normalCanvasSettings.Height

        productImageBitmap?.recycle()
        productImageBitmap = null

        // Clear fixed image cache
        fixedImageCache.values.forEach { it?.recycle() }
        fixedImageCache.clear()

        invalidate()
    }

    fun getDisplayDurationSeconds(): Int {
        return displayDurationSeconds
    }

    private fun loadDesignSettings() {
        try {
            val settingsFile = java.io.File(context.filesDir, "settings.json")
            if (settingsFile.exists()) {
                val settings = JSONObject(settingsFile.readText())

                // DisplayDesignActivity mantığı - direkt elements array'ini oku
                val elementsArray = settings.optJSONArray("elements")
                if (elementsArray != null && elementsArray.length() > 0) {
                    // DesignData oluştur - DisplayDesignActivity ile uyumlu
                    designData = JSONObject().apply {
                        put("elements", elementsArray)
                        put("background_color", "#FFFFFF")
                        put("show_border", true)
                        put("version", "v4_display")
                    }

                    addDebug("Design loaded")
                    addDebug("Elements: ${elementsArray.length()}")

                    // Element tiplerini debug için göster
                    val elementTypes = mutableSetOf<String>()
                    for (i in 0 until elementsArray.length()) {
                        val element = elementsArray.getJSONObject(i)
                        elementTypes.add(element.optString("type", "unknown"))
                    }
                    addDebug("Types: ${elementTypes.joinToString(",")}")

                } else {
                    // Fallback: eski format kontrol et
                    val displayDesign = settings.optJSONObject("display_design")
                    if (displayDesign != null) {
                        designData = displayDesign
                        addDebug("Legacy design loaded")
                    } else {
                        useDefaultDesign()
                        addDebug("No elements found")
                    }
                }

                // Display duration ayarları
                displayDurationSeconds = settings.optInt("display_duration_seconds", 5)

                // Background color ayarını settings'den oku
                designData?.let { design ->
                    val bgColor = settings.optString("background_color", "#FFFFFF")
                    try {
                        backgroundPaint.color = Color.parseColor(bgColor)
                    } catch (e: Exception) {
                        backgroundPaint.color = Color.WHITE
                    }

                    // Border ayarı
                    val showBorder = settings.optBoolean("show_border", true)
                    borderPaint.alpha = if (showBorder) 255 else 0
                }

            } else {
                useDefaultDesign()
                addDebug("No settings.json")
            }
        } catch (e: Exception) {
            Log.e(TAG, "❌ Design load error: ${e.message}", e)
            useDefaultDesign()
            addDebug("Error: ${e.message?.take(20)}")
        }
    }

    private fun useDefaultDesign() {
        backgroundPaint.color = Color.WHITE
        borderPaint.alpha = 255

        // Basit default design oluştur
        val elements = JSONArray()

        // Ürün adı - üstte
        elements.put(JSONObject().apply {
            put("type", "TEXT_FIELD")
            put("fieldName", "name")
            put("x", 50)
            put("y", 50)
            put("width", 700)
            put("height", 80)
            put("textSize", 48)
            put("textColor", "#000000")
            put("alignment", "CENTER")
            put("isBold", true)
        })

        // Görsel - ortada
        elements.put(JSONObject().apply {
            put("type", "IMAGE")
            put("x", 200)
            put("y", 150)
            put("width", 400)
            put("height", 400)
        })

        // Fiyat - altta
        elements.put(JSONObject().apply {
            put("type", "TEXT_FIELD")
            put("fieldName", "price")
            put("x", 50)
            put("y", 600)
            put("width", 700)
            put("height", 100)
            put("textSize", 72)
            put("textColor", "#FF0000")
            put("alignment", "CENTER")
            put("isBold", true)
        })

        designData = JSONObject().apply {
            put("elements", elements)
            put("background_color", "#FFFFFF")
            put("show_border", true)
            put("version", "default_v1")
        }

        addDebug("✅ Default design created with ${elements.length()} elements")
    }

    override fun onSizeChanged(w: Int, h: Int, oldw: Int, oldh: Int) {
        super.onSizeChanged(w, h, oldw, oldh)
        calculatePerfectScaling()
    }

    override fun onDraw(canvas: Canvas) {
        super.onDraw(canvas)

        val width = width.toFloat()
        val height = height.toFloat()

        // Background - tam ekran
        canvas.drawRect(0f, 0f, width, height, backgroundPaint)

        // Canvas transformation matrix
        canvas.save()
        canvas.translate(offsetX, offsetY)
        canvas.scale(uniformScale, uniformScale)

        // Product durumunu kontrol et
        productData?.let { product ->
            val success = product.optString("success", "true")
            val errorMessage = product.optString("error_message", "")
            val barcode = product.optString("barcode", "Bilinmiyor")

            // Image varsa her zaman başarılı kabul et
            val hasImageData = product.optString("image_base64", "").isNotEmpty() ||
                    product.optBoolean("image_display_enabled", false)

            // Debug log
            addDebug("Success: $success")
            addDebug("Has Image: $hasImageData")
            addDebug("Demo: $isDemoMode")

            when {
                // DEMO MODE her zaman çalışır
                isDemoMode -> {
                    addDebug("🎮 Drawing demo: $demoType")
                    drawElementBasedDesign(canvas)
                }
                // Image varsa direk göster - SUCCESS'E BAKMA
                hasImageData -> {
                    if (designData?.has("elements") == true) {
                        drawElementBasedDesign(canvas)
                    } else {
                        drawLegacyProductInfo(canvas, product)
                    }
                }
                // Image yoksa normal kontroller
                success == "false" -> {
                    if (errorMessage.contains("not found", ignoreCase = true) ||
                        errorMessage.contains("bulunamadı", ignoreCase = true)) {
                        drawProductNotFound(canvas, barcode)
                    } else {
                        drawErrorState(canvas, barcode, errorMessage)
                    }
                }
                errorMessage.isNotEmpty() -> {
                    drawErrorState(canvas, barcode, errorMessage)
                }
                designData?.has("elements") == true -> {
                    drawElementBasedDesign(canvas)
                }
                else -> {
                    drawLegacyProductInfo(canvas, product)
                }
            }
        } ?: run {
            drawEmptyState(canvas)
        }

        canvas.restore()

        // Border - tam ekran üzerinde
        if (borderPaint.alpha > 0) {
            canvas.drawRect(0f, 0f, width, height, borderPaint)
        }

        // Debug info çiz (scaled space dışında)
        if (showDebug) {
            drawDebugInfo(canvas)
        }
    }

    private fun drawDebugInfo(canvas: Canvas) {
        val debugPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.RED
            textSize = 14f
            typeface = Typeface.DEFAULT_BOLD
        }

        val bgPaint = Paint().apply {
            color = Color.parseColor("#88000000") // Semi-transparent black
            style = Paint.Style.FILL
        }

        val maxWidth = debugInfo.maxOfOrNull { debugPaint.measureText(it) } ?: 300f
        val bgRect = RectF(5f, 5f, maxWidth + 20f, debugInfo.size * 22f + 15f)
        canvas.drawRoundRect(bgRect, 8f, 8f, bgPaint)

        var yPos = 20f
        debugInfo.forEach { info ->
            canvas.drawText(info, 10f, yPos, debugPaint)
            yPos += 16f
        }

        val statusText = if (isDemoMode) {
            "🎮 DEMO: $demoType"
        } else if (productImageBitmap != null) {
            "🖼️ IMAGE OK"
        } else {
            "❌ NO IMAGE"
        }

        val statusPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = when {
                isDemoMode -> Color.CYAN
                productImageBitmap != null -> Color.GREEN
                else -> Color.RED
            }
            textSize = 24f
            typeface = Typeface.DEFAULT_BOLD
            setShadowLayer(2f, 1f, 1f, Color.BLACK)
        }

        canvas.drawText(statusText, width - 200f, 30f, statusPaint)
    }

    private fun drawElementBasedDesign(canvas: Canvas) {
        addDebug("Drawing elements")

        // Elementleri z-index'e göre sırala ve çiz
        designData?.optJSONArray("elements")?.let { elementsArray ->
            val elements = mutableListOf<JSONObject>()
            for (i in 0 until elementsArray.length()) {
                elements.add(elementsArray.getJSONObject(i))
            }

            // Z-index'e göre sırala
            elements.sortedBy { it.optInt("zIndex", 0) }.forEach { elementJson ->
                drawElement(canvas, elementJson)
            }
        }
    }

    private fun drawElement(canvas: Canvas, elementJson: JSONObject) {
        val type = elementJson.optString("type", "TEXT_FIELD")
        val isVisible = elementJson.optBoolean("isVisible", true)

        if (!isVisible) return

        // Element rect'ini margin ile hesapla - DESIGN COORDINATES (scale edilmeden önce)
        val margin = elementJson.optInt("margin", 8)
        val x = elementJson.optInt("x", 0)
        val y = elementJson.optInt("y", 0)
        val width = elementJson.optInt("width", 200)
        val height = elementJson.optInt("height", 40)

        val rect = RectF(
            (x + margin).toFloat(),
            (y + margin).toFloat(),
            (x + width - margin).toFloat(),
            (y + height - margin).toFloat()
        )

        // Rotation ve scale transformasyonları
        val rotation = elementJson.optDouble("rotation", 0.0).toFloat()
        val scaleX = elementJson.optDouble("scaleX", 1.0).toFloat()
        val scaleY = elementJson.optDouble("scaleY", 1.0).toFloat()

        canvas.save()
        if (rotation != 0f) {
            canvas.rotate(rotation, rect.centerX(), rect.centerY())
        }
        if (scaleX != 1f || scaleY != 1f) {
            canvas.scale(scaleX, scaleY, rect.centerX(), rect.centerY())
        }

        // Element tipine göre çiz
        try {
            when (type) {
                "TEXT_FIELD" -> drawTextField(canvas, elementJson, rect)
                "TEXT" -> drawTextElement(canvas, elementJson, rect)
                "FREE_TEXT" -> {
                    // DisplayDesignActivity mantığı - FREE_TEXT aslında TextField gibi
                    // Sadece freeTextContent field'ını kullanıyor
                    val modifiedJson = JSONObject(elementJson.toString()).apply {
                        // freeTextContent'i label olarak kullan
                        val freeTextContent = elementJson.optString("freeTextContent", "")
                        if (freeTextContent.isNotEmpty()) {
                            put("label", freeTextContent)
                            put("fieldName", "") // Field name temizle
                        }
                    }
                    drawTextField(canvas, modifiedJson, rect)
                }
                "IMAGE" -> drawImageElement(canvas, elementJson, rect)
                "LOGO" -> drawLogoElement(canvas, elementJson, rect)
                "FIXED_IMAGE" -> drawFixedImageElement(canvas, elementJson, rect)
                "SHAPE" -> drawShapeElement(canvas, elementJson, rect)
                "PRODUCT_INFO" -> drawTextField(canvas, elementJson, rect)
                "GROUP" -> drawTextField(canvas, elementJson, rect)
                else -> {
                    // Test placeholder
                    val testPaint = Paint().apply {
                        color = Color.BLUE
                        style = Paint.Style.FILL
                    }
                    canvas.drawRect(rect, testPaint)

                    val testTextPaint = Paint().apply {
                        color = Color.WHITE
                        textSize = 16f
                        textAlign = Paint.Align.CENTER
                    }
                    canvas.drawText("TIP: $type", rect.centerX(), rect.centerY(), testTextPaint)
                }
            }
        } catch (e: Exception) {
            Log.e(TAG, "❌ Element drawing error for type $type: ${e.message}", e)
            addDebug("Error: $type - ${e.message?.take(10)}")
            // Fallback - basit placeholder çiz
            drawErrorPlaceholder(canvas, rect, "ERROR")
        }

        canvas.restore()
    }

    private fun drawTextField(canvas: Canvas, elementJson: JSONObject, rect: RectF) {
        val fieldName = elementJson.optString("fieldName", "")
        val label = elementJson.optString("label", "")
        val textColor = elementJson.optInt("textColor", Color.BLACK)
        val fontSize = elementJson.optDouble("fontSize", 16.0).toFloat()
        val isBold = elementJson.optBoolean("isBold", false)
        val isItalic = elementJson.optBoolean("isItalic", false)
        val isUnderline = elementJson.optBoolean("isUnderline", false)
        val alignment = elementJson.optString("alignment", "LEFT")
        val backgroundColor = elementJson.optInt("backgroundColor", Color.parseColor("#F8F9FA"))
        val cornerRadius = elementJson.optDouble("cornerRadius", 8.0).toFloat()
        val borderColor = elementJson.optInt("borderColor", Color.GRAY)
        val borderWidth = elementJson.optDouble("borderWidth", 1.0).toFloat()
        val padding = elementJson.optInt("padding", 8)

        // Background
        if (backgroundColor != Color.TRANSPARENT) {
            val bgPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = backgroundColor
                style = Paint.Style.FILL
            }
            canvas.drawRoundRect(rect, cornerRadius, cornerRadius, bgPaint)
        }

        // Border
        if (borderWidth > 0) {
            val borderPaintLocal = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = borderColor
                style = Paint.Style.STROKE
                strokeWidth = borderWidth
            }
            canvas.drawRoundRect(rect, cornerRadius, cornerRadius, borderPaintLocal)
        }

        // Text
        textPaint.apply {
            color = textColor
            textSize = fontSize
            isFakeBoldText = isBold
            isUnderlineText = isUnderline
            textSkewX = if (isItalic) -0.25f else 0f
        }

        // Field değerini doğru yerden bul
        val displayText = when {
            fieldName.isNotEmpty() -> {
                // Backend response yapısına göre product object'i içinde ara
                val product = productData?.optJSONObject("product")
                var productValue: String? = null

                if (product != null) {
                    // Önce product object içinde ara
                    productValue = product.optString(fieldName, null)

                    // Eğer bulunamadıysa case-insensitive ara
                    if (productValue.isNullOrEmpty()) {
                        val keys = product.keys().asSequence().toList()
                        val matchingKey = keys.find { it.equals(fieldName, ignoreCase = true) }
                        if (matchingKey != null) {
                            productValue = product.optString(matchingKey, null)
                        }
                    }
                }

                // Fallback: Root level'da ara (backward compatibility)
                if (productValue.isNullOrEmpty()) {
                    productValue = productData?.optString(fieldName, null)
                    if (productValue.isNullOrEmpty()) {
                        val keys = productData?.keys()?.asSequence()?.toList() ?: emptyList()
                        val matchingKey = keys.find { it.equals(fieldName, ignoreCase = true) }
                        if (matchingKey != null) {
                            productValue = productData?.optString(matchingKey, null)
                        }
                    }
                }

                if (productValue != null && productValue.isNotEmpty()) {
                    productValue
                } else {
                    "" // Boş string - hiçbir şey gösterme
                }
            }
            label.isNotEmpty() -> label
            else -> ""
        }

        // Boş text ise çizme
        if (displayText.isEmpty()) return

        // Text bounds ve alignment
        val textBounds = Rect()
        textPaint.getTextBounds(displayText, 0, displayText.length, textBounds)

        val paddedRect = RectF(
            rect.left + padding,
            rect.top + padding,
            rect.right - padding,
            rect.bottom - padding
        )

        val textX = when (alignment) {
            "CENTER" -> paddedRect.centerX() - textBounds.width() / 2f
            "RIGHT" -> paddedRect.right - textBounds.width()
            else -> paddedRect.left // LEFT
        }

        val textY = paddedRect.centerY() + textBounds.height() / 2f

        // Text çiz
        canvas.save()
        canvas.clipRect(paddedRect)
        canvas.drawText(displayText, textX, textY, textPaint)
        canvas.restore()
    }

    private fun drawTextElement(canvas: Canvas, elementJson: JSONObject, rect: RectF) {
        // TEXT element için TextField ile aynı logic ama label kullan
        val modifiedJson = JSONObject(elementJson.toString()).apply {
            put("fieldName", "") // Field name'i temizle, sadece label kullan
        }
        drawTextField(canvas, modifiedJson, rect)
    }

    private fun drawImageElement(canvas: Canvas, elementJson: JSONObject, rect: RectF) {
        try {
            val backgroundColor = elementJson.optInt("backgroundColor", Color.parseColor("#F5F5F5"))
            val cornerRadius = elementJson.optDouble("cornerRadius", 8.0).toFloat()
            val borderColor = elementJson.optInt("borderColor", Color.parseColor("#E0E0E0"))
            val borderWidth = elementJson.optDouble("borderWidth", 2.0).toFloat()

            // Background
            val bgPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = backgroundColor
                style = Paint.Style.FILL
            }
            canvas.drawRoundRect(rect, cornerRadius, cornerRadius, bgPaint)

            // Gerçek product image'ı var mı kontrol et
            if (productImageBitmap != null && imageSettings?.isImageEnabled() == true) {
                drawProductImageInRect(canvas, rect, cornerRadius)
                Log.d(TAG, "🎨 Product image drawn in element")
            } else {
                val reason = when {
                    imageSettings?.isImageEnabled() != true -> "Görsel kapalı"
                    productImageBitmap == null -> "Görsel yok"
                    else -> "Görsel hatası"
                }
                drawImagePlaceholder(canvas, rect, reason)
                Log.d(TAG, "📷 Image placeholder: $reason")
            }

            // Border
            if (borderWidth > 0) {
                val borderPaintLocal = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    color = borderColor
                    style = Paint.Style.STROKE
                    strokeWidth = borderWidth
                }
                canvas.drawRoundRect(rect, cornerRadius, cornerRadius, borderPaintLocal)
            }

        } catch (e: Exception) {
            Log.e(TAG, "❌ Image element drawing error: ${e.message}", e)
            drawImagePlaceholder(canvas, rect, "Hata")
        }
    }

    private fun drawProductImageInRect(canvas: Canvas, rect: RectF, cornerRadius: Float = 0f) {
        val bitmap = productImageBitmap ?: return

        try {
            // Image'ı rect içine aspect ratio koruyarak sığdır
            val bitmapWidth = bitmap.width.toFloat()
            val bitmapHeight = bitmap.height.toFloat()
            val rectWidth = rect.width()
            val rectHeight = rect.height()

            // Scale hesapla (aspect ratio koruyarak)
            val scale = minOf(rectWidth / bitmapWidth, rectHeight / bitmapHeight)
            val scaledWidth = bitmapWidth * scale
            val scaledHeight = bitmapHeight * scale

            // Merkezi position
            val centerX = rect.centerX()
            val centerY = rect.centerY()
            val left = centerX - scaledWidth / 2
            val top = centerY - scaledHeight / 2

            val destRect = RectF(left, top, left + scaledWidth, top + scaledHeight)

            // Image'ı çiz
            canvas.save()

            if (cornerRadius > 0) {
                val path = Path()
                path.addRoundRect(rect, cornerRadius, cornerRadius, Path.Direction.CW)
                canvas.clipPath(path)
            } else {
                canvas.clipRect(rect)
            }

            canvas.drawBitmap(bitmap, null, destRect, imagePaint)
            canvas.restore()

        } catch (e: Exception) {
            Log.e(TAG, "❌ Product image drawing error: ${e.message}", e)
        }
    }

    private fun drawImagePlaceholder(canvas: Canvas, rect: RectF, reason: String) {
        // Icon
        val iconPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#BDBDBD")
            textSize = minOf(rect.width(), rect.height()) * 0.3f
            textAlign = Paint.Align.CENTER
        }
        canvas.drawText("🖼️", rect.centerX(), rect.centerY() - 5f, iconPaint)

        // Reason text
        val reasonPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#757575")
            textSize = minOf(rect.width(), rect.height()) * 0.15f
            textAlign = Paint.Align.CENTER
        }
        canvas.drawText(reason, rect.centerX(), rect.centerY() + 25f, reasonPaint)
    }

    private fun drawLogoElement(canvas: Canvas, elementJson: JSONObject, rect: RectF) {
        try {
            val logoFile = java.io.File(context.filesDir, "user_logo.png")
            if (logoFile.exists()) {
                val bitmap = BitmapFactory.decodeFile(logoFile.absolutePath)
                if (bitmap != null) {
                    canvas.drawBitmap(bitmap, null, rect, logoPaint)
                    return
                }
            }
        } catch (e: Exception) {
            // Placeholder'a geç
        }

        drawPlaceholder(canvas, rect, "🏢 LOGO")
    }

    private fun drawFixedImageElement(canvas: Canvas, elementJson: JSONObject, rect: RectF) {
        val fixedImagePath = elementJson.optString("fixedImagePath", "")
        val fixedImageName = elementJson.optString("fixedImageName", "")
        val cornerRadius = elementJson.optDouble("cornerRadius", 8.0).toFloat()

        if (fixedImagePath.isNotEmpty()) {
            // Cache'den yükle veya oluştur
            var bitmap = fixedImageCache[fixedImagePath]
            if (bitmap == null) {
                try {
                    val imageFile = java.io.File(fixedImagePath)
                    if (imageFile.exists()) {
                        bitmap = BitmapFactory.decodeFile(imageFile.absolutePath)
                        fixedImageCache[fixedImagePath] = bitmap
                    }
                } catch (e: Exception) {
                    Log.e(TAG, "❌ Fixed image load error: ${e.message}", e)
                }
            }

            if (bitmap != null && !bitmap.isRecycled) {
                // Image'ı rect'e fit et
                val srcRect = Rect(0, 0, bitmap.width, bitmap.height)
                canvas.save()

                // Clip to rounded rect if needed
                if (cornerRadius > 0) {
                    val path = Path()
                    path.addRoundRect(rect, cornerRadius, cornerRadius, Path.Direction.CW)
                    canvas.clipPath(path)
                }

                canvas.drawBitmap(bitmap, srcRect, rect, imagePaint)
                canvas.restore()
                return
            }
        }

        // Placeholder
        drawImagePlaceholder(canvas, rect, fixedImageName.ifEmpty { "Sabit Resim" })
    }

    private fun drawShapeElement(canvas: Canvas, elementJson: JSONObject, rect: RectF) {
        val shapeType = elementJson.optString("shapeType", "RECTANGLE")
        val lineDirection = elementJson.optString("lineDirection", "HORIZONTAL")
        val fillColor = elementJson.optInt("fillColor", Color.TRANSPARENT)
        val strokeColor = elementJson.optInt("strokeColor", Color.BLACK)
        val strokeWidthValue = elementJson.optDouble("strokeWidth", 2.0).toFloat()
        val cornerRadius = elementJson.optDouble("cornerRadius", 8.0).toFloat()

        // Fill paint
        shapePaint.apply {
            color = fillColor
            style = Paint.Style.FILL
        }

        // Stroke paint
        shapeStrokePaint.apply {
            color = strokeColor
            strokeWidth = strokeWidthValue
            style = Paint.Style.STROKE
        }

        when (shapeType) {
            "RECTANGLE" -> {
                if (fillColor != Color.TRANSPARENT) {
                    canvas.drawRoundRect(rect, cornerRadius, cornerRadius, shapePaint)
                }
                if (strokeWidthValue > 0) {
                    canvas.drawRoundRect(rect, cornerRadius, cornerRadius, shapeStrokePaint)
                }
            }

            "ROUNDED_RECT" -> {
                val radius = minOf(rect.width(), rect.height()) / 4f
                if (fillColor != Color.TRANSPARENT) {
                    canvas.drawRoundRect(rect, radius, radius, shapePaint)
                }
                if (strokeWidthValue > 0) {
                    canvas.drawRoundRect(rect, radius, radius, shapeStrokePaint)
                }
            }

            "CIRCLE" -> {
                val radius = minOf(rect.width(), rect.height()) / 2f
                val centerX = rect.centerX()
                val centerY = rect.centerY()

                if (fillColor != Color.TRANSPARENT) {
                    canvas.drawCircle(centerX, centerY, radius, shapePaint)
                }
                if (strokeWidthValue > 0) {
                    canvas.drawCircle(centerX, centerY, radius, shapeStrokePaint)
                }
            }

            "OVAL" -> {
                if (fillColor != Color.TRANSPARENT) {
                    canvas.drawOval(rect, shapePaint)
                }
                if (strokeWidthValue > 0) {
                    canvas.drawOval(rect, shapeStrokePaint)
                }
            }

            "LINE" -> {
                if (strokeWidthValue > 0) {
                    when (lineDirection) {
                        "HORIZONTAL" -> {
                            canvas.drawLine(rect.left, rect.centerY(), rect.right, rect.centerY(), shapeStrokePaint)
                        }
                        "VERTICAL" -> {
                            canvas.drawLine(rect.centerX(), rect.top, rect.centerX(), rect.bottom, shapeStrokePaint)
                        }
                        "DIAGONAL_TL_BR" -> {
                            canvas.drawLine(rect.left, rect.top, rect.right, rect.bottom, shapeStrokePaint)
                        }
                        "DIAGONAL_TR_BL" -> {
                            canvas.drawLine(rect.right, rect.top, rect.left, rect.bottom, shapeStrokePaint)
                        }
                    }
                }
            }
        }
    }

    private fun drawPlaceholder(canvas: Canvas, rect: RectF, text: String) {
        // Background
        val placeholderPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.LTGRAY
            style = Paint.Style.FILL
        }
        canvas.drawRoundRect(rect, 8f, 8f, placeholderPaint)

        // Border
        val borderPaintLocal = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.GRAY
            style = Paint.Style.STROKE
            strokeWidth = 2f
            pathEffect = DashPathEffect(floatArrayOf(10f, 5f), 0f)
        }
        canvas.drawRoundRect(rect, 8f, 8f, borderPaintLocal)

        // Text
        val textPaintLocal = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.DKGRAY
            textSize = minOf(rect.width(), rect.height()) * 0.2f
            textAlign = Paint.Align.CENTER
        }
        canvas.drawText(text, rect.centerX(), rect.centerY() + 6f, textPaintLocal)
    }

    private fun drawErrorPlaceholder(canvas: Canvas, rect: RectF, text: String) {
        // Error background
        val errorPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#FFEBEE")
            style = Paint.Style.FILL
        }
        canvas.drawRoundRect(rect, 8f, 8f, errorPaint)

        // Error text
        val textPaintLocal = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#F44336")
            textSize = minOf(rect.width(), rect.height()) * 0.15f
            textAlign = Paint.Align.CENTER
        }
        canvas.drawText(text, rect.centerX(), rect.centerY(), textPaintLocal)
    }

    private fun drawLegacyProductInfo(canvas: Canvas, product: JSONObject) {
        // Legacy mode - design coordinates kullan
        val textPaintBold = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.BLACK
            textSize = 32f
            typeface = Typeface.DEFAULT_BOLD
        }

        val subtextPaintGray = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.GRAY
            textSize = 24f
        }

        var yPos = 64f

        val productName = product.optString("name", product.optString("productName", "Bilinmeyen Ürün"))
        canvas.drawText(productName, 32f, yPos, textPaintBold)
        yPos += 48f

        val barcode = product.optString("barcode", "")
        if (barcode.isNotEmpty()) {
            canvas.drawText("Barkod: $barcode", 32f, yPos, subtextPaintGray)
            yPos += 36f
        }

        val price = product.optString("price", "")
        if (price.isNotEmpty()) {
            canvas.drawText("Fiyat: $price", 32f, yPos, textPaintBold)
            yPos += 48f
        }

        // Legacy modda da image göster (eğer varsa)
        if (productImageBitmap != null && imageSettings?.isImageEnabled() == true) {
            val imageRect = RectF(32f, yPos, 300f, yPos + 200f)
            drawProductImageInRect(canvas, imageRect)
            addDebug("Legacy image drawn")
        }
    }

    private fun drawEmptyState(canvas: Canvas) {
        val textPaintGray = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.GRAY
            textSize = 28f
            textAlign = Paint.Align.CENTER
        }

        canvas.drawText(
            "Ürün bilgisi bekleniyor...",
            currentCanvasWidth / 2f,
            currentCanvasHeight / 2f,
            textPaintGray
        )
    }

    private fun drawErrorState(canvas: Canvas, barcode: String, errorMessage: String) {
        val centerX = currentCanvasWidth / 2f
        val centerY = currentCanvasHeight / 2f

        val errorBgPaint = Paint().apply {
            color = Color.parseColor("#FFFAF0")
            style = Paint.Style.FILL
        }
        canvas.drawRect(0f, 0f, currentCanvasWidth.toFloat(), currentCanvasHeight.toFloat(), errorBgPaint)

        val errorPaintOrange = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#FF6B00")
            textSize = 32f
            textAlign = Paint.Align.CENTER
            typeface = Typeface.DEFAULT_BOLD
        }
        canvas.drawText("BAĞLANTI HATASI", centerX, centerY, errorPaintOrange)

        val barcodePaintGray = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#666666")
            textSize = 24f
            textAlign = Paint.Align.CENTER
        }
        canvas.drawText("Barkod: $barcode", centerX, centerY + 50f, barcodePaintGray)
    }

    private fun drawProductNotFound(canvas: Canvas, barcode: String) {
        val centerX = currentCanvasWidth / 2f
        val centerY = currentCanvasHeight / 2f

        val notFoundBgPaint = Paint().apply {
            color = Color.parseColor("#FFF5F5")
            style = Paint.Style.FILL
        }
        canvas.drawRect(0f, 0f, currentCanvasWidth.toFloat(), currentCanvasHeight.toFloat(), notFoundBgPaint)

        val titlePaintRed = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#C0392B")
            textSize = 36f
            textAlign = Paint.Align.CENTER
            typeface = Typeface.DEFAULT_BOLD
        }
        canvas.drawText("ÜRÜN BULUNAMADI", centerX, centerY, titlePaintRed)

        val barcodePaintGray = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#7F8C8D")
            textSize = 24f
            textAlign = Paint.Align.CENTER
        }
        canvas.drawText("Barkod: $barcode", centerX, centerY + 50f, barcodePaintGray)
    }

    // Cleanup method
    fun cleanup() {
        try {
            productImageBitmap?.recycle()
            productImageBitmap = null

            fixedImageCache.values.forEach { it?.recycle() }
            fixedImageCache.clear()

            Log.d(TAG, "🗑️ ProductDisplayView resources cleaned up")
        } catch (e: Exception) {
            Log.e(TAG, "❌ Cleanup error: ${e.message}", e)
        }
    }
}