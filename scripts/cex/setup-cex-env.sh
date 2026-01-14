#!/bin/bash
# CEX Environment Setup Script

set -euo pipefail

echo "Setting up CEX environment for signature service..."

# Check if running on s390x
if [ "$(uname -m)" != "s390x" ]; then
    echo "WARNING: CEX hardware is only available on s390x architecture"
    echo "Current architecture: $(uname -m)"
fi

# Check for CEX devices
if [ ! -c /dev/z90crypt ]; then
    echo "ERROR: /dev/z90crypt device not found"
    echo "Ensure CEX hardware is available and zcrypt driver is loaded"
    exit 1
fi

# Check opencryptoki installation
if [ ! -f /usr/lib64/pkcs11/libopencryptoki.so ]; then
    echo "ERROR: libopencryptoki.so not found"
    echo "Install opencryptoki package: zypper install opencryptoki"
    exit 1
fi

# Check ICA library (optional for hardware acceleration)
ICA_PATH=""
if [ -d /usr/lib64/ica ]; then
    ICA_PATH="/usr/lib64/ica"
    echo "✓ ICA library found at /usr/lib64/ica (hardware acceleration enabled)"
elif [ -d /usr/lib/ica ]; then
    ICA_PATH="/usr/lib/ica"
    echo "✓ ICA library found at /usr/lib/ica (hardware acceleration enabled)"
else
    echo "ℹ ICA library not found - using software fallback (slower but functional)"
    echo "  To enable hardware acceleration, install: zypper install libica"
fi

# Export ICA path for container usage
export ICA_LIBRARY_PATH="$ICA_PATH"

# Verify environment variables
: ${PKCS11_LIBRARY_PATH:="/usr/lib64/pkcs11/libopencryptoki.so"}
: ${PKCS11_SLOT:="0"}
: ${PKCS11_TOKEN_LABEL:="AKBANK"}

echo "Environment configuration:"
echo "  PKCS11_LIBRARY_PATH: $PKCS11_LIBRARY_PATH"
echo "  PKCS11_SLOT: $PKCS11_SLOT"  
echo "  PKCS11_TOKEN_LABEL: $PKCS11_TOKEN_LABEL"
echo "  PKCS11_PIN: [HIDDEN]"

# Test PKCS#11 library loading
echo "Testing PKCS#11 library..."
if ldd "$PKCS11_LIBRARY_PATH" > /dev/null 2>&1; then
    echo "✓ PKCS#11 library dependencies satisfied"
else
    echo "✗ PKCS#11 library has missing dependencies"
    ldd "$PKCS11_LIBRARY_PATH"
    exit 1
fi

# Test slot access
echo "Testing slot access..."
if pkcs11-tool --module "$PKCS11_LIBRARY_PATH" --list-slots > /dev/null 2>&1; then
    echo "✓ PKCS#11 slots accessible"
    pkcs11-tool --module "$PKCS11_LIBRARY_PATH" --list-slots
else
    echo "✗ Cannot access PKCS#11 slots"
    exit 1
fi

# Set recommended JVM options
LIBRARY_PATH="/usr/lib64:/usr/lib64/pkcs11"
if [ -n "$ICA_PATH" ]; then
    LIBRARY_PATH="$LIBRARY_PATH:$ICA_PATH"
fi

export JAVA_OPTS="${JAVA_OPTS:-} -Djava.library.path=$LIBRARY_PATH"
export JAVA_OPTS="$JAVA_OPTS -Dsun.security.pkcs11.allowSingleThreadedModules=true"
export JAVA_OPTS="$JAVA_OPTS -Dsun.security.pkcs11.disableKeyExtraction=true"
export LD_LIBRARY_PATH="$LIBRARY_PATH:${LD_LIBRARY_PATH:-}"

echo "Library paths configured: $LIBRARY_PATH"

echo "✓ CEX environment setup complete"
echo "Ready to start signature service with: SPRING_PROFILES_ACTIVE=cex"
