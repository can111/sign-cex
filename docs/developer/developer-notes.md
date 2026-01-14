# 🚀 CEX Signature Service - Developer Notes

> **Orta seviye Java developer'ı için proje rehberi ve geliştirme notları**

Bu doküman, CEX Signature Service projesini eline alan orta seviye bir Java developer'ının projeyi anlayıp geliştirme yapabilmesi için hazırlanmıştır.

## 📋 İçindekiler

1. [Proje Genel Bakış](#proje-genel-bakış)
2. [Teknoloji Stack'i](#teknoloji-stacki)
3. [Proje Yapısı](#proje-yapısı)
4. [Temel Kavramlar](#temel-kavramlar)
5. [Kod Akışı](#kod-akışı)
6. [HSM Entegrasyonu](#hsm-entegrasyonu)
7. [API Katmanı](#api-katmanı)
8. [Veritabanı Katmanı](#veritabanı-katmanı)
9. [Güvenlik Katmanı](#güvenlik-katmanı)
10. [Test Stratejisi](#test-stratejisi)
11. [Geliştirme Süreci](#geliştirme-süreci)
12. [Troubleshooting](#troubleshooting)
13. [Kaynaklar](#kaynaklar)

---

## 🎯 Proje Genel Bakış

### **Ne Yapıyor Bu Proje?**

CEX Signature Service, kripto para borsaları için güvenli dijital imzalama servisi sağlar. Temel işlevleri:

- **Key Generation**: ECDSA (Elliptic Curve Digital Signature Algorithm) key çiftleri oluşturur
- **Digital Signing**: Verilen veriyi private key ile imzalar
- **Signature Verification**: İmzanın geçerliliğini kontrol eder
- **HSM Integration**: Hardware Security Module ile güvenli key saklama

### **Neden Önemli?**

Kripto para borsalarında:
- İşlemlerin güvenliği kritik
- Private key'ler asla dışarı çıkmamalı
- HSM (Hardware Security Module) kullanımı zorunlu
- Yüksek performans gerekiyor

---

## 🛠️ Teknoloji Stack'i

### **Backend Framework**
```java
// Spring Boot 3.x - Modern Java framework
@SpringBootApplication
public class CexSignatureServiceApplication {
    public static void main(String[] args) {
        SpringApplication.run(CexSignatureServiceApplication.class, args);
    }
}
```

**Neden Spring Boot?**
- Hızlı geliştirme (Rapid Development)
- Auto-configuration
- Embedded server (Tomcat)
- Production-ready features

### **Java Security**
```java
// Java Cryptography Architecture (JCA)
import java.security.*;
import java.security.spec.ECGenParameterSpec;

// PKCS#11 Provider (SunPKCS11)
```

**Neden PKCS#11?**
- HSM ile standart interface
- Cross-platform compatibility
- Hardware acceleration

### **Veritabanı**
```java
// Spring Data JPA + SQLite
@Repository
public interface KeyPairRepository extends JpaRepository<KeyPairEntity, Long> {
    Optional<KeyPairEntity> findByKeyLabel(String keyLabel);
}
```

**Neden SQLite?**
- Embedded, kolay kurulum (ayrı DB container gerektirmez)
- Yeterli performans ve ACID garantisi
- Bakım maliyeti düşük

---

## 📁 Proje Yapısı

```
src/main/java/com.xbank/cex/signatureservice/
├── CexSignatureServiceApplication.java     # Ana uygulama sınıfı
├── config/                                # Konfigürasyon sınıfları
│   └── JpaConfig.java                     # JPA/SQLite ayarları
├── controller/                            # REST API controller'ları
│   └── SignatureController.java           # Ana API endpoint'leri
├── entity/                                # JPA entity'leri
│   ├── KeyPairEntity.java                 # Key pair veritabanı modeli
│   └── KeyIndexEntity.java                # HSM indeks bilgisi (slot/label/id)
├── exception/                             # Exception handling
│   └── GlobalExceptionHandler.java        # Global exception handler
├── model/                                 # DTO sınıfları
│   ├── KeyGenerationRequest.java          # Key generation request
│   ├── KeyGenerationResponse.java         # Key generation response
│   ├── SignatureRequest.java              # Signature request
│   ├── SignatureResponse.java             # Signature response
│   ├── VerificationRequest.java           # Verification request
│   └── VerificationResponse.java          # Verification response
├── repository/                            # Data access layer
│   └── KeyPairRepository.java             # Key pair repository
└── service/                               # Business logic layer
    ├── AbstractPkcs11Service.java         # PKCS#11 ortak implementasyon
    ├── CEXHSMService.java                 # IBM CEX HSM servisi (prod profil)
    ├── SoftHSMService.java                # SoftHSM servisi (test/dev)
    ├── Pkcs11ProviderManager.java         # PKCS#11 provider yönetimi
    ├── SignatureService.java              # Ana signature service
    ├── RateLimitingService.java           # Rate limiting
    ├── AuditLoggingService.java           # Audit logging
    └── ReconcileService.java              # HSM-DB uyum kontrolü (opsiyonel)
```

---

## 🔑 Temel Kavramlar

### **1. HSM (Hardware Security Module)**

**Ne?** Private key'leri güvenli şekilde saklayan fiziksel cihaz.

**Neden?** Private key'ler asla dışarı çıkmamalı, sadece HSM içinde kullanılmalı.

```java
// HSM'de key saklama örneği
public class SoftHSMService implements Pkcs11Service {
    private KeyPair generateKeyPairInHSM() {
        KeyPairGenerator keyGen = KeyPairGenerator.getInstance("EC", pkcs11Provider);
        return keyGen.generateKeyPair();
    }
}
```

### **2. PKCS#11 Standard**

**Ne?** HSM ile iletişim için standart interface.

**Neden?** Farklı HSM vendor'ları ile uyumluluk.

### **3. ECDSA (Elliptic Curve Digital Signature Algorithm)**

Kısa anahtarlar, hızlı işlem.

---

## 🔄 Kod Akışı

### **1. Uygulama Başlatma**
```java
@SpringBootApplication
public class CexSignatureServiceApplication {
    public static void main(String[] args) {
        SpringApplication.run(CexSignatureServiceApplication.class, args);
    }
}
```

### **2. Key Generation Flow** (özet)
- Controller → `SignatureService` → `Pkcs11Service` (SoftHSM/CEX) → KeyPair oluştur → Public key DB'ye yaz → Response

### **3. Signature Flow** (özet)
- Controller → `SignatureService` → HSM'den private key → İmzala → Response

---

## 🔐 HSM Entegrasyonu

### **Pkcs11Service Arayüzü (özet)**
- `generateKeyPair(curve, keyLabel)`
- `getPrivateKey(keyLabel, curve)`
- `getPublicKey(keyLabel)`
- `sign(keyLabel, curve, payload)`
- `isAvailable()` / `getProviderName()`

### **AbstractPkcs11Service Notları**
- SunPKCS11 konfigürasyonu dinamik oluşturulur
- SoftHSM/CEX için güvenli varsayılan attribute'lar
- Boş PIN durumları handle edilir

---

## 🌐 API Katmanı

- `POST /api/v1/keys/generate`
- `POST /api/v1/sign/string`
- `POST /api/v1/sign/payload`
- `POST /api/v1/verify`

Request/Response DTO'ları için `docs/api/API_Documentation.md` dosyasına bakın.

---

## 🗄️ Veritabanı Katmanı

- SQLite kullanılır; harici DB container'ı yoktur
- `KeyPairEntity` ve `KeyIndexEntity` ile metadata tutulur

---

## 🔒 Güvenlik Katmanı

- Rate limiting, audit logging ve input validation servisleri mevcuttur

---

## 🧪 Test Stratejisi

- Unit ve integration testleri
- SoftHSM testleri (Docker ile)

---

## 🔧 Geliştirme Süreci

- Feature branch, test, code review, CI adımlarını izleyin

---

## 🚨 Troubleshooting

- PKCS#11 kütüphane yolu ve SunPKCS11 konfigürasyonunu doğrulayın
- SoftHSM slot ve PIN konfigürasyonlarını kontrol edin
- Uygulama loglarını inceleyin

---

## 📚 Kaynaklar

### **Java Security**
- [Java Cryptography Architecture (JCA)](https://docs.oracle.com/en/java/javase/17/security/java-cryptography-architecture-jca-reference-guide.html)
- [PKCS#11 Reference Guide](https://docs.oracle.com/en/java/javase/17/security/pkcs11-reference-guide1.html)

### **Spring Boot**
- [Spring Boot Reference Documentation](https://docs.spring.io/spring-boot/docs/current/reference/html/)
- [Spring Security Reference](https://docs.spring.io/spring-security/site/docs/current/reference/html5/)

### **HSM & PKCS#11**
- [PKCS#11 Standard](https://docs.oasis-open.org/pkcs11/pkcs11-base/v2.40/os/pkcs11-base-v2.40-os.html)
- [SoftHSM2 Documentation](https://github.com/opendnssec/SoftHSM2)

### **Cryptography**
- [ECDSA Wikipedia](https://en.wikipedia.org/wiki/Elliptic_Curve_Digital_Signature_Algorithm)
- [Base64 Encoding](https://en.wikipedia.org/wiki/Base64)

### **Testing**
- [JUnit 5 User Guide](https://junit.org/junit5/docs/current/user-guide/)
- [Mockito Documentation](https://javadoc.io/doc/org.mockito/mockito-core/latest/org/mockito/Mockito.html)

---

## 🎯 Sonraki Adımlar

### **Öğrenme Sırası**
1. **Spring Boot Basics** - Temel Spring Boot kavramları
2. **Java Security** - JCA ve PKCS#11
3. **HSM Concepts** - Hardware Security Module kavramları
4. **Cryptography** - ECDSA ve dijital imzalama
5. **Testing** - Unit ve integration testing
6. **Performance** - Monitoring ve optimization

### **Pratik Öneriler**
- SoftHSM ile local development yapın
- Her feature için test yazın
- Logging'i doğru kullanın
- Security best practice'leri takip edin
- Code review sürecine katılın

### **Geliştirme İpuçları**
- IDE'de debug mode kullanın
- Docker container'larını inceleyin
- API documentation'ı güncel tutun
- Error handling'i düşünün
- Performance'ı monitor edin



```sql

PRAGMA table_info(key_index);" 
"SELECT * FROM key_pairs;" 
"SELECT * FROM key_index;

key_index  key_pairs
cid  name        type          notnull  dflt_value  pk
---  ----------  ------------  -------  ----------  --
0    curve       varchar(255)  1                    0 
1    key_label   varchar(255)  1                    1 
2    public_key  TEXT          1                    0 
cid  name         type          notnull  dflt_value         pk
---  -----------  ------------  -------  -----------------  --
0    slot_index   INTEGER       0                           0 
1    created_at   TIMESTAMP     0        CURRENT_TIMESTAMP  0 
2    alias        varchar(255)  1                           1 
3    cka_id_hex   varchar(255)  0                           0 
4    curve        varchar(255)  0                           0 
5    pubkey_fpr   varchar(255)  0                           0 
6    token_label  varchar(255)  0                           0 


- __slot_index__ → HSM içerisindeki hangi slot (token yuvası) kullanıldığını gösterir.

- __created_at__ → Anahtarın SQLite’a kaydedildiği zamanı (timestamp) gösterir.

- __alias__ → Uygulamanın key’e verdiği insan tarafından okunabilir etiket (bizim kontrolümüzde, HSM’deki CKA_LABEL ile eşleniyor).

- __cka_id_hex__ → HSM’in asıl eşleştirme anahtarı; CKA_ID değeri hex formatında. Private/Public/Certificate objelerini birbirine bağlayan benzersiz ID.

- __curve__ → Hangi elliptic curve üzerinde üretildiğini gösterir (ör. secp256r1, secp256k1).

- __pubkey_fpr__ → Public key fingerprint (SHA-256 hash gibi kısa bir özet) — public key’in eşsiz parmak izi, kontrol/lookup için kullanılıyor.

- __token_label__ → SoftHSM token’ın etiketi (bizim örnekte CEX_TOKEN), yani hangi HSM token’ı üzerinde bu key bulunduğunu gösteriyor.



curve      key_label                           public_key                                                  
---------  ----------------------------------  ------------------------------------------------------------
secp256r1  TEST_API_KEY_1758817084_300923043   MFkwEwYHKoZIzj0CAQYIKoZIzj0DAQcDQgAElITorl/fHqPylGJLsbfQzxUc
                                               PhHuWDYbRgQ9qSeLsUQP3gMTInnYw9120sisCvWA9pEr5ob27Zrvsb2epheX
                                               Nw==                                                        

secp256r1  TEST_API_KEY_1758817295_2085225090  MFkwEwYHKoZIzj0CAQYIKoZIzj0DAQcDQgAEbI7RU/sg/t7p0g3z1MQWnc1+
                                               RmzxAa+5qXykgoEAAilU5o4qehV+91+XF+57GGJhyIJrQHf7th19Cg2xhL0X
                                               Cg==                                                        

secp256r1  TEST_API_KEY_1758817614_2222511272  MFkwEwYHKoZIzj0CAQYIKoZIzj0DAQcDQgAEwl+HLB9tNtXWnuIDr81d8eAQ
                                               q2lyQT8lENi5WY/9D0vGKcrs4tbS/N8prPZAqpnTh/sjCadF6UIdbjQLXldN
                                               Rw==                                                        

secp256r1  ALICAN3                             MFkwEwYHKoZIzj0CAQYIKoZIzj0DAQcDQgAEBbzuJVUc1Q1lNnCkCA6khza0
                                               pz1CYNieyykJXmNyXWKg45YOXFy7eFI5kHCLWdhLuCTSTlSJ0yO0h016cRWS
                                               6g==  



slot_index  created_at     alias                               cka_id_hex                                                    curve      pubkey_fpr                                                    token_label
----------  -------------  ----------------------------------  ------------------------------------------------------------  ---------  ------------------------------------------------------------  -----------
0           1758817087016  TEST_API_KEY_1758817084_300923043   65725718b9ebbf7b2c4cb2381a0294de2e86b0167b37672830e40b1435cc  secp256r1  a37b5e64072803b9ca36485404f161dec6f3d1acdc6d45737aad72d39595  CEX_TOKEN  
                                                               47e2                                                                     1334                                                                     

0           1758817295516  TEST_API_KEY_1758817295_2085225090  35fe874e0618533b2eb8438943c0c6caff17a7ca966b728c08bd1abb6af9  secp256r1  7f6d3ce049f944fbc3409d39d4beca286c9a5ad01d43477009cd917a3489  CEX_TOKEN  
                                                               ce79                                                                     e1d4                                                                     

0           1758817615070  TEST_API_KEY_1758817614_2222511272  b265f11e22b81a93059ba61bf6f5bc372366d00e775996f18352ca0d2482  secp256r1  b2f4d78f66ea3eefe18ab8374fc304bcdae93dbbdf1ec97ce2fe96c63654  CEX_TOKEN  
                                                               5f2a                                                                     0240                                                                     

0           1758817980734  ALICAN3                             bd441b0477c5cd8ed9b8bedf0bb2298aeb1e9e527fbe67895c0d034f6cd0  secp256r1  18f5ac0610ca6e95b40095a8f002beb81e4f678358a0f09b8a9a075f2da7  CEX_TOKEN  
                                                               cc30                                                                     3c05                                                            
```

---

**Bu doküman, projeyi anlamak ve geliştirme yapmak için temel rehber niteliğindedir. Sorularınız için team lead'inizle iletişime geçin.** 