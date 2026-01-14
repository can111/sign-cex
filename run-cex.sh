#!/bin/bash
set -euo pipefail

echo "Starting CEX Signature Service..."

# Pre-flight checks
echo "Running pre-flight checks..."

# Check architecture
if [ "$(uname -m)" != "s390x" ]; then
    echo "ERROR: CEX requires s390x architecture, current: $(uname -m)"
    exit 1
fi

# Check CEX device
if [ ! -c /dev/z90crypt ]; then
    echo "ERROR: CEX device /dev/z90crypt not found"
    echo "Ensure CEX hardware is available and zcrypt driver is loaded"
    exit 1
fi

# Check opencryptoki
if [ ! -f /usr/lib64/pkcs11/libopencryptoki.so ]; then
    echo "ERROR: opencryptoki library not found"
    echo "Install with: dnf install opencryptoki"
    exit 1
fi

# Check .env file
if [ ! -f .env ]; then
    echo "ERROR: .env file not found"
    echo "Create one with: cp .env.cex.example .env"
    exit 1
fi

# Source .env to validate critical variables
set -a
source .env
set +a

# Validate critical environment variables
: ${PKCS11_LIBRARY_PATH:?PKCS11_LIBRARY_PATH must be set in .env}
: ${PKCS11_SLOT:?PKCS11_SLOT must be set in .env}
: ${PKCS11_TOKEN_LABEL:?PKCS11_TOKEN_LABEL must be set in .env}

if [ -z "${PKCS11_PIN:-}" ] && [ -z "${IBM_CEX_TOKEN_PIN:-}" ]; then
    echo "WARNING: No PKCS11_PIN or IBM_CEX_TOKEN_PIN set"
    echo "This may cause authentication failures"
fi

echo "✓ Pre-flight checks passed"
echo ""

# Create logs directory
mkdir -p logs

# Start the service
echo "Starting CEX signature service..."
docker-compose up -d

echo ""
echo "Service started! Check status with:"
echo "  docker-compose logs -f cex-signature-service"
echo "  curl http://localhost:${SERVER_PORT:-8080}/actuator/health"
echo ""
echo "To stop: docker-compose down"
