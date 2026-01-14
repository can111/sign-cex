#!/bin/bash

# Kullanım:
#   bash scripts/testing/test-cex-api.sh [BASE_URL]
# Örnek:
#   bash scripts/testing/test-cex-api.sh
#   bash scripts/testing/test-cex-api.sh http://localhost:8080

# Script Name: test-cex-api.sh
# Description: CEX Signature Service API'sini CURL örnekleri ile otomatik test eder
# Author: CEX Signature Service Team
# Date: 2025-10-27
# Version: 1.0.0

set -e

# Renkler
RED='\033[0;31m'
GREEN='\033[0;32m'
YELLOW='\033[1;33m'
BLUE='\033[0;34m'
CYAN='\033[0;36m'
NC='\033[0m' # No Color

# jq kontrolü
if ! command -v jq >/dev/null 2>&1; then
  echo -e "${RED}❌ jq gerekli. Lütfen kurun:${NC}" >&2
  echo "  - apt-get install -y jq" >&2
  echo "  - yum install -y jq" >&2
  echo "  - apk add jq" >&2
  echo "  - brew install jq" >&2
  exit 1
fi

# Ortam değişkenleri
export BASE_URL="${1:-${BASE_URL:-http://localhost:8080}}"

# Geçici dosyalar
TMP_DIR=$(mktemp -d)
GEN_FILE="$TMP_DIR/gen.json"
SIGN_FILE="$TMP_DIR/sign.json"

# Cleanup fonksiyonu
cleanup() {
    rm -rf "$TMP_DIR"
}
trap cleanup EXIT

echo -e "${CYAN}╔══════════════════════════════════════════════════════════════╗${NC}"
echo -e "${CYAN}║    CEX Signature Service - API Test (CURL Otomasyonu)       ║${NC}"
echo -e "${CYAN}╚══════════════════════════════════════════════════════════════╝${NC}"
echo ""
echo -e "${YELLOW}📋 Yapılandırma:${NC}"
echo -e "   BASE_URL: ${BLUE}$BASE_URL${NC}"
echo ""

# Test sonuçlarını takip etmek için
TESTS_PASSED=0
TESTS_FAILED=0

# Fonksiyon: Başlık yazdır
print_test_header() {
    local test_num=$1
    local test_name=$2
    echo ""
    echo -e "${CYAN}═══════════════════════════════════════════════════════════${NC}"
    echo -e "${YELLOW}🧪 Test $test_num: $test_name${NC}"
    echo -e "${CYAN}═══════════════════════════════════════════════════════════${NC}"
}

# Fonksiyon: Test sonucunu yazdır
print_result() {
    local status=$1
    local message=$2
    
    if [ "$status" = "SUCCESS" ]; then
        echo -e "${GREEN}✅ $message${NC}"
        ((TESTS_PASSED++))
    elif [ "$status" = "FAIL" ]; then
        echo -e "${RED}❌ $message${NC}"
        ((TESTS_FAILED++))
    elif [ "$status" = "INFO" ]; then
        echo -e "${BLUE}ℹ️  $message${NC}"
    elif [ "$status" = "WARNING" ]; then
        echo -e "${YELLOW}⚠️  $message${NC}"
    fi
}

# Fonksiyon: Servisi bekle
wait_for_service() {
    echo -e "${YELLOW}⏳ Servis hazır olana kadar bekleniyor...${NC}"
    for i in {1..15}; do
        if curl -s -f "$BASE_URL/api/v1/health" > /dev/null 2>&1; then
            print_result "SUCCESS" "Servis hazır!"
            return 0
        fi
        echo -n "."
        sleep 2
    done
    print_result "FAIL" "Servis 30 saniye içinde hazır olmadı"
    exit 1
}

# Servis hazır mı kontrol et
wait_for_service

# ==========================================
# Test 1: Health Check
# ==========================================
print_test_header "1" "Health Check"
echo -e "${BLUE}📡 Endpoint: GET /api/v1/health${NC}"

health_response=$(curl -s "$BASE_URL/api/v1/health")

if echo "$health_response" | jq -e 'type=="object"' > /dev/null 2>&1; then
    print_result "SUCCESS" "Health check başarılı"
    echo "$health_response" | jq '.'
else
    print_result "FAIL" "Health check başarısız"
    echo "$health_response"
    exit 1
fi

