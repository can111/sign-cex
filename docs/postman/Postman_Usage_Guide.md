# 📮 Postman Collection ve Environment Kullanım Rehberi

Bu rehber, CEX Signature Service için oluşturulan Postman collection ve environment dosyalarının nasıl kullanılacağını açıklar.

## 📁 Dosya Yapısı

```
docs/
└── postman/
    ├── CEX_Signature_Service.postman_collection.json
    ├── CEX_Signature_Service_Development.postman_environment.json
    ├── CEX_Signature_Service_Production.postman_environment.json
    ├── CEX_Signature_Service_Test.postman_environment.json
    └── Postman_Usage_Guide.md
```

## 🚀 Kurulum

### 1. Collection'ı İçe Aktarın

1. Postman'i açın
2. **Import** butonuna tıklayın
3. `docs/postman/CEX_Signature_Service.postman_collection.json` dosyasını seçin
4. **Import** butonuna tıklayın

### 2. Environment'ları İçe Aktarın

Her environment için aynı adımları tekrarlayın:

1. **Import** butonuna tıklayın
2. Environment dosyasını seçin:
   - `docs/postman/CEX_Signature_Service_Development.postman_environment.json`
   - `docs/postman/CEX_Signature_Service_Production.postman_environment.json`
   - `docs/postman/CEX_Signature_Service_Test.postman_environment.json`
3. **Import** butonuna tıklayın

### 3. Environment'ı Seçin

1. Sağ üst köşedeki environment dropdown'ından uygun environment'ı seçin
2. Development için: **CEX Signature Service - Development**
3. Test için: **CEX Signature Service - Test**
4. Production için: **CEX Signature Service - Production**

## 📋 Collection İçeriği

### 🔍 Health Check Endpoints

#### 1. Health Check
- **Method**: GET
- **URL**: `{{base_url}}/api/v1/health`
- **Description**: Servisin çalışıp çalışmadığını kontrol eder
- **Headers**: `X-Client-ID: {{client_id}}`
- **Tests**: Status code, response service field kontrolü

### 🔑 Key Management

#### 2. List Keys
- **Method**: GET
- **URL**: `{{base_url}}/api/v1/keys`
- **Headers**: `X-Client-ID: {{client_id}}`
- **Description**: Veritabanındaki tüm key'leri listeler
- **Tests**: Response array kontrolü

#### 3. Generate Key Pair
- **Method**: POST
- **URL**: `{{base_url}}/api/v1/keys/generate`
- **Headers**: `Content-Type: application/json`, `X-Client-ID: {{client_id}}`
- **Body**: `{"algorithm": "ECDSA", "curve": "{{curve}}"}`
- **Description**: Yeni ECDSA key çifti oluşturur
- **Tests**: Response validation ve environment variable kaydetme

### ✍️ Signing Operations

#### 4. Sign Payload
- **Method**: POST
- **URL**: `{{base_url}}/api/v1/sign/payload`
- **Headers**: `Content-Type: application/json`, `X-Client-ID: {{client_id}}`
- **Body**: `{"publicKey": "{{publicKey}}", "payload": "{{testPayload}}"}`
- **Description**: Verilen publicKey ve payload için imzalama yapar
- **Tests**: Signature validation ve environment variable kaydetme

### ✅ Verification Operations

#### 5. Verify Signature
- **Method**: POST
- **URL**: `{{base_url}}/api/v1/verify`
- **Headers**: `Content-Type: application/json`, `X-Client-ID: {{client_id}}`
- **Body**: `{"publicKey": "{{publicKey}}", "payload": "{{testPayload}}", "signature": "{{signature}}"}`
- **Description**: İmzanın geçerliliğini kontrol eder
- **Tests**: Verification result kontrolü

#### 6. Verify Invalid Signature
- **Method**: POST
- **URL**: `{{base_url}}/api/v1/verify`
- **Headers**: `Content-Type: application/json`, `X-Client-ID: {{client_id}}`
- **Body**: `{"publicKey": "{{publicKey}}", "payload": "{{testPayload}}", "signature": "INVALID_SIGNATURE_HERE"}`
- **Description**: Geçersiz imza ile test eder
- **Tests**: Invalid signature rejection kontrolü

### 🔄 Complete Workflow Test

