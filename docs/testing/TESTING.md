# 🧪 CEX Signature Service - Testing Guide

## Hızlı Komutlar

```bash
./scripts/testing/test-comprehensive.sh
./scripts/testing/test-hsm.sh
./scripts/testing/test-api.sh
```

## Docker ile Test

```bash
# SoftHSM test ortamını başlat
docker compose -f docker/compose/compose.yaml --profile softhsm up -d

# Testleri çalıştır
./scripts/testing/test-comprehensive.sh

# Ortamı durdur
docker compose -f docker/compose/compose.yaml --profile softhsm down
```

## Sorun Giderme
- Loglar: `docker compose -f docker/compose/compose.yaml logs`
- HSM: `docker exec cex-softhsm softhsm2-util --show-slots`
- Health: `curl -f http://localhost:8080/api/v1/health`
