package com.metis.fg

import android.content.Context
import android.graphics.*
import android.util.AttributeSet
import android.util.Log
import android.view.MotionEvent
import android.view.View
import org.json.JSONArray
import org.json.JSONObject

class DesignCanvasView(context: Context, attrs: AttributeSet? = null) : View(context, attrs) {

    // Element listesi
    val elements = mutableListOf<DesignElement>()

    // Seçili element
    private var selectedElement: DesignElement? = null
    private var onElementSelectionListener: ((DesignElement?) -> Unit)? = null

    // YENİ: Canvas settings - SABİT BOYUTLAR
    private val canvasSettings = CanvasSettings()

    // YENİ: Viewport ve zoom
    private var viewportWidth = 800
    private var viewportHeight = 600
    private var zoomLevel = 1f
    private var offsetX = 0f
    private var offsetY = 0f

    // Paint objeler
    private val backgroundPaint = Paint().apply {
        color = Color.WHITE
        style = Paint.Style.FILL
    }

    private val gridPaint = Paint().apply {
        color = Color.LTGRAY
        strokeWidth = 1f
        style = Paint.Style.STROKE
        alpha = 100
    }

    private val textPaint = Paint().apply {
        isAntiAlias = true
        color = Color.BLACK
        textSize = 16f
    }

    private val borderPaint = Paint().apply {
        color = Color.GRAY
        strokeWidth = 2f
        style = Paint.Style.STROKE
    }

    private val selectionPaint = Paint().apply {
        color = Color.BLUE
        strokeWidth = 4f
        style = Paint.Style.STROKE
    }

    private val fillPaint = Paint().apply {
        color = Color.WHITE
        style = Paint.Style.FILL
    }

    // YENİ: Shape paint objects
    private val shapePaint = Paint().apply {
        isAntiAlias = true
        style = Paint.Style.FILL
    }

    private val shapeStrokePaint = Paint().apply {
        isAntiAlias = true
        style = Paint.Style.STROKE
    }

    // Logo paint
    private val logoPaint = Paint().apply {
        isAntiAlias = true
        isFilterBitmap = true
    }

    // Touch handling
    private var isDragging = false
    private var isResizing = false
    private var lastTouchX = 0f
    private var lastTouchY = 0f
    private var dragStartX = 0f
    private var dragStartY = 0f

    // Public methods
    fun setOnElementSelectionListener(listener: (DesignElement?) -> Unit) {
        onElementSelectionListener = listener
    }

    fun getSelectedElement(): DesignElement? = selectedElement

    fun clearSelection() {
        selectElement(null)
    }

    fun addElement(element: DesignElement) {
        elements.add(element)
        invalidate()
    }

    fun removeElement(element: DesignElement) {
        elements.remove(element)
        if (selectedElement == element) {
            clearSelection()
        }
        invalidate()
    }

    // YENİ: Canvas info methods
    fun getCanvasWidth() = canvasSettings.Width
    fun getCanvasHeight() = canvasSettings.Height
    fun getGridSize() = canvasSettings.gridSize

