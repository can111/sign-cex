#!/usr/bin/env bash
# Kullanım:
#   bash scripts/deployment/package-airgap.sh
# Örnek:
#   bash scripts/deployment/package-airgap.sh
set -euo pipefail

# Air-gapped bundle packager for CEX Signature Service
# - Builds Java artifact
# - Builds required Docker images
# - Exports images to .tar files
# - Assembles compose + configs into a single .zip bundle

ROOT_DIR="$(cd "$(dirname "${BASH_SOURCE[0]}")"/../.. && pwd)"
TS="$(date +%Y%m%d_%H%M%S)"
OUT_DIR="${ROOT_DIR}/dist/airgap_${TS}"
IMG_DIR="${OUT_DIR}/images"
CFG_DIR="${OUT_DIR}/configs"
COMPOSE_DIR="${OUT_DIR}/compose"
ENV_DIR="${OUT_DIR}/env"
SRC_DIR="${OUT_DIR}/source"
ART_DIR="${OUT_DIR}/artifacts"
SCRIPTS_DIR="${OUT_DIR}/scripts/deployment"

# Normalize host architecture to Docker arch naming
detect_arch() {
  local m
  m="$(uname -m)"
  case "$m" in
    x86_64|amd64)
      echo "amd64" ;;
    aarch64|arm64)
      echo "arm64" ;;
    s390x)
      echo "s390x" ;;
    ppc64le)
      echo "ppc64le" ;;
    armv7l|armv7)
      echo "armv7" ;;
    *)
      echo "$m" ;;
  esac
}
ARCH="$(detect_arch)"
IMG_DIR_ARCH="${IMG_DIR}/${ARCH}"
ART_DIR_ARCH="${ART_DIR}/${ARCH}"

# Image tags for airgap use
APP_IMAGE_TAG="cex-signature-service:airgap"
HSM_IMAGE_TAG="cex-softhsm:airgap"
CEX_DIR_IMAGE_TAG="cex-signature-service:airgap-cex-ubi"

echo "[+] Output: ${OUT_DIR} (arch: ${ARCH})"
mkdir -p "${OUT_DIR}" "${IMG_DIR_ARCH}" "${CFG_DIR}" "${COMPOSE_DIR}" "${ENV_DIR}" "${SRC_DIR}" "${ART_DIR_ARCH}" "${SCRIPTS_DIR}"

echo "[1/6] Building Java artifact (jar) with JDK 17"
cd "${ROOT_DIR}"
# Detect host Java version
JAVA_VER_STR=$(java -version 2>&1 | head -n1 || true)
if echo "$JAVA_VER_STR" | grep -q '"17\.'; then
  echo "    Detected host Java 17 -> using host Maven wrapper"
  ./mvnw -q -DskipTests package
else
  echo "    Host Java is not 17 (found: $JAVA_VER_STR). Building via Docker (maven:3.9.9-eclipse-temurin-17)"
  docker run --rm -v "${ROOT_DIR}":/workspace -w /workspace \
    maven:3.9.9-eclipse-temurin-17 mvn -q -DskipTests package
fi
# Copy jar to artifacts/<arch>
JAR_PATH="${ROOT_DIR}/target/cex-signature-service-0.0.1-SNAPSHOT.jar"
if [ -f "$JAR_PATH" ]; then
  cp -v "$JAR_PATH" "${ART_DIR_ARCH}/cex-signature-service.jar" >/dev/null
else
  echo "[WARN] JAR not found at $JAR_PATH"
fi

echo "[2/6] Building Docker images"
# SoftHSM helper image (used only for softhsm profile)
docker build -q -t "${HSM_IMAGE_TAG}" -f docker/Dockerfile.hsm .
# Application image (runtime)
docker build -q -t "${APP_IMAGE_TAG}" -f docker/Dockerfile .
# CEX-specific runtime image
docker build -q -t "${APP_IMAGE_TAG}-cex" -f docker/Dockerfile.cex .
# CEX UBI-based runtime image (docker/cex/Dockerfile)
docker build -q -t "${CEX_DIR_IMAGE_TAG}" -f docker/cex/Dockerfile .

echo "[3/6] Ensuring third-party runtime images are present (none required)"

echo "[4/6] Exporting images to ${IMG_DIR_ARCH}"
docker save -o "${IMG_DIR_ARCH}/cex-signature-service-airgap.tar" "${APP_IMAGE_TAG}"
docker save -o "${IMG_DIR_ARCH}/cex-signature-service-airgap-cex.tar" "${APP_IMAGE_TAG}-cex"
docker save -o "${IMG_DIR_ARCH}/cex-signature-service-airgap-cex-ubi.tar" "${CEX_DIR_IMAGE_TAG}"
docker save -o "${IMG_DIR_ARCH}/cex-softhsm-airgap.tar" "${HSM_IMAGE_TAG}"

