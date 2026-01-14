# 🐳 Docker Setup - CEX Signature Service

Bu klasör, CEX Signature Service'in Docker konfigürasyonlarını içerir.

## 📁 Klasör Yapısı

```
docker/
├── Dockerfile              # Ana uygulama Docker image'ı
├── Dockerfile.hsm          # SoftHSM Docker image'ı
├── compose/                # Docker Compose dosyaları
│   ├── compose.yaml        # Development environment
│   ├── compose.prod.yaml   # Production environment
│   └── compose.cex-example.yaml # CEX-specific setup
├── env/                    # Environment dosyaları
│   └── env.cex-example    # CEX environment template
└── README.md              # Bu dosya
```

## 🚀 Hızlı Başlangıç

### Development Environment

```bash
# Environment dosyasını hazırla
cp docker/env/env.cex-example .env
# .env dosyasını düzenle

# Development ortamını başlat
docker compose -f docker/compose/compose.yaml --env-file .env up -d

# Servisleri kontrol et
docker compose -f docker/compose/compose.yaml --env-file .env ps

# Logları görüntüle
docker compose -f docker/compose/compose.yaml --env-file .env logs -f
```

### Production Environment

```bash
# Environment dosyasını hazırla
cp docker/env/env.cex-example .env
# .env dosyasını düzenle (şifreleri değiştir!)

# Production ortamını başlat
docker compose -f docker/compose/compose.prod.yaml --env-file .env up -d
```

### CEX-Specific Setup

```bash
# CEX setup script'ini çalıştır
./scripts/setup/setup-cex.sh

# Veya manuel olarak
docker compose -f docker/compose/compose.cex-example.yaml --env-file .env up -d
```

## 📋 Docker Compose Dosyaları

### 1. `compose.yaml` (Development)
- **Amaç**: Geliştirme ortamı
- **Özellikler**: 
  - Health checks
  - Development-friendly ayarlar
  - Debug modu
- **Kullanım**: `docker compose -f docker/compose/compose.yaml up -d`

### 2. `compose.prod.yaml` (Production)
- **Amaç**: Production deployment
- **Özellikler**:
  - Environment variables desteği
  - Production optimizasyonları
  - Güvenlik ayarları
- **Kullanım**: `docker compose -f docker/compose/compose.prod.yaml up -d`

### 3. `compose.cex-example.yaml` (CEX-Specific)
- **Amaç**: Kripto para borsaları için özel setup
- **Özellikler**:
  - Monitoring (Prometheus + Grafana)
  - Tracing (Jaeger)
  - Logging (ELK Stack)
  - CEX-specific optimizasyonlar
- **Kullanım**: `docker compose -f docker/compose/compose.cex-example.yaml up -d`

## 🔧 Environment Dosyaları

### `env.cex-example`
- CEX'ler için kapsamlı environment template
- Güvenlik ayarları
- Performance optimizasyonları
- Monitoring konfigürasyonu

**Kullanım:**
```bash
cp docker/env/env.cex-example .env
# .env dosyasını düzenle
```

## 🐳 Docker Images

### 1. Ana Uygulama (`Dockerfile`)
- **Base**: OpenJDK 17
- **Port**: 8080
- **Özellikler**:
  - Spring Boot uygulaması
  - PKCS#11 HSM desteği
  - Health check endpoint'leri

### 2. SoftHSM (`Dockerfile.hsm`)
- **Base**: Ubuntu 22.04
- **Port**: 8080 (HSM management)
- **Özellikler**:
  - SoftHSM2 kurulumu
  - PKCS#11 token yönetimi
  - Test araçları

## 📊 Monitoring ve Profiling

### Prometheus Metrics
```bash
# Metrics endpoint'i
curl http://localhost:8080/actuator/prometheus
```

### Health Checks
```bash
# Uygulama sağlığı
curl http://localhost:8080/api/v1/health

# Actuator health
curl http://localhost:8080/actuator/health
```