    fun exportToJson(): JSONObject {
        return JSONObject().apply {
            // YENİ: SABİT BOYUTLARI KULLAN
            put("canvasWidth", canvasSettings.Width)
            put("canvasHeight", canvasSettings.Height)
            put("gridSize", canvasSettings.gridSize)
            put("version", "2.0") // Version artırıldı - yeni features için
            put("showGrid", canvasSettings.showGrid)
            put("snapToGrid", canvasSettings.snapToGrid)

            // Background ve text ayarları
            put("background_color", "#FFFFFF")
            put("text_color", "#000000")
            put("show_border", true)

            // Elementleri kaydet - YENİ ALANLARI DAHİL ET
            val elementsArray = JSONArray()
            elements.forEach { element ->
                val elementJson = JSONObject().apply {
                    put("type", element.type.name)
                    put("x", element.x)
                    put("y", element.y)
                    put("width", element.width)
                    put("height", element.height)
                    put("fieldName", element.fieldName)
                    put("label", element.label)
                    put("textColor", element.textColor)
                    put("fontSize", element.fontSize)
                    put("isBold", element.isBold)
                    put("isItalic", element.isItalic)
                    put("alignment", element.alignment.name)
                    put("backgroundColor", element.backgroundColor)
                    put("borderColor", element.borderColor)
                    put("borderWidth", element.borderWidth)
                    put("cornerRadius", element.cornerRadius)
                    put("padding", element.padding)
                    put("margin", element.margin)
                    put("isVisible", element.isVisible)
                    put("zIndex", element.zIndex)

                    // YENİ: Free text content
                    put("freeTextContent", element.freeTextContent)

                    // YENİ: Shape properties
                    put("shapeType", element.shapeType.name)
                    put("lineDirection", element.lineDirection.name)
                    put("fillColor", element.fillColor)
                    put("strokeColor", element.strokeColor)
                    put("strokeWidth", element.strokeWidth)

                    // YENİ: Fixed image
                    put("fixedImagePath", element.fixedImagePath)
                    put("fixedImageName", element.fixedImageName)

                    // YENİ: Advanced styling
                    put("shadowColor", element.shadowColor)
                    put("shadowRadius", element.shadowRadius)
                    put("shadowOffsetX", element.shadowOffsetX)
                    put("shadowOffsetY", element.shadowOffsetY)
                    put("hasGradient", element.hasGradient)
                    put("gradientStartColor", element.gradientStartColor)
                    put("gradientEndColor", element.gradientEndColor)
                    put("gradientAngle", element.gradientAngle)
                }
                elementsArray.put(elementJson)
            }
            put("elements", elementsArray)
        }
    }

    // Eski saveDesignToSettings kaldırıldı - sadece yeni basit versiyon kullanılıyor

    override fun onMeasure(widthMeasureSpec: Int, heightMeasureSpec: Int) {
        val parentWidth = MeasureSpec.getSize(widthMeasureSpec)
        val parentHeight = MeasureSpec.getSize(heightMeasureSpec)

        // YENİ: Optimal viewport hesapla
        val (optimalWidth, optimalHeight) = canvasSettings.calculateViewport(parentWidth, parentHeight)

        viewportWidth = optimalWidth
        viewportHeight = optimalHeight

        setMeasuredDimension(optimalWidth, optimalHeight)
    }

    override fun onSizeChanged(w: Int, h: Int, oldw: Int, oldh: Int) {
        super.onSizeChanged(w, h, oldw, oldh)
        viewportWidth = w
        viewportHeight = h
    }

    override fun onDraw(canvas: Canvas) {
        super.onDraw(canvas)

        // YENİ: Viewport ve zoom transformation
        canvas.save()
        canvas.scale(zoomLevel, zoomLevel)
        canvas.translate(offsetX, offsetY)

        // Background
        canvas.drawRect(0f, 0f, canvasSettings.Width.toFloat(), canvasSettings.Height.toFloat(), backgroundPaint)

        // Grid çiz
        if (canvasSettings.showGrid) {
            drawGrid(canvas)
        }

        // Elementleri z-index'e göre sırala ve çiz
        elements.sortedBy { it.zIndex }.forEach { element ->
            drawElement(canvas, element)
        }

        // Seçili element'i vurgula ve handle'ları çiz
        selectedElement?.let { element ->
            drawElementHandles(canvas, element)
        }

        canvas.restore()
    }

    private fun drawGrid(canvas: Canvas) {
        val gridSize = canvasSettings.gridSize.toFloat()

        // Dikey çizgiler
        var x = gridSize
        while (x < canvasSettings.Width) {
            canvas.drawLine(x, 0f, x, canvasSettings.Height.toFloat(), gridPaint)
            x += gridSize
        }

        // Yatay çizgiler
        var y = gridSize
        while (y < canvasSettings.Height) {
            canvas.drawLine(0f, y, canvasSettings.Width.toFloat(), y, gridPaint)
            y += gridSize
        }
    }

