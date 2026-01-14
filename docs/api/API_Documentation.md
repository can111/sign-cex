# CEX Signature Service API Documentation

## Overview

The CEX Signature Service is a Spring Boot application that provides IBM CEX HSM and SoftHSM-based ECDSA key pair generation, digital signing, and signature verification capabilities. The service integrates with PKCS#11 for HSM operations and includes SoftHSM for development and testing environments.

## Table of Contents

1. [Authentication](#authentication)
2. [Base URL](#base-url)
3. [API Endpoints](#api-endpoints)
4. [Data Models](#data-models)
5. [Error Handling](#error-handling)
6. [Usage Examples](#usage-examples)
7. [Configuration](#configuration)
8. [SoftHSM Integration](#softhsm-integration)

## Authentication

The API currently runs without authentication for development purposes. In production, you should enable proper authentication.

### Client Identification
All requests should include a `X-Client-ID` header for tracking and audit purposes:
```
X-Client-ID: test-client
```

## Base URL

- **Development**: `http://localhost:8080`
- **Production**: Configure according to your deployment

## API Endpoints

### 1. Health Check

**Endpoint**: `GET /api/v1/health`

**Description**: Check if the service is running and healthy

**Authentication**: Not required

**Headers**: 
- `X-Client-ID` (optional): Client identifier for audit logging

**Response**:
```json
{
  "service": "CEX Signature Service",
  "version": "1.0.0",
  "status": "UP",
  "timestamp": "2025-07-18T19:36:03.018574509"
}
```

**Example**:
```bash
curl -X GET http://localhost:8080/api/v1/health \
  -H "X-Client-ID: test-client"
```

**How it works**: 
- Performs basic health checks on the application
- Returns service status and version information
- Used by load balancers and monitoring systems

### 2. List Keys

**Endpoint**: `GET /api/v1/keys`

**Description**: List all available key pairs from HSM (cache-based)

**Authentication**: Not required

**Headers**: 
- `X-Client-ID` (optional): Client identifier for audit logging

**Response**:
```json
[
  {
    "keyLabel": "KEY-aed9e615", // SoftHSM için, CEX için null
    "publicKey": "MFkwEwYHKoZIzj0CAQYIKoZIzj0DAQcDQgAE0hH7VuEmRInA5LiIcXigBCqmCTMIkLSqaG4PkIVgW6+byOUlBwc8uT\
gVFPL8VD6iynQ0VKUjH/87J/GCYdYhxQ==",
    "curve": "secp256r1"
  }
]
```

**Example**:
```bash
curl -X GET http://localhost:8080/api/v1/keys \
  -H "X-Client-ID: test-client"
```

**How it works**:
- Retrieves all key pairs from HSM via PKCS#11
- Returns key metadata (label, public key, curve) without private keys
- Private keys remain securely stored in HSM/SoftHSM
- Uses in-memory cache for performance
- Useful for key management and discovery

### 3. Generate Key Pair

**Endpoint**: `POST /api/v1/keys/generate`

**Description**: Generate a new ECDSA key pair for digital signing

**Authentication**: Not required

**Headers**: 
- `Content-Type: application/json`
- `X-Client-ID` (optional): Client identifier for audit logging

**Request Body**:
```json
{
  "curve": "secp256r1",
  "keyLabel": "test-key-1"
}
```

**Response**:
```json
{
  "keyLabel": "KEY-aed9e615",
  "publicKey": "MFkwEwYHKoZIzj0CAQYIKoZIzj0DAQcDQgAE0hH7VuEmRInA5LiIcXigBCqmCTMIkLSqaG4PkIVgW6+byOUlBwc8uTgV\
FPL8VD6iynQ0VKUjH/87J/GCYdYhxQ==",

  "curve": "secp256r1"
}
```

**Example**:
```bash
curl -X POST http://localhost:8080/api/v1/keys/generate \
  -H "Content-Type: application/json" \
  -H "X-Client-ID: test-client" \
  -d '{"curve": "secp256r1", "keyLabel": "test-key-1"}'
```

**How it works**:
- Generates a unique key label or uses provided keyLabel (SoftHSM only)
- Creates ECDSA key pair using HSM/SoftHSM via PKCS#11
- Stores key metadata in in-memory cache
- Returns public key in Base64 format
- CEX: keyLabel ignored, uses ID-based access

### 4. Sign Endpoints

There are two signing endpoints: `POST /api/v1/sign/string` and `POST /api/v1/sign/payload`.

#### 4.1 Sign String

**Endpoint**: `POST /api/v1/sign/string`

**Description**: Belirli bir publicKey ile düz string imzalar

**Authentication**: Not required

**Headers**:
- `Content-Type: application/json`
- `X-Client-ID` (optional)

**Body**:
```json
{
  "publicKey": "MFkwEwYHKoZIzj0CAQYIKoZIzj0DAQcDQgAE...", // Primary identifier
  "payload": "hello world",
  "keyLabel": "KEY-xxxx" // Optional, backward compatibility
}
```

**Response**:
```json
{
  "signature": "<Base64 signature>",
  "publicKey": "<Base64 public key>",
  "algorithm": "SHA256withECDSA"
}
```

#### 4.2 Sign JSON Payload (Canonicalized)

**Endpoint**: `POST /api/v1/sign/payload`

**Description**: Canonicalize JSON (alphabetical keys) and sign

**Headers**:
- `Content-Type: application/json`
- `X-Client-ID` (optional)

**Request Body**:
```json
{
  "publicKey": "MFkwEwYHKoZIzj0CAQYIKoZIzj0DAQcDQgAE...", // Primary identifier
  "payload": { "b": 2, "a": 1, "list": [3, 1, 2] },
  "keyLabel": "KEY-aed9e615" // Optional, backward compatibility
}
```

**Response**:
```json
{
  "signature": "<Base64 signature>",
  "publicKey": "<Base64 public key>",
  "algorithm": "SHA256withECDSA"
}
```

### 5. Verify Signature

**Endpoint**: `POST /api/v1/verify`

**Description**: Verify a digital signature against a public key and payload

**Headers**: 
- `Content-Type: application/json`
- `X-Client-ID` (optional)

**Request Body**:
```json
{
  "publicKey": "...",
  "payload": "...",
  "signature": "..."
}
```

**Response**:
```json
{
  "valid": true,
  "message": "Signature is valid"
}
```

## Data Models

### KeyGenerationRequest
```json
{
  "algorithm": "string",  // Required: Algorithm type (e.g., "ECDSA")
  "curve": "string"       // Required: ECDSA curve (e.g., "secp256r1")
}
```

### KeyGenerationResponse
```json
{
  "keyLabel": "string",      // Generated key label (format: KEY-{8-char-uuid})
  "publicKey": "string",     // Base64 encoded public key
  "curve": "string"          // ECDSA curve used
}
```

### SignatureRequest
```json
{
  "publicKey": "string", // Required: Base64 encoded public key (primary identifier)
  "payload": "string",   // Required: Payload to sign (normal string or Base64)
  "keyLabel": "string"   // Optional: Key label for backward compatibility
}
```

### SignatureResponse
```json
{
  "signature": "string",     // Base64 encoded signature
  "publicKey": "string",     // Base64 encoded public key
  "algorithm": "string"      // Signature algorithm (e.g., "SHA256withECDSA")
}
```

### VerificationRequest
```json
{
  "publicKey": "string",     // Required: Base64 encoded public key
  "payload": "string",       // Required: Original payload (string or Base64)
  "signature": "string"      // Required: Base64 encoded signature to verify
}
```

### VerificationResponse
```json
{
  "valid": "boolean",        // Whether the signature is valid
  "message": "string"        // Human-readable message
}
```

## Error Handling

### HTTP Status Codes

- **200 OK**: Request successful
- **400 Bad Request**: Invalid request parameters
- **404 Not Found**: Key label not found
- **500 Internal Server Error**: Server error

### Error Response Format
```json
{
  "timestamp": "2025-07-18T16:52:47.476516",
  "status": 400,
  "error": "Bad Request",
  "message": "Validation failed",
  "path": "/api/v1/keys/generate"
}
```

### Common Error Scenarios

1. **Invalid Base64 Encoding**: Payload or signature contains invalid Base64 characters
2. **Key Not Found**: Attempting to sign with a non-existent publicKey
3. **Invalid Curve**: Unsupported ECDSA curve specified
4. **HSM Connection Error**: SoftHSM or HSM not available
5. **Invalid Payload**: Empty or malformed payload
6. **Signature Verification Failed**: Invalid signature or corrupted data
7. **Missing publicKey**: Required publicKey parameter not provided

## Usage Examples

### Complete Workflow Example

1. **Generate a Key Pair**:
```bash
curl -X POST http://localhost:8080/api/v1/keys/generate \
  -H "Content-Type: application/json" \
  -H "X-Client-ID: test-client" \
  -d '{"algorithm": "ECDSA", "curve": "secp256r1"}'
```

2. **Sign a Payload** (JSON payload canonicalize edilerek):
```bash
curl -X POST http://localhost:8080/api/v1/sign/payload \
  -H "Content-Type: application/json" \
  -H "X-Client-ID: test-client" \
  -d '{
    "publicKey": "MFkwEwYHKoZIzj0CAQYIKoZIzj0DAQcDQgAE...",
    "payload": {"b":2, "a":1}
  }'
```

3. **Verify the Signature**:
```bash
curl -X POST http://localhost:8080/api/v1/verify \
  -H "Content-Type: application/json" \
  -H "X-Client-ID: test-client" \
  -d '{
    "publicKey": "MFkwEwYHKoZIzj0CAQYIKoZIzj0DAQcDQgAE0hH7VuEmRInA5LiIcXigBCqmCTMIkLSqaG4PkIVgW6+byOUlBwc8uT
gVFPL8VD6iynQ0VKUjH/87J/GCYdYhxQ==",

    "payload": "SGVsbG8sIENFWCBTaWduYXR1cmUgU2VydmljZSE=",
    "signature": "MEUCIDs9Xdev/yL/Trgiyyhjj3ug7NG+I5Ix/dTdjp4ewUUMAiEA1aU0qJWR2GYnvKpqyF/j2zGsfLBl38qjCk7Tz4
78EBs="

  }'
```

### JavaScript Example
```javascript
const axios = require('axios');

const baseURL = 'http://localhost:8080';
const clientId = 'test-client';

// Generate key pair
const generateKey = async () => {
  const response = await axios.post(`${baseURL}/api/v1/keys/generate`, {
    algorithm: 'ECDSA',
    curve: 'secp256r1'
  }, {
    headers: { 'X-Client-ID': clientId }
  });
  return response.data;
};

// Sign payload
const signPayload = async (publicKey, payload) => {
  const response = await axios.post(`${baseURL}/api/v1/sign/payload`, {
    publicKey,
    payload
  }, {
    headers: { 'X-Client-ID': clientId }
  });
  return response.data;
};

// Verify signature
const verifySignature = async (publicKey, payload, signature) => {
  const response = await axios.post(`${baseURL}/api/v1/verify`, {
    publicKey,
    payload,
    signature
  }, {
    headers: { 'X-Client-ID': clientId }
  });
  return response.data;
};

// List all keys
const listKeys = async () => {
  const response = await axios.get(`${baseURL}/api/v1/keys`, {
    headers: { 'X-Client-ID': clientId }
  });
  return response.data;
};
```

### Python Example
```python
import requests
import base64

base_url = 'http://localhost:8080'
client_id = 'test-client'

# Generate key pair
def generate_key():
    response = requests.post(f'{base_url}/api/v1/keys/generate', 
                           json={'algorithm': 'ECDSA', 'curve': 'secp256r1'},
                           headers={'X-Client-ID': client_id})
    return response.json()

# Sign payload
def sign_payload(public_key, payload):
    response = requests.post(f'{base_url}/api/v1/sign/payload', 
                           json={'publicKey': public_key, 'payload': payload},
                           headers={'X-Client-ID': client_id})
    return response.json()

# Verify signature
def verify_signature(public_key, payload, signature):
    response = requests.post(f'{base_url}/api/v1/verify', 
                           json={'publicKey': public_key, 'payload': payload, 'signature': signature},
                           headers={'X-Client-ID': client_id})
    return response.json()

# List all keys
def list_keys():
    response = requests.get(f'{base_url}/api/v1/keys',
                          headers={'X-Client-ID': client_id})
    return response.json()
```

## Configuration

### Application Properties

Key configuration parameters in `application.properties`:

```properties
# PKCS#11
pkcs11.library.path=${PKCS11_LIBRARY_PATH:/usr/lib/softhsm/libsofthsm2.so}
pkcs11.slot=${PKCS11_SLOT:0}
pkcs11.token.label=${PKCS11_TOKEN_LABEL:CEX_TOKEN}
pkcs11.pin=${PKCS11_PIN:1234}

# Cache (in-memory)
cache.enabled=true
cache.max-size=1000
```

### Docker Compose

The application includes Docker Compose configuration; uses in-memory cache (no external database):

```yaml
version: '3.8'
services:
  softhsm:
    build:
      context: .
      dockerfile: Dockerfile.hsm
    container_name: cex-softhsm
    volumes:
      - softhsm_data:/var/lib/softhsm/tokens
      - ./cex-pkcs11.cfg:/etc/softhsm/cex-pkcs11.cfg
    ports:
      - "8081:8080"
    environment:
      - SOFTHSM2_CONF=/etc/softhsm/softhsm2.conf
    networks:
      - cex-network

  cex-signature-service:
    build:
      context: .
      dockerfile: Dockerfile
    container_name: cex-signature-service
    ports:
      - "8080:8080"
    environment:
      - SPRING_PROFILES_ACTIVE=prod
      - PKCS11_LIBRARY_PATH=/usr/lib/softhsm/libsofthsm2.so
      - PKCS11_SLOT=0
      - PKCS11_TOKEN_LABEL=CEX_TOKEN
      - PKCS11_PIN=1234
    volumes:
      - ./cex-pkcs11.cfg:/app/cex-pkcs11.cfg
    depends_on:
      softhsm:
        condition: service_healthy
    networks:
      - cex-network

volumes:
  softhsm_data:

networks:
  cex-network:
    driver: bridge
```

## SoftHSM Integration

### What is SoftHSM?

SoftHSM2 is a software implementation of a cryptographic store accessible through a PKCS#11 interface. It pr
ovides a virtual HSM for development and testing purposes.


### SoftHSM Configuration

#### PKCS#11 Configuration File (`cex-pkcs11.cfg`)
```properties
name = CEX_PKCS11
library = /usr/lib/softhsm/libsofthsm2.so
slot = 0
```

#### Environment Variables
```bash
export PKCS11_LIBRARY_PATH=/usr/lib/softhsm/libsofthsm2.so
export PKCS11_SLOT=0
export PKCS11_TOKEN_LABEL=CEX_TOKEN
export PKCS11_PIN=1234
```

### SoftHSM Testing

#### Test Script
```bash
# Run SoftHSM tests
docker exec cex-softhsm bash -c "/test-hsm.sh"
```

#### Manual Testing
```bash
# Check SoftHSM installation
docker exec cex-softhsm softhsm2-util --version

# Show available slots
docker exec cex-softhsm softhsm2-util --show-slots

# Generate test key
docker exec cex-softhsm pkcs11-tool --module /usr/lib/softhsm/libsofthsm2.so \
    --login --pin 1234 \
    --keypairgen --key-type EC:secp256r1 \
    --label "TEST_KEY" \
    --id 01

# List objects
docker exec cex-softhsm pkcs11-tool --module /usr/lib/softhsm/libsofthsm2.so \
    --login --pin 1234 \
    --list-objects
```

## Security Considerations

1. **Authentication**: Enable proper authentication in production
2. **HTTPS**: Use HTTPS in production environments
3. **Key Management**: Private keys are stored securely in HSM/SoftHSM
4. **Input Validation**: All inputs are validated for format and content
5. **Rate Limiting**: Configure rate limiting for production use
6. **SoftHSM Security**: SoftHSM is for development/testing only
7. **Audit Logging**: All operations are logged with client IDs and timestamps

## Testing

### Test Script

Use the provided test script to verify all endpoints:

```bash
# API tests
./test-api.sh

# SoftHSM tests
docker exec cex-softhsm bash -c "/test-hsm.sh"
```

### Complete Test Suite

```bash
echo "🔐 Running Complete Test Suite..."

# 1. Health Check
echo "1. Health Check..."
curl -s http://localhost:8080/api/v1/health | jq .

# 2. SoftHSM Test
echo "2. SoftHSM Test..."
docker exec cex-softhsm bash -c "/test-hsm.sh"

# 3. API Test
echo "3. API Test..."
./test-api.sh

echo "✅ All tests completed!"
```

### Manual Testing

Test individual endpoints using curl or any HTTP client:

```bash
# Health check
curl -X GET http://localhost:8080/api/v1/health \
  -H "X-Client-ID: test-client"

# List keys
curl -X GET http://localhost:8080/api/v1/keys \
  -H "X-Client-ID: test-client"

# Generate key
curl -X POST http://localhost:8080/api/v1/keys/generate \
  -H "Content-Type: application/json" \
  -H "X-Client-ID: test-client" \
  -d '{"algorithm": "ECDSA", "curve": "secp256r1"}'

# Sign payload
curl -X POST http://localhost:8080/api/v1/sign/payload \
  -H "Content-Type: application/json" \
  -H "X-Client-ID: test-client" \
  -d '{
    "keyLabel": "KEY-aed9e615",
    "payload": {"b":2, "a":1}
  }'

# Verify signature
curl -X POST http://localhost:8080/api/v1/verify \
  -H "Content-Type: application/json" \
  -H "X-Client-ID: test-client" \
  -d '{
    "publicKey": "MFkwEwYHKoZIzj0CAQYIKoZIzj0DAQcDQgAE0hH7VuEmRInA5LiIcXigBCqmCTMIkLSqaG4PkIVgW6+byOUlBwc8uT
gVFPL8VD6iynQ0VKUjH/87J/GCYdYhxQ==",

    "payload": "SGVsbG8sIENFWCBTaWduYXR1cmUgU2VydmljZSE=",
    "signature": "MEUCIDs9Xdev/yL/Trgiyyhjj3ug7NG+I5Ix/dTdjp4ewUUMAiEA1aU0qJWR2GYnvKpqyF/j2zGsfLBl38qjCk7Tz4
78EBs="

  }'
```

## Troubleshooting

### Common Issues

1. **Application Won't Start**: Check if Docker is running for SoftHSM
2. **SoftHSM Errors**: Check SoftHSM container status and logs
3. **Signature Verification Fails**: Ensure correct public key and payload format
4. **HSM Errors**: Check PKCS#11 library path and configuration
5. **Base64 Encoding Errors**: Verify payload and signature format
6. **Key Not Found**: Check if publicKey exists in HSM

### Logs

Enable debug logging to troubleshoot issues:

```properties
logging.level.com.xbank.cex.signatureservice=DEBUG
logging.level.org.springframework.security=DEBUG
logging.level.org.springframework.web=DEBUG
```

### Container Logs

```bash
# View application logs
docker compose logs cex-signature-service

# View SoftHSM logs
docker compose logs softhsm

# Follow logs in real-time
docker compose logs -f
```

### Useful Commands

```bash
# Check service status
docker compose ps

# Restart services
docker compose restart

# Rebuild and restart
docker compose up -d --build

# Clean up
docker compose down -v
```

## Support

For issues and questions:
1. Check the application logs
2. Verify configuration parameters
3. Test with the provided test scripts
4. Review this documentation
5. Check SoftHSM documentation: https://github.com/opendnssec/SoftHSM2

## Related Documentation

- **[📖 Installation Guide](../getting-started/Installation.md)**
- **[📖 README](../../README.md)**
- **[📮 Postman Collection](../postman/)**
- **[🔐 SoftHSM2 Documentation](https://github.com/opendnssec/SoftHSM2)** - Official SoftHSM2 documentation 

