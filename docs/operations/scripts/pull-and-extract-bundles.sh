#!/usr/bin/env bash
# Amaç: Uzak bir bundle imajını pull edip içindeki /bundles/*.zip dosyalarını yerel ./bundles dizinine çıkarır.
# Kullanım:
#   bash docs/operations/scripts/pull-and-extract-bundles.sh <image-ref>
# Örnek:
#   bash docs/operations/scripts/pull-and-extract-bundles.sh myorg/cex-bundles:20250822_140812
#   # Çıktı klasörünü değiştirmek için çalışma dizininizi ayarlayın veya scripti düzenleyin
set -euo pipefail

# Pull a bundle image and extract /bundles/* into local ./bundles

if [[ $# -lt 1 ]]; then
  echo "Usage: $0 <image-ref>" >&2
  exit 1
fi

IMAGE_REF="$1"

echo "[+] Pulling image: ${IMAGE_REF}"
docker pull "${IMAGE_REF}"

echo "[+] Creating temp container"
CID=$(docker create "${IMAGE_REF}")
trap 'docker rm -f "${CID}" >/dev/null 2>&1 || true' EXIT

mkdir -p ./bundles
echo "[+] Copying bundles to ./bundles"
docker cp "${CID}":/bundles/. ./bundles/

echo "[+] Removing temp container"
docker rm "${CID}" >/dev/null

echo "[INFO] Bundles available under: $(pwd)/bundles"