    private fun drawElement(canvas: Canvas, element: DesignElement) {
        // Görünürlük kontrolü
        if (!element.isVisible) return

        // Element rect'ini margin ile hesapla
        val rect = RectF(
            (element.x + element.margin).toFloat(),
            (element.y + element.margin).toFloat(),
            (element.x + element.width - element.margin).toFloat(),
            (element.y + element.height - element.margin).toFloat()
        )

        // Rotation ve scale transformasyonları
        canvas.save()
        canvas.rotate(element.rotation, rect.centerX(), rect.centerY())
        canvas.scale(element.scaleX, element.scaleY, rect.centerX(), rect.centerY())

        when (element.type) {
            ElementType.TEXT_FIELD -> drawTextField(canvas, element, rect)
            ElementType.TEXT -> drawText(canvas, element, rect)
            ElementType.FREE_TEXT -> drawFreeText(canvas, element, rect) // YENİ
            ElementType.IMAGE -> drawImagePlaceholder(canvas, element, rect)
            ElementType.LOGO -> drawLogoPlaceholder(canvas, element, rect)
            ElementType.FIXED_IMAGE -> drawFixedImage(canvas, element, rect) // YENİ
            ElementType.SHAPE -> drawShape(canvas, element, rect) // YENİ
            ElementType.PRODUCT_INFO -> drawTextField(canvas, element, rect)
            ElementType.GROUP -> drawTextField(canvas, element, rect)
        }

        canvas.restore()
    }

    // YENİ: Free text çizme
    private fun drawFreeText(canvas: Canvas, element: DesignElement, rect: RectF) {
        // Background with corner radius
        fillPaint.color = element.backgroundColor
        if (element.backgroundColor != Color.TRANSPARENT) {
            canvas.drawRoundRect(rect, element.cornerRadius, element.cornerRadius, fillPaint)
        }

        // Border
        if (element.borderWidth > 0) {
            borderPaint.apply {
                color = element.borderColor
                strokeWidth = element.borderWidth
            }
            canvas.drawRoundRect(rect, element.cornerRadius, element.cornerRadius, borderPaint)
        }

        // Text
        textPaint.apply {
            color = element.textColor
            textSize = element.fontSize
            isFakeBoldText = element.isBold
            isUnderlineText = element.isUnderline
            textSkewX = if (element.isItalic) -0.25f else 0f
        }

        val displayText = element.freeTextContent.ifEmpty { "Serbest Metin" }

        // Text with padding
        val paddedRect = RectF(
            rect.left + element.padding,
            rect.top + element.padding,
            rect.right - element.padding,
            rect.bottom - element.padding
        )

        // Text alignment
        val textX = when (element.alignment) {
            Alignment.LEFT -> paddedRect.left
            Alignment.CENTER -> paddedRect.centerX() - textPaint.measureText(displayText) / 2
            Alignment.RIGHT -> paddedRect.right - textPaint.measureText(displayText)
            else -> paddedRect.left
        }

        val textY = paddedRect.centerY() + (textPaint.textSize / 2) - textPaint.descent()

        canvas.drawText(displayText, textX, textY, textPaint)
    }