#### 7. Complete Workflow Test
- **Method**: POST
- **URL**: `{{base_url}}/api/v1/keys/generate`
- **Description**: Tam workflow testi: Key oluştur -> İmzala -> Doğrula
- **Pre-request Script**: Test payload oluşturma
- **Tests**: Workflow completion kontrolü

## 🔧 Environment Variables

### Development Environment

| Variable | Type | Value | Description |
|----------|------|-------|-------------|
| `base_url` | default | `http://localhost:8080` | API base URL |
| `client_id` | default | `test-client` | Client identifier for audit logging |
| `keyLabel` | secret | (auto-generated) | Generated key label (SoftHSM only) |
| `publicKey` | secret | (auto-generated) | Generated public key (primary identifier) |
| `signature` | secret | (auto-generated) | Generated signature |
| `algorithm` | secret | (auto-generated) | Signature algorithm |
| `testPayload` | default | `Hello, CEX Signature Service!` | Test payload (normal string) |
| `algorithm` | default | `ECDSA` | Algorithm type |
| `curve` | default | `secp256r1` | ECDSA curve |
| `content_type` | default | `application/json` | Content type |

### Test Environment

| Variable | Type | Value | Description |
|----------|------|-------|-------------|
| `base_url` | default | `http://localhost:8080` | API base URL |
| `client_id` | default | `test-client` | Client identifier for audit logging |
| `testPayload` | default | `Test message for testing` | Test payload (normal string) |
| `test_mode` | default | `true` | Test mode flag |
| `algorithm` | default | `ECDSA` | Algorithm type |
| `curve` | default | `secp256r1` | ECDSA curve |
| ... (diğer variables aynı) | | | |

### Production Environment

| Variable | Type | Value | Description |
|----------|------|-------|-------------|
| `base_url` | default | `https://api.cex-signature-service.com` | Production API URL |
| `client_id` | default | `production-client` | Client identifier for audit logging |
| `testPayload` | default | `Hello, CEX Signature Service!` | Test payload (normal string) |
| `algorithm` | default | `ECDSA` | Algorithm type |
| `curve` | default | `secp256r1` | ECDSA curve |
| ... (diğer variables aynı) | | | |

## 🧪 Test Senaryoları

### 1. Temel Sağlık Kontrolü

```bash
# 1. Health Check çalıştırın
# 2. Response'da service, version, status ve timestamp olduğunu kontrol edin
# 3. Status code 200 olduğunu kontrol edin
```

### 2. Key Management Test

```bash
# 1. List Keys çalıştırın
# 2. Response'da key array'i olduğunu kontrol edin
# 3. Generate Key Pair çalıştırın
# 4. Response'da publicKey olduğunu kontrol edin (keyLabel SoftHSM için)
# 5. Environment variables'ın otomatik kaydedildiğini kontrol edin
```

### 3. Signing Test

```bash
# 1. Sign Payload çalıştırın
# 2. Response'da signature, publicKey ve algorithm olduğunu kontrol edin
# 3. Environment variables'ın güncellendiğini kontrol edin
# 4. publicKey identifier kullanıldığını kontrol edin
```

### 4. Verification Test

```bash
# 1. Verify Signature çalıştırın
# 2. Response'da valid: true olduğunu kontrol edin
# 3. Verify Invalid Signature çalıştırın
# 4. Response'da valid: false olduğunu kontrol edin
```

### 5. Complete Workflow Test

```bash
# 1. Complete Workflow Test çalıştırın
# 2. Console'da test adımlarını takip edin
# 3. Tüm adımların başarılı olduğunu kontrol edin
```

## 🔄 Workflow Örnekleri

### Manuel Workflow

