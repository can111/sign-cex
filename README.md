# 📘 CEX Signature Service

> **IBM CEX HSM ve SoftHSM tabanlı ECDSA imzalama servisi**

Bu proje, IBM CEX HSM (Crypto Express Card) ve SoftHSM üzerinde ECDSA key çifti oluşturmak, private key'i güvenli şekilde saklamak ve imzalama & doğrulama işlemlerini gerçekleştirmek için geliştirilmiştir.

---

## 🏗️ **Mimari**

```
Pkcs11Service (Interface)
├── SoftHSMService (Test/Dev)
└── CEXHSMService (Production)
```

### OpenCryptoki Akış Diyagramı

![OpenCryptoki Flow](docs/opencryptoki_flow.png)

Bu diyagram, Java uygulamasının SunPKCS11 sağlayıcısı üzerinden `libopencryptoki.so` kütüphanesi ile nasıl iletişim kurduğunu, `pkcsslotd` ve `/dev/z90crypt` üzerinden EP11 donanımına erişimin nasıl gerçekleştiğini göstermektedir.

### OpenCryptoki Bileşen Mimarisi

![OpenCryptoki Arch](docs/opencryptoki_arch.png)

Bu mimari görsel, container içerisindeki Java uygulamasının host üzerinde çalışan `libopencryptoki.so`, `pkcsslotd`, `libica.so`, ve `/dev/z90crypt` ile nasıl etkileşime geçtiğini detaylandırır.

### **Environment-based Configuration:**
- **Test Environment**: Otomatik olarak SoftHSM
- **Production Environment**: Otomatik olarak IBM CEX HSM

---

## 📚 Dokümantasyon

Detaylı dokümantasyon için:

- Başlangıç noktası: **[Docs Index](docs/HELP.md)**
- **[API](docs/api/)**, **[Getting Started](docs/getting-started/)**, **[Configuration](docs/configuration/)**, **[HSM](docs/hsm/)**, **[Testing](docs/testing/)**, **[Operations](docs/operations/)**, **[Developer](docs/developer/)**

---

## 🚀 Hızlı Başlangıç

### Gereksinimler

- Java 17+
- Maven 3.6+
- Docker & Docker Compose 2.0+
- SoftHSM2 (Test için), IBM CEX HSM (Production için)

### Test Ortamı

```bash
# SoftHSM profili ile çalıştırma
docker compose -f docker/compose/compose.yaml --profile softhsm up -d

# Kapsamlı test scriptlerini çalıştırma
./scripts/testing/test-comprehensive.sh

# HSM test scriptini çalıştırma
./scripts/testing/test-hsm.sh
```

### CEX Ortamı

```bash
# CEX
ENV_FILE=../env/cex.env docker compose -f docker/compose/compose.yaml --profile cex up -d
```

### Servis Durumu Kontrolü

```bash
docker compose -f docker/compose/compose.yaml ps
```

### Sağlık Kontrolü

```bash
curl -f http://localhost:8080/api/v1/health
```

---

## 🔐 API Endpoints

### 🔍 Health Check

**GET** `/api/v1/health`

Servisin çalışıp çalışmadığını kontrol eder.

```bash
curl -X GET http://localhost:8080/api/v1/health   -H "X-Client-ID: test-client"
```

**Response:**
```json
{
  "service": "CEX Signature Service",
  "version": "1.0.0",
  "status": "UP",
  "timestamp": "2025-07-18T19:36:03.018574509"
}
```

### 📋 List Keys

**GET** `/api/v1/keys`

HSM'deki tüm key'leri listeler (cache-based).

```bash
curl -X GET http://localhost:8080/api/v1/keys   -H "X-Client-ID: test-client"
```

**Response:**
```json
[
  {
    "keyLabel": "KEY-aed9e615", // SoftHSM için
    "publicKey": "MFkwEwYHKoZIzj0CAQYIKoZIzj0DAQcDQgAE...",
    "curve": "secp256r1"
  }
]
```

### 🔑 Key Generation

**POST** `/api/v1/keys/generate`

Yeni ECDSA key çifti oluşturur.

```bash
curl -X POST http://localhost:8080/api/v1/keys/generate   -H "Content-Type: application/json"   -H "X-Client-ID: test-client"   -d '{
    "curve": "secp256r1",
    "keyLabel": "test-key-1"  // SoftHSM için opsiyonel, CEX için ignore edilir
  }'
```

**Response:**
```json
{
  "keyLabel": "test-key-1", // SoftHSM için döner, CEX için null
  "publicKey": "MFkwEwYHKoZIzj0CAQYIKoZIzj0DAQcDQgAE...",
  "curve": "secp256r1"
}
```

### ✍️ Sign String

**POST** `/api/v1/sign/string`

String imzalama.

```bash
curl -X POST http://localhost:8080/api/v1/sign/string   -H "Content-Type: application/json"   -H "X-Client-ID: test-client"   -d '{
    "payload": "Hello World",
    "publicKey": "MFkwEwYHKoZIzj0CAQYIKoZIzj0DAQcDQgAE..."  // Primary identifier
  }'
```

**Response:**
```json
{
  "signature": "MEUCIQD...",
  "publicKey": "MFkwEwYHKoZIzj0CAQYIKoZIzj0DAQcDQgAE...",
  "algorithm": "SHA256withECDSA"
}
```

### ✍️ Sign Payload

**POST** `/api/v1/sign/payload`

JSON payload imzalama.

```bash
curl -X POST http://localhost:8080/api/v1/sign/payload   -H "Content-Type: application/json"   -H "X-Client-ID: test-client"   -d '{
    "payload": {"message": "Hello World"},
    "publicKey": "MFkwEwYHKoZIzj0CAQYIKoZIzj0DAQcDQgAE..."  // Primary identifier
  }'
```

**Response:**
```json
{
  "signature": "MEUCIQD...",
  "publicKey": "MFkwEwYHKoZIzj0CAQYIKoZIzj0DAQcDQgAE...",
  "algorithm": "SHA256withECDSA"
}
```

---

## 📊 Monitoring

### Test Ortamı
- **API Health**: http://localhost:8080/api/v1/health

### Production Ortamı
- **API Health**: http://localhost:8080/api/v1/health

---

## 🔒 Güvenlik

### Test Ortamı (SoftHSM)
- SoftHSM kullanılır
- Debug modu aktif
- Test şifreleri kullanılır
- SSL/TLS devre dışı
- **Key Label**: Desteklenir (human-readable)

### Production Ortamı (CEX HSM)
- IBM CEX HSM kullanılır
- Production şifreleri gerekli
- SSL/TLS aktif
- Audit logging aktif
- Rate limiting aktif
- **Key Label**: Desteklenmez (sadece ID-based erişim)
- **Key Access**: publicKey → fingerprint → HSM ID lookup

---
