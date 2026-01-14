#!/usr/bin/env bash
# Amaç: dist/*.zip dosyalarını /bundles altında barındıran bir Docker imajı üretir.
# Kullanım:
#   bash docs/operations/scripts/build-bundle-image.sh [TAG_SON_EKI]
# Örnek:
#   bash docs/operations/scripts/build-bundle-image.sh
#   bash docs/operations/scripts/build-bundle-image.sh 20250822_140812
#   IMAGE_REF=myorg/cex-bundles:20250822_140812 bash docs/operations/scripts/build-bundle-image.sh
set -euo pipefail

# Build a Docker image that embeds dist/*.zip under /bundles

ROOT_DIR="$(cd "$(dirname "${BASH_SOURCE[0]}")"/../../.. && pwd)"
DOCKERFILE_PATH="$(cd "$(dirname "${BASH_SOURCE[0]}")" && pwd)/Dockerfile.bundle"

TAG_SUFFIX="${1:-}"
if [[ -z "${TAG_SUFFIX}" ]]; then
  TAG_SUFFIX="$(date +%Y%m%d_%H%M%S)"
fi

IMAGE_REF="${IMAGE_REF:-cex-bundles:${TAG_SUFFIX}}"

echo "[+] Building bundle image: ${IMAGE_REF}"
docker build -f "${DOCKERFILE_PATH}" -t "${IMAGE_REF}" "${ROOT_DIR}"
echo "[DONE] ${IMAGE_REF}"


