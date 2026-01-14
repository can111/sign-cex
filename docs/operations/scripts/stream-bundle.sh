#!/usr/bin/env bash
# Amaç: Bir bundle imajından belirli bir zip dosyasını stdout ile yerel dosyaya stream eder.
# Kullanım:
#   bash docs/operations/scripts/stream-bundle.sh <image-ref> <bundle-zip-name> [output-file]
# Örnek:
#   bash docs/operations/scripts/stream-bundle.sh myorg/cex-bundles:20250822_140812 airgap_20250822_140812.zip ./airgap.zip
#   bash docs/operations/scripts/stream-bundle.sh myorg/cex-bundles:20250822_140812 airgap_20250822_140812.zip
set -euo pipefail

# Stream a specific bundle zip from image to local file using run+cat

if [[ $# -lt 2 ]]; then
  echo "Usage: $0 <image-ref> <bundle-zip-name> [output-file]" >&2
  echo "Example: $0 org/cex-bundles:20250822_140812 airgap_20250822_140812.zip ./airgap.zip" >&2
  exit 1
fi

IMAGE_REF="$1"
BUNDLE_NAME="$2"
OUT_FILE="${3:-./${BUNDLE_NAME}}"

echo "[+] Streaming ${BUNDLE_NAME} from ${IMAGE_REF} to ${OUT_FILE}"
docker run --rm --entrypoint cat "${IMAGE_REF}" "/bundles/${BUNDLE_NAME}" > "${OUT_FILE}"
echo "[DONE] ${OUT_FILE}"


