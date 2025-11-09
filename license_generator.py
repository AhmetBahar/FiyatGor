#!/usr/bin/env python3
"""
FiyatGör - Lisans Aktivasyon Kodu Üretici
Cihaz anahtarından MFG-XXXX-XXXX-XXXX formatında aktivasyon kodu üretir
"""

import hashlib
import sys


def generate_activation_code(device_key):
    """
    Cihaz anahtarından deterministik aktivasyon kodu üret
    Format: MFG-XXXX-XXXX-XXXX

    Args:
        device_key (str): 16 karakterlik cihaz anahtarı

    Returns:
        str: Aktivasyon kodu (MFG-XXXX-XXXX-XXXX formatında)
    """

    # Cihaz anahtarını normalize et
    device_key = device_key.strip().upper()

    # Gizli anahtar (salt) - production'da değiştirin
    SECRET_SALT = "METIS-FG-2025-SECRET-KEY"

    # Device key + salt ile hash oluştur
    combined = f"{device_key}:{SECRET_SALT}"
    hash_bytes = hashlib.sha256(combined.encode()).digest()

    # Hash'ten karakterler üret
    hex_hash = hashlib.sha256(combined.encode()).hexdigest().upper()

    # 12 karakter al (4+4+4)
    part1 = hex_hash[0:4]   # İlk 4 karakter
    part2 = hex_hash[8:12]  # Orta 4 karakter
    part3 = hex_hash[16:20] # Son 4 karakter

    # MFG formatında birleştir
    activation_code = f"MFG-{part1}-{part2}-{part3}"

    return activation_code


def validate_device_key(device_key):
    """Cihaz anahtarı formatını kontrol et"""
    device_key = device_key.strip().upper()

    if len(device_key) != 16:
        return False, f"Hata: Cihaz anahtarı 16 karakter olmalı (şu an: {len(device_key)})"

    if not all(c in "0123456789ABCDEF" for c in device_key):
        return False, "Hata: Cihaz anahtarı sadece hex karakterler içermeli (0-9, A-F)"

    return True, "OK"


def main():
    print("=" * 60)
    print("FİYATGÖR - LİSANS AKTİVASYON KODU ÜRETİCİ")
    print("=" * 60)
    print()

    if len(sys.argv) > 1:
        # Komut satırından device key verilmiş
        device_key = sys.argv[1]
    else:
        # Kullanıcıdan device key iste
        device_key = input("Cihaz Anahtarı (16 karakter): ").strip()

    # Device key kontrolü
    is_valid, message = validate_device_key(device_key)
    if not is_valid:
        print(f"\n❌ {message}")
        print("\nÖrnek cihaz anahtarı: A1B2C3D4E5F6A7B8")
        sys.exit(1)

    # Aktivasyon kodu üret
    activation_code = generate_activation_code(device_key)

    print()
    print("✅ AKTİVASYON KODU ÜRETİLDİ")
    print("-" * 60)
    print(f"Cihaz Anahtarı  : {device_key}")
    print(f"Aktivasyon Kodu : {activation_code}")
    print("-" * 60)
    print()
    print("📱 Bu kodu uygulamada 'Manuel Aktivasyon' kısmına girin.")
    print()


if __name__ == "__main__":
    main()