    // YENİ: Fixed image çizme
    private fun drawFixedImage(canvas: Canvas, element: DesignElement, rect: RectF) {
        // Background
        fillPaint.color = Color.parseColor("#F5F5F5")
        canvas.drawRoundRect(rect, element.cornerRadius, element.cornerRadius, fillPaint)

        // Fixed image'ı yükle ve çiz
        if (element.fixedImagePath.isNotEmpty()) {
            try {
                val imageFile = java.io.File(element.fixedImagePath)
                if (imageFile.exists()) {
                    val bitmap = BitmapFactory.decodeFile(imageFile.absolutePath)
                    if (bitmap != null) {
                        val scaledBitmap = Bitmap.createScaledBitmap(
                            bitmap,
                            element.width,
                            element.height,
                            true
                        )
                        canvas.drawBitmap(scaledBitmap, rect.left, rect.top, logoPaint)

                        // Border
                        borderPaint.apply {
                            color = element.borderColor
                            strokeWidth = element.borderWidth
                        }
                        canvas.drawRoundRect(rect, element.cornerRadius, element.cornerRadius, borderPaint)
                        return
                    }
                }
            } catch (e: Exception) {
                // Placeholder'a geç
            }
        }

        // Placeholder çiz
        val centerX = rect.centerX()
        val centerY = rect.centerY()

        // Icon
        textPaint.apply {
            color = Color.GRAY
            textSize = 24f
            textAlign = Paint.Align.CENTER
        }
        canvas.drawText("🖼️", centerX, centerY - 10f, textPaint)

        // Text
        textPaint.apply {
            textSize = 12f
            color = Color.DKGRAY
        }
        val placeholderText = element.fixedImageName.ifEmpty { "Sabit Resim" }
        canvas.drawText(placeholderText, centerX, centerY + 20f, textPaint)
    }

    // YENİ: Shape çizme
    private fun drawShape(canvas: Canvas, element: DesignElement, rect: RectF) {
        // Fill paint
        shapePaint.apply {
            color = element.fillColor
            style = Paint.Style.FILL
        }

        // Stroke paint
        shapeStrokePaint.apply {
            color = element.strokeColor
            strokeWidth = element.strokeWidth  // Bu satır artık çalışacak
            style = Paint.Style.STROKE
        }

        when (element.shapeType) {
            ShapeType.RECTANGLE -> {
                // Fill
                if (element.fillColor != Color.TRANSPARENT) {
                    canvas.drawRoundRect(rect, element.cornerRadius, element.cornerRadius, shapePaint)
                }
                // Stroke
                if (element.strokeWidth > 0) {
                    canvas.drawRoundRect(rect, element.cornerRadius, element.cornerRadius, shapeStrokePaint)
                }
            }

            ShapeType.ROUNDED_RECT -> {
                val radius = minOf(rect.width(), rect.height()) / 4f
                // Fill
                if (element.fillColor != Color.TRANSPARENT) {
                    canvas.drawRoundRect(rect, radius, radius, shapePaint)
                }
                // Stroke
                if (element.strokeWidth > 0) {
                    canvas.drawRoundRect(rect, radius, radius, shapeStrokePaint)
                }
            }

            ShapeType.CIRCLE -> {
                val radius = minOf(rect.width(), rect.height()) / 2f
                val centerX = rect.centerX()
                val centerY = rect.centerY()

                // Fill
                if (element.fillColor != Color.TRANSPARENT) {
                    canvas.drawCircle(centerX, centerY, radius, shapePaint)
                }
                // Stroke
                if (element.strokeWidth > 0) {
                    canvas.drawCircle(centerX, centerY, radius, shapeStrokePaint)
                }
            }

            ShapeType.OVAL -> {
                // Fill
                if (element.fillColor != Color.TRANSPARENT) {
                    canvas.drawOval(rect, shapePaint)
                }
                // Stroke
                if (element.strokeWidth > 0) {
                    canvas.drawOval(rect, shapeStrokePaint)
                }
            }

            ShapeType.LINE -> {
                if (element.strokeWidth > 0) {
                    when (element.lineDirection) {
                        LineDirection.HORIZONTAL -> {
                            canvas.drawLine(rect.left, rect.centerY(), rect.right, rect.centerY(), shapeStrokePaint)
                        }
                        LineDirection.VERTICAL -> {
                            canvas.drawLine(rect.centerX(), rect.top, rect.centerX(), rect.bottom, shapeStrokePaint)
                        }
                        LineDirection.DIAGONAL_TL_BR -> {
                            canvas.drawLine(rect.left, rect.top, rect.right, rect.bottom, shapeStrokePaint)
                        }
                        LineDirection.DIAGONAL_TR_BL -> {
                            canvas.drawLine(rect.right, rect.top, rect.left, rect.bottom, shapeStrokePaint)
                        }
                    }
                }
            }
        }
    }

