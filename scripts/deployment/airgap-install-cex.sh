#!/usr/bin/env bash
# Air-gapped install script for CEX-only deployment
# - Detects container engine (docker or podman)
# - Loads prebuilt CEX image from bundle
# - Starts single service with a generated compose (no profiles)

set -euo pipefail

usage() {
  cat <<'USAGE'
Usage:
  airgap-install-cex.sh --bundle-dir <path> [--port 8080] [--no-load-images]
                        [--pkcs11-lib <containerPath>] [--slot <n>] \
                        [--token-label <label>] [--pin <pin>] \
                        [--init-token] [--so-pin <pin>]

Options:
  --bundle-dir <path>   Airgap bundle root (dist/airgap_*/)
  --port <hostPort>     Expose app on given host port (default: 8080)
  --no-load-images      Skip image load (assume tags exist locally)
  --pkcs11-lib <path>   PKCS11_LIBRARY_PATH inside container (e.g. /lib/s390x-linux-gnu/libopencryptoki.so.0)
  --slot <n>            PKCS11 slot index or id (default: 0)
  --token-label <lbl>   PKCS11 token label
  --pin <pin>           PKCS11 user PIN
  --init-token          Run one-time token initialization before start
  --so-pin <pin>        Security Officer PIN (required with --init-token)
USAGE
}

detect_arch() {
  local m; m="$(uname -m)"
  case "$m" in
    x86_64|amd64) echo "amd64" ;;
    aarch64|arm64) echo "arm64" ;;
    s390x) echo "s390x" ;;
    ppc64le) echo "ppc64le" ;;
    armv7l|armv7) echo "armv7" ;;
    *) echo "$m" ;;
  esac
}

detect_engine() {
  if command -v podman-compose >/dev/null 2>&1; then
    echo "podman"; return 0
  fi
  if command -v docker >/dev/null 2>&1; then
    if docker compose version >/dev/null 2>&1; then
      echo "docker"; return 0
    fi
  fi
  echo ""; return 1
}

ENGINE=""; BUNDLE_DIR=""; APP_PORT="8080"; NO_LOAD="0"
PKCS11_LIB=""; PKCS11_SLOT="0"; PKCS11_TOKEN_LABEL=""; PKCS11_PIN=""
INIT_TOKEN="0"; PKCS11_SO_PIN=""

while [[ $# -gt 0 ]]; do
  case "$1" in
    --bundle-dir) BUNDLE_DIR="${2:-}"; shift 2 ;;
    --port) APP_PORT="${2:-}"; shift 2 ;;
    --no-load-images) NO_LOAD="1"; shift ;;
    --pkcs11-lib) PKCS11_LIB="${2:-}"; shift 2 ;;
    --slot) PKCS11_SLOT="${2:-}"; shift 2 ;;
    --token-label) PKCS11_TOKEN_LABEL="${2:-}"; shift 2 ;;
    --pin) PKCS11_PIN="${2:-}"; shift 2 ;;
    --init-token) INIT_TOKEN="1"; shift ;;
    --so-pin) PKCS11_SO_PIN="${2:-}"; shift 2 ;;
    -h|--help) usage; exit 0 ;;
    *) echo "Unknown arg: $1" >&2; usage; exit 1 ;;
  esac
done

if [[ -z "$BUNDLE_DIR" ]]; then
  echo "[ERROR] --bundle-dir is required" >&2; usage; exit 1
fi

ENGINE="$(detect_engine || true)"
if [[ -z "$ENGINE" ]]; then
  echo "[ERROR] Neither podman-compose nor docker compose found" >&2; exit 1
fi

ARCH="$(detect_arch)"
IMG_DIR="$BUNDLE_DIR/images/$ARCH"
IMG_TAR_CEX="$IMG_DIR/cex-signature-service-airgap-cex.tar"

echo "[+] CEX Airgap install"
echo "    engine:     $ENGINE"
echo "    bundle-dir: $BUNDLE_DIR"
echo "    arch:       $ARCH"
echo "    image tar:  $IMG_TAR_CEX"

if [[ "$NO_LOAD" != "1" ]]; then
  if [[ ! -f "$IMG_TAR_CEX" ]]; then
    echo "[ERROR] Image tar not found: $IMG_TAR_CEX" >&2; exit 1
  fi
  if [[ "$ENGINE" == "podman" ]]; then
    podman load -i "$IMG_TAR_CEX"
  else
    docker load -i "$IMG_TAR_CEX"
  fi
fi

