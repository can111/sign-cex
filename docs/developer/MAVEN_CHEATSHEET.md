# 🍃 Maven Cheatsheet - CEX Signature Service

> **CEX Signature Service için Maven komut setleri ve kullanım örnekleri**

Bu cheatsheet, CEX Signature Service projesinde kullanılan Maven komutlarını ve best practice'leri içerir.

## 📋 İçindekiler

1. [Temel Maven Komutları](#temel-maven-komutları)
2. [CEX Signature Service Özel Komutları](#cex-signature-service-özel-komutları)
3. [SoftHSM Integration Komutları](#softhsm-integration-komutları)
4. [Build ve Package Komutları](#build-ve-package-komutları)
5. [Test Komutları](#test-komutları)
6. [Dependency Yönetimi](#dependency-yönetimi)
7. [Plugin Komutları](#plugin-komutları)
8. [Profiles ve Environment](#profiles-ve-environment)
9. [Troubleshooting](#troubleshooting)
10. [Best Practices](#best-practices)

---

## 🚀 Temel Maven Komutları

### Proje Bilgileri

```bash
# Proje bilgilerini göster
./mvnw help:effective-pom
./mvnw help:effective-settings

# Proje versiyonunu göster
./mvnw help:evaluate -Dexpression=project.version -q -DforceStdout

# Proje koordinatlarını göster
./mvnw help:evaluate -Dexpression=project.groupId -q -DforceStdout
./mvnw help:evaluate -Dexpression=project.artifactId -q -DforceStdout
```

### Temel Lifecycle Komutları

```bash
# Clean (target klasörünü temizle)
./mvnw clean

# Compile (kaynak kodları derle)
./mvnw compile

# Test (testleri çalıştır)
./mvnw test

# Package (JAR dosyası oluştur)
./mvnw package

# Install (local repository'ye yükle)
./mvnw install

# Deploy (remote repository'ye yükle)
./mvnw deploy
```

### Lifecycle Komutları (Sıralı)

```bash
# Clean + Compile
./mvnw clean compile

# Clean + Compile + Test
./mvnw clean test

# Clean + Compile + Test + Package
./mvnw clean package

# Clean + Compile + Test + Package + Install
./mvnw clean install

# Tüm lifecycle'ı çalıştır
./mvnw clean verify
```

---

## 🔧 CEX Signature Service Özel Komutları

### Build Komutları

```bash
# Temel build (test'leri atla)
./mvnw clean package -DskipTests

# Sadece compile
./mvnw clean compile

# Test'lerle birlikte build
./mvnw clean package

# Spring Boot JAR oluştur
./mvnw clean package spring-boot:repackage
```

### Test Komutları

```bash
# Tüm testleri çalıştır
./mvnw test

# Belirli test sınıfını çalıştır
./mvnw test -Dtest=SignatureServiceTest

# Belirli test metodunu çalıştır
./mvnw test -Dtest=SignatureServiceTest#testKeyGeneration

# Test'leri atla
./mvnw package -DskipTests

# Sadece test'leri çalıştır
./mvnw test-only

# Test raporu oluştur
./mvnw test jacoco:report
```

### Spring Boot Komutları

```bash
# Spring Boot uygulamasını çalıştır
./mvnw spring-boot:run

# Spring Boot uygulamasını çalıştır (test profile ile)
./mvnw spring-boot:run -Dspring-boot.run.profiles=test

# Spring Boot uygulamasını çalıştır (production profile ile)
./mvnw spring-boot:run -Dspring-boot.run.profiles=prod

# Spring Boot JAR'ını oluştur
./mvnw clean package spring-boot:repackage

# Spring Boot uygulamasını debug modunda çalıştır
./mvnw spring-boot:run -Dspring-boot.run.jvmArguments="-Xdebug -Xrunjdwp:transport=dt_socket,server=y,suspen
d=n,address=5005"

```

### Docker Integration Komutları

```bash
# Docker image build et
./mvnw clean package docker:build

# Docker image push et
./mvnw docker:push

# Docker Compose ile çalıştır (SoftHSM)
./mvnw clean package && docker compose -f docker/compose/compose.yaml --profile softhsm up -d

# SoftHSM ile test environment'ı başlat
./mvnw clean package -DskipTests && docker compose -f docker/compose/compose.yaml --profile softhsm up -d


# CEX
./mvnw clean package -DskipTests && ENV_FILE=../env/cex.env docker compose -f docker/compose/compose.yaml --profile cex up -d

```

### SoftHSM Integration Komutları

```bash
# SoftHSM ile test build
./mvnw clean package -DskipTests -Dspring.profiles.active=test

# SoftHSM ile production build
./mvnw clean package -DskipTests -Dspring.profiles.active=prod

# SoftHSM container'ını kontrol et
docker exec cex-softhsm-test pkcs11-tool --module /usr/lib/softhsm/libsofthsm2.so --login --pin 1234 --list-
objects


# SoftHSM key sayısını kontrol et
docker exec cex-softhsm-test pkcs11-tool --module /usr/lib/softhsm/libsofthsm2.so --login --pin 1234 --list-
objects | grep -c "Private Key"


# SoftHSM ile test key generate et
docker exec cex-softhsm-test pkcs11-tool --module /usr/lib/softhsm/libsofthsm2.so --login --pin 1234 --keypa
irgen --key-type EC:secp256r1 --label "MAVEN_TEST_KEY" --id 01

```

---

## 📦 Build ve Package Komutları

### JAR Oluşturma

```bash
# Standart JAR oluştur
./mvnw clean package

# Fat JAR (Spring Boot) oluştur
./mvnw clean package spring-boot:repackage

# Executable JAR oluştur
./mvnw clean package -Dmaven.jar.finalName=cex-signature-service

# JAR içeriğini listele
jar -tf target/cex-signature-service-0.0.1-SNAPSHOT.jar
```

### WAR Oluşturma (Web Application)

```bash
# WAR dosyası oluştur
./mvnw clean package -Dpackaging=war

# WAR dosyasını Tomcat'e deploy et
./mvnw clean package tomcat7:deploy
```

### Source ve Javadoc JAR'ları

```bash
# Source JAR oluştur
./mvnw clean package source:jar

# Javadoc JAR oluştur
./mvnw clean package javadoc:jar

# Hem source hem javadoc JAR oluştur
./mvnw clean package source:jar javadoc:jar
```

### Assembly Plugin

```bash
# Assembly ile özel paket oluştur
./mvnw clean package assembly:single

# Assembly descriptor ile paket oluştur
./mvnw clean package assembly:single -DdescriptorId=bin
```

---

## 🧪 Test Komutları

### Test Çalıştırma

```bash
# Tüm testleri çalıştır
./mvnw test

# Belirli test sınıfını çalıştır
./mvnw test -Dtest=SignatureServiceTest

# Belirli test metodunu çalıştır
./mvnw test -Dtest=SignatureServiceTest#testKeyGeneration

# Test pattern ile çalıştır
./mvnw test -Dtest=*ServiceTest

# Test'leri paralel çalıştır
./mvnw test -Dparallel=classes -DthreadCount=4

# Test'leri belirli sürede çalıştır
./mvnw test -DforkCount=1 -DreuseForks=false
```

### Test Raporları

```bash
# Surefire test raporu
./mvnw test surefire-report:report

# JaCoCo coverage raporu
./mvnw test jacoco:report

# Test raporlarını görüntüle
./mvnw test surefire-report:report-only

# Coverage raporunu görüntüle
./mvnw test jacoco:report jacoco:report-integration
```

### Test Konfigürasyonu

```bash
# Test'leri debug modunda çalıştır
./mvnw test -Dmaven.surefire.debug

# Test'leri verbose modda çalıştır
./mvnw test -Dmaven.surefire.useFile=false

# Test'leri belirli profile ile çalıştır
./mvnw test -Ptest

# Test'leri belirli environment ile çalıştır
./mvnw test -Dspring.profiles.active=test
```

### Integration Test Komutları

```bash
# Integration test'leri çalıştır
./mvnw verify

# Sadece integration test'leri
./mvnw integration-test

# Integration test'leri atla
./mvnw package -DskipITs

# Integration test'leri paralel çalıştır
./mvnw verify -Dparallel=classes -DthreadCount=4
```

---

## 📚 Dependency Yönetimi

### Dependency Komutları

```bash
# Dependency tree'yi göster
./mvnw dependency:tree

# Dependency tree'yi dosyaya yaz
./mvnw dependency:tree -DoutputFile=dependencies.txt

# Conflict'leri göster
./mvnw dependency:tree -Dverbose

# Belirli dependency'yi ara
./mvnw dependency:tree | grep spring-boot

# Dependency'leri analyze et
./mvnw dependency:analyze

# Unused dependency'leri bul
./mvnw dependency:analyze-only
```

### Dependency Ekleme/Çıkarma

```bash
# Dependency ekle
./mvnw dependency:get -Dartifact=groupId:artifactId:version

# Dependency'yi local repository'den kaldır
./mvnw dependency:purge-local-repository

# Dependency'yi download et
./mvnw dependency:resolve

# Dependency'yi copy et
./mvnw dependency:copy-dependencies
```

### Repository Komutları

```bash
# Remote repository'leri listele
./mvnw help:effective-settings | grep repository

# Local repository'yi temizle
./mvnw dependency:purge-local-repository

# Repository'den dependency'yi download et
./mvnw dependency:get -Dartifact=org.springframework.boot:spring-boot-starter-web:3.5.3
```

---

## 🔌 Plugin Komutları

### Spring Boot Plugin

```bash
# Spring Boot uygulamasını çalıştır
./mvnw spring-boot:run

# Spring Boot JAR oluştur
./mvnw spring-boot:repackage

# Spring Boot JAR'ını çalıştır
./mvnw spring-boot:run -Dspring-boot.run.jvmArguments="-Xmx512m"

# Spring Boot uygulamasını debug modunda çalıştır
./mvnw spring-boot:run -Dspring-boot.run.jvmArguments="-Xdebug -Xrunjdwp:transport=dt_socket,server=y,suspen
d=n,address=5005"

```

### Surefire Plugin (Test)

```bash
# Test'leri çalıştır
./mvnw surefire:test

# Test raporu oluştur
./mvnw surefire-report:report

# Test'leri belirli pattern ile çalıştır
./mvnw surefire:test -Dtest=*Test

# Test'leri paralel çalıştır
./mvnw surefire:test -Dparallel=classes -DthreadCount=4
```

### JaCoCo Plugin (Coverage)

```bash
# Coverage raporu oluştur
./mvnw jacoco:prepare-agent test jacoco:report

# Coverage raporunu görüntüle
./mvnw jacoco:report

# Coverage threshold kontrolü
./mvnw jacoco:check

# Coverage raporunu HTML formatında oluştur
./mvnw jacoco:report -Djacoco.destFile=target/jacoco.exec
```

### Docker Plugin

```bash
# Docker image build et
./mvnw docker:build

# Docker image push et
./mvnw docker:push

# Docker image tag et
./mvnw docker:tag

# Docker image remove et
./mvnw docker:remove
```

### Compiler Plugin

```bash
# Java source'ları compile et
./mvnw compiler:compile

# Test source'ları compile et
./mvnw compiler:testCompile

# Compiler ayarlarını göster
./mvnw help:effective-pom | grep compiler
```

---

## 🌍 Profiles ve Environment

### Profile Komutları

```bash
# Belirli profile ile çalıştır
./mvnw clean package -Ptest
./mvnw clean package -Pprod

# Birden fazla profile ile çalıştır
./mvnw clean package -Ptest,dev

# Profile listesini göster
./mvnw help:all-profiles

# Aktif profile'ları göster
./mvnw help:active-profiles
```

### Environment Variables

```bash
# Environment variable ile çalıştır
./mvnw clean package -Dspring.profiles.active=test

# System property ile çalıştır
./mvnw clean package -Dapp.environment=production

# JVM argument ile çalıştır
./mvnw clean package -Dmaven.test.jvmargs="-Xmx1024m"

# Multiple environment variables
./mvnw clean package -Dspring.profiles.active=test -Dapp.debug=true
```

### CEX Signature Service Özel Profiles

```bash
# Test environment
./mvnw clean package -Ptest -DskipTests

# Production environment
./mvnw clean package -Pprod -DskipTests

# Development environment
./mvnw clean package -Pdev -Dspring.profiles.active=dev

# Docker environment
./mvnw clean package -Pdocker -Dspring.profiles.active=docker
```

---

## 🛠️ Troubleshooting

### Yaygın Sorunlar ve Çözümleri

#### 1. Build Sorunları

```bash
# Clean ve rebuild
./mvnw clean compile

# Dependency'leri yeniden download et
./mvnw dependency:resolve -U

# Local repository'yi temizle
./mvnw dependency:purge-local-repository

# Force update
./mvnw clean package -U
```

#### 2. Test Sorunları

```bash
# Test'leri debug modunda çalıştır
./mvnw test -Dmaven.surefire.debug

# Test'leri verbose modda çalıştır
./mvnw test -Dmaven.surefire.useFile=false

# Test'leri tek tek çalıştır
./mvnw test -Dtest=*Test -DfailIfNoTests=false

# Test'leri atla
./mvnw package -DskipTests
```

#### 3. Dependency Sorunları

```bash
# Dependency tree'yi kontrol et
./mvnw dependency:tree

# Conflict'leri göster
./mvnw dependency:tree -Dverbose

# Dependency'leri analyze et
./mvnw dependency:analyze

# Unused dependency'leri bul
./mvnw dependency:analyze-only
```

#### 4. Memory Sorunları

```bash
# JVM heap size artır
./mvnw clean package -Xmx2048m

# JVM argument'leri ile çalıştır
./mvnw clean package -Dmaven.test.jvmargs="-Xmx1024m -XX:MaxPermSize=256m"

# Parallel build
./mvnw clean package -T 4

# Fork count artır
./mvnw test -DforkCount=2
```

### Debug Komutları

```bash
# Verbose output
./mvnw clean package -X

# Debug mode
./mvnw clean package -debug

# Quiet mode
./mvnw clean package -q

# Show effective POM
./mvnw help:effective-pom

# Show effective settings
./mvnw help:effective-settings
```

### CEX Signature Service Özel Sorunları

#### 1. Spring Boot Sorunları

```bash
# Spring Boot uygulamasını debug modunda çalıştır
./mvnw spring-boot:run -Dspring-boot.run.jvmArguments="-Xdebug -Xrunjdwp:transport=dt_socket,server=y,suspen
d=n,address=5005"


# Spring Boot JAR'ını oluştur
./mvnw clean package spring-boot:repackage

# Spring Boot uygulamasını belirli profile ile çalıştır
./mvnw spring-boot:run -Dspring-boot.run.profiles=test
```

#### 2. Test Environment Sorunları

```bash
# Test profile ile çalıştır
./mvnw clean package -Ptest

# Test environment variable ile çalıştır
./mvnw clean package -Dspring.profiles.active=test

# Test'leri Docker ile çalıştır
./mvnw clean package && docker compose -f docker/compose/compose.yaml --profile softhsm up -d
```

#### 3. Build Performance Sorunları

```bash
# Parallel build
./mvnw clean package -T 4

# Incremental build
./mvnw compile -Dmaven.compiler.useIncrementalCompilation=true

# Build cache kullan
./mvnw clean package -Dmaven.build.cache.enabled=true
```

---

## 📊 Best Practices

### 1. Build Optimizasyonu

```bash
# Parallel build kullan
./mvnw clean package -T 4

# Incremental compilation
./mvnw compile -Dmaven.compiler.useIncrementalCompilation=true

# Build cache kullan
./mvnw clean package -Dmaven.build.cache.enabled=true

# Dependency'leri cache'le
./mvnw dependency:resolve -Dclassifier=sources
```

### 2. Test Optimizasyonu

```bash
# Test'leri paralel çalıştır
./mvnw test -Dparallel=classes -DthreadCount=4

# Test'leri fork ile çalıştır
./mvnw test -DforkCount=2 -DreuseForks=false

# Test'leri belirli sürede çalıştır
./mvnw test -DforkCount=1 -DreuseForks=false

# Test'leri belirli pattern ile çalıştır
./mvnw test -Dtest=*ServiceTest
```

### 3. Dependency Yönetimi

```bash
# Dependency tree'yi düzenli kontrol et
./mvnw dependency:tree

# Unused dependency'leri temizle
./mvnw dependency:analyze-only

# Dependency conflict'leri çöz
./mvnw dependency:tree -Dverbose

# Dependency'leri güncelle
./mvnw versions:display-dependency-updates
```

### 4. Security

```bash
# Güvenlik açıklarını kontrol et
./mvnw org.owasp:dependency-check-maven:check

# Dependency'leri audit et
./mvnw org.sonatype.ossindex.maven:ossindex-maven-plugin:audit

# Vulnerability scan
./mvnw com.redhat.victims:victims-audit:check
```

---

## 📝 Hızlı Referans

### En Sık Kullanılan Komutlar

```bash
# Temel build (test'leri atla)
./mvnw clean package -DskipTests

# Test'lerle birlikte build
./mvnw clean package

# Spring Boot uygulamasını çalıştır
./mvnw spring-boot:run

# Test'leri çalıştır
./mvnw test

# Dependency tree'yi göster
./mvnw dependency:tree

# Proje versiyonunu göster
./mvnw help:evaluate -Dexpression=project.version -q -DforceStdout
```

### CEX Signature Service Özel Komutları

```bash
# Test environment build
./mvnw clean package -Ptest -DskipTests

# Production environment build
./mvnw clean package -Pprod -DskipTests

# Spring Boot JAR oluştur
./mvnw clean package spring-boot:repackage

# Docker ile build
./mvnw clean package && docker compose -f docker/compose/compose.yaml --profile softhsm up -d

# Test scriptlerini çalıştır
./mvnw clean package -DskipTests && ./scripts/testing/test-comprehensive.sh
```

### Debug Komutları

```bash
# Verbose output
./mvnw clean package -X

# Debug mode
./mvnw clean package -debug

# Show effective POM
./mvnw help:effective-pom

# Show effective settings
./mvnw help:effective-settings
```

---

## 🎯 Performance Tips

### 1. Build Performance

```bash
# Parallel build
./mvnw clean package -T 4

# Incremental compilation
./mvnw compile -Dmaven.compiler.useIncrementalCompilation=true

# Build cache
./mvnw clean package -Dmaven.build.cache.enabled=true

# Offline mode (local repository kullan)
./mvnw clean package -o
```

### 2. Test Performance

```bash
# Parallel test execution
./mvnw test -Dparallel=classes -DthreadCount=4

# Fork test execution
./mvnw test -DforkCount=2 -DreuseForks=false

# Test timeout
./mvnw test -Dmaven.test.timeout=300

# Test memory
./mvnw test -Dmaven.test.jvmargs="-Xmx1024m"
```

### 3. Memory Optimization

```bash
# JVM heap size
./mvnw clean package -Xmx2048m

# JVM arguments
./mvnw clean package -Dmaven.test.jvmargs="-Xmx1024m -XX:MaxPermSize=256m"

# GC optimization
./mvnw clean package -Dmaven.test.jvmargs="-Xmx1024m -XX:+UseG1GC"
```

---

## 🔄 CI/CD Integration

### GitHub Actions

```yaml
# Example GitHub Actions workflow
- name: Build with Maven
  run: |
    ./mvnw clean package -DskipTests
    ./mvnw test
    ./mvnw spring-boot:repackage
```

### Jenkins Pipeline

```groovy
// Example Jenkins pipeline
pipeline {
    agent any
    stages {
        stage('Build') {
            steps {
                sh './mvnw clean package -DskipTests'
            }
        }
        stage('Test') {
            steps {
                sh './mvnw test'
            }
        }
        stage('Package') {
            steps {
                sh './mvnw spring-boot:repackage'
            }
        }
    }
}
```

### Docker Integration

```bash
# Build and run with Docker
./mvnw clean package -DskipTests && docker compose -f docker/compose/compose.yaml --profile softhsm up -d

# Build Docker image
./mvnw clean package -DskipTests && docker build -t cex-signature-service:latest .

# Run tests in Docker
./mvnw clean package && docker run --rm -v $(pwd):/app -w /app maven:3.8-openjdk-17 mvn test
```

---

**Son Güncelleme**: 2025-07-19  
**Versiyon**: 1.0.0  
**Durum**: ✅ **Production Ready**