    private fun drawTextField(canvas: Canvas, element: DesignElement, rect: RectF) {
        // Background with corner radius
        fillPaint.color = element.backgroundColor
        canvas.drawRoundRect(rect, element.cornerRadius, element.cornerRadius, fillPaint)

        // Border with custom width
        borderPaint.apply {
            color = element.borderColor
            strokeWidth = element.borderWidth
        }
        canvas.drawRoundRect(rect, element.cornerRadius, element.cornerRadius, borderPaint)

        // Text
        textPaint.apply {
            color = element.textColor
            textSize = element.fontSize
            isFakeBoldText = element.isBold
            isUnderlineText = element.isUnderline
            textSkewX = if (element.isItalic) -0.25f else 0f
        }

        // YENİ: Sadece field name göster, DB prefix'lerini kaldır
        val displayText = if (element.label.isNotEmpty()) {
            element.label
        } else {
            element.fieldName.ifEmpty { "Alan" }
        }

        // Text with padding
        val paddedRect = RectF(
            rect.left + element.padding,
            rect.top + element.padding,
            rect.right - element.padding,
            rect.bottom - element.padding
        )

        // Text alignment
        val textX = when (element.alignment) {
            Alignment.LEFT -> paddedRect.left
            Alignment.CENTER -> paddedRect.centerX() - textPaint.measureText(displayText) / 2
            Alignment.RIGHT -> paddedRect.right - textPaint.measureText(displayText)
            else -> paddedRect.left
        }

        val textY = paddedRect.centerY() + (textPaint.textSize / 2) - textPaint.descent()

        canvas.drawText(displayText, textX, textY, textPaint)
    }

    private fun drawText(canvas: Canvas, element: DesignElement, rect: RectF) {
        // Background with corner radius
        fillPaint.color = element.backgroundColor
        canvas.drawRoundRect(rect, element.cornerRadius, element.cornerRadius, fillPaint)

        // Border with custom width
        borderPaint.apply {
            color = element.borderColor
            strokeWidth = element.borderWidth
        }
        canvas.drawRoundRect(rect, element.cornerRadius, element.cornerRadius, borderPaint)

        // Text
        textPaint.apply {
            color = element.textColor
            textSize = element.fontSize
            isFakeBoldText = element.isBold
            isUnderlineText = element.isUnderline
            textSkewX = if (element.isItalic) -0.25f else 0f
        }

        val displayText = element.label.ifEmpty { "Text Element" }

        // Text with padding
        val paddedRect = RectF(
            rect.left + element.padding,
            rect.top + element.padding,
            rect.right - element.padding,
            rect.bottom - element.padding
        )

        val textX = when (element.alignment) {
            Alignment.LEFT -> paddedRect.left
            Alignment.CENTER -> paddedRect.centerX() - textPaint.measureText(displayText) / 2
            Alignment.RIGHT -> paddedRect.right - textPaint.measureText(displayText)
            else -> paddedRect.left
        }

        val textY = paddedRect.centerY() + (textPaint.textSize / 2) - textPaint.descent()

        canvas.drawText(displayText, textX, textY, textPaint)
    }

    private fun drawImagePlaceholder(canvas: Canvas, element: DesignElement, rect: RectF) {
        // Background with corner radius
        fillPaint.color = Color.LTGRAY
        canvas.drawRoundRect(rect, element.cornerRadius, element.cornerRadius, fillPaint)

        // Border with custom width
        borderPaint.apply {
            color = element.borderColor
            strokeWidth = element.borderWidth
        }
        canvas.drawRoundRect(rect, element.cornerRadius, element.cornerRadius, borderPaint)

        // Image icon (basit çarpı)
        val centerX = rect.centerX()
        val centerY = rect.centerY()
        val iconSize = 20f

        val iconPaint = Paint().apply {
            color = Color.GRAY
            strokeWidth = 3f
            style = Paint.Style.STROKE
        }
        canvas.drawLine(
            centerX - iconSize, centerY - iconSize,
            centerX + iconSize, centerY + iconSize,
            iconPaint
        )
        canvas.drawLine(
            centerX + iconSize, centerY - iconSize,
            centerX - iconSize, centerY + iconSize,
            iconPaint
        )

        // Label
        textPaint.color = Color.DKGRAY
        textPaint.textSize = 12f
        val text = element.label.ifEmpty { "Image" }
        canvas.drawText(
            text,
            rect.centerX() - textPaint.measureText(text) / 2,
            rect.bottom - 8,
            textPaint
        )
    }

