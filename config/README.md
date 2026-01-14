# ⚙️ Configuration - CEX Signature Service

Bu klasör, CEX Signature Service'in tüm konfigürasyon dosyalarını içerir.

## 📁 Klasör Yapısı

```
config/
├── pkcs11/              # PKCS#11 konfigürasyonları
│   └── cex-pkcs11.cfg   # HSM konfigürasyonu
├── ssl/                 # SSL sertifikaları (gelecekte)
│   ├── cert.pem         # SSL sertifikası
│   └── key.pem          # SSL private key
└── README.md           # Bu dosya
```

## 🔐 PKCS#11 Konfigürasyonu

### `pkcs11/cex-pkcs11.cfg`
HSM (Hardware Security Module) konfigürasyon dosyası.

**Kullanım:**
```bash
# Konfigürasyonu kopyala
cp config/pkcs11/cex-pkcs11.cfg /etc/softhsm/cex-pkcs11.cfg

# Docker container'ında kullan
docker run -v $(pwd)/config/pkcs11/cex-pkcs11.cfg:/etc/softhsm/cex-pkcs11.cfg ...
```

**Konfigürasyon Parametreleri:**
```ini
# HSM Library Path
library = /usr/lib/softhsm/libsofthsm2.so

# Token Label
token = CEX_TOKEN

# Slot Number
slot = 0

# PIN Configuration
pin = 1234

# Security Officer PIN
so_pin = 1234
```

## 🔒 SSL/TLS Konfigürasyonu

### `ssl/` Klasörü
SSL sertifikaları ve private key'ler için.

**Kullanım:**
```bash
# SSL sertifikalarını ekle
cp your_cert.pem config/ssl/cert.pem
cp your_key.pem config/ssl/key.pem

# Docker'da mount et
docker run -v $(pwd)/config/ssl:/app/ssl:ro ...
```

**Sertifika Gereksinimleri:**
- **Format**: PEM
- **Key Size**: 2048 bit minimum (4096 bit önerilen)
- **Algorithm**: RSA veya ECDSA
- **Validity**: 1 yıl minimum

## 🏗️ Konfigürasyon Yönetimi

### Environment-Based Configuration
```bash
# Environment dosyasından konfigürasyon yükle
source .env

# Konfigürasyonu kontrol et
echo "HSM Library: $PKCS11_LIBRARY_PATH"
echo "Token Label: $PKCS11_TOKEN_LABEL"
echo "SSL Enabled: $SSL_ENABLED"
```

### Docker Compose Konfigürasyonu
```yaml
# docker/compose/compose.yaml
services:
  cex-signature-service:
    volumes:
      - ./config/pkcs11/cex-pkcs11.cfg:/app/cex-pkcs11.cfg:ro
      - ./config/ssl:/app/ssl:ro
    environment:
      - PKCS11_LIBRARY_PATH=/usr/lib/softhsm/libsofthsm2.so
      - PKCS11_TOKEN_LABEL=CEX_TOKEN
      - SSL_CERT_PATH=/app/ssl/cert.pem
      - SSL_KEY_PATH=/app/ssl/key.pem
```

## 🔧 Konfigürasyon Geliştirme

### Yeni Konfigürasyon Ekleme

1. **Konfigürasyon dosyasını oluşturun:**
```bash
# PKCS#11 konfigürasyonu
touch config/pkcs11/production-hsm.cfg

# SSL konfigürasyonu
touch config/ssl/production-ssl.conf

# Application konfigürasyonu
touch config/app/production.properties
```

2. **Dokümantasyon ekleyin:**
```bash
# Konfigürasyon dosyası başına yorum ekleyin
# Configuration: production-hsm.cfg
# Description: Production HSM configuration
# Environment: Production
# Date: YYYY-MM-DD
```

### Konfigürasyon Template'leri

#### PKCS#11 Template
```ini
# PKCS#11 Configuration Template
# Environment: {ENVIRONMENT}
# Date: {DATE}

# HSM Library Configuration
library = {HSM_LIBRARY_PATH}
slot = {SLOT_NUMBER}
token = {TOKEN_LABEL}

# Security Configuration
pin = {USER_PIN}
so_pin = {SO_PIN}

# Performance Configuration
session_cache_size = 100
session_timeout = 300

# Logging Configuration
log_level = INFO
log_file = /var/log/pkcs11.log
```

#### SSL Template
```nginx
# SSL Configuration Template
# Environment: {ENVIRONMENT}
# Date: {DATE}

ssl_certificate /app/ssl/cert.pem;
ssl_certificate_key /app/ssl/key.pem;

ssl_protocols TLSv1.2 TLSv1.3;
ssl_ciphers ECDHE-RSA-AES256-GCM-SHA512:DHE-RSA-AES256-GCM-SHA512;
ssl_prefer_server_ciphers off;

ssl_session_cache shared:SSL:10m;
ssl_session_timeout 10m;
```

## 📊 Konfigürasyon Monitoring

