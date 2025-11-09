package com.metis.fg

import android.app.Activity
import android.content.Intent
import android.os.Bundle
import android.app.AlertDialog
import android.widget.*
import android.view.View
import androidx.appcompat.app.AppCompatActivity
import androidx.recyclerview.widget.LinearLayoutManager
import androidx.recyclerview.widget.RecyclerView
import org.json.JSONObject
import org.json.JSONArray
import java.io.File
import android.graphics.Color
import android.util.DisplayMetrics
import android.net.Uri
import android.widget.AdapterView

class DisplayDesignActivity : AppCompatActivity() {

    // UI Components
    private lateinit var canvasContainer: FrameLayout
    private lateinit var designCanvasView: DesignCanvasView
    private lateinit var availableFields: MutableList<FieldItem>

    // Butonları nullable yap - daha güvenli
    private var deleteButton: Button? = null
    private var styleButton: Button? = null
    private var addButton: Button? = null  // YENİ: Genel add butonu
    private var saveButton: Button? = null
    private var backButton: Button? = null

    // YENİ: Image picker için
    private val PICK_IMAGE_REQUEST = 1001

    // YENİ: Canvas settings - SABİT BOYUTLAR
    private val canvasSettings = CanvasSettings()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        // UI'yi programmatically oluştur
        createUI()

        // Available fields'ı setup et
        setupAvailableFields()