    private fun drawLogoPlaceholder(canvas: Canvas, element: DesignElement, rect: RectF) {
        // Logo file'ı kontrol et
        val logoFile = java.io.File(context.filesDir, "user_logo.png")

        if (logoFile.exists()) {
            try {
                // Gerçek logo'yu göster
                val bitmap = BitmapFactory.decodeFile(logoFile.absolutePath)
                if (bitmap != null) {
                    val scaledBitmap = Bitmap.createScaledBitmap(
                        bitmap,
                        element.width,
                        element.height,
                        true
                    )
                    canvas.drawBitmap(scaledBitmap, rect.left, rect.top, logoPaint)

                    // Border
                    val logoBorderPaint = Paint().apply {
                        color = Color.BLUE
                        style = Paint.Style.STROKE
                        strokeWidth = 2f
                    }
                    canvas.drawRect(rect, logoBorderPaint)
                    return
                }
            } catch (e: Exception) {
                // Hata durumunda placeholder göster
            }
        }

        // Placeholder logo with corner radius
        fillPaint.color = Color.parseColor("#E3F2FD")
        canvas.drawRoundRect(rect, element.cornerRadius, element.cornerRadius, fillPaint)

        // Border with custom width
        borderPaint.apply {
            color = Color.BLUE
            strokeWidth = element.borderWidth
        }
        canvas.drawRoundRect(rect, element.cornerRadius, element.cornerRadius, borderPaint)

        // Logo text
        textPaint.color = Color.BLUE
        textPaint.textSize = 14f
        textPaint.isFakeBoldText = true
        val logoText = if (logoFile.exists()) "LOGO (Loaded)" else "LOGO"
        canvas.drawText(
            logoText,
            rect.centerX() - textPaint.measureText(logoText) / 2,
            rect.centerY() + textPaint.textSize / 2,
            textPaint
        )
        textPaint.isFakeBoldText = false
    }

    private fun drawElementHandles(canvas: Canvas, element: DesignElement) {
        val handleSize = 40f
        val headerHeight = 40f

        // Selection border
        val rect = RectF(
            element.x.toFloat() - 2,
            element.y.toFloat() - 2,
            (element.x + element.width).toFloat() + 2,
            (element.y + element.height).toFloat() + 2
        )
        canvas.drawRect(rect, selectionPaint)

        // Drag handle (header bar)
        val headerRect = RectF(
            element.x.toFloat(),
            (element.y - headerHeight).toFloat(),
            (element.x + element.width).toFloat(),
            element.y.toFloat()
        )

        val headerPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#3498DB")
            style = Paint.Style.FILL
        }
        canvas.drawRect(headerRect, headerPaint)

