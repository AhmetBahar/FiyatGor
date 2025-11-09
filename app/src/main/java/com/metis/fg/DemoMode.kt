// DemoMode.kt - Yeni dosya oluştur
package com.metis.fg

enum class DemoMode(val value: Int, val title: String, val description: String) {
    OFF(0, "Demo Kapalı", "Normal API kullanımı"),
    CHOCOLATE(1, "Demo 1 - Çikolata", "Çikolata ürünü gösterimi (5sn otomatik)"),
    SHOES(2, "Demo 2 - Ayakkabı", "Ayakkabı + mağaza stokları (manuel)"),
    WHOLESALE(3, "Demo 3 - Toptancı", "Toptancı fiyat bilgileri (8sn otomatik)")
}