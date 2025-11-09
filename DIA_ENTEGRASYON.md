# DİA Web Servis Entegrasyonu

## 📋 Genel Bakış

Android FG uygulaması, DİA ERP sistemine web servis API entegrasyonu ile bağlanmaktadır.

### Entegrasyon Tarihi
2025-10-27

### API Bilgileri
- **Base URL:** `https://entropi.ws.dia.com.tr/api/v3/`
- **Username:** `wsuser`
- **Password:** `bahaT4121`
- **API Key:** `3eb5f0bc-c785-4951-a48f-11dfa4fc836f`
- **Firma Kodu:** `001`
- **Dönem Kodu:** `2024`

---

## 🏗️ Mimari

```
┌─────────────────┐
│ Android App     │
│  (FG)           │
└────────┬────────┘
         │
         ├─► DiaTestActivity (UI)
         │
         ├─► DiaTestHelper (Test araçları)
         │
         ├─► DiaApiService (API İşlemleri)
         │       │
         │       ├─► login()
         │       ├─► logout()
         │       ├─► getProductByBarcode()
         │       └─► listProducts()
         │
         ├─► ReliableNetworkManager (HTTP)
         │       │
         │       ├─► HttpURLConnection
         │       ├─► Raw Socket
         │       └─► OkHttp
         │
         └─► ConfigManager (Ayarlar)
                 └─► settings.json

                         ↓

         ┌───────────────────────┐
         │  DİA ERP Server       │
         │  entropi.ws.dia.com.tr│
         └───────────────────────┘
```

---

## 📦 Oluşturulan Dosyalar

### 1. **DiaModels.kt** (`app/src/main/java/com/metis/fg/dia/`)
Tüm veri modellerini içerir:

| Model | Açıklama |
|-------|----------|
| `DiaLoginRequest` | Login isteği |
| `DiaLoginResponse` | Login yanıtı |
| `DiaLogoutRequest` | Logout isteği |
| `DiaListRequest` | Listeleme isteği |
| `DiaFilter` | Filtreleme |
| `DiaSort` | Sıralama |
| `DiaStokKart` | Stok kartı (ürün) |
| `DiaFiyatKart` | Fiyat kartı |
| `DiaSessionInfo` | Session bilgisi |
| `DiaApiResponse<T>` | Genel API yanıt wrapper'ı |

### 2. **DiaApiService.kt** (`app/src/main/java/com/metis/fg/dia/`)
API servis katmanı:

```kotlin
class DiaApiService(context: Context) {

    // Login/Logout
    suspend fun login(baseUrl, apiKey, username, password): DiaApiResponse<DiaLoginResponse>
    suspend fun logout(baseUrl): DiaApiResponse<Boolean>

    // Ürün İşlemleri
    suspend fun getProductByBarcode(baseUrl, barcode, firmaKodu, donemKodu): DiaApiResponse<DiaStokKart?>
    suspend fun listProducts(baseUrl, firmaKodu, donemKodu, filters, sorts, limit, offset): DiaApiResponse<DiaListResponse<DiaStokKart>>

    // Session Yönetimi
    fun getSessionInfo(): DiaSessionInfo?
    fun hasActiveSession(): Boolean
}
```

**Özellikler:**
- Otomatik session yönetimi (1 saat timeout)
- Session süresi dolmadan uyarı
- JSON POST request desteği
- Progress callback'ler
- Hata yönetimi

### 3. **DiaTestHelper.kt** (`app/src/main/java/com/metis/fg/dia/`)
Test yardımcı sınıfı:

```kotlin
class DiaTestHelper(context: Context) {

    // Test Bilgileri
    companion object {
        const val TEST_BASE_URL = "https://entropi.ws.dia.com.tr/api/v3/"
        const val TEST_USERNAME = "wsuser"
        const val TEST_PASSWORD = "bahaT4121"
        const val TEST_API_KEY = "3eb5f0bc-c785-4951-a48f-11dfa4fc836f"
        const val TEST_FIRMA_KODU = "001"
        const val TEST_DONEM_KODU = "2024"
    }

    // Test Metodları
    suspend fun testLogin(): DiaApiResponse<DiaLoginResponse>
    suspend fun testBarcodeSearch(barcode): DiaApiResponse<DiaStokKart?>
    suspend fun testListProducts(limit): DiaApiResponse<DiaListResponse<DiaStokKart>>
    suspend fun testLogout(): DiaApiResponse<Boolean>
    suspend fun runFullIntegrationTest(): TestReport

    fun saveTestSettings(): Boolean
    fun checkSessionStatus(): String
    fun printSettings(): String
}
```

### 4. **DiaTestActivity.kt** (`app/src/main/java/com/metis/fg/`)
Test UI ekranı:

**Özellikler:**
- Ayarları kaydetme
- Manuel login/logout
- Barkod arama testi
- Ürün listeleme testi
- **Full Integration Test** (Tüm testleri otomatik çalıştırır)
- Real-time log görüntüleme
- Session durumu gösterimi

### 5. **ConfigManager.kt** (Güncellendi)
DİA ayarları eklendi:

