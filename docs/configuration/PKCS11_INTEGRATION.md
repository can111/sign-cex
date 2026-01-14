# PKCS#11 Integration

Bu dokümantasyon, CEX Signature Service'in PKCS#11 entegrasyonunu açıklar.

## Genel Bakış

Uygulama gerçek PKCS#11 provider'ları kullanarak HSM ile iletişim kurar:

- Test/Dev ortamında: SoftHSM PKCS#11 provider'ı
- Production ortamında: IBM CEX HSM (opencryptoki) PKCS#11 provider'ı

## Yapı Taşları

- `AbstractPkcs11Service`: SunPKCS11 konfigürasyonunu dinamik üretir ve provider'ı yükler
- `SoftHSMService`: Test/Dev için SoftHSM entegrasyonu
- `CEXHSMService`: Production için opencryptoki/EP11 entegrasyonu
- `Pkcs11ProviderManager`: Provider yükleme ve yeniden kullanım yönetimi

## Konfigürasyon

### Test/Dev Ortamı (SoftHSM)
```properties
# SoftHSM
pkcs11.library.path=/usr/lib/softhsm/libsofthsm2.so
pkcs11.slot=0
pkcs11.token.label=CEX_TOKEN
pkcs11.pin=1234
```

### Production Ortamı (CEX/opencryptoki)
```properties
# IBM CEX HSM (opencryptoki)
pkcs11.library.path=/usr/lib64/pkcs11/libopencryptoki.so
pkcs11.slot=0
pkcs11.token.label=CEX_PRODUCTION_TOKEN
pkcs11.pin=${CEX_HSM_PIN}
```

## Kullanım

### Anahtar Üretimi
```bash
curl -X POST http://localhost:8080/api/v1/keys/generate \
  -H "Content-Type: application/json" \
  -d '{"curve": "secp256r1"}'
```

### İmzalama
```bash
curl -X POST http://localhost:8080/api/v1/sign/string \
  -H "Content-Type: application/json" \
  -d '{"publicKey": "MFkwEwYHKoZIzj0CAQYIKoZIzj0DAQcDQgAE...", "payload": "test"}'
```

## Fallback ve Sağlamlık
- SoftHSM: kütüphane bulunamazsa otomatik tespit denenir
- CEX: provider yüklenemezse uygulama başlatılmaz (fail-fast)
- Boş PIN durumları güvenli şekilde handle edilir

## Loglama
- Provider yükleme ve konfigürasyon özetleri
- Kullanılan provider adı ve slot bilgileri
- Üretilen attribute şablonları (CKA_SIGN/CKA_VERIFY/CKA_TOKEN)

## Test
```bash
./mvnw test -Dspring.profiles.active=test
```

## Güvenlik Notları
- Production PIN değerlerini environment variable olarak geçin
- Private key'ler HSM dışına çıkarılmamalıdır
- HSM erişim loglarını izleyin ve düzenli denetim yapın