# ==========================================
# Test 2: Anahtarları Listeleme
# ==========================================
print_test_header "2" "Anahtarları Listeleme"
echo -e "${BLUE}📡 Endpoint: GET /api/v1/keys${NC}"

keys_response=$(curl -s "$BASE_URL/api/v1/keys")

if echo "$keys_response" | jq -e 'type=="array"' > /dev/null 2>&1; then
    key_count=$(echo "$keys_response" | jq 'length')
    print_result "SUCCESS" "Anahtar listesi alındı (Toplam: $key_count anahtar)"
    echo "$keys_response" | jq '.'
else
    print_result "FAIL" "Anahtar listesi alınamadı"
    echo "$keys_response"
fi

# ==========================================
# Test 3: Anahtar Üretimi (secp256r1)
# ==========================================
print_test_header "3" "Anahtar Üretimi (secp256r1)"
echo -e "${BLUE}📡 Endpoint: POST /api/v1/keys/generate${NC}"
echo -e "${BLUE}📦 Payload: {\"curve\":\"secp256r1\"}${NC}"

curl -s -X POST "$BASE_URL/api/v1/keys/generate" \
  -H "Content-Type: application/json" \
  -d '{"curve":"secp256r1"}' | tee "$GEN_FILE" | jq '.'

if [ ! -f "$GEN_FILE" ] || ! jq -e '.publicKey' "$GEN_FILE" > /dev/null 2>&1; then
    print_result "FAIL" "Anahtar üretimi başarısız"
    exit 1
fi

export KEY_LABEL=$(jq -r '.keyLabel // "null"' "$GEN_FILE")
export PUBLIC_KEY=$(jq -r '.publicKey' "$GEN_FILE")

print_result "SUCCESS" "Anahtar üretimi başarılı"
print_result "INFO" "Key Label: $KEY_LABEL"
print_result "INFO" "Public Key: ${PUBLIC_KEY:0:50}..."

# ==========================================
# Test 4: JSON Payload İmzalama
# ==========================================
print_test_header "4" "JSON Payload İmzalama"
echo -e "${BLUE}📡 Endpoint: POST /api/v1/sign/payload${NC}"

JSON_PAYLOAD='{"a":1,"b":{"y":2,"x":1},"arr":[{"z":2},{"z":1}]}'
echo -e "${BLUE}📦 Payload (JSON):${NC}"
echo "$JSON_PAYLOAD" | jq '.'

sign_request=$(jq -n \
  --arg pk "$PUBLIC_KEY" \
  --argjson payload "$JSON_PAYLOAD" \
  '{publicKey:$pk,payload:$payload}')

echo -e "${BLUE}📤 İstek:${NC}"
echo "$sign_request" | jq '.'

curl -s -X POST "$BASE_URL/api/v1/sign/payload" \
  -H "Content-Type: application/json" \
  -d "$sign_request" | tee "$SIGN_FILE" | jq '.'

if [ ! -f "$SIGN_FILE" ] || ! jq -e '.signature' "$SIGN_FILE" > /dev/null 2>&1; then
    print_result "FAIL" "İmzalama başarısız"
    exit 1
fi

export SIG=$(jq -r '.signature' "$SIGN_FILE")
export PK=$(jq -r '.publicKey' "$SIGN_FILE")
export ALG=$(jq -r '.algorithm // "ECDSA"' "$SIGN_FILE")

print_result "SUCCESS" "İmzalama başarılı"
print_result "INFO" "Signature: ${SIG:0:50}..."
print_result "INFO" "Algorithm: $ALG"

# ==========================================
# Test 5: İmzayı Doğrulama (JSON)
# ==========================================
print_test_header "5" "İmzayı Doğrulama (JSON)"
echo -e "${BLUE}📡 Endpoint: POST /api/v1/verify${NC}"

verify_request=$(jq -n \
  --arg pk "$PUBLIC_KEY" \
  --arg payload "$JSON_PAYLOAD" \
  --arg sig "$SIG" \
  '{publicKey:$pk,payload:$payload,signature:$sig}')

echo -e "${BLUE}📤 İstek:${NC}"
echo "$verify_request" | jq '.'

verify_response=$(curl -s -X POST "$BASE_URL/api/v1/verify" \
  -H "Content-Type: application/json" \
  -d "$verify_request")

echo "$verify_response" | jq '.'