echo "[5/6] Collecting compose files and configs"
# Base compose (source of truth)
cp -v docker/compose/compose.yaml "${COMPOSE_DIR}/compose.source.yaml" >/dev/null

# Airgap-ready compose (uses prebuilt images instead of build)
cat > "${COMPOSE_DIR}/compose.airgap.yaml" <<'YAML'
services:
  cex-signature-service:
    image: cex-signature-service:airgap-cex
    container_name: cex-signature-service
    privileged: true
    devices:
      - "/dev/z90crypt:/dev/z90crypt"
    env_file:
      - ../env/compose.env
    environment:
      - SPRING_PROFILES_ACTIVE=${SPRING_PROFILES_ACTIVE:-cex}
      - APP_DB_ENABLED=${APP_DB_ENABLED:-false}
      - PKCS11_LIBRARY_PATH=${PKCS11_LIBRARY_PATH:-/lib/s390x-linux-gnu/libopencryptoki.so.0}
      - PKCS11_SLOT=${PKCS11_SLOT:-0}
      - PKCS11_TOKEN_LABEL=${PKCS11_TOKEN_LABEL:-CEX_TOKEN}
      - PKCS11_PIN=${PKCS11_PIN:-}
    volumes:
      - "/etc/opencryptoki:/etc/opencryptoki:ro"
      - "/var/lib/opencryptoki:/var/lib/opencryptoki"
    ports:
      - "8080:8080"
YAML

# Configs needed at runtime
cp -v config/pkcs11/softhsm2.conf "${CFG_DIR}/softhsm2.conf" >/dev/null

# Include openCryptoki configs from host paths used in docker compose mounts
# Allow overrides via env vars OPENCRYPTOKI_CONF_SRC and EP11TOK_CONF_SRC
OPENCRYPTOKI_CONF_SRC="${OPENCRYPTOKI_CONF_SRC:-/etc/opencryptoki/opencryptoki.conf}"
EP11TOK_CONF_SRC="${EP11TOK_CONF_SRC:-/etc/opencryptoki/ep11tok.conf}"

if [ -f "$OPENCRYPTOKI_CONF_SRC" ]; then
  echo "[+] including: $OPENCRYPTOKI_CONF_SRC -> ${CFG_DIR}/opencryptoki.conf"
  cp -v "$OPENCRYPTOKI_CONF_SRC" "${CFG_DIR}/opencryptoki.conf" >/dev/null
else
  echo "[WARN] $OPENCRYPTOKI_CONF_SRC not found on host; skipping"
fi

if [ -f "$EP11TOK_CONF_SRC" ]; then
  echo "[+] including: $EP11TOK_CONF_SRC -> ${CFG_DIR}/ep11tok.conf"
  cp -v "$EP11TOK_CONF_SRC" "${CFG_DIR}/ep11tok.conf" >/dev/null
else
  echo "[WARN] $EP11TOK_CONF_SRC not found on host; skipping"
fi

