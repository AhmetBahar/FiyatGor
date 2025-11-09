package com.metis.fg

import android.Manifest
import android.app.AlertDialog
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Bundle
import android.widget.Toast
import androidx.appcompat.app.AppCompatActivity
import androidx.camera.core.*
import androidx.camera.lifecycle.ProcessCameraProvider
import androidx.core.app.ActivityCompat
import androidx.core.content.ContextCompat
import com.google.mlkit.vision.barcode.BarcodeScanning
import com.google.mlkit.vision.common.InputImage
import com.metis.fg.databinding.ActivityMainBinding
import java.util.concurrent.Executors
import android.graphics.BitmapFactory
import android.graphics.Bitmap
import android.util.Base64
import java.io.ByteArrayOutputStream
import android.text.InputType
import android.widget.EditText
import java.io.File
import android.os.Handler
import android.os.Looper
import android.view.MotionEvent
import org.json.JSONObject
import org.json.JSONArray
import okhttp3.*
import kotlinx.coroutines.*
import android.util.Log
import android.widget.LinearLayout
import android.widget.TextView
import android.widget.Button
import android.graphics.Color
import android.content.ClipboardManager
import android.content.Context
import android.os.Build
import android.view.KeyEvent
import android.view.View

class MainActivity : AppCompatActivity() {

    private lateinit var binding: ActivityMainBinding
    private val cameraExecutor = Executors.newSingleThreadExecutor()
    private val barcodeScanner = BarcodeScanning.getClient()
    private var cameraStarted = false
    private var lastScannedBarcode: String? = null
    private var isProcessingBarcode = false

    // HTTP Client ve Coroutine Scope
    private val httpClient = OkHttpClient()
    private val coroutineScope = CoroutineScope(Dispatchers.Main + SupervisorJob())

    // Basit lisanslama sistemi
    private lateinit var licenseManager: LicenseManager
    private var isLicenseValid = false

    // NEW: Image settings için
    private lateinit var imageSettings: ImageSettings

    // Scanner type: "camera" veya "hardware"
    private var scannerType = "camera"

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        binding = ActivityMainBinding.inflate(layoutInflater)
        setContentView(binding.root)

        // NEW: Image settings'i yükle
        loadImageSettings()

        // Scanner type ayarını yükle
        loadScannerType()

        // Lisanslama sistemini başlat
        licenseManager = LicenseManager(this)

        //initializeDemoMode()
        // Hardware bilgileri için izinleri kontrol et ve iste
        checkAndRequestPermissions()