if echo "$verify_response" | jq -e '.valid == true' > /dev/null 2>&1; then
    print_result "SUCCESS" "İmza doğrulaması başarılı (valid: true)"
else
    print_result "FAIL" "İmza doğrulaması başarısız"
    exit 1
fi

# ==========================================
# Test 6: Geçersiz İmzayı Doğrulama
# ==========================================
print_test_header "6" "Geçersiz İmza Doğrulama (Negatif Test)"
echo -e "${BLUE}📡 Endpoint: POST /api/v1/verify${NC}"

invalid_sig="INVALID_SIGNATURE_FOR_TESTING_PURPOSE_ONLY"
invalid_verify_request=$(jq -n \
  --arg pk "$PUBLIC_KEY" \
  --arg payload "$JSON_PAYLOAD" \
  --arg sig "$invalid_sig" \
  '{publicKey:$pk,payload:$payload,signature:$sig}')

echo -e "${BLUE}📤 İstek (Geçersiz İmza):${NC}"
echo "$invalid_verify_request" | jq '.'

invalid_verify_response=$(curl -s -X POST "$BASE_URL/api/v1/verify" \
  -H "Content-Type: application/json" \
  -d "$invalid_verify_request")

echo "$invalid_verify_response" | jq '.'

if echo "$invalid_verify_response" | jq -e '.valid == false' > /dev/null 2>&1; then
    print_result "SUCCESS" "Geçersiz imza doğru şekilde reddedildi (valid: false)"
elif echo "$invalid_verify_response" | jq -e '.error or .message' > /dev/null 2>&1; then
    print_result "SUCCESS" "Geçersiz imza hata ile reddedildi"
else
    print_result "WARNING" "Geçersiz imza doğrulama beklenmedik sonuç döndü"
fi

# ==========================================
# Test 7: Düz Metin (String) İmzalama
# ==========================================
print_test_header "7" "Düz Metin (String) İmzalama"
echo -e "${BLUE}📡 Endpoint: POST /api/v1/sign/string${NC}"

export MSG="Hello, CEX Signature Service!"
print_result "INFO" "Mesaj: $MSG"

string_sign_request=$(jq -n \
  --arg pk "$PUBLIC_KEY" \
  --arg payload "$MSG" \
  '{publicKey:$pk,payload:$payload}')

echo -e "${BLUE}📤 İstek:${NC}"
echo "$string_sign_request" | jq '.'

string_sign_response=$(curl -s -X POST "$BASE_URL/api/v1/sign/string" \
  -H "Content-Type: application/json" \
  -d "$string_sign_request")

echo "$string_sign_response" | jq '.'

if echo "$string_sign_response" | jq -e '.signature' > /dev/null 2>&1; then
    STRING_SIG=$(echo "$string_sign_response" | jq -r '.signature')
    print_result "SUCCESS" "String imzalama başarılı"
    print_result "INFO" "Signature: ${STRING_SIG:0:50}..."
    
    # Test 7.1: String İmzasını Doğrulama
    echo ""
    echo -e "${YELLOW}🔍 Test 7.1: String İmzasını Doğrulama${NC}"
    
    string_verify_request=$(jq -n \
      --arg pk "$PUBLIC_KEY" \
      --arg payload "$MSG" \
      --arg sig "$STRING_SIG" \
      '{publicKey:$pk,payload:$payload,signature:$sig}')
    
    string_verify_response=$(curl -s -X POST "$BASE_URL/api/v1/verify" \
      -H "Content-Type: application/json" \
      -d "$string_verify_request")
    
    echo "$string_verify_response" | jq '.'
    
    if echo "$string_verify_response" | jq -e '.valid == true' > /dev/null 2>&1; then
        print_result "SUCCESS" "String imza doğrulaması başarılı"
    else
        print_result "FAIL" "String imza doğrulaması başarısız"
    fi
else
    print_result "FAIL" "String imzalama başarısız"
fi

# ==========================================
# Test 8: HSM Durumu
# ==========================================
print_test_header "8" "HSM Durumu"
echo -e "${BLUE}📡 Endpoint: GET /api/v1/hsm/status${NC}"

hsm_status_response=$(curl -s "$BASE_URL/api/v1/hsm/status")