### Konfigürasyon Validation
```bash
# PKCS#11 konfigürasyonunu test et
softhsm2-util --show-slots --token CEX_TOKEN

# SSL sertifikasını kontrol et
openssl x509 -in config/ssl/cert.pem -text -noout

# Konfigürasyon dosyasını validate et
java -jar config-validator.jar config/pkcs11/cex-pkcs11.cfg
```

### Konfigürasyon Backup
```bash
# Konfigürasyon backup'ı al
tar -czf config_backup_$(date +%Y%m%d).tar.gz config/

# Backup'ı geri yükle
tar -xzf config_backup_20240115.tar.gz
```

## 🔒 Güvenlik

### Konfigürasyon Güvenliği
- **Permissions**: Konfigürasyon dosyaları sadece gerekli kullanıcılar tarafından okunabilir olmalı
- **Encryption**: Sensitive data şifrelenmiş olmalı
- **Access Control**: Konfigürasyon dosyalarına erişim kısıtlanmalı
- **Audit Logging**: Konfigürasyon değişiklikleri loglanmalı

### Production Security Checklist
- [ ] Konfigürasyon dosyaları şifrelendi
- [ ] Access permissions ayarlandı
- [ ] Backup stratejisi oluşturuldu
- [ ] Monitoring eklendi
- [ ] Security review yapıldı

## 🚨 Troubleshooting

### Common Issues

#### 1. PKCS#11 Configuration Error
```bash
# Konfigürasyon dosyasını kontrol et
cat config/pkcs11/cex-pkcs11.cfg

# HSM bağlantısını test et
softhsm2-util --show-slots

# Log dosyalarını kontrol et
tail -f /var/log/pkcs11.log
```

#### 2. SSL Certificate Error
```bash
# Sertifika geçerliliğini kontrol et
openssl x509 -in config/ssl/cert.pem -checkend 0

# Sertifika zincirini kontrol et
openssl verify config/ssl/cert.pem

# Private key'i kontrol et
openssl rsa -in config/ssl/key.pem -check
```

#### 3. Configuration File Not Found
```bash
# Dosya yolunu kontrol et
ls -la config/pkcs11/

# Docker volume'larını kontrol et
docker inspect cex-signature-service | grep -A 10 "Mounts"
```

### Debug Commands
```bash
# Konfigürasyon dosyasını debug et
set -x
source config/pkcs11/cex-pkcs11.cfg
set +x

# SSL sertifikasını debug et
openssl s_client -connect localhost:8080 -servername localhost
```

## 📈 Performance Tuning

### PKCS#11 Optimizasyonları
```ini
# Session cache size
session_cache_size = 1000

# Session timeout
session_timeout = 600

# Concurrent sessions
max_sessions = 100
```

### SSL Optimizasyonları
```nginx
# SSL session cache
ssl_session_cache shared:SSL:50m;
ssl_session_timeout 1d;

# OCSP stapling
ssl_stapling on;
ssl_stapling_verify on;
```

## 🔄 Backup ve Recovery

### Konfigürasyon Backup
```bash
#!/bin/bash
# backup-config.sh

DATE=$(date +%Y%m%d_%H%M%S)
BACKUP_DIR="/backups/config"

# PKCS#11 konfigürasyonu backup
cp -r config/pkcs11/ $BACKUP_DIR/pkcs11_backup_$DATE/

# SSL sertifikaları backup
cp -r config/ssl/ $BACKUP_DIR/ssl_backup_$DATE/

# Backup'ı sıkıştır
tar -czf $BACKUP_DIR/config_backup_$DATE.tar.gz $BACKUP_DIR/pkcs11_backup_$DATE/ $BACKUP_DIR/ssl_backup_$DATE/

# Eski backup'ları temizle (30 gün)
find $BACKUP_DIR -name "*.tar.gz" -mtime +30 -delete
```

### Konfigürasyon Recovery
```bash
# Backup'dan geri yükle
tar -xzf config_backup_20240115.tar.gz

# Konfigürasyonu uygula
cp -r pkcs11_backup_20240115/* config/pkcs11/
cp -r ssl_backup_20240115/* config/ssl/

# Servisleri yeniden başlat
docker compose -f docker/compose/compose.yaml restart
```

## 📚 İlgili Dokümantasyon

- [Docker Setup](../docker/README.md)
- [Scripts](../scripts/README.md)
- [API Documentation](../docs/API_Documentation.md)
- [Installation Guide](../docs/Installation.md)
- [CEX README](../docs/README-CEX.md)

## 🆘 Support

Konfigürasyon ile ilgili sorunlar için:
- **Email**: config-support@xbank.com
- **Documentation**: [docs/Installation.md](../docs/Installation.md)
- **Issues**: GitHub Issues

---

**⚠️ ÖNEMLİ NOTLAR:**

1. **Production'da konfigürasyon dosyalarını şifreleyin**
2. **Access permissions ayarlayın**
3. **Backup stratejisi oluşturun**
4. **Monitoring ekleyin**
5. **Security review yapın** 