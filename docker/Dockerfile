ARG RUNTIME_IMAGE=eclipse-temurin:17-jdk-jammy
# ==== Base: Java 17 (Temurin) ====
FROM maven:3.9.9-eclipse-temurin-17 AS builder

WORKDIR /workspace

# Only copy pom first to leverage Docker layer cache
COPY pom.xml ./

RUN mvn -q -e -DskipTests dependency:go-offline

# Copy the rest of the sources and build
COPY src ./src
RUN mvn -q -DskipTests package

# ==== Runtime Image ====
FROM ${RUNTIME_IMAGE}

# ---- Sistem paketleri (SoftHSM dahil) ----
RUN set -eux; \
    apt-get update; \
    apt-get install -y --no-install-recommends curl jq ca-certificates softhsm2 libsofthsm2 opensc; \
    rm -rf /var/lib/apt/lists/*

# ---- SoftHSM2 config ve token dizini ----
RUN mkdir -p /var/lib/softhsm/tokens && \
    echo "directories.tokendir = /var/lib/softhsm/tokens" > /etc/softhsm/softhsm2.conf

# ---- Token init (idempotent) ----
RUN softhsm2-util --init-token --free --label CEX_TOKEN --so-pin 0000 --pin 1234 || true

# ---- Çalışma dizini ve app ----
WORKDIR /app

# JAR'ı builder aşamasından kopyala
COPY --from=builder /workspace/target/cex-signature-service-0.0.1-SNAPSHOT.jar /app/app.jar

# (Opsiyonel) prod properties ve scriptler
COPY scripts/ /app/scripts/

# ---- PKCS#11 ortam değişkenleri run-time'da compose/env_file ile verilir ----

# ---- Hızlı doğrulama için build-time Java sürümü (debug) ----
RUN java -version

# ---- Uygulama portu ve healthcheck ----
EXPOSE 8080
HEALTHCHECK --interval=30s --timeout=10s --start-period=60s --retries=3 \
  CMD curl -fsS http://localhost:8080/actuator/health || exit 1

# ---- ENTRYPOINT: PKCS#11 modül bayrakları burada! ----
#  - --add-exports jdk.crypto.cryptoki/sun.security.pkcs11=ALL-UNNAMED
#  - --add-modules jdk.crypto.cryptoki
ENTRYPOINT java \
  --add-exports=jdk.crypto.cryptoki/sun.security.pkcs11=ALL-UNNAMED \
  --add-modules=jdk.crypto.cryptoki \
  -jar /app/app.jar
