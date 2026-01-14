#!/usr/bin/env bash
# Kullanım:
#   bash scripts/deployment/airgap-install.sh --bundle-dir <path> --profile <softhsm|cex>
# Örnek:
#   bash scripts/deployment/airgap-install.sh --bundle-dir ./dist/airgap_YYYYMMDD_HHMMSS --profile cex
set -euo pipefail

usage() {
  cat <<'USAGE'
Usage:
  airgap-install.sh --bundle-dir <path> --profile <softhsm|cex> [--no-load-images]

Options:
  --bundle-dir <path>    Airgap bundle root (dist/airgap_*/)
  --profile <name>       One of: softhsm | cex
  --no-load-images       Skip 'docker load' (assume tags exist locally)

Examples:
  bash scripts/deployment/airgap-install.sh --bundle-dir ./dist/airgap_YYYYMMDD_HHMMSS --profile cex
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
BUNDLE_DIR=""
NO_LOAD_IMAGES="0"

while [[ $# -gt 0 ]]; do
  case "$1" in
    --bundle-dir) BUNDLE_DIR="${2:-}"; shift 2 ;;
    --profile) PROFILE="${2:-}"; shift 2 ;;
    --no-load-images) NO_LOAD_IMAGES="1"; shift ;;
    -h|--help) usage; exit 0 ;;
    *) echo "Unknown argument: $1" >&2; usage; exit 1 ;;
  esac
done

if [[ -z "$BUNDLE_DIR" || -z "$PROFILE" ]]; then
  echo "[ERROR] --bundle-dir and --profile are required" >&2
  usage
  exit 1
fi

case "$PROFILE" in
  softhsm|cex) ;;
  *) echo "[ERROR] Unsupported profile: $PROFILE (expected: softhsm|cex)" >&2; exit 1 ;;
esac

ARCH="$(detect_arch)"
IMAGES_DIR="$BUNDLE_DIR/images/$ARCH"
CFG_DIR="$BUNDLE_DIR/configs"

if [[ ! -d "$IMAGES_DIR" ]]; then
  echo "[ERROR] Images directory not found for arch '$ARCH': $IMAGES_DIR" >&2
  exit 1
fi

:

echo "[+] Airgap install"
echo "    bundle-dir: $BUNDLE_DIR"
echo "    arch:       $ARCH"
echo "    profile:    $PROFILE"
echo "    cfg-dir:    $CFG_DIR"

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

# Load required images per profile
case "$PROFILE" in
  softhsm)
    need_img "cex-signature-service-airgap.tar" "cex-signature-service:airgap"
    need_img "cex-softhsm-airgap.tar" "cex-softhsm:airgap"
    ;;
  cex)
    need_img "cex-signature-service-airgap.tar" "cex-signature-service:airgap"
    ;;
esac

:

case "$PROFILE" in
  softhsm)
    echo "[INFO] Images loaded for profile 'softhsm'."
    ;;
  cex)
    if [[ -z "$PKCS11_LIB" ]]; then
      echo "[WARN] --pkcs11-lib not set; container may not find CEX library."
    fi
    echo "[INFO] Images loaded for profile 'cex'."
    ;;
esac

if [[ "$PROFILE" == "cex" ]]; then
  echo "[+] Installing openCryptoki configs on host (if provided)"
  if [[ -f "$CFG_DIR/opencryptoki.conf" ]]; then
    sudo install -m 0755 -d /etc/opencryptoki /var/lib/opencryptoki
    sudo install -m 0644 "$CFG_DIR/opencryptoki.conf" /etc/opencryptoki/opencryptoki.conf
  else
    echo "[WARN] $CFG_DIR/opencryptoki.conf not found; skipping"
  fi
  if [[ -f "$CFG_DIR/ep11tok.conf" ]]; then
    sudo install -m 0644 "$CFG_DIR/ep11tok.conf" /etc/opencryptoki/ep11tok.conf
  else
    echo "[WARN] $CFG_DIR/ep11tok.conf not found; skipping"
  fi
  # permissions
  sudo chown -R root:root /etc/opencryptoki || true
  sudo chmod 755 /etc/opencryptoki || true
  sudo chown -R root:root /var/lib/opencryptoki || true
  sudo chmod 700 /var/lib/opencryptoki || true
fi

echo "[OK] Images loaded. You can start containers manually, e.g.:"
echo "    ENV_FILE=./dist/<bundle>/env/<profile>.env docker compose -f docker/compose/compose.yaml --profile <profile> up -d"


