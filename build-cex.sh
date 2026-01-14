#!/bin/bash
set -euo pipefail

echo "Building CEX Signature Service..."

# Check if we're on s390x architecture
if [ "$(uname -m)" != "s390x" ]; then
    echo "WARNING: Building on $(uname -m) architecture, but CEX requires s390x"
    echo "Cross-compilation may not work correctly with native dependencies"
fi

# Check for required files
if [ ! -f ".env" ]; then
    if [ -f ".env.cex.example" ]; then
        echo "Creating .env from .env.cex.example..."
        cp .env.cex.example .env
        echo "Please edit .env file with your CEX configuration before running"
    else
        echo "ERROR: No .env file found and no .env.cex.example template"
        exit 1
    fi
fi

# Build the Docker image
echo "Building Docker image for CEX..."
docker build -f Dockerfile.cex -t cex-signature-service:latest .

echo "Build completed successfully!"
echo ""
echo "Next steps:"
echo "1. Verify .env configuration"
echo "2. Ensure CEX hardware is available: ls -la /dev/z90crypt"
echo "3. Start the service: ./run-cex.sh"