# One-time token initialization BEFORE starting the service (optional)
if [[ "$INIT_TOKEN" == "1" ]]; then
  if [[ -z "$PKCS11_SO_PIN" || -z "$PKCS11_TOKEN_LABEL" || -z "$PKCS11_PIN" ]]; then
    echo "[ERROR] --init-token requires --so-pin, --token-label and --pin" >&2
    exit 1
  fi
  echo "[+] Running one-time token initialization in a helper container"
  INIT_CMD='set -e; pkcsslotd & sleep 1; pkcsconf -t; \
if pkcsconf -c '"$PKCS11_SLOT"' -t 2>/dev/null | grep -qi "initialized.*yes"; then \
  echo "[*] Slot '"$PKCS11_SLOT"' already initialized"; \
else \
  printf "%s\n%s\n" '"$PKCS11_SO_PIN"' '"$PKCS11_TOKEN_LABEL"' | pkcsconf -I -c '"$PKCS11_SLOT"'; \
  printf "%s\n%s\n" '"$PKCS11_SO_PIN"' '"$PKCS11_PIN"' | pkcsconf -u -c '"$PKCS11_SLOT"'; \
fi; pkcsconf -m -c '"$PKCS11_SLOT"''
  if [[ "$ENGINE" == "podman" ]]; then
    podman run --rm --name cex-init \
      --ipc=host --security-opt label=disable --security-opt seccomp=unconfined \
      --device /dev/z90crypt:/dev/z90crypt \
      -v /etc/opencryptoki:/etc/opencryptoki:ro \
      -v /var/lib/opencryptoki:/var/lib/opencryptoki \
      -e PKCS11_LIBRARY_PATH="${PKCS11_LIB}" \
      -e PKCS11_SLOT="${PKCS11_SLOT}" \
      -e PKCS11_TOKEN_LABEL="${PKCS11_TOKEN_LABEL}" \
      -e PKCS11_PIN="${PKCS11_PIN}" \
      cex-signature-service:airgap-cex sh -lc "$INIT_CMD"
  else
    docker run --rm --name cex-init \
      --ipc=host --security-opt seccomp=unconfined \
      --device /dev/z90crypt:/dev/z90crypt \
      -v /etc/opencryptoki:/etc/opencryptoki:ro \
      -v /var/lib/opencryptoki:/var/lib/opencryptoki \
      -e PKCS11_LIBRARY_PATH="${PKCS11_LIB}" \
      -e PKCS11_SLOT="${PKCS11_SLOT}" \
      -e PKCS11_TOKEN_LABEL="${PKCS11_TOKEN_LABEL}" \
      -e PKCS11_PIN="${PKCS11_PIN}" \
      cex-signature-service:airgap-cex sh -lc "$INIT_CMD"
  fi
fi

TMPC="$(mktemp -t cex_airgap_compose.XXXXXX.yaml)"; trap 'rm -f "$TMPC"' EXIT

echo "[+] Generating compose (no profiles)"
IPC_LINE=""; SHM_LINE=""
if [[ "$ENGINE" == "podman" ]]; then
  IPC_LINE="    ipc: host"
  SHM_LINE=""
else
  IPC_LINE=""
  SHM_LINE="    shm_size: \"256m\""
fi

cat >"$TMPC" <<EOF
services:
  cex-signature-service:
    image: cex-signature-service:airgap-cex
    container_name: cex-signature-service
    privileged: true
${IPC_LINE}
${SHM_LINE}
    devices:
      - "/dev/z90crypt:/dev/z90crypt"
    environment:
      - SPRING_PROFILES_ACTIVE=cex
      - SPRING_AUTOCONFIGURE_EXCLUDE=org.springframework.boot.autoconfigure.jdbc.DataSourceAutoConfiguration,org.springframework.boot.autoconfigure.orm.jpa.HibernateJpaAutoConfiguration,org.springframework.boot.autoconfigure.jdbc.DataSourceTransactionManagerAutoConfiguration
      - PKCS11_LIBRARY_PATH=${PKCS11_LIB}
      - PKCS11_SLOT=${PKCS11_SLOT}
      - PKCS11_TOKEN_LABEL=${PKCS11_TOKEN_LABEL}
      - PKCS11_PIN=${PKCS11_PIN}
    ports:
      - "${APP_PORT}:8080"
    volumes:
      - "/etc/opencryptoki:/etc/opencryptoki:ro"
      - "/var/lib/opencryptoki:/var/lib/opencryptoki"
EOF

echo "[+] Starting service"
if [[ "$ENGINE" == "podman" ]]; then
  ( cd "$BUNDLE_DIR" && podman-compose -f "$TMPC" up -d )
else
  ( cd "$BUNDLE_DIR" && docker compose -f "$TMPC" up -d )
fi

echo "[OK] Started. Health: curl -s http://localhost:${APP_PORT}/api/v1/health | jq ."