# Env files: collect envs under docker/env
echo "[5.x/6] Collecting env files from docker/env"
cp -v docker/env/*.env "${ENV_DIR}/" >/devnull 2>&1 || true

# Compose env (defaults for SoftHSM profile)
cat > "${ENV_DIR}/compose.env" <<'ENV'
# ---- Spring profile (CEX only) ----
SPRING_PROFILES_ACTIVE=cex
APP_DB_ENABLED=false

# ---- PKCS#11 (CEX/opencryptoki) ----
PKCS11_LIBRARY_PATH=/lib/s390x-linux-gnu/libopencryptoki.so.0
PKCS11_SLOT=4
PKCS11_TOKEN_LABEL=AKBANKTOKEN
PKCS11_PIN=1234

# ---- App ----
LOG_LEVEL=INFO
APP_TEST_MODE=false
ENV

# Source code bundle for re-build on different architectures
echo "[5.1/6] Collecting source code (for multi-arch rebuilds)"
cd "${ROOT_DIR}"
tar --exclude-vcs \
    --exclude='target' \
    --exclude='dist' \
    --exclude='.idea' \
    --exclude='.gitignore' \
    -cf - pom.xml mvnw mvnw.cmd src docker config docs scripts README.md | tar -xf - -C "${SRC_DIR}"

# (load-images.sh removed; install.sh handles image loading)

# Deployment scripts
echo "[5.2/6] Collecting deployment scripts"
cp -v "${ROOT_DIR}/scripts/deployment/airgap-install.sh" "${SCRIPTS_DIR}/airgap-install.sh" >/dev/null || true
cp -v "${ROOT_DIR}/scripts/deployment/airgap-install-cex.sh" "${SCRIPTS_DIR}/airgap-install-cex.sh" >/dev/null || true
cp -v "${ROOT_DIR}/scripts/deployment/package-airgap.sh" "${SCRIPTS_DIR}/package-airgap.sh" >/dev/null || true
chmod +x "${SCRIPTS_DIR}/airgap-install.sh" "${SCRIPTS_DIR}/airgap-install-cex.sh" "${SCRIPTS_DIR}/package-airgap.sh" || true

cat > "${OUT_DIR}/README-AIRGAP.md" <<'MD'
# CEX Signature Service - Air-gapped Bundle

## İçerik
- images/<arch>/: Gerekli Docker imajları (.tar) mimariye göre klasörlenmiş (ör. amd64, arm64, s390x)
- compose/compose.airgap.yaml: Airgap için hazır compose
- configs/softhsm2.conf: SoftHSM konfigürasyonu
- env/: Env dosyaları (docker/env altındaki mevcut *.env dosyaları ve compose.env)
- source/: Uygulama kaynak kodu (farklı mimariler için yeniden build edebilmek üzere)
- scripts/deployment/: install.sh ve package-airgap.sh (airgapped kurulum yardımcıları)

## Kurulum Adımları (Air-gapped)
1) install.sh ile profili seçerek başlatın (gerekli imajlar otomatik yüklenir):
   bash scripts/deployment/install.sh --profile softhsm --bundle-dir .

2) Sağlık kontrolü:
   curl -s http://localhost:8080/api/v1/health | jq .

## Profiller
- SoftHSM: compose.airgap.yaml varsayılan olarak `test` profilini kullanır ve DB açıktır.
- CEX: `env/compose.env` içindeki PKCS11_* değerlerini düzenleyin. DB gerekliyse uygun şekilde ekleyin.

## Air-gapped ortamda yeniden build (multi-arch)
1) Host'unuzda gerekli tool'lar:
   - JDK 17, Maven
   - Docker (hedef mimariye uygun builder)

2) Kaynak klasöre gidin ve jar üretin:
   cd source
   ./mvnw -DskipTests package

3) Docker imajını build edin (runtime Dockerfile kullanarak):
   docker build -t cex-signature-service:airgap -f docker/Dockerfile .

4) SoftHSM helper imajı gerekiyorsa:
   docker build -t cex-softhsm:airgap -f docker/Dockerfile.hsm .

5) Compose ile başlatın (env/compose.env değerlerini kontrol edin).

## Hızlı Başlangıç Komutları

### Profillere göre başlatma (install.sh ile)
- SoftHSM:
```bash
bash scripts/deployment/install.sh --profile softhsm --bundle-dir .
```

- CEX:
```bash
bash scripts/deployment/install.sh --profile cex --bundle-dir . \
  --lib-mount /usr/lib/ica/libica.so:/usr/lib/ica/libica.so \
  --pkcs11-lib /usr/lib/ica/libica.so \
  --pin 1234 --token-label CEX_TOKEN
```

### Sağlık kontrolü
```bash
curl -s http://localhost:8080/api/v1/health | jq .
```

### 4) Örnek iş akışı
- Anahtar üret:
```bash
LABEL=test_$(date +%s)
curl -s -X POST http://localhost:8080/api/v1/keys/generate \
  -H 'Content-Type: application/json' \
  -d "{\"curve\":\"secp256r1\",\"keyLabel\":\"$LABEL\"}" | jq .
```

- String imzala:
```bash
curl -s -X POST http://localhost:8080/api/v1/sign/string \
  -H 'Content-Type: application/json' \
  -d "{\"keyLabel\":\"$LABEL\",\"payload\":\"hello world\"}" | jq .
```

- JSON payload imzala:
```bash
curl -s -X POST http://localhost:8080/api/v1/sign/payload \
  -H 'Content-Type: application/json' \
  -d "{\"keyLabel\":\"$LABEL\",\"payload\":{\"a\":1,\"b\":2}}" | jq .
```

- Doğrula (örnek: sign/string yanıtından verileri kullan):
```bash
RESP=$(curl -s -X POST http://localhost:8080/api/v1/sign/string \
  -H 'Content-Type: application/json' \
  -d "{\"keyLabel\":\"$LABEL\",\"payload\":\"hello\"}")
PUB=$(echo "$RESP" | jq -r .publicKey)
SIG=$(echo "$RESP" | jq -r .signature)
PAY=$(echo "$RESP" | jq -r .payload)
curl -s -X POST http://localhost:8080/api/v1/verify \
  -H 'Content-Type: application/json' \
  -d "{\"publicKey\":\"$PUB\",\"payload\":\"$PAY\",\"signature\":\"$SIG\"}" | jq .
```

### 5) Temizlik
- SoftHSM compose ile:
```bash
docker compose -f compose/compose.airgap.yaml down -v
```
- Tek servis kurulumu (cex):
```bash
docker rm -f cex-signature-service || true
```
MD

echo "[6/6] Creating zip archive"
cd "${OUT_DIR}/.."
ZIP_NAME="$(basename "${OUT_DIR}").zip"
zip -qr "${ZIP_NAME}" "$(basename "${OUT_DIR}")"
echo "[DONE] Bundle: ${OUT_DIR}/../${ZIP_NAME}"


