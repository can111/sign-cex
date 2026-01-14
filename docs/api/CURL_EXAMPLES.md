### CEX Signature Service - cURL Hızlı Başlangıç

Bu sayfa, servisin temel uç noktalarını cURL ile hızlıca test etmek için hazır komutlar içerir. Gerekirse `jq` kurun.

#### Ortam değişkenleri
```bash
export BASE_URL=${BASE_URL:-http://localhost:8080}
export CID=${CID:-test-client}
```

#### 1) Health
```bash
curl -s "$BASE_URL/api/v1/health" \
  -H "X-Client-ID: $CID" | jq
```

#### 2) Anahtarları listeleme
```bash
curl -s "$BASE_URL/api/v1/keys"
```

#### 3) Anahtar üretimi (secp256r1)
```bash
curl -s -X POST "$BASE_URL/api/v1/keys/generate" \
  -H "Content-Type: application/json" \
  -d '{"curve":"secp256r1"}' | tee /tmp/gen.json | jq

export KEY_LABEL=$(jq -r '.keyLabel' /tmp/gen.json)   # SoftHSM için, CEX'te null
export PUBLIC_KEY=$(jq -r '.publicKey' /tmp/gen.json) # Primary identifier
echo "Label: $KEY_LABEL | PublicKey: $PUBLIC_KEY"
```

#### 4) JSON payload imzalama
```bash
JSON='{"a":1,"b":{"y":2,"x":1},"arr":[{"z":2},{"z":1}]}'
curl -s -X POST "$BASE_URL/api/v1/sign/payload" \
  -H "Content-Type: application/json" \
  -d "{\"publicKey\":\"$PUBLIC_KEY\",\"payload\":$JSON}" \
  | tee /tmp/sign.json | jq

export SIG=$(jq -r '.signature' /tmp/sign.json)
export PK=$(jq -r '.publicKey' /tmp/sign.json)
export ALG=$(jq -r '.algorithm' /tmp/sign.json)
```

#### 5) İmzayı doğrulama (JSON) — publicKey ile
```bash
curl -s -X POST "$BASE_URL/api/v1/verify" \
  -H "Content-Type: application/json" \
  -d "{\"publicKey\":\"$PUBLIC_KEY\",\"payload\":\"$JSON\",\"signature\":\"$SIG\"}" | jq
```

#### 6) Düz metin imzalama — publicKey ile
```bash
export MSG="Hello, CEX Signature Service!"
curl -s -X POST "$BASE_URL/api/v1/sign/string" \
  -H "Content-Type: application/json" \
  -d "{\"publicKey\":\"$PUBLIC_KEY\",\"payload\":\"$MSG\"}" | jq
```

#### 7) HSM durumu
```bash
curl -s "$BASE_URL/api/v1/hsm/status" | jq
```

#### Notlar
- CEX ortamında uygulamayı çalıştırmadan önce uygun PKCS#11 değişkenlerini set ettiğinizden emin olun: `PKCS11_LIBRARY_PATH`, `PKCS11_SLOT`, `PKCS11_PIN` vb.
- `SPRING_PROFILES_ACTIVE=cex` değişkeni CEX profilinde gereklidir.
- **publicKey** primary identifier olarak kullanılır, **keyLabel** sadece SoftHSM için desteklenir.
- CEX'te keyLabel ignore edilir, sadece ID-based erişim kullanılır.