```kotlin
// DİA Ayarları
dia_enabled: Boolean
dia_base_url: String
dia_api_key: String
dia_username: String
dia_password: String
dia_firma_kodu: String
dia_donem_kodu: String
dia_session_id: String
dia_session_expiry: Long
dia_auto_sync: Boolean
dia_sync_interval: Int

// Helper Metodlar
fun getDiaSettings(): Map<String, Any>
fun updateDiaSettings(...)
fun saveDiaSession(sessionId, expiryTime)
fun clearDiaSession()
fun isDiaEnabled(): Boolean
```

---

## 🚀 Kullanım

### 1. Test Ekranını Açma

```kotlin
// Herhangi bir activity'den
val intent = Intent(this, DiaTestActivity::class.java)
startActivity(intent)
```

### 2. Programatik Kullanım

```kotlin
// 1. Servis oluştur
val diaService = DiaApiService(context)

// 2. Login
val loginResult = diaService.login(
    baseUrl = "https://entropi.ws.dia.com.tr/api/v3/",
    apiKey = "3eb5f0bc-c785-4951-a48f-11dfa4fc836f",
    username = "wsuser",
    password = "bahaT4121"
)

if (loginResult.success) {
    // 3. Barkod ile ürün ara
    val product = diaService.getProductByBarcode(
        baseUrl = baseUrl,
        barcode = "8690123456789",
        firmaKodu = "001",
        donemKodu = "2024"
    )

    if (product.success && product.data != null) {
        println("Ürün: ${product.data.stokAdi}")
        println("Fiyat: ${product.data.fiyat} TL")
    }

    // 4. Ürün listele
    val products = diaService.listProducts(
        baseUrl = baseUrl,
        firmaKodu = "001",
        donemKodu = "2024",
        filters = listOf(
            DiaFilter("stokgrubu", "=", "ELEKTRONİK")
        ),
        limit = 50
    )

    // 5. Logout
    diaService.logout(baseUrl)
}
```

### 3. Test Helper ile Otomatik Test

```kotlin
val testHelper = DiaTestHelper(context)

lifecycleScope.launch {
    // Tüm entegrasyonu test et
    val report = testHelper.runFullIntegrationTest { message ->
        println(message)
    }

    if (report.isAllSuccess) {
        println("✅ Tüm testler başarılı!")
    }
}
```

---

## 🧪 Test Senaryoları

### Full Integration Test Akışı

1. **Login Test**
   - API key ile giriş
   - Session ID alma
   - Session kaydetme

2. **Ürün Listeleme Test**
   - İlk 5 ürünü listele
   - Veri formatını kontrol et

3. **Barkod Arama Test**
   - İlk ürünün barkodu ile arama
   - Ürün bilgilerini kontrol et

4. **Logout Test**
   - Session kapatma
   - Session temizleme

### Test Sonuç Örneği

```
═══════════════════════════════════════
🚀 DİA Full Integration Test Başlatıldı
═══════════════════════════════════════

📍 Test 1: Login
🔐 DİA'ya bağlanılıyor...
   URL: https://entropi.ws.dia.com.tr/api/v3/
   User: wsuser
   API Key: 3eb5f0bc-c785-4951-a...
✅ Login başarılı! Session: b2d4820c...

📍 Test 2: Ürün Listeleme
📋 Ürün listeleme testi (limit: 5)
✅ 5 ürün listelendi

📍 Test 3: Barkod Arama
🔍 Barkod arama testi: 8690123456789
✅ Barkod ile ürün bulundu: Ürün Adı

📍 Test 4: Logout
✅ Logout başarılı

═══════════════════════════════════════
📊 Test Raporu:
═══════════════════════════════════════
✅ Login başarılı
✅ 5 ürün listelendi
✅ Barkod ile ürün bulundu: Ürün Adı
✅ Logout başarılı

Sonuç: ✅ TÜM TESTLER BAŞARILI
═══════════════════════════════════════
```

---

## 📱 AndroidManifest.xml

Activity tanımı eklendi:

```xml
<!-- === DIA TEST ACTIVITY === -->
<activity
    android:name=".DiaTestActivity"
    android:exported="false"
    android:screenOrientation="portrait"
    android:configChanges="orientation|screenSize|keyboardHidden"
    android:parentActivityName=".SettingsActivity"
    android:theme="@style/Theme.FG"
    android:label="DIA Web Servis Test" />
```

---

## 🔒 Güvenlik

### Credential Yönetimi

⚠️ **ÖNEMLİ:** Test credentials (`DiaTestHelper.kt`) sadece development ortamı içindir.

**Production için:**
1. Test credentials'ları kaldırın
2. API key'i güvenli şekilde saklayın:
   ```kotlin
   // Encrypted SharedPreferences kullanın
   val encryptedPrefs = EncryptedSharedPreferences.create(...)
   encryptedPrefs.edit().putString("dia_api_key", apiKey).apply()
   ```
3. ProGuard/R8 obfuscation kullanın
4. Certificate pinning ekleyin

### Network Security

`network_security_config.xml` güncelleme:

```xml
<domain-config cleartextTrafficPermitted="false">
    <domain includeSubdomains="true">entropi.ws.dia.com.tr</domain>
    <trust-anchors>
        <certificates src="system" />
    </trust-anchors>
</domain-config>
```

---

## 🐛 Hata Yönetimi

### Yaygın Hatalar

| Hata | Çözüm |
|------|-------|
| `Session error: No session` | Önce `login()` çağırın |
| `HTTP 401 Unauthorized` | API key veya credentials kontrol edin |
| `Session expired` | Session 1 saat geçerli, yeniden login yapın |
| `Network bağlantısı yok` | İnternet bağlantısını kontrol edin |
| `HTTP 404` | Base URL kontrol edin |

### Debug Logging

```kotlin
// DiaApiService.kt içinde
companion object {
    private const val TAG = "DiaApiService"
}

Log.d(TAG, "Login request: $requestBody")
Log.i(TAG, "Login successful. Session: $sessionId")
Log.e(TAG, "Login error", exception)
```

Logcat filtresi:
```bash
adb logcat | grep "DiaApiService\|DiaTestHelper"
```

---

## 📊 API Referansı

### DİA Web Servis Endpoint'leri

| Endpoint | Method | Açıklama |
|----------|--------|----------|
| `/api/v3/` | POST | Login (session al) |
| `/api/v3/` | POST | Logout (session kapat) |
| `/api/v3/` | POST | scfstokkart_listele (ürün listele) |
| `/api/v3/` | POST | scfstokkart_read (ürün oku) |

### Request Format

**Login:**
```json
{
  "login": {
    "username": "wsuser",
    "password": "bahaT4121",
    "disconnect_same_user": "True",
    "params": {
      "apikey": "3eb5f0bc-c785-4951-a48f-11dfa4fc836f"
    }
  }
}
```

**Listele:**
```json
{
  "scfstokkart_listele": {
    "session_id": "xxx",
    "firma_kodu": "001",
    "donem_kodu": "2024",
    "filters": [
      {"field": "barkod", "operator": "=", "value": "8690123456789"}
    ],
    "limit": 10,
    "offset": 0
  }
}
```

### Response Format

**Success:**
```json
{
  "code": "200",
  "msg": "b2d4820cc43f4d98a8c6698686b6d386"
}
```

**Product List:**
```json
{
  "records": [
    {
      "id": "123",
      "stokkodu": "ÜRN001",
      "stokadi": "Örnek Ürün",
      "barkod": "8690123456789",
      "fiyat": 99.90,
      "birim": "ADET"
    }
  ],
  "total_count": 1
}
```

---

## 📝 TODO / Gelecek Geliştirmeler

- [ ] Offline cache desteği
- [ ] Otomatik senkronizasyon (Background Service)
- [ ] Batch işlemler (Toplu ürün ekleme/güncelleme)
- [ ] Fiyat güncelleme servisi
- [ ] Stok güncelleme servisi
- [ ] Sipariş oluşturma
- [ ] Raporlama servisleri
- [ ] Push notification (Fiyat değişiklikleri)
- [ ] Retry policy ve exponential backoff
- [ ] Certificate pinning

---

## 📚 Dokümantasyon Linkleri

- **DİA Web Servis API:** https://doc.dia.com.tr/doku.php?id=gelistirici:wsapi:anasayfa
- **DİA Model Dökümanı:** https://doc.dia.com.tr/doku.php?id=gelistirici:models:anasayfa
- **DİA Bilgi Bankası:** https://www.diaakademi.com/dia-bilgi-bankasi

---

## 🔧 Build & Run

### Gradle Dependencies

Tüm gerekli dependencies zaten mevcut:
```gradle
implementation 'com.squareup.okhttp3:okhttp:4.9.3'
implementation 'org.jetbrains.kotlinx:kotlinx-coroutines-android:1.6.4'
implementation 'androidx.security:security-crypto:1.0.0'
```

### Build Komutu

```bash
cd /mnt/c/Users/Ahmet\ Bahar/AndroidStudioProjects/FG
./gradlew assembleDebug
```

### Test Activity'yi Başlatma

1. Android Studio'da projeyi aç
2. `DiaTestActivity.kt` dosyasını bul
3. Run -> Run 'app'
4. Ayarlar menüsünden veya:
   ```kotlin
   startActivity(Intent(this, DiaTestActivity::class.java))
   ```

---

## ✅ Tamamlanan Özellikler

- [x] DİA API data modelleri
- [x] API servis katmanı (login, logout, getProduct, listProducts)
- [x] Session yönetimi (1 saat timeout)
- [x] ConfigManager entegrasyonu
- [x] Test helper sınıfı
- [x] Test UI (DiaTestActivity)
- [x] Full integration test
- [x] AndroidManifest.xml güncelleme
- [x] Real-time logging
- [x] Progress callbacks
- [x] Hata yönetimi

---

## 📧 Destek

Sorunlar için:
- **DİA Teknik Destek:** arge@dia.com.tr
- **Proje Yöneticisi:** [İletişim bilgisi]

---

**Son Güncelleme:** 2025-10-27
**Versiyon:** 1.0.0
**Durum:** ✅ Entegrasyon Tamamlandı - Test Edilmeye Hazır