        // Lisans kontrolü yap
        checkLicenseAndProceed()
    }

    private fun getDemoMode(): DemoMode {
        val prefs = getSharedPreferences("demo_settings", Context.MODE_PRIVATE)
        val modeValue = prefs.getInt("demo_mode", 0)
        return DemoMode.values().find { it.value == modeValue } ?: DemoMode.OFF
    }

    // NEW: Image settings yükleme metodu
    private fun loadImageSettings() {
        try {
            imageSettings = ImageSettingsManager.loadImageSettings(this)
            Log.d("MainActivity", "✅ Image settings loaded: $imageSettings")
        } catch (e: Exception) {
            Log.e("MainActivity", "❌ Image settings load error: ${e.message}", e)
            imageSettings = ImageSettings() // Default settings
        }
    }

    // Scanner type yükleme
    private fun loadScannerType() {
        try {
            val settingsFile = File(filesDir, "app_settings.json")
            if (settingsFile.exists()) {
                val settings = JSONObject(settingsFile.readText())
                scannerType = settings.optString("scanner_type", "camera")
                Log.d("MainActivity", "✅ Scanner type loaded: $scannerType")
            } else {
                scannerType = "camera"
                Log.d("MainActivity", "📄 Using default scanner type: camera")
            }
        } catch (e: Exception) {
            Log.e("MainActivity", "❌ Scanner type load error: ${e.message}", e)
            scannerType = "camera"
        }
    }

    private fun checkAndRequestPermissions() {
        val permissionsToRequest = mutableListOf<String>()

        // Camera izni - sadece kamera modunda gerekli
        if (scannerType == "camera") {
            if (ContextCompat.checkSelfPermission(this, Manifest.permission.CAMERA)
                != PackageManager.PERMISSION_GRANTED) {
                permissionsToRequest.add(Manifest.permission.CAMERA)
            }
        }

        // Phone state izni (Hardware Serial için - API 26+)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            if (ContextCompat.checkSelfPermission(this, Manifest.permission.READ_PHONE_STATE)
                != PackageManager.PERMISSION_GRANTED) {
                permissionsToRequest.add(Manifest.permission.READ_PHONE_STATE)
            }
        }

        // Location izni (MAC address için - Android 6.0+ gerektirir)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
            if (ContextCompat.checkSelfPermission(this, Manifest.permission.ACCESS_FINE_LOCATION)
                != PackageManager.PERMISSION_GRANTED) {
                permissionsToRequest.add(Manifest.permission.ACCESS_FINE_LOCATION)
            }
        }

        // İzin talep et
        if (permissionsToRequest.isNotEmpty()) {
            Log.d("MainActivity", "Requesting permissions: ${permissionsToRequest.joinToString()}")
            ActivityCompat.requestPermissions(
                this,
                permissionsToRequest.toTypedArray(),
                1001
            )
        } else {
            Log.d("MainActivity", "All required permissions already granted")
        }
    }

    override fun onRequestPermissionsResult(
        requestCode: Int,
        permissions: Array<out String>,
        grantResults: IntArray
    ) {
        super.onRequestPermissionsResult(requestCode, permissions, grantResults)

        if (requestCode == 1001) {
            val deniedPermissions = mutableListOf<String>()

            for (i in permissions.indices) {
                if (grantResults[i] != PackageManager.PERMISSION_GRANTED) {
                    deniedPermissions.add(permissions[i])
                }
            }

            if (deniedPermissions.isNotEmpty()) {
                Log.w("MainActivity", "Denied permissions: ${deniedPermissions.joinToString()}")

                // Kritik izinler kontrol et - sadece kamera modundaysa uyar
                if (deniedPermissions.contains(Manifest.permission.CAMERA) && scannerType == "camera") {
                    Toast.makeText(this, "⚠️ Kamera izni gerekli - Barkod tarama çalışmayacak", Toast.LENGTH_LONG).show()
                    return // Kamera modu için kritik izin, durmalı
                }

                // Diğer izinler opsiyonel - lisans için kullanılır ama uygulama çalışır
                Log.d("MainActivity", "Optional permissions denied, app will continue")
            } else {
                Log.d("MainActivity", "All permissions granted")
            }

            // İzinler sonrası uygun modu başlat
            if (isLicenseValid) {
                if (scannerType == "camera") {
                    startCamera()
                } else {
                    setupHardwareScanner()
                }
            }
        }
    }

    private fun checkLicenseAndProceed() {
        coroutineScope.launch {
            try {
                binding.scanInstructionText.text = "🔐 Lisans kontrol ediliyor..."

                val licenseStatus = licenseManager.checkLicenseStatus()

                when (licenseStatus) {
                    LicenseStatus.VALID -> {
                        isLicenseValid = true
                        runOnUiThread {
                            binding.scanInstructionText.text = "✅ Lisans geçerli - Uygulama hazır"
                            initializeApp()
                        }
                    }
                    LicenseStatus.NOT_ACTIVATED -> {
                        runOnUiThread {
                            binding.scanInstructionText.text = "❌ Aktivasyon gerekli"
                            showActivationOptions()
                        }
                    }
                    LicenseStatus.INVALID_DEVICE -> {
                        runOnUiThread {
                            binding.scanInstructionText.text = "🚫 Geçersiz cihaz"
                            showInvalidDeviceDialog()
                        }
                    }
                    LicenseStatus.INVALID -> {
                        runOnUiThread {
                            binding.scanInstructionText.text = "❌ Geçersiz lisans"
                            showInvalidLicenseDialog()
                        }
                    }
                    LicenseStatus.ERROR -> {
                        runOnUiThread {
                            binding.scanInstructionText.text = "⚠️ Lisans kontrol hatası"
                            showLicenseErrorDialog()
                        }
                    }
                }
            } catch (e: Exception) {
                runOnUiThread {
                    binding.scanInstructionText.text = "❌ Sistem hatası"
                    Toast.makeText(this@MainActivity, "Lisans kontrol hatası: ${e.message}", Toast.LENGTH_LONG).show()
                }
            }
        }
    }

    private fun showActivationOptions() {
        val deviceKey = licenseManager.generateDeviceKey()

        val builder = AlertDialog.Builder(this)
        builder.setTitle("🔐 Uygulama Aktivasyonu")
        builder.setMessage("Aktivasyon yönteminizi seçin:")

        // Otomatik aktivasyon butonu
        builder.setPositiveButton("🌐 Otomatik Aktivasyon") { dialog, _ ->
            dialog.dismiss()
            performAutoActivation()
        }

        // Manuel aktivasyon butonu
        builder.setNegativeButton("✋ Manuel Aktivasyon") { dialog, _ ->
            dialog.dismiss()
            showManualActivationDialog(deviceKey)
        }

        // Cihaz anahtarını göster butonu
        builder.setNeutralButton("📱 Cihaz Anahtarı") { dialog, _ ->
            dialog.dismiss()
            showDeviceKeyDialog(deviceKey)
        }

        builder.setCancelable(false)
        builder.show()
    }

    private fun showDeviceKeyDialog(deviceKey: String) {
        val dialogView = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(50, 50, 50, 50)
        }

        val titleText = TextView(this).apply {
            text = "📱 Cihaz Anahtarı"
            textSize = 18f
            setTextColor(Color.BLACK)
            setPadding(0, 0, 0, 20)
        }
        dialogView.addView(titleText)

        val infoText = TextView(this).apply {
            text = "Bu anahtarı web panelinde kullanarak aktivasyon kodu üretebilirsiniz:"
            textSize = 14f
            setTextColor(Color.GRAY)
            setPadding(0, 0, 0, 20)
        }
        dialogView.addView(infoText)

        val deviceKeyText = TextView(this).apply {
            text = deviceKey
            textSize = 16f
            setTextColor(Color.BLACK)
            setBackgroundColor(Color.LTGRAY)
            setPadding(20, 20, 20, 20)
            typeface = android.graphics.Typeface.MONOSPACE
        }
        dialogView.addView(deviceKeyText)

        val copyText = TextView(this).apply {
            text = "Uzun basarak kopyalayabilirsiniz"
            textSize = 12f
            setTextColor(Color.GRAY)
            setPadding(0, 20, 0, 0)
        }
        dialogView.addView(copyText)

        // Kopyalama işlevi
        deviceKeyText.setOnLongClickListener {
            val clipboard = getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
            val clip = android.content.ClipData.newPlainText("Device Key", deviceKey)
            clipboard.setPrimaryClip(clip)
            Toast.makeText(this, "📋 Cihaz anahtarı kopyalandı", Toast.LENGTH_SHORT).show()
            true
        }

        val dialog = AlertDialog.Builder(this)
            .setView(dialogView)
            .setPositiveButton("Manuel Aktivasyon") { _, _ ->
                showManualActivationDialog(deviceKey)
            }
            .setNegativeButton("Otomatik Aktivasyon") { _, _ ->
                performAutoActivation()
            }
            .setNeutralButton("Geri") { _, _ ->
                showActivationOptions()
            }
            .setCancelable(false)
            .create()

        dialog.show()
    }

    private fun showManualActivationDialog(deviceKey: String) {
        val dialogView = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(50, 50, 50, 50)
        }

        val titleText = TextView(this).apply {
            text = "✋ Manuel Aktivasyon"
            textSize = 18f
            setTextColor(Color.BLACK)
            setPadding(0, 0, 0, 20)
        }
        dialogView.addView(titleText)

        val deviceIdText = TextView(this).apply {
            text = "Cihaz Anahtarı: ${deviceKey.take(12)}..."
            textSize = 12f
            setTextColor(Color.GRAY)
            setPadding(0, 0, 0, 20)
        }
        dialogView.addView(deviceIdText)

        val activationInput = EditText(this).apply {
            hint = "Aktivasyon kodunu girin (MFG-XXXX-XXXX-XXXX)"
            inputType = InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_FLAG_CAP_CHARACTERS
            setPadding(20, 20, 20, 20)
        }
        dialogView.addView(activationInput)

        val infoText = TextView(this).apply {
            text = "Web panelinden cihaz anahtarınız ile aktivasyon kodu oluşturun ve buraya girin."
            textSize = 12f
            setTextColor(Color.GRAY)
            setPadding(0, 20, 0, 0)
        }
        dialogView.addView(infoText)

        val dialog = AlertDialog.Builder(this)
            .setView(dialogView)
            .setPositiveButton("Aktivasyon Yap") { _, _ ->
                val activationCode = activationInput.text.toString().trim()
                if (activationCode.isNotEmpty()) {
                    performManualActivation(activationCode)
                } else {
                    Toast.makeText(this, "Lütfen aktivasyon kodunu girin", Toast.LENGTH_SHORT).show()
                    showManualActivationDialog(deviceKey)
                }
            }
            .setNegativeButton("Cihaz Anahtarını Göster") { _, _ ->
                showDeviceKeyDialog(deviceKey)
            }
            .setNeutralButton("Geri") { _, _ ->
                showActivationOptions()
            }
            .setCancelable(false)
            .create()

        dialog.show()
    }

    private fun performAutoActivation() {
        coroutineScope.launch {
            try {
                binding.scanInstructionText.text = "🔄 Otomatik aktivasyon yapılıyor..."

                val result = licenseManager.autoActivate()

                runOnUiThread {
                    when (result) {
                        ActivationResult.SUCCESS -> {
                            isLicenseValid = true
                            binding.scanInstructionText.text = "✅ Otomatik aktivasyon başarılı!"
                            Toast.makeText(this@MainActivity, "Otomatik aktivasyon başarılı!", Toast.LENGTH_LONG).show()
                            initializeApp()
                        }
                        ActivationResult.DEVICE_ALREADY_REGISTERED -> {
                            isLicenseValid = true
                            binding.scanInstructionText.text = "✅ Cihaz zaten kayıtlı!"
                            Toast.makeText(this@MainActivity, "Cihaz zaten kayıtlı ve aktif", Toast.LENGTH_LONG).show()
                            initializeApp()
                        }
                        ActivationResult.DEVICE_BLOCKED -> {
                            binding.scanInstructionText.text = "🚫 Cihaz engellenmiş"
                            Toast.makeText(this@MainActivity, "Bu cihaz engellenmiş durumda", Toast.LENGTH_LONG).show()
                            showActivationOptions()
                        }
                        ActivationResult.NETWORK_ERROR -> {
                            binding.scanInstructionText.text = "🌐 Bağlantı hatası"
                            Toast.makeText(this@MainActivity, "İnternet bağlantısını kontrol edin", Toast.LENGTH_LONG).show()
                            showActivationOptions()
                        }
                        else -> {
                            binding.scanInstructionText.text = "❌ Otomatik aktivasyon başarısız"
                            Toast.makeText(this@MainActivity, "Otomatik aktivasyon başarısız - Manuel aktivasyon deneyin", Toast.LENGTH_LONG).show()
                            showActivationOptions()
                        }
                    }
                }
            } catch (e: Exception) {
                runOnUiThread {
                    binding.scanInstructionText.text = "❌ Aktivasyon hatası"
                    Toast.makeText(this@MainActivity, "Aktivasyon hatası: ${e.message}", Toast.LENGTH_LONG).show()
                    showActivationOptions()
                }
            }
        }
    }

    private fun performManualActivation(activationCode: String) {
        coroutineScope.launch {
            try {
                binding.scanInstructionText.text = "🔄 Manuel aktivasyon yapılıyor..."

                val result = licenseManager.activateWithCode(activationCode)

                runOnUiThread {
                    when (result) {
                        ActivationResult.SUCCESS -> {
                            isLicenseValid = true
                            binding.scanInstructionText.text = "✅ Manuel aktivasyon başarılı!"
                            Toast.makeText(this@MainActivity, "Manuel aktivasyon başarılı!", Toast.LENGTH_LONG).show()
                            initializeApp()
                        }
                        ActivationResult.INVALID_CODE -> {
                            binding.scanInstructionText.text = "❌ Geçersiz kod"
                            Toast.makeText(this@MainActivity, "Geçersiz aktivasyon kodu", Toast.LENGTH_LONG).show()
                            showActivationOptions()
                        }
                        ActivationResult.CODE_EXPIRED -> {
                            binding.scanInstructionText.text = "⏰ Kod süresi dolmuş"
                            Toast.makeText(this@MainActivity, "Aktivasyon kodunun süresi dolmuş", Toast.LENGTH_LONG).show()
                            showActivationOptions()
                        }
                        ActivationResult.DEVICE_MISMATCH -> {
                            binding.scanInstructionText.text = "🚫 Cihaz uyumsuzluğu"
                            Toast.makeText(this@MainActivity, "Bu kod farklı bir cihaz için oluşturulmuş", Toast.LENGTH_LONG).show()
                            showActivationOptions()
                        }
                        ActivationResult.NETWORK_ERROR -> {
                            binding.scanInstructionText.text = "🌐 Bağlantı hatası"
                            Toast.makeText(this@MainActivity, "İnternet bağlantısını kontrol edin", Toast.LENGTH_LONG).show()
                            showActivationOptions()
                        }
                        else -> {
                            binding.scanInstructionText.text = "❌ Manuel aktivasyon başarısız"
                            Toast.makeText(this@MainActivity, "Manuel aktivasyon başarısız oldu", Toast.LENGTH_LONG).show()
                            showActivationOptions()
                        }
                    }
                }
            } catch (e: Exception) {
                runOnUiThread {
                    binding.scanInstructionText.text = "❌ Aktivasyon hatası"
                    Toast.makeText(this@MainActivity, "Aktivasyon hatası: ${e.message}", Toast.LENGTH_LONG).show()
                    showActivationOptions()
                }
            }
        }
    }

    private fun showInvalidDeviceDialog() {
        AlertDialog.Builder(this)
            .setTitle("🚫 Geçersiz Cihaz")
            .setMessage("Bu uygulama farklı bir cihazda lisanslanmıştır.\n\nBu cihazda kullanım için yeni aktivasyon gereklidir.")
            .setPositiveButton("Yeni Aktivasyon") { _, _ ->
                licenseManager.clearLicense()
                showActivationOptions()
            }
            .setNegativeButton("Çıkış") { _, _ ->
                finish()
            }
            .setCancelable(false)
            .show()
    }

    private fun showInvalidLicenseDialog() {
        AlertDialog.Builder(this)
            .setTitle("❌ Geçersiz Lisans")
            .setMessage("Lisans doğrulaması başarısız oldu.\n\nTekrar aktivasyon gerekebilir.")
            .setPositiveButton("Yeni Aktivasyon") { _, _ ->
                licenseManager.clearLicense()
                showActivationOptions()
            }
            .setNegativeButton("Çıkış") { _, _ ->
                finish()
            }
            .setCancelable(false)
            .show()
    }

    private fun showLicenseErrorDialog() {
        AlertDialog.Builder(this)
            .setTitle("⚠️ Lisans Kontrol Hatası")
            .setMessage("Lisans kontrolü sırasında bir hata oluştu.\n\nİnternet bağlantınızı kontrol edin ve tekrar deneyin.")
            .setPositiveButton("Tekrar Dene") { _, _ ->
                checkLicenseAndProceed()
            }
            .setNegativeButton("Çıkış") { _, _ ->
                finish()
            }
            .setCancelable(false)
            .show()
    }

    private fun initializeApp() {
        // Lisans geçerli - normal uygulama başlatılır
        val userLogoFile = File(filesDir, "user_logo.png")
        if (userLogoFile.exists()) {
            val bitmap = BitmapFactory.decodeFile(userLogoFile.absolutePath)
            binding.logoImageView.setImageBitmap(bitmap)
        } else {
            binding.logoImageView.setImageResource(R.drawable.metis)
        }

        binding.logoImageView.setOnLongClickListener {
            enableAdminMode()
            true
        }
        ensureSettingsFile()

        var isHandlerActive = false
        val longPressHandler = Handler(Looper.getMainLooper())
        val longPressRunnable = Runnable {
            isHandlerActive = false
            enableAdminMode()
        }

        binding.logoImageView.setOnTouchListener { v, event ->
            when (event.action) {
                MotionEvent.ACTION_DOWN -> {
                    isHandlerActive = true
                    longPressHandler.postDelayed(longPressRunnable, 3000)
                    true
                }
                MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL -> {
                    if (isHandlerActive) {
                        longPressHandler.removeCallbacks(longPressRunnable)
                        isHandlerActive = false
                    }
                    true
                }
                else -> false
            }
        }

        // Scanner type'a göre kamera veya hardware okuyucu başlat
        if (scannerType == "camera") {
            if (ContextCompat.checkSelfPermission(this, Manifest.permission.CAMERA)
                == PackageManager.PERMISSION_GRANTED
            ) {
                startCamera()
            } else {
                ActivityCompat.requestPermissions(
                    this,
                    arrayOf(Manifest.permission.CAMERA),
                    1001
                )
            }
        } else {
            // Hardware scanner mode - kamerayı başlatma
            setupHardwareScanner()
        }
    }

    override fun onResume() {
        super.onResume()

        if (!isLicenseValid) {
            return
        }

        // Settings'i yeniden yükle (ayarlar değişmiş olabilir)
        loadScannerType()

        if (scannerType == "camera") {
            if (!cameraStarted) {
                //Toast.makeText(this, "📷 Kamera başlatılıyor...", Toast.LENGTH_SHORT).show()
                startCamera()
            } else {
                try {
                    val cameraProviderFuture = ProcessCameraProvider.getInstance(this)
                    if (cameraProviderFuture.get().hasCamera(CameraSelector.DEFAULT_FRONT_CAMERA)) {
                        //Toast.makeText(this, "📷 Kamera durumu kontrol ediliyor...", Toast.LENGTH_SHORT).show()
                    }
                } catch (e: Exception) {
                    //Toast.makeText(this, "📷 Kamera yeniden başlatılıyor...", Toast.LENGTH_SHORT).show()
                    cameraStarted = false
                    startCamera()
                }
            }
        } else {
            // Hardware scanner mode - kamerayı durdur ve hardware scanner'ı aktif et
            if (cameraStarted) {
                stopCamera()
            }
            setupHardwareScanner()
        }

        isProcessingBarcode = false
    }

    private fun enableAdminMode() {
        if (!isLicenseValid) {
            Toast.makeText(this, "❌ Lisans geçerli değil - Admin paneline erişim engellendi", Toast.LENGTH_LONG).show()
            return
        }

        val builder = AlertDialog.Builder(this)
        builder.setTitle("🔐 Yönetici Şifresi")

        val input = EditText(this)
        input.inputType = InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_VARIATION_PASSWORD
        input.hint = "Şifrenizi girin"
        builder.setView(input)

        builder.setPositiveButton("Giriş") { dialog, _ ->
            val enteredPassword = input.text.toString()
            val correctPassword = getAdminPasswordFromSettings()

            if (enteredPassword == correctPassword) {
                Toast.makeText(this, "✅ Şifre doğru", Toast.LENGTH_SHORT).show()
                dialog.dismiss()
                showAdminOptions()
            } else {
                Toast.makeText(this, "❌ Şifre yanlış", Toast.LENGTH_SHORT).show()
                dialog.dismiss()
            }
        }

        builder.setNegativeButton("İptal") { dialog, _ ->
            dialog.cancel()
        }

        builder.show()
    }

    private fun showAdminOptions() {
        val builder = AlertDialog.Builder(this)
        builder.setTitle("⚙️ Yönetici Menüsü")
        builder.setMessage("Ne yapmak istiyorsunuz?")

        builder.setPositiveButton("🖥️ Admin Paneli") { dialog, _ ->
            stopCamera()
            openAdminPanel()
            dialog.dismiss()
        }

        builder.setNegativeButton("📄 Lisans Bilgileri") { dialog, _ ->
            showLicenseInfo()
            dialog.dismiss()
        }

        builder.setNeutralButton("🚪 Çıkış") { dialog, _ ->
            Toast.makeText(this, "👋 Uygulama kapatılıyor", Toast.LENGTH_SHORT).show()
            dialog.dismiss()
            finish()
        }

        builder.setCancelable(true)
        builder.show()
    }

    private fun showLicenseInfo() {
        val licenseInfo = licenseManager.getLicenseInfo()

        val message = if (licenseInfo != null) {
            """
            📄 Lisans Bilgileri:
            
            🔑 Cihaz Anahtarı: ${licenseInfo.deviceKey.take(12)}...
            📟 Aktivasyon Kodu: ${licenseInfo.activationCode}
            📅 Aktivasyon Tarihi: ${licenseInfo.getActivatedDateString()}
            🔍 Son Doğrulama: ${licenseInfo.getLastVerifiedString()}
            """.trimIndent()
        } else {
            "❌ Lisans bilgileri okunamadı"
        }

        AlertDialog.Builder(this)
            .setTitle("📄 Lisans Durumu")
            .setMessage(message)
            .setPositiveButton("Tamam", null)
            .show()
    }

    override fun onBackPressed() {
        // Ana ekranda geri tuşuna basınca hiçbir şey yapma
    }

    // Diğer metodlar aynen kalıyor...
    private fun getAdminPasswordFromSettings(): String {
        return try {
            val settingsFile = File(filesDir, "settings.json")
            if (settingsFile.exists()) {
                val content = JSONObject(settingsFile.readText())
                content.optString("password", "metisadmin")
            } else {
                "metisadmin"
            }
        } catch (e: Exception) {
            Toast.makeText(this, "⚠️ Şifre okuma hatası, default şifre kullanılıyor", Toast.LENGTH_SHORT).show()
            "metisadmin"
        }
    }

    private fun stopCamera() {
        try {
            val cameraProviderFuture = ProcessCameraProvider.getInstance(this)
            cameraProviderFuture.get().unbindAll()
            cameraStarted = false
            Toast.makeText(this, "📷 Kamera durduruldu", Toast.LENGTH_SHORT).show()
        } catch (e: Exception) {
            e.printStackTrace()
            cameraStarted = false
        }
    }

    private fun ensureSettingsFile() {
        val targetFile = File(filesDir, "settings.json")
        if (!targetFile.exists()) {
            try {
                val defaultSettings = JSONObject().apply {
                    // Authentication
                    put("password", "metisadmin")

                    // App Settings
                    put("version", "1.0")
                    put("created", System.currentTimeMillis())
                    put("display_duration", 5000)
                    put("scan_cooldown", 2000)

                    // DataSource Settings (Backend API)
                    put("api_url", "https://your-backend-api.com") // Gerçek URL'inizi yazın
                    put("api_key", "")
                    put("api_timeout", 10000)
                    put("api_retry_count", 2)
                    put("api_enabled", true)

                    // Display Design
                    put("display_design", JSONObject().apply {
                        put("canvasWidth", 800)
                        put("canvasHeight", 600)
                        put("gridSize", 20)
                        put("elements", JSONArray())
                        put("selectedFields", JSONArray())
                        put("version", "1.0")
                        put("lastSaved", System.currentTimeMillis())
                    })
                }
                targetFile.writeText(defaultSettings.toString(4))
                Log.d("MainActivity", "✅ Unified settings.json created")
                Toast.makeText(this, "✅ Ayar dosyası oluşturuldu", Toast.LENGTH_SHORT).show()
            } catch (e: Exception) {
                e.printStackTrace()
                Toast.makeText(this, "❌ Ayar dosyası oluşturulamadı: ${e.message}", Toast.LENGTH_LONG).show()
            }
        } else {
            // Mevcut dosyayı upgrade et - eksik alanları ekle
            upgradeSettingsFile(targetFile)
        }
    }

    private fun upgradeSettingsFile(settingsFile: File) {
        try {
            val settings = JSONObject(settingsFile.readText())
            var needsUpdate = false

            // API ayarları yoksa ekle
            if (!settings.has("api_url")) {
                settings.put("api_url", "https://your-backend-api.com")
                settings.put("api_key", "")
                settings.put("api_timeout", 10000)
                settings.put("api_retry_count", 2)
                settings.put("api_enabled", true)
                needsUpdate = true
                Log.d("MainActivity", "✅ API settings added to existing settings.json")
            }

            // Display design yoksa ekle
            if (!settings.has("display_design")) {
                settings.put("display_design", JSONObject().apply {
                    put("canvasWidth", 800)
                    put("canvasHeight", 600)
                    put("gridSize", 20)
                    put("elements", JSONArray())
                    put("selectedFields", JSONArray())
                    put("version", "1.0")
                    put("lastSaved", System.currentTimeMillis())
                })
                needsUpdate = true
                Log.d("MainActivity", "✅ Display design added to existing settings.json")
            }

            if (needsUpdate) {
                settingsFile.writeText(settings.toString(4))
                Toast.makeText(this, "✅ Ayarlar güncellendi", Toast.LENGTH_SHORT).show()
            }

        } catch (e: Exception) {
            Log.e("MainActivity", "❌ Settings upgrade failed", e)
        }
    }

    private fun openAdminPanel() {
        val intent = Intent(this, AdminActivity::class.java)
        startActivity(intent)
    }

    // Hardware scanner için kurulum
    private fun setupHardwareScanner() {
        try {
            Log.d("MainActivity", "⌨️ Hardware scanner mode activated")

            // Kamera preview'ı gizle
            binding.previewView.alpha = 0f

            // Hardware scanner input'u GÖRÜNÜR yap
            binding.hardwareScannerInput.visibility = View.VISIBLE

            // Instruction text'i güncelle
            binding.scanInstructionText.text = "⌨️ Hardware barkod okuyucu ile tarayın"

            // EditText'e focus ver
            binding.hardwareScannerInput.requestFocus()

            // EditorActionListener kullan - daha güvenilir Enter tuşu algılama
            binding.hardwareScannerInput.setOnEditorActionListener { textView, actionId, event ->
                Log.d("MainActivity", "⌨️ EditorAction triggered! actionId=$actionId")
                val barcode = textView.text.toString().trim()
                Log.d("MainActivity", "⌨️ Barcode read: '$barcode'")

                if (barcode.isNotEmpty() && barcode != lastScannedBarcode && !isProcessingBarcode) {
                    lastScannedBarcode = barcode
                    isProcessingBarcode = true

                    Log.d("MainActivity", "⌨️ Hardware scanner barcode: $barcode")

                    runOnUiThread {
                        binding.scanInstructionText.text = "📦 Barkod: $barcode"

                        // Görsel feedback
                        binding.rootLayout.setBackgroundColor(android.graphics.Color.WHITE)
                        binding.rootLayout.postDelayed({
                            binding.rootLayout.setBackgroundColor(ContextCompat.getColor(this, R.color.bg_default))
                        }, 150)

                        showProductDisplay(barcode)
                    }

                    // Input'u temizle
                    textView.setText("")

                    // İşlem tamamlanınca flag'i resetle
                    Handler(Looper.getMainLooper()).postDelayed({
                        isProcessingBarcode = false
                    }, 1000)
                }

                true // Event'i tükettik
            }

        } catch (e: Exception) {
            Log.e("MainActivity", "❌ Hardware scanner setup error: ${e.message}", e)
            Toast.makeText(this, "❌ Hardware okuyucu başlatılamadı: ${e.message}", Toast.LENGTH_LONG).show()
        }
    }

    private fun startCamera() {
        if (!isLicenseValid) {
            Toast.makeText(this, "❌ Lisans geçerli değil - Kamera erişimi engellendi", Toast.LENGTH_SHORT).show()
            return
        }

        if (ContextCompat.checkSelfPermission(this, Manifest.permission.CAMERA) != PackageManager.PERMISSION_GRANTED) {
            Toast.makeText(this, "❌ Kamera izni yok", Toast.LENGTH_SHORT).show()
            return
        }

        // Kamera preview'ı görünür yap
        binding.previewView.alpha = 1f

        // Hardware scanner input'u gizle
        binding.hardwareScannerInput.visibility = View.GONE

        // Instruction text güncelle
        binding.scanInstructionText.text = "📷 Barkodu kamera ile tarayın"

        cameraStarted = true
        val cameraProviderFuture = ProcessCameraProvider.getInstance(this)
        cameraProviderFuture.addListener({
            try {
                val cameraProvider = cameraProviderFuture.get()

                val preview = Preview.Builder().build().also {
                    it.setSurfaceProvider(binding.previewView.surfaceProvider)
                }

                val imageAnalysis = ImageAnalysis.Builder()
                    .setBackpressureStrategy(ImageAnalysis.STRATEGY_KEEP_ONLY_LATEST)
                    .build()

                imageAnalysis.setAnalyzer(cameraExecutor) { imageProxy ->
                    processImageProxy(imageProxy)
                }

                val cameraSelector = CameraSelector.DEFAULT_FRONT_CAMERA

                cameraProvider.unbindAll()
                cameraProvider.bindToLifecycle(this, cameraSelector, preview, imageAnalysis)

                runOnUiThread {
                    binding.scanInstructionText.text = "📷 Kamera hazır - Barkod tarayın"
                }

                Toast.makeText(this, "✅ Kamera başlatıldı", Toast.LENGTH_SHORT).show()

            } catch (e: Exception) {
                cameraStarted = false
                Toast.makeText(this, "❌ Kamera başlatılamadı: ${e.message}", Toast.LENGTH_LONG).show()
            }
        }, ContextCompat.getMainExecutor(this))
    }

    private fun processImageProxy(imageProxy: ImageProxy) {
        if (!isLicenseValid) {
            imageProxy.close()
            return
        }

        val mediaImage = imageProxy.image ?: run {
            imageProxy.close()
            return
        }

        val image = InputImage.fromMediaImage(mediaImage, imageProxy.imageInfo.rotationDegrees)

        barcodeScanner.process(image)
            .addOnSuccessListener { barcodes ->
                for (barcode in barcodes) {
                    val rawValue = barcode.rawValue
                    if (!rawValue.isNullOrEmpty() && rawValue != lastScannedBarcode && !isProcessingBarcode) {
                        lastScannedBarcode = rawValue
                        isProcessingBarcode = true

                        runOnUiThread {
                            binding.scanInstructionText.text = "📦 Barkod: $rawValue"

                            binding.rootLayout.setBackgroundColor(android.graphics.Color.WHITE)
                            binding.rootLayout.postDelayed({
                                binding.rootLayout.setBackgroundColor(ContextCompat.getColor(this, R.color.bg_default))
                            }, 150)

                            showProductDisplay(rawValue)
                        }
                        break
                    }
                }
            }
            .addOnFailureListener {
                Toast.makeText(this, "Barkod tarama hatası", Toast.LENGTH_SHORT).show()
            }
            .addOnCompleteListener {
                imageProxy.close()
            }
    }

    // Diğer helper metodları buraya ekleyebilirsiniz (showProductDisplay vs.)
    private fun showProductDisplay(barcode: String) {
        coroutineScope.launch {
            try {

                val demoMode = getDemoMode()

                if (demoMode != DemoMode.OFF) {
                    Toast.makeText(this@MainActivity, "📺 Demo Mode: ${demoMode.title}", Toast.LENGTH_SHORT).show()
                    val demoData = getDemoData(demoMode, barcode)
                    showProductDisplayWithData(demoData)
                    return@launch
                }

                Toast.makeText(this@MainActivity, "🔄 Backend sorgulanıyor...", Toast.LENGTH_SHORT).show()

                val productData = queryProductData(barcode)

                if (productData.isEmpty()) {
                    Toast.makeText(this@MainActivity, "❌ Backend'den hiç veri gelmedi!", Toast.LENGTH_LONG).show()
                    return@launch
                }

                val intent = Intent(this@MainActivity, ProductDisplayActivity::class.java)

                // ÖZEL KONTROL: image_base64 var mı?
                val imageBase64 = productData["image_base64"] ?: ""
                if (imageBase64.isNotEmpty()) {
                    Toast.makeText(this@MainActivity, "✅ Image found: ${imageBase64.length} chars", Toast.LENGTH_SHORT).show()
                } else {
                    Toast.makeText(this@MainActivity, "⚠️ No image in productData", Toast.LENGTH_SHORT).show()
                }

                // Tüm verileri JSON'a çevir
                val productJson = JSONObject()
                productData.forEach { (key, value) ->
                    productJson.put(key, value)
                }

                // JSON string olarak gönder
                intent.putExtra("productJson", productJson.toString())

                // DEBUG: JSON içeriğini kontrol et
                Log.d("MainActivity", "📤 Sending JSON: ${productJson.toString().take(200)}...")

                Toast.makeText(this@MainActivity, "🚀 Display açılıyor...", Toast.LENGTH_SHORT).show()
                startActivity(intent)

                val cooldownMs = getScanCooldown()
                Handler(Looper.getMainLooper()).postDelayed({
                    isProcessingBarcode = false
                    lastScannedBarcode = null
                }, cooldownMs)

            } catch (e: Exception) {
                Handler(Looper.getMainLooper()).postDelayed({
                    isProcessingBarcode = false
                    lastScannedBarcode = null
                }, 2000)

                Toast.makeText(this@MainActivity, "❌ Hata: ${e.message}", Toast.LENGTH_LONG).show()
            }
        }
    }

    private fun getDemoData(demoMode: DemoMode, barcode: String): JSONObject {
        val demoData = JSONObject()
        demoData.put("barcode", barcode)
        demoData.put("success", true)
        demoData.put("demo_mode", true)
        demoData.put("demo_type", demoMode.value.toString())

        when (demoMode) {
            DemoMode.CHOCOLATE -> {
                demoData.put("name", "Ülker Çikolata")
                demoData.put("price", "₺15.99")
                demoData.put("description", "Sütlü çikolata - 80gr")
                demoData.put("brand", "Ülker")
                demoData.put("category", "Gıda")
                demoData.put("stock", "✅ Stokta")
                // Base64 çikolata görseli
                demoData.put("image_base64", getChocolateBase64())
                demoData.put("image_status", "success")
                demoData.put("auto_close", true)
                demoData.put("display_duration", 5000)
            }

            DemoMode.SHOES -> {
                demoData.put("name", "Nike Air Max")
                demoData.put("price", "₺899.99")
                demoData.put("brand", "Nike")
                demoData.put("category", "Ayakkabı")
                demoData.put("sizes", "39,40,41,42")
                demoData.put("colors", "Siyah,Beyaz,Kahverengi")

                // Genel stok durumu
                demoData.put("size_39", "✅ Stokta")
                demoData.put("size_40", "✅ Stokta")
                demoData.put("size_41", "❌ Tükendi")
                demoData.put("size_42", "✅ Stokta")
                demoData.put("color_black", "✅ Mevcut")
                demoData.put("color_white", "✅ Mevcut")
                demoData.put("color_brown", "⏳ Sınırlı")

                // Mağaza stok bilgileri - Kadıköy
                demoData.put("store_kadikoy_name", "Kadıköy Mağaza")
                demoData.put("store_kadikoy_39_black", "5 adet")
                demoData.put("store_kadikoy_39_white", "3 adet")
                demoData.put("store_kadikoy_39_brown", "1 adet")
                demoData.put("store_kadikoy_40_black", "8 adet")
                demoData.put("store_kadikoy_40_white", "4 adet")
                demoData.put("store_kadikoy_40_brown", "2 adet")
                demoData.put("store_kadikoy_41_black", "0 adet")
                demoData.put("store_kadikoy_41_white", "0 adet")
                demoData.put("store_kadikoy_41_brown", "0 adet")
                demoData.put("store_kadikoy_42_black", "6 adet")
                demoData.put("store_kadikoy_42_white", "2 adet")
                demoData.put("store_kadikoy_42_brown", "1 adet")

                // Mağaza stok bilgileri - Ataşehir
                demoData.put("store_atasehir_name", "Ataşehir Mağaza")
                demoData.put("store_atasehir_39_black", "3 adet")
                demoData.put("store_atasehir_39_white", "7 adet")
                demoData.put("store_atasehir_39_brown", "0 adet")
                demoData.put("store_atasehir_40_black", "4 adet")
                demoData.put("store_atasehir_40_white", "5 adet")
                demoData.put("store_atasehir_40_brown", "1 adet")
                demoData.put("store_atasehir_41_black", "0 adet")
                demoData.put("store_atasehir_41_white", "0 adet")
                demoData.put("store_atasehir_41_brown", "0 adet")
                demoData.put("store_atasehir_42_black", "9 adet")
                demoData.put("store_atasehir_42_white", "6 adet")
                demoData.put("store_atasehir_42_brown", "0 adet")

                // Mağaza stok bilgileri - Maltepe
                demoData.put("store_maltepe_name", "Maltepe Mağaza")
                demoData.put("store_maltepe_39_black", "2 adet")
                demoData.put("store_maltepe_39_white", "1 adet")
                demoData.put("store_maltepe_39_brown", "3 adet")
                demoData.put("store_maltepe_40_black", "7 adet")
                demoData.put("store_maltepe_40_white", "8 adet")
                demoData.put("store_maltepe_40_brown", "0 adet")
                demoData.put("store_maltepe_41_black", "0 adet")
                demoData.put("store_maltepe_41_white", "0 adet")
                demoData.put("store_maltepe_41_brown", "0 adet")
                demoData.put("store_maltepe_42_black", "4 adet")
                demoData.put("store_maltepe_42_white", "3 adet")
                demoData.put("store_maltepe_42_brown", "2 adet")

                // Toplam stok özeti
                demoData.put("total_stock", "61 adet")
                demoData.put("total_stores", "3 mağaza")
                demoData.put("most_available", "40 numara - Siyah/Beyaz")
                demoData.put("least_available", "41 numara - Tüm renkler tükendi")

                // Mağaza önerileri
                demoData.put("recommendation_39", "En çok stok: Ataşehir (Beyaz), Kadıköy (Siyah)")
                demoData.put("recommendation_40", "Tüm mağazalarda mevcut")
                demoData.put("recommendation_41", "❌ Hiçbir mağazada yok - Sipariş gerekli")
                demoData.put("recommendation_42", "En çok stok: Ataşehir (Siyah), Kadıköy (Siyah)")

                demoData.put("image_base64", getShoesBase64()) // Ayakkabı görseli
                demoData.put("image_status", "success")
                demoData.put("auto_close", false) // Manuel kapanma
                demoData.put("interactive", true)
                demoData.put("store_inventory", true)
            }

            DemoMode.WHOLESALE -> {
                demoData.put("name", "Samsung Galaxy A54")
                demoData.put("brand", "Samsung")
                demoData.put("category", "Cep Telefonu")
                demoData.put("model", "Galaxy A54 5G")
                demoData.put("color", "Awesome Black")
                demoData.put("storage", "128GB")
                demoData.put("ram", "6GB RAM")

                // Fiyat bilgileri
                demoData.put("retail_price", "₺12.999")
                demoData.put("dealer_price", "₺8.500")
                demoData.put("campaign", "%20 İndirim")
                demoData.put("campaign_price", "₺6.800")
                demoData.put("profit_margin", "₺4.199 kar")

                // Sipariş bilgileri
                demoData.put("min_order", "10 Adet")
                demoData.put("max_order", "100 Adet")
                demoData.put("stock_available", "250 adet stokta")

                // Ödeme seçenekleri
                demoData.put("payment_cash", "✅ Nakit (%5 ek indirim)")
                demoData.put("payment_card", "✅ Kredi Kartı")
                demoData.put("payment_transfer", "✅ Havale (%3 ek indirim)")
                demoData.put("payment_check", "✅ Çek (30-60-90 gün)")
                demoData.put("payment_installment", "✅ 6 Taksit")

                // Teslimat bilgileri
                demoData.put("delivery", "1-2 gün")
                demoData.put("delivery_method", "Kargo (ücretsiz)")
                demoData.put("delivery_location", "İstanbul içi aynı gün")

                // Kampanya detayları
                demoData.put("discount_rate", "20")
                demoData.put("campaign_end", "30 Ekim'e kadar")
                demoData.put("bulk_discount", "50+ adet alımda %25 indirim")

                // Teknik özellikler (kısa)
                demoData.put("screen", "6.4\" Super AMOLED")
                demoData.put("camera", "50MP + 12MP + 5MP")
                demoData.put("battery", "5000mAh")
                demoData.put("warranty", "2 Yıl Resmi Garanti")

                // Satış notları
                demoData.put("sales_note", "Çok satılan model - Stok sınırlı")
                demoData.put("recommendation", "En çok tercih edilen renk: Siyah")

                // Görsel
                demoData.put("image_base64", getSamsungPhoneBase64()) // Samsung telefon görseli
                demoData.put("image_status", "success")
                demoData.put("auto_close", true)
                demoData.put("display_duration", 10000) // 10 saniye - daha fazla bilgi var
            }

            else -> {
                demoData.put("name", "Demo Ürün")
                demoData.put("price", "₺0.00")
            }
        }

        return demoData
    }

    // Yardımcı: Drawable'dan Base64'e çevir
    private fun drawableToBase64(drawableResId: Int): String {
        return try {
            val bitmap = BitmapFactory.decodeResource(resources, drawableResId)
            val outputStream = ByteArrayOutputStream()
            bitmap.compress(Bitmap.CompressFormat.JPEG, 85, outputStream)
            val imageBytes = outputStream.toByteArray()
            "data:image/jpeg;base64," + Base64.encodeToString(imageBytes, Base64.NO_WRAP)
        } catch (e: Exception) {
            Log.e("MainActivity", "❌ Drawable to Base64 error: ${e.message}")
            "" // Boş döndür hata durumunda
        }
    }

    private fun getChocolateBase64(): String {
        // Eğer drawable'da demo_chocolate.jpg varsa onu kullan
        val drawableId = resources.getIdentifier("demo_chocolate", "drawable", packageName)
        return if (drawableId != 0) {
            drawableToBase64(drawableId)
        } else {
            // Yoksa placeholder mavi kare
            "/9j/4AAQSkZJRgABAQEAYABgAAD//gA7Q1JFQVRPUjogZ2QtanBlZyB2MS4wICh1c2luZyBJSkcgSlBFRyB2NjIpLCBxdWFsaXR5ID0gODAK/9sAQwAGBAUGBQQGBgUGBwcGCAoQCgoJCQoUDg8MEBcUGBgXFBYWGh0lHxobIxwWFiAsICMmJykqKRkfLTAtKDAlKCko/9sAQwEHBwcKCAoTCgoTKBoWGigoKCgoKCgoKCgoKCgoKCgoKCgoKCgoKCgoKCgoKCgoKCgoKCgoKCgoKCgoKCgoKCgo/8AAEQgAQABAAwEiAAIRAQMRAf/EAB8AAAEFAQEBAQEBAAAAAAAAAAABAgMEBQYHCAkKC//EALUQAAIBAwMCBAMFBQQEAAABfQECAwAEEQUSITFBBhNRYQcicRQygZGhCCNCscEVUtHwJDNicoIJChYXGBkaJSYnKCkqNDU2Nzg5OkNERUZHSElKU1RVVldYWVpjZGVmZ2hpanN0dXZ3eHl6g4SFhoeIiYqSk5SVlpeYmZqio6Slpqeoqaqys7S1tre4ubrCw8TFxsfIycrS09TV1tfY2drh4uPk5ebn6Onq8fLz9PX29/j5+v/EAB8BAAMBAQEBAQEBAQEAAAAAAAABAgMEBQYHCAkKC//EALURAAIBAgQEAwQHBQQEAAECdwABAgMRBAUhMQYSQVEHYXETIjKBkRRCobHwCRPR4fEVYnKCCQoWFxgZGiUmJygpKjQ1Njc4OTpDREVGR0hJSlNUVVZXWFlaY2RlZmdoaWpzdHV2d3h5eoOEhYaHiImKkpOUlZaXmJmaoqOkpaanqKmqsrO0tba3uLm6wsPExcbHyMnK0tPU1dbX2Nna4eLj5OXm5+jp6vHy8/T19vf4+fr/2gAMAwEAAhEDEQA/APf6KKKACiiigAooooAKKKKACiiigAooooAKKKKACiiigAooooAKKKKACiiigAooooAKKKKACiiigAooooAKKKKACiiigAooooAKKKKACiiigAooooAKKKKACiiigAooooAKKKKACiiigAooooAKKKKACiiigAooooAKKKKACiiigAooooAKKKKACiiigAooooAKKKKACiiigAooooAKKKKACiiigD/2Q=="
        }
    }

    private fun getSamsungPhoneBase64(): String {
        // Eğer drawable'da demo_phone.jpg varsa onu kullan
        val drawableId = resources.getIdentifier("demo_phone", "drawable", packageName)
        return if (drawableId != 0) {
            drawableToBase64(drawableId)
        } else {
            // Yoksa placeholder mavi kare
            "/9j/4AAQSkZJRgABAQEAYABgAAD//gA7Q1JFQVRPUjogZ2QtanBlZyB2MS4wICh1c2luZyBJSkcgSlBFRyB2NjIpLCBxdWFsaXR5ID0gODAK/9sAQwAGBAUGBQQGBgUGBwcGCAoQCgoJCQoUDg8MEBcUGBgXFBYWGh0lHxobIxwWFiAsICMmJykqKRkfLTAtKDAlKCko/9sAQwEHBwcKCAoTCgoTKBoWGigoKCgoKCgoKCgoKCgoKCgoKCgoKCgoKCgoKCgoKCgoKCgoKCgoKCgoKCgoKCgoKCgo/8AAEQgAQABAAwEiAAIRAQMRAf/EAB8AAAEFAQEBAQEBAAAAAAAAAAABAgMEBQYHCAkKC//EALUQAAIBAwMCBAMFBQQEAAABfQECAwAEEQUSITFBBhNRYQcicRQygZGhCCNCscEVUtHwJDNicoIJChYXGBkaJSYnKCkqNDU2Nzg5OkNERUZHSElKU1RVVldYWVpjZGVmZ2hpanN0dXZ3eHl6g4SFhoeIiYqSk5SVlpeYmZqio6Slpqeoqaqys7S1tre4ubrCw8TFxsfIycrS09TV1tfY2drh4uPk5ebn6Onq8fLz9PX29/j5+v/EAB8BAAMBAQEBAQEBAQEAAAAAAAABAgMEBQYHCAkKC//EALURAAIBAgQEAwQHBQQEAAECdwABAgMRBAUhMQYSQVEHYXETIjKBkRRCobHwCRPR4fEVYnKCCQoWFxgZGiUmJygpKjQ1Njc4OTpDREVGR0hJSlNUVVZXWFlaY2RlZmdoaWpzdHV2d3h5eoOEhYaHiImKkpOUlZaXmJmaoqOkpaanqKmqsrO0tba3uLm6wsPExcbHyMnK0tPU1dbX2Nna4eLj5OXm5+jp6vHy8/T19vf4+fr/2gAMAwEAAhEDEQA/APf6KKKACiiigAooooAKKKKACiiigAooooAKKKKACiiigAooooAKKKKACiiigAooooAKKKKACiiigAooooAKKKKACiiigAooooAKKKKACiiigAooooAKKKKACiiigAooooAKKKKACiiigAooooAKKKKACiiigAooooAKKKKACiiigAooooAKKKKACiiigAooooAKKKKACiiigAooooAKKKKACiiigD/2Q=="
        }
    }
    private fun getShoesBase64(): String {
        // Eğer drawable'da demo_shoe.jpg varsa onu kullan
        val drawableId = resources.getIdentifier("demo_shoe", "drawable", packageName)
        return if (drawableId != 0) {
            drawableToBase64(drawableId)
        } else {
            // Yoksa placeholder mavi kare
            "/9j/4AAQSkZJRgABAQEAYABgAAD//gA7Q1JFQVRPUjogZ2QtanBlZyB2MS4wICh1c2luZyBJSkcgSlBFRyB2NjIpLCBxdWFsaXR5ID0gODAK/9sAQwAGBAUGBQQGBgUGBwcGCAoQCgoJCQoUDg8MEBcUGBgXFBYWGh0lHxobIxwWFiAsICMmJykqKRkfLTAtKDAlKCko/9sAQwEHBwcKCAoTCgoTKBoWGigoKCgoKCgoKCgoKCgoKCgoKCgoKCgoKCgoKCgoKCgoKCgoKCgoKCgoKCgoKCgoKCgo/8AAEQgAQABAAwEiAAIRAQMRAf/EAB8AAAEFAQEBAQEBAAAAAAAAAAABAgMEBQYHCAkKC//EALUQAAIBAwMCBAMFBQQEAAABfQECAwAEEQUSITFBBhNRYQcicRQygZGhCCNCscEVUtHwJDNicoIJChYXGBkaJSYnKCkqNDU2Nzg5OkNERUZHSElKU1RVVldYWVpjZGVmZ2hpanN0dXZ3eHl6g4SFhoeIiYqSk5SVlpeYmZqio6Slpqeoqaqys7S1tre4ubrCw8TFxsfIycrS09TV1tfY2drh4uPk5ebn6Onq8fLz9PX29/j5+v/EAB8BAAMBAQEBAQEBAQEAAAAAAAABAgMEBQYHCAkKC//EALURAAIBAgQEAwQHBQQEAAECdwABAgMRBAUhMQYSQVEHYXETIjKBkRRCobHwCRPR4fEVYnKCCQoWFxgZGiUmJygpKjQ1Njc4OTpDREVGR0hJSlNUVVZXWFlaY2RlZmdoaWpzdHV2d3h5eoOEhYaHiImKkpOUlZaXmJmaoqOkpaanqKmqsrO0tba3uLm6wsPExcbHyMnK0tPU1dbX2Nna4eLj5OXm5+jp6vHy8/T19vf4+fr/2gAMAwEAAhEDEQA/APf6KKKACiiigAooooAKKKKACiiigAooooAKKKKACiiigAooooAKKKKACiiigAooooAKKKKACiiigAooooAKKKKACiiigAooooAKKKKACiiigAooooAKKKKACiiigAooooAKKKKACiiigAooooAKKKKACiiigAooooAKKKKACiiigAooooAKKKKACiiigAooooAKKKKACiiigAooooAKKKKACiiigD/2Q=="
        }
    }
    // YENİ: showProductDisplayWithData metodu
    private fun showProductDisplayWithData(productData: JSONObject) {
        val intent = Intent(this@MainActivity, ProductDisplayActivity::class.java)
        intent.putExtra("productJson", productData.toString())

        Log.d("MainActivity", "📤 Sending product data: ${productData.toString().take(200)}...")
        startActivity(intent)

        // Demo mode'da farklı cooldown süreleri
        val demoMode = getDemoMode()
        val cooldownMs = when (demoMode) {
            DemoMode.SHOES -> 500L // Ayakkabı demosu için kısa cooldown
            DemoMode.WHOLESALE -> 1000L // Toptancı için orta cooldown
            else -> getScanCooldown() // Normal cooldown
        }

        Handler(Looper.getMainLooper()).postDelayed({
            isProcessingBarcode = false
            lastScannedBarcode = null
        }, cooldownMs)
    }

    private suspend fun queryProductData(barcode: String): Map<String, String> {
        val productData = mutableMapOf<String, String>()
        productData["barcode"] = barcode

        try {
            val dataSourceSettings = loadDataSourceSettings()
            if (dataSourceSettings != null) {
                val apiData = queryWebServiceAsync(barcode, dataSourceSettings)
                productData.putAll(apiData)
            } else {
                productData["error_message"] = "Veri kaynağı ayarlanmamış"
                productData["suggestion"] = "Admin panelinden veri kaynağı ayarlarını yapılandırın"
            }
        } catch (e: Exception) {
            productData["error_message"] = "Veri sorgulama hatası: ${e.message}"
            productData["suggestion"] = "Veri kaynağı bağlantısını kontrol edin"
        }

        return productData
    }

    // NEW: Image settings destekli queryWebServiceAsync
    private suspend fun queryWebServiceAsync(barcode: String, settings: JSONObject): Map<String, String> {
        return withContext(Dispatchers.IO) {
            val productData = mutableMapOf<String, String>()

            try {
                val apiUrl = settings.optString("api_url", "")
                if (apiUrl.isEmpty()) {
                    productData["error_message"] = "API URL boş"
                    productData["suggestion"] = "Veri kaynağı ayarlarında API URL tanımlayın"
                    return@withContext productData
                }

                val baseUrl = apiUrl.removeSuffix("/")

                // NEW: Image settings'i URL parametresi olarak ekle
                val imageParam = if (imageSettings.isImageEnabled()) {
                    "image_type=${imageSettings.imageType}&image_quality=${imageSettings.imageQuality}&image_max_size=${imageSettings.imageMaxSize}"
                } else {
                    "image_type=0" // Resim istemiyoruz
                }

                val productUrl = "$baseUrl/api/products/$barcode?$imageParam"

                Log.d("MainActivity", "🔗 Product API Request with image: $productUrl")
                Log.d("MainActivity", "📷 Image settings: enabled=${imageSettings.isImageEnabled()}, type=${imageSettings.imageType}")

                val networkManager = ReliableNetworkManager(this@MainActivity)

                val authType = settings.optString("api_auth_type", "none")
                val authValue = settings.optString("api_key", "")

                val result = networkManager.makeApiCall(
                    url = productUrl,
                    authType = authType,
                    authValue = authValue
                )

                when (result) {
                    is ReliableNetworkManager.NetworkResult.Success -> {
                        val parsedData = parseProductResponse(result.rawResponse, barcode)
                        productData.putAll(parsedData)

                        // NEW: Image debug info ekle
                        try {
                            val responseJson = JSONObject(result.rawResponse)
                            val imageInfo = responseJson.optJSONObject("image_info")
                            if (imageInfo != null) {
                                productData["debug_image_status"] = imageInfo.optString("status", "unknown")
                                productData["debug_image_message"] = imageInfo.optString("message", "")
                                Log.d("MainActivity", "📸 Image info from backend: ${imageInfo.toString()}")
                            }
                        } catch (e: Exception) {
                            Log.w("MainActivity", "Could not parse image info", e)
                        }
                    }
                    is ReliableNetworkManager.NetworkResult.Error -> {
                        productData["success"] = "false"
                        productData["error_message"] = result.message
                        productData["suggestion"] = "Bağlantı ayarlarını kontrol edin"
                        productData["query_status"] = "network_error"
                    }
                }

            } catch (e: Exception) {
                productData["error_message"] = "Web servis hatası: ${e.message}"
                productData["suggestion"] = "Bağlantı ayarlarını kontrol edin"
                Log.e("MainActivity", "❌ API request error", e)
            }

            productData
        }
    }

    // NEW: Image data handling destekli parseProductResponse
    private fun parseProductResponse(responseJson: String, barcode: String): Map<String, String> {
        val productData = mutableMapOf<String, String>()

        try {
            Log.d("MainActivity", "🔍 Parsing response: ${responseJson.take(200)}...")

            val jsonResponse = JSONObject(responseJson)
            productData["barcode"] = barcode
            productData["success"] = jsonResponse.optBoolean("success", false).toString()

            // Backend response yapısını kontrol et
            val product = jsonResponse.optJSONObject("product")

            if (product != null) {
                Log.d("MainActivity", "✅ Using backend product object")

                // TÜM field'ları productData'ya ekle
                product.keys().forEach { key ->
                    val value = product.opt(key)
                    val stringValue = when (value) {
                        is String -> value
                        is Number -> value.toString()
                        is Boolean -> value.toString()
                        else -> value.toString()
                    }
                    productData[key] = stringValue

                    // IMAGE KONTROLÜ
                    if (key.equals("image_base64", ignoreCase = true)) {
                        Log.d("MainActivity", "📸 Found image_base64 in product: ${stringValue.length} chars")
                        Toast.makeText(this@MainActivity, "✅ Backend'den image geldi: ${stringValue.length} chars", Toast.LENGTH_SHORT).show()
                    }
                }

                // Image durumu ekle
                if (productData.containsKey("image_base64") && productData["image_base64"]!!.isNotEmpty()) {
                    productData["image_status"] = "success"
                    productData["image_display_enabled"] = "true"
                }

            } else {
                // Fallback: Root level field'ları al
                Log.d("MainActivity", "⚠️ No product object, using root level fields")

                jsonResponse.keys().forEach { key ->
                    if (key != "success" && key != "timestamp") {
                        val value = jsonResponse.opt(key)
                        productData[key] = when (value) {
                            is String -> value
                            is Number -> value.toString()
                            is Boolean -> value.toString()
                            else -> value.toString()
                        }
                    }
                }
            }

            // Image info varsa onu da ekle
            val imageInfo = jsonResponse.optJSONObject("image_info")
            if (imageInfo != null) {
                val imageStatus = imageInfo.optString("status", "unknown")
                productData["image_status"] = imageStatus
            }

            Log.d("MainActivity", "✅ Parsed fields: ${productData.keys.joinToString(", ")}")
            Log.d("MainActivity", "📸 Image data exists: ${productData.containsKey("image_base64")}")
            Log.d("MainActivity", "📸 Image length: ${productData["image_base64"]?.length ?: 0}")

        } catch (e: Exception) {
            Log.e("MainActivity", "❌ JSON parsing error: ${e.message}")
            productData["error_message"] = "JSON parsing hatası: ${e.message}"
            productData["success"] = "false"
            productData["barcode"] = barcode
        }

        return productData
    }

    private fun loadDataSourceSettings(): JSONObject? {
        return try {
            val settingsFile = File(filesDir, "settings.json")
            if (settingsFile.exists()) {
                val settings = JSONObject(settingsFile.readText())

                val apiUrl = settings.optString("api_url", "")

                if (apiUrl.isNotEmpty()) {
                    Log.d("MainActivity", "✅ DataSource loaded from settings.json: $apiUrl")

                    // API ayarlarını döndür
                    return JSONObject().apply {
                        put("api_url", apiUrl)
                        put("api_key", settings.optString("api_key", ""))
                        put("timeout", settings.optInt("api_timeout", 10000))
                        put("retry_count", settings.optInt("api_retry_count", 2))
                    }
                } else {
                    Log.w("MainActivity", "⚠️ API URL is empty")
                }

            } else {
                Log.w("MainActivity", "⚠️ settings.json not found")
            }

            null
        } catch (e: Exception) {
            Log.e("MainActivity", "❌ Error loading datasource from settings.json", e)
            null
        }
    }

    private fun buildDataSourceRequest(url: String, settings: JSONObject): Request {
        val builder = Request.Builder().url(url)

        val authType = settings.optString("api_auth_type", "none")
        val authValue = settings.optString("api_key", "")

        if (authValue.isNotEmpty()) {
            when (authType) {
                "bearer" -> builder.addHeader("Authorization", "Bearer $authValue")
                "apikey" -> builder.addHeader("X-API-Key", authValue)
                "basic" -> builder.addHeader("Authorization", "Basic $authValue")
                // "none" için header ekleme
            }
        }

        builder.addHeader("User-Agent", "MetisFG-Samsung-A6/1.0")
        return builder.build()
    }

    private fun getScanCooldown(): Long {
        return try {
            val settingsFile = File(filesDir, "settings.json")
            if (settingsFile.exists()) {
                val settings = JSONObject(settingsFile.readText())
                settings.optLong("scan_cooldown", 2000L)
            } else {
                2000L // Samsung A6 için default
            }
        } catch (e: Exception) {
            2000L
        }
    }

    override fun onDestroy() {
        super.onDestroy()
        cameraExecutor.shutdown()
        coroutineScope.cancel()
    }
}