1. **List Keys** çalıştırın (mevcut key'leri görün)
2. **Generate Key Pair** çalıştırın (yeni key oluşturun)
3. **Sign Payload** çalıştırın (publicKey otomatik kullanılır)
4. **Verify Signature** çalıştırın (tüm değerler otomatik kullanılır)

### Otomatik Workflow

1. **Complete Workflow Test** çalıştırın
2. Tüm adımlar otomatik olarak gerçekleşir

## 🛠️ Customization

### Yeni Test Payload Ekleme

1. Environment'ı açın
2. `testPayload` variable'ını düzenleyin
3. Normal string payload girin (JSON veya string)

### Yeni Environment Ekleme

1. Yeni environment oluşturun
2. Gerekli variables'ları ekleyin:
   - `base_url`
   - `client_id`
   - `testPayload`
   - `algorithm`
   - `curve`
   - `content_type`

### Custom Tests Ekleme

1. Request'i açın
2. **Tests** tab'ına gidin
3. JavaScript ile custom test yazın:

```javascript
pm.test("Custom test", function () {
    var jsonData = pm.response.json();
    pm.expect(jsonData.customField).to.exist;
});
```

### Client ID Değiştirme

1. Environment'ı açın
2. `client_id` variable'ını düzenleyin
3. Uygun client identifier girin (audit logging için)

## 🔍 Troubleshooting

### Common Issues

#### 1. Environment Variables Not Working
- Environment'ın seçili olduğunu kontrol edin
- Variable isimlerinin doğru olduğunu kontrol edin
- Collection'da `{{variable_name}}` syntax'ını kullandığınızı kontrol edin

#### 2. Tests Failing
- API'nin çalıştığını kontrol edin
- Response format'ının beklenen şekilde olduğunu kontrol edin
- Console'da hata mesajlarını kontrol edin

#### 3. Collection Import Issues
- JSON dosyasının geçerli olduğunu kontrol edin
- Postman versiyonunun güncel olduğunu kontrol edin
- Dosya encoding'inin UTF-8 olduğunu kontrol edin

#### 4. Payload Format Issues
- API artık normal string ve JSON payload'ları kabul ediyor
- Test payload'ları normal string/JSON olarak güncellendi

#### 5. Client ID Issues
- `X-Client-ID` header'ının eklendiğini kontrol edin
- Environment'da `client_id` variable'ının tanımlı olduğunu kontrol edin

### Debug Tips

#### Console Logging
```javascript
console.log("Debug message:", pm.environment.get("variable_name"));
```

#### Response Inspection
```javascript
pm.test("Response inspection", function () {
    console.log("Response body:", pm.response.text());
    console.log("Response headers:", pm.response.headers);
});
```

#### Environment Variable Debug
```javascript
pm.test("Environment debug", function () {
    console.log("All environment variables:", pm.environment.toObject());
});
```

#### Client ID Debug
```javascript
pm.test("Client ID debug", function () {
    var clientId = pm.environment.get("client_id");
    console.log("Client ID:", clientId);
    pm.expect(clientId).to.not.be.empty;
});
```

## 📚 Faydalı Linkler

- **[📖 API Documentation](../API_Documentation.md)** - Detaylı API dokümantasyonu
- **[📖 Installation Guide](../Installation.md)** - Kurulum rehberi
- **[🔐 Postman Documentation](https://learning.postman.com/)** - Postman resmi dokümantasyonu

## 🎯 Best Practices

1. **Environment Seçimi**: Her ortam için uygun environment kullanın
2. **Variable Management**: Sensitive data'ları secret olarak işaretleyin
3. **Test Automation**: Pre-request scripts ve tests kullanın
4. **Documentation**: Her request için açıklama ekleyin
5. **Version Control**: Collection ve environment dosyalarını version control'de saklayın
6. **Client ID**: Her environment için uygun client ID kullanın
7. **Payload Format**: Normal string payload'ları kullanın (Base64 otomatik dönüştürülür)

## 🔄 API Değişiklikleri

### Güncellenen Endpoint'ler

- `/api/health` → `/api/v1/health`
- `/api/keys` → `/api/v1/keys/generate`
- `/api/sign` → `/api/v1/sign/string` ve `/api/v1/sign/payload`
- `/api/verify` → `/api/v1/verify`
- Yeni endpoint: `GET /api/v1/keys` (key listesi)

### Yeni Özellikler

- **Client ID Header**: Tüm request'lerde `X-Client-ID` header'ı
- **publicKey Primary Identifier**: publicKey ana identifier olarak kullanılır
- **Enhanced Health Check**: Daha detaylı health check response'u
- **Key Listing**: Mevcut key'leri listeleme özelliği
- **Cache-based Architecture**: In-memory cache kullanımı

### Güncellenen Request Format

- Key generation: `{"curve": "secp256r1", "keyLabel": "optional"}`
- Signing: `{"publicKey": "...", "payload": "..."}`
- Headers: `X-Client-ID` header'ı eklendi

---

**🎉 Artık Postman ile CEX Signature Service'i test etmeye hazırsınız!** 