### Container Monitoring
```bash
# Container durumları
docker stats

# Resource kullanımı
docker system df
```

## 🔒 Güvenlik

### Production Güvenlik Checklist
- [ ] Environment dosyasındaki şifreleri değiştir
- [ ] SSL/TLS sertifikaları ekle
- [ ] Firewall kuralları yapılandır
- [ ] Network isolation ayarla
- [ ] Resource limits belirle
- [ ] Security scanning çalıştır

### Security Scanning
```bash
# Trivy ile güvenlik taraması
trivy image cex-signature-service:latest

# Docker Scout ile analiz
docker scout cves cex-signature-service:latest
```

## 🚨 Troubleshooting

### Common Issues

#### 1. Port Conflicts
```bash
# Port kullanımını kontrol et
netstat -tulpn | grep :8080

# Farklı port kullan
docker compose -f docker/compose/compose.yaml up -d -p 8081:8080
```

#### 2. Memory Issues
```bash
# Memory kullanımını kontrol et
docker stats

# Memory limit'ini artır
docker compose -f docker/compose/compose.yaml up -d --scale cex-signature-service=1
```

#### 3. HSM Connection Issues
```bash
# HSM container'ını kontrol et
docker logs cex-softhsm

# HSM token'ını yeniden oluştur
docker exec cex-softhsm softhsm2-util --init-token --slot 0 --label CEX_TOKEN
```

### Debug Commands

```bash
# Container shell'ine gir
docker exec -it cex-signature-service bash

# HSM container'ına gir
docker exec -it cex-softhsm bash

# PostgreSQL'e bağlan
docker exec -it cex-postgres psql -U postgres -d cex_signature_db

# Logları takip et
docker compose -f docker/compose/compose.yaml logs -f --tail=100
```

## 📈 Performance Tuning

### JVM Optimizasyonları
```yaml
# docker/compose/compose.yaml'da
environment:
  - JAVA_OPTS=-Xms512m -Xmx1g -XX:+UseG1GC -XX:+UseContainerSupport
```

### Database Optimizasyonları
```yaml
# PostgreSQL optimizasyonları
environment:
  - POSTGRES_INITDB_ARGS=--encoding=UTF-8 --lc-collate=C --lc-ctype=C
```

### Resource Limits
```yaml
# Resource limits
deploy:
  resources:
    limits:
      memory: 2G
      cpus: '1.0'
    reservations:
      memory: 1G
      cpus: '0.5'
```

## 🔄 Backup ve Recovery

### Database Backup
```bash
# PostgreSQL backup
docker compose -f docker/compose/compose.yaml exec postgres pg_dump -U postgres cex_signature_db > backup.sql

# Backup'ı geri yükle
docker compose -f docker/compose/compose.yaml exec -T postgres psql -U postgres cex_signature_db < backup.sql
```

### HSM Backup
```bash
# HSM token backup
docker exec cex-softhsm softhsm2-util --backup --token CEX_TOKEN --file hsm_backup.bin

# HSM token restore
docker exec -i cex-softhsm softhsm2-util --restore --token CEX_TOKEN --file hsm_backup.bin
```

## 📚 İlgili Dokümantasyon

- [API Documentation](../docs/API_Documentation.md)
- [Installation Guide](../docs/Installation.md)
- [CEX README](../docs/README-CEX.md)
- [Project Summary](../docs/PROJECT_SUMMARY.md)

## 🆘 Support

Docker ile ilgili sorunlar için:
- **Email**: docker-support@xbank.com
- **Documentation**: [docs/Installation.md](../docs/Installation.md)
- **Issues**: GitHub Issues

---

**⚠️ ÖNEMLİ NOTLAR:**

1. **Production kullanımı için environment dosyalarını düzenleyin**
2. **Güvenlik taramalarını düzenli olarak çalıştırın**
3. **Backup stratejisi oluşturun**
4. **Monitoring ve alerting kurun**
5. **Resource limits'leri production yüküne göre ayarlayın** 