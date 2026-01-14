#!/usr/bin/env bash
# Kullanım:
#   bash scripts/deployment/install.sh --profile <softhsm|cex> [opsiyonlar]
# Örnek:
#   bash scripts/deployment/install.sh --profile softhsm --bundle-dir .
set -euo pipefail

# Air-gapped installer
# - Detects host architecture
# - Loads prebuilt images from images/<arch>/ if present
# - Validates artifacts/<arch>/ jar availability
# - Starts the stack for the requested profile without rebuilding

usage() {
  cat <<'USAGE'
Usage:
  install.sh --profile <softhsm|cex> [options]

Options:
  --bundle-dir <path>        Airgap bundle root (default: current directory)
  --port <hostPort>          Expose app on given host port (default: 8080)
  --no-load-images           Skip docker load (assume tags exist locally)

  # PKCS#11 (cex)
  --lib-mount <host:container>  Bind mount PKCS#11 .so into container (ro)
  --pkcs11-lib <containerPath>  PKCS11_LIBRARY_PATH inside container
  --slot <n>                    PKCS11 slot (default: 0)
  --token-label <label>         PKCS11 token label
  --pin <pin>                   PKCS11 user pin

Examples:
  # SoftHSM profile (uses compose.airgap.yaml)
  ./install.sh --profile softhsm --bundle-dir /path/to/airgap_bundle

  # CEX (mount libica if needed)
  ./install.sh --profile cex --bundle-dir . \
    --lib-mount /usr/lib/ica/libica.so:/usr/lib/ica/libica.so \
    --pkcs11-lib /usr/lib/ica/libica.so --pin 1234 --token-label CEX_TOKEN
USAGE
}

detect_arch() {
  local m
  m="$(uname -m)"
  case "$m" in
    x86_64|amd64) echo "amd64" ;;
    aarch64|arm64) echo "arm64" ;;
    s390x) echo "s390x" ;;
    ppc64le) echo "ppc64le" ;;
    armv7l|armv7) echo "armv7" ;;
    *) echo "$m" ;;
  esac
}

# Defaults
PROFILE=""
BUNDLE_DIR="$(pwd)"
APP_PORT="8080"
NO_LOAD_IMAGES="0"
PKCS11_LIB=""
LIB_MOUNT=""
CONFIG_MOUNT=""
PKCS11_SLOT="0"
PKCS11_TOKEN_LABEL=""
PKCS11_PIN=""

while [[ $# -gt 0 ]]; do
  case "$1" in
    --profile) PROFILE="${2:-}"; shift 2 ;;
    --bundle-dir) BUNDLE_DIR="${2:-}"; shift 2 ;;
    --port) APP_PORT="${2:-}"; shift 2 ;;
    --no-load-images) NO_LOAD_IMAGES="1"; shift ;;
    --lib-mount) LIB_MOUNT="${2:-}"; shift 2 ;;
    --pkcs11-lib) PKCS11_LIB="${2:-}"; shift 2 ;;
    --config-mount) CONFIG_MOUNT="${2:-}"; shift 2 ;;
    --slot) PKCS11_SLOT="${2:-}"; shift 2 ;;
    --token-label) PKCS11_TOKEN_LABEL="${2:-}"; shift 2 ;;
    --pin) PKCS11_PIN="${2:-}"; shift 2 ;;
    -h|--help) usage; exit 0 ;;
    *) echo "Unknown argument: $1" >&2; usage; exit 1 ;;
  esac
done

if [[ -z "$PROFILE" ]]; then
  echo "[ERROR] --profile is required" >&2
  usage
  exit 1
fi

case "$PROFILE" in
  softhsm|cex) ;;
  *) echo "[ERROR] Unsupported profile: $PROFILE (expected: softhsm|cex)" >&2; exit 1 ;;
esac

if [[ ! -f "$BUNDLE_DIR/compose/compose.airgap.yaml" ]]; then
  echo "[ERROR] compose.airgap.yaml not found under: $BUNDLE_DIR/compose" >&2
  exit 1
fi

ARCH="$(detect_arch)"
IMAGES_DIR="$BUNDLE_DIR/images/$ARCH"
ARTIFACTS_DIR="$BUNDLE_DIR/artifacts/$ARCH"

echo "[+] Airgap install"
echo "    bundle-dir: $BUNDLE_DIR"
echo "    arch:       $ARCH"
echo "    profile:    $PROFILE"

if [[ ! -d "$IMAGES_DIR" ]]; then
  echo "[ERROR] Images directory not found for arch '$ARCH': $IMAGES_DIR" >&2
  exit 1
fi

JAR_PATH="$ARTIFACTS_DIR/cex-signature-service.jar"
if [[ -f "$JAR_PATH" ]]; then
  echo "    jar:        found ($JAR_PATH)"
else
  echo "    jar:        NOT FOUND ($JAR_PATH) — proceeding (jar not required to run prebuilt images)"
fi

need_img() {
  local tarname="$1"; shift
  local taghint="$1"; shift || true
  if [[ "$NO_LOAD_IMAGES" == "1" ]]; then
    return 0
  fi
  if [[ -n "$taghint" ]]; then
    if docker image inspect "$taghint" >/dev/null 2>&1; then
      echo "    image: $taghint already present"
      return 0
    fi
  fi
  if [[ -f "$IMAGES_DIR/$tarname" ]]; then
    echo "    loading: $IMAGES_DIR/$tarname"
    docker load -i "$IMAGES_DIR/$tarname"
  else
    echo "[ERROR] Required image tar not found: $IMAGES_DIR/$tarname" >&2
    exit 1
  fi
}

# Load required images
case "$PROFILE" in
  softhsm)
    need_img "cex-signature-service-airgap.tar" "cex-signature-service:airgap"
    need_img "cex-softhsm-airgap.tar" "cex-softhsm:airgap"
    ;;
  cex)
    need_img "cex-signature-service-airgap.tar" "cex-signature-service:airgap"
    ;;
esac

compose_up_soft() {
  echo "[+] Starting SoftHSM stack via compose.airgap.yaml"
  ( cd "$BUNDLE_DIR" && docker compose -f compose/compose.airgap.yaml up -d )
}

compose_up_single() {
  local spring_profile="$1"
  local tmpc
  tmpc="$(mktemp -t cex_install_compose.XXXXXX.yaml)"
  trap 'rm -f "$tmpc"' EXIT

  echo "[+] Generating compose for single-service deployment ($spring_profile)"

  # volumes section (optional) for PKCS#11 library
  local volumes_yaml=""
  if [[ -n "$LIB_MOUNT" ]]; then
    volumes_yaml=$(cat <<VOL
      - $LIB_MOUNT:ro
VOL
)
  fi
  if [[ -n "$CONFIG_MOUNT" ]]; then
    volumes_yaml+=$(cat <<VOL
      - $CONFIG_MOUNT:ro
VOL
)
  fi

  cat >"$tmpc" <<EOF
services:
  cex-signature-service:
    image: cex-signature-service:airgap
    container_name: cex-signature-service
    environment:
      - SPRING_PROFILES_ACTIVE=$spring_profile
      - APP_DB_ENABLED=true
      - SPRING_DATASOURCE_URL=jdbc:sqlite:/root/.cex-signature/cex_signature.db
      - SPRING_DATASOURCE_USERNAME=
      - SPRING_DATASOURCE_PASSWORD=
      - SPRING_DATASOURCE_DRIVER_CLASS_NAME=org.sqlite.JDBC
      - PKCS11_LIBRARY_PATH=${PKCS11_LIB}
      - PKCS11_SLOT=${PKCS11_SLOT}
      - PKCS11_TOKEN_LABEL=${PKCS11_TOKEN_LABEL}
      - PKCS11_PIN=${PKCS11_PIN}
      - LOG_LEVEL=
      - APP_TEST_MODE=false
    ports:
      - "${APP_PORT}:8080"
    $( [[ -n "$volumes_yaml" ]] && echo "volumes:" || true )
$( [[ -n "$volumes_yaml" ]] && echo "$volumes_yaml" || true )
EOF

  docker compose -f "$tmpc" up -d
}

case "$PROFILE" in
  softhsm)
    compose_up_soft
    ;;
  cex)
    if [[ -z "$PKCS11_LIB" ]]; then
      echo "[WARN] --pkcs11-lib not set; container may not find CEX library."
    fi
    compose_up_single "cex"
    ;;
esac

echo "[OK] Stack started. Health check: curl -s http://localhost:${APP_PORT}/api/v1/health | jq ."