        // Header text - YENİ: Element display name kullan
        val headerTextPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.WHITE
            textSize = 12f
            textAlign = Paint.Align.CENTER
            isFakeBoldText = true
        }
        canvas.drawText(
            "⋮⋮ ${element.getDisplayName()}",
            headerRect.centerX(),
            headerRect.centerY() + 4f,
            headerTextPaint
        )

        // Resize handle (bottom-right corner)
        val resizeRect = RectF(
            (element.x + element.width - handleSize).toFloat(),
            (element.y + element.height - handleSize).toFloat(),
            (element.x + element.width).toFloat(),
            (element.y + element.height).toFloat()
        )

        val resizePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#E74C3C")
            style = Paint.Style.FILL
        }
        canvas.drawRect(resizeRect, resizePaint)

        // Resize icon
        val resizeTextPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.WHITE
            textSize = 12f
            textAlign = Paint.Align.CENTER
            isFakeBoldText = true
        }
        canvas.drawText(
            "↘",
            resizeRect.centerX(),
            resizeRect.centerY() + 4f,
            resizeTextPaint
        )
    }

    override fun onTouchEvent(event: MotionEvent): Boolean {
        // YENİ: Zoom ve viewport transformation'ı touch koordinatlarına uygula
        val transformedX = (event.x / zoomLevel) - offsetX
        val transformedY = (event.y / zoomLevel) - offsetY

        when (event.action) {
            MotionEvent.ACTION_DOWN -> {
                lastTouchX = transformedX
                lastTouchY = transformedY
                dragStartX = transformedX
                dragStartY = transformedY

                // Check for resize handle first (highest priority)
                if (checkResizeHandle(transformedX, transformedY)) {
                    isResizing = true
                    return true
                }

                // Check for drag handle (header area)
                val dragElement = findElementByDragHandle(transformedX, transformedY)
                if (dragElement != null) {
                    selectElement(dragElement)
                    isDragging = true
                    return true
                }

                // Check for element body selection
                val touchedElement = findElementAt(transformedX, transformedY)
                if (touchedElement != null) {
                    selectElement(touchedElement)
                } else {
                    selectElement(null)
                }

                return true
            }

            MotionEvent.ACTION_MOVE -> {
                val deltaX = (transformedX - lastTouchX).toInt()
                val deltaY = (transformedY - lastTouchY).toInt()

                if (isResizing && selectedElement != null) {
                    selectedElement?.let { element ->
                        element.width = maxOf(20, element.width + deltaX)
                        element.height = maxOf(20, element.height + deltaY)
                        invalidate()
                    }
                } else if (isDragging && selectedElement != null) {
                    selectedElement?.let { element ->
                        element.x = maxOf(0, minOf(canvasSettings.Width - element.width, element.x + deltaX))
                        element.y = maxOf(30, minOf(canvasSettings.Height - element.height, element.y + deltaY))
                        invalidate()
                    }
                }

                lastTouchX = transformedX
                lastTouchY = transformedY
                return true
            }

            MotionEvent.ACTION_UP -> {
                if (isDragging || isResizing) {
                    // Snap to grid
                    if (canvasSettings.snapToGrid) {
                        selectedElement?.let { element ->
                            element.x = (element.x / canvasSettings.gridSize) * canvasSettings.gridSize
                            element.y = maxOf(30, (element.y / canvasSettings.gridSize) * canvasSettings.gridSize)
                            invalidate()
                        }
                    }
                }

                isDragging = false
                isResizing = false
                return true
            }
        }
        return super.onTouchEvent(event)
    }

    private fun findElementByDragHandle(x: Float, y: Float): DesignElement? {
        val headerHeight = 25f
        return elements.reversed().find { element ->
            x >= element.x && x <= element.x + element.width &&
                    y >= element.y - headerHeight && y <= element.y
        }
    }

    private fun checkResizeHandle(x: Float, y: Float): Boolean {
        val handleSize = 20f
        selectedElement?.let { element ->
            val resizeX = element.x + element.width - handleSize
            val resizeY = element.y + element.height - handleSize

            if (x >= resizeX && x <= resizeX + handleSize &&
                y >= resizeY && y <= resizeY + handleSize) {
                return true
            }
        }
        return false
    }

    private fun findElementAt(x: Float, y: Float): DesignElement? {
        // En üstteki element'i bul (z-index'e göre reverse order)
        return elements.sortedByDescending { it.zIndex }.find { element ->
            element.isVisible && element.contains(x, y)
        }
    }

    private fun selectElement(element: DesignElement?) {
        selectedElement = element
        onElementSelectionListener?.invoke(element)
        invalidate()
    }
}