# FiyatGör - Barkod Okuyucu Uygulaması

METIS FiyatGör tablet uygulaması - Barkod okuma ve ürün görüntüleme sistemi

## Özellikler

### 📱 Barkod Okuma
- **Tablet Kamerası** ile barkod okuma (ML Kit)
- **Hardware Barkod Okuyucu** desteği (Klavye emülasyonu)
- Ayarlardan tarayıcı tipi seçilebilir

### 🎨 Görsel Tasarım Editörü
- Drag & drop tasarım editörü
- Ürün bilgileri için özelleştirilebilir layout
- Görsel gösterimi (Base64 desteği)
- Demo modlar (Çikolata, Ayakkabı, Telefon)

### 🔐 Lisans Sistemi
- Cihaz anahtarı bazlı aktivasyon
- Online/Offline lisans doğrulama
- MFG-XXXX-XXXX-XXXX format aktivasyon kodları

### ⚙️ Yönetim Paneli
- Veri kaynağı ayarları
- Görsel ayarları (Base64, Dosya yolu, BLOB)
- Display süresi ayarları
- Tasarım düzenleyici erişimi

## Teknolojiler

- **Kotlin** - Ana programlama dili
- **CameraX** - Kamera işlemleri
- **ML Kit** - Barkod tarama
- **OkHttp** - Network işlemleri
- **JSON** - Veri formatı

## Kurulum

1. Android Studio'da projeyi açın
2. Gradle sync yapın
3. APK'yı derleyin ve tablet'e yükleyin

## Lisans Üretici

```bash
cd /home/ahmet/fg-project
python3 license_generator.py <DEVICE_KEY>
```

## Yapılandırma

Uygulama ayarları internal storage'da saklanır:
- `/data/data/com.metis.fg/files/app_settings.json` - Genel ayarlar
- `/data/data/com.metis.fg/files/settings.json` - Tasarım ayarları
- `/data/data/com.metis.fg/files/license.json` - Lisans bilgisi

## Geliştirici

Ahmet Bahar - ahmetb@minor.com.tr

## Versiyon

v2.0 - Ocak 2025