        // Design canvas'ı setup et
        setupDesignCanvas()
    }

    private fun createUI() {
        // Ekran boyutlarını al
        val displayMetrics = DisplayMetrics()
        windowManager.defaultDisplay.getMetrics(displayMetrics)
        val screenHeight = displayMetrics.heightPixels
        val screenWidth = displayMetrics.widthPixels
        val density = resources.displayMetrics.density

        // Ana layout
        val mainLayout = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(8, 8, 8, 8)
            setBackgroundColor(Color.parseColor("#F5F5F5"))
        }

        // Title - daha kompakt
        val titleText = TextView(this).apply {
            text = "🎨 Display Tasarım Editörü v2.0"
            textSize = 18f
            setTextColor(Color.BLACK)
            setPadding(8, 4, 8, 8)
        }
        mainLayout.addView(titleText)

        // YENİ: Canvas info
        val canvasInfoText = TextView(this).apply {
            text = "Canvas: ${canvasSettings.Width}×${canvasSettings.Height}px (4:3 oranı)"
            textSize = 12f
            setTextColor(Color.GRAY)
            setPadding(8, 0, 8, 8)
        }
        mainLayout.addView(canvasInfoText)

        // Canvas container boyutları - Sabit boyut kullan (çok büyük olmasın)
        val maxCanvasWidthPx = (screenWidth * 0.95).toInt()
        val maxCanvasHeightPx = (screenHeight * 0.5).toInt() // Ekranın yarısı kadar

        // YENİ: Canvas settings'e göre optimal boyut hesapla
        val (optimalWidth, optimalHeight) = canvasSettings.calculateViewport(maxCanvasWidthPx, maxCanvasHeightPx)

        canvasContainer = FrameLayout(this).apply {
            setBackgroundColor(Color.WHITE)
            layoutParams = LinearLayout.LayoutParams(
                optimalWidth,
                optimalHeight
            ).apply {
                gravity = android.view.Gravity.CENTER_HORIZONTAL
                setMargins(0, 0, 0, 8)
            }
        }
        mainLayout.addView(canvasContainer)

        // YENİ: Action buttons - Geliştirilmiş buton seti
        val actionButtonsLayout = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            setPadding(0, 0, 0, 0)
        }

        val buttonParams = LinearLayout.LayoutParams(0, 48.dpToPx(), 1f).apply {
            setMargins(2, 0, 2, 0)
        }

        // YENİ: Ana ekleme butonu
        addButton = Button(this).apply {
            text = "➕"
            textSize = 14f
            setOnClickListener { showAddElementMenu() }
            layoutParams = buttonParams
            setBackgroundColor(Color.parseColor("#4CAF50"))
            setTextColor(Color.WHITE)
        }

        styleButton = Button(this).apply {
            text = "🎨"
            textSize = 14f
            setOnClickListener { showStyleDialog() }
            layoutParams = LinearLayout.LayoutParams(0, 48.dpToPx(), 1f).apply {
                setMargins(2, 0, 2, 0)
            }
            isEnabled = false
        }

        deleteButton = Button(this).apply {
            text = "🗑️"
            textSize = 14f
            setOnClickListener { deleteSelectedElement() }
            layoutParams = LinearLayout.LayoutParams(0, 48.dpToPx(), 1f).apply {
                setMargins(2, 0, 2, 0)
            }
            isEnabled = false
            setBackgroundColor(Color.parseColor("#F44336"))
            setTextColor(Color.WHITE)
        }

        saveButton = Button(this).apply {
            text = "💾"
            textSize = 14f
            setOnClickListener { saveDesignToSettings() }
            setBackgroundColor(Color.parseColor("#2196F3"))
            setTextColor(Color.WHITE)
            layoutParams = LinearLayout.LayoutParams(0, 48.dpToPx(), 1f).apply {
                setMargins(2, 0, 2, 0)
            }
        }

        backButton = Button(this).apply {
            text = "🔙"
            textSize = 14f
            setOnClickListener { finish() }
            setBackgroundColor(Color.parseColor("#757575"))
            setTextColor(Color.WHITE)
            layoutParams = LinearLayout.LayoutParams(0, 48.dpToPx(), 1f).apply {
                setMargins(2, 0, 0, 0)
            }
        }

        // Butonları layout'a ekle
        addButton?.let { actionButtonsLayout.addView(it) }
        styleButton?.let { actionButtonsLayout.addView(it) }
        deleteButton?.let { actionButtonsLayout.addView(it) }
        saveButton?.let { actionButtonsLayout.addView(it) }
        backButton?.let { actionButtonsLayout.addView(it) }

        mainLayout.addView(actionButtonsLayout)

        // Ana layout'u ScrollView içine al
        val scrollView = android.widget.ScrollView(this).apply {
            addView(mainLayout)
        }

        setContentView(scrollView)
    }

    // Extension function for dp to px conversion
    private fun Int.dpToPx(): Int {
        return (this * resources.displayMetrics.density).toInt()
    }

    // YENİ: Ana element ekleme menüsü
    private fun showAddElementMenu() {
        val menuItems = arrayOf(
            "📝 DB Alanı Ekle",
            "✏️ Serbest Metin",
            "🖼️ Sabit Resim",
            "📐 Şekil Ekle",
            "🏷️ Logo Alanı"
        )

        AlertDialog.Builder(this)
            .setTitle("Element Türü Seçin")
            .setItems(menuItems) { _, which ->
                when (which) {
                    0 -> showAddFieldDialog()
                    1 -> showAddFreeTextDialog()
                    2 -> showAddFixedImageDialog()
                    3 -> showAddShapeDialog()
                    4 -> addLogoElement()
                }
            }
            .setNegativeButton("İptal", null)
            .show()
    }

    // DÜZELTME: Sadece tek bir showAddFieldDialog fonksiyonu - gelişmiş versiyonu
    private fun showAddFieldDialog() {
        val context = this

        // Dialog layout'u oluştur
        val dialogLayout = LinearLayout(context).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(32, 32, 32, 32)
        }

        // Başlık
        val titleText = TextView(context).apply {
            text = "📝 DB Alanı Ekle"
            textSize = 18f
            setTextColor(Color.BLACK)
            setPadding(0, 0, 0, 16)
        }
        dialogLayout.addView(titleText)

        // Field seçimi
        val fieldLabel = TextView(context).apply {
            text = "Eklenecek Alan:"
            textSize = 14f
            setTextColor(Color.DKGRAY)
            setPadding(0, 8, 0, 4)
        }
        dialogLayout.addView(fieldLabel)

        val fieldSpinner = Spinner(context).apply {
            val fieldNames = availableFields.map { it.displayName }
            val adapter = ArrayAdapter(context, android.R.layout.simple_spinner_item, fieldNames)
            adapter.setDropDownViewResource(android.R.layout.simple_spinner_dropdown_item)
            setAdapter(adapter)
        }
        dialogLayout.addView(fieldSpinner)

        // YENİ: Gösterim şekli seçimi
        val displayLabel = TextView(context).apply {
            text = "Gösterim Şekli:"
            textSize = 14f
            setTextColor(Color.DKGRAY)
            setPadding(0, 16, 0, 4)
        }
        dialogLayout.addView(displayLabel)

        val displaySpinner = Spinner(context).apply {
            val displayTypes = arrayOf("📝 Metin olarak göster", "🖼️ Görsel olarak göster")
            val adapter = ArrayAdapter(context, android.R.layout.simple_spinner_item, displayTypes)
            adapter.setDropDownViewResource(android.R.layout.simple_spinner_dropdown_item)
            setAdapter(adapter)

            // Otomatik seçim - field name'e göre
            setSelection(if (fieldSpinner.selectedItemPosition < availableFields.size) {
                val selectedField = availableFields[fieldSpinner.selectedItemPosition]
                if (selectedField.fieldName.contains("image", true) ||
                    selectedField.fieldName.contains("photo", true) ||
                    selectedField.fieldName.contains("picture", true) ||
                    selectedField.displayName.contains("🖼️")) 1 else 0
            } else 0)
        }
        dialogLayout.addView(displaySpinner)

        // Field değiştiğinde display type'ı otomatik ayarla
        fieldSpinner.onItemSelectedListener = object : AdapterView.OnItemSelectedListener {
            override fun onItemSelected(parent: AdapterView<*>, view: View?, position: Int, id: Long) {
                if (position < availableFields.size) {
                    val selectedField = availableFields[position]
                    val shouldShowAsImage = selectedField.fieldName.contains("image", true) ||
                            selectedField.fieldName.contains("photo", true) ||
                            selectedField.fieldName.contains("picture", true) ||
                            selectedField.displayName.contains("🖼️")
                    displaySpinner.setSelection(if (shouldShowAsImage) 1 else 0)
                }
            }
            override fun onNothingSelected(parent: AdapterView<*>) {}
        }

        // Label override
        val labelLabel = TextView(context).apply {
            text = "Özel Etiket (opsiyonel):"
            textSize = 14f
            setTextColor(Color.DKGRAY)
            setPadding(0, 16, 0, 4)
        }
        dialogLayout.addView(labelLabel)

        val labelEditText = EditText(context).apply {
            hint = "Özel etiket yazın..."
        }
        dialogLayout.addView(labelEditText)

        // Dialog oluştur
        val dialog = AlertDialog.Builder(context)
            .setView(dialogLayout)
            .setPositiveButton("Ekle") { _, _ ->
                val selectedFieldIndex = fieldSpinner.selectedItemPosition
                val selectedField = availableFields[selectedFieldIndex]
                val customLabel = labelEditText.text.toString().trim()
                val showAsImage = displaySpinner.selectedItemPosition == 1 // 1 = Görsel olarak göster

                addFieldElement(selectedField, customLabel, showAsImage)
            }
            .setNegativeButton("İptal", null)
            .create()

        dialog.show()
    }

    // YENİ: Serbest metin ekleme
    private fun showAddFreeTextDialog() {
        val context = this
        val dialogLayout = LinearLayout(context).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(32, 32, 32, 32)
        }

        // Başlık
        val titleText = TextView(context).apply {
            text = "✏️ Serbest Metin Ekle"
            textSize = 18f
            setTextColor(Color.BLACK)
            setPadding(0, 0, 0, 16)
        }
        dialogLayout.addView(titleText)

        // Metin içeriği
        val contentLabel = TextView(context).apply {
            text = "Metin İçeriği:"
            textSize = 14f
            setTextColor(Color.DKGRAY)
            setPadding(0, 8, 0, 4)
        }
        dialogLayout.addView(contentLabel)

        val contentEditText = EditText(context).apply {
            hint = "Buraya metin yazın..."
            setText("Serbest Metin")
            selectAll()
        }
        dialogLayout.addView(contentEditText)

        // Stil seçimi
        val styleLabel = TextView(context).apply {
            text = "Stil:"
            textSize = 14f
            setTextColor(Color.DKGRAY)
            setPadding(0, 16, 0, 4)
        }
        dialogLayout.addView(styleLabel)

        val styleSpinner = Spinner(context).apply {
            val styles = arrayOf("Normal", "Başlık", "Alt Başlık", "Fiyat", "Uyarı")
            val adapter = ArrayAdapter(context, android.R.layout.simple_spinner_item, styles)
            adapter.setDropDownViewResource(android.R.layout.simple_spinner_dropdown_item)
            setAdapter(adapter)
        }
        dialogLayout.addView(styleSpinner)

        AlertDialog.Builder(context)
            .setView(dialogLayout)
            .setPositiveButton("Ekle") { _, _ ->
                val content = contentEditText.text.toString()
                val styleIndex = styleSpinner.selectedItemPosition
                addFreeTextElement(content, styleIndex)
            }
            .setNegativeButton("İptal", null)
            .show()
    }

    // YENİ: Şekil ekleme
    private fun showAddShapeDialog() {
        val context = this
        val dialogLayout = LinearLayout(context).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(32, 32, 32, 32)
        }

        // Başlık
        val titleText = TextView(context).apply {
            text = "📐 Şekil Ekle"
            textSize = 18f
            setTextColor(Color.BLACK)
            setPadding(0, 0, 0, 16)
        }
        dialogLayout.addView(titleText)

        // Şekil tipi
        val shapeLabel = TextView(context).apply {
            text = "Şekil Türü:"
            textSize = 14f
            setTextColor(Color.DKGRAY)
            setPadding(0, 8, 0, 4)
        }
        dialogLayout.addView(shapeLabel)

        val shapeSpinner = Spinner(context).apply {
            val shapes = arrayOf("Dikdörtgen", "Daire", "Yatay Çizgi", "Dikey Çizgi", "Çapraz Çizgi", "Oval")
            val adapter = ArrayAdapter(context, android.R.layout.simple_spinner_item, shapes)
            adapter.setDropDownViewResource(android.R.layout.simple_spinner_dropdown_item)
            setAdapter(adapter)
        }
        dialogLayout.addView(shapeSpinner)

        // Renk seçimi
        val colorLabel = TextView(context).apply {
            text = "Renk:"
            textSize = 14f
            setTextColor(Color.DKGRAY)
            setPadding(0, 16, 0, 4)
        }
        dialogLayout.addView(colorLabel)

        val colorSpinner = Spinner(context).apply {
            val colors = arrayOf("Siyah", "Mavi", "Kırmızı", "Yeşil", "Gri", "Turuncu")
            val adapter = ArrayAdapter(context, android.R.layout.simple_spinner_item, colors)
            adapter.setDropDownViewResource(android.R.layout.simple_spinner_dropdown_item)
            setAdapter(adapter)
        }
        dialogLayout.addView(colorSpinner)

        AlertDialog.Builder(context)
            .setView(dialogLayout)
            .setPositiveButton("Ekle") { _, _ ->
                val shapeIndex = shapeSpinner.selectedItemPosition
                val colorIndex = colorSpinner.selectedItemPosition
                addShapeElement(shapeIndex, colorIndex)
            }
            .setNegativeButton("İptal", null)
            .show()
    }

    // YENİ: Sabit resim ekleme
    private fun showAddFixedImageDialog() {
        val options = arrayOf("Galeri'den Seç", "Kamera", "İptal")

        AlertDialog.Builder(this)
            .setTitle("🖼️ Resim Kaynağı")
            .setItems(options) { _, which ->
                when (which) {
                    0 -> pickImageFromGallery()
                    1 -> Toast.makeText(this, "Kamera özelliği yakında eklenecek", Toast.LENGTH_SHORT).show()
                }
            }
            .show()
    }

    private fun pickImageFromGallery() {
        val intent = Intent(Intent.ACTION_PICK).apply {
            type = "image/*"
        }
        startActivityForResult(intent, PICK_IMAGE_REQUEST)
    }

    override fun onActivityResult(requestCode: Int, resultCode: Int, data: Intent?) {
        super.onActivityResult(requestCode, resultCode, data)

        if (requestCode == PICK_IMAGE_REQUEST && resultCode == Activity.RESULT_OK) {
            data?.data?.let { uri ->
                copyImageToInternalStorage(uri)
            }
        }
    }

    private fun copyImageToInternalStorage(uri: Uri) {
        try {
            val inputStream = contentResolver.openInputStream(uri)
            val fileName = "fixed_image_${System.currentTimeMillis()}.jpg"
            val file = File(filesDir, fileName)

            inputStream?.use { input ->
                file.outputStream().use { output ->
                    input.copyTo(output)
                }
            }

            addFixedImageElement(file.absolutePath, fileName)
            Toast.makeText(this, "✅ Resim eklendi", Toast.LENGTH_SHORT).show()

        } catch (e: Exception) {
            Toast.makeText(this, "❌ Resim eklenemedi: ${e.message}", Toast.LENGTH_SHORT).show()
        }
    }

    private fun setupAvailableFields() {
        // Varsayılan field'lar
        val defaultFields = mutableListOf(
            FieldItem("productName", "Ürün Adı", false),
            FieldItem("price", "Fiyat", false),
            FieldItem("barcode", "Barkod", false),
            FieldItem("description", "Açıklama", false),
            FieldItem("category", "Kategori", false),
            FieldItem("brand", "Marka", false),
            FieldItem("stock", "Stok", false),
            FieldItem("weight", "Ağırlık", false),
            FieldItem("imageUrl", "Görsel", false)
        )

        // API'den gelen field'ları yükle
        try {
            val apiFieldsFile = File(filesDir, "api_fields.json")
            if (apiFieldsFile.exists()) {
                val apiResponse = JSONObject(apiFieldsFile.readText())
                val apiFields = mutableListOf<FieldItem>()

                // API response yapısını kontrol et
                val tableAnalysis = apiResponse.optJSONObject("table_analysis")
                val sampleRecord = tableAnalysis?.optJSONObject("sample_record")
                val columnInfo = tableAnalysis?.optJSONArray("columns")

                if (sampleRecord != null) {
                    // Column type bilgilerini hazırla
                    val columnTypes = mutableMapOf<String, Pair<String, Boolean>>()
                    columnInfo?.let { columns ->
                        for (i in 0 until columns.length()) {
                            val column = columns.getJSONObject(i)
                            val name = column.getString("name")
                            val type = column.getString("type")
                            val nullable = column.optBoolean("nullable", true)
                            columnTypes[name] = Pair(type, nullable)
                        }
                    }

                    // sample_record'dan field'ları al
                    val keys = sampleRecord.keys()
                    while (keys.hasNext()) {
                        val fieldName = keys.next()
                        val fieldValue = sampleRecord.opt(fieldName)
                        val (fieldType, isNullable) = columnTypes[fieldName] ?: Pair("unknown", true)

                        // Field'ın türüne göre display name oluştur
                        val displayName = when {
                            fieldType.contains("decimal") && fieldName.contains("Price", true) ->
                                "💰 $fieldName"
                            fieldType.contains("varchar") && fieldName.contains("Barcode", true) ->
                                "🏷️ $fieldName"
                            fieldType.contains("nvarchar") && fieldName.contains("Name", true) ->
                                "📝 $fieldName"
                            fieldType.contains("nvarchar") && fieldName.contains("Brand", true) ->
                                "🏢 $fieldName"
                            fieldType.contains("nvarchar") && fieldName.contains("Category", true) ->
                                "📂 $fieldName"
                            fieldType.contains("nvarchar") && fieldName.contains("Image", true) ->
                                "🖼️ $fieldName"
                            fieldType.contains("bit") ->
                                "☑️ $fieldName"
                            fieldType.contains("int") ->
                                "🔢 $fieldName"
                            fieldType.contains("decimal") ->
                                "💯 $fieldName"
                            fieldType.contains("varchar") ->
                                "📄 $fieldName"
                            fieldType.contains("nvarchar") ->
                                "📝 $fieldName"
                            else ->
                                fieldName // YENİ: DB alan isimlerini göstermeyi bırak
                        }

                        apiFields.add(FieldItem(fieldName, displayName, false))
                    }

                    val sortedApiFields = apiFields.sortedWith(compareBy<FieldItem> { field ->
                        when {
                            field.displayName.contains("📝") && field.fieldName.contains("Name", true) -> 1
                            field.displayName.contains("💰") -> 2
                            field.displayName.contains("🏷️") -> 3
                            field.displayName.contains("🏢") -> 4
                            field.displayName.contains("📂") -> 5
                            field.displayName.contains("🖼️") -> 6
                            field.displayName.contains("🔢") -> 7
                            else -> 8
                        }
                    }.thenBy { it.fieldName })

                    availableFields = mutableListOf<FieldItem>().apply {
                        addAll(sortedApiFields)
                        if (sortedApiFields.isNotEmpty()) {
                            add(FieldItem("", "--- Varsayılan Alanlar ---", false))
                        }
                        addAll(defaultFields)
                    }

                    Toast.makeText(this, "✅ ${apiFields.size} DB alanı yüklendi", Toast.LENGTH_SHORT).show()

                } else {
                    // Eski format
                    val keys = apiResponse.keys()
                    while (keys.hasNext()) {
                        val fieldName = keys.next()
                        if (!defaultFields.any { it.fieldName == fieldName }) {
                            val displayName = fieldName
                            apiFields.add(FieldItem(fieldName, displayName, false))
                        }
                    }

                    availableFields = mutableListOf<FieldItem>().apply {
                        addAll(apiFields.sortedBy { it.displayName })
                        if (apiFields.isNotEmpty()) {
                            add(FieldItem("", "--- Varsayılan Alanlar ---", false))
                        }
                        addAll(defaultFields)
                    }

                    Toast.makeText(this, "✅ ${apiFields.size} API alanı yüklendi", Toast.LENGTH_SHORT).show()
                }

            } else {
                availableFields = defaultFields
                Toast.makeText(this, "ℹ️ Veri kaynağı testi yapılmamış", Toast.LENGTH_SHORT).show()
            }
        } catch (e: Exception) {
            availableFields = defaultFields
            Toast.makeText(this, "⚠️ API alanları yüklenemedi: ${e.message}", Toast.LENGTH_SHORT).show()
        }
    }

    private fun setupDesignCanvas() {
        designCanvasView = DesignCanvasView(this)

        canvasContainer.removeAllViews()
        canvasContainer.addView(
            designCanvasView,
            FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.MATCH_PARENT,
                FrameLayout.LayoutParams.MATCH_PARENT
            )
        )

        designCanvasView.setOnElementSelectionListener { selectedElement ->
            updateActionButtons(selectedElement)
        }

        loadExistingDesign()
    }

    // YENİ: Element ekleme metodları
    private fun addFreeTextElement(content: String, styleIndex: Int) {
        val element = DesignElement().apply {
            type = ElementType.FREE_TEXT
            x = 100
            y = 150 + (designCanvasView.elements.size * 60)
            freeTextContent = content
            setDefaultSize()

            // Stil uygula
            when (styleIndex) {
                1 -> PredefinedStyles.getTitleStyle().applyToElement(this) // Başlık
                2 -> PredefinedStyles.getSubtitleStyle().applyToElement(this) // Alt başlık
                3 -> PredefinedStyles.getPriceStyle().applyToElement(this) // Fiyat
                4 -> PredefinedStyles.getWarningStyle().applyToElement(this) // Uyarı
            }
        }

        designCanvasView.addElement(element)
        Toast.makeText(this, "✏️ Serbest metin eklendi", Toast.LENGTH_SHORT).show()
    }

    private fun addShapeElement(shapeIndex: Int, colorIndex: Int) {
        val colors = arrayOf(
            Color.BLACK, Color.BLUE, Color.RED,
            Color.parseColor("#4CAF50"), Color.GRAY, Color.parseColor("#FF9800")
        )

        val element = DesignElement().apply {
            type = ElementType.SHAPE
            x = 150
            y = 100 + (designCanvasView.elements.size * 80)

            when (shapeIndex) {
                0 -> shapeType = ShapeType.RECTANGLE
                1 -> shapeType = ShapeType.CIRCLE
                2 -> {
                    shapeType = ShapeType.LINE
                    lineDirection = LineDirection.HORIZONTAL
                }
                3 -> {
                    shapeType = ShapeType.LINE
                    lineDirection = LineDirection.VERTICAL
                }
                4 -> {
                    shapeType = ShapeType.LINE
                    lineDirection = LineDirection.DIAGONAL_TL_BR
                }
                5 -> shapeType = ShapeType.OVAL
            }

            strokeColor = colors[colorIndex]
            strokeWidth = 3f
            fillColor = Color.TRANSPARENT
            setDefaultSize()
        }

        designCanvasView.addElement(element)
        Toast.makeText(this, "📐 Şekil eklendi", Toast.LENGTH_SHORT).show()
    }

    private fun addFixedImageElement(imagePath: String, imageName: String) {
        val element = DesignElement().apply {
            type = ElementType.FIXED_IMAGE
            x = 100
            y = 100 + (designCanvasView.elements.size * 70)
            fixedImagePath = imagePath
            fixedImageName = imageName
            setDefaultSize()
        }

        designCanvasView.addElement(element)
    }

    private fun addLogoElement() {
        val element = DesignElement().apply {
            type = ElementType.LOGO
            x = 50
            y = 50
            width = 120
            height = 60
            label = "Logo"
            fieldName = "logo"
            textColor = Color.BLUE
            fontSize = 14f
            isBold = true
        }
        designCanvasView.addElement(element)
        Toast.makeText(this, "🏷️ Logo alanı eklendi", Toast.LENGTH_SHORT).show()
    }

    private fun showStyleDialog() {
        val selectedElement = designCanvasView.getSelectedElement()
        if (selectedElement == null) {
            Toast.makeText(this, "Stil düzenlemek için element seçin", Toast.LENGTH_SHORT).show()
            return
        }

        // Element tipine göre uygun stil dialogu göster
        when (selectedElement.type) {
            ElementType.TEXT_FIELD, ElementType.TEXT, ElementType.FREE_TEXT ->
                showTextStyleDialog(selectedElement)
            ElementType.SHAPE ->
                showShapeStyleDialog(selectedElement)
            ElementType.FIXED_IMAGE, ElementType.IMAGE ->
                showImageStyleDialog(selectedElement)
            else ->
                Toast.makeText(this, "Bu element tipi için stil düzenleme desteklenmiyor", Toast.LENGTH_SHORT).show()
        }
    }

    private fun showTextStyleDialog(element: DesignElement) {
        // Mevcut text style dialog kodunu kullan, ama geliştirilmiş hali
        val context = this
        val dialogLayout = LinearLayout(context).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(32, 32, 32, 32)
        }

        // Başlık
        val titleText = TextView(context).apply {
            text = "🎨 Text Stil Düzenleme"
            textSize = 18f
            setTextColor(Color.BLACK)
            setPadding(0, 0, 0, 16)
        }
        dialogLayout.addView(titleText)

        // Font Size
        val fontSizeLabel = TextView(context).apply {
            text = "Font Boyutu: ${element.fontSize.toInt()}px"
            textSize = 14f
            setTextColor(Color.DKGRAY)
        }
        dialogLayout.addView(fontSizeLabel)

        val fontSizeSeekBar = SeekBar(context).apply {
            max = 60
            progress = (element.fontSize - 8).toInt().coerceAtLeast(0)
            setOnSeekBarChangeListener(object : SeekBar.OnSeekBarChangeListener {
                override fun onProgressChanged(seekBar: SeekBar?, progress: Int, fromUser: Boolean) {
                    fontSizeLabel.text = "Font Boyutu: ${progress + 8}px"
                }
                override fun onStartTrackingTouch(seekBar: SeekBar?) {}
                override fun onStopTrackingTouch(seekBar: SeekBar?) {}
            })
        }
        dialogLayout.addView(fontSizeSeekBar)

        // Style checkboxes
        val styleLayout = LinearLayout(context).apply {
            orientation = LinearLayout.HORIZONTAL
            setPadding(0, 16, 0, 8)
        }

        val boldCheckBox = CheckBox(context).apply {
            text = "Kalın"
            isChecked = element.isBold
        }
        val italicCheckBox = CheckBox(context).apply {
            text = "İtalik"
            isChecked = element.isItalic
        }
        val underlineCheckBox = CheckBox(context).apply {
            text = "Altı Çizili"
            isChecked = element.isUnderline
        }

        styleLayout.addView(boldCheckBox)
        styleLayout.addView(italicCheckBox)
        styleLayout.addView(underlineCheckBox)
        dialogLayout.addView(styleLayout)

        // Text Color
        val colorLabel = TextView(context).apply {
            text = "Metin Rengi:"
            textSize = 14f
            setTextColor(Color.DKGRAY)
            setPadding(0, 16, 0, 8)
        }
        dialogLayout.addView(colorLabel)

        val colorSpinner = Spinner(context).apply {
            val colors = arrayOf("Siyah", "Mavi", "Kırmızı", "Yeşil", "Turuncu", "Mor", "Beyaz")
            val adapter = ArrayAdapter(context, android.R.layout.simple_spinner_item, colors)
            adapter.setDropDownViewResource(android.R.layout.simple_spinner_dropdown_item)
            setAdapter(adapter)

            // Mevcut rengi seç
            when (element.textColor) {
                Color.BLACK -> setSelection(0)
                Color.BLUE -> setSelection(1)
                Color.RED -> setSelection(2)
                Color.GREEN -> setSelection(3)
                Color.parseColor("#FF9800") -> setSelection(4)
                Color.parseColor("#9C27B0") -> setSelection(5)
                Color.WHITE -> setSelection(6)
            }
        }
        dialogLayout.addView(colorSpinner)

        // Alignment
        val alignmentLabel = TextView(context).apply {
            text = "Hizalama:"
            textSize = 14f
            setTextColor(Color.DKGRAY)
            setPadding(0, 16, 0, 8)
        }
        dialogLayout.addView(alignmentLabel)

        val alignmentGroup = RadioGroup(context)

        val leftAlignId = View.generateViewId()
        val centerAlignId = View.generateViewId()
        val rightAlignId = View.generateViewId()

        val leftAlign = RadioButton(context).apply {
            text = "Sol"
            id = leftAlignId
            isChecked = element.alignment == Alignment.LEFT
        }
        val centerAlign = RadioButton(context).apply {
            text = "Orta"
            id = centerAlignId
            isChecked = element.alignment == Alignment.CENTER
        }
        val rightAlign = RadioButton(context).apply {
            text = "Sağ"
            id = rightAlignId
            isChecked = element.alignment == Alignment.RIGHT
        }

        alignmentGroup.addView(leftAlign)
        alignmentGroup.addView(centerAlign)
        alignmentGroup.addView(rightAlign)
        dialogLayout.addView(alignmentGroup)

        // YENİ: Free text için içerik düzenleme - SCOPE SORUNU DÜZELTİLDİ
        var contentEditText: EditText? = null
        if (element.type == ElementType.FREE_TEXT) {
            val contentLabel = TextView(context).apply {
                text = "Metin İçeriği:"
                textSize = 14f
                setTextColor(Color.DKGRAY)
                setPadding(0, 16, 0, 4)
            }
            dialogLayout.addView(contentLabel)

            contentEditText = EditText(context).apply {
                setText(element.freeTextContent)
                hint = "Metin içeriği..."
            }
            dialogLayout.addView(contentEditText)
        }

        // Dialog oluştur
        val dialog = AlertDialog.Builder(context)
            .setView(dialogLayout)
            .setPositiveButton("Uygula") { _, _ ->
                // Değişiklikleri uygula
                element.fontSize = (fontSizeSeekBar.progress + 8).toFloat()
                element.isBold = boldCheckBox.isChecked
                element.isItalic = italicCheckBox.isChecked
                element.isUnderline = underlineCheckBox.isChecked

                // Renk
                element.textColor = when (colorSpinner.selectedItemPosition) {
                    0 -> Color.BLACK
                    1 -> Color.BLUE
                    2 -> Color.RED
                    3 -> Color.GREEN
                    4 -> Color.parseColor("#FF9800")
                    5 -> Color.parseColor("#9C27B0")
                    6 -> Color.WHITE
                    else -> Color.BLACK
                }

                // Hizalama
                element.alignment = when (alignmentGroup.checkedRadioButtonId) {
                    leftAlignId -> Alignment.LEFT
                    centerAlignId -> Alignment.CENTER
                    rightAlignId -> Alignment.RIGHT
                    else -> Alignment.LEFT
                }

                // YENİ: Free text content - SCOPE SORUNU DÜZELTİLDİ
                if (element.type == ElementType.FREE_TEXT && contentEditText != null) {
                    element.freeTextContent = contentEditText.text.toString()
                }

                designCanvasView.invalidate()
                Toast.makeText(this, "✅ Stil güncellendi", Toast.LENGTH_SHORT).show()
            }
            .setNegativeButton("İptal", null)
            .create()

        dialog.show()
    }

    private fun showShapeStyleDialog(element: DesignElement) {
        // YENİ: Shape stil dialog'u - kısa tutuyorum
        Toast.makeText(this, "🔧 Şekil stil düzenleme yakında eklenecek", Toast.LENGTH_SHORT).show()
    }

    private fun showImageStyleDialog(element: DesignElement) {
        // YENİ: Image stil dialog'u
        Toast.makeText(this, "🔧 Resim stil düzenleme yakında eklenecek", Toast.LENGTH_SHORT).show()
    }

    // DÜZELTME: addFieldElement metodunu 3 parametre alacak şekilde güncelliyoruz
    private fun addFieldElement(field: FieldItem, customLabel: String, showAsImage: Boolean = false) {
        // Ayırıcı satırı kontrol et
        if (field.fieldName.isEmpty()) {
            Toast.makeText(this, "Bu sadece ayırıcı, field değil", Toast.LENGTH_SHORT).show()
            return
        }

        val element = DesignElement().apply {
            // Element tipini showAsImage parametresine göre belirle
            type = if (showAsImage) ElementType.IMAGE else ElementType.TEXT_FIELD

            x = 100
            y = 150 + (designCanvasView.elements.size * 60)
            width = when(field.fieldName) {
                "price" -> 120
                "barcode" -> 180
                "productName" -> 300
                "imageUrl" -> if (showAsImage) 150 else 200
                else -> 200
            }
            height = if (showAsImage) 120 else 40

            label = if (customLabel.isNotEmpty()) customLabel else
                field.displayName.replace(Regex("^[🏢💰🏷️📝📂🖼️☑️🔢💯📄📋]+\\s*"), "") // Icon'ları kaldır
            fieldName = field.fieldName

            // Metin özellikleri (sadece text field için)
            if (!showAsImage) {
                textColor = when(field.fieldName) {
                    "price" -> Color.parseColor("#27AE60")
                    "barcode" -> Color.GRAY
                    else -> Color.BLACK
                }
                fontSize = when(field.fieldName) {
                    "price" -> 18f
                    "productName" -> 20f
                    else -> 16f
                }
                isBold = field.fieldName == "productName" || field.fieldName == "price"

                // Background renkler
                backgroundColor = when(field.fieldName) {
                    "price" -> Color.parseColor("#E8F5E8")
                    "productName" -> Color.parseColor("#F8F9FA")
                    else -> Color.WHITE
                }
            } else {
                // Image özellikleri
                backgroundColor = Color.parseColor("#F0F0F0")
                borderColor = Color.GRAY
                borderWidth = 1f
            }
        }

        designCanvasView.addElement(element)
        val displayType = if (showAsImage) "görsel" else "metin"
        Toast.makeText(this, "📝 ${element.label} alanı ($displayType) eklendi", Toast.LENGTH_SHORT).show()
    }

    private fun deleteSelectedElement() {
        val selectedElement = designCanvasView.getSelectedElement()
        if (selectedElement != null) {
            designCanvasView.removeElement(selectedElement)
            Toast.makeText(this, "🗑️ Element silindi", Toast.LENGTH_SHORT).show()
        } else {
            Toast.makeText(this, "Silinecek element seçin", Toast.LENGTH_SHORT).show()
        }
    }

    private fun updateActionButtons(selectedElement: DesignElement?) {
        // Null safe approach
        deleteButton?.isEnabled = selectedElement != null

        // Stil butonu element tipine göre aktif
        styleButton?.isEnabled = selectedElement != null &&
                (selectedElement.type == ElementType.TEXT ||
                        selectedElement.type == ElementType.TEXT_FIELD ||
                        selectedElement.type == ElementType.FREE_TEXT ||
                        selectedElement.type == ElementType.SHAPE ||
                        selectedElement.type == ElementType.FIXED_IMAGE)
    }

    private fun saveDesignToSettings() {
        try {
            val elements = designCanvasView.elements
            val json = JSONObject()
            val elementsArray = JSONArray()

            for (element in elements) {
                val elementJson = JSONObject()

                // Her element için ortak alanlar
                elementJson.put("type", element.type.name)
                elementJson.put("x", element.x)
                elementJson.put("y", element.y)
                elementJson.put("width", element.width)
                elementJson.put("height", element.height)

                // Element tipine göre özel alanlar
                when (element.type) {
                    ElementType.LOGO -> {
                        elementJson.put("label", element.label ?: "Logo")
                        elementJson.put("fieldName", element.fieldName ?: "logo")
                    }

                    ElementType.TEXT_FIELD, ElementType.TEXT, ElementType.FREE_TEXT -> {
                        elementJson.put("label", element.label ?: "")
                        elementJson.put("fieldName", element.fieldName ?: "")
                        elementJson.put("textColor", element.textColor ?: Color.BLACK)
                        elementJson.put("fontSize", (element.fontSize ?: 16f).toDouble())
                        elementJson.put("isBold", element.isBold ?: false)
                        elementJson.put("isItalic", element.isItalic ?: false)
                        elementJson.put("isUnderline", element.isUnderline ?: false)
                        elementJson.put("alignment", element.alignment?.name ?: "LEFT")
                        if (element.type == ElementType.FREE_TEXT) {
                            elementJson.put("freeTextContent", element.freeTextContent ?: "")
                        }
                    }

                    ElementType.SHAPE -> {
                        elementJson.put("shapeType", element.shapeType?.name ?: "RECTANGLE")
                        elementJson.put("strokeColor", element.strokeColor ?: Color.BLACK)
                        //elementJson.put("fillColor", element.fillColor ?: Color.TRANSPARENT)
                        //elementJson.put("strokeWidth", element.strokeWidth ?: 2f)
                    }

                    ElementType.IMAGE, ElementType.FIXED_IMAGE -> {
                        elementJson.put("label", element.label ?: "")
                        if (element.type == ElementType.FIXED_IMAGE) {
                            elementJson.put("fixedImagePath", element.fixedImagePath ?: "")
                            elementJson.put("fixedImageName", element.fixedImageName ?: "")
                        } else {
                            elementJson.put("fieldName", element.fieldName ?: "")
                        }
                        //elementJson.put("borderColor", element.borderColor ?: Color.GRAY)
                        //elementJson.put("borderWidth", element.borderWidth ?: 1f)
                    }

                    else -> {
                        // PRODUCT_INFO, GROUP veya diğer tipler için temel alanlar
                        elementJson.put("label", element.label ?: "")
                        elementJson.put("fieldName", element.fieldName ?: "")
                    }
                }

                elementsArray.put(elementJson)
            }

            json.put("elements", elementsArray)
            File(filesDir, "settings.json").writeText(json.toString())
            Toast.makeText(this, "✅ ${elements.size} element kaydedildi", Toast.LENGTH_SHORT).show()

        } catch (e: Exception) {
            Toast.makeText(this, "❌ Hata: ${e.message}", Toast.LENGTH_SHORT).show()
        }
    }

    private fun loadExistingDesign() {
        try {
            val file = File(filesDir, "settings.json")
            if (!file.exists()) {
                Toast.makeText(this, "ℹ️ Tasarım dosyası yok, yeni tasarım oluşturun", Toast.LENGTH_SHORT).show()
                return
            }

            val json = JSONObject(file.readText())
            val elementsArray = json.optJSONArray("elements")

            if (elementsArray == null) {
                Toast.makeText(this, "ℹ️ Boş tasarım - elementler ekleyerek başlayın", Toast.LENGTH_SHORT).show()
                return
            }

            designCanvasView.elements.clear()

            for (i in 0 until elementsArray.length()) {
                val elementJson = elementsArray.getJSONObject(i)
                val elementType = ElementType.valueOf(elementJson.getString("type"))

                val element = DesignElement().apply {
                    type = elementType
                    x = elementJson.getInt("x")
                    y = elementJson.getInt("y")
                    width = elementJson.getInt("width")
                    height = elementJson.getInt("height")

                    // Element tipine göre özel alanları yükle
                    when (elementType) {
                        ElementType.LOGO -> {
                            label = elementJson.optString("label", "Logo")
                            fieldName = elementJson.optString("fieldName", "logo")
                            textColor = Color.BLUE
                            fontSize = 14f
                            isBold = true
                        }

                        ElementType.TEXT_FIELD, ElementType.TEXT, ElementType.FREE_TEXT -> {
                            label = elementJson.optString("label", "")
                            fieldName = elementJson.optString("fieldName", "")
                            textColor = elementJson.optInt("textColor", Color.BLACK)
                            fontSize = elementJson.optDouble("fontSize", 16.0).toFloat()
                            isBold = elementJson.optBoolean("isBold", false)
                            isItalic = elementJson.optBoolean("isItalic", false)
                            isUnderline = elementJson.optBoolean("isUnderline", false)
                            alignment = try {
                                Alignment.valueOf(elementJson.optString("alignment", "LEFT"))
                            } catch (e: Exception) {
                                Alignment.LEFT
                            }
                            if (elementType == ElementType.FREE_TEXT) {
                                freeTextContent = elementJson.optString("freeTextContent", "")
                            }
                        }

                        ElementType.SHAPE -> {
                            shapeType = ShapeType.valueOf(elementJson.optString("shapeType", "RECTANGLE"))
                            strokeColor = elementJson.optInt("strokeColor", Color.BLACK)
                            fillColor = elementJson.optInt("fillColor", Color.TRANSPARENT)
                            strokeWidth = elementJson.optDouble("strokeWidth", 2.0).toFloat()
                        }

                        ElementType.IMAGE, ElementType.FIXED_IMAGE -> {
                            label = elementJson.optString("label", "")
                            if (elementType == ElementType.FIXED_IMAGE) {
                                fixedImagePath = elementJson.optString("fixedImagePath", "")
                                fixedImageName = elementJson.optString("fixedImageName", "")
                            } else {
                                fieldName = elementJson.optString("fieldName", "")
                            }
                            //borderColor = elementJson.optInt("borderColor", Color.GRAY)
                            //borderWidth = elementJson.optDouble("borderWidth", 1.0).toFloat()
                        }

                        else -> {
                            // PRODUCT_INFO, GROUP veya diğer tipler için temel yükleme
                            label = elementJson.optString("label", "")
                            fieldName = elementJson.optString("fieldName", "")
                            textColor = Color.BLACK
                            fontSize = 16f
                            isBold = false
                        }
                    }
                }
                designCanvasView.elements.add(element)
            }

            designCanvasView.invalidate()
            Toast.makeText(this, "✅ ${elementsArray.length()} element yüklendi", Toast.LENGTH_SHORT).show()

        } catch (e: Exception) {
            Toast.makeText(this, "❌ Yükleme hatası: ${e.message}", Toast.LENGTH_SHORT).show()
        }
    }
}