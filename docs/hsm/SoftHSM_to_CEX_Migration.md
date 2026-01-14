# 🔄 SoftHSM'den IBM CEX HSM'e Geçiş Rehberi

Bu doküman, SoftHSM'den IBM CEX (Crypto Express) HSM'e geçişi özetler.

## Farklar ve Benzerlikler
- Her ikisi de PKCS#11 arayüzünü destekler
- IBM CEX: Donanım güvenliği ve performans; SoftHSM: Geliştirme/test içindir

## Konfigürasyon

SoftHSM:
```properties
name = CEX_PKCS11
library = /usr/lib/softhsm/libsofthsm2.so
slot = 0
```

IBM CEX:
```properties
name = CEX_PKCS11
library = /usr/lib/ica/libica.so
slot = 0
```

## Ortam Değişkenleri

Development (SoftHSM):
```bash
export PKCS11_LIBRARY_PATH=/usr/lib/softhsm/libsofthsm2.so
export PKCS11_SLOT=0
export PKCS11_TOKEN_LABEL=CEX_TOKEN
export PKCS11_PIN=1234
```

Production (IBM CEX):
```bash
export PKCS11_LIBRARY_PATH=/usr/lib/ica/libica.so
export PKCS11_SLOT=0
export PKCS11_TOKEN_LABEL=CEX_PRODUCTION_TOKEN
export PKCS11_PIN=<secure_pin>
```

## Key Migration (Özet)
- SoftHSM'den public key export ederek CEX'e import edin
- Key label SoftHSM'de desteklenir, CEX'te ignore edilir
- Cache metadata'sı otomatik güncellenir

## Test
- CEX bağlantısı: `pkcs11-tool --module /usr/lib/ica/libica.so --show-slots`
- API smoke testleri: health, key generation, sign, verify

Daha fazla detay için `docs/configuration/PKCS11_INTEGRATION.md`'ye bakın.
