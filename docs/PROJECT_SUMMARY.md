# 📋 CEX Signature Service - Proje Özeti

Spring Boot tabanlı, IBM CEX HSM/SoftHSM ile ECDSA imzalama servisi.

## Mimari

- REST API (Signature operations)
- PKCS#11 (HSM entegrasyonu)
- In-memory Cache (key metadata)
- Docker (deployment)

## Temel Endpoints
- GET `/api/v1/keys` (list keys)
- POST `/api/v1/keys/generate` (generate key pair)
- POST `/api/v1/sign/string` (sign string)
- POST `/api/v1/sign/payload` (sign JSON payload)
- POST `/api/v1/verify` (verify signature)

## Key Features
- **publicKey** as primary identifier
- Cache-based key resolution
- CEX: ID-based access only
- SoftHSM: Label + ID support