#!/bin/bash

# CEX Signature Service Production Deployment Script
# This script deploys the application in production mode

set -e

echo "🚀 CEX Signature Service Production Deployment"
echo "=============================================="

# Colors for output
RED='\033[0;31m'
GREEN='\033[0;32m'
YELLOW='\033[1;33m'
NC='\033[0m' # No Color

# Function to print colored output
print_status() {
    local status=$1
    local message=$2
    if [ "$status" = "SUCCESS" ]; then
        echo -e "${GREEN}✅ $message${NC}"
    elif [ "$status" = "ERROR" ]; then
        echo -e "${RED}❌ $message${NC}"
    elif [ "$status" = "WARNING" ]; then
        echo -e "${YELLOW}⚠️  $message${NC}"
    else
        echo "ℹ️  $message"
    fi
}

# Check if Docker and Docker Compose are installed
echo ""
echo "1. Checking prerequisites..."
if ! command -v docker &> /dev/null; then
    print_status "ERROR" "Docker is not installed"
    exit 1
fi

if ! command -v docker-compose &> /dev/null; then
    print_status "ERROR" "Docker Compose is not installed"
    exit 1
fi

print_status "SUCCESS" "Docker and Docker Compose are available"

# Check if .env file exists, create if not
echo ""
echo "2. Checking environment configuration..."
if [ ! -f ".env" ]; then
    print_status "WARNING" ".env file not found, creating from template"
    if [ -f "docker/env/env.cex-example" ]; then
        cp docker/env/env.cex-example .env
        print_status "SUCCESS" ".env file created from template. Please update with secure passwords"
    else
        print_status "ERROR" "Template file docker/env/env.cex-example not found"
        exit 1
    fi
else
    print_status "SUCCESS" ".env file found"
fi

# Build the application
echo ""
echo "3. Building application..."
if ./mvnw clean package -DskipTests; then
    print_status "SUCCESS" "Application built successfully"
else
    print_status "ERROR" "Application build failed"
    exit 1
fi

# Stop existing containers
echo ""
echo "4. Stopping existing containers..."
docker-compose -f docker/compose/compose.prod.yaml --env-file .env down --remove-orphans
print_status "SUCCESS" "Existing containers stopped"

# Start production services
echo ""
echo "5. Starting production services..."
docker-compose -f docker/compose/compose.prod.yaml --env-file .env up -d
print_status "SUCCESS" "Production services started"

# Wait for services to be ready
echo ""
echo "6. Waiting for services to be ready..."
sleep 30

# Check service health
echo ""
echo "7. Checking service health..."

# SQLite is embedded; no external DB health check required
print_status "SUCCESS" "SQLite embedded DB configured"

# Check SoftHSM
if docker exec cex-softhsm-prod softhsm2-util --show-slots &> /dev/null; then
    print_status "SUCCESS" "SoftHSM is ready"
else
    print_status "ERROR" "SoftHSM is not ready"
    exit 1
fi

# Check application health
if curl -f http://localhost:8080/actuator/health &> /dev/null; then
    print_status "SUCCESS" "Application is healthy"
else
    print_status "ERROR" "Application health check failed"
    exit 1
fi

# Run tests
echo ""
echo "8. Running production tests..."
if ./test-api.sh; then
    print_status "SUCCESS" "Production tests passed"
else
    print_status "ERROR" "Production tests failed"
    exit 1
fi

echo ""
echo "🎉 Production deployment completed successfully!"
echo ""
echo "📊 Service Status:"
echo "  - Application: http://localhost:8080"
echo "  - Health Check: http://localhost:8080/actuator/health"
# SQLite is embedded; DB port not exposed
echo "  - SoftHSM: localhost:8081"
echo ""
echo "🔐 Default Credentials:"
echo "  - Admin Username: admin"
echo "  - Admin Password: (check .env file)"
echo ""
echo "📝 Next Steps:"
echo "  1. Update passwords in .env file"
echo "  2. Configure SSL/TLS certificates"
echo "  3. Set up monitoring and logging"
echo "  4. Configure backup procedures"

echo "🛡️  Security Notes:"
echo "  - Change default passwords immediately"
echo "  - Enable HTTPS in production"
echo "  - Configure firewall rules"
echo "  - Set up proper logging and monitoring" 