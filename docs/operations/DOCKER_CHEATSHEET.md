# 🐳 Docker Cheatsheet - CEX Signature Service

> **CEX Signature Service için Docker komut setleri ve kullanım örnekleri**

Bu cheatsheet, CEX Signature Service projesinde kullanılan Docker komutlarını ve best practice'leri içerir.

## 📋 İçindekiler

1. [Temel Docker Komutları](#temel-docker-komutları)
2. [Docker Compose Komutları](#docker-compose-komutları)
3. [CEX Signature Service Özel Komutları](#cex-signature-service-özel-komutları)
4. [SoftHSM Kontrol Komutları](#softhsm-kontrol-komutları)
5. [Container Yönetimi](#container-yönetimi)
6. [Log ve Debug Komutları](#log-ve-debug-komutları)
7. [Network ve Volume Komutları](#network-ve-volume-komutları)
8. [Image Yönetimi](#image-yönetimi)
9. [Güvenlik Komutları](#güvenlik-komutları)
10. [Troubleshooting](#troubleshooting)

---

## 🚀 Temel Docker Komutları

### Container İşlemleri
```bash
# Container'ları listele
docker ps                    # Çalışan container'lar
docker ps -a                 # Tüm container'lar (durmuş olanlar dahil)
docker ps --format "table {{.Names}}\t{{.Status}}\t{{.Ports}}"

# Container başlat/durdur
docker start <container_name>
docker stop <container_name>
docker restart <container_name>

# Container sil
docker rm <container_name>
docker rm -f <container_name>    # Zorla sil

# Tüm durmuş container'ları sil
docker container prune
```

### Container İçine Girme
```bash
# Container'a bash ile gir
docker exec -it <container_name> /bin/bash

# Container'a sh ile gir
docker exec -it <container_name> /bin/sh

# Root olarak gir
docker exec -it --user root <container_name> /bin/bash

# Belirli bir komutu çalıştır
docker exec <container_name> <command>
```

### Container Bilgileri
```bash
# Container detayları
docker inspect <container_name>

# Container logları
docker logs <container_name>
docker logs -f <container_name>    # Follow mode
docker logs --tail 50 <container_name>

# Container resource kullanımı
docker stats <container_name>
docker stats --no-stream           # Tek seferlik
```

---

## 🐙 Docker Compose Komutları

### Profiller ve Tek Compose Dosyası
```bash
# Tek compose dosyası ve profiller kullanılır
# Profiller: softhsm | cex

# SoftHSM (geliştirme)
docker compose -f docker/compose/compose.yaml --profile softhsm up -d --build

# On-Prem CEX (opencryptoki)
docker compose -f docker/compose/compose.yaml --profile cex up -d --build

# Durdurma
docker compose -f docker/compose/compose.yaml down -v

# Durum
docker compose -f docker/compose/compose.yaml ps

# Loglar (takip)
docker compose -f docker/compose/compose.yaml logs -f
```

---

## 🔧 CEX Signature Service Özel Komutları

### SoftHSM Kontrol Komutları
```bash
# SoftHSM container'ında key'leri listele
docker exec cex-softhsm pkcs11-tool \
    --module /usr/lib/softhsm/libsofthsm2.so \
    --login --pin 1234 \
    --list-objects

# SoftHSM slot'larını kontrol et
docker exec cex-softhsm softhsm2-util --show-slots

# Mekanizmaları kontrol et
docker exec cex-softhsm pkcs11-tool \
    --module /usr/lib/softhsm/libsofthsm2.so \
    --list-mechanisms | grep -Ei 'EC|ECDSA'
```

### Application Container Komutları
```bash
# Application container'ına gir
docker exec -it cex-signature-service /bin/bash

# Application loglarını kontrol et
docker logs cex-signature-service

# Health check
docker exec cex-signature-service curl -f http://localhost:8080/api/v1/health
```

### Cache Notu (In-Memory)
```bash
# In-memory cache kullanılır; ayrı DB container yoktur.
# Key metadata'sı memory'de tutulur ve restart'ta sıfırlanır.
# Yedek için HSM'den key'leri export edin.
```

---

## 🔍 Container Yönetimi

### Durum ve Kaynak Kullanımı
```bash
# Tüm container'ların durumu
docker ps -a --format "table {{.Names}}\t{{.Status}}\t{{.Ports}}\t{{.Image}}"

# Resource kullanımı
docker stats --no-stream

# Container detayları
docker inspect <container_name> | jq '.[] | {Name: .Name, Status: .State.Status, IP: .NetworkSettings.IPAddress}'

# Port mapping
docker port <container_name>
```

### Temizleme
```bash
docker container prune
docker image prune
docker volume prune
docker network prune
docker system prune -a
```

---

## 📊 Log ve Debug Komutları

### Log İnceleme
```bash
# Container logları
docker logs <container_name>
docker logs -f <container_name>
docker logs --tail 100 <container_name>

# Docker Compose logları
docker compose -f docker/compose/compose.yaml logs
docker compose -f docker/compose/compose.yaml logs -f
```

### Debug Komutları
```bash
# Process, network, disk, memory, env
docker exec <container_name> ps aux
docker exec <container_name> ss -tlnp
docker exec <container_name> df -h
docker exec <container_name> free -h
docker exec <container_name> env
```

---

## 🖼️ Image Yönetimi

### Image Komutları
```bash
docker images
docker image ls
docker inspect <image_name>
docker rmi <image_name>
docker rmi -f <image_name>
docker image prune
docker image prune -a
```

### Build Komutları
```bash
docker build -t <image_name> .
docker build --no-cache -t <image_name> .
docker build --build-arg ARG_NAME=value -t <image_name> .
```

---

## 🔒 Güvenlik Komutları

### Container Güvenlik
```bash
docker run --read-only <image_name>
docker run --user 1000:1000 <image_name>
docker run --security-opt no-new-privileges <image_name>
```

### Image Güvenlik
```bash
docker scan <image_name>
docker history <image_name>
docker run --rm -it <image_name> /bin/sh
```

---

## 🛠️ Troubleshooting

### Yaygın Sorunlar ve Çözümleri
```bash
# Container loglarını kontrol et
docker logs <container_name>

# Container'ı yeniden başlat
docker restart <container_name>

# Compose ile yeniden oluştur
docker compose -f docker/compose/compose.yaml up -d --build
```

---

## 📝 Hızlı Referans
```bash
# SoftHSM (geliştirme)
docker compose -f docker/compose/compose.yaml --profile softhsm up -d

# CEX (on‑prem opencryptoki)
docker compose -f docker/compose/compose.yaml --profile cex up -d

# Loglar
docker compose -f docker/compose/compose.yaml logs -f
```

---

**Son Güncelleme**: 2025-07-19  
**Versiyon**: 1.0.0  
**Durum**: ✅ **Production Ready**