if echo "$hsm_status_response" | jq -e 'type=="object"' > /dev/null 2>&1; then
    print_result "SUCCESS" "HSM durum bilgisi alındı"
    echo "$hsm_status_response" | jq '.'
    
    # HSM detaylarını göster
    hsm_type=$(echo "$hsm_status_response" | jq -r '.hsmType // "unknown"')
    hsm_connected=$(echo "$hsm_status_response" | jq -r '.connected // "unknown"')
    print_result "INFO" "HSM Type: $hsm_type"
    print_result "INFO" "HSM Connected: $hsm_connected"
else
    print_result "WARNING" "HSM durum bilgisi alınamadı"
    echo "$hsm_status_response"
fi

# ==========================================
# Test 9: Farklı Curve ile Anahtar Üretimi (secp256k1)
# ==========================================
print_test_header "9" "Farklı Curve ile Anahtar Üretimi (secp256k1)"
echo -e "${BLUE}📡 Endpoint: POST /api/v1/keys/generate${NC}"
echo -e "${BLUE}📦 Payload: {\"curve\":\"secp256k1\"}${NC}"

secp256k1_response=$(curl -s -X POST "$BASE_URL/api/v1/keys/generate" \
  -H "Content-Type: application/json" \
  -d '{"curve":"secp256k1"}')

echo "$secp256k1_response" | jq '.'

if echo "$secp256k1_response" | jq -e '.publicKey' > /dev/null 2>&1; then
    print_result "SUCCESS" "secp256k1 anahtar üretimi başarılı"
    SECP256K1_PK=$(echo "$secp256k1_response" | jq -r '.publicKey')
    print_result "INFO" "Public Key (secp256k1): ${SECP256K1_PK:0:50}..."
elif echo "$secp256k1_response" | jq -e '.error or .message' > /dev/null 2>&1; then
    print_result "WARNING" "secp256k1 desteklenmiyor veya hata oluştu"
else
    print_result "FAIL" "secp256k1 anahtar üretimi başarısız"
fi

# ==========================================
# Test 10: Güncellenmiş Anahtar Listesi
# ==========================================
print_test_header "10" "Güncellenmiş Anahtar Listesi"
echo -e "${BLUE}📡 Endpoint: GET /api/v1/keys${NC}"

final_keys_response=$(curl -s "$BASE_URL/api/v1/keys")

if echo "$final_keys_response" | jq -e 'type=="array"' > /dev/null 2>&1; then
    final_key_count=$(echo "$final_keys_response" | jq 'length')
    print_result "SUCCESS" "Güncellenmiş anahtar listesi alındı (Toplam: $final_key_count anahtar)"
    echo "$final_keys_response" | jq '.'
else
    print_result "FAIL" "Güncellenmiş anahtar listesi alınamadı"
fi

# ==========================================
# Test Özeti
# ==========================================
echo ""
echo -e "${CYAN}╔══════════════════════════════════════════════════════════════╗${NC}"
echo -e "${CYAN}║                      TEST ÖZETİ                              ║${NC}"
echo -e "${CYAN}╚══════════════════════════════════════════════════════════════╝${NC}"
echo ""

TOTAL_TESTS=$((TESTS_PASSED + TESTS_FAILED))

if [ $TESTS_FAILED -eq 0 ]; then
    echo -e "${GREEN}🎉 Tüm testler başarıyla tamamlandı!${NC}"
else
    echo -e "${RED}⚠️  Bazı testler başarısız oldu!${NC}"
fi

echo ""
echo -e "   ${GREEN}✅ Başarılı: $TESTS_PASSED${NC}"
echo -e "   ${RED}❌ Başarısız: $TESTS_FAILED${NC}"
echo -e "   ${BLUE}📊 Toplam: $TOTAL_TESTS${NC}"
echo ""

if [ $TESTS_FAILED -eq 0 ]; then
    echo -e "${GREEN}╔══════════════════════════════════════════════════════════════╗${NC}"
    echo -e "${GREEN}║  CEX Signature Service API testleri başarıyla tamamlandı!   ║${NC}"
    echo -e "${GREEN}╚══════════════════════════════════════════════════════════════╝${NC}"
    exit 0
else
    echo -e "${RED}╔══════════════════════════════════════════════════════════════╗${NC}"
    echo -e "${RED}║     Bazı testler başarısız oldu. Lütfen kontrol edin.       ║${NC}"
    echo -e "${RED}╚══════════════════════════════════════════════════════════════╝${NC}"
    exit 1
fi

