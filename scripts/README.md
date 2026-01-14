# 🔧 Scripts - CEX Signature Service

Bu klasör, CEX Signature Service için tüm script'leri içerir.

## 📁 Klasör Yapısı

```
scripts/
├── deployment/          # Deployment scriptleri
│   └── deploy-prod.sh  # Production deployment
├── setup/              # Kurulum scriptleri
│   └── setup-cex.sh    # CEX otomatik kurulum
├── testing/            # Test scriptleri
│   ├── test-api.sh     # API testleri
│   └── test-hsm.sh     # HSM testleri
└── README.md          # Bu dosya
```

## 🚀 Deployment Scriptleri

### `deployment/deploy-prod.sh`
Production ortamına deployment yapar.

**Kullanım:**
```bash
# Production deployment
./scripts/deployment/deploy-prod.sh

# Environment ile deployment
ENVIRONMENT=prod ./scripts/deployment/deploy-prod.sh
```

**Özellikler:**
- Docker Compose ile deployment
- Environment variables desteği
- Health check kontrolü
- Backup alma
- Log rotation

## ⚙️ Setup Scriptleri

### `setup/setup-cex.sh`
CEX'ler için otomatik kurulum script'i.

**Kullanım:**
```bash
# Otomatik kurulum
./scripts/setup/setup-cex.sh

# Manuel kurulum
chmod +x scripts/setup/setup-cex.sh
./scripts/setup/setup-cex.sh
```

**Özellikler:**
- Interactive kurulum
- Güvenlik ayarları
- Monitoring kurulumu
- SSL sertifikaları
- Test çalıştırma

## 🧪 Testing Scriptleri

### `testing/test-api.sh`
API endpoint'lerini test eder.

**Kullanım:**
```bash
# Tüm API testleri
./scripts/testing/test-api.sh

# Belirli endpoint testi
./scripts/testing/test-api.sh health
```

**Test Edilen Endpoint'ler:**
- Health check
- Key generation
- Signing
- Verification
- Rate limiting

### `testing/test-hsm.sh`
HSM (Hardware Security Module) testleri.

**Kullanım:**
```bash
# HSM testleri
./scripts/testing/test-hsm.sh

# Container içinde çalıştır
docker exec cex-softhsm bash -c "/scripts/testing/test-hsm.sh"
```

**Test Edilen Özellikler:**
- HSM bağlantısı
- Token oluşturma
- Key generation
- Signing işlemleri
- Performance testleri

## 🔧 Script Geliştirme

### Yeni Script Ekleme

1. **Script'i uygun klasöre ekleyin:**
```bash
# Deployment script'i
touch scripts/deployment/deploy-staging.sh

# Test script'i
touch scripts/testing/test-performance.sh

# Setup script'i
touch scripts/setup/setup-dev.sh
```

2. **Executable yapın:**
```bash
chmod +x scripts/deployment/deploy-staging.sh
```

3. **Dokümantasyon ekleyin:**
```bash
# Script başına yorum ekleyin
#!/bin/bash
# Script açıklaması
# Kullanım: ./script-name.sh [options]
```

### Script Standartları

#### Header Template
```bash
#!/bin/bash

# Script Name: script-name.sh
# Description: Script açıklaması
# Author: Your Name
# Date: YYYY-MM-DD
# Version: 1.0.0

set -e  # Hata durumunda durdur

# Renkli output
RED='\033[0;31m'
GREEN='\033[0;32m'
YELLOW='\033[1;33m'
BLUE='\033[0;34m'
NC='\033[0m'

# Fonksiyonlar
print_info() {
    echo -e "${BLUE}[INFO]${NC} $1"
}

print_success() {
    echo -e "${GREEN}[SUCCESS]${NC} $1"
}

print_warning() {
    echo -e "${YELLOW}[WARNING]${NC} $1"
}

print_error() {
    echo -e "${RED}[ERROR]${NC} $1"
}
```

#### Error Handling
```bash
# Hata kontrolü
if [ $? -ne 0 ]; then
    print_error "Command failed"
    exit 1
fi

# Parametre kontrolü
if [ -z "$1" ]; then
    print_error "Parameter required"
    echo "Usage: $0 <parameter>"
    exit 1
fi
```

## 📊 Monitoring ve Logging

### Script Logging
```bash
# Log dosyası oluştur
LOG_FILE="/var/log/cex-scripts.log"

# Log fonksiyonu
log_message() {
    echo "$(date '+%Y-%m-%d %H:%M:%S') - $1" >> "$LOG_FILE"
}

# Kullanım
log_message "Script started"
log_message "Deployment completed"
```

### Performance Monitoring
```bash
# Script süresini ölç
START_TIME=$(date +%s)

# Script işlemleri...

END_TIME=$(date +%s)
DURATION=$((END_TIME - START_TIME))
log_message "Script completed in ${DURATION} seconds"
```

## 🔒 Güvenlik

### Script Güvenliği
- Tüm script'ler executable olmalı
- Şifreler environment variables'da saklanmalı
- Sensitive data loglanmamalı
- Error handling olmalı

### Production Checklist
- [ ] Script'ler test edildi
- [ ] Error handling eklendi
- [ ] Logging yapılandırıldı
- [ ] Security review yapıldı
- [ ] Documentation güncellendi

## 🚨 Troubleshooting

### Common Issues

#### 1. Permission Denied
```bash
# Script'i executable yap
chmod +x scripts/deployment/deploy-prod.sh
```

#### 2. Path Issues
```bash
# Absolute path kullan
SCRIPT_DIR="$(cd "$(dirname "${BASH_SOURCE[0]}")" && pwd)"
```

#### 3. Environment Variables
```bash
# Environment dosyasını yükle
source .env

# Veya
export $(cat .env | xargs)
```

### Debug Mode
```bash
# Debug modu aktif et
set -x

# Script çalıştır
./scripts/testing/test-api.sh

# Debug modu kapat
set +x
```

## 📚 İlgili Dokümantasyon

- [Docker Setup](../docker/README.md)
- [API Documentation](../docs/API_Documentation.md)
- [Installation Guide](../docs/Installation.md)
- [CEX README](../docs/README-CEX.md)

## 🆘 Support

Script'lerle ilgili sorunlar için:
- **Email**: scripts-support@xbank.com
- **Documentation**: [docs/Installation.md](../docs/Installation.md)
- **Issues**: GitHub Issues

---

**⚠️ ÖNEMLİ NOTLAR:**

1. **Production'da script'leri test edin**
2. **Error handling ekleyin**
3. **Logging yapılandırın**
4. **Security review yapın**
5. **Documentation güncelleyin** 