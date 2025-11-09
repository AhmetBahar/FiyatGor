package com.metis.fg

import android.graphics.Color

// Element türleri - YENİ TIPLER EKLENDİ
enum class ElementType {
    TEXT_FIELD,      // Veri gösterir (fieldName ile)
    TEXT,            // Sadece text
    FREE_TEXT,       // Serbest metin (DB bağımsız)
    IMAGE,           // Görsel alanı
    LOGO,            // Logo alanı
    FIXED_IMAGE,     // Sabit resim
    SHAPE,           // Geometrik şekiller
    PRODUCT_INFO,    // Ürün bilgisi
    GROUP            // Element grubu
}

// Text hizalama türleri
enum class Alignment {
    LEFT,
    CENTER,
    RIGHT,
    TOP,
    MIDDLE,
    BOTTOM
}

// YENİ: Shape türleri
enum class ShapeType {
    RECTANGLE,       // Dikdörtgen
    CIRCLE,          // Daire
    LINE,            // Çizgi
    ROUNDED_RECT,    // Yuvarlatılmış dikdörtgen
    OVAL             // Oval
}

// YENİ: Line direction
enum class LineDirection {
    HORIZONTAL,      // Yatay
    VERTICAL,        // Dikey
    DIAGONAL_TL_BR,  // Top-left to bottom-right
    DIAGONAL_TR_BL   // Top-right to bottom-left
}

// Tasarım elementi - YENİ ÖZELLIKLER EKLENDİ
data class DesignElement(
    var type: ElementType = ElementType.TEXT_FIELD,
    var x: Int = 0,
    var y: Int = 0,
    var width: Int = 200,
    var height: Int = 40,
    var label: String = "",
    var fieldName: String = "",

    // Text properties
    var textColor: Int = Color.BLACK,
    var backgroundColor: Int = Color.WHITE,
    var fontSize: Float = 16f,
    var isBold: Boolean = false,
    var isItalic: Boolean = false,
    var isUnderline: Boolean = false,
    var alignment: Alignment = Alignment.LEFT,

    // Style properties
    var cornerRadius: Float = 8f,
    var borderWidth: Float = 1f,
    var borderColor: Int = Color.GRAY,
    var isVisible: Boolean = true,
    var zIndex: Int = 0,
    var rotation: Float = 0f,
    var scaleX: Float = 1f,
    var scaleY: Float = 1f,
    var alpha: Float = 1f,
    var margin: Int = 8,
    var padding: Int = 8,

    // YENİ: Free text content
    var freeTextContent: String = "",

    // YENİ: Shape properties
    var shapeType: ShapeType = ShapeType.RECTANGLE,
    var lineDirection: LineDirection = LineDirection.HORIZONTAL,
    var fillColor: Int = Color.TRANSPARENT,
    var strokeColor: Int = Color.BLACK,
    var strokeWidth: Float = 2f,

    // YENİ: Fixed image properties
    var fixedImagePath: String = "",
    var fixedImageName: String = "",

    // YENİ: Advanced styling
    var shadowColor: Int = Color.TRANSPARENT,
    var shadowRadius: Float = 0f,
    var shadowOffsetX: Float = 0f,
    var shadowOffsetY: Float = 0f,

    // YENİ: Gradient support
    var hasGradient: Boolean = false,
    var gradientStartColor: Int = Color.WHITE,
    var gradientEndColor: Int = Color.LTGRAY,
    var gradientAngle: Float = 0f
) {
    // Helper methods
    fun contains(x: Float, y: Float): Boolean {
        return x >= this.x && x <= this.x + width &&
                y >= this.y && y <= this.y + height
    }

    fun moveTo(newX: Int, newY: Int) {
        x = newX
        y = newY
    }

    fun resize(newWidth: Int, newHeight: Int) {
        width = newWidth.coerceAtLeast(20)
        height = newHeight.coerceAtLeast(20)
    }

    fun clone(): DesignElement {
        return copy()
    }

    // YENİ: Element type'a göre varsayılan boyutlar
    fun setDefaultSize() {
        when (type) {
            ElementType.FREE_TEXT -> {
                width = 300
                height = 60
            }
            ElementType.FIXED_IMAGE -> {
                width = 150
                height = 150
            }
            ElementType.SHAPE -> {
                when (shapeType) {
                    ShapeType.LINE -> {
                        when (lineDirection) {
                            LineDirection.HORIZONTAL -> {
                                width = 200
                                height = 4
                            }
                            LineDirection.VERTICAL -> {
                                width = 4
                                height = 200
                            }
                            else -> {
                                width = 200
                                height = 200
                            }
                        }
                    }
                    ShapeType.CIRCLE -> {
                        width = 100
                        height = 100
                    }
                    else -> {
                        width = 150
                        height = 100
                    }
                }
            }
            ElementType.TEXT_FIELD, ElementType.TEXT -> {
                width = 200
                height = 40
            }
            ElementType.LOGO -> {
                width = 120
                height = 60
            }
            else -> {
                width = 200
                height = 40
            }
        }
    }

    // YENİ: Element display name
    fun getDisplayName(): String {
        return when (type) {
            ElementType.FREE_TEXT -> if (freeTextContent.length > 20)
                "${freeTextContent.take(17)}..." else freeTextContent.ifEmpty { "Serbest Metin" }
            ElementType.FIXED_IMAGE -> fixedImageName.ifEmpty { "Sabit Resim" }
            ElementType.SHAPE -> when (shapeType) {
                ShapeType.RECTANGLE -> "Dikdörtgen"
                ShapeType.CIRCLE -> "Daire"
                ShapeType.LINE -> "Çizgi"
                ShapeType.ROUNDED_RECT -> "Yuvarlatılmış Kutu"
                ShapeType.OVAL -> "Oval"
            }
            ElementType.TEXT_FIELD -> if (label.isNotEmpty()) label else fieldName
            ElementType.TEXT -> label.ifEmpty { "Metin" }
            ElementType.LOGO -> "Logo"
            ElementType.IMAGE -> "Görsel"
            ElementType.PRODUCT_INFO -> "Ürün Bilgisi"
            ElementType.GROUP -> "Grup"
        }
    }
}

// Field item (tasarım ekranında seçilecek field'lar için)
data class FieldItem(
    val fieldName: String,
    val displayName: String,
    var isSelected: Boolean = false
)

// Stil seti (element stilleri için)
data class StyleSet(
    val id: String = "style_${System.currentTimeMillis()}",
    var name: String = "Stil",
    var textColor: Int = Color.BLACK,
    var backgroundColor: Int = Color.WHITE,
    var fontSize: Float = 16f,
    var fontFamily: String = "default",
    var isBold: Boolean = false,
    var isItalic: Boolean = false,
    var isUnderline: Boolean = false,
    var alignment: Alignment = Alignment.LEFT,
    var cornerRadius: Float = 8f,
    var borderWidth: Float = 1f,
    var borderColor: Int = Color.GRAY,
    var padding: Int = 8,
    var margin: Int = 8
) {
    fun applyToElement(element: DesignElement) {
        element.apply {
            textColor = this@StyleSet.textColor
            backgroundColor = this@StyleSet.backgroundColor
            fontSize = this@StyleSet.fontSize
            isBold = this@StyleSet.isBold
            isItalic = this@StyleSet.isItalic
            isUnderline = this@StyleSet.isUnderline
            alignment = this@StyleSet.alignment
            cornerRadius = this@StyleSet.cornerRadius
            borderWidth = this@StyleSet.borderWidth
            borderColor = this@StyleSet.borderColor
            padding = this@StyleSet.padding
            margin = this@StyleSet.margin
        }
    }
}

// YENİ: Canvas settings - SABIT BOYUTLAR
data class CanvasSettings(
    val Width: Int = 1200,            // Design canvas sabit genişlik
    val Height: Int = 900,            // Design canvas sabit yükseklik (4:3 oranı)
    val gridSize: Int = 20,
    val backgroundColor: Int = Color.WHITE,
    val showGrid: Boolean = true,
    val snapToGrid: Boolean = true,
    val minZoom: Float = 0.25f,
    val maxZoom: Float = 2.0f
) {
    // Backward compatibility için alias properties
    val designWidth: Int get() = Width
    val designHeight: Int get() = Height
    val canvasWidth: Int get() = Width
    val canvasHeight: Int get() = Height

    // Aspect ratio hesaplama
    fun getAspectRatio(): Float = Width.toFloat() / Height.toFloat()

    // Verilen container boyutlarına göre optimal viewport hesaplama
    fun calculateViewport(containerWidth: Int, containerHeight: Int): Pair<Int, Int> {
        val containerAspect = containerWidth.toFloat() / containerHeight.toFloat()
        val designAspect = getAspectRatio()

        return if (containerAspect > designAspect) {
            // Container daha geniş - yüksekliği referans al
            val width = (containerHeight * designAspect).toInt()
            Pair(width, containerHeight)
        } else {
            // Container daha dar - genişliği referans al
            val height = (containerWidth / designAspect).toInt()
            Pair(containerWidth, height)
        }
    }

    // Scale faktörü hesaplama (display için)
    fun calculateScale(displayWidth: Int, displayHeight: Int): Pair<Float, Float> {
        val scaleX = displayWidth.toFloat() / Width.toFloat()
        val scaleY = displayHeight.toFloat() / Height.toFloat()

        // Uniform scaling için minimum scale kullan
        val uniformScale = minOf(scaleX, scaleY)
        return Pair(uniformScale, uniformScale)
    }
}

// YENİ: Predefined styles
object PredefinedStyles {
    fun getTitleStyle() = StyleSet(
        name = "Başlık",
        fontSize = 24f,
        isBold = true,
        textColor = Color.parseColor("#2C3E50"),
        backgroundColor = Color.TRANSPARENT,
        alignment = Alignment.CENTER
    )

    fun getSubtitleStyle() = StyleSet(
        name = "Alt Başlık",
        fontSize = 18f,
        isBold = false,
        textColor = Color.parseColor("#34495E"),
        backgroundColor = Color.TRANSPARENT
    )

    fun getPriceStyle() = StyleSet(
        name = "Fiyat",
        fontSize = 20f,
        isBold = true,
        textColor = Color.parseColor("#27AE60"),
        backgroundColor = Color.parseColor("#E8F5E8"),
        cornerRadius = 8f,
        padding = 12
    )

    fun getBarcodeStyle() = StyleSet(
        name = "Barkod",
        fontSize = 14f,
        textColor = Color.parseColor("#7F8C8D"),
        backgroundColor = Color.parseColor("#F8F9FA"),
        cornerRadius = 4f
    )

    fun getWarningStyle() = StyleSet(
        name = "Uyarı",
        fontSize = 16f,
        isBold = true,
        textColor = Color.parseColor("#E74C3C"),
        backgroundColor = Color.parseColor("#FADBD8"),
        cornerRadius = 6f
    )
}