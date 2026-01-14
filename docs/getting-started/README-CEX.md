# 🏦 CEX Signature Service - Kripto Para Borsaları İçin Hızlı Başlangıç

- HSM Güvenliği (IBM CEX / SoftHSM)
- Yüksek performanslı imzalama

## Başlatma

```bash
# SoftHSM (test)
docker compose -f docker/compose/compose.yaml --profile softhsm up -d

# Comprehensive testler
./scripts/testing/test-comprehensive.sh
```

## API Örnekleri

```bash
# Health
curl -X GET http://localhost:8080/api/v1/health -H "X-Client-ID: cex-client"

# Key Generation
curl -X POST http://localhost:8080/api/v1/keys/generate \
  -H "Content-Type: application/json" -H "X-Client-ID: cex-client" \
  -d '{"curve":"secp256r1","keyLabel":"test-key-1"}'
```
