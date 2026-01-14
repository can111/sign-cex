# 📦 CEX Signature Service - Installation Guide

## 📋 Table of Contents

1. [System Requirements](#system-requirements)
2. [Prerequisites](#prerequisites)
3. [SoftHSM Installation](#softhsm-installation)
4. [Installation Steps](#installation-steps)
5. [Configuration](#configuration)
6. [Running the Application](#running-the-application)
7. [Testing the Installation](#testing-the-installation)
8. [Troubleshooting](#troubleshooting)
9. [Production Deployment](#production-deployment)

## 🔧 System Requirements

### Minimum Requirements
- **Java**: JDK 17 or higher (OpenJDK or Oracle JDK)
- **Memory**: 2GB RAM minimum, 4GB recommended
- **Storage**: 1GB free disk space
- **Network**: Port 8080 available for HTTP access
- **Docker**: Docker Engine 20.10+ and Docker Compose 2.0+

### Recommended Requirements
- **Java**: JDK 21 (LTS)
- **Memory**: 4GB RAM
- **Storage**: 5GB free disk space
- **CPU**: 2+ cores
- **Operating System**: Linux, macOS, or Windows

## 📋 Prerequisites

### 1. Java Development Kit (JDK)
```bash
# Check if Java is installed
java -version

# If not installed, install JDK 17+:
# Ubuntu/Debian:
sudo apt update
sudo apt install openjdk-17-jdk

# macOS (using Homebrew):
brew install openjdk@17

# Windows: Download from Oracle or use OpenJDK
```

### 2. Docker and Docker Compose
```bash
# Install Docker
# Ubuntu/Debian:
sudo apt install docker.io docker-compose

# macOS: Download Docker Desktop from https://www.docker.com/products/docker-desktop

# Windows: Download Docker Desktop from https://www.docker.com/products/docker-desktop

# Verify installation
docker --version
docker compose --version
```

### 3. Git
```bash
# Install Git
# Ubuntu/Debian:
sudo apt install git

# macOS:
brew install git

# Windows: Download from https://git-scm.com/

# Verify installation
git --version
```

## 🔐 SoftHSM Installation

### What is SoftHSM?
SoftHSM2 is a software implementation of a cryptographic store accessible through a PKCS#11 interface. It provides a virtual HSM (Hardware Security Module) for development and testing purposes.

### Installation by Operating System

#### Ubuntu/Debian Linux
```bash
# Update package list
sudo apt update

# Install SoftHSM2 and related tools
sudo apt install -y softhsm2 libsofthsm2 opensc openssl

# Verify installation
softhsm2-util --version
pkcs11-tool --version
```

#### CentOS/RHEL/Fedora
```bash
# Install EPEL repository (if not already installed)
sudo yum install epel-release

# Install SoftHSM2
sudo yum install softhsm2 opensc openssl

# Verify installation
softhsm2-util --version
pkcs11-tool --version
```

#### macOS
```bash
# Install using Homebrew
brew install softhsm2 opensc openssl

# Verify installation
softhsm2-util --version
pkcs11-tool --version
```

#### Windows
```bash
# Download and install from official sources
# 1. Download OpenSC from: https://github.com/OpenSC/OpenSC/releases
# 2. Download SoftHSM2 from: https://github.com/opendnssec/SoftHSM2/releases
# 3. Install both packages
# 4. Add to PATH environment variable
```

### SoftHSM Configuration

#### 1. Create Configuration Directory
```bash
# Create SoftHSM configuration directory
sudo mkdir -p /etc/softhsm
sudo mkdir -p /var/lib/softhsm/tokens

# Set proper permissions
sudo chown -R $USER:$USER /var/lib/softhsm/tokens
sudo chmod 755 /var/lib/softhsm/tokens
```

#### 2. Create SoftHSM Configuration File
```bash
# Create softhsm2.conf
sudo tee /etc/softhsm/softhsm2.conf > /dev/null << EOF
directories.tokendir = /var/lib/softhsm/tokens
objectstore.backend = file
log.level = INFO
EOF

# Set proper permissions
sudo chmod 644 /etc/softhsm/softhsm2.conf
```

#### 3. Initialize SoftHSM Token
```bash
# Set environment variable
export SOFTHSM2_CONF=/etc/softhsm/softhsm2.conf

# Initialize token
softhsm2-util --init-token --slot 0 --label "CEX_TOKEN" --pin 1234 --so-pin 1234

# Verify token initialization
softhsm2-util --show-slots
```

#### 4. Generate Test Keys
```bash
# Generate ECDSA key pair
pkcs11-tool --module /usr/lib/softhsm/libsofthsm2.so \
    --login --pin 1234 \
    --keypairgen --key-type EC:secp256r1 \
    --label "TEST_KEY" \
    --id 01

# List objects to verify
pkcs11-tool --module /usr/lib/softhsm/libsofthsm2.so \
    --login --pin 1234 \
    --list-objects
```

### Docker-based SoftHSM Setup (Recommended)

Proje, yönetimi kolaylaştırmak için Docker tabanlı SoftHSM kurulumu içerir:

```bash
# SoftHSM servisini başlat (docker/compose/compose.yaml)
docker compose -f docker/compose/compose.yaml --profile softhsm up -d

# Container durumunu kontrol et
docker compose -f docker/compose/compose.yaml ps

# SoftHSM loglarını görüntüle
docker compose -f docker/compose/compose.yaml logs softhsm
```

## 🚀 Installation Steps

### Step 1: Clone the Repository
```bash
git clone <repository-url>
cd cex-signature-service
```

### Step 2: Verify Project Structure
```bash
# Check if all required files are present
ls -la

# Expected files:
# - pom.xml (Maven configuration)
# - mvnw (Maven wrapper)
# - src/ (Source code)
# - docs/ (Documentation)
# - docker/compose/compose.yaml (Docker Compose)
# - Dockerfile (Application Dockerfile)
# - Dockerfile.hsm (SoftHSM Dockerfile)
# - scripts/testing/test-hsm.sh (SoftHSM test script)
# - scripts/testing/test-api.sh (API test script)
```

### Step 3: Build the Project
```bash
chmod +x mvnw
./mvnw clean compile
./mvnw test
./mvnw clean package -DskipTests
```

### Step 4: Start Services with Docker Compose
```bash
# SoftHSM profili ile (test/dev)
docker compose -f docker/compose/compose.yaml --profile softhsm up -d

# CEX profili ile (on‑prem opencryptoki)
docker compose -f docker/compose/compose.yaml --profile cex up -d

# Servisleri kontrol et
docker compose -f docker/compose/compose.yaml ps
```

## ⚙️ Configuration

### 1. Application Properties (defaults)
```properties
spring.application.name=cex-signature-service

# PKCS#11
pkcs11.library.path=${PKCS11_LIBRARY_PATH:/usr/lib/softhsm/libsofthsm2.so}
pkcs11.slot=${PKCS11_SLOT:0}
pkcs11.token.label=${PKCS11_TOKEN_LABEL:CEX_TOKEN}
pkcs11.pin=${PKCS11_PIN:1234}

# Cache (in-memory)
cache.enabled=true
cache.max-size=1000

# Server
server.port=8080
```

### 2. Environment Variables (override)
```bash
export PKCS11_LIBRARY_PATH=/usr/lib/softhsm/libsofthsm2.so
export PKCS11_SLOT=0
export PKCS11_TOKEN_LABEL=CEX_TOKEN
export PKCS11_PIN=1234
```

## 🏃‍♂️ Running the Application

### Development Mode
```bash
./mvnw spring-boot:run
```

### Test Mode (SoftHSM simulated/fallback)
```bash
./mvnw spring-boot:run -Dspring-boot.run.arguments="--spring.profiles.active=test"
```

### Production Mode
```bash
java -jar target/cex-signature-service-0.0.1-SNAPSHOT.jar --spring.profiles.active=prod
```

### Docker Mode
```bash
docker compose -f docker/compose/compose.yaml up -d --build
docker compose -f docker/compose/compose.yaml logs -f
docker compose -f docker/compose/compose.yaml down
```

## 🧪 Testing the Installation

### 1. Health Check
```bash
curl -f http://localhost:8080/api/v1/health
```

### 2. SoftHSM Test
```bash
docker exec cex-softhsm bash -c "chmod +x /test-hsm.sh && /test-hsm.sh"
```

### 3. API Test
```bash
chmod +x scripts/testing/test-api.sh
./scripts/testing/test-api.sh
```

## 🔧 Troubleshooting

### Common Issues and Solutions

#### 1. Port Already in Use
```bash
lsof -ti:8080 | xargs kill -9
# or change server.port=8081
```

#### 2. SQLite/Config Issues
```bash
docker compose -f docker/compose/compose.yaml ps
docker compose -f docker/compose/compose.yaml logs cex-signature-service
```

#### 3. SoftHSM Issues
```bash
find /usr -name "libsofthsm2.so" 2>/dev/null
export PKCS11_LIBRARY_PATH=/usr/lib/softhsm/libsofthsm2.so
docker exec cex-softhsm softhsm2-util --init-token --slot 0 --label "CEX_TOKEN" --pin 1234 --so-pin 1234
```

## 🚀 Production Deployment

- Varsayılan olarak in-memory cache kullanılır (harici DB yok)
- Güvenlik ve log seviyelerini prod için ayarlayın
- HSM kütüphane yolu ve cihaz izinlerini doğrulayın
- CEX'te keyLabel ignore edilir, sadece publicKey kullanılır

## 📞 Support

- `docker compose logs -f`
- `docs/api/API_Documentation.md`
- `docs/operations/DOCKER_CHEATSHEET.md`
- SoftHSM2 docs: https://github.com/opendnssec/SoftHSM